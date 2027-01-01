package pl.krs.visuals.world;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.GroundMap;
import pl.krs.visuals.render.Meadow;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayList;
import java.util.List;

/**
 * Grass, flowers and crops that move with the wind, and blades growing on blocks of grass; the drawing is in {@link Meadow}.
 * A breeze on a clear day, drops and strong gusts in the rain, a gale in a thunderstorm, grass bent under the snow.
 */
public class LivingGrass extends Module {
    /** The small movements repeat after this phase without a jump. */
    private static final double TURN = Math.PI * 40;

    private final NumberSetting wind = add(new NumberSetting("Wind strength", 1.0, 0.2, 2.0, 0.1));
    private final BoolSetting blades = add(new BoolSetting("Grass blades", true));
    private final NumberSetting height = add(new NumberSetting("Blade height", 1.0, 0.5, 1.8, 0.1).when(blades::isOn));
    private final NumberSetting density = add(new NumberSetting("Blade density", 22, 8, 44, 2).when(blades::isOn));
    private final NumberSetting range = add(new NumberSetting("Range", 48, 24, 64, 4));
    private final BoolSetting underfoot = add(new BoolSetting("Bends underfoot", true));

    private final Meadow.Air air = new Meadow.Air();
    private float rain, storm, snow, wet, lies;
    private double phase, blownX, blownZ, time;
    private long last;

    /** Where somebody has stood; the grass rises there with a little spring. */
    private static final class Step {
        double x, y, z;
        int age;
    }
    private final List<Step> steps = new ArrayList<>();
    private static final TypeFilter<Entity, LivingEntity> LIVING = TypeFilter.instanceOf(LivingEntity.class);
    private final List<LivingEntity> nearby = new ArrayList<>();
    private final List<LivingEntity> walkers = new ArrayList<>(7);
    private final double[] distances = new double[7];

    @Override public void leaveWorld() { super.leaveWorld(); steps.clear(); walkers.clear(); nearby.clear(); }

    public LivingGrass() { super("LivingGrass", "Grass and flowers sway in the wind, each weather in its own way.", Category.WORLD); }

    @Override
    protected void onDisable() {
        Meadow.clear();
        steps.clear();
        walkers.clear();
    }

    private static float towards(float a, float b, float step) { return a < b ? Math.min(b, a + step) : Math.max(b, a - step); }

    @Override
    public void onTick() {
        Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
        Meadow.tick(mc.world, eye, range.getInt(), blades.isOn() ? density.getInt() : 0);

        float falls = Math.max(Rain.drops(mc.world.getRainGradient(1f)), Snow.overcast());
        boolean sky = mc.world.getDimension().hasSkyLight();
        if (falls > 0 && sky) GroundMap.of(mc.world).sweep(mc.world, eye, range.getInt());
        BlockPos at = BlockPos.ofFloored(eye);
        var kind = !sky || falls <= 0 ? Biome.Precipitation.NONE : Rain.kind(GroundMap.of(mc.world).kind(mc.world, at.getX(), at.getZ()));
        boolean white = kind == Biome.Precipitation.SNOW, drops = kind == Biome.Precipitation.RAIN;
        rain = towards(rain, drops ? falls : 0, 0.02f);
        snow = towards(snow, white ? falls : 0, 0.02f);
        storm = towards(storm, sky ? mc.world.getThunderGradient(1f) : 0, 0.02f);
        // with our rain and snow everything gets wet and white together
        wet = Rain.wetness() >= 0 ? Rain.wetness() : towards(wet, drops ? 1 : 0, drops ? 0.005f : 0.00125f);
        lies = Snow.lying() >= 0 ? Snow.lying() : towards(lies, white ? 0.6f : 0, 0.00125f);

        steps.removeIf(s -> ++s.age > 26);
        walkers.clear();
        if (!underfoot.isOn()) return;
        // The shader needs only the nearest seven. Query the world's spatial index and keep a
        // small sorted prefix instead of distance-sorting everything in a crowded area.
        mc.world.collectEntitiesByType(LIVING, Box.of(eye, 48, 48, 48),
                l -> !l.isInvisible() && !l.isSpectator() && !l.hasVehicle(), nearby);
        for (LivingEntity l : nearby) {
            double d = l.squaredDistanceTo(eye);
            if (d > 24 * 24) continue;
            int slot = walkers.size();
            while (slot > 0 && distances[slot - 1] > d) slot--;
            if (slot == distances.length) continue;
            if (walkers.size() == distances.length) walkers.removeLast();
            System.arraycopy(distances, slot, distances, slot + 1, walkers.size() - slot);
            distances[slot] = d;
            walkers.add(slot, l);
        }
        nearby.clear();
        for (LivingEntity l : walkers) {
            double dx = l.getX() - l.lastX, dz = l.getZ() - l.lastZ;
            if (dx * dx + dz * dz < 0.0004) continue;
            boolean near = false;
            for (Step s : steps) near |= s.age < 8 && Math.abs(s.x - l.lastX) + Math.abs(s.z - l.lastZ) < 0.8;
            if (near) continue;
            Step s = new Step();
            s.x = l.lastX;
            s.y = l.lastY;
            s.z = l.lastZ;
            steps.addFirst(s);
        }
        while (steps.size() > 24) steps.removeLast();
    }


    /** Called after the solid blocks; also for a moment after switching off, until the chunks show their plants again. */
    public static void draw(net.minecraft.client.util.math.MatrixStack matrices) {
        LivingGrass m = ModuleManager.get(LivingGrass.class);
        if (m != null && (m.isEnabled() || Meadow.busy()))
            m.paint(new Render3D.Ctx(matrices, Render3D.buffers(), mc.getRenderTickCounter().getTickProgress(true), Render3D.cameraPos()));
    }

    private void paint(Render3D.Ctx ctx) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (mc.isPaused()) dt = 0;
        time = (time + dt) % 3600;
        // the wind turns slowly and takes a breath now and then
        double way = 0.6 + 0.7 * Math.sin(time * 0.041) + 0.25 * Math.sin(time * 0.13), breath = 0.85 + 0.15 * Math.sin(time * 0.33) + 0.10 * Math.sin(time * 0.77 + 1);
        float base = MathHelper.lerp(ctx.daylight, 0.30f, 0.42f);
        base = MathHelper.lerp(rain, base, 0.78f);
        base = MathHelper.lerp(snow, base, 0.36f);
        base = MathHelper.lerp(storm, base, 1.35f);
        float force = (float) (base * breath) * wind.getFloat();
        air.dirX = (float) Math.cos(way);
        air.dirZ = (float) Math.sin(way);
        air.strength = force;
        air.gusts = 1;
        double speed = 0.16 + 0.75 * force;
        blownX = wrap(blownX + air.dirX * speed * dt, 256);
        blownZ = wrap(blownZ + air.dirZ * speed * dt, 256);
        phase = wrap(phase + dt * (0.55 + 0.75 * Math.min(force, 2)), TURN);
        air.blownX = (float) blownX;
        air.blownZ = (float) blownZ;
        air.phase = (float) phase;
        air.rain = rain;
        air.wet = wet;
        air.snow = lies;
        air.droop = 1;
        air.day = ctx.daylight;
        air.height = height.getFloat();
        Vector4f sun = LivingSky.sun();
        air.sun.set(sun.x, sun.y, sun.z);
        air.range = range.getInt();
        air.bladeRange = Math.round(Math.min(40, range.getInt() * 0.75f) * (Bridges.STYLE.light() ? 0.55f : 1));
        air.feet.clear();
        for (LivingEntity l : walkers) if (!l.isRemoved()) {
            Vec3d p = l.getLerpedPos(ctx.tickDelta).subtract(ctx.camera);
            air.feet.add(new Vector4f((float) p.x, (float) p.y, (float) p.z, 1));
        }
        for (Step s : steps) {
            float age = (s.age + ctx.tickDelta) / 20f, spring = (float) (Math.exp(-age * 3.6) * Math.cos(age * 8.5));
            air.feet.add(new Vector4f((float) (s.x - ctx.camera.x), (float) (s.y - ctx.camera.y), (float) (s.z - ctx.camera.z), spring * 0.9f));
        }
        Meadow.draw(ctx, air);
    }

    private static double wrap(double v, double by) { v %= by; return v < 0 ? v + by : v; }

    /** Showcase only: the weather is there at once. */
    public void now(float rain, float storm, float snow) {
        this.rain = this.wet = rain;
        this.storm = storm;
        this.snow = this.lies = snow;
    }
}
