package pl.krs.visuals.effect;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.util.Fonts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Your own active potion effects with the time left. */
public class PotionTimers extends HudWidget {
    private static final int ROW = 22;

    private final BoolSetting hideVanilla = add(new BoolSetting("Hide game icons", true));

    public PotionTimers() { super("PotionTimers", "Your potion effects and the time left."); }

    /** Read by the HUD mixin: the game's own icons would show the same thing twice. */
    public static boolean replacesVanilla() {
        PotionTimers m = ModuleManager.get(PotionTimers.class);
        return m != null && m.isEnabled() && m.hideVanilla.isOn();
    }

    private record Line(StatusEffectInstance effect, String name, String time, boolean ending) {}

    private List<Line> lines() {
        List<StatusEffectInstance> src = new ArrayList<>();
        if (mc.player != null) for (StatusEffectInstance e : mc.player.getStatusEffects()) if (e.shouldShowIcon()) src.add(e);
        if (src.isEmpty() && editing) {
            src.add(new StatusEffectInstance(StatusEffects.SPEED, 1800, 1));
            src.add(new StatusEffectInstance(StatusEffects.STRENGTH, 900));
        }
        src.sort(Comparator.comparingInt(e -> e.isInfinite() ? Integer.MAX_VALUE : e.getDuration()));
        List<Line> out = new ArrayList<>();
        for (StatusEffectInstance e : src) {
            String name = e.getEffectType().value().getName().getString() + (e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "");
            int s = e.getDuration() / 20;
            out.add(new Line(e, name, e.isInfinite() ? "∞" : String.format("%d:%02d", s / 60, s % 60), !e.isInfinite() && s < 10));
        }
        return out;
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n < r.length ? r[n] : String.valueOf(n);
    }

    @Override
    protected int[] measure() {
        List<Line> l = lines();
        if (l.isEmpty()) return null;
        int w = 0;
        for (Line x : l) w = Math.max(w, Math.max(mc.textRenderer.getWidth(Fonts.medium(x.name)), mc.textRenderer.getWidth(Fonts.semibold(x.time))));
        return new int[]{w + 38, l.size() * ROW + 8};
    }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{sw - w - MARGIN, MARGIN}; }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        HudDraw.tile(ctx, 0, 0, w, h, 6, TILE);
        int y = 5;
        for (Line l : lines()) {
            ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(l.effect.getEffectType()), 6, y + 1, 18, 18);
            ctx.drawText(mc.textRenderer, Fonts.medium(l.name), 29, y + 1, VALUE, false);
            ctx.drawText(mc.textRenderer, Fonts.semibold(l.time), 29, y + 11, l.ending ? 0xFFF87171 : LABEL, false);
            y += ROW;
        }
    }
}
