package pl.krs.visuals.effect;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.HatModel.solid;

/** Carved models for the end crystals. The cages are 11 cubes wide, which is one block of the crystal in the game. */
final class CrystalModels {
    static final String[] NAMES = {"Royal crystal", "Ender eye", "Ice crystal", "Magma", "Heart", "Skull", "Planet", "Nether star", "Amethyst", "Slime"};

    /** One look: two cages turning in each other around a heart, every one of them may be missing. */
    record Look(HatModel outer, HatModel inner, HatModel core, double size, boolean faces, boolean glows, int light) {}

    private static final Look[] MADE = new Look[NAMES.length];

    private CrystalModels() {}

    static Look of(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return MADE[i] == null ? MADE[i] = make(i) : MADE[i];
        return of(NAMES[0]);
    }

    private interface Bar { int at(int along, int corner, float grain); }

    /** Twelve bars of a cube; along counts from the middle of a bar, corner is 1 at the ends and 2 on the cube of the corner itself. */
    private static HatModel cage(int seed, Bar paint) {
        return solid(5, -5, 5, 5, (x, y, z) -> {
            int ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z), out = (ax == 5 ? 1 : 0) + (ay == 5 ? 1 : 0) + (az == 5 ? 1 : 0);
            float g = Voxels.grain(x, y, z, seed);
            int least = Math.min(ax, Math.min(ay, az));
            if (out == 3) return paint.at(5, 2, g);
            if (out == 2) return paint.at(least, least >= 3 ? 1 : 0, g);
            // brackets in the corners of every side
            return out == 1 && least == 4 && ax + ay + az == 13 ? paint.at(4, 1, g) : 0;
        });
    }

    /** Eight-sided stone standing on its tip; every side has a brightness of its own, like a cut gem. */
    private static HatModel gem(int r, double tall, HatModel.Cell paint) {
        int h = (int) Math.ceil(r * tall);
        return HatModel.solid(r, -h, h, r, (x, y, z) -> Math.abs(x) + Math.abs(z) + Math.abs(y) / tall <= r + 0.2 ? paint.at(x, y, z) : 0);
    }

    private static int cut(int x, int y, int z) {
        int side = Math.abs(x) >= Math.abs(z) ? x >= 0 ? 0 : 2 : z >= 0 ? 1 : 3;
        int b = 150 + new int[]{40, 0, 62, 22}[side] + (y > 0 ? 34 : y < 0 ? -22 : 40);
        return Math.min(255, b + (Math.abs(x) == Math.abs(z) ? 18 : 0));
    }

    private static Look make(int i) {
        return switch (i) {
            case 0 -> new Look(cage(1, (a, c, g) -> c == 2 ? accent(255) : shade(c == 1 ? 0xFFE08A : a == 0 ? 0xFFF2BC : 0xE8B13A, 1 + g * .22f)),
                    cage(2, (a, c, g) -> c == 2 ? 0xFFFFF3C4 : accent(c == 1 ? 235 : 175 + Math.round(g * 40))),
                    gem(4, 1.3, (x, y, z) -> accent(cut(x, y, z))), 1, false, true, 0);
            case 1 -> new Look(cage(3, (a, c, g) -> c == 2 ? 0xFF35E0A0 : a % 3 == 1 && g > .12f ? 0xFF9A4BE8 : shade(0x2B1C40, 1.05f + g * .5f)),
                    null, eye(), 1.15, true, true, 0x35E0A0);
            case 2 -> new Look(cage(4, (a, c, g) -> c == 2 ? 0xFFFFFFFF : shade(c == 1 ? 0xE6F8FF : 0x9AD6F7, 1.02f + g * .3f)),
                    cage(5, (a, c, g) -> shade(c > 0 ? 0xFFFFFF : 0x6FB9EE, 1 + g * .25f)),
                    solid(5, -5, 5, 5, (x, y, z) -> {
                        int f = x == 0 ? flake(y, z) : y == 0 ? flake(x, z) : z == 0 ? flake(x, y) : 0;
                        return f == 0 ? Math.abs(x) + Math.abs(y) + Math.abs(z) <= 2 ? 0xFFFFFFFF : 0 : f;
                    }), .95, false, true, 0x9CDCFF);
            case 3 -> new Look(cage(6, (a, c, g) -> g > .40f && c < 2 ? 0xFFFF7A1E : shade(0x3A3238, 1 + g * .55f)),
                    cage(7, (a, c, g) -> g < -.36f ? 0 : shade(c == 2 ? 0xFF9A2E : 0x4A3B3C, 1 + g * .4f)),
                    Voxels.ball(4.6, (x, y, z) -> {
                        double f = Math.abs(Voxels.field(x, y, z, .62, 3));
                        return f < .20 ? 0xFFFFE27A : f < .42 ? 0xFFFF9A26 : f < .66 ? 0xFFD9480F : shade(0x4B2A26, 1 + Voxels.grain(x, y, z, 5) * .4f);
                    }), 1, false, true, 0xFF7A1E);
            case 4 -> new Look(cage(8, (a, c, g) -> c == 2 ? 0xFFFFF6D0 : shade(a % 2 == 0 ? 0xFFD35A : 0xE2A02B, 1 + g * .2f)),
                    null, Voxels.HEART, 1, true, true, 0xFF4058);
            case 5 -> new Look(cage(9, (a, c, g) -> c == 2 ? 0xFF6CF3FF : shade(c == 1 ? 0x4C4650 : 0x35313A, 1 + g * .4f)),
                    null, skull(), .92, true, true, 0x58E6F5);
            case 6 -> new Look(solid(10, 0, 0, 10, (x, y, z) -> {
                double r = Math.hypot(x, z);
                return r < 7 || r > 10.3 || r > 8.4 && r < 8.9 ? 0 : shade(r < 8.5 ? 0xE9CFA0 : 0xBFA277, 1 + .18f * (float) Math.sin(r * 5) + .1f * Voxels.grain(x, 0, z, 4));
            }), null, Voxels.ball(5.4, (x, y, z) -> {
                double land = Voxels.field(x + 3, y, z, .42, 5), sky = Voxels.field(x, y * 1.6, z + 9, .55, 11);
                if (Math.abs(y) >= 5 || Math.abs(y) == 4 && land > 0) return shade(0xF2FAFF, 1);
                if (sky > 1.05) return 0xFFFFFFFF;
                return land > .35 ? shade(land > .9 ? 0x9A8A4E : 0x4FA548, 1 + .2f * Voxels.grain(x, y, z, 3)) : shade(mix(0x2160C0, 0x3C9BE8, land + 1), 1);
            }), 1.1, false, false, 0x4FA0FF);
            case 7 -> new Look(cage(10, (a, c, g) -> c == 2 ? 0xFFFFFFFF : accent(c == 1 ? 245 : 190 + Math.round(g * 45))),
                    null, solid(7, -7, 7, 3, (x, y, z) -> {
                double d = Math.pow(Math.abs(x) / 7.2, .62) + Math.pow(Math.abs(y) / 7.2, .62) + Math.pow(Math.abs(z) / 3.6, .8);
                if (d > 1) return 0;
                return shade(mix(0xFFFFFF, 0x9FB8D8, d * 1.1 - .25), (x + y) % 2 == 0 ? 1.02f : .95f);
            }), .95, false, true, 0xE8F2FF);
            case 8 -> new Look(null, null, shards(), 1.05, false, true, 0);
            default -> new Look(null, solid(5, -5, 5, 5, (x, y, z) -> shade(Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) == 5 && (Math.abs(x) == 5 ? 1 : 0) + (Math.abs(y) == 5 ? 1 : 0) + (Math.abs(z) == 5 ? 1 : 0) > 1 ? 0xA8F088 : 0x74CF5A, 1 + .08f * Voxels.grain(x, y, z, 2))),
                    solid(3, -3, 3, 3, (x, y, z) -> {
                        if (z == -3 && (y == 1 || y == 0) && (x == -2 || x == 2)) return y == 1 && x == 2 ? 0xFFEFFFE8 : 0xFF17331A;
                        if (z == -3 && y == -2 && x >= 0 && x <= 1) return 0xFF17331A;
                        return shade(0x4FA83E, 1 + .16f * Voxels.grain(x, y, z, 6));
                    }), 1.0, true, false, 0x7BE05C);
        };
    }

    private static int flake(int a, int b) {
        int m = Math.max(Math.abs(a), Math.abs(b)), n = Math.min(Math.abs(a), Math.abs(b));
        boolean on = n == 0 || m == n && m <= 3 || m == 4 && n == 1;
        return on ? shade(mix(0xFFFFFF, 0x8CCDF5, (m + n) / 7.0), 1) : 0;
    }

    /** Looks towards negative z. */
    private static HatModel eye() {
        return Voxels.ball(5.4, (x, y, z) -> {
            double r = Math.hypot(x, y);
            if (z < -2) {
                if (x == 0 && Math.abs(y) <= 2 || Math.abs(x) == 1 && y == 0) return 0xFF07140F;
                if (x == 1 && y == 2) return 0xFFFFFFFF;
                if (r < 3.3) return shade(mix(0xC9FF8A, 0x2FBF7A, r / 3.3), 1 + .2f * noise(x, y, 3));
                if (r < 4) return 0xFF0E4A3A;
            }
            float g = Voxels.grain(x, y, z, 8);
            return shade(mix(0x2C9C78, 0x0F4438, (z + 5) / 9.0), 1 + g * .35f);
        });
    }

    private static HatModel skull() { return solid(4, -5, 4, 4, skullCell()); }

    static HatModel.Cell skullCell() {
        return (x, y, z) -> {
            int ax = Math.abs(x), ay = Math.abs(y);
            if (y < -2 ? ax > 3 || z > 1 : ax == 4 && (y == 4 || z == 4 || z == -4 && y < 0) || y == 4 && z == 4) return 0;
            if (z == -4) {
                if ((y == 0 || y == 1) && (ax == 2 || ax == 1 && y == 0 || ax == 3 && y == 1)) return ax == 2 && y == 0 ? 0xFF7DF6FF : 0xFF14181F;
                if (x == 0 && (y == -1 || y == -2)) return 0xFF20242C;
                if (y < -2 && ax % 2 == 1) return 0xFF2A2F38;
            }
            return shade(y < -2 ? 0xD3CDBB : 0xEDE8D8, (y > 2 ? 1.04f : .98f) + Voxels.grain(x, y, z, 7) * .16f);
        };
    }

    /** Spikes growing out of one point. */
    private static HatModel shards() {
        double[][] way = {{0, 1, 0, 8}, {0, -1, 0, 7}, {1, .15, .2, 7}, {-1, .1, -.3, 7}, {.2, -.1, 1, 7}, {-.1, .2, -1, 7}, {.8, .9, .6, 7.5}, {-.8, .8, .7, 7}, {.7, .8, -.9, 7}, {-.9, .9, -.7, 7.5},
                {.8, -.9, .8, 6.5}, {-.7, -.8, .9, 7}, {.9, -.8, -.7, 7}, {-.8, -.9, -.8, 6.5}};
        for (double[] w : way) { double l = Math.sqrt(w[0] * w[0] + w[1] * w[1] + w[2] * w[2]); w[0] /= l; w[1] /= l; w[2] /= l; }
        return solid(8, -8, 8, 8, (x, y, z) -> {
            for (int i = 0; i < way.length; i++) {
                double[] w = way[i];
                double p = x * w[0] + y * w[1] + z * w[2], q = Math.sqrt(Math.max(0, x * x + y * y + z * z - p * p)), k = p / w[3];
                if (p < 0 || k > 1 || q > 1.75 * Math.sqrt(1 - k * k * .9)) continue;
                int b = 120 + (int) (k * 120) + (i * 37 % 5) * 6;
                return k > .82 ? 0xFFFFF4FF : accent(Math.min(255, b));
            }
            return 0;
        });
    }

    // ------------------------------------------------------------------ what flies away

    static final HatModel BAR = new HatModel().box(-3, -.6, -.6, 3, .6, .6, HatModel.grain(0xF3F6FF));
    static final HatModel CHIP = gem(2, 1.4, (x, y, z) -> accent(cut(x, y, z)));
    static final HatModel BASE = new HatModel().box(-6, 0, -6, 6, 4, 6, (s, u, v, w, h) -> {
        float n = noise(u / 2 + 3, v / 2, s.ordinal() + 21) * .6f + noise(u, v, s.ordinal()) * .4f;
        return shade(n > .62f ? 0x9A9A9A : n > .38f ? 0x5C5C5C : 0x2F2F2F, 1);
    });
}
