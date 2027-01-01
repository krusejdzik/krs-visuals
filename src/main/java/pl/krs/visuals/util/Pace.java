package pl.krs.visuals.util;

/** Fade the reflection budget over 1.5 s. FrameBudget owns the decision for the entire world. */
public final class Pace {
    private double share;

    public float update(double seconds, boolean light) {
        if (seconds > 0 && seconds <= 1) share = Math.clamp(share + (light ? seconds : -seconds) / 1.5, 0, 1);
        return (float) share;
    }

    /** Explicit choices take effect immediately, even when the game is paused. */
    public float select(boolean light) {
        share = light ? 1 : 0;
        return (float) share;
    }
}
