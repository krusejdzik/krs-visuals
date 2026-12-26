package pl.krs.visuals.effect;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/** Glowing halo above the head; it tilts with the head. */
public class Halo extends Module {
    private static final int SEG = 48;

    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Minecraft", "Laser"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Ring", "Ring", "Double", "Crown", "Orbit",
            "Sunburst", "Broken halo", "Infinity", "Star chain", "Hologram rings", "Eclipse").when(() -> kind.is("Laser")));
    private final ModeSetting model = add(new ModeSetting("Halo model", "Golden halo", ModelHalos.NAMES).when(() -> kind.is("Minecraft")));
    private final NumberSetting size = add(new NumberSetting("Size", 0.32, 0.2, 0.6, 0.02));
    private final NumberSetting height = add(new NumberSetting("Height", 0.22, 0.1, 0.6, 0.02));
    private final BoolSetting others = add(new BoolSetting("Others", false));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFFFD479));

    public Halo() {
        super("Halo", "Glowing halo above your head.", Category.PLAYER);
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        render(c, mc.player);
        if (others.isOn()) for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p != mc.player && SharedEffects.of(p) == null) render(c, p);
    }

    private int col(double phase, float alpha) {
        return VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), alpha);
    }

    void render(Render3D.Ctx c, AbstractClientPlayerEntity p) {
        BodyPose pose = BodyPose.of(p, c.tickDelta);
        if (pose == null) return;
        double t = VisualUtil.now(), r = size.get() * (foreign() ? 1 : 1 + MusicPulse.aura()), h = height.get() + ConeHat.above(p) + (Ride.inside(p) ? 0.34 : 0) + 0.015 * Math.sin(t * 1.8);
        if (kind.is("Minecraft")) {
            ModelHalos.draw(c, p, model.get(), r, h, this::col);
            return;
        }
        switch (mode.get()) {
            case "Double" -> {
                ring(c, pose, r, h, 0.16 * Math.sin(t * 1.1), 0.16 * Math.cos(t * 1.1), 0.011, 1f);
                ring(c, pose, r * 0.68, h + 0.1, -0.22 * Math.sin(t * 1.4), -0.22 * Math.cos(t * 1.4), 0.008, 0.85f);
            }
            case "Crown" -> crown(c, pose, r, h - 0.06, t);
            case "Orbit" -> orbit(c, pose, r, h, t);
            case "Sunburst" -> sunburst(c, pose, r, h, t);
            case "Broken halo" -> broken(c, pose, r, h, t);
            case "Infinity" -> infinity(c, pose, r, h, t);
            case "Star chain" -> starChain(c, pose, r, h, t);
            case "Hologram rings" -> hologram(c, pose, r, h, t);
            case "Eclipse" -> eclipse(c, pose, r, h, t);
            default -> {
                ring(c, pose, r, h, 0, 0, 0.015, 1f);
                // a highlight travels around the ring
                Vec3d s = on(pose, r, h, 0, 0, t * 1.6);
                Render3D.glowDot(c, s.x, s.y, s.z, 0.07, 0xB0FFFFFF);
            }
        }
    }

    /** Point on a ring around the head; tx and tz tilt it. */
    private static Vec3d on(BodyPose pose, double r, double h, double tx, double tz, double a) {
        double x = Math.cos(a) * r, z = Math.sin(a) * r;
        return pose.head(x, h + x * tx + z * tz, z);
    }

    private void ring(Render3D.Ctx c, BodyPose pose, double r, double h, double tx, double tz, double core, float alpha) {
        Vec3d[] p = new Vec3d[SEG];
        for (int i = 0; i < SEG; i++) p[i] = on(pose, r, h, tx, tz, Math.PI * 2 * i / SEG);
        Lines3D.path(c, p, core, core * 4.5, true, i -> col(i / (double) SEG, alpha));
    }

    private void crown(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        int spikes = 8, per = 6, n = spikes * per;
        Vec3d[] low = new Vec3d[n], top = new Vec3d[n];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + t * 0.35;
            int spike = Math.round(i / (float) per);
            double near = 1 - Math.abs(i / (double) per - spike) * 2;   // 1 at a spike, 0 half way between two
            double up = 0.05 + (spike % 2 == 0 ? 0.17 : 0.10) * Math.pow(near, 1.4);
            double rr = r * (1 + up * 0.45);
            low[i] = pose.head(Math.cos(a) * r, h, Math.sin(a) * r);
            top[i] = pose.head(Math.cos(a) * rr, h + up, Math.sin(a) * rr);
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double pi = i / (double) n, pj = j / (double) n;
            Render3D.quad(c, Render3D.GLOW, low[i], low[j], top[j], top[i], col(pi, 0.5f), col(pj, 0.5f), col(pj, 0.15f), col(pi, 0.15f));
        }
        Lines3D.path(c, low, 0.011, 0.035, true, i -> col(i / (double) n, 1f));
        Lines3D.path(c, top, 0.006, 0.022, true, i -> col(i / (double) n, 0.95f));
        for (int i = 0; i < n; i += per) {
            Render3D.glowDot(c, top[i].x, top[i].y, top[i].z, 0.05, col(i / (double) n, (float) (0.65 + 0.35 * Math.sin(t * 2.5 + i))));
        }
    }

    private void orbit(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        ring(c, pose, r, h, 0, 0, 0.004, 0.35f);
        int n = 14;
        for (int k = 0; k < 3; k++) {
            double dir = Math.PI * 2 * k / 3, tx = 0.35 * Math.cos(dir), tz = 0.35 * Math.sin(dir), ph = k / 3.0;
            Vec3d[] p = new Vec3d[n + 1];
            for (int i = 0; i <= n; i++) p[i] = on(pose, r, h, tx, tz, t * 2.4 + dir - 1.5 * (1 - i / (double) n));
            Lines3D.path(c, p, 0.008, 0.03, false, i -> col(ph, 0.9f * i * i / (n * n)));
            Render3D.glowDot(c, p[n].x, p[n].y, p[n].z, 0.085, col(ph, 1f));
            Render3D.glowDot(c, p[n].x, p[n].y, p[n].z, 0.035, 0xE0FFFFFF);
        }
    }

    /** A ring with tapering rays that breathe one after another. */
    private void sunburst(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        ring(c, pose, r, h, 0, 0, 0.012, 0.9f);
        int rays = 16;
        for (int k = 0; k < rays; k++) {
            double a = Math.PI * 2 * k / rays + t * 0.25;
            double breathe = 0.7 + 0.3 * Math.sin(t * 1.2 - Math.PI * 2 * k / rays);
            double len = (k % 2 == 0 ? 0.42 : 0.24) * r * breathe;
            float ph = (float) (k / (double) rays);
            Vec3d base = on(pose, r, h, 0, 0, a), tip = on(pose, r + len, h, 0, 0, a);
            Vec3d side = tip.subtract(base).crossProduct(c.camera.subtract(base)).normalize().multiply(r * 0.05);
            Render3D.quad(c, Render3D.GLOW, base.subtract(side), base.add(side), tip, tip,
                    col(ph, 0.8f), col(ph, 0.8f), col(ph, 0.0f), col(ph, 0.0f));
            Lines3D.path(c, new Vec3d[]{base, tip}, 0.004, 0.02, false, i -> col(ph, 0.9f));
            Render3D.glowDot(c, tip.x, tip.y, tip.z, 0.03, col(ph, 0.9f));
        }
    }

    /** Separate arcs that drift apart and slowly join again, with light splinters in the gaps. */
    private void broken(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        int arcs = 6, per = 8;
        double join = 0.5 + 0.42 * Math.sin(t * 0.35);
        for (int k = 0; k < arcs; k++) {
            double ph = k / (double) arcs, a0 = Math.PI * 2 * k / arcs + t * 0.05;
            double span = Math.PI * 2 / arcs * (0.55 + 0.4 * join) * (0.8 + 0.2 * Math.sin(t * 0.5 + k * 1.7));
            double out = 0.03 * Math.sin(t * 0.45 + k * 2.1), up = 0.025 * Math.sin(t * 0.6 + k * 1.3);
            Vec3d[] p = new Vec3d[per];
            for (int i = 0; i < per; i++) p[i] = on(pose, r + out, h + up, 0, 0, a0 + span * i / (per - 1.0));
            Lines3D.path(c, p, 0.012, 0.05, false, i -> col(ph + i * 0.015, 0.95f));
            double gap = Math.PI * 2 / arcs - span, shade = Math.max(0, Math.min(1, gap / 0.28));
            for (int j = 0; j < 2; j++) {
                double a = a0 + span + gap * (j + 1) / 3.0, gl = 0.5 + 0.4 * Math.sin(t * 0.9 + k * 2.0 + j * 2.6);
                Vec3d s0 = on(pose, r + 0.02, h + 0.012, 0, 0, a), s1 = on(pose, r - 0.012, h - 0.01, 0, 0, a + 0.06);
                Lines3D.line(c, s0, s1, 0.003, 0.012, col(ph + 0.5, (float) (gl * shade)), col(ph + 0.5, 0f));
            }
        }
    }

    /** Point on the lying figure eight. */
    private static Vec3d lem(BodyPose pose, double a, double h, double s) {
        return pose.head(Math.cos(s) * a, h, Math.sin(s) * Math.cos(s) * a);
    }

    /** A lying figure eight with two lights running along it, a bright tail behind each. */
    private void infinity(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        int n = 72;
        double a = r * 1.35;
        Vec3d[] p = new Vec3d[n];
        for (int i = 0; i < n; i++) {
            double s = Math.PI * 2 * i / n;
            p[i] = pose.head(Math.cos(s) * a, h + 0.02 * Math.sin(t * 1.5 + s * 2), Math.sin(s) * Math.cos(s) * a);
        }
        Lines3D.path(c, p, 0.011, 0.045, true, i -> col(i / (double) n, 0.85f));
        for (int k = 0; k < 2; k++) {
            double s0 = t * 1.1 + k * Math.PI;
            for (int j = 0; j < 8; j++) {
                double s = s0 - j * 0.09;
                Vec3d at = lem(pose, a, h + 0.02 * Math.sin(t * 1.5 + s * 2), s);
                float fade = (float) (0.9 * Math.pow(1 - j / 8.0, 1.5));
                Render3D.glowDot(c, at.x, at.y, at.z, 0.045 * (1 - j * 0.09) + 0.012, col(s / (Math.PI * 2), fade));
            }
        }
    }

    /** A chain of small stars, each turning and twinkling in turn. */
    private void starChain(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        int n = 9;
        Vec3d[] chain = new Vec3d[n];
        for (int k = 0; k < n; k++) chain[k] = on(pose, r, h, 0, 0, Math.PI * 2 * k / n + t * 0.3);
        Lines3D.path(c, chain, 0.0035, 0.012, true, i -> col(i / (double) n, 0.4f));
        for (int k = 0; k < n; k++) {
            double cx = Math.cos(Math.PI * 2 * k / n + t * 0.3) * r, cz = Math.sin(Math.PI * 2 * k / n + t * 0.3) * r;
            double spin = t * 0.9 + k * 0.7, ph = k / (double) n;
            float tw = (float) (0.65 + 0.35 * Math.sin(t * 1.4 - Math.PI * 2 * k / n));
            Vec3d[] star = new Vec3d[10];
            for (int i = 0; i < 10; i++) {
                double a = spin + Math.PI * i / 5, rr = i % 2 == 0 ? r * 0.23 : r * 0.1;
                star[i] = pose.head(cx + Math.cos(a) * rr, h, cz + Math.sin(a) * rr);
            }
            Lines3D.path(c, star, 0.005, 0.02, true, i -> col(ph + i * 0.01, tw));
            Render3D.glowDot(c, chain[k].x, chain[k].y, chain[k].z, 0.02, col(k / (double) n, 0.6f * tw));
        }
    }

    /** Concentric arcs with gaps and tick marks turning at different speeds, with a scanning dot. */
    private void hologram(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        double[] rad = {r, r * 0.76, r * 0.55}, speed = {0.5, -0.75, 1.05};
        int[] arcsPer = {4, 3, 5};
        for (int k = 0; k < 3; k++) {
            double ph = k * 0.33;
            for (int s = 0; s < arcsPer[k]; s++) {
                double a0 = Math.PI * 2 * s / arcsPer[k] + t * speed[k], span = Math.PI * 2 / arcsPer[k] * 0.68;
                Vec3d[] p = new Vec3d[10];
                for (int i = 0; i < 10; i++) p[i] = on(pose, rad[k], h, 0, 0, a0 + span * i / 9.0);
                Lines3D.path(c, p, 0.006, 0.025, false, i -> col(ph + i * 0.01, 0.8f));
            }
            int ticks = 8 + k * 4;
            for (int i = 0; i < ticks; i++) {
                double a = Math.PI * 2 * i / ticks + t * speed[k] + 0.3;
                Vec3d in = on(pose, rad[k] - r * 0.05, h, 0, 0, a), out = on(pose, rad[k] + r * 0.04, h, 0, 0, a);
                Lines3D.line(c, in, out, 0.003, 0.01, col(ph, 0.7f), col(ph, 0.7f));
            }
        }
        Vec3d scan = on(pose, rad[1], h, 0, 0, t * 1.3);
        Render3D.glowDot(c, scan.x, scan.y, scan.z, 0.05, col(t * 1.3 / (Math.PI * 2), 1f));
        Render3D.glowDot(c, scan.x, scan.y, scan.z, 0.02, 0xD0FFFFFF);
    }

    /** A standing ring behind the head with a corona of uneven rays and a travelling diamond. */
    private void eclipse(Render3D.Ctx c, BodyPose pose, double r, double h, double t) {
        double big = r * 1.25, back = 0.14, cy = h * 0.6 + 0.1;
        int n = 48;
        Vec3d[] p = new Vec3d[n];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            p[i] = pose.head(Math.cos(a) * big, cy + Math.sin(a) * big, back);
        }
        Lines3D.path(c, p, 0.01, 0.04, true, i -> col(i / (double) n, 0.9f));
        for (int k = 0; k < 14; k++) {
            double a = Math.PI * 2 * k / 14 + 0.13 * Math.sin(k * 3.7);
            double len = r * (0.08 + 0.22 * HatModel.noise(k, 1, 7));
            double breathe = 0.75 + 0.25 * Math.sin(t * 0.7 + k * 1.9);
            float shimmer = (float) (0.35 + 0.3 * Math.sin(t * 0.9 + k * 2.4));
            Vec3d base = pose.head(Math.cos(a) * big, cy + Math.sin(a) * big, back);
            Vec3d tip = pose.head(Math.cos(a) * (big + len * breathe), cy + Math.sin(a) * (big + len * breathe), back);
            Lines3D.line(c, base, tip, 0.004, 0.02, col(k / 20.0, shimmer), col(k / 20.0, 0f));
        }
        double da = t * 0.3;
        Vec3d d = pose.head(Math.cos(da) * big, cy + Math.sin(da) * big, back);
        Render3D.glowDot(c, d.x, d.y, d.z, 0.05, col(da / (Math.PI * 2), 1f));
        Render3D.glowDot(c, d.x, d.y, d.z, 0.02, 0xD0FFFFFF);
    }
}
