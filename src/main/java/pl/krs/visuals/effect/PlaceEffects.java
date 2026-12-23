package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import pl.krs.visuals.render.Box3D;
import pl.krs.visuals.render.Render3D;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing of PlaceAnimation. The block's own model is caught once, with its colours, light and soft shadows as the world
 * draws them, and then every face is moved as a whole or cut into tiles. All motion is a function of time alone.
 */
final class PlaceEffects {
    private PlaceEffects() {}

    /** x y z u v for each corner, plus colour and light; four corners in a row make a face. Positions count from the first cell. */
    static final class Mesh implements VertexConsumer {
        private float[] f = new float[24 * 8];
        private int[] c = new int[24 * 2];
        private int n = -1;
        private float ox, oy, oz;
        private boolean bright;

        int faces() { return (n + 1) / 4; }

        @Override public VertexConsumer vertex(float x, float y, float z) {
            n++;
            if (n * 8 + 8 > f.length) { f = java.util.Arrays.copyOf(f, f.length * 2); c = java.util.Arrays.copyOf(c, c.length * 2); }
            f[n * 8] = x + ox; f[n * 8 + 1] = y + oy; f[n * 8 + 2] = z + oz;
            c[n * 2] = -1;
            c[n * 2 + 1] = 0xF000F0;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) { c[n * 2] = a << 24 | r << 16 | g << 8 | b; return this; }
        @Override public VertexConsumer color(int argb) { c[n * 2] = argb; return this; }
        @Override public VertexConsumer texture(float u, float v) { f[n * 8 + 3] = u; f[n * 8 + 4] = v; return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { if (!bright) c[n * 2 + 1] = u & 0xFFFF | v << 16; return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { f[n * 8 + 5] = x; f[n * 8 + 6] = y; f[n * 8 + 7] = z; return this; }
        @Override public VertexConsumer lineWidth(float w) { return this; }
    }

    /** The model as the world would draw it, or null when it has nothing to draw. */
    static Mesh capture(PlaceAnimation.Placed p) {
        var mc = MinecraftClient.getInstance();
        Mesh m = new Mesh();
        m.bright = p.stage;
        BlockPos o = p.cells.getFirst();
        try {
            for (int i = 0; i < p.cells.size(); i++) {
                BlockPos at = p.cells.get(i);
                var state = p.states.get(i);
                Vec3d shift = state.getModelOffset(at);
                m.ox = (float) (at.getX() - o.getX() + shift.x);
                m.oy = (float) (at.getY() - o.getY() + shift.y);
                m.oz = (float) (at.getZ() - o.getZ() + shift.z);
                var parts = mc.getBlockRenderManager().getModel(state).getParts(Random.create(state.getRenderingSeed(at)));
                mc.getBlockRenderManager().renderBlock(state, at, mc.world, new MatrixStack(), m, false, parts);
            }
        } catch (RuntimeException e) {
            return null;        // an unusual model of another mod: it simply appears
        }
        if (m.faces() == 0) return null;
        uncover(m, p);
        return m;
    }

    /** Faces that touch a solid neighbour are black in the world, where nobody sees them; in motion they need light. */
    private static void uncover(Mesh m, PlaceAnimation.Placed p) {
        var world = MinecraftClient.getInstance().world;
        BlockPos o = p.cells.getFirst();
        int best = 0;
        for (int i = 0; i <= m.n; i++) if (light(m.c[i * 2 + 1]) > light(best)) best = m.c[i * 2 + 1];
        for (int q = 0; q < m.faces(); q++) {
            int a = q * 32, d = a + 16;
            float nx = m.f[a + 5], ny = m.f[a + 6], nz = m.f[a + 7];
            BlockPos out = o.add((int) Math.floor((m.f[a] + m.f[d]) / 2 + nx * .01), (int) Math.floor((m.f[a + 1] + m.f[d + 1]) / 2 + ny * .01), (int) Math.floor((m.f[a + 2] + m.f[d + 2]) / 2 + nz * .01));
            if (p.cells.contains(out) || !world.getBlockState(out).isOpaqueFullCube()) continue;
            double shade = ny > .5 ? 1 : ny < -.5 ? .55 : Math.abs(nz) > .5 ? .8 : .62;
            for (int k = q * 4; k < q * 4 + 4; k++) {
                int c = m.c[k * 2], r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, top = Math.max(1, Math.max(r, Math.max(g, b)));
                double f = shade * 255 / top;
                m.c[k * 2] = c & 0xFF000000 | (int) (r * f) << 16 | (int) (g * f) << 8 | (int) (b * f);
                m.c[k * 2 + 1] = best;
            }
        }
    }

    private static int light(int packed) { return (packed & 0xFFFF) + (packed >>> 16); }

    private static double part(double t, double a, double b) { return Fx.part(t, a, b); }
    private static double smooth(double t) { t = Fx.clamp(t); return t * t * (3 - 2 * t); }

    private static double hash(int n, int seed) {
        int x = n * 0x9E3779B9 + seed * 0x85EBCA6B;
        x ^= x >>> 16; x *= 0x7FEB352D; x ^= x >>> 15; x *= 0x846CA68B; x ^= x >>> 16;
        return (x >>> 8) / 16777216.0;
    }

    /** Light alone, for blocks the game draws in its own way. */
    static void light(Render3D.Ctx c, PlaceAnimation.Placed p, double t, PlaceAnimation m) {
        double a = Math.sin(Math.PI * Math.pow(t, .6)) * .4;
        Box3D.faces(c, p.box.expand(0.004), i -> m.col(i / 2500.0, a));
    }

    static void draw(Render3D.Ctx c, PlaceAnimation.Placed p, String mode, double t, PlaceAnimation m) {
        pass(c, p, mode, t, null);
        if (mode.equals("Scan") || mode.equals("Ring") || mode.equals("From light")) pass(c, p, mode, t, m);
    }

    /** One walk over all tiles: the texture itself, or (glow set) the light lying on it. */
    private static void pass(Render3D.Ctx c, PlaceAnimation.Placed p, String mode, double t, PlaceAnimation glow) {
        Mesh h = p.mesh;
        BlockPos o = p.cells.getFirst();
        double tall = p.box.getLengthY(), y0 = p.box.minY - o.getY(), px = p.box.getCenter().x - o.getX(), pz = p.box.getCenter().z - o.getZ(), mid = y0 + tall / 2;
        int n = switch (mode) {
            case "From pixels", "Scan", "Ring" -> 8;
            case "Assemble", "Vortex" -> 4;
            case "Jelly wave" -> 6;
            default -> 1;
        };
        // motion of the whole block
        double sx = 1, sy = 1, lift = 0, turn = 0, pivot = y0, all = 1;
        switch (mode) {
            case "Fade" -> { all = smooth(t); sx = sy = .92 + .08 * Fx.out(t); pivot = mid; }
            case "Pop" -> { sx = sy = Math.max(0, Fx.pop(t)); pivot = mid; all = part(t, 0, .18); }
            case "Rise" -> { sy = Fx.out(t); sx = .86 + .14 * Fx.out(t); all = part(t, 0, .12); }
            case "Drop" -> {
                double fall = part(t, 0, .42), after = part(t, .42, 1);
                lift = 1.15 * (1 - fall * fall);
                double q = -.26 * Math.sin(after * Math.PI * 3) * Math.pow(1 - after, 2);
                sy = 1 + q + .1 * (1 - fall);
                sx = 1 - q * .55 - .05 * (1 - fall);
                all = part(t, 0, .2);
            }
            case "Bounce" -> {
                double q = Math.exp(-4.2 * t) * Math.cos(t * Math.PI * 5) * (1 - t);
                sy = 1 - .55 * q;
                sx = 1 + .22 * q - .35 * Math.pow(1 - part(t, 0, .18), 2);
                all = part(t, 0, .12);
            }
            case "Spin" -> { double k = Fx.out(t); sx = sy = k; turn = (1 - k) * Math.PI * 1.25; pivot = mid; all = part(t, 0, .2); }
            case "Jelly wave" -> all = part(t, 0, .22);
            case "From light" -> { all = smooth(part(t, .12, .75)); sx = sy = .9 + .1 * Fx.pop(part(t, 0, .8)); pivot = mid; }
            default -> { }
        }
        double cosT = Math.cos(turn), sinT = Math.sin(turn);
        VertexConsumer vc = glow == null ? c.buffer(RenderLayers.translucentMovingBlock()) : null;
        var mat = c.matrix();
        double bx = o.getX() - c.camera.x, by = o.getY() - c.camera.y, bz = o.getZ() - c.camera.z;
        double[][] v = new double[4][3];
        float[] u = new float[8];
        for (int q = 0; q < h.faces(); q++) {
            int a = q * 32, b = a + 8, d = a + 16, e = a + 24;
            float nx = h.f[a + 5], ny = h.f[a + 6], nz = h.f[a + 7];
            if (ny < -.5 && h.f[a + 1] < y0 + .01 && (mode.equals("Scan") || mode.equals("Unfold") || mode.equals("Ring"))) continue;    // the ground shows instead
            double fx = (h.f[a] + h.f[d]) / 2, fy = (h.f[a + 1] + h.f[d + 1]) / 2, fz = (h.f[a + 2] + h.f[d + 2]) / 2;
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                double mx = 0, my = 0, mz = 0;
                for (int k = 0; k < 4; k++) {
                    double s = (i + (k > 1 ? 1 : 0)) / (double) n, r = (j + (k == 1 || k == 2 ? 1 : 0)) / (double) n;
                    double wa = (1 - s) * (1 - r), wb = (1 - s) * r, wd = s * r, we = s * (1 - r);
                    for (int l = 0; l < 3; l++) v[k][l] = h.f[a + l] * wa + h.f[b + l] * wb + h.f[d + l] * wd + h.f[e + l] * we;
                    u[k * 2] = (float) (h.f[a + 3] * wa + h.f[b + 3] * wb + h.f[d + 3] * wd + h.f[e + 3] * we);
                    u[k * 2 + 1] = (float) (h.f[a + 4] * wa + h.f[b + 4] * wb + h.f[d + 4] * wd + h.f[e + 4] * we);
                    mx += v[k][0] / 4; my += v[k][1] / 4; mz += v[k][2] / 4;
                }
                // motion of this tile
                double size = 1, dx = 0, dy = 0, dz = 0, alpha = all, shine = 0, rnd = hash(q * 97 + i * 11 + j, p.seed);
                boolean both = false;
                switch (mode) {
                    case "From pixels" -> {
                        double at = .72 * (.65 * rnd + .35 * (my - y0) / tall), k = part(t, at, at + .28);
                        size = k <= 0 ? 0 : Math.max(0, Fx.pop(k));
                        dx = nx * (1 - k) * .16; dy = ny * (1 - k) * .16; dz = nz * (1 - k) * .16;
                    }
                    case "Assemble" -> {
                        double k = Fx.out(part(t, .4 * rnd, .4 * rnd + .6)), far = (1 - k) * (.45 + .4 * hash(i * 7 + j * 13 + q, p.seed + 1));
                        dx = nx * far + (mx - px) * (1 - k) * .7; dy = ny * far + (my - mid) * (1 - k) * .5 + (1 - k) * .12; dz = nz * far + (mz - pz) * (1 - k) * .7;
                        size = .35 + .65 * k;
                        alpha = k;
                        both = true;
                    }
                    case "Scan" -> {
                        double y = (my - y0) / tall + (rnd - .5) * .1, front = -.1 + t * 1.35;
                        alpha = part(front, y, y + .1);
                        shine = Math.max(0, 1 - Math.abs(front - y - .05) / .2) * .75;
                        both = true;
                    }
                    case "Ring" -> {
                        double r = Math.sqrt((mx - fx) * (mx - fx) + (my - fy) * (my - fy) + (mz - fz) * (mz - fz)) / .7 + (rnd - .5) * .08, front = -.08 + t * 1.35;
                        alpha = part(front, r, r + .12);
                        size = .5 + .5 * alpha;
                        shine = Math.max(0, 1 - Math.abs(front - r - .06) / .2) * .7;
                    }
                    case "Vortex" -> {
                        double k = Fx.out(part(t, .3 * rnd, .3 * rnd + .7)), w = (1 - k) * 3.6, r = 1 + (1 - k) * (.7 + .6 * rnd);
                        double rx = (mx - px) * r, rz = (mz - pz) * r;
                        dx = rx * Math.cos(w) - rz * Math.sin(w) - (mx - px);
                        dz = rx * Math.sin(w) + rz * Math.cos(w) - (mz - pz);
                        dy = (1 - k) * (rnd * .9 - .1);
                        size = .3 + .7 * k;
                        alpha = k;
                        both = true;
                    }
                    case "From light" -> shine = Math.pow(1 - t, 1.4) * part(t, 0, .12) * .85;
                    case "Unfold" -> {
                        both = true;
                        double k = Fx.out(part(t, .4, 1));
                        if (ny > .5) { dy = (1 - k) * .55; alpha = part(t, .4, .7); }
                        else alpha = part(t, 0, .12);
                    }
                    default -> { }
                }
                if (size <= .01 || (glow == null ? alpha : shine) <= .01) continue;
                for (int k = 0; k < 4; k++) {
                    double x = mx + (v[k][0] - mx) * size + dx, y = my + (v[k][1] - my) * size + dy, z = mz + (v[k][2] - mz) * size + dz;
                    if (mode.equals("Unfold") && Math.abs(ny) < .5) {        // side walls stand up from the ground
                        double w = (1 - Fx.pop(part(t, 0, .8))) * Math.PI / 2, up = y - y0;
                        x += nx * up * Math.sin(w); z += nz * up * Math.sin(w); y = y0 + up * Math.cos(w) + .004;
                    } else if (mode.equals("Jelly wave")) {
                        double w = 1 + .17 * Math.pow(1 - t, 1.5) * Math.sin((y - y0) * 5.5 - t * 17);
                        x = px + (x - px) * w; z = pz + (z - pz) * w;
                    }
                    double rx = (x - px) * sx, rz = (z - pz) * sx;
                    v[k][0] = px + rx * cosT - rz * sinT;
                    v[k][1] = pivot + (y - pivot) * sy + lift;
                    v[k][2] = pz + rx * sinT + rz * cosT;
                }
                if (glow != null) {
                    int g = glow.col((mx + my + mz) * .25, shine * .6);
                    Vec3d[] w = new Vec3d[4];
                    for (int k = 0; k < 4; k++) w[k] = new Vec3d(o.getX() + v[k][0] + nx * .003, o.getY() + v[k][1] + ny * .003, o.getZ() + v[k][2] + nz * .003);
                    Render3D.quad(c, Render3D.GLOW, w[0], w[1], w[2], w[3], g, g, g, g);
                    continue;
                }
                for (int s = 0; s < (both && alpha < .999 || mode.equals("Unfold") && t < .8 ? 2 : 1); s++) for (int k = 0; k < 4; k++) {
                    int w = s == 0 ? k : 3 - k, from = q * 4 + w;
                    int col = n == 1 ? h.c[from * 2] : blend(h, q, (i + (w > 1 ? 1 : 0)) / (double) n, (j + (w == 1 || w == 2 ? 1 : 0)) / (double) n);
                    int al = (int) Math.round((col >>> 24) * Math.min(1, alpha));
                    vc.vertex(mat, (float) (bx + v[w][0]), (float) (by + v[w][1]), (float) (bz + v[w][2])).color(al << 24 | col & 0xFFFFFF)
                            .texture(u[w * 2], u[w * 2 + 1]).overlay(OverlayTexture.DEFAULT_UV).light(h.c[from * 2 + 1]).normal(nx, ny, nz);
                }
            }
        }
    }

    /** Colour between the four corners, so soft shadows stay soft when a face is cut into tiles. */
    private static int blend(Mesh h, int q, double s, double r) {
        double[] w = {(1 - s) * (1 - r), (1 - s) * r, s * r, s * (1 - r)};
        int out = 0;
        for (int sh = 0; sh < 32; sh += 8) {
            double x = 0;
            for (int k = 0; k < 4; k++) x += (h.c[(q * 4 + k) * 2] >>> sh & 255) * w[k];
            out |= (int) Math.round(x) << sh;
        }
        return out;
    }
}
