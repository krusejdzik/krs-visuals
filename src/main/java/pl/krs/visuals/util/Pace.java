package pl.krs.visuals.util;

import net.minecraft.client.MinecraftClient;

/**
 * Tells whether the computer keeps up, for effects with "Quality" Automatic. The look must not swing to and fro: a stutter while the world loads
 * says nothing, a limit of frames is no weakness, and after every failed way back the next one is tried much later.
 */
public final class Pace {
    private static final double LASTS = 5, SETTLE = 10;
    private double pace = 1 / 120.0, bad, good, wait = 20, age;
    private boolean slow;
    private float share;
    private Object world;
    private long last;

    /** Once per frame. */
    public void frame(MinecraftClient mc) {
        long now = System.nanoTime();
        double seconds = (now - last) / 1e9;
        last = now;
        if (world != mc.world) { world = mc.world; age = 0; }
        int cap = Math.min(mc.getInactivityFpsLimiter().update(), mc.options.getEnableVsync().getValue() ? Math.max(30, mc.getWindow().getRefreshRate()) : 1000);
        count(seconds, cap);
    }

    /** cap = the most frames per second the settings allow. */
    void count(double seconds, int cap) {
        if (seconds <= 0 || seconds > 0.25) return; // a pause says nothing about the computer
        age += seconds;
        if (age > SETTLE) {
            // one long frame counts as two, not as twenty
            double one = Math.min(seconds, 2 * pace);
            pace += (one - pace) * Math.min(1, one / 1.5);
            bad = pace > 1 / Math.min(58.0, cap * 0.85) ? bad + seconds : 0;
            good = pace < 1 / Math.min(150.0, cap * 0.93) ? good + seconds : 0;
            if (!slow && bad > LASTS) { slow = true; good = 0; }
            else if (slow && good > wait) { slow = false; bad = 0; wait *= 4; }
        }
        share = (float) Math.clamp(share + (slow ? seconds : -seconds) / 1.5, 0, 1);
    }

    public boolean slow() { return slow; }

    /** The same, but it changes in a second and a half. */
    public float share() { return share; }
}
