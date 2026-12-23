package pl.krs.visuals.effect;

import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;

/** The brightness slider of the game, going further than the video settings allow. The player's own option is never changed. */
public class Fullbright extends Module {
    private final NumberSetting gamma = add(new NumberSetting("Gamma", 12, 1, 16, 0.5));

    /** How much of the effect is applied, 0 to 1, so it fades in and out. Keeps moving after switching off. */
    private float shown;
    private long last = System.nanoTime();

    public Fullbright() { super("Fullbright", "Brightens dark places beyond the game's own slider.", Category.WORLD); }

    /** Night vision tints the light and leaves the brightness nothing to do, so it gives way while this effect is on. */
    public static float nightVision(float own) {
        Fullbright m = ModuleManager.get(Fullbright.class);
        return m == null ? own : own * (1 - m.shown);
    }

    /** Called when the light map is updated, with the brightness chosen in the video settings. */
    public static float gamma(float own) {
        Fullbright m = ModuleManager.get(Fullbright.class);
        if (m == null) return own;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - m.last) / 1e9f), goal = m.isEnabled() ? 1 : 0;
        m.last = now;
        m.shown += (goal - m.shown) * (1 - (float) Math.exp(-7 * dt));
        if (Math.abs(goal - m.shown) < 0.004f) m.shown = goal;
        return own + (Math.max(own, m.gamma.getFloat()) - own) * m.shown * m.shown;
    }
}
