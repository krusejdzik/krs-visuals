package pl.krs.visuals.effect;

import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.biome.Biome;
import org.joml.Vector3f;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.GroundMap;
import pl.krs.visuals.render.Puddles;
import pl.krs.visuals.render.RainDrops;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

/**
 * Puddles that grow while it rains and dry out afterwards, with reflections and drop rings.
 * "Always" draws rain without changing the world's weather, so nothing that depends on it behaves differently.
 */
public class Rain extends Module {
    private static final int GREY = 0xFF747E8A;

    private final ModeSetting when = add(new ModeSetting("When", "When it rains", "When it rains", "Always"));
    private final BoolSetting ownDrops = add(new BoolSetting("Realistic drops", true));
    private final NumberSetting amount = add(new NumberSetting("Rain amount", 0.6, 0.1, 1.0, 0.05));
    private final NumberSetting puddles = add(new NumberSetting("Puddles", 0.6, 0.1, 1.0, 0.05));
    private final NumberSetting reflections = add(new NumberSetting("Reflections", 0.9, 0.1, 1.0, 0.05));
    private final BoolSetting ripples = add(new BoolSetting("Ripples", true));
    private final ModeSetting quality = add(new ModeSetting("Quality", "Automatic", "Automatic", "Full", "Light"));
    private final NumberSetting range = add(new NumberSetting("Range", 32, 16, 48, 4));

    /** Showcase only: puddles appear at full size at once. */
    public static boolean demo;

    private final Puddles ground = new Puddles();
    private float wet, fake;
    private long last;
    private double time;
    private boolean surveyNext;
    /** Where and for what the surfaces were laid out last. */
    private Vec3d builtAt = new Vec3d(0, -10000, 0);
    private int builtFor = -1;

    public Rain() {
        super("Rain", "Puddles with reflections, and rain whenever you like.", Category.WORLD);
    }

    @Override
    protected void onDisable() {
        ground.clear();
        wet = fake = 0;
        builtFor = -1;
    }

    private static Rain on() {
        Rain m = ModuleManager.get(Rain.class);
        return m != null && m.isEnabled() ? m : null;
    }

    /** How wet the ground is, or -1 when this effect is off. */
    static float wetness() { Rain m = on(); return m == null ? -1 : m.wet; }

    /** Rain strength for drawing the drops. */
    public static float drops(float real) {
        Rain m = on();
        return m == null ? real : Math.max(real, m.fake);
    }

    /** Our own rain also falls in deserts and, unless it really snows there, in cold biomes; only where there is a sky. */
    public static Biome.Precipitation kind(Biome.Precipitation real) {
        Biome.Precipitation snow = Snow.kind(real);
        if (snow != real) return snow;
        Rain m = on();
        return m != null && m.fake > 0 && mc.world != null && mc.world.getDimension().hasSkyLight() && (real == Biome.Precipitation.NONE || mc.world.getRainGradient(1f) <= 0)
                ? Biome.Precipitation.RAIN : real;
    }

    /** True when our thin drops replace the vanilla blue streaks and splashes. */
    public static boolean replacesVanilla() {
        Rain m = on();
        return m != null && m.ownDrops.isOn();
    }

    /** How grey our own rain makes the sky; an animated sky stays as it is. */
    public static float overcast() { return Math.max(own(), Snow.overcast()); }

    private static float own() {
        Rain m = on();
        if (m == null || m.fake <= 0 || mc.world == null) return 0f;
        return m.fake * (1f - mc.world.getRainGradient(1f)) * (1f - LivingSky.covers());
    }

    public static int cloudy(int color, float amount) {
        float o = overcast() * amount;
        if (o <= 0) return color;
        float light = Math.max(ColorUtil.red(color), Math.max(ColorUtil.green(color), ColorUtil.blue(color))) / 255f;
        // clouds full of snow are paler
        int g = Snow.overcast() > own() ? 0xFFAEB8C6 : GREY;
        int grey = ColorUtil.argb(255, Math.round(ColorUtil.red(g) * light), Math.round(ColorUtil.green(g) * light), Math.round(ColorUtil.blue(g) * light));
        return ColorUtil.withAlpha(ColorUtil.lerp(color, grey, o), color >>> 24);
    }

    /** Frames of the last seconds; a computer that cannot keep up gets the water in half of the size, which only a very close look tells. */
    private double pace = 1 / 120.0;
    private boolean slow;
    private boolean light() { return quality.is("Light") || quality.is("Automatic") && slow; }
    private void pace(double seconds) {
        if (seconds <= 0 || seconds > 0.25) return; // a pause says nothing about the computer
        pace += (seconds - pace) * Math.min(1, seconds / 2.5);
        // the way back asks for much more, so it never swings to and fro
        if (!slow && pace > 1 / 70.0) slow = true;
        else if (slow && pace < 1 / 170.0) slow = false;
    }

    @Override
    public void onTick() {
        fake = Math.max(0f, Math.min(1f, fake + (when.is("Always") ? 0.04f : -0.04f)));
        float rain = drops(mc.world.getRainGradient(1f));
        // about ten seconds to fill, forty to dry
        wet = Math.max(0f, Math.min(1f, wet + (rain > 0.2f ? 0.005f : -0.00125f)));
        if (demo) { wet = 1; fake = when.is("Always") ? 1 : fake; }
        if (wet > 0 || rain > 0) {
            GroundMap.of(mc.world).sweep(mc.world, mc.gameRenderer.getCamera().getCameraPos(), range.getInt());
            GroundMap.of(mc.world).soak(mc.world, rain > 0.2f);
        }
    }

    @Override
    public void onWorldRender(Render3D.Ctx ctx) {
        long now = System.nanoTime();
        time = (time + Math.min(0.1, (now - last) / 1e9)) % 3600;
        pace((now - last) / 1e9);
        last = now;
        float rain = drops(mc.world.getRainGradient(ctx.tickDelta));
        if (wet <= 0.01f && rain <= 0.01f) return;
        // only when something has changed or after a few blocks of the way
        int now1 = java.util.Objects.hash(GroundMap.of(mc.world).changes(), System.identityHashCode(mc.world), range.getInt(), fake > 0, mc.world.getRainGradient(1f) > 0);
        if (now1 != builtFor || ctx.camera.squaredDistanceTo(builtAt) > 9) {
            builtAt = ctx.camera;
            ground.rebuild(mc.world, ctx.camera, range.getInt());
            builtFor = now1;
            surveyNext = true;
        } else if (surveyNext) {
            // one job per frame keeps the frames even
            surveyNext = false;
            if (ownDrops.isOn() && rain > 0) RainDrops.survey(mc.world, ctx.camera);
        }
        var attributes = mc.gameRenderer.getCamera().getEnvironmentAttributeInterpolator();
        Integer sky = attributes == null ? null : attributes.get(EnvironmentAttributes.SKY_COLOR_VISUAL, ctx.tickDelta);
        int color = sky == null ? 0xFF000000 : cloudy(sky | 0xFF000000, 0.8f);
        color = ColorUtil.lerp(color, 0xFF05060C, 0.85f * LivingSky.covers());
        ground.draw(ctx, color, wet, rain, (float) time,
                puddles.getFloat(), reflections.getFloat(), ripples.isOn(), range.getInt(), light());
        if (!ownDrops.isOn()) return;
        // pale water in the light of the day, barely visible at night
        float light = 0.20f + 0.62f * ctx.daylight;
        Vector3f drop = new Vector3f(0.86f, 0.92f, 1f).mul(light);
        RainDrops.draw(ctx, drop, rain, amount.getFloat(), (float) time);
    }
}
