package pl.krs.visuals.effect;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.GlowParticles;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** Light or blocky pieces where your attacks land. */
public class HitEffect extends Module {
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Model", "Laser"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Slash", "Slash", "Shards", "Rays", "Arcs", "Hexagons", "Ring", "Particles", "Both", "Bubbles")
            .when(() -> kind.is("Laser")));
    private final ModeSetting model = add(new ModeSetting("Model effect", "Pieces", "Pieces", "Hearts", "Stars", "Snowflakes", "Emeralds", "Coins")
            .when(() -> kind.is("Model")));
    private final ModeSetting particles = add(new ModeSetting("Particles", "Glow", "Glow", "Crit", "Enchanted", "End rod", "Electric")
            .when(() -> kind.is("Laser") && (mode.is("Particles") || mode.is("Both"))));
    private final NumberSetting amount = add(new NumberSetting("Amount", 8, 1, 30, 1)
            .when(() -> kind.is("Model") || !mode.is("Ring") && !mode.is("Slash") && !mode.is("Hexagons") && !mode.is("Bubbles")));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.4, 2, 0.05));
    private final NumberSetting duration = add(new NumberSetting("Duration", 0.7, 0.2, 2.0, 0.05)
            .when(() -> kind.is("Laser") && mode.is("Bubbles")));
    private final BoolSetting critical = add(new BoolSetting("Stronger criticals", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> kind.is("Laser")));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFFF5577, true).when(() -> kind.is("Laser")));

    private final GlowParticles glow = new GlowParticles();
    private final Debris debris = new Debris();
    private final List<Hit> hits = new ArrayList<>();

    private record Hit(Vec3d pos, long start, long seed, boolean crit) {}

    public HitEffect() {
        super("HitEffect", "Light or blocky pieces where you hit something.", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        hits.clear();
        glow.clear();
        debris.clear();
    }

    public static void onAttack(Entity target, boolean crit) {
        HitEffect m = ModuleManager.get(HitEffect.class);
        if (m != null && m.isEnabled() && target != null) m.handleAttack(target, crit);
    }

    private void handleAttack(Entity target, boolean crit) {
        crit &= critical.isOn();
        Vec3d at = target.getBoundingBox().getCenter(), eye = mc.gameRenderer.getCamera().getCameraPos();
        if (mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() == target) at = h.getPos();
        // in front of the body, not inside it
        Vec3d near = eye.subtract(at);
        at = at.add(near.normalize().multiply(Math.min(kind.is("Model") ? 0.3 : mode.is("Slash") ? 0.85 : 0.5, near.length() * 0.42)));
        if (hits.size() > 12) hits.remove(0);
        if (kind.is("Laser")) hits.add(new Hit(at, System.currentTimeMillis(), ThreadLocalRandom.current().nextLong(), crit));
        if (kind.is("Model")) pieces(target, at, crit);
        else if (mode.is("Particles") || mode.is("Both")) spawnParticles(at, crit);
    }

    private void pieces(Entity target, Vec3d at, boolean crit) {
        Random r = new Random();
        int n = Math.round(amount.getInt() * (crit ? 1.8f : 1));
        double k = size.get() * (crit ? 1.2 : 1);
        Look look = model.is("Pieces") && target instanceof LivingEntity e ? Look.of(e) : new Look(null, new int[]{0xFF8A6B45, 0xFFA58659});
        HatModel shape = switch (model.get()) {
            case "Hearts" -> Shapes.HEART;
            case "Stars" -> Shapes.STAR;
            case "Snowflakes" -> Shapes.FLAKE;
            case "Emeralds" -> Shapes.GEM;
            case "Coins" -> Shapes.COIN;
            default -> null;
        };
        for (int i = 0; i < n; i++) {
            Vec3d v = debris.direction(0.5).multiply((2 + r.nextDouble() * 2.4) * (crit ? 1.3 : 1));
            if (shape == null) {
                look.dress(debris.add(at, v, (0.06 + r.nextDouble() * 0.08) * k, 1 + r.nextDouble() * 0.8), r);
                continue;
            }
            Debris.Piece p = debris.add(at, v, (0.02 + r.nextDouble() * 0.014) * k, 1 + r.nextDouble() * 0.7);
            p.model = shape;
            if (model.is("Hearts") || model.is("Snowflakes")) { p.gravity = model.is("Hearts") ? -0.8f : 1.2f; p.drag = 0.05f; }
            if (!model.is("Coins")) { p.axis.set(0, 1, 0); p.rot.rotationY(r.nextFloat() * 6); }
        }
    }

    private void spawnParticles(Vec3d center, boolean crit) {
        int n = Math.round(amount.getInt() * (crit ? 1.8f : 1));
        if (particles.is("Glow")) {
            glow.burst(center, n * 2, 4.5, 0.7f, (float) (0.09 * size.get()));
            return;
        }
        ParticleEffect type = switch (particles.get()) {
            case "Enchanted" -> ParticleTypes.ENCHANTED_HIT;
            case "End rod" -> ParticleTypes.END_ROD;
            case "Electric" -> ParticleTypes.ELECTRIC_SPARK;
            default -> ParticleTypes.CRIT;
        };
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            mc.particleManager.addParticle(type,
                    center.x + (rnd.nextDouble() - 0.5) * 0.4, center.y + (rnd.nextDouble() - 0.5) * 0.4, center.z + (rnd.nextDouble() - 0.5) * 0.4,
                    (rnd.nextDouble() - 0.5) * 0.5, rnd.nextDouble() * 0.3, (rnd.nextDouble() - 0.5) * 0.5);
        }
    }

    private int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) phase, (float) alpha); }

    private static int white(int c, double k) { return ColorUtil.lerp(c, ColorUtil.withAlpha(0xFFFFFF, c >>> 24), (float) k); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        debris.render(c);
        glow.render(c, 7, 0.08, (ph, a) -> VisualUtil.color(useTheme.isOn(), color, ph, a));
        if (hits.isEmpty()) return;
        long now = System.currentTimeMillis();
        double bubbleMs = Math.max(100.0, duration.get() * 1000.0);
        hits.removeIf(h -> now - h.start > (kind.is("Laser") && mode.is("Bubbles") ? bubbleMs : 900));
        for (Hit h : hits) {
            double ms = now - h.start, k = size.get() * (h.crit ? 1.4 : 1);
            Random r = new Random(h.seed);
            if (h.crit && !mode.is("Bubbles")) star(c, h.pos, ms / 260, k);
            switch (mode.get()) {
                case "Slash" -> { slash(c, h.pos, ms / 300, k, r.nextDouble() * 360); if (h.crit) slash(c, h.pos, (ms - 70) / 300, k, r.nextDouble() * 360); }
                case "Shards" -> shards(c, h.pos, ms / 650, k, r, h.crit);
                case "Rays" -> rays(c, h.pos, ms / 340, k, r, h.crit);
                case "Arcs" -> arcs(c, h.pos, ms / 360, k, r, h.crit);
                case "Hexagons" -> hexagons(c, h.pos, ms / 520, k, h.crit);
                case "Ring", "Both" -> {
                    ring(c, h.pos, ms / 350, k);
                    if (h.crit) ring(c, h.pos, (ms - 90) / 350, k * 0.7);
                }
                case "Bubbles" -> bubbles(c, h.pos, ms / bubbleMs, k);
                default -> {}
            }
        }
    }

    private void ring(Render3D.Ctx c, Vec3d p, double t, double k) {
        if (t <= 0 || t >= 1) return;
        Render3D.glowRingFacing(c, p.x, p.y, p.z, k * (0.1 + 0.9 * Fx.out(t)), 0.02 * (1 - t), 0.16, col(t * 0.6, (1 - t) * (1 - t)));
    }

    private void bubbles(Render3D.Ctx c, Vec3d p, double t, double k) {
        if (t <= 0 || t >= 1) return;
        double grow = 1 - Math.pow(1 - t, 3), fade = Math.pow(1 - t, 1.5);
        double r = k * (0.18 + 0.82 * grow);
        Render3D.glowDot(c, p.x, p.y, p.z, r * 0.9, col(t * 0.35, fade * 0.16));
        Render3D.glowRingFacing(c, p.x, p.y, p.z, r, 0.025 + 0.02 * grow, 0.16, col(t * 0.35, fade));
        for (int i = 0; i < 2; i++) {
            double u = Fx.part(t, 0.14 + i * 0.07, 0.8 + i * 0.07);
            if (u <= 0 || u >= 1) continue;
            double g = 1 - Math.pow(1 - u, 3), f = Math.pow(1 - u, 1.5);
            Vec3d q = p.add(Fx.camera(c, (i * 2 - 1) * (0.34 + 0.22 * g) * k, (i - 0.5) * 0.3 * k));
            Render3D.glowRingFacing(c, q.x, q.y, q.z, k * (0.12 + 0.3 * g), 0.02 + 0.012 * g, 0.13, col(0.1 + i * 0.08, f * 0.8));
        }
    }

    /** Four thin points of light, only on a critical hit. */
    private void star(Render3D.Ctx c, Vec3d p, double t, double k) {
        if (t >= 1) return;
        double len = k * (0.25 + 0.75 * Fx.out(t)), a = (1 - t) * (1 - t);
        int mid = white(col(0, a), 0.7), tip = col(0.3, 0);
        for (int i = 0; i < 4; i++) {
            double an = i * Math.PI / 2, l = i % 2 == 0 ? len : len * 0.6;
            Lines3D.line(c, p, p.add(Fx.camera(c, Math.cos(an) * l, Math.sin(an) * l)), 0.012, 0.09, mid, tip);
        }
        Render3D.glowDot(c, p.x, p.y, p.z, 0.4 * k * (1 - t), mid);
    }

    /** A crescent that sweeps across the target in the plane of the screen. */
    private void slash(Render3D.Ctx c, Vec3d p, double t, double k, double angle) {
        if (t <= 0 || t >= 1) return;
        int n = 26;
        double head = Fx.out(t * 1.5), tail = Fx.in(Fx.part(t, 0.2, 1)), rot = Math.toRadians(angle), r = 0.95 * k;
        Vec3d[] edge = new Vec3d[n + 1], inner = new Vec3d[n + 1];
        int[] col = new int[n + 1];
        // the centre of the arc lies beside the hit, so the blade passes through it
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, a = rot + (u - 0.5) * 2.1, thick = 0.34 * k * Math.sin(Math.PI * Math.pow(u, 1.3)) * (1 - tail * 0.7);
            double cx = Math.cos(rot) * r * 0.9, cy = Math.sin(rot) * r * 0.9;
            edge[i] = p.add(Fx.camera(c, Math.cos(a) * r - cx, Math.sin(a) * r - cy));
            inner[i] = p.add(Fx.camera(c, Math.cos(a) * (r - thick) - cx, Math.sin(a) * (r - thick) - cy));
            double seen = u > head || u < tail ? 0 : Math.min(1, (u - tail) * 5) * Math.min(1, (head - u) * 14);
            col[i] = col(u * 0.5, seen * (1 - t * 0.4));
        }
        for (int i = 0; i < n; i++) {
            int a = col[i], b = col[i + 1];
            if ((a >>> 24) + (b >>> 24) == 0) continue;
            Render3D.quad(c, Render3D.GLOW, inner[i], inner[i + 1], edge[i + 1], edge[i], a & 0xFFFFFF, b & 0xFFFFFF, b, a);
        }
        Lines3D.path(c, edge, 0.014 * k, 0.07 * k, false, i -> white(col[i], 0.75));
    }

    private void shards(Render3D.Ctx c, Vec3d p, double t, double k, Random r, boolean crit) {
        if (t >= 1) return;
        int n = 3 + amount.getInt() + (crit ? 8 : 0);
        double alpha = 1 - t * t;
        for (int i = 0; i < n; i++) {
            Vec3d d = new Vec3d(r.nextGaussian(), r.nextGaussian() * 0.8 + 0.35, r.nextGaussian()).normalize();
            double far = k * (0.5 + r.nextDouble() * 0.9) * Fx.out(t), s = k * (0.06 + r.nextDouble() * 0.09) * (1 - t * 0.5);
            Vec3d at = p.add(d.multiply(far)).add(0, -0.9 * t * t, 0);
            double a = r.nextDouble() * 6 + t * 7, b = r.nextDouble() * 6 + t * 5;
            Vec3d u = new Vec3d(Math.cos(a), Math.sin(b) * 0.7, Math.sin(a)).normalize().multiply(s);
            Vec3d v = u.crossProduct(new Vec3d(Math.sin(b), Math.cos(b), 0.4)).normalize().multiply(s * 0.75);
            Vec3d x = at.add(u.multiply(1.5)), y = at.subtract(u).add(v), z = at.subtract(u.multiply(0.6)).subtract(v);
            int fill = col(i * 0.05, alpha * 0.35), line = white(col(i * 0.05, alpha), 0.35);
            Render3D.quad(c, Render3D.GLOW, x, y, z, z, line, fill, fill, fill);
            Lines3D.path(c, new Vec3d[]{x, y, z}, 0.004, 0.018, true, q -> line);
        }
    }

    private void rays(Render3D.Ctx c, Vec3d p, double t, double k, Random r, boolean crit) {
        if (t >= 1) return;
        int n = 4 + amount.getInt() + (crit ? 6 : 0);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + r.nextDouble() * 0.7) / n, l = k * (0.6 + r.nextDouble() * 0.7);
            double r0 = l * Fx.out(Fx.part(t, 0.15, 1)), r1 = l * Fx.out(t * 1.6) + 0.05;
            int far = white(col(i * 0.04, 1 - t), 0.4), near = col(i * 0.04, 0);
            Lines3D.line(c, p.add(Fx.camera(c, Math.cos(a) * r0, Math.sin(a) * r0)), p.add(Fx.camera(c, Math.cos(a) * r1, Math.sin(a) * r1)), 0.011 * k, 0.05 * k, near, far);
        }
        Render3D.glowDot(c, p.x, p.y, p.z, 0.45 * k * (1 - t), white(col(0, (1 - t) * 0.9), 0.5));
    }

    private void arcs(Render3D.Ctx c, Vec3d p, double t, double k, Random r, boolean crit) {
        if (t >= 1) return;
        int n = 2 + amount.getInt() / 2 + (crit ? 4 : 0);
        double a = (1 - t) * (System.currentTimeMillis() / 45 % 3 == 0 ? 0.45 : 1);
        for (int i = 0; i < n; i++) {
            Vec3d d = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().multiply(k * (0.6 + r.nextDouble() * 0.6) * Fx.out(t * 2.5));
            long seed = r.nextLong() + System.currentTimeMillis() / 55;
            Fx.bolt(c, p, p.add(d), 7, 0.09 * k, seed, 0.008 * k, 0.06 * k, white(col(i * 0.1, a), 0.45));
        }
        Render3D.glowDot(c, p.x, p.y, p.z, 0.35 * k, col(0, a * 0.7));
    }

    /** A patch of an energy shield lighting up tile by tile from the point of the hit. */
    private void hexagons(Render3D.Ctx c, Vec3d p, double t, double k, boolean crit) {
        if (t >= 1) return;
        double s = 0.17 * k;
        int rings = crit ? 3 : 2;
        for (int q = -rings; q <= rings; q++) for (int w = -rings; w <= rings; w++) {
            int dist = (Math.abs(q) + Math.abs(w) + Math.abs(q + w)) / 2;
            if (dist > rings) continue;
            double u = Fx.part(t, dist * 0.13, 0.62 + dist * 0.13);
            if (u <= 0 || u >= 1) continue;
            double a = Math.sin(Math.PI * Math.pow(u, 0.5)), x = s * 1.5 * q, y = s * Math.sqrt(3) * (w + q / 2.0), r = s * 0.93 * Fx.pop(u * 2.5);
            Vec3d[] six = new Vec3d[6];
            for (int i = 0; i < 6; i++) six[i] = p.add(Fx.camera(c, x + Math.cos(i * Math.PI / 3) * r, y + Math.sin(i * Math.PI / 3) * r));
            int line = white(col(dist * 0.15, a), 0.25), fill = col(dist * 0.15, a * (dist == 0 ? 0.45 : 0.16));
            Render3D.quad(c, Render3D.GLOW, six[0], six[1], six[2], six[3], fill, fill, fill, fill);
            Render3D.quad(c, Render3D.GLOW, six[3], six[4], six[5], six[0], fill, fill, fill, fill);
            Lines3D.path(c, six, 0.007 * k, 0.035 * k, true, i -> line);
        }
    }
}
