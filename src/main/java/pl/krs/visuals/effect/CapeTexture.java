package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import pl.krs.visuals.util.ColorUtil;

/** Paints the cape patterns. The sheet uses the vanilla 64x32 cape layout at 8 pixels per unit. */
final class CapeTexture {
    final Identifier id;
    private static final int K = 8, W = 10 * K, H = 16 * K;

    private NativeImageBackedTexture texture;
    private final int[] face = new int[W * H];

    CapeTexture(String name) { id = Identifier.of("krsvisuals", "dynamic/" + name); }

    /** Paints ahead of time: it takes two milliseconds, too long for a single picture. */
    private static final java.util.concurrent.ExecutorService PAINTER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "KRS cape"); t.setDaemon(true); return t; });
    private java.util.concurrent.Future<?> work;

    /** The same for the cape of somebody else: nothing waits, the first picture simply comes later. True when there is one. */
    boolean paintLater(String design, double t, int a, int b) {
        if (work != null && !work.isDone()) return false;
        boolean ready = work != null;
        if (texture == null) {
            texture = new NativeImageBackedTexture("krsvisuals cape", 64 * K, 32 * K, true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        }
        if (ready) texture.upload();
        work = PAINTER.submit(() -> draw(design, t, a, b));
        return ready;
    }

    /** Gives the memory back, once the painter is done with it. */
    void close() {
        if (texture == null) return;
        PAINTER.submit(() -> MinecraftClient.getInstance().execute(() -> MinecraftClient.getInstance().getTextureManager().destroyTexture(id)));
        texture = null;
        work = null;
    }

    /** Shows the picture that is ready and starts the next one. */
    void paint(String design, double t, int a, int b) {
        if (work != null && !work.isDone()) return;
        if (texture != null && work != null) texture.upload();
        if (texture == null) {
            texture = new NativeImageBackedTexture("krsvisuals cape", 64 * K, 32 * K, true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
            draw(design, t, a, b);
            texture.upload();
        }
        work = PAINTER.submit(() -> draw(design, t, a, b));
    }

    private void draw(String design, double t, int a, int b) {
        int detail = PixelCapes.detail(design), cell = detail == 0 ? 0 : K / detail;
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            if (cell > 0) {
                // only the first pixel of every block is worked out
                face[y * W + x] = y % cell > 0 ? face[(y - 1) * W + x] : x % cell > 0 ? face[y * W + x - 1] : PixelCapes.color(design, x / cell, y / cell, t);
                continue;
            }
            double u = (x + 0.5) / W, v = (y + 0.5) / H;
            int c = switch (design) {
                case "Galaxy" -> galaxy(u, v, t, a, b);
                case "Flame" -> flame(u, v, t, a, b);
                case "Waves" -> waves(u, v, t, a, b);
                case "Geometric" -> geometric(u, v, t, a, b);
                default -> aurora(u, v, t, a, b);
            };
            int edge = Math.min(Math.min(x, W - 1 - x), Math.min(y, H - 1 - y));
            if (edge < 2) c = ColorUtil.lerp(c, ColorUtil.lerp(a, b, (float) v), 0.75f);
            face[y * W + x] = c;
        }
        NativeImage img = texture.getImage();
        for (int y = 0; y < 17 * K; y++) for (int x = 0; x < 22 * K; x++) {
            boolean inner = x >= 12 * K;
            int fx = inner ? W - 1 - (x - 12 * K) : Math.max(0, Math.min(W - 1, x - K));
            // the strip above the faces holds the top edge (x 1..11) and the bottom edge (x 11..21)
            int fy = y >= K ? y - K : x >= 11 * K ? H - 1 : 0;
            int c = face[fy * W + Math.max(0, fx)];
            img.setColorArgb(x, y, inner ? shade(c, 0.45f) : c);
        }
    }

    // ---- patterns: u and v run 0..1 from the top left corner ----

    private static int aurora(double u, double v, double t, int a, int b) {
        double[] out = {0.035, 0.04, 0.10 + 0.05 * v};
        for (int k = 0; k < 3; k++) {
            double line = 0.30 + 0.20 * k + 0.09 * Math.sin(u * 4.2 + t * 0.7 + k * 2.1) + 0.05 * Math.sin(u * 9.5 - t * 1.1 + k);
            double d = v - line;
            // sharp lower edge, long fade upwards
            double light = d > 0 ? Math.exp(-d * 26) : Math.exp(d * 5.2);
            double rays = 0.62 + 0.38 * Math.sin(u * 34 + Math.sin(t * 0.9 + k) * 3 + k * 5);
            add(out, ColorUtil.lerp(a, b, (float) (k / 2.0 + 0.25 * Math.sin(u * 3 + t))), light * rays * 0.72);
        }
        stars(out, u, v, t, 0.965, 0.8 * v + 0.1);
        return rgb(out);
    }

    private static int galaxy(double u, double v, double t, int a, int b) {
        double[] out = {0.02, 0.02, 0.06};
        double x = (u - 0.5) * 1.15, y = (v - 0.46) * 1.6;
        double xr = x * 0.88 + y * 0.48, yr = (-x * 0.48 + y * 0.88) * 1.35, r = Math.sqrt(xr * xr + yr * yr), th = Math.atan2(yr, xr);
        double arm = Math.pow(0.5 + 0.5 * Math.cos(2 * (th + Math.log(r + 0.05) * 2.1 - t * 0.35)), 2.2);
        double dust = 0.65 + 0.35 * noise(u * 11 + t * 0.12, v * 17);
        add(out, ColorUtil.lerp(b, a, (float) (r * 1.9)), arm * Math.exp(-r * 2.7) * 1.35 * dust);
        add(out, ColorUtil.lerp(a, b, 0.5f), Math.exp(-r * 3.2) * 0.35);
        add(out, 0xFFFFF4E0, Math.exp(-r * r * 90) * 1.1);
        stars(out, u, v, t, 0.94, 1);
        return rgb(out);
    }

    private static int flame(double u, double v, double t, int a, int b) {
        double n = noise(u * 5, v * 7 + t * 2.2) * 0.55 + noise(u * 11 + 7, v * 13 + t * 3.6) * 0.3 + noise(u * 23, v * 26 + t * 5) * 0.15;
        double heat = Math.max(0, Math.min(1, (v * 1.25 - 0.22) + (n - 0.5) * 1.25));
        double[] out = {0.05, 0.025, 0.06};
        add(out, a, smooth(0.12, 0.5, heat) * 0.85);
        add(out, b, smooth(0.45, 0.8, heat) * 0.8);
        add(out, 0xFFFFF2D8, smooth(0.78, 1.05, heat) * 0.8);
        return rgb(out);
    }

    private static int waves(double u, double v, double t, int a, int b) {
        int n = 7;
        double[] out = {0.03, 0.035, 0.08};
        for (int k = 0; k < n; k++) {
            double top = 0.10 + 0.135 * k + 0.030 * Math.sin(u * 6.3 + t * (0.8 + 0.12 * k) + k * 1.9) + 0.014 * Math.sin(u * 13 - t * 1.4 + k);
            if (v < top) break;
            out[0] = out[1] = out[2] = 0;
            add(out, ColorUtil.lerp(a, b, k / (float) (n - 1)), 0.62 - 0.40 * Math.min(1, (v - top) / 0.16));
            add(out, 0xFFFFFFFF, Math.exp(-(v - top) * 95) * 0.55);
        }
        return rgb(out);
    }

    /** Triangle mosaic; every tile breathes on its own. */
    private static int geometric(double u, double v, double t, int a, int b) {
        double y = v * 8, x = u * 5;
        int row = (int) Math.floor(y);
        double fy = y - row, xx = x + (row & 1) * 0.5, cell = Math.floor(xx), off = Math.abs(xx - cell - 0.5) * 2;
        boolean up = off < fy;
        // neighbouring down-pointing halves share one tile
        double id = up ? cell * 2 : 2 * Math.round(xx) - 1;
        double edge = up ? Math.min(1 - fy, (fy - off) * 0.45) : Math.min(fy, (off - fy) * 0.45);
        double h = hash(id * 3.7 + row * 17.3), glow = 0.5 + 0.5 * Math.sin(t * 1.3 + h * 6.28 + row * 0.5);
        double[] out = {0.03, 0.03, 0.07};
        add(out, ColorUtil.lerp(a, b, (float) (v * 0.7 + h * 0.3)), 0.14 + 0.62 * glow * glow);
        add(out, ColorUtil.lerp(b, a, (float) v), (1 - smooth(0.02, 0.075, edge)) * 0.65);
        return rgb(out);
    }

    // ---- helpers ----

    private static void stars(double[] out, double u, double v, double t, double rare, double amount) {
        double h = hash(Math.floor(u * 40) * 13.1 + Math.floor(v * 64) * 71.7);
        if (h > rare) add(out, 0xFFFFFFFF, amount * (0.45 + 0.45 * Math.sin(t * 2 + h * 900)));
    }

    private static void add(double[] o, int c, double k) {
        o[0] += ColorUtil.red(c) / 255.0 * k;
        o[1] += ColorUtil.green(c) / 255.0 * k;
        o[2] += ColorUtil.blue(c) / 255.0 * k;
    }

    private static int rgb(double[] o) {
        return ColorUtil.argb(255, (int) (o[0] * 255), (int) (o[1] * 255), (int) (o[2] * 255));
    }

    private static int shade(int c, float m) {
        return ColorUtil.argb(255, (int) (ColorUtil.red(c) * m), (int) (ColorUtil.green(c) * m), (int) (ColorUtil.blue(c) * m));
    }

    private static double smooth(double lo, double hi, double x) {
        double k = Math.max(0, Math.min(1, (x - lo) / (hi - lo)));
        return k * k * (3 - 2 * k);
    }

    private static double noise(double x, double y) {
        double ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(ix + iy * 57), b = hash(ix + 1 + iy * 57), c = hash(ix + (iy + 1) * 57), d = hash(ix + 1 + (iy + 1) * 57);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    private static double hash(double n) {
        double v = Math.sin(n * 12.9898 + 4.1) * 43758.5453;
        return v - Math.floor(v);
    }
}
