package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;

import static pl.krs.visuals.effect.DancePose.*;
import static pl.krs.visuals.effect.Vehicles.*;

/**
 * How the figure gets into a vehicle of {@link Ride} that has stopped before it: runs round to the side, opens the door and sits down, jumps over the side of the open car,
 * swings a leg over a saddle or hops onto a board. Then both of them roll to where the player really stands. Only the figure moves, the player never does.
 */
final class Boarding {
    /** How far from the player the front of a vehicle stops. */
    static final double GAP = 0.6;

    private final int kind, side;
    private final Vec3d spot;
    private final double yaw, walk, mount, roll, long1, wide;
    private double t, before, pace = 1, face, faced, steps, stepped;
    private Vec3d last;

    private Boarding(int kind, int side, Vec3d spot, double yaw, Vec3d player, double face, double wide, double long1) {
        this.kind = kind; this.side = side; this.spot = spot; this.yaw = yaw; this.wide = wide; this.long1 = long1;
        this.face = faced = face;
        last = player;
        double far = 0;
        if (side != 0) for (int i = 0; i < 10; i++) far += path(player, i / 10.0).distanceTo(path(player, (i + 1) / 10.0));
        walk = side == 0 ? 2 : MathHelper.clamp(far / 0.23, 4, 18);
        mount = side == 0 ? 10 : kind == COUPE ? 9 : kind == CAR ? 9 : 7;
        roll = MathHelper.clamp(spot.distanceTo(player) / 0.17, 6, 18);
    }

    /** Null when nobody can get in from here. */
    static Boarding start(int kind, Vec3d spot, double yaw, Vec3d player, double face, double wide, double long1) {
        double far = spot.distanceTo(player);
        if (far > 6 || Math.abs(spot.y - player.y) > 0.6) return null;
        boolean hops = kind == BOARD || kind == SNOW || kind == HOVER || kind == UNI;
        Vec3d s = right(yaw), f = ahead(yaw);
        int near = player.subtract(spot).dotProduct(s) > 0.15 ? 1 : -1; // from the front to the driver's side
        for (int side : hops ? new int[0] : new int[]{near, -near}) {
            Vec3d door = spot.add(s.multiply(side * (wide + 0.42)));
            if (empty(door) && empty(door.add(f.multiply(long1 * 0.6))) && empty(door.add(f.multiply(long1 + 0.2)))) return new Boarding(kind, side, spot, yaw, player, face, wide, long1);
        }
        return kind == COUPE ? null : new Boarding(kind, 0, spot, yaw, player, face, wide, long1);
    }

    private static boolean empty(Vec3d p) {
        var w = MinecraftClient.getInstance().world;
        for (double y : new double[]{0.3, 1.3}) { BlockPos b = BlockPos.ofFloored(p.x, p.y + y, p.z); if (!w.getBlockState(b).getCollisionShape(w, b).isEmpty()) return false; }
        return true;
    }
    static Vec3d ahead(double yaw) { double a = Math.toRadians(yaw); return new Vec3d(-Math.sin(a), 0, Math.cos(a)); }
    private static Vec3d right(double yaw) { double a = Math.toRadians(yaw); return new Vec3d(-Math.cos(a), 0, -Math.sin(a)); }
    private static double soft(double k) { k = Fx.clamp(k); return k * k * (3 - 2 * k); }

    void tick(Vec3d player) {
        // whoever walks off meanwhile is not kept waiting
        pace += ((player.squaredDistanceTo(last) > 0.0009 ? 2.4 : 1) - pace) * 0.4;
        last = player;
        before = t;
        t += pace;
        faced = face;
        stepped = steps;
        double want = yaw;
        if (side != 0 && t < walk) {
            Vec3d d = path(player, Math.min(1, t / walk + 0.06)).subtract(path(player, Math.max(0, t / walk - 0.06)));
            steps += path(player, soft2(t / walk)).distanceTo(path(player, soft2(before / walk)));
            if (d.horizontalLengthSquared() > 1e-5) want = Math.toDegrees(Math.atan2(-d.x, d.z));
        }
        double by = MathHelper.wrapDegrees(want - face);
        face += side == 0 ? by * Fx.clamp((t - walk) / mount) : by * 0.42;
    }

    private double time(double td) { return before + (t - before) * td; }
    /** Runs at once and slows down only at the end. */
    private static double soft2(double k) { k = Fx.clamp(k); return k < 0.75 ? k * 1.12 : 0.84 + 0.16 * Fx.out((k - 0.75) / 0.25); }

    /** The way round the corner to the side of the vehicle. */
    private Vec3d path(Vec3d from, double k) {
        Vec3d s = right(yaw).multiply(side), f = ahead(yaw), to = spot.add(s.multiply(wide + 0.42)).add(f.multiply(kind == COUPE ? -0.05 : 0));
        double front = from.subtract(spot).dotProduct(f), q = 1 - k;
        // somebody who already stands beside it goes straight
        Vec3d corner = front > long1 * 0.7 ? spot.add(s.multiply(wide + 1.05)).add(f.multiply(long1 + GAP)) : from.lerp(to, 0.5);
        return from.multiply(q * q).add(corner.multiply(2 * q * k)).add(to.multiply(k * k));
    }

    boolean done() { return t >= walk + mount + roll; }
    /** The rider sits, 0-1. */
    double seated(double td) { return Fx.clamp((time(td) - walk) / mount); }
    /** Things on the back are put away before the door is reached, so they never pass through the vehicle, 0-1. */
    double folds(double td) { return Fx.clamp((time(td) - walk + 6) / (6 + mount * 0.25)); }
    /** The way back to the player, 0-1. */
    double rolls(double td) { return Fx.clamp((time(td) - walk - mount) / roll); }
    /** Where the vehicle is. */
    Vec3d vehicle(Vec3d player, double td) { double k = rolls(td); return spot.lerp(player, k * k * (2 - k) * 0.6 + soft(k) * 0.4); }
    double heading(Vec3d player) { Vec3d d = player.subtract(spot); return d.horizontalLength() < 0.5 ? yaw : Math.toDegrees(Math.atan2(-d.x, d.z)); }
    /** The turn of the figure's body for the game. */
    double face() { return face; }
    /** The door: how far open, and on which side by its sign. */
    double door(double td) {
        double v = time(td);
        return kind != COUPE || side == 0 ? 0 : side * soft((v - walk + 6) / 6) * (1 - soft((v - walk - mount + 1) / 6));
    }
    /** The knock of the door in this tick. */
    boolean shuts() { double at = walk + mount + 4; return kind == COUPE && before < at && t >= at; }

    private Vec3d beside = Vec3d.ZERO;
    Vec3d aside() { return beside; }

    private static final DancePose own = new DancePose();

    /**
     * The figure in the world. seat is where it sits at the end, sits the pose there; bodyYaw and feet are what the game draws it with.
     * Returns the movement in the figure's own space and leaves the pose in sits.
     */
    Matrix4f figure(Vec3d player, double bodyYaw, Matrix4f seat, DancePose sits, double td) {
        double v = time(td), u = seated(td);
        Vec3d from = side == 0 ? player : path(player, soft2(v / walk));
        float turn = (float) Math.toRadians(180 - MathHelper.lerpAngleDegrees((float) td, (float) faced, (float) face));
        Quaternionf stand = new Quaternionf().rotationY(turn), sit = new Quaternionf().setFromNormalized(seat);
        Vector3f end = seat.getTranslation(new Vector3f());
        // a low roof: first down, then in; everything else: up and over
        double low = kind == COUPE ? soft(u * 1.7) : soft(u), in = kind == COUPE ? soft(u * 1.5 - 0.5) : soft(u);
        double hop = kind == COUPE ? 0 : (side == 0 ? 0.75 : kind == CAR ? 0.95 : kind == SCOOTER ? 0.14 : kind == TRIKE ? 0.40 : 0.52) * 4 * u * (1 - u);
        Vector3f at = new Vector3f((float) (from.x - player.x + (end.x - from.x + player.x) * in), (float) (from.y - player.y + (end.y - from.y + player.y) * low + hop), (float) (from.z - player.z + (end.z - from.z + player.z) * in));
        beside = new Vec3d(at.x, 0, at.z);
        Matrix4f world = new Matrix4f().translation(at).rotate(stand.slerp(sit, (float) in));

        DancePose q = own;
        q.clear();
        double run = side == 0 ? 0 : Math.min(1, v / 2) * (1 - Fx.clamp((v - walk + 2) / 3)), swing = Math.sin((stepped + (steps - stepped) * td) * 4.3), squat = side == 0 ? soft(v / walk) * (1 - soft(u * 4)) : 0;
        for (int i = 0; i < 2; i++) {
            int w = i == 0 ? 1 : -1, a = i == 0 ? RIGHT_ARM : LEFT_ARM, l = i == 0 ? RIGHT_LEG : LEFT_LEG;
            q.set(a, -0.95 * w * swing * run + 0.6 * squat, 0, w * 0.10);
            q.set(l, 1.05 * w * swing * run, 0, 0);
        }
        double air = bell(u);
        if (kind == COUPE) { // a hand at the door
            double reach = soft((v - walk + 6) / 4) * (1 - soft(u * 2.5));
            int a = side > 0 ? LEFT_ARM : RIGHT_ARM;
            q.pitch[a] += (float) ((-1.5 - q.pitch[a]) * reach);
        } else if (side == 0) for (int i = 0; i < 2; i++) { int w = i == 0 ? 1 : -1; q.roll[i == 0 ? RIGHT_ARM : LEFT_ARM] += (float) (w * 1.3 * air); q.pitch[i == 0 ? RIGHT_LEG : LEFT_LEG] -= (float) (0.8 * air); }
        else { // the hand nearer to the vehicle holds on, the leg on that side goes over first
            int a = side > 0 ? LEFT_ARM : RIGHT_ARM, b = side > 0 ? RIGHT_ARM : LEFT_ARM, l = side > 0 ? LEFT_LEG : RIGHT_LEG;
            q.pitch[a] -= (float) (0.5 * air); q.roll[a] -= (float) (side * 0.7 * air);
            q.roll[b] += (float) (side * 1.5 * air);
            q.roll[l] -= (float) (side * (kind == CAR || kind == SCOOTER ? 0.5 : 1.25) * air);
            if (kind == CAR) { q.pitch[LEFT_LEG] -= (float) (1.3 * air); q.pitch[RIGHT_LEG] -= (float) (1.3 * air); }
        }
        float k = (float) soft(kind == COUPE ? u * 1.6 : u * 1.5 - 0.4);
        q.mix(sits, k);
        sits.copy(q);
        Matrix4f game = new Matrix4f().rotationY((float) Math.toRadians(180 - bodyYaw));
        return game.invert().mul(world);
    }
    private static double bell(double k) { return Math.sin(Math.PI * Fx.clamp(k)); }
    /** How much the limbs are led by it. */
    double how(double td) { return Fx.clamp(time(td) / 3); }
}
