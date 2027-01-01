package pl.krs.visuals.effect;

import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Vtx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A stand-in for a defeated player, drawn with the player's own skin and cut into 2x2 pixel tiles that can move on their own.
 * Units are skin pixels with the feet at 0: x to the player's right, y up, the front at negative z.
 */
final class Figure {
    static final double PIXEL = 0.9375 / 16;
    static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
    private static final float[][] PIVOT = {{0, 24, 0}, {0, 12, 0}, {5, 22, 0}, {-5, 22, 0}, {2, 12, 0}, {-2, 12, 0}};

    static final class Cell {
        int part, u, v;
        final float[] p = new float[12], uv = new float[8];
        float nx, ny, nz, x, y, z, rnd;
    }

    /** Where a tile goes: an offset in pixels and its size (0 hides it). */
    static final class Move { float x, y, z, k; }

    interface Warp { void at(Cell c, Move m); }

    private static List<Cell> wide, slim, wideWhole, slimWhole;

    final Identifier skin;
    float yaw;
    private final List<Cell> cells;
    final float[] tiltX = new float[6], tiltY = new float[6], tiltZ = new float[6];
    /** Moves the whole figure in its own space, in pixels with the feet at 0; null leaves it standing. */
    Matrix4f pose;
    /** Moves whole parts, in pixels. */
    final float[][] shift = new float[6][3];
    float tall = 1, broad = 1, flash;
    /** The head of a doll is larger than that of a player. */
    float big = 1;
    int tint = 0xFFFFFF, alpha = 255;

    /** Players and mannequins have a skin. */
    static boolean fits(LivingEntity e) { return e instanceof ClientPlayerLikeEntity; }

    Figure(LivingEntity p) {
        var s = ((ClientPlayerLikeEntity) p).getSkin();
        skin = s.body().texturePath();
        yaw = p.bodyYaw;
        boolean thin = s.model() == PlayerSkinType.SLIM;
        if (thin) { if (slim == null) slim = build(3, 2); cells = slim; }
        else { if (wide == null) wide = build(4, 2); cells = wide; }
    }

    /** A figure that belongs to nobody in the world and never comes apart, so its faces stay whole. */
    Figure(Identifier skin, boolean thin) {
        this.skin = skin;
        if (thin) { if (slimWhole == null) slimWhole = build(3, 64); cells = slimWhole; }
        else { if (wideWhole == null) wideWhole = build(4, 64); cells = wideWhole; }
    }

    private static List<Cell> build(int arm, int step) {
        List<Cell> l = new ArrayList<>();
        Random r = new Random(3);
        for (int layer = 0; layer < 2; layer++) {
            boolean o = layer == 1;
            float g = o ? 0.25f : 0;
            box(l, r, step, HEAD, -4, 24, -4, 8, 8, 8, o ? 32 : 0, 0, g * 2);
            box(l, r, step, BODY, -4, 12, -2, 8, 12, 4, 16, o ? 32 : 16, g);
            box(l, r, step, RIGHT_ARM, 4, 12, -2, arm, 12, 4, 40, o ? 32 : 16, g);
            box(l, r, step, LEFT_ARM, -4 - arm, 12, -2, arm, 12, 4, o ? 48 : 32, 48, g);
            box(l, r, step, RIGHT_LEG, 0, 0, -2, 4, 12, 4, 0, o ? 32 : 16, g);
            box(l, r, step, LEFT_LEG, -4, 0, -2, 4, 12, 4, o ? 0 : 16, 48, g);
        }
        return l;
    }

    /** Layout of a skin: top and bottom in the first row, then right side, front, left side and back. */
    private static void box(List<Cell> l, Random r, int step, int part, float x, float y, float z, int w, int h, int d, int u, int v, float g) {
        float x0 = x - g, y0 = y - g, z0 = z - g, x1 = x + w + g, y1 = y + h + g, z1 = z + d + g;
        face(l, r, step, part, u + d, v, w, d, x1, y1, z1, x0 - x1, 0, 0, 0, 0, z0 - z1, 0, 1, 0);
        face(l, r, step, part, u + d + w, v, w, d, x1, y0, z0, x0 - x1, 0, 0, 0, 0, z1 - z0, 0, -1, 0);
        face(l, r, step, part, u, v + d, d, h, x1, y1, z1, 0, 0, z0 - z1, 0, y0 - y1, 0, 1, 0, 0);
        face(l, r, step, part, u + d, v + d, w, h, x1, y1, z0, x0 - x1, 0, 0, 0, y0 - y1, 0, 0, 0, -1);
        face(l, r, step, part, u + d + w, v + d, d, h, x0, y1, z0, 0, 0, z1 - z0, 0, y0 - y1, 0, -1, 0, 0);
        face(l, r, step, part, u + 2 * d + w, v + d, w, h, x0, y1, z1, x1 - x0, 0, 0, 0, y0 - y1, 0, 0, 0, 1);
    }

    private static void face(List<Cell> l, Random r, int step, int part, int u, int v, int w, int h, float ox, float oy, float oz,
                             float ux, float uy, float uz, float vx, float vy, float vz, float nx, float ny, float nz) {
        for (int j = 0; j < h; j += step)
            for (int i = 0; i < w; i += step) {
                int i1 = Math.min(w, i + step), j1 = Math.min(h, j + step);
                Cell c = new Cell();
                c.part = part; c.u = u + i; c.v = v + j; c.nx = nx; c.ny = ny; c.nz = nz; c.rnd = r.nextFloat();
                int[][] at = {{i, j}, {i, j1}, {i1, j1}, {i1, j}};
                for (int k = 0; k < 4; k++) {
                    float a = at[k][0] / (float) w, b = at[k][1] / (float) h;
                    c.p[k * 3] = ox + ux * a + vx * b;
                    c.p[k * 3 + 1] = oy + uy * a + vy * b;
                    c.p[k * 3 + 2] = oz + uz * a + vz * b;
                    c.uv[k * 2] = (u + at[k][0]) / 64f;
                    c.uv[k * 2 + 1] = (v + at[k][1]) / 64f;
                    c.x += c.p[k * 3] / 4; c.y += c.p[k * 3 + 1] / 4; c.z += c.p[k * 3 + 2] / 4;
                }
                l.add(c);
            }
    }

    /** scale 1 is the size of the player. */
    void draw(Render3D.Ctx c, Vec3d feet, double scale, int light, Warp warp) {
        MatrixStack m = c.matrices;
        m.push();
        m.translate(feet.x - c.camera.x, feet.y - c.camera.y, feet.z - c.camera.z);
        m.multiply(Fx.facing(yaw));
        float s = (float) (PIXEL * scale);
        m.scale(s * broad, s * tall, s * broad);
        if (pose != null) m.multiplyPositionMatrix(pose);
        VertexConsumer vc = c.buffer(alpha >= 255 ? RenderLayers.entityCutoutNoCull(skin) : RenderLayers.entityTranslucent(skin));
        paint(m.peek(), vc, light, warp);
        m.pop();
    }

    /** Only the picture, one unit of the matrix being one pixel of the skin. */
    void paint(MatrixStack.Entry e, VertexConsumer vc, int light, Warp warp) {
        int color = tint & 0xFFFFFF | Math.min(255, alpha) << 24, overlay = OverlayTexture.packUv(OverlayTexture.getU(flash), 10);
        Matrix4f[] turn = turns();
        Move v = new Move();
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (Cell q : cells) {
            v.x = v.y = v.z = 0; v.k = 1;
            if (warp != null) warp.at(q, v);
            if (v.k <= 0.01f) continue;
            n.set(q.nx, q.ny, q.nz);
            if (turn[q.part] != null) turn[q.part].transformDirection(n).normalize();
            for (int i = 0; i < 4; i++) {
                p.set(q.x + (q.p[i * 3] - q.x) * v.k, q.y + (q.p[i * 3 + 1] - q.y) * v.k, q.z + (q.p[i * 3 + 2] - q.z) * v.k);
                if (turn[q.part] != null) turn[q.part].transformPosition(p);
                Vtx.put(vc, e, p.x + v.x + shift[q.part][0], p.y + v.y + shift[q.part][1], p.z + v.z + shift[q.part][2], color, q.uv[i * 2], q.uv[i * 2 + 1], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    /** The figure made of plain light, without the skin. */
    void glow(Render3D.Ctx c, Vec3d feet, double scale, int color) {
        MatrixStack m = c.matrices;
        m.push();
        m.translate(feet.x - c.camera.x, feet.y - c.camera.y, feet.z - c.camera.z);
        m.multiply(Fx.facing(yaw));
        float s = (float) (PIXEL * scale);
        m.scale(s, s, s);
        if (pose != null) m.multiplyPositionMatrix(pose);
        Matrix4f at = m.peek().getPositionMatrix();
        Matrix4f[] turn = turns();
        VertexConsumer vc = c.buffer(Render3D.GLOW_FRONT);
        Vector3f p = new Vector3f();
        for (int k = 0; k < cells.size() / 2; k++) { // the second half is the outer layer of the skin
            Cell q = cells.get(k);
            for (int i = 0; i < 4; i++) {
                p.set(q.p[i * 3], q.p[i * 3 + 1], q.p[i * 3 + 2]);
                if (turn[q.part] != null) turn[q.part].transformPosition(p);
                Vtx.put(vc, at, p.x, p.y, p.z, color);
            }
        }
        m.pop();
    }

    /** How one part is turned and moved, for things drawn along with it. */
    Matrix4f part(int i) {
        Matrix4f m = new Matrix4f().translation(shift[i][0], shift[i][1], shift[i][2]), t = turns()[i];
        return t == null ? m : m.mul(t);
    }

    private Matrix4f[] turns() {
        Matrix4f[] turn = new Matrix4f[6];
        for (int i = 0; i < 6; i++) {
            boolean head = i == HEAD && big != 1;
            if (tiltX[i] == 0 && tiltY[i] == 0 && tiltZ[i] == 0 && !head) continue;
            float[] q = PIVOT[i];
            turn[i] = new Matrix4f().translation(q[0], q[1], q[2])
                    .rotate(RotationAxis.POSITIVE_Y.rotationDegrees(tiltY[i])).rotate(RotationAxis.POSITIVE_Z.rotationDegrees(tiltZ[i])).rotate(RotationAxis.POSITIVE_X.rotationDegrees(tiltX[i])).scale(head ? big : 1).translate(-q[0], -q[1], -q[2]);
        }
        return turn;
    }

    /** Breaks the figure into cubes cut from its skin. speed is in blocks per second. */
    void shatter(Debris to, Vec3d feet, double scale, double speed, double up, double life, int tint) {
        double a = Math.toRadians(180 - yaw), cos = Math.cos(a), sin = Math.sin(a), s = PIXEL * scale;
        for (Cell q : cells) {
            if (q.u >= 32 && q.v < 16 || q.rnd > 0.5f) continue; // the hat layer is mostly empty
            if (q.v >= 32 && q.v < 48 || q.v >= 48 && (q.u < 16 || q.u >= 48)) continue;
            double x = q.x * broad * s, z = q.z * broad * s;
            Vec3d off = new Vec3d(x * cos + z * sin, q.y * tall * s, z * cos - x * sin);
            Vec3d d = new Vec3d(off.x * 1.6, up, off.z * 1.6).add(to.direction(0.1).multiply(0.7));
            Debris.Piece p = to.add(feet.add(off), d.multiply(speed * (0.5 + q.rnd * 1.2)), 2.1 * s * (0.8 + q.rnd * 0.7), life * (0.6 + q.rnd * 0.8));
            p.tex = skin; p.u = q.u; p.v = q.v; p.rgb = tint | 0xFF000000;
        }
    }
}
