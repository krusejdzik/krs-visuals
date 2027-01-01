package pl.krs.visuals.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.Png;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Letters as grids of pixels, taken from the font of the game; what it lacks is drawn with a font of the system. */
final class BlockFont {
    /** top is the row of the first pixels, counted upwards from the line the letters stand on. */
    record Glyph(int w, int h, int top, boolean[] px) {
        boolean at(int x, int y) { return x >= 0 && y >= 0 && x < w && y < h && px[y * w + x]; }
    }

    private static final Glyph EMPTY = new Glyph(3, 0, 0, new boolean[0]);
    private static final int MAX_GLYPHS = 65536;
    private static Map<Integer, Glyph> glyphs;

    private BlockFont() {}

    static void forget() { glyphs = null; }

    static Glyph get(int code) {
        if (glyphs == null) load();
        if (Character.isWhitespace(code)) return EMPTY;
        if (glyphs.size() >= MAX_GLYPHS) return glyphs.getOrDefault(code, EMPTY);
        return glyphs.computeIfAbsent(code, BlockFont::system);
    }

    private static void load() {
        glyphs = new HashMap<>();
        var files = MinecraftClient.getInstance().getResourceManager();
        try (var in = files.open(Identifier.of("minecraft", "font/include/default.json"))) {
            var json = Bounded.json(new String(Bounded.read(in, 1 << 20), StandardCharsets.UTF_8));
            long pixels = 16L << 20;
            int remaining = 8 << 20, sheets = 0;
            for (JsonElement e : json.getAsJsonObject().getAsJsonArray("providers")) {
                JsonObject p = e.getAsJsonObject();
                if (!p.get("type").getAsString().equals("bitmap")) continue;
                if (++sheets > 64 || pixels <= 0 || remaining <= 0 || glyphs.size() >= MAX_GLYPHS) break;
                try (var pic = files.open(Identifier.of(p.get("file").getAsString()).withPrefixedPath("textures/"));
                     NativeImage img = Png.texture(pic, 4096)) {
                    pixels -= (long) img.getWidth() * img.getHeight();
                    if (pixels < 0) break;
                    remaining -= sheet(img, p.getAsJsonArray("chars"), p.has("height") ? p.get("height").getAsInt() : 8,
                            p.get("ascent").getAsInt(), remaining);
                }
            }
        } catch (IOException | RuntimeException e) {
            KrsVisuals.LOGGER.warn("KRS font: {}", e.toString());
        }
    }

    /** Bound resampling too. A small source texture can request huge output glyphs. */
    static int cellWidth(int w, int h, int cols, int rows, int height, int ascent) {
        if (w > 4096 || h > 4096 || height < 1 || height > 128 || ascent < -128 || ascent > height
                || cols < 1 || rows < 1 || cols > w || rows > h || (long) cols * rows > MAX_GLYPHS) return 0;
        int width = Math.max(1, w / cols * height / (h / rows));
        return width <= 128 && (long) cols * rows * width * height <= 4_194_304L ? width : 0;
    }

    private static int sheet(NativeImage img, JsonArray rows, int height, int ascent, int remaining) {
        if (rows.isEmpty()) return 0;
        String first = rows.get(0).getAsString();
        int cols = first.codePointCount(0, first.length());
        int width = cellWidth(img.getWidth(), img.getHeight(), cols, rows.size(), height, ascent);
        if (width == 0) return 0;
        int area = cols * rows.size() * width * height;
        if (area > remaining) return 0;
        int cw = img.getWidth() / cols, ch = img.getHeight() / rows.size();
        for (int r = 0; r < rows.size(); r++) {
            int[] codes = rows.get(r).getAsString().codePoints().limit(cols).toArray();
            for (int c = 0; c < codes.length; c++) {
                if (glyphs.size() >= MAX_GLYPHS) return area;
                if (codes[c] == 0 || glyphs.containsKey(codes[c])) continue;
                int ox = c * cw, oy = r * ch;
                Glyph g = trim(width, height, ascent, (x, y) -> img.getColorArgb(ox + (2 * x + 1) * cw / (2 * width), oy + (2 * y + 1) * ch / (2 * height)) >>> 24 > 96);
                if (g != null) glyphs.put(codes[c], g);
            }
        }
        return area;
    }

    private interface Grid { boolean at(int x, int y); }

    /** Cuts off the empty columns on both sides. */
    private static Glyph trim(int w, int h, int top, Grid grid) {
        int a = w, b = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (grid.at(x, y)) { a = Math.min(a, x); b = Math.max(b, x); }
        if (b < 0) return null;
        boolean[] px = new boolean[(b - a + 1) * h];
        for (int y = 0; y < h; y++) for (int x = a; x <= b; x++) px[y * (b - a + 1) + x - a] = grid.at(x, y);
        return new Glyph(b - a + 1, h, top, px);
    }

    private static Glyph system(int code) {
        try {
            var img = new java.awt.image.BufferedImage(20, 18, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var g = img.createGraphics();
            g.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12));
            g.setColor(java.awt.Color.WHITE);
            g.drawString(new String(Character.toChars(code)), 2, 12);
            g.dispose();
            Glyph made = trim(20, 18, 11, (x, y) -> img.getRGB(x, y) >>> 24 > 110);
            return made == null ? EMPTY : made;
        } catch (Throwable t) {
            return EMPTY;
        }
    }
}
