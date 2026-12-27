package pl.krs.visuals.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;

import java.util.Arrays;

/**
 * Many rectangles of one picture (or of none) handed to the game as a single shape. The game compares every shape with all
 * the earlier ones to find its layer, so a bar built of a hundred pieces costs far more than its picture is worth.
 */
final class Quads implements SimpleGuiElementRenderState {
    final Identifier picture;
    private final RenderPipeline pipeline;
    private final TextureSetup texture;
    private final Matrix3x2f pose;
    private final ScreenRect scissor;
    private ScreenRect bounds;
    /** Eight numbers each: corners on the screen, corners in the picture. */
    private float[] at = new float[8 * 8];
    /** Two each: the colour of the upper and of the lower edge. */
    private int[] tint = new int[2 * 8];
    private int n;
    private int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;

    Quads(DrawContext ctx, Identifier picture) {
        this.picture = picture;
        if (picture == null) {
            pipeline = RenderPipelines.GUI;
            texture = TextureSetup.empty();
        } else {
            var t = MinecraftClient.getInstance().getTextureManager().getTexture(picture);
            pipeline = RenderPipelines.GUI_TEXTURED;
            texture = TextureSetup.of(t.getGlTextureView(), t.getSampler());
        }
        pose = new Matrix3x2f(ctx.getMatrices());
        scissor = ctx.scissorStack.peekLast();
    }

    /** Parts of a picture that is not one of the registered ones. */
    Quads(DrawContext ctx, com.mojang.blaze3d.textures.GpuTextureView view, net.minecraft.client.gl.GpuSampler sampler) {
        picture = Identifier.of("krsvisuals", "live");
        pipeline = RenderPipelines.GUI_TEXTURED;
        texture = TextureSetup.of(view, sampler);
        pose = new Matrix3x2f(ctx.getMatrices());
        scissor = ctx.scissorStack.peekLast();
    }

    void add(int x1, int y1, int x2, int y2, float u1, float v1, float u2, float v2, int upper, int lower) {
        if (x2 <= x1 || y2 <= y1 || (upper | lower) >>> 24 == 0) return;
        if (n * 2 == tint.length) {
            at = Arrays.copyOf(at, at.length * 2);
            tint = Arrays.copyOf(tint, tint.length * 2);
        }
        int i = n * 8;
        at[i] = x1; at[i + 1] = y1; at[i + 2] = x2; at[i + 3] = y2;
        at[i + 4] = u1; at[i + 5] = v1; at[i + 6] = u2; at[i + 7] = v2;
        tint[n * 2] = upper;
        tint[n * 2 + 1] = lower;
        n++;
        left = Math.min(left, x1); top = Math.min(top, y1); right = Math.max(right, x2); bottom = Math.max(bottom, y2);
    }

    void submit(DrawContext ctx) {
        if (n == 0) return;
        ScreenRect all = new ScreenRect(left, top, right - left, bottom - top).transformEachVertex(pose);
        bounds = scissor == null ? all : scissor.intersection(all);
        ctx.state.addSimpleElement(this);
    }

    @Override
    public void setupVertices(VertexConsumer vc) {
        for (int k = 0; k < n; k++) {
            int i = k * 8, a = tint[k * 2], b = tint[k * 2 + 1];
            corner(vc, at[i], at[i + 1], at[i + 4], at[i + 5], a);
            corner(vc, at[i], at[i + 3], at[i + 4], at[i + 7], b);
            corner(vc, at[i + 2], at[i + 3], at[i + 6], at[i + 7], b);
            corner(vc, at[i + 2], at[i + 1], at[i + 6], at[i + 5], a);
        }
    }

    private void corner(VertexConsumer vc, float x, float y, float u, float v, int color) {
        vc.vertex(pose.m00 * x + pose.m10 * y + pose.m20, pose.m01 * x + pose.m11 * y + pose.m21, 0);
        if (picture != null) vc.texture(u, v);
        vc.color(color);
    }

    @Override public RenderPipeline pipeline() { return pipeline; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRect scissorArea() { return scissor; }
    @Override public ScreenRect bounds() { return bounds; }
}
