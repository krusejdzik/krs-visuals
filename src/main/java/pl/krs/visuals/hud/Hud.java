package pl.krs.visuals.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.gui.Notifications;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.ModuleManager;

/** In-game overlay: effect toggle toasts (hidden while the settings screen is open) and the effects' own HUD drawing. */
public final class Hud {
    private Hud() {}

    public static void render(DrawContext context, float tickDelta) {
        Notifications.init();

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.player == null) return;

        if (!(mc.currentScreen instanceof SettingsScreen)) {
            Notifications.render(context);
        }

        if (mc.currentScreen instanceof HudEditor) return; // the editor draws the elements itself
        ModuleManager.hudRender(context, tickDelta);
    }
}
