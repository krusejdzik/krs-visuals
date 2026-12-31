package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/** The rings of the drops, drawn once per frame into a small picture that repeats over all puddles (shaders/core/ripples). */
final class Ripples {
    private static final int SIZE = 512;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/ripples"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/ripples"))
            .withSampler("Noise")
            .withoutBlend()
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static Framebuffer picture;

    private Ripples() {}

    private static long updatedAt;

    /** Puddles and open water share the picture; the first one in a frame draws it. */
    static void update(float time, float rain) {
        long now = System.nanoTime();
        if (picture != null && now - updatedAt < 1_000_000L) return;
        updatedAt = now;
        if (picture == null) picture = new SimpleFramebuffer("KRS ripples", SIZE, SIZE, false);
        Noise.picture();
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(time, rain, 0, 1), new Vector3f(), new Matrix4f());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS ripples", picture.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }

    /** Before the first drop it is a still picture. */
    static void bind(RenderPass pass) {
        pass.bindTexture("Ripples", picture.getColorAttachmentView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR));
    }
}
