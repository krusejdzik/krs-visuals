package pl.krs.visuals.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.util.ColorUtil;

import java.util.Random;
import java.util.function.IntUnaryOperator;

/** Shared tools of the hit, defeat and fatality effects. Everything is drawn and played on this computer only. */
public final class Fx {
    @FunctionalInterface
    public interface Model {
        void draw(MatrixStack matrices, VertexConsumer vertices, int light, int accent, int alpha);
    }

    public static final Identifier WHITE = Identifier.of("krsvisuals", "textures/white.png");
    public static final int FULL = 0xF000F0;
    private static RenderLayer solid, clear;

    private Fx() {}

    public static RenderLayer solid() { return solid == null ? solid = RenderLayers.entityCutoutNoCull(WHITE) : solid; }
    public static RenderLayer clear() { return clear == null ? clear = RenderLayers.entityTranslucent(WHITE) : clear; }

    public static int light(Vec3d p) {
        if (Bridges.EFFECTS.inventoryFigure()) return FULL;
        return WorldRenderer.getLightmapCoordinates(MinecraftClient.getInstance().world, BlockPos.ofFloored(p));
    }

    public static double clamp(double t) { return Math.max(0, Math.min(1, t)); }
    /** 0 before a, 1 after b, straight in between. */
    public static double part(double t, double a, double b) { return clamp((t - a) / (b - a)); }
    public static double out(double t) { return 1 - Math.pow(1 - clamp(t), 3); }
    public static double in(double t) { t = clamp(t); return t * t * t; }
    /** Overshoots a little before it settles. */
    public static double pop(double t) { t = clamp(t) - 1; return 1 + 2.7 * t * t * t + 1.7 * t * t; }

    /** Turns a model so that its front looks the way an entity with this yaw does. */
    public static Quaternionf facing(float yaw) { return new Quaternionf().rotationY((float) Math.toRadians(180 - yaw)); }

    /** scale is the size of one model pixel in blocks. */
    public static void model(Render3D.Ctx c, Model h, Vec3d at, Quaternionf rot, double scale, int light, int accent, int alpha) {
        if (scale <= 0 || alpha <= 2) return;
        c.matrices.push();
        c.matrices.translate(at.x - c.camera.x, at.y - c.camera.y, at.z - c.camera.z);
        c.matrices.multiply(rot);
        c.matrices.scale((float) scale, (float) scale, (float) scale);
        h.draw(c.matrices, c.buffer(alpha >= 255 ? solid() : clear()), light, accent, Math.min(255, alpha));
        c.matrices.pop();
    }

    public static Vec3d camera(Render3D.Ctx c, double right, double up) {
        return new Vec3d(c.camRight.x * right + c.camUp.x * up, c.camRight.y * right + c.camUp.y * up, c.camRight.z * right + c.camUp.z * up);
    }

    /** Jagged light between two points; the same seed gives the same shape. */
    public static void bolt(Render3D.Ctx c, Vec3d a, Vec3d b, int parts, double jitter, long seed, double core, double glow, int color) {
        Random r = new Random(seed);
        Vec3d[] p = new Vec3d[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double k = i / (double) parts, j = i == 0 || i == parts ? 0 : jitter;
            p[i] = a.lerp(b, k).add((r.nextDouble() - 0.5) * 2 * j, (r.nextDouble() - 0.5) * j, (r.nextDouble() - 0.5) * 2 * j);
        }
        Lines3D.path(c, p, core, glow, false, i -> color);
    }

    /** A ring of light running over the ground, with a low wall behind its edge. */
    public static void shockwave(Render3D.Ctx c, Vec3d at, double radius, double t, double height, IntUnaryOperator color) {
        if (t <= 0 || t >= 1) return;
        double r = radius * out(t);
        float a = (float) ((1 - t) * (1 - t));
        IntUnaryOperator col = i -> { int k = color.applyAsInt(i); return ColorUtil.withAlpha(k, Math.round((k >>> 24) * a)); };
        Render3D.glowRing(c, at.x, at.y + 0.04, at.z, r, 0.03, 0.3, 56, col);
        Render3D.glowWall(c, at.x, at.y + 0.03, at.y + 0.03 + height * (1 - t), at.z, r, 0.5f, 0f, 56, col);
    }

    /** Played only here; nobody else hears it. */
    public static void sound(Vec3d at, SoundEvent s, double volume, double pitch) {
        var w = MinecraftClient.getInstance().world;
        if (w != null && volume > 0.01) w.playSoundClient(at.x, at.y, at.z, s, SoundCategory.PLAYERS, (float) volume, (float) pitch, false);
    }

    /** The floor under a point, at most 5 blocks below; otherwise the point itself. */
    public static Vec3d ground(Vec3d p) {
        var w = MinecraftClient.getInstance().world;
        for (int i = 0; i <= 5; i++) {
            BlockPos b = BlockPos.ofFloored(p.x, p.y + 0.01 - i, p.z);
            var shape = w.getBlockState(b).getCollisionShape(w, b);
            if (!shape.isEmpty()) {
                double top = b.getY() + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
                if (top <= p.y + 0.6) return new Vec3d(p.x, top, p.z);
            }
        }
        return p;
    }

    /** A falling, not flying, not swimming and not sprinting player with a charged weapon: the game's own rule for a critical hit. */
    public static boolean critical(PlayerEntity p, Entity target) {
        return target instanceof net.minecraft.entity.LivingEntity && p.getAttackCooldownProgress(0.5f) > 0.9f && p.fallDistance > 0 && !p.isOnGround()
                && !p.isClimbing() && !p.isTouchingWater() && !p.hasVehicle() && !p.isSprinting() && !p.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS);
    }
}
