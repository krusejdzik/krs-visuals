package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;
import static pl.krs.visuals.effect.HatModel.solid;

/**
 * The way a vehicle of {@link Ride} comes to the player: a garage rises out of the ground, its door rolls up and the vehicle drives out; without room for it the
 * vehicle just drives up. No block is changed and nobody else sees it.
 */
final class Garage {
    private static final double SIZE = 0.1, HIGH = 3.1;
    // ticks
    private static final int RISE = 20, DOOR = 17, OUT = 31, DRIVE = 26, SINK = 72, END = 94;

    private static final HatModel HOUSE = solid(18, 0, 31, 23, (x, y, z) -> {
        int side = Math.abs(x);
        boolean wall = side >= 16 && side <= 17, back = z >= 21 && z <= 22, front = z <= -21 && z >= -22, roof = y >= 28 && y <= 29;
        if (side > 17) return roof && y == 29 && Math.abs(z) < 23 ? 0xFF1B1D23 : 0;
        if (z == 23 || z == -23) return roof && y == 29 ? 0xFF1B1D23 : 0;
        if (y == 0 && !wall && !back && !front) return Math.floorMod(z + side, 10) < 3 && side > 11 ? accent(170) : shade(0xFF33363E, 0.9f + 0.2f * noise(x >> 1, z >> 1, 3));
        if (y > 29) return side < 15 && Math.abs(z) < 20 && (side > 12 || Math.abs(z) > 17) ? 0xFF24262C : side < 6 && z > 4 && z < 14 ? z % 2 == 0 ? 0xFF17181C : 0xFF4A4F5A : 0;
        if (roof) return y == 28 && side < 16 ? 0xFF2B2E35 : side > 14 || Math.abs(z) > 20 ? 0xFF1B1D23 : 0xFF3A3D45;
        if (front) {
            if (side <= 13 && y < 24) return 0;
            if (side == 14 && y < 25 || side <= 14 && y == 24) return 0xFF17181C;
            return y > 25 ? 0xFF24262C : panel(x, y, 5);
        }
        if (back) return z == 21 ? y > 4 && y < 20 && side < 13 ? y % 6 == 0 ? 0xFF6A4A2C : side % 5 < 3 && y % 6 < 4 && noise(side / 5, y / 6, 8) > 0.35f ? shelf(side / 5, y / 6) : 0xFF1D1E22 : 0xFF2B2E35 : panel(x, y, 6);
        if (wall) return side == 16 ? y == 10 ? accent(190) : 0xFF2B2E35 : y > 11 && y < 15 && Math.abs(z) < 18 ? accent(220) : panel(z, y, 7);
        return 0;
    });
    private static int panel(int a, int y, int seed) { return Math.floorMod(a, 9) == 0 || y % 10 == 0 ? 0xFF2B2E36 : shade(0xFF5A5F6B, 0.93f + 0.14f * noise(a >> 1, y >> 1, seed)); }
    private static int shelf(int a, int b) { return new int[]{0xFFB23B3B, 0xFF3B6DB2, 0xFFC99A3B, 0xFF8A919D, 0xFF4A7A4A}[(a * 3 + b * 5) % 5]; }
    private static final HatModel SLAT = solid(13, 0, 1, 1, (x, y, z) -> z > 0 ? 0 : y == 0 ? 0xFF4A4F5A : Math.abs(x) == 13 ? 0xFF33363E : 0xFF9AA1AD), LAST = solid(13, 0, 1, 1, (x, y, z) -> z > 0 ? 0 : y == 0 ? 0xFF17181C : Math.floorMod(x, 6) < 3 ? 0xFFE7B62E : 0xFF1D1E22);
    private static final HatModel NEON = solid(15, 1, 26, 0, (x, y, z) -> { int side = Math.abs(x); return side == 15 && y < 26 || y == 26 ? accent(255) : 0; });
    private static final HatModel LIGHTS = solid(9, 0, 0, 17, (x, y, z) -> Math.abs(x) >= 8 && Math.abs(z) % 12 > 1 ? 0xFFF4FAFF : 0);

    final boolean house;
    final Vec3d at;
    final double yaw;
    private final int long1;
    /** How far before the player the vehicle stops, and when the garage goes down again. */
    private final double stop;
    private int sink = SINK;
    int t;
    private Vec3d end, lastPos;
    private double travelled, speed;
    /** The vehicle has reached the player. */
    boolean here;

    private Garage(Vec3d at, double yaw, boolean house, int time, double stop) { this.at = at; this.yaw = last = yaw; this.house = house; this.stop = stop; long1 = time; end = at; lastPos = at; }

    /** From where it stands, for instance after an edit. */
    static Garage from(Vec3d at, double yaw, double stop) { return new Garage(at, yaw, false, 16, stop); }

    /** Looks for a flat, empty place before the player; null when there is none. */
    static Garage place(Vec3d feet, float look, double stop) {
        for (double off : new double[]{38, -38, 70, -70, 105, -105, 15, 145, -145}) for (double far : new double[]{7.2, 6.2}) {
            double a = Math.toRadians(look + off);
            Vec3d way = new Vec3d(-Math.sin(a), 0, Math.cos(a)), mid = feet.add(way.multiply(far)), side = new Vec3d(way.z, 0, -way.x);
            boolean ok = true;
            for (int i = -2; i <= 2 && ok; i++) for (int k = -2; k <= 2 && ok; k++) ok = free(mid.add(side.multiply(i * 0.9)).add(way.multiply(k * 1.15)), feet.y, HIGH);
            for (double d = 1; d < far - 2 && ok; d += 0.8) for (int i = -1; i <= 1 && ok; i++) ok = free(feet.add(way.multiply(d)).add(side.multiply(i * 0.7)), feet.y, 1.4);
            // the door looks at the player
            if (ok) return new Garage(new Vec3d(mid.x, feet.y, mid.z), look + off + 180, true, DRIVE, stop);
        }
        return null;
    }

    private static boolean free(Vec3d p, double y, double high) {
        var w = MinecraftClient.getInstance().world;
        BlockPos b = BlockPos.ofFloored(p.x, y - 0.1, p.z);
        var ground = w.getBlockState(b).getCollisionShape(w, b);
        if (ground.isEmpty() || Math.abs(b.getY() + ground.getMax(net.minecraft.util.math.Direction.Axis.Y) - y) > 0.15) return false;
        for (int i = 1; i <= Math.ceil(high); i++) { BlockPos u = b.up(i); if (!w.getBlockState(u).getCollisionShape(w, u).isEmpty()) return false; }
        return true;
    }

    private Vec3d ahead(double yaw) { double a = Math.toRadians(yaw); return new Vec3d(-Math.sin(a), 0, Math.cos(a)); }

    /** One tick; the player may walk meanwhile, the vehicle follows. */
    void tick(Vec3d player, double volume) {
        t++;
        if (house) {
            if (t == 1) RideSound.once("rumble", at, volume * 1.6, 1);
            if (t == DOOR) RideSound.once("door", at, volume * 1.1, 1);
            if (t == sink) RideSound.once("rumble", at, volume * 1.4, 0.9);
        }
        if (here) return;
        // it stops before the player; when it is that near already it stays
        Vec3d way = player.subtract(at);
        double far = way.length();
        end = far > stop + 0.4 ? player.subtract(way.multiply(stop / far)) : at;
        if (end == at) { here = true; speed = 0; return; }
        Vec3d now = pos(1);
        speed = now.distanceTo(lastPos);
        travelled += speed;
        lastPos = now;
        if (drive(1) >= 1) here = true;
    }

    boolean done() { return here && (!house || t > sink + END - SINK); }
    /** Somebody still gets in: the door stays open. */
    void hold() { if (t <= sink - 14) sink = Math.max(sink, t + 15); }
    double speed() { return speed; }
    double travelled(double td) { return travelled - speed * (1 - td); }
    boolean lost(Vec3d player) { return player.squaredDistanceTo(at) > 24 * 24; }
    boolean dusty() { return house && (t < RISE || t > sink && t < sink + END - SINK - 3); }
    /** The door is up far enough and the engine runs. */
    boolean rolls() { return !house || t > OUT - 6; }

    private double drive(double td) { return Fx.clamp((t - 1 + td - (house ? OUT : 0)) / long1); }

    private Vec3d curve(double k) {
        double far = at.distanceTo(end);
        Vec3d a = at.add(ahead(yaw).multiply(far * (house ? 0.55 : 0.25))), way = end.subtract(at), b = end.subtract(far < 0.1 ? Vec3d.ZERO : way.normalize().multiply(far * 0.25));
        double q = 1 - k;
        return at.multiply(q * q * q).add(a.multiply(3 * q * q * k)).add(b.multiply(3 * q * k * k)).add(end.multiply(k * k * k));
    }
    private static double soft(double k) { return k * k * (3 - 2 * k); }

    Vec3d pos(double td) { return curve(soft(drive(td))); }
    /** Where the front points. */
    double yaw(double td) {
        double k = soft(drive(td));
        Vec3d d = curve(Math.min(1, k + 0.02)).subtract(curve(Math.max(0, k - 0.02)));
        return k < 0.002 || d.horizontalLengthSquared() < 1e-6 ? k > 0.5 ? last : yaw : (last = Math.toDegrees(Math.atan2(-d.x, d.z)));
    }
    private double last;
    double brake(double td) { return drive(td) > 0.62 ? 1 : 0; }
    /** It leans on its stand: before it starts and when it has stopped. */
    double rest(double td) { double k = drive(td); return 1 - soft(Fx.clamp(k / 0.15)) + soft(Fx.clamp((k - 0.8) / 0.2)); }
    /** The nose goes down while it brakes. */
    double dive(double td) { return 0.05 * Math.sin(Math.PI * Fx.clamp((drive(td) - 0.62) / 0.38)); }

    private double up(double td) {
        double v = t - 1 + td;
        return v < RISE ? 1 - Math.pow(1 - v / RISE, 3) : v > sink ? 1 - Math.pow(Fx.clamp((v - sink) / (END - SINK - 2.0)), 2) : 1;
    }
    private double open(double td) {
        double v = t - 1 + td;
        return v > sink - 14 ? 1 - soft(Fx.clamp((v - sink + 14) / 11.0)) : soft(Fx.clamp((v - DOOR) / 13.0));
    }

    void draw(Render3D.Ctx c, double td, int color) {
        if (!house || t > sink + END - SINK) return;
        double up = up(td), open = open(td), shake = up > 0.02 && up < 0.98 ? 0.012 * Math.sin(t * 2.4 + td * 2.4) : 0;
        int light = Fx.light(at.add(0, 1.5, 0)), inside = Math.max(light & 0xFFFF, (int) (15 * open) << 4) | light & 0xFFFF0000;
        c.matrices.push();
        c.matrices.translate(at.x - c.camera.x + shake, at.y - c.camera.y - HIGH * (1 - up) - 0.005, at.z - c.camera.z);
        c.matrices.multiply(new Quaternionf().rotationY((float) Math.toRadians(180 - yaw)));
        c.matrices.scale((float) SIZE, (float) SIZE, (float) SIZE);
        HOUSE.draw(c.matrices, c.buffer(Fx.solid()), inside, color, 255);
        for (int i = 0; i < 12; i++) {
            double y = i * 2 + open * 24;
            if (y > 23) break;
            c.matrices.push();
            c.matrices.translate(0, y, -21.2);
            (i == 0 ? LAST : SLAT).draw(c.matrices, c.buffer(Fx.solid()), light, color, 255);
            c.matrices.pop();
        }
        c.matrices.push();
        c.matrices.translate(0, 0, -22.9);
        NEON.draw(c.matrices, c.buffer(Fx.solid()), Fx.FULL, color, 255);
        c.matrices.translate(0, 27.4, 22.9);
        if (open > 0.05) LIGHTS.draw(c.matrices, c.buffer(Fx.solid()), Fx.FULL, color, 255);
        c.matrices.pop();
        c.matrices.pop();
        // light: along the crack in the ground, around the door and out of it
        Vec3d f = ahead(yaw), s = new Vec3d(f.z, 0, -f.x), g = at.add(0, 0.03, 0);
        double crack = up < 1 ? 1 - Math.abs(up * 2 - 1) * 0.6 : 0.18;
        int line = ColorUtil.withAlpha(color, (int) (230 * crack));
        Lines3D.path(c, new Vec3d[]{g.add(s.multiply(1.82)).add(f.multiply(2.36)), g.add(s.multiply(-1.82)).add(f.multiply(2.36)), g.add(s.multiply(-1.82)).add(f.multiply(-2.36)), g.add(s.multiply(1.82)).add(f.multiply(-2.36))}, 0.02, 0.22, true, i -> line);
        if (up < 0.9) return;
        double dark = 1 - 0.6 * c.daylight;
        for (int q = -1; q <= 1; q += 2) { Vec3d l = at.add(s.multiply(1.5 * q)).add(f.multiply(2.34)).add(0, 2.6, 0); Render3D.glowDot(c, l.x, l.y, l.z, 0.45, ColorUtil.withAlpha(color, (int) (150 * dark))); }
        if (open > 0.05) {
            Vec3d a = g.add(s.multiply(1.3)).add(f.multiply(2.2)), b = g.add(s.multiply(-1.3)).add(f.multiply(2.2)), d = g.add(s.multiply(-2.2)).add(f.multiply(5.4)), e = g.add(s.multiply(2.2)).add(f.multiply(5.4));
            int near = ColorUtil.withAlpha(0xFFFFF2D8, (int) (120 * open * dark)), none = 0x00FFF2D8;
            Render3D.quad(c, Render3D.GLOW, a, b, d, e, near, near, none, none);
        }
    }

    /** Points on the ground around the walls, for dust. */
    Vec3d edge(java.util.Random r) {
        Vec3d f = ahead(yaw), s = new Vec3d(f.z, 0, -f.x);
        boolean along = r.nextBoolean();
        double q = r.nextBoolean() ? 1 : -1, u = r.nextDouble() * 2 - 1;
        return at.add(s.multiply(along ? 1.85 * q : 1.85 * u)).add(f.multiply(along ? 2.4 * u : 2.4 * q)).add(0, 0.05, 0);
    }
}
