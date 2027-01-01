package pl.krs.visuals.water;

/**
 * Shadow geometry is independent of the animated waves. Limit the expensive block
 * tracing to the game tick rate while retaining the five-frame gap on slow GPUs.
 * A move to another surface or a large jump always needs a new map immediately.
 */
final class SunRefresh {
    private static final long TICK = 50_000_000L;
    private static final int GAP = 5;
    private long last;
    private int frames;
    private boolean ready;

    boolean due(long now, boolean moved, boolean light) {
        if (!moved && ready) {
            if (frames < GAP) frames++;
            if (frames < GAP || now - last < (light ? 2 * TICK : TICK)) return false;
        }
        ready = true;
        last = now;
        frames = 0;
        return true;
    }
}
