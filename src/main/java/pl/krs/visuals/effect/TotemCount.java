package pl.krs.visuals.effect;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

/** How many totems you carry, and a warning when the last one has been used. Only your own inventory is read. */
public class TotemCount extends HudWidget {
    private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);
    private static final double SHOWN = 3.2;

    private final BoolSetting always = add(new BoolSetting("Also with none left", true));
    private final BoolSetting warn = add(new BoolSetting("Warn after the last one", true));
    private final BoolSetting edges = add(new BoolSetting("Red edges", true).when(() -> warn.isOn()));
    private final NumberSetting volume = add(new NumberSetting("Volume", 0.7, 0, 1, 0.05).when(() -> warn.isOn()));
    private final ActionSetting show = add(new ActionSetting("See the warning", "Show", () -> began = System.nanoTime()).when(() -> warn.isOn()));

    private static int wait = -1, had;
    private static long began = System.nanoTime() - 60_000_000_000L, changed = began;
    private boolean carried;

    public TotemCount() { super("TotemCount", "Your totems and a warning when none are left."); }

    /** Your totem has just worked; the inventory comes from the server a moment later. */
    static void used() {
        TotemCount t = ModuleManager.get(TotemCount.class);
        if (t != null && t.isEnabled()) wait = 5;
    }

    private static int count() {
        if (mc.player == null) return 0;
        var inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) n += inv.getStack(i).getCount();
        // one just being moved with the mouse
        ItemStack held = mc.player.currentScreenHandler.getCursorStack();
        return held.isOf(Items.TOTEM_OF_UNDYING) ? n + held.getCount() : n;
    }

    @Override protected void onDisable() { wait = -1; carried = false; }

    @Override
    public void onTick() {
        if (mc.player == null) { wait = -1; had = 0; carried = false; return; }
        int n = count();
        if (n != had) { had = n; changed = System.nanoTime(); }
        if (n > 0) carried = true;
        if (wait < 0 || --wait >= 0) return;
        if (n == 0 && warn.isOn()) {
            began = System.nanoTime();
            if (volume.get() > 0) {
                Fx.sound(mc.player.getEyePos(), SoundEvents.ITEM_SHIELD_BREAK.value(), volume.get(), 0.7);
                Fx.sound(mc.player.getEyePos(), SoundEvents.BLOCK_BELL_USE, volume.get() * 0.8, 0.6);
            }
        }
    }

    // ------------------------------------------------------------------ the counter

    @Override
    protected int[] measure() {
        int n = editing ? 3 : had;
        // somebody who does not use totems is not bothered with a zero
        if (n == 0 && !(always.isOn() && carried)) return null;
        return new int[]{30 + mc.textRenderer.getWidth(Fonts.semibold(String.valueOf(n))), 22};
    }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{sw / 2 + 98, sh - h - 2}; }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        int n = editing ? 3 : had;
        double since = (System.nanoTime() - changed) / 1e9, beat = n == 0 ? 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 5) : 0;
        int back = n == 0 ? HatModel.mix(0x181A1F, 0x7F1D1D, 0.35 + 0.4 * beat) & 0xFFFFFF | 0xD8000000 : TILE;
        HudDraw.tile(ctx, 0, 0, w, h, 6, back);
        var m = ctx.getMatrices();
        m.pushMatrix();
        float k = since < 0.3 && !editing ? (float) (1 + 0.35 * Math.sin(since / 0.3 * Math.PI)) : 1;
        m.translate(12, 11);
        m.scale(k, k);
        ctx.drawItem(TOTEM, -8, -8);
        m.popMatrix();
        ctx.drawText(mc.textRenderer, Fonts.semibold(String.valueOf(n)), 23, 7, n == 0 ? 0xFFFCA5A5 : n == 1 ? 0xFFFBBF24 : VALUE, false);
    }

    // ------------------------------------------------------------------ the warning

    @Override
    protected void around(DrawContext ctx) {
        double t = (System.nanoTime() - began) / 1e9;
        if (t >= SHOWN) return;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        if (edges.isOn()) {
            // two slow beats like a heart, never a flash
            double beat = Math.exp(-Math.pow((t - 0.25) * 3.2, 2)) + 0.8 * Math.exp(-Math.pow((t - 1.15) * 3.2, 2)), calm = 0.22 * Fx.clamp(t * 3) * Fx.clamp((SHOWN - t) * 1.2);
            int a = (int) (125 * Math.min(1, beat * 0.8 + calm)), full = a << 24 | 0xC81E2C, none = 0xC81E2C, d = Math.round(Math.min(sw, sh) * 0.16f);
            if (a > 1) {
                ctx.fillGradient(0, 0, sw, d, full, none);
                ctx.fillGradient(0, sh - d, sw, sh, none, full);
                var m = ctx.getMatrices();
                for (int side = 0; side < 2; side++) {
                    m.pushMatrix();
                    m.translate(side == 0 ? 0 : sw, side == 0 ? sh : 0);
                    m.rotate((float) (side == 0 ? -Math.PI / 2 : Math.PI / 2));
                    ctx.fillGradient(0, 0, sh, d, full, none);
                    m.popMatrix();
                }
            }
        }
        String head = Lang.t("To był ostatni totem", "That was your last totem"), low = Lang.t("Nie masz już żadnego w ekwipunku", "You have none left in your inventory");
        int w = Math.max(mc.textRenderer.getWidth(Fonts.semibold(head)), mc.textRenderer.getWidth(Fonts.medium(low))) + 56, h = 40;
        double in = Fx.pop(t / 0.35), out = Fx.in(Fx.part(t, SHOWN - 0.35, SHOWN));
        float y = (float) (sh * 0.17 - (1 - in) * 26 - out * 20), k = (float) (0.92 + 0.08 * in);
        int alpha = (int) (255 * Fx.clamp(t / 0.15) * (1 - out));
        if (alpha < 8) return;
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(sw / 2f, y);
        m.scale(k, k);
        m.translate(-w / 2f, 0);
        HudDraw.tile(ctx, 0, 0, w, h, 9, 0xB02A2E | alpha * 7 / 10 << 24);
        HudDraw.tile(ctx, 1, 1, w - 2, h - 2, 8, 0x17181D | alpha * 235 / 255 << 24);
        // the totem splits in two and its halves drift apart
        double gap = Fx.out(Fx.part(t, 0.35, 0.9)), shake = t < 0.35 ? Math.sin(t * 70) * 1.2 * t / 0.35 : 0;
        for (int side = -1; side <= 1; side += 2) {
            m.pushMatrix();
            m.translate((float) (24 + shake + side * gap * 4.5), (float) (20 + gap * side * 2.5));
            m.scale(1.6f, 1.6f);
            ctx.enableScissor(side < 0 ? -12 : 0, -14, side < 0 ? 0 : 12, 14);
            ctx.drawItem(TOTEM, -8, -8);
            ctx.disableScissor();
            m.popMatrix();
        }
        ctx.drawText(mc.textRenderer, Fonts.semibold(head), 46, 10, 0xFECACA | alpha << 24, false);
        ctx.drawText(mc.textRenderer, Fonts.medium(low), 46, 22, 0x94A3B8 | alpha << 24, false);
        m.popMatrix();
    }
}
