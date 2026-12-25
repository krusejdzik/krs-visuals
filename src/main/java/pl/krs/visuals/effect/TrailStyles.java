package pl.krs.visuals.effect;

import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.grain;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Models and drawing for the newer trail modes. Models are built once and drawn through Fx.model. */
final class TrailStyles {
    private TrailStyles() {}

    interface Col { int at(float phase, float alpha); }

    private static final int CAP = 80;
    private static final int[] RAINBOW = {0xFFE23A32, 0xFFF08A1D, 0xFFF6D32C, 0xFF48B14A, 0xFF2E8BE0, 0xFF4A4FC4, 0xFF8E3FBF};
    private static final HatModel[] CRYSTALS = {crystal(13, 1), crystal(17, 2), crystal(10, 3)};

    private static HatModel crystal(double height, int seed) {
        HatModel.Paint body = (s, u, v, w, h) -> {
            float n = noise(u / 2, v / 2, seed);
            if (u == 0 || v == 0 || u == w - 1) return 0xFFEAF7FF;
            if ((u + v + seed) % 7 == 0) return accent(Math.min(255, 190 + Math.round(40 * n)));
            return shade(0x9FD6F2, 0.8f + 0.35f * n);
        };
        double h1 = height * 0.45, h2 = height * 0.78;
        return new HatModel()
                .box(-2.2, 0, -2.2, 2.2, h1, 2.2, body)
                .box(-1.6, h1, -1.6, 1.6, h2, 1.6, body)
                .box(-0.8, h2, -0.8, 0.8, height, 0.8, body);
    }

    static double step(String mode) {
        return switch (mode) {
            case "Fire" -> 0.11;
            case "Comet" -> 0.09;
            case "Cubes" -> 0.15;
            case "Blossom" -> 0.17;
            case "Crystals" -> 0.30;
            case "Clouds" -> 0.21;
            default -> 0;
        };
    }

    static boolean grounded(String mode) {
        return switch (mode) {
            case "Fire", "Blossom", "Crystals", "Clouds" -> true;
            default -> false;
        };
    }

    static float hash(int n, int salt) {
        int x = n * 0x9E3779B9 + salt * 0x85EBCA6B;
        x ^= x >>> 16;
        x *= 0x7FEB352D;
        x ^= x >>> 15;
        x *= 0x846CA68B;
        x ^= x >>> 16;
        return (x >>> 8) / 16777216f;
    }

    static float strength(long time, long now, long life) {
        float t = Math.max(0f, 1f - (now - time) / (float) life);
        return t * t * (3 - 2 * t);
    }

    /** Whether the style is drawn along the smoothed path; the others stand on single places. */
    static boolean path(String mode) {
        return switch (mode) { case "Fire", "Cubes", "Blossom", "Crystals", "Clouds" -> false; default -> true; };
    }

    static List<Trails.Point> smooth(List<Trails.Point> raw) {
        int n = raw.size();
        List<Trails.Point> out = new ArrayList<>();
        if (n < 2) return out;
        int per = n <= 70 ? 3 : n <= 140 ? 2 : 1;
        for (int i = 0; i < n - 1; i++) {
            Trails.Point p0 = raw.get(Math.max(0, i - 1)), p1 = raw.get(i), p2 = raw.get(i + 1), p3 = raw.get(Math.min(n - 1, i + 2));
            for (int k = 0; k < per; k++) {
                double t = k / (double) per;
                out.add(new Trails.Point(catmull(p0.pos(), p1.pos(), p2.pos(), p3.pos(), t),
                        p1.time() + Math.round((p2.time() - p1.time()) * t),
                        p1.dist() + (p2.dist() - p1.dist()) * t,
                        p1.groundY() + (p2.groundY() - p1.groundY()) * t));
            }
        }
        out.add(raw.get(n - 1));
        return out;
    }

    private static Vec3d catmull(Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3, double t) {
        double t2 = t * t, t3 = t2 * t;
        return new Vec3d(
                cat(p0.x, p1.x, p2.x, p3.x, t, t2, t3),
                cat(p0.y, p1.y, p2.y, p3.y, t, t2, t3),
                cat(p0.z, p1.z, p2.z, p3.z, t, t2, t3));
    }

    private static double cat(double p0, double p1, double p2, double p3, double t, double t2, double t3) {
        return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    private static Vec3d tangent(List<Trails.Point> s, int i) {
        Vec3d a = s.get(Math.max(0, i - 1)).pos(), b = s.get(Math.min(s.size() - 1, i + 1)).pos();
        Vec3d t = b.subtract(a);
        return t.lengthSquared() < 1e-8 ? new Vec3d(0, 0, 1) : t.normalize();
    }

    private static Vec3d sideOf(Vec3d tan) {
        Vec3d side = tan.crossProduct(new Vec3d(0, 1, 0));
        return side.lengthSquared() < 1e-6 ? new Vec3d(1, 0, 0) : side.normalize();
    }

    private static Vec3d binormal(Vec3d tan, Vec3d side) {
        Vec3d b = tan.crossProduct(side);
        return b.lengthSquared() < 1e-6 ? new Vec3d(0, 1, 0) : b.normalize();
    }

    private static float near(Vec3d p, Vec3d head) {
        return (float) Math.min(1.0, p.distanceTo(head) / 0.45);
    }

    static void draw(Render3D.Ctx c, String mode, List<Trails.Point> s, List<Trails.Point> raw,
                     ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        switch (mode) {
            case "Helix" -> helix(c, s, head, now, life, h, col);
            case "Silk" -> silk(c, s, head, now, life, h, col);
            case "Fire" -> fire(c, items, head, now, life, h, col);
            case "Lightning" -> lightning(c, s, raw, head, now, life, h, col);
            case "Comet" -> comet(c, s, raw, items, head, now, life, h, col);
            case "Cubes" -> cubes(c, items, head, now, life, h, col);
            case "Blossom" -> blossom(c, items, head, now, life, h, col);
            case "Crystals" -> crystals(c, items, head, now, life, h, col);
            case "Clouds" -> clouds(c, items, head, now, life, h);
            case "Rainbow" -> rainbow(c, s, head, now, life, h);
            default -> { }
        }
    }

    private static void helix(Render3D.Ctx c, List<Trails.Point> s, Vec3d head, long now, long life, double h, Col col) {
        int n = s.size();
        if (n < 2) return;
        Vec3d[] a = new Vec3d[n], b = new Vec3d[n];
        float[] al = new float[n];
        for (int i = 0; i < n; i++) {
            Trails.Point p = s.get(i);
            float st = strength(p.time(), now, life) * near(p.pos(), head);
            al[i] = st;
            Vec3d tan = tangent(s, i), side = sideOf(tan), bin = binormal(tan, side);
            double rad = h * 0.45 * (0.45 + 0.9 * (1 - st));
            double ang = p.dist() * 5.5 + (1 - st) * 2.2;
            double off = Math.PI + (1 - st) * 1.1;
            Vec3d mid = p.pos().add(0, h * 0.5, 0);
            a[i] = mid.add(side.multiply(Math.cos(ang) * rad)).add(bin.multiply(Math.sin(ang) * rad));
            b[i] = mid.add(side.multiply(Math.cos(ang + off) * rad)).add(bin.multiply(Math.sin(ang + off) * rad));
        }
        Lines3D.path(c, a, 0.010, 0.055, false, i -> col.at((float) (s.get(i).dist() * 0.18), al[i]));
        Lines3D.path(c, b, 0.010, 0.055, false, i -> col.at((float) (s.get(i).dist() * 0.18 + 0.35), al[i]));
        for (int i = 2; i < n - 1; i += 5) {
            float f = Math.min(al[i], al[i + 1]) * 0.8f;
            if (f < 0.08f) continue;
            Lines3D.line(c, a[i], b[i], 0.006, 0.025,
                    col.at((float) (s.get(i).dist() * 0.18), f), col.at((float) (s.get(i).dist() * 0.18 + 0.35), f));
        }
    }

    private static void silk(Render3D.Ctx c, List<Trails.Point> s, Vec3d head, long now, long life, double h, Col col) {
        int n = s.size();
        if (n < 2) return;
        for (int j = 0; j < 6; j++) {
            final int band = j;
            Vec3d[] line = new Vec3d[n];
            for (int i = 0; i < n; i++) {
                Trails.Point p = s.get(i);
                Vec3d side = sideOf(tangent(s, i));
                float st = strength(p.time(), now, life) * near(p.pos(), head);
                double spread = 0.15 + (1 - st) * 1.4;
                double lat = (band - 2.5) * 0.055 * spread + Math.sin(p.dist() * 3.0 + band * 1.6) * 0.055 * spread;
                double up = h * (0.30 + 0.55 * (0.5 + 0.5 * Math.sin(p.dist() * 2.4 + band * 0.9)));
                line[i] = p.pos().add(side.multiply(lat)).add(0, up * (0.4 + 0.6 * st), 0);
            }
            Lines3D.path(c, line, 0.006, 0.030, false, i -> {
                Trails.Point p = s.get(i);
                return col.at((float) (band / 6.0 + p.dist() * 0.08), strength(p.time(), now, life) * near(p.pos(), head));
            });
        }
    }

    private static void fire(Render3D.Ctx c, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        int drawn = 0;
        Iterator<Trails.Item> it = items.descendingIterator();
        while (it.hasNext() && drawn < 120) {
            Trails.Item item = it.next();
            float st = strength(item.time(), now, life) * near(item.pos(), head);
            if (st < 0.03f) continue;
            drawn++;
            double age = (now - item.time()) / (double) life;
            double baseY = item.groundY() + 0.02, phase = item.dist() * 0.12;
            int tongues = 2 + (int) (hash(item.n(), 1) * 2);
            for (int k = 0; k < tongues; k++) {
                double ox = (hash(item.n(), 3 + k) - 0.5) * 0.4, oz = (hash(item.n(), 7 + k) - 0.5) * 0.4;
                double sway = Math.sin(item.time() * 0.012 + k * 1.7) * 0.10 * (1 - st);
                double top = h * (0.45 + 0.85 * st) * (0.5 + 0.7 * hash(item.n(), 11 + k)) * (1 - age * 0.5);
                Vec3d base = new Vec3d(item.pos().x + ox, baseY, item.pos().z + oz);
                Vec3d tip = new Vec3d(base.x + sway, baseY + Math.max(0.05, top), base.z + sway * 0.7);
                Lines3D.line(c, base, tip, 0.018, 0.075, fireCol(col, (float) phase, st), col.at((float) phase + 0.3f, 0f));
            }
            if (hash(item.n(), 19) > 0.55) {
                double rise = age * (0.8 + h * 1.5);
                Render3D.glowDot(c, item.pos().x + (hash(item.n(), 21) - 0.5) * 0.3, baseY + h * 0.4 + rise,
                        item.pos().z + (hash(item.n(), 22) - 0.5) * 0.3, 0.02 + 0.03 * st, col.at((float) phase + 0.4f, st * 0.7f));
            }
        }
    }

    private static int fireCol(Col col, float phase, float alpha) {
        int theme = col.at(phase, 1f);
        int hot = ColorUtil.lerp(0xFFFF7A18, theme, 0.35f);
        return ColorUtil.withAlpha(hot, Math.round(ColorUtil.alpha(theme) * Math.max(0f, Math.min(1f, alpha))));
    }

    private static void lightning(Render3D.Ctx c, List<Trails.Point> s, List<Trails.Point> raw, Vec3d head, long now, long life, double h, Col col) {
        int n = s.size();
        if (n < 2) return;
        int phase = (int) (now / 333L);
        double b = (now % 333L) / 333.0;
        b = b * b * (3 - 2 * b);
        Vec3d[] main = new Vec3d[n];
        float[] al = new float[n];
        for (int i = 0; i < n; i++) {
            Trails.Point p = s.get(i);
            float st = strength(p.time(), now, life) * near(p.pos(), head);
            al[i] = st;
            double amp = (0.06 + 0.16 * h) * (0.35 + 0.65 * st);
            main[i] = p.pos().add(jitter(i, phase, amp).multiply(1 - b)).add(jitter(i, phase + 1, amp).multiply(b));
        }
        Lines3D.path(c, main, 0.012, 0.075, false, i -> col.at((float) (s.get(i).dist() * 0.22), al[i]));
        for (int i = 4; i < n - 3; i += 11) {
            Trails.Point p = s.get(i);
            float st = al[i];
            if (st < 0.2f) continue;
            Vec3d dir = new Vec3d(hash(i, 31) - 0.5, 0.3 + hash(i, 32) * 0.5, hash(i, 33) - 0.5).normalize();
            double len = (0.25 + 0.55 * h) * (0.5 + hash(i, 34));
            Vec3d[] br = new Vec3d[4];
            for (int k = 0; k < 4; k++) {
                br[k] = main[i].add(dir.multiply(len * k / 3.0)).add(jitter(i * 7 + k, phase, 0.03 + 0.04 * h));
            }
            Lines3D.path(c, br, 0.006, 0.03, false, k -> col.at((float) (p.dist() * 0.22), st * 0.55f * (1 - k / 4f)));
        }
        for (int i = 0; i < raw.size(); i += 5) {
            Trails.Point p = raw.get(i);
            float st = strength(p.time(), now, life) * near(p.pos(), head);
            if (st < 0.12f) continue;
            Render3D.glowDot(c, p.pos().x, p.groundY() + 0.03, p.pos().z, (0.18 + 0.22 * h) * st, col.at((float) (p.dist() * 0.15), st * 0.22f));
        }
    }

    private static Vec3d jitter(int i, int seed, double amp) {
        return new Vec3d(
                (hash(i * 3, seed) - 0.5) * 2 * amp,
                (hash(i * 3 + 1, seed) - 0.5) * 1.4 * amp,
                (hash(i * 3 + 2, seed) - 0.5) * 2 * amp);
    }

    private static void comet(Render3D.Ctx c, List<Trails.Point> s, List<Trails.Point> raw, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        int n = s.size();
        if (n < 2) return;
        int stride = Math.max(1, n / 60);
        for (int i = 0; i < n; i += stride) {
            Trails.Point p = s.get(i);
            float st = strength(p.time(), now, life) * near(p.pos(), head);
            if (st < 0.03f) continue;
            double f = i / (double) (n - 1);
            double w = (0.04 + (0.25 + 0.5 * h) * f) * (0.5 + 0.5 * st);
            Render3D.glowDot(c, p.pos().x, p.pos().y + h * 0.30, p.pos().z, 0.03 + w, col.at((float) (p.dist() * 0.10), st * 0.10f));
        }
        Vec3d dir = n >= 3 ? s.get(n - 1).pos().subtract(s.get(n - 3).pos()) : new Vec3d(0, 0, 1);
        if (dir.lengthSquared() > 1e-8) dir = dir.normalize();
        Trails.Point tip = s.get(n - 1);
        Trails.Point lastStored = raw.get(raw.size() - 2);
        float hs = strength(lastStored.time(), now, life);
        if (hs > 0.02f) {
            Vec3d hd = tip.pos().subtract(dir.multiply(0.45)).add(0, -h * 0.30, 0);
            Render3D.glowDot(c, hd.x, hd.y, hd.z, 0.10 + 0.18 * h, col.at(0.08f, 0.9f * hs));
            Render3D.glowDot(c, hd.x, hd.y, hd.z, 0.28 + 0.4 * h, col.at(0.16f, 0.16f * hs));
        }
        int dust = 0;
        for (Trails.Item item : items) {
            if (dust++ > 60) break;
            float st = strength(item.time(), now, life) * near(item.pos(), head);
            if (st < 0.05f) continue;
            float age = (now - item.time()) / (float) life;
            double y = item.pos().y + h * 0.3 - age * age * (0.9 + h);
            Render3D.glowDot(c, item.pos().x + (hash(item.n(), 41) - 0.5) * 0.3, y,
                    item.pos().z + (hash(item.n(), 42) - 0.5) * 0.3, 0.02 + 0.03 * st, col.at((float) (item.dist() * 0.1), st * 0.7f));
        }
    }

    private static void rainbow(Render3D.Ctx c, List<Trails.Point> s, Vec3d head, long now, long life, double h) {
        int n = s.size();
        if (n < 2) return;
        double bh = h * 0.13, headDist = s.get(n - 1).dist();
        int stride = Math.max(1, n / 70);
        int[] solid = new int[n];
        double[] baseY = new double[n], xoff = new double[n], zoff = new double[n];
        for (int i = 0; i < n; i++) {
            Trails.Point p = s.get(i);
            float st = strength(p.time(), now, life) * near(p.pos(), head);
            solid[i] = Math.round(255 * st);
            double back = Math.max(0, headDist - p.dist());
            double f = Math.max(0, Math.min(1, back / 6.0));
            baseY[i] = p.pos().y + h * 0.15 + Math.sin(Math.PI * f) * h * 1.5 + Math.sin(p.dist() * 1.7) * 0.025;
            double wave = Math.sin(p.dist() * 1.9 + 0.6) * 0.03;
            Vec3d side = sideOf(tangent(s, i));
            xoff[i] = side.x * wave;
            zoff[i] = side.z * wave;
        }
        for (int j = 0; j < 7; j++) {
            int rgb = RAINBOW[j];
            int none = ColorUtil.withAlpha(rgb, 0);
            double hm = bh * 0.5;
            for (int i = 0; i < n - 1; i += stride) {
                int k = Math.min(n - 1, i + stride);
                int al0 = solid[i], al1 = solid[k];
                if (al0 <= 2 && al1 <= 2) continue;
                int s0 = ColorUtil.withAlpha(rgb, al0), s1 = ColorUtil.withAlpha(rgb, al1);
                double y0 = baseY[i] + j * bh, y1 = baseY[k] + j * bh;
                double x0 = s.get(i).pos().x + xoff[i], z0 = s.get(i).pos().z + zoff[i];
                double x1 = s.get(k).pos().x + xoff[k], z1 = s.get(k).pos().z + zoff[k];
                Render3D.wallQuad(c, x0, y0, y0 + hm, z0, x1, y1, y1 + hm, z1, none, s0, none, s1);
                Render3D.wallQuad(c, x0, y0 + hm, y0 + bh, z0, x1, y1 + hm, y1 + bh, z1, s0, none, s1, none);
            }
        }
    }

    /** Bevelled cubes fly out of the steps, tumble, slow down and shrink away. */
    private static final HatModel BRICK = HatModel.carve(2, -2, 2, 2, (x, y, z) -> {
        int edge = (Math.abs(x) == 2 ? 1 : 0) + (Math.abs(y) == 2 ? 1 : 0) + (Math.abs(z) == 2 ? 1 : 0);
        return edge > 2 ? 0 : accent(edge == 2 ? 255 : 190 + (int) (40 * noise(x + z * 3 + 9, y + 9, 4)));
    });

    private static void cubes(Render3D.Ctx c, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        int drawn = 0;
        Iterator<Trails.Item> it = items.descendingIterator();
        while (it.hasNext() && drawn < CAP) {
            Trails.Item item = it.next();
            float age = (now - item.time()) / (float) life;
            double k = Math.min(1, age * 7) * near(item.pos(), head) * Math.pow(Math.max(0, 1 - age), .8);
            if (k < 0.04) continue;
            double w = hash(item.n(), 1) * Math.PI * 2, far = (.12 + .34 * hash(item.n(), 2)) * Fx.out(age * 1.6);
            Vec3d at = item.pos().add(Math.cos(w) * far, h * (.1 + .75 * hash(item.n(), 5)) + .22 * Math.sin(Math.PI * age) - .1 * age, Math.sin(w) * far);
            float spin = (float) (Fx.out(age) * 5);
            Quaternionf q = new Quaternionf().rotationXYZ(spin + hash(item.n(), 3) * 6, spin * .7f + hash(item.n(), 4) * 6, 0);
            boolean lit = hash(item.n(), 7) > .6f;
            Fx.model(c, BRICK, at, q, (.016 + .02 * hash(item.n(), 6)) * k, lit ? Fx.FULL : Fx.light(at), col.at((float) (item.dist() * 0.1), 1f), 255);
            drawn++;
        }
    }

    private static final HatModel STEM = HatModel.carve(1, 0, 7, 1, (x, y, z) -> x == 0 && z == 0 || y == 3 && x == 1 && z == 0 || y == 2 && x == -1 && z == 0 ? shade(0x4E9A38, 1) : 0);
    private static final HatModel TUFT = HatModel.carve(4, 0, 6, 4, (x, y, z) -> {
        for (int i = 0; i < 6; i++) {
            double a = i * 1.05 + 1, lean = .5 + (i % 3) * .55, top = 3 + (i * 5) % 4;
            if (y <= top && Math.round(Math.cos(a) * (.6 + lean * y / top * 1.6)) == x && Math.round(Math.sin(a) * (.6 + lean * y / top * 1.6)) == z)
                return shade(HatModel.mix(0x3B7D2C, 0x8ED15A, y / 6.0), 1);
        }
        return 0;
    });

    /** Flowers spring up where the player stepped, stand for a moment and fold away. */
    private static void blossom(Render3D.Ctx c, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        int drawn = 0;
        Iterator<Trails.Item> it = items.descendingIterator();
        while (it.hasNext() && drawn < CAP) {
            Trails.Item item = it.next();
            float age = (now - item.time()) / (float) life;
            double grow = Fx.pop(Math.min(1, age / .16)) * (1 - Fx.in((age - .72) / .28)) * near(item.pos(), head);
            if (grow < .04) continue;
            int n = item.n();
            Vec3d at = new Vec3d(item.pos().x + (hash(n, 4) - .5) * .7, item.groundY(), item.pos().z + (hash(n, 5) - .5) * .7);
            double size = .024 * (.8 + .45 * hash(n, 8)) * (.75 + .35 * h), sway = .1 * Math.sin(now / 420.0 + n);
            Quaternionf q = new Quaternionf().rotationY(hash(n, 6) * 6.28f).rotateZ((float) (sway + (hash(n, 7) - .5) * .3));
            int light = Fx.light(at.add(0, .5, 0));
            if (n % 3 == 0) { Fx.model(c, TUFT, at, q, size * grow, light, -1, 255); drawn++; continue; }
            Fx.model(c, STEM, at, q, size * grow, light, -1, 255);
            double open = Fx.pop(Math.min(1, Math.max(0, age - .07) / .2));
            var top = q.transform(new org.joml.Vector3f(0, (float) (8 * size * grow), 0));
            Fx.model(c, Voxels.FLOWERS[Math.floorMod(n * 7 + n / 5, Voxels.FLOWERS.length)], at.add(top.x, top.y, top.z), new Quaternionf(q).rotateX((float) (.35 * (1 + sway * 3))), size * grow * open, light, -1, 255);
            drawn++;
        }
    }

    private static void crystals(Render3D.Ctx c, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h, Col col) {
        int drawn = 0;
        Iterator<Trails.Item> it = items.descendingIterator();
        while (it.hasNext() && drawn < CAP) {
            Trails.Item item = it.next();
            float st = strength(item.time(), now, life) * near(item.pos(), head);
            if (st < 0.04f) continue;
            float age = (now - item.time()) / (float) life;
            double up = age < 0.2 ? Fx.out(age / 0.2) : age < 0.6 ? 1 : 1 - Fx.in((age - 0.6) / 0.4);
            if (up <= 0.03) continue;
            double sink = age < 0.6 ? 0 : (age - 0.6) / 0.4;
            double side = item.n() % 2 == 0 ? 1 : -1;
            double ang = hash(item.n(), 1) * Math.PI * 2;
            Vec3d at = new Vec3d(item.pos().x + Math.cos(ang) * 0.35 * side, item.groundY() - sink * (0.6 + 0.8 * h),
                    item.pos().z + Math.sin(ang) * 0.35 * side);
            float tilt = (float) ((hash(item.n(), 2) - 0.5) * 0.9 * side);
            Quaternionf q = new Quaternionf().rotationY((float) (hash(item.n(), 3) * Math.PI * 2))
                    .rotateZ(tilt).rotateX((float) ((hash(item.n(), 4) - 0.5) * 0.5));
            HatModel model = CRYSTALS[item.n() % CRYSTALS.length];
            double scale = (0.026 + 0.022 * hash(item.n(), 5)) * up;
            Fx.model(c, model, at, q, scale, Fx.light(at), col.at((float) (item.dist() * 0.1), 1f), Math.round(255 * st));
            drawn++;
        }
    }

    /** Round puffs, white on top and bluish below. */
    private static final HatModel[] PUFFS = {puffs(1), puffs(2), puffs(3)};

    private static HatModel puffs(int seed) {
        double[][] e = new double[5][];
        for (int i = 0; i < 5; i++) e[i] = new double[]{(hash(i, seed) - .5) * 9, (hash(i, seed + 5)) * 1.6, (hash(i, seed + 9) - .5) * 7, 2.6 + 1.9 * hash(i, seed + 13)};
        e[0] = new double[]{0, .6, 0, 4.6};
        return HatModel.carve(9, -3, 6, 8, (x, y, z) -> {
            for (double[] o : e) if (Math.pow(x - o[0], 2) + Math.pow((y - o[1]) * (y < o[1] ? 1.6 : 1.05), 2) + Math.pow(z - o[2], 2) <= o[3] * o[3]) return shade(HatModel.mix(0xC2D6F0, 0xFFFFFF, (y + 3) / 6.0), 1);
            return 0;
        });
    }

    private static void clouds(Render3D.Ctx c, ArrayDeque<Trails.Item> items, Vec3d head, long now, long life, double h) {
        int drawn = 0;
        Iterator<Trails.Item> it = items.descendingIterator();
        while (it.hasNext() && drawn < CAP) {
            Trails.Item item = it.next();
            int n = item.n();
            float age = (now - item.time()) / (float) life;
            double k = Fx.pop(Math.min(1, age / .14)) * (1 - smoothstep((age - .35) / .65)) * near(item.pos(), head);
            if (k < .04) continue;
            double size = (.015 + .012 * hash(n, 1)) * (.7 + .45 * h) * k;
            Vec3d at = new Vec3d(item.pos().x + (hash(n, 3) - .5) * .32, item.groundY() + 3 * size + age * .28 * (.5 + hash(n, 7)), item.pos().z + (hash(n, 4) - .5) * .32);
            Fx.model(c, PUFFS[n % 3], at, new Quaternionf().rotationY(hash(n, 5) * 6.28f + age), size, Fx.light(at), -1, 255);
            drawn++;
        }
    }

    private static double smoothstep(double v) { v = Fx.clamp(v); return v * v * (3 - 2 * v); }
}

