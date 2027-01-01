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

/** Submit the whole sight once. The outline still precedes every fill, even at intersections. */
public final class CrosshairBars implements SimpleGuiElementRenderState {
    private final Matrix3x2f center, bar = new Matrix3x2f();
    private final QuadBuffers.Batch fill, outline;
    private final ScreenRect scissor;
    private final TextureSetup texture;
    private final boolean negative;
    private final int color;
    private final float scale;
    private final double turn, least;
    private float left = Float.POSITIVE_INFINITY, top = Float.POSITIVE_INFINITY;
    private float right = Float.NEGATIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
    private ScreenRect bounds;
    private int count;

    public CrosshairBars(DrawContext ctx, double x, double y, double scale, double turn, int color, boolean border, Identifier invert) {
        this.color = color;
        this.turn = turn;
        this.scale = (float) scale / 32;
        var mc = MinecraftClient.getInstance();
        least = 0.5 / (mc.getWindow().getScaleFactor() * scale);
        negative = invert != null;
        if (negative) {
            var t = mc.getTextureManager().getTexture(invert);
            texture = TextureSetup.of(t.getGlTextureView(), t.getSampler());
        } else texture = TextureSetup.empty();
        center = new Matrix3x2f(ctx.getMatrices()).translate((float) x, (float) y);
        scissor = ctx.scissorStack.peekLast();
        var pool = ((QuadBuffers.Owner) ctx.state).krs$buffers();
        fill = pool.take();
        outline = border && !negative ? pool.take() : null;
    }

    public void add(double x0, double y0, double x1, double y1, double angle) {
        center.rotate((float) Math.toRadians(turn + angle), bar).scale(scale, scale);
        double x = (x0 + x1) / 2, y = (y0 + y1) / 2;
        double w = Math.max(least, (x1 - x0) / 2), h = Math.max(least, (y1 - y0) / 2);
        if (outline != null) rect(outline, x, y, w + 0.75, h + 0.75);
        rect(fill, x, y, w, h);
        count++;
    }

    private void rect(QuadBuffers.Batch data, double x, double y, double w, double h) {
        if (count * 8 == data.at.length) data.grow();
        int i = count * 8;
        float x0 = Math.round((x - w) * 32), y0 = Math.round((y - h) * 32);
        float x1 = Math.round((x + w) * 32), y1 = Math.round((y + h) * 32);
        point(data.at, i, x0, y0);
        point(data.at, i + 2, x0, y1);
        point(data.at, i + 4, x1, y1);
        point(data.at, i + 6, x1, y0);
    }

    private void point(float[] data, int i, float x, float y) {
        float u = data[i] = bar.m00 * x + bar.m10 * y + bar.m20;
        float v = data[i + 1] = bar.m01 * x + bar.m11 * y + bar.m21;
        left = Math.min(left, u); right = Math.max(right, u);
        top = Math.min(top, v); bottom = Math.max(bottom, v);
    }

    public void submit(DrawContext ctx) {
        if (count == 0) return;
        int x = (int) Math.floor(left), y = (int) Math.floor(top);
        bounds = new ScreenRect(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y);
        if (scissor != null) bounds = scissor.intersection(bounds);
        if (bounds != null) ctx.state.addSimpleElement(this);
    }

    @Override public void setupVertices(VertexConsumer vc) {
        if (outline != null) emit(vc, outline.at, (int) ((color >>> 24) * 0.72) << 24);
        emit(vc, fill.at, color);
    }

    private void emit(VertexConsumer vc, float[] data, int argb) {
        for (int i = 0; i < count * 8; i += 2) {
            vc.vertex(data[i], data[i + 1], 0);
            if (negative) vc.texture((i & 4) == 0 ? 0f : 1f, (i & 6) == 2 || (i & 6) == 4 ? 1f : 0f);
            vc.color(argb);
        }
    }

    @Override public RenderPipeline pipeline() { return negative ? RenderPipelines.CROSSHAIR : RenderPipelines.GUI; }
    @Override public TextureSetup textureSetup() { return texture; }
    @Override public ScreenRect scissorArea() { return scissor; }
    @Override public ScreenRect bounds() { return bounds; }
}
