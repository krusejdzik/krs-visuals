package pl.krs.visuals.util;

import java.awt.Color;

/** ARGB helpers shared by the GUI, HUD and visuals. All ints are 0xAARRGGBB. */
public final class ColorUtil {
    private ColorUtil() {}

    public static int alpha(int c) { return c >>> 24; }
    public static int red(int c) { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c) { return c & 0xFF; }

    public static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int withAlpha(int c, int a) { return (c & 0x00FFFFFF) | (clamp(a) << 24); }

    public static int withAlpha(int c, float a) { return withAlpha(c, Math.round(a * 255)); }

    /** Linear blend, t in [0,1]. */
    public static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return argb(
                Math.round(alpha(a) + (alpha(b) - alpha(a)) * t),
                Math.round(red(a) + (red(b) - red(a)) * t),
                Math.round(green(a) + (green(b) - green(a)) * t),
                Math.round(blue(a) + (blue(b) - blue(a)) * t));
    }

    /** hue/sat/bri in [0,1]. */
    public static int hsb(float hue, float sat, float bri, int alpha) {
        return withAlpha(Color.HSBtoRGB(hue, sat, bri), alpha);
    }

    /** For the few pairs of sat and bri that rainbows use. */
    private static int hue(float hue, float sat, float bri, int alpha) {
        // a rainbow asks for the same few thousand colours over and over; the steps are finer than a screen can show
        int key = Float.floatToIntBits(sat) * 31 + Float.floatToIntBits(bri), i = (key >>> 13 ^ key >>> 21) & 7;
        if (HUES[i] == null || SATS[i] != sat || BRIS[i] != bri) {
            int[] all = new int[STEPS];
            for (int k = 0; k < STEPS; k++) all[k] = Color.HSBtoRGB(k / (float) STEPS, sat, bri);
            SATS[i] = sat; BRIS[i] = bri; HUES[i] = all;
        }
        return withAlpha(HUES[i][Math.round((hue - (float) Math.floor(hue)) * STEPS) % STEPS], alpha);
    }

    private static final int STEPS = 6120;
    private static final int[][] HUES = new int[8][];
    private static final float[] SATS = new float[8], BRIS = new float[8];

    /** Animated rainbow. offset shifts the phase (e.g. per HUD line), speed = seconds per cycle. */
    public static int rainbow(float offset, float speedSeconds, float sat, float bri, int alpha) {
        float t = (System.currentTimeMillis() % (long) (speedSeconds * 1000)) / (speedSeconds * 1000f);
        return hue(t + offset, sat, bri, alpha);
    }

    /** Animated ping-pong gradient between two colours. offset in [0,1]. */
    public static int wave(int a, int b, float offset, float speedSeconds) {
        float t = (System.currentTimeMillis() % (long) (speedSeconds * 1000)) / (speedSeconds * 1000f);
        float x = (t + offset) % 1f;
        float tri = x < 0.5f ? x * 2 : 2 - x * 2;
        return lerp(a, b, tri);
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    public static float noise(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return ((n ^ n >>> 16) & 255) / 255f;
    }

    public static int shade(int rgb, float k) {
        return 0xFF000000 | clamp(Math.round((rgb >> 16 & 255) * k)) << 16 | clamp(Math.round((rgb >> 8 & 255) * k)) << 8 | clamp(Math.round((rgb & 255) * k));
    }
}
