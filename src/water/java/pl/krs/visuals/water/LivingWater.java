package pl.krs.visuals.water;

import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.Pace;

/**
 * Seas, lakes and rivers that look like water: waves, the sky and the trees mirrored in it, the ground seen through it, light under the surface.
 * The drawing is in {@link Water}, drops, bubbles and rings are moved by {@link WaterLife}. Only the picture changes: the water itself, swimming
 * and everything sent to the server stay as they are.
 */
public class LivingWater extends Module {
    private final NumberSetting waves = add(new NumberSetting("Wave size", 1.0, 0, 2.0, 0.1));
    private final NumberSetting clear = add(new NumberSetting("Water clarity", 0.7, 0, 1.0, 0.05));
    private final NumberSetting reflections = add(new NumberSetting("Reflections", 0.9, 0, 1.0, 0.05));
    private final NumberSetting bend = add(new NumberSetting("Bending of light", 0.7, 0, 1.0, 0.05));
    private final BoolSetting biomes = add(new BoolSetting("Water of the biome", true));
    private final BoolSetting caustics = add(new BoolSetting("Light on the bottom", true));
    private final BoolSetting rays = add(new BoolSetting("Light rays under water", true));
    private final BoolSetting bubbles = add(new BoolSetting("Bubbles", true));
    private final BoolSetting splashes = add(new BoolSetting("Splashes", true));
    private final NumberSetting amount = add(new NumberSetting("Amount of drops", 1.0, 0.2, 1.0, 0.1).when(splashes::isOn));
    private final BoolSetting rings = add(new BoolSetting("Rings in the rain", true));
    private final ModeSetting quality = add(new ModeSetting("Quality", "Automatic", "Automatic", "Full", "Light"));

    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private final Vector4f daylight = new Vector4f();
    private final Water.Look look = new Water.Look();
    private final WaterLife life = new WaterLife();
    private double time;
    private Vec3d before;
    private float rain, storm, ground = 1;
    private long last;

    public LivingWater() { super("LivingWater", "Water with waves, reflections and light under the surface.", Category.WORLD); }

    private static LivingWater on() {
        LivingWater m = ModuleManager.get(LivingWater.class);
        return m != null && m.isEnabled() ? m : null;
    }

    @Override
    protected void onEnable() { Water.on(); }

    @Override
    protected void onDisable() {
        Water.off();
        life.clear();
        look.count = 0;
    }

    @Override public void leaveWorld() {
        super.leaveWorld();
        life.clear();
        look.count = 0;
        look.level = Double.NaN;
        look.hurry = rain = storm = 0;
        ground = 1;
        before = null;
        time = last = 0;
        pace.select(false);
    }

    private static boolean submerged() { return mc.gameRenderer.getCamera().getSubmersionType() == CameraSubmersionType.WATER; }

    /** Our drops and bubbles come in place of those of the game, except while fishing, when they show where the fish is. */
    public static boolean replaces(ParticleType<?> type) {
        LivingWater m = on();
        if (m == null || mc.player == null || mc.player.fishHook != null) return false;
        return Water.active() && (m.splashes.isOn() && type == ParticleTypes.SPLASH
                || m.bubbles.isOn() && (type == ParticleTypes.BUBBLE || type == ParticleTypes.UNDERWATER));
    }

    @Override
    public void onTick() {
        Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
        boolean spray = splashes.isOn();
        Water.tick(mc.world, eye, spray);
        if (!Water.active()) return;
        boolean below = submerged();
        life.tick(mc.world, eye, below, spray, bubbles.isOn(), amount.getFloat());
        if (spray) life.falls(Water.impacts());
        if (mc.player.age % 5 == 0 || below) level(eye, below);
        Shades.tick(mc.world, eye);
        ground += ((biomes.isOn() ? Shades.waves() : 1) - ground) * 0.04f;
        boolean sky = mc.world.getDimension().hasSkyLight();
        float falls = sky ? Bridges.WORLD.rain(mc.world.getRainGradient(1f)) : 0;
        rain += (falls - rain) * 0.06f;
        storm += ((sky ? mc.world.getThunderGradient(1f) : 0) - storm) * 0.04f;
    }

    /** The surface nearest to the eye: shadows in the water are counted from there. */
    private void level(Vec3d eye, boolean below) {
        double best = Double.MAX_VALUE, found = below ? WaterLife.surface(mc.world, eye.x, eye.y, eye.z, probe) : Double.NaN;
        if (Double.isNaN(found)) for (int i = 0; i < 49; i++) {
            double x = eye.x + (i % 7 - 3) * 5, z = eye.z + (i / 7 - 3) * 5, away = (x - eye.x) * (x - eye.x) + (z - eye.z) * (z - eye.z);
            if (away >= best) continue;
            for (int down = 0; down < 34; down++) {
                double top = WaterLife.surface(mc.world, x, eye.y - down, z, probe);
                if (Double.isNaN(top)) continue;
                // the same water as before, when there is some of it: over steps and falls the height must not jump to and fro
                if (Math.abs(top - look.level) < 0.02) { look.level = top; return; }
                best = away;
                found = top;
                break;
            }
        }
        look.level = found;
    }

    private final Pace pace = new Pace();
    private float light(double dt) {
        return quality.is("Automatic") ? pace.update(dt, Bridges.STYLE.light()) : pace.select(quality.is("Light"));
    }

    /** Called after the creatures; also for a moment after switching off, until the chunks show their water again. */
    public static void draw(Render3D.Ctx ctx) {
        LivingWater m = ModuleManager.get(LivingWater.class);
        if (m != null && (m.isEnabled() || Water.busy())) m.paint(ctx);
    }

    private void paint(Render3D.Ctx ctx) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (mc.isPaused()) dt = 0;
        time = (time + dt) % 3600;
        life.step(mc.world, dt);

        look.time = (float) time;
        look.waves = waves.getFloat() * ground * (1 + 0.35f * rain + 0.75f * storm);
        look.clear = MathHelper.lerp(clear.getFloat(), 0.30f, 2.6f);
        look.reflections = reflections.getFloat();
        look.bend = bend.getFloat();
        look.biomes = biomes.isOn();
        look.seconds = dt;
        Vec3d here = ctx.camera;
        double speed = before == null || dt <= 0 ? 0 : here.distanceTo(before) / dt;
        before = here;
        // a jump to another place is not a flight
        if (speed < 200) look.hurry += (float) ((MathHelper.clamp((speed - 6) / 18, 0, 1) - look.hurry) * Math.min(1, dt * 4));
        look.caustics = caustics.isOn();
        look.rings = rings.isOn();
        look.rain = rain;
        look.storm = storm;
        look.submerged = submerged();
        look.light = light(dt);
        Vector4f sun = Bridges.WORLD.sun(daylight);
        // after sunset the moon stands on the other side
        boolean moon = sun.y < -0.05;
        float high = Math.abs(sun.y), shine = MathHelper.clamp((high - 0.03f) * 5, 0, 1) * (moon ? 0.16f : 1) * (1 - 0.85f * rain) * (mc.world.getDimension().hasSkyLight() ? 1 : 0);
        look.sun.set(moon ? -sun.x : sun.x, high, 0.22f, 0);
        float length = (float) Math.sqrt(look.sun.x * look.sun.x + look.sun.y * look.sun.y + look.sun.z * look.sun.z);
        look.sun.div(length);
        look.sun.w = shine;
        for (int i = 0; i < life.touches && look.count < look.x.length; i++) {
            int n = look.count++;
            look.x[n] = life.touchX[i];
            look.y[n] = life.touchY[i];
            look.z[n] = life.touchZ[i];
            look.wide[n] = life.touchWide[i];
            look.push[n] = life.touchPush[i];
            look.foamWide[n] = life.foamWide[i];
            look.foam[n] = life.foam[i];
        }
        life.touches = 0;
        // from above the bubbles are seen through the surface, from below they float in front of it
        if (!look.submerged) spray(ctx, true);
        Water.draw(ctx, look);
        if (look.submerged) spray(ctx, true);
        spray(ctx, false);
    }

    private void spray(Render3D.Ctx ctx, boolean below) {
        if (life.count == 0) return;
        Spray.begin(ctx);
        for (int i = 0; i < life.count; i++) {
            boolean bubble = life.kind[i] == WaterLife.BUBBLE;
            if (bubble != below) continue;
            float t = life.age[i] / life.life[i], alpha = Math.min(1, life.age[i] * 14) * Math.min(1, (1 - t) * (bubble ? 8 : 3));
            Spray.put(life.kind[i], life.x[i], life.y[i], life.z[i], life.vx[i], life.vy[i], life.vz[i], life.size[i], alpha, life.seed[i]);
        }
        Spray.end(ctx, look.sun);
    }

    /** The view from under the water, over the finished picture. */
    public static void under(ScreenPass.View view) {
        LivingWater m = on();
        if (m == null || mc.world == null || !submerged()) return;
        double top = WaterLife.surface(mc.world, view.camera().x, view.camera().y, view.camera().z, m.probe);
        if (Double.isNaN(top)) return;
        Depths.draw(view, m.look, (float) (top - view.camera().y), m.rays.isOn(), m.caustics.isOn());
    }

    /** Showcase only. */
    public void now(float rain, float storm) { this.rain = rain; this.storm = storm; }
}
