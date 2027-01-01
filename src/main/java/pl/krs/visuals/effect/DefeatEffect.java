package pl.krs.visuals.effect;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import pl.krs.visuals.bridge.Bridges;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** A short client-side effect when something you hit dies. */
public class DefeatEffect extends Module {
    private final ModeSetting kind = add(new ModeSetting("Kind", "Laser", "Model", "Laser"));
    private final ModeSetting mode = add(new ModeSetting("Mode", "Glow burst", "Glow burst", "Light pillar", "Fireworks", "Implosion", "Shockwave", "Lightning", "Particles")
            .when(() -> kind.is("Laser")));
    private final ModeSetting model = add(new ModeSetting("Model defeat", "Pixels", "Pixels", "Soul", "Gravestone", "Coin fountain")
            .when(() -> kind.is("Model")));
    private final NumberSetting size = add(new NumberSetting("Size", 1, 0.5, 2, 0.05));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> !model.is("Coin fountain") || kind.is("Laser")));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true).when(() -> !model.is("Coin fountain") || kind.is("Laser")));

    private final GlowParticles glow = new GlowParticles();
    private final Debris debris = new Debris();
    private final List<Shot> shots = new ArrayList<>();
    private static int nextId = -200_000;

    private static final class Shot {
        Vec3d feet, mid;
        double height;
        float yaw;
        long start = System.currentTimeMillis();
        String what;
        int step;
        long seed = ThreadLocalRandom.current().nextLong();
    }

    public DefeatEffect() {
        super("DefeatEffect", "Client-side effect when your target dies.", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        shots.clear();
        glow.clear();
        debris.clear();
    }

    static void onDefeat(LivingEntity e) {
        DefeatEffect m = ModuleManager.get(DefeatEffect.class);
        if (m != null && m.isEnabled()) m.trigger(e);
    }

    private void trigger(LivingEntity e) {
        Shot s = new Shot();
        s.feet = e.getEntityPos();
        s.mid = e.getBoundingBox().getCenter();
        s.height = e.getHeight();
        s.yaw = e.bodyYaw;
        s.what = kind.is("Model") ? model.get() : mode.get();
        switch (s.what) {
            case "Glow burst" -> glow.burst(s.mid, 70, 5.5, 1.6f, (float) (0.13 * size.get()));
            case "Particles" -> sparks(s.mid);
            case "Lightning" -> lightning(s.feet);
            case "Pixels" -> { pixels(e, s); return; }
            default -> {}
        }
        if (shots.size() >= 8) shots.remove(0);
        if (s.what.equals("Gravestone") || s.what.equals("Coin fountain")) s.feet = Fx.ground(s.feet);
        if (s.what.equals("Gravestone")) {
            Deaths.hide(e);
            s.yaw = (float) Math.toDegrees(Math.atan2(s.feet.x - mc.player.getX(), mc.player.getZ() - s.feet.z)); // the writing faces you
        }
        shots.add(s);
    }

    private void sparks(Vec3d pos) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < 24; i++)
            mc.particleManager.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    pos.x + (rnd.nextDouble() - 0.5) * 0.6, pos.y + (rnd.nextDouble() - 0.3) * 1.2, pos.z + (rnd.nextDouble() - 0.5) * 0.6,
                    (rnd.nextDouble() - 0.5) * 0.8, rnd.nextDouble() * 0.9, (rnd.nextDouble() - 0.5) * 0.8);
    }

    private void lightning(Vec3d pos) {
        LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
        bolt.setCosmetic(true);
        bolt.setPosition(pos.x, pos.y, pos.z);
        bolt.setId(nextId--);
        mc.world.addEntity(bolt);
    }

    /** The body comes apart into cubes of its own colours, from the head down, and the wind takes them. */
    private void pixels(LivingEntity e, Shot s) {
        Deaths.hide(e);
        Random r = new Random();
        Look look = Look.of(e);
        double w = e.getWidth() * 0.8, h = e.getHeight(), k = size.get(), wind = r.nextDouble() * 6.3;
        int n = (int) Math.max(40, Math.min(260, w * w * h * 320));
        for (int i = 0; i < n; i++) {
            double y = r.nextDouble();
            Vec3d at = s.feet.add((r.nextDouble() - 0.5) * w, y * h, (r.nextDouble() - 0.5) * w);
            Vec3d v = new Vec3d(Math.cos(wind) * 1.1 + r.nextGaussian() * 0.35, 0.7 + r.nextDouble() * 1.1, Math.sin(wind) * 1.1 + r.nextGaussian() * 0.35);
            Debris.Piece p = look.dress(debris.add(at, v, (0.07 + r.nextDouble() * 0.09) * k, 0.9 + r.nextDouble() * 0.9), r);
            p.gravity = -0.5f;
            p.drag = 0.7f;
            p.delay = (float) ((1 - y) * 0.75 + r.nextDouble() * 0.12);
            p.spin *= 0.5f;
            p.rot.identity();
        }
        glow.burst(s.mid, 18, 1.6, 1.4f, (float) (0.07 * k));
    }

    private int col(double phase, double alpha) { return VisualUtil.color(useTheme.isOn(), color, (float) phase, (float) alpha); }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        debris.render(c);
        glow.render(c, -0.8, 0.12, (ph, a) -> col(ph, a));
        if (shots.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Shot s : shots) {
            double t = (now - s.start) / 1000.0, k = size.get();
            switch (s.what) {
                case "Light pillar" -> pillar(c, s, t, k);
                case "Fireworks" -> fireworks(s, t, k);
                case "Implosion" -> implosion(c, s, t, k);
                case "Shockwave" -> { for (int i = 0; i < 3; i++) Fx.shockwave(c, s.feet, (3.4 - i * 0.7) * k, (t - i * 0.14) / 0.9, 0.9 * k, q -> col(q / 1000.0, 1)); }
                case "Soul" -> soul(c, s, t, k);
                case "Gravestone" -> grave(c, s, t, k);
                case "Coin fountain" -> coins(s, t, k);
                default -> {}
            }
        }
        shots.removeIf(s -> now - s.start > 6000);
    }

    private void pillar(Render3D.Ctx c, Shot s, double t, double k) {
        if (t > 1.7) return;
        double grow = Fx.out(t / 0.35), end = Fx.in(Fx.part(t, 0.7, 1.7)), h = 14 * k * grow, r = 0.5 * k * (1 - end) * Fx.pop(t / 0.3);
        float a = (float) (1 - end);
        Render3D.glowWall(c, s.feet.x, s.feet.y, s.feet.y + h, s.feet.z, r, 0.75f * a, 0f, 40, i -> col(i / 1000.0, 1));
        Render3D.glowWall(c, s.feet.x, s.feet.y, s.feet.y + h * 0.8, s.feet.z, r * 0.5, 0.9f * a, 0f, 32, i -> col(i / 1000.0 + 0.4, 1));
        Lines3D.line(c, s.feet, s.feet.add(0, h, 0), 0.05 * k * a, 0.5 * k * a, col(0, a), col(0.4, 0));
        for (int i = 0; i < 3; i++) {
            double u = (t * 1.1 + i / 3.0) % 1;
            Render3D.glowRing(c, s.feet.x, s.feet.y + u * 4 * k, s.feet.z, r * (1.3 + u * 0.4), 0.012, 0.09, 40, q -> col(q / 1000.0, a * (1 - u)));
        }
        Fx.shockwave(c, s.feet, 2.6 * k, t / 0.8, 0.5, i -> col(i / 1000.0, 1));
        if (t * 30 > s.step && t < 0.9) { s.step = (int) (t * 30) + 1; glow.burst(s.feet.add(0, 0.2, 0), 2, 1.8, 1.5f, 0.09f); }
    }

    private void fireworks(Shot s, double t, double k) {
        int due = (int) (t / 0.28) + 1;
        if (s.step >= due || s.step >= 4) return;
        Random r = new Random(s.seed + s.step);
        Vec3d at = s.feet.add((r.nextDouble() - 0.5) * 1.8 * k, 1.6 + s.step * 0.75 * k, (r.nextDouble() - 0.5) * 1.8 * k);
        // an even shell, like a real rocket
        int n = 46;
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n, a = i * 2.39996, q = Math.sqrt(1 - y * y);
            glow.spawn(at, new Vec3d(Math.cos(a) * q, y, Math.sin(a) * q).multiply(3.6 * k), 1.2f, (float) (0.085 * k), s.step * 0.25f);
        }
        Fx.sound(at, net.minecraft.sound.SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.35, 0.9 + r.nextDouble() * 0.4);
        s.step++;
    }

    /** Light is sucked in, everything stops for a moment, then it bursts. */
    private void implosion(Render3D.Ctx c, Shot s, double t, double k) {
        Vec3d m = s.mid;
        if (t < 0.5) {
            double u = t / 0.5;
            Render3D.glowRingFacing(c, m.x, m.y, m.z, 1.7 * k * (1 - Fx.in(u)), 0.02, 0.2, col(u * 0.4, Math.min(1, u * 4)));
            Random r = new Random(s.seed);
            for (int i = 0; i < 26; i++) {
                Vec3d d = new Vec3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
                double far = (1.2 + r.nextDouble()) * k * (1 - Fx.in(u)), tail = far + 0.5 * k * u;
                Lines3D.line(c, m.add(d.multiply(far)), m.add(d.multiply(tail)), 0.008, 0.045, col(i * 0.04, u), col(i * 0.04, 0));
            }
            Render3D.glowDot(c, m.x, m.y, m.z, 0.5 * k * u, col(0, u));
            return;
        }
        if (s.step == 0) { s.step = 1; glow.burst(m, 80, 7 * k, 1.2f, (float) (0.12 * k)); }
        double u = (t - 0.5) / 0.6;
        if (u >= 1) return;
        Render3D.glowDot(c, m.x, m.y, m.z, 2.2 * k * (1 - u), col(0, (1 - u) * (1 - u)) | 0x404040);
        Render3D.glowRingFacing(c, m.x, m.y, m.z, 3 * k * Fx.out(u), 0.03 * (1 - u), 0.35, col(0.3, (1 - u) * (1 - u)));
        Fx.shockwave(c, s.feet, 3 * k, u, 0.4, i -> col(i / 1000.0, 1));
    }

    private void soul(Render3D.Ctx c, Shot s, double t, double k) {
        if (t > 2.6) return;
        double up = s.height * 0.3 + 2.6 * Fx.part(t, 0, 2.6) + 0.1 * Math.sin(t * 5), scale = 0.05 * k * Fx.pop(t / 0.4);
        Vec3d at = s.feet.add(0.18 * Math.sin(t * 3.2), up, 0);
        int alpha = (int) (215 * Math.min(1, t * 5) * (1 - Fx.part(t, 1.7, 2.6)));
        Quaternionf q = new Quaternionf().rotationY((float) (Math.atan2(c.camera.x - at.x, c.camera.z - at.z) + Math.PI)).rotateY((float) (Math.sin(t * 2) * 0.5 + Fx.part(t, 1.6, 2.6) * 9)).rotateZ((float) Math.sin(t * 3.2) * 0.12f);
        Fx.model(c, Shapes.GHOST, at, q, scale, Fx.FULL, -1, alpha);
        Render3D.glowDot(c, at.x, at.y + 7 * scale, at.z, 0.85 * k, col(0, 0.3 * alpha / 255.0));
        for (int i = 0; i < 12; i++) {
            double back = i * 0.05, y = up - back * 1.5;
            Render3D.glowDot(c, s.feet.x + 0.18 * Math.sin((t - back) * 3.2), s.feet.y + y, s.feet.z, 0.12 * k * (1 - i / 12.0), col(i * 0.05, 0.35 * alpha / 255.0 * (1 - i / 12.0)));
        }
    }

    private void grave(Render3D.Ctx c, Shot s, double t, double k) {
        if (t > 5.2) return;
        double up = Fx.pop(t / 0.45), down = Fx.in(Fx.part(t, 4.5, 5.2)), scale = 0.0625 * k;
        if (s.step == 0) {
            s.step = 1;
            Random r = new Random();
            for (int i = 0; i < 26; i++) {
                Debris.Piece p = debris.add(s.feet.add((r.nextDouble() - 0.5) * k, 0.1, (r.nextDouble() - 0.5) * k * 0.8), debris.direction(0.9).multiply(1.4 + r.nextDouble() * 2), 0.06 + r.nextDouble() * 0.08, 0.9 + r.nextDouble() * 0.6);
                p.rgb = r.nextBoolean() ? 0xFF6E4E34 : 0xFF50381F;
            }
            Fx.sound(s.feet, net.minecraft.sound.SoundEvents.BLOCK_GRAVEL_BREAK, 0.7, 0.8);
        }
        Vec3d at = s.feet.add(0, -17 * scale * (1 - up + down), 0);
        Quaternionf q = Fx.facing(s.yaw);
        Fx.model(c, Shapes.GRAVE, at, q, scale, Fx.light(s.feet.add(0, 0.5, 0)), useTheme.isOn() ? Bridges.STYLE.accent(0) : color.get(0), 255);
        for (int i = 0; i < 4; i++) {
            double u = (t * 0.4 + i / 4.0) % 1, a = i * 1.7 + t * 0.6;
            Render3D.glowDot(c, s.feet.x + Math.cos(a) * 0.6 * k, s.feet.y + 0.2 + u * 1.4 * k, s.feet.z + Math.sin(a) * 0.6 * k, 0.07 * k, col(i * 0.2, Math.sin(Math.PI * u) * 0.7 * (1 - down)));
        }
    }

    private void coins(Shot s, double t, double k) {
        if (t > 0.9) return;
        while (s.step < t * 45) {
            s.step++;
            ThreadLocalRandom r = ThreadLocalRandom.current();
            double a = r.nextDouble() * Math.PI * 2, out = 0.5 + r.nextDouble() * 1.1;
            Debris.Piece p = debris.add(s.feet.add(0, 0.3, 0), new Vec3d(Math.cos(a) * out, 4.6 + r.nextDouble() * 2, Math.sin(a) * out), 0.026 * k, 1.8 + r.nextDouble());
            p.model = r.nextInt(6) == 0 ? Shapes.GEM : Shapes.COIN;
            p.drag = 0.9f;
            if (s.step % 5 == 0) Fx.sound(s.feet, net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.25, 0.9 + r.nextDouble() * 0.6);
        }
    }
}
