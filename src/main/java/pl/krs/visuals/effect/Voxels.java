package pl.krs.visuals.effect;

import java.util.function.IntUnaryOperator;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.carve;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Small carved models shared by the block halos, auras and trails. The front is at negative z, y is up. */
final class Voxels {
    private Voxels() {}

    static float grain(int x, int y, int z, int seed) { return noise(x * 13 + z * 7, y * 11 + z * 5, seed) - 0.5f; }

    // ------------------------------------------------------------------ plants

    /** An open flower with n petals, about 11 cubes across, lying flat with its face up. */
    static HatModel flower(int petals, int inner, int outer, int middle, double wide) {
        return carve(6, -1, 3, 6, (x, y, z) -> {
            double r = Math.hypot(x, z), a = Math.atan2(z, x), lobe = Math.abs(Math.cos(petals * a / 2));
            if (y == -1) return r < 2 ? shade(0x4F8F35, 1 + grain(x, y, z, 3) * .2f) : 0;
            if (r < 1.8) return y <= 1 ? shade(middle, (y == 1 && r < 1 ? 1.12f : .95f) + grain(x, y, z, 5) * .25f) : 0;
            double edge = 1.8 + wide * Math.pow(lobe, .55);
            if (r > edge) return 0;
            int level = r < 3 ? 0 : r < 4.6 ? 1 : 2;     // petals curl up
            if (y != level && y != level - 1) return 0;
            float seam = lobe < .45 ? .8f : 1f;
            return shade(mix(inner, outer, (r - 1.6) / (wide - .2)), seam * (1 + grain(x, 0, z, 7) * .1f));
        });
    }

    static final HatModel ROSE = carve(4, -1, 4, 4, (x, y, z) -> {
        double r = Math.hypot(x, z), a = Math.atan2(z, x) / (Math.PI * 2);
        if (y == -1) return r < 2.6 ? shade(0x4F8F35, 1) : 0;
        double top = r < 1.6 ? 4 : r < 3 ? 3.2 : 2;
        if (r > 2.6 + Math.min(1.8, y * .9) || y > top) return 0;
        boolean fold = Math.floorMod((int) Math.floor(r * 1.05 + a * 2), 2) == 0;
        return shade(fold ? 0xE23B4E : 0xA81D34, (y >= top - 1 ? 1.12f : .92f) + grain(x, y, z, 9) * .08f);
    });

    /** Poppy, daisy, cornflower, orchid, buttercup, rose. */
    static final HatModel[] FLOWERS = {
            flower(4, 0x7E1218, 0xF0453A, 0x2A2022, 4), flower(8, 0xE6E2D2, 0xFFFFFF, 0xF5C02E, 4), flower(6, 0x2F48B8, 0x6E9BFF, 0x24306E, 3.8),
            flower(5, 0xA8408A, 0xF7A8E0, 0xFFE07A, 4), flower(5, 0xD98A12, 0xFFE04A, 0xB86A10, 3.6), ROSE};

    static final HatModel BLOSSOM = flower(5, 0xD9588C, 0xFFD3E4, 0xFFE9A0, 4);

    static final HatModel LEAF = carve(5, 0, 1, 2, (x, y, z) -> {
        double half = 2.5 * Math.sqrt(Math.max(0, 1 - Math.pow((x + .5) / 5.2, 2))) * (x > 2 ? .7 : 1);
        if (Math.abs(z) > half || y != (Math.abs(z) == 2 || x > 3 ? 1 : 0)) return 0;
        return z == 0 ? shade(0x8CC653, 1) : shade((x + Math.abs(z)) % 3 == 0 ? 0x3F8A32 : 0x57A840, 1 + grain(x, y, z, 4) * .14f);
    });

    static HatModel petal(int base, int tip) {
        return carve(4, 0, 2, 3, (x, y, z) -> {
            double half = 3.1 * Math.sqrt(Math.max(0, 1 - Math.pow((x - .6) / 4.2, 2)));
            if (Math.abs(z) > half || x == 4 && z == 0) return 0;
            int level = Math.abs(z) == 3 || x == 4 ? 2 : Math.abs(z) == 2 || x == -3 ? 1 : 0;
            return y != level ? 0 : shade(mix(base, tip, (x + 3) / 5.0), z == 0 && x < 2 ? .93f : 1 + grain(x, 0, z, 6) * .07f);
        });
    }

    static final HatModel[] PETALS = {petal(0xD9588C, 0xFFC4DA), petal(0xE783A8, 0xFFE6EF), petal(0xC24A7C, 0xF7A9C6)};

    // ------------------------------------------------------------------ hearts, music

    static HatModel heart(int dark, int bright, int shine) {
        return carve(6, -6, 5, 3, (x, y, z) -> {
            double X = x / 4.55, Y = (y + .2) / 4.4, Z = z / 3.1, q = X * X + Y * Y + Z * Z * .9 - 1;
            if (q * q * q - X * X * Y * Y * Y - .08 * Z * Z * Y * Y * Y > 0) return 0;
            if (z != 0 && y >= 1 && y <= 3 && (x == -3 && y <= 2 || x == -2 && y >= 2)) return shine;
            return shade(mix(dark, bright, (y + 5) / 8.0 - Math.max(0, x) * .05), 1 + grain(x, y, z, 2) * .06f);
        });
    }

    static final HatModel HEART = heart(0x9A1022, 0xF53B4C, 0xFFFFE9EC), GOLD_HEART = heart(0xB06A10, 0xFFD447, 0xFFFFFBE0);

    private static int head(int rgb, int x, int y, int z, double cx) {
        double u = (x - cx) * .94 - y * .3, v = y * .94 + (x - cx) * .3;
        if (u * u / 8.4 + v * v / 4.6 + z * z / 2.9 > 1) return 0;
        return v > .9 && u < 0 ? mix(rgb, 0xFFFFFF, .55) : shade(rgb, (float) (1 + v * .1));
    }

    /** An eighth note with a flag. */
    static HatModel note(int rgb) {
        return carve(7, -2, 11, 1, (x, y, z) -> {
            int c = head(rgb, x, y, z, -1);
            if (c != 0) return c;
            if (z != 0 || y < 0) return 0;
            if (x == 2) return shade(rgb, .55f);
            int drop = x == 3 ? 10 : x == 4 ? 9 : x == 5 ? 7 : x == 6 ? 5 : -9;
            return y <= drop && y > drop - (x == 6 ? 2 : 3) ? shade(rgb, .72f) : 0;
        });
    }

    static HatModel pair(int rgb) {
        return carve(9, -2, 12, 1, (x, y, z) -> {
            int c = head(rgb, x, y, z, -5);
            if (c == 0) c = head(rgb, x, y - 1, z, 4);
            if (c != 0) return c;
            if (z != 0 || y < 0) return 0;
            int beam = x < -1 ? 10 : x < 3 ? 11 : 12;
            if (x >= -2 && x <= 7 && y <= beam && y > beam - 3) return shade(rgb, .72f);
            return x == -2 || x == 7 && y > 0 ? y <= beam ? shade(rgb, .55f) : 0 : 0;
        });
    }

    /** A record lying flat; the label takes the player's colour. */
    static final HatModel DISC = carve(8, 0, 0, 8, (x, y, z) -> {
        double r = Math.hypot(x, z), a = Math.atan2(z, x);
        if (r > 8.3 || r < .8) return 0;
        if (r < 3.3) return accent(r < 1.6 ? 150 : 235);
        boolean shine = Math.abs(Math.sin(a - .75)) < .2;
        return r > 7.4 ? shade(0x17171D, 1) : shade((int) (r * 1.2) % 2 == 0 ? 0x2B2B36 : 0x1D1D25, shine ? 1.9f : 1f);
    });

    // ------------------------------------------------------------------ stones and planets

    static HatModel ore(int bright, int mid, int dark, int seed) {
        return carve(4, -4, 4, 4, (x, y, z) -> {
            int ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z), out = (ax > 3 ? 1 : 0) + (ay > 3 ? 1 : 0) + (az > 3 ? 1 : 0);
            if (out == 0) {
                float n = noise(x * 5 + z * 3 + 40, y * 3 - z + 40, seed);
                return shade(n > .78f ? 0x9A9A9A : n < .25f ? 0x686868 : 0x7F7F7F, 1);
            }
            if (out > 1) return 0;
            int u = ax > 3 ? z : x, v = ay > 3 ? z : y, face = ax > 3 ? x : ay > 3 ? y * 3 : z * 5;
            for (int i = 0; i < 4; i++) {       // clusters of gems stand out of the stone
                int cu = Math.round(noise(i, face + 30, seed) * 5 - 2.5f), cv = Math.round(noise(i + 9, face + 30, seed) * 5 - 2.5f);
                int du = u - cu, dv = v - cv;
                if (Math.abs(du) + Math.abs(dv) > 1) continue;
                return shade(dv > 0 || du < 0 ? bright : du == 0 && dv == 0 ? mid : dark, 1);
            }
            return 0;
        });
    }

    static final HatModel[] ORES = {ore(0xB8FFF6, 0x4AE8DC, 0x1FA39C, 1), ore(0x9BFFC0, 0x2FD66A, 0x138A42, 2), ore(0xFFF3A8, 0xFAC83C, 0xC08318, 3),
            ore(0xFF9A8A, 0xE8281C, 0x930E08, 4), ore(0x8FB0FF, 0x3260DA, 0x1B3689, 5), ore(0xFFC29A, 0xE27A44, 0x8F4A28, 6)};

    static HatModel ball(double radius, HatModel.Cell paint) {
        int n = (int) Math.ceil(radius);
        return carve(n, -n, n, n, (x, y, z) -> x * x + y * y + z * z <= radius * radius ? paint.at(x, y, z) : 0);
    }

    /** Smooth noise for continents and clouds. */
    static double field(double x, double y, double z, double f, int seed) {
        return Math.sin(x * f + seed) * Math.cos(y * f * 1.1 + seed * 2) + Math.sin(z * f * .9 - seed) * Math.cos(x * f * .7 + 1) + .5 * Math.sin((y + z) * f * 1.7 + seed);
    }

    // ------------------------------------------------------------------ snow, bubbles

    static HatModel flake(int kind) {
        return carve(7, -7, 7, 0, (x, y, z) -> {
            int a = Math.max(Math.abs(x), Math.abs(y)), b = Math.min(Math.abs(x), Math.abs(y));
            boolean on = b == 0 && a <= 7 || a == b && a <= 5 || switch (kind) {
                case 0 -> b == a - 4 && a >= 5 && a <= 6;
                case 1 -> a == 4 && b <= 2 || a == 6 && b == 1;
                default -> a + b == 5 || a == 7 && b == 1;
            };
            return on ? mix(0xFFFFFF, 0x9CD4F5, (a + b) / 9.0) : 0;
        });
    }

    static final HatModel[] FLAKES = {flake(0), flake(1), flake(2)};

    static final HatModel BUBBLE = carve(7, -7, 7, 0, (x, y, z) -> {
        double r = Math.hypot(x, y), a = Math.atan2(y, x);
        if (r > 5.9 && r < 7.1) return mix(0x5FB4E6, 0xE6FAFF, .5 + (y - x) / 14.0);
        if (r > 3.9 && r < 5.2 && a > 1.75 && a < 2.9) return 0xFFFFFFFF;
        return r > 3.9 && r < 5 && a > -.95 && a < -.6 ? 0xFFD5F3FF : 0;
    });

    // ------------------------------------------------------------------ tools

    static HatModel cube(int half, IntUnaryOperator rgb) {
        return carve(half, -half, half, half, (x, y, z) -> shade(rgb.applyAsInt(y), 1 + grain(x, y, z, 8) * .14f));
    }

    static final HatModel WHITE = new HatModel().box(-.5, -.5, -.5, .5, .5, .5, (s, u, v, w, h) -> accent(s == HatModel.Side.TOP ? 255 : 225));
}
