package pl.krs.visuals.effect;

import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import java.util.HashMap;
import java.util.Map;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.shade;

/** What a shield may look like: a carved one or a drawing of light. The space is that of the shield of the game with its front turned to negative z: the board lies a pixel and a half before the middle, the grip behind it. */
final class ShieldModels {
    static final String[] MODELS = {"Royal shield", "Viking shield", "Dragon shield", "Obsidian shield", "Frost shield", "Magma shield", "Skull shield", "Golden sun"};
    static final String[] LASERS = {"Neon shield", "Honeycomb", "Energy disc", "Rune shield", "Winged shield", "Prism shield"};

    /** One cube of a carved shield, in pixels of the game. */
    private static final float CELL = 0.75f;
    private static final Map<String, HatModel> MADE = new HashMap<>();

    private ShieldModels() {}

    // ------------------------------------------------------------------ carved ones

    private interface Shape { boolean in(int x, int y); }
    /** Colour of the front, level 0 being the board and each next one a cube further out; 0 is empty. */
    private interface Front { int at(int x, int y, int level, boolean rim); }

    private static boolean heater(int x, int y) {
        int ax = Math.abs(x);
        if (y > 13 || y < -14 || y == 13 && ax > 2 && ax < 7) return false;
        return ax <= (y >= -1 ? 8 : 8.4 * Math.sqrt(Math.max(0, 1 - Math.pow((-1 - y) / 13.4, 1.9))));
    }

    private static boolean round(int x, int y, double r) { return x * x + y * y <= r * r; }

    /** The board bends back towards its sides; behind it are planks, two straps and the grip of the game. */
    private static HatModel board(int hx, Shape s, int plank, double bend, Front f) {
        return HatModel.solid(hx, -17, 17, 8, (x, y, z) -> {
            int ax = Math.abs(x), front = -3 + (int) Math.round(x * x * bend);
            if (s.in(x, y)) {
                boolean rim = !s.in(x - 1, y) || !s.in(x + 1, y) || !s.in(x, y - 1) || !s.in(x, y + 1);
                if (z <= front) return f.at(x, y, front - z, rim);
                if (z == front + 1) {
                    if (rim) return f.at(x, y, 0, true);
                    return Math.floorMod(x, 4) == 0 ? shade(plank, .62f) : (y == 7 || y == -6) && ax < 7 ? shade(0x8A8F99, .95f + Voxels.grain(x, y, 0, 4) * .2f) : shade(plank, .95f + Voxels.grain(x, y / 3, 0, 9) * .3f);
                }
            }
            if (z > front && ax <= 1 && Math.abs(y) <= 3 && z <= 6 && (z >= 5 || Math.abs(y) == 3)) return shade(z >= 5 && Math.abs(y) < 3 ? 0x6B3F22 : 0x7C818C, 1 + Voxels.grain(x, y, z, 3) * .2f);
            return 0;
        });
    }

    private static char pic(String[] rows, int x, int y, int top) {
        int r = top - y, c = x + rows[0].length() / 2;
        return r < 0 || r >= rows.length || c < 0 || c >= rows[0].length() ? '.' : rows[r].charAt(c);
    }

    private static final String[] CROWN = {
            "g....g....g",
            "gg..ggg..gg",
            "ggg.ggg.ggg",
            "ggggggggggg",
            "grggbgbggrg",
            "ggggggggggg"};
    private static final String[] EYE = {
            "....ddddd....",
            "..ddyyyyydd..",
            ".dyyoo#ooyyd.",
            "dyyooo#oooyyd",
            "dyyooo#oooyyd",
            ".dyyoo#ooyyd.",
            "..ddyyyyydd..",
            "....ddddd...."};
    private static final String[] FACE = {
            "..ggggggg..",
            ".ggggggggg.",
            "gbbbgggbbbg",
            "geebgggbeeg",
            "geegg#ggeeg",
            "ggggg#ggggg",
            "gggg###gggg",
            "ggggggggggg",
            ".gg#####gg.",
            "..ggggggg.."};
    private static final String[] FLAKE = {
            ".....w.....",
            "...w.w.w...",
            "....www....",
            ".w...w...w.",
            "..ww.w.ww..",
            ".wwwwwwwww.",
            "..ww.w.ww..",
            ".w...w...w.",
            "....www....",
            "...w.w.w...",
            ".....w....."};
    private static final String[] BONES = {
            "ww...........ww",
            "www.........www",
            ".www.......www.",
            "...ww.....ww...",
            "....ww...ww....",
            "......w.w......",
            ".......w.......",
            "......w.w......",
            "....ww...ww....",
            "...ww.....ww...",
            ".www.......www.",
            "www.........www",
            "ww...........ww"};

    /** Metal round the edge, a nail in it every few cubes. */
    private static int metal(int rgb, int x, int y, int level) {
        boolean nail = Math.floorMod(x + 40, 4) == 0 && Math.floorMod(y + 40, 4) == 1;
        return level > 1 || level == 1 && !nail && Math.abs(y) < 0 ? 0 : shade(rgb, (nail ? 1.25f : 1) + Voxels.grain(x, y, level, 6) * .14f + y * .008f);
    }

    private static HatModel make(String name) {
        return switch (name) {
            case "Viking shield" -> board(11, (x, y) -> round(x, y, 11.3), 0x7A5230, .012, (x, y, l, rim) -> {
                double r = Math.hypot(x, y);
                if (r < 4.6 - l * .75 && l <= 4) return shade(mix(0x787F8C, 0xD5DAE3, (y + x * -.5 + 5) / 9), 1 + Voxels.grain(x, y, l, 3) * .1f);
                if (rim || r > 10.2) return metal(0xA3A9B5, x, y, l);
                if (l > 0) return r > 4.6 && r < 5.9 && l == 1 && Math.abs(Math.abs(x) - Math.abs(y)) == 0 ? 0xFFE6E9F0 : 0;
                // eight fields and the joints of the boards under the paint
                int field = (int) Math.floor((Math.atan2(y + .01, x + .01) / Math.PI + 1) * 4);
                float g = 1 + Voxels.grain(x, y / 3, 0, 5) * .22f - (Math.floorMod(x + 40, 4) == 2 ? .16f : 0);
                if (Voxels.grain(x, y, 1, 21) > .46f) return shade(0x8A6238, g);
                return field % 2 == 0 ? accent(Math.min(255, Math.round(205 * g))) : shade(0xEDE5D0, g);
            });
            case "Dragon shield" -> board(10, (x, y) -> heater(x, y) || y > 12 && y <= 15 && Math.abs(x) <= 8 && Math.abs(x) >= 8 - (15 - y), 0x2B2135, .03, (x, y, l, rim) -> {
                char c = pic(EYE, x, y, 5);
                if (l <= 1 && c != '.') return l == 1 && c != 'd' && c != '#' ? c == 'y' ? 0xFFE56BFF : 0xFFFFB8FF : l == 1 && c == '#' ? 0xFF12061C : l == 1 ? shade(0x4A3A5E, 1.1f) : 0xFF8A2BC4;
                if (y > 12) return l <= 1 ? shade(mix(0x3A2C4A, 0xEFE3FF, (y - 11) / 4.0), 1) : 0;
                if (rim) return l <= 1 ? shade(0x5B4A73, 1 + Voxels.grain(x, y, l, 2) * .2f + y * .01f) : 0;
                if (l > 1) return 0;
                // scales like roof tiles; the lower half of each stands out
                int row = Math.floorDiv(y + 60, 3), in = Math.floorMod(y + 60, 3), across = Math.floorMod(x + 60 + (row % 2) * 2, 4);
                boolean tile = in > 0 || across == 1 || across == 2;
                if (l == 1) return in == 0 && (across == 1 || across == 2) ? shade(0x54407A, 1 + y * .012f) : 0;
                return shade(tile ? mix(0x2A1E3C, 0x44335F, in / 2.0) : 0x120B1C, 1 + Voxels.grain(x, y, 0, 8) * .2f + y * .012f);
            });
            case "Obsidian shield" -> board(8, (x, y) -> Math.abs(x) <= 8 && Math.abs(y) <= 14 && Math.abs(x) + Math.abs(y) <= 19, 0x241A35, .02, (x, y, l, rim) -> {
                int ax = Math.abs(x), ay = Math.abs(y);
                if (ax * 1.5 + ay <= 6.5 - l * 1.4 && l <= 3) return shade(mix(0xB13BFF, 0xFFE0FF, (y - x + 5) / 9.0), 1);
                if (l == 1) return ax * 1.5 + ay <= 9 || rim && (ay > 9 || ay < 3) ? shade(0x4B3A6B, 1 + Voxels.grain(x, y, 0, 3) * .2f) : 0;
                if (l > 0) return 0;
                if (rim) return shade(0x3B2C57, 1.05f);
                double f = Math.abs(Voxels.field(x, y, 0, .42, 11));
                return f < .10 ? 0xFFD98BFF : f < .22 ? 0xFF7A35C4 : shade(mix(0x140D20, 0x2E2145, (y + 14) / 28.0), 1 + Voxels.grain(x, y, 0, 12) * .4f);
            });
            case "Frost shield" -> board(9, (x, y) -> {
                int ax = Math.abs(x), ay = Math.abs(y);
                return ax <= 8 - Math.max(0, ay - 7) * .9 && ay <= 15 || ax == 9 && (ay == 4 || ay == 0) || ax <= 9 && ay == 3 && ax > 7;
            }, 0x6FA9D6, .03, (x, y, l, rim) -> {
                if (l <= 1 && pic(FLAKE, x, y, 5) == 'w') return l == 1 ? 0xFFFFFFFF : 0xFFBFE9FF;
                if (rim) return l <= 1 ? shade(mix(0x9ED8FA, 0xFFFFFF, (y + 12) / 26.0), 1) : 0;
                if (l > 0) return 0;
                // cut faces of one large crystal
                int ax = Math.abs(x), ay = Math.abs(y);
                double facet = (x < 0 ? .25 : 0) + (y > 0 ? .3 : 0) + (ax * 1.2 > ay ? .18 : 0);
                return ax == 0 || Math.abs(ax * 1.2 - ay) < .6 ? 0xFFE3F6FF : shade(mix(0x4E9FE0, 0xB9E6FF, facet + .1), 1 + Voxels.grain(x, y, 0, 4) * .08f);
            });
            case "Magma shield" -> board(11, (x, y) -> round(x, y, 11.3), 0x3A2A2A, .014, (x, y, l, rim) -> {
                double r = Math.hypot(x, y);
                if (r < 4.1 - l * .7 && l <= 3) return shade(mix(0xFFF6B0, 0xFF7A1C, r / 4), 1);
                if (r < 5.6) return l <= 1 ? shade(0x3B3236, 1 + Voxels.grain(x, y, l, 5) * .3f) : 0;
                if (rim || r > 10.2) return metal(0x51464C, x, y, l);
                // cooled plates with fire between them
                double f = Math.abs(Voxels.field(x, y, 0, .5, 7));
                if (l == 1) return f > .55 ? shade(0x4A3E42, 1 + Voxels.grain(x, y, 1, 4) * .3f) : 0;
                return l > 0 ? 0 : f < .16 ? 0xFFFFE066 : f < .32 ? 0xFFFF9A26 : f < .5 ? 0xFFC9441A : shade(0x2E2529, 1 + Voxels.grain(x, y, 0, 6) * .3f);
            });
            case "Skull shield" -> {
                HatModel.Cell bone = CrystalModels.skullCell();
                yield board(9, (x, y) -> heater(x, y), 0x4A3326, .02, (x, y, l, rim) -> {
                    // half of the skull stands out of the board
                    if (l > 0 && l <= 4 && Math.abs(x) <= 4 && y >= -4 && y <= 5) { int c = bone.at(x, y - 1, -l); if (c != 0) return c; }
                    if (l <= 1 && pic(BONES, x, y, 6) == 'w') return l == 1 ? shade(0xE6DFCB, 1 + Voxels.grain(x, y, 0, 6) * .15f) : 0xFF8F8570;
                    if (rim) return metal(0x7F8592, x, y, l);
                    if (l > 0) return 0;
                    return shade(mix(0x3B0A12, 0x7E1624, (y + 14) / 28.0), 1 + Voxels.grain(x, y / 2, 0, 3) * .25f);
                });
            }
            case "Golden sun" -> board(12, (x, y) -> {
                double r = Math.hypot(x, y), a = Math.atan2(y, x) / Math.PI * 6;
                return r <= 9 || r <= 12.4 - Math.abs(a - Math.round(a)) * 9;
            }, 0x8A5A22, .012, (x, y, l, rim) -> {
                double r = Math.hypot(x, y);
                char c = pic(FACE, x, y, 5);
                if (c != '.' && l <= (c == '#' && y > -3 ? 3 : 2)) return switch (c) {
                    case 'e' -> l == 2 ? 0 : 0xFF3BE07A;
                    case 'b' -> shade(0xB97A1E, 1);
                    case '#' -> y > -3 ? shade(0xFFE58A, 1) : l == 2 ? 0 : 0xFF7A4A10;
                    default -> shade(mix(0xD9992E, 0xFFE07A, (y + 6) / 11.0), 1 + Voxels.grain(x, y, l, 3) * .12f);
                };
                if (r > 9) return l == 0 ? shade(mix(0xFFDB5A, 0xE07B1E, (r - 9) / 3.4), 1) : 0;
                if (r > 7.9) return l <= 1 ? shade(0xF6C443, 1 + Voxels.grain(x, y, l, 6) * .15f) : 0;
                if (l > 0) return 0;
                int stone = (int) Math.floor((Math.atan2(y, x) / Math.PI + 1) * 6);
                return r > 6.4 ? stone % 3 == 0 ? 0xFF2FD46A : stone % 3 == 1 ? 0xFFE8483E : 0xFF36B6FF : shade(0xB97A1E, 1 + Voxels.grain(x, y, 0, 7) * .2f);
            });
            default -> board(8, (x, y) -> heater(x, y), 0x6B4A2C, .035, (x, y, l, rim) -> {
                char c = pic(CROWN, x, y, 5);
                if (l <= 1 && c != '.') return l == 0 ? 0xFF9A6516 : c == 'r' ? 0xFFE8364E : c == 'b' ? 0xFF36B6FF : shade(mix(0xDE9F2B, 0xFFE98F, y / 5.0), 1);
                if (rim) return l <= 1 ? metal(0xF0BE46, x, y, 0) : 0;
                if (l > 0) return 0;
                if (x == 0 || y == 2) return shade(0xE9B23C, 1);
                float g = 1 + Voxels.grain(x, y, 0, 5) * .12f + y * .008f;
                return x < 0 == y > 2 ? accent(Math.min(255, Math.round(215 * g))) : shade(0xEFEAE0, g);
            });
        };
    }

    static HatModel model(String name) { return MADE.computeIfAbsent(name, ShieldModels::make); }

    // ------------------------------------------------------------------ drawings of light, in pixels of the game

    private static final float[] EDGE = {0, 11, 3, 10.2f, 6.2f, 10.8f, 6.2f, 1, 5.6f, -3.4f, 3.6f, -7.6f, 0, -11};
    private static final float[][] NEON = {EDGE, {0, 8.8f, 3, 8.2f, 4.5f, 8.5f, 4.5f, .8f, 4, -3, 2.6f, -6.2f, 0, -8.6f}, {0, 5.6f, 1.3f, 3, 3, 1.6f, 1.3f, .2f, 0, -5, 0, -5}};
    private static final float[][] SMALL = {{0, 7.4f, 2.4f, 6.8f, 4.4f, 7.2f, 4.4f, .6f, 3.8f, -3, 2.2f, -6, 0, -8.4f}, {0, 5, 1.8f, 2, 0, -5}};
    private static final float[][] WING = {{4.8f, 3, 7, 7.4f, 10.6f, 9.6f, 9.8f, 6.6f, 10.4f, 5, 8.6f, 3.4f, 9, 1.6f, 7, .4f, 7, -1.4f, 4.8f, -2}, {4.8f, 1.6f, 7.2f, 4.6f, 9.8f, 6.6f}, {4.8f, .2f, 6.6f, 1.8f, 8.6f, 3.4f}};
    /** The rim and the inner edge of the cut stone, point against point. */
    private static final float[] RIM = {0, 11, 6.2f, 8.4f, 6.2f, -2, 0, -11, -6.2f, -2, -6.2f, 8.4f}, CUT = {0, 6, 3, 4.6f, 3, -1, 0, -5.6f, -3, -1, -3, 4.6f};
    private static final float[] HEX = new float[12];
    private static final float[] CELLS = cells();
    private static final float[] F = new float[12];

    private static float[] cells() {
        float[] c = new float[80];
        int n = 0;
        for (int row = -3; row <= 3; row++) for (int i = -2; i <= 2; i++) {
            float x = i * 3.7f + (row % 2 == 0 ? 0 : 1.85f), y = row * 3.2f;
            // the outline is a long hexagon itself
            if (Math.abs(x) <= 5.7f && Math.abs(x) * .62f + Math.abs(y) < 11.4f) { c[n++] = x; c[n++] = y; }
        }
        return java.util.Arrays.copyOf(c, n);
    }

    private static int dim(int argb, float k) { return ColorUtil.withAlpha(argb, Math.min(255, Math.round((argb >>> 24) * k))); }

    /** A see-through triangle. */
    private static void tri(LaserPen p, float ax, float ay, float az, int ca, float bx, float by, float bz, int cb, float cx, float cy, float cz, int cc) {
        F[0] = ax; F[1] = ay; F[2] = az; F[3] = bx; F[4] = by; F[5] = bz; F[6] = cx; F[7] = cy; F[8] = cz;
        p.face(F, 0, 1, 2, 2, ca, cb, cc, cc);
    }

    /** The surface inside half an outline and its mirror picture. */
    private static void fill(LaserPen p, float[] half, float y, int middle, int edge) {
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i + 3 < half.length; i += 2)
            tri(p, 0, y, -.6f, middle, half[i] * side, half[i + 1], 0, edge, half[i + 2] * side, half[i + 3], 0, edge);
    }

    /** raised: held up against a blow, when all of it shines more. */
    private static void light(LaserPen p, String design, float core, float soft, double t, int a, int b, boolean raised) {
        float up = raised ? 1.9f : 1, wave = (float) (.75 + .25 * Math.sin(t * 2.4));
        switch (design) {
            case "Honeycomb" -> {
                for (int i = 0; i < CELLS.length; i += 2) {
                    float x = CELLS[i], y = CELLS[i + 1], far = (float) Math.sqrt(x * x + y * y);
                    // a wave runs from the middle to the rim
                    float on = (float) Math.pow(.5 + .5 * Math.cos(far * .55 - t * 2.6), 4), z = far * far * .014f;
                    int col = ColorUtil.lerp(a, b, far / 11), inside = ColorUtil.withAlpha(col, Math.round((16 + 54 * on) * up));
                    for (int k = 0; k < 6; k++) {
                        double w = (k + .5) * Math.PI / 3;
                        HEX[k * 2] = x + (float) Math.cos(w) * 1.92f;
                        HEX[k * 2 + 1] = y + (float) Math.sin(w) * 1.92f;
                    }
                    p.path(HEX, 6, true, z, core * .62f, soft * .6f, dim(col, .5f + .5f * on), dim(col, .5f + .5f * on));
                    for (int k = 0; k < 6; k += 2) {
                        int n = (k + 1) % 6, q = (k + 2) % 6;
                        tri(p, HEX[k * 2], HEX[k * 2 + 1], z, inside, HEX[n * 2], HEX[n * 2 + 1], z, inside, HEX[q * 2], HEX[q * 2 + 1], z, inside);
                    }
                    tri(p, HEX[0], HEX[1], z, inside, HEX[4], HEX[5], z, inside, HEX[8], HEX[9], z, inside);
                }
            }
            case "Energy disc" -> {
                Matrix4f was = new Matrix4f(p.at);
                int skin = ColorUtil.withAlpha(a, Math.round(34 * up * wave)), rim = ColorUtil.withAlpha(b, Math.round(58 * up));
                for (int i = 0; i < 32; i++) {
                    double u = i * Math.PI / 16, v = (i + 1) * Math.PI / 16;
                    tri(p, 0, 0, -1.6f, skin, (float) Math.cos(u) * 8.6f, (float) Math.sin(u) * 8.6f, .8f, rim, (float) Math.cos(v) * 8.6f, (float) Math.sin(v) * 8.6f, .8f, rim);
                }
                for (int i = 0; i < 4; i++) {
                    p.at.set(was).translate(0, 0, i == 0 ? .8f : .4f - i * .45f).rotateX(1.5707964f).rotateY((float) (t * (i % 2 == 0 ? .7 : -1.1) + i));
                    if (i == 0) p.arc(8.6f, 0, 1, 44, core * 1.25f, soft * 1.2f, a, b, false);
                    else for (int k = 0; k < 3; k++) p.arc(8.4f - i * 1.9f, k / 3f, k / 3f + .22f, 10, core * .8f, soft * .7f, i == 2 ? b : a, i == 2 ? a : b, false);
                }
                p.at.set(was).translate(0, 0, -1.6f).rotateZ((float) t).scale(1.25f, 1.1f, .8f);
                p.faces(LaserPen.GEM, LaserPen.GEM_FACES, ColorUtil.withAlpha(b, 90), ColorUtil.withAlpha(a, 50));
                p.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core * .7f, soft * .6f, 0xF0FFFFFF, a);
                p.at.set(was);
            }
            case "Rune shield" -> {
                Matrix4f was = new Matrix4f(p.at);
                for (int i = 0; i < 2; i++) {
                    p.at.set(was).rotateX(1.5707964f);
                    p.arc(i == 0 ? 8.8f : 6.9f, 0, 1, 40, core * (i == 0 ? 1.1f : .7f), soft * (i == 0 ? 1 : .6f), i == 0 ? a : b, i == 0 ? b : a, false);
                }
                // signs walk round between the two circles
                for (int i = 0; i < 10; i++) {
                    p.at.set(was).rotateZ((float) (t * .35 + i * Math.PI / 5)).translate(0, 7.85f, 0);
                    int c = i % 2 == 0 ? b : a;
                    p.edge(-.45f, -.55f, 0, -.45f, .55f, 0, core * .6f, soft * .45f, c, c);
                    if (i % 3 != 0) p.edge(-.45f, .55f, 0, .5f, .1f, 0, core * .6f, soft * .45f, c, c);
                    if (i % 3 != 1) p.edge(-.45f, -.1f, 0, .5f, i % 2 == 0 ? -.55f : .45f, 0, core * .6f, soft * .45f, c, c);
                }
                for (int i = 0; i < 2; i++) {
                    p.at.set(was).translate(0, 0, -.5f - i * .5f).rotateZ((float) (-t * .25 + i * Math.PI));
                    HEX[0] = 0; HEX[1] = 6.9f; HEX[2] = 5.98f; HEX[3] = -3.45f; HEX[4] = -5.98f; HEX[5] = -3.45f;
                    int in = ColorUtil.withAlpha(i == 0 ? a : b, Math.round(20 * up * wave));
                    tri(p, HEX[0], HEX[1], 0, in, HEX[2], HEX[3], 0, in, HEX[4], HEX[5], 0, in);
                    p.path(HEX, 3, true, 0, core * .9f, soft * .8f, i == 0 ? a : b, i == 0 ? b : a);
                }
                p.at.set(was).translate(0, 0, -1).rotateY((float) (t * 1.2)).scale(1.7f);
                p.faces(LaserPen.GEM, LaserPen.GEM_FACES, ColorUtil.withAlpha(b, 80), ColorUtil.withAlpha(a, 40));
                p.wire(LaserPen.GEM, LaserPen.GEM_EDGES, core * .7f, soft * .6f, 0xF0FFFFFF, b);
                p.at.set(was);
            }
            case "Winged shield" -> {
                fill(p, SMALL[0], 1, ColorUtil.withAlpha(b, Math.round(46 * up * wave)), ColorUtil.withAlpha(a, Math.round(14 * up)));
                TotemModels.lines(p, SMALL, .5f, core, soft, a, b);
                Matrix4f was = new Matrix4f(p.at);
                for (int side = -1; side <= 1; side += 2) {
                    // slow beats of the wings
                    p.at.set(was).translate(4.8f * side, 0, 0).rotateY((float) (side * (.22 + .16 * Math.sin(t * 2.2))));
                    for (int n = 0; n < WING.length; n++) {
                        float[] l = WING[n];
                        for (int i = 0; i < l.length; i += 2) { ROW[i] = (l[i] - 4.8f) * side; ROW[i + 1] = l[i + 1]; }
                        p.path(ROW, l.length / 2, n == 0, 0, core * (n == 0 ? .9f : .6f), soft * (n == 0 ? .9f : .5f), n == 0 ? a : b, n == 0 ? b : a);
                    }
                }
                p.at.set(was);
            }
            case "Prism shield" -> {
                for (int i = 0; i < 6; i++) {
                    int j = (i + 1) % 6;
                    // light travels over the cut faces
                    float on = (float) Math.pow(.5 + .5 * Math.cos(i * Math.PI / 3 - t * 1.7), 3);
                    int out = ColorUtil.withAlpha(ColorUtil.lerp(a, b, i % 2), Math.round((18 + 60 * on) * up)), in = ColorUtil.withAlpha(b, Math.round((10 + 26 * on) * up)), mid = ColorUtil.withAlpha(a, Math.round(22 * up * wave));
                    tri(p, RIM[i * 2], RIM[i * 2 + 1], .6f, out, RIM[j * 2], RIM[j * 2 + 1], .6f, out, CUT[i * 2], CUT[i * 2 + 1], -1.2f, in);
                    tri(p, RIM[j * 2], RIM[j * 2 + 1], .6f, out, CUT[j * 2], CUT[j * 2 + 1], -1.2f, in, CUT[i * 2], CUT[i * 2 + 1], -1.2f, in);
                    tri(p, 0, 0, -1.2f, mid, CUT[i * 2], CUT[i * 2 + 1], -1.2f, mid, CUT[j * 2], CUT[j * 2 + 1], -1.2f, mid);
                    p.edge(RIM[i * 2], RIM[i * 2 + 1], .6f, CUT[i * 2], CUT[i * 2 + 1], -1.2f, core * .6f, soft * .5f, a, b);
                }
                p.path(RIM, 6, true, .6f, core * 1.1f, soft, a, b);
                p.path(CUT, 6, true, -1.2f, core * .75f, soft * .7f, 0xE6FFFFFF, b);
            }
            default -> {
                fill(p, EDGE, 1, ColorUtil.withAlpha(b, Math.round(44 * up * wave)), ColorUtil.withAlpha(a, Math.round(12 * up)));
                TotemModels.lines(p, NEON, .6f, core, soft, a, b);
            }
        }
    }

    static void spot(VertexConsumer vc, Matrix4f m, float x, float y) {
        vc.vertex(m.m00() * x + m.m10() * y + m.m30(), m.m01() * x + m.m11() * y + m.m31(), m.m02() * x + m.m12() * y + m.m32()).texture(x / 64, -y / 64);
    }

    /** The surface inside half an outline and its mirror picture, seen from a point within. */
    static void sheet(VertexConsumer vc, Matrix4f m, float[] half, float x, float y) {
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i + 3 < half.length; i += 2) {
            spot(vc, m, x * side, y);
            spot(vc, m, half[i] * side, half[i + 1]);
            spot(vc, m, half[i + 2] * side, half[i + 3]);
            spot(vc, m, half[i + 2] * side, half[i + 3]);
        }
    }

    static void disc(VertexConsumer vc, Matrix4f m, float r) {
        for (int i = 0; i < 16; i++) {
            spot(vc, m, 0, 0);
            for (int k = 0; k < 3; k++) { double w = (i * 2 + k) * Math.PI / 16; spot(vc, m, (float) Math.cos(w) * r, (float) Math.sin(w) * r); }
        }
    }

    /** The surface of a shield of light, for the shine of an enchanted one. */
    private static void shine(VertexConsumer vc, Matrix4f m, String design) {
        switch (design) {
            case "Honeycomb" -> {
                for (int i = 0; i < CELLS.length; i += 2) for (int half = 0; half < 2; half++) for (int k = 0; k < 4; k++) {
                    double w = (half * 3 + k + .5) * Math.PI / 3;
                    spot(vc, m, CELLS[i] + (float) Math.cos(w) * 1.92f, CELLS[i + 1] + (float) Math.sin(w) * 1.92f);
                }
            }
            case "Energy disc" -> disc(vc, m, 8.6f);
            case "Rune shield" -> disc(vc, m, 8.8f);
            case "Prism shield" -> { for (int i = 0; i < 6; i += 2) { spot(vc, m, 0, 0); for (int k = 0; k < 3; k++) spot(vc, m, RIM[(i + k) % 6 * 2], RIM[(i + k) % 6 * 2 + 1]); } }
            default -> sheet(vc, m, design.equals("Winged shield") ? SMALL[0] : EDGE, 0, 1);
        }
    }

    private static final float[] ROW = new float[40];
    private static final Matrix4f SAME = new Matrix4f();
    private static final org.joml.Vector4f V4 = new org.joml.Vector4f();

    /** wash: a colour laid over all of it, its alpha being how much. flat: seen without perspective, as an icon. */
    static void draw(boolean laser, String design, MatrixStack m, TotemModels.Out out, int light, int a, int b, int wash, boolean flat, boolean raised, boolean glint) {
        m.push();
        if (laser) {
            float k = (wash >>> 24) / 255f;
            int ca = ColorUtil.lerp(a, wash | 0xFF000000, k), cb = ColorUtil.lerp(b, wash | 0xFF000000, k * .85f);
            out.draw(Render3D.GLOW, (e, vc) -> {
                Matrix4f at = e.getPositionMatrix();
                LaserPen p = LaserPen.of(SAME, vc);
                p.flat = flat;
                p.at.set(at).scale(1 / 16f).translate(0, 0, -1.5f);
                float s = at.getColumn(1, V4).length();
                light(p, design, (flat ? .022f : .013f) * s, (flat ? .06f : .046f) * s, flat ? .5 : (System.nanoTime() / 1_000_000 % 1_000_000) / 1000.0, ca, cb, raised);
                p.flat = false;
            });
            if (glint) out.draw(Render3D.GLINT_LIGHT, (e, vc) -> shine(vc, new Matrix4f(e.getPositionMatrix()).scale(1 / 16f).translate(0, 0, -1.6f), design));
        } else {
            HatModel h = model(design);
            m.scale(CELL / 16, CELL / 16, CELL / 16);
            out.draw(Fx.solid(), (e, vc) -> {
                MatrixStack own = new MatrixStack();
                own.peek().copy(e);
                HatModel.wash = wash;
                h.draw(own, vc, light, a | 0xFF000000, 255);
                HatModel.wash = 0;
            });
            if (glint) out.draw(RenderLayers.entityGlint(), (e, vc) -> h.glint(e.getPositionMatrix(), vc, CELL));
        }
        m.pop();
    }
}
