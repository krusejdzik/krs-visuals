package pl.krs.visuals.gui;

import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/** A picture painted by the processor, once, in the size of the screen: soft edges and see-through colours laid one over another. */
final class SkinCanvas {
    final int w, h;
    final int[] c;

    SkinCanvas(int w, int h) { this.w = w; this.h = h; c = new int[w * h]; }

    void dot(int x, int y, int argb, float cover) {
        if (x < 0 || y < 0 || x >= w || y >= h) return;
        float s = (argb >>> 24) / 255f * cover;
        if (s <= 0.002f) return;
        int i = y * w + x, d = c[i];
        float da = (d >>> 24) / 255f * (1 - s), a = s + da;
        int r = Math.round(((argb >> 16 & 255) * s + (d >> 16 & 255) * da) / a);
        int g = Math.round(((argb >> 8 & 255) * s + (d >> 8 & 255) * da) / a);
        int b = Math.round(((argb & 255) * s + (d & 255) * da) / a);
        c[i] = Math.round(a * 255) << 24 | r << 16 | g << 8 | b;
    }

    void rect(int x, int y, int rw, int rh, int argb) {
        for (int j = Math.max(0, y); j < Math.min(h, y + rh); j++) for (int i = Math.max(0, x); i < Math.min(w, x + rw); i++) dot(i, j, argb, 1);
    }

    /** How deep inside a rounded rectangle a point lies; negative outside. */
    static float depth(float px, float py, float x, float y, float rw, float rh, float r) {
        float qx = Math.abs(px - x - rw / 2) - rw / 2 + r, qy = Math.abs(py - y - rh / 2) - rh / 2 + r;
        float out = (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
        return r - out - Math.min(Math.max(qx, qy), 0);
    }

    /** The colour runs from the upper edge to the lower one. */
    void round(float x, float y, float rw, float rh, float r, int top, int bottom) { shape(x, y, rw, rh, r, Float.MAX_VALUE, top, bottom); }

    /** Only the edge, t thick. */
    void ring(float x, float y, float rw, float rh, float r, float t, int top, int bottom) { shape(x, y, rw, rh, r, t, top, bottom); }

    private void shape(float x, float y, float rw, float rh, float r0, float t, int top, int bottom) {
        float r = Math.min(r0, Math.min(rw, rh) / 2);
        int x1 = Math.max(0, (int) x), x2 = Math.min(w, (int) Math.ceil(x + rw));
        // a point farther from the sides than this is wholly inside, so only the edges have to be measured
        int skin = (int) Math.ceil(r) + 1;
        rows(Math.max(0, (int) y), Math.min(h, (int) Math.ceil(y + rh)), j -> {
            int col = top == bottom ? top : Ui.mix(top, bottom, Math.clamp((j + 0.5f - y) / rh, 0, 1));
            boolean middle = j > y + 1 && j + 2 < y + rh;
            for (int i = x1; i < x2; i++) {
                if (middle && i > x + skin && i + 1 < x + rw - skin) {
                    float d = Math.min(j + 0.5f - y, y + rh - j - 0.5f);
                    if (d > t + 1) { i = Math.max(i, (int) (x + rw - skin) - 2); continue; }
                    dot(i, j, col, Math.clamp(t - d + 0.5f, 0, 1));
                    continue;
                }
                float d = depth(i + 0.5f, j + 0.5f, x, y, rw, rh, r), k = Math.clamp(d + 0.5f, 0, 1) * Math.clamp(t - d + 0.5f, 0, 1);
                if (k > 0) dot(i, j, col, k);
            }
        });
    }

    /** Rows do not touch one another, so a large picture is painted by all cores and the window opens without a hitch. */
    void rows(int from, int to, IntConsumer row) {
        var all = IntStream.range(from, Math.max(from, to));
        (to - from > 64 ? all.parallel() : all).forEach(row);
    }

    /** The same number for the same place, 0-1. */
    static float noise(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 974634777;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535f;
    }

    /** Soft clouds of that noise. */
    static float cloud(float x, float y, int seed) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = noise(x0, y0, seed), b = noise(x0 + 1, y0, seed), c = noise(x0, y0 + 1, seed), d = noise(x0 + 1, y0 + 1, seed);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }
}
