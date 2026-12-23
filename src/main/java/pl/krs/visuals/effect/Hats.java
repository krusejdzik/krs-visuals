package pl.krs.visuals.effect;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.effect.HatModel.Side;
import pl.krs.visuals.render.Render3D;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.accentGrain;
import static pl.krs.visuals.effect.HatModel.grain;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Blocky hats lit by the world like the player's skin. All designs are original. Loose parts lag behind the movement. */
final class Hats {
    static final String[] NAMES = {"Royal crown", "Witch", "Winter", "Top hat", "Miner", "Propeller", "Mushroom", "Slime",
            "TNT", "Chicken", "Flowers", "Cat ears", "Horns", "Beacon"};
    /** Height in pixels, so the halo can float above the hat. */
    private static final Map<String, Float> HEIGHT = Map.ofEntries(Map.entry("Royal crown", 4f), Map.entry("Witch", 10f), Map.entry("Winter", 7f),
            Map.entry("Top hat", 7f), Map.entry("Miner", 3f), Map.entry("Propeller", 5f), Map.entry("Mushroom", 5f), Map.entry("Slime", 8f),
            Map.entry("TNT", 11f), Map.entry("Chicken", 9f), Map.entry("Flowers", 1.5f), Map.entry("Cat ears", 4f), Map.entry("Horns", 5f), Map.entry("Beacon", 9f));

    private static final Identifier WHITE = Identifier.of("krsvisuals", "textures/white.png");
    static final double PIXEL = 0.9375 / 16;
    private static final int FULL = 0xF000F0;

    private Hats() {}

    /** How far the hat reaches above the head, in blocks. */
    static double height(String name, double scale) { return HEIGHT.getOrDefault(name, 0f) * PIXEL * scale; }

    // ------------------------------------------------------------------ movement

    /** Springs per player: how far loose parts hang back (degrees) and how much soft things are squashed. */
    static final class Sway {
        Vec3d pos;
        double at, back, backV, side, sideV, squash, squashV, spin, yaw, vy;
    }

    private static final Map<PlayerEntity, Sway> SWAY = new WeakHashMap<>();

    static Sway sway(PlayerEntity p, BodyPose pose, double now) {
        Sway s = SWAY.computeIfAbsent(p, k -> new Sway());
        double dt = now - s.at, yaw = Math.atan2(pose.headBack.x, -pose.headBack.z);
        if (s.pos == null || dt > 0.5 || dt < 0 || s.pos.squaredDistanceTo(pose.crown) > 16) {
            s.pos = pose.crown; s.at = now; s.yaw = yaw;
            return s;
        }
        if (dt < 0.0005) return s;
        Vec3d v = pose.crown.subtract(s.pos).multiply(1 / dt);
        double turn = Math.IEEEremainder(yaw - s.yaw, Math.PI * 2) / dt, jolt = (v.y - s.vy);
        s.vy = v.y; s.yaw = yaw; s.pos = pose.crown; s.at = now;
        double wantBack = clamp(v.dotProduct(pose.headBack) * -5 + v.y * -1.5, 26), wantSide = clamp(v.dotProduct(pose.headRight) * -5 + turn * 5, 26);
        s.squashV += clamp(jolt, 12) * 0.35;
        for (double left = Math.min(dt, 0.1); left > 0; left -= 0.008) {
            double h = Math.min(left, 0.008);
            s.backV += ((wantBack - s.back) * 120 - s.backV * 9) * h;
            s.back += s.backV * h;
            s.sideV += ((wantSide - s.side) * 120 - s.sideV * 9) * h;
            s.side += s.sideV * h;
            s.squashV += (-s.squash * 260 - s.squashV * 8) * h;
            s.squash = clamp(s.squash + s.squashV * h, 0.22);
        }
        s.spin = (s.spin + dt * (220 + Math.min(1400, v.length() * 190))) % 360;
        return s;
    }

    private static double clamp(double v, double max) { return Math.max(-max, Math.min(max, v)); }

    // ------------------------------------------------------------------ drawing

    /** Draws boxes of one hat; every part is placed relative to the current matrix. */
    private static final class Pen {
        final Render3D.Ctx c;
        final MatrixStack m;
        final int light, accent;
        final Sway s;
        final double t;
        /** Undoes the matrix of the world, which the glow drawn later applies again. */
        final Matrix4f toWorld;
        /** Glow is drawn when the matrix of the hat is gone. */
        final List<Runnable> glow = new ArrayList<>();

        Pen(Render3D.Ctx c, int light, int accent, Sway s, double t) {
            this.c = c; this.m = c.matrices; this.light = light; this.accent = accent; this.s = s; this.t = t; this.toWorld = m.peek().getPositionMatrix().invert(new Matrix4f());
        }

        void solid(HatModel h) { h.draw(m, c.buffer(SOLID), light, accent, 255); }
        void glowing(HatModel h) { h.draw(m, c.buffer(SOLID), FULL, accent, 255); }
        void clear(HatModel h, int alpha, int light) { h.draw(m, c.buffer(CLEAR), light, accent, alpha); }
        void at(double x, double y, double z) { m.translate(x, y, z); }
        /** Positive tips the top backwards. */
        void tipBack(double deg) { m.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) deg)); }
        /** Positive tips the top to the player's right. */
        void tipRight(double deg) { m.multiply(RotationAxis.NEGATIVE_Z.rotationDegrees((float) deg)); }
        void turn(double deg) { m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) deg)); }
        Vec3d world(double x, double y, double z) {
            Vector3f v = m.peek().getPositionMatrix().transformPosition((float) x, (float) y, (float) z, new Vector3f());
            toWorld.transformPosition(v);
            return new Vec3d(v.x, v.y, v.z);
        }
    }

    private static RenderLayer SOLID, CLEAR;

    static void draw(Render3D.Ctx c, PlayerEntity p, String name, double scale, int accent) {
        BodyPose pose = BodyPose.of(p, c.tickDelta);
        if (pose == null) return;
        if (SOLID == null) { SOLID = RenderLayers.entityCutoutNoCull(WHITE); CLEAR = RenderLayers.entityTranslucent(WHITE); }
        double now = System.nanoTime() / 1e9;
        Sway s = sway(p, pose, now);
        int light = WorldRenderer.getLightmapCoordinates(p.getEntityWorld(), BlockPos.ofFloored(p.getCameraPosVec(c.tickDelta)));
        boolean helmet = !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        float k = (float) (PIXEL * scale * (helmet ? 1.14 : 1));
        MatrixStack m = c.matrices;
        Pen pen = new Pen(c, light, accent, s, now % 3600);
        m.push();
        Vec3d at = pose.crown.add(pose.headUp.multiply(helmet ? PIXEL : 0)).subtract(c.camera);
        m.translate(at.x, at.y, at.z);
        m.multiply(new Quaternionf().setFromNormalized(new Matrix3f(v(pose.headRight), v(pose.headUp), v(pose.headBack))));
        m.scale(k, k, k);
        switch (name) {
            case "Royal crown" -> crown(pen);
            case "Witch" -> witch(pen);
            case "Winter" -> winter(pen);
            case "Top hat" -> topHat(pen);
            case "Miner" -> miner(pen);
            case "Propeller" -> propeller(pen);
            case "Mushroom" -> mushroom(pen);
            case "Slime" -> slime(pen);
            case "TNT" -> tnt(pen);
            case "Chicken" -> chicken(pen);
            case "Flowers" -> flowers(pen);
            case "Cat ears" -> cat(pen);
            case "Horns" -> horns(pen);
            case "Beacon" -> beacon(pen);
            default -> { }
        }
        m.pop();
        pen.glow.forEach(Runnable::run);
    }

    private static Vector3f v(Vec3d d) { return new Vector3f((float) d.x, (float) d.y, (float) d.z); }

    private static void dot(Pen p, Vec3d cam, double r, int argb) {
        p.glow.add(() -> Render3D.glowDot(p.c, cam.x + p.c.camera.x, cam.y + p.c.camera.y, cam.z + p.c.camera.z, r, argb));
    }

    // ------------------------------------------------------------------ royal crown

    private static final HatModel CROWN = new HatModel(), CROWN_GEMS = new HatModel();
    static {
        HatModel.Paint gold = (s, u, v, w, h) -> s == Side.TOP ? shade(0xFFF2A0, 1) : shade(v == 0 ? 0xFFE26A : v == h - 1 ? 0xC98A1E : 0xF2B92E, 1 + (noise(u, v, w) - 0.5f) * 0.14f);
        double o = 5, i = 4.1;
        CROWN.box(-o, -1.2, -o, o, 1.3, -i, gold).box(-o, -1.2, i, o, 1.3, o, gold).box(-o, -1.2, -i, -i, 1.3, i, gold).box(i, -1.2, -i, o, 1.3, i, gold);
        for (int sx = -1; sx <= 1; sx++) for (int sz = -1; sz <= 1; sz++) {
            if (sx == 0 && sz == 0) continue;
            double x = sx * 4.4, z = sz * 4.4, wx = sx == 0 ? 1.4 : .6, wz = sz == 0 ? 1.4 : .6, top = sx != 0 && sz != 0 ? 3.6 : 2.6;
            CROWN.box(x - wx, 1.3, z - wz, x + wx, top, z + wz, gold);
            if (sx == 0 || sz == 0) CROWN.box(x - wx * .5, top, z - wz * .5, x + wx * .5, top + .9, z + wz * .5, gold);
        }
        CROWN.box(-4.1, -.2, -4.1, 4.1, .7, 4.1, grain(0x8E1B2E));
        HatModel.Paint gem = (s, u, v, w, h) -> accent(v == 0 && u == 0 ? 255 : 205);
        CROWN_GEMS.box(-1, -.8, -5.5, 1, 1, -5, gem).box(-1, -.8, 5, 1, 1, 5.5, gem);
        for (int z : new int[]{-1, 1}) for (int x : new int[]{-1, 1}) {
            CROWN_GEMS.box(x * 3.2 - .5, -.4, z * 5.2 - .2, x * 3.2 + .5, .6, z * 5.2 + .2, grain(x > 0 ? 0x2BD66B : 0xE33A3A));
            CROWN_GEMS.box(x * 5.2 - .2, -.4, z * 2.4 - .5, x * 5.2 + .2, .6, z * 2.4 + .5, grain(z > 0 ? 0x4FD9E8 : 0xB06CF0));
        }
    }

    private static void crown(Pen p) {
        p.solid(CROWN);
        p.solid(CROWN_GEMS);
        // a glint jumps from tip to tip
        int k = (int) (p.t * 1.3) & 3;
        double f = p.t * 1.3 % 1, g = Math.sin(Math.PI * f);
        double[][] tips = {{-4.4, -4.4}, {4.4, -4.4}, {4.4, 4.4}, {-4.4, 4.4}};
        dot(p, p.world(tips[k][0], 3.7, tips[k][1]), 0.05 + 0.05 * g, (int) (200 * g) << 24 | 0xFFF3C0);
    }

    // ------------------------------------------------------------------ witch and winter hat

    private static final HatModel WITCH_BRIM = new HatModel(), WINTER_BAND = new HatModel(), POMPOM = new HatModel();
    private static final HatModel[] WITCH = new HatModel[5], WINTER = new HatModel[4];
    private static final double[] WITCH_R = {4.7, 3.7, 2.7, 1.7, .8}, WINTER_R = {4.6, 3.7, 2.7, 1.6};
    static {
        HatModel.Paint cloth = (s, u, v, w, h) -> shade(0x3B2A57, (noise(u, v, w + s.ordinal()) > .86f ? 1.25f : 1) + (noise(u, v, 3) - .5f) * .16f);
        WITCH_BRIM.box(-7.5, -1, -6, 7.5, -.2, 6, cloth).box(-6, -1, -7.5, 6, -.2, -6, cloth).box(-6, -1, 6, 6, -.2, 7.5, cloth);
        WITCH_BRIM.box(-4.95, -.2, -4.95, 4.95, 1.3, 4.95, accentGrain(205));
        WITCH_BRIM.box(-1.5, -.5, -5.4, 1.5, 1.7, -4.9, (s, u, v, w, h) -> s == Side.FRONT && u == 1 && v == 1 ? 0xFF2A1F3D : shade(0xF2C23A, u == 0 ? 1.1f : .95f));
        for (int i = 0; i < 5; i++) WITCH[i] = new HatModel().box(-WITCH_R[i], -.4, -WITCH_R[i], WITCH_R[i], 2.4, WITCH_R[i], cloth);
        HatModel.Paint fluff = (s, u, v, w, h) -> shade(0xF4F7FA, .9f + noise(u, v, s.ordinal()) * .12f);
        WINTER_BAND.box(-5.2, -1.6, -5.2, 5.2, .8, 5.2, fluff);
        HatModel.Paint red = grain(0xC3202C);
        for (int i = 0; i < 4; i++) WINTER[i] = new HatModel().box(-WINTER_R[i], -.4, -WINTER_R[i], WINTER_R[i], 2.1, WINTER_R[i], red);
        POMPOM.box(-1.5, -.6, -1.5, 1.5, 2.4, 1.5, fluff);
    }

    private static void witch(Pen p) {
        p.solid(WITCH_BRIM);
        p.at(0, -.2, 0);
        for (int i = 0; i < 5; i++) {
            if (i > 0) {
                p.at(0, 2, 0);
                p.tipBack(5 + i * 3 + (p.s.back * .32 + Math.sin(p.t * 1.7 - i * .7) * 1.4) * (.5 + i * .22));
                p.tipRight(-i * 2.5 + p.s.side * .32 * (.5 + i * .22));
            }
            p.solid(WITCH[i]);
        }
        dot(p, p.world(0, 2.8, 0), .09, p.accent & 0xFFFFFF | (int) (120 + 60 * Math.sin(p.t * 3)) << 24);
    }

    private static void winter(Pen p) {
        p.solid(WINTER_BAND);
        p.at(0, .8, 0);
        for (int i = 0; i < 4; i++) {
            if (i > 0) {
                p.at(0, 1.6, 0);
                p.tipBack(6 + p.s.back * .55);
                p.tipRight(20 + p.s.side * .6 + Math.sin(p.t * 1.5 - i * .6) * 1.2);
            }
            p.solid(WINTER[i]);
        }
        p.at(0, 1.8, 0);
        p.solid(POMPOM);
    }

    // ------------------------------------------------------------------ top hat, miner, propeller

    private static final HatModel TOP_HAT = new HatModel(), MINER = new HatModel(), LAMP = new HatModel(), CAP = new HatModel(), BLADES = new HatModel();
    static {
        HatModel.Paint black = (s, u, v, w, h) -> shade(0x2A2B33, (s == Side.TOP || s == Side.BOTTOM ? 1 : u == 1 || u == 2 ? 1.45f : 1) + (noise(u, v, s.ordinal()) - .5f) * .2f);
        TOP_HAT.box(-6.8, -1, -5.4, 6.8, -.2, 5.4, black).box(-5.4, -1, -6.8, 5.4, -.2, -5.4, black).box(-5.4, -1, 5.4, 5.4, -.2, 6.8, black);
        TOP_HAT.box(-4.65, -.2, -4.65, 4.65, 6, 4.65, black).box(-4.95, 6, -4.95, 4.95, 7, 4.95, black);
        TOP_HAT.box(-4.85, -.2, -4.85, 4.85, 1.6, 4.85, accentGrain(215));

        HatModel.Paint hull = (s, u, v, w, h) -> shade(s != Side.TOP && v == h - 1 ? 0xC7841A : 0xF3B62B, 1 + (noise(u, v, s.ordinal()) - .5f) * .14f);
        MINER.box(-5.1, -2, -5.1, 5.1, .9, 5.1, hull).box(-4.2, .9, -4.2, 4.2, 2.1, 4.2, hull).box(-1, 1, -4.8, 1, 2.8, 4.8, grain(0xD99A20));
        MINER.box(-4.4, -2, -6.8, 4.4, -1.2, -5.1, hull).box(-1.9, -1, -6, 1.9, 2.4, -5.1, grain(0x55585F));
        LAMP.box(-1.2, -.3, -6.4, 1.2, 1.8, -6, (s, u, v, w, h) -> s == Side.FRONT && u == 0 && v == 0 ? 0xFFFFFFFF : 0xFFFFE08A);

        int[] part = {0xE0453A, 0x3D7BE0, 0xF2C230, 0x3FB65A};
        for (int i = 0; i < 4; i++) {
            double x0 = i % 2 == 0 ? -4.8 : 0, z0 = i < 2 ? -4.8 : 0;
            CAP.box(x0, -1.6, z0, x0 + 4.8, .6, z0 + 4.8, grain(part[i]));
            CAP.box(x0 == 0 ? 0 : -3.7, .6, z0 == 0 ? 0 : -3.7, x0 == 0 ? 3.7 : 0, 1.7, z0 == 0 ? 3.7 : 0, grain(part[i]));
        }
        CAP.box(-3.8, -1.6, -7.4, 3.8, -.8, -4.8, grain(0xE0453A)).box(-.4, 1.7, -.4, .4, 4, .4, grain(0xC9CDD6));
        BLADES.box(-5, 0, -.8, -.5, .4, .8, accentGrain(235)).box(.5, 0, -.8, 5, .4, .8, accentGrain(235)).box(-.8, -.3, -.8, .8, .7, .8, grain(0xE0453A));
    }

    private static void miner(Pen p) {
        p.solid(MINER);
        p.glowing(LAMP);
        double f = .85 + .1 * Math.sin(p.t * 9) + .05 * Math.sin(p.t * 23);
        Vec3d at = p.world(0, .8, -6.7);
        dot(p, at, .34 * f, 0x70FFC04A);
        dot(p, at, .13, 0xB0FFF0C0);
    }

    private static void topHat(Pen p) {
        // bounces on the head when landing
        p.at(0, Math.max(0, -p.s.squash * 6), 0);
        p.solid(TOP_HAT);
    }

    private static void propeller(Pen p) {
        p.solid(CAP);
        p.at(0, 4, 0);
        p.turn(p.s.spin);
        p.solid(BLADES);
        p.turn(90);
        p.solid(BLADES);
    }

    // ------------------------------------------------------------------ mushroom, slime, TNT

    private static final HatModel MUSHROOM = new HatModel(), SLIME_OUT = new HatModel(), SLIME_IN = new HatModel(), TNT = new HatModel(), TNT_LABEL = new HatModel(), EMBER = new HatModel();
    static {
        HatModel.Paint cap = (s, u, v, w, h) -> {
            boolean spot = s == Side.TOP ? (u + 1) % 5 < 2 && (v + (u / 5 % 2) * 2) % 5 < 2 : (u + 1) % 5 < 2 && (v + u / 5) % 3 < 2 && v < h - 1;
            return spot ? shade(0xF2E9DC, .95f + noise(u, v, 1) * .08f) : shade(0xC92A22, 1 + (noise(u, v, s.ordinal()) - .5f) * .2f);
        };
        HatModel.Paint under = (s, u, v, w, h) -> shade(0xE3CFAE, u % 2 == 0 ? 1 : .86f);
        MUSHROOM.box(-5, -1.6, -5, 5, -.6, 5, under).box(-7, -.6, -7, 7, 2.4, 7, (s, u, v, w, h) -> s == Side.BOTTOM ? under.at(s, u, v, w, h) : cap.at(s, u, v, w, h)).box(-5, 2.4, -5, 5, 4.6, 5, cap);

        SLIME_OUT.box(-4.4, 0, -4.4, 4.4, 8, 4.4, (s, u, v, w, h) -> shade(0x79C95A, (u == 0 || v == 0 || u == w - 1 || v == h - 1 ? .86f : 1.05f) + (noise(u, v, s.ordinal()) - .5f) * .1f));
        SLIME_IN.box(-3.2, 1, -3.2, 3.2, 6.6, 3.2, grain(0x5DAF45)).box(-3, 4, -3.5, -1.2, 5.8, -3.2, grain(0x1D3517)).box(1.2, 4, -3.5, 3, 5.8, -3.2, grain(0x1D3517)).box(.2, 2.2, -3.5, 1.2, 3.1, -3.2, grain(0x1D3517));

        String[] word = {"###.#..#.###", ".#..##.#..#.", ".#..#.##..#.", ".#..#..#..#."};
        HatModel.Paint sticks = (s, u, v, w, h) -> s == Side.TOP || s == Side.BOTTOM ? ((u + v) % 2 == 0 ? shade(0xB9AFA2, 1) : shade(0x8E2A22, 1)) : shade(0xDB3B2E, u % 3 == 2 ? .72f : u % 3 == 0 ? 1.08f : .95f);
        TNT.box(-4.6, 0, -4.6, 4.6, 8.6, 4.6, sticks);
        // the label is painted finer than one pixel: a box three times bigger drawn at a third of the size
        TNT_LABEL.box(-14.1, 0, -14.1, 14.1, 9, 14.1, (s, u, v, w, h) -> {
            if (s == Side.TOP || s == Side.BOTTOM) return shade(0xE9E6E0, .9f);
            int x = (u - 2) / 2, y = v - 2;
            boolean ink = x >= 0 && x < 12 && y >= 0 && y < 5 && word[Math.min(3, y * 4 / 5)].charAt(x) == '#';
            return ink ? 0xFF2B2B2B : shade(0xEDEAE4, .95f + noise(u / 3, v / 3, 2) * .08f);
        });
        EMBER.box(-.35, 0, -.35, .35, 1.8, .35, grain(0x3A3A3A));
    }

    private static void mushroom(Pen p) {
        p.solid(MUSHROOM);
        for (int i = 0; i < 6; i++) {
            double life = (p.t * .22 + i / 6.0) % 1, a = i * 2.4 + p.t * .3, r = 7.5 + Math.sin(i * 5 + p.t) * 1.5;
            dot(p, p.world(Math.cos(a) * r, 1 - life * 7, Math.sin(a) * r), .022, (int) (190 * Math.sin(Math.PI * life)) << 24 | 0xFFD9B0);
        }
    }

    private static void slime(Pen p) {
        double q = p.s.squash + Math.sin(p.t * 2.6) * .025;
        p.at(0, .55, 0);
        p.m.scale((float) (1 - q * .7), (float) (1 + q), (float) (1 - q * .7));
        p.solid(SLIME_IN);
        p.clear(SLIME_OUT, 135, p.light);
    }

    private static void tnt(Pen p) {
        p.at(0, .55, 0);
        p.solid(TNT);
        p.m.push();
        p.at(0, 2.9, 0);
        p.m.scale(1 / 3f, 1 / 3f, 1 / 3f);
        p.solid(TNT_LABEL);
        p.m.pop();
        p.at(0, 8.6, 0);
        p.solid(EMBER);
        Vec3d at = p.world(0, 2, 0);
        double f = .8 + .2 * Math.sin(p.t * 31) * Math.sin(p.t * 17);
        dot(p, at, .13 * f, 0xC0FF9A2E);
        dot(p, at, .05, 0xF0FFF3C8);
        for (int i = 0; i < 7; i++) {
            double life = (p.t * 1.7 + i / 7.0) % 1, a = i * 2.399 + Math.floor(p.t * 1.7 + i / 7.0) * 1.3, r = life * 3.2;
            dot(p, p.world(Math.cos(a) * r, 2 + life * 3.4 - life * life * 4.6, Math.sin(a) * r), .02, (int) (230 * (1 - life)) << 24 | 0xFFC24A);
        }
    }

    // ------------------------------------------------------------------ chicken

    private static final HatModel NEST = new HatModel(), HEN = new HatModel(), HEN_HEAD = new HatModel(), HEN_WING = new HatModel();
    static {
        HatModel.Paint straw = (s, u, v, w, h) -> shade((u * 2 + v) % 5 == 0 ? 0x8C6A2E : 0xC9A24C, .9f + noise(u, v, s.ordinal()) * .25f);
        NEST.box(-5, -1.2, -5, 5, .6, 5, straw).box(-5.6, 0, -5.6, 5.6, 1.4, -4, straw).box(-5.6, 0, 4, 5.6, 1.4, 5.6, straw).box(-5.6, 0, -4, -4, 1.4, 4, straw).box(4, 0, -4, 5.6, 1.4, 4, straw);
        HatModel.Paint white = (s, u, v, w, h) -> shade(0xF3F3F0, .9f + noise(u, v, s.ordinal() + w) * .12f);
        HEN.box(-2.8, .6, -3, 2.8, 5.2, 3.6, white).box(-1.6, 3.6, 3.6, 1.6, 6, 4.8, white);
        HEN_HEAD.box(-1.6, 0, -1.6, 1.6, 4, 1.2, white).box(-1.2, 1.3, -3.2, 1.2, 2.5, -1.6, grain(0xE8A12C)).box(-.6, .1, -2.4, .6, 1.3, -1.6, grain(0xCF2E2A))
                .box(-.4, 4, -1.2, .4, 5, 1, grain(0xCF2E2A)).box(-1.75, 2.4, -1.1, -1.6, 3.2, -.3, grain(0x18181C)).box(1.6, 2.4, -1.1, 1.75, 3.2, -.3, grain(0x18181C));
        HEN_WING.box(-.35, -3, -2.2, .35, 0, 2.4, (s, u, v, w, h) -> shade(0xE4E4E0, v == h - 1 ? .82f : .95f + noise(u, v, 4) * .08f));
    }

    private static void chicken(Pen p) {
        p.solid(NEST);
        p.at(0, Math.max(-.2, -p.s.squash * 5), 0);
        p.solid(HEN);
        double air = Math.min(1, Math.abs(p.s.vy) / 3), flap = 8 + 4 * Math.sin(p.t * 1.1) + air * (55 + 45 * Math.sin(p.t * 34));
        for (int side = -1; side <= 1; side += 2) {
            p.m.push();
            p.at(side * 3, 4.6, .2);
            p.tipRight(-side * flap);
            p.solid(HEN_WING);
            p.m.pop();
        }
        p.at(0, 4.2, -2.4);
        // looks around in little jerks, like a hen does
        double step = p.t * .9, i = Math.floor(step), f = Math.min(1, (step - i) * 6);
        double a = noise((int) i, 1, 9) - .5, b = noise((int) i + 1, 1, 9) - .5;
        p.turn((a + (b - a) * f) * 90);
        p.tipBack(p.s.back * .25);
        p.solid(HEN_HEAD);
    }

    // ------------------------------------------------------------------ flowers, cat ears

    private static final HatModel WREATH = new HatModel(), EAR = new HatModel(), BAND = new HatModel();
    private static final HatModel[] FLOWERS = new HatModel[5];
    static {
        HatModel.Paint leaf = (s, u, v, w, h) -> noise(u, v, s.ordinal() + w) < .12f ? 0 : shade(noise(u, v, 6) > .5f ? 0x3F8F35 : 0x55A842, .85f + noise(u, v, 8) * .3f);
        double o = 5.3, i = 4.55;
        WREATH.box(-o, -1.3, -o, o, .4, -i, leaf).box(-o, -1.3, i, o, .4, o, leaf).box(-o, -1.3, -i, -i, .4, i, leaf).box(i, -1.3, -i, o, .4, i, leaf);
        int[][] c = {{0xD8342C, 0x2A1A1A}, {0xF5D22E, 0xE39A1C}, {0x4C74E0, 0x22357E}, {0xB56CE8, 0xE7C9FF}, {0xF4F4F4, 0xF2C230}};
        for (int k = 0; k < 5; k++) {
            HatModel.Paint petal = grain(c[k][0]);
            FLOWERS[k] = new HatModel().box(-1.4, -.5, -.3, 1.4, .5, .1, petal).box(-.5, -1.4, -.3, .5, 1.4, .1, petal).box(-.9, -.9, -.2, .9, .9, .05, petal).box(-.5, -.5, -.6, .5, .5, .1, grain(c[k][1]));
        }
        HatModel.Paint fur = (s, u, v, w, h) -> shade(0x33313A, .9f + noise(u, v, s.ordinal()) * .25f);
        EAR.box(-1.9, 0, -.6, 1.9, 1.5, .7, fur).box(-1.4, 1.5, -.6, 1.4, 2.8, .7, fur).box(-.8, 2.8, -.6, .8, 4, .7, fur)
                .box(-1.1, .1, -.85, 1.1, 1.4, -.6, accentGrain(235)).box(-.6, 1.4, -.85, .6, 2.5, -.6, accentGrain(235));
        BAND.box(-4.75, -.6, -1.3, 4.75, .85, -.1, fur);
    }

    private static void flowers(Pen p) {
        p.solid(WREATH);
        for (int k = 0; k < 12; k++) {
            double a = (k % 3 - 1) * 3.4;
            p.m.push();
            p.turn(k / 3 * 90);
            p.at(a, -.4 + (k % 2) * .5, -5.35);
            p.tipRight(k * 37 + Math.sin(p.t * 1.4 + k) * 7);
            float f = k % 3 == 1 ? 1.15f : .9f;
            p.m.scale(f, f, f);
            p.solid(FLOWERS[k * 2 % 5]);
            p.m.pop();
        }
    }

    private static void cat(Pen p) {
        p.solid(BAND);
        for (int side = -1; side <= 1; side += 2) {
            // now and then an ear twitches
            double q = (p.t * .35 + (side > 0 ? .4 : 0)) % 1, twitch = q < .1 ? Math.sin(q / .1 * Math.PI * 3) * 14 : 0;
            p.m.push();
            p.at(side * 2.9, .5, -.7);
            p.tipRight(side * (9 + twitch) + p.s.side * .2);
            p.tipBack(p.s.back * .5);
            p.solid(EAR);
            p.m.pop();
        }
    }

    // ------------------------------------------------------------------ horns, beacon

    private static final HatModel[] HORN = new HatModel[5];
    private static final HatModel BEACON_BASE = new HatModel(), BEACON_GLASS = new HatModel(), BEACON_CORE = new HatModel();
    static {
        double[] r = {1.5, 1.3, 1.05, .8, .5};
        for (int i = 0; i < 5; i++) {
            int n = i;
            HORN[i] = new HatModel().box(-r[i], -.3, -r[i], r[i], 2, r[i], (s, u, v, w, h) -> n == 4 ? accent(235) : shade(v == h - 1 ? 0x3B3347 : 0x211C2B, .85f + noise(u, v, n) * .4f));
        }
        HatModel.Paint obsidian = (s, u, v, w, h) -> shade(noise(u, v, s.ordinal()) > .78f ? 0x4B3A78 : 0x17111F, .9f + noise(v, u, 2) * .25f);
        BEACON_BASE.box(-4.7, 0, -4.7, 4.7, 1.2, 4.7, obsidian);
        BEACON_GLASS.box(-4.4, 1.2, -4.4, 4.4, 8.8, 4.4, (s, u, v, w, h) -> {
            boolean rim = u == 0 || v == 0 || u == w - 1 || v == h - 1;
            return rim ? 0xFFDDF6FA : (u + v == 4 || u + v == 5 && u > 2) ? 0xFFFFFFFF : 0xFF9FD6E2;
        });
        BEACON_CORE.box(-2.4, -2.4, -2.4, 2.4, 2.4, 2.4, (s, u, v, w, h) -> accent(u == 0 || v == 0 || u == w - 1 || v == h - 1 ? 205 : 255));
    }

    private static void horns(Pen p) {
        for (int side = -1; side <= 1; side += 2) {
            p.m.push();
            p.at(side * 2.7, -.5, -1);
            p.tipRight(side * 50);
            for (int i = 0; i < 5; i++) {
                if (i > 0) {
                    p.at(0, 1.6, 0);
                    p.tipRight(side * -22);
                    p.tipBack(-6);
                }
                if (i == 4) p.glowing(HORN[i]); else p.solid(HORN[i]);
            }
            dot(p, p.world(0, 1.2, 0), .12, p.accent & 0xFFFFFF | (int) (130 + 50 * Math.sin(p.t * 2.2 + side)) << 24);
            p.m.pop();
        }
    }

    private static void beacon(Pen p) {
        p.at(0, .55, 0);
        p.solid(BEACON_BASE);
        Vec3d mid = p.world(0, 5, 0), top = p.world(0, 60, 0), side = p.world(1, 5, 0).subtract(mid), deep = p.world(0, 5, 1).subtract(mid);
        p.m.push();
        p.at(0, 5 + Math.sin(p.t * 1.8) * .3, 0);
        p.turn(p.t * 40);
        p.glowing(BEACON_CORE);
        p.m.pop();
        p.clear(BEACON_GLASS, 70, p.light);
        // the beam, fading upwards
        Vec3d cam = p.c.camera;
        int rgb = p.accent & 0xFFFFFF;
        for (int k = 0; k < 2; k++) {
            double w = k == 0 ? .9 : 2.1, a = Math.toRadians(p.t * (k == 0 ? 50 : -25));
            Vec3d[] d = new Vec3d[4];
            for (int i = 0; i < 4; i++) d[i] = side.multiply(Math.cos(a + i * Math.PI / 2) * w).add(deep.multiply(Math.sin(a + i * Math.PI / 2) * w)).add(cam);
            int low = rgb | (k == 0 ? 150 : 55) << 24;
            for (int i = 0; i < 4; i++) {
                Vec3d x = d[i], y = d[(i + 1) % 4];
                p.glow.add(() -> Render3D.quad(p.c, Render3D.GLOW, mid.add(x), mid.add(y), top.add(y), top.add(x), low, low, rgb, rgb));
            }
        }
        dot(p, mid, .3, rgb | 70 << 24);
    }
}
