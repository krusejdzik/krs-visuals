package pl.krs.visuals.world;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.GroundMap;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.SnowCover;
import pl.krs.visuals.render.SnowFlakes;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/**
 * Single flakes carried by gusts of wind, and a thin layer that grows on the ground. Only a picture, like {@link Rain}:
 * "Always" turns every weather into snow on this screen, the world and its biomes stay what they are.
 */
public class Snow extends Module {
    private final ModeSetting when = add(new ModeSetting("When", "When it snows", "When it snows", "Always"));
    private final NumberSetting amount = add(new NumberSetting("Amount of snow", 0.6, 0.1, 1.0, 0.05));
    private final NumberSetting size = add(new NumberSetting("Flake size", 1.0, 0.5, 2.0, 0.1));
    private final NumberSetting wind = add(new NumberSetting("Wind", 0.4, 0, 1.0, 0.05));
    private final NumberSetting haze = add(new NumberSetting("Haze in the distance", 0.5, 0, 1.0, 0.05));
    private final BoolSetting cover = add(new BoolSetting("Snow on the ground", true));
    private final BoolSetting sparkles = add(new BoolSetting("Glitter in the sun", true).when(cover::isOn));
    private final NumberSetting range = add(new NumberSetting("Range", 40, 16, 60, 4).when(cover::isOn));

    /** Showcase and preview only: it snows in any biome and the ground is white at once. */
    public static boolean demo;

    private final SnowCover ground = new SnowCover();
    private float lies, fake;
    private long last;
    private double time, blownX, blownZ;
    private boolean surveyNext;
    private Vec3d builtAt = new Vec3d(0, -10000, 0);
    private int builtFor = -1, age;

    @Override public void leaveWorld() { super.leaveWorld(); onDisable(); }

    public Snow() { super("Snow", "Real flakes in the wind and a white layer that grows on the ground.", Category.WORLD); }

    @Override
    protected void onDisable() {
        ground.clear();
        lies = fake = 0;
        builtFor = -1;
    }

    private static Snow on() {
        Snow m = ModuleManager.get(Snow.class);
        return m != null && m.isEnabled() ? m : null;
    }

    private static boolean sky() { return mc.world != null && mc.world.getDimension().hasSkyLight(); }

    /** How much snow lies on the ground, or -1 when this effect is off. */
    static float lying() { Snow m = on(); return m == null ? -1 : m.cover.isOn() ? m.lies : m.lies * 0.6f; }

    /** Our own snow falls in every biome that has a sky, in place of rain too. */
    public static Biome.Precipitation kind(Biome.Precipitation real) {
        Snow m = on();
        return m != null && m.fake > 0 && sky() ? Biome.Precipitation.SNOW : real;
    }

    public static boolean replacesVanilla() { return on() != null; }

    /** How much of our own snow falls while the world's weather is dry. */
    static float falling() { Snow m = on(); return m == null || !sky() ? 0f : m.fake; }

    /** How grey our own snow makes the sky. */
    public static float overcast() {
        Snow m = on();
        return m == null || m.fake <= 0 || !sky() ? 0f : m.fake * (1f - mc.world.getRainGradient(1f)) * (1f - LivingSky.covers());
    }

    /** How much the falling snow hides the distance, 0 to 1; never while the eyes are under water and the like. */
    static float haze(net.minecraft.client.render.Camera camera) {
        Snow m = on();
        if (m == null || !sky() || camera.getSubmersionType() != net.minecraft.block.enums.CameraSubmersionType.NONE) return 0f;
        BlockPos at = camera.getBlockPos();
        if (Rain.kind(GroundMap.of(mc.world).kind(mc.world, at.getX(), at.getZ())) != Biome.Precipitation.SNOW) return 0f;
        return m.falls(1f) * m.haze.getFloat() * (0.4f + 0.6f * m.amount.getFloat());
    }

    private float falls(float delta) { return Math.max(mc.world.getRainGradient(delta), fake); }

    @Override
    public void onTick() {
        age++;
        fake = Math.max(0f, Math.min(1f, fake + (when.is("Always") ? 0.04f : -0.04f)));
        float snow = falls(1f);
        // about forty seconds to whiten the ground, a minute and a half to melt
        lies = Math.max(0f, Math.min(1f, lies + (snow > 0.2f ? 0.00125f * (0.5f + amount.getFloat()) : -0.00055f)));
        if (demo) lies = fake = 1;
        if (lies > 0 || snow > 0) {
            GroundMap.of(mc.world).sweep(mc.world, mc.gameRenderer.getCamera().getCameraPos(), range.getInt());
            GroundMap.of(mc.world).soak(mc.world, snow > 0.2f);
        }
    }

    @Override
    public void onWorldRender(Render3D.Ctx ctx) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        time = (time + dt) % 3600;
        // gusts come and go, the wind turns slowly
        double gust = 0.55 + 0.28 * Math.sin(time * 0.37) + 0.17 * Math.sin(time * 0.91 + 1.3) + 0.10 * Math.sin(time * 2.1), way = 0.6 + 0.5 * Math.sin(time * 0.043);
        double force = wind.get() * gust, wx = Math.cos(way), wz = Math.sin(way);
        blownX = (blownX + wx * dt * (0.25 + 4.2 * force)) % 3200;
        blownZ = (blownZ + wz * dt * (0.25 + 4.2 * force)) % 3200;

        float snow = falls(ctx.tickDelta);
        if (!sky() || lies <= 0.01f && snow <= 0.01f) return;
        // light changes without any sign of it, so it is looked at again every few seconds
        int what = java.util.Objects.hash(GroundMap.of(mc.world).changes(), System.identityHashCode(mc.world), range.getInt(), fake > 0, cover.isOn(), age / 100);
        if (what != builtFor || ctx.camera.squaredDistanceTo(builtAt) > 9) {
            builtAt = ctx.camera;
            builtFor = what;
            if (cover.isOn()) ground.rebuild(mc.world, ctx.camera, range.getInt());
            surveyNext = true;
        } else if (surveyNext) {
            // one job per frame keeps the frames even
            surveyNext = false;
            if (snow > 0) SnowFlakes.survey(mc.world, ctx.camera);
        }
        Vector4f sun = LivingSky.sun();
        if (cover.isOn()) ground.draw(ctx, lies, sparkles.isOn() ? 1f - 0.8f * snow : 0f, range.getInt(), new Vector3f(sun.x, sun.y, sun.z));
        SnowFlakes.draw(ctx, new Vector3f(0.95f, 0.975f, 1f), snow, amount.getFloat(), size.getFloat(), (float) Math.min(1, force * 1.4),
                new Vector4f((float) blownX, (float) blownZ, (float) wx, (float) wz), (float) time);
    }
}
