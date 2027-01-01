package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Fonts;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drawing toolkit for the settings screen and the toasts.
 *
 * <p>All coordinates are floats in GUI pixels. With GUI scale F &gt;= 2 the matrix is scaled by 1/F so that one
 * "fine" unit equals one framebuffer pixel; every shape is snapped to that grid. Rounded corners, circles and
 * icons are small anti-aliased white textures (generated once per size, 4x4 supersampling) that are tinted at
 * draw time, so a rounded rectangle costs 3 fills + 4 textured quads instead of hundreds of scanline fills.
 * Text is drawn with the Poppins {@link Fonts} styles, without shadow, at the vanilla text size times a scale.
 */
final class Gfx {
    enum Weight { MEDIUM, SEMIBOLD }

    enum Icon { SEARCH, CLOSE, CHEVRON_DOWN, CHEVRON_UP, PERSON, TARGET, GLOBE, MONITOR, LAYERS, MOVE, PANELS, PLAY, PAUSE, NEXT, BACK, SHUFFLE, REPEAT, VOLUME, NOTE, FOLDER, PLUS, GEAR, KEYBOARD, CHAT, EYE, BOX, POWER, REFRESH, EDIT, TRASH, SPARK, SIGNAL, CHEVRON_RIGHT, CHEVRON_LEFT, CHECK, UNDO, REDO, SIDEBAR }

    static final int TL = 1, TR = 2, BL = 4, BR = 8, ALL = 15;

    private static final int MAX_R = 96;
    private static final Map<Integer, Identifier> DISCS = new HashMap<>();
    private static final Map<Long, Identifier> ICONS = new HashMap<>();
    private static boolean texturesBroken;

    final DrawContext ctx;
    final TextRenderer tr;
    /** Framebuffer pixels per GUI pixel. */
    final int F;

    private float alpha = 1f;
    /** The whole panel may be scaled around a point while it opens and closes. */
    private float zoom = 1f, zoomX, zoomY;
    private final ArrayDeque<int[]> clips = new ArrayDeque<>();

    Gfx(DrawContext ctx, TextRenderer tr) {
        this.ctx = ctx;
        this.tr = tr;
        this.F = Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    // ------------------------------------------------------------------ frame

    void begin() {
        if (F > 1) {
            Matrix3x2fStack m = ctx.getMatrices();
            m.pushMatrix();
            m.scale(1f / F, 1f / F);
        }
    }

    void end() {
        if (F > 1) ctx.getMatrices().popMatrix();
    }

    void beginZoom(float k, float x, float y) {
        zoom = k;
        zoomX = x;
        zoomY = y;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(k, k);
        ctx.getMatrices().translate(-x, -y);
    }

    void endZoom() {
        zoom = 1f;
        ctx.getMatrices().popMatrix();
    }

    float alpha() { return alpha; }

    void setAlpha(float a) { this.alpha = Math.max(0f, Math.min(1f, a)); }

    private int ma(int c) {
        if (alpha >= 0.999f) return c;
        int a = Math.round((c >>> 24) * alpha);
        return (c & 0x00FFFFFF) | (a << 24);
    }

    /** One framebuffer pixel in GUI units (hairline thickness: 2 px from GUI scale 3 up). */
    float hair() { return (F >= 3 ? 2 : 1) / (float) F; }

    private int p(float v) { return Math.round(v * F); }

    /** The blurred game seen through a rounded rectangle; row after row of pixels at the corners, whose steps the edge drawn over them hides. */
    void glass(float x, float y, float w, float h, float r) {
        var win = MinecraftClient.getInstance().getWindow();
        float W = win.getFramebufferWidth(), H = win.getFramebufferHeight();
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h), pr = Math.round(r * F), white = ma(0xFFFFFFFF);
        Quads q = new Quads(ctx, pl.krs.visuals.render.Glass.view(), pl.krs.visuals.render.Glass.sampler());
        q.add(x1, y1 + pr, x2, y2 - pr, x1 / W, 1 - (y1 + pr) / H, x2 / W, 1 - (y2 - pr) / H, white, white);
        for (int i = 0; i < pr; i++) {
            int in = (int) Math.ceil(pr - Math.sqrt(pr * pr - (pr - i - 0.5) * (pr - i - 0.5)));
            float u1 = (x1 + in) / W, u2 = (x2 - in) / W;
            q.add(x1 + in, y1 + i, x2 - in, y1 + i + 1, u1, 1 - (y1 + i) / H, u2, 1 - (y1 + i + 1) / H, white, white);
            q.add(x1 + in, y2 - i - 1, x2 - in, y2 - i, u1, 1 - (y2 - i - 1) / H, u2, 1 - (y2 - i) / H, white, white);
        }
        q.submit(ctx);
    }

    // ------------------------------------------------------------------ clipping

    /** Scissor in GUI pixels (snapped outwards). Matches {@link #popClip()}. */
    void pushClip(float x, float y, float w, float h) {
        int x1 = (int) Math.floor(x), y1 = (int) Math.floor(y);
        int x2 = (int) Math.ceil(x + w), y2 = (int) Math.ceil(y + h);
        int[] top = clips.peek();
        if (top != null) {
            x1 = Math.max(x1, top[0]);
            y1 = Math.max(y1, top[1]);
            x2 = Math.min(x2, top[2]);
            y2 = Math.min(y2, top[3]);
        }
        if (x2 < x1) x2 = x1;
        if (y2 < y1) y2 = y1;
        // DrawContext.enableScissor transforms the rectangle by the current matrix and floors the result,
        // which would shift edges by one pixel under our 1/F scale. Apply it with an identity matrix instead
        // (the screen's base matrix is the identity).
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.identity();
        ctx.enableScissor((int) Math.floor(zoomX + (x1 - zoomX) * zoom), (int) Math.floor(zoomY + (y1 - zoomY) * zoom),
                (int) Math.ceil(zoomX + (x2 - zoomX) * zoom), (int) Math.ceil(zoomY + (y2 - zoomY) * zoom));
        m.popMatrix();
        clips.push(new int[]{x1, y1, x2, y2});
    }

    void popClip() {
        ctx.disableScissor();
        clips.pop();
    }

    /** Current clip as {x1, y1, x2, y2} in GUI pixels, or null. */
    int[] clip() { return clips.peek(); }

    // ------------------------------------------------------------------ rectangles

    void rect(float x, float y, float w, float h, int color) {
        fillP(p(x), p(y), p(x + w), p(y + h), ma(color));
    }

    private void fillP(int x1, int y1, int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1 || (color >>> 24) == 0) return;
        if (gather) on(null).add(x1, y1, x2, y2, 0, 0, 0, 0, color, color);
        else ctx.fill(x1, y1, x2, y2, color);
    }

    // ------------------------------------------------------------------ many pieces as one shape

    private Quads open;
    private boolean gather;

    /**
     * Until {@link #release} rectangles, rounded rectangles and outlines are collected, those of one kind and radius in a row as
     * one shape. Nothing else may be drawn and the matrix may not change in between.
     */
    void gather() { gather = true; }

    void release() {
        gather = false;
        flush();
    }

    private Quads on(Identifier picture) {
        if (open == null || open.picture != picture) {
            flush();
            open = new Quads(ctx, picture);
        }
        return open;
    }

    private void flush() {
        if (open != null) open.submit(ctx);
        open = null;
    }

    /** A plain part of a shape, from the white point at u, v of its picture. */
    private static void plain(Quads q, int x1, int y1, int x2, int y2, float u, float v, int top, int bottom) { q.add(x1, y1, x2, y2, u, v, u, v, top, bottom); }

    /** One of the four quarters of a round picture, h pixels high. */
    private static void quarter(Quads q, int x, int y, int u, int v, int size, float h, int color) {
        q.add(x, y, x + size, y + size, u / (size * 2f), v / h, (u + size) / (size * 2f), (v + size) / h, color, color);
    }

    /** Fill between two x edges (so neighbouring spans never leave a one-pixel gap). */
    void rectSpan(float x1, float x2, float y, float h, int color) {
        fillP(p(x1), p(y), p(x2), p(y + h), ma(color));
    }

    void gradSpan(float x1, float x2, float y, float h, int top, int bottom) {
        int a = p(x1), b = p(x2), y1 = p(y), y2 = p(y + h);
        if (b <= a || y2 <= y1) return;
        ctx.fillGradient(a, y1, b, y2, ma(top), ma(bottom));
    }

    void hline(float x, float y, float w, int color) {
        int py = p(y);
        fillP(p(x), py, p(x + w), py + Math.max(1, Math.round(hair() * F)), ma(color));
    }

    void vline(float x, float y, float h, int color) {
        int px = p(x);
        fillP(px, p(y), px + Math.max(1, Math.round(hair() * F)), p(y + h), ma(color));
    }

    void gradV(float x, float y, float w, float h, int top, int bottom) {
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h);
        if (x2 <= x1 || y2 <= y1) return;
        ctx.fillGradient(x1, y1, x2, y2, ma(top), ma(bottom));
    }

    /** From left to right; slices share their edges, so no lines show. */
    void gradH(float x, float y, float w, float h, int left, int right) {
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h), n = Math.min(64, x2 - x1);
        boolean own = !gather;
        gather = true;
        for (int i = 0; i < n; i++) fillP(x1 + (x2 - x1) * i / n, y1, x1 + (x2 - x1) * (i + 1) / n, y2, ma(Ui.mix(left, right, (i + 0.5f) / n)));
        if (own) release();
    }

    void rrect(float x, float y, float w, float h, float r, int color) {
        rrectC(x, y, w, h, r, ALL, color);
    }

    /** Rounded rectangle; {@code corners} is a bit mask of the corners that are rounded. */
    void rrectC(float x, float y, float w, float h, float r, int corners, int color) {
        color = ma(color);
        if ((color >>> 24) == 0) return;
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h);
        int pw = x2 - x1, ph = y2 - y1;
        if (pw <= 0 || ph <= 0) return;
        int pr = Math.min(Math.min(Math.round(r * F), MAX_R), Math.min(pw, ph) / 2);
        Identifier d = pr > 0 ? disc(pr, false) : null;
        if (d == null) {
            fillP(x1, y1, x2, y2, color);
            return;
        }
        int topL = (corners & TL) != 0 ? pr : 0, topR = (corners & TR) != 0 ? pr : 0;
        int botL = (corners & BL) != 0 ? pr : 0, botR = (corners & BR) != 0 ? pr : 0;
        // the middle of a disc is white, a disc of one pixel has no such point
        Quads q = on(pr > 1 ? d : null);
        float mid = (pr + 0.5f) / (2 * pr);
        plain(q, x1 + topL, y1, x2 - topR, y1 + pr, mid, mid, color, color);
        plain(q, x1, y1 + pr, x2, y2 - pr, mid, mid, color, color);
        plain(q, x1 + botL, y2 - pr, x2 - botR, y2, mid, mid, color, color);
        q = on(d);
        if (topL > 0) quarter(q, x1, y1, 0, 0, pr, 2 * pr, color);
        if (topR > 0) quarter(q, x2 - pr, y1, pr, 0, pr, 2 * pr, color);
        if (botL > 0) quarter(q, x1, y2 - pr, 0, pr, pr, 2 * pr, color);
        if (botR > 0) quarter(q, x2 - pr, y2 - pr, pr, pr, pr, 2 * pr, color);
        if (!gather) flush();
    }

    /** Opaque-fill rounded rectangle with a border of {@code t} GUI pixels drawn underneath. */
    void rrectBorder(float x, float y, float w, float h, float r, int fill, int border, float t) {
        rrect(x, y, w, h, r, border);
        rrect(x + t, y + t, w - 2 * t, h - 2 * t, Math.max(0f, r - t), fill);
    }

    /** Only the edge of a rounded rectangle, t thick, so what lies inside stays seen; the colour runs from the upper edge to the lower one. */
    void outline(float x, float y, float w, float h, float r, float t, int top, int bottom) {
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h), pr = Math.min(Math.round(r * F), Math.min(x2 - x1, y2 - y1) / 2), pt = Math.max(1, Math.round(t * F));
        Identifier d = ring(pr, pt);
        if (d == null) return;
        int a = ma(top), b = ma(bottom);
        Quads q = on(d);
        float h2 = 2 * pr + 2, white = (2 * pr + 1.5f) / h2;
        plain(q, x1 + pr, y1, x2 - pr, y1 + pt, 0.5f, white, a, a);
        plain(q, x1 + pr, y2 - pt, x2 - pr, y2, 0.5f, white, b, b);
        plain(q, x1, y1 + pr, x1 + pt, y2 - pr, 0.5f, white, a, b);
        plain(q, x2 - pt, y1 + pr, x2, y2 - pr, 0.5f, white, a, b);
        quarter(q, x1, y1, 0, 0, pr, h2, a);
        quarter(q, x2 - pr, y1, pr, 0, pr, h2, a);
        quarter(q, x1, y2 - pr, 0, pr, pr, h2, b);
        quarter(q, x2 - pr, y2 - pr, pr, pr, pr, h2, b);
        if (!gather) flush();
    }

    /** The left and the right end of such an edge, each in its own colour. */
    void ends(float x, float y, float w, float h, float r, float t, int left, int right) {
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h), pr = Math.round(r * F), pt = Math.max(1, Math.round(t * F));
        Identifier d = ring(pr, pt);
        if (d == null) return;
        int a = ma(left), b = ma(right);
        Quads q = on(d);
        float h2 = 2 * pr + 2, white = (2 * pr + 1.5f) / h2;
        plain(q, x1, y1 + pr, x1 + pt, y2 - pr, 0.5f, white, a, a);
        plain(q, x2 - pt, y1 + pr, x2, y2 - pr, 0.5f, white, b, b);
        quarter(q, x1, y1, 0, 0, pr, h2, a);
        quarter(q, x1, y2 - pr, 0, pr, pr, h2, a);
        quarter(q, x2 - pr, y1, pr, 0, pr, h2, b);
        quarter(q, x2 - pr, y2 - pr, pr, pr, pr, h2, b);
        if (!gather) flush();
    }

    private static final Map<Integer, Identifier> RINGS = new HashMap<>();
    private static Identifier ring(int r, int t) {
        if (r <= 0 || r > MAX_R || texturesBroken) return null;
        return RINGS.computeIfAbsent(r * 256 + t, k -> {
            // under the ring an empty row and a white one, for the straight parts of the outline
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 2 * r, 2 * r + 2, true);
            for (int x = 0; x < 2 * r; x++) img.setColorArgb(x, 2 * r + 1, 0xFFFFFFFF);
            for (int y = 0; y < 2 * r; y++) for (int x = 0; x < 2 * r; x++) {
                double d = Math.hypot(x + 0.5 - r, y + 0.5 - r), a = Math.clamp(r - d + 0.5, 0, 1) * Math.clamp(d - (r - t) + 0.5, 0, 1);
                img.setColorArgb(x, y, (int) Math.round(255 * a) << 24 | 0xFFFFFF);
            }
            Identifier id = Identifier.of(KrsVisuals.MOD_ID, "gen/ring_" + r + "_" + t);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "krsvisuals ring", img));
            return id;
        });
    }

    /** Paints the area outside a rounded rectangle's corners (over content that was drawn as a plain rectangle). */
    void maskCorners(float x, float y, float w, float h, float r, int bg) {
        bg = ma(bg);
        if ((bg >>> 24) == 0) return;
        int x1 = p(x), y1 = p(y), x2 = p(x + w), y2 = p(y + h);
        int pr = Math.min(Math.min(Math.round(r * F), MAX_R), Math.min(x2 - x1, y2 - y1) / 2);
        if (pr <= 0) return;
        Identifier d = disc(pr, true);
        if (d == null) return;
        quad(d, x1, y1, 0, 0, pr, bg);
        quad(d, x2 - pr, y1, pr, 0, pr, bg);
        quad(d, x1, y2 - pr, 0, pr, pr, bg);
        quad(d, x2 - pr, y2 - pr, pr, pr, pr, bg);
    }

    void disc(float cx, float cy, float r, int color) {
        color = ma(color);
        if ((color >>> 24) == 0) return;
        int pr = Math.max(1, Math.min(Math.round(r * F), MAX_R));
        int x1 = p(cx) - pr, y1 = p(cy) - pr;
        Identifier d = disc(pr, false);
        if (d == null) {
            fillP(x1, y1, x1 + 2 * pr, y1 + 2 * pr, color);
            return;
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, d, x1, y1, 0f, 0f, 2 * pr, 2 * pr, 2 * pr, 2 * pr, color);
    }

    private void quad(Identifier id, int x, int y, int u, int v, int size, int color) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, size, size, size * 2, size * 2, color);
    }

    // ------------------------------------------------------------------ icons

    void icon(Icon icon, float cx, float cy, float size, int color) {
        color = ma(color);
        if ((color >>> 24) == 0) return;
        int ps = Math.max(4, Math.min(Math.round(size * F), 160));
        Identifier id = iconTexture(icon, ps);
        if (id == null) return;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, p(cx) - ps / 2, p(cy) - ps / 2, 0f, 0f, ps, ps, ps, ps, color);
    }

    /** A white picture from textures/gui, tinted; made in three sizes, the nearest larger one is taken. */
    void picture(String name, float x, float y, float w, float h, int color) {
        color = ma(color);
        if ((color >>> 24) == 0) return;
        int pw = p(w), ph = p(h), of = ph <= 110 ? 100 : ph <= 220 ? 200 : 400;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("krsvisuals", "textures/gui/" + name + "_" + of + ".png"), p(x), p(y), 0f, 0f, pw, ph, pw, ph, color);
    }

    /** A soft round light, brightest in the middle. */
    void glow(float cx, float cy, float rx, float ry, int color) {
        color = ma(color);
        if ((color >>> 24) == 0) return;
        int x = p(cx - rx), y = p(cy - ry), w = p(cx + rx) - x, h = p(cy + ry) - y;
        if (w > 0 && h > 0) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, GLOW, x, y, 0f, 0f, w, h, w, h, color);
    }
    private static final Identifier GLOW = Identifier.of("krsvisuals", "textures/gui/glow.png");

    /** A band of light over a white picture, following its shape; at is the middle of the band across the picture, 0-1. */
    void shine(String name, float x, float y, float w, float h, float at, float wide, int color) {
        int pw = p(w), ph = p(h), of = ph <= 110 ? 100 : ph <= 220 ? 200 : 400, step = Math.max(1, F), x0 = p(x), y0 = p(y);
        Identifier id = Identifier.of("krsvisuals", "textures/gui/" + name + "_" + of + ".png");
        for (int i = Math.max(0, Math.round((at - wide) * pw)); i < Math.min(pw, (at + wide) * pw); i += step) {
            float k = 1 - Math.abs((i / (float) pw - at) / wide);
            int c = ma(Ui.fade(color, k * k * (3 - 2 * k)));
            if (k > 0 && (c >>> 24) > 2) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x0 + i, y0, (float) i, 0f, Math.min(step, pw - i), ph, pw, ph, c);
        }
    }

    /** A square picture of the game (server, world), in its place among everything else. */
    void image(Identifier id, float x, float y, float size, float alpha) {
        int s = p(size), c = ma(Math.round(Math.clamp(alpha, 0, 1) * 255) << 24 | 0xFFFFFF);
        if ((c >>> 24) > 0) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, p(x), p(y), 0f, 0f, s, s, s, s, c);
    }

    /** The face of a skin with what it wears on top, a square around a point. */
    void face(Identifier skin, float cx, float cy, float size, int color) {
        int s = Math.max(8, Math.round(size * F / 8f) * 8), c = ma(color), x = p(cx) - s / 2, y = p(cy) - s / 2;
        if ((c >>> 24) == 0) return;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, skin, x, y, 8f, 8f, s, s, 8, 8, 64, 64, c);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, skin, x, y, 40f, 8f, s, s, 8, 8, 64, 64, c);
    }

    /** Everything until the matching unturn is turned by degrees and scaled around a point. */
    void turn(float cx, float cy, float degrees, float size) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(cx * F, cy * F);
        m.rotate((float) Math.toRadians(degrees));
        m.scale(size, size);
        m.translate(-cx * F, -cy * F);
    }
    void unturn() { ctx.getMatrices().popMatrix(); }

    // ------------------------------------------------------------------ text

    private static Text styled(String s, Weight w) {
        return w == Weight.SEMIBOLD ? Fonts.semibold(s) : Fonts.medium(s);
    }

    float textWidth(String s, Weight w, float scale) {
        if (s == null || s.isEmpty()) return 0f;
        return Fonts.labelWidth(tr, styled(s, w)) * scale;
    }

    /** Height of one text line at the given scale. */
    float lineHeight(float scale) { return tr.fontHeight * scale; }

    /** Draws text with its line box starting at (x, y). */
    void text(String s, float x, float y, Weight w, float scale, int color) {
        if (s == null || s.isEmpty()) return;
        color = ma(color);
        if ((color >>> 24) < 8) return;
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(p(x), p(y));
        m.scale(F * scale, F * scale);
        ctx.drawText(tr, styled(s, w), 0, 0, color, false);
        m.popMatrix();
    }

    /** Draws text vertically centred on {@code cy}. */
    void textMid(String s, float x, float cy, Weight w, float scale, int color) {
        text(s, x, cy - lineHeight(scale) / 2f, w, scale, color);
    }

    void textRight(String s, float right, float cy, Weight w, float scale, int color) {
        text(s, right - textWidth(s, w, scale), cy - lineHeight(scale) / 2f, w, scale, color);
    }

    /** Truncates with an ellipsis so that the text fits in {@code maxW}. */
    String fit(String s, Weight w, float scale, float maxW) {
        if (s == null || s.isEmpty()) return "";
        if (maxW <= 0f) return "";
        if (textWidth(s, w, scale) <= maxW) return s;
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (textWidth(s.substring(0, mid).stripTrailing() + "…", w, scale) <= maxW) lo = mid; else hi = mid - 1;
        }
        return lo == 0 ? "…" : s.substring(0, lo).stripTrailing() + "…";
    }

    /** Keeps the end of the text (for text fields). */
    String fitTail(String s, Weight w, float scale, float maxW) {
        if (s == null || s.isEmpty()) return "";
        if (textWidth(s, w, scale) <= maxW) return s;
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (textWidth(s.substring(mid), w, scale) <= maxW) hi = mid; else lo = mid + 1;
        }
        return s.substring(lo);
    }

    /** Word wrap into at most {@code maxLines} lines; the last line is ellipsised if text remains. */
    List<String> wrap(String s, Weight w, float scale, float maxW, int maxLines) {
        List<String> lines = new ArrayList<>();
        String[] words = s.split(" ");
        StringBuilder cur = new StringBuilder();
        int i = 0;
        for (; i < words.length; i++) {
            String next = cur.isEmpty() ? words[i] : cur + " " + words[i];
            if (cur.isEmpty() || textWidth(next, w, scale) <= maxW) {
                cur = new StringBuilder(next);
            } else {
                if (lines.size() == maxLines - 1) break;
                lines.add(cur.toString());
                cur = new StringBuilder(words[i]);
            }
        }
        if (i < words.length) {
            StringBuilder rest = new StringBuilder(cur);
            for (int j = i; j < words.length; j++) rest.append(' ').append(words[j]);
            lines.add(fit(rest.toString(), w, scale, maxW));
        } else if (!cur.isEmpty()) {
            lines.add(fit(cur.toString(), w, scale, maxW));
        }
        return lines;
    }

    // ------------------------------------------------------------------ baked textures

    private static Identifier disc(int r, boolean inverse) {
        if (texturesBroken) return null;
        int key = r * 2 + (inverse ? 1 : 0);
        Identifier id = DISCS.get(key);
        if (id != null) return id;
        try {
            int d = r * 2;
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, d, d, false);
            final int ss = 4;
            double rr = (double) r * r;
            for (int y = 0; y < d; y++) {
                for (int x = 0; x < d; x++) {
                    int hit = 0;
                    for (int sy = 0; sy < ss; sy++) {
                        for (int sx = 0; sx < ss; sx++) {
                            double dx = x + (sx + 0.5) / ss - r;
                            double dy = y + (sy + 0.5) / ss - r;
                            if (dx * dx + dy * dy <= rr) hit++;
                        }
                    }
                    int a = Math.round(255f * hit / (ss * ss));
                    if (inverse) a = 255 - a;
                    img.setColorArgb(x, y, (a << 24) | 0x00FFFFFF);
                }
            }
            String name = "krsvisuals disc " + r + (inverse ? " inverse" : "");
            id = Identifier.of(KrsVisuals.MOD_ID, "gen/disc" + (inverse ? "_inv_" : "_") + r);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> name, img));
            DISCS.put(key, id);
            return id;
        } catch (Throwable t) {
            texturesBroken = true;
            KrsVisuals.LOGGER.error("Could not create GUI textures, falling back to square shapes", t);
            return null;
        }
    }

    private static Identifier iconTexture(Icon icon, int size) {
        if (texturesBroken) return null;
        long key = ((long) icon.ordinal() << 32) | size;
        Identifier id = ICONS.get(key);
        if (id != null) return id;
        try {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, size, size, false);
            final int ss = 4;
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int hit = 0;
                    for (int sy = 0; sy < ss; sy++) {
                        for (int sx = 0; sx < ss; sx++) {
                            double u = (x + (sx + 0.5) / ss) * 16.0 / size;
                            double v = (y + (sy + 0.5) / ss) * 16.0 / size;
                            if (inside(icon, u, v)) hit++;
                        }
                    }
                    int a = Math.round(255f * hit / (ss * ss));
                    img.setColorArgb(x, y, (a << 24) | 0x00FFFFFF);
                }
            }
            String name = "krsvisuals icon " + icon + " " + size;
            id = Identifier.of(KrsVisuals.MOD_ID, "gen/icon_" + icon.name().toLowerCase(java.util.Locale.ROOT) + "_" + size);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> name, img));
            ICONS.put(key, id);
            return id;
        } catch (Throwable t) {
            texturesBroken = true;
            KrsVisuals.LOGGER.error("Could not create GUI icons", t);
            return null;
        }
    }

    /** Distance from (px, py) to the segment (x1, y1)-(x2, y2). */
    private static double seg(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1, dy = y2 - y1;
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / len2));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }

    /** Stroke icons on a 16x16 design grid, stroke half-width about 0.8. */
    private static boolean inside(Icon icon, double u, double v) {
        final double s = 0.82;
        switch (icon) {
            case SEARCH:
                return Math.abs(Math.hypot(u - 6.8, v - 6.8) - 4.4) <= s || seg(u, v, 10.2, 10.2, 13.6, 13.6) <= s;
            case CLOSE:
                return seg(u, v, 4, 4, 12, 12) <= s || seg(u, v, 12, 4, 4, 12) <= s;
            case CHEVRON_DOWN:
                return seg(u, v, 3.6, 6, 8, 10.4) <= s || seg(u, v, 8, 10.4, 12.4, 6) <= s;
            case CHEVRON_UP:
                return seg(u, v, 3.6, 10, 8, 5.6) <= s || seg(u, v, 8, 5.6, 12.4, 10) <= s;
            case PERSON:
                return Math.abs(Math.hypot(u - 8, v - 5) - 2.7) <= s
                        || (Math.abs(Math.hypot(u - 8, v - 15.4) - 5.2) <= s && v <= 14.4);
            case TARGET:
                return Math.abs(Math.hypot(u - 8, v - 8) - 4.8) <= s || Math.hypot(u - 8, v - 8) <= 1.5
                        || seg(u, v, 8, 1.2, 8, 3.8) <= s || seg(u, v, 8, 12.2, 8, 14.8) <= s
                        || seg(u, v, 1.2, 8, 3.8, 8) <= s || seg(u, v, 12.2, 8, 14.8, 8) <= s;
            case GLOBE:
                return Math.abs(Math.hypot(u - 8, v - 8) - 6.2) <= s || seg(u, v, 1.8, 8, 14.2, 8) <= s
                        || Math.abs(Math.hypot((u - 8) / 2.9, (v - 8) / 6.2) - 1.0) * 3.0 <= s;
            case LAYERS:
                return seg(u, v, 8, 2, 14, 5.2) <= s || seg(u, v, 14, 5.2, 8, 8.4) <= s || seg(u, v, 8, 8.4, 2, 5.2) <= s || seg(u, v, 2, 5.2, 8, 2) <= s
                        || seg(u, v, 2, 8.4, 8, 11.6) <= s || seg(u, v, 8, 11.6, 14, 8.4) <= s || seg(u, v, 2, 11.4, 8, 14.6) <= s || seg(u, v, 8, 14.6, 14, 11.4) <= s;
            case MOVE: {
                double a = Math.abs(u - 8), b = Math.abs(v - 8), far = Math.max(a, b), near = Math.min(a, b);
                return near <= s && far <= 6.4 || seg(far, near, 6.4, 0, 4.4, 2) <= s;
            }
            case MONITOR: {
                double qx = Math.abs(u - 8) - (6.2 - 1.4), qy = Math.abs(v - 7) - (4.4 - 1.4);
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - 1.4;
                return Math.abs(sd) <= s || seg(u, v, 8, 11.4, 8, 13.4) <= s || seg(u, v, 5.2, 13.8, 10.8, 13.8) <= s;
            }
            case PANELS: {
                double qx = Math.abs(u - 8) - (6.2 - 1.6), qy = Math.abs(v - 8) - (5.2 - 1.6);
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - 1.6;
                return Math.abs(sd) <= s || seg(u, v, 9.6, 3.2, 9.6, 12.8) <= s;
            }
            case PLAY:
                return u >= 4.6 && u <= 13 && Math.abs(v - 8) <= (13 - u) * 0.62;
            case PAUSE:
                return Math.abs(v - 8) <= 5 && (Math.abs(u - 5.4) <= 1.4 || Math.abs(u - 10.6) <= 1.4);
            case BACK:
                return inside(Icon.NEXT, 16 - u, v);
            case NEXT:
                return u >= 3.4 && u <= 10.8 && Math.abs(v - 8) <= (10.8 - u) * 0.64 || Math.abs(u - 11.9) <= 0.9 && Math.abs(v - 8) <= 4.7;
            case SHUFFLE:
                return seg(u, v, 2, 4.6, 5, 4.6) <= s || seg(u, v, 5, 4.6, 10, 11.4) <= s || seg(u, v, 10, 11.4, 13.6, 11.4) <= s
                        || seg(u, v, 2, 11.4, 5, 11.4) <= s || seg(u, v, 5, 11.4, 6.4, 9.5) <= s || seg(u, v, 8.6, 6.5, 10, 4.6) <= s || seg(u, v, 10, 4.6, 13.6, 4.6) <= s
                        || seg(u, v, 13.8, 4.6, 12, 2.8) <= s || seg(u, v, 13.8, 4.6, 12, 6.4) <= s || seg(u, v, 13.8, 11.4, 12, 9.6) <= s || seg(u, v, 13.8, 11.4, 12, 13.2) <= s;
            case REPEAT:
                return seg(u, v, 3, 8, 3, 6.6) <= s || seg(u, v, 3, 6.6, 4.8, 4.8) <= s || seg(u, v, 4.8, 4.8, 12.8, 4.8) <= s || seg(u, v, 13, 4.8, 11.2, 3) <= s || seg(u, v, 13, 4.8, 11.2, 6.6) <= s
                        || seg(u, v, 13, 8, 13, 9.4) <= s || seg(u, v, 13, 9.4, 11.2, 11.2) <= s || seg(u, v, 11.2, 11.2, 3.2, 11.2) <= s || seg(u, v, 3, 11.2, 4.8, 9.4) <= s || seg(u, v, 3, 11.2, 4.8, 13) <= s;
            case VOLUME: {
                double r = Math.hypot(u - 7.6, v - 8);
                return u >= 2 && u <= 4.6 && Math.abs(v - 8) <= 1.9 || u > 4.6 && u <= 8 && Math.abs(v - 8) <= 1.9 + (u - 4.6) * 0.85
                        || u > 9 && Math.abs(v - 8) < (u - 7.6) && (Math.abs(r - 3.4) <= 0.7 || Math.abs(r - 6) <= 0.7);
            }
            case NOTE:
                return Math.hypot((u - 4.8) / 1.2, v - 12) <= 1.9 || Math.hypot((u - 11) / 1.2, v - 10.8) <= 1.9 || seg(u, v, 6.4, 12, 6.4, 4.2) <= s
                        || seg(u, v, 12.6, 10.8, 12.6, 3) <= s || seg(u, v, 6.4, 4.4, 12.6, 3.2) <= 1.2;
            case FOLDER:
                return seg(u, v, 2.4, 12.6, 2.4, 3.8) <= s || seg(u, v, 2.4, 3.8, 6, 3.8) <= s || seg(u, v, 6, 3.8, 7.4, 5.4) <= s || seg(u, v, 7.4, 5.4, 13.6, 5.4) <= s
                        || seg(u, v, 13.6, 5.4, 13.6, 12.6) <= s || seg(u, v, 13.6, 12.6, 2.4, 12.6) <= s;
            case PLUS:
                return seg(u, v, 8, 3.2, 8, 12.8) <= s || seg(u, v, 3.2, 8, 12.8, 8) <= s;
            case GEAR: {
                double r = Math.hypot(u - 8, v - 8), a = Math.atan2(v - 8, u - 8);
                return Math.abs(r - 2.2) <= 0.7 || Math.abs(r - 4.9) <= 0.75 || r > 5 && r <= 7.2 && Math.abs(Math.sin(a * 4)) < 0.42 * 5.6 / r;
            }
            case KEYBOARD: {
                double qx = Math.abs(u - 8) - 5, qy = Math.abs(v - 8) - 3.2;
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - 1.6;
                return Math.abs(sd) <= 0.7 || seg(u, v, 5.4, 10.2, 10.6, 10.2) <= 0.7 || Math.abs(v - 6.6) <= 0.75 && Math.abs((u + 0.1) % 2.6 - 1.3) <= 0.75 && u > 3.6 && u < 12.6;
            }
            case CHAT: {
                double qx = Math.abs(u - 8) - 4.4, qy = Math.abs(v - 7) - 2.8;
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - 1.8;
                return Math.abs(sd) <= s || seg(u, v, 5, 11.6, 5, 14.2) <= s || seg(u, v, 5, 14.2, 8, 11.6) <= s;
            }
            case EYE:
                return Math.hypot(u - 8, v - 8) <= 2 || Math.abs(Math.hypot(u - 8, v - 12.2) - 8) <= s && v < 8.2 && Math.abs(u - 8) < 6.9 || Math.abs(Math.hypot(u - 8, v - 3.8) - 8) <= s && v > 7.8 && Math.abs(u - 8) < 6.9;
            case BOX:
                return seg(u, v, 8, 1.8, 13.6, 4.8) <= s || seg(u, v, 13.6, 4.8, 13.6, 11.2) <= s || seg(u, v, 13.6, 11.2, 8, 14.2) <= s || seg(u, v, 8, 14.2, 2.4, 11.2) <= s || seg(u, v, 2.4, 11.2, 2.4, 4.8) <= s
                        || seg(u, v, 2.4, 4.8, 8, 1.8) <= s || seg(u, v, 2.4, 4.8, 8, 7.8) <= s || seg(u, v, 13.6, 4.8, 8, 7.8) <= s || seg(u, v, 8, 7.8, 8, 14.2) <= s;
            case POWER:
                return seg(u, v, 8, 2, 8, 7.4) <= s || Math.abs(Math.hypot(u - 8, v - 8.8) - 5.2) <= s && !(v < 8.8 && Math.abs(u - 8) < (8.8 - v) * 0.7);
            case REFRESH:
                return Math.abs(Math.hypot(u - 8, v - 8) - 5) <= s && !(u > 8 && v < 8 && v > 8 - (u - 8) * 0.9) || seg(u, v, 12.6, 2.6, 12.6, 5.8) <= s || seg(u, v, 12.6, 5.8, 9.4, 5.8) <= s;
            case EDIT:
                return seg(u, v, 3.2, 12.8, 3.8, 9.8) <= s || seg(u, v, 3.8, 9.8, 10.8, 2.8) <= s || seg(u, v, 10.8, 2.8, 13.2, 5.2) <= s || seg(u, v, 13.2, 5.2, 6.2, 12.2) <= s || seg(u, v, 6.2, 12.2, 3.2, 12.8) <= s;
            case TRASH:
                return seg(u, v, 2.8, 4.4, 13.2, 4.4) <= s || seg(u, v, 4.2, 4.4, 4.9, 13.6) <= s || seg(u, v, 11.8, 4.4, 11.1, 13.6) <= s || seg(u, v, 4.9, 13.6, 11.1, 13.6) <= s || seg(u, v, 6.2, 2.2, 9.8, 2.2) <= s;
            case SPARK: {
                double a = Math.abs(u - 7.2), b = Math.abs(v - 8.8), c = Math.abs(u - 12.8), d = Math.abs(v - 3.4);
                return Math.sqrt(a) + Math.sqrt(b) <= 2.45 || Math.sqrt(c) + Math.sqrt(d) <= 1.6;
            }
            case SIGNAL:
                return u >= 2.4 && u <= 4.4 && v >= 10 && v <= 13.4 || u >= 5.6 && u <= 7.6 && v >= 7.6 && v <= 13.4 || u >= 8.8 && u <= 10.8 && v >= 5.2 && v <= 13.4 || u >= 12 && u <= 14 && v >= 2.8 && v <= 13.4;
            case CHEVRON_RIGHT:
                return seg(u, v, 6, 3.6, 10.4, 8) <= s || seg(u, v, 10.4, 8, 6, 12.4) <= s;
            case CHEVRON_LEFT:
                return seg(u, v, 10, 3.6, 5.6, 8) <= s || seg(u, v, 5.6, 8, 10, 12.4) <= s;
            case CHECK:
                return seg(u, v, 3.2, 8.4, 6.6, 11.8) <= 1.05 || seg(u, v, 6.6, 11.8, 12.8, 4.6) <= 1.05;
            case UNDO:
                return seg(u, v, 2.6, 6.2, 9.6, 6.2) <= s || seg(u, v, 2.6, 6.2, 5.6, 3.2) <= s || seg(u, v, 2.6, 6.2, 5.6, 9.2) <= s
                        || Math.abs(Math.hypot(u - 9.6, v - 9.6) - 3.4) <= s && u >= 9.6 || seg(u, v, 9.6, 13, 6.6, 13) <= s;
            case REDO:
                return inside(Icon.UNDO, 16 - u, v);
            case SIDEBAR:
                return inside(Icon.PANELS, 16 - u, v);
            default:
                return false;
        }
    }
}
