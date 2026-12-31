package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.util.ColorUtil;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Skies of the day (shaders/core/day_sky). Clouds are soft, so they are painted in half of the size and only then laid on the screen. */
public final class DaySky {
    private static final RenderPipeline PAINT = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/day_sky"))
            .withVertexShader(Identifier.of("krsvisuals", "core/living_sky"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/day_sky"))
            .withSampler("Noise")
            .withoutBlend()
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final RenderPipeline JOIN = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/day_join"))
            .withVertexShader(Identifier.of("krsvisuals", "core/day_join"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/day_join"))
            .withSampler("Small")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final RenderPipeline MIRROR = SkyMirror.pipeline("day_sky");
    private static Framebuffer small;

    private DaySky() {}

    private static Vector4f vec(int c, float w) { return new Vector4f(ColorUtil.red(c) / 255f, ColorUtil.green(c) / 255f, ColorUtil.blue(c) / 255f, w); }

    public static void draw(int mode, int a, int b, float strength, float time, Vector4f sun, int sky, float clouds, float brightness,
                            float rain, float storm, Framebuffer mirror) {
        var target = MinecraftClient.getInstance().getFramebuffer();
        int wide = Math.max(1, (target.textureWidth + 1) / 2), high = Math.max(1, (target.textureHeight + 1) / 2);
        if (small == null) small = new SimpleFramebuffer("KRS day sky", wide, high, false);
        else if (small.textureWidth != wide || small.textureHeight != high) small.resize(wide, high);
        Noise.picture();
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, vec(b, time));
        extra.setColumn(1, new Vector4f(0, 0, rain, storm));
        extra.setColumn(2, sun);
        extra.setColumn(3, vec(sky, 1));
        var uniforms = RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), vec(a, strength), new Vector3f(mode, clouds, brightness), extra);
        if (mirror != null) { SkyMirror.paint(MIRROR, uniforms); return; }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        // the box around the camera fills all of it, so nothing has to be cleared
        try (RenderPass pass = encoder.createRenderPass(() -> "KRS day sky", small.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PAINT);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            pass.setVertexBuffer(0, SkyDome.box());
            pass.draw(0, SkyDome.VERTICES);
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "KRS day sky join", target.getColorAttachmentView(), OptionalInt.empty(),
                target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(JOIN);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Small", small.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }
}
