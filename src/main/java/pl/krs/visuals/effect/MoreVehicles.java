package pl.krs.visuals.effect;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.HatModel.solid;
import static pl.krs.visuals.effect.Vehicles.*;

/**
 * The rest of the vehicles of {@link Ride}: boards, a BMX, an electric wheel, a quad, a drift trike, a light bike, a coupe, a water scooter and two things to fly with.
 * The space is the one of {@link Vehicles}. Own designs without makes or badges.
 */
final class MoreVehicles {
    private static final int BLACK = 0xFF23252B, DARK = 0xFF30333B, STEEL = 0xFF9AA1AD, LIGHT = 0xFFC9CFD9, GOLD = 0xFFD9A441, RED = 0xFFD23A3A;

    private MoreVehicles() {}

    static void draw(int kind) {
        switch (kind) {
            case BOARD -> board(); case BMX -> bmx(); case UNI -> uni(); case HOVER -> hover(); case SNOW -> snow();
            case QUAD -> quad(); case TRIKE -> trike(); case NEON -> neon(); case COUPE -> coupe(); case JET -> jet(); case GLIDER -> glider(); default -> pack();
        }
    }

    /** The space of the handlebars or of the steering wheel. */
    private static Matrix4f bars(int kind, State st) {
        float y = (float) (-st.steer + st.spin);
        return switch (kind) {
            case BMX -> new Matrix4f().translate(0, 0.26f, -0.54f).rotateX(0.28f).rotateY(y).scale(0.02f);
            case QUAD -> new Matrix4f().translate(0, (float) (0.72 - st.squash * 0.2), -0.42f).rotateX(0.45f).rotateY(y).scale(0.03f);
            case TRIKE -> new Matrix4f().translate(0, 0.30f, -1.0f).rotateX(0.52f).rotateY(y).scale(0.025f);
            case NEON -> new Matrix4f().translate(0, 0.62f, -0.52f).rotateX(0.35f).rotateY(y * 0.5f).scale(0.025f);
            case JET -> new Matrix4f().translate(0, 0.66f, -0.34f).rotateX(0.5f).rotateY(y).scale(0.03f);
            case COUPE -> new Matrix4f().translate(0, 0.66f, -0.36f).rotateX(-0.45f).rotateZ((float) (-st.steer * 2.4)).scale(0.042f);
            default -> new Matrix4f();
        };
    }

    private static double pedal(State st) { return st.rear * 0.42; }

    static Vector3f hold(int kind, int which, State st) {
        float side = which % 2 == 0 ? 1 : -1;
        boolean hand = which < 2;
        return switch (kind) {
            case BMX -> hand ? bars(kind, st).transformPosition(new Vector3f(16 * side, 42, 1)) : new Vector3f(0.17f * side, (float) (0.29 - 0.07 * Math.sin(pedal(st)) * side), (float) (0.06 - 0.12 * Math.cos(pedal(st)) * side));
            case UNI -> new Vector3f(0.29f * side, 0.18f, 0);
            case QUAD -> hand ? bars(kind, st).transformPosition(new Vector3f(13 * side, 10, 1)) : new Vector3f(0.36f * side, 0.28f, -0.06f);
            case TRIKE -> hand ? bars(kind, st).transformPosition(new Vector3f(13 * side, 36, 7)) : new Vector3f(0.27f * side, 0.40f, -0.52f);
            case NEON -> hand ? bars(kind, st).transformPosition(new Vector3f(10 * side, 2, 0)) : new Vector3f(0.26f * side, 0.34f, 0.72f);
            case JET -> hand ? bars(kind, st).transformPosition(new Vector3f(12 * side, 8, 1)) : new Vector3f(0.25f * side, 0.16f, -0.10f);
            case COUPE -> hand ? bars(kind, st).transformPosition(new Vector3f(4.5f * side, 1.5f, 0)) : new Vector3f(0.12f * side, 0.24f, -0.85f);
            case GLIDER -> hand ? new Vector3f(0.30f * side, 0.62f, -0.62f) : new Vector3f(0.10f * side, 0.95f, 1.2f);
            case PACK -> hand ? new Vector3f(0.36f * side, 0.80f, -0.38f) : new Vector3f(0.12f * side, 0, 0.12f);
            default -> new Vector3f(0.12f * side, 0, 0); // on boards the feet and the arms are set by the rider's own balance
        };
    }

    static Vector3f[] lamps(int kind, State st) {
        return switch (kind) {
            case UNI -> new Vector3f[]{new Vector3f(0, 0.58f, -0.27f)};
            case QUAD -> new Vector3f[]{new Vector3f(0.19f, 0.74f, -0.83f), new Vector3f(-0.19f, 0.74f, -0.83f)};
            case TRIKE -> new Vector3f[]{bars(kind, st).transformPosition(new Vector3f(0, 27, -4))};
            case NEON -> new Vector3f[]{new Vector3f(0, 0.56f, -1.02f)};
            case COUPE -> new Vector3f[]{new Vector3f(0.52f, 0.56f, -1.93f), new Vector3f(-0.52f, 0.56f, -1.93f)};
            case JET -> new Vector3f[]{new Vector3f(0, 0.44f, -0.98f)};
            default -> new Vector3f[0];
        };
    }

    static Vector3f[] tails(int kind, State st) {
        return switch (kind) {
            case UNI -> new Vector3f[]{new Vector3f(0, 0.52f, 0.30f)};
            case QUAD -> new Vector3f[]{new Vector3f(0.28f, 0.72f, 0.88f), new Vector3f(-0.28f, 0.72f, 0.88f)};
            case TRIKE -> new Vector3f[]{new Vector3f(0, 0.60f, 0.64f)};
            case NEON -> new Vector3f[]{new Vector3f(0, 0.62f, 1.12f)};
            case COUPE -> new Vector3f[]{new Vector3f(0.55f, 0.62f, 1.92f), new Vector3f(-0.55f, 0.62f, 1.92f)};
            default -> new Vector3f[0];
        };
    }

    private static void scale(double k) { ctx.matrices.scale((float) k, (float) k, (float) k); }
    private static HatModel lamp(double x0, double y0, double z0, double x1, double y1, double z1, int c) { return box(x0, y0, z0, x1, y1, z1, c); }

    // ------------------------------------------------------------------ skateboard, 0.02

    private static final class Board {
        static final HatModel.Painted DECK = new HatModel.Painted(7, 0, 8, 22, (x, y, z) -> {
            int side = Math.abs(x), end = Math.abs(z), up = end > 15 ? (int) Math.round((end - 15) * 0.55) : 0, l = y - up;
            double w = 7.3 - (end > 16 ? (end - 16) * (end - 16) * 0.17 : 0);
            if (side > w || l < 0 || l > 2) return 0;
            if (l == 0) return Math.floorMod(z + side, 11) < 2 ? 0xFFF1EBDD : accent(225);
            if (l == 1) return z % 5 == 0 ? 0xFFC99B5E : 0xFFDDB57E;
            boolean bolt = (side == 2) && (Math.abs(end - 12) == 2);
            return bolt ? STEEL : side == 0 && end > 3 && end < 9 ? accent(200) : shade(0xFF202227, 0.8f + 0.45f * noise(x, z, 3));
        });
        static final HatModel TRUCK = box(-5.4, -0.9, -0.9, 5.4, 0.9, 0.9, STEEL).box(-2, 0, -2.6, 2, 2.6, 2.6, (q, u, v, w, h) -> 0xFF5C626E);
        static final HatModel WHEEL = solid(1, -3, 3, 3, (x, y, z) -> { double r = Math.hypot(y, z); return r > 3.3 ? 0 : r < 1.3 ? STEEL : r < 2.2 ? accent(235) : 0xFFF1EBDD; });
    }

    private static void board() {
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(s.deck);
            scale(0.02);
            at(0, 6, 0, () -> put(Board.DECK));
            for (int end = -1; end <= 1; end += 2) at(0, 3.3, end * 12, () -> {
                turnY(-s.steer * 0.5);
                put(Board.TRUCK);
                for (int q = -1; q <= 1; q += 2) at(q * 6.4, 0, 0, () -> { turnX(s.rear * 2.2); put(Board.WHEEL); });
            });
        });
    }

    // ------------------------------------------------------------------ snowboard, 0.02

    private static final class Snow {
        static final HatModel.Painted DECK = new HatModel.Painted(8, 0, 9, 35, (x, y, z) -> {
            int side = Math.abs(x), end = Math.abs(z);
            double rise = end > 25 ? (end - 25) * (end - 25) * 0.075 : 0, w = 6.6 + end * 0.03 - (end > 28 ? (end - 28) * (end - 28) * 0.13 : 0);
            int l = y - (int) Math.round(rise);
            if (side > w || l < 0 || l > 1) return 0;
            if (l == 0) return side > w - 1 ? LIGHT : accent(150);
            int band = Math.floorMod(z + x / 2, 24);
            return side > w - 1 ? 0xFF17181C : band < 3 ? 0xFFF4F6FA : band < 5 ? 0xFF17181C : accent(band < 14 ? 235 : 180);
        });
        static final HatModel BINDING = solid(6, 2, 12, 4, (x, y, z) -> {
            int side = Math.abs(x);
            if (y == 2) return 0xFF2B2E35;
            if (z == 4 && y < 12) return side <= 5 ? 0xFF3A3D45 : 0;
            return side == 6 && y < 8 - (z < 0 ? -z : 0) ? 0xFF3A3D45 : y == 7 && z == -1 ? accent(230) : 0;
        });
    }

    private static void snow() {
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(s.deck);
            scale(0.02);
            at(0, 0.6, 0, () -> put(Snow.DECK));
            for (int end = -1; end <= 1; end += 2) { int e = end; at(0, 0.4, end * 9.5, () -> { turnY(-Math.PI / 2 + e * 0.12); put(Snow.BINDING); }); }
        });
    }

    // ------------------------------------------------------------------ hoverboard, 0.02

    private static final class Hover {
        static final HatModel.Painted DECK = new HatModel.Painted(10, 0, 7, 26, (x, y, z) -> {
            int side = Math.abs(x), end = Math.abs(z);
            double w = 9.4 - (end > 14 ? (end - 14) * (end - 14) * 0.045 : 0) - (y < 2 ? (2 - y) * 1.6 : 0) - (y > 4 ? (y - 4) * 1.5 : 0);
            if (side > w || y > 6 || y == 0 && end > 21) return 0;
            if (y == 6) return Math.floorMod(z, 6) == 0 && side < 5 ? accent(210) : shade(0xFF1C1E23, 0.85f + 0.4f * noise(x, z, 4));
            if (y == 3) return side > w - 1.2 ? 0xFF0F1013 : DARK;
            return y > 3 ? accent(215) : y == 0 ? 0xFF17181C : side > w - 1.5 && Math.floorMod(z, 7) < 2 ? 0xFF4A4F5A : 0xFF2B2E35;
        });
        static final HatModel LINE = solid(10, 3, 3, 26, (x, y, z) -> { int side = Math.abs(x), end = Math.abs(z); double w = 9.4 - (end > 14 ? (end - 14) * (end - 14) * 0.045 : 0); return side > w || side < w - 1 ? 0 : accent(255); });
        static final HatModel RING = solid(7, 0, 1, 7, (x, y, z) -> { double r = Math.hypot(x, z); return r > 6.6 || r < 3.4 ? 0 : y == 1 ? 0xFF3A3D45 : 0xFF17181C; });
        static final HatModel LIGHT_RING = solid(6, 0, 0, 6, (x, y, z) -> { double r = Math.hypot(x, z); return r > 5.6 || r < 4.2 ? r < 1.6 ? 0xFFFFFFFF : 0 : accent(255); });
        static final HatModel FIN = solid(0, 0, 6, 4, (x, y, z) -> z < y * 0.7 - 3 ? 0 : z > 3 ? 0xFF17181C : accent(200));
    }

    private static void hover() {
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(s.deck);
            scale(0.02);
            at(0, 13, 0, () -> {
                put(Hover.DECK);
                ctx.matrices.push(); ctx.matrices.scale(1.03f, 1, 1.01f); shine(Hover.LINE, s.accent); ctx.matrices.pop();
                for (int end = -1; end <= 1; end += 2) at(0, -1.4, end * 13, () -> { turnY(s.time * 3); put(Hover.RING); at(0, -0.5, 0, () -> shine(Hover.LIGHT_RING, s.accent)); });
                for (int q = -1; q <= 1; q += 2) at(q * 5, 5.4, 21, () -> put(Hover.FIN));
            });
        });
    }

    // ------------------------------------------------------------------ electric wheel, 0.02

    private static final class Uni {
        static final HatModel WHEEL = wheel(14, 3, 3.6, 6, 0.08, accent(235), STEEL, 7, true);
        static final HatModel.Painted SHELL = new HatModel.Painted(8, 4, 40, 18, (x, y, z) -> {
            int side = Math.abs(x);
            double r = Math.hypot(y - 14, z);
            // the sides
            if (side >= 5 && side <= 7 && r < 13.6 - (side - 5) * 1.3 && y > 7) return side == 7 && r < 9 && r > 7 ? 0xFF0F1013 : side == 7 && r <= 7 ? r < 3 ? 0xFF4A4F5A : 0xFF2B2E35 : accent(side == 7 ? 225 : 190);
            // the hood over the tyre, with the battery above it
            if (side <= 5 && r >= 15.2 && r < 18 && y > 16 - Math.abs(z) * 0.2) return side == 5 ? 0xFF3A3D45 : BLACK;
            if (side <= 5 && y >= 30 && y <= 34 && Math.abs(z) <= 9 - (y - 30)) return y == 34 ? 0xFF17181C : side == 5 && y == 32 ? accent(230) : accent(200);
            // the handle
            if (side <= 1 && y >= 34 && y <= 39 && Math.abs(z) <= 6) return y >= 38 || Math.abs(z) >= 5 ? 0xFF4A4F5A : 0;
            // knee pads
            return side == 8 && y >= 19 && y <= 29 && Math.abs(z) <= 5 - Math.abs(y - 24) * 0.3 ? 0xFF17181C : side == 7 && y >= 14 && y <= 28 && Math.abs(z) <= 4 ? 0xFF2B2E35 : 0;
        });
        static final HatModel PEDAL = solid(7, 0, 1, 9, (x, y, z) -> Math.abs(x) > 6 - (Math.abs(z) > 7 ? Math.abs(z) - 7 : 0) ? 0 : y == 1 ? (x + z & 1) == 0 ? 0xFF2B2E35 : 0xFF17181C : 0xFF6A707C);
        static final HatModel LED = solid(0, -9, 9, 9, (x, y, z) -> { double r = Math.hypot(y, z); return r > 9 || r < 7.6 ? 0 : accent(255); });
        static final HatModel FRONT = lamp(-3, 0, -0.6, 3, 2.4, 0.4, 0xFFFFF6DC), BACK = lamp(-3, 0, -0.4, 3, 1.6, 0.6, 0xFFFF3B30);
    }

    private static void uni() {
        put0(() -> {
            scale(0.02);
            at(0, 14 - s.squash * 8, 0, () -> { turnX(s.front); roll(Uni.WHEEL); });
            at(0, -s.squash * 14, 0, () -> {
                put(Uni.SHELL);
                for (int q = -1; q <= 1; q += 2) { at(q * 7.7, 14, 0, () -> { turnX(s.time * 1.5); shine(Uni.LED, s.accent); }); at(q * 14, 7, 0, () -> put(Uni.PEDAL)); }
                at(0, 27, -13.6, () -> { turnX(0.7); shine(Uni.FRONT, 0); });
                at(0, 25, 14.6, () -> { turnX(-0.7); if (s.brake > 0.1) shine(Uni.BACK, 0); else put(Uni.BACK); });
            });
        });
    }

    // ------------------------------------------------------------------ BMX, 0.02

    private static final class Bmx {
        static final HatModel WHEEL = wheel(13, 1, 2.2, 14, 0.12, accent(240), LIGHT, 2.2, false);
        static final HatModel FRAME = tubes(5, 10, 36, 28, new double[][]{{0, 34, -21, 0, 27, -19, 2.3}, {0, 31, -20, 0, 26, 10, 1.7}, {0, 28, -19, 0, 14, 3, 1.9}, {0, 31, 12, 0, 14, 3, 1.6},
                {2.6, 14, 3, 3, 13, 25, 1.1}, {1.5, 25, 10, 3, 13, 25, 1.1}}, 0xFF17181C, accent(225), accent(225), accent(205), accent(190), accent(190));
        static final HatModel SEAT = solid(3, 0, 3, 8, (x, y, z) -> { double w = z < 0 ? 1.4 : 3.2; int up = z > 5 ? 1 : 0; return Math.abs(x) > w || y < up || y > up + 1 ? 0 : z % 4 == 0 && y > up ? accent(200) : 0xFF1D1E22; });
        static final HatModel CHAIN = solid(0, -6, 6, 6, (x, y, z) -> { double r = Math.hypot(y, z); return r > 6.3 || r < 3.4 && r > 1.6 && Math.abs(y) > 1 ? 0 : r > 5 ? GOLD : 0xFF5C626E; });
        static final HatModel LINK = box(-0.4, 5.0, 0, 0.4, 5.8, 22, 0xFF6A5A34).box(-0.4, -5.4, 0, 0.4, -4.6, 22, (q, u, v, w, h) -> 0xFF6A5A34);
        static final HatModel CRANK = box(-0.8, -0.8, -8, 0.8, 0.8, 0.8, STEEL), PEDAL = box(-3, -0.7, -2.4, 3, 0.7, 2.4, accent(210)), PEG = tube(3, 1.7, 0xFF8A919D);
        static final HatModel FORK = tubes(4, -2, 26, 3, new double[][]{{3, 0, 0, 3, 17, 0, 1.2}, {0, 17, 0, 3, 17, 0, 1.6}, {0, 17, 0, 0, 26, 0, 1.5}}, 0xFF24262C, 0xFF24262C, STEEL);
        static final HatModel BAR = tubes(20, 24, 44, 4, new double[][]{{0, 26, -2, 4, 27, -2, 2.0}, {3, 27, -1, 9, 41, 0, 1.2}, {6, 35, 0, 0, 35, 0, 0.9}, {9, 41, 0, 13, 42, 0, 1.2}, {13, 42, 0, 20, 42, 2, 1.7}}, 0xFF5C626E, LIGHT, LIGHT, LIGHT, accent(200));
        static final HatModel PLATE = solid(6, 30, 40, 0, (x, y, z) -> Math.abs(x) > 6 - Math.max(0, 33 - y) ? 0 : Math.abs(x) >= 5 - Math.max(0, 33 - y) || y == 40 ? 0xFF17181C : 0xFFF1F3F7);
    }

    private static void bmx() {
        put0(() -> {
            scale(0.02);
            put(Bmx.FRAME);
            at(0, 31.5, 13, () -> put(Bmx.SEAT));
            at(0, 13, 25, () -> { turnX(s.rear); roll(Bmx.WHEEL); at(5, 0, 0, () -> put(Bmx.PEG)); at(-5, 0, 0, () -> put(Bmx.PEG)); });
            at(3.4, 13.5, 3, () -> { put(Bmx.LINK); turnX(pedal(s)); put(Bmx.CHAIN); });
            for (int q = -1; q <= 1; q += 2) { int e = q; at(q * 4.6, 14, 3, () -> { turnX(pedal(s) + (e > 0 ? 0 : Math.PI)); put(Bmx.CRANK); at(e * 3.6, 0, -7, () -> { turnX(-pedal(s) - (e > 0 ? 0 : Math.PI)); put(Bmx.PEDAL); }); }); }
        });
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(bars(BMX, s));
            put(Bmx.FORK); put(Bmx.BAR);
            at(0, 0, -3.4, () -> put(Bmx.PLATE));
            turnX(-0.28 + s.front);
            roll(Bmx.WHEEL);
            at(5, 0, 0, () -> put(Bmx.PEG)); at(-5, 0, 0, () -> put(Bmx.PEG));
        });
    }

    // ------------------------------------------------------------------ quad, 0.03

    private static int quadBody(int x, int y, int z) {
        int side = Math.abs(x);
        // fenders, wide arcs over the tyres
        for (int e = 0; e < 2; e++) {
            double za = e == 0 ? -20 : 19, r = Math.hypot(y - 10, z - za), from = e == 0 ? z - za : za - z;
            if (side >= 5 && side <= 19 && r >= 12.4 && r < 14.3 && y > 13 + (from > 0 ? from * 0.35 : 0) && y < 25) return side == 19 || r < 13 ? 0xFF17181C : Math.floorMod(side, 6) == 0 ? accent(170) : accent(225);
        }
        // the nose
        if (z >= -30 && z <= -8) {
            double top = 25 + (z + 30) * 0.28, low = 17 + Math.max(0, -22 - z) * 0.5, w = 4.6 + (z + 30) * 0.22 + (y < 22 ? -1 : 0);
            if (y <= top && y >= low && side <= w) {
                if (z < -27 && y < 23 && side < 4) return (x + y & 1) == 0 ? 0xFF111215 : 0xFF2E3138;
                if (y > top - 1 && side == 2) return 0xFF17181C;
                return y > 27 && side < 3 ? 0xFF2B2E35 : accent(200 + (int) Math.max(0, y - 20) * 3);
            }
        }
        // the tank and the long seat
        double tank = 31 - Math.max(0, z + 6) * 0.55;
        if (z > -9 && z <= 5 && y >= 19 && y <= tank && side <= 6.4 - Math.max(0, y - 27) * 0.7) return y > 29 && side < 2 ? STEEL : side >= 6 && Math.abs(y - 23) < 1 ? 0xFFF1F3F7 : accent(230);
        double seat = 27 + Math.max(0, z - 14) * 0.30;
        if (z >= 2 && z <= 26 && y <= seat && y > seat - 4.2 && side <= 5.4) return y > seat - 1.2 ? side == 5 || z % 7 == 0 ? 0xFF33363E : 0xFF1D1E22 : 0xFF17181C;
        if (z >= 0 && z <= 25 && y >= 17 && y <= 23 && side <= 5) return side == 5 ? accent(190) : DARK;
        // engine, gearbox and a floor under everything
        if (z >= -9 && z <= 9 && y >= 7 && y <= 18 && side <= 5) return y > 13 ? y % 2 == 0 ? side == 5 ? 0xFF8A919D : DARK : side <= 4 ? 0xFF2A2D34 : 0 : side == 5 && Math.hypot(y - 10, z - 1) < 3 ? GOLD : 0xFF4A4F5A;
        if (z >= -18 && z <= 20 && y >= 5 && y <= 7 && side <= 4) return 0xFF17181C;
        // footrests
        if (side >= 5 && side <= 16 && z >= -7 && z <= 6 && (y == 7 || y == 8)) return y == 8 && z % 3 == 0 ? 0 : 0xFF3A3D45;
        return 0;
    }

    private static final class Quad {
        static final HatModel.Painted BODY = new HatModel.Painted(20, 5, 33, 34, MoreVehicles::quadBody);
        static final HatModel WHEEL = solid(5, -11, 11, 11, (x, y, z) -> {
            double r = Math.hypot(y, z), a = angle(y, z);
            int side = Math.abs(x);
            if (r > 11.2) return 0;
            if (r > 6.4) {
                boolean knob = ((int) (a * 18 + (side > 2 ? 0.5 : 0)) & 1) == 0;
                if (r > 9.8 && (!knob || side == 1)) return 0;
                return side == 5 && r > 9 ? 0 : r > 9.8 ? 0xFF24262B : r < 7.6 && side == 5 ? 0xFF33363E : RUBBER;
            }
            if (r > 5.2) return side >= 5 ? 0 : side == 4 ? accent(240) : 0xFF2B2E35;
            if (side >= 4) return 0;
            return r < 1.8 ? LIGHT : side < 3 ? 0xFF33363E : Math.abs(a * 6 - Math.rint(a * 6)) < 0.2 ? 0xFF8A919D : 0;
        });
        static final HatModel AXLE = tube(14, 1.7, 0xFF5C626E), SHOCK = shock(12, GOLD);
        static final HatModel RACKS = tubes(16, 8, 34, 36, new double[][]{{0, 28, -31, 9, 28, -31, 1}, {9, 28, -31, 10, 28, -16, 1}, {4, 28, -31, 4, 27, -18, 0.9}, {0, 28, -24, 9, 28, -24, 0.9},
                {0, 29.5, 33, 12, 29.5, 33, 1}, {12, 29.5, 33, 12, 27, 16, 1}, {4, 29.5, 33, 4, 29, 20, 0.9}, {8, 29.5, 33, 8, 28, 18, 0.9}, {0, 29.5, 27, 12, 29.5, 27, 0.9},
                {0, 12, -35, 7, 12, -35, 1.4}, {7, 12, -35, 5, 24, -31, 1.4}, {5, 24, -31, 0, 24, -32, 1.4}, {3, 12, -35, 3, 7, -20, 1.4}}, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, 0xFF17181C, STEEL);
        static final HatModel PIPE = solid(3, -3, 3, 9, (x, y, z) -> { double r = Math.hypot(x, y); return r > 3.1 || z > 7 && r < 1.8 ? 0 : z == -5 || z == 6 ? LIGHT : z > 6 ? 0xFF17181C : 0xFF565B66; });
        static final HatModel EYES = lamp(4, 0, -1, 9, 2.6, 0.6, 0xFFFDFBF0).box(-9, 0, -1, -4, 2.6, 0.6, (q, u, v, w, h) -> 0xFFFDFBF0), TAIL = lamp(7, 0, 0, 12, 1.6, 0.8, 0xFFFF2E2E).box(-12, 0, 0, -7, 1.6, 0.8, (q, u, v, w, h) -> 0xFFFF2E2E);
        static final HatModel BAR = tubes(17, -3, 13, 3, new double[][]{{0, -3, 0, 0, 6, 0, 1.8}, {0, 6, 0, 5, 9, 0, 1.2}, {5, 9, 0, 11, 10, 1, 1.2}, {11, 10, 1, 17, 10, 2, 1.7}, {0, 9, 0, 5, 9, 0, 0.9}}, 0xFF5C626E, LIGHT, LIGHT, 0xFF17181C, accent(220));
        static final HatModel DASH = box(-3, 8, -2.4, 3, 12, 0, 0xFF17181C), DIAL = box(-2.4, 8.6, 0, 2.4, 11.4, 0.2, 0xFF39D0FF);
    }

    private static void quad() {
        put0(() -> {
            scale(0.03);
            at(0, -s.squash * 7, 0, () -> {
                put(Quad.BODY); put(Quad.RACKS);
                at(0, 21, -30.4, () -> { turnX(-0.25); shine(Quad.EYES, 0); });
                at(0, 23, 29, () -> { if (s.brake > 0.1 || s.lights) shine(Quad.TAIL, 0); else put(Quad.TAIL); });
                at(8, 19, 26, () -> { turnX(0.15); put(Quad.PIPE); });
                for (int q = -1; q <= 1; q += 2) { int e = q; at(q * 7, 10, -20, () -> { turnZ(0.5 * e); put(Quad.SHOCK); }); at(q * 7, 10, 19, () -> { turnZ(0.5 * e); put(Quad.SHOCK); }); }
            });
            for (int end = 0; end < 2; end++) {
                int e = end;
                at(0, 10, end == 0 ? -20 : 19, () -> {
                    put(Quad.AXLE);
                    for (int q = -1; q <= 1; q += 2) at(q * 15, 0, 0, () -> { if (e == 0) turnY(-s.steer); scale(0.9); turnX(e == 0 ? s.front : s.rear); roll(Quad.WHEEL); });
                });
            }
        });
        put0(() -> { ctx.matrices.multiplyPositionMatrix(bars(QUAD, s)); put(Quad.BAR); put(Quad.DASH); shine(Quad.DIAL, 0); });
    }

    // ------------------------------------------------------------------ drift trike, 0.025

    private static final class Trike {
        static final HatModel FRONT = wheel(12, 1, 2.4, 10, 0.1, accent(240), LIGHT, 2.6, false);
        static final HatModel REAR = solid(5, -8, 8, 8, (x, y, z) -> {
            double r = Math.hypot(y, z), a = angle(y, z);
            int side = Math.abs(x);
            if (r > 8.3 || side == 5 && r > 7.4) return 0;
            if (r > 5) return side == 5 ? 0xFF2A2C32 : x % 3 == 0 && r > 7.2 ? 0xFF101114 : RUBBER;
            if (r > 4) return side == 5 ? 0 : accent(235);
            return side >= 4 ? 0 : r < 1.6 ? LIGHT : Math.abs(a * 5 - Math.rint(a * 5)) < 0.2 ? 0xFF8A919D : side < 3 ? 0xFF24262C : 0;
        });
        static final HatModel FRAME = tubes(17, 4, 34, 32, new double[][]{{0, 32, -28, 0, 25, -25, 2.8}, {0, 28, -26, 0, 11, -8, 2.2}, {0, 22, -23, 0, 9, -8, 1.6}, {0, 11, -8, 7, 9, 6, 1.9}, {7, 9, 6, 7, 9, 26, 1.9}, {0, 8, 24, 13, 8, 24, 1.8},
                {0, 13, -14, 11, 15, -20, 1.5}, {7, 9, 26, 6, 24, 22, 1.4}, {0, 24, 22, 6, 24, 22, 1.4}, {3, 11, -8, 3, 10, 24, 1.3}}, 0xFF24262C, accent(230), accent(200), accent(220), accent(220), 0xFF6A707C, LIGHT, 0xFF24262C, 0xFF24262C, accent(180));
        static final HatModel SEAT = solid(8, 0, 22, 10, (x, y, z) -> {
            int side = Math.abs(x);
            double back = 6 + y * 0.14;
            if (y <= 2 && z >= -8 && z < back + 1) return side > 7 ? 0 : side > 5 || y < 2 ? side == 7 ? accent(200) : 0xFF26282E : side == 2 ? accent(210) : 0xFF1D1E22;
            if (y > 2 && side == 7 && z > -4 && z < back && y < 6 + z * 0.4) return accent(200);
            return y > 2 && z >= back && z < back + 2 && side <= 7 - Math.max(0, y - 14) * 0.5 ? side == 2 ? accent(210) : side > 5 - Math.max(0, y - 14) * 0.5 ? 0xFF3A3D45 : 0xFF1D1E22 : 0;
        });
        static final HatModel ENGINE = solid(4, 0, 12, 5, (x, y, z) -> y < 5 ? Math.abs(z) > 4 ? 0 : 0xFF4A4F5A : y < 10 ? y % 2 == 0 ? 0xFF8A919D : Math.abs(x) < 4 && Math.abs(z) < 4 ? DARK : 0 : Math.abs(x) < 3 && Math.abs(z) < 3 ? RED : 0);
        static final HatModel PIPE = tube(5, 1.9, 0xFF9A7A4A), LAMP = solid(3, -3, 3, 2, (x, y, z) -> Math.hypot(x, y) > 3.2 ? 0 : z == -2 ? 0 : DARK), GLASS = solid(2, -2, 2, 0, (x, y, z) -> Math.hypot(x, y) > 2.5 ? 0 : 0xFFFFF6DC), TAIL = lamp(-4, 0, 0, 4, 1.4, 0.8, 0xFFFF2E2E);
        static final HatModel FORK = tubes(5, -2, 32, 3, new double[][]{{3.4, 0, 0, 3.4, 16, 0, 1.4}, {0, 16, 0, 3.4, 16, 0, 1.9}, {0, 16, 0, 0, 32, 0, 1.8}}, STEEL, 0xFF24262C, 0xFF24262C);
        static final HatModel BAR = tubes(17, 28, 40, 12, new double[][]{{0, 31, -1, 5, 32, 0, 1.7}, {5, 32, 0, 9, 36, 3, 1.3}, {9, 36, 3, 11, 36, 6, 1.3}, {11, 36, 6, 17, 36, 9, 1.8}}, 0xFF5C626E, LIGHT, LIGHT, accent(200));
    }

    private static void trike() {
        put0(() -> {
            scale(0.025);
            at(0, -s.squash * 3, 0, () -> {
                put(Trike.FRAME);
                at(0, 10, 12, () -> put(Trike.SEAT));
                at(12, 9, 13, () -> { put(Trike.ENGINE); at(3, 3, 8, () -> { turnY(1.2); put(Trike.PIPE); }); });
                at(0, 23, 25, () -> { if (s.brake > 0.1 || s.lights) shine(Trike.TAIL, 0); else put(Trike.TAIL); });
            });
            for (int q = -1; q <= 1; q += 2) at(q * 17, 8, 24, () -> { turnX(s.rear); roll(Trike.REAR); });
        });
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(bars(TRIKE, s));
            put(Trike.FORK); put(Trike.BAR);
            at(0, 27, -3, () -> { put(Trike.LAMP); at(0, 0, -1.3, () -> shine(Trike.GLASS, 0)); });
            turnX(-0.52 + s.front);
            roll(Trike.FRONT);
        });
    }

    // ------------------------------------------------------------------ light bike, 0.025

    private static double neonWide(int y, int z) {
        double t = (z + 34) / 72.0;
        return t < 0 || t > 1 ? -1 : 7.2 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.75)), 0.6) - Math.abs(y - 20) * 0.22;
    }
    private static double neonTop(int z) { double t = Fx.clamp((z + 34) / 72.0); return 15 + 15 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.62)), 0.8) - (z > -8 && z < 18 ? 3.5 * Math.sin(Math.PI * (z + 8) / 26.0) : 0); }

    private static final class Neon {
        static final HatModel.Painted BODY = new HatModel.Painted(8, 6, 32, 38, (x, y, z) -> {
            int side = Math.abs(x);
            double front = Math.hypot(y - 15, z + 29), rear = Math.hypot(y - 15, z - 29), top = neonTop(z), low = 9 + Math.abs(z) * 0.12;
            if (y > top || y < low || side > neonWide(y, z)) {
                // covers over the wheels
                return side <= 5 && (front > 16.4 && front < 18.3 && y > 19 - (z + 29) * 0.4 || rear > 16.4 && rear < 18.3 && y > 19 + (z - 29) * 0.4) ? side == 5 ? 0xFF3A3D45 : 0xFF17181C : 0;
            }
            if (front < 16.2 || rear < 16.2) return 0;
            if (y > top - 1.4 && z > -8 && z < 20) return 0xFF1D1E22;
            if (y > top - 1.4 && z < -10 && z > -20 && side < 5) return 0xFF2B3A48;
            return side > neonWide(y, z) - 1.2 && y > 17 && y < 25 && Math.abs(z) < 22 && Math.floorMod(z - y, 12) < 7 ? accent(150) : y < 13 ? 0xFF111216 : 0xFF1B1D23;
        });
        static final HatModel LINES = solid(9, 6, 32, 38, (x, y, z) -> {
            int side = Math.abs(x);
            double w = neonWide(y, z), line = 16 + 5 * Math.sin((z + 34) / 72.0 * Math.PI);
            if (Math.hypot(y - 15, z + 29) < 16.4 || Math.hypot(y - 15, z - 29) < 16.4) return 0;
            boolean rim = side == Math.max(1, (int) Math.floor(w) + 1) && w > 0 && y == (int) Math.round(line);
            return rim || side == 1 && z > 20 && y == (int) Math.round(neonTop(z)) + 1 ? accent(255) : 0;
        });
        static final HatModel WHEEL = solid(3, -15, 15, 15, (x, y, z) -> { double r = Math.hypot(y, z); int side = Math.abs(x); return r > 15.3 || r < 9.6 || side == 3 && r > 14.4 ? 0 : side == 3 && r > 10.4 && r < 12.2 ? 0xFF0F1013 : ((int) (angle(y, z) * 40) & 1) == 0 && r > 14 ? 0xFF101114 : r < 10.8 ? 0xFF4A4F5A : RUBBER; });
        static final HatModel RING = solid(4, -12, 12, 12, (x, y, z) -> { double r = Math.hypot(y, z); return Math.abs(x) != 4 || r > 12.1 || r < 10.5 ? 0 : accent(255); }), SPIN = solid(4, -9, 9, 9, (x, y, z) -> { double r = Math.hypot(y, z), a = angle(y, z) * 3; return Math.abs(x) > 1 || r > 9.6 || r < 7.6 || a - Math.floor(a) > 0.45 ? 0 : accent(230); });
        static final HatModel BAR = tubes(12, -2, 4, 3, new double[][]{{0, 1, 0, 6, 1, 0, 1.2}, {6, 1, 0, 12, 2, 1, 1.7}}, 0xFF4A4F5A, 0xFF17181C);
        static final HatModel EYE = lamp(-5, 0, 0, 5, 1, 1, 0xFFF4FBFF), TAIL = lamp(-3, 0, 0, 3, 1.2, 1, 0xFFFF2E2E);
    }

    private static void neon() {
        put0(() -> {
            scale(0.025);
            at(0, -s.squash * 4, 0, () -> {
                put(Neon.BODY); shine(Neon.LINES, s.accent);
                at(0, 22, -40.5, () -> shine(Neon.EYE, 0));
                at(0, 24, 45, () -> shine(Neon.TAIL, 0));
            });
            for (int end = 0; end < 2; end++) { int e = end; at(0, 15, end == 0 ? -29 : 29, () -> { if (e == 0) turnY(-s.steer * 0.6); shine(Neon.RING, s.accent); turnX(e == 0 ? s.front : s.rear); roll(Neon.WHEEL); shine(Neon.SPIN, s.accent); }); }
        });
        put0(() -> { ctx.matrices.multiplyPositionMatrix(bars(NEON, s)); put(Neon.BAR); });
    }

    // ------------------------------------------------------------------ drift coupe, 0.05

    private static final double AHEAD = -24, BEHIND = 22;

    private static double belt(int z) { return z < -11 ? 13.2 + (z + 38) * 0.075 : z > 20 ? 16.4 : 15.4; }

    /** Half the width of the cabin at a height; it leans inwards. */
    private static double cabin(double y) { return 14 - (y - 15) * 0.24; }
    private static double glassFront(double y) { return -12 + (y - 15) * 0.80; }
    private static double glassBack(double y) { return 22 - (y - 15) * 0.72; }

    private static int coupeBody(int x, int y, int z) {
        int side = Math.abs(x);
        double top = belt(z);
        if (y > top) {
            // the cabin: roof, pillars and frames of the windows
            double w = cabin(y), a = glassFront(y), b = glassBack(y);
            if (y > 28 || side > w + 0.5 || z < a - 0.5 || z > b + 0.5) return 0;
            boolean roof = y >= 27, edge = side > w - 0.9, pillar = z < a + 1.6 || z > b - 2.4 || Math.abs(z - 9) < 1.3;
            if (roof) return y == 28 && side < 6 && z > -1 && z < 7 ? 0xFF1B1D23 : accent(y == 28 ? 240 : 205);
            if (!edge && !(z < a + 0.8 && side > w - 2) && !(z > b - 0.8 && side > w - 2)) return 0;
            return edge && pillar ? z > b - 2.4 ? accent(215) : 0xFF17181C : edge && y == (int) top + 1 ? 0xFF17181C : 0;
        }
        if (y < 3) return 0;
        // boxy sides with wide arches
        double w = 15.2 - (y > 12 ? (y - 12) * 0.32 : 0) - (y < 6 ? (6 - y) * 0.5 : 0) - (z < -33 ? (-33 - z) * 0.55 : 0) - (z > 34 ? (z - 34) * 0.4 : 0);
        double front = Math.hypot(z - AHEAD, y - 7), rear = Math.hypot(z - BEHIND, y - 7);
        if (front < 11.6 || rear < 11.6) w += 1.7;
        if (side > w) return 0;
        if (side > 9 && (front < 8.7 || rear < 8.7)) return 0;
        if (side == 9 && (front < 8.7 || rear < 8.7)) return 0xFF131417;
        if (side > w - 1.2 && (front < 9.7 || rear < 9.7) && y > 7) return 0xFF17181C;
        // the room inside
        if (z >= -10 && z <= 18 && side <= 12 && y > 4 || z < -10 && z > -22 && side <= 8 && y > 4 && y < 11) return 0;
        if (z >= -11 && z <= 19 && side <= 13 && y > 3 && y < top - 1) return y > 13 ? 0xFF2E3037 : 0xFF1B1C20;
        if (y <= 4) return z < -34 || z > 33 ? carbon(x, y, z) : side > w - 2 ? carbon(x, y, z) : 0xFF17181C;
        if (z <= -36) {
            // two upright openings in the middle, round lamps beside them, a wide mouth below
            if (y >= 10 && y <= 13 && side >= 1 && side <= 4) return side == 1 || side == 4 || y == 10 || y == 13 ? LIGHT : x % 2 == 0 ? 0xFF0F1013 : 0xFF33363E;
            if (y >= 10 && y <= 13 && side >= 5 && side <= 13) return 0xFF131417;
            if (y >= 5 && y <= 8 && side <= 9) return (x + y & 1) == 0 ? 0xFF0F1013 : 0xFF2A2D34;
            if (y >= 5 && y <= 8 && side >= 11) return 0xFF0F1013;
        }
        if (z >= 36) {
            if (y >= 11 && y <= 14 && side >= 7) return 0xFF33141A;
            if (y >= 9 && y <= 14 && side <= 5) return y >= 10 && y <= 13 && side <= 4 ? 0xFFE9ECF2 : 0xFF17181C;
            if (y < 8 && side < 10) return side % 3 == 0 ? 0xFF3A3D45 : 0xFF131417;
        }
        boolean skin = side > w - 1.1;
        if (skin && (z == -10 || z == 11) && y > 5) return accent(105);
        if (skin && y == 14 && z >= 6 && z <= 9) return 0xFF17181C;
        if (skin && y == 8 && front > 11 && rear > 11) return 0xFF24262C;
        if (skin && y == 12) return accent(255);
        if (y > top - 1) {
            if (z == -12 && side < 13 || z == 22 && side < 13) return accent(110);
            if (z < -13 && z > -35 && (side == 5 || side == 6) && z % 9 != 0) return accent(150);
            if (z > -27 && z < -19 && side < 4 && z % 2 == 0) return 0xFF131417;
        }
        return accent((int) Math.min(250, 170 + 4.6 * y));
    }

    /** The part of the side that opens; the pillars stay. */
    private static boolean door(int side, int y, int z) { return z > -10 && z < 8 && (y > 4 && y <= 15 && side >= 13 || y == 16 && side >= 12 && z > glassFront(y) + 1.6); }

    private static final class Coupe {
        static final HatModel.Painted BODY = new HatModel.Painted(17, 3, 28, 38, MoreVehicles::coupeBody);
        /** With a hole on the right or on the left, and what fits into it. */
        static final HatModel.Painted[] HOLE = new HatModel.Painted[2], DOOR = new HatModel.Painted[2];
        static final HatModel[] PANES = new HatModel[2], PANE = new HatModel[2];
        static {
            for (int i = 0; i < 2; i++) {
                int q = i == 0 ? 1 : -1;
                HOLE[i] = new HatModel.Painted(17, 3, 28, 38, (x, y, z) -> x * q > 0 && door(x * q, y, z) ? 0 : coupeBody(x, y, z));
                DOOR[i] = new HatModel.Painted(17, 3, 28, 38, (x, y, z) -> x * q > 0 && door(x * q, y, z) ? coupeBody(x, y, z) : 0);
                PANES[i] = solid(15, 15, 27, 24, (x, y, z) -> x * q > cabin(y) - 1 && z < 8 && z > glassFront(y) + 1 ? 0 : window(x, y, z));
                PANE[i] = solid(15, 15, 27, 24, (x, y, z) -> x * q > cabin(y) - 1 && z < 8 && z > glassFront(y) + 1 ? window(x, y, z) : 0);
            }
        }
        private static int window(int x, int y, int z) {
            int side = Math.abs(x);
            if (y <= belt(z) || y > 26) return 0;
            double w = cabin(y), a = glassFront(y), b = glassBack(y);
            if (side > w || z < a || z > b) return 0;
            return side > w - 1 || z < a + 1 || z > b - 1 ? 0xFF9CC4DC : 0;
        }
        static final HatModel WHEEL = wheel(13, 4, 2.6, 5, 0, accent(235), 0xFFB4BBC7, 2.6, false), REAR = wheel(13, 5, 2.6, 5, 0, accent(235), 0xFFB4BBC7, 2.6, false), DISC = disc(9, 3.4), CALIPER = box(-1, 3, -6, 1, 8, -1, RED);
        static final HatModel GLASS = solid(15, 15, 27, 24, Coupe::window);
        static final HatModel RINGS = rings(), TAILS = lamp(7, 0, 0, 15, 1.2, 0.7, 0xFFFF2B2B).box(-15, 0, 0, -7, 1.2, 0.7, (q, u, v, w, h) -> 0xFFFF2B2B).box(13.6, -2, 0, 15, 0, 0.7, (q, u, v, w, h) -> 0xFFFF2B2B).box(-15, -2, 0, -13.6, 0, 0.7, (q, u, v, w, h) -> 0xFFFF2B2B);
        static final HatModel PIPES = solid(9, 4, 8, 2, (x, y, z) -> { double r = Math.min(Math.hypot(Math.abs(x) - 7, y - 6), Math.hypot(Math.abs(x) - 3, y - 6)); return r > 1.9 || r < 1 && z > -1 ? 0 : z == 2 ? LIGHT : 0xFF5C626E; });
        static final HatModel WING = solid(17, 0, 8, 4, (x, y, z) -> {
            int side = Math.abs(x);
            if (side == 17) return z > -4 && y >= 4 ? accent(220) : 0;
            if (side == 8) return z > -1 && z < 3 && y < 7 ? 0xFF3A3D45 : 0;
            double deck = 6 + z * 0.3;
            return y >= deck - 0.5 && y < deck + 0.9 && z > -4 ? carbon(x, y, z) : 0;
        });
        static final HatModel LIP = solid(16, 0, 1, 4, (x, y, z) -> z < -4 + Math.max(0, Math.abs(x) - 9) * 0.5 ? 0 : y == 0 ? 0xFF17181C : z < -2 + Math.max(0, Math.abs(x) - 9) * 0.5 ? accent(200) : 0);
        static final HatModel SEAT = solid(6, 0, 18, 9, (x, y, z) -> {
            int side = Math.abs(x);
            double back = 6 + y * 0.12;
            if (y > 1 && z >= back && z < back + 2) return side > (y > 13 ? 3.4 : 6 - Math.max(0, y - 10) * 0.6) ? 0 : side == 2 ? accent(210) : side > 4 ? 0xFF3A3D45 : 0xFF26282E;
            return y <= 1 && z >= -7 && z < 7 ? side >= 5 ? 0xFF3A3D45 : 0xFF26282E : 0;
        });
        static final HatModel CAGE = tubes(12, 5, 27, 16, new double[][]{{11, 5, 12, 10, 26, 10, 1.1}, {0, 26, 10, 10, 26, 10, 1.1}, {11, 6, 12, 0, 24, 11, 0.9}}, accent(200));
        static final HatModel DASH = solid(12, 11, 15, 3, (x, y, z) -> y + z > 15 ? 0 : 0xFF1D1E22), DIAL = new HatModel().box(-5, 0, 0, 5, 3, 0.2, (q, u, v, w, h) -> q != HatModel.Side.BACK ? 0 : (u == 1 || u == 2 || u == 7 || u == 8) && v < 2 ? 0xFFFF8A3A : 0xFF17120E);
        static final HatModel MIRROR = solid(3, 0, 3, 1, (x, y, z) -> z == 1 && Math.abs(x) < 3 && y > 0 && y < 3 ? 0xFF9FC4DC : y == 0 ? 0xFF17181C : accent(225));

        private static HatModel rings() {
            HatModel m = new HatModel();
            for (int side = -1; side <= 1; side += 2) for (double c : new double[]{6.9, 10.9}) {
                double x = side * c;
                HatModel.Paint ring = (q, u, v, w, h) -> 0xFFFFF4DE, eye = (q, u, v, w, h) -> 0xFFFFFFFF;
                m.box(x - 1.2, 1.5, 0, x + 1.2, 2, 0.6, ring).box(x - 1.2, -2, 0, x + 1.2, -1.5, 0.6, ring).box(x - 1.8, -1.4, 0, x - 1.3, 1.4, 0.6, ring).box(x + 1.3, -1.4, 0, x + 1.8, 1.4, 0.6, ring).box(x - 0.6, -0.6, -0.1, x + 0.6, 0.6, 0.6, eye);
            }
            return m;
        }
    }

    /** The door goes up at the front hinge, the upper edge a little outwards. */
    private static void hinge(Runnable what) {
        double q = Math.signum(s.door), k = Math.abs(s.door);
        at(q * 14.5, 11, -9, () -> { turnZ(-q * 0.20 * k); turnX(-1.05 * k); at(-q * 14.5, -11, 9, what); });
    }
    /** Builds the parts of the door before they are needed, off the picture that shows them first. */
    static void warm() { for (int i = 0; i < 2; i++) { Coupe.HOLE[i].of(0); Coupe.DOOR[i].of(0); } }

    private static void coupe() {
        put0(() -> {
            scale(0.05);
            at(0, -s.squash * 4, 0, () -> {
                int open = s.door == 0 ? -1 : s.door > 0 ? 0 : 1;
                put(open < 0 ? Coupe.BODY : Coupe.HOLE[open]); put(Coupe.CAGE);
                if (open >= 0) hinge(() -> put(Coupe.DOOR[open]));
                at(0, 4, 5, () -> put(Coupe.SEAT));
                at(0, 0, -9, () -> put(Coupe.DASH));
                at(0, 13.6, -7.4, () -> { turnX(-0.5); shine(Coupe.DIAL, 0); });
                at(0, 11.5, -38.8, () -> shine(Coupe.RINGS, 0));
                at(0, 13.2, 38, () -> { if (s.brake > 0.1 || s.lights) shine(Coupe.TAILS, 0); else put(Coupe.TAILS); });
                at(0, 0, 37, () -> put(Coupe.PIPES));
                at(0, 16, 33, () -> put(Coupe.WING));
                at(0, 2.4, -37, () -> put(Coupe.LIP));
                for (int q = -1; q <= 1; q += 2) { int k = q; Runnable mirror = () -> at(k * 16.6, 16, -8, () -> put(Coupe.MIRROR)); if (s.door * q > 0) hinge(mirror); else mirror.run(); }
            });
            for (int q = -1; q <= 1; q += 2) for (int end = 0; end < 2; end++) {
                int e = end, k = q;
                at(q * 14, 7, end == 0 ? AHEAD : BEHIND, () -> {
                    if (e == 0) turnY(-s.steer * 1.15);
                    turnZ(k * 0.07); // low and wide, as such cars stand
                    scale(0.55);
                    at(-k * 2.5, 0, 0, () -> put(Coupe.CALIPER));
                    turnX(e == 0 ? s.front : s.rear);
                    roll(e == 0 ? Coupe.WHEEL : Coupe.REAR);
                    at(-k * 1.5, 0, 0, () -> put(Coupe.DISC));
                });
            }
        });
        put0(() -> { ctx.matrices.multiplyPositionMatrix(bars(COUPE, s)); put(HAND_WHEEL); });
    }
    private static final HatModel HAND_WHEEL = solid(5, -5, 5, 1, (x, y, z) -> { double r = Math.hypot(x, y); return z > 0 || r > 5.4 ? 0 : r > 3.9 ? y > 4 && x == 0 ? accent(240) : 0xFF17181C : z == 0 && (Math.abs(y) < 1 || r < 1.6 || x == 0 && y < 0) ? 0xFF5C626E : 0; });

    private static void pane(HatModel m) { m.draw(ctx.matrices, ctx.buffer(Fx.clear()), s.light, s.accent, 62 * s.alpha / 255); }

    /** Drawn after the rider, over everything seen through it. */
    static void glass(int kind, pl.krs.visuals.render.Render3D.Ctx c, Matrix4f base, State state) {
        if (kind != COUPE) return;
        ctx = c;
        s = state;
        push().multiplyPositionMatrix(new Matrix4f(base).mul(state.all));
        put0(() -> { scale(0.05); at(0, -s.squash * 4, 0, () -> {
            int open = s.door == 0 ? -1 : s.door > 0 ? 0 : 1;
            pane(open < 0 ? Coupe.GLASS : Coupe.PANES[open]);
            if (open >= 0) hinge(() -> pane(Coupe.PANE[open]));
        }); });
        pop();
    }

    // ------------------------------------------------------------------ water scooter, 0.03

    private static double hull(int z) { double t = (z + 34) / 66.0; return t < 0 || t > 1 ? -1 : 11.5 * Math.pow(Math.min(1, t * 1.9), 0.62) - Math.max(0, z - 24) * 0.12; }

    private static final class Jet {
        static final HatModel.Painted HULL = new HatModel.Painted(12, -5, 24, 34, (x, y, z) -> {
            int side = Math.abs(x);
            double w = hull(z), nose = Math.max(0, -z - 12) * 0.30, keel = -5 + nose + side * 0.42;
            double deck = 6 + nose * 0.75;
            if (w < 0) return 0;
            if (y <= deck) {
                if (y < keel || side > w - (y > 2 ? 0 : (2 - y) * 0.35)) return 0;
                // wells for the feet beside the seat
                if (y > 3 && z > -12 && z < 22 && side > 5 && side < 10) return 0;
                if (y == 3 && z > -12 && z < 22 && side > 5 && side < 10) return (x + z & 1) == 0 ? 0xFF2B2E35 : 0xFF1D1E22;
                if (y > 1 && y < 4) return 0xFF17181C;
                return y < 2 ? 0xFFF1F3F7 : accent(215 + (int) y * 3);
            }
            // the hood
            double hood = 21 - Math.pow((z + 10) / 20.0, 2) * 13;
            if (z < 0 && y <= hood && side <= 7.5 - Math.max(0, y - 12) * 0.35 - Math.max(0, -z - 16) * 0.3) return y > hood - 1.5 && side < 3 && z > -14 ? 0xFF17181C : side > 5 && Math.abs(y - 13 - z * 0.2) < 1 ? 0xFFF1F3F7 : accent(235);
            // the seat
            double seat = 15.5 + Math.max(0, z - 12) * 0.22;
            return z >= -2 && z < 27 && y <= seat && side <= 5 - Math.max(0, y - 13) * 0.5 ? y > seat - 3 ? side == 4 || z % 8 == 0 ? 0xFF3A3D45 : 0xFF1D1E22 : accent(190) : 0;
        });
        static final HatModel BAR = tubes(16, -4, 11, 4, new double[][]{{0, -4, 0, 0, 6, 0, 2.2}, {0, 6, 0, 8, 8, 0, 1.4}, {8, 8, 0, 16, 8, 2, 1.8}}, 0xFF24262C, 0xFF4A4F5A, 0xFF17181C);
        static final HatModel DIAL = box(-3, 6, 1.4, 3, 9.4, 1.7, 0xFF39D0FF), EYE = lamp(-4, 0, 0, 4, 1.4, 1, 0xFFF4FBFF), NOZZLE = solid(4, -3, 3, 2, (x, y, z) -> { double r = Math.hypot(x, y * 1.2); return r > 4.2 || r < 2.6 && z > -2 ? 0 : 0xFF33363E; });
    }

    private static void jet() {
        put0(() -> {
            scale(0.03);
            put(Jet.HULL);
            at(0, 9.5, -31.4, () -> shine(Jet.EYE, 0));
            at(0, 0, 33, () -> { turnY(s.steer * 0.6); put(Jet.NOZZLE); });
        });
        put0(() -> { ctx.matrices.multiplyPositionMatrix(bars(JET, s)); put(Jet.BAR); shine(Jet.DIAL, 0); });
    }

    // ------------------------------------------------------------------ hang glider, 0.04, and jet pack, 0.02

    private static double sailBack(int side) { return 12 - side * 0.02 - 3.2 * Math.pow(Math.sin(side / 58.0 * Math.PI * 3), 2) + side * 0.12; }

    /** The height of the cloth, -1 where there is none. */
    private static int cloth(double x, double z) {
        double side = Math.abs(x), lead = -25 + side * 0.60, back = sailBack((int) side), k = (z - lead) / Math.max(1, back - lead);
        if (side > 58 || z < lead || z > back) return -1;
        return (int) Math.round(Math.max(0, 5.5 * Math.sin(Math.PI * Math.pow(Fx.clamp(k), 0.6)) * (0.5 + 0.5 * Math.abs(Math.sin(side / 20.0 * Math.PI))) - side * 0.03 + 2));
    }
    private static final class Fly {
        static final HatModel SAIL = solid(60, 0, 9, 28, (x, y, z) -> {
            int side = Math.abs(x);
            double lead = -25 + side * 0.60, back = sailBack(side), k = (z - lead) / Math.max(1, back - lead);
            int top = cloth(x, z), low = top;
            if (top < 0 || y > top) return 0;
            // closed where it is steep, without holes between the steps
            for (int i = 0; i < 4; i++) { int q = cloth(x + (i == 0 ? 1 : i == 1 ? -1 : 0), z + (i == 2 ? 1 : i == 3 ? -1 : 0)); if (q >= 0) low = Math.min(low, q + 1); }
            if (y < low) return 0;
            if (k < 0.10) return 0xFF17181C;
            return side % 20 == 0 && side > 0 ? 0xFF2B2E35 : side < 5 ? 0xFFF1F3F7 : k < 0.42 ? accent(235) : k < 0.55 ? 0xFFF1F3F7 : side > 36 ? accent(150) : accent(195);
        });
        static final HatModel FRAME = tubes(26, -34, 4, 27, new double[][]{{0, 1, -25, 0, 1, 18, 0.9}, {0, 1, -4, 26, 1, -4, 0.8}, {0, 1, -3, 9, -26, -10, 0.8}, {9, -26, -10, 0, -26, -10, 0.9}}, STEEL, STEEL, LIGHT, 0xFF24262C);
        static final HatModel TANK = solid(5, -14, 14, 5, (x, y, z) -> {
            double r = Math.hypot(x, z), w = y > 9 ? 5 - (y - 9) * (y - 9) * 0.16 : y < -10 ? 3.4 : 5;
            return r > w + 0.2 ? 0 : y > 9 ? accent(240) : y == 9 || y == -9 ? LIGHT : y < -10 ? 0xFF4A4F5A : Math.abs(y - 1) < 2 ? 0xFFF1F3F7 : y < -4 ? 0xFF2B2E35 : accent(215);
        });
        static final HatModel CORE = solid(4, -12, 12, 3, (x, y, z) -> y > 9 && Math.abs(x) > 2 ? 0 : z == 3 && Math.abs(x) < 3 && Math.abs(y) < 7 ? y % 3 == 0 ? 0xFF4A4F5A : 0xFF17181C : 0xFF33363E);
        static final HatModel CELL = solid(1, -5, 5, 0, (x, y, z) -> y % 2 == 0 ? accent(255) : 0), NOZZLE = solid(5, -4, 4, 5, (x, y, z) -> { double r = Math.hypot(x, z), w = 2.4 + (4 - y) * 0.32; return r > w || r < w - 1.4 && y < 3 ? 0 : y == -4 ? 0xFFB98A4A : 0xFF5C626E; });
        static final HatModel FIN = solid(0, -6, 6, 5, (x, y, z) -> z > 5 - Math.abs(y + 2) ? 0 : z > 3 - Math.abs(y + 2) ? 0xFF17181C : accent(210));
    }

    private static void glider() { put0(() -> { ctx.matrices.translate(0, 1.72f, 0.05f); scale(0.04); put(Fly.SAIL); put(Fly.FRAME); }); }

    /** Where the flames of the jet pack begin; the pack hangs on the back, so it takes the space of the rider's body. */
    static final Vector3f[] FLAMES = {new Vector3f(0.17f, 0.62f, 0.27f), new Vector3f(-0.17f, 0.62f, 0.27f)};

    private static void pack() {
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(s.deck);
            ctx.matrices.translate(0, 1.06f, 0.24f);
            scale(0.02);
            put(Fly.CORE);
            at(0, 0, 3.8, () -> shine(Fly.CELL, s.accent));
            for (int q = -1; q <= 1; q += 2) { int e = q; at(q * 8.5, 0, 1, () -> { put(Fly.TANK); at(0, -17, 0, () -> put(Fly.NOZZLE)); at(e * 5.6, -3, 0, () -> { turnY(e * Math.PI / 2); put(Fly.FIN); }); }); }
        });
    }
}
