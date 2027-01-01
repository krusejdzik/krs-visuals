package pl.krs.visuals.world;

import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.DaySky;
import pl.krs.visuals.render.SkyDome;
import pl.krs.visuals.render.SkyMirror;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

import java.util.List;

/** Animated sky. Drawn as part of the vanilla sky, so the sun, the moon, clouds and terrain stay in front of it. */
public class LivingSky extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Galaxy", "Galaxy", "Aurora", "Nebula", "Black hole", "Planets", "Constellations", "Storm", "Silk"));
    private final ModeSetting dayMode = add(new ModeSetting("Day sky", "Summer clouds", "Summer clouds", "Feather clouds", "Little lambs", "Rainbow", "Sun halo", "Pearl clouds", "Planets by day", "Silk ribbons", "Ordinary"));
    private final NumberSetting clouds = add(new NumberSetting("Amount of clouds", 1.0, 0.3, 1.8, 0.1).when(() -> !dayMode.is("Ordinary")));
    private final BoolSetting blockClouds = add(new BoolSetting("Block clouds by day", false).when(() -> !dayMode.is("Ordinary")));
    private final ModeSetting when = add(new ModeSetting("When", "Night", "Night", "Always"));
    private final NumberSetting brightness = add(new NumberSetting("Brightness", 1.0, 0.3, 2.0, 0.1));
    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0, 4.0, 0.1));
    private final NumberSetting stars = add(new NumberSetting("Stars", 1.0, 0, 2.0, 0.1));
    private final BoolSetting meteors = add(new BoolSetting("Shooting stars", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private double time = 40;
    private long last;

    public LivingSky() {
        super("LivingSky", "Eight animated skies of the night and eight of the day, passing slowly into each other.", Category.WORLD);
    }

    /** 0 in daylight, 1 once the vanilla stars are fully out. */
    private static float night() {
        Camera cam = mc.gameRenderer.getCamera();
        var attributes = cam == null ? null : cam.getEnvironmentAttributeInterpolator();
        Float s = attributes == null ? null : attributes.get(EnvironmentAttributes.STAR_BRIGHTNESS_VISUAL, 1f);
        return s == null ? 0f : Math.max(0f, Math.min(1f, s * 2f));
    }

    /** Direction of the sun, and in w how far the night has got: 0 while the sun is well above the horizon, 1 when it is well below. Between them lies a minute and a half. */
    static Vector4f sun() { return sun(new Vector4f()); }

    static Vector4f sun(Vector4f out) {
        Camera cam = mc.gameRenderer.getCamera();
        var attributes = cam == null ? null : cam.getEnvironmentAttributeInterpolator();
        Float turned = attributes == null ? null : attributes.get(EnvironmentAttributes.SUN_ANGLE_VISUAL, mc.getRenderTickCounter().getTickProgress(false));
        double a = turned == null ? 0 : Math.toRadians(turned), high = Math.cos(a), x = Math.clamp((0.24 - high) / 0.50, 0, 1);
        return out.set((float) -Math.sin(a), (float) high, 0, (float) (x * x * (3 - 2 * x)));
    }

    /** How much rain or snow falls from the sky, ours included: the shaders draw their clouds over the sky, which still shows through. */
    private static float rain() { return mc.world == null ? 0f : Math.max(mc.world.getRainGradient(1f), 0.85f * Math.max(Rain.falling(), Snow.falling())); }
    private static float storm() { return mc.world == null ? 0f : mc.world.getThunderGradient(1f); }

    /** How much of the sky the night one covers, 0 to 1. It has its own stars, so the vanilla ones give way to them; no weather of ours hides it. */
    public static float covers() {
        LivingSky m = ModuleManager.get(LivingSky.class);
        if (m == null || !m.isEnabled() || mc.world == null) return 0f;
        return m.when.is("Always") ? 1f : sun().w;
    }

    private float dayStrength(float night) {
        return dayMode.is("Ordinary") || when.is("Always") ? 0f : 1f - night;
    }

    /** What is left of the vanilla clouds made of blocks: a sky of the day has its own. */
    public static float blockClouds() {
        LivingSky m = ModuleManager.get(LivingSky.class);
        return m == null || !m.isEnabled() || m.blockClouds.isOn() || mc.world == null || !mc.world.getDimension().hasSkyLight() ? 1f : 1f - m.dayStrength(sun().w);
    }

    /** Called right after the plain sky colour has been drawn. */
    public static void draw() {
        LivingSky m = ModuleManager.get(LivingSky.class);
        SkyMirror.begin();
        if (m == null || !m.isEnabled()) return;
        long now = System.nanoTime();
        m.time += Math.min(0.1, (now - m.last) / 1e9) * (m.speed.get() + Bridges.MUSIC.skySpeed());
        m.last = now;
        m.paint(null);
        if (SkyMirror.due()) m.paint(SkyMirror.picture());
    }

    /** On the screen, or into the small picture that water reflects. */
    private void paint(Framebuffer mirror) {
        boolean always = when.is("Always");
        Vector4f sun = sun();
        int[] c = colours();
        int base = base();
        if (dayStrength(sun.w) > 0.002f)
            DaySky.draw(dayMode.getModes().indexOf(dayMode.get()), c[0], c[1], 1, (float) time, sun, base, clouds(), dayLight(), rain(), storm(), mirror);
        if (!always && sun.w <= 0) return;
        // with "Always" there is no evening: the deep sky covers the blue one by itself
        SkyDome.draw(mode(), c[0], c[1], 1, (float) time, always ? 1f - night() : 0f,
                light(), amount(), falling(), always ? new Vector4f() : sun, base, rain(), storm(), mirror);
    }

    /** What the game itself paints the sky with. */
    public static int base() {
        Camera cam = mc.gameRenderer.getCamera();
        var attributes = cam == null ? null : cam.getEnvironmentAttributeInterpolator();
        Integer sky = attributes == null ? null : attributes.get(EnvironmentAttributes.SKY_COLOR_VISUAL, 1f);
        return Rain.cloudy((sky == null ? 0xFF78A7FF : sky) | 0xFF000000, 0.85f);
    }

    // ------------------------------------------------------------------ the menus show the same sky, see render/MenuScene

    private static LivingSky get() { return ModuleManager.get(LivingSky.class); }
    public static List<String> modes() { return get().mode.getModes(); }
    public static int mode() { return modes().indexOf(get().mode.get()); }
    /** The chosen sky of the day, or -1 when there is none. */
    public static int dayMode() { LivingSky m = get(); return m.dayMode.is("Ordinary") || m.when.is("Always") ? -1 : m.dayMode.getModes().indexOf(m.dayMode.get()); }
    public static float clouds() { return get().clouds.getFloat(); }
    public static float dayLight() { return 0.5f + 0.5f * Math.min(1.4f, get().brightness.getFloat()); }
    public static float light() { return (float) (get().brightness.get() * (1 + Bridges.MUSIC.sky())); }
    public static float amount() { return get().stars.getFloat(); }
    public static boolean falling() { return get().meteors.isOn(); }

    public static int[] colours() {
        LivingSky m = get();
        boolean two = m.color.isGradient();
        if (m.useTheme.isOn()) return new int[]{Bridges.STYLE.primary(), Bridges.STYLE.secondary()};
        return new int[]{two ? m.color.getRaw() : m.color.get(), two ? m.color.getSecond() : ColorUtil.lerp(m.color.get(), 0xFFFFFFFF, 0.35f)};
    }
}
