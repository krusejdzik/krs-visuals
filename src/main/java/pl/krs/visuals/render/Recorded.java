package pl.krs.visuals.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.mixin.BufferBuilderAccessor;

import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A drawing kept as finished corners, so that it can be shown again a moment later without working it out anew.
 * It moves and turns with its owner between two recordings. Render thread only.
 */
public final class Recorded implements VertexConsumerProvider {
    private final Map<RenderLayer, Corners> layers = new LinkedHashMap<>();
    private double x, y, z, yaw;

    /** Empties the drawing; what is written next belongs to an owner standing here, turned this way (radians). */
    public Recorded begin(Vec3d camera, Vec3d owner, double yaw) {
        x = owner.x - camera.x; y = owner.y - camera.y; z = owner.z - camera.z;
        this.yaw = yaw;
        for (Corners c : layers.values()) c.n = 0;
        return this;
    }

    private static final boolean LITTLE = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

    private static byte small(float v) { return (byte) ((int) (Math.max(-1, Math.min(1, v)) * 127) & 255); }

    private RenderLayer layer1, layer2;
    private Corners corners1, corners2;

    /** The two layers of light take turns at every face, so the last two are remembered. */
    @Override
    public VertexConsumer getBuffer(RenderLayer layer) {
        if (layer == layer1) return corners1;
        if (layer == layer2) return corners2;
        layer2 = layer1; corners2 = corners1;
        layer1 = layer;
        return corners1 = layers.computeIfAbsent(layer, k -> new Corners());
    }

    public java.util.Set<RenderLayer> layers() { return layers.keySet(); }

    /** Shows one layer where the owner is now. */
    public void draw(RenderLayer layer, VertexConsumer to, Vec3d camera, Vec3d owner, double turned) {
        Corners c = layers.get(layer);
        if (c == null || c.n == 0) return;
        // the game turns bodies clockwise seen from above
        float a = (float) (turned - yaw), cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        float ox = (float) x, oy = (float) y, oz = (float) z, tx = (float) (owner.x - camera.x), ty = (float) (owner.y - camera.y), tz = (float) (owner.z - camera.z);
        float[] f = c.f;
        int[] w = c.w;
        if (to instanceof BufferBuilderAccessor b && LITTLE && b.krs$mode() == VertexFormat.DrawMode.QUADS && b.krs$format() == (c.full ? VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL : VertexFormats.POSITION_COLOR)) {
            // the same bytes the game would write, without its questions at every corner; other mods may change the format, then the long way below is taken
            int size = b.krs$format().getVertexSize();
            b.krs$check();
            b.krs$end();
            long at = b.krs$allocator().allocate(c.n * size);
            for (int i = 0, p = 0, q = 0; i < c.n; i++, p += 8, q += 3, at += size) {
                float dx = f[p] - ox, dz = f[p + 2] - oz;
                MemoryUtil.memPutFloat(at, dx * cos - dz * sin + tx);
                MemoryUtil.memPutFloat(at + 4, f[p + 1] - oy + ty);
                MemoryUtil.memPutFloat(at + 8, dx * sin + dz * cos + tz);
                int k = w[q];
                MemoryUtil.memPutInt(at + 12, k & 0xFF00FF00 | k >> 16 & 0xFF | (k & 0xFF) << 16);
                if (!c.full) continue;
                MemoryUtil.memPutFloat(at + 16, f[p + 3]);
                MemoryUtil.memPutFloat(at + 20, f[p + 4]);
                MemoryUtil.memPutInt(at + 24, w[q + 1]);
                MemoryUtil.memPutInt(at + 28, w[q + 2]);
                MemoryUtil.memPutByte(at + 32, small(f[p + 5]));
                MemoryUtil.memPutByte(at + 33, small(f[p + 6]));
                MemoryUtil.memPutByte(at + 34, small(f[p + 7]));
            }
            b.krs$last(at - size);
            b.krs$count(b.krs$count() + c.n);
            return;
        }
        for (int i = 0, p = 0, q = 0; i < c.n; i++, p += 8, q += 3) {
            float dx = f[p] - ox, dz = f[p + 2] - oz, px = dx * cos - dz * sin + tx, py = f[p + 1] - oy + ty, pz = dx * sin + dz * cos + tz;
            if (c.full) to.vertex(px, py, pz, w[q], f[p + 3], f[p + 4], w[q + 1], w[q + 2], f[p + 5], f[p + 6], f[p + 7]);
            else to.vertex(px, py, pz).color(w[q]);
        }
    }

    /** Eight numbers (place, picture, normal) and three words (colour, overlay, light) per corner. */
    private static final class Corners implements VertexConsumer {
        private float[] f = new float[8 * 256];
        private int[] w = new int[3 * 256];
        private int n;
        /** Whether this layer has more than places and colours. */
        private boolean full;

        private void next() {
            if (++n * 8 <= f.length) return;
            f = Arrays.copyOf(f, f.length * 2);
            w = Arrays.copyOf(w, w.length * 2);
        }

        @Override public void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            next();
            full = true;
            int p = (n - 1) * 8, q = (n - 1) * 3;
            f[p] = x; f[p + 1] = y; f[p + 2] = z; f[p + 3] = u; f[p + 4] = v; f[p + 5] = nx; f[p + 6] = ny; f[p + 7] = nz;
            w[q] = color; w[q + 1] = overlay; w[q + 2] = light;
        }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            next();
            int p = (n - 1) * 8;
            f[p] = x; f[p + 1] = y; f[p + 2] = z;
            return this;
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) { return color(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer color(int argb) { w[(n - 1) * 3] = argb; return this; }
        @Override public VertexConsumer texture(float u, float v) { full = true; f[(n - 1) * 8 + 3] = u; f[(n - 1) * 8 + 4] = v; return this; }
        @Override public VertexConsumer overlay(int u, int v) { w[(n - 1) * 3 + 1] = u & 0xFFFF | v << 16; return this; }
        @Override public VertexConsumer light(int u, int v) { w[(n - 1) * 3 + 2] = u & 0xFFFF | v << 16; return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { int p = (n - 1) * 8; f[p + 5] = x; f[p + 6] = y; f[p + 7] = z; return this; }
        @Override public VertexConsumer lineWidth(float width) { return this; }
    }
}
