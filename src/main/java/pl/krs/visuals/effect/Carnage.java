package pl.krs.visuals.effect;

import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import pl.krs.visuals.effect.Fatality.Show;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;

import static pl.krs.visuals.effect.Figure.BODY;
import static pl.krs.visuals.effect.Figure.HEAD;
import static pl.krs.visuals.effect.Figure.LEFT_ARM;
import static pl.krs.visuals.effect.Figure.LEFT_LEG;
import static pl.krs.visuals.effect.Figure.PIXEL;
import static pl.krs.visuals.effect.Figure.RIGHT_ARM;
import static pl.krs.visuals.effect.Figure.RIGHT_LEG;

/** Four heavy execution machines and monsters, drawn from carved blocks around the victim's stand-in. */
final class Carnage extends Finishers {
    private static final HatModel STONE_FIST = stoneFist();
    private static final HatModel ROLLER = roller();
    private static final HatModel TENTACLE = tentacle();
    private static final HatModel GUILLOTINE_POST = post();
    private static final HatModel GUILLOTINE_BEAM = beam();
    private static final HatModel GUILLOTINE_STOCK = stock();
    private static final HatModel GUILLOTINE_BLADE = guillotineBlade();
    private static final int[] LIMBS = {RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG};
    private static final double[] JOINT_X = {5, -5, 2, -2}, JOINT_Y = {22, 22, 12, 12};
    private static final double[] RIP = {1.25, 1.47, 1.69, 1.91};

    Carnage(Fatality f) { super(f); }

    @Override
    void play(Render3D.Ctx c, Show s, double t, double k) {
        double was = s.before;
        double[] m = switch (s.kind) {
            case "Giant fist" -> new double[]{1.34, 0.38, 0.24};
            case "Meat grinder" -> new double[]{1.12, 0.48, 0.28};
            case "Kraken" -> new double[]{1.16, 0.65, 0.3};
            case "Guillotine" -> new double[]{1.22, 0.4, 0.22};
            default -> null;
        };
        if (m == null) { super.play(c, s, t, k); return; }
        t = slow(t, m);
        s.before = slow(was, m);
        switch (s.kind) {
            case "Giant fist" -> giantFist(c, s, t, k);
            case "Meat grinder" -> grinder(c, s, t, k);
            case "Kraken" -> kraken(c, s, t, k);
            case "Guillotine" -> guillotine(c, s, t, k);
            default -> super.play(c, s, t, k);
        }
        s.before = was;
    }

    private static Matrix4f at(double x, double y, double z) {
        return new Matrix4f().translate((float) x, (float) y, (float) z);
    }

    /** The stone hand closes at the waist, carries its prize high, then returns to the earth. */
    private void giantFist(Render3D.Ctx c, Show s, double t, double k) {
        double rise = Fx.out(Fx.part(t, 0.15, 0.55)), lift = 3 * Fatality.smooth(Fx.part(t, 0.78, 1.15));
        double squeeze = Fx.in(Fx.part(t, 1.34, 1.7)), burst = 1.78;
        double slam = Fx.in(Fx.part(t, 2.22, 2.48)), sink = Fx.in(Fx.part(t, 2.72, 3.15));
        Vec3d palm = s.feet.add(0, -1.42 + 1.52 * rise + lift * (1 - slam) - 0.65 * slam - 1.5 * sink, 0);
        double size = 0.078 * k * Fx.pop(rise) * (1 - 0.14 * squeeze);
        if (size > 0 && sink < 1) {
            Fx.model(c, STONE_FIST, palm, Fx.facing(s.yaw - 14).rotateZ(rad(-3 + 6 * squeeze)), size, s.light, 0, 255);
            if (squeeze > 0 && t < burst) Render3D.glowDot(c, palm.x, palm.y + 0.5, palm.z, 0.65 * squeeze, f.col(t, 0.16 * squeeze));
        }
        f.pool(c, s, t, k, 32, 1.42);
        if (Fatality.at(s, t, 0.15)) {
            f.sound(s, SoundEvents.BLOCK_ANVIL_PLACE, 0.75, 0.5);
            f.dust(s, 24, 4.2, 0x655D6C);
            f.chips(s.feet, new Vec3d(0, 1, 0), 34, 3.5, 0.11, 0x514A60);
        }
        if (Fatality.at(s, t, 0.62)) f.sound(s, SoundEvents.BLOCK_CHAIN_PLACE, 0.9, 0.45);
        if (Fatality.at(s, t, 1.46)) {
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 0.75, 0.55);
            f.splash(s.feet.add(0, lift + 1.05, 0), new Vec3d(0, 0.6, 0), 24, 2.1);
        }
        if (!mob(c, s, t, burst)) {
            Figure v = s.figure;
            double alive = t < burst ? 1 : 0, jerk = squeeze * Math.sin(t * 72) * alive;
            v.pose = at(jerk * 0.65, 0, 0);
            v.tiltX[HEAD] = (float) (-24 * squeeze + 8 * jerk);
            // the arms are pressed out above the fingers and beat on them
            double held = Fatality.smooth(Fx.part(t, 0.3, 0.6)) * alive, beat = Math.sin(t * 19) * held * (1 - squeeze);
            v.tiltX[RIGHT_ARM] = (float) (22 * held + 16 * beat + 28 * jerk);
            v.tiltX[LEFT_ARM] = (float) (22 * held - 16 * beat - 25 * jerk);
            v.tiltZ[RIGHT_ARM] = (float) (82 * held + 30 * squeeze + 9 * jerk);
            v.tiltZ[LEFT_ARM] = (float) (-82 * held - 30 * squeeze - 9 * jerk);
            v.tiltX[RIGHT_LEG] = (float) (18 * Math.sin(t * 15) * alive);
            v.tiltX[LEFT_LEG] = (float) (-18 * Math.sin(t * 14) * alive);
            if (t < burst) v.draw(c, s.feet.add(0, lift, 0), 1, s.light, (q, m) -> {
                double waist = Math.max(0, 1 - Math.abs(q.y - 18) / 9);
                m.x = (float) (-q.x * 0.42 * squeeze * waist);
                m.z = (float) (-q.z * 0.38 * squeeze * waist);
                m.y = (float) ((18 - q.y) * 0.12 * squeeze * waist);
            });
            if (Fatality.at(s, t, burst)) {
                Vec3d centre = s.feet.add(0, lift + 1.05, 0);
                tear(s, centre, new Vec3d(0, 0.8, 0), 130, 4.5);
                f.chips(centre, new Vec3d(0, 0.7, 0), 36, 3.5, 0.07, BONE);
                v.tall = 0.6f;
                f.shatter(s, centre.subtract(0, 0.8, 0), 3.4, 1.1, 1.1, 0xFFFFFF);
            }
        }
        if (Fatality.at(s, t, 2.48)) {
            f.sound(s, SoundEvents.BLOCK_ANVIL_LAND, 1, 0.45);
            f.dust(s, 34, 6.2, 0x77717C);
            f.chips(s.feet.add(0, 0.15, 0), new Vec3d(0, 0.8, 0), 52, 5, 0.13, 0x514A60);
        }
        Fx.shockwave(c, s.feet, 5.2 * k, (t - 2.48) / 0.72, 0.85 * k, q -> f.col(q / 1000.0, 0.9));
    }

    /** Counter-rotating steel drums take the figure a tile at a time; the head is the last thing out. */
    private void grinder(Render3D.Ctx c, Show s, double t, double k) {
        double rise = Fx.pop(Fx.part(t, 0.12, 0.55)), sink = Fx.in(Fx.part(t, 2.68, 3.12));
        Vec3d side = right(s.yaw), front = front(s.yaw);
        double centreY = -0.75 + 1.10 * rise - 1.05 * sink, rollerTop = 0.86 * k;
        if (rise > 0 && sink < 1) for (int h = -1; h <= 1; h += 2) {
            Vec3d at = s.feet.add(side.multiply(h * 0.62 * k)).add(0, centreY, 0);
            Quaternionf turn = Fx.facing(s.yaw).rotateZ((float) (h * t * 12));
            Fx.model(c, ROLLER, at, turn, 0.078 * k * Math.min(1, rise), s.light, 0, 255);
        }
        if (Fatality.at(s, t, 0.12)) {
            f.sound(s, SoundEvents.BLOCK_ANVIL_PLACE, 0.8, 0.65);
            f.dust(s, 20, 3.8, 0x777B83);
        }
        if (t > 0.55 && t < 2.25 && every(s, t, 5)) f.sound(s, SoundEvents.BLOCK_GRINDSTONE_USE, 0.55, 0.65 + 0.5 * Fx.part(t, 1, 2.1));
        double feed = 33 * Fatality.smooth(Fx.part(t, 0.95, 2.12));
        if (feed > 0 && feed < 32 && every(s, t, 42)) {
            Vec3d spray = s.feet.add(0, rollerTop * 0.7, 0).add(side.multiply((Math.random() - 0.5) * 0.3));
            f.splash(spray, new Vec3d(0, 1.8, 0).add(front.multiply(0.35)), 5, 3.1);
            if (every(s, t, 12)) f.chips(spray, new Vec3d(0, 1, 0), 2, 2.2, 0.045, BONE);
        }
        f.pool(c, s, t, k, 30, 1.0);
        if (!mob(c, s, t, 1.72)) {
            Figure v = s.figure;
            double stand = Fatality.smooth(Fx.part(t, 0.55, 0.78)), alive = feed < 29 ? 1 : 0;
            Vec3d feet = s.feet.add(0, rollerTop * stand - feed * PIXEL, 0);
            v.pose = at(0, 0, 0);
            v.tiltZ[BODY] = (float) (Math.sin(t * 39) * 4 * alive);
            v.tiltX[HEAD] = (float) (25 * alive + Math.sin(t * 31) * 8 * alive);
            v.tiltX[RIGHT_ARM] = (float) ((118 + Math.sin(t * 34) * 35) * alive);
            v.tiltX[LEFT_ARM] = (float) ((112 + Math.sin(t * 37 + 1) * 35) * alive);
            v.tiltZ[RIGHT_ARM] = (float) (32 * alive);
            v.tiltZ[LEFT_ARM] = (float) (-32 * alive);
            v.tiltX[RIGHT_LEG] = (float) (12 * Math.sin(t * 28) * alive);
            v.tiltX[LEFT_LEG] = (float) (-12 * Math.sin(t * 26) * alive);
            if (feed < 32 && t < 2.2) v.draw(c, feet, 1, s.light, (q, m) -> { if (q.y < feed) m.k = 0; });
            if (feed > 0 && feed < 31) {
                double cutY = Math.max(0, feed - 0.15);
                block(c, s, feet, s.yaw, v.pose, -4, cutY, -2, 4, cutY + 0.3, 2, red(0.8));
            }
            grinderHead(c, s, t, front);
        }
        if (Fatality.at(s, t, 2.18)) {
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 0.9, 1.5);
            f.splash(s.feet.add(0, 0.3, 0), new Vec3d(0, 1.4, 0), 45, 3.4);
        }
        if (Fatality.at(s, t, 2.68)) f.sound(s, SoundEvents.BLOCK_CHAIN_PLACE, 0.65, 0.5);
    }

    private void grinderHead(Render3D.Ctx c, Show s, double t, Vec3d front) {
        double u = t - 2.18;
        if (u < 0 || t > 3.16) return;
        Figure v = s.figure;
        double ground = s.feet.y - 24 * PIXEL, start = ground + 0.12;
        double land = (4.8 + Math.sqrt(4.8 * 4.8 + 36 * (start - ground))) / 18;
        double flight = Math.min(u, land), after = Math.max(0, u - land);
        double y = u < land ? start + 4.8 * u - 9 * u * u : ground + Math.abs(Math.sin(after * 13)) * 0.16 * Math.exp(-after * 6);
        double far = 2.1 * flight + 0.8 * Fx.out(after * 2);
        Vec3d base = new Vec3d(s.feet.x + front.x * far, y, s.feet.z + front.z * far);
        Matrix4f keep = v.pose;
        v.shift[HEAD][1] = 0;
        v.pose = at(0, 28, 0).rotateX(rad(-flight * 540 - after * 110)).translate(0, -28, 0);
        v.draw(c, base, 1, s.light, only(p -> p == HEAD));
        v.pose = keep;
        if (Fatality.at(s, t, 2.18 + land)) {
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_FALL, 0.65, 0.8);
            f.splash(base.add(0, 24 * PIXEL, 0), new Vec3d(0, 0.5, 0), 18, 1.5);
        }
    }

    /** Six arms from a black pool pull in four directions, then take what remains down with them. */
    private void kraken(Render3D.Ctx c, Show s, double t, double k) {
        double grow = Fx.out(Fx.part(t, 0.08, 0.55)), close = Fx.in(Fx.part(t, 2.72, 3.14));
        double radius = 1.55 * k * grow * (1 - close);
        if (radius > 0.02) {
            Render3D.ring(c, Render3D.QUADS, s.feet.x, s.feet.y + 0.025, s.feet.z, 0, radius, 48, q -> 0xF0080612);
            for (int j = 0; j < 3; j++) {
                double r = radius * (0.42 + j * 0.24), phase = t * (j % 2 == 0 ? 0.8 : -0.65);
                int ring = j;
                Render3D.glowRing(c, s.feet.x, s.feet.y + 0.035 + j * 0.006, s.feet.z, r, 0.018, 0.1, 48, q -> f.col(q / 700.0 + phase + ring * 0.2, 0.32 * (1 - close)));
            }
        }
        if (Fatality.at(s, t, 0.08)) f.sound(s, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.35, 0.5);
        double strain = Fatality.smooth(Fx.part(t, 0.88, 1.18)), lift = 48 * strain;
        double drag = (lift + 48) * Fx.in(Fx.part(t, 2.27, 2.76));
        Figure v = s.figure;
        Matrix4f pose = at(0, lift - drag, 0);
        if (v != null) {
            v.pose = pose;
            v.tiltX[HEAD] = (float) (22 * strain + Math.sin(t * 27) * 9 * strain);
            v.tiltZ[BODY] = (float) (Math.sin(t * 18) * 5 * strain);
            for (int i = 0; i < 4; i++) {
                double side = i % 2 == 0 ? 1 : -1, spread = (i < 2 ? 72 : 48) * strain;
                v.tiltZ[LIMBS[i]] = (float) (side * spread);
                v.tiltX[LIMBS[i]] = (float) (Math.sin(t * 31 + i) * 18 * strain);
            }
        }
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI * 2 / 6 + 0.18;
            Vec3d outward = new Vec3d(Math.cos(a), 0, Math.sin(a));
            Vec3d base = s.feet.add(outward.multiply(1.35 * k)).add(0, 0.02, 0);
            Vec3d target;
            if (i < 4) {
                target = v == null ? s.feet.add(0, (JOINT_Y[i] + lift) * PIXEL, 0) : world(s.feet, s.yaw, pose, JOINT_X[i], JOINT_Y[i], 0);
                double b = t - RIP[i];
                Vec3d joint = target;
                if (Fatality.at(s, t, RIP[i])) {
                    tear(s, joint, outward.add(0, 0.6, 0), 58, 3.6);
                    f.chips(joint, new Vec3d(0, 0.5, 0), 8, 2.4, 0.05, BONE);
                }
                if (b > 0) target = target.add(outward.multiply((16 + 34 * Fx.out(b / 0.75)) * PIXEL)).add(0, Math.sin(Math.min(1, b) * Math.PI) * 0.45, 0);
                if (b > 0 && t < 2.65 && every(s, t, 28)) f.splash(joint, outward.add(0, 0.4, 0), 3, 1.3);
                if (v != null && b > 0 && t < 2.7) {
                    Vec3d offset = world(Vec3d.ZERO, s.yaw, null, JOINT_X[i], JOINT_Y[i], 0);
                    int part = LIMBS[i];
                    v.pose = null;
                    v.draw(c, target.subtract(offset), 1, s.light, only(p -> p == part));
                    v.pose = pose;
                }
            } else {
                double y = i == 4 ? 18 : 27 + 7 * Math.sin(t * 2.4);
                target = v == null ? s.feet.add(0, (y + lift) * PIXEL, 0) : world(s.feet, s.yaw, pose, 0, y, 0);
                if (i == 5) target = target.add(outward.multiply(0.7));
            }
            tentacle(c, s, t, k, i, base, target, grow, close);
        }
        f.pool(c, s, t, k, 28, 1.25);
        if (v == null) mob(c, s, t, 1.8);
        else if (t < 2.82) v.draw(c, s.feet, 1, s.light, only(p -> p == HEAD || p == BODY
                || p == RIGHT_ARM && t < RIP[0] || p == LEFT_ARM && t < RIP[1]
                || p == RIGHT_LEG && t < RIP[2] || p == LEFT_LEG && t < RIP[3]));
        if (Fatality.at(s, t, 2.72)) {
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 0.85, 0.4);
            f.splash(s.feet.add(0, 0.15, 0), new Vec3d(0, 0.7, 0), 55, 2.4);
            f.dust(s, 18, 2.5, 0x271B35);
        }
    }

    /** A tapered chain of carved segments along a whipping quadratic curve. */
    private void tentacle(Render3D.Ctx c, Show s, double t, double k, int index, Vec3d base, Vec3d tip, double grow, double close) {
        if (grow <= 0.01 || close >= 0.99) return;
        Vec3d bend = base.lerp(tip, 0.48).add(0, 0.65 + 0.2 * Math.sin(t * 3 + index), 0);
        double loose = 1 - Fatality.smooth(Fx.part(t, 0.62, 1.02));
        double a = index * Math.PI * 2 / 6 + 0.18;
        Vec3d across = new Vec3d(Math.cos(a + Math.PI / 2), 0, Math.sin(a + Math.PI / 2));
        // short overlapping pieces, each as long as the way to the next, so the skin stays closed when it stretches
        final int n = 15;
        Vec3d last = null;
        for (int j = 0; j <= n; j++) {
            double u = j / (double) n, w = 1 - u;
            Vec3d p = base.multiply(w * w).add(bend.multiply(2 * w * u)).add(tip.multiply(u * u));
            p = p.add(across.multiply(Math.sin(Math.PI * u) * loose * 0.65 * Math.sin(t * 17 + index + u * 4)));
            p = base.lerp(p, grow * (1 - close));
            if (last != null) {
                Vec3d d = p.subtract(last);
                double len = d.length(), size = 0.050 * k * (1 - 0.72 * u) * Math.min(1, grow) * (1 - 0.35 * close);
                if (len > 1e-4) {
                    c.matrices.push();
                    c.matrices.translate(last.x - c.camera.x, last.y - c.camera.y, last.z - c.camera.z);
                    // the cups look inwards, at the prey
                    c.matrices.multiply(new Quaternionf().rotationTo(0, 1, 0, (float) (d.x / len), (float) (d.y / len), (float) (d.z / len)).rotateY((float) (-a + Math.PI / 2)));
                    c.matrices.scale((float) size, (float) (len / 12 * 1.12), (float) size);
                    TENTACLE.draw(c.matrices, c.buffer(Fx.solid()), s.light, f.accent(), 255);
                    c.matrices.pop();
                }
            }
            last = p;
        }
    }

    /** A wooden frame, a breath of stillness, one diagonal steel edge and a head rolling towards the viewer. */
    private void guillotine(Render3D.Ctx c, Show s, double t, double k) {
        double rise = Fx.pop(Fx.part(t, 0.1, 0.55)), down = Fx.in(Fx.part(t, 1.22, 1.52));
        double kneel = Fatality.smooth(Fx.part(t, 0.35, 0.85)), cut = 1.52;
        double fall = Fx.in(Fx.part(t, 1.88, 2.3));
        Vec3d front = front(s.yaw);
        guillotineFrame(c, s, t, k, rise, down);
        if (Fatality.at(s, t, 0.1)) {
            f.sound(s, SoundEvents.BLOCK_CHAIN_PLACE, 0.75, 0.55);
            f.dust(s, 16, 2.8, 0x795638);
        }
        if (Fatality.at(s, t, 1.22)) f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9, 0.45);
        f.pool(c, s, t, k, 26, cut);
        if (!mob(c, s, t, cut)) {
            Figure v = s.figure;
            kneel(v, kneel);
            v.pose = at(0, 2 * fall, -5 * fall).rotateX(rad(82 * fall));
            v.tiltX[HEAD] = (float) (24 * kneel * (1 - Fx.part(t, cut, cut + 0.1)));
            v.tiltX[RIGHT_ARM] = (float) (18 * kneel + 12 * Math.sin(t * 25) * (1 - fall));
            v.tiltX[LEFT_ARM] = (float) (22 * kneel - 12 * Math.sin(t * 27) * (1 - fall));
            v.tiltZ[RIGHT_ARM] = (float) (22 * fall);
            v.tiltZ[LEFT_ARM] = (float) (-22 * fall);
            if (t < cut) v.draw(c, s.feet, 1, s.light, null);
            else if (t < 3.14) {
                v.draw(c, s.feet, 1, s.light, only(p -> p != HEAD));
                block(c, s, s.feet, s.yaw, v.pose, -2.2, 15.7, -1.6, 2.2, 16.15, 1.6, red(0.75));
                Vec3d neck = world(s.feet, s.yaw, v.pose, 0, 16.2, 0);
                spurt(s, t, cut, neck, new Vec3d(0, 1, 0).add(front.multiply(0.2)), 1.5);
            }
            guillotineHead(c, s, t, front, cut);
        }
        if (Fatality.at(s, t, cut)) {
            Vec3d neck = s.feet.add(0, 16 * PIXEL, 0);
            tear(s, neck, new Vec3d(0, 1.2, 0), 90, 3.8);
            f.sound(s, SoundEvents.BLOCK_ANVIL_LAND, 0.75, 1.25);
            f.chips(neck, new Vec3d(0, 0.7, 0), 16, 2.5, 0.05, BONE);
        }
        if (Fatality.at(s, t, 2.38)) {
            f.sound(s, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.75, 0.75);
            f.chips(s.feet.add(0, 1.2, 0), new Vec3d(0, 0.6, 0), 42, 3.1, 0.11, 0x795638);
            f.dust(s, 16, 3.2, 0x795638);
        }
    }

    private void guillotineFrame(Render3D.Ctx c, Show s, double t, double k, double rise, double down) {
        if (rise <= 0) return;
        Vec3d side = right(s.yaw), front = front(s.yaw);
        double size = 0.06 * k * Math.min(1, rise);
        for (int h = -1; h <= 1; h += 2) {
            double collapse = Fx.in(Fx.part(t, 2.36 + (h + 1) * 0.04, 3.04));
            Vec3d at = s.feet.add(side.multiply(h * 0.78 * k)).add(front.multiply(0.16)).add(0, -2.8 * (1 - rise) - 0.25 * collapse, 0);
            Quaternionf q = Fx.facing(s.yaw).rotateZ(rad(h * 86 * collapse)).rotateX(rad(12 * collapse));
            Fx.model(c, GUILLOTINE_POST, at, q, size, s.light, 0, 255);
        }
        double beamFall = Fx.in(Fx.part(t, 2.42, 3.08));
        Vec3d beamAt = s.feet.add(front.multiply(0.16)).add(0, 2.65 * rise - 2.35 * beamFall, 0);
        Fx.model(c, GUILLOTINE_BEAM, beamAt, Fx.facing(s.yaw).rotateZ(rad(28 * beamFall)).rotateY(rad(18 * beamFall)), size, s.light, 0, 255);
        double stockFall = Fx.in(Fx.part(t, 2.34, 2.95));
        Vec3d stockAt = s.feet.add(front.multiply(0.08)).add(0, 0.84 * rise - 0.72 * stockFall, 0);
        Fx.model(c, GUILLOTINE_STOCK, stockAt, Fx.facing(s.yaw).rotateX(rad(48 * stockFall)), size, s.light, 0, 255);
        double bladeFall = Fx.in(Fx.part(t, 2.46, 3.1));
        double y = 1.88 - 1.06 * down - 2.4 * (1 - rise) - 0.72 * bladeFall;
        Vec3d bladeAt = s.feet.add(front.multiply(0.02)).add(0, y, 0);
        Quaternionf bladeTurn = Fx.facing(s.yaw).rotateZ(rad(-76 * bladeFall)).rotateX(rad(18 * bladeFall));
        Fx.model(c, GUILLOTINE_BLADE, bladeAt, bladeTurn, size, s.light, f.accent(), 255);
    }

    private void guillotineHead(Render3D.Ctx c, Show s, double t, Vec3d front, double cut) {
        double u = t - cut;
        if (u < 0 || t > 3.16) return;
        Figure v = s.figure;
        double ground = s.feet.y - 24 * PIXEL, start = s.feet.y - 8 * PIXEL;
        double land = (1.4 + Math.sqrt(1.4 * 1.4 + 36 * (start - ground))) / 18;
        double flight = Math.min(u, land), after = Math.max(0, u - land);
        double y = u < land ? start + 1.4 * u - 9 * u * u : ground + Math.abs(Math.sin(after * 14)) * 0.1 * Math.exp(-after * 7);
        double far = 2.4 * flight + Fx.out(after * 1.6);
        Vec3d base = new Vec3d(s.feet.x + front.x * far, y, s.feet.z + front.z * far);
        Matrix4f keep = v.pose;
        v.shift[HEAD][1] = 0;
        v.pose = at(0, 28, 0).rotateX(rad(-flight * 430 - after * 95)).translate(0, -28, 0);
        v.draw(c, base, 1, s.light, only(p -> p == HEAD));
        v.pose = keep;
        if (Fatality.at(s, t, cut + land)) {
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_FALL, 0.6, 0.65);
            f.splash(base.add(0, 24 * PIXEL, 0), new Vec3d(0, 0.45, 0), 20, 1.5);
        }
    }

    // ------------------------------------------------------------------ carved models

    /** An arm of rock whose fingers close around a waist: hollow inside, open at the top. */
    private static HatModel stoneFist() {
        return HatModel.solid(11, -44, 14, 10, (x, y, z) -> {
            double r = Math.hypot(x / 9.6, z / 7.8), inner = Math.hypot(x / 6.2, z / 4.4);
            float n = HatModel.noise(x + 19, y * 3 + z, 31), rough = HatModel.noise(x / 2 + 7, y / 2 + z, 77);
            boolean thumb = z < -4 && r > 0.8 && r < 1.22 && x > -5 && x < 10 && Math.abs(y - 8.5 - x * 0.35) < 1.9;
            boolean groove = false;
            if (y < -3) { // the arm, thinner at the wrist, broken by cracks
                double wide = y > -10 ? 0.56 + Math.abs(y + 6.5) * 0.02 : 0.60 + (-10 - y) * 0.006;
                if (r > wide + rough * 0.06) return 0;
            } else if (y < 1) { if (r > 0.86 + (y + 3) * 0.05) return 0; }
            else if (!thumb) {
                if (y > 12 || inner < 1) return 0;
                boolean front = z < 2;
                if (front) { // four fingers, one above the other, with knuckles
                    int row = (y - 1) % 3;
                    groove = row == 2 || Math.abs(Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x))) + 200, 45) - 22) < 3;
                    if (r > (groove ? 0.90 : 1.02)) return 0;
                } else if (r > 0.98 - (y > 9 ? 0.06 : 0)) return 0;
            }
            if (thumb && n > 0.25f) return HatModel.shade(0x8B7F9A, 0.8f + n * 0.3f);
            if (groove) return HatModel.shade(0x231D2C, 0.85f + n * 0.25f);
            // embers in the cracks of the arm
            if (y < -4 && Math.abs(rough - 0.5f) < 0.035f) return HatModel.shade(0xE0662A, 0.8f + n * 0.4f);
            if (n > 0.86f) return HatModel.shade(0x796E88, 0.85f + n * 0.2f);
            if (n < 0.15f) return HatModel.shade(0x30283E, 0.85f + n);
            return HatModel.shade(0x514A60, 0.76f + n * 0.38f);
        });
    }

    private static HatModel roller() {
        return HatModel.solid(8, -8, 8, 8, (x, y, z) -> {
            double r = Math.hypot(x, y), a = (Math.atan2(y, x) + Math.PI) / (Math.PI * 2);
            // hooked teeth, every second row half a tooth further
            double tooth = (a * 10 + (Math.floorDiv(z + 8, 4) & 1) * 0.5) % 1;
            boolean drum = r <= 5.6, teeth = Math.floorMod(z + 8, 4) < 3 && r <= 5.6 + 2.6 * (1 - tooth * 1.5);
            if (!drum && !teeth) return 0;
            float n = HatModel.noise(x + 12, y + z * 2, 43);
            if (Math.abs(z) == 8 && drum) return r < 1.8 ? HatModel.shade(0xC9A24A, 0.85f + n * 0.25f) : r < 4.4 && (int) (a * 12) % 2 == 0 ? HatModel.shade(0x23272E, 0.9f + n * 0.2f) : HatModel.shade(0x59616E, 0.85f + n * 0.25f);
            if (!drum) return r > 7 ? HatModel.shade(0xE9F0F6, 0.88f + n * 0.14f) : HatModel.shade(0xA2AEBC, 0.78f + n * 0.3f);
            return n > 0.84f ? HatModel.shade(0x7A2A2A, 0.8f + n * 0.2f) : HatModel.shade(0x474E5A, 0.75f + n * 0.4f);
        });
    }

    private static HatModel tentacle() {
        return HatModel.solid(6, 0, 12, 6, (x, y, z) -> {
            double r = 5.9 - y * 0.03, d = Math.hypot(x, z);
            int ax = Math.abs(x), row = Math.floorMod(y, 6);
            boolean cup = z < 0 && ax >= 1 && ax <= 4 && row >= 1 && row <= 4 && !((ax == 1 || ax == 4) && (row == 1 || row == 4));
            if (d > r + (cup ? 0.6 : 0)) return 0;
            float n = HatModel.noise(x + 8, y * 4 + z, 57);
            if (cup) return (ax == 2 || ax == 3) && (row == 2 || row == 3) ? HatModel.shade(0x7A3F6B, 0.85f + n * 0.2f) : HatModel.shade(0xD79BC0, 0.85f + n * 0.2f);
            if (z < -2) return HatModel.shade(0x8F6A9E, 0.82f + n * 0.25f);
            if (z > 3 && (y + ax) % 5 == 0) return HatModel.shade(0x2A1C3B, 0.9f + n * 0.2f);
            return HatModel.shade(n > 0.8f ? 0x5E4378 : 0x43305A, 0.78f + n * 0.32f);
        });
    }

    private static HatModel.Paint wood() {
        return (side, u, v, w, h) -> {
            float n = HatModel.noise(u / 2, v, 63 + side.ordinal());
            return HatModel.shade((u + v) % 7 == 0 ? 0x4E321F : 0x795638, 0.78f + n * 0.36f);
        };
    }

    private static HatModel post() {
        return new HatModel().box(-2, 0, -2, 2, 46, 2, wood())
                .box(-2.4, 5, -2.4, 2.4, 7, 2.4, HatModel.grain(0x454A53))
                .box(-2.4, 38, -2.4, 2.4, 40, 2.4, HatModel.grain(0x59616C))
                .box(-1, 46, -1, 1, 48, 1, wood());
    }

    private static HatModel beam() {
        return new HatModel().box(-16, 0, -3, 16, 4, 3, wood())
                .box(-15, 4, -2, 15, 5, 2, HatModel.grain(0x8E6843))
                .box(-12, -1, -3.4, -9, 1, 3.4, HatModel.grain(0x454A53))
                .box(9, -1, -3.4, 12, 1, 3.4, HatModel.grain(0x454A53));
    }

    private static HatModel stock() {
        return new HatModel().box(-11, 0, -3, -2, 3, 3, wood()).box(2, 0, -3, 11, 3, 3, wood())
                .box(-11, 3, -2, -2, 4, 2, HatModel.grain(0x8E6843)).box(2, 3, -2, 11, 4, 2, HatModel.grain(0x8E6843))
                .box(-9, -0.5, -3.4, -7, 4.5, 3.4, HatModel.grain(0x4B515B))
                .box(7, -0.5, -3.4, 9, 4.5, 3.4, HatModel.grain(0x4B515B));
    }

    private static HatModel guillotineBlade() {
        return HatModel.solid(11, 0, 11, 1, (x, y, z) -> {
            double edge = (x + 11) * 0.34;
            if (y < edge || y > 11) return 0;
            float n = HatModel.noise(x + 15, y * 3 + z, 71);
            if (y - edge < 1.2) return HatModel.shade(0xEDF4FA, 0.9f + n * 0.18f);
            if (y > 9) return HatModel.shade(0x4B535F, 0.8f + n * 0.3f);
            if ((x + y) % 9 == 0) return HatModel.accent(105);
            return HatModel.shade(0x9DA9B7, 0.75f + n * 0.38f);
        });
    }
}
