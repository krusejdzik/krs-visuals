package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.util.ColorUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** A box around the camera whose shader (shaders/core/living_sky) paints the animated sky. */
public final class SkyDome {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/living_sky");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/living_sky"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("Noise")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final RenderPipeline MIRROR = SkyMirror.pipeline("living_sky");
    static final int VERTICES = 36;
    private static GpuBuffer box;

    private SkyDome() {}

    public static void draw(int mode, int a, int b, float strength, float time, float day, float brightness, float stars, boolean meteors, Vector4f sun,
                            int base, float rain, float storm, Framebuffer mirror) {
        Noise.picture();
        // the standard transform block has room for every parameter, see the shader
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, new Vector4f(ColorUtil.red(b) / 255f, ColorUtil.green(b) / 255f, ColorUtil.blue(b) / 255f, time));
        extra.setColumn(1, new Vector4f(day, brightness, rain, storm));
        extra.setColumn(2, sun);
        extra.setColumn(3, new Vector4f(ColorUtil.red(base) / 255f, ColorUtil.green(base) / 255f, ColorUtil.blue(base) / 255f, 1));
        var uniforms = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(),
                new Vector4f(ColorUtil.red(a) / 255f, ColorUtil.green(a) / 255f, ColorUtil.blue(a) / 255f, strength),
                new Vector3f(mode, stars, meteors ? 1 : 0), extra);
        if (mirror != null) { SkyMirror.paint(MIRROR, uniforms); return; }
        var target = MinecraftClient.getInstance().getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS living sky",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            pass.setVertexBuffer(0, box());
            pass.draw(0, VERTICES);
        }
    }

    static GpuBuffer box() {
        if (box == null) box = RenderSystem.getDevice().createBuffer(() -> "KRS box", GpuBuffer.USAGE_VERTEX, vertices());
        return box;
    }

    private static ByteBuffer vertices() {
        ByteBuffer buf = BufferUtils.createByteBuffer(VERTICES * 12);
        int[][] quad = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int[] q : quad) {
            float[] p = new float[3];
            p[axis] = side * 50f;
            p[(axis + 1) % 3] = q[0] * 50f;
            p[(axis + 2) % 3] = q[1] * 50f;
            buf.putFloat(p[0]).putFloat(p[1]).putFloat(p[2]);
        }
        return buf.flip();
    }
}
