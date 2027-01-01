package pl.krs.visuals.effect;

import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.krs.visuals.effect.HatModel.Paint;
import pl.krs.visuals.effect.HatModel.Side;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntFunction;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/**
 * The pets of {@link Companion}: painted parts and how each kind moves them. All designs are original.
 * A pet is a tree of joints; one unit is one model pixel, x to its right, y up, the front at negative z. Angles are radians:
 * positive x looks up, positive y turns to its left, positive z raises its right side.
 */
final class Pets {
    static final String[] NAMES = {"Ghost", "Dragon", "Bee", "Owl", "Fox spirit", "Cat", "Axolotl", "Penguin", "Panda", "Phoenix", "Jellyfish",
            "Robot", "Bat", "Slime", "Turtle", "Light orb"};

    private Pets() {}

    interface Tint { int at(double phase, double alpha); }

    /** What the pet does in this frame. */
    static final class Pose {
        /** Seconds; the wing beat in turns, its speed already summed up; 0-1 how fast it flies; -1..1 hanging back in a turn and while rising. */
        double t, beat, run, lag, lift;
        double headYaw, headPitch, headRoll, sleep;
        /** Progress of its own trick, or -1; a paw raised to wave, 0-1. */
        double trick = -1, wave;
        /** 0 open, 1 closed, 2 smiling. */
        int eyes;
        int light, accent, alpha = 255;
        double pixel;
        Tint tint;
        Render3D.Ctx c;

        /** 0 at both ends of the trick, 1 while it lasts. */
        double hold() { return trick < 0 ? 0 : soft(trick / 0.18) * soft((1 - trick) / 0.18); }

        void put(HatModel m, Matrix4f at) { put(m, at, alpha, light); }
        void put(HatModel m, Matrix4f at, int alpha, int light) {
            if (alpha <= 2) return;
            c.matrices.push();
            c.matrices.multiplyPositionMatrix(at);
            m.draw(c.matrices, c.buffer(alpha >= 255 ? Fx.solid() : Fx.clear()), light, accent, Math.min(255, alpha));
            c.matrices.pop();
        }

        void dot(Matrix4f at, double x, double y, double z, double r, int argb) {
            Vec3d p = point(at, x, y, z);
            Render3D.glowDot(c, p.x, p.y, p.z, r * pixel, argb);
        }
        Vec3d point(Matrix4f at, double x, double y, double z) {
            Vector3f v = at.transformPosition(new Vector3f((float) x, (float) y, (float) z));
            return new Vec3d(v.x + c.camera.x, v.y + c.camera.y, v.z + c.camera.z);
        }
    }

    static double soft(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    static double hash(double n) { double v = Math.sin(n * 127.1 + 11.7) * 43758.5453; return v - Math.floor(v); }
    private static double sin(double turns) { return Math.sin(turns * Math.PI * 2); }

    /** A joint at an offset of another one, turned by these angles. */
    private static Matrix4f on(Matrix4f m, double x, double y, double z, double rx, double ry, double rz) {
        return new Matrix4f(m).translate((float) x, (float) y, (float) z).rotateY((float) ry).rotateX((float) rx).rotateZ((float) rz);
    }
    private static Matrix4f sized(Matrix4f m, double x, double y, double z) { return new Matrix4f(m).scale((float) x, (float) y, (float) z); }
    private static Matrix4f head(Pose p, Matrix4f m, double x, double y, double z) { return on(m, x, y, z, p.headPitch, p.headYaw, p.headRoll); }

    static void draw(String name, Pose p, Matrix4f m) {
        switch (name) {
            case "Dragon" -> dragon(p, m);
            case "Bee" -> bee(p, m);
            case "Owl" -> owl(p, m);
            case "Fox spirit" -> fox(p, m);
            case "Cat" -> cat(p, m);
            case "Axolotl" -> axolotl(p, m);
            case "Penguin" -> penguin(p, m);
            case "Panda" -> panda(p, m);
            case "Phoenix" -> phoenix(p, m);
            case "Jellyfish" -> jellyfish(p, m);
            case "Robot" -> robot(p, m);
            case "Bat" -> bat(p, m);
            case "Slime" -> slime(p, m);
            case "Turtle" -> turtle(p, m);
            case "Light orb" -> orb(p, m);
            default -> ghost(p, m);
        }
    }

    /** Seconds its own trick takes. */
    static double trickTime(String name) {
        return switch (name) { case "Panda", "Cat" -> 3.6; case "Bat", "Turtle" -> 3.2; case "Slime" -> 1.6; case "Jellyfish" -> 2.2; default -> 2.8; };
    }

    /** The bubble at the nose of a sleeping pet. */
    private static void bubble(Pose p, Matrix4f m, double x, double y, double z) {
        if (p.sleep < 0.6) return;
        double k = (p.t * 0.34) % 1, s = soft(k / 0.75) * (k > 0.93 ? 1 + (k - 0.93) * 4 : 1);
        if (k < 0.97) p.put(BUBBLE, sized(on(m, x + s, y - s * 0.4, z - s * 1.6, 0, 0, 0), s, s, s), (int) (130 * p.sleep), p.light);
    }

    // ------------------------------------------------------------------ paints

    /** Fur, skin or metal: lighter above, darker towards the bottom, a lit upper edge and a little unevenness. */
    private static float light(Side s, int u, int v, int w, int h) {
        float k = switch (s) { case TOP -> 1.09f; case BOTTOM -> 0.72f; default -> 1.02f - 0.16f * v / Math.max(1, h - 1); };
        if (s != Side.TOP && s != Side.BOTTOM && h > 3 && v == 0) k += 0.05f;
        return k + (noise(u, v, s.ordinal() * 3 + w) - 0.5f) * 0.07f;
    }
    private static Paint coat(int rgb) { return (s, u, v, w, h) -> shade(rgb, light(s, u, v, w, h)); }
    private static Paint own(int brightness) { return (s, u, v, w, h) -> accent(Math.max(0, Math.min(255, Math.round(brightness * light(s, u, v, w, h))))); }

    private static Map<Character, Integer> key(Object... pairs) {
        Map<Character, Integer> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((Character) pairs[i], (Integer) pairs[i + 1]);
        return m;
    }

    private static final int DARK = 0xFF1E1A26;

    /**
     * A picture on the front, the rest painted with the other paint. A and B are the upper pixels of an eye, E and F the middle ones, C and D the lower ones;
     * they are drawn for open, closed and smiling eyes. Letters of the key hold a colour; anything else is the coat.
     */
    private static Paint face(Paint rest, int eyes, int iris, Map<Character, Integer> key, String... rows) {
        return (s, u, v, w, h) -> {
            if (s != Side.FRONT || v >= rows.length || u >= rows[v].length()) return rest.at(s, u, v, w, h);
            char ch = rows[v].charAt(u);
            Integer col = switch (ch) {
                case 'A' -> eyes == 0 ? (Integer) 0xFFFFFFFF : eyes == 2 ? (Integer) DARK : null;
                case 'B' -> eyes == 1 ? null : (Integer) DARK;
                case 'E', 'F' -> eyes == 0 ? (Integer) DARK : null;
                case 'C' -> eyes == 2 ? null : (Integer) DARK;
                case 'D' -> eyes == 2 ? null : eyes == 1 ? (Integer) DARK : (Integer) iris;
                default -> key.get(ch);
            };
            return col == null ? rest.at(s, u, v, w, h) : 0xFF000000 | col;
        };
    }

    private static HatModel[] looks(IntFunction<HatModel> make) { return new HatModel[]{make.apply(0), make.apply(1), make.apply(2)}; }

    private static HatModel m() { return new HatModel(); }
    /** A box and its reflection on the other side. */
    private static HatModel pair(HatModel m, double x0, double y0, double z0, double x1, double y1, double z1, Paint p) {
        return m.box(x0, y0, z0, x1, y1, z1, p).box(-x1, y0, z0, -x0, y1, z1, p);
    }
    private static HatModel side(HatModel m, int s, double x0, double y0, double z0, double x1, double y1, double z1, Paint p) {
        return m.box(Math.min(s * x0, s * x1), y0, z0, Math.max(s * x0, s * x1), y1, z1, p);
    }

    /** Colour of a wing pixel: i from the shoulder outwards, j from the front edge backwards; 0 is a hole. */
    private interface Feather { int at(int i, int j); }

    /** A thin flat wing lying to the side s, its front edge at z 0. */
    private static HatModel wing(int s, int len, int chord, double thick, Feather f) {
        return side(m(), s, 0, -thick / 2, 0, len, thick / 2, chord, (d, u, v, w, h) -> {
            int i = s > 0 ? u : w - 1 - u;
            return switch (d) {
                case TOP -> f.at(i, v);
                case BOTTOM -> {
                    int c = f.at(i, h - 1 - v);
                    yield c == 0 ? 0 : (c & 0xFF000000) == HatModel.ACCENT ? accent((c & 255) * 4 / 5) : shade(c & 0xFFFFFF, 0.8f);
                }
                case FRONT -> f.at(w - 1 - i, 0);
                default -> 0;
            };
        });
    }
    private static HatModel[] both(IntFunction<HatModel> make) { return new HatModel[]{make.apply(1), make.apply(-1)}; }

    private static final HatModel BUBBLE = m().box(-1.4, -1.4, -1.4, 1.4, 1.4, 1.4, (s, u, v, w, h) -> u == 0 && v == 0 ? 0xFFFFFFFF : 0xFFBFE6FF);

    // ------------------------------------------------------------------ ghost

    private static final Paint SHEET = coat(0xF3F4FF);
    private static final HatModel[] GHOST = looks(e -> m().box(-5, -4, -4.5, 5, 6, 4.5, face(SHEET, e, 0x5B4B8A, key('p', 0xFFB6CB, 'o', 0x5A4A6E, 'r', 0xE58AA6),
            "..........", "..........", "..AB..AB..", "..EF..EF..", "..CD..CD..", ".pp.oo.pp.", "....or....", "..........", "..........", ".........."))
            .box(-4, 6, -3.5, 4, 7, 3.5, SHEET));
    private static final HatModel GHOST_SCARF = m().box(-5.4, -2.6, -4.9, 5.4, -0.9, 4.9, (s, u, v, w, h) -> accent(v == 0 ? 235 : (u + v) % 4 == 0 ? 165 : 200)).box(2, -3.2, -5.5, 4.2, -0.6, -4.8, own(245));
    private static final HatModel SCARF_END = m().box(-1.1, -3, -0.3, 1.1, 0, 0.3, (s, u, v, w, h) -> accent(v == h - 1 ? 150 : 215));
    private static final HatModel GHOST_HEM = m().box(-1.3, -2.6, -0.8, 1.3, 0.3, 0.8, coat(0xE3E5F8)).box(-0.8, -3.6, -0.6, 0.8, -2.6, 0.6, coat(0xCFD3EE));
    private static final HatModel GHOST_ARM = m().box(-1.1, -3.2, -1.1, 1.1, 0.6, 1.1, SHEET);

    /** Its trick: it fades away, and comes back with a spin. */
    private static void ghost(Pose p, Matrix4f m) {
        double k = p.trick < 0 ? 0 : p.trick, gone = soft(k / 0.3) * soft((1 - k) / 0.35);
        int was = p.alpha;
        p.alpha = (int) (238 * (1 - 0.94 * gone));
        if (gone > 0.02) {
            m = on(m, 0, 0, 0, 0, Math.PI * 4 * soft(k), 0);
            for (int i = 0; i < 9; i++) p.dot(m, 7 * sin(i / 9.0 + p.t * 0.4), -3 + 9 * hash(i), 7 * sin(i / 9.0 + 0.25 + p.t * 0.4), 0.9 * gone, p.tint.at(i / 9.0, 0.8 * gone));
        }
        double sway = 0.10 * Math.sin(p.t * 2.1);
        Matrix4f low = on(m, 0, 0, 0, p.headPitch * 0.5, p.headYaw * 0.5, p.headRoll * 0.7);
        p.put(GHOST[p.eyes], low);
        for (int i = 0; i < 12; i++) {
            double x = i < 4 ? -3.75 + i * 2.5 : i < 8 ? -3.75 + (i - 4) * 2.5 : i < 10 ? -4.3 : 4.3, z = i < 4 ? -3.75 : i < 8 ? 3.75 : i % 2 == 0 ? -1.3 : 1.3;
            double wave = 0.16 * Math.sin(p.t * 3.4 + i * 1.9);
            Matrix4f hem = i < 8 ? on(low, x, -4, z, wave + 0.5 * p.run, 0, p.lag * 0.4) : on(on(low, x, -4, z, 0.5 * p.run, 0, 0), 0, 0, 0, wave, Math.PI / 2, 0);
            p.put(GHOST_HEM, sized(hem, 1, 1 + 0.22 * sin(i / 12.0 + p.t * 0.55), 1));
        }
        p.put(GHOST_SCARF, low);
        Matrix4f e1 = on(low, 3.2, -2.4, 4.9, -0.35 - 0.9 * p.run - sway, 0, p.lag * 0.5 + 0.25);
        p.put(SCARF_END, e1);
        p.put(SCARF_END, on(e1, 0, -2.8, 0, -0.2 + 0.25 * Math.sin(p.t * 5 + 1), 0, 0.12 * Math.sin(p.t * 3)));
        p.put(GHOST_ARM, on(low, 5.7, 0.6, -0.5, -0.4 * p.run, 0, 0.5 + sway + p.wave * (1.9 + 0.35 * Math.sin(p.t * 13))));
        p.put(GHOST_ARM, on(low, -5.7, 0.6, -0.5, -0.4 * p.run, 0, -0.5 - sway));
        bubble(p, low, 1.4, 0.6, -4.9);
        p.alpha = was;
    }

    // ------------------------------------------------------------------ dragon

    private static final int SCALE = 0x2FAE86, SCALE_DARK = 0x1F7F66, HORN = 0xF3E6C4;
    private static Paint scales(int rgb) { return (s, u, v, w, h) -> shade(rgb, light(s, u, v, w, h) * ((u + v * 2) % 5 == 0 ? 0.86f : 1)); }
    private static final Paint PLATES = (s, u, v, w, h) -> shade(0xF6E3B2, (v % 2 == 0 ? 1f : 0.86f) * light(s, u, 0, w, h));
    private static HatModel spikes(HatModel m, double y, double z, int n) {
        for (int i = 0; i < n; i++) m.box(-0.6, y - 0.1, z + i * 2.6, 0.6, y + 1.7, z + i * 2.6 + 1.5, own(230)).box(-0.6, y + 1.7, z + i * 2.6 + 0.8, 0.6, y + 2.5, z + i * 2.6 + 1.7, own(255));
        return m;
    }
    private static final HatModel DRAGON_BODY = spikes(m().box(-3.5, -3, -4, 3.5, 3, 4.5, scales(SCALE)).box(-2.5, -3.5, -4.4, 2.5, 1.6, 3, PLATES), 3, -2.6, 3);
    private static final HatModel[] DRAGON_HEAD = looks(e -> pair(pair(pair(spikes(m().box(-4, -1.5, -6, 4, 5.5, 1, face(scales(0x36B98F), e, 0xFFC93C, key('b', SCALE_DARK),
            "........", ".bb..bb.", ".AB..AB.", ".EF..EF.", ".CD..CD.", "........", "........"))
            .box(-2.6, -0.6, -8.6, 2.6, 2, -5.9, face(scales(0x45C79C), e, 0, key('n', 0x17523F), "n...n", ".....", "....."))
            .box(-0.5, 1.9, -8.2, 0.5, 2.6, -7, coat(HORN)), 5.5, -3.4, 2),
            1.7, 5.4, -1.8, 3, 7.4, -0.4, coat(HORN)), 1.9, 7.3, -1.2, 2.8, 9, 0, coat(0xDCCB9E)), 3.9, 1.4, -1.6, 6, 4.2, -0.9, own(205)));
    private static final HatModel DRAGON_JAW = m().box(-2.4, -0.9, -2.7, 2.4, 0, 0.2, PLATES).box(-1.6, -0.2, -2.4, 1.6, 0.05, 0, coat(0xE0566E));
    private static final HatModel DRAGON_LEG = m().box(-1.1, -2.6, -1.2, 1.1, 0.5, 1.2, scales(SCALE)).box(-1.2, -3.3, -1.9, 1.2, -2.5, 0.9, coat(HORN));
    private static HatModel tail(double w, double len, Paint p) { return spikes(m().box(-w, -w * 0.8, 0, w, w * 0.8, len, p), w * 0.8, len * 0.2, 1); }
    private static final HatModel[] DRAGON_TAIL = {tail(1.9, 3.6, scales(SCALE)), tail(1.4, 3.6, scales(SCALE)),
            m().box(-0.9, -0.7, 0, 0.9, 0.7, 3, scales(SCALE_DARK)).box(-2, -0.4, 2.8, 2, 0.4, 4.4, own(230)).box(-1, -0.4, 4.4, 1, 0.4, 5.6, own(255))};
    private static int skin(int i, int j, int len, int chord, boolean tip) {
        int edge = chord - (tip ? i * chord / (len + 1) : 0) - (i % 3 == 1 ? 1 : 0);
        if (j >= edge) return 0;
        return j == 0 ? 0xFF000000 | SCALE_DARK : i % 3 == 0 ? accent(150) : accent(j == edge - 1 ? 175 : 215);
    }
    private static final HatModel[] DRAGON_WING = both(s -> side(wing(s, 6, 7, 0.4, (i, j) -> skin(i, j, 6, 7, false)), s, 0, -0.5, -0.6, 6, 0.5, 0.6, coat(SCALE_DARK)));
    private static final HatModel[] DRAGON_TIP = both(s -> side(side(wing(s, 7, 7, 0.4, (i, j) -> skin(i, j, 7, 7, true)), s, 0, -0.4, -0.5, 6.4, 0.4, 0.4, coat(SCALE_DARK)), s, 0, -0.3, -1.6, 0.8, 0.5, -0.4, coat(HORN)));

    /** Two wings of two parts; the outer one follows the inner one a little later. */
    private static void wings(Pose p, Matrix4f m, HatModel[] in, HatModel[] out, double x, double y, double z, double len, double low, double high, double fold, double sweep) {
        double rest = 1 - 0.85 * p.sleep;
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            double up = low + (high - low) * (0.5 + 0.5 * sin(p.beat)) * rest, bend = fold * sin(p.beat - 0.16) * rest;
            Matrix4f w = on(m, s * x, y, z, 0.12 * sin(p.beat + 0.25) * rest, -s * sweep, s * (up + p.lift * 0.2));
            p.put(in[i], w);
            p.put(out[i], on(w, s * len, 0, 0, 0, -s * sweep * 0.6, s * bend));
        }
    }

    /** Its trick: a breath of fire. */
    private static void dragon(Pose p, Matrix4f m) {
        double fire = p.hold();
        p.put(DRAGON_BODY, m);
        wings(p, m, DRAGON_WING, DRAGON_TIP, 2.6, 2.2, -2.4, 5.9, -0.35, 0.85, 0.45, 0.15 + 0.45 * p.run);
        for (int i = 0; i < 4; i++) p.put(DRAGON_LEG, on(m, i % 2 == 0 ? 2.7 : -2.7, -2.4, i < 2 ? -2.6 : 3, -0.25 - 0.7 * p.run + 0.13 * Math.sin(p.t * 2.7 + i * 1.7), 0, i % 2 == 0 ? 0.12 : -0.12));
        Matrix4f q = m;
        for (int i = 0; i < 3; i++) {
            q = on(q, 0, 0, i == 0 ? 4.2 : 3.4, 0.12 + 0.13 * Math.sin(p.t * 2.2 - i * 0.9) - p.lift * 0.15, 0.24 * Math.sin(p.t * 1.7 - i * 0.8) + p.lag * 0.35, 0);
            p.put(DRAGON_TAIL[i], q);
        }
        Matrix4f h = on(head(p, m, 0, 2.6, -2.6), 0, 0, 0, 0.12 * fire, 0, 0);
        p.put(DRAGON_HEAD[fire > 0.4 ? 0 : p.eyes], h);
        p.put(DRAGON_JAW, on(h, 0, -0.6, -5.9, -0.05 - 0.55 * fire, 0, 0));
        if (fire > 0) for (int i = 0; i < 22; i++) {
            double life = (p.t * 1.7 + i / 22.0) % 1, turn = Math.floor(p.t * 1.7 + i / 22.0), wide = 0.5 + 4.2 * life;
            p.dot(h, wide * (hash(i + turn) - 0.5), -0.6 + wide * (hash(i * 3 + turn) - 0.5) + 2 * life * life, -7.5 - 15 * life, 0.8 + 2.4 * life,
                    (life < 0.3 ? 0xFFF0B0 : life < 0.6 ? 0xFFA53A : 0xFF5A2A) | (int) (200 * fire * Math.sin(Math.PI * Math.min(1, life + 0.12))) << 24);
        }
        bubble(p, h, 1.6, 0.6, -8.8);
    }

    // ------------------------------------------------------------------ bee

    private static final Paint STRIPES = (s, u, v, w, h) -> {
        boolean flat = s == Side.TOP || s == Side.BOTTOM;
        int z = switch (s) { case FRONT -> 0; case BACK -> 9; case TOP -> v; case BOTTOM -> h - 1 - v; case RIGHT -> w - 1 - u; case LEFT -> u; };
        boolean black = z >= 4 && z < 6 || z >= 8;
        int fuzz = z == 3 || z == 7 ? (flat ? u : v) % 3 : 1;
        return shade(black || fuzz == 0 ? 0x33261C : 0xFFC93A, light(s, u, v, w, h) + (noise(u, v, 9) - 0.5f) * 0.08f);
    };
    private static final HatModel[] BEE = looks(e -> m().box(-4.5, -4, -5, 4.5, 4, 5, face(STRIPES, e, 0x7A4A1E, key('p', 0xFF9E8A, 'o', 0x5A3520, 'l', 0xFFE28A),
            "..lllll..", ".........", ".AB...AB.", ".EF...EF.", ".CD...CD.", ".pp.o.pp.", ".........", "........."))
            .box(-3.5, 3.9, -3.5, 3.5, 4.7, 3.5, STRIPES).box(-3.5, -3, 4.9, 3.5, 3, 6, coat(0xFFC93A)).box(-0.7, -0.7, 6, 0.7, 0.7, 7.2, coat(0x4A3626)).box(-0.35, -0.35, 7.2, 0.35, 0.35, 8.4, coat(0x2A1E16)));
    private static final HatModel BEE_FEELER = m().box(-0.4, 0, -0.4, 0.4, 2.6, 0.4, coat(0x33261C)).box(-0.8, 2.4, -1.6, 0.8, 3.8, 0, own(235));
    private static final HatModel BEE_LEG = m().box(-0.5, -1.7, -0.5, 0.5, 0.2, 0.5, coat(0x33261C));
    private static final HatModel[] BEE_WING = both(s -> wing(s, 8, 5, 0.3, (i, j) -> {
        if (i == 0 && (j < 1 || j > 3) || i == 7 && (j == 0 || j == 4)) return 0;
        return i % 3 == 2 && j == 2 || j == 1 && i > 2 ? 0xFFB9D9EE : 0xFFEAF7FF;
    }));

    /** Its trick: the dance of bees, a figure of eight with pollen falling. */
    private static void bee(Pose p, Matrix4f m) {
        double go = p.hold(), a = p.trick < 0 ? 0 : p.trick * 2;
        if (go > 0) m = on(m, 9 * go * sin(a), 3 * go * sin(a * 2), 0, 0, -0.5 * go * sin(a + 0.25), 0.35 * go * sin(a + 0.25) + 0.12 * go * Math.sin(p.t * 26));
        Matrix4f b = on(m, 0, 0, 0, p.headPitch * 0.4, p.headYaw * 0.45, p.headRoll * 0.6 + 0.05 * Math.sin(p.t * 2.6));
        p.put(BEE[p.eyes], b);
        double buzz = 0.42 * Math.sin(p.t * 47) * (1 - 0.9 * p.sleep);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            p.put(BEE_WING[i], on(b, s * 2.2, 4.6, -1.6, 0.25, -s * 0.45, s * (0.45 + buzz)), Math.min(p.alpha, 175), p.light);
            p.put(BEE_WING[i], sized(on(b, s * 2.2, 4.5, 1.4, 0.1, -s * 0.9, s * (0.35 - buzz)), 0.7, 0.7, 0.7), Math.min(p.alpha, 165), p.light);
            p.put(BEE_FEELER, on(b, s * 1.9, 3.9, -4, 0.35 + 0.18 * Math.sin(p.t * 3.1 + i) + p.run * 0.7, 0, -s * 0.3 + p.lag * 0.4));
            for (int k = 0; k < 3; k++) p.put(BEE_LEG, on(b, s * 2.8, -3.9, -2.4 + k * 2.2, -0.3 - 0.8 * p.run + 0.2 * Math.sin(p.t * 5 + k * 1.3 + i * 2), 0, s * 0.2));
        }
        if (go > 0) for (int i = 0; i < 12; i++) {
            double life = (p.t * 0.9 + i / 12.0) % 1;
            p.dot(m, 5 * (hash(i) - 0.5), -4 - 9 * life, 4 * (hash(i + 40) - 0.5), 0.55, 0xFFDF6B | (int) (210 * go * Math.sin(Math.PI * life)) << 24);
        }
        bubble(p, b, 0.6, -1.4, -5.2);
    }

    // ------------------------------------------------------------------ owl

    private static final int PLUME = 0x8B6242, PLUME_DARK = 0x5E3F2A, CREAM = 0xF1E2C4;
    private static final Paint FEATHERS = (s, u, v, w, h) -> shade(PLUME, light(s, u, v, w, h) * ((u + (v / 2) * 2) % 4 == 0 && v % 2 == 1 ? 0.8f : 1));
    private static final Paint BIB = (s, u, v, w, h) -> s == Side.FRONT ? shade((u + v * 2) % 4 == 1 ? 0xC79B6A : CREAM, light(s, u, v, w, h)) : shade(PLUME, light(s, u, v, w, h));
    private static final HatModel OWL_BODY = pair(pair(m().box(-4, -5, -3.5, 4, 2, 3.5, FEATHERS).box(-3, -4.5, -4.1, 3, 1.4, -3.4, BIB),
            0.8, -6.2, -3.6, 2.8, -4.9, -0.8, coat(0xF0A23C)), 0.8, -6.3, -4.4, 1.5, -5.4, -3.5, coat(0x4A3A30));
    private static final HatModel[] OWL_HEAD = looks(e -> pair(pair(m().box(-5, -1, -4, 5, 6, 4, face(FEATHERS, e, 0xFFB52E, key('c', CREAM, 'k', 0xD9C49C, 'd', PLUME_DARK),
            "dd......dd", ".dd....dd.", ".cccddccc.", ".cABccABc.", ".cEFccEFc.", ".cCDccCDc.", "..ckcckc.."))
            .box(-0.9, 0.2, -5.3, 0.9, 2.2, -4, coat(0xF0A23C)).box(-0.5, -0.6, -5, 0.5, 0.3, -4, coat(0xC97F22)),
            3, 5.9, -2.2, 5.1, 7.6, 0.4, coat(PLUME_DARK)), 3.8, 7.6, -1.6, 5.2, 9, 0, coat(PLUME)));
    private static int plume(int i, int j, int[] far) {
        int edge = far[Math.min(i, far.length - 1)];
        if (j >= edge) return 0;
        int c = j < 2 ? PLUME_DARK : j < 4 ? PLUME : j == edge - 1 ? 0xD8BE94 : (i + j) % 3 == 0 ? 0x74503A : 0xA97C56;
        return shade(c, 1 + (noise(i, j, 3) - 0.5f) * 0.1f);
    }
    private static final HatModel[] OWL_WING = both(s -> wing(s, 5, 7, 0.7, (i, j) -> plume(i, j, new int[]{6, 7, 6, 7, 6})));
    private static final HatModel[] OWL_TIP = both(s -> wing(s, 7, 7, 0.5, (i, j) -> plume(i, j, new int[]{7, 6, 6, 5, 5, 3, 2})));
    private static final HatModel OWL_TAIL = m().box(-1.2, -0.3, 0, 1.2, 0.3, 5, (s, u, v, w, h) -> shade(v % 3 == 2 ? 0xD8BE94 : PLUME_DARK, light(s, u, 0, w, 1)));

    /** Its trick: the head turns all the way round, slowly, and looks surprised. */
    private static void owl(Pose p, Matrix4f m) {
        Matrix4f b = on(m, 0, 0, 0, -0.1 - 0.6 * p.run, 0, 0);
        p.put(OWL_BODY, b);
        wings(p, b, OWL_WING, OWL_TIP, 3.6, 1, -2.6, 4.9, -0.75, 0.7, 0.5, 0.1);
        for (int i = -1; i <= 1; i++) p.put(OWL_TAIL, on(b, i * 1.4, -4, 2.6, -0.45 + 0.4 * p.run + 0.08 * Math.sin(p.t * 1.9), i * (0.22 + 0.1 * p.lift) + p.lag * 0.3, 0));
        double k = p.trick < 0 ? 0 : p.trick, turn = Math.PI * 2 * (0.42 * soft(k / 0.3) + 0.58 * soft((k - 0.52) / 0.36));
        Matrix4f h = on(on(b, 0, 2, 0, p.headPitch + 0.1 + 0.6 * p.run, p.headYaw, p.headRoll), 0, 0, 0, 0, turn, 0.3 * p.hold() * Math.sin(k * 9));
        p.put(OWL_HEAD[k > 0.4 && k < 0.5 ? 1 : p.trick >= 0 ? 0 : p.eyes], h);
        bubble(p, h, 1.6, 0.8, -5.2);
    }

    // ------------------------------------------------------------------ fox spirit

    private static final int FOX = 0xF0812F, FOX_LIGHT = 0xFFF1DC, FOX_DARK = 0x4A2A22;
    private static final HatModel FOX_BODY = m().box(-2.8, -2.6, -4, 2.8, 2.4, 4, coat(FOX)).box(-2, -3, -4.5, 2, 1.8, -2, coat(FOX_LIGHT)).box(-1.8, 2.3, -3, 1.8, 2.8, 3, own(200));
    private static final HatModel[] FOX_HEAD = looks(e -> m().box(-4.5, -1.5, -5.5, 4.5, 5.5, 0.5, face(coat(FOX), e, 0x3AC8E8, key('w', FOX_LIGHT, 'm', 0xFFD9A8),
            "....m....", "...mmm...", ".AB...AB.", ".EF...EF.", "wCDw.wCDw", "wwwwwwwww", ".wwwwwww."))
            .box(-1.7, -1.7, -7.7, 1.7, 0.7, -5.4, face(coat(FOX_LIGHT), e, 0, key('n', 0x2A1A1A), ".n.", "..."))
            .box(-0.8, 0.2, -8.2, 0.8, 1.1, -7.2, coat(0x2A1A1A)).box(-5.4, -1, -4, -4.4, 1.5, -1.5, coat(FOX_LIGHT)).box(4.4, -1, -4, 5.4, 1.5, -1.5, coat(FOX_LIGHT)));
    private static final HatModel FOX_EAR = m().box(-1.7, 0, -0.5, 1.7, 2, 0.6, coat(FOX)).box(-1.2, 2, -0.5, 1.2, 3.6, 0.6, coat(FOX)).box(-0.7, 3.6, -0.4, 0.7, 5, 0.5, coat(FOX_DARK)).box(-1, 0.2, -0.8, 1, 2.6, -0.4, own(225));
    private static final HatModel FOX_LEG = m().box(-0.9, -2.2, -0.9, 0.9, 0.5, 0.9, coat(FOX)).box(-1, -3.6, -1.1, 1, -2.1, 1, coat(FOX_DARK));
    private static final HatModel[] FOX_TAIL = {m().box(-1, -1, 0, 1, 1, 3, coat(FOX)), m().box(-1.6, -1.5, 0, 1.6, 1.5, 3.2, coat(0xF7913F)), m().box(-1.4, -1.3, 0, 1.4, 1.3, 2.6, own(235)).box(-0.7, -0.7, 2.6, 0.7, 0.7, 3.9, own(255))};

    /** Its trick: it chases its own tails. */
    private static void fox(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick;
        if (go > 0) { m = on(m, 0, 0, 0, 0, Math.PI * 6 * soft(k), 0); m = on(m, 3 * go, 0, 0, 0, 0, 0.3 * go); }
        double gallop = Math.max(p.run, go), step = 0.18 + 0.75 * gallop;
        p.put(FOX_BODY, m);
        for (int i = 0; i < 4; i++) p.put(FOX_LEG, on(m, i % 2 == 0 ? 1.8 : -1.8, -2.2, i < 2 ? -2.8 : 2.9, step * Math.sin(p.beat * 6.283 + go * k * 40 + (i < 2 ? 0 : 2.4) + (i % 2) * 0.5) - 0.2, 0, 0));
        for (int n = -1; n <= 1; n++) {
            Matrix4f q = on(m, n * 0.9, 1, 3.6, -0.55 + 0.5 * p.run, n * 0.5, 0);
            for (int i = 0; i < 3; i++) {
                if (i > 0) q = on(q, 0, 0, i == 1 ? 2.8 : 3, -0.22 + 0.16 * Math.sin(p.t * 2.3 - i * 0.9 + n) + 0.25 * p.run, 0.2 * Math.sin(p.t * 1.9 - i * 0.7 + n * 1.3) + p.lag * 0.4 + 0.45 * go, 0);
                p.put(FOX_TAIL[i], q);
            }
            p.dot(q, 0, 0, 3.6, 1.7 + 0.3 * Math.sin(p.t * 6 + n), p.tint.at(0.3 + n * 0.2, 0.55));
        }
        Matrix4f h = on(head(p, m, 0, 2.6, -3), 0, 0, 0, 0, -0.7 * go, 0);
        p.put(FOX_HEAD[p.eyes], h);
        for (int s = -1; s <= 1; s += 2) {
            double c = (p.t * 0.21 + (s > 0 ? 0.4 : 0)) % 1, flick = c < 0.07 ? 0.35 * Math.sin(c / 0.07 * Math.PI * 3) : 0;
            p.put(FOX_EAR, on(h, s * 2.9, 5.2, -2.2, 0.5 * p.run + 0.1 * p.lift, 0, -s * 0.18 + s * flick + p.lag * 0.25));
        }
        // two small spirit flames circle it
        for (int i = 0; i < 2; i++) for (int j = 0; j < 5; j++) {
            double a = p.t * 0.32 + i * 0.5 - j * 0.018;
            p.dot(m, 9.5 * sin(a), 2 + 1.6 * sin(p.t * 0.4 + i * 0.5) + j * 0.35, 9.5 * sin(a + 0.25), 1.5 - j * 0.24, p.tint.at(0.5 + i * 0.3, 0.8 - j * 0.14));
        }
        bubble(p, h, 1.1, 0.4, -8.2);
    }

    // ------------------------------------------------------------------ cat

    private static final int CAT = 0x9A9EAE, CAT_DARK = 0x5F6376, CAT_LIGHT = 0xF4F2F0;
    private static final Paint TABBY = (s, u, v, w, h) -> {
        int z = s == Side.TOP ? v : s == Side.RIGHT ? w - 1 - u : s == Side.LEFT ? u : -9;
        return shade(z >= 0 && z % 3 == 1 && (s == Side.TOP || v < h - 2) ? CAT_DARK : CAT, light(s, u, v, w, h));
    };
    private static final HatModel CAT_BODY = m().box(-3, -2.5, -3.5, 3, 2.5, 4, TABBY).box(-2.1, -2.9, -3.9, 2.1, 1.6, -1, coat(CAT_LIGHT));
    private static final HatModel[] CAT_HEAD = looks(e -> m().box(-4.5, -1.5, -5, 4.5, 5.5, 1, face(TABBY, e, 0x5FD07A, key('d', CAT_DARK, 'w', CAT_LIGHT, 'n', 0xF08FA0, 'p', 0xF5B9BE),
            "..d.d.d..", "...d.d...", ".AB...AB.", ".EF...EF.", ".CD.n.CD.", "p.wwwww.p", "...www..."))
            .box(-1.6, -1.2, -5.6, 1.6, 0.4, -4.9, face(coat(CAT_LIGHT), e, 0, key('m', 0xB98A92), ".m.", "m.m")));
    private static final HatModel CAT_EAR = m().box(-1.4, 0, -0.5, 1.4, 1.6, 0.6, coat(CAT)).box(-0.8, 1.6, -0.4, 0.8, 2.9, 0.5, coat(CAT_DARK)).box(-0.8, 0.1, -0.8, 0.8, 1.7, -0.4, coat(0xF2A9B4));
    private static final HatModel CAT_PAW = m().box(-0.9, -2.4, -0.9, 0.9, 0.4, 0.9, coat(CAT)).box(-1, -3.4, -1.3, 1, -2.3, 0.9, coat(CAT_LIGHT));
    private static final HatModel CAT_COLLAR = m().box(-2.6, -0.7, -2.6, 2.6, 0.5, 2.2, own(225)).box(-0.8, -1.8, -3.4, 0.8, -0.4, -2.3, (s, u, v, w, h) -> shade(v == h - 1 ? 0xB8862B : 0xFFD257, light(s, u, v, w, h)));
    private static final HatModel[] CAT_TAIL = {m().box(-0.8, -0.8, 0, 0.8, 0.8, 3, coat(CAT)), m().box(-0.75, -0.75, 0, 0.75, 0.75, 3, coat(CAT_DARK)), m().box(-0.7, -0.7, 0, 0.7, 0.7, 2.4, coat(CAT_LIGHT))};
    private static final HatModel CLOUD = cloud();
    private static HatModel cloud() {
        Paint w = coat(0xFFFFFF), l = coat(0xEAF1FC);
        return m().box(-7, -1.6, -5, 7, 1, 5, w).box(-5, -2.6, -3.6, 5, -1.5, 3.6, l).box(-8.4, -1, -2.6, -6.8, 0.6, 3, l).box(6.8, -1, -3, 8.4, 0.6, 2.4, l)
                .box(-5, -1.1, -6.3, 1, 0.8, -4.9, w).box(-1, -1.1, 4.9, 5, 0.9, 6.3, w).box(-6.4, 0.9, 1, -2.4, 2, 4.6, w).box(2.6, 0.9, 1.6, 6.4, 1.9, 4.8, w);
    }

    /** It rides a little cloud. Its trick: it licks a paw and washes behind the ear. */
    private static void cat(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick;
        Matrix4f low = on(m, 0, -5.6, 0.4, 0, 0, 0.04 * Math.sin(p.t * 1.6));
        p.put(CLOUD, sized(low, 1 + 0.03 * Math.sin(p.t * 2.2), 1 - 0.06 * Math.sin(p.t * 2.2), 1 + 0.03 * Math.cos(p.t * 2)));
        for (int i = 0; i < 6; i++) {
            double l = (p.t * 0.55 + i / 6.0) % 1;
            p.dot(low, 9 * (hash(i) - 0.5), -2.5 - 3 * l, 5 * (hash(i + 9) - 0.5) + 9 * p.run * l, 1.1 * (1 - l), 0xE8F2FF | (int) (130 * Math.sin(Math.PI * l)) << 24);
        }
        double sit = (1 - p.run) * (1 - p.sleep);
        Matrix4f b = on(m, 0, 0.3 - 1.2 * p.sleep, 0, 0.42 * sit, 0, 0);
        p.put(CAT_BODY, sized(b, 1, 1 + 0.015 * Math.sin(p.t * 2.6), 1));
        p.put(CAT_COLLAR, on(b, 0, 2.2, -2.6, -0.2, 0, 0.06 * Math.sin(p.t * 3) + p.lag * 0.3));
        double lick = go * (0.5 + 0.5 * Math.sin(k * Math.PI * 14));
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2, right = i % 2 == 0;
            double run = p.run * 0.8 * Math.sin(p.beat * 6.283 + (front ? 0 : 2.3) + (right ? 0 : 0.6)), up = front && right ? go * (1.75 + 0.35 * lick) + p.wave * (2 + 0.3 * Math.sin(p.t * 12)) : 0;
            p.put(CAT_PAW, on(b, right ? 1.9 : -1.9, -1.9, front ? -2.7 : 2.8, run + up - 0.42 * sit * (front ? 1 : -1.6) + 1.3 * p.sleep, 0, front && right ? -0.3 * go : 0));
        }
        Matrix4f q = on(b, 0, 1, 3.8, -0.7 + 0.6 * p.run, 0, 0);
        for (int i = 0; i < 3; i++) {
            if (i > 0) q = on(q, 0, 0, 2.8, -0.35 + 0.3 * Math.sin(p.t * 1.4 - i) + 0.3 * p.run, 0.35 * Math.sin(p.t * 1.1 - i * 0.8) + p.lag * 0.5, 0);
            p.put(CAT_TAIL[i], q);
        }
        Matrix4f h = on(head(p, m, 0, 3.6 - 1.2 * p.sleep, -2.2), 0, 0, 0, -0.3 * go + 0.12 * lick, -0.35 * go, -0.22 * go);
        p.put(CAT_HEAD[go > 0.5 ? 2 : p.eyes], h);
        for (int s = -1; s <= 1; s += 2) {
            double c = (p.t * 0.17 + (s > 0 ? 0.55 : 0)) % 1;
            p.put(CAT_EAR, on(h, s * 2.9, 5.3, -2, 0.4 * p.run, 0, -s * 0.12 + (c < 0.06 ? 0.3 * Math.sin(c / 0.06 * Math.PI * 3) : 0)));
        }
        bubble(p, h, 1, 0, -5.8);
    }

    // ------------------------------------------------------------------ axolotl

    private static final int AXO = 0xFFB3CF, AXO_DARK = 0xE8759F, AXO_LIGHT = 0xFFE3EC;
    private static final Paint FRECKLES = (s, u, v, w, h) -> shade(s != Side.FRONT && noise(u, v, 31 + s.ordinal()) > 0.88f ? AXO_DARK : AXO, light(s, u, v, w, h));
    private static final HatModel[] AXO_HEAD = looks(e -> m().box(-5, -2, -6, 5, 4, 0.5, face(FRECKLES, e, 0x7C3A5C, key('p', 0xFF8DB0, 'm', 0xB04A72, 'l', AXO_LIGHT),
            "..........", ".AB....AB.", ".EF....EF.", ".CD....CD.", "pp.m..m.pp", "lllmmmmlll")).box(-4, 3.9, -4.8, 4, 4.6, -0.4, FRECKLES));
    private static final HatModel AXO_GILL = m().box(-0.6, 0, -0.5, 0.6, 4, 0.5, coat(AXO_DARK)).box(-1.4, 1, -0.3, 1.4, 1.8, 0.3, own(225)).box(-1.6, 2.5, -0.3, 1.6, 3.3, 0.3, own(240)).box(-0.9, 4, -0.3, 0.9, 5, 0.3, own(255));
    private static final HatModel[] AXO_BODY = {m().box(-3, -2, 0, 3, 2.4, 4, FRECKLES).box(-2.2, -2.4, 0.2, 2.2, -1.9, 4, coat(AXO_LIGHT)).box(-0.3, 2.3, 1, 0.3, 3.6, 4, own(205)),
            m().box(-2.2, -1.6, 0, 2.2, 1.8, 3.6, FRECKLES).box(-0.3, 1.7, -0.2, 0.3, 3.4, 3.8, own(215)),
            m().box(-1.2, -1.1, 0, 1.2, 1.1, 3.4, FRECKLES).box(-0.3, 1, -0.2, 0.3, 3, 3.5, own(225)).box(-0.3, -2.4, 0.6, 0.3, -1, 3.5, own(205)).box(-0.3, -1.9, 3.4, 0.3, 2.5, 6, own(245))};
    private static final HatModel AXO_LEG = m().box(-0.8, -2.4, -0.8, 0.8, 0.3, 0.8, FRECKLES).box(-1.3, -3, -1.2, 1.3, -2.3, 0.8, coat(AXO_DARK));

    /** It swims through the air. Its trick: a roll in a cloud of bubbles. */
    private static void axolotl(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick, w = p.t * 2.2 + p.beat * 3;
        m = on(m, 0, 0, 0, 0, 0, Math.PI * 4 * soft(k));
        Matrix4f h = on(head(p, m, 0, 0, -1), 0, 0, 0, 0, 0.09 * Math.sin(w), 0);
        p.put(AXO_HEAD[p.eyes], h);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++)
            p.put(AXO_GILL, on(h, s * (4.6 - i * 0.6), 1 + i * 1.5, -0.6, 0.5 + 0.5 * p.run + 0.16 * Math.sin(p.t * 2.4 + i), 0, -s * (1.65 - i * 0.5) + s * 0.17 * Math.sin(p.t * 2.9 - i * 0.8)));
        Matrix4f q = m;
        for (int i = 0; i < 3; i++) {
            q = on(q, 0, 0, i == 0 ? -0.8 : i == 1 ? 3.7 : 3.4, 0.05 * Math.sin(w * 0.7 - i), 0.24 * Math.sin(w - 0.7 - i * 0.95) * (0.6 + 0.3 * i) + p.lag * 0.3, 0);
            p.put(AXO_BODY[i], q);
            if (i < 2) for (int s = -1; s <= 1; s += 2) p.put(AXO_LEG, on(q, s * (3 - i * 0.8), -1, i == 0 ? 0.9 : 2.2, -0.9 * p.run + 0.45 * Math.sin(w + s * 1.4 + i * 2), 0, s * 0.75));
        }
        for (int i = 0; i < 9; i++) {
            double life = (p.t * 0.5 + i / 9.0) % 1, turn = Math.floor(p.t * 0.5 + i / 9.0), s = 0.55 * Math.sin(Math.PI * Math.min(1, life * 1.4)) * (0.6 + 0.8 * hash(i + turn));
            if (life < 0.72 && (i < 3 || go > 0)) p.put(BUBBLE, sized(on(m, 14 * (hash(i * 3 + turn) - 0.5), -1 + 12 * life, -4 + 9 * (hash(i * 7 + turn) - 0.5), 0, 0, 0), s, s, s), (int) (150 * (i < 3 ? 1 : go)), p.light);
        }
        bubble(p, h, 1.4, -0.4, -6.3);
    }

    // ------------------------------------------------------------------ penguin

    private static final int PEN = 0x2E3650, PEN_LIGHT = 0xF6F6F2, BRASS = 0xC9A44B;
    private static final HatModel PEN_BODY = m().box(-4, -5, -3.5, 4, 2.5, 3.5, face(coat(PEN), 0, 0, key('w', PEN_LIGHT, 'g', 0xDDDDE4),
            "..wwww..", ".wwwwww.", ".wwwwww.", ".wwwwww.", ".wwwwww.", ".wwwwww.", ".gwwwwg.", "..gggg..")).box(-1.5, -4.6, 3.3, 1.5, -3.2, 5, coat(PEN));
    private static final HatModel[] PEN_HEAD = looks(e -> m().box(-4, 0, -3.8, 4, 5.6, 3.4, face(coat(PEN), e, 0x3A5C9A, key('w', PEN_LIGHT, 'p', 0xFFB3B3),
            "........", ".ww..ww.", "wABwwABw", "wCDwwCDw", "pwwwwwwp", ".wwwwww.")).box(-3, 5.5, -2.8, 3, 6.2, 2.4, coat(PEN)).box(-1.2, 1, -5.6, 1.2, 1.9, -3.7, coat(0xFFB02E)).box(-0.8, 0.5, -5, 0.8, 1.1, -3.7, coat(0xD9851C)));
    private static Paint lens() { return (s, u, v, w, h) -> s != Side.FRONT ? shade(BRASS, light(s, u, v, w, h)) : u == 0 && v == 0 ? 0xFFFFFFFF : accent(u + v > 2 ? 150 : 210); }
    private static final HatModel PEN_CAP = m().box(-4.3, 4.5, -4.1, 4.3, 5.4, 3.7, coat(0x5A3B28)).box(-3.4, 4.7, -4.9, -0.4, 7, -3.4, lens()).box(0.4, 4.7, -4.9, 3.4, 7, -3.4, lens()).box(-0.5, 5.4, -4.6, 0.5, 6.1, -3.9, coat(BRASS));
    private static final HatModel PEN_SCARF = m().box(-4.3, 1.4, -4, 4.3, 3, 3.8, (s, u, v, w, h) -> accent(u % 4 < 2 ? 225 : 170));
    private static final HatModel PEN_FLIP = m().box(-0.5, -5, -1.6, 0.5, 0.4, 1.6, coat(PEN)).box(-0.4, -6, -1, 0.4, -4.9, 1.2, coat(PEN));
    private static final HatModel PEN_FOOT = m().box(-1.4, -0.8, -3, 1.4, 0.2, 0.6, (s, u, v, w, h) -> shade(s == Side.TOP && v == 0 && u == 1 ? 0xC97F22 : 0xFFA62E, light(s, u, v, w, h)));

    /** A pilot: it flaps hard and is proud of it. Its trick: a slide on its belly with the flippers spread. */
    private static void penguin(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick, fly = Math.max(go, 0.85 * p.run), rest = 1 - 0.7 * p.sleep;
        m = on(m, 0, 0, 0, -1.25 * fly, 0, 0);
        m = on(m, 0, 0, 0, 0, 0.35 * go * Math.sin(k * Math.PI * 4), 0.10 * go * Math.sin(p.t * 9));
        p.put(PEN_BODY, m);
        double flap = 0.95 + 0.6 * sin(p.beat * 1.6), wide = flap * (1 - go) + 1.35 * go;
        p.put(PEN_FLIP, on(m, 4.4, 1.6, 0, 0, 0, (wide + p.wave * 1.3) * rest));
        p.put(PEN_FLIP, on(m, -4.4, 1.6, 0, 0, 0, -wide * rest));
        for (int s = -1; s <= 1; s += 2) p.put(PEN_FOOT, on(m, s * 2, -5.1, -0.4, -1.1 * fly + (1 - fly) * 0.35 * Math.sin(p.t * 5 + s * 1.57), s * -0.25, 0));
        p.put(PEN_SCARF, m);
        Matrix4f e = on(m, 2.4, 2.2, 3.8, -0.5 - 0.2 * fly, 0, 0.3 + p.lag * 0.6);
        for (int i = 0; i < 3; i++) { p.put(SCARF_END, e); e = on(e, 0, -2.8, 0, -0.12 + 0.28 * Math.sin(p.t * 6 - i), 0, 0.15 * Math.sin(p.t * 4 - i)); }
        Matrix4f h = on(on(m, 0, 2.6, 0, 1.05 * fly, 0, 0), 0, 0, 0, p.headPitch, p.headYaw, p.headRoll);
        p.put(PEN_HEAD[p.eyes], h);
        p.put(PEN_CAP, h);
        bubble(p, h, 1.2, 1.2, -5.8);
    }

    // ------------------------------------------------------------------ panda

    private static final int PANDA = 0xF5F3EE, PANDA_DARK = 0x33313B;
    private static final HatModel PANDA_BODY = m().box(-4, -4.5, -3.2, 4, 2, 3.4, (s, u, v, w, h) -> shade(s == Side.TOP || s != Side.BOTTOM && v < 2 ? PANDA_DARK : PANDA, light(s, u, v, w, h))).box(-1.2, -3.8, 3.3, 1.2, -1.8, 4.6, coat(PANDA_DARK));
    private static final HatModel[] PANDA_HEAD = looks(e -> pair(m().box(-5, -1, -4.5, 5, 6, 3.5, face(coat(PANDA), e, 0x6B4A34, key('d', PANDA_DARK, 'p', 0xFFC2C8, 'm', 0x6A5F66),
            "..........", "..........", ".ddd..ddd.", ".dAB..ABd.", ".dCD..CDd.", "pd..mm..dp", "....mm....")).box(-1.4, 0.1, -5.2, 1.4, 1.6, -4.4, face(coat(PANDA), e, 0, key('n', PANDA_DARK), "nnn", ".n.")),
            3.2, 5.4, -1.6, 5.6, 7.8, 0.4, coat(PANDA_DARK)));
    private static final HatModel PANDA_ARM = m().box(-1.3, -4, -1.3, 1.3, 0.6, 1.3, coat(PANDA_DARK));
    private static final HatModel PANDA_LEG = m().box(-1.5, -1.3, -3.6, 1.5, 1.3, 1, (s, u, v, w, h) -> s == Side.FRONT && u > 0 && u < w - 1 && v > 0 ? 0xFFF0A9B2 : shade(PANDA_DARK, light(s, u, v, w, h)));
    private static final HatModel BAMBOO = m().box(-0.6, -4, -0.6, 0.6, 4, 0.6, (s, u, v, w, h) -> shade(v % 3 == 2 ? 0x4F8A35 : 0x86C454, light(s, u, v, w, h))).box(0.5, 2, -0.2, 3, 3, 0.2, coat(0x5FA63F)).box(-2.6, 0.4, -0.2, -0.5, 1.4, 0.2, coat(0x5FA63F));
    private static final HatModel BALLOON = balloon();
    private static HatModel balloon() {
        Paint b = (s, u, v, w, h) -> accent(Math.max(90, Math.min(255, Math.round(225 * light(s, u, v, w, h) + (s != Side.TOP && s != Side.BOTTOM && u == 1 && v > 0 && v < 3 ? 60 : 0)))));
        return m().box(-3.5, 1, -3.5, 3.5, 8, 3.5, b).box(-4.2, 2.4, -2.6, 4.2, 6.8, 2.6, b).box(-2.6, 2.4, -4.2, 2.6, 6.8, 4.2, b).box(-2.4, 0.2, -2.4, 2.4, 1.1, 2.4, b).box(-2.4, 7.9, -2.4, 2.4, 8.6, 2.4, b).box(-0.6, -0.6, -0.6, 0.6, 0.3, 0.6, own(150));
    }
    private static final HatModel STRING = m().box(-0.18, 0, -0.18, 0.18, 6, 0.18, coat(0xF2F2F2));

    /** It hangs on a balloon. Its trick: a snack of bamboo. */
    private static void panda(Pose p, Matrix4f m) {
        double go = p.hold(), bite = go * (0.5 + 0.5 * Math.sin(p.t * 9)), swing = 0.10 * Math.sin(p.t * 1.5);
        // it swings around the paw that holds the string
        Matrix4f b = on(on(m, -4.6, 5.8, 0.6, -0.45 * p.run, 0, swing + p.lag * 0.35), 4.6, -5.8, -0.6, 0, 0, 0);
        Matrix4f s = on(b, -4.6, 5.8, 0.6, 0.65 * p.run + 0.12 * Math.sin(p.t * 1.1), 0, -swing * 1.4 - p.lag * 0.3 + 0.12);
        p.put(STRING, s);
        Matrix4f s2 = on(s, 0, 6, 0, 0.08 * Math.sin(p.t * 1.7), 0, 0.06 * Math.sin(p.t * 1.3));
        p.put(STRING, s2);
        p.put(BALLOON, on(s2, 0, 6.2, 0, 0, 0.5 * Math.sin(p.t * 0.5), 0));
        p.put(PANDA_BODY, b);
        p.put(PANDA_ARM, sized(on(b, -4.3, 1.6, 0.2, 0, 0, -2.9), 1, 1.1, 1));
        Matrix4f arm = on(b, 4.2, 1.2, -0.6, 0.25 + 1.55 * go + 0.12 * bite, 0.55 * go, 0.35 * (1 - go) + 0.08 * Math.sin(p.t * 1.9) + p.wave * (2.2 + 0.35 * Math.sin(p.t * 12)));
        p.put(PANDA_ARM, arm);
        if (go > 0) p.put(BAMBOO, sized(on(arm, 0, -4, -0.6, -0.9, 0, 0.5), go, go * (1 - 0.4 * Math.max(0, p.trick - 0.2)), go));
        for (int i = -1; i <= 1; i += 2) p.put(PANDA_LEG, on(b, i * 2.4, -3.9, -1.4, -0.35 - 0.4 * p.run + 0.22 * Math.sin(p.t * 2.3 + i), -i * 0.2, 0));
        Matrix4f h = on(head(p, b, 0, 2, -0.4), 0, 0, 0, -0.14 * go + 0.08 * bite, -0.12 * go, 0);
        p.put(PANDA_HEAD[go > 0.6 ? 2 : p.eyes], h);
        bubble(p, h, 1.4, 0.6, -5.3);
    }

    // ------------------------------------------------------------------ phoenix

    private static final int FIRE = 0xFF7A1F, GOLD = 0xFFC83A, EMBER = 0xD93A1C;
    private static final Paint BLAZE = (s, u, v, w, h) -> shade(noise(u, v, 5 + s.ordinal()) > 0.72f ? GOLD : FIRE, light(s, u, v, w, h));
    private static final HatModel PHX_BODY = m().box(-3, -3, -3.4, 3, 2.4, 3.6, BLAZE).box(-2.2, -3.3, -3.9, 2.2, 1.6, -2, (s, u, v, w, h) -> shade((u + v) % 2 == 0 ? 0xFFE58C : GOLD, light(s, u, v, w, h)));
    private static final HatModel[] PHX_HEAD = looks(e -> m().box(-3.5, -1, -4.6, 3.5, 4.6, 1.6, face(BLAZE, e, 0x8A2A14, key('g', GOLD, 'y', 0xFFE58C),
            "..ggg..", ".......", "AB...AB", "CD...CD", "yyy.yyy", ".yyyyy.")).box(-0.9, 0.2, -6.8, 0.9, 1.7, -4.5, coat(0xFFDD6B)).box(-0.6, -0.4, -6.2, 0.6, 0.4, -4.5, coat(0xC98A22)));
    private static final HatModel PHX_CREST = m().box(-0.6, 0, -0.6, 0.6, 2.6, 0.8, coat(FIRE)).box(-0.5, 2.6, -0.2, 0.5, 4.2, 1, coat(GOLD)).box(-0.35, 4.2, 0.2, 0.35, 5.2, 0.9, coat(0xFFF0A8));
    private static int flame(int i, int j, int[] far) {
        int f = far[Math.min(i, far.length - 1)];
        if (j >= f) return 0;
        double k = j / (double) f;
        return shade(k < 0.25 ? EMBER : k < 0.6 ? FIRE : k < 0.85 ? GOLD : 0xFFF0A8, 1 + (noise(i, j, 13) - 0.5f) * 0.14f);
    }
    private static final HatModel[] PHX_WING = both(s -> wing(s, 6, 8, 0.6, (i, j) -> flame(i, j, new int[]{6, 7, 6, 8, 7, 8})));
    private static final HatModel[] PHX_TIP = both(s -> wing(s, 8, 9, 0.4, (i, j) -> flame(i, j, new int[]{8, 9, 7, 8, 6, 6, 4, 3})));
    private static final HatModel[] PHX_TAIL = {m().box(-0.7, -0.3, 0, 0.7, 0.3, 3.4, coat(EMBER)), m().box(-0.9, -0.3, 0, 0.9, 0.3, 3.4, coat(FIRE)),
            m().box(-1.3, -0.35, 0, 1.3, 0.35, 2.6, coat(GOLD)).box(-0.6, -0.5, 0.5, 0.6, 0.5, 1.8, own(255)).box(-0.6, -0.3, 2.6, 0.6, 0.3, 4, coat(0xFFF0A8))};

    /** Its trick: it flares up, spreads the wings and burns brighter for a moment. */
    private static void phoenix(Pose p, Matrix4f m) {
        double go = p.hold();
        int was = p.light;
        p.light = Fx.FULL;
        m = on(m, 0, 2 * go, 0, 0.35 * go - 0.2 * p.run, 0, 0);
        p.put(PHX_BODY, m);
        wings(p, m, PHX_WING, PHX_TIP, 2.4, 1.6, -2.4, 5.9, -0.5 + 0.7 * go, 0.8, 0.5, 0.15 + 0.35 * p.run - 0.3 * go);
        for (int n = -1; n <= 1; n++) {
            Matrix4f q = on(m, n * 1.3, -1.4, 3.2, -0.5 + 0.45 * p.run, n * 0.28, 0);
            for (int i = 0; i < 3; i++) {
                if (i > 0) q = on(q, 0, 0, 3.2, 0.10 + 0.14 * Math.sin(p.t * 2.6 - i + n) - p.lift * 0.12, 0.13 * Math.sin(p.t * 2 - i * 0.8 + n) + p.lag * 0.4, 0);
                p.put(PHX_TAIL[i], q);
            }
            p.dot(q, 0, 0.3, 1.4, 2.2, 0xFFB040 | 90 << 24);
        }
        Matrix4f h = head(p, m, 0, 2.6, -2);
        p.put(PHX_HEAD[p.eyes], h);
        for (int i = 0; i < 3; i++) p.put(PHX_CREST, sized(on(h, (i - 1) * 1.3, 4.3, -1.6 + Math.abs(i - 1) * 0.8, 0.35 + 0.6 * p.run + 0.12 * Math.sin(p.t * 5 + i), 0, (1 - i) * 0.3), 1, 0.8 + 0.2 * Math.sin(p.t * 7 + i * 2) + 0.5 * go, 1));
        for (int i = 0; i < 16; i++) {
            double life = (p.t * 0.8 + i / 16.0) % 1, turn = Math.floor(p.t * 0.8 + i / 16.0), a = hash(i + turn) * 6.28, r = 3 + 6 * hash(i * 5 + turn) + 9 * go * life;
            if (i < 6 || go > 0) p.dot(m, Math.cos(a) * r, -3 + 10 * life, Math.sin(a) * r + 6 * p.run * life, 0.9 * (1 - 0.5 * life) * (i < 6 ? 1 : go), (life < 0.5 ? 0xFFC04A : 0xFF6A2A) | (int) (210 * Math.sin(Math.PI * life)) << 24);
        }
        if (go > 0) {
            double k = soft((p.trick - 0.15) / 0.6);
            Vec3d v = p.point(m, 0, 0, 0);
            Render3D.glowRingFacing(p.c, v.x, v.y, v.z, p.pixel * (8 + 14 * k), p.pixel * 0.35, p.pixel * 2, 0xFFA030 | (int) (190 * go * (1 - k)) << 24);
        }
        bubble(p, h, 1, 0.6, -7);
        p.light = was;
    }

    // ------------------------------------------------------------------ jellyfish

    private static final HatModel[] JELLY = looks(e -> m().box(-5, -1, -5, 5, 4, 5, face((s, u, v, w, h) -> accent(Math.min(255, Math.round((v == h - 1 && u % 2 == 0 ? 170 : 225) * light(s, u, v, w, h)))), e, 0x3C4C8C, key('p', 0xFFB8D8, 'm', 0x3A3050),
            "..........", "..AB..AB..", "..CD..CD..", ".p..mm..p.", ".........."))
            .box(-4, 4, -4, 4, 5.6, 4, own(240)).box(-2.4, 5.6, -2.4, 2.4, 6.4, 2.4, own(255)));
    private static final HatModel JELLY_HEART = m().box(-1.8, 0.4, -1.8, 1.8, 3.4, 1.8, coat(0xFFF6D8));
    private static final HatModel[] JELLY_ARM = {m().box(-0.7, -3, -0.7, 0.7, 0.3, 0.7, own(215)), m().box(-0.55, -3, -0.55, 0.55, 0.1, 0.55, own(185)), m().box(-0.4, -2.6, -0.4, 0.4, 0.1, 0.4, coat(0xFFF6D8))};
    private static final HatModel JELLY_FRILL = m().box(-1.1, -4.6, -0.2, 1.1, 0.2, 0.2, (s, u, v, w, h) -> v == h - 1 && u % 2 == 0 ? 0 : accent(v % 2 == 0 ? 250 : 210));

    /** It swims by drawing its bell together. Its trick: one strong push up and rings of light. */
    private static void jellyfish(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick, pulse = (p.t * 0.5 + p.beat * 0.25) % 1, squeeze = pulse < 0.3 ? soft(pulse / 0.3) : 1 - soft((pulse - 0.3) / 0.7);
        if (go > 0) squeeze = Math.max(squeeze, soft(k / 0.15) * (1 - soft((k - 0.2) / 0.3)));
        m = on(m, 0, 2.2 * squeeze + 11 * soft(k / 0.35) * (k == 0 ? 0 : soft((1 - k) / 0.55)), 0, -0.35 * p.run, 0, 0);
        double wide = 1.07 - 0.17 * squeeze, tall = 0.94 + 0.2 * squeeze;
        Vec3d v = p.point(m, 0, 2, 0);
        Render3D.glowDot(p.c, v.x, v.y, v.z, p.pixel * (11 + 3 * squeeze), p.tint.at(0.2, 0.30 + 0.1 * squeeze));
        p.put(JELLY_HEART, sized(on(m, 0, 0, 0, 0, p.t * 0.6, 0), 1, 1 + 0.15 * squeeze, 1), 255, Fx.FULL);
        for (int i = 0; i < 8; i++) {
            double a = i / 8.0, x = 3.7 * sin(a), z = 3.7 * sin(a + 0.25), out = 0.34 * (1 - squeeze) - 0.1;
            Matrix4f q = on(m, x * wide, -0.8, z * wide, 0, a * Math.PI * 2 + Math.PI, 0);
            for (int j = 0; j < 3; j++) {
                q = on(q, 0, j == 0 ? 0 : -2.8, 0, (j == 0 ? out : -out * 0.5) + 0.17 * Math.sin(p.t * 2.2 - j * 0.9 + i * 1.3), 0, 0.12 * Math.sin(p.t * 1.7 - j + i) + p.lag * 0.2);
                p.put(JELLY_ARM[j], q, 215, Fx.FULL);
            }
        }
        for (int i = 0; i < 3; i++) p.put(JELLY_FRILL, on(m, 1.5 * sin(i / 3.0), -0.8, 1.5 * sin(i / 3.0 + 0.25), 0.2 * Math.sin(p.t * 2 + i * 2) + 0.4 * p.run, i * 2.1, 0), 200, Fx.FULL);
        p.put(JELLY[p.eyes], on(sized(m, wide, tall, wide), 0, 0, 0, 0, p.headYaw * 0.5, p.headRoll * 0.4), 200, Fx.FULL);
        if (go > 0) for (int i = 0; i < 3; i++) {
            double r = k * 1.5 - i * 0.16;
            if (r > 0 && r < 1) Render3D.glowRingFacing(p.c, v.x, v.y - p.pixel * 8 * r, v.z, p.pixel * (6 + 16 * r), p.pixel * 0.3, p.pixel * 1.6, p.tint.at(i * 0.25, 0.7 * (1 - r) * soft(r * 6)));
        }
    }

    // ------------------------------------------------------------------ robot

    private static final int STEEL = 0xC9D0DC, STEEL_DARK = 0x6E7688;
    private static Paint metal(int rgb) { return (s, u, v, w, h) -> shade(rgb, light(s, u, v, w, h) * (w > 4 && h > 3 && (u == 0 || u == w - 1) && (v == 0 || v == h - 1) ? 0.72f : 1)); }
    private static final HatModel BOT_BODY = m().box(-3.5, -4, -3, 3.5, 1.4, 3, metal(STEEL)).box(-2, -2.8, -3.4, 2, 0.4, -2.9, face(metal(STEEL_DARK), 0, 0, key('r', 0xFF5A5A, 'g', 0x6BE58C, 'y', 0xFFD257), "r.g.", "....", "yy..")).box(-2.6, -5, -2.2, 2.6, -3.9, 2.2, metal(STEEL_DARK)).box(-1.6, -5.8, -1.4, 1.6, -4.9, 1.4, own(245));
    private static final HatModel BOT_HEAD = pair(m().box(-5, 0, -4.4, 5, 6.6, 3.6, metal(STEEL)).box(-4, 0.8, -4.9, 4, 5.8, -4.3, (s, u, v, w, h) -> s == Side.FRONT ? (v == 0 && u < 3 ? 0xFF34405A : 0xFF161C2C) : shade(STEEL_DARK, 1)), 4.9, 2, -1.6, 6, 4.8, 1.2, metal(STEEL_DARK));
    private static final HatModel BOT_EYE = m().box(-1, -1, -0.15, 1, 1, 0.15, (s, u, v, w, h) -> accent(255)), BOT_MOUTH = m().box(-1.2, -0.25, -0.15, 1.2, 0.25, 0.15, (s, u, v, w, h) -> accent(200));
    private static final HatModel BOT_MAST = m().box(-0.5, 0, -0.5, 0.5, 2, 0.5, metal(STEEL_DARK)), BOT_BLADE = m().box(-7, -0.2, -0.8, 7, 0.2, 0.8, (s, u, v, w, h) -> u < 2 || u > w - 3 ? accent(240) : shade(STEEL_DARK, 1));
    private static final HatModel BOT_ARM = m().box(-0.7, -2.6, -0.7, 0.7, 0.4, 0.7, metal(STEEL_DARK)), BOT_HAND = m().box(-1, -1.4, -1, 1, 0.1, 1, metal(STEEL)).box(-1, -2.6, -1, -0.4, -1.3, 1, metal(STEEL_DARK)).box(0.4, -2.6, -1, 1, -1.3, 1, metal(STEEL_DARK));
    private static final HatModel BOT_AERIAL = m().box(-0.25, 0, -0.25, 0.25, 2.6, 0.25, metal(STEEL_DARK)).box(-0.7, 2.6, -0.7, 0.7, 4, 0.7, own(255));

    /** A flying helper. Its trick: it scans the surroundings with a fan of light. */
    private static void robot(Pose p, Matrix4f m) {
        double go = p.hold(), k = p.trick < 0 ? 0 : p.trick;
        m = on(m, 0, 0, 0, -0.35 * p.run, 0, 0);
        p.put(BOT_BODY, m);
        for (int i = 0; i < 5; i++) { double l = (p.t * 2.2 + i / 5.0) % 1; p.dot(m, 0, -6 - 5 * l * (0.7 + 0.5 * p.run), 0, 1.7 * (1 - 0.7 * l), p.tint.at(0.1 + l * 0.4, 0.55 * (1 - l))); }
        for (int s = -1; s <= 1; s += 2) {
            Matrix4f a = on(m, s * 4.1, 0.6, 0, -0.5 * p.run + 0.12 * Math.sin(p.t * 1.8 + s), 0, s * 0.25 + (s > 0 ? p.wave * (2 + 0.3 * Math.sin(p.t * 12)) : 0)), f = on(a, 0, -2.4, 0, 0.7 + 0.2 * Math.sin(p.t * 1.3 + s), 0, 0);
            p.put(BOT_ARM, a);
            p.put(BOT_ARM, f);
            p.put(BOT_HAND, on(f, 0, -2.5, 0, 0, p.t * 0.8 * s, 0));
        }
        Matrix4f h = on(head(p, m, 0, 1.8, 0), 0, 0, 0, 0.1 * go, 0.75 * go * Math.sin(k * Math.PI * 4), 0);
        p.put(BOT_HEAD, h);
        double open = p.eyes == 1 ? 0.18 : p.eyes == 2 ? 0.45 : 1;
        for (int s = -1; s <= 1; s += 2) p.put(BOT_EYE, sized(on(h, s * 2, 3.7 + (p.eyes == 2 ? 0.4 : 0), -5.05, 0, 0, p.eyes == 2 ? -s * 0.25 : 0), 1 + 0.25 * go, open * (1 - 0.35 * go), 1), 255, Fx.FULL);
        p.put(BOT_MOUTH, sized(on(h, 0, 1.7, -5.05, 0, 0, 0), 1, 1 + 2.2 * Math.max(0, Math.sin(p.t * 7)) * Math.max(0, Math.sin(p.t * 0.9)), 1), 255, Fx.FULL);
        p.put(BOT_MAST, on(h, 0, 6.5, 0, 0, 0, 0));
        double spin = p.t * 14 * (1 - 0.6 * p.sleep) + p.beat * 2;
        for (int i = 0; i < 2; i++) p.put(BOT_BLADE, on(h, 0, 8.4 + i * 0.05, 0, 0, spin + i * Math.PI / 2, 0));
        Matrix4f aerial = on(h, 3.6, 6.4, 1.6, 0.3 * p.run + 0.12 * Math.sin(p.t * 4), 0, -0.2 + p.lag * 0.6);
        p.put(BOT_AERIAL, aerial);
        p.dot(aerial, 0, 3.4, 0, 2.2, p.tint.at(0.4, 0.35 + 0.3 * Math.sin(p.t * 4)));
        if (go > 0) {
            Vec3d eye = p.point(h, 0, 3.7, -5.2);
            double up = 22 * Math.sin(0.45 * Math.sin(k * Math.PI * 7));
            for (int i = 0; i < 8; i++) {
                double a = -0.5 + i / 8.0, b = a + 1 / 8.0;
                Vec3d x = p.point(h, 22 * Math.sin(a), 3.7 + up, -5.2 - 22 * Math.cos(a)), y = p.point(h, 22 * Math.sin(b), 3.7 + up, -5.2 - 22 * Math.cos(b));
                int near = p.tint.at(0.3, 0.5 * go), far = p.tint.at(0.3 + i * 0.05, 0.06 * go);
                Render3D.quad(p.c, Render3D.GLOW, eye, x, y, eye, near, far, far, near);
            }
        }
    }

    // ------------------------------------------------------------------ bat

    private static final int BAT = 0x8471AC, BAT_DARK = 0x4E3F6C;
    private static final HatModel BAT_BODY = m().box(-2.6, -3.4, -2.4, 2.6, 1.6, 2.6, coat(BAT)).box(-2.9, -0.4, -3, 2.9, 2, 2.4, coat(0xB7A5D6));
    private static final HatModel[] BAT_HEAD = looks(e -> m().box(-4, -1, -4, 4, 5, 2.5, face(coat(BAT), e, 0xFF6B8B, key('n', 0xF0A0B4, 'w', 0xFFFFFF, 'm', BAT_DARK, 'p', 0xC98CB8),
            "........", ".AB..AB.", ".EF..EF.", ".CDnnCD.", "p.mmmm.p", "..w..w..")));
    private static final HatModel BAT_EAR = m().box(-1.8, 0, -0.5, 1.8, 2.6, 0.6, coat(BAT)).box(-1.2, 2.6, -0.4, 1.2, 4.4, 0.5, coat(BAT)).box(-0.6, 4.4, -0.3, 0.6, 5.6, 0.4, coat(BAT_DARK)).box(-1.1, 0.2, -0.9, 1.1, 3.4, -0.4, own(215));
    private static int hide(int i, int j, int len, int chord, boolean tip) {
        int edge = chord - (tip ? (i * i * chord) / (len * len + 6) : 0) - (i % 4 == 2 ? 2 : i % 4 == 0 ? 0 : 1);
        return j >= edge ? 0 : j == 0 || i % 4 == 0 ? 0xFF000000 | BAT_DARK : shade(0xA48CC8, 1.06f - j * 0.03f);
    }
    private static final HatModel[] BAT_WING = both(s -> wing(s, 6, 8, 0.4, (i, j) -> hide(i, j, 6, 8, false)));
    private static final HatModel[] BAT_TIP = both(s -> side(wing(s, 8, 8, 0.3, (i, j) -> hide(i, j, 8, 8, true)), s, -0.3, -0.4, -1.4, 0.6, 0.5, 0.2, coat(0xF3E6C4)));
    private static final HatModel BAT_FOOT = m().box(-0.6, -1.4, -0.6, 0.6, 0.2, 0.6, coat(BAT_DARK));

    /** Its trick: it hangs head down for a while, wrapped in its wings. It also sleeps that way. */
    private static void bat(Pose p, Matrix4f m) {
        double k = p.trick < 0 ? 0 : p.trick, over = Math.max(p.trick < 0 ? 0 : soft(k / 0.22) * soft((1 - k) / 0.22), p.sleep), small = 1 - 0.45 * over;
        m = on(m, 0, 2 * over, 0, -0.3 * p.run, 0, Math.PI * over + 0.08 * over * Math.sin(p.t * 1.8));
        p.put(BAT_BODY, m);
        double flap = -0.35 + 0.85 * sin(p.beat * 1.35), fold = 0.6 * sin(p.beat * 1.35 - 0.18);
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            // wrapped: the inner part turns down along the side, the outer one closes over the belly
            Matrix4f w = on(m, s * 2.4, 1.2, -1.6, -1.45 * over, -s * (0.15 + 0.2 * p.run) * (1 - over), s * flap * (1 - over));
            p.put(BAT_WING[i], sized(w, small, 1, 1));
            p.put(BAT_TIP[i], sized(on(w, s * 5.9 * small, 0, 0, 0, 0, s * (fold * (1 - over) + 2.2 * over)), small, 1, 1 - 0.1 * over));
            p.put(BAT_FOOT, on(m, s * 1.3, -3.3, 0, 0.3 + 0.6 * p.run, 0, 0));
        }
        Matrix4f h = head(p, m, 0, 1.8, -0.6);
        p.put(BAT_HEAD[p.trick >= 0 && k > 0.4 && k < 0.6 ? 2 : p.eyes], h);
        for (int s = -1; s <= 1; s += 2) p.put(BAT_EAR, on(h, s * 2.6, 4.7, -0.8, 0.45 * p.run + 0.07 * Math.sin(p.t * 3 + s), 0, -s * 0.25 + s * 0.08 * Math.sin(p.t * 2.2) + p.lag * 0.2));
        bubble(p, h, 1, 1, -4.4);
    }

    // ------------------------------------------------------------------ slime

    private static final HatModel[] SLIME = looks(e -> m().box(-3, 1.4, -3.2, 3, 6.4, 2.8, face(own(170), e, 0xE9FFE9, key('m', 0x24402A), "......", "AB..AB", "CD..CD", "..mm..", "......")));
    private static final HatModel SLIME_SKIN = m().box(-5, 0, -5, 5, 8.6, 5, (s, u, v, w, h) -> accent(s != Side.TOP && s != Side.BOTTOM && u == 1 && v > 0 && v < 4 ? 255 : u == 0 || u == w - 1 || v == h - 1 ? 185 : 235));
    private static final HatModel SLIME_LEAF = m().box(-0.3, 0, -0.3, 0.3, 1.8, 0.3, coat(0x4F8A35)).box(0, 1.4, -1, 3, 2, 1, coat(0x86C454)).box(-2.4, 1.6, -0.8, 0, 2.2, 0.8, coat(0x6BB046));

    /** Height of the body while it jumps, 1 at rest: crouch, stretch, land and wobble. k runs over crouch 0-a, air a-b, landing b-1. */
    private static double jelly(double k, double a, double b, double deep) {
        if (k < a) return 1 - deep * Math.sin(Math.PI * 0.5 * soft(k / a));
        double up = 1 - deep + (deep + 0.2) * soft((k - a) / 0.12);
        if (k < b) return up + (1.02 - up) * soft((k - a - 0.12) / Math.max(0.01, b - a - 0.12));
        double q = (k - b) / (1 - b);
        return 1.02 - 0.02 * q - deep * 1.3 * Math.sin(q * Math.PI * 3) * Math.exp(-q * 3.2) * soft((1 - q) / 0.2);
    }

    /** It hops on the spot, as if there was a floor. Its trick: a high jump, flat as a pancake after the landing. */
    private static void slime(Pose p, Matrix4f m) {
        double awake = 1 - p.sleep, hop = (p.t * 0.6 + p.beat * 0.2) % 1, k = p.trick, sy, high;
        if (k >= 0) {
            double air = Math.max(0, Math.min(1, (k - 0.2) / 0.42));
            high = 64 * air * (1 - air);
            sy = jelly(k, 0.2, 0.62, 0.42);
        } else {
            double air = Math.max(0, Math.min(1, (hop - 0.2) / 0.45));
            high = 18 * air * (1 - air) * awake;
            sy = 1 + (jelly(hop, 0.2, 0.65, 0.18) - 1) * awake + p.sleep * (-0.2 + 0.05 * Math.sin(p.t * 1.8));
        }
        double sx = 1 / Math.sqrt(Math.max(0.35, sy));
        Matrix4f b = sized(on(m, 0, -5 + high, 0, -0.2 * p.run, p.headYaw * 0.6, p.lag * 0.2), sx, sy, sx);
        p.put(SLIME[k > 0.62 && k < 0.8 ? 1 : p.eyes], b);
        p.put(SLIME_LEAF, on(b, 0, 8.5, 0, 0.35 * p.run + (1 - sy) * 0.8, 0.6, 0.25 * Math.sin(p.t * 3) + p.lag * 0.5));
        p.put(SLIME_SKIN, b, 100, p.light);
        double land = k < 0 ? -1 : (k - 0.62) / 0.3;
        if (land > 0 && land < 1) for (int i = 0; i < 10; i++) {
            double far = 6 + 9 * soft(land);
            p.dot(m, far * sin(i / 10.0), -5 + 5 * land * (1 - land) * (1 + hash(i)), far * sin(i / 10.0 + 0.25), 1.1 * (1 - land), p.tint.at(i / 10.0, 0.9 * (1 - land)));
        }
    }

    // ------------------------------------------------------------------ turtle

    private static final int TURT = 0x7DBE5C, SHELL = 0x7A5230;
    private static Paint plates(int row) {
        return (s, u, v, w, h) -> {
            boolean seam = s == Side.TOP ? (u + row) % 3 == 0 || (v + row) % 3 == 0 : (u + row) % 3 == 0 || v == h - 1;
            return seam ? shade(SHELL, light(s, u, v, w, h) * 0.8f) : accent(Math.max(0, Math.min(255, Math.round((185 + 18 * row) * light(s, u, v, w, h)))));
        };
    }
    private static final HatModel TURT_SHELL = m().box(-5, -0.6, -5, 5, 2.4, 5, plates(0)).box(-4, 2.4, -4, 4, 4, 4, plates(1)).box(-2.4, 4, -2.4, 2.4, 4.9, 2.4, plates(2)).box(-4.4, -1.6, -4.4, 4.4, -0.5, 4.4, coat(0xEFD9A0));
    private static final HatModel[] TURT_HEAD = looks(e -> m().box(-3, -1.8, -5.4, 3, 3.2, 0, face((s, u, v, w, h) -> shade(noise(u, v, 21) > 0.85f ? 0x5E9A44 : TURT, light(s, u, v, w, h)), e, 0x3A5A2A, key('p', 0xF2A58A, 'm', 0x4A7A38),
            "......", "AB..AB", "CD..CD", "p.mm.p", "......")));
    private static final HatModel[] TURT_FIN = both(s -> wing(s, 6, 4, 0.8, (i, j) -> j >= 4 - (i > 3 ? i - 3 : 0) ? 0 : shade((i + j) % 3 == 0 ? 0x5E9A44 : TURT, 1.05f)));
    private static final HatModel TURT_TAIL = m().box(-0.8, -0.5, 0, 0.8, 0.5, 2, coat(TURT));

    /** It swims with its fins. Its trick: it hides in the shell and spins like a top. */
    private static void turtle(Pose p, Matrix4f m) {
        double k = p.trick < 0 ? 0 : p.trick, in = Math.max(p.trick < 0 ? 0 : soft(k / 0.16) * soft((1 - k) / 0.16), p.sleep), out = 1 - 0.96 * in;
        double stroke = sin(p.beat * 0.5), back = sin(p.beat * 0.5 - 0.22);
        m = on(m, 0, -1, 0, 0.12 * stroke * (1 - in), Math.PI * 10 * soft((k - 0.12) / 0.76), 0.12 * p.hold() * Math.sin(p.t * 5));
        p.put(TURT_SHELL, m);
        if (out > 0.06) {
            for (int i = 0; i < 2; i++) {
                int s = i == 0 ? 1 : -1;
                p.put(TURT_FIN[i], sized(on(m, s * 3.6, 0, -4, 0.35 * back, -s * (0.35 + 0.45 * stroke), s * (0.5 * stroke - 0.1)), out, out, out));
                p.put(TURT_FIN[i], sized(on(m, s * 3.4, 0, 2.6, 0, -s * (0.9 + 0.3 * back), -s * 0.3 * back), 0.6 * out, 0.7 * out, 0.8 * out));
            }
            p.put(TURT_TAIL, sized(on(m, 0, 0, 4.8, 0, 0.35 * Math.sin(p.t * 3), 0), out, out, out));
            p.put(TURT_HEAD[p.eyes], sized(head(p, m, 0, 0.4, -4.2 + 4.4 * in), 0.55 + 0.45 * out, 0.4 + 0.6 * out, 1));
        }
        if (p.trick >= 0) for (int i = 0; i < 12; i++) {
            double a = i / 12.0 + p.t * 0.9, go = p.hold();
            p.dot(m, 8.5 * sin(a), 0.6 + 1.5 * (hash(i) - 0.5), 8.5 * sin(a + 0.25), 1.2 * go, p.tint.at(i / 12.0, 0.6 * go));
        }
        bubble(p, m, 1, 0, -5.6);
    }

    // ------------------------------------------------------------------ light orb

    /** Its trick: it bursts into small lights and gathers again. */
    private static void orb(Pose p, Matrix4f m) {
        double go = p.hold(), r = 6 * (1 + 0.10 * Math.sin(p.t * 3.4)) * (1 - 0.65 * go) * (1 - 0.3 * p.sleep);
        p.dot(m, 0, 0, 0, r * 1.9, p.tint.at(0, 0.3));
        p.dot(m, 0, 0, 0, r, p.tint.at(0.1, 1));
        p.dot(m, 0, 0, 0, r * 0.45, 0xFFFFFFFF);
        // three tilted orbits with a light and its tail on each
        for (int k = 0; k < 3; k++) {
            Matrix4f q = on(m, 0, 0, 0, 1.0 + 0.2 * Math.sin(p.t * 0.7 + k), k * Math.PI * 2 / 3 + p.t * 0.25, 0);
            for (int j = 0; j < 9; j++) {
                double a = p.t * (0.55 + 0.08 * k) + k * 0.33 - j * 0.022, far = 9.5 + 1.2 * p.run + 5 * go;
                p.dot(q, far * sin(a), far * sin(a + 0.25), 0, 1.5 * (1 - j / 10.0), p.tint.at(k / 3.0 + j * 0.02, 0.9 * (1 - j / 9.0)));
            }
        }
        if (go > 0) for (int i = 0; i < 20; i++) {
            double y = 1 - 2 * (i + 0.5) / 20, w = Math.sqrt(1 - y * y), a = i * 0.381966 + p.t * 0.35, far = 13 * go;
            p.dot(m, far * w * sin(a), far * y, far * w * sin(a + 0.25), 1.6, p.tint.at(i / 20.0, 0.85 * go));
        }
    }
}
