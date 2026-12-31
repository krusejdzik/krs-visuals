package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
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

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Copy of what has been drawn so far, for shaders that need to look at the scene while drawing over it. */
public final class SceneCopy {
    private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
    private static GpuTexture color, depth;
    private static GpuTextureView colorView, depthView;

    private static final RenderPipeline SMALL = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/small_depth"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/small_depth"))
            .withSampler("SceneDepth")
            .withoutBlend()
            .withColorWrite(false)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final Framebuffer[] small = new Framebuffer[2];

    private SceneCopy() {}

    /** After {@link #update}: the depth in a half (0) or a quarter (1) of the width and height, see shaders/core/small_depth. The colour of it is free for use. */
    public static Framebuffer shrink(int which) {
        int by = which == 0 ? 2 : 4, w = Math.max(1, depth.getWidth(0) / by), h = Math.max(1, depth.getHeight(0) / by);
        Framebuffer to = small[which];
        if (to == null) to = small[which] = new SimpleFramebuffer("KRS small depth", w, h, true);
        else if (to.textureWidth != w || to.textureHeight != h) to.resize(w, h);
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(by, 0, 0, 0), new Vector3f(), new Matrix4f());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS small depth",
                to.getColorAttachmentView(), OptionalInt.of(0), to.getDepthAttachmentView(), OptionalDouble.of(1))) {
            pass.setPipeline(SMALL);
            pass.setUniform("DynamicTransforms", uniforms);
            bind(pass, false);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
        return to;
    }

    public static void bindSmall(RenderPass pass, int which) { pass.bindTexture("SmallDepth", small[which].getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST)); }

    public static void update(boolean withColor) { update(withColor, true); }

    static void update(boolean withColor, boolean withDepth) {
        Framebuffer f = MinecraftClient.getInstance().getFramebuffer();
        int w = f.textureWidth, h = f.textureHeight;
        if (depth == null || depth.getWidth(0) != w || depth.getHeight(0) != h) {
            if (depth != null) {
                colorView.close();
                depthView.close();
                color.close();
                depth.close();
            }
            var device = RenderSystem.getDevice();
            color = device.createTexture("KRS scene colour", USAGE, f.getColorAttachment().getFormat(), w, h, 1, 1);
            depth = device.createTexture("KRS scene depth", USAGE, f.getDepthAttachment().getFormat(), w, h, 1, 1);
            colorView = device.createTextureView(color);
            depthView = device.createTextureView(depth);
        }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        if (withColor) encoder.copyTextureToTexture(f.getColorAttachment(), color, 0, 0, 0, 0, 0, w, h);
        if (withDepth) encoder.copyTextureToTexture(f.getDepthAttachment(), depth, 0, 0, 0, 0, 0, w, h);
    }

    public static void bind(RenderPass pass, boolean withColor) {
        var samplers = RenderSystem.getSamplerCache();
        if (withColor) bindColor(pass);
        pass.bindTexture("SceneDepth", depthView, samplers.get(FilterMode.NEAREST));
    }

    static boolean ready() { return color != null; }

    static void bindColor(RenderPass pass) { pass.bindTexture("SceneColor", colorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)); }
}
