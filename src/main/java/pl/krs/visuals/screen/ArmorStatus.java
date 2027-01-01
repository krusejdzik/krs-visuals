package pl.krs.visuals.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Enchants;
import pl.krs.visuals.util.Fonts;

import java.util.ArrayList;
import java.util.List;

/** Your own armour and held item: remaining durability and the enchantments in short. */
public class ArmorStatus extends HudWidget {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Height of the text at full size, and of the percentage above the enchantments. */
    private static final float TEXT = 10, PERCENT = 0.8f;
    /** More than this many do not fit in one line. */
    private static final int PER_LINE = 4, GAP = 3;

    private final ModeSetting layout = add(new ModeSetting("Layout", "Vertical", "Vertical", "Horizontal"));
    private final BoolSetting hand = add(new BoolSetting("Held item", true));
    private final BoolSetting enchants = add(new BoolSetting("Enchantments", true));
    private final NumberSetting small = add(new NumberSetting("Enchantment size", 0.6, 0.5, 1.0, 0.05));

    private record Row(ItemStack stack, List<Enchants.Short> marks) {}

    public ArmorStatus() { super("ArmorStatus", "Your armour, its durability and enchantments."); }

    private List<Row> rows = List.of();

    private List<Row> rows() {
        List<Row> out = new ArrayList<>();
        // the layout can be edited from the main menu, where there is nobody yet
        if (mc.player != null) for (EquipmentSlot s : SLOTS) {
            ItemStack i = mc.player.getEquippedStack(s);
            if (!i.isEmpty()) out.add(row(i));
        }
        ItemStack held = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandStack();
        if (hand.isOn() && held.isDamageable()) out.add(row(held));
        if (out.isEmpty() && editing) {
            List<Enchants.Short> sample = enchants.isOn() ? List.of(new Enchants.Short("P4", true, false, 0), new Enchants.Short("U2", false, false, 1), new Enchants.Short("M", true, false, 2)) : List.of();
            for (Item i : new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}) out.add(new Row(new ItemStack(i), sample));
        }
        return out;
    }

    private Row row(ItemStack s) { return new Row(s, enchants.isOn() ? Enchants.of(s) : List.of()); }

    private static int percent(ItemStack s) {
        return s.isDamageable() ? Math.round(100f * (s.getMaxDamage() - s.getDamage()) / s.getMaxDamage()) : -1;
    }

    private static int tone(int percent) {
        return percent < 50 ? ColorUtil.lerp(0xFFF87171, 0xFFFACC15, percent / 50f) : ColorUtil.lerp(0xFFFACC15, 0xFF4ADE80, (percent - 50) / 50f);
    }

    /** The highest level shines in the theme colour, curses are red. */
    private static int tone(Enchants.Short e) {
        if (e.curse()) return 0xFFF87171;
        return e.max() ? ColorUtil.lerp(ColorUtil.withAlpha(Bridges.STYLE.primary(), 255), 0xFFFFFFFF, 0.45f) : 0xFFB6BDC9;
    }

    private float width(Enchants.Short e) { return mc.textRenderer.getWidth(Fonts.medium(e.text())) * small.getFloat(); }

    private float lineHeight() { return TEXT * small.getFloat(); }

    private static int lines(Row r) { return (r.marks.size() + PER_LINE - 1) / PER_LINE; }

    /** Two lines are filled evenly, so no single word is left alone. */
    private static int perLine(Row r) { return (r.marks.size() + lines(r) - 1) / Math.max(1, lines(r)); }

    /** At the default size two lines of enchantments still fit next to the icon. */
    private int height(Row r) { return Math.max(19, (int) Math.ceil(TEXT * PERCENT - 1 + lines(r) * lineHeight()) + 1); }

    private float lineWidth(Row r, int from, int count) {
        float w = -GAP;
        for (int i = from; i < Math.min(r.marks.size(), from + count); i++) w += width(r.marks.get(i)) + GAP;
        return w;
    }

    /** Width of one item in the horizontal layout, where the enchantments stand in pairs. */
    private int column(Row r) {
        float w = 22;
        for (int i = 0; i < r.marks.size(); i += 2) w = Math.max(w, lineWidth(r, i, 2));
        return (int) Math.ceil(w) + 6;
    }

    @Override
    protected int[] measure() {
        rows = rows();
        if (rows.isEmpty()) return null;
        int w = 8, h = 7, tall = 0;
        boolean across = layout.is("Horizontal");
        for (Row r : rows) {
            if (across) {
                w += column(r);
                tall = Math.max(tall, (r.marks.size() + 1) / 2);
            } else {
                h += height(r);
                for (int l = 0; l < lines(r); l++) w = Math.max(w, (int) Math.ceil(25 + lineWidth(r, l * perLine(r), perLine(r)) + 6));
            }
        }
        return across ? new int[]{w, 36 + (int) Math.ceil(tall * lineHeight())} : new int[]{Math.max(56, w), h};
    }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{sw - w - MARGIN, sh - h - MARGIN}; }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        HudDraw.tile(ctx, 0, 0, w, h, 6, TILE);
        boolean across = layout.is("Horizontal");
        int at = across ? 4 : 5;
        for (Row r : rows) {
            int p = percent(r.stack);
            Text t = p < 0 ? null : Fonts.medium(p + "%");
            int tw = t == null ? 0 : mc.textRenderer.getWidth(t);
            if (across) {
                int cw = column(r), mid = at + cw / 2;
                ctx.drawItem(r.stack, mid - 8, 5);
                if (t != null) ctx.drawText(mc.textRenderer, t, mid - tw / 2, 23, tone(p), false);
                for (int i = 0; i < r.marks.size(); i += 2) line(ctx, r, i, 2, mid - lineWidth(r, i, 2) / 2, 33 + i / 2 * lineHeight());
                at += cw;
            } else {
                int rh = height(r);
                ctx.drawItem(r.stack, 5, at + (rh - 19) / 2);
                if (r.marks.isEmpty()) {
                    if (t != null) ctx.drawText(mc.textRenderer, t, 25, at + 4, tone(p), false);
                } else {
                    // percentage and enchantments together are centred next to the icon
                    float top = at + (rh - 2 - TEXT * PERCENT - lines(r) * lineHeight()) / 2;
                    if (t != null) text(ctx, t, 25, top, PERCENT, tone(p));
                    for (int l = 0; l < lines(r); l++) line(ctx, r, l * perLine(r), perLine(r), 25, top + TEXT * PERCENT + l * lineHeight());
                }
                at += rh;
            }
        }
    }

    private void line(DrawContext ctx, Row r, int from, int count, float x, float y) {
        for (int i = from; i < Math.min(r.marks.size(), from + count); i++) {
            Enchants.Short e = r.marks.get(i);
            text(ctx, Fonts.medium(e.text()), x, y, small.getFloat(), tone(e));
            x += width(e) + GAP;
        }
    }

    private static void text(DrawContext ctx, Text t, float x, float y, float size, int color) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size, size);
        ctx.drawText(mc.textRenderer, t, 0, 0, color, false);
        ctx.getMatrices().popMatrix();
    }
}
