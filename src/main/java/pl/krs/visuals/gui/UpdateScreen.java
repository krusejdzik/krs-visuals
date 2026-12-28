package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.update.Updater;
import pl.krs.visuals.util.Lang;

import java.net.URI;

/** What is new in the version that waits, and the one button that fits its state. */
public class UpdateScreen extends PlainWindow {
    private float scroll, deep;

    public UpdateScreen(Screen parent) { super(parent, Lang.t("Aktualizacja", "Update"), 430, 280); }

    /** One line about the state, also for the card on the start screen. */
    static String says() {
        return switch (Updater.state()) {
            case NEWS -> Lang.t("Zaktualizowano. Zobacz, co nowego", "Updated. See what's new");
            case FOUND -> Lang.t("Gotowa do pobrania", "Ready to download");
            case FETCHING -> Lang.t("Pobieranie", "Downloading") + " " + Math.round(Updater.part() * 100) + "%";
            case READY -> Updater.stuck() ? Lang.t("Nie wgrała się. Ponowię po zamknięciu gry", "Not installed yet. Retrying after you close the game") : Lang.t("Wgra się po zamknięciu gry", "Installs when you close the game");
            case PACK -> Updater.inModrinth() ? Lang.t("Zaimportuj nową paczkę", "Import the new pack") : Lang.t("Uruchom nowy instalator", "Run the new installer");
            case FAILED -> Lang.t("Nie udało się pobrać", "The download failed");
            case NONE -> !Updater.asked() ? Lang.t("Nie sprawdzono nowej wersji", "New version not checked") : Lang.t("Masz najnowszą wersję", "You have the newest version");
        };
    }

    static String title() {
        if (Updater.state() == Updater.State.NONE) return "KRS Visuals " + KrsVisuals.VERSION;
        return (Updater.state() == Updater.State.NEWS ? "KRS Visuals " : Lang.t("Nowa wersja ", "New version ")) + Updater.version();
    }

    /** With the game's own start screen there is no card, so the message comes the game's own way. */
    public static void tell(MinecraftClient mc) {
        if (!(mc.currentScreen instanceof TitleScreen) || mc.currentScreen instanceof TitleMenu || !Updater.tell()) return;
        SystemToast.show(mc.getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal("KRS Visuals"), Text.literal(title() + ". " + says()));
    }

    private static void page() { Util.getOperatingSystem().open(URI.create(Updater.pack())); }

    @Override
    protected void body(float right) {
        float in = x + 14, wide = w - 28, foot = y + h - 36;
        g.textMid(title(), in, y + 48, Weight.SEMIBOLD, 1.1f, Ui.TEXT);
        g.textRight(says(), x + w - 14, y + 48, Weight.MEDIUM, 0.95f, Ui.TEXT2);
        if (Updater.state() == Updater.State.FETCHING) {
            g.rrect(in, y + 58, wide, 3, 1.5f, Ui.FIELD);
            g.rrect(in, y + 58, Math.max(3, wide * Updater.part()), 3, 1.5f, Ui.accent());
        } else g.hline(in, y + 59, wide, Ui.BORDER);

        float top = y + 68, tall = foot - 10 - top, at = top - scroll;
        g.pushClip(in, top, wide, tall);
        String notes = Updater.notes().isBlank() ? Lang.t("Listę zmian znajdziesz na stronie wydania.", "The list of changes is on the release page.") : Updater.notes();
        for (String row : notes.split("\n")) {
            String s = row.strip();
            if (s.isEmpty()) { at += 5; continue; }
            boolean head = s.startsWith("#"), point = s.startsWith("- ") || s.startsWith("* ");
            s = s.replaceFirst("^(#+|[-*]) +", "").replaceAll("\\[([^]]+)]\\([^)]*\\)", "$1").replaceAll("\\*\\*|`|\\\\", "");
            if (head) at += 3;
            if (point) g.disc(in + 3, at + 5.5f, 1.4f, Ui.accent());
            for (String line : g.wrap(s, head ? Weight.SEMIBOLD : Weight.MEDIUM, 1, wide - (point ? 18 : 8), 40)) {
                if (at > top - 14 && at < top + tall) g.text(line, in + (point ? 10 : 0), at, head ? Weight.SEMIBOLD : Weight.MEDIUM, 1, head ? Ui.TEXT : Ui.TEXT2);
                at += 12.5f;
            }
            at += 2;
        }
        g.popClip();
        deep = Math.max(0, at + scroll - top - tall);
        scroll = Math.min(scroll, deep);
        if (deep > 1) {
            float bar = Math.max(16, tall * tall / (tall + deep));
            g.rrect(x + w - 9, top + (tall - bar) * scroll / deep, 2.5f, bar, 1.25f, Ui.BORDER_STRONG);
        }

        float to = x + w - 14;
        switch (Updater.state()) {
            case READY -> {
                to = button(Icon.POWER, Lang.t("Zamknij grę i zaktualizuj", "Close the game and update"), to, foot, true, () -> MinecraftClient.getInstance().scheduleStop()) - 6;
                button(null, Lang.t("Później", "Later"), to, foot, false, this::close);
            }
            case FOUND -> to = button(Icon.REFRESH, Lang.t("Zaktualizuj", "Update"), to, foot, true, Updater::fetch);
            case FAILED -> to = button(Icon.REFRESH, Lang.t("Spróbuj ponownie", "Try again"), to, foot, true, Updater::fetch);
            case PACK -> to = button(Icon.GLOBE, Lang.t("Pobierz", "Download"), to, foot, true, UpdateScreen::page);
            default -> to = button(null, Lang.t("Zamknij", "Close"), to, foot, false, this::close);
        }
        g.textMid(Lang.t("Masz ", "You have ") + KrsVisuals.VERSION, in, foot + 11, Weight.MEDIUM, 0.9f, Ui.TEXT3);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double across, double down) {
        scroll = Math.clamp(scroll - (float) down * 22, 0, deep);
        return true;
    }
}
