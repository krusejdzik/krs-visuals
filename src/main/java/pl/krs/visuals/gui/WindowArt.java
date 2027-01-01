package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import pl.krs.visuals.KrsVisuals;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The game's windows with items (backpack, chests, furnaces, anvils...) in other looks. The still part of a window is painted once in the size
 * of the screen and is one picture from then on; only what moves or glows is drawn anew.
 */
public final class WindowArt {
    /** The look, how solid it is and its colour: a window painted for other ones is painted again. */
    public record Skin(String look, float opacity, int still, int accent) {
        /** The colour of the theme flows all the time; what is painted once takes the still one. */
        boolean same(Skin o) { return o != null && look.equals(o.look) && opacity == o.opacity && still == o.still; }
        public boolean light() { return look.equals("Frost") || look.equals("Parchment"); }
        public boolean square() { return look.equals("Pixel") || look.equals("Slate") || look.equals("Parchment"); }
        float solid() { return Math.min(1, opacity + 0.18f); }
        public int text() { return look.equals("Parchment") ? 0xFF4A3418 : light() ? 0xFF2B3242 : 0xFFE9EBF1; }
        int ink(float k) { return dark(look.equals("Parchment") ? 0x3B2710 : light() ? 0x1B2438 : 0xFFFFFF, k); }

        /** One colour close to the whole window, for the parts that stick out of it. */
        int panel() {
            return switch (look) {
                case "Neon" -> dark(0x0A0A10, opacity + 0.08f);
                case "Minimal" -> dark(0x08090C, opacity * 0.85f);
                case "Pixel" -> dark(0x202128, opacity + 0.1f);
                case "Frost" -> dark(0xE9EDF4, opacity + 0.12f);
                case "Slate" -> dark(0x3C3D42, solid());
                case "Night sky" -> dark(0x11122B, solid());
                case "Parchment" -> dark(0xD8BF90, solid());
                default -> dark(0x14151A, opacity);
            };
        }
    }

    private record Key(Object id, int u, int v, int w, int h) {}
    private record Baked(Identifier id, int w, int h) {}
    private record Picture(int[] px, int w, int h) {}
    /** Not yet given to the graphics card; without points when the picture is not the game's own. */
    private record Painted(int[] px, int w, int h, int high) {}

    /** Points kept at once, 64 MB: more only when somebody opens every kind of window on a very large screen. */
    private static final int MOST = 16_000_000;
    private static final int SOURCE_PIXELS = 8 * 1024 * 1024;
    private static int sourcePixels;
    private static final String CHEST = "/generic_54.png";
    private static final Object[][] OFTEN = {{"inventory", 176, 166}, {"generic_54", 176, 71 + 96}, {"generic_54", 176, 125 + 96}, {"crafting_table", 176, 166}, {"furnace", 176, 166}, {"villager", 276, 166}, {"creative_inventory/tab_items", 195, 136}};
    private static Map<Key, Painted> AHEAD = Map.of();
    private static Skin aheadOf;
    private static int aheadF;
    private static final Baked NONE = new Baked(null, 0, 0);
    private static final Map<Key, Baked> READY = new HashMap<>();
    private static final Map<Identifier, Picture> PICTURES = new HashMap<>();
    private static Skin made;
    private static int madeF, number, points;
    /** The upper piece of a chest has been drawn in this frame, together with the lower one. */
    private static boolean whole;

    private WindowArt() {}

    private static int dark(int rgb, float a) { return rgb & 0xFFFFFF | Math.round(255 * Math.clamp(a, 0, 1)) << 24; }
    private static Gfx gfx(DrawContext ctx) { return new Gfx(ctx, MinecraftClient.getInstance().textRenderer); }

    /** New resource packs: everything is read and painted again when it is needed. */
    public static void forget() {
        drop();
        PICTURES.clear();
        sourcePixels = 0;
        AHEAD = Map.of();
        aheadOf = null;
    }

    private static void drop() {
        var t = MinecraftClient.getInstance().getTextureManager();
        for (Baked b : READY.values()) if (b.id != null) t.destroyTexture(b.id);
        READY.clear();
        points = 0;
        made = null;
    }

    private static int scale() { return Math.max(1, (int) MinecraftClient.getInstance().getWindow().getScaleFactor()); }

    /** Before a window is drawn, so nothing painted is thrown away in the middle of a picture. */
    public static void prepare(Skin s) {
        int f = scale();
        whole = false;
        if (s.same(made) && f == madeF && points <= MOST) return;
        drop();
        made = s;
        madeF = f;
    }

    /** Paints the windows opened most often aside, while the player walks about, so they open at once. */
    public static void ahead(Skin s) {
        int f = scale();
        if (s.same(aheadOf) && f == aheadF) return;
        aheadOf = s;
        aheadF = f;
        Map<Key, Painted> into = AHEAD = new ConcurrentHashMap<>();
        for (int i = 0; i < (f > 5 ? 3 : OFTEN.length); i++) { // on a very large screen the pictures are large as well
            Object[] w = OFTEN[i];
            Identifier id = Identifier.ofVanilla("textures/gui/container/" + w[0] + ".png");
            Picture pic = picture(id);
            if (pic == null) continue;
            int high = (int) w[2];
            boolean chest = id.getPath().endsWith(CHEST);
            Key k = new Key(id, 0, 0, (int) w[1], high);
            Util.getMainWorkerExecutor().execute(() -> into.put(k, paint(pic, k, chest, s, f)));
        }
    }

    // ------------------------------------------------------------------ whole windows

    /** Draws a part of a window's picture in the look. False when the picture is not the game's own. */
    public static boolean window(DrawContext ctx, Skin s, Identifier id, int x, int y, int w, int h, float u1, float v1) {
        Picture pic = picture(id);
        if (pic == null) return false;
        int u = Math.round(u1 * pic.w), v = Math.round(v1 * pic.h);
        // a chest comes in two pieces: the upper one brings the lower one along, so nothing shows where they meet
        boolean chest = id.getPath().endsWith(CHEST);
        if (chest && v > 0 && whole) return true;
        Baked b = window(s, pic, new Key(id, u, v, w, chest && v == 0 ? h + 96 : h), chest && v == 0);
        if (b == null) return false;
        whole |= chest && v == 0;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, b.id, x, y, 0f, 0f, w, b.h, w, b.h);
        if (s.look.equals("Neon")) {
            Gfx g = gfx(ctx);
            g.begin();
            g.outline(x - 0.5f, y - 0.5f, w + 1, b.h + 1, 8, 2, Ui.fade(s.accent, 0.28f), Ui.fade(s.accent, 0.16f));
            g.outline(x + 0.5f, y + 0.5f, w - 1, b.h - 1, 7, 1, s.accent, Ui.fade(s.accent, 0.6f));
            g.end();
        }
        return true;
    }

    private static Picture picture(Identifier id) {
        if (PICTURES.containsKey(id)) return PICTURES.get(id);
        if (PICTURES.size() >= 512 || sourcePixels >= SOURCE_PIXELS) return null;
        Picture out = null;
        var r = MinecraftClient.getInstance().getResourceManager().getResource(id);
        if (r.isPresent()) try (var in = r.get().getInputStream(); NativeImage img = pl.krs.visuals.util.Png.texture(in, 2048)) {
            int area = img.getWidth() * img.getHeight();
            if (area <= SOURCE_PIXELS - sourcePixels) {
                out = new Picture(img.copyPixelsArgb(), img.getWidth(), img.getHeight());
                sourcePixels += area;
            }
        } catch (IOException e) { KrsVisuals.LOGGER.warn("window {}", id, e); }
        PICTURES.put(id, out);
        return out;
    }

    private static Baked window(Skin s, Picture pic, Key k, boolean chest) {
        Baked b = READY.get(k);
        if (b != null) return b == NONE ? null : b;
        Painted c = s.same(aheadOf) && madeF == aheadF ? AHEAD.remove(k) : null;
        if (c == null) c = paint(pic, k, chest, s, madeF);
        if (c.px == null) { READY.put(k, NONE); return null; }
        return keep(k, c.px, c.w, c.h, c.high);
    }

    static boolean fits(int w, int h, int factor) {
        return w > 0 && h > 0 && w <= 4096 && h <= 4096 && factor > 0 && factor <= 32
                && (long) w * h * factor * factor <= MOST;
    }

    private static Painted paint(Picture pic, Key k, boolean chest, Skin s, int f) {
        if (!fits(k.w, k.h, f)) return new Painted(null, 0, 0, 0);
        int[] part = new int[k.w * k.h];
        for (int y = 0; y < k.h; y++) for (int x = 0; x < k.w; x++) {
            int sx = k.u + x, sy = chest && y >= k.h - 96 ? 126 + y - (k.h - 96) : k.v + y;
            if (sx >= 0 && sy >= 0 && sx < pic.w && sy < pic.h) part[y * k.w + x] = pic.px[sy * pic.w + sx];
        }
        // some windows are drawn a row too long
        int high = k.h;
        while (high > 8 && part[(high - 1) * k.w + k.w / 2] == 0) high--;
        if (high < k.h) part = Arrays.copyOf(part, k.w * high);
        WindowPlan p = WindowPlan.read(part, k.w, high, true);
        if (p == null) return new Painted(null, 0, 0, 0);
        SkinCanvas c = paint(p, s, f, true);
        return new Painted(c.c, c.w, c.h, high);
    }

    private static Baked keep(Key k, int[] argb, int w, int h) { return keep(k, argb, w, h, k.h); }

    private static Baked keep(Key k, int[] argb, int w, int h, int high) {
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int i = 0; i < argb.length; i++) img.setColorArgb(i % w, i / w, argb[i]);
        Identifier to = Identifier.of(KrsVisuals.MOD_ID, "gen/window_" + number++);
        MinecraftClient.getInstance().getTextureManager().registerTexture(to, new NativeImageBackedTexture(() -> "krsvisuals window", img));
        Baked b = new Baked(to, k.w, high);
        READY.put(k, b);
        points += w * h;
        return b;
    }

    // ------------------------------------------------------------------ painting

    static SkinCanvas paint(WindowPlan p, Skin s, int f, boolean window) {
        SkinCanvas c = new SkinCanvas(p.w * f, p.h * f);
        if (window) panel(c, s, f);
        for (int[] w : p.hollows) hollow(c, s, f, w[0], w[1], w[2], w[3]);
        for (int y = 0; y < p.h; y++) for (int x = 0; x < p.w; x++) {
            int v = p.rest[y * p.w + x];
            if (v == 0) continue;
            v = p.own[y * p.w + x] ? own(v) : tone(v & 0xFFFFFF, s);
            if (v != 0) c.rect(x * f, y * f, f, f, v);
        }
        return c;
    }

    /** The bin of the creative inventory is a dark cross on a pink field. */
    private static int own(int c) {
        return switch (c & 0xFFFFFF) {
            case 0xAB7F7F -> 0x38FF5A5A;
            case 0x1F1F1F -> 0xFFFF7B7B;
            default -> c;
        };
    }

    /** A grey of the small drawings in the look. */
    private static int tone(int c, Skin s) {
        return switch (c) {
            case WindowPlan.HOLLOW, 0x8C8C8C, 0x737373 -> s.ink(0.36f);
            case WindowPlan.LIGHT -> s.light() ? 0xB0FFFFFF : 0x50FFFFFF;
            case WindowPlan.DARK, WindowPlan.EDGE -> s.light() ? s.ink(0.5f) : 0x70000000;
            case WindowPlan.SHADE -> s.ink(0.16f);
            case WindowPlan.PANEL, 0xC5C5C5, 0x383838 -> 0;
            default -> 0xFF000000 | c;
        };
    }

    private static void panel(SkinCanvas c, Skin s, int f) {
        float w = c.w, h = c.h, hair = f >= 3 ? 2 : 1;
        int base = s.panel();
        switch (s.look) {
            case "Islands" -> c.round(0, 0, w, h, 9 * f, dark(0x0D0E12, s.opacity * 0.5f), dark(0x0D0E12, s.opacity * 0.5f));
            case "Minimal" -> c.round(0, 0, w, h, 10 * f, base, base);
            case "Neon" -> c.round(0.5f * f, 0.5f * f, w - f, h - f, 7 * f, base, base);
            case "Pixel" -> {
                stepped(c, f, 0, dark(0x08080B, s.opacity + 0.25f));
                stepped(c, f, 1, base);
                c.rect(3 * f, f, c.w - 6 * f, f, 0x26FFFFFF);
                c.rect(3 * f, c.h - 2 * f, c.w - 6 * f, f, 0x40000000);
                int mark = dark(s.still, 0.9f); // two small marks of the theme in the corners
                c.rect(3 * f, 3 * f, 2 * f, f, mark);
                c.rect(3 * f, 4 * f, f, f, mark);
                c.rect(c.w - 5 * f, 3 * f, 2 * f, f, mark);
                c.rect(c.w - 4 * f, 4 * f, f, f, mark);
            }
            case "Frost" -> {
                c.round(0, 0, w, h, 8 * f, base, dark(0xD5DCE8, s.opacity + 0.12f));
                c.ring(0, 0, w, h, 8 * f, hair, 0xF0FFFFFF, 0x80FFFFFF);
            }
            case "Slate" -> slate(c, s, f);
            case "Night sky" -> sky(c, s, f, hair);
            case "Parchment" -> parchment(c, s, f);
            default -> {
                c.round(0, 0, w, h, 8 * f, base, base);
                c.round(0, 0, w, h, 8 * f, 0x12FFFFFF, 0x00FFFFFF);
                c.ring(0, 0, w, h, 8 * f, hair, 0x40FFFFFF, 0x18FFFFFF);
            }
        }
    }

    /** A rectangle with corners in steps, as pixels make them; it replaces what was there. */
    private static void stepped(SkinCanvas c, int f, int in, int col) {
        int w = c.w / f, h = c.h / f;
        for (int y = in; y < h - in; y++) for (int x = in; x < w - in; x++) {
            if (Math.min(x, w - 1 - x) - in + Math.min(y, h - 1 - y) - in >= 2) set(c, f, x, y, col);
        }
    }

    private static void set(SkinCanvas c, int f, int x, int y, int col) {
        for (int j = y * f; j < (y + 1) * f; j++) Arrays.fill(c.c, j * c.w + x * f, j * c.w + (x + 1) * f, col);
    }

    /** Smooth dark stone in a frame of cut blocks. */
    private static void slate(SkinCanvas c, Skin s, int f) {
        int w = c.w / f, h = c.h / f;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y), d = Math.min(dx, dy);
            if (dx + dy < 2) continue;
            float n = SkinCanvas.noise(x, y, 3) * 0.5f + SkinCanvas.cloud(x / 5f, y / 3f, 5) * 0.5f;
            int col;
            if (d == 0) col = 0xFF141518;
            else if (d < 5) {
                // blocks of the frame, each a little different, with joints between them
                boolean across = dy <= dx, near = across ? y < h / 2 : x < w / 2;
                int along = across ? x : y, side = (across ? 1 : 3) + (near ? 0 : 1);
                col = Ui.mix(0xFF4B4D54, 0xFF63656E, n * 0.6f + 0.4f * SkinCanvas.noise(along / 16, side, 9));
                if (d == 1 && near) col = Ui.mix(col, 0xFFFFFFFF, 0.22f);
                if (d == 4 || along % 16 == 0 && Math.max(dx, dy) > 8) col = Ui.mix(col, 0xFF000000, 0.42f);
            } else {
                col = Ui.mix(0xFF2A2B30, 0xFF36383E, n);
                if (d == 5 && y < h / 2) col = Ui.mix(col, 0xFF000000, 0.3f);
            }
            set(c, f, x, y, dark(col, s.solid()));
        }
        for (int i = 0; i < 4; i++) {
            // a cut gem in every corner, in the colour of the theme
            int x = i % 2 == 0 ? 1 : w - 5, y = i < 2 ? 1 : h - 5;
            for (int b = 0; b < 4; b++) for (int a = 0; a < 4; a++) {
                if ((a == 0 || a == 3) && (b == 0 || b == 3)) continue;
                set(c, f, x + a, y + b, Ui.mix(s.still | 0xFF000000, a + b < 3 ? 0xFFFFFFFF : 0xFF000000, a + b < 3 ? 0.45f : a + b > 3 ? 0.35f : 0));
            }
        }
    }

    /** The night of the mod: a deep blue with a cloud of the theme's colour and small stars. */
    private static void sky(SkinCanvas c, Skin s, int f, float hair) {
        float r = 8 * f;
        int tint = s.still | 0xFF000000;
        c.rows(0, c.h, y -> { for (int x = 0; x < c.w; x++) {
            float k = Math.clamp(SkinCanvas.depth(x + 0.5f, y + 0.5f, 0, 0, c.w, c.h, r) + 0.5f, 0, 1);
            if (k == 0) continue;
            float gx = x / (float) f, gy = y / (float) f;
            float off = (gy - 30 - gx * 0.42f + 26 * SkinCanvas.cloud(gx / 34, gy / 34, 7)) / 34, band = (float) Math.exp(-off * off);
            float dust = SkinCanvas.cloud(gx / 22, gy / 22, 1) * 0.6f + SkinCanvas.cloud(gx / 9, gy / 9, 2) * 0.4f;
            c.dot(x, y, dark(Ui.mix(Ui.mix(0xFF0B0D22, 0xFF1A1533, y / (float) c.h), tint, 0.42f * band * dust), s.solid()), k);
        } });
        int n = c.w / f * (c.h / f) / 120;
        for (int i = 0; i < n; i++) {
            float b = SkinCanvas.noise(i, 5, 12);
            int size = b > 0.93f ? Math.max(2, f / 2 + 1) : Math.max(1, f / 3);
            int x = (int) (4 * f + SkinCanvas.noise(i, 1, 11) * (c.w - 8 * f)), y = (int) (4 * f + SkinCanvas.noise(i, 2, 11) * (c.h - 8 * f));
            c.rect(x, y, size, size, dark(b > 0.6f ? 0xFFFFFF : 0xC9D2FF, 0.25f + 0.65f * b * b));
        }
        c.ring(0, 0, c.w, c.h, r, hair, 0x4CC9D2FF, 0x22C9D2FF);
    }

    /** An old map: fibres, darker towards the uneven edge. */
    private static void parchment(SkinCanvas c, Skin s, int f) {
        int w = c.w / f, h = c.h / f;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int dx = Math.min(x, w - 1 - x), dy = Math.min(y, h - 1 - y), d = Math.min(dx, dy);
            float torn = dx < dy ? SkinCanvas.noise(x < w / 2 ? 1 : 2, y / 3, 21) : SkinCanvas.noise(x / 3, y < h / 2 ? 1 : 2, 22);
            int bite = torn > 0.72f ? 1 : 0;
            if (d < bite || dx + dy < 3) continue;
            float n = SkinCanvas.noise(x / 2, y, 23) * 0.45f + SkinCanvas.cloud(x / 17f, y / 11f, 24) * 0.55f;
            int col = Ui.mix(0xFFCFB484, 0xFFE3CDA0, n);
            col = Ui.mix(col, 0xFF7A5A30, d == bite ? 0.85f : d == bite + 1 ? 0.42f : 0.26f * Math.max(0, 1 - d / 14f));
            set(c, f, x, y, dark(col, s.solid()));
        }
    }

    private static void hollow(SkinCanvas c, Skin s, int f, int gx, int gy, int gw, int gh) {
        boolean big = gw > 30 || gh > 30;
        int X = gx * f, Y = gy * f, W = gw * f, H = gh * f;
        float hair = f >= 3 ? 2 : 1, x = X + f * 0.5f, y = Y + f * 0.5f, w = W - f, h = H - f;
        switch (s.look) {
            case "Islands" -> {
                c.round(x, y, w, h, 4.5f * f, dark(0x14151A, s.opacity), dark(0x14151A, s.opacity));
                c.ring(x, y, w, h, 4.5f * f, hair, 0x26FFFFFF, 0x1AFFFFFF);
            }
            case "Neon" -> {
                c.round(x, y, w, h, 4 * f, 0x59000000, 0x59000000);
                c.ring(x, y, w, h, 4 * f, hair, dark(s.still, big ? 0.34f : 0.26f), dark(s.still, big ? 0.2f : 0.14f));
            }
            case "Minimal" -> {
                if (big) c.round(x, y, w, h, 5 * f, 0x40000000, 0x40000000);
                else c.round(X + 4 * f, Y + H - 2 * f, W - 8 * f, Math.max(1, f * 0.75f), f * 0.4f, 0x4CFFFFFF, 0x4CFFFFFF);
            }
            case "Pixel", "Slate" -> {
                boolean stone = s.look.equals("Slate");
                int light = stone ? 0x30FFFFFF : 0x1CFFFFFF;
                c.rect(X, Y, W, H, stone ? 0xB0151619 : 0x4C000000);
                c.rect(X, Y, W - f, f, 0x70000000);
                c.rect(X, Y + f, f, H - 2 * f, 0x70000000);
                c.rect(X + f, Y + H - f, W - f, f, light);
                c.rect(X + W - f, Y + f, f, H - 2 * f, light);
            }
            case "Frost" -> {
                c.round(x, y, w, h, 4 * f, 0x261B2438, 0x1A1B2438);
                c.ring(x, y, w, h, 4 * f, hair, 0x2E1B2438, 0x8CFFFFFF);
            }
            case "Parchment" -> {
                c.rect(X + f, Y + f, W - 2 * f, H - 2 * f, 0x2E5A3C14);
                // drawn in ink, with open corners
                c.rect(X + 2 * f, Y, W - 4 * f, f, 0x805A3C14);
                c.rect(X + 2 * f, Y + H - f, W - 4 * f, f, 0x545A3C14);
                c.rect(X, Y + 2 * f, f, H - 4 * f, 0x805A3C14);
                c.rect(X + W - f, Y + 2 * f, f, H - 4 * f, 0x545A3C14);
            }
            default -> {
                boolean sky = s.look.equals("Night sky");
                int fill = sky ? 0x66060718 : big ? 0x4C000000 : 0x12FFFFFF;
                c.round(x, y, w, h, 4 * f, fill, fill);
                c.ring(x, y, w, h, 4 * f, hair, sky ? 0x26C9D2FF : 0x1FFFFFFF, sky ? 0x1AC9D2FF : 0x12FFFFFF);
            }
        }
    }

    // ------------------------------------------------------------------ small parts

    /** Draws one of the game's small pictures in the look; false when the game should draw it itself. */
    public static boolean sprite(DrawContext ctx, Skin s, String path, int x, int y, int w, int h, int color) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        boolean hot = name.endsWith("_highlighted"), off = name.contains("disabled");
        if (name.startsWith("text_field")) { tile(ctx, s, x, y, w, h, s.light() ? 5 : off ? 3 : 0); return true; }
        if (path.startsWith("widget/button")) { tile(ctx, s, x, y, w, h, hot ? 1 : off ? 3 : 0); return true; }
        if (path.startsWith("recipe_book/")) {
            if (name.startsWith("page_")) return false;
            if (name.startsWith("tab")) { tab(ctx, s, x, y, 30, h, Gfx.TL | Gfx.BL, name.equals("tab_selected")); return true; }
            if (name.equals("overlay_recipe")) { plate(ctx, s, x, y, w, h, false); return true; }
            tile(ctx, s, x, y, w, h, hot ? 1 : name.contains("uncraftable") || off ? 4 : name.contains("filter_enabled") ? 2 : 0);
            if (!name.startsWith("slot_")) icon(ctx, s, path, x, y, w, h);
            return true;
        }
        if (!path.startsWith("container/") || path.startsWith("container/bundle/") || path.startsWith("container/villager/experience") || name.startsWith("trade_arrow") || name.endsWith("map")) return false;
        if (name.startsWith("tab_")) {
            boolean top = name.contains("_top_");
            tab(ctx, s, x, top ? y : y + 4, w, 28, top ? Gfx.TL | Gfx.TR : Gfx.BL | Gfx.BR, !name.contains("unselected"));
            return true;
        }
        if (name.startsWith("scroller")) { thumb(ctx, s, x, y, w, h, off); return true; }
        if (name.startsWith("effect_background")) { plate(ctx, s, x, y, w, h, name.endsWith("ambient")); return true; }
        if (name.startsWith("enchantment_slot") || name.startsWith("recipe") || name.startsWith("pattern") || path.startsWith("container/beacon/button")) {
            tile(ctx, s, x, y, w, h, hot ? 1 : name.endsWith("_selected") ? 2 : off ? 3 : 0);
            return true;
        }
        if (name.equals("disabled_slot")) { tile(ctx, s, x + 1, y + 1, w - 2, h - 2, 2); return true; }
        return part(ctx, s, path, w, h, 0, 0, x, y, w, h, color);
    }

    /** A part of a small picture, as the arrow of a furnace that fills up: its greys moved to the look, without the grey ground around it. */
    public static boolean part(DrawContext ctx, Skin s, String path, int tw, int th, int u, int v, int x, int y, int w, int h, int color) {
        if (!path.startsWith("container/") || path.startsWith("container/bundle/") || path.startsWith("container/villager/")) return false;
        Key known = new Key(path, 0, 0, 0, 0);
        Baked b = READY.get(known);
        if (b == NONE) return false;
        if (b == null) {
            Picture pic = picture(Identifier.ofVanilla("textures/gui/sprites/" + path + ".png"));
            if (pic == null) { READY.put(known, NONE); return false; }
            Key k = new Key(path, 0, 0, pic.w, pic.h);
            if (path.endsWith("chest_slots") || path.equals("container/slot")) {
                if (!fits(pic.w, pic.h, madeF)) { READY.put(known, NONE); return false; }
                WindowPlan p = WindowPlan.read(pic.px, pic.w, pic.h, false);
                if (p == null) { READY.put(known, NONE); return false; }
                SkinCanvas c = paint(p, s, madeF, false);
                b = keep(k, c.c, c.w, c.h);
            } else {
                boolean outline = path.startsWith("container/slot/"), full = path.endsWith("progress") || path.endsWith("bubbles");
                int[] out = pic.px.clone();
                for (int i = 0; i < out.length; i++) {
                    int c = out[i] & 0xFFFFFF;
                    if (out[i] >>> 24 < 20 || c == WindowPlan.PANEL) out[i] = 0;
                    else if (outline) out[i] = s.ink(0.34f);
                    else if (full && c == WindowPlan.LIGHT) out[i] = s.still | 0xFF000000;
                    else if (WindowPlan.plain(c)) out[i] = tone(c, s);
                }
                b = keep(k, out, pic.w, pic.h);
            }
            READY.remove(k);
            READY.put(known, b);
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, b.id, x, y, (float) u, (float) v, w, h, tw, th, color);
        return true;
    }

    /** Only what is drawn on one of the game's buttons: the book, the crafting table. */
    private static void icon(DrawContext ctx, Skin s, String path, int x, int y, int w, int h) {
        Key k = new Key(path, 1, 0, w, h);
        Baked b = READY.get(k);
        if (b == null) {
            path = path.replace("_highlighted", "");
            Picture pic = picture(Identifier.ofVanilla("textures/gui/sprites/" + path + ".png"));
            if (pic == null) return;
            int[] out = pic.px.clone();
            var many = new HashMap<Integer, Integer>();
            for (int c : out) if (c >>> 24 > 128) many.merge(c, 1, Integer::sum);
            int ground = many.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(0);
            boolean book = path.endsWith("/button"), grid = path.contains("overlay");
            int e = book ? 3 : 2;
            for (int i = 0; i < out.length; i++) {
                int px = i % pic.w, py = i / pic.w;
                if (px < e || py < e || px >= pic.w - e || py >= pic.h - e || out[i] == ground || book && (out[i] & 0xFFFFFF) == WindowPlan.PANEL) out[i] = 0;
                else if (grid && out[i] != 0) out[i] = s.ink(0.18f);
            }
            b = keep(k, out, pic.w, pic.h);
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, b.id, x, y, 0f, 0f, w, h, w, h);
    }

    /** state: 0 usual, 1 under the mouse, 2 chosen, 3 off, 4 cannot be made, 5 a field for light letters. */
    private static void tile(DrawContext ctx, Skin s, float x, float y, float w, float h, int state) {
        if (state != 1 && state != 2) { still(ctx, s, (int) x, (int) y, (int) w, (int) h, state, 0); return; }
        Gfx g = gfx(ctx);
        g.begin();
        float r = s.square() ? 0 : Math.min(4, h / 4), hair = s.square() ? 1 : g.hair();
        g.rrect(x + 0.5f, y + 0.5f, w - 1, h - 1, r, Ui.fade(s.accent, state == 1 ? 0.42f : 0.62f));
        frame(g, x + 0.5f, y + 0.5f, w - 1, h - 1, r, hair, s.accent);
        g.end();
    }

    /** A button or a tab that does not change its colour: painted once and drawn as one picture, however many there are. */
    private static void still(DrawContext ctx, Skin s, int x, int y, int w, int h, int state, int corners) {
        int extra = corners == 0 ? 0 : 6;
        if (!fits(w + extra, h + extra, madeF)) throw new IllegalArgumentException("Invalid window dimensions");
        Key k = new Key("still", state, corners, w, h);
        Baked b = READY.get(k);
        if (b == null) {
            int f = madeF, in = Math.round(0.5f * f), wide = (w - 1) * f, high = (h - 1) * f;
            SkinCanvas c = new SkinCanvas(w * f, h * f);
            if (corners != 0) {
                int r = s.square() ? 0 : 6 * f, col = state == 10 ? s.panel() : Ui.fade(s.panel(), 0.6f);
                boolean side = corners == (Gfx.TL | Gfx.BL), top = corners == (Gfx.TL | Gfx.TR);
                // the side at the window has no round corners: it is painted beyond the picture
                SkinCanvas whole = new SkinCanvas(c.w + (side ? r : 0), c.h + (side ? 0 : r));
                whole.round(in, 0, wide + (side ? r : 0), h * f + (side ? 0 : r), r, col, col);
                int down = side || top ? 0 : r;
                for (int j = 0; j < c.h; j++) for (int i = 0; i < Math.min(c.w, in + wide); i++) c.c[j * c.w + i] = whole.c[(j + down) * whole.w + i];
            } else {
                int fill = switch (state) { case 3 -> s.ink(0.04f); case 4 -> 0x40E5484D; case 5 -> s.ink(0.62f); default -> s.ink(0.11f); };
                int edge = switch (state) { case 3 -> s.ink(0.08f); case 4 -> 0x90E5484D; default -> s.ink(0.2f); };
                float r = s.square() ? 0 : Math.min(4, h / 4f) * f;
                c.round(in, in, wide, high, r, fill, fill);
                c.ring(in, in, wide, high, r, s.square() ? f : f >= 3 ? 2 : 1, edge, edge);
            }
            b = keep(k, c.c, c.w, c.h);
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, b.id, x, y, 0f, 0f, w, h, w, h);
    }

    private static void frame(Gfx g, float x, float y, float w, float h, float r, float t, int c) {
        if (r > 0) { g.outline(x, y, w, h, r, t, c, c); return; }
        g.rect(x, y, w, t, c);
        g.rect(x, y + h - t, w, t, c);
        g.rect(x, y + t, t, h - 2 * t, c);
        g.rect(x + w - t, y + t, t, h - 2 * t, c);
    }

    private static void tab(DrawContext ctx, Skin s, float x, float y, float w, float h, int corners, boolean chosen) {
        still(ctx, s, (int) x, (int) y, (int) w, (int) h, chosen ? 10 : 11, corners);
        if (!chosen) return;
        // the chosen one is marked on the side away from the window
        Gfx g = gfx(ctx);
        g.begin();
        float r = s.square() ? 0 : 0.75f;
        if (corners == (Gfx.TL | Gfx.BL)) g.rrect(x + 2.5f, y + 6, 1.5f, h - 12, r, s.accent);
        else g.rrect(x + 7, corners == (Gfx.TL | Gfx.TR) ? y + 2 : y + h - 3.5f, w - 14, 1.5f, r, s.accent);
        g.end();
    }

    private static void thumb(DrawContext ctx, Skin s, float x, float y, float w, float h, boolean off) {
        Gfx g = gfx(ctx);
        g.begin();
        g.rrect(x + 1, y + 0.5f, w - 2, h - 1, s.square() ? 0 : Math.min(3, w / 3), off ? s.ink(0.14f) : Ui.fade(s.accent, 0.85f));
        g.end();
    }

    private static void plate(DrawContext ctx, Skin s, float x, float y, float w, float h, boolean lit) {
        Gfx g = gfx(ctx);
        g.begin();
        float r = s.square() ? 0 : 6;
        g.rrect(x, y, w, h, r, Ui.fade(s.panel() | 0xFF000000, Math.max(0.8f, s.opacity)));
        frame(g, x, y, w, h, r, s.square() ? 1 : g.hair(), lit ? s.accent : s.ink(0.22f));
        g.end();
    }

    /** The ground of the words about an item; always dark, because the words are light. */
    public static void tooltip(DrawContext ctx, Skin s, float x, float y, float w, float h) {
        Gfx g = gfx(ctx);
        g.begin();
        float r = s.square() ? 0 : 5;
        int base = switch (s.look) { case "Slate", "Pixel" -> 0x1B1C21; case "Night sky" -> 0x0E1026; case "Parchment" -> 0x2C2013; case "Frost" -> 0x232A38; default -> 0x111217; };
        g.rrect(x, y, w, h, r, dark(base, 0.95f));
        if (s.square()) frame(g, x, y, w, h, 0, 1, Ui.fade(s.accent, 0.75f));
        else g.outline(x, y, w, h, r, g.hair(), Ui.fade(s.accent, 0.95f), Ui.fade(s.accent, 0.35f));
        g.end();
    }

    /** The slot under the mouse; x and y are the corner of its item, k is how much of it is seen. */
    public static void chosen(DrawContext ctx, Skin s, float x, float y, float k) {
        Gfx g = gfx(ctx);
        g.begin();
        int a = Ui.fade(s.accent, k);
        float e = 18;
        x -= 1;
        y -= 1;
        switch (s.look) {
            case "Minimal" -> {
                g.glow(x + e / 2, y + e - 2, e * 0.75f, e * 0.42f, Ui.fade(a, 0.55f));
                g.rrect(x + 3, y + e - 2, e - 6, 1.5f, 0.75f, a);
            }
            case "Pixel", "Slate", "Parchment" -> {
                g.rect(x, y, e, e, Ui.fade(a, 0.34f));
                frame(g, x, y, e, e, 0, 1, a);
            }
            case "Neon", "Islands" -> {
                g.glow(x + e / 2, y + e / 2, e * 0.9f, e * 0.9f, Ui.fade(a, 0.5f));
                g.rrect(x + 0.5f, y + 0.5f, e - 1, e - 1, 4.5f, Ui.fade(a, 0.32f));
                g.outline(x + 0.5f, y + 0.5f, e - 1, e - 1, 4.5f, 1, a, a);
            }
            default -> {
                g.rrect(x + 0.5f, y + 0.5f, e - 1, e - 1, 4, Ui.fade(a, 0.42f));
                g.outline(x + 0.5f, y + 0.5f, e - 1, e - 1, 4, g.hair(), Ui.fade(Ui.mix(s.accent, Ui.WHITE, 0.45f), 0.95f * k), a);
            }
        }
        g.end();
    }
}
