package pl.krs.visuals.effect;

import pl.krs.visuals.util.ColorUtil;

/**
 * Blocky cape patterns in the spirit of the game, drawn on a coarse grid with their own colours.
 * The vanilla cape is 10 by 16 pixels; scenes use twice that. All pictures are original.
 */
final class PixelCapes {
    private PixelCapes() {}

    /** Pixels per cape unit, or 0 for a pattern that is not blocky. */
    static int detail(String design) {
        return switch (design) {
            case "Creeper", "Portal", "Lava", "Ender", "Diamonds", "Redstone" -> 1;
            case "Landscape", "Underwater" -> 2;
            default -> 0;
        };
    }

    static int color(String design, int x, int y, double t) {
        return switch (design) {
            case "Creeper" -> creeper(x, y, t);
            case "Portal" -> portal(x, y, t);
            case "Lava" -> lava(x, y, t);
            case "Ender" -> ender(x, y, t);
            case "Diamonds" -> diamonds(x, y, t);
            case "Redstone" -> redstone(x, y, t);
            case "Landscape" -> landscape(x, y, t);
            default -> underwater(x, y, t);
        };
    }

    private static final String[] FACE = {"##..##", "##..##", "..##..", ".####.", ".####.", ".#..#."};

    private static int creeper(int x, int y, double t) {
        double h = hash(x, y);
        int c = pick(h, 0xFF4C9A3F, 0xFF5DB04C, 0xFF6FC25C, 0xFF3F8535, 0xFF86D072);
        // leaves of light move over the skin
        c = mix(c, 0xFFA5E88F, 0.25 * step(noise(x * 0.45 + t * 0.5, y * 0.4 - t * 0.3), 0.62));
        int fx = x - 2, fy = y - 4;
        boolean face = fx >= 0 && fx < 6 && fy >= 0 && fy < 6 && FACE[fy].charAt(fx) == '#';
        double hiss = t % 7, flash = hiss < 1.6 ? Math.max(0, Math.sin(hiss * Math.PI / 0.8)) : 0;
        if (face) return mix(0xFF10180E, 0xFF7CFF5E, fy < 2 ? 0.08 + 0.92 * flash : 0.6 * flash);
        return mix(c, 0xFFF4FFF0, Math.floor(flash * 4) / 4 * 0.55);
    }

    private static int portal(int x, int y, double t) {
        if (x == 0 || x == 9 || y == 0 || y == 15) return pick(hash(x, y), 0xFF15101F, 0xFF1E1630, 0xFF0D0A14, 0xFF2A1F42);
        double dx = x - 4.5, dy = (y - 7.5) * 0.8, r = Math.sqrt(dx * dx + dy * dy), a = Math.atan2(dy, dx);
        double v = 0.5 + 0.5 * Math.sin(a * 2 + r * 1.1 - t * 2.2) * 0.8 + (noise(x * 0.6 + t * 0.9, y * 0.6 - t * 1.2) - 0.5) * 0.9;
        return steps(v, 0xFF2E0B5C, 0xFF4A1490, 0xFF6B22C4, 0xFF8E3FE8, 0xFFB673FF, 0xFFE0B8FF);
    }

    private static int lava(int x, int y, double t) {
        double v = noise(x * 0.42 + Math.sin(t * 0.3) * 0.5, y * 0.36 - t * 0.55) * 0.75 + noise(x * 0.9 + 9, y * 0.8 - t * 0.9) * 0.35;
        // stone on top, lava drips out from under it
        double crust = 2.2 + 2.6 * noise(x * 0.8 + 3, 5);
        if (y < crust) {
            int rock = pick(hash(x, y), 0xFF2B2730, 0xFF37313C, 0xFF211E26, 0xFF443C48);
            return y + 1 >= crust ? mix(rock, 0xFFFF6A1A, 0.35 + 0.25 * Math.sin(t * 2 + x)) : rock;
        }
        if (hash(x * 3 + (int) Math.floor(t * 1.4 + hash(x, 3) * 5), y) > 0.975) return 0xFFFFF3B0;
        return steps(v, 0xFF8E1B06, 0xFFC23208, 0xFFE8560E, 0xFFFB8218, 0xFFFFB02E, 0xFFFFDB63);
    }

    /** Pairs of eyes: column, row, width of the gap. */
    private static final int[][] EYES = {{1, 2}, {6, 5}, {2, 8}, {5, 11}, {0, 13}};

    private static int ender(int x, int y, double t) {
        int c = pick(hash(x, y), 0xFF0C0A12, 0xFF120F1B, 0xFF171324, 0xFF0A0810);
        for (int k = 0; k < EYES.length; k++) {
            int ex = x - EYES[k][0], ey = y - EYES[k][1];
            if (ey != 0 || ex < 0 || ex > 3) continue;
            double own = (t * 0.55 + hash(k, 77) * 6) % 5.2;
            double open = own < 0.15 ? own / 0.15 : own < 3.9 ? (Math.abs(own - 2) < 0.07 ? 0 : 1) : Math.max(0, 1 - (own - 3.9) / 0.2);
            boolean bright = Math.sin(t * 0.8 + k) > 0 ? ex == 0 || ex == 2 : ex == 1 || ex == 3;
            return mix(c, bright ? 0xFFF3C6FF : 0xFFC04BF2, open);
        }
        // sparks drift upwards
        int row = (int) Math.floor(y + t * (1.2 + hash(x, 5) * 1.6));
        return hash(x * 7, row) > 0.93 ? mix(c, 0xFF9A3BE0, 0.45 + 0.35 * Math.sin(t * 3 + x)) : c;
    }

    private static final String[] GEMS = {"..........", ".##.......", ".####...#.", "..##...##.", "........##", "..........", "......#...", "...#.###..", "..##..##..", "..###.....",
            "...#......", ".......##.", ".#....###.", "###...##..", ".##.......", ".........."};

    private static int diamonds(int x, int y, double t) {
        int rock = pick(hash(x, y), 0xFF4A4A52, 0xFF56565F, 0xFF3F3F47, 0xFF62626C);
        if (GEMS[y].charAt(x) != '#') return rock;
        int gem = pick(hash(y, x + 40), 0xFF3FD8D0, 0xFF6BEDE4, 0xFF2BB5B8, 0xFF9BF7EE);
        // a glint sweeps over the stone from time to time, single corners sparkle on their own
        double sweep = (t * 5) % 34 - (x + y * 0.8);
        double glint = sweep > 0 && sweep < 2.2 ? 1 : 0;
        double own = Math.max(0, Math.sin(t * 2.3 + hash(x, y + 9) * 40) - 0.82) * 5;
        return mix(gem, 0xFFFFFFFF, Math.min(1, glint * 0.8 + own));
    }

    /** Wires: digits are the distance from the start, modulo 10; L is a lamp, T the torch. */
    private static final String[] WIRES = {"..........", ".L......L.", ".9......9.", ".8.4567.8.", ".7.3..8.7.", ".6.2..9.6.", ".5.1..0.5.", ".4.0..1.4.", ".321T123..", ".4..0...L.",
            ".5..1...0.", ".6..23456L", ".7....8...", ".89...9...", "..0L..L...", ".........."};

    private static int redstone(int x, int y, double t) {
        int base = pick(hash(x, y), 0xFF26262C, 0xFF2D2D34, 0xFF202025, 0xFF34343C);
        char ch = WIRES[y].charAt(x);
        if (ch == '.') return base;
        double beat = (t * 7) % 14;
        if (ch == 'T') return mix(0xFFFF5A3C, 0xFFFFE08A, beat < 2 ? 1 : 0.3);
        if (ch == 'L') {
            double on = beat > 9 ? 1 - (beat - 9) / 5 : 0;
            return mix(0xFF6B3F1E, 0xFFFFD98A, Math.floor(on * 4 + 0.5) / 4);
        }
        double d = beat - (ch - '0'), lit = d > 0 ? Math.max(0, 1 - d / 5) : 0;
        return mix(0xFF5A0C0C, 0xFFFF3B2A, Math.floor(lit * 5) / 5);
    }

    private static int landscape(int x, int y, double t) {
        double day = (t * 0.045) % 1, sun = Math.sin(day * Math.PI * 2); // above the horizon for half of the time
        double light = smooth(-0.25, 0.35, sun), glow = Math.exp(-sun * sun * 9);
        double v = Math.min(1, y / 19.0);
        int c = mix(mix(0xFF070B22, 0xFF1B2450, v), mix(0xFF3F86E0, 0xFFA9D8FF, v), light);
        c = mix(c, mix(0xFFB0446E, 0xFFFFA052, v), glow * (0.25 + 0.65 * v));
        c = mix(c, c, Math.floor(v * 8) / 8);
        if (light < 0.6 && y < 17 && hash(x * 3, y * 5) > 0.95) c = mix(c, 0xFFFFFFFF, (1 - light) * (0.5 + 0.4 * Math.sin(t * 2 + x * 3 + y)));
        for (int k = 0; k < 2; k++) {
            double a = day * Math.PI * 2 + k * Math.PI, bx = 10 - Math.cos(a) * 8.5, by = 18 - Math.sin(a) * 14;
            if (Math.sin(a) > -0.15 && Math.abs(x + 0.5 - bx) < 2 && Math.abs(y + 0.5 - by) < 2)
                c = k == 0 ? Math.abs(x + 0.5 - bx) < 1 && Math.abs(y + 0.5 - by) < 1 ? 0xFFFFFBE0 : 0xFFFFE070 : hash(x - (int) bx, y - (int) by) > 0.6 ? 0xFFB9C2D6 : 0xFFE4EAF5;
        }
        double cx = x + t * 0.7;
        if ((y == 5 || y == 6 || y == 10) && noise(Math.floor(cx) * 0.33 + y / 4 * 7, y / 4 * 3.1) > 0.60) c = mix(c, 0xFFFFFFFF, 0.25 + 0.5 * light);
        double shade = 0.28 + 0.72 * light;
        double far = 15 + 3.2 * Math.sin(x * 0.42 + 1) + 2.2 * Math.sin(x * 0.95), near = 21 + 1.6 * Math.sin(x * 0.33 + 4);
        if (y >= far) c = mul(y < far + 2 ? 0xFFEFF4FA : pick(hash(x, y), 0xFF6F7C92, 0xFF64718A, 0xFF7A889E), shade);
        if (y >= near) c = mul(y < near + 1 ? 0xFF7CC850 : pick(hash(x, y), 0xFF5FA83E, 0xFF549A37, 0xFF6BB548), shade);
        if (y >= 26) c = mul(pick(hash(x, y), 0xFF8A5F3D, 0xFF7B5335, 0xFF966A46), shade);
        for (int tx : new int[]{4, 14}) {
            int ground = tx == 4 ? 23 : 25, up = ground - y, w = up >= 7 ? 0 : up >= 5 ? 1 : 2;
            if (up >= 0 && up < 3 && x == tx) c = mul(0xFF6A4526, shade);
            if (up >= 3 && up < 8 && Math.abs(x - tx) <= w) c = mul(pick(hash(x, y + 3), 0xFF2F7A32, 0xFF38893A, 0xFF276A2B), shade);
        }
        // a window in the hut at night
        if (y >= 21 && y < 25 && x >= 8 && x < 12) c = mul(y == 21 ? 0xFFA34A35 : 0xFFB08A5A, shade);
        if (y == 23 && x == 10) c = mix(0xFFBFE4F5, 0xFFFFD36B, 1 - light);
        return c;
    }

    private static int underwater(int x, int y, double t) {
        double v = y / 31.0;
        int c = mix(0xFF2FA7D8, 0xFF0B2A66, Math.floor(v * 9) / 9);
        // light falling in from above
        double ray = Math.sin((x + y * 0.45) * 0.75 + t * 0.6) + 0.6 * Math.sin((x + y * 0.45) * 0.4 - t * 0.35);
        if (ray > 0.75) c = mix(c, 0xFFBFF3FF, 0.30 * (1 - v));
        int ground = 28 + (hash(x / 3, 2) > 0.5 ? 1 : 0);
        if (y >= ground) return pick(hash(x, y), 0xFFDBCB8E, 0xFFCDBB7C, 0xFFE6D8A2);
        for (int k = 0; k < 4; k++) {
            int px = new int[]{1, 6, 12, 17}[k], tall = new int[]{13, 8, 15, 10}[k], up = ground - 1 - y;
            if (up < 0 || up > tall) continue;
            int sway = (int) Math.round(Math.sin(t * 1.2 + up * 0.45 + k) * up / tall * 1.5);
            if (x == px + sway) return up % 3 == 1 ? 0xFF5FBF4A : 0xFF3C9440;
            if (up % 3 == 1 && x == px + sway + (up % 2 == 0 ? 1 : -1)) return 0xFF4CA944;
        }
        for (int k = 0; k < 4; k++) {
            boolean left = k % 2 == 1;
            double pos = (t * (1.6 + 0.5 * k) + k * 9) % 30 - 5;
            int fx = (int) Math.floor(left ? 19 - pos : pos), fy = 5 + k * 5 + (int) Math.round(Math.sin(t * 1.5 + k * 2)), dx = left ? fx - x : x - fx, dy = y - fy;
            int skin = new int[]{0xFFFF8A2B, 0xFFFFD84A, 0xFFFF5F7A, 0xFFB98CFF}[k];
            if (dy == 0 && dx == 1) return 0xFF16181F;
            if (dy == 0 && dx >= -2 && dx <= 2) return dx == 0 ? 0xFFFFFFFF : skin;
            if (Math.abs(dy) == 1 && (dx >= -1 && dx <= 1 || dx == -3)) return mul(skin, 0.85);
        }
        for (int k = 0; k < 6; k++) {
            int bx = (int) (hash(k, 31) * 20), by = 31 - (int) ((t * (2.5 + hash(k, 12) * 2) + k * 7) % 36);
            if (x == bx && y == by) return 0xFFD8F6FF;
        }
        return c;
    }

    // ---- helpers ----

    private static int pick(double h, int... c) { return c[Math.min(c.length - 1, (int) (h * c.length))]; }

    private static int steps(double v, int... c) { return c[Math.max(0, Math.min(c.length - 1, (int) Math.floor(v * c.length)))]; }

    private static double step(double v, double edge) { return v > edge ? 1 : 0; }

    private static int mix(int a, int b, double k) { return ColorUtil.lerp(a, b, (float) Math.max(0, Math.min(1, k))); }

    private static int mul(int c, double k) { return mix(0xFF000000, c, k); }

    private static double smooth(double lo, double hi, double x) {
        double k = Math.max(0, Math.min(1, (x - lo) / (hi - lo)));
        return k * k * (3 - 2 * k);
    }

    private static double hash(int x, int y) {
        double v = Math.sin(x * 127.1 + y * 311.7 + 7.3) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double noise(double x, double y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }
}
