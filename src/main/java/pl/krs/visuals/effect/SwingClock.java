package pl.krs.visuals.effect;

/** Time of a swing that always plays to the end; the game cuts its own short when the next one starts. 1 is rest. */
final class SwingClock {
    double progress = 1;
    private float lastSwing;
    private boolean queued;
    private long last;

    void reset() { progress = 1; queued = false; lastSwing = 0; }

    float step(float swing, double seconds) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        // the vanilla progress jumps back whenever a new swing starts
        boolean started = swing > 0 && (lastSwing == 0 || swing < lastSwing - 0.02f);
        lastSwing = swing;
        if (progress < 1) progress += dt / seconds;
        if (started && progress > 0.5) queued = true;
        if (progress >= 1) {
            progress = 1;
            if (queued) { progress = 0; queued = false; }
        }
        return (float) progress;
    }
}
