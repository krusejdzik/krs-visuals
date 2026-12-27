package pl.krs.visuals.effect;

import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.PosSetting;
import pl.krs.visuals.util.ColorUtil;

/**
 * Client-wide colours used by the settings screen, HUD and visual effects. Always "on"; toggling does nothing.
 * Query through the static helpers so nothing breaks if the module is missing.
 */
public class Theme extends Module {
    private final ModeSetting style = add(new ModeSetting("Style", "Gradient", "Gradient", "Static", "Rainbow"));
    private final ColorSetting primary = add(new ColorSetting("Primary", 0xFF8B5CF6));
    private final ColorSetting secondary = add(new ColorSetting("Secondary", 0xFF06B6D4));
    private final ModeSetting layout = add(new ModeSetting("Panel layout", "Two panels", "Two panels", "Side", "Columns", "Window"));
    private final ModeSetting side = add(new ModeSetting("Panel side", "Right", "Right", "Left").when(() -> layout.is("Side")));
    private final BoolSetting preview = add(new BoolSetting("Live preview", true));
    private final BoolSetting blur = add(new BoolSetting("GUI blur", true).when(() -> layout.is("Window") || layout.is("Two panels")));
    private final ModeSetting updates = add(new ModeSetting("Updates", "In the background", "In the background", "Only tell me", "Off"));
    /** Where the player dragged the columns, in the order of the categories. */
    private final PosSetting[] columns = {add(new PosSetting("Column 1")), add(new PosSetting("Column 2")), add(new PosSetting("Column 3")), add(new PosSetting("Column 4"))};

    public Theme() {
        super("Theme", "Client colours for GUI, HUD and visuals.", Category.SCREEN);
        setEnabled(true);
        setVisible(false);
    }

    private static Theme t() { return ModuleManager.get(Theme.class); }

    /** Accent colour at a phase offset in [0,1] (use e.g. line index * 0.08 for HUD lists). */
    public static int accent(float offset) {
        Theme t = t();
        if (t == null) return 0xFF8B5CF6;
        if (t.style.is("Rainbow")) return ColorUtil.rainbow(offset, 5f, 0.65f, 1f, 255);
        if (t.style.is("Static")) return t.primary.get();
        return ColorUtil.wave(t.primary.get(), t.secondary.get(), offset, 3f);
    }

    public static int accent() { return accent(0); }
    public static int primary() { Theme t = t(); return t == null ? 0xFF8B5CF6 : t.primary.get(); }
    /** The main colour as it was picked, even when it changes by itself. */
    public static int still() { Theme t = t(); return t == null ? 0xFF8B5CF6 : t.primary.getRaw(); }
    /** The moving colour of the theme written as a setting of one effect, for those who have another theme. */
    static com.google.gson.JsonElement asColour() {
        Theme t = t();
        ColorSetting c = new ColorSetting("Colour", still());
        if (t != null) {
            if (t.style.is("Rainbow") || t.primary.isRainbow()) c.setRainbow(true);
            else if (t.style.is("Gradient")) { c.setSecond(t.secondary.getRaw()); c.setGradient(true); }
            else if (t.primary.isGradient()) { c.setSecond(t.primary.getSecond()); c.setGradient(true); }
        }
        return c.toJson();
    }

    public static int secondary() { Theme t = t(); return t == null ? 0xFF06B6D4 : t.secondary.get(); }
    public static boolean guiBlur() { Theme t = t(); return t == null || t.blur.isOn(); }

    /** How the settings panel is arranged: "Two panels", "Side", "Columns" or "Window". */
    public static String panelLayout() { Theme t = t(); return t == null ? "Window" : t.layout.get(); }
    /** The figure beside the panel that shows the opened effect. */
    public static boolean preview() { Theme t = t(); return t != null && t.preview.isOn(); }
    public static void togglePreview() { Theme t = t(); if (t != null) t.preview.toggle(); }
    public static void nextPanelLayout() { Theme t = t(); if (t != null) t.layout.cycle(true); }
    /** Once for everybody who had the mod before the two panels came. */
    public static void newLayout() { Theme t = t(); if (t != null) t.layout.set("Two panels"); }
    public static boolean panelOnRight() { Theme t = t(); return t == null || t.side.is("Right"); }
    /** Whether the mod looks for its new versions: "In the background", "Only tell me" or "Off". */
    public static String updates() { Theme t = t(); return t == null ? "Off" : t.updates.get(); }
    public static PosSetting column(int i) { return t().columns[i]; }

    @Override
    public void setEnabled(boolean value) { super.setEnabled(true); }
}
