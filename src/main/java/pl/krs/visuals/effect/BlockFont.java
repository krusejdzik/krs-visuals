package pl.krs.visuals.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;

import java.io.InputStreamReader;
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
    private static Map<Integer, Glyph> glyphs;

    private BlockFont() {}

    static Glyph get(int code) {
        if (glyphs == null) load();
        if (Character.isWhitespace(code)) return EMPTY;
        return glyphs.computeIfAbsent(code, BlockFont::system);
    }

    private static void load() {
        glyphs = new HashMap<>();
        var files = MinecraftClient.getInstance().getResourceManager();
        try (var in = new InputStreamReader(files.open(Identifier.of("minecraft", "font/include/default.json")), StandardCharsets.UTF_8)) {
            for (JsonElement e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("providers")) {
                JsonObject p = e.getAsJsonObject();
                if (!p.get("type").getAsString().equals("bitmap")) continue;
                try (var pic = files.open(Identifier.of(p.get("file").getAsString()).withPrefixedPath("textures/")); NativeImage img = NativeImage.read(pic)) {
                    sheet(img, p.getAsJsonArray("chars"), p.has("height") ? p.get("height").getAsInt() : 8, p.get("ascent").getAsInt());
                }
            }
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS font: {}", e.toString());
        }
    }

    private static void sheet(NativeImage img, JsonArray rows, int height, int ascent) {
        int cols = rows.get(0).getAsString().codePointCount(0, rows.get(0).getAsString().length());
        int cw = img.getWidth() / cols, ch = img.getHeight() / rows.size(), width = Math.max(1, cw * height / ch);
        for (int r = 0; r < rows.size(); r++) {
            int[] codes = rows.get(r).getAsString().codePoints().toArray();
            for (int c = 0; c < codes.length; c++) {
                if (codes[c] == 0 || glyphs.containsKey(codes[c])) continue;
                int ox = c * cw, oy = r * ch;
                Glyph g = trim(width, height, ascent, (x, y) -> img.getColorArgb(ox + (2 * x + 1) * cw / (2 * width), oy + (2 * y + 1) * ch / (2 * height)) >>> 24 > 96);
                if (g != null) glyphs.put(codes[c], g);
            }
        }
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
