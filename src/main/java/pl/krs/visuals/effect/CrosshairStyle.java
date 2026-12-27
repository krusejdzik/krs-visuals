package pl.krs.visuals.effect;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.util.Lang;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.BitSet;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** The look of a crosshair: what is drawn, the ready-made ones, and the short code that friends can exchange. Lengths are GUI pixels. */
public record CrosshairStyle(String shape, double size, double gap, double length, double thickness, double turn, boolean dot, double dotSize,
                             boolean outline, boolean theme, int color, String pixels) {
    public static final int GRID = 15;
    static final String[] SHAPES = {"Cross", "T shape", "X shape", "Three arms", "Circle", "Circle and cross", "Square", "Corners", "Rhombus", "Chevron", "Arrows", "Side bars", "Only dot", "Own drawing"};

    public record Named(String name, String english, CrosshairStyle style) {
        public String label() { return Lang.t(name, english); }
    }

    // ------------------------------------------------------------------ drawing

    private record Bar(double x0, double y0, double x1, double y1, double deg) {}

    private List<Bar> bars(double open) {
        List<Bar> l = new ArrayList<>();
        double g = gap + open, e = g + length, h = thickness / 2;
        switch (shape) {
            case "Cross" -> { for (int i = 0; i < 4; i++) l.add(new Bar(-h, g, h, e, i * 90)); }
            case "T shape" -> { l.add(new Bar(-h, g, h, e, 0)); l.add(new Bar(-h, g, h, e, 90)); l.add(new Bar(-h, g, h, e, 270)); }
            case "X shape" -> { for (int i = 0; i < 4; i++) l.add(new Bar(-h, g, h, e, 45 + i * 90)); }
            case "Three arms" -> { for (int i = 0; i < 3; i++) l.add(new Bar(-h, g, h, e, i * 120)); }
            case "Circle" -> ring(l, e, 0, 1);
            case "Circle and cross" -> { ring(l, g + length / 2, 0, 1); for (int i = 0; i < 4; i++) l.add(new Bar(-h, g, h, e, i * 90)); }
            case "Square" -> { for (int i = 0; i < 4; i++) l.add(new Bar(-e - h, e - h, e + h, e + h, i * 90)); }
            case "Corners" -> {
                double r = g + length * 0.6, s = Math.min(length, r);
                for (int i = 0; i < 4; i++) { l.add(new Bar(r - s, r - h, r + h, r + h, i * 90)); l.add(new Bar(-r - h, r - h, -r + s, r + h, i * 90)); }
            }
            case "Rhombus" -> { double r = e * 0.75; for (int i = 0; i < 4; i++) l.add(new Bar(-r - h, r - h, r + h, r + h, 45 + i * 90)); }
            case "Chevron" -> { l.add(new Bar(-h, g * 0.5 - h, h, e, 40)); l.add(new Bar(-h, g * 0.5 - h, h, e, -40)); }
            case "Arrows" -> { for (int i = 0; i < 4; i++) for (int s = -1; s <= 1; s += 2) l.add(new Bar(-s * length * 0.35 - h * 1.2, g + length * 0.35 - h, -s * length * 0.35 + h * 1.2, g + length, i * 90 + s * 22)); }
            case "Side bars" -> { for (int i = 0; i < 2; i++) { l.add(new Bar(-h, g, h, e, 90 + i * 180)); l.add(new Bar(-length * 0.5, e, length * 0.5, e + thickness, 90 + i * 180)); } }
            case "Own drawing" -> {
                BitSet b = bits(pixels);
                double o = GRID / 2.0;
                for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) {
                    if (!b.get(y * GRID + x)) continue;
                    int from = x;
                    while (x + 1 < GRID && b.get(y * GRID + x + 1)) x++;
                    l.add(new Bar(from - o, y - o, x + 1 - o, y + 1 - o, 0));
                }
            }
            default -> {}
        }
        if (dot && !shape.equals("Own drawing") || shape.equals("Only dot")) l.add(new Bar(-dotSize / 2, -dotSize / 2, dotSize / 2, dotSize / 2, 0));
        return l;
    }

    private void ring(List<Bar> l, double r, double from, double to) {
        int n = 28;
        double w = (r + thickness / 2) * Math.tan(Math.PI / n) + 0.04;
        for (int i = 0; i < n; i++) if ((i + 0.5) / n >= from && (i + 0.5) / n <= to) l.add(new Bar(-w, r - thickness / 2, w, r + thickness / 2, 180 + (i + 0.5) * 360 / n));
    }

    /** open widens the gap, spin turns the whole; negative inverts what is behind, like the game's own crosshair. */
    public void draw(DrawContext c, double cx, double cy, double scale, double open, double spin, int argb, boolean negative) {
        paint(c, bars(open), cx, cy, scale * size, turn + spin, argb, outline && !negative ? 0.75 : 0, negative);
    }

    /** A part of a circle, clockwise from the top; used for the charge of the weapon. */
    void arc(DrawContext c, double cx, double cy, double r, double to, int argb) {
        List<Bar> l = new ArrayList<>();
        ring(l, r, 0, to);
        paint(c, l, cx, cy, 1, 0, argb, 0, false);
    }

    private static void paint(DrawContext c, List<Bar> bars, double cx, double cy, double scale, double deg, int argb, double edge, boolean negative) {
        var m = c.getMatrices();
        double least = 0.5 / (net.minecraft.client.MinecraftClient.getInstance().getWindow().getScaleFactor() * scale); // a line thinner than a pixel of the screen would vanish
        for (int pass = edge > 0 ? 0 : 1; pass < 2; pass++) {
            double e = pass == 0 ? edge : 0;
            int color = pass == 0 ? (int) ((argb >>> 24) * 0.72) << 24 : argb;
            for (Bar b : bars) {
                m.pushMatrix();
                m.translate((float) cx, (float) cy);
                m.rotate((float) Math.toRadians(deg + b.deg));
                m.scale((float) scale / 32, (float) scale / 32);
                double mx = (b.x0 + b.x1) / 2, my = (b.y0 + b.y1) / 2, w = Math.max(least, (b.x1 - b.x0) / 2) + e, h = Math.max(least, (b.y1 - b.y0) / 2) + e;
                int x0 = at(mx - w), y0 = at(my - h), x1 = at(mx + w), y1 = at(my + h);
                if (negative) c.drawTexture(RenderPipelines.CROSSHAIR, Fx.WHITE, x0, y0, 0, 0, x1 - x0, y1 - y0, 1, 1, 1, 1, color);
                else c.fill(x0, y0, x1, y1, color);
                m.popMatrix();
            }
        }
    }

    private static int at(double v) { return (int) Math.round(v * 32); }

    /** How far the drawing reaches from its middle. */
    public double reach() {
        double r = shape.equals("Own drawing") ? GRID / 2.0 : shape.equals("Only dot") ? dotSize / 2 : gap + length + thickness;
        return r * size;
    }

    // ------------------------------------------------------------------ own drawing and codes

    public static BitSet bits(String hex) {
        try { return BitSet.valueOf(HexFormat.of().parseHex(hex)); } catch (IllegalArgumentException e) { return new BitSet(); }
    }

    public static String hex(BitSet b) { return HexFormat.of().formatHex(b.get(0, GRID * GRID).toByteArray()); }

    /** Rows of text, '#' is a pixel; put in the middle of the grid. */
    private static String art(String... rows) {
        BitSet b = new BitSet();
        int top = (GRID - rows.length) / 2;
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) if (rows[y].charAt(x) == '#') b.set((top + y) * GRID + (GRID - rows[y].length()) / 2 + x);
        return hex(b);
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("shape", shape); o.addProperty("size", size); o.addProperty("gap", gap); o.addProperty("length", length); o.addProperty("thickness", thickness); o.addProperty("turn", turn);
        o.addProperty("dot", dot); o.addProperty("dotSize", dotSize); o.addProperty("outline", outline); o.addProperty("theme", theme); o.addProperty("color", Integer.toHexString(color)); o.addProperty("pixels", pixels);
        return o;
    }

    /** Null when the text is not a crosshair; numbers out of range are cut to it. */
    public static CrosshairStyle fromJson(JsonObject o) {
        try {
            String shape = o.get("shape").getAsString(), pixels = o.get("pixels").getAsString();
            if (!List.of(SHAPES).contains(shape) || pixels.length() > 64) return null;
            return new CrosshairStyle(shape, num(o, "size", 0.5, 4), num(o, "gap", 0, 12), num(o, "length", 0.5, 15), num(o, "thickness", 0.5, 4), num(o, "turn", 0, 90), o.get("dot").getAsBoolean(), num(o, "dotSize", 0.5, 5),
                    o.get("outline").getAsBoolean(), o.get("theme").getAsBoolean(), (int) Long.parseLong(o.get("color").getAsString(), 16), hex(bits(pixels)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static double num(JsonObject o, String key, double min, double max) {
        double v = o.get(key).getAsDouble();
        if (Double.isNaN(v)) throw new IllegalArgumentException(key);
        return Math.max(min, Math.min(max, v));
    }

    private static final String HEAD = "KRS-C1-";

    public String code() {
        try {
            var out = new ByteArrayOutputStream();
            try (var z = new DeflaterOutputStream(out)) { z.write(toJson().toString().getBytes(StandardCharsets.UTF_8)); }
            return HEAD + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    public static CrosshairStyle fromCode(String code) {
        code = code == null ? "" : code.strip();
        if (!code.startsWith(HEAD) || code.length() > 2000) return null;
        try (var z = new InflaterInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(code.substring(HEAD.length()))))) {
            return fromJson(JsonParser.parseString(new String(z.readNBytes(4000), StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ ready-made

    private static final int WHITE = 0xFFFFFFFF, GREEN = 0xFF3DFF7A, RED = 0xFFFF4B55, CYAN = 0xFF35E9FF, YELLOW = 0xFFFFE14A, PINK = 0xFFFF6FD8, ORANGE = 0xFFFF9A3D;

    private static Named of(String name, String english, String shape, double gap, double length, double thickness, double turn, double dot, int color) {
        return new Named(name, english, new CrosshairStyle(shape, 1, gap, length, thickness, turn, dot > 0, dot > 0 ? dot : 1, true, color == 0, color == 0 ? WHITE : color, ""));
    }
    private static Named drawn(String name, String english, int color, String... rows) {
        return new Named(name, english, new CrosshairStyle("Own drawing", 1, 2, 4, 1, 0, false, 1, true, color == 0, color == 0 ? WHITE : color, art(rows)));
    }

    public static final List<Named> READY = List.of(
            of("Klasyczny", "Classic", "Cross", 0, 4.5, 1, 0, 1, WHITE),
            of("Turniejowy", "Tournament", "Cross", 1.5, 3, 1, 0, 0, GREEN),
            of("Precyzyjny", "Precise", "Cross", 2, 2, 0.5, 0, 0.5, CYAN),
            of("Szeroki", "Wide", "Cross", 5, 5, 1, 0, 1, WHITE),
            of("Gruby", "Thick", "Cross", 1.5, 3, 2, 0, 0, YELLOW),
            of("Kropka", "Dot", "Only dot", 0, 1, 1, 0, 2, RED),
            of("Celownik T", "T shape", "T shape", 2, 4, 1, 0, 1, WHITE),
            of("Iks", "X", "X shape", 1.5, 4, 1, 0, 0, RED),
            of("Trójząb", "Trident", "Three arms", 1.5, 4, 1, 0, 1, CYAN),
            of("Kółko", "Circle", "Circle", 1, 4, 0.5, 0, 1, WHITE),
            of("Łowca", "Hunter", "Circle and cross", 3, 5, 0.5, 0, 1, GREEN),
            of("Kwadrat", "Square", "Square", 1, 3.5, 0.5, 0, 1, ORANGE),
            of("Rogi", "Corners", "Corners", 2, 4, 1, 0, 1, 0),
            of("Romb", "Diamond", "Rhombus", 2, 4, 0.5, 0, 1, PINK),
            of("Szewron", "Chevron", "Chevron", 0, 5, 1, 0, 0, RED),
            of("Strzałki", "Arrows", "Arrows", 1.5, 4, 0.5, 0, 1, 0),
            of("Pilot", "Pilot", "Side bars", 3, 4, 1, 0, 1, GREEN),
            of("Wiatrak", "Windmill", "Cross", 2, 4, 1, 25, 1, 0),
            drawn("Serce", "Heart", RED, ".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."),
            drawn("Gwiazda", "Star", YELLOW, "...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."),
            drawn("Czaszka", "Skull", WHITE, ".#####.", "#######", "#..#..#", "#..#..#", "###.###", ".#####.", ".#.#.#."),
            drawn("Uśmiech", "Smile", YELLOW, ".#...#.", ".#...#.", ".......", "#.....#", ".#...#.", "..###.."),
            drawn("Miecz", "Sword", CYAN, "......##", ".....###", "....###.", "#..###..", "######..", ".###....", "####....", "#..#...."),
            drawn("Płatek śniegu", "Snowflake", CYAN, "...#...", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "...#..."));
}
