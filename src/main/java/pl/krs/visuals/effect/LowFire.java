package pl.krs.visuals.effect;

import net.minecraft.client.util.math.MatrixStack;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;

/** Squashes the first-person fire overlay towards the bottom of the screen, so whole flames stay visible but lower. It never disappears completely. */
public class LowFire extends Module {
    private final NumberSetting height = add(new NumberSetting("Fire height", 0.4, 0.2, 1.0, 0.05));

    public LowFire() { super("LowFire", "Lower flames when you are on fire.", Category.SCREEN); }

    public static void lower(MatrixStack matrices) {
        LowFire m = ModuleManager.get(LowFire.class);
        if (m == null || !m.isEnabled()) return;
        float h = m.height.getFloat();
        // the overlay sits half a block away, where the bottom edge of the screen is about 0.35 below the centre
        matrices.translate(0f, -0.35f * (1f - h), 0f);
        matrices.scale(1f, h, 1f);
    }
}
