package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/** The picture behind the panel, blurred: an eighth of its width and height, softened across and then down. Only the parts under the panels are shown. */
public final class Glass {
    private static final int BY = 8;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms()).withLocation(Identifier.of("krsvisuals", "pipeline/glass"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen")).withFragmentShader(Identifier.of("krsvisuals", "core/glass")).withSampler("Scene")
            .withoutBlend().withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    private static Framebuffer one, two;

    private Glass() {}

    /** Takes what has been drawn so far in this frame. */
    public static void update() {
        Framebuffer from = MinecraftClient.getInstance().getFramebuffer();
        int w = Math.max(1, from.textureWidth / BY), h = Math.max(1, from.textureHeight / BY);
        if (one == null) {
            one = new SimpleFramebuffer("KRS glass 1", w, h, false);
            two = new SimpleFramebuffer("KRS glass 2", w, h, false);
        } else if (one.textureWidth != w || one.textureHeight != h) {
            one.resize(w, h);
            two.resize(w, h);
        }
        pass(from, one, 1f / from.textureWidth, 1f / from.textureHeight, 0);
        pass(one, two, 1f / w, 0, 1);
        pass(two, one, 0, 1f / h, 1);
    }

    private static void pass(Framebuffer from, Framebuffer to, float dx, float dy, float mode) {
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(dx, dy, mode, 0), new Vector3f(), new Matrix4f());
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS glass", to.getColorAttachmentView(), OptionalInt.empty())) {
            p.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(p);
            p.setUniform("DynamicTransforms", uniforms);
            p.bindTexture("Scene", from.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            p.setVertexBuffer(0, ScreenPass.triangle());
            p.draw(0, 3);
        }
    }

    public static GpuTextureView view() { return one.getColorAttachmentView(); }
    public static GpuSampler sampler() { return RenderSystem.getSamplerCache().get(FilterMode.LINEAR); }
}
