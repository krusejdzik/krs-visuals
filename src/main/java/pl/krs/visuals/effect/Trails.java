package pl.krs.visuals.effect;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Smooth neon trail: sampled every frame and faded by time, so it keeps its shape when you stop. */
public class Trails extends Module {
    private static final double STEP = 0.07;

    private final NumberSetting length = add(new NumberSetting("Length", 20, 2, 60, 1));
    private final NumberSetting height = add(new NumberSetting("Height", 0.9, 0.1, 2.5, 0.05));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Ribbon", "Ribbon", "Line", "Sparks",
            "Helix", "Silk", "Fire", "Lightning", "Comet", "Cubes", "Blossom", "Crystals", "Clouds", "Rainbow"));
    private final BoolSetting others = add(new BoolSetting("Others", false));
    private final BoolSetting firstPerson = add(new BoolSetting("First person", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF06B6D4, true));

    private final Map<UUID, Track> trails = new HashMap<>();

    public Trails() {
        super("Trails", "Neon trail behind you and other players.", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        trails.clear();
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        long now = System.currentTimeMillis();
        long life = length.getInt() * 50L;
        for (PlayerEntity p : foreign() ? List.of(me()) : mc.world.getPlayers()) {
            if (p != mc.player && (p.isInvisible() || !foreign() && (!others.isOn() || SharedEffects.of(p) != null))) continue;
            Vec3d pos = Render3D.lerpPos(p, c.tickDelta);
            Track t = trails.computeIfAbsent(p.getUuid(), k -> new Track());
            Point last = t.points.peekLast();
            if (last != null && last.pos().distanceTo(pos) > 6) { // teleport
                t.points.clear();
                t.items.clear();
                t.dist = 0;
                last = null;
            }
            if (last == null) {
                t.dist = 0;
                t.points.addLast(new Point(pos, now, 0, Fx.ground(pos).y));
            } else if (last.pos().distanceTo(pos) > STEP) {
                add(t, last, pos, now);
            }
            draw(c, p, pos, t, now, life);
        }
        trails.values().removeIf(t -> {
            prune(t, now, life);
            return t.points.isEmpty() && t.items.isEmpty();
        });
    }

    /** Adds one sample plus every discrete item the path crossed since the previous sample. */
    private void add(Track t, Point last, Vec3d pos, long now) {
        double dist = t.dist + last.pos().distanceTo(pos);
        t.points.addLast(new Point(pos, now, dist, Fx.ground(pos).y));
        t.dist = dist;
        double step = TrailStyles.step(mode.get());
        if (step <= 0) return;
        if (t.step != step) {
            t.items.clear();
            t.step = step;
        }
        boolean grounded = TrailStyles.grounded(mode.get());
        long from = (long) Math.floor(last.dist() / step) + 1;
        long to = (long) Math.floor(dist / step);
        for (long n = from; n <= to && t.items.size() < 400; n++) {
            double target = n * step;
            double f = Math.max(0, Math.min(1, (target - last.dist()) / Math.max(1e-9, dist - last.dist())));
            Vec3d at = last.pos().lerp(pos, f);
            long time = last.time() + Math.round((now - last.time()) * f);
            double gy = grounded ? Fx.ground(at).y : at.y;
            if (grounded && gy < at.y - 0.6) continue; // in a jump
            t.items.addLast(new Item((int) n, at, time, gy, target));
        }
    }

    private static void prune(Track t, long now, long life) {
        while (!t.points.isEmpty() && now - t.points.peekFirst().time() > life) t.points.removeFirst();
        while (!t.items.isEmpty() && now - t.items.peekFirst().time() > life) t.items.removeFirst();
    }

    private static final class Track {
        final ArrayDeque<Point> points = new ArrayDeque<>();
        final ArrayDeque<Item> items = new ArrayDeque<>();
        double dist;
        double step;
    }

    record Point(Vec3d pos, long time, double dist, double groundY) {}
    record Item(int n, Vec3d pos, long time, double groundY, double dist) {}

    private void draw(Render3D.Ctx c, Entity e, Vec3d head, Track t, long now, long life) {
        if (t.points.isEmpty() || (e == mc.player && VisualUtil.firstPerson() && !firstPerson.isOn())) return;
        List<Point> pts = new ArrayList<>(t.points);
        Point last = pts.get(pts.size() - 1);
        pts.add(new Point(head, now, t.dist + last.pos().distanceTo(head), last.groundY()));
        String m = mode.get();
        if (m.equals("Ribbon") || m.equals("Line") || m.equals("Sparks")) {
            ribbon(c, pts, now, life);
            return;
        }
        TrailStyles.draw(c, m, TrailStyles.path(m) ? TrailStyles.smooth(pts) : List.of(), pts, t.items, head, now, life, height.get(), this::col);
    }

    private void ribbon(Render3D.Ctx c, List<Point> pts, long now, long life) {
        Vec3d head = pts.get(pts.size() - 1).pos();
        for (int i = 0; i < pts.size() - 1; i++) {
            Point a = pts.get(i), b = pts.get(i + 1);
            float fa = strength(a, now, life) * near(a.pos(), head), fb = strength(b, now, life) * near(b.pos(), head);
            if (fa <= 0f && fb <= 0f) continue;
            // jumping on the spot would stack strips into a vertical line
            if (!mode.is("Sparks") && a.pos().subtract(b.pos()).horizontalLengthSquared() < 4.0E-4) continue;
            if (mode.is("Sparks")) {
                if (i % 3 == 0) {
                    double off = Math.sin(a.time() * 0.013) * 0.35 + 0.5;
                    Render3D.glowDot(c, a.pos().x, a.pos().y + height.get() * off, a.pos().z, 0.05 + 0.10 * fa, col(fa, fa));
                }
                continue;
            }
            boolean line = mode.is("Line");
            // the tail shrinks towards its middle as it fades
            double h = height.get(), mid = h * 0.5 + 0.05;
            double ha = line ? 0.02 : h * 0.5 * (0.25 + 0.75 * fa), hb = line ? 0.02 : h * 0.5 * (0.25 + 0.75 * fb);
            if (!line) {
                strip(c, a.pos(), b.pos(), mid, mid - ha, mid, mid - hb, col(fa, fa * 0.12f), col(fa, fa * 0.45f), col(fb, fb * 0.12f), col(fb, fb * 0.45f));
                strip(c, a.pos(), b.pos(), mid, mid + ha, mid, mid + hb, col(fa, fa * 0.12f), col(fa, fa * 0.45f), col(fb, fb * 0.12f), col(fb, fb * 0.45f));
                edge(c, a.pos(), b.pos(), mid - ha, mid - hb, fa, fb);
                edge(c, a.pos(), b.pos(), mid + ha, mid + hb, fa, fb);
            } else {
                edge(c, a.pos(), b.pos(), mid, mid, fa, fb);
            }
        }
    }

    /** Bright core with a soft halo above and below. */
    private void edge(Render3D.Ctx c, Vec3d a, Vec3d b, double ya, double yb, float fa, float fb) {
        int ca = col(fa, fa), cb = col(fb, fb), ga = col(fa, fa * 0.5f), gb = col(fb, fb * 0.5f), na = col(fa, 0), nb = col(fb, 0);
        double core = 0.012, glow = 0.09;
        strip(c, a, b, ya - core, ya + core, yb - core, yb + core, ca, ca, cb, cb);
        strip(c, a, b, ya + core, ya + glow, yb + core, yb + glow, ga, na, gb, nb);
        strip(c, a, b, ya - glow, ya - core, yb - glow, yb - core, na, ga, nb, gb);
    }

    private static void strip(Render3D.Ctx c, Vec3d a, Vec3d b, double a0, double a1, double b0, double b1,
                              int ca0, int ca1, int cb0, int cb1) {
        Render3D.wallQuad(c, a.x, a.y + a0, a.y + a1, a.z, b.x, b.y + b0, b.y + b1, b.z, ca0, ca1, cb0, cb1);
    }

    /** Fades the first part of the trail so it does not start as a hard edge inside the model. */
    private static float near(Vec3d p, Vec3d head) {
        return (float) Math.min(1.0, p.distanceTo(head) / 0.45);
    }

    private static float strength(Point p, long now, long life) {
        return TrailStyles.strength(p.time(), now, life);
    }

    private int col(float phase, float alpha) {
        return VisualUtil.color(useTheme.isOn(), color, phase * 0.8f, alpha);
    }
}
