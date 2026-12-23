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

    /** Animated rainbow. offset shifts the phase (e.g. per HUD line), speed = seconds per cycle. */
    public static int rainbow(float offset, float speedSeconds, float sat, float bri, int alpha) {
        float t = (System.currentTimeMillis() % (long) (speedSeconds * 1000)) / (speedSeconds * 1000f);
        return hsb((t + offset) % 1f, sat, bri, alpha);
    }

    /** Animated ping-pong gradient between two colours. offset in [0,1]. */
    public static int wave(int a, int b, float offset, float speedSeconds) {
        float t = (System.currentTimeMillis() % (long) (speedSeconds * 1000)) / (speedSeconds * 1000f);
        float x = (t + offset) % 1f;
        float tri = x < 0.5f ? x * 2 : 2 - x * 2;
        return lerp(a, b, tri);
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
