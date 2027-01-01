package pl.krs.visuals.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.CrosshairScreen;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.TextSetting;
import pl.krs.visuals.util.ColorUtil;

/** Custom crosshair drawn over the HUD; the vanilla one is cancelled by a mixin. The looks are in {@link CrosshairStyle}. */
public class Crosshair extends Module {
    private final ActionSetting open = add(new ActionSetting("Ready crosshairs", "Open", () -> mc.setScreen(new CrosshairScreen(new SettingsScreen()))));
    private final ModeSetting shape = add(new ModeSetting("Crosshair shape", "Cross", CrosshairStyle.SHAPES));
    private final NumberSetting size = add(new NumberSetting("Crosshair size", 1, 0.5, 4, 0.1));
    private final NumberSetting gap = add(new NumberSetting("Gap", 2, 0, 12, 0.5).when(this::lines));
    private final NumberSetting length = add(new NumberSetting("Length", 4, 0.5, 15, 0.5).when(this::lines));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", 1, 0.5, 4, 0.5).when(this::lines));
    private final NumberSetting turn = add(new NumberSetting("Crosshair turn", 0, 0, 90, 5));
    private final NumberSetting spin = add(new NumberSetting("Crosshair spin", 0, 0, 2, 0.1));
    private final BoolSetting dot = add(new BoolSetting("Dot", true).when(this::lines));
    private final NumberSetting dotSize = add(new NumberSetting("Dot size", 1, 0.5, 5, 0.5).when(() -> !drawn()));
    private final BoolSetting negative = add(new BoolSetting("Negative colours", false));
    private final BoolSetting outline = add(new BoolSetting("Outline", true).when(() -> !negativeOn()));
    private final BoolSetting dynamic = add(new BoolSetting("Dynamic", true).when(this::lines));
    private final ModeSetting charge = add(new ModeSetting("Weapon charge", "Bar", "Off", "Bar", "Ring"));
    private final BoolSetting hits = add(new BoolSetting("Hit mark", true));
    private final BoolSetting firstOnly = add(new BoolSetting("Only first person", false));
    private final BoolSetting onTarget = add(new BoolSetting("Other colour on target", false));
    private final ColorSetting targetColor = add(new ColorSetting("Target colour", 0xFFFF4B55).when(onTarget::isOn));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFFFFFFF));
    private final TextSetting pixels = add(new TextSetting("Own drawing", "", 64));

    private static long hitAt = System.nanoTime() - 10_000_000_000L;
    private static boolean critical;
    private double wide, aimed, angle;
    private long last = System.nanoTime();

    public Crosshair() {
        super("Crosshair", "Custom crosshair with a dynamic gap.", Category.SCREEN);
    }

    private boolean drawn() { return shape.is("Own drawing"); }
    private boolean lines() { return !drawn() && !shape.is("Only dot"); }
    private boolean negativeOn() { return negative.isOn(); }

    public CrosshairStyle style() {
        return new CrosshairStyle(shape.get(), size.get(), gap.get(), length.get(), thickness.get(), turn.get(), dot.isOn(), dotSize.get(), outline.isOn(), useTheme.isOn(), color.getRaw(), pixels.get());
    }

    public void apply(CrosshairStyle s) {
        shape.set(s.shape()); size.set(s.size()); gap.set(s.gap()); length.set(s.length()); thickness.set(s.thickness()); turn.set(s.turn());
        dot.set(s.dot()); dotSize.set(s.dotSize()); outline.set(s.outline()); useTheme.set(s.theme());
        color.reset();
        color.set(s.color());
        pixels.set(s.pixels());
        negative.set(false);
        setEnabled(true);
    }

    /** The colour a look has right now. */
    public int colorOf(CrosshairStyle s) { return s.theme() ? Bridges.STYLE.accent(0) : s.equals(style()) ? color.get() : s.color(); }

    static void onAttack(boolean crit) { hitAt = System.nanoTime(); critical = crit; }

    @Override
    public void onHudRender(DrawContext c, float tickDelta) {
        if (mc.player == null || firstOnly.isOn() && !mc.options.getPerspective().isFirstPerson()) return;
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        var p = mc.player;
        double to = !dynamic.isOn() ? 0 : !p.isOnGround() ? 4 : p.isSprinting() ? 3.2 : p.getVelocity().horizontalLengthSquared() > 0.003 ? 2 : p.isSneaking() ? -0.8 : 0;
        wide += (Math.max(to, -gap.get()) - wide) * (1 - Math.exp(-dt * 16));
        // only what can be seen: an invisible creature must not give itself away here
        boolean aim = onTarget.isOn() && mc.targetedEntity instanceof LivingEntity e && e.isAlive() && !e.isInvisible();
        aimed += ((aim ? 1 : 0) - aimed) * (1 - Math.exp(-dt * 18));
        angle = spin.get() > 0 ? (angle + dt * spin.get() * 180) % 360 : 0;

        // the middle of the screen in real pixels; an odd thickness sits on the middle of a pixel
        double f = mc.getWindow().getScaleFactor();
        long px = Math.round((shape.is("Only dot") ? dotSize.get() : drawn() ? 1 : thickness.get()) * size.get() * f);
        double half = (px & 1) == 1 ? 0.5 : 0, cx = (mc.getWindow().getFramebufferWidth() / 2 + half) / f, cy = (mc.getWindow().getFramebufferHeight() / 2 + half) / f;
        int col = VisualUtil.color(useTheme.isOn(), color, 0f, 1f);
        if (aimed > 0.01) col = ColorUtil.lerp(col, targetColor.get(), (float) aimed);
        CrosshairStyle s = style();
        s.draw(c, cx, cy, 1, lines() ? wide : 0, angle, col, negative.isOn());

        double reach = Math.max(4, s.reach() + wide), ready = p.getAttackCooldownProgress(tickDelta);
        if (ready < 1 && !charge.is("Off")) {
            if (charge.is("Ring")) {
                CrosshairStyle thin = new CrosshairStyle("Circle", 1, 0, 1, 1, 0, false, 1, false, false, 0, "");
                thin.arc(c, cx, cy, reach + 3, 1, 0x50000000);
                thin.arc(c, cx, cy, reach + 3, ready, col);
            } else {
                int x = (int) Math.round(cx) - 8, y = (int) Math.round(cy + reach) + 4;
                c.fill(x, y, x + 16, y + 2, 0x80000000);
                c.fill(x, y, x + (int) Math.round(16 * ready), y + 2, col);
            }
        }
        double hit = 1 - (now - hitAt) / 0.28e9;
        if (hits.isOn() && hit > 0) {
            CrosshairStyle mark = new CrosshairStyle("X shape", 1, 3 + 2 * (1 - hit), critical ? 5 : 3.5, 1, 0, false, 1, true, false, 0, "");
            mark.draw(c, cx, cy, 1, reach * 0.4, 0, ColorUtil.withAlpha(critical ? 0xFFD84A : 0xFFFFFF, (float) hit), false);
        }
    }

    public static Crosshair get() { return ModuleManager.get(Crosshair.class); }
}
