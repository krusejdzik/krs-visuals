package pl.krs.visuals.water;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.texture.NativeImage;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * Small waves as a picture that repeats: red and green are the slope, blue the height, alpha the light such waves gather on the ground below.
 * Computed once, by adding waves of many lengths and sending a million rays through them; the shaders only slide it over the water.
 */
final class Swell {
    private static final int N = 512, LEVELS = 8, WAVES = 56;
    private static CompletableFuture<byte[][]> made;
    private static GpuTexture picture;
    private static GpuTextureView view;
    private static boolean failed;

    private Swell() {}

    /** Begins the work beside the game; true once the picture is there. */
    static boolean ready() {
        if (view != null) return true;
        if (failed) return false;
        if (made == null) made = CompletableFuture.supplyAsync(Swell::make);
        if (!made.isDone()) return false;
        try {
            upload(made.join());
            return true;
        } catch (RuntimeException error) {
            release();
            failed = true;
            pl.krs.visuals.KrsVisuals.LOGGER.warn("Could not prepare waves, keeping the original water", error);
            return false;
        } finally {
            made = null;
        }
    }

    private static void upload(byte[][] levels) {
        picture = RenderSystem.getDevice().createTexture("KRS small waves", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, N, N, 1, LEVELS);
        ByteBuffer buf = MemoryUtil.memAlloc(N * N * 4);
        try {
            for (int i = 0; i < LEVELS; i++) {
                buf.clear().put(levels[i]).flip();
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(picture, buf, NativeImage.Format.RGBA, i, 0, 0, 0, N >> i, N >> i);
            }
            view = RenderSystem.getDevice().createTextureView(picture);
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    static void release() {
        if (view != null) view.close();
        if (picture != null) picture.close();
        view = null;
        picture = null;
        // A rapid off/on sequence can reuse a computation still in flight.
        if (made != null && made.isDone()) made = null;
        failed = false;
    }

    static void bind(RenderPass pass) { pass.bindTexture("Swell", view, RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR, true)); }

    /** Valid sampler for the shader branch without rain, no ripple texture needs to be drawn. */
    static void bindStill(RenderPass pass) {
        pass.bindTexture("Ripples", view, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
    }

    static byte[][] make() {
        float[] sx = new float[N * N], sy = new float[N * N], high = new float[N * N];
        Random random = new Random(41);
        for (int i = 0; i < WAVES; i++) {
            // whole numbers of waves over the picture, or it would not repeat; long ones are higher, most go roughly one way
            double length = 2 + 38 * Math.pow((i + random.nextDouble()) / WAVES, 1.5), way = random.nextGaussian() * 0.9 + 0.5;
            int kx = (int) Math.round(Math.cos(way) * length), ky = (int) Math.round(Math.sin(way) * length);
            if (kx == 0 && ky == 0) kx = 2;
            double k = Math.hypot(kx, ky), slope = Math.pow(k, -0.35), phase = random.nextDouble() * Math.PI * 2, step = 2 * Math.PI / N;
            double cs = Math.cos(kx * step), sn = Math.sin(kx * step);
            for (int y = 0; y < N; y++) {
                double a = phase + ky * step * y, c = Math.cos(a), s = Math.sin(a);
                for (int x = 0, at = y * N; x < N; x++, at++) {
                    high[at] += (float) (s * slope / k);
                    sx[at] += (float) (c * slope * kx / k);
                    sy[at] += (float) (c * slope * ky / k);
                    double c2 = c * cs - s * sn;
                    s = s * cs + c * sn;
                    c = c2;
                }
            }
        }
        // every ray is bent by the slope it meets and lands beside the place below it
        float[] light = new float[N * N];
        double sum = 0;
        for (int i = 0; i < N * N; i++) sum += sx[i] * sx[i] + sy[i] * sy[i];
        double even = Math.sqrt(sum / (N * N) / 2), throwBy = 13 / even;
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) for (int part = 0; part < 4; part++) {
            int at = y * N + x, right = y * N + (x + 1) % N, down = (y + 1) % N * N + x;
            double fx = (part & 1) * 0.5, fy = (part >> 1) * 0.5;
            double px = x + fx - throwBy * (sx[at] * (1 - fx) + sx[right] * fx), py = y + fy - throwBy * (sy[at] * (1 - fy) + sy[down] * fy);
            int ix = (int) Math.floor(px), iy = (int) Math.floor(py);
            float qx = (float) (px - ix), qy = (float) (py - iy);
            light[(iy & N - 1) * N + (ix & N - 1)] += (1 - qx) * (1 - qy) * 0.25f;
            light[(iy & N - 1) * N + (ix + 1 & N - 1)] += qx * (1 - qy) * 0.25f;
            light[(iy + 1 & N - 1) * N + (ix & N - 1)] += (1 - qx) * qy * 0.25f;
            light[(iy + 1 & N - 1) * N + (ix + 1 & N - 1)] += qx * qy * 0.25f;
        }
        for (int i = 0; i < 2; i++) light = soft(light);
        float[][] all = {sx, sy, high, light};
        double tall = 0;
        for (float h : high) tall = Math.max(tall, Math.abs(h));
        byte[][] levels = new byte[LEVELS][];
        float[][] now = new float[4][];
        for (int c = 0; c < 4; c++) {
            now[c] = new float[N * N];
            for (int i = 0; i < N * N; i++) now[c][i] = (float) (c < 2 ? 0.5 + all[c][i] / even / 7 : c == 2 ? 0.5 + 0.5 * all[c][i] / tall : Math.min(1, all[c][i] / 4));
        }
        for (int level = 0, n = N; level < LEVELS; level++, n /= 2) {
            byte[] out = levels[level] = new byte[n * n * 4];
            for (int i = 0; i < n * n; i++) for (int c = 0; c < 4; c++) out[i * 4 + c] = (byte) Math.round(Math.clamp(now[c][i], 0, 1) * 255);
            for (int c = 0; c < 4; c++) {
                float[] half = new float[n / 2 * (n / 2)];
                for (int y = 0; y < n / 2; y++) for (int x = 0; x < n / 2; x++)
                    half[y * (n / 2) + x] = 0.25f * (now[c][y * 2 * n + x * 2] + now[c][y * 2 * n + x * 2 + 1] + now[c][(y * 2 + 1) * n + x * 2] + now[c][(y * 2 + 1) * n + x * 2 + 1]);
                now[c] = half;
            }
        }
        return levels;
    }

    private static float[] soft(float[] a) {
        float[] b = new float[a.length];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            int l = x - 1 & N - 1, r = x + 1 & N - 1, u = (y - 1 & N - 1) * N, d = (y + 1 & N - 1) * N, m = y * N;
            b[m + x] = 0.25f * a[m + x] + 0.125f * (a[m + l] + a[m + r] + a[u + x] + a[d + x]) + 0.0625f * (a[u + l] + a[u + r] + a[d + l] + a[d + r]);
        }
        return b;
    }
}
