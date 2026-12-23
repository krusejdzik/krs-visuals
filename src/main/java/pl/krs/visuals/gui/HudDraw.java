package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Smooth rounded tiles for on-screen widgets outside this package (key display, info panel). */
public final class HudDraw {
    private HudDraw() {}

    public static void tile(DrawContext ctx, float x, float y, float w, float h, float radius, int fill) {
        Gfx g = new Gfx(ctx, MinecraftClient.getInstance().textRenderer);
        g.begin();
        g.rrect(x, y, w, h, radius, fill);
        g.end();
    }

    /** Frame-rate independent easing towards a target. */
    public static float approach(float current, float target, float speed, float dt) {
        float next = current + (target - current) * (1f - (float) Math.exp(-speed * dt));
        return Math.abs(target - next) < 0.002f ? target : next;
    }
}
