package pl.krs.visuals.metrics;

import java.util.Arrays;

/** Measures displayed world frame intervals, including limiter waits. No per-frame objects or raw samples. */
final class FrameWindow {
    private static final long SECOND = 1_000_000_000L;
    private static final long DURATION = 60 * SECOND;
    private static final int[] FPS = {30, 45, 60, 90, 120, 180};
    private static final long[] LATENCY = {8_000_000, 12_000_000, 17_000_000, 25_000_000, 34_000_000, 50_000_000};
    private final int[] histogram = new int[LATENCY.length + 1];
    private final String release;
    final Sample.Group group;
    private int frames, tier = -1;
    private boolean limited, running;
    private long last, elapsed, warmup, checkedAt;

    FrameWindow(String release, Sample.Group group) {
        this.release = release;
        this.group = group;
    }

    int seconds() { return (int) Math.min(60, elapsed / SECOND); }

    void pause() { running = false; }

    void reset() {
        pause();
        tier = -1;
        elapsed = frames = 0;
        Arrays.fill(histogram, 0);
    }

    boolean needsContext(long now) { return !running || now - checkedAt >= SECOND; }

    /** Start over if the chosen context changes. Never join two different tiers into one sample. */
    void context(long now, boolean capped, int level) {
        if (tier != level || limited != capped) {
            reset();
            tier = level;
            limited = capped;
        }
        checkedAt = now;
    }

    Sample frame(long now) {
        if (tier < 0) return null;
        long dt = now - last;
        last = now;
        if (!running || dt <= 0 || dt > 2 * SECOND) {
            running = true;
            warmup = 5 * SECOND;
            return null;
        }
        if (warmup > 0) {
            warmup -= dt;
            return null;
        }
        elapsed += dt;
        frames++;
        int bin = 0;
        while (bin < LATENCY.length && dt >= LATENCY[bin]) bin++;
        histogram[bin]++;
        if (elapsed < DURATION || frames < 100) return null;

        int fps = 0;
        while (fps < FPS.length && frames * SECOND >= elapsed * FPS[fps]) fps++;
        int rank = frames - frames / 100;
        int p99 = 0;
        while (rank > histogram[p99]) rank -= histogram[p99++];
        return new Sample(release, limited, group, tier, fps, p99);
    }
}
