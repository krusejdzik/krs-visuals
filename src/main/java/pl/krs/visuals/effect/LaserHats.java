package pl.krs.visuals.effect;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import java.util.Map;

/** Hats drawn with light only. Positions are skin pixels above the crown, like in {@link Hats}. */
final class LaserHats {
    static final String[] NAMES = {"Cone", "Neon crown", "Neon wizard", "Neon top hat", "Neon cat", "Bunny", "Neon horns", "Hologram", "Fire", "Saturn"};
    private static final Map<String, Float> HEIGHT = Map.of("Neon crown", 4f, "Neon wizard", 11f, "Neon top hat", 7f, "Neon cat", 4f,
            "Bunny", 10f, "Neon horns", 6f, "Hologram", 10f, "Fire", 8f, "Saturn", 11f);

    interface Tint { int at(double phase, float alpha); }

    private static final int WHITE = 0xFFFFFFFF;

    private final Render3D.Ctx c;
    private final BodyPose pose;
    private final double unit, lift, t;
    private final Hats.Sway sway;
    private final Tint tint;

    private LaserHats(Render3D.Ctx c, BodyPose pose, double unit, double lift, double t, Hats.Sway sway, Tint tint) {
        this.c = c; this.pose = pose; this.unit = unit; this.lift = lift; this.t = t; this.sway = sway; this.tint = tint;
    }

    static double height(String name, double scale) { return HEIGHT.getOrDefault(name, 0f) * Hats.PIXEL * scale; }

    static void draw(Render3D.Ctx c, PlayerEntity p, String name, double scale, Tint tint) {
        BodyPose pose = BodyPose.of(p, c.tickDelta);
        if (pose == null) return;
        double now = System.nanoTime() / 1e9;
        boolean helmet = !p.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        LaserHats h = new LaserHats(c, pose, Hats.PIXEL * scale * (helmet ? 1.14 : 1), helmet ? Hats.PIXEL : 0, now % 3600, Hats.sway(p, pose, now), tint);
        switch (name) {
            case "Neon crown" -> h.crown();
            case "Neon wizard" -> h.wizard();
            case "Neon top hat" -> h.topHat();
            case "Neon cat" -> h.cat();
            case "Bunny" -> h.bunny();
            case "Neon horns" -> h.horns();
            case "Hologram" -> h.hologram();
            case "Fire" -> h.fire();
            case "Saturn" -> h.saturn();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ tools

    private Vec3d at(double x, double y, double z) { return pose.head(x * unit, lift + y * unit, z * unit); }

    /** A point that leans with the movement, the more the higher it is. */
    private Vec3d soft(double x, double y, double z, double how) {
        double k = y * y * how;
        return at(x + k * Math.sin(Math.toRadians(sway.side)), y, z + k * Math.sin(Math.toRadians(sway.back)));
    }

    private void line(Vec3d[] p, double core, boolean closed, float alpha, double phase) {
        Lines3D.path(c, p, core * unit, core * 4.2 * unit, closed, i -> tint.at(phase + i * 0.5 / p.length, alpha));
    }

    private void dot(Vec3d p, double r, int argb) { Render3D.glowDot(c, p.x, p.y, p.z, r * unit, argb); }

    private void fill(Vec3d a, Vec3d b, Vec3d d, Vec3d e, int low, int high) { Render3D.quad(c, Render3D.GLOW, a, b, d, e, low, low, high, high); }

    private Vec3d[] ring(double r, double y, int n, double how) {
        Vec3d[] p = new Vec3d[n];
        for (int i = 0; i < n; i++) { double a = Math.PI * 2 * i / n; p[i] = soft(Math.cos(a) * r, y, Math.sin(a) * r, how); }
        return p;
    }

    /** Wall of light between two rings with the same number of points. */
    private void wall(Vec3d[] low, Vec3d[] high, float a0, float a1) {
        for (int i = 0; i < low.length; i++) {
            int j = (i + 1) % low.length;
            double p = i * 0.5 / low.length;
            fill(low[i], low[j], high[j], high[i], tint.at(p, a0), tint.at(p, a1));
        }
    }

    // ------------------------------------------------------------------ shapes

    private void crown() {
        int n = 40, per = 5;
        Vec3d[] low = ring(5.6, -.8, n, 0), top = new Vec3d[n];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, near = 1 - Math.abs(i / (double) per - Math.round(i / (double) per)) * 2, up = 1 + (Math.round(i / (float) per) % 2 == 0 ? 3.2 : 2) * Math.pow(near, 1.3);
            top[i] = at(Math.cos(a) * (5.6 + up * .22), up, Math.sin(a) * (5.6 + up * .22));
        }
        wall(low, top, .55f, .12f);
        line(low, .2, true, 1, 0);
        line(top, .12, true, 1, .2);
        for (int i = 0; i < n; i += per) dot(top[i], .9, ColorUtil.withAlpha(ColorUtil.lerp(tint.at(i / (double) n, 1), WHITE, .5f), (float) (.6 + .4 * Math.sin(t * 3 + i))));
    }

    private void wizard() {
        int n = 28, floors = 6;
        Vec3d[] brim = ring(8.4, -.6, n, 0), foot = ring(5.2, -.2, n, 0);
        wall(brim, foot, .10f, .34f);
        line(brim, .18, true, 1, 0);
        Vec3d[] before = foot;
        for (int k = 1; k <= floors; k++) {
            double f = k / (double) floors;
            Vec3d[] r = ring(5.2 * Math.pow(1 - f, .85) + .05, f * 11 - .2, n, .05);
            wall(before, r, .34f - .16f * (float) f, .30f - .16f * (float) f);
            if (k < floors) line(r, .07, true, .5f, f);
            before = r;
        }
        line(foot, .16, true, 1, .3);
        // a thread of light climbs around the hat
        int m = 46;
        Vec3d[] spiral = new Vec3d[m + 1];
        for (int i = 0; i <= m; i++) {
            double f = i / (double) m, a = f * Math.PI * 5 + t * 1.6, r = 5.3 * Math.pow(1 - f, .85) + .1;
            spiral[i] = soft(Math.cos(a) * r, f * 11 - .2, Math.sin(a) * r, .05);
        }
        line(spiral, .11, false, .95f, t * .1);
        dot(spiral[m], 1.3, ColorUtil.withAlpha(WHITE, .85f));
    }

    private void topHat() {
        int n = 32;
        Vec3d[] brim = ring(7.8, -.6, n, 0), low = ring(5.2, -.4, n, 0), band = ring(5.2, 1.3, n, 0), top = ring(5.6, 7, n, 0);
        wall(brim, low, .12f, .40f);
        wall(low, band, .75f, .60f);
        wall(band, top, .26f, .12f);
        line(brim, .18, true, 1, 0);
        line(band, .12, true, 1, .25);
        line(top, .18, true, 1, .5);
        for (int k = 0; k < 8; k++) {
            double a = Math.PI * 2 * k / 8 + t * .5;
            line(new Vec3d[]{at(Math.cos(a) * 5.2, 1.3, Math.sin(a) * 5.2), at(Math.cos(a) * 5.6, 7, Math.sin(a) * 5.6)}, .06, false, .6f, k / 8.0);
        }
        double y = 1.3 + 5.7 * (.5 + .5 * Math.sin(t * 1.5));
        line(ring(5.2 + .4 * (y - 1.3) / 5.7, y, n, 0), .09, true, .9f, t * .2);
    }

    private void cat() {
        for (int side = -1; side <= 1; side += 2) {
            double q = (t * .35 + (side > 0 ? .4 : 0)) % 1, tw = q < .1 ? Math.sin(q / .1 * Math.PI * 3) * .5 : 0;
            Vec3d a = at(side * .9, 0, -.6), b = at(side * 5, -.5, -.6), top = soft(side * (4.2 + tw), 4.9, 0, .03), in = at(side * 2.9, .3, .9);
            fill(a, b, top, top, tint.at(0, .62f), tint.at(.3, .18f));
            fill(b, in, top, top, tint.at(0, .30f), tint.at(.3, .1f));
            fill(in, a, top, top, tint.at(0, .30f), tint.at(.3, .1f));
            line(new Vec3d[]{a, top, b}, .2, false, 1, 0);
            Vec3d a2 = at(side * 1.9, .3, -.8), b2 = at(side * 4.1, .1, -.8), t2 = soft(side * (3.9 + tw), 3.2, -.3, .03);
            line(new Vec3d[]{a2, t2, b2}, .1, true, .8f, .3);
            dot(top, .7, tint.at(.2, .8f));
        }
        Vec3d[] band = new Vec3d[17];
        for (int i = 0; i <= 16; i++) { double x = -4.7 + 9.4 * i / 16; band[i] = at(x, .35 - Math.pow(Math.abs(x) / 4.7, 8) * .8, -.1); }
        line(band, .14, false, .9f, 0);
    }

    private void bunny() {
        int n = 12;
        for (int side = -1; side <= 1; side += 2) {
            Vec3d[] l = new Vec3d[n + 1], r = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) {
                double f = i / (double) n, y = f * 10 - .2, wide = 1.5 * Math.pow(Math.sin(Math.PI * Math.min(1, .12 + f * .88)), .7);
                // the tip of one ear hangs a little
                double fold = side > 0 ? Math.max(0, f - .6) * 4 : 0, mid = side * (2.1 + f * .9 + fold), sink = fold * .9;
                l[i] = soft(mid - wide, y - sink, 0, .05);
                r[i] = soft(mid + wide, y - sink, 0, .05);
            }
            for (int i = 0; i < n; i++) fill(l[i], r[i], r[i + 1], l[i + 1], tint.at(i * .05, .50f - .3f * i / n), tint.at(i * .05, .50f - .3f * (i + 1) / n));
            Vec3d[] edge = new Vec3d[2 * n + 2];
            for (int i = 0; i <= n; i++) { edge[i] = l[i]; edge[2 * n + 1 - i] = r[i]; }
            line(edge, .18, true, 1, 0);
        }
    }

    private void horns() {
        int n = 14, m = 6;
        for (int side = -1; side <= 1; side += 2) {
            Vec3d[][] g = new Vec3d[m][n + 1];
            Vec3d tip = null;
            for (int i = 0; i <= n; i++) {
                double f = i / (double) n, a = Math.toRadians(34 + 92 * f), r = 1.25 * Math.pow(1 - f, .8) + .04;
                // an arc that starts inside the head, leans out and turns up again
                double cx = side * (2.2 + 4.6 * (Math.sin(a) - Math.sin(Math.toRadians(34)))), cy = -.9 + 5.2 * (Math.cos(Math.toRadians(34)) - Math.cos(a)), cz = -1 + f * 1.2;
                for (int k = 0; k < m; k++) {
                    double b = Math.PI * 2 * k / m;
                    g[k][i] = at(cx - side * Math.sin(a) * r * Math.cos(b), cy + Math.cos(a) * r * Math.cos(b), cz + r * Math.sin(b));
                }
                if (i == n) tip = at(cx, cy, cz);
            }
            for (int k = 0; k < m; k++) {
                Vec3d[] p = g[k], q = g[(k + 1) % m];
                for (int i = 0; i < n; i++) fill(p[i], q[i], q[i + 1], p[i + 1], tint.at(i * .04, .16f + .4f * i / n), tint.at(i * .04, .16f + .4f * (i + 1) / n));
                line(p, .07, false, .75f, 0);
            }
            // bands of light run towards the tips
            for (int k = 0; k < 3; k++) {
                int i = (int) ((t * .6 + k / 3.0) % 1 * n);
                Vec3d[] hoop = new Vec3d[m];
                for (int j = 0; j < m; j++) hoop[j] = g[j][i];
                line(hoop, .13, true, .9f, .3);
            }
            dot(tip, 1.5, tint.at(.4, .9f));
        }
    }

    private void hologram() {
        // a projector on the head and cubes turning in its light
        Vec3d[] base = ring(3.6, .3, 28, 0);
        line(base, .16, true, 1, 0);
        wall(base, ring(5, 3, 28, 0), .30f, 0f);
        double y = 6.2 + .35 * Math.sin(t * 1.7);
        cube(y, 2.9, t * .7, t * .45, .16, 1f, 0);
        cube(y, 1.6, -t * 1.1, t * .8, .10, .85f, .5);
        dot(at(0, y, 0), 1.1, ColorUtil.withAlpha(WHITE, .8f));
        for (int k = 0; k < 6; k++) {
            double f = (t * .4 + k / 6.0) % 1, a = k * 2.4;
            dot(at(Math.cos(a) * 3 * (1 - f * .4), .4 + f * 5, Math.sin(a) * 3 * (1 - f * .4)), .28, tint.at(f, (float) Math.sin(Math.PI * f)));
        }
    }

    private void cube(double y, double r, double yaw, double tilt, double core, float alpha, double phase) {
        Vec3d[] v = new Vec3d[8];
        double cy = Math.cos(yaw), sy = Math.sin(yaw), ct = Math.cos(tilt), st = Math.sin(tilt);
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? -r : r, h = (i & 2) == 0 ? -r : r, z = (i & 4) == 0 ? -r : r;
            double h2 = h * ct - z * st, z2 = h * st + z * ct;
            v[i] = at(x * cy - z2 * sy, y + h2, x * sy + z2 * cy);
        }
        int face = tint.at(phase, .13f * alpha);
        for (int[] f : new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}}) fill(v[f[0]], v[f[1]], v[f[2]], v[f[3]], face, face);
        for (int i = 0; i < 8; i++) for (int b = 1; b < 8; b <<= 1) if ((i & b) == 0) line(new Vec3d[]{v[i], v[i | b]}, core, false, alpha, phase + i * .04);
    }

    /** A flame drawn with clean lines: the same outline in three planes, with a smaller one inside. */
    private void fire() {
        line(ring(3.4, .25, 28, 0), .16, true, 1, 0);
        for (int k = 0; k < 3; k++) {
            double turn = Math.PI * k / 3 + t * .35;
            flame(turn, 8.6, 2.7, .17, .20f, 0);
            flame(turn, 4.6, 1.35, .10, .34f, .5);
        }
        for (int k = 0; k < 5; k++) {
            double f = (t * .35 + k / 5.0) % 1, a = k * 2.4 + t * .3;
            dot(soft(Math.cos(a) * 2.2 * (1 - f * .5), 3 + f * 8, Math.sin(a) * 2.2 * (1 - f * .5), .03), .32, tint.at(f, (float) Math.sin(Math.PI * f)));
        }
    }

    private void flame(double turn, double high, double wide, double core, float body, double phase) {
        int n = 14;
        Vec3d[] l = new Vec3d[n + 1], r = new Vec3d[n + 1];
        double ca = Math.cos(turn), sa = Math.sin(turn);
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n, half = wide * Math.sin(Math.PI * Math.pow(f, .55)) * (1 - .35 * f);
            double wx = .75 * f * Math.sin(t * 2.6 - f * 3.2), wz = .75 * f * Math.cos(t * 2.1 - f * 2.6), y = .3 + high * f * (1 + .04 * Math.sin(t * 3.1));
            l[i] = soft(wx - ca * half, y, wz - sa * half, .04);
            r[i] = soft(wx + ca * half, y, wz + sa * half, .04);
        }
        for (int i = 0; i < n; i++) fill(l[i], r[i], r[i + 1], l[i + 1], tint.at(phase + i * .04, body * (1 - i / (float) n)), tint.at(phase + i * .04, body * (1 - (i + 1) / (float) n)));
        Vec3d[] edge = new Vec3d[2 * n + 1];
        for (int i = 0; i <= n; i++) { edge[i] = l[i]; edge[2 * n - i] = r[i]; }
        line(edge, core, false, .95f, phase);
    }

    private void saturn() {
        double y = 6 + .4 * Math.sin(t * 1.4), r = 3.1;
        int n = 24, floors = 8;
        Vec3d[] before = null;
        for (int k = 0; k <= floors; k++) {
            double b = Math.PI * (k / (double) floors - .5), q = Math.cos(b) * r, h = y + Math.sin(b) * r;
            Vec3d[] now = new Vec3d[n];
            for (int i = 0; i < n; i++) { double a = Math.PI * 2 * i / n + t * .5; now[i] = at(Math.cos(a) * q, h, Math.sin(a) * q); }
            if (before != null) wall(before, now, k % 2 == 0 ? .42f : .22f, k % 2 == 0 ? .22f : .42f);
            if (k > 0 && k < floors) line(now, .05, true, .45f, k / 8.0);
            before = now;
        }
        for (int k = 0; k < 3; k++) {
            double q = 4.5 + k * .95;
            Vec3d[] p = new Vec3d[40];
            for (int i = 0; i < 40; i++) { double a = Math.PI * 2 * i / 40; double x = Math.cos(a) * q, z = Math.sin(a) * q; p[i] = at(x, y + x * .36 + z * .16, z); }
            line(p, k == 1 ? .26 : .12, true, k == 1 ? .8f : 1f, .3 + k * .15);
        }
        double a = t * 1.3;
        double x = Math.cos(a) * 7.4, z = Math.sin(a) * 7.4;
        dot(at(x, y + x * .36 + z * .16, z), .8, ColorUtil.withAlpha(WHITE, .95f));
    }
}
