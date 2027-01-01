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
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/** The rings of the drops, drawn once per frame into a small picture that repeats over all puddles (shaders/core/ripples). */
public final class Ripples {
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
    private static long generated;
    private static float intensity;
    private static double time;

    private Ripples() {}

    public static void update(float rain) {
        // One clock shared by the two passes, even if the effects were enabled at different times.
        long now = ScreenPass.frameStart, elapsed = now - generated;
        boolean light = Bridges.STYLE.light();
        int size = light ? SIZE / 2 : SIZE;
        boolean paused = net.minecraft.client.MinecraftClient.getInstance().isPaused();
        if (picture != null && picture.textureWidth == size && (elapsed == 0 || rain == intensity
                && (paused || elapsed < (light ? 16_000_000L : 7_000_000L)))) return;
        if (!paused && generated != 0) time = (time + Math.min(0.1, elapsed / 1e9)) % 3600;
        generated = now;
        intensity = rain;
        if (picture == null) picture = new SimpleFramebuffer("KRS ripples", size, size, false);
        else if (picture.textureWidth != size) picture.resize(size, size);
        Noise.picture();
        var uniforms = Transforms.flat((float) time, rain, 0, 1, 0, 0);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS ripples", picture.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }

    static void trim(long now, boolean leaving) {
        if (picture != null && (leaving || now - generated > 5_000_000_000L)) {
            picture.delete();
            picture = null;
            generated = 0;
        }
    }

    /** Before the first drop it is a still picture. */
    public static void bind(RenderPass pass) {
        pass.bindTexture("Ripples", picture.getColorAttachmentView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR));
    }
}
