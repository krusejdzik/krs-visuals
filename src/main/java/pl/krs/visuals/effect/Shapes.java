package pl.krs.visuals.effect;

import java.util.Map;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.grain;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Blocky models used by the hit, marker, defeat and fatality effects. All designs are original. Centred on 0 unless noted. */
final class Shapes {
    private Shapes() {}

    static final HatModel HEART = HatModel.sprite(2, Map.of('r', 0xFFE5283C, 'd', 0xFFA81530, 'w', 0xFFFFD5DA),
            ".rr.rr.", "rwrrrrr", "rwrrrrd", "rrrrrrd", ".rrrrd.", "..rrd..", "...d...");
    static final HatModel STAR = HatModel.sprite(1.6, Map.of('y', 0xFFFFD83D, 'o', 0xFFE69A1C, 'w', 0xFFFFF6B8),
            "...y...", "...y...", "ywwyyyo", ".ywyyo.", "..yyo..", ".yyoyo.", ".yo..o.");
    static final HatModel GEM = HatModel.sprite(1.6, Map.of('g', 0xFF2BD46A, 'd', 0xFF128A42, 'w', 0xFFC9FFDD, 'l', 0xFF6BF09B),
            "..gg..", ".wlgd.", "wlggdd", "wlggdd", "llggdd", "lgggdd", ".lgdd.", "..dd..");
    static final HatModel FLAKE = HatModel.sprite(1, Map.of('w', 0xFFF2FBFF, 'b', 0xFF9FD8FF),
            "w..w..w", ".b.w.b.", "..bbb..", "wwbwbww", "..bbb..", ".b.w.b.", "w..w..w");
    static final HatModel COIN = HatModel.sprite(1.2, Map.of('y', 0xFFFFD23E, 'o', 0xFFD9921E, 'w', 0xFFFFF3B0),
            ".yyyy.", "ywwyyo", "ywooyo", "yyooyo", "yyyyoo", ".oooo.");
    static final HatModel BOLT = HatModel.sprite(1.4, Map.of('y', accent(255), 'w', 0xFFFFFFFF, 'o', accent(170)),
            "..wyy.", ".wyy..", "wyyyyo", "..yyo.", ".yyo..", ".yo...", "yo....");

    /** Eight-sided gem standing on its tip, in the chosen colour. */
    static final HatModel DIAMOND = layers(new double[]{1, 2, 3, 4, 4, 3, 2, 1}, 1.3);
    static final HatModel ARROW = arrow();
    static final HatModel SKULL = skull();
    static final HatModel CROWN = crown();
    /** Blade upwards, the grip at the bottom; 32 high, centred. */
    static final HatModel SWORD = sword(1);
    static final HatModel GREAT_SWORD = sword(2);
    static final HatModel CUBE = new HatModel().box(-4, -4, -4, 4, 4, 4, (s, u, v, w, h) ->
            u == 0 || v == 0 || u == 7 || v == 7 ? accent(255) : u == 1 || v == 1 || u == 6 || v == 6 ? accent(120) : accent(185));
    /** Feet at 0. */
    static final HatModel GHOST = ghost();
    static final HatModel GRAVE = grave();
    static final HatModel ANVIL = anvil();
    static final HatModel METEOR = ball(5.2, (x, y, z) -> {
        float n = noise(x * 3 + z, y * 5 - z * 2, 11);
        return n > 0.72f ? 0xFFFFB02E : n > 0.58f ? 0xFFE8541A : shade(0x4A3A3C, 0.7f + n);
    });
    static final HatModel VOID = ball(5.2, (x, y, z) -> 0xFF050308);
    static final HatModel CLOUD = cloud();
    static final HatModel ROCK = new HatModel().box(-3, -3, -3, 3, 3, 3, grain(0x57484A)).box(-1.5, 2, -2, 2.5, 4, 2, grain(0x6A5A5A));
    static final HatModel ICE_SPIKE = new HatModel().box(-2.5, 0, -2.5, 2.5, 9, 2.5, ice(3)).box(-1.6, 9, -1.6, 1.6, 15, 1.6, ice(5)).box(-0.7, 15, -0.7, 0.7, 19, 0.7, ice(7));
    static final HatModel ICE_BLOCK = new HatModel().box(-9, 0, -6, 9, 35, 6, ice(1)).box(-7, 35, -5, 4, 38, 4, ice(2)).box(-11, 0, -4, -9, 22, 4, ice(4)).box(9, 0, -4, 11, 28, 3, ice(6))
            .box(-5, 0, -8, 6, 17, -6, ice(8)).box(-6, 0, 6, 4, 25, 8, ice(9));
    /** One half of the jaws: the hinge at 0, the teeth at the top, bent towards negative z. */
    static final HatModel JAW = jaw();

    private static HatModel layers(double[] half, double step) {
        HatModel m = new HatModel();
        for (int i = 0; i < half.length; i++) {
            double h = half[i] * 0.8, y = (i - half.length / 2.0) * step;
            int low = i < half.length / 2 ? 0 : 35;
            m.box(-h, y, -h, h, y + step, h, (s, u, v, w, hh) -> accent(Math.min(255, 130 + low + (s.ordinal() * 37 % 5) * 16 + (u * 2 < w ? 25 : 0))));
        }
        return m;
    }

    private static HatModel arrow() {
        HatModel m = new HatModel().box(-1.5, 0, -1.5, 1.5, 6, 1.5, (s, u, v, w, h) -> accent(u == 0 ? 255 : 205));
        for (int i = 0; i < 5; i++) {
            double h = 4.5 - i;
            int b = 255 - i * 18;
            m.box(-h, -1 - i, -1.5, h, -i, 1.5, (s, u, v, w, hh) -> accent(u == 0 || u == w - 1 ? Math.max(90, b - 80) : b));
        }
        return m;
    }

    private static HatModel skull() {
        int bone = 0xE9E4D4;
        return new HatModel()
                .box(-4, -2, -4, 4, 5, 4, (s, u, v, w, h) -> {
                    if (s == HatModel.Side.FRONT) {
                        if ((v == 3 || v == 4) && (u == 1 || u == 2 || u == 5 || u == 6)) return v == 3 && (u == 2 || u == 5) ? accent(255) : 0xFF1B1620;
                        if (v == 5 && (u == 3 || u == 4)) return 0xFF3A333C;
                    }
                    return shade(bone, (v == 0 ? 1.04f : 1) - 0.1f * noise(u, v, s.ordinal()));
                })
                .box(-3, -4, -4, 3, -2, 3, (s, u, v, w, h) -> s == HatModel.Side.FRONT && u % 2 == 1 ? 0xFF3A333C : shade(bone, 0.86f - 0.08f * noise(u, v, 9)));
    }

    private static HatModel crown() {
        HatModel.Paint gold = (s, u, v, w, h) -> shade(0xFFC832, 0.9f + 0.25f * noise(u, v, s.ordinal()) - (v == h - 1 ? 0.2f : 0));
        HatModel m = new HatModel();
        for (int i = 0; i < 4; i++) {
            boolean x = i < 2;
            double s = i % 2 == 0 ? -5 : 4;
            if (x) m.box(-5, -2, s, 5, 1, s + 1, gold); else m.box(s, -2, -4, s + 1, 1, 4, gold);
        }
        for (int[] p : new int[][]{{-5, -5}, {4, -5}, {-5, 4}, {4, 4}, {-1, -5}, {0, 4}, {-5, 0}, {4, -1}}) {
            m.box(p[0], 1, p[1], p[0] + 1, 3, p[1] + 1, gold);
            m.box(p[0], 3, p[1], p[0] + 1, 4, p[1] + 1, (s, u, v, w, h) -> accent(255));
        }
        return m;
    }

    private static HatModel sword(int k) {
        double d = 0.5 * k, w = 1.5 * k;
        HatModel m = new HatModel();
        m.box(-w, -7, -d, w, 13, d, (s, u, v, fw, h) -> s == HatModel.Side.FRONT || s == HatModel.Side.BACK
                ? (u == 0 || u == fw - 1 ? 0xFFF4FAFF : u == 1 && fw < 5 || fw > 5 && (u == 2 || u == 3) ? (v % 5 == 2 ? accent(255) : accent(150)) : shade(0xAEBBCB, 0.92f + 0.16f * noise(u, v, 3)))
                : 0xFFDCE8F2);
        m.box(-w * 0.66, 13, -d, w * 0.66, 15, d, grain(0xE2ECF5)).box(-w * 0.33, 15, -d, w * 0.33, 16.5, d, grain(0xF4FAFF));
        m.box(-w * 2.6, -9, -d * 1.6, w * 2.6, -7, d * 1.6, (s, u, v, fw, h) -> u == 0 || u == fw - 1 ? accent(255) : shade(0xD9A53A, 0.85f + 0.3f * noise(u, v, 4)));
        m.box(-w * 0.5, -14, -d, w * 0.5, -9, d, (s, u, v, fw, h) -> v % 2 == 0 ? 0xFF5A3A22 : 0xFF3F2716);
        m.box(-w * 0.8, -16, -d * 1.5, w * 0.8, -14, d * 1.5, (s, u, v, fw, h) -> accent(v == 0 ? 255 : 190));
        return m;
    }

    private static HatModel ghost() {
        HatModel.Paint cloth = (s, u, v, w, h) -> {
            if (s == HatModel.Side.FRONT) {
                if ((v == 3 || v == 4) && (u == 2 || u == 5)) return 0xFF2A2F4A;
                if (v == 6 && (u == 3 || u == 4)) return 0xFF2A2F4A;
                if (v == 5 && (u == 1 || u == 6)) return 0xFFFFC2D4;
            }
            return shade(0xEFF6FF, 1 - 0.05f * v * 0.5f);
        };
        HatModel m = new HatModel().box(-4, 3, -4, 4, 12, 4, cloth).box(-3, 12, -3, 3, 13, 3, grain(0xF6FAFF));
        for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++)
            if ((x == 0 || z == 0 || x == 3 || z == 3)) m.box(-4 + x * 2, (x + z) % 2 == 0 ? 1 : 2, -4 + z * 2, -2 + x * 2, 3, -2 + z * 2, grain(0xDCE7F7));
        return m.box(4, 6, -2, 6, 8, 0, grain(0xE6EEFB)).box(-6, 7, -2, -4, 9, 0, grain(0xE6EEFB));
    }

    private static HatModel grave() {
        String[] sign = {"##..#..##", "#.#.#.#.#", "##..#.##.", "#.#.#.#.."};
        HatModel.Paint stone = (s, u, v, w, h) -> {
            if (s == HatModel.Side.FRONT && w == 12 && v >= 3 && v < 7 && u >= 1 && u < 10 && sign[v - 3].charAt(u - 1) == '#') return 0xFF3C4048;
            float n = noise(u, v, s.ordinal() + 5);
            if (v > h - 5 && n > 0.62f) return shade(0x5E7D46, 0.8f + n * 0.3f);
            return shade(0x8B9099, 0.82f + n * 0.28f);
        };
        return new HatModel().box(-6, 0, -2, 6, 14, 2, stone).box(-5, 14, -2, 5, 15, 2, stone).box(-3, 15, -2, 3, 16, 2, stone)
                .box(-8, 0, -3.5, 8, 2, 3.5, grain(0x6E737C)).box(-6, 0, -14, 6, 1.5, -3.5, (s, u, v, w, h) -> shade(noise(u, v, 8) > 0.75f ? 0x6B8F45 : 0x6E4E34, 0.8f + 0.35f * noise(u, v, 2)))
                .box(-1, 1.5, -7, 0, 5, -6, grain(0x4D8A3A)).box(-2, 5, -8, 1, 7, -5, (s, u, v, w, h) -> (u + v) % 3 == 1 ? 0xFFFFE27A : accent(235));
    }

    private static HatModel anvil() {
        HatModel.Paint iron = (s, u, v, w, h) -> shade(0x4A4C55, (v == 0 ? 1.25f : 0.95f) + 0.2f * noise(u, v, s.ordinal()) - (u == 0 || u == w - 1 ? 0.12f : 0));
        return new HatModel().box(-6, 0, -6, 6, 4, 6, iron).box(-4, 4, -5, 4, 5, 5, iron).box(-2, 5, -4, 2, 10, 4, iron).box(-5, 10, -8, 5, 16, 8, iron);
    }

    private interface Vox { int at(int x, int y, int z); }

    /** A rough ball of unit cubes; only the outer ones are kept. */
    private static HatModel ball(double radius, Vox paint) {
        HatModel m = new HatModel();
        int n = (int) Math.ceil(radius);
        for (int x = -n; x < n; x++) for (int y = -n; y < n; y++) for (int z = -n; z < n; z++) {
            double d = Math.sqrt((x + .5) * (x + .5) + (y + .5) * (y + .5) + (z + .5) * (z + .5));
            if (d > radius || d < radius - 1.8) continue;
            int c = paint.at(x, y, z);
            m.box(x, y, z, x + 1, y + 1, z + 1, (s, u, v, w, h) -> c);
        }
        return m;
    }

    private static HatModel cloud() {
        HatModel m = new HatModel();
        int[][] b = {{-12, 0, -8, 12, 4, 8}, {-8, 4, -6, 6, 7, 5}, {-16, 1, -4, -12, 4, 4}, {12, 0, -5, 16, 3, 6}, {-6, 0, 8, 8, 3, 12}, {-9, 0, -12, 4, 3, -8}, {-2, 7, -3, 4, 9, 3}};
        for (int[] q : b) m.box(q[0], q[1], q[2], q[3], q[4], q[5], (s, u, v, w, h) -> shade(0x5B6078, s == HatModel.Side.TOP ? 1.25f : 0.8f + 0.25f * noise(u / 2, v / 2, w)));
        return m;
    }

    private static HatModel.Paint ice(int seed) {
        return (s, u, v, w, h) -> {
            float n = noise(u / 2 + v, v / 3, seed);
            return u == 0 || v == 0 || u == w - 1 ? 0xFFEFFBFF : (u + v + seed) % 11 == 0 ? 0xFFE2F6FF : shade(0x8CCBF5, 0.9f + 0.25f * n);
        };
    }

    private static HatModel jaw() {
        HatModel.Paint hide = (s, u, v, w, h) -> s == HatModel.Side.FRONT ? shade(0xA62A3E, 0.75f + 0.35f * noise(u / 2, v / 2, 6)) : shade(0x3B2B4A, 0.75f + 0.45f * noise(u, v, 5));
        HatModel m = new HatModel().box(-12, -4, 0, 12, 14, 4, hide).box(-16, -4, -5, -12, 12, 2, hide).box(12, -4, -5, 16, 12, 2, hide)
                .box(-9, 14, 0.5, 9, 17, 4, hide);
        for (int i = 0; i < 5; i++) {
            double x = -10 + i * 5, y = i == 0 || i == 4 ? 14 : 17;
            tooth(m, x, y, -1, i % 2 == 0 ? 6 : 8);
        }
        tooth(m, -14, 12, -3, 5);
        tooth(m, 14, 12, -3, 5);
        // eyes on the outer side
        for (int x : new int[]{-7, 4}) m.box(x, 7, 4, x + 3, 10, 4.6, (s, u, v, w, h) -> u == 1 ? 0xFF1B0D1E : accent(255));
        return m;
    }

    private static void tooth(HatModel m, double x, double y, double z, double h) {
        m.box(x - 1.7, y, z, x + 1.7, y + h * 0.4, z + 3.2, grain(0xEFE7CF)).box(x - 1.1, y + h * 0.4, z - 0.4, x + 1.1, y + h * 0.75, z + 1.8, grain(0xF7F1DF))
                .box(x - 0.5, y + h * 0.75, z - 0.8, x + 0.5, y + h, z + 0.4, grain(0xFFFCF0));
    }
}
