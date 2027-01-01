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
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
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
    static final long IDLE = 5_000_000_000L;
    private static long colorUsed, depthUsed;

    private SceneCopy() {}

    /** The scene depth in half (0) or a quarter (1) of the width and height. The colour is free for use. */
    public static Framebuffer shrink(int which) {
        var scene = MinecraftClient.getInstance().getFramebuffer();
        int by = which == 0 ? 2 : 4, w = Math.max(1, scene.textureWidth / by), h = Math.max(1, scene.textureHeight / by);
        Framebuffer to = small(which).use(w, h, ScreenPass.frameStart);
        var uniforms = Transforms.flat(by, 0, 0, 0, 0, 0);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS small depth",
                to.getColorAttachmentView(), OptionalInt.of(0), to.getDepthAttachmentView(), OptionalDouble.of(1))) {
            pass.setPipeline(SMALL);
            pass.setUniform("DynamicTransforms", uniforms);
            bindScene(pass, scene, false);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
        return to;
    }

    private static ScreenTarget small(int which) { return which == 0 ? ScreenTarget.HALF : ScreenTarget.QUARTER; }

    public static void bindSmall(RenderPass pass, int which) { pass.bindTexture("SmallDepth", small(which).current().getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST)); }

    public static void update(boolean withColor) { update(withColor, true); }

    public static void update(boolean withColor, boolean withDepth) {
        Framebuffer f = MinecraftClient.getInstance().getFramebuffer();
        int w = f.textureWidth, h = f.textureHeight;
        var device = RenderSystem.getDevice();
        if (withColor) scratch(f);
        if (withDepth) depthUsed = ScreenPass.frameStart;
        if (withDepth && (depth == null || depth.getWidth(0) != w || depth.getHeight(0) != h || depth.getFormat() != f.getDepthAttachment().getFormat())) {
            if (depth != null) {
                depthView.close();
                depth.close();
            }
            depth = device.createTexture("KRS scene depth", USAGE, f.getDepthAttachment().getFormat(), w, h, 1, 1);
            depthView = device.createTextureView(depth);
        }
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        if (withColor) encoder.copyTextureToTexture(f.getColorAttachment(), color, 0, 0, 0, 0, 0, w, h);
        if (withDepth) encoder.copyTextureToTexture(f.getDepthAttachment(), depth, 0, 0, 0, 0, 0, w, h);
    }

    /** A separate output for a whole-screen pass, or a copy destination when only part is drawn. */
    static GpuTextureView scratch(Framebuffer f) {
        colorUsed = ScreenPass.frameStart;
        int w = f.textureWidth, h = f.textureHeight;
        var device = RenderSystem.getDevice();
        if (color == null || color.getWidth(0) != w || color.getHeight(0) != h || color.getFormat() != f.getColorAttachment().getFormat()) {
            if (color != null) {
                colorView.close();
                color.close();
            }
            color = device.createTexture("KRS scene colour", USAGE, f.getColorAttachment().getFormat(), w, h, 1, 1);
            colorView = device.createTextureView(color);
        }
        return colorView;
    }

    /** At 4K the two full-size scratch images alone hold about 63 MiB. */
    static void trim(long now, boolean leaving) {
        if (color != null && (leaving || now - colorUsed > IDLE)) {
            colorView.close();
            color.close();
            colorView = null;
            color = null;
        }
        if (depth != null && (leaving || now - depthUsed > IDLE)) {
            depthView.close();
            depth.close();
            depthView = null;
            depth = null;
        }
        ScreenTarget.trim(now, leaving);
    }

    /** Only when these attachments are NOT written or attached in the current pass. */
    static void bindScene(RenderPass pass, Framebuffer scene, boolean withColor) {
        var samplers = RenderSystem.getSamplerCache();
        if (withColor) pass.bindTexture("SceneColor", scene.getColorAttachmentView(), samplers.get(FilterMode.LINEAR));
        pass.bindTexture("SceneDepth", scene.getDepthAttachmentView(), samplers.get(FilterMode.NEAREST));
    }

    public static void bind(RenderPass pass, boolean withColor) {
        if (withColor) bindColor(pass);
        bindFullDepth(pass, "SceneDepth");
    }

    public static void bindFullDepth(RenderPass pass, String name) {
        pass.bindTexture(name, depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
    }

    public static boolean ready() { return color != null; }

    public static void bindColor(RenderPass pass) { bindColor(pass, "SceneColor"); }

    public static void bindColor(RenderPass pass, String name) {
        pass.bindTexture(name, colorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
    }
}
