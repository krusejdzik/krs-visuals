package pl.krs.visuals.render;

import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.util.ColorUtil;

import java.util.function.IntUnaryOperator;

/** Neon lines that always face the camera, so thin shapes stay visible from every side. */
public final class Lines3D {
    private Lines3D() {}

    /** Straight neon line. */
    public static void line(Render3D.Ctx c, Vec3d a, Vec3d b, double core, double glow, int ca, int cb) {
        path(c, new Vec3d[]{a, b}, core, glow, false, i -> i == 0 ? ca : cb);
    }

    /** Neon line through all points. colorFn takes the point index. core and glow are half widths in blocks. */
    public static void path(Render3D.Ctx c, Vec3d[] p, double core, double glow, boolean closed, IntUnaryOperator colorFn) {
        int n = p.length;
        if (n < 2) return;
        Vec3d[] side = new Vec3d[n];
        for (int i = 0; i < n; i++) {
            Vec3d prev = i > 0 ? p[i - 1] : closed ? p[n - 1] : p[0];
            Vec3d next = i < n - 1 ? p[i + 1] : closed ? p[0] : p[n - 1];
            side[i] = next.subtract(prev).crossProduct(c.camera.subtract(p[i])).normalize();
        }
        int last = closed ? n : n - 1;
        for (int i = 0; i < last; i++) {
            int j = (i + 1) % n;
            int ci = colorFn.applyAsInt(i), cj = colorFn.applyAsInt(j);
            Vec3d si = side[i].multiply(core), sj = side[j].multiply(core);
            Vec3d gi = side[i].multiply(core + glow), gj = side[j].multiply(core + glow);
            Render3D.quad(c, Render3D.GLOW, p[i].subtract(si), p[j].subtract(sj), p[j].add(sj), p[i].add(si), ci, cj, cj, ci);
            if (glow <= 0) continue;
            int hi = fade(ci, 0.4f), hj = fade(cj, 0.4f), ni = ci & 0xFFFFFF, nj = cj & 0xFFFFFF;
            Render3D.quad(c, Render3D.GLOW, p[i].add(si), p[j].add(sj), p[j].add(gj), p[i].add(gi), hi, hj, nj, ni);
            Render3D.quad(c, Render3D.GLOW, p[i].subtract(gi), p[j].subtract(gj), p[j].subtract(sj), p[i].subtract(si), ni, nj, hj, hi);
        }
    }

    private static int fade(int argb, float mul) {
        return ColorUtil.withAlpha(argb, Math.round((argb >>> 24) * mul));
    }
}
