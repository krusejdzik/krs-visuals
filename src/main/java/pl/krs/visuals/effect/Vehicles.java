package pl.krs.visuals.effect;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.HatModel.solid;

/**
 * The models of {@link Ride}: an electric scooter, a motorcycle and an open one-seat car. Space of every model: x to the rider's right, y up from the ground,
 * the front at negative z, the rider's feet (without the vehicle) at 0,0,0. Own designs, no makes and no badges.
 */
final class Vehicles {
    static final int SCOOTER = 0, BIKE = 1, CAR = 2, BOARD = 3, BMX = 4, UNI = 5, HOVER = 6, SNOW = 7, QUAD = 8, TRIKE = 9, NEON = 10, COUPE = 11, JET = 12, GLIDER = 13, PACK = 14;
    static final int RUBBER = 0xFF1A1B1F, BLACK = 0xFF23252B, DARK = 0xFF30333B, STEEL = 0xFF9AA1AD, LIGHT = 0xFFC9CFD9, GOLD = 0xFFD9A441, RED = 0xFFD23A3A;

    /** Everything that moves on a vehicle. Angles in radians. */
    static final class State {
        /** The whole vehicle in the rider's space, and the deck of the scooter besides that. */
        final Matrix4f all = new Matrix4f(), deck = new Matrix4f();
        double front, rear, steer, spin, squash, dive, brake, glow = 1, time, throttle, door;
        boolean lights = true;
        int light, accent, alpha = 255, paint;
        /** Rings of the wheels; 0 is the colour of the vehicle. */
        int rims;
    }

    private Vehicles() {}

    // ------------------------------------------------------------------ shapes shared by all

    static boolean ring(double r, double a, double b) { return r >= a && r < b; }
    static double angle(double y, double z) { return (Math.atan2(y, z) / (Math.PI * 2) + 1) % 1; }
    static int carbon(int x, int y, int z) { return shade(0xFF24262C, ((x + y) / 2 + (z + y) / 2 & 1) == 0 ? 1.12f : 0.92f); }

    /** A wheel around the x axis: tyre with a tread, a rim, spokes and a brake disc. */
    static HatModel wheel(int radius, int half, double tyre, int spokes, double twist, int rim, int spoke, double hub, boolean motor) {
        int treads = radius * 2;
        return solid(half, -radius, radius, radius, (x, y, z) -> {
            double r = Math.hypot(y, z), a = angle(y, z);
            int side = Math.abs(x);
            if (r > radius + 0.35) return 0;
            if (r > radius - tyre) {
                if (side == half && r > radius - 0.8) return 0;
                boolean groove = r > radius - 1 && ((int) (a * treads + (x > 0 ? 0.5 : 0)) & 1) == 0 && side > 0;
                return groove ? 0xFF101114 : r < radius - tyre + 1 && side == half ? 0xFF2A2C32 : RUBBER;
            }
            if (r > radius - tyre - 1.6) return side >= half ? 0 : side == half - 1 ? rim : 0xFF2B2E35;
            if (r < hub) return side >= half ? 0 : motor ? r < 1.6 ? LIGHT : ((int) (a * 12) & 1) == 0 ? 0xFF3C4049 : 0xFF4B505B : r < 1.5 ? LIGHT : 0xFF565B66;
            if (side > half - 2 && side > 0) return 0;
            double at = (a + r / radius * twist) * spokes, off = Math.abs(at - Math.rint(at)) / spokes * Math.PI * 2 * r;
            return off < 0.95 ? spoke : 0;
        });
    }

    static HatModel disc(int radius, double in) {
        return solid(0, -radius, radius, radius, (x, y, z) -> {
            double r = Math.hypot(y, z), a = angle(y, z);
            if (r > radius + 0.3) return 0;
            if (r > in) return ((int) (a * radius * 5) + (int) r) % 3 == 0 ? 0xFF5B616D : 0xFFB4BBC7;
            return r > 1.2 && Math.abs(a * 5 - Math.rint(a * 5)) < 0.16 ? 0xFF7A818E : 0;
        });
    }

    /** Part of a ring over a wheel: from and to are turns, 0 is the back, a quarter the top. */
    static HatModel guard(int radius, int half, double from, double to, HatModel.Cell paint) {
        return solid(half, -radius, radius, radius, (x, y, z) -> {
            double r = Math.hypot(y, z), a = angle(y, z);
            return ring(r, radius - 1.4, radius + 0.35) && a >= from && a <= to ? paint.at(x, y, z) : 0;
        });
    }

    static HatModel shock(int length, int coil) {
        return solid(2, 0, length, 2, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (y < 2 || y > length - 2) return r < 1.8 ? 0xFF4A4F5A : 0;
            if (r < 0.9) return LIGHT;
            return r < 2.3 && y % 2 == 0 ? coil : 0;
        });
    }

    static HatModel box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
        return new HatModel().box(x0, y0, z0, x1, y1, z1, (s, u, v, w, h) -> color);
    }
    /** Round bars between points, the same on both sides: x0 y0 z0 x1 y1 z1 thickness, one colour each. */
    static HatModel tubes(int hx, int y0, int y1, int hz, double[][] bars, int... colors) {
        return solid(hx, y0, y1, hz, (x, y, z) -> {
            int side = Math.abs(x);
            for (int i = 0; i < bars.length; i++) {
                double[] b = bars[i];
                double dx = b[3] - b[0], dy = b[4] - b[1], dz = b[5] - b[2], k = Fx.clamp(((side - b[0]) * dx + (y - b[1]) * dy + (z - b[2]) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz));
                double ex = side - b[0] - dx * k, ey = y - b[1] - dy * k, ez = z - b[2] - dz * k;
                if (ex * ex + ey * ey + ez * ez < b[6] * b[6]) return colors[Math.min(i, colors.length - 1)];
            }
            return 0;
        });
    }
    static HatModel tube(int half, double r, int color) {
        return solid(half, -2, 2, 2, (x, y, z) -> Math.hypot(y, z) < r ? color : 0);
    }

    // ------------------------------------------------------------------ drawing

    static Render3D.Ctx ctx;
    static State s;

    static void put(HatModel m) { m.draw(ctx.matrices, ctx.buffer(s.alpha >= 255 ? Fx.solid() : Fx.clear()), s.light, s.accent, s.alpha); }
    static void put(HatModel.Painted m) { put(m.of(s.paint)); }
    /** A wheel: its rim may have a colour of its own. */
    static void roll(HatModel m) { m.draw(ctx.matrices, ctx.buffer(s.alpha >= 255 ? Fx.solid() : Fx.clear()), s.light, s.rims == 0 ? s.accent : s.rims, s.alpha); }
    static void shine(HatModel m, int color) { if (s.lights) m.draw(ctx.matrices, ctx.buffer(s.alpha >= 255 ? Fx.solid() : Fx.clear()), Fx.FULL, color, s.alpha); else put(m); }
    static MatrixStack push() { ctx.matrices.push(); return ctx.matrices; }
    static void pop() { ctx.matrices.pop(); }
    static void turnX(double a) { ctx.matrices.multiply(new org.joml.Quaternionf().rotationX((float) a)); }
    static void turnY(double a) { ctx.matrices.multiply(new org.joml.Quaternionf().rotationY((float) a)); }
    static void turnZ(double a) { ctx.matrices.multiply(new org.joml.Quaternionf().rotationZ((float) a)); }

    /** base brings the rider's space into the world, relative to the camera. */
    static void draw(int kind, Render3D.Ctx c, Matrix4f base, State state) {
        ctx = c;
        s = state;
        push().multiplyPositionMatrix(new Matrix4f(base).mul(state.all));
        switch (kind) { case SCOOTER -> scooter(); case BIKE -> bike(); case CAR -> car(); default -> MoreVehicles.draw(kind); }
        pop();
    }

    /** Where the hands (0 right, 1 left) and the feet (2, 3) belong, in the space of the vehicle, in blocks. */
    static Vector3f hold(int kind, int which, State st) {
        if (kind > CAR) return MoreVehicles.hold(kind, which, st);
        double side = which % 2 == 0 ? 1 : -1;
        Matrix4f bars = bars(kind, st);
        return switch (kind) {
            case SCOOTER -> which < 2 ? bars.transformPosition(new Vector3f((float) (13.5 * side), 45, 0)) : st.deck.transformPosition(new Vector3f((float) (0.12 * side), 0.26f, which == 2 ? -0.17f : 0.15f));
            case BIKE -> which < 2 ? bars.transformPosition(new Vector3f((float) (14 * side), 34, 0)) : new Vector3f((float) (0.29 * side), 0.30f, -0.12f);
            default -> which < 2 ? bars.transformPosition(new Vector3f((float) (4.5 * side), 1.5f, 0)) : new Vector3f((float) (0.12 * side), 0.30f, -0.8f);
        };
    }

    /** The space of the handlebars or of the steering wheel. */
    private static Matrix4f bars(int kind, State st) {
        double y = -st.steer + st.spin;
        return switch (kind) {
            case SCOOTER -> new Matrix4f().translate(0, 0.16f, -0.60f).rotateX((float) SCOOTER_RAKE).rotateY((float) y).scale(0.02f);
            case BIKE -> new Matrix4f().translate(0, (float) (0.325 + st.dive * 0.4), -0.825f).rotateX((float) BIKE_RAKE).rotateY((float) y).scale(0.025f);
            default -> new Matrix4f().translate(0, 0.70f, -0.36f).rotateX(-0.45f).rotateZ((float) (-st.steer * 2.2)).scale(0.0417f);
        };
    }

    // ------------------------------------------------------------------ electric scooter, 0.02 blocks a cube

    static final double SCOOTER_RAKE = 0.22;

    private static final class Scooter {
        static final HatModel WHEEL = wheel(8, 2, 2.6, 5, 0.06, accent(235), LIGHT, 3.4, true), DISC = disc(4, 2.6), SHOCK = shock(9, RED);
        static final HatModel DECK = solid(11, 5, 12, 19, (x, y, z) -> {
            int side = Math.abs(x), end = Math.abs(z), w = 11 - (end > 14 ? (end - 14) * (end - 14) / 4 : 0);
            if (y < 8) w -= 9 - y;
            if (side > w || y < 7 && end > 15 - (7 - y) * 2) return 0;
            if (y == 12) {
                if (side >= w - 1 || end == 19) return STEEL;
                boolean chevron = Math.floorMod(z + side, 9) < 2 && side < 8 && end < 14;
                return chevron ? accent(200) : shade(0xFF202227, 0.85f + 0.4f * noise(x, z, 5));
            }
            if (y == 11) return side >= w ? 0xFF7D8490 : DARK;
            if (y >= 9) return side >= w - 1 && end < 14 ? 0xFF15161A : DARK;
            return Math.floorMod(z, 4) == 0 ? 0xFF17181C : BLACK;
        });
        static final HatModel GLOW = box(11.1, 9.2, -13, 11.7, 10.4, 13, accent(255)).box(-11.7, 9.2, -13, -11.1, 10.4, 13, (q, u, v, w, h) -> accent(255));
        static final HatModel ARM = solid(5, -2, 2, 8, (x, y, z) -> Math.abs(x) < 4 || Math.abs(y) > 2 - Math.max(0, z) / 5 ? 0 : Math.abs(z) == 8 ? 0xFF6A707C : DARK);
        static final HatModel TAIL = guard(11, 4, 0.02, 0.36, (x, y, z) -> Math.abs(x) == 4 ? DARK : BLACK);
        static final HatModel LAMP = box(-3, -1, 0, 3, 1, 0.8, 0xFFFF3B30);
        static final HatModel NOSE = guard(11, 4, 0.14, 0.40, (x, y, z) -> Math.abs(x) == 4 ? DARK : BLACK);
        static final HatModel FORK = solid(6, -2, 17, 3, (x, y, z) -> {
            int side = Math.abs(x);
            if (y > 13) return side <= 6 - (y - 13) / 2 && Math.abs(z) <= 2 ? y == 14 ? accent(210) : DARK : 0;
            if (side < 4 || side > 5) return 0;
            if (y < 2) return Math.abs(z) <= 2 ? 0xFF6A707C : 0;
            return Math.abs(z) <= 1 ? y < 5 ? DARK : y % 2 == 0 ? RED : LIGHT : 0;
        });
        static final HatModel STEM = solid(4, 17, 46, 5, (x, y, z) -> {
            int side = Math.abs(x), deep = Math.abs(z);
            if (y >= 23 && y <= 27) return side <= 3 && deep <= 3 && side + deep < 6 ? y == 25 ? 0xFF5C626E : STEEL : z == 4 && side <= 1 ? 0xFF6A707C : 0;
            if (y >= 36 && y <= 41 && z < -1) return side <= 3 && z >= -5 ? BLACK : 0;
            if (y > 43) return side <= 3 && deep <= 3 ? DARK : 0;
            if (side > 2 || deep > 2 || side + deep > 3) return 0;
            return y > 17 && y < 22 ? accent(220) : side == 2 && y > 28 && y < 36 ? accent(180) : BLACK;
        });
        static final HatModel BEAM = box(-2.4, 37, -5.8, 2.4, 40.4, -5.2, 0xFFFFF6DC);
        static final HatModel BAR = solid(19, 43, 47, 3, (x, y, z) -> {
            int side = Math.abs(x);
            double r = Math.hypot(y - 45, z);
            if (side == 19) return r < 1.5 ? accent(230) : 0;
            if (side > 9) return r < 1.6 ? side % 2 == 0 ? 0xFF16171A : 0xFF2B2D33 : 0;
            if (side == 9 || side == 8) return r < 2.2 && z < 2 ? 0xFF565B66 : 0;
            return r < 1.1 ? 0xFF565B66 : 0;
        }).box(8, 44.2, -3.6, 17, 45, -2.8, (q, u, v, w, h) -> STEEL).box(-17, 44.2, -3.6, -8, 45, -2.8, (q, u, v, w, h) -> STEEL);
        static final HatModel SCREEN = box(-3.6, 47, -2.6, 3.6, 48.6, 2.8, 0xFF17181C);
        static final HatModel DIGITS = new HatModel().box(-3, 48.65, -2, 3, 48.8, 2.2, (q, u, v, w, h) -> q != HatModel.Side.TOP ? 0 : v == 3 ? 0xFF2BD5FF : (u == 1 || u == 4) && v < 2 ? 0xFFE9FBFF : 0xFF0B2530);
    }

    private static void scooter() {
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(s.deck);
            ctx.matrices.scale(0.02f, 0.02f, 0.02f);
            put(Scooter.DECK);
            shine(Scooter.GLOW, s.accent);
            at(0, 8, 21, () -> put(Scooter.ARM));
            for (int side = -1; side <= 1; side += 2) at(side * 6.5, 9, 24, () -> { turnX(-0.95); ctx.matrices.scale(1, (float) (1 - s.squash * 1.5), 1); put(Scooter.SHOCK); });
            at(0, 8, 27, () -> {
                put(Scooter.TAIL);
                at(0, 6.5, 10.4, () -> { turnX(-0.5); if (s.brake > 0.1) shine(Scooter.LAMP, 0); else put(Scooter.LAMP); });
                turnX(s.rear);
                roll(Scooter.WHEEL);
                at(-2.9, 0, 0, () -> put(Scooter.DISC));
            });
        });
        put0(() -> {
            ctx.matrices.multiplyPositionMatrix(bars(SCOOTER, s));
            put(Scooter.FORK); put(Scooter.STEM); put(Scooter.BAR); put(Scooter.SCREEN);
            shine(Scooter.DIGITS, 0);
            shine(Scooter.BEAM, 0);
            turnX(-SCOOTER_RAKE);
            put(Scooter.NOSE);
            turnX(s.front);
            roll(Scooter.WHEEL);
            at(2.9, 0, 0, () -> put(Scooter.DISC));
        });
        // the neck between the deck and the stem
        put0(() -> { ctx.matrices.multiplyPositionMatrix(s.deck); ctx.matrices.scale(0.02f, 0.02f, 0.02f); at(0, 14, -21, () -> { turnX(0.75); put(NECK); }); });
    }
    private static final HatModel NECK = solid(3, -3, 3, 7, (x, y, z) -> Math.abs(x) + Math.abs(y) > 5 ? 0 : y == 3 && Math.abs(x) < 2 ? accent(200) : DARK);

    // ------------------------------------------------------------------ motorcycle, 0.025 blocks a cube

    static final double BIKE_RAKE = 0.42;

    private static double lump(double x, double y, double z, double cx, double cy, double cz, double rx, double ry, double rz) {
        double a = (x - cx) / rx, b = (y - cy) / ry, c = (z - cz) / rz;
        return a * a + b * b + c * c;
    }

    private static int body(int x, int y, int z) {
        int side = Math.abs(x);
        // the tank: wide in front, narrow at the knees
        double wide = z < -8 ? 7.5 - (-8 - z) * 0.35 : 7.5 - (z + 8) * 0.26, roof = z < -4 ? 38 - (-4 - z) * 0.18 : 38 - (z + 4) * (z + 4) * 0.075;
        if (z >= -20 && z <= 6 && y >= 27 && y <= roof) {
            double k = (y - 27) / Math.max(1, roof - 27), w = wide * Math.sqrt(Math.max(0, 1 - k * k * k * 0.75)) - (y < 29 ? 29 - y : 0);
            if (side <= w) {
                if (y >= roof - 1 && side <= 2 && z > -13 && z < -8) return side == 2 ? STEEL : 0xFF5C626E;
                if (y < 30) return carbon(x, y, z);
                double line = y - 32 - (z + 8) * 0.16;
                return side >= w - 1 && line > -1 && line < 0.6 ? 0xFFF2F4F8 : accent((int) (205 + 4 * (y - 30)));
            }
        }
        // the seat, then the tail rising to the back
        double seat = 29 + (z > 17 ? (z - 17) * 0.62 : 0);
        if (z >= 3 && z <= 20 && y <= seat && y >= seat - 3 && side <= 5 - (z < 6 ? 6 - z : 0) * 0.5) return y >= seat - 1 ? side == 4 || (z == 11 && side < 4) ? 0xFF3A3D45 : 0xFF1D1E22 : 0xFF17181C;
        if (z > 14 && z <= 34) {
            double low = 26 + (z - 14) * 0.52, high = 28.6 + (z - 14) * 0.50, w = 5.4 - (z - 14) * 0.17;
            if (y >= low && y <= high + (z > 20 ? 1.4 : 0) && side <= w) return y > high ? carbon(x, y, z) : accent(215);
        }
        // the frame: a trellis from the head to the pivot of the rear wheel
        if (side == 5 || side == 6) {
            double a = 27 - (z + 18) * 0.42, b = 21 - (z + 18) * 0.20;
            if (z >= -18 && z <= 9 && (Math.abs(y - a) < 1.1 || z < 6 && Math.abs(y - b) < 1.0)) return accent(160);
            double zig = Math.abs(Math.floorMod(z + 18, 10) - 5) / 5.0;
            if (z >= -18 && z <= 4 && Math.abs(y - (b + (a - b) * zig)) < 1.1 && a > b) return accent(150);
        }
        // the engine: two cylinders with fins, covers on both sides
        if (z >= -13 && z <= 8) {
            if (y >= 9 && y <= 17 && side <= 6 && lump(0, y, z, 0, 13, -2, 1, 5.2, 11) < 1) {
                double cover = Math.hypot(y - 13, z - 2);
                if (side == 6) return cover < 3.8 ? cover > 2.6 ? GOLD : cover < 1.2 ? LIGHT : 0xFF4A4F5A : Math.hypot(y - 13, z + 7) < 2.6 ? 0xFF6E7581 : 0;
                return DARK;
            }
            double lean = z + (y - 17) * 0.35;
            if (y > 17 && y <= 26 && side <= 5 && lean >= -9 && lean <= 1) return y > 24 ? 0xFF4A4F5A : y % 2 == 0 ? side == 5 || lean <= -8 || lean >= 0 ? 0xFF8A919D : DARK : side <= 4 ? 0xFF2A2D34 : 0;
        }
        // the radiator and the belly
        if (z >= -20 && z <= -17 && y >= 14 && y <= 25 && side <= 7) return side == 7 || y == 14 || y == 25 ? 0xFF4A4F5A : (x + y & 1) == 0 ? 0xFF17181C : 0xFF2E3138;
        if (z >= -16 && z <= 8 && y >= 6 && y <= 9 && side <= 5 - (9 - y) + (z < -8 ? (z + 8) * 0.3 : 0)) return y == 9 ? carbon(x, y, z) : accent(190);
        return 0;
    }

    private static final class Bike {
        static final HatModel FRONT = wheel(13, 2, 3.4, 5, 0.10, accent(240), 0xFF3B3F48, 2.6, false), REAR = wheel(13, 3, 3.6, 5, 0.10, accent(240), 0xFF3B3F48, 3.0, false), DISC = disc(8, 5.4), SMALL = disc(5, 3.2);
        static final HatModel SPROCKET = solid(0, -5, 5, 5, (x, y, z) -> { double r = Math.hypot(y, z); return r > 5.3 || r > 4.4 && ((int) (angle(y, z) * 26) & 1) == 0 ? 0 : r > 3 ? GOLD : r < 1.4 ? 0 : ((int) (angle(y, z) * 10) & 1) == 0 ? GOLD : 0; });
        static final HatModel.Painted BODY = new HatModel.Painted(9, 5, 40, 36, Vehicles::body);
        static final HatModel ARM = solid(6, -3, 3, 11, (x, y, z) -> Math.abs(x) < 4 || Math.abs(x) > 5 || Math.abs(y) > 2.6 - (z + 11) * 0.06 ? 0 : z > 8 ? 0xFF5C626E : Math.abs(y) < 1 && z > -8 && z < 6 ? 0xFF24262C : 0xFF7D8490);
        static final HatModel SHOCK = shock(12, GOLD);
        static final HatModel TAIL_LAMP = box(-3.2, 0, 0, 3.2, 1.2, 0.7, 0xFFFF2E2E);
        static final HatModel PIPE = solid(3, -3, 3, 11, (x, y, z) -> {
            double r = Math.hypot(x, y), w = z < -7 ? 1.6 + (z + 11) * 0.25 : 3.1;
            if (r > w || z > 9 && r < 1.9) return 0;
            return z < -7 ? mix(0xFFB98A4A, 0xFF6C6FC4, (z + 11) / 4.0) : z == -7 || z == 8 ? LIGHT : z > 8 ? 0xFF17181C : Math.abs(z) < 2 && y > 1 ? accent(230) : 0xFF4B4F59;
        });
        static final HatModel HEADERS = solid(6, -4, 4, 9, (x, y, z) -> {
            // two pipes run down in front of the engine and back under it
            double lane = Math.abs(Math.abs(x) - 3), down = Math.hypot(y - 3, z + 1);
            if (lane > 1) return 0;
            boolean bend = z <= -1 && ring(down, 5.2, 7.4), flat = z > -1 && y < -2 && y > -5;
            return bend || flat ? mix(0xFFC09150, 0xFF7E86A8, (z + 9) / 14.0) : 0;
        });
        static final HatModel FORK = solid(7, -3, 34, 3, (x, y, z) -> {
            int side = Math.abs(x);
            double r = Math.hypot(side - 5, z);
            if (y >= 25 && y <= 27 || y >= 31 && y <= 32) return side <= 6 && Math.abs(z) <= 2 ? y == 26 ? 0xFF3A3D45 : 0xFF5C626E : 0;
            if (y < 2) return r < 2.2 ? 0xFF5C626E : 0;
            return y < 15 ? r < 1.9 ? y % 5 == 0 ? 0xFFB5832C : GOLD : 0 : r < 1.35 ? LIGHT : 0;
        });
        static final HatModel CALIPER = box(5.2, 4, 2, 7, 9, 5, RED).box(-7, 4, 2, -5.2, 9, 5, (q, u, v, w, h) -> RED);
        static final HatModel FENDER = guard(16, 3, 0.16, 0.44, (x, y, z) -> Math.abs(x) == 3 ? carbon(x, y, z) : accent(215));
        static final HatModel MASK = solid(6, 17, 33, 6, (x, y, z) -> {
            int side = Math.abs(x);
            double k = (y - 17) / 16.0, w = 6 - Math.abs(k - 0.62) * 6.5, nose = -6 + Math.abs(k - 0.35) * 5 + side * 0.45;
            if (side > w || z < nose || z > -2) return 0;
            if (y > 28) return z < nose + 1 ? 0xFF2B3A48 : 0xFF17181C;
            return y > 20 && y < 25 && side < 4 ? 0xFF17181C : accent(y > 25 ? 230 : 200);
        });
        static final HatModel EYES = new HatModel().box(1, 22, -5.6, 4.4, 23.2, -4.6, (q, u, v, w, h) -> 0xFFFDFBF0).box(-4.4, 22, -5.6, -1, 23.2, -4.6, (q, u, v, w, h) -> 0xFFFDFBF0)
                .box(3.6, 23.2, -5, 5, 26.4, -4, (q, u, v, w, h) -> 0xFFDDF1FF).box(-5, 23.2, -5, -3.6, 26.4, -4, (q, u, v, w, h) -> 0xFFDDF1FF);
        static final HatModel BAR = solid(18, 32, 36, 3, (x, y, z) -> {
            int side = Math.abs(x);
            double r = Math.hypot(y - 34, z);
            if (side == 18) return r < 1.8 ? accent(230) : 0;
            if (side > 10) return r < 1.7 ? side % 2 == 0 ? 0xFF16171A : 0xFF2B2D33 : 0;
            if (side == 9 || side == 10) return r < 2.3 && z < 2 ? 0xFF4A4F5A : 0;
            return r < 1.2 ? GOLD : 0;
        }).box(9, 33.4, -4, 18, 34.2, -3.2, (q, u, v, w, h) -> LIGHT).box(-18, 33.4, -4, -9, 34.2, -3.2, (q, u, v, w, h) -> LIGHT);
        static final HatModel MIRROR = box(-0.4, 0, -0.4, 0.4, 9, 0.4, 0xFF17181C).box(-3, 8.4, -0.8, 3, 11.4, 0, (q, u, v, w, h) -> 0xFF24262C).box(-2.6, 8.8, 0, 2.6, 11, 0.2, (q, u, v, w, h) -> 0xFF9FC4DC);
        static final HatModel DASH = box(-4, 33, 0.5, 4, 36, 1.5, 0xFF17181C);
        static final HatModel DIAL = new HatModel().box(-3.5, 33.4, 1.5, 3.5, 35.6, 1.7, (q, u, v, w, h) -> q != HatModel.Side.BACK ? 0 : u < 4 && v == 1 ? 0xFFFF5A3C : u == 5 ? 0xFFEAF6FF : 0xFF0E1C26);
        static final HatModel PEG = box(5, 0, -1, 10, 1.4, 1, 0xFF8A919D).box(-10, 0, -1, -5, 1.4, 1, (q, u, v, w, h) -> 0xFF8A919D);
        static final HatModel PLATE = box(-2.8, 0, 0, 2.8, 3.6, 0.5, 0xFFE9ECF2);
    }

    private static void bike() {
        put0(() -> {
            ctx.matrices.scale(0.025f, 0.025f, 0.025f);
            at(0, -s.squash * 6, 0, () -> {
                put(Bike.BODY);
                at(0, 13, -15, () -> put(Bike.HEADERS));
                at(8, 17, 22, () -> { turnX(0.22); put(Bike.PIPE); });
                at(0, 11, 5, () -> put(Bike.PEG));
                at(0, 37.4, 34.5, () -> { turnX(-0.3); if (s.brake > 0.1) shine(Bike.TAIL_LAMP, 0); else put(Bike.TAIL_LAMP); });
                at(0, 29, 34, () -> { turnX(0.45); put(Bike.PLATE); });
                at(0, 16, 8, () -> { turnX(0.55); put(Bike.SHOCK); });
            });
            at(0, 13, 26, () -> {
                at(0, 1.2 - s.squash * 3, -10, () -> { turnX(0.10 - s.squash * 0.3); put(Bike.ARM); });
                turnX(s.rear);
                roll(Bike.REAR);
                at(-4.2, 0, 0, () -> put(Bike.SPROCKET));
                at(4.2, 0, 0, () -> put(Bike.SMALL));
            });
        });
        put0(() -> {
            Matrix4f bars = bars(BIKE, s);
            ctx.matrices.multiplyPositionMatrix(bars);
            put(Bike.FORK); put(Bike.MASK); put(Bike.BAR); put(Bike.DASH);
            shine(Bike.DIAL, 0);
            shine(Bike.EYES, 0);
            for (int side = -1; side <= 1; side += 2) { int q = side; at(side * 11, 35, -3, () -> { turnZ(-0.75 * q); put(Bike.MIRROR); }); }
            at(0, -s.dive * 16, 0, () -> {
                put(Bike.CALIPER);
                turnX(-BIKE_RAKE);
                put(Bike.FENDER);
                turnX(s.front);
                roll(Bike.FRONT);
                for (int side = -1; side <= 1; side += 2) at(side * 3.4, 0, 0, () -> put(Bike.DISC));
            });
        });
    }

    // ------------------------------------------------------------------ the car, 1/24 of a block a cube

    private static final double FRONT_AXLE = -23, REAR_AXLE = 22;

    private static double wide(int z, int y) {
        double w = 15.6;
        w += 1.6 * Math.exp(-Math.pow((z - FRONT_AXLE) / 8, 2)) + 1.9 * Math.exp(-Math.pow((z - REAR_AXLE) / 9, 2));
        if (z < -29) w -= (-29 - z) * (-29 - z) * 0.09;
        if (z > 31) w -= (z - 31) * (z - 31) * 0.10;
        if (y > 12) w -= (y - 12) * 0.40;
        if (y < 6) w -= (6 - y) * 0.4;
        // the waist behind the front wheels
        if (y > 6 && y < 11) w -= 1.5 * Math.exp(-Math.pow((z + 2) / 9.0, 2));
        return w;
    }

    private static double high(int x, int z) {
        double side = Math.abs(x), h = z < -10 ? 14.6 - Math.pow((-10 - z) / 26.0, 1.8) * 6.4 : z < 12 ? 14.6 : 15.8 - Math.pow(Math.max(0, z - 26) / 10.0, 2) * 1.2;
        h += 5.0 * Math.exp(-Math.pow((z - FRONT_AXLE) / 9.5, 2)) * Fx.clamp((side - 7) / 4) + 2.4 * Math.exp(-Math.pow((z - REAR_AXLE) / 9.5, 2)) * Fx.clamp((side - 7) / 4);
        // the hood sinks between the fenders
        if (z < -12) h -= 1.2 * Math.exp(-Math.pow((side - 6.5) / 2.5, 2));
        // behind the head a hump runs to the back
        if (z >= 9 && side < 6) h = Math.max(h, 22.5 - side * side * 0.20 - (z - 9) * 0.26);
        return h;
    }

    private static int shell(int x, int y, int z) {
        int side = Math.abs(x);
        double w = wide(z, y), h = high(x, z);
        if (side > w || y > h || y < 3) return 0;
        double front = Math.hypot(z - FRONT_AXLE, y - 7), rear = Math.hypot(z - REAR_AXLE, y - 7);
        if (side > 9 && (front < 8.2 || rear < 8.2)) return 0;
        if (side == 9 && (front < 8.2 || rear < 8.2)) return 0xFF131417;
        // the cockpit
        boolean wideHere = side <= 11 - (z < -4 ? (-4 - z) * 0.5 : 0) && y > 10, legs = side <= 8 && y > 4;
        if (z >= -10 && z <= 8 && (wideHere || legs)) return 0;
        if (z < -10 && z > -22 && side <= 7 && y > 4 && y < 11) return 0;
        boolean inside = z >= -11 && z <= 9 && side <= 12 && y > 3 && y < h - 1;
        if (inside) return y > 11 ? side == 12 ? 0xFF2E3037 : 0xFF3A2A24 : 0xFF1B1C20;
        // black lower edge, splitter and diffuser
        if (y <= 4) return z < -31 || z > 30 ? side % 4 == 0 && z > 30 ? 0xFF3A3D45 : carbon(x, y, z) : side > w - 2 ? carbon(x, y, z) : 0xFF17181C;
        if (z > 32 && y < 9) return side < 9 ? side % 4 == 0 ? 0xFF3A3D45 : 0xFF131417 : side > 14 ? accent(190) : carbon(x, y, z);
        // the mouth and two side intakes in front
        if (z < -31 && y <= 8 && (side < 7 || side > 9 && side < 14)) return (x + y & 1) == 0 ? 0xFF111215 : 0xFF24262C;
        // intakes in the flanks, before the rear wheels
        if (side > w - 2.2 && z >= 6 && z <= 12 && y >= 7 && y <= 13 - (12 - z) * 0.3) return z == 6 ? 0xFF3A3D45 : 0xFF0F1013;
        // vents over the engine
        if (y > h - 1 && z > 16 && z < 29 && side > 5 && side < 10 && z % 3 == 0) return 0xFF131417;
        if (y > h - 1 && z < -13 && z > -19 && side > 3 && side < 8 && (z + side) % 3 == 0) return 0xFF131417;
        // panel gaps
        if (side > w - 1.2 && (z == -9 || z == 5) && y > 6) return accent(105);
        if (y > h - 1 && z == -12 && side < 13) return accent(120);
        // two stripes over the middle
        if (y > h - 1.6 && (side == 2 || side == 3) && !(z >= -10 && z <= 8)) return 0xFFF1F3F7;
        return accent((int) Math.min(250, 176 + 4.2 * y + (y > h - 1 ? 14 : 0)));
    }

    private static final class Car {
        static final HatModel.Painted BODY = new HatModel.Painted(18, 3, 23, 37, Vehicles::shell);
        static final HatModel WHEEL = wheel(13, 4, 3.2, 10, 0.05, accent(225), 0xFF747B88, 2.4, false), REAR = wheel(13, 5, 3.2, 10, 0.05, accent(225), 0xFF747B88, 2.4, false), DISC = disc(8, 3.4);
        static final HatModel CALIPER = box(-1, 3, -6, 1, 8, -1, 0xFFF0C93A);
        static final HatModel SEAT = solid(6, 4, 20, 9, (x, y, z) -> {
            int side = Math.abs(x);
            double back = 7 + (y - 6) * 0.10;
            if (y >= 6 && z >= back && z <= back + 2) {
                double w = y > 16 ? 3.4 : 6 - (y > 13 ? (y - 13) * 0.8 : 0);
                return side > w ? 0 : side == 2 ? accent(210) : side >= w - 1 ? 0xFF3A3D45 : 0xFF26282E;
            }
            return y <= 5 && z >= -5 && z < 8 && side <= 6 ? side >= 5 ? 0xFF3A3D45 : side == 2 ? accent(190) : 0xFF26282E : 0;
        });
        static final HatModel WHEEL_HAND = solid(5, -5, 5, 1, (x, y, z) -> {
            double r = Math.hypot(x, y);
            if (z > 0 || r > 5.4) return 0;
            if (r > 3.9) return y > 4 && Math.abs(x) < 1 ? accent(240) : 0xFF17181C;
            return Math.abs(y) < 1 && z == 0 || r < 1.6 || x == 0 && y < 0 && z == 0 ? 0xFF4A4F5A : 0;
        });
        static final HatModel DASH = solid(11, 11, 14, 3, (x, y, z) -> y + z > 14 ? 0 : 0xFF1D1E22);
        static final HatModel DIAL = new HatModel().box(-4, 0, 0, 4, 3, 0.2, (q, u, v, w, h) -> q != HatModel.Side.BACK ? 0 : u == 0 || u == 7 ? 0xFF0C161E : v == 2 ? u < 5 ? 0xFF38E08A : 0xFFFF4D3A : v == 0 && u > 2 && u < 5 ? 0xFFEFF7FF : 0xFF0C161E);
        static final HatModel GLASS = solid(12, 0, 6, 6, (x, y, z) -> {
            double curve = -4 + x * x * 0.045 + y * 0.75;
            return Math.abs(x) > 12 - y * 0.45 || z < curve - 0.5 || z >= curve + 0.5 ? 0 : 0xFFA9D3EC;
        });
        static final HatModel RIM = solid(12, 0, 6, 6, (x, y, z) -> {
            double curve = -4 + x * x * 0.045 + y * 0.75;
            boolean edge = y == 6 || Math.abs(x) > 11 - y * 0.45;
            return Math.abs(x) > 12 - y * 0.45 || z < curve - 0.5 || z >= curve + 0.5 || !edge ? 0 : 0xFF17181C;
        });
        static final HatModel WING = solid(17, 0, 6, 4, (x, y, z) -> {
            int side = Math.abs(x);
            if (side == 17) return z > -4 && y >= 2 && y < 6 + (z > 0 ? 1 : 0) ? accent(220) : 0;
            if (side == 9) return z > -2 && z < 2 && y < 5 ? 0xFF3A3D45 : 0;
            double deck = 4 + z * 0.25;
            return y >= deck - 0.5 && y < deck + 0.9 && z > -4 ? carbon(x, y, z) : 0;
        });
        static final HatModel EYES = lamps();
        static final HatModel TAIL = new HatModel().box(-13, 11.4, 0, 13, 12.6, 0.8, (q, u, v, w, h) -> 0xFFFF2B2B).box(10, 9.6, -0.2, 14, 11.4, 0.6, (q, u, v, w, h) -> 0xFFFF2B2B).box(-14, 9.6, -0.2, -10, 11.4, 0.6, (q, u, v, w, h) -> 0xFFFF2B2B);
        static final HatModel PIPES = solid(6, 5, 9, 2, (x, y, z) -> { double r = Math.hypot(Math.abs(x) - 3, y - 7); return r > 2.3 || r < 1.2 && z > -1 ? 0 : z == 2 ? LIGHT : 0xFF5C626E; });
        static final HatModel MIRROR = solid(3, 0, 4, 1, (x, y, z) -> y < 2 ? x == 0 && z == 0 ? 0xFF17181C : 0 : Math.abs(x) == 3 && y == 4 ? 0 : z == 1 ? Math.abs(x) < 3 && y == 3 ? 0xFF9FC4DC : 0xFF24262C : accent(225));

        private static HatModel lamps() {
            HatModel m = new HatModel();
            // each lamp is a row of small steps that follows the fender
            for (int i = 0; i < 5; i++) for (int side = -1; side <= 1; side += 2) {
                double x = side * (8.5 + i * 1.3), y = 10.2 + i * 0.95, z = -34.2 + i * i * 0.36;
                m.box(x - 0.8, y, z - 0.9, x + 0.8, y + 1.1, z + 1.6, (q, u, v, w, h) -> 0xFFF7FBFF);
            }
            return m;
        }
    }

    private static void car() {
        put0(() -> {
            ctx.matrices.scale(1 / 24f, 1 / 24f, 1 / 24f);
            at(0, -s.squash * 5, 0, () -> {
                put(Car.BODY);
                put(Car.SEAT);
                at(0, 0, -9, () -> put(Car.DASH));
                at(0, 13.4, -6.9, () -> { turnX(-0.5); shine(Car.DIAL, 0); });
                at(0, 14.5, -11, () -> put(Car.RIM));
                at(0, 16, 32, () -> put(Car.WING));
                shine(Car.EYES, 0);
                at(0, 1.5, 36.4, () -> { if (s.brake > 0.1 || s.lights && s.glow > 0.5) shine(Car.TAIL, 0); else put(Car.TAIL); });
                at(0, 0, 36, () -> put(Car.PIPES));
                for (int side = -1; side <= 1; side += 2) at(side * 14.5, 14.5, -8, () -> put(Car.MIRROR));
            });
            for (int side = -1; side <= 1; side += 2) for (int end = 0; end < 2; end++) {
                double x = side * (end == 0 ? 13.6 : 13.8), z = end == 0 ? FRONT_AXLE : REAR_AXLE;
                int e = end, q = side;
                at(x, 7, z, () -> {
                    if (e == 0) turnY(-s.steer);
                    ctx.matrices.scale(0.54f, 0.54f, 0.54f);
                    at(-q * 2.5, 0, 0, () -> put(Car.CALIPER));
                    turnX(e == 0 ? s.front : s.rear);
                    roll(e == 0 ? Car.WHEEL : Car.REAR);
                    at(-q * 1.5, 0, 0, () -> put(Car.DISC));
                });
            }
        });
        put0(() -> { ctx.matrices.multiplyPositionMatrix(bars(CAR, s)); put(Car.WHEEL_HAND); });
        // the glass last, over everything behind it
        put0(() -> {
            ctx.matrices.scale(1 / 24f, 1 / 24f, 1 / 24f);
            at(0, 14.5 - s.squash * 5, -11, () -> Car.GLASS.draw(ctx.matrices, ctx.buffer(Fx.clear()), s.light, s.accent, 70 * s.alpha / 255));
        });
    }

    // ------------------------------------------------------------------ small helpers

    static void put0(Runnable r) { push(); r.run(); pop(); }
    static void at(double x, double y, double z, Runnable r) { push().translate(x, y, z); r.run(); pop(); }

    /** Lamps in the space of the vehicle, in blocks. */
    static Vector3f[] lamps(int kind, State st) {
        if (kind > CAR) return MoreVehicles.lamps(kind, st);
        Matrix4f bars = bars(kind, st);
        return switch (kind) {
            case SCOOTER -> new Vector3f[]{bars.transformPosition(new Vector3f(0, 38.7f, -6))};
            case BIKE -> new Vector3f[]{bars.transformPosition(new Vector3f(2.7f, 22.6f, -5.8f)), bars.transformPosition(new Vector3f(-2.7f, 22.6f, -5.8f))};
            default -> new Vector3f[]{new Vector3f(0.46f, 0.47f, -1.44f), new Vector3f(-0.46f, 0.47f, -1.44f)};
        };
    }
    static Vector3f[] tails(int kind, State st) {
        if (kind > CAR) return MoreVehicles.tails(kind, st);
        return switch (kind) {
            case SCOOTER -> new Vector3f[]{st.deck.transformPosition(new Vector3f(0, 0.29f, 0.76f))};
            case BIKE -> new Vector3f[]{new Vector3f(0, 0.95f, 0.88f)};
            default -> new Vector3f[]{new Vector3f(0.45f, 0.55f, 1.55f), new Vector3f(-0.45f, 0.55f, 1.55f)};
        };
    }
}
