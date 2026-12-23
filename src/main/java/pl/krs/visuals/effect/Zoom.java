package pl.krs.visuals.effect;

import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Fonts;

/**
 * Smooth zoom while the key is held; the wheel changes the magnification. The view turns slower the closer you look,
 * the way the vanilla spyglass does it. Nothing else about the input is touched.
 */
public class Zoom extends Module {
    private static final double MAX = 50, NOTCH = 1.25;

    private final NumberSetting strength = add(new NumberSetting("Magnification", 3.0, 1.5, 10.0, 0.5));
    private final NumberSetting smooth = add(new NumberSetting("Smoothness", 0.5, 0, 1.0, 0.05));
    private final BoolSetting wheel = add(new BoolSetting("Zoom with the wheel", true));
    private final BoolSetting calm = add(new BoolSetting("Slower mouse", true));
    private final BoolSetting label = add(new BoolSetting("Show magnification", true));

    /** Natural logarithm of the magnification on screen, so every step feels equally big. */
    private double shown, wanted;
    private boolean was;
    private float labelAlpha;
    private long last = System.nanoTime(), changed;
    /** Pretends the key is held, for the showcase. */
    public static boolean demo;

    public Zoom() { super("Zoom", "Hold the key to zoom in, turn the wheel to go further.", Category.SCREEN, GLFW.GLFW_KEY_C); }

    @Override
    public boolean isHoldKey() { return true; }

    @Override
    protected void onDisable() { shown = 0; was = false; labelAlpha = 0; }

    private boolean on() { return isEnabled() && (isHeld() || demo) && inGame(); }

    /** Multiplier for the world field of view, called once per frame by the renderer. */
    public static float factor() {
        Zoom z = ModuleManager.get(Zoom.class);
        return z == null || !z.isEnabled() ? 1f : z.step();
    }

    private float step() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        boolean on = on();
        if (on && !was) { wanted = Math.log(strength.get()); changed = now; }
        was = on;
        double target = on ? wanted : 0, speed = 30 - 24 * smooth.get();
        shown = smooth.get() <= 0 ? target : shown + (target - shown) * (1 - Math.exp(-speed * dt));
        if (Math.abs(target - shown) < 0.0005) shown = target;
        boolean visible = on && label.isOn() && now - changed < 1_300_000_000L;
        labelAlpha = HudDraw.approach(labelAlpha, visible ? 1 : 0, 12, (float) dt);
        return (float) Math.exp(-shown);
    }

    /** True when the wheel was used for the zoom and must not change the hotbar slot. */
    public static boolean scroll(double amount) {
        Zoom z = ModuleManager.get(Zoom.class);
        if (z == null || !z.wheel.isOn() || !z.on()) return false;
        if (amount != 0) {
            z.wanted = Math.max(0, Math.min(Math.log(MAX), z.wanted + Math.signum(amount) * Math.log(NOTCH)));
            z.changed = System.nanoTime();
        }
        return true;
    }

    /** Turning speed multiplier, so the picture moves under the crosshair as fast as without the zoom. */
    public static double turn() {
        Zoom z = ModuleManager.get(Zoom.class);
        return z == null || !z.isEnabled() || !z.calm.isOn() ? 1 : Math.exp(-z.shown);
    }

    @Override
    public void onHudRender(DrawContext ctx, float tickDelta) {
        if (labelAlpha < 0.05f) return;
        double k = Math.exp(shown);
        var text = Fonts.medium((k < 10 ? String.format(java.util.Locale.ROOT, "%.1f", k).replace('.', ',') : String.valueOf(Math.round(k))) + "×");
        int w = mc.textRenderer.getWidth(text) + 14, x = (ctx.getScaledWindowWidth() - w) / 2, y = ctx.getScaledWindowHeight() / 2 + 22;
        HudDraw.tile(ctx, x, y, w, 16, 8, ColorUtil.withAlpha(0xFF181A1F, 0.80f * labelAlpha));
        ctx.drawText(mc.textRenderer, text, x + 7, y + 4, ColorUtil.withAlpha(0xFFF1F5F9, labelAlpha), false);
    }
}
