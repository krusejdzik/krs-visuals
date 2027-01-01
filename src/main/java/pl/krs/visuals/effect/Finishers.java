package pl.krs.visuals.effect;

import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import pl.krs.visuals.effect.Fatality.Show;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import static pl.krs.visuals.effect.Figure.BODY;
import static pl.krs.visuals.effect.Figure.HEAD;
import static pl.krs.visuals.effect.Figure.LEFT_ARM;
import static pl.krs.visuals.effect.Figure.LEFT_LEG;
import static pl.krs.visuals.effect.Figure.PIXEL;
import static pl.krs.visuals.effect.Figure.RIGHT_ARM;
import static pl.krs.visuals.effect.Figure.RIGHT_LEG;

/**
 * Scenes of {@link Fatality} built the way finishers of fighting games are: a wind-up, one blow in slow motion, a beat of silence, the fall.
 * All models and moves are our own; only the picture slows down, never the game.
 */
class Finishers extends Brutal {
    private static final HatModel KUNAI = new HatModel().box(-0.5, -5, -0.5, 0.5, 0, 0.5, HatModel.grain(0x5A3A22)).box(-1.6, 0, -0.5, 1.6, 3, 0.5, HatModel.grain(0xAEB6C2))
            .box(-1, 3, -0.5, 1, 5, 0.5, HatModel.grain(0xC9D1DC)).box(-0.5, 5, -0.5, 0.5, 7, 0.5, HatModel.grain(0xEEF4FA));
    private static final HatModel SAW = saw();
    private static final HatModel DRAGON_HEAD = dragonHead();
    private static final HatModel DRAGON_JAW = dragonJaw();

    Finishers(Fatality f) { super(f); }

    void play(Render3D.Ctx c, Show s, double t, double k) {
        double was = s.before;
        // the moment of the blow, how long it is drawn out, and how slow it gets
        double[] m = switch (s.kind) { case "Dragon bite" -> new double[]{1.3, 0.3, 0.3}; case "Two shadows" -> new double[]{1.58, 0.35, 0.3}; case "Spike pit" -> new double[]{0.62, 0.4, 0.22}; default -> null; };
        if (m != null) { t = slow(t, m); s.before = slow(was, m); }
        switch (s.kind) {
            case "Hellfire" -> hellfire(c, s, t, k);
            case "Spinning blade" -> blade(c, s, t, k);
            case "Dragon bite" -> dragon(c, s, t, k);
            case "Two shadows" -> shadows(c, s, t, k);
            case "Spike pit" -> spikes(c, s, t, k);
            default -> bones(c, s, t, k);
        }
        s.before = was;
    }

    /** Time that nearly stops at one moment and catches up by the end of the scene. */
    static double slow(double t, double[] m) {
        if (t < m[0]) return t;
        double low = m[0] + m[1] * m[2];
        return t < m[0] + m[1] ? m[0] + (t - m[0]) * m[2] : low + (t - m[0] - m[1]) * (3.2 - low) / (3.2 - m[0] - m[1]);
    }

    static boolean every(Show s, double t, double perSecond) { return (int) (t * perSecond) != (int) (s.before * perSecond); }

    // ------------------------------------------------------------------ tools

    /** The bones of a figure in its present pose; keep tells which parts are still there. */
    private void skeleton(Render3D.Ctx c, Show s, Vec3d feet, Figure v, double burnt, java.util.function.IntPredicate keep) {
        int bone = ColorUtil.lerp(BONE, 0xFF4A3B33, (float) burnt), dark = 0xFF17110F;
        for (int i = 0; i < 6; i++) {
            if (!keep.test(i)) continue;
            Matrix4f p = (v.pose == null ? new Matrix4f() : new Matrix4f(v.pose)).mul(v.part(i));
            double x = i == RIGHT_ARM ? 6 : i == LEFT_ARM ? -6 : i == RIGHT_LEG ? 2 : -2;
            if (i == HEAD) {
                bone(c, s, feet, p, -3.3, 26, -3.3, 3.3, 31.4, 3.3, bone);
                bone(c, s, feet, p, -2.3, 24.2, -3.1, 2.3, 26, 0.5, HatModel.shade(bone, 0.88f));
                for (int e = -1; e <= 1; e += 2) bone(c, s, feet, p, e * 1.6 - 0.9, 27.2, -3.45, e * 1.6 + 0.9, 29, -3.2, dark);
                bone(c, s, feet, p, -0.4, 26.3, -3.45, 0.4, 27, -3.2, dark);
                bone(c, s, feet, p, -1.9, 25.4, -3.25, 1.9, 25.8, -3, dark);
            } else if (i == BODY) {
                bone(c, s, feet, p, -0.7, 12.5, -0.2, 0.7, 24.2, 1.1, bone);
                bone(c, s, feet, p, -4.4, 22.6, -0.5, 4.4, 23.5, 0.5, bone);
                bone(c, s, feet, p, -3, 11.8, -1, 3, 13.4, 1.1, HatModel.shade(bone, 0.92f));
                for (int r = 0; r < 4; r++) {
                    double y = 21.4 - r * 1.8, w = 3.3 - r * 0.35;
                    bone(c, s, feet, p, -w, y - 0.45, -1.8, w, y + 0.45, -1.2, bone);
                    for (int e = -1; e <= 1; e += 2) bone(c, s, feet, p, e * w - 0.35, y - 0.45, -1.4, e * w + 0.35, y + 0.45, 1.1, HatModel.shade(bone, 0.9f));
                }
            } else {
                boolean arm = i == RIGHT_ARM || i == LEFT_ARM;
                double top = arm ? 23 : 12;
                bone(c, s, feet, p, x - 0.7, top - 5.2, -0.7, x + 0.7, top, 0.7, bone);
                bone(c, s, feet, p, x - 0.95, top - 6, -0.95, x + 0.95, top - 5.1, 0.95, HatModel.shade(bone, 0.9f));
                for (int e = -1; e <= 1; e += 2) bone(c, s, feet, p, x + e * 0.55 - 0.35, top - 10.2, -0.4, x + e * 0.55 + 0.35, top - 5.9, 0.4, bone);
                bone(c, s, feet, p, x - 1.1, top - 11.9, arm ? -0.8 : -2.4, x + 1.1, top - 10.2, 0.9, HatModel.shade(bone, 0.95f));
            }
        }
    }

    private static void bone(Render3D.Ctx c, Show s, Vec3d feet, Matrix4f p, double x0, double y0, double z0, double x1, double y1, double z1, int color) {
        block(c, s, feet, s.yaw, p, x0, y0, z0, x1, y1, z1, color);
    }

    /** The victim seen through for a moment: shining bones in a thin blue body. k 0 is the ordinary look. */
    private void xray(Render3D.Ctx c, Show s, Vec3d feet, Figure v, double k) {
        if (k <= 0.01) { v.draw(c, feet, 1, s.light, null); return; }
        int keep = s.light;
        s.light = Fx.FULL;
        skeleton(c, s, feet, v, 0, p -> true);
        s.light = keep;
        v.alpha = (int) (255 - 190 * k);
        v.tint = ColorUtil.lerp(0xFFFFFFFF, 0xFF4F8CFF, (float) k) & 0xFFFFFF;
        v.draw(c, feet, 1, Fx.FULL, null);
        v.alpha = 255;
        v.tint = 0xFFFFFF;
    }

    /** A flash and splinters where a bone gives way. */
    private void crack(Show s, Vec3d at, Vec3d way) {
        f.chips(at, way, 12, 2.6, 0.05, BONE);
        f.splash(at, way, 10, 2.2);
        f.sound(s, SoundEvents.BLOCK_BONE_BLOCK_BREAK, 1, 0.7);
        f.sound(s, SoundEvents.ENTITY_SKELETON_STEP, 0.8, 0.5);
    }

    private static Matrix4f around(double x, double y, double z) { return new Matrix4f().translate((float) x, (float) y, (float) z); }

    // ------------------------------------------------------------------ scenes

    /** Dragged closer on a chain and burnt down to the bones. */
    private void hellfire(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 0.55, burn = 1.2, gone = 1.95, crumble = 2.3, yaw = s.yaw + 180;
        Vec3d front = front(s.yaw);
        double pull = Fx.in(Fx.part(t, 0.72, 0.98)), blow = Fx.part(t, burn, burn + 0.12) * (1 - Fx.part(t, gone - 0.05, gone + 0.1));
        Vec3d at = s.feet.add(front.multiply(52 * PIXEL)), feet = s.feet.add(front.multiply(20 * PIXEL * pull));
        double cast = Fx.out(Fx.part(t, 0.4, 0.5)), tilt = -50 * Fx.part(t, 0.22, 0.4) * (1 - cast) + 92 * cast - 130 * pull * (1 - Fx.part(t, 1, 1.15)) - 92 * Fx.part(t, 1, 1.15);
        arms(s.killer, tilt, -25 * blow);
        legs(s.killer, 22 * cast * (1 - Fx.part(t, 2.2, 2.4)));
        if (s.killer != null) s.killer.tiltX[HEAD] = (float) (24 * Fx.part(t, 1, 1.15) * (1 - Fx.part(t, burn - 0.05, burn)) - 6 * blow);
        winner(c, s, t, at, yaw, 0.05, 2.65);

        Vec3d hand = fist(at, yaw, tilt, 1), chest = feet.add(0, 18.5 * PIXEL, 0).add(front.multiply(1.5 * PIXEL));
        double fly = Fx.part(t, 0.43, hit), away = Fx.part(t, 1.0, 1.15);
        if (fly > 0 && away < 1) {
            Vec3d tip = hand.lerp(chest, fly * (1 - away)), dir = chest.subtract(hand).normalize();
            chain(c, s, t, hand, tip, 0.1 * Math.sin(t * 40) * (1 - pull) * fly);
            Fx.model(c, KUNAI, tip.subtract(dir.multiply(0.12)), new Quaternionf().rotationTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z), 0.05, s.light, 0, 255);
        }
        if (Fatality.at(s, t, 0.43)) f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 1.5);
        if (Fatality.at(s, t, hit)) { f.sound(s, SoundEvents.BLOCK_CHAIN_PLACE, 1, 0.8); tear(s, chest, front.add(0, 0.4, 0), 32, 2.8); }
        if (Fatality.at(s, t, burn)) { f.sound(s, SoundEvents.ENTITY_BLAZE_SHOOT, 1, 0.5); f.sound(s, SoundEvents.ITEM_FIRECHARGE_USE, 1, 0.6); }

        if (blow > 0) {
            Vec3d mouth = world(at, yaw, null, 0, 25.5, -5), way = feet.add(0, 1.2, 0).subtract(mouth), side = right(s.yaw);
            if (every(s, t, 70)) for (int i = 0; i < 5; i++) {
                double a = Math.random() * Math.PI * 2, w = Math.random() * 1.5;
                f.flame(mouth.add(way.multiply(0.1 * Math.random())), way.normalize().multiply(5.5 + Math.random() * 2).add(side.multiply(Math.cos(a) * w)).add(0, Math.sin(a) * w + 0.3, 0), 0.42, 0.16);
            }
            if (every(s, t, 40)) f.flame(feet.add(side.multiply((Math.random() - 0.5) * 0.7)).add(0, Math.random() * 1.7, 0), new Vec3d(0, 2.2, 0), 0.6, 0.2);
            Lines3D.line(c, mouth, mouth.add(way.multiply(1.1)), 0.05, 0.5 * blow, ColorUtil.withAlpha(0xFFE9A8, (float) (0.8 * blow)), ColorUtil.withAlpha(0xFF7A1E, (float) (0.35 * blow)));
            Render3D.glowDot(c, feet.x, feet.y + 1.1, feet.z, 1.9, ColorUtil.withAlpha(0xFF7A2A, (float) (0.45 * blow)));
        }
        if (mob(c, s, t, 1.75)) return;
        Figure v = s.figure;
        double jolt = t < hit ? 0 : Math.exp(-(t - hit) * 6), pain = Fx.part(t, burn, burn + 0.15) * (1 - Fx.part(t, gone, gone + 0.15)), black = Fx.part(t, burn, 1.6);
        // the bones stand for a breath, then give up one after another
        double arms = Fx.in(Fx.part(t, crumble - 0.12, crumble + 0.12)), body = Fx.in(Fx.part(t, crumble, crumble + 0.25)), skull = Fx.in(Fx.part(t, crumble + 0.06, crumble + 0.36));
        double sway = Fx.part(t, gone, gone + 0.1) * Math.sin(t * 16) * 3 * (1 - body);
        v.pose = new Matrix4f().rotateX(rad(8 * jolt - 14 * pull * (1 - Fx.part(t, 1, 1.15)))).rotateZ(rad(sway));
        v.tiltX[RIGHT_ARM] = (float) (40 * jolt + 100 * pain + Math.sin(t * 44) * 16 * pain + 84 * arms);
        v.tiltX[LEFT_ARM] = (float) (40 * jolt + 112 * pain + Math.sin(t * 41) * 16 * pain + 84 * arms);
        v.tiltZ[RIGHT_ARM] = (float) (30 * pain + 25 * arms);
        v.tiltZ[LEFT_ARM] = (float) (-30 * pain - 25 * arms);
        v.tiltX[HEAD] = (float) (-20 * jolt + 22 * pain - 12 * Fx.part(t, gone, gone + 0.2) + 40 * skull);
        v.shift[RIGHT_ARM][1] = v.shift[LEFT_ARM][1] = (float) (-21 * arms);
        v.shift[BODY][1] = (float) (-11 * body);
        v.tiltX[BODY] = (float) (-80 * body);
        v.shift[HEAD][1] = (float) (-23.5 * skull + (skull >= 1 ? Math.abs(Math.sin((t - crumble - 0.36) * 15)) * 3 * Math.exp(-(t - crumble - 0.36) * 7) : 0));
        v.shift[HEAD][2] = (float) (-7 * skull);
        v.tiltX[RIGHT_LEG] = (float) (80 * body);
        v.tiltX[LEFT_LEG] = (float) (72 * body);
        v.shift[RIGHT_LEG][1] = v.shift[LEFT_LEG][1] = (float) (-11 * body);
        if (t < 2.95) {
            if (t > burn + 0.1) skeleton(c, s, feet, v, 0.1 + 0.2 * Fx.part(t, burn, gone), p -> true);
            v.tint = ColorUtil.lerp(0xFFFFFFFF, 0xFF2A1A14, (float) black) & 0xFFFFFF;
            // the skin burns away in tiles, first in the middle where the fire lands
            if (t < gone) v.draw(c, feet, 1, t > burn ? Fx.FULL : s.light, t < burn ? null : (q, m) -> {
                double from = burn + 0.12 + Math.abs(q.y - 19) * 0.013 + q.rnd * 0.28;
                m.k = (float) (1 - Fx.part(t, from, from + 0.12));
            });
            v.tint = 0xFFFFFF;
            if (t > burn && t < 2.6 && every(s, t, 22)) f.flame(feet.add((Math.random() - 0.5) * 0.6, Math.random() * (1.8 - 1.5 * body), (Math.random() - 0.5) * 0.6), new Vec3d(0, 1.3, 0), 0.5, 0.1);
        }
        if (Fatality.at(s, t, crumble + 0.1)) { f.sound(s, SoundEvents.BLOCK_BONE_BLOCK_BREAK, 1, 0.8); f.chips(feet.add(0, 0.5, 0), new Vec3d(0, 0.6, 0), 16, 2, 0.05, 0xFFB9AC97); }
        if (Fatality.at(s, t, 2.95)) { f.chips(feet.add(0, 0.15, 0), new Vec3d(0, 1, 0), 60, 2.6, 0.08, 0xFF8F8271); f.dust(s, 14, 2, 0x4A4340); f.sound(s, SoundEvents.BLOCK_BONE_BLOCK_BREAK, 1, 0.5); }
    }

    /** A saw stuck in the ground, and the victim pulled along it by the feet. */
    private void blade(Render3D.Ctx c, Show s, double t, double k) {
        double plant = 0.5, swept = 0.82, start = 1.0, yaw = s.yaw + 180;
        Vec3d front = front(s.yaw), hub = s.feet.add(front.multiply(7 * PIXEL));
        double travel = 5 * Fx.part(t, start, 1.15) + 35 * smoothly(Fx.part(t, 1.2, 2.25)), cut = travel - 6, fall = Fx.in(Fx.part(t, 0.6, swept));
        Vec3d feet = s.feet.add(front.multiply(travel * PIXEL)), at = s.feet.add(front.multiply((20 + travel) * PIXEL));
        f.pool(c, s, t, k, 28, 1.25);
        double bend = Fx.part(t, 0.6, 0.8), hold = Fx.part(t, 0.85, 0.98) * (1 - Fx.part(t, 2.25, 2.4)), strain = hold * (t > start ? 1 : 0);
        double tilt = t < 0.6 ? 150 * Fx.out(Fx.part(t, 0.15, 0.35)) * (1 - Fx.in(Fx.part(t, 0.4, plant))) + 30 * Fx.part(t, 0.4, plant) : 30 + 22 * bend * hold + 100 * Fx.out(Fx.part(t, 2.3, 2.5));
        arms(s.killer, tilt, t < 0.6 ? 0 : 52 * hold);
        legs(s.killer, strain * Math.sin(t * 13) * 26);
        winner(c, s, t, at, yaw, 0.05, 2.65);

        // thrown down, then spinning half in the ground
        double drop = Fx.in(Fx.part(t, 0.4, plant)), sink = Fx.in(Fx.part(t, 2.4, 2.6)), speed = t * (t < plant ? 12 : 34), size = 0.1 * Math.min(1.25, k);
        Vec3d place = fist(at, yaw, 150, 1).add(0, 0.2, 0).lerp(hub.add(0, 0.12, 0), drop).subtract(0, sink * 0.9, 0);
        if (t > 0.15 && sink < 1) {
            Fx.model(c, SAW, place, Fx.facing((float) s.yaw).rotateY(1.5708f).rotateZ((float) -speed), size * Fx.pop(Fx.part(t, 0.15, 0.35)), Fx.FULL, f.accent(), 255);
            Render3D.glowDot(c, place.x, place.y, place.z, 0.9, f.col(t, 0.3));
        }
        if (Fatality.at(s, t, plant)) { f.sound(s, SoundEvents.BLOCK_ANVIL_PLACE, 0.6, 1.5); f.dust(s, 8, 2.2, 0x8E8A82); }
        if (t > plant && t < 2.4) {
            if (every(s, t, 5)) f.sound(s, SoundEvents.BLOCK_GRINDSTONE_USE, 0.6, cut > 0 && cut < 32 ? 0.7 : 1.5);
            if (every(s, t, 24)) f.flame(hub.add(0, 0.05, 0), front.multiply(-1.5 - Math.random() * 2).add(Math.random() - 0.5, 1.5 + Math.random(), Math.random() - 0.5), 0.35, 0.05);
        }
        if (cut > 0 && cut < 32 && every(s, t, 46)) {
            f.splash(hub.add(0, 0.3, 0), new Vec3d(0, 1.5, 0).subtract(front.multiply(0.5)), 5, 3.2);
            if (cut > 12 && every(s, t, 10)) f.chips(hub.add(0, 0.3, 0), new Vec3d(0, 1.2, 0), 2, 2.4, 0.045, BONE);
        }
        if (mob(c, s, t, 1.5)) return;
        Figure v = s.figure;
        double shiver = cut > 0 && cut < 30 ? Math.sin(t * 85) * 0.4 : 0, alive = cut < 20 ? 1 : 0;
        v.pose = new Matrix4f().translate((float) shiver, (float) (2 * fall), 0).rotateX(rad(88 * fall));
        v.tiltZ[RIGHT_ARM] = (float) (fall * (60 + 40 * Fx.part(t, start, 1.3)) + Math.sin(t * 30) * 12 * fall * alive);
        v.tiltZ[LEFT_ARM] = (float) (-fall * (60 + 40 * Fx.part(t, start, 1.3)) + Math.sin(t * 33) * 12 * fall * alive);
        v.tiltX[HEAD] = (float) (-34 * fall * alive);
        if (t < 2.95) {
            // what has passed the saw opens to both sides
            v.draw(c, feet, 1, s.light, (q, m) -> m.x = (float) ((q.x < 0 ? -1 : 1) * gap(cut - Math.min(q.y, 31))));
            for (int side = -1; side <= 1; side += 2) for (double y = 12; y < 32; y += 4) {
                double g = gap(cut - y - 2), d = y >= 24 ? 3.8 : 1.9, x = side * g;
                if (g < 0.15) break;
                block(c, s, feet, s.yaw, v.pose, x - 0.15, y, -d, x + 0.15, y + 4, d, red(y >= 24 ? 0.62 : 0.75));
                block(c, s, feet, s.yaw, v.pose, x - 0.22, y, 0.4, x + 0.22, y + 3.4, 1.3, y >= 24 ? 0xFFE7A3A8 : BONE);
            }
        }
        finish(s, t, feet.subtract(front.multiply(0.95)));
    }

    private static double gap(double past) { return past <= 0 ? 0 : 3.4 * Fx.out(past / 14); }
    private static double smoothly(double t) { return Fatality.smooth(t); }

    /** The winner turns into a dragon, which bites once. */
    private void dragon(Render3D.Ctx c, Show s, double t, double k) {
        double bite = 1.3, yaw = s.yaw + 180, up = Fx.out(Fx.part(t, 0.5, 0.95)), back = Fx.part(t, 1.0, 1.18), strike = Fx.in(Fx.part(t, 1.18, bite));
        double lift = Fx.out(Fx.part(t, 1.42, 1.75)), leave = Fx.in(Fx.part(t, 2.35, 2.75));
        Vec3d front = front(s.yaw), side = right(s.yaw), at = s.feet.add(front.multiply(46 * PIXEL));
        f.pool(c, s, t, k, 26, bite);
        // the winner steps into the fire and out of it again
        if (t < 1) { arms(s.killer, 0, 0); if (s.killer != null) s.killer.tiltZ[RIGHT_ARM] = (float) (110 * Fx.part(t, 0.25, 0.45)); if (s.killer != null) s.killer.tiltZ[LEFT_ARM] = (float) (-110 * Fx.part(t, 0.25, 0.45)); winner(c, s, t, at, yaw, 0.02, 0.5); }
        else { if (s.killer != null) { s.killer.tiltZ[RIGHT_ARM] = s.killer.tiltZ[LEFT_ARM] = 0; } winner(c, s, t, at, yaw, 2.5, 2.95); }
        double swirl = Fx.part(t, 0.3, 0.5) * (1 - Fx.part(t, 0.85, 1.1)) + Fx.part(t, 2.4, 2.55) * (1 - Fx.part(t, 2.7, 2.9));
        if (swirl > 0 && every(s, t, 55)) for (int i = 0; i < 4; i++) {
            double a = t * 11 + i * Math.PI / 2, r = 0.75;
            f.flame(at.add(Math.cos(a) * r, 0.1 + Math.random() * 1.6, Math.sin(a) * r), new Vec3d(-Math.sin(a) * 2, 1.8, Math.cos(a) * 2), 0.6, 0.17);
        }
        if (Fatality.at(s, t, 0.3)) f.sound(s, SoundEvents.ENTITY_BLAZE_SHOOT, 0.7, 0.6);
        if (Fatality.at(s, t, 0.8)) f.sound(s, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.7, 1.1);

        // the path of the head: up, back, down on the victim, up again with the bite
        Vec3d high = at.add(0, 2.75, 0).add(front.multiply(-0.35)), reared = at.add(0, 3.05, 0).add(front.multiply(0.45)), target = s.feet.add(0, 1.25, 0).add(front.multiply(0.42));
        Vec3d head = at.add(0, -0.4, 0).lerp(high, up).lerp(reared, Fatality.smooth(back)).lerp(target, strike).lerp(at.add(0, 2.9, 0).add(front.multiply(0.1)), lift);
        head = head.add(side.multiply(0.08 * Math.sin(t * 5))).lerp(at.add(0, -0.6, 0), leave);
        double chew = t > 1.75 && t < 2.25 ? Math.max(0, Math.sin((t - 1.75) * 25)) : 0;
        double open = 12 + 30 * back * (1 - strike) + 14 * Math.sin(Math.PI * Fx.part(t, 0.75, 1)) - 6 * strike + 15 * chew;
        double pitch = -6 * up - 20 * back * (1 - strike) + 34 * strike * (1 - lift) - 26 * Fx.part(t, 1.7, 1.85) * (1 - Fx.part(t, 2.2, 2.35));
        if (up > 0 && leave < 1) neck(c, s, t, at, head, front, yaw, pitch, open, Math.min(1, up * 1.4) * (1 - 0.5 * leave));

        if (Fatality.at(s, t, bite)) {
            tear(s, s.feet.add(0, 12 * PIXEL, 0), new Vec3d(0, 0.7, 0).add(front.multiply(0.5)), 95, 3.8);
            f.sound(s, SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 1, 0.5);
            f.dust(s, 9, 2.6, 0x8E8A82);
        }
        if (chew > 0.9 && every(s, t, 20)) { f.splash(head, new Vec3d(0, -0.2, 0), 14, 2); f.chips(head, Vec3d.ZERO, 3, 2, 0.05, BONE); }
        for (double m : new double[]{1.8, 2.05}) if (Fatality.at(s, t, m)) f.sound(s, SoundEvents.ENTITY_GENERIC_EAT.value(), 1, 0.5);
        if (Fatality.at(s, t, 2.32)) f.sound(s, SoundEvents.ENTITY_PLAYER_BURP, 0.8, 0.5);
        if (mob(c, s, t, bite)) return;

        Figure v = s.figure;
        double fear = Fx.out(Fx.part(t, 0.7, 0.95)), limp = Fx.part(t, 1.45, 1.6), fall = Fx.in(Fx.part(t, 1.95, 2.25));
        if (t < bite) {
            v.tiltX[HEAD] = (float) (24 * fear);
            v.tiltX[RIGHT_ARM] = (float) (115 * fear + Math.sin(t * 40) * 6);
            v.tiltX[LEFT_ARM] = (float) (105 * fear + Math.sin(t * 43) * 6);
            v.pose = new Matrix4f().rotateX(rad(7 * fear));
            v.draw(c, s.feet, 1, s.light, null);
            return;
        }
        // the half in the mouth hangs across the jaws and disappears bit by bit
        double eaten = Fx.part(t, 1.75, 2.2);
        if (eaten < 1) {
            double flail = (1 - limp) * Math.sin(t * 50) * 25;
            v.tiltX[HEAD] = (float) (-12 + flail * 0.3);
            v.tiltX[RIGHT_ARM] = (float) (100 * (1 - limp) + 20 + flail);
            v.tiltX[LEFT_ARM] = (float) (100 * (1 - limp) + 12 - flail);
            v.pose = new Matrix4f().translate(0, 20, 0).rotateX(rad(26 * lift)).translate(0, -20, 0);
            Vec3d hang = head.subtract(0, 20 * PIXEL, 0).subtract(front.multiply(0.42));
            v.draw(c, hang, 1, s.light, (q, m) -> m.k = q.part == RIGHT_LEG || q.part == LEFT_LEG ? 0 : (float) (1 - Fx.part(eaten, q.rnd * 0.8, q.rnd * 0.8 + 0.2)));
            if (eaten < 0.4) block(c, s, hang, s.yaw, v.pose, -3.8, 11.8, -1.8, 3.8, 12.2, 1.8, red(0.7));
            if (every(s, t, 26)) f.splash(world(hang, s.yaw, v.pose, 0, 12, 0), new Vec3d(0, -0.4, 0), 4, 0.9);
        }
        // the legs need a moment to notice
        v.tiltX[RIGHT_LEG] = (float) (-6 * fall);
        v.tiltX[LEFT_LEG] = (float) (9 * fall);
        v.pose = new Matrix4f().translate(0, (float) (2 * fall), 0).rotateX(rad(88 * fall)).rotateZ(rad(Math.sin(t * 9) * 3 * (1 - fall)));
        if (t < 2.95) {
            v.draw(c, s.feet, 1, s.light, only(p -> p == RIGHT_LEG || p == LEFT_LEG));
            block(c, s, s.feet, s.yaw, v.pose, -3.8, 11.8, -1.8, 3.8, 12.3, 1.8, red(0.7));
            block(c, s, s.feet, s.yaw, v.pose, -0.8, 12, -0.5, 0.8, 13.6, 1, BONE);
            spurt(s, t, bite, world(s.feet, s.yaw, v.pose, 0, 12.5, 0), world(Vec3d.ZERO, s.yaw, v.pose, 0, 10, 0).subtract(world(Vec3d.ZERO, s.yaw, v.pose, 0, 0, 0)).normalize(), 1.3);
        }
        if (Fatality.at(s, t, 2.95)) { f.splash(s.feet.add(0, 0.2, 0), new Vec3d(0, 1, 0), 50, 2.6); f.chips(s.feet.add(0, 0.2, 0), new Vec3d(0, 1, 0), 10, 2, 0.06, BONE); f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.5); }
    }

    private void neck(Render3D.Ctx c, Show s, double t, Vec3d from, Vec3d head, Vec3d front, double yaw, double pitch, double open, double size) {
        Vec3d end = head.add(front.multiply(0.32)), bend = from.lerp(end, 0.5).add(0, 0.55, 0).add(front.multiply(0.95 + 0.1 * Math.sin(t * 3)));
        int n = 13;
        for (int i = 0; i < n; i++) {
            double u = i / (double) (n - 1), w = 1 - u;
            Vec3d p = from.multiply(w * w).add(bend.multiply(2 * w * u)).add(end.multiply(u * u)), d = bend.subtract(from).multiply(w).add(end.subtract(bend).multiply(u)).normalize();
            Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z).mul(Fx.facing((float) yaw));
            double g = size * (0.085 - 0.034 * u) * (1 + 0.04 * Math.sin(t * 8 - i));
            Fx.model(c, SCALES, p, q, g, Math.max(s.light, 0xB000B0), f.accent(), 255);
        }
        Quaternionf look = Fx.facing((float) yaw).rotateX(rad(-pitch));
        Fx.model(c, DRAGON_HEAD, head, new Quaternionf(look).rotateX(rad(open * 0.45)), 0.072 * size, Math.max(s.light, 0xB000B0), f.accent(), 255);
        Fx.model(c, DRAGON_JAW, head, new Quaternionf(look).rotateX(rad(-open * 0.9)), 0.072 * size, Math.max(s.light, 0xB000B0), f.accent(), 255);
    }

    /** The winner and his shadow each take a leg. */
    private void shadows(Render3D.Ctx c, Show s, double t, double k) {
        double rip = 1.58, flip = Fatality.smooth(Fx.part(t, 0.5, 0.85)), strain = Fx.part(t, 0.95, rip), apart = Fx.out(Fx.part(t, rip, rip + 0.3)), fall = Fx.in(Fx.part(t, 1.95, 2.25));
        Vec3d side = right(s.yaw);
        f.pool(c, s, t, k, 30, rip);
        double spread = 25 * flip + 33 * strain + 12 * apart, reach = 118 * Fx.out(Fx.part(t, 0.35, 0.55)) * (1 - Fx.part(t, 1.95, 2.1)), shiver = Math.sin(t * 62) * strain * (t < rip ? 1 : 0);
        for (int h = -1; h <= 1; h += 2) {
            Figure d = s.killer;
            if (d == null) break;
            double far = 25 + 2 * strain + 9 * apart;
            arms(d, reach + shiver * 3, reach - shiver * 3);
            legs(d, -22 * strain * (1 - Fx.part(t, 2, 2.2)));
            d.tiltX[HEAD] = (float) (8 * strain);
            Vec3d at = s.feet.add(side.multiply(h * far * PIXEL));
            if (h < 0) { d.tint = 0x4A3F63; d.alpha = 225; }
            if (h < 0 && every(s, t, 24) && t > 0.3 && t < 2.6) f.sparkle(at.add((Math.random() - 0.5) * 0.6, Math.random() * 1.8, (Math.random() - 0.5) * 0.4), 1, 0.4);
            winner(c, s, t, at, s.yaw + (h > 0 ? -90 : 90), h > 0 ? 0.05 : 0.22, 2.6);
            d.tint = 0xFFFFFF;
            d.alpha = 255;
        }
        if (Fatality.at(s, t, 0.22)) f.sound(s, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.6, 0.6);
        if (Fatality.at(s, t, 0.55)) f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8, 0.7);
        if (Fatality.at(s, t, 1.2)) crack(s, s.feet.add(0, 22 * PIXEL, 0), new Vec3d(0, 0.5, 0));
        if (Fatality.at(s, t, rip)) {
            for (int i = 0; i < 6; i++) f.splash(s.feet.add(0, 0.2 + i * 0.25, 0), new Vec3d(0, 0.8, 0), 18, 3.3);
            tear(s, s.feet.add(0, 1.2, 0), new Vec3d(0, 1, 0), 20, 4);
            f.chips(s.feet.add(0, 1, 0), new Vec3d(0, 0.6, 0), 20, 3, 0.05, BONE);
        }
        if (mob(c, s, t, rip)) return;
        Figure v = s.figure;
        v.tiltZ[RIGHT_LEG] = (float) spread;
        v.tiltZ[LEFT_LEG] = (float) -spread;
        double dangle = flip * (1 - fall), wave = Math.sin(t * 24) * 14 * flip * (t < rip ? 1 : 0);
        v.tiltX[RIGHT_ARM] = (float) (150 * dangle + wave);
        v.tiltX[LEFT_ARM] = (float) (158 * dangle - wave);
        v.tiltX[HEAD] = (float) (14 * flip + wave * 0.4);
        Matrix4f turned = around(shiver * 0.5, 16 + 3 * flip + 5 * Math.sin(Math.PI * flip), 0).rotateZ(rad(180 * flip)).translate(0, -16, 0);
        if (t >= 2.95) { finish(s, t, s.feet.subtract(front(s.yaw).multiply(0.9))); return; }
        if (t < rip) {
            v.pose = turned;
            v.draw(c, s.feet, 1, s.light, null);
            // the tear starts where the legs meet
            if (strain > 0.4) for (int z = -1; z <= 1; z += 2) block(c, s, s.feet, s.yaw, turned, -0.25 - strain * 0.35, 11.8, z * 2.1 - 0.2, 0.25 + strain * 0.35, 12 + 11 * (strain - 0.4) / 0.6, z * 2.1 + 0.2, red(0.7));
            return;
        }
        for (int h = -1; h <= 1; h += 2) {
            int half = h;
            // turned upside down, the right half is on the left
            v.pose = around(-h * (13 * apart), 2 * fall, 0).rotateX(rad(88 * fall)).rotateZ(rad(h * 9 * apart * (1 - fall))).mul(turned);
            v.draw(c, s.feet, 1, s.light, (q, m) -> { if (q.x * half < 0) m.k = 0; });
            inside(c, s, v.pose, h);
            spurt(s, t, rip, world(s.feet, s.yaw, v.pose, 0, 18, 0), side.multiply(h).add(0, 0.5, 0), 0.9);
        }
        if (Fatality.at(s, t, 2.25)) { f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_FALL, 1, 0.6); f.splash(s.feet.add(side), new Vec3d(0, 0.8, 0), 16, 2); f.splash(s.feet.subtract(side), new Vec3d(0, 0.8, 0), 16, 2); }
    }

    /** An uppercut seen down to the bones, and a pit that was not there before. */
    private void spikes(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 0.62, land = 1.55, far = 40, yaw = s.yaw + 180;
        Vec3d front = front(s.yaw), pit = s.feet.subtract(front.multiply(far * PIXEL));
        double crouch = Fx.part(t, 0.25, 0.48) * (1 - Fx.part(t, 0.52, hit)), punch = Fx.out(Fx.part(t, 0.52, hit + 0.03)), rest = Fx.part(t, 1.1, 1.4);
        arms(s.killer, -35 * crouch + 172 * punch * (1 - rest), 50 * crouch - 25 * punch * (1 - rest));
        legs(s.killer, 24 * Math.max(crouch, punch * (1 - rest)));
        winner(c, s, t, s.feet.add(front.multiply((22 - 8 * punch) * PIXEL)).add(right(yaw).multiply(-5 * PIXEL)).add(0, 0.28 * punch * (1 - Fx.part(t, 0.9, 1.1)), 0), yaw, 0.05, 2.65);
        Vec3d chin = s.feet.add(0, 24.5 * PIXEL, 0).add(front.multiply(4 * PIXEL));
        if (Fatality.at(s, t, hit)) {
            f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1, 0.5);
            crack(s, chin, new Vec3d(0, 1, 0));
            f.splash(chin, new Vec3d(0, 1, 0).subtract(front.multiply(0.4)), 40, 3.6);
        }
        double flash = t < hit ? 0 : 1 - Fx.part(t, hit, hit + 0.12);
        if (flash > 0) {
            Render3D.glowDot(c, chin.x, chin.y, chin.z, 1.1 * flash, ColorUtil.withAlpha(0xFFF3D0, (float) flash));
            Render3D.glowRingFacing(c, chin.x, chin.y, chin.z, 0.9 * (1.2 - flash), 0.02, 0.2, f.col(0, flash));
        }
        // the pit
        double dig = Fx.out(Fx.part(t, 0.75, 1.0)) * (1 - Fx.in(Fx.part(t, 2.85, 3.1)));
        if (Fatality.at(s, t, 0.8)) f.sound(s, SoundEvents.BLOCK_POINTED_DRIPSTONE_LAND, 1, 0.6);
        if (dig > 0) {
            block(c, s, pit, s.yaw, null, -11 * dig, 0, -17 * dig, 11 * dig, 0.2, 17 * dig, 0xFF0D0B10);
            for (int x = -1; x <= 1; x++) for (int z = -2; z <= 2; z++) {
                double g = Fx.pop(Fx.part(t, 0.85 + (z + 2) * 0.03 + (x + 1) * 0.02, 1.1 + (z + 2) * 0.03)) * dig, h = (13 + ((x * 5 + z * 3) & 3) * 1.2) * g, px = x * 5 + (z & 1) * 1.6 - 0.8, pz = z * 6.4;
                if (g <= 0.02) continue;
                boolean wet = t > land;
                block(c, s, pit, s.yaw, null, px - 1.5, 0, pz - 1.5, px + 1.5, h * 0.4, pz + 1.5, 0xFF59606C);
                block(c, s, pit, s.yaw, null, px - 1, h * 0.4, pz - 1, px + 1, h * 0.75, pz + 1, 0xFF8A93A1);
                block(c, s, pit, s.yaw, null, px - 0.5, h * 0.75, pz - 0.5, px + 0.5, h, pz + 0.5, wet ? red(0.9) : 0xFFD5DCE6);
            }
        }
        if (Fatality.at(s, t, land)) {
            for (int z = -2; z <= 2; z++) f.splash(pit.add(front.multiply(z * 0.36)).add(0, 0.7, 0), new Vec3d(0, 1, 0), 22, 3.4);
            tear(s, pit.add(0, 0.7, 0), new Vec3d(0, 1, 0), 20, 4);
            f.sound(s, SoundEvents.BLOCK_POINTED_DRIPSTONE_LAND, 1, 0.8);
        }
        if (mob(c, s, t, hit + 0.1)) return;
        Figure v = s.figure;
        double u = Fx.part(t, hit, land), slide = Fx.part(t, land + 0.15, 2.5), b = Math.max(0, t - land), limp = Fx.part(t, land, land + 0.12);
        // one and a quarter somersaults backwards, onto the back
        double y = 16 * (1 - u) + 13 * u + 4 * 34 * u * (1 - u) - 2.6 * slide, turn = 450 * (u < 0.12 ? u * 0.6 : 0.072 + (u - 0.12) * 0.928 / 0.88), flail = u > 0 && u < 1 ? 1 : 0;
        v.pose = around(0, y, far * u).rotateX(rad(turn)).translate(0, -16, 0);
        v.tiltX[HEAD] = (float) (30 * Fx.part(t, hit, hit + 0.05) * (1 - limp) + 32 * limp);
        v.tiltX[RIGHT_ARM] = (float) (flail * (70 + Math.sin(t * 22) * 30) - 42 * limp + 12 * Math.exp(-b * 6) * Math.sin(b * 40));
        v.tiltX[LEFT_ARM] = (float) (flail * (55 + Math.sin(t * 25) * 30) - 36 * limp);
        v.tiltZ[RIGHT_ARM] = (float) (25 * flail + 40 * limp);
        v.tiltZ[LEFT_ARM] = (float) (-25 * flail - 34 * limp);
        v.tiltX[RIGHT_LEG] = (float) (30 * flail - 26 * limp);
        v.tiltX[LEFT_LEG] = (float) (-12 * flail - 20 * limp);
        if (t < 2.95) {
            xray(c, s, s.feet, v, Fx.part(t, hit, hit + 0.015) * (1 - Fx.part(t, hit + 0.085, hit + 0.16)));
            if (t > land && every(s, t, 16)) f.splash(pit.add(front.multiply((Math.random() - 0.5) * 1.4)).add(0, 0.5, 0), new Vec3d(0, -0.3, 0), 3, 0.7);
        }
        if (Fatality.at(s, t, 2.9)) f.dust(s, 8, 1.5, 0x6B6E76);
        finish(s, t, pit.add(front.multiply(0.95)).add(0, 0.3, 0));
    }

    /** Nobody touches the victim: the winner only moves a hand. */
    private void bones(Render3D.Ctx c, Show s, double t, double k) {
        double[] slams = {0.95, 1.35}, cracks = {1.75, 1.9, 2.05, 2.2};
        double crush = 2.4, burst = 2.62, yaw = s.yaw;
        Vec3d at = s.feet.subtract(front(s.yaw).multiply(0.5)).add(right(s.yaw).multiply(2.1));
        double look = Math.toDegrees(Math.atan2(at.x - s.feet.x, s.feet.z - at.z));
        double up = Fatality.smooth(Fx.part(t, 0.4, 0.68)) - Fx.in(Fx.part(t, 0.8, slams[0])) + Fatality.smooth(Fx.part(t, 1.0, 1.2)) - Fx.in(Fx.part(t, 1.22, slams[1])) + Fatality.smooth(Fx.part(t, 1.42, 1.65));
        double squeeze = Fx.in(Fx.part(t, crush - 0.08, crush + 0.1)), on = Fx.part(t, 0.35, 0.5) * (1 - Fx.part(t, burst, burst + 0.2));
        double tilt = on * (55 + 60 * up), twist = 0;
        for (double m : cracks) twist += Math.max(0, 1 - Math.abs(t - m) * 14);
        arms(s.killer, tilt + 14 * twist, squeeze > 0 ? tilt * squeeze : 10 * on);
        legs(s.killer, 14 * on);
        winner(c, s, t, at, look, 0.05, 2.7);
        Vec3d centre = s.feet.add(0, (2 + 32 * up + 2) * PIXEL, 0);
        if (on > 0) {
            Vec3d palm = fist(at, look, tilt + 14 * twist, 1);
            Render3D.glowDot(c, palm.x, palm.y, palm.z, 0.25 + 0.08 * Math.sin(t * 30) + 0.2 * twist, f.col(t, 0.9 * on));
            for (int i = 0; i < 2; i++) Render3D.glowRing(c, centre.x, centre.y + (i - 0.5) * 0.5 * (1 - squeeze), centre.z, (1.0 - 0.65 * squeeze) * (1 + 0.04 * Math.sin(t * 20 + i * 2)), 0.015, 0.14, 40, q -> f.col(q / 1000.0 + t, 0.7 * on));
            if (every(s, t, 30)) f.sparkle(s.feet.add((Math.random() - 0.5) * 1.3, 0.1, (Math.random() - 0.5) * 1.3), 1, 0.8);
        }
        if (Fatality.at(s, t, 0.4)) f.sound(s, SoundEvents.BLOCK_BEACON_POWER_SELECT, 0.6, 0.7);
        for (int i = 0; i < 2; i++) {
            if (Fatality.at(s, t, slams[i])) {
                f.dust(s, 13, 3.6, 0x8E8A82);
                f.sound(s, SoundEvents.BLOCK_ANVIL_LAND, 0.5, 0.5);
                crack(s, s.feet.add(0, 0.2, 0), new Vec3d(0, 1, 0));
                f.splash(s.feet.add(0, 0.2, 0), new Vec3d(0, 0.7, 0), 34, 3.2);
            }
            Fx.shockwave(c, s.feet, 2.6 * k, (t - slams[i]) / 0.4, 0.35, q -> f.col(q / 1000.0, 0.9));
        }
        f.pool(c, s, t, k, 20, slams[0]);
        if (mob(c, s, t, burst)) return;
        Figure v = s.figure;
        double face = -90 * Fx.part(t, 0.72, slams[0]) + 180 * Fatality.smooth(Fx.part(t, 1.02, 1.25)) - 90 * Fatality.smooth(Fx.part(t, 1.42, 1.65)), high = Math.abs(Math.cos(Math.toRadians(face)));
        double alive = t < 2.2 ? 1 : 0, hang = on * alive, shake = Math.sin(t * 70) * 0.4 * Fx.part(t, 1.6, 1.75);
        v.pose = around(shake, 2 + 14 * high + 24 * up * (1 - 0.3 * high), 0).rotateX(rad(face)).translate(0, -16, 0);
        v.tiltX[HEAD] = (float) (18 * hang * Math.sin(t * 9));
        v.tiltZ[RIGHT_ARM] = (float) ((30 + 12 * Math.sin(t * 13)) * hang);
        v.tiltZ[LEFT_ARM] = (float) ((-30 + 12 * Math.sin(t * 15)) * hang);
        v.tiltX[RIGHT_LEG] = (float) (14 * Math.sin(t * 11) * hang);
        v.tiltX[LEFT_LEG] = (float) (-14 * Math.sin(t * 12) * hang);
        // each limb snaps to a side it was not made for, the head goes last
        int[] part = {RIGHT_ARM, LEFT_LEG, LEFT_ARM, RIGHT_LEG};
        double[] jx = {5, -2, -5, 2}, jy = {22, 12, 22, 12};
        for (int i = 0; i < 4; i++) {
            double g = Fx.pop(Fx.part(t, cracks[i], cracks[i] + 0.06));
            if (t < cracks[i]) continue;
            v.tiltX[part[i]] = (float) ((i % 2 == 0 ? -105 : 95) * g);
            v.tiltZ[part[i]] = (float) ((i < 2 ? 70 : -70) * g * (i % 2 == 0 ? 1 : -1));
            Vec3d joint = world(s.feet, s.yaw, v.pose, jx[i], jy[i], 0);
            if (Fatality.at(s, t, cracks[i])) crack(s, joint, new Vec3d(0, 0.5, 0));
            double flash = 1 - Fx.part(t, cracks[i], cracks[i] + 0.12);
            if (flash > 0) Render3D.glowDot(c, joint.x, joint.y, joint.z, 0.55 * flash, ColorUtil.withAlpha(0xFFF3D0, (float) flash));
        }
        v.tiltY[HEAD] = (float) (175 * Fx.out(Fx.part(t, 2.2, 2.27)));
        if (t < burst) {
            double see = Fx.part(t, 1.66, 1.72) * (1 - Fx.part(t, 2.32, crush));
            if (squeeze > 0) v.draw(c, s.feet, 1, s.light, (q, m) -> {
                m.x = (float) (-q.x * 0.6 * squeeze); m.y = (float) ((18 - q.y) * 0.78 * squeeze); m.z = (float) (-q.z * 0.3 * squeeze);
                m.k = (float) (1 - 0.25 * squeeze);
            });
            else xray(c, s, s.feet, v, see);
        }
        if (Fatality.at(s, t, crush)) f.sound(s, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.4, 0.8);
        if (Fatality.at(s, t, burst)) {
            tear(s, centre, new Vec3d(0, 0.4, 0), 120, 4.4);
            f.chips(centre, new Vec3d(0, 0.4, 0), 40, 3.6, 0.07, BONE);
            f.sparkle(centre, 40, 5);
            v.tall = 0.5f;
            f.shatter(s, centre.subtract(0, 0.5, 0), 3, 0.8, 1, 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ models

    private static HatModel saw() {
        HatModel m = new HatModel();
        for (int x = -6; x < 6; x++) for (int y = -6; y < 6; y++) {
            double d = Math.hypot(x + 0.5, y + 0.5);
            if (d > 6.2 || d < 1.4) continue;
            int color = d > 5.2 ? 0xFFF1F6FB : d > 4.2 ? 0xFFB7C0CC : d < 2.6 ? 0 : HatModel.shade(0x7F8896, 0.9f + 0.2f * HatModel.noise(x, y, 4));
            m.box(x, y, -0.45, x + 1, y + 1, 0.45, (s, u, v, w, h) -> color == 0 ? HatModel.accent(255) : color);
        }
        for (int i = 0; i < 4; i++) {
            double a = i % 2 == 0 ? 6 : -7.6, b = i % 2 == 0 ? 7.6 : -6;
            if (i < 2) m.box(a, -1.4, -0.3, b, 1.4, 0.3, HatModel.grain(0xE2E9F0)); else m.box(-1.4, a, -0.3, 1.4, b, 0.3, HatModel.grain(0xE2E9F0));
        }
        for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) m.box(x * 5 - 0.9, y * 5 - 0.9, -0.3, x * 5 + 0.9, y * 5 + 0.9, 0.3, HatModel.grain(0xE2E9F0));
        return m;
    }

    private static final int JADE = 0x1F8A5B, BELLY = 0xE3C877;
    /** One link of the neck, upwards; the belly looks to the front. */
    private static final HatModel SCALES = new HatModel().box(-4, -3, -4, 4, 3, 4, (s, u, v, w, h) -> s == HatModel.Side.FRONT && u > 1 && u < w - 2
                    ? HatModel.shade(BELLY, v % 3 == 2 ? 0.72f : 1) : HatModel.shade(JADE, (u + v) % 3 == 0 ? 0.68f : 0.9f + 0.25f * HatModel.noise(u, v, 7)))
            .box(-0.8, -1.5, 4, 0.8, 2.5, 6.5, (s, u, v, w, h) -> HatModel.accent(v == 0 ? 255 : 185));

    private static HatModel dragonHead() {
        HatModel.Paint skin = (s, u, v, w, h) -> HatModel.shade(JADE, (u + v) % 4 == 0 ? 0.72f : 0.95f + 0.25f * HatModel.noise(u, v, 3));
        HatModel m = new HatModel().box(-5, 0, -2, 5, 7, 7, skin).box(-3.6, 0, -12, 3.6, 4, -2, skin).box(-3.9, 2.5, -12.6, 3.9, 5, -9.5, HatModel.grain(0x2BA56F))
                .box(-3, -0.2, -11.5, 3, 0, 5, HatModel.grain(0xA62A3E));
        for (int e = -1; e <= 1; e += 2) {
            m.box(e * 4 - 1.3, 4.4, -3, e * 4 + 1.3, 6.6, -1, (s, u, v, w, h) -> s == HatModel.Side.FRONT && u == 0 && v == 0 ? 0xFFFFF6B8 : HatModel.accent(255));
            m.box(e * 4.2 - 1.6, 6.6, -3.5, e * 4.2 + 1.6, 7.8, 1, HatModel.grain(0x176B46));
            m.box(e * 3 - 0.9, 7, 3, e * 3 + 0.9, 10, 5, HatModel.grain(0xE9E2CF)).box(e * 3.6 - 0.7, 9.5, 5, e * 3.6 + 0.7, 11.5, 8.5, HatModel.grain(0xF6F1E2)).box(e * 4 - 0.4, 11, 8, e * 4 + 0.4, 12, 11.5, HatModel.grain(0xFFFCF0));
            m.box(e * 2.2 - 0.6, 4.9, -12.3, e * 2.2 + 0.6, 5.6, -11, (s, u, v, w, h) -> 0xFF0F2E20);
            m.box(e * 5.2 - 0.4, 0, 3, e * 5.2 + 0.4, 6, 9, (s, u, v, w, h) -> HatModel.accent(u % 2 == 0 ? 230 : 160));
            for (int i = 0; i < 4; i++) tooth(m, e * 3.1, -11.3 + i * 2.5, -1, i == 0 ? 3.2 : 2);
        }
        for (int i = 0; i < 3; i++) m.box(-0.7, 7, -1 + i * 3, 0.7, 10 - i * 0.6, 1 + i * 3, (s, u, v, w, h) -> HatModel.accent(255 - v * 25));
        return m;
    }

    private static HatModel dragonJaw() {
        HatModel m = new HatModel().box(-3.3, -3, -11, 3.3, -1, 3, (s, u, v, w, h) -> s == HatModel.Side.TOP ? 0xFFA62A3E : HatModel.shade(s == HatModel.Side.BOTTOM ? BELLY : JADE, 0.85f + 0.2f * HatModel.noise(u, v, 2)))
                .box(-1.2, -1, -9, 1.2, -0.5, 0, HatModel.grain(0xE05A73)).box(-0.6, -6, -10.4, 0.6, -3, -9.2, (s, u, v, w, h) -> HatModel.accent(220));
        for (int e = -1; e <= 1; e += 2) for (int i = 0; i < 4; i++) tooth(m, e * 2.8, -10.3 + i * 2.5, 1, i == 0 ? 2.8 : 1.7);
        return m;
    }

    private static void tooth(HatModel m, double x, double z, int way, double h) {
        double y = way > 0 ? -1 : 0, mid = y + way * h * 0.5, end = y + way * h;
        m.box(x - 0.6, Math.min(y, mid), z - 0.6, x + 0.6, Math.max(y, mid), z + 0.6, HatModel.grain(0xF2EBD6)).box(x - 0.3, Math.min(mid, end), z - 0.3, x + 0.3, Math.max(mid, end), z + 0.3, HatModel.grain(0xFFFCF0));
    }
}
