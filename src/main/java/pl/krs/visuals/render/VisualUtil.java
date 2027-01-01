package pl.krs.visuals.render;

import net.minecraft.client.MinecraftClient;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.util.ColorUtil;

/** Shared helpers for the visuals pack. */
public final class VisualUtil {
    private VisualUtil() {}

    /** Theme colour or the module's own ColorSetting, with the alpha multiplied by alphaMul. */
    public static int color(boolean useTheme, ColorSetting setting, float offset, float alphaMul) {
        int base = useTheme ? Bridges.STYLE.accent(offset) : setting.get(offset);
        float mul = Math.max(0f, Math.min(1f, alphaMul));
        return ColorUtil.withAlpha(base, Math.round(ColorUtil.alpha(base) * mul));
    }

    public static boolean firstPerson() {
        return MinecraftClient.getInstance().options.getPerspective().isFirstPerson();
    }

    /** Seconds since the epoch, for sin/cos animation phases. */
    public static double now() {
        return System.currentTimeMillis() / 1000.0;
    }
}
