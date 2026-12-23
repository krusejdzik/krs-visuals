package pl.krs.visuals.dev;

/** The time of the film: while it is on, every frame lasts exactly 1/60 s, no matter how long drawing and saving it took. */
public final class Clock {
    public static final int FPS = 60;
    private static volatile boolean on;
    private static volatile long nanos, shift; // shift keeps currentTimeMillis in step
    public static volatile int sub;

    private Clock() {}

    public static boolean on() { return on; }
    public static void start() { nanos = System.nanoTime(); shift = System.currentTimeMillis() - nanos / 1_000_000; sub = 0; on = true; }
    static void frame() { if (on) nanos += 1_000_000_000L / FPS; }
    public static long nanoTime() { return on ? nanos : System.nanoTime(); }
    public static long currentTimeMillis() { return on ? nanos / 1_000_000 + shift : System.currentTimeMillis(); }
}
