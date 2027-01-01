package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Vtx;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Small solid pieces that fly, bounce off blocks and shrink away. Drawn only, they are not entities. */
final class Debris {
    private static final int MAX = 700;
    private static final float[][] FACES = {
            {0, 0, -1, 1, 1, -1, 1, -1, -1, -1, -1, -1, -1, 1, -1}, {0, 0, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1, 1, 1, 1},
            {1, 0, 0, 1, 1, 1, 1, -1, 1, 1, -1, -1, 1, 1, -1}, {-1, 0, 0, -1, 1, -1, -1, -1, -1, -1, -1, 1, -1, 1, 1},
            {0, 1, 0, -1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1}, {0, -1, 0, -1, -1, 1, -1, -1, -1, 1, -1, -1, 1, -1, 1}};

    static final class Piece {
        Vec3d pos, vel;
        final Quaternionf rot = new Quaternionf();
        final Vector3f axis = new Vector3f(0, 1, 0);
        float spin, life, age, gravity = 14, drag = 0.6f, delay;
        /** Edge of a cube, or the size of one model pixel. */
        float size;
        HatModel model;
        Identifier tex;
        int u, v, rgb = 0xFFFFFFFF, accent = -1;
        boolean glowing;
        private int light;
        private long lightKey = Long.MIN_VALUE;
    }

    private final List<Piece> list = new ArrayList<>();
    private final Random rnd = new Random();
    private long last = System.nanoTime();

    void clear() { list.clear(); }
    boolean isEmpty() { return list.isEmpty(); }

    Piece add(Vec3d pos, Vec3d vel, double size, double life) {
        Piece p = new Piece();
        p.pos = pos; p.vel = vel; p.size = (float) size; p.life = (float) life;
        p.axis.set((float) rnd.nextGaussian(), (float) rnd.nextGaussian(), (float) rnd.nextGaussian()).normalize();
        p.rot.rotationAxis(rnd.nextFloat() * 6, p.axis);
        p.spin = 4 + rnd.nextFloat() * 8;
        if (list.size() < MAX) list.add(p);
        return p;
    }

    Vec3d direction(double up) {
        return new Vec3d(rnd.nextGaussian(), rnd.nextGaussian() * 0.6 + up, rnd.nextGaussian()).normalize();
    }

    void render(Render3D.Ctx c) {
        long now = System.nanoTime();
        double dt = Math.min(0.06, (now - last) / 1e9);
        last = now;
        if (list.isEmpty()) return;
        list.removeIf(p -> { if (p.delay > 0) { p.delay -= (float) dt; return false; } return (p.age += (float) dt) >= p.life; });
        Set<Identifier> textures = new LinkedHashSet<>();
        for (Piece p : list) {
            if (p.delay <= 0) move(p, dt);
            if (p.tex != null && p.model == null) textures.add(p.tex);
        }
        // one batch per texture
        VertexConsumer vc = c.buffer(Fx.solid());
        for (Piece p : list) if (p.model != null || p.tex == null) draw(c, vc, p);
        for (Identifier id : textures) {
            vc = c.buffer(RenderLayers.entityCutoutNoCull(id));
            for (Piece p : list) if (p.model == null && id.equals(p.tex)) draw(c, vc, p);
        }
    }

    private static void move(Piece p, double dt) {
        double keep = Math.pow(p.drag, dt);
        p.vel = new Vec3d(p.vel.x * keep, p.vel.y * keep - p.gravity * dt, p.vel.z * keep);
        Vec3d next = p.pos.add(p.vel.multiply(dt));
        if (p.gravity > 0 && p.vel.y < 0) {
            var w = MinecraftClient.getInstance().world;
            double r = p.model != null ? p.size * 3 : p.size / 2;
            BlockPos b = BlockPos.ofFloored(next.x, next.y - r, next.z);
            var shape = w.getBlockState(b).getCollisionShape(w, b);
            if (!shape.isEmpty()) {
                double top = b.getY() + shape.getMax(Direction.Axis.Y);
                if (next.y - r < top && p.pos.y - r > top - 0.35) {
                    next = new Vec3d(next.x, top + r, next.z);
                    p.vel = p.vel.y > -1.2 ? Vec3d.ZERO : new Vec3d(p.vel.x * 0.55, -p.vel.y * 0.32, p.vel.z * 0.55);
                    p.spin *= p.vel == Vec3d.ZERO ? 0 : 0.5f;
                }
            }
        }
        p.pos = next;
        if (p.spin != 0) p.rot.premul(new Quaternionf().rotationAxis((float) (p.spin * dt), p.axis));
    }

    private static void draw(Render3D.Ctx c, VertexConsumer vc, Piece p) {
        float t = p.age / p.life, k = p.size * Math.min(1, (1 - t) * 3.5f);
        if (k <= 0) return;
        BlockPos at = BlockPos.ofFloored(p.pos);
        if (p.lightKey != at.asLong()) { p.lightKey = at.asLong(); p.light = Fx.light(p.pos); }
        int light = p.glowing ? Fx.FULL : p.light;
        MatrixStack m = c.matrices;
        m.push();
        m.translate(p.pos.x - c.camera.x, p.pos.y - c.camera.y, p.pos.z - c.camera.z);
        m.multiply(p.rot);
        if (p.model != null) {
            m.scale(k, k, k);
            p.model.draw(m, vc, light, p.accent, 255);
        } else {
            MatrixStack.Entry e = m.peek();
            float h = k / 2, u0 = p.tex == null ? 0.5f : p.u / 64f, v0 = p.tex == null ? 0.5f : p.v / 64f, d = p.tex == null ? 0 : 1 / 64f;
            for (float[] f : FACES)
                for (int i = 0; i < 4; i++)
                    Vtx.put(vc, e, f[3 + i * 3] * h, f[4 + i * 3] * h, f[5 + i * 3] * h, p.rgb, u0 + (i > 1 ? d : 0) * 0.98f, v0 + (i == 1 || i == 2 ? d : 0) * 0.98f,
                            OverlayTexture.DEFAULT_UV, light, f[0], f[1], f[2]);
        }
        m.pop();
    }
}
