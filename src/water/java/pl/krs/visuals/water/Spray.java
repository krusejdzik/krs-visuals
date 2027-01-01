package pl.krs.visuals.water;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.SceneCopy;
import pl.krs.visuals.render.Transforms;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Drops and bubbles as small pictures of glass, shaded in shaders/core/spray. One buffer per call, written anew in every frame. */
public final class Spray {
    private static final int MOST = 900, BYTES = 28;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/spray"))
            .withVertexShader(Identifier.of("krsvisuals", "core/spray"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/spray"))
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withSampler("Light").withSampler("SceneColor")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_LIGHT, VertexFormat.DrawMode.QUADS)
            .build();
    private static ByteBuffer buf;
    private static final GpuBuffer[] ring = new GpuBuffer[6];
    private static int frame, count;
    private static boolean drops;
    private static double cx, cy, cz;
    private static final Vector3f right = new Vector3f(), up = new Vector3f();
    private static final BlockPos.Mutable pos = new BlockPos.Mutable();

    private Spray() {}

    static void release() {
        for (int i = 0; i < ring.length; i++) {
            if (ring[i] != null) ring[i].close();
            ring[i] = null;
        }
        if (buf != null) MemoryUtil.memFree(buf);
        buf = null;
    }

    public static void begin(Render3D.Ctx ctx) {
        if (buf == null) buf = MemoryUtil.memAlloc(MOST * 4 * BYTES);
        buf.clear();
        count = 0;
        drops = false;
        cx = ctx.camera.x;
        cy = ctx.camera.y;
        cz = ctx.camera.z;
        right.set((float) ctx.camRight.x, (float) ctx.camRight.y, (float) ctx.camRight.z);
        up.set((float) ctx.camUp.x, (float) ctx.camUp.y, (float) ctx.camUp.z);
    }

    /** kind 0 = drop, 2 = bubble. */
    public static void put(int kind, double x, double y, double z, double vx, double vy, double vz, float size, float alpha, float seed) {
        float px = (float) (x - cx), py = (float) (y - cy), pz = (float) (z - cz), far = px * px + py * py + pz * pz;
        if (count >= MOST || far > 48 * 48 || far < 0.06f) return;
        // nothing right before the eyes
        alpha *= Math.min(1, (far - 0.06f) * (kind == 0 ? 0.9f : 3));
        float ax, ay, az, bx, by, bz;
        if (kind == 0) {
            // a flying drop is drawn out along its way
            float a = (float) (vx * right.x + vy * right.y + vz * right.z), b = (float) (vx * up.x + vy * up.y + vz * up.z), l = (float) Math.sqrt(a * a + b * b), k = 1 + Math.min(2.2f, l * 0.28f);
            float ca = l < 0.01f ? 0 : a / l, sa = l < 0.01f ? 1 : b / l;
            bx = (right.x * ca + up.x * sa) * size * k; by = (right.y * ca + up.y * sa) * size * k; bz = (right.z * ca + up.z * sa) * size * k;
            ax = (right.x * sa - up.x * ca) * size; ay = (right.y * sa - up.y * ca) * size; az = (right.z * sa - up.z * ca) * size;
        } else { ax = right.x * size; ay = right.y * size; az = right.z * size; bx = up.x * size; by = up.y * size; bz = up.z * size; }
        int light = WorldRenderer.getLightmapCoordinates(MinecraftClient.getInstance().world, pos.set(x, kind == 2 ? y : y + 0.3, z));
        int colour = (kind * 100) & 255 | (int) (seed * 40) % 256 << 8 | 255 << 16 | Math.round(alpha * 255) << 24;
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
            buf.putFloat(px + ax * u + bx * v).putFloat(py + ay * u + by * v).putFloat(pz + az * u + bz * v).putFloat(u).putFloat(v).putInt(colour)
                    .putShort((short) light).putShort((short) (light >>> 16));
        }
        count++;
        drops |= kind == 0;
    }

    public static void end(Render3D.Ctx ctx, Vector4f sun) {
        if (count == 0) return;
        int at = frame = (frame + 1) % ring.length;
        if (ring[at] == null) ring[at] = RenderSystem.getDevice().createBuffer(() -> "KRS spray", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, MOST * 4 * BYTES);
        buf.flip();
        // a drop shows what is behind it, the water too
        if (drops || !SceneCopy.ready()) SceneCopy.update(true, false);
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ring[at].slice(0, buf.remaining()), buf);
        var mc = MinecraftClient.getInstance();
        var transforms = Transforms.world(ctx.matrix(), sun);
        var shape = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        GpuBuffer index = shape.getIndexBuffer(count * 6);
        var target = mc.getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS spray",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.bindTexture("Light", mc.gameRenderer.getLightmapTextureManager().getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            SceneCopy.bindColor(pass);
            pass.setVertexBuffer(0, ring[at]);
            pass.setIndexBuffer(index, shape.getIndexType());
            pass.drawIndexed(0, 0, count * 6, 1);
        }
    }
}
