package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.effect.Rain;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Random;

/** Thin, half transparent rain in place of the vanilla blue streaks. The drops move entirely in shaders/core/rain. */
public final class RainDrops {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/rain");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/rain"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("Heights")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final int COUNT = 9000, MAP = 64;
    private static final int[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}};

    private static GpuBuffer mesh;
    private static NativeImageBackedTexture heights;
    private static BlockPos origin = BlockPos.ORIGIN;

    private RainDrops() {}

    /** Records how high the ground or a roof is in every column, so no drop falls through it. */
    public static void survey(ClientWorld world, Vec3d camera) {
        if (heights == null) heights = new NativeImageBackedTexture("krsvisuals rain heights", MAP, MAP, true);
        origin = BlockPos.ofFloored(camera);
        NativeImage img = heights.getImage();
        GroundMap map = GroundMap.of(world);
        for (int z = 0; z < MAP; z++) for (int x = 0; x < MAP; x++) {
            int wx = origin.getX() - MAP / 2 + x, wz = origin.getZ() - MAP / 2 + z;
            int y = map.height(world, wx, wz);
            boolean rains = world.getChunkManager().isChunkLoaded(wx >> 4, wz >> 4) && Rain.kind(map.kind(world, wx, wz)) == Biome.Precipitation.RAIN;
            int h = Math.max(0, Math.min(255, y - origin.getY() + 128));
            img.setColorArgb(x, z, 0xFF000000 | h << 16 | (rains ? 0xFF00 : 0));
        }
        heights.upload();
    }

    public static void draw(Render3D.Ctx ctx, Vector3f color, float strength, float amount, float time) {
        if (heights == null || strength <= 0.01f) return;
        if (mesh == null) mesh = RenderSystem.getDevice().createBuffer(() -> "KRS rain", GpuBuffer.USAGE_VERTEX, build());
        Vec3d c = ctx.camera;
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, new Vector4f((float) (c.x - origin.getX()), (float) (c.y - origin.getY()), (float) (c.z - origin.getZ()), time % 300f));
        extra.setColumn(1, new Vector4f(wrap(c.x), wrap(c.y), wrap(c.z), 0));
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(ctx.matrix()),
                new Vector4f(color, strength), new Vector3f(), extra);
        var target = MinecraftClient.getInstance().getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS rain",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.bindTexture("Heights", heights.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setVertexBuffer(0, mesh);
            pass.draw(0, Math.round(COUNT * Math.min(1f, amount)) * 6);
        }
    }

    private static float wrap(double v) { return (float) (v - Math.floor(v / 60) * 60); }

    private static ByteBuffer build() {
        Random r = new Random(7);
        ByteBuffer buf = org.lwjgl.BufferUtils.createByteBuffer(COUNT * 6 * 16);
        for (int i = 0; i < COUNT; i++) {
            float x = r.nextFloat(), y = r.nextFloat(), z = r.nextFloat();
            byte kind = (byte) (i % 9 == 0 ? 0 : 255), rnd = (byte) r.nextInt(256);
            for (int[] c : CORNERS)
                buf.putFloat(x).putFloat(y).putFloat(z).put((byte) (c[0] * 255)).put((byte) (c[1] * 255)).put(rnd).put(kind);
        }
        return buf.flip();
    }
}
