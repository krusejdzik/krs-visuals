package pl.krs.visuals.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

/** Sliding compass strip. Shows only the direction you look in, the same thing F3 shows. */
public class Compass extends HudWidget {
    /** Clockwise from north. */
    private static final String[][] NAMES = {{"Płn", "N"}, {"Wsch", "E"}, {"Płd", "S"}, {"Zach", "W"}};

    private final NumberSetting length = add(new NumberSetting("Length", 180, 100, 300, 10));
    private final BoolSetting degrees = add(new BoolSetting("Degrees", true));

    public Compass() { super("Compass", "Direction strip at the top of the screen."); }

    @Override
    protected int[] measure() { return new int[]{length.getInt(), degrees.isOn() ? 34 : 22}; }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{(sw - w) / 2, MARGIN}; }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        HudDraw.tile(ctx, 0, 0, w, 22, 6, TILE);
        float heading = MathHelper.floorMod(mc.gameRenderer.getCamera().getYaw() + 180f, 360f);
        float perDeg = w / 150f;
        int accent = ColorUtil.withAlpha(Bridges.STYLE.primary(), 255);
        for (int d = 0; d < 360; d += 15) {
            float off = MathHelper.wrapDegrees(d - heading), x = w / 2f + off * perDeg;
            float fade = 1f - Math.abs(x - w / 2f) / (w / 2f - 8f);
            if (fade <= 0.02f) continue;
            float a = Math.min(1f, fade * 2.2f);
            if (d % 90 == 0) {
                var t = Fonts.semibold(Lang.t(NAMES[d / 90][0], NAMES[d / 90][1]));
                int tw = mc.textRenderer.getWidth(t);
                ctx.drawText(mc.textRenderer, t, Math.round(x - tw / 2f), 7, ColorUtil.withAlpha(d == 0 ? accent : VALUE, a), false);
            } else {
                int hh = d % 45 == 0 ? 7 : 4, xx = Math.round(x);
                ctx.fill(xx, 11 - hh / 2, xx + 1, 11 - hh / 2 + hh, ColorUtil.withAlpha(LABEL, a * 0.8f));
            }
        }
        ctx.fill(w / 2, 1, w / 2 + 1, 4, accent);
        ctx.fill(w / 2, 18, w / 2 + 1, 21, accent);
        if (degrees.isOn()) {
            var t = Fonts.medium(Math.round(heading) % 360 + "°");
            ctx.drawText(mc.textRenderer, t, (w - mc.textRenderer.getWidth(t)) / 2, 25, VALUE, true);
        }
    }
}
