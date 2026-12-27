package pl.krs.visuals.gui;

import net.minecraft.client.gui.screen.Screen;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.effect.LiveMode;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.util.Lang;

/** The name that live mode shows in place of the player's own. */
public class LiveNameScreen extends PlainWindow {
    public LiveNameScreen(Screen parent) {
        super(parent, Lang.t("Nick na ekranie", "Nick on the screen"), 300, 118);
        most = LiveMode.LONGEST;
        typed = ModuleManager.get(LiveMode.class).shownName();
        typing = true;
    }

    @Override
    protected void body(float right) {
        g.textMid(Lang.t("Ten tekst zobaczysz zamiast swojego nicku.", "You will see this text in place of your nick."), x + 14, y + 47, Weight.MEDIUM, 0.9f, Ui.TEXT2);
        field(LiveMode.USUAL, x + 14, y + 58, w - 28);
        float left = button(Icon.CHECK, Lang.t("Zapisz", "Save"), x + w - 14, y + h - 32, true, this::enter);
        button(Icon.REFRESH, Lang.t("Przywróć", "Restore"), left - 6, y + h - 32, false, () -> typed = LiveMode.USUAL);
    }

    @Override
    protected void enter() {
        ModuleManager.get(LiveMode.class).showName(typed);
        ConfigManager.save();
        close();
    }
}
