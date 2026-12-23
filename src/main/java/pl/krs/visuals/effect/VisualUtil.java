package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.util.ColorUtil;

/** Shared helpers for the visuals pack. */
final class VisualUtil {
    private VisualUtil() {}

    /** Theme colour or the module's own ColorSetting, with the alpha multiplied by alphaMul. */
    static int color(boolean useTheme, ColorSetting setting, float offset, float alphaMul) {
        int base = useTheme ? Theme.accent(offset) : setting.get(offset);
        float mul = Math.max(0f, Math.min(1f, alphaMul));
        return ColorUtil.withAlpha(base, Math.round(ColorUtil.alpha(base) * mul));
    }

    static boolean firstPerson() {
        return MinecraftClient.getInstance().options.getPerspective().isFirstPerson();
    }

    /** Seconds since the epoch, for sin/cos animation phases. */
    static double now() {
        return System.currentTimeMillis() / 1000.0;
    }
}
