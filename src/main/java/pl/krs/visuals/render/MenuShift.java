package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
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
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.JoinShow;
import pl.krs.visuals.gui.TitleMenu;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Going from one menu to another outside a world: the last picture of the old menu stays for a third of a second over the new one, which already works.
 * Deeper into the menus it flies past the viewer, on the way back it falls away.
 */
public final class MenuShift {
    private enum Way { IN, OUT, STAY }

    private static final double TIME = 0.36;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms()).withLocation(Identifier.of("krsvisuals", "pipeline/menu_shift"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen")).withFragmentShader(Identifier.of("krsvisuals", "core/menu_shift")).withSampler("Scene")
            .withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();

    private static GpuTexture old;
    private static GpuTextureView view;
    private static long from;
    private static boolean running;
    private static Way way = Way.STAY;
    private static float x = 0.5f, y = 0.5f;

    private MenuShift() {}

    private static int depth(Screen s) { return s instanceof TitleMenu ? 0 : 1; }

    /** Called before the screen changes, while the frame buffer still holds the last picture. */
    public static void leave(Screen a, Screen b) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (a == null || b == null || a == b || mc.world != null || mc.getOverlay() != null || !GameMenu.shifts() || !RenderSystem.isOnRenderThread() || JoinShow.covers(a)) return;
        way = JoinShow.covers(b) || a instanceof GameOptionsScreen && b instanceof GameOptionsScreen ? Way.STAY : depth(b) < depth(a) ? Way.OUT : Way.IN;
        Framebuffer f = mc.getFramebuffer();
        int w = f.textureWidth, h = f.textureHeight;
        if (old == null || old.getWidth(0) != w || old.getHeight(0) != h) {
            drop();
            old = RenderSystem.getDevice().createTexture("KRS old menu", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, f.getColorAttachment().getFormat(), w, h, 1, 1);
            view = RenderSystem.getDevice().createTextureView(old);
        }
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(f.getColorAttachment(), old, 0, 0, 0, 0, 0, w, h);
        var win = mc.getWindow();
        // it grows out of the place that was pressed, but never quite from a corner
        x = 0.5f + 0.6f * (float) (Math.clamp(mc.mouse.getX() / Math.max(1, win.getWidth()), 0, 1) - 0.5);
        y = 0.5f - 0.6f * (float) (Math.clamp(mc.mouse.getY() / Math.max(1, win.getHeight()), 0, 1) - 0.5);
        from = System.nanoTime();
        running = true;
        if (way != Way.STAY) MenuScene.kick();
    }

    private static void drop() {
        if (view != null) view.close();
        if (old != null) old.close();
        view = null;
        old = null;
    }

    /** After everything of the frame has been drawn. */
    public static void draw() {
        if (!running) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        double t = (System.nanoTime() - from) / 1e9 / TIME;
        Framebuffer to = mc.getFramebuffer();
        if (t >= 1 || mc.world != null || old == null || old.getWidth(0) != to.textureWidth || old.getHeight(0) != to.textureHeight) { running = false; drop(); return; }
        float k = (float) (1 - Math.pow(1 - t, 3)), there = (float) Math.pow(1 - t, way == Way.STAY ? 1.4 : 2.3), size = way == Way.IN ? 1 + 0.34f * k : way == Way.OUT ? 1 - 0.16f * k : 1, blur = way == Way.IN ? 0.10f * k : way == Way.OUT ? -0.05f * k : 0;
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(there, size, blur, 0), new Vector3f(x, y, 0), new Matrix4f());
        try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS old menu", to.getColorAttachmentView(), OptionalInt.empty(), to.getDepthAttachmentView(), OptionalDouble.empty())) {
            p.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(p);
            p.setUniform("DynamicTransforms", uniforms);
            p.bindTexture("Scene", view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            p.setVertexBuffer(0, ScreenPass.triangle());
            p.draw(0, 3);
        }
    }
}
