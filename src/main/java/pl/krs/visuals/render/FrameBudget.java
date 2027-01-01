package pl.krs.visuals.render;

/**
 * Render-thread only. Assess sustained misses in one-second windows, with a much longer
 * recovery period. A pause, loading a world or one expensive chunk must not select a tier.
 * No monitor queries, allocations or writes to game options in the frame sampler.
 */
public final class FrameBudget {
    private static final long SECOND = 1_000_000_000L;
    private static final int GOAL = 90;
    // The game's software limiter sometimes wakes about 1 ms late even when rendering is cheap.
    private static final long TIMER_SLACK = 1_250_000L;
    private int target, recoveryCap, frames, late, misses, spare, warmup, cooldown;
    private boolean light, capped;
    private long elapsed, measured, last, recoveryNs, waitNs;
    private int appliedLimit, retry;

    /** The stock menu reports 60 even for a lower user limit. Never request more than either cap. */
    public static int menuLimit(int userLimit, int refresh) {
        int display = refresh > 0 ? Math.min(refresh, 240) : 60;
        return userLimit > 0 ? Math.min(display, userLimit) : display;
    }

    public boolean light() { return light; }

    public void reset() {
        target = 0;
        light = false;
        last = 0;
        cooldown = retry = 0;
        pause();
    }

    /** Menus retain the selected tier, but their frame times never reach the next window. */
    public void pause() {
        last = elapsed = measured = waitNs = 0;
        appliedLimit = 0;
        frames = late = misses = spare = 0;
        warmup = 2;
    }

    /** Optional observation of the original limiter, between consecutive calls to frame. */
    public void waited(int limit, long start, long end) {
        if (last == 0 || start < last || end < start || limit <= 0) return;
        waitNs = end - start;
        appliedLimit = limit;
    }

    public void frame(long now, int limit, int refresh) {
        int cap = Math.min(limit > 0 ? limit : Integer.MAX_VALUE, refresh > 0 ? refresh : Integer.MAX_VALUE);
        int goal = Math.min(GOAL, cap);
        if (goal != target || recoveryCap != cap) {
            reset();
            target = goal;
            recoveryCap = cap;
            // Keep the usual 22% headroom without a limiter. When a limiter hides spare
            // capacity, tolerate timer jitter but stay below the 10% downgrade threshold.
            long available = 780_000_000L / goal;
            long limited = Math.min(1_080_000_000L / goal, 1_025_000_000L / cap + TIMER_SLACK);
            capped = limited > available;
            recoveryNs = Math.max(available, limited);
        }
        long dt = now - last;
        // Long, repeated frames are still a useful pressure signal on very slow hardware.
        // Ignore exceptional stalls. A single slow frame cannot change the tier by itself.
        // Do not downgrade when the game's inactivity limiter deliberately slows it down.
        if (last == 0 || dt <= 0 || dt > SECOND || appliedLimit > 0 && appliedLimit < goal) {
            pause();
            last = now;
            return;
        }
        // Keep real one-second windows. A timer overshoot is not extra rendering work.
        // Never credit more time than the game spent inside its limiter, or infer spare
        // capacity below the cap from this measurement.
        long frameNs = dt;
        if (waitNs > 0 && waitNs <= dt) frameNs = Math.min(dt, Math.max(SECOND / cap, dt - waitNs));
        waitNs = appliedLimit = 0;
        last = now;
        frames++;
        elapsed += dt;
        measured += frameNs;
        if (frameNs * goal > 1_100_000_000L) late++;
        if (elapsed < SECOND) return;
        if (warmup > 0) warmup--;
        else {
            // In particular, a solid 30, 60 or 75 FPS cap is never a reason to lower quality.
            double load = (double) measured * goal / (SECOND * frames);
            boolean struggling = load > 1.10 && late * 6 >= frames;
            misses = struggling ? misses + 1 : 0;
            spare = measured <= recoveryNs * frames && late * 12 < frames ? spare + 1 : 0;
            if (cooldown > 0) cooldown--;
            if (!light && misses >= 3) {
                light = true;
                // With a cap, spare GPU time is invisible. Probe full detail only occasionally.
                // A failed probe can oscillate even without VSync when only Light meets the goal.
                retry = cooldown > 0 ? Math.min(600, Math.max(120, retry * 4)) : 0;
                cooldown = Math.max(retry, capped ? 24 : 0);
                misses = spare = 0;
            } else if (light && spare >= 8 && cooldown == 0) {
                light = false;
                cooldown = 12;
                misses = spare = 0;
            }
        }
        frames = late = 0;
        elapsed = measured = 0;
    }
}
