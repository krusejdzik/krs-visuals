package pl.krs.visuals.effect;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.effect.Fatality.Show;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;

import java.util.Random;

import static pl.krs.visuals.effect.Figure.BODY;
import static pl.krs.visuals.effect.Figure.HEAD;
import static pl.krs.visuals.effect.Figure.LEFT_ARM;
import static pl.krs.visuals.effect.Figure.LEFT_LEG;
import static pl.krs.visuals.effect.Figure.PIXEL;
import static pl.krs.visuals.effect.Figure.RIGHT_ARM;
import static pl.krs.visuals.effect.Figure.RIGHT_LEG;

/** The rougher scenes of {@link Fatality}: a double of the winner takes the blocky stand-in apart. Cubes of one colour fly instead of blood. */
class Brutal {
    static final int BONE = 0xFFE9E2CF;
    static final HatModel LINK = new HatModel().box(-1.1, -2, -0.4, -0.5, 2, 0.4, HatModel.grain(0x7C828E)).box(0.5, -2, -0.4, 1.1, 2, 0.4, HatModel.grain(0x7C828E))
            .box(-0.5, 1.4, -0.4, 0.5, 2, 0.4, HatModel.grain(0x9AA1AE)).box(-0.5, -2, -0.4, 0.5, -1.4, 0.4, HatModel.grain(0x5E636D));
    final Fatality f;

    Brutal(Fatality f) { this.f = f; }

    // ------------------------------------------------------------------ tools

    static Vec3d front(double yaw) { return new Vec3d(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw))); }
    static Vec3d right(double yaw) { return new Vec3d(-Math.cos(Math.toRadians(yaw)), 0, -Math.sin(Math.toRadians(yaw))); }

    /** A point given in pixels of a figure, in the world. */
    static Vec3d world(Vec3d feet, double yaw, Matrix4f pose, double x, double y, double z) {
        Vector3f p = new Vector3f((float) x, (float) y, (float) z);
        if (pose != null) pose.transformPosition(p);
        p.mul((float) PIXEL).rotate(Fx.facing((float) yaw));
        return feet.add(p.x, p.y, p.z);
    }

    /** A plain box in the pixels of a figure. */
    static void block(Render3D.Ctx c, Show s, Vec3d feet, double yaw, Matrix4f pose, double x0, double y0, double z0, double x1, double y1, double z1, int color) {
        MatrixStack m = c.matrices;
        m.push();
        m.translate(feet.x - c.camera.x, feet.y - c.camera.y, feet.z - c.camera.z);
        m.multiply(Fx.facing((float) yaw));
        m.scale((float) PIXEL, (float) PIXEL, (float) PIXEL);
        if (pose != null) m.multiplyPositionMatrix(pose);
        m.translate((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2);
        m.scale((float) (x1 - x0), (float) (y1 - y0), (float) (z1 - z0));
        Fatality.PLAIN.draw(m, c.buffer(Fx.solid()), s.light, color, 255);
        m.pop();
    }

    int red(double k) { return HatModel.shade(f.splashColor(), (float) k); }

    /** Spurts in beats from a wound, weaker with time. */
    void spurt(Show s, double t, double since, Vec3d at, Vec3d way, double power) {
        double b = t - since;
        if (b < 0 || (int) (t * 50) == (int) (s.before * 50)) return;
        double beat = Math.max(0, Math.sin(b * 13 + 0.6)) * Math.max(0.2, 1 - b * 0.8);
        if (beat > 0.1) f.splash(at, way, (int) (2 + beat * 5 * power), (1.2 + 2.4 * beat) * power);
    }

    void tear(Show s, Vec3d at, Vec3d way, int n, double speed) {
        f.splash(at, way, n, speed);
        f.sound(s, SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.35, 1.5);
        f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.7);
    }

    /** Mobs have no skin to cut, so they only shake and burst. */
    boolean mob(Render3D.Ctx c, Show s, double t, double burst) {
        if (s.figure != null) return false;
        if (t < burst) f.body(c, s, s.feet, (q, m) -> m.x = (float) (Math.sin(t * 60) * 0.8 * Fx.part(t, 0.5, 0.8)));
        if (Fatality.at(s, t, burst)) {
            f.shatter(s, s.feet, 2.6, 1.2, 1.2, 0xFFFFFF);
            tear(s, s.feet.add(0, s.height / 2, 0), new Vec3d(0, 1, 0), 110, 3.6);
        }
        return true;
    }

    /** What is left falls apart at the end. */
    void finish(Show s, double t, Vec3d where) {
        if (!Fatality.at(s, t, 2.95)) return;
        s.figure.tall = 0.35f;
        s.figure.broad = 1.5f;
        f.shatter(s, where, 1.6, 1.2, 0.9, 0xFFFFFF);
        f.splash(where.add(0, 0.2, 0), new Vec3d(0, 1, 0), 60, 3);
        f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.5);
    }

    /** The double of the winner, put together from tiles and taken apart the same way. */
    void winner(Render3D.Ctx c, Show s, double t, Vec3d at, double yaw, double in, double out) {
        Figure d = s.killer;
        if (d == null) return;
        d.yaw = (float) yaw;
        double a = Fx.part(t, in, in + 0.25), b = Fx.part(t, out, out + 0.25);
        d.flash = (float) Math.max(1 - a, b);
        if (Fatality.at(s, t, in) || Fatality.at(s, t, out + 0.2)) f.sparkle(at.add(0, 1, 0), 30, 3);
        if (a > 0 && b < 1) d.draw(c, at, 1, s.light, (q, m) ->
                m.k = (float) Math.min(Fx.part(a, q.rnd * 0.7, q.rnd * 0.7 + 0.3), 1 - Fx.part(b, q.rnd * 0.7, q.rnd * 0.7 + 0.3)));
    }

    /** Where a fist is; tilt counts from hanging down (0) over forward (90) to up (180). side is 1 for the right arm. */
    static Vec3d fist(Vec3d at, double yaw, double tilt, double side) {
        double a = Math.toRadians(tilt);
        return world(at, yaw, null, 6 * side, 22 - 11 * Math.cos(a), -11 * Math.sin(a));
    }

    static void arms(Figure d, double r, double l) { if (d != null) { d.tiltX[RIGHT_ARM] = (float) r; d.tiltX[LEFT_ARM] = (float) l; } }
    static void legs(Figure d, double r) { if (d != null) { d.tiltX[RIGHT_LEG] = (float) r; d.tiltX[LEFT_LEG] = (float) -r; } }
    static float rad(double deg) { return (float) Math.toRadians(deg); }

    /** Only some parts of a figure. */
    static Figure.Warp only(java.util.function.IntPredicate part) { return (q, m) -> { if (!part.test(q.part)) m.k = 0; }; }

    /** Down on the knees: the legs fold back and everything above sinks. */
    static void kneel(Figure v, double k) {
        for (int p : new int[]{HEAD, BODY, RIGHT_ARM, LEFT_ARM}) v.shift[p][1] = (float) (-8 * k);
        for (int p : new int[]{RIGHT_LEG, LEFT_LEG}) { v.tiltX[p] = (float) (-80 * k); v.shift[p][1] = (float) (-9.5 * k); }
    }

    // ------------------------------------------------------------------ scenes

    /** A fist through the chest comes back with the heart. */
    void heart(Render3D.Ctx c, Show s, double t, double k) {
        double hit = 0.66, rip = 1.4, squeeze = 2.35, yaw = s.yaw + 180;
        Vec3d front = front(s.yaw), chest = s.feet.add(0, 18.5 * PIXEL, 0);
        f.pool(c, s, t, k, 24, hit + 0.1);
        double wind = Fx.part(t, 0.35, 0.56), punch = Fx.in(Fx.part(t, 0.56, hit)), strain = Fx.part(t, 0.85, rip);
        double back = Fx.out(Fx.part(t, rip, rip + 0.2)), high = Fx.out(Fx.part(t, rip + 0.25, rip + 0.6));
        if (Fatality.at(s, t, hit)) {
            tear(s, chest.subtract(front.multiply(0.2)), front.multiply(-1).add(0, 0.25, 0), 70, 4.2);
            f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 0.8, 0.6);
        }
        if (Fatality.at(s, t, rip)) tear(s, chest.add(front.multiply(0.2)), front.add(0, 0.5, 0), 80, 3.4);
        if (!mob(c, s, t, rip + 0.35)) {
            Figure v = s.figure;
            double jolt = t < hit ? 0 : Math.exp(-(t - hit) * 5), fall = Fx.in(Fx.part(t, 1.85, 2.25)), alive = t < rip ? 1 : 0;
            v.pose = new Matrix4f().translate((float) (Math.sin(t * 70) * 0.35 * strain * alive), (float) (2 * fall), (float) (2.2 * jolt - 1.6 * strain * alive)).rotateX(rad(88 * fall + 7 * jolt));
            v.tiltX[HEAD] = (float) (-26 * Fx.part(t, hit, hit + 0.1) * (1 - fall) + Math.sin(t * 30) * 4 * strain * alive);
            v.tiltX[RIGHT_ARM] = (float) (60 * jolt + 30 * strain * alive + Math.sin(t * 34) * 8 * strain * alive);
            v.tiltX[LEFT_ARM] = (float) (50 * jolt + 34 * strain * alive + Math.sin(t * 37 + 1) * 8 * strain * alive);
            v.tiltZ[RIGHT_ARM] = (float) (55 * fall);
            v.tiltZ[LEFT_ARM] = (float) (-55 * fall);
            if (t < 2.95) {
                v.draw(c, s.feet, 1, s.light, null);
                if (t > hit) for (int side = -1; side <= 1; side += 2) {
                    block(c, s, s.feet, s.yaw, v.pose, -2, 16.5, side * 2.3 - 0.12, 2, 20.5, side * 2.3 + 0.12, red(0.55));
                    block(c, s, s.feet, s.yaw, v.pose, -1.2, 17.3, side * 2.3 - 0.16, 1.2, 19.7, side * 2.3 + 0.16, red(0.22));
                }
                Vec3d wound = world(s.feet, s.yaw, v.pose, 0, 18.5, -2.5), way = world(s.feet, s.yaw, v.pose, 0, 18.5, -12).subtract(wound).normalize();
                spurt(s, t, rip, wound, way.add(0, 0.5, 0), 1);
            }
            finish(s, t, s.feet.subtract(front.multiply(0.9)));
        }
        double tilt = -55 * wind + 145 * punch + 48 * high, near = 30 - 18 * punch + 11 * back;
        Vec3d at = s.feet.add(front.multiply(near * PIXEL)).subtract(right(yaw).multiply(6 * PIXEL));
        arms(s.killer, tilt, 20 * wind - 30 * punch);
        legs(s.killer, 26 * punch * (1 - back));
        winner(c, s, t, at, yaw, 0.08, 2.65);
        if (t > rip && t < squeeze) {
            double turn = (t - rip) * 15, beat = Math.pow(Math.max(0, Math.sin(turn)), 3), shrink = 1 - 0.35 * Fx.part(t, squeeze - 0.15, squeeze);
            Vec3d h = fist(at, yaw, tilt, 1).add(0, 0.13, 0).add(front(yaw).multiply(0.08));
            Fx.model(c, Shapes.HEART, h, Fx.facing((float) yaw), 0.036 * (1 + 0.28 * beat) * shrink, Fx.FULL, 0, 255);
            if ((int) (t * 12) != (int) (s.before * 12)) f.splash(h, new Vec3d(0, -0.2, 0), 2, 0.5);
            if ((int) (turn / Math.PI / 2) != (int) ((s.before - rip) * 15 / Math.PI / 2)) f.sound(s, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 0.9, 1.1);
        }
        if (Fatality.at(s, t, squeeze)) tear(s, fist(at, yaw, tilt, 1).add(0, 0.15, 0), new Vec3d(0, 0.6, 0), 70, 2.6);
    }

    /** Twisted round, pulled off together with the spine and thrown away. */
    void head(Render3D.Ctx c, Show s, double t, double k) {
        double grab = 0.5, rip = 1.5, toss = 2.3;
        Vec3d front = front(s.yaw), neck = s.feet.add(0, 24 * PIXEL, 0);
        f.pool(c, s, t, k, 24, rip);
        double turn = Fx.out(Fx.part(t, 0.62, 0.74)) * 60 + Fx.out(Fx.part(t, 0.86, 1.0)) * 120, strain = Fx.part(t, 1.05, rip), up = Fx.out(Fx.part(t, rip, rip + 0.3));
        if (Fatality.at(s, t, 0.64) || Fatality.at(s, t, 0.88)) f.sound(s, SoundEvents.ENTITY_SKELETON_STEP, 1, 0.5);
        if (Fatality.at(s, t, 0.89)) { f.sound(s, SoundEvents.ENTITY_ITEM_BREAK.value(), 0.5, 0.6); f.splash(neck, new Vec3d(0, 0.4, 0), 14, 2); }
        if (Fatality.at(s, t, rip)) { tear(s, neck, new Vec3d(0, 1, 0), 95, 4.2); f.splash(neck, front, 30, 2.4); }
        Vec3d at = s.feet.subtract(front.multiply((11 + 8 * up) * PIXEL));
        double shiver = Math.sin(t * 60) * 2 * strain * (1 - up);
        double reach = 112 * Fx.out(Fx.part(t, 0.32, grab)) + 10 * strain + 45 * up - 75 * Fx.part(t, toss, toss + 0.15);
        arms(s.killer, reach + shiver, reach - shiver);
        legs(s.killer, -20 * strain * (1 - up));
        if (!mob(c, s, t, rip)) {
            Figure v = s.figure;
            double sink = Fx.in(Fx.part(t, 1.7, 1.95)), topple = Fx.in(Fx.part(t, 2.1, 2.45)), alive = t < 0.88 ? 1 : 0, held = Fx.part(t, grab, grab + 0.12);
            kneel(v, sink);
            v.pose = new Matrix4f().translate((float) (Math.sin(t * 66) * 0.3 * strain * (1 - up)), (float) (2 * topple), (float) (-2 * topple)).rotateX(rad(-86 * topple));
            v.tiltX[RIGHT_ARM] = (float) ((110 * held + Math.sin(t * 40) * 14) * alive + 12);
            v.tiltX[LEFT_ARM] = (float) ((118 * held + Math.sin(t * 43) * 14) * alive + 8);
            v.tiltY[HEAD] = (float) -turn;
            v.shift[HEAD][1] = (float) (1.8 * strain);
            if (t < rip) {
                v.draw(c, s.feet, 1, s.light, null);
                if (strain > 0) block(c, s, s.feet, s.yaw, v.pose, -1.6, 23.5, -1.6, 1.6, 24 + 1.8 * strain, 1.6, red(0.6));
            } else if (t < 2.95) {
                double low = v.shift[BODY][1];
                v.draw(c, s.feet, 1, s.light, only(p -> p != HEAD));
                block(c, s, s.feet, s.yaw, v.pose, -2.4, 23.9 + low, -1.7, 2.4, 24.25 + low, 1.7, red(0.75));
                block(c, s, s.feet, s.yaw, v.pose, -0.8, 23.9 + low, -0.8, 0.8, 24.4 + low, 0.8, red(0.25));
                Vec3d n = world(s.feet, s.yaw, v.pose, 0, 24.3 + low, 0), way = world(s.feet, s.yaw, v.pose, 0, 34 + low, 0).subtract(n).normalize();
                spurt(s, t, rip, n, way, 1.4);
                trophy(c, s, t, at, reach, toss);
            }
            finish(s, t, s.feet.add(front.multiply(0.7)));
        }
        winner(c, s, t, at, s.yaw, 0.08, 2.65);
    }

    /** The head with the spine hanging from it, first in the raised hands, then thrown in an arc. */
    private void trophy(Render3D.Ctx c, Show s, double t, Vec3d at, double reach, double toss) {
        Figure v = s.figure;
        Vec3d hold = fist(at, s.yaw, t < toss ? reach : 167, 1).lerp(fist(at, s.yaw, t < toss ? reach : 167, -1), 0.5), base = hold.subtract(0, 28 * PIXEL, 0);
        double u = t - toss, spin = 0;
        if (u > 0) {
            double ground = s.feet.y - 24 * PIXEL, land = (1.6 + Math.sqrt(1.6 * 1.6 + 36 * (base.y - ground))) / 18, after = Math.max(0, u - land);
            Vec3d way = front(s.yaw).add(right(s.yaw).multiply(0.5)).multiply(2.4 * Math.min(u, land) + 0.35 * Fx.out(after * 3));
            double y = u < land ? base.y + 1.6 * u - 9 * u * u : ground + Math.abs(Math.sin(after * 12)) * 0.12 * Math.exp(-after * 6);
            base = new Vec3d(base.x + way.x, y, base.z + way.z);
            spin = Math.min(u, land) * 420;
            if (Fatality.at(s, t, toss + land)) f.splash(base.add(0, 24 * PIXEL, 0), new Vec3d(0, 0.7, 0), 20, 1.8);
        } else if ((int) (t * 16) != (int) (s.before * 16)) f.splash(hold.subtract(0, 0.5, 0), new Vec3d(0, -0.3, 0), 3, 0.6);
        Matrix4f keep = v.pose;
        v.shift[HEAD][1] = 0;
        v.pose = u > 0 ? new Matrix4f().translate(0, 28, 0).rotateX(rad(-spin)).translate(0, -28, 0) : null;
        v.draw(c, base, 1, s.light, only(p -> p == HEAD));
        block(c, s, base, s.yaw, v.pose, -2, 23.75, -2, 2, 24, 2, red(0.6));
        for (int i = 0; i < 9; i++) {
            double sway = Math.sin(t * 10 - i * 0.55) * i * 0.22, y = 23.4 - i * 1.35, w = 1.15 - i * 0.06;
            block(c, s, base, s.yaw, v.pose, sway - w, y - 0.5, -w, sway + w, y + 0.5, w, i % 3 == 2 ? red(0.8) : BONE);
            block(c, s, base, s.yaw, v.pose, sway - 0.4, y - 1, -0.4, sway + 0.4, y - 0.4, w + 0.5, red(0.6));
        }
        v.pose = keep;
    }

    /** One leap from behind with a huge sword, and two halves fall to both sides. */
    void split(Render3D.Ctx c, Show s, double t, double k) {
        double cut = 1.0, open = 1.3, yaw = s.yaw;
        Vec3d front = front(s.yaw).negate(), side = right(s.yaw);
        f.pool(c, s, t, k, 30, open);
        double leap = Fx.part(t, 0.45, cut), slam = Fx.in(Fx.part(t, 0.84, cut)), down = Fx.part(t, cut, cut + 0.1);
        if (Fatality.at(s, t, 0.45)) f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7, 0.6);
        if (Fatality.at(s, t, cut)) {
            f.sound(s, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.3, 1.8);
            f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1, 0.6);
            f.dust(s, 18, 4, 0xB9BDC6);
        }
        double flash = Fx.part(t, cut - 0.02, cut) * (1 - Fx.part(t, cut, open + 0.15));
        if (flash > 0) {
            int hot = 0xFFFFFF | (int) (255 * flash) << 24;
            Lines3D.line(c, s.feet.add(0, 2.5, 0), s.feet.add(0, 0.02, 0), 0.02, 0.22 * flash, hot, f.col(0, flash));
            Lines3D.line(c, s.feet.subtract(front.multiply(1.6 * k)).add(0, 0.03, 0), s.feet.add(front.multiply(1.2 * k)).add(0, 0.03, 0), 0.02, 0.2 * flash, f.col(0.3, 0), hot);
        }
        if (Fatality.at(s, t, open)) {
            for (int i = 0; i < 8; i++) f.splash(s.feet.add(0, 0.25 + i * 0.22, 0), (i % 2 == 0 ? front : front.multiply(-1)).add(0, 0.6, 0), 15, 3.2);
            f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_BREAK, 1, 0.6);
        }
        if (!mob(c, s, t, open)) {
            halves(c, s, t, cut, open);
            if (Fatality.at(s, t, 2.05)) {
                f.sound(s, SoundEvents.BLOCK_SLIME_BLOCK_FALL, 1, 0.6);
                f.splash(s.feet.add(side), new Vec3d(0, 0.8, 0), 20, 2);
                f.splash(s.feet.subtract(side), new Vec3d(0, 0.8, 0), 20, 2);
            }
            finish(s, t, s.feet);
        }
        double tilt = (t < 0.84 ? 195 * Fx.out(Fx.part(t, 0.3, 0.6)) : 195 - 135 * slam) - 40 * Fx.part(t, 1.6, 1.9);
        Vec3d at = s.feet.add(front.multiply((38 - 13 * leap) * PIXEL)).add(0, Math.sin(Math.PI * Math.pow(leap, 1.15)) * 1.15, 0);
        arms(s.killer, tilt, tilt);
        legs(s.killer, leap > 0 && leap < 1 ? 35 : 28 * down * (1 - Fx.part(t, 1.5, 1.8)));
        winner(c, s, t, at, yaw, 0.08, 2.6);
        double size = 0.056 * k * Fx.part(t, 0.25, 0.45) * (1 - Fx.part(t, 2.5, 2.65));
        if (size <= 0) return;
        double a = Math.toRadians(tilt);
        Vec3d hand = fist(at, yaw, tilt, 1).lerp(fist(at, yaw, tilt, -1), 0.5), along = world(Vec3d.ZERO, yaw, null, 0, -Math.cos(a), -Math.sin(a)).multiply(1 / PIXEL);
        Fx.model(c, Shapes.GREAT_SWORD, hand.add(along.multiply(11 * size)), Fx.facing((float) yaw).rotateX((float) (a + Math.PI)), size, Fx.FULL, f.accent(), 255);
        if (slam > 0 && t < cut + 0.15) Lines3D.line(c, hand.add(along.multiply(5 * size)), hand.add(along.multiply(27 * size)), 0.02, 0.35, f.col(0, 0.2), f.col(0.4, 0.9));
    }

    private void halves(Render3D.Ctx c, Show s, double t, double cut, double open) {
        Figure v = s.figure;
        double part = Fx.out(Fx.part(t, open, open + 0.35)), fall = Fx.in(Fx.part(t, open + 0.2, 2.05)), afraid = Fx.out(Fx.part(t, 0.5, 0.75));
        v.tiltX[RIGHT_ARM] = v.tiltX[LEFT_ARM] = (float) (130 * afraid * (1 - Fx.part(t, cut, open)));
        v.tiltX[HEAD] = (float) (22 * afraid * (1 - Fx.part(t, cut, cut + 0.1)));
        if (t < 2.95) for (int side = -1; side <= 1; side += 2) {
            int half = side;
            double bounce = fall >= 1 ? Math.abs(Math.sin((t - 2.05) * 13)) * 5 * Math.exp(-(t - 2.05) * 7) : 0;
            v.pose = new Matrix4f().translate((float) (side * (4 + 1.8 * part)), 0, 0).rotateZ(rad(-side * (88 * fall - bounce))).translate(-side * 4, 0, 0);
            v.draw(c, s.feet, 1, s.light, (q, m) -> { if (q.x * half < 0) m.k = 0; });
            if (part <= 0) continue;
            inside(c, s, v.pose, side);
            Vec3d wound = world(s.feet, s.yaw, v.pose, 0, 20, 0), way = world(s.feet, s.yaw, v.pose, -side * 10, 20, 0).subtract(wound).normalize();
            spurt(s, t, open, wound, way.add(0, 0.4, 0), 0.9);
        }
        v.pose = null;
    }

    /** What is seen where a figure was cut lengthwise. */
    void inside(Render3D.Ctx c, Show s, Matrix4f pose, int side) {
        // the inside: flat and blocky, with a line of bone
        double x0 = side > 0 ? 0 : -0.3, x1 = side > 0 ? 0.3 : 0;
        block(c, s, s.feet, s.yaw, pose, x0, 12, -1.9, x1, 24, 1.9, red(0.75));
        block(c, s, s.feet, s.yaw, pose, x0, 24, -3.9, x1, 31.9, 3.9, red(0.65));
        block(c, s, s.feet, s.yaw, pose, x0 - 0.06, 12, 0.5, x1 + 0.06, 25, 1.4, BONE);
        block(c, s, s.feet, s.yaw, pose, x0 - 0.06, 26, -2.6, x1 + 0.06, 30.6, 2.6, 0xFFE7A3A8);
        block(c, s, s.feet, s.yaw, pose, x0 - 0.06, 16, -1.2, x1 + 0.06, 19, 0.2, red(0.4));
    }

    private static final double[] LEVELS = {0, 6, 12, 18, 24, 28, 33};

    /** Too fast to follow; the victim only notices when the sword is put away. */
    void cuts(Render3D.Ctx c, Show s, double t, double k) {
        double begin = 0.45, each = 0.17, fallAt = 2.0;
        int n = 7;
        f.pool(c, s, t, k, 30, fallAt - 0.5);
        Random r = new Random(s.seed);
        double spin = r.nextDouble() * 6, pause = begin + n * each;
        for (int i = 0; i < n; i++) dash(c, s, t, k, begin + i * each, spin + i * 2.4, (r.nextDouble() - 0.5) * 1.5, 0.55 + r.nextDouble() * 1.1, i);
        if (Fatality.at(s, t, fallAt - 0.06)) f.sound(s, SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), 1, 1.6);
        if (Fatality.at(s, t, fallAt)) {
            for (int i = 1; i < 6; i++) f.splash(s.feet.add(0, LEVELS[i] * PIXEL, 0), new Vec3d(0, 0.5, 0), 24, 3);
            tear(s, s.feet.add(0, 1.2, 0), new Vec3d(0, 1, 0), 30, 3.6);
        }
        if (!mob(c, s, t, fallAt)) {
            Figure v = s.figure;
            double stiff = Fx.part(t, begin, begin + 0.1);
            v.tiltZ[RIGHT_ARM] = (float) (8 * stiff);
            v.tiltZ[LEFT_ARM] = (float) (-8 * stiff);
            if (t < fallAt) {
                v.pose = new Matrix4f().translate((float) (t < pause && t > begin ? Math.sin(t * 90) * 0.5 : 0), 0, 0);
                v.draw(c, s.feet, 1, s.light, null);
            } else if (t < 2.95) for (int i = 0; i < 6; i++) slice(c, s, i, t - fallAt - 0.03 * (5 - i), spin + i * 2.2);
            v.pose = null;
            finish(s, t, s.feet);
        }
        if (t < pause) return;
        arms(s.killer, 70 * (1 - Fx.part(t, 1.75, fallAt - 0.05)), 40 * (1 - Fx.part(t, fallAt, fallAt + 0.2)));
        legs(s.killer, 12);
        winner(c, s, t, s.feet.add(front(s.yaw).multiply(1.9)).add(right(s.yaw).multiply(0.9)), s.yaw, pause, 2.65);
    }

    /** One run through the victim: a line of light and a few fading images of the double. */
    private void dash(Render3D.Ctx c, Show s, double t, double k, double when, double a, double tilt, double high, int i) {
        Vec3d way = new Vec3d(Math.cos(a), 0, Math.sin(a)), mid = s.feet.add(0, high, 0);
        if (Fatality.at(s, t, when + 0.05)) {
            f.sound(s, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7, 1.2 + i * 0.1);
            f.splash(mid, way.add(0, 0.3, 0), 12, 3);
        }
        double line = Fx.part(t, when, when + 0.06) * (1 - Fx.part(t, when + 0.06, when + 0.42)), u = (t - when) / 0.11;
        if (line > 0) {
            Vec3d along = way.add(0, tilt, 0).normalize().multiply(1.5 * k);
            int hot = 0xFFFFFF | (int) (255 * line) << 24;
            Vec3d[] p = new Vec3d[9];
            for (int j = 0; j <= 8; j++) p[j] = mid.subtract(along).lerp(mid.add(along), j / 8.0).add(0, 0.16 * Math.sin(Math.PI * j / 8), 0);
            Lines3D.path(c, p, 0.018 * line, 0.16 * line, false, j -> j == 0 || j == 8 ? f.col(0, 0) : j > 2 && j < 6 ? hot : f.col(j * 0.1, line));
        }
        Figure d = s.killer;
        if (d == null || u < 0 || u >= 1.6) return;
        d.yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        d.flash = 0.25f;
        legs(d, 45);
        for (int g = 0; g < 4; g++) {
            double q = Fx.clamp(u - g * 0.16);
            arms(d, 100 - 130 * q, -40);
            d.alpha = (int) ((g == 0 ? 200 : 110 - g * 28) * (1 - Fx.part(u, 1, 1.6)));
            if (d.alpha > 4) d.draw(c, s.feet.add(way.multiply(-2.3 + 4.6 * q)), 1, s.light, null);
        }
        d.alpha = 255;
    }

    /** One of the six slices sliding off the others and landing. u is the time since it came loose. */
    private void slice(Render3D.Ctx c, Show s, int i, double u, double a) {
        Figure v = s.figure;
        double lo = LEVELS[i], hi = LEVELS[i + 1], mid = (lo + hi) / 2, slide = Fx.out(u / 0.7) * (3 + i * 2.6), rest = (hi - lo) / 2 + (i % 3) * 1.2, turn = Fx.part(u, 0, 0.5);
        double y = Math.max(Math.min(rest, mid), mid - Math.pow(Math.max(0, u), 2) * 130);
        v.pose = new Matrix4f().translate((float) (Math.cos(a) * slide), (float) y, (float) (Math.sin(a) * slide)).rotateY((float) (turn * (i - 2.5) * 0.5))
                .rotateZ((float) (turn * (i % 2 == 0 ? 0.16 : -0.16))).translate(0, (float) -mid, 0);
        v.draw(c, s.feet, 1, s.light, (q, m) -> { if (q.y < lo || q.y >= hi) m.k = 0; });
        for (double cap : new double[]{lo, hi}) {
            if (cap == 0 || cap > 32) continue;
            double in = cap == lo ? 0.12 : -0.12, d = i >= 4 ? 3.9 : 1.95;
            block(c, s, s.feet, s.yaw, v.pose, -3.9, cap + in - 0.1, -d, 3.9, cap + in + 0.1, d, red(0.7));
            block(c, s, s.feet, s.yaw, v.pose, -0.9, cap + in - 0.16, -0.6, 0.9, cap + in + 0.16, 0.9, cap >= 12 ? BONE : red(0.5));
        }
    }

    /** Chains from the ground lift the victim and pull in four directions. */
    void chains(Render3D.Ctx c, Show s, double t, double k) {
        double catchAt = 0.5, yaw = s.yaw;
        Vec3d front = front(s.yaw), side = right(s.yaw);
        f.pool(c, s, t, k, 28, 1.6);
        int[] part = {RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG};
        double[] rip = {1.5, 1.5, 1.95, 1.95}, jx = {5, -5, 2, -2}, jy = {22, 22, 12, 12}, spread = {118, -118, 40, -40}, ex = {1, -1, 0, 0};
        double lift = 15 * Fx.out(Fx.part(t, 0.65, 1.05)), drop = Fx.in(Fx.part(t, 2.05, 2.35)), strain = Fx.part(t, 1.0, 1.5), y = lift * (1 - drop);
        Figure v = s.figure;
        if (Fatality.at(s, t, 0.15)) f.sound(s, SoundEvents.BLOCK_PORTAL_TRIGGER, 0.25, 1.8);
        if (Fatality.at(s, t, catchAt)) f.sound(s, SoundEvents.BLOCK_CHAIN_PLACE, 1, 0.8);
        if (Fatality.at(s, t, 1.0)) f.sound(s, SoundEvents.BLOCK_CHAIN_STEP, 1, 0.6);
        if (v != null) {
            double alive = t < 2 ? 1 : 0;
            v.pose = new Matrix4f().translate((float) (Math.sin(t * 64) * 0.5 * strain * (1 - drop)), (float) (y + 2 * drop), (float) (12 * drop)).rotateX(rad(-84 * drop));
            v.tiltX[HEAD] = (float) (-20 * strain * (1 - drop) + Math.sin(t * 28) * 10 * strain * alive);
            v.tiltZ[HEAD] = (float) (Math.sin(t * 23) * 8 * strain * alive);
        }
        for (int i = 0; i < 4; i++) {
            Vec3d hole = s.feet.add(side.multiply(i % 2 == 0 ? 1.75 * k : -1.75 * k)).add(front.multiply(i < 2 ? -0.9 * k : 0.9 * k)).add(0, 0.02, 0);
            double gate = Fx.pop(Fx.part(t, 0.12 + i * 0.04, 0.4)) * (1 - Fx.part(t, 2.5, 2.75));
            if (gate > 0.01) {
                Render3D.ring(c, Render3D.QUADS, hole.x, hole.y, hole.z, 0, 0.3 * gate, 24, q -> 0xF0050308);
                Render3D.glowRing(c, hole.x, hole.y + 0.02, hole.z, 0.31 * gate, 0.015, 0.14, 32, q -> f.col(q / 1000.0 + t, 0.9));
            }
            double held = Fx.out(Fx.part(t, 0.5, 0.95)), b = t - rip[i], angle = Math.toRadians(spread[i] * held), gone = Fx.in(Fx.part(b, 0, 0.42));
            // the wrist or ankle: the end of the limb turned around its joint
            double wx = jx[i] + ex[i] * Math.cos(angle) + 10 * Math.sin(angle), wy = jy[i] + ex[i] * Math.sin(angle) - 10 * Math.cos(angle);
            Matrix4f hang = new Matrix4f().translate(0, (float) (b > 0 ? lift : y), 0);
            Vec3d wrist = world(s.feet, s.yaw, hang, wx, wy, 0), joint = world(s.feet, s.yaw, hang, jx[i], jy[i], 0), end = wrist.lerp(hole, gone);
            if (Fatality.at(s, t, rip[i])) tear(s, joint, hole.subtract(joint).normalize().add(0, 0.5, 0), 60, 3.4);
            double out = Fx.out(Fx.part(t, 0.3, catchAt));
            if (out > 0 && gone < 1) chain(c, s, t, hole, hole.lerp(end, out), strain < 1 && b < 0 ? 0.12 * (1 - strain) : 0);
            if (b > 0) spurt(s, t, rip[i], v == null ? joint : world(s.feet, s.yaw, v.pose, jx[i], jy[i], 0), side.multiply(i % 2 == 0 ? 1 : -1).add(0, 0.4, 0), 0.9);
            if (v == null) continue;
            int p = part[i];
            v.tiltZ[p] = (float) Math.toDegrees(angle);
            if (b < 0 || gone >= 1) continue;
            // the torn limb goes down the hole with its chain
            Matrix4f keep = v.pose;
            v.pose = hang;
            v.draw(c, s.feet.add(end.subtract(wrist)), 1, s.light, (q, m) -> m.k = q.part == p ? (float) (1 - 0.6 * gone) : 0);
            v.pose = keep;
        }
        if (!mob(c, s, t, 1.6)) {
            if (t < 2.95) {
                v.draw(c, s.feet, 1, s.light, only(p -> p == HEAD || p == BODY || t < rip[p == RIGHT_ARM || p == LEFT_ARM ? 0 : 2]));
                for (int i = 0; i < 4; i++) if (t > rip[i]) {
                    double x = i < 2 ? jx[i] * 0.8 : jx[i], w = i < 2 ? 0.25 : 1.7;
                    block(c, s, s.feet, s.yaw, v.pose, x - w, i < 2 ? 20.2 : 11.8, -1.6, x + w, i < 2 ? 23.6 : 12.2, 1.6, red(0.65));
                }
            }
            finish(s, t, s.feet);
        }
        double raise = Fx.out(Fx.part(t, 0.4, 0.65)), lower = 1 - Fx.part(t, 2.2, 2.5);
        double pull = Fx.out(Fx.part(t, 1.42, 1.5)) * (1 - Fx.part(t, 1.6, 1.8)) + Fx.out(Fx.part(t, 1.87, 1.95)) * (1 - Fx.part(t, 2.15, 2.4));
        double tilt = 100 * raise * lower + 45 * pull;
        Vec3d at = s.feet.subtract(front.multiply(1.7)).add(side.multiply(1.0)), palm = fist(at, yaw, tilt, 1);
        arms(s.killer, tilt, 0);
        legs(s.killer, 10 * raise);
        winner(c, s, t, at, yaw, 0.05, 2.65);
        if (raise > 0 && lower > 0) Render3D.glowDot(c, palm.x, palm.y, palm.z, 0.16 + 0.2 * pull, f.col(t, 0.8 * raise * lower));
    }

    /** Links from the ground to a limb; sag is how much a loose chain hangs through. */
    static void chain(Render3D.Ctx c, Show s, double t, Vec3d from, Vec3d to, double sag) {
        Vec3d d = to.subtract(from);
        double len = d.length(), step = 0.15;
        if (len < 0.05) return;
        Vec3d dir = d.multiply(1 / len);
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z);
        for (int j = 0; j * step < len; j++)
            Fx.model(c, LINK, to.subtract(dir.multiply(j * step)).subtract(0, sag * Math.sin(Math.PI * j * step / len), 0), new Quaternionf(q).rotateY(j % 2 * 1.5708f), 0.045, s.light, 0, 255);
    }
}
