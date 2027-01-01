package pl.krs.visuals.effect;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.function.IntUnaryOperator;

/** Light around the current combat target, or a blocky figure above it. Hidden behind walls like everything else. */
public class TargetMarker extends Module {
    /** Set only by the self-test. */
    public static net.minecraft.entity.Entity demo;
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Model", "Laser"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Ring", "Ring", "Magic circle", "Helix", "Brackets", "Orbit cubes", "Spirits", "Box",
            "Radar", "Orbits", "Lightning cage", "Crosshair lock", "Flame ring", "Falling rings").when(() -> kind.is("Laser")));
    private final ModeSetting model = add(new ModeSetting("Model marker", "Diamond", "Diamond", "Arrow", "Skull", "Swords", "Crown")
            .when(() -> kind.is("Model")));
    private final NumberSetting radius = add(new NumberSetting("Radius", 0.6, 0.2, 2.0, 0.05)
            .when(() -> kind.is("Laser") && !mode.is("Box") && !mode.is("Brackets") && !mode.is("Crosshair lock")));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.4, 2, 0.05).when(() -> kind.is("Model")));
    private final BoolSetting hitOnly = add(new BoolSetting("Only after a hit", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true));

    private Entity shown;
    private float fade;
    private long lastFrame;

    @Override public void leaveWorld() { super.leaveWorld(); lastHit = shown = null; fade = 0; }

    public TargetMarker() {
        super("TargetMarker", "Highlights the entity you hit or look at.", Category.COMBAT);
    }

    private static Entity lastHit;
    private static long lastHitAt;

    public static void onAttack(Entity target) {
        lastHit = target;
        lastHitAt = System.currentTimeMillis();
    }

    /** The entity you hit in the last 3 seconds, otherwise the one under the crosshair. */
    private Entity target() {
        Entity e = lastHit != null && System.currentTimeMillis() - lastHitAt < 3000 && lastHit.isAlive() ? lastHit : hitOnly.isOn() ? null : mc.targetedEntity;
        if (e == null) e = demo;
        if (e instanceof LivingEntity && e != mc.player && !e.isRemoved() && e.isAlive() && !e.isInvisible()) return e;
        return null;
    }

    private int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) phase, (float) alpha); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        Entity found = target();
        long ms = System.currentTimeMillis();
        float dt = Math.min(0.1f, (ms - lastFrame) / 1000f);
        lastFrame = ms;
        if (found != null && found != shown) { shown = found; fade = 0f; }
        fade = Math.max(0f, Math.min(1f, fade + (found != null ? dt : -dt) * 5f));
        Entity e = shown;
        if (e == null || fade <= 0f || e.getEntityWorld() != mc.world) { shown = null; return; }
        Vec3d p = Render3D.lerpPos(e, c.tickDelta);
        double height = e.getHeight(), now = VisualUtil.now();
        float phase = (float) ((now * 0.15) % 1.0);
        double hit = e == lastHit ? Math.max(0, 1 - (ms - lastHitAt) / 260.0) : 0; // jumps a little with every hit

        if (kind.is("Model")) { model(c, e, p, height, now, hit); return; }
        double r = Math.max(radius.get(), e.getWidth() * 0.5 + 0.2) * (1.35 - 0.35 * Fx.out(fade)) * (1 + hit * 0.18);
        switch (mode.get()) {
            case "Box" -> drawBox(c, e.getBoundingBox().offset(p.subtract(e.getEntityPos())), phase);
            case "Brackets" -> brackets(c, p.add(0, height / 2, 0), Math.max(height * 0.56, e.getWidth() * 0.75) * (1.5 - 0.5 * Fx.out(fade)) * (1 + hit * 0.12), now, phase, hit);
            case "Magic circle" -> circle(c, p, r * 1.35, now, phase);
            case "Helix" -> helix(c, p, r, height, now, phase);
            case "Orbit cubes" -> cubes(c, p, r, height, now);
            case "Spirits" -> spirits(c, p, r, height, phase);
            case "Radar" -> radar(c, p, r, now, phase);
            case "Orbits" -> orbits(c, p, r, height, now, phase);
            case "Lightning cage" -> cage(c, p, r, height, now, phase);
            case "Crosshair lock" -> lock(c, p.add(0, height / 2, 0), Math.max(height * 0.56, e.getWidth() * 0.75) * (1.5 - 0.5 * Fx.out(fade)) * (1 + hit * 0.12), now, phase, hit);
            case "Flame ring" -> flames(c, p, r, now, phase);
            case "Falling rings" -> falling(c, p, r, height, now, phase);
            default -> ring(c, p, r, height, now, phase);
        }
    }

    /** A ring sweeping up and down, with a wake on the side it came from. */
    private void ring(Render3D.Ctx c, Vec3d p, double r, double height, double now, float phase) {
        double w = now * 2.6, y = p.y + height * (0.5 - 0.5 * Math.cos(w)), wake = -Math.sin(w) * 0.55 * Math.min(1.0, height);
        IntUnaryOperator col = i -> col(i / 1000f + phase, fade);
        Render3D.glowWall(c, p.x, y, y + wake, p.z, r, 0.55f, 0f, 64, col);
        Render3D.glowRing(c, p.x, y, p.z, r, 0.02, 0.12, 64, col);
    }

    private void spirits(Render3D.Ctx c, Vec3d p, double r, double height, float phase) {
        for (int k = 0; k < 3; k++) for (int j = 0; j < 26; j++) {
            double t = VisualUtil.now() - j * 0.016, a = t * 4.2 + k * Math.PI * 2 / 3;
            double y = p.y + height * (0.5 + 0.38 * Math.sin(t * 2.1 + k * 2.1));
            float tail = 1f - j / 26f;
            Render3D.glowDot(c, p.x + Math.cos(a) * r, y, p.z + Math.sin(a) * r, 0.04 + 0.11 * tail, col(phase + k / 3f, fade * tail * tail * 0.8f));
        }
    }

    private static Vec3d on(Vec3d p, double a, double r, double y) { return new Vec3d(p.x + Math.cos(a) * r, p.y + y, p.z + Math.sin(a) * r); }

    /** Two turning rings with a star and small signs between them, lying on the ground. */
    private void circle(Render3D.Ctx c, Vec3d p, double r, double now, float phase) {
        double y = 0.05, turn = now * 0.7;
        IntUnaryOperator col = i -> col(i / 1000f + phase, fade);
        Render3D.glowRing(c, p.x, p.y + y, p.z, r, 0.018, 0.09, 64, col);
        Render3D.glowRing(c, p.x, p.y + y, p.z, r * 0.74, 0.01, 0.05, 56, col);
        Render3D.band(c, p.x, p.y + y, p.z, r * 0.1, r * 0.74, 0.02f, 0.16f, 48, col);
        Render3D.glowWall(c, p.x, p.y + y, p.y + y + 0.35, p.z, r, 0.28f, 0f, 64, col);
        for (int s = 0; s < 2; s++) {
            Vec3d[] tri = new Vec3d[3];
            for (int i = 0; i < 3; i++) tri[i] = on(p, -turn + s * Math.PI / 3 + i * Math.PI * 2 / 3, r * 0.74, y + 0.005);
            int line = col(phase + s * 0.4f, fade * 0.9);
            Lines3D.path(c, tri, 0.01, 0.05, true, i -> line);
        }
        // signs: a few straight strokes each, the same ones every time
        for (int i = 0; i < 10; i++) {
            double a = turn + i * Math.PI / 5, rm = r * 0.87, h = r * 0.075;
            Vec3d o = on(p, a, rm, y + 0.005), u = new Vec3d(Math.cos(a), 0, Math.sin(a)).multiply(h), v = new Vec3d(-Math.sin(a), 0, Math.cos(a)).multiply(h * 0.7);
            int line = ColorUtil.lerp(col(phase + i * 0.1f, fade), col(0, 0) | 0xFFFFFF, 0.2f), bits = 0b1011_0110_1101 >> (i % 5) | i;
            Lines3D.line(c, o.subtract(u), o.add(u), 0.007, 0.025, line, line);
            if ((bits & 1) != 0) Lines3D.line(c, o.add(u), o.add(v), 0.007, 0.025, line, line);
            if ((bits & 2) != 0) Lines3D.line(c, o.add(v), o.subtract(u), 0.007, 0.025, line, line);
            if ((bits & 4) != 0) Lines3D.line(c, o.add(u), o.subtract(v), 0.007, 0.025, line, line);
        }
        for (int i = 0; i < 7; i++) {
            double k = (now * 0.45 + i / 7.0) % 1, a = i * 2.4 + now * 0.5;
            Vec3d d = on(p, a, r * (0.75 + 0.2 * Math.sin(i * 5)), y + k * 1.3);
            Render3D.glowDot(c, d.x, d.y, d.z, 0.05, col(phase + i * 0.14f, fade * Math.sin(Math.PI * k) * 0.8));
        }
    }

    private void helix(Render3D.Ctx c, Vec3d p, double r, double height, double now, float phase) {
        int n = 40;
        for (int s = 0; s < 2; s++) {
            Vec3d[] q = new Vec3d[n + 1];
            double base = now * 2.4 + s * Math.PI;
            for (int i = 0; i <= n; i++) q[i] = on(p, base + i / (double) n * Math.PI * 2.4, r, height * 1.05 * i / n);
            int strand = s;
            Lines3D.path(c, q, 0.016, 0.085, false, i -> {
                double u = i / (double) n, wave = 0.55 + 0.45 * Math.sin(u * 9 - now * 7);
                return col(phase + u * 0.5 + strand * 0.3, fade * wave * Math.min(1, Math.min(u, 1 - u) * 7));
            });
        }
        for (int i = 3; i < n; i += 5) {
            double a = now * 2.4 + i / (double) n * Math.PI * 2.4, y = height * 1.05 * i / n, al = fade * 0.28 * Math.min(1, Math.min(i, n - i) / 6.0);
            int k = col(phase + i * 0.02, al);
            Lines3D.line(c, on(p, a, r, y), on(p, a + Math.PI, r, y), 0.004, 0.025, k, k);
        }
    }

    /** Four corners in the plane of the screen that close on the target. */
    private void brackets(Render3D.Ctx c, Vec3d mid, double s, double now, float phase, double hit) {
        Vec3d front = mid.add(c.camera.subtract(mid).normalize().multiply(s * 0.55));
        double turn = (1 - Fx.out(fade)) * 1.2 + hit * 0.25, len = s * 0.42, beat = s * (1 + 0.035 * Math.sin(now * 5));
        for (int i = 0; i < 4; i++) {
            int sx = i == 0 || i == 3 ? 1 : -1, sy = i < 2 ? 1 : -1;
            double[][] q = {{sx * beat, sy * (beat - len)}, {sx * beat, sy * beat}, {sx * (beat - len), sy * beat}};
            Vec3d[] l = new Vec3d[3];
            for (int k = 0; k < 3; k++) l[k] = front.add(Fx.camera(c, q[k][0] * Math.cos(turn) - q[k][1] * Math.sin(turn), q[k][0] * Math.sin(turn) + q[k][1] * Math.cos(turn)));
            int a = col(phase + i * 0.2, fade);
            Lines3D.line(c, l[0], l[1], 0.018 * s, 0.07 * s, a, a);
            Lines3D.line(c, l[1], l[2], 0.018 * s, 0.07 * s, a, a);
        }
    }

    private void cubes(Render3D.Ctx c, Vec3d p, double r, double height, double now) {
        int n = 6;
        double y = height * 0.5;
        for (int i = 0; i < n; i++) {
            double a = now * 1.9 + i * Math.PI * 2 / n, h = 0.085 * Fx.pop(fade);
            Vec3d o = on(p, a, r, y + Math.sin(now * 2.3 + i * Math.PI / 1.5) * height * 0.22);
            Quaternionf q = new Quaternionf().rotationXYZ((float) (now * 1.7 + i), (float) (now * 2.1 + i * 2), 0);
            Vec3d[] v = new Vec3d[8];
            for (int k = 0; k < 8; k++) {
                var x = q.transform(new org.joml.Vector3f((k & 1) == 0 ? -1 : 1, (k & 2) == 0 ? -1 : 1, (k & 4) == 0 ? -1 : 1));
                v[k] = o.add(x.x * h, x.y * h, x.z * h);
            }
            int line = ColorUtil.lerp(col(i / (double) n, fade), 0xFFFFFFFF, 0.2f), fill = col(i / (double) n, fade * 0.22);
            for (int[] f : new int[][]{{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}})
                Render3D.quad(c, Render3D.GLOW, v[f[0]], v[f[1]], v[f[2]], v[f[3]], fill, fill, fill, fill);
            for (int k = 0; k < 8; k++) for (int b = 1; b < 8; b <<= 1) if ((k & b) == 0) Lines3D.line(c, v[k], v[k | b], 0.006, 0.028, line, line);
            for (int j = 1; j < 9; j++) {
                Vec3d t = on(p, a - j * 0.055, r, y + Math.sin((now - j * 0.029) * 2.3 + i * Math.PI / 1.5) * height * 0.22);
                Render3D.glowDot(c, t.x, t.y, t.z, 0.07 * (1 - j / 9.0), col(i / (double) n, fade * 0.35 * (1 - j / 9.0)));
            }
        }
    }

    /** Radar on the ground: a ring in four quarters, a sweeping ray with a fading wake, ticks every 30 degrees. */
    private void radar(Render3D.Ctx c, Vec3d p, double r, double now, float phase) {
        double y = 0.05, sweep = now * 1.7;
        Render3D.band(c, p.x, p.y + y, p.z, r - 0.02, r + 0.02, 1f, 1f, 32, i -> {
            double u = (i / 1000.0 * Math.PI * 2 - Math.PI / 4) % (Math.PI / 2);
            if (u < 0) u += Math.PI / 2;
            return Math.min(u, Math.PI / 2 - u) < 0.08 ? 0 : col(i / 1000f + phase, fade * 0.9);
        });
        Render3D.band(c, p.x, p.y + y, p.z, r * 0.12, r - 0.02, 1f, 1f, 32, i -> {
            double behind = ((sweep - i / 1000.0 * Math.PI * 2) % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2);
            double k = behind < 1.22 ? 1 - behind / 1.22 : 0;
            return col(phase + 0.3f, fade * 0.5 * k * k);
        });
        for (int i = 0; i < 12; i++) { // ticks every 30 degrees, longer every 90
            double a = i * Math.PI / 6;
            int k = col(phase + i * 0.04f, fade * 0.85);
            Lines3D.line(c, on(p, a, r * (i % 3 == 0 ? 0.82 : 0.9), y), on(p, a, r * (i % 3 == 0 ? 1.1 : 1.03), y), 0.005, 0.02, k, k);
        }
        int beam = col(phase + 0.3f, fade);
        Vec3d tip = on(p, sweep, r, y);
        Lines3D.line(c, on(p, sweep, r * 0.12, y), tip, 0.008, 0.035, beam, beam);
        Render3D.glowDot(c, tip.x, tip.y, tip.z, 0.05, beam);
    }

    /** A point of a ring of radius r around p, tilted by tilt from the ground and turned by phi around the vertical. */
    private static Vec3d tilt(Vec3d p, double t, double r, double y, double cb, double sb, double cf, double sf) {
        double x = Math.cos(t), z = Math.sin(t) * cb;
        return new Vec3d(p.x + (x * cf + z * sf) * r, p.y + y - Math.sin(t) * sb * r, p.z + (z * cf - x * sf) * r);
    }

    /** Three tilted rings like an atom, each carrying a bright dot with a fading tail. */
    private void orbits(Render3D.Ctx c, Vec3d p, double r, double height, double now, float phase) {
        double mid = height * 0.5;
        for (int k = 0; k < 3; k++) {
            double cb = Math.cos(0.9 + k * 0.4), sb = Math.sin(0.9 + k * 0.4);
            double cf = Math.cos(k * Math.PI / 3), sf = Math.sin(k * Math.PI / 3);
            int n = 22, ring = k;
            Vec3d[] q = new Vec3d[n];
            for (int i = 0; i < n; i++) q[i] = tilt(p, i / (double) n * Math.PI * 2, r, mid, cb, sb, cf, sf);
            Lines3D.path(c, q, 0.007, 0.028, true, i -> col(phase + ring * 0.33f, fade * 0.7));
            double speed = (k % 2 == 0 ? 1 : -1) * (2.1 + k * 0.55);
            for (int j = 0; j < 7; j++) {
                Vec3d e = tilt(p, (now - j * 0.055) * speed, r, mid, cb, sb, cf, sf);
                double tail = 1 - j / 7.0;
                Render3D.glowDot(c, e.x, e.y, e.z, 0.028 + 0.07 * tail, col(phase + ring * 0.33f, fade * tail * tail));
            }
        }
    }

    /** A cage of six bolts from the ground to the head, circling slowly and re-jagged twelve times a second. */
    private void cage(Render3D.Ctx c, Vec3d p, double r, double height, double now, float phase) {
        IntUnaryOperator col = i -> col(i / 1000f + phase, fade * 0.7);
        Render3D.band(c, p.x, p.y + 0.05, p.z, r - 0.012, r + 0.012, 1f, 1f, 32, col);
        Render3D.band(c, p.x, p.y + height, p.z, r - 0.012, r + 0.012, 1f, 1f, 32, col);
        long seed = (long) (now * 12);
        for (int i = 0; i < 6; i++) {
            double a = now * 0.55 + i * Math.PI / 3;
            int k = col(phase + i * 0.15f, fade * 0.95);
            Fx.bolt(c, on(p, a, r, 0.03), on(p, a, r, height - 0.02), 5, r * 0.3, seed * 31 + i * 7, 0.007, 0.03, k);
        }
    }

    /** Lock-on sight in the plane of the screen: counter-turning arcs and four wedges snapping inwards. */
    private void lock(Render3D.Ctx c, Vec3d mid, double s, double now, float phase, double hit) {
        Vec3d front = mid.add(c.camera.subtract(mid).normalize().multiply(s * 0.55));
        double ro = s * 0.72 * (1 + 0.03 * Math.sin(now * 5));
        for (int k = 0; k < 3; k++) { // outer ring: three long arcs one way
            int line = col(phase + k * 0.25f, fade * 0.9);
            Vec3d[] arc = new Vec3d[9];
            for (int i = 0; i < 9; i++) {
                double a = now * 0.9 + k * Math.PI * 2 / 3 + (i / 8.0 - 0.5) * 1.65;
                arc[i] = front.add(Fx.camera(c, Math.cos(a) * ro, Math.sin(a) * ro));
            }
            Lines3D.path(c, arc, 0.01 * s, 0.045 * s, false, i -> line);
        }
        for (int k = 0; k < 4; k++) { // inner ring: four short arcs the other way
            int line = col(phase + 0.5f + k * 0.2f, fade * 0.9);
            Vec3d[] arc = new Vec3d[6];
            for (int i = 0; i < 6; i++) {
                double a = -now * 1.6 + k * Math.PI / 2 + (i / 5.0 - 0.5) * 0.75;
                arc[i] = front.add(Fx.camera(c, Math.cos(a) * s * 0.42, Math.sin(a) * s * 0.42));
            }
            Lines3D.path(c, arc, 0.008 * s, 0.04 * s, false, i -> line);
        }
        double d = s * (1.02 - 0.28 * Fx.out(fade)) * (1 - hit * 0.12), w = s * 0.14; // wedges close in, jump on a hit
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2, dx = Math.cos(a), dy = Math.sin(a);
            Vec3d[] tri = {
                    front.add(Fx.camera(c, dx * (d - w * 2), dy * (d - w * 2))),
                    front.add(Fx.camera(c, dx * d - dy * w, dy * d + dx * w)),
                    front.add(Fx.camera(c, dx * d + dy * w, dy * d - dx * w))};
            int line = col(phase + 0.25f, fade * (0.85 + 0.15 * hit));
            Lines3D.path(c, tri, 0.01 * s, 0.04 * s, true, i -> line);
        }
    }

    /** Thirty small flames around the feet, each a camera-facing strip, bright at the base and gone at the tip. */
    private void flames(Render3D.Ctx c, Vec3d p, double r, double now, float phase) {
        int n = 30;
        Vec3d right = new Vec3d(c.camRight.x, c.camRight.y, c.camRight.z);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            double h = 0.25 + 0.35 * (0.5 + 0.5 * Math.sin(now * (2.1 + (i % 5) * 0.45) + i * 2.4));
            Vec3d q = on(p, a, r, 0.03), out = new Vec3d(Math.cos(a), 0, Math.sin(a)).multiply(Math.sin(now * 1.8 + i * 1.3) * 0.05 + 0.06);
            float hue = phase + i / (float) n;
            for (int s = 0; s < 4; s++) {
                double u0 = s / 4.0, u1 = (s + 1) / 4.0;
                Vec3d f0 = q.add(out.multiply(u0)).add(0, u0 * h, 0), f1 = q.add(out.multiply(u1)).add(0, u1 * h, 0);
                int k0 = col(hue, fade * 0.55 * Math.pow(1 - u0, 1.4)), k1 = col(hue, fade * 0.55 * Math.pow(1 - u1, 1.4));
                Render3D.quad(c, Render3D.GLOW, f0.subtract(right.multiply(0.06 * (1 - u0))), f0.add(right.multiply(0.06 * (1 - u0))),
                        f1.add(right.multiply(0.06 * (1 - u1))), f1.subtract(right.multiply(0.06 * (1 - u1))), k0, k0, k1, k1);
            }
        }
    }

    /** Four rings dropping from above the head to the ground, fading in and out, a little wider at the bottom. */
    private void falling(Render3D.Ctx c, Vec3d p, double r, double height, double now, float phase) {
        for (int k = 0; k < 4; k++) {
            double u = (now * 0.4 + k / 4.0) % 1;
            double y = p.y + height + 0.35 - u * (height + 0.32), rr = r * (0.7 + 0.4 * u);
            float vis = (float) Math.pow(Math.sin(Math.PI * u), 0.7);
            int ring = k;
            Render3D.band(c, p.x, y, p.z, rr - 0.014, rr + 0.014, 1f, 1f, 28, i -> col(i / 1000f + phase + ring * 0.25f, fade * vis * 0.85));
        }
    }

    private void model(Render3D.Ctx c, Entity e, Vec3d p, double height, double now, double hit) {
        int accent = useTheme.isOn() ? Bridges.STYLE.accent(0) : color.get(0);
        double s = 0.05 * size.get() * Math.max(0, Fx.pop(fade)) * (1 + hit * 0.35);
        // above the name of a player
        Vec3d top = p.add(0, height + (e.hasCustomName() || e instanceof net.minecraft.entity.player.PlayerEntity ? 0.62 : 0.28) + 0.06 * Math.sin(now * 3), 0);
        int light = Fx.light(p.add(0, height, 0));
        Quaternionf spin = new Quaternionf().rotationY((float) (now * 1.8 + hit * 2)), face = new Quaternionf().rotationY((float) Math.atan2(c.camera.x - p.x, c.camera.z - p.z) + (float) Math.PI);
        switch (model.get()) {
            case "Arrow" -> Fx.model(c, Shapes.ARROW, top.add(0, s * 5.5 + 0.14 * Math.abs(Math.sin(now * 3.4)), 0), spin, s, Fx.FULL, accent, 255);
            case "Skull" -> Fx.model(c, Shapes.SKULL, top.add(0, s * 4.5, 0), face.rotateY((float) Math.sin(now * 1.6) * 0.35f).rotateX((float) hit * -0.5f), s, light, accent, 255);
            case "Crown" -> Fx.model(c, Shapes.CROWN, p.add(0, height + (top.y - p.y - height) * 0.75 + s * 2, 0), spin, s, light, accent, 255);
            case "Swords" -> {
                for (int i = 0; i < 2; i++) {
                    double a = now * 2.2 + i * Math.PI, r = e.getWidth() * 0.5 + 0.45 * size.get() - hit * 0.15;
                    Vec3d at = on(p, a, r, height * 0.55 + 0.08 * Math.sin(now * 2.6 + i * 2));
                    // tips down and slightly inwards, like a guard circling the target
                    Quaternionf q = new Quaternionf().rotationY((float) (Math.PI / 2 - a)).rotateX((float) Math.PI + 0.22f);
                    Fx.model(c, Shapes.SWORD, at, q, s * 0.62, light, accent, 255);
                }
            }
            default -> Fx.model(c, Shapes.DIAMOND, top.add(0, s * 5.4, 0), spin, s, Fx.FULL, accent, 255);
        }
    }

    private void drawBox(Render3D.Ctx c, Box b, float phase) {
        int low = col(phase, 0.06f * fade), top = col(phase + 0.3f, 0.3f * fade);
        Vec3d p000 = new Vec3d(b.minX, b.minY, b.minZ), p001 = new Vec3d(b.minX, b.minY, b.maxZ);
        Vec3d p010 = new Vec3d(b.minX, b.maxY, b.minZ), p011 = new Vec3d(b.minX, b.maxY, b.maxZ);
        Vec3d p100 = new Vec3d(b.maxX, b.minY, b.minZ), p101 = new Vec3d(b.maxX, b.minY, b.maxZ);
        Vec3d p110 = new Vec3d(b.maxX, b.maxY, b.minZ), p111 = new Vec3d(b.maxX, b.maxY, b.maxZ);
        Render3D.quad(c, Render3D.GLOW, p000, p001, p011, p010, low, low, top, top);
        Render3D.quad(c, Render3D.GLOW, p100, p101, p111, p110, low, low, top, top);
        Render3D.quad(c, Render3D.GLOW, p000, p100, p110, p010, low, low, top, top);
        Render3D.quad(c, Render3D.GLOW, p001, p101, p111, p011, low, low, top, top);
        Render3D.quad(c, Render3D.GLOW, p010, p110, p111, p011, top, top, top, top);
        Render3D.quad(c, Render3D.GLOW, p000, p100, p101, p001, low, low, low, low);
        Render3D.boxOutline(c, b, col(phase + 0.15f, 0.8f * fade));
    }
}
