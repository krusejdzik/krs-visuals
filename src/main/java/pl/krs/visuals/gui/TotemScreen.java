package pl.krs.visuals.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import pl.krs.visuals.effect.Totems;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.util.Lang;

/** Whose skin is on the totem: one of the folder, or fetched by a nick. */
public class TotemScreen extends SkinScreen {
    private static final ItemStack TOTEM = new ItemStack(Items.TOTEM_OF_UNDYING);

    public TotemScreen(Screen parent) { super(parent, Lang.t("Skórka na totemie", "Skin on the totem")); }

    @Override protected String chosen() { return Totems.get().chosen(); }
    @Override protected void choose(String name) { Totems.get().choose(name); }
    @Override protected String plain() { return Lang.t("Moja", "Mine"); }

    @Override
    protected void side(float px, float top, float side, float ph, float fy) {
        g.rrect(px, top, side, ph, 10, Ui.FIELD_DEEP);
        later.add(c -> {
            float k = Math.min(side * 0.86f, ph * 0.7f) / 16;
            var m = c.getMatrices();
            m.pushMatrix();
            m.translate(px + side / 2 - 8 * k, top + ph / 2 - 8 * k);
            m.scale(k, k);
            c.drawItem(TOTEM, 0, 0);
            m.popMatrix();
        });
        g.textMid(g.fit(Lang.t("Wpisz nick gracza,", "Type a player's name"), Weight.MEDIUM, 0.8f, side + 8), px, fy + 14, Weight.MEDIUM, 0.8f, Ui.TEXT2);
        g.textMid(g.fit(Lang.t("a totem dostanie jego skórkę.", "and the totem gets their skin."), Weight.MEDIUM, 0.8f, side + 8), px, fy + 27, Weight.MEDIUM, 0.8f, Ui.TEXT2);
        g.textMid(g.fit(Lang.t("Widzisz go tylko Ty.", "Only you can see it."), Weight.MEDIUM, 0.8f, side + 8), px, fy + 40, Weight.MEDIUM, 0.8f, Ui.TEXT2);
    }
}
