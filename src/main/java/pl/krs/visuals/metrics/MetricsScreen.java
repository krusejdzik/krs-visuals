package pl.krs.visuals.metrics;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.util.List;

/** Read the notice, measure locally, review the result, then optionally consent to one submission. */
final class MetricsScreen extends Screen {
    private final Screen parent;
    private final MetricsSession session;
    private final String release;
    private List<OrderedText> lines = List.of();
    private MetricsSession.State shown;
    private Sample preview;
    private String policy;
    private int page, pages, left, top, panel, lineHeight;
    private boolean copied;

    MetricsScreen(Screen parent, MetricsSession session, String release) {
        super(Text.literal(Lang.t("Statystyki FPS", "FPS statistics")));
        this.parent = parent;
        this.session = session;
        this.release = release;
    }

    @Override public void close() {
        if (preview != null || policy != null) {
            policy = null;
            preview = null;
            refresh();
        } else client.setScreen(parent);
    }

    private String heading() {
        String name = policy == null ? title.getString() : Lang.t("Prywatność", "Privacy");
        return name + (pages > 1 ? "  ·  " + (page + 1) + "/" + pages : "");
    }

    /** Narrate just the visible page, including its number when navigating a long notice. */
    @Override public Text getNarratedTitle() {
        var text = new StringBuilder(heading()).append(". ");
        for (var line : lines) {
            line.accept((index, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
            text.append(' ');
        }
        return Text.literal(text.toString());
    }

    @Override public void tick() {
        if (session.state() != shown) refresh();
    }

    private void refresh() {
        page = 0;
        clearAndInit();
    }

    private void button(String label, int x, int y, int w, Runnable click) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> click.run()).dimensions(x, y, w, 20).build());
    }

    @Override protected void init() {
        shown = session.state();
        panel = Math.min(420, width - 18);
        left = (width - panel) / 2;
        lineHeight = textRenderer.fontHeight + 3;
        int available = Math.min(height - 8, 310);
        top = (height - available) / 2;
        int bottom = top + available - 26;
        int rows = Math.max(1, (available - 112) / lineHeight);
        var all = textRenderer.wrapLines(Text.literal(policy == null ? describe() : policy), panel - 20);
        pages = Math.max(1, (all.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        lines = all.subList(page * rows, Math.min(all.size(), (page + 1) * rows));
        int half = (panel - 24) / 2, x = left + 10, right = x + half + 4;
        button(Lang.t("Wróć", "Back"), x, bottom, half, this::close);
        if (shown != MetricsSession.State.OFF) {
            button(Lang.t("Wyłącz i usuń", "Stop and clear"), right, bottom, half, () -> {
                session.disable();
                policy = null;
                preview = null;
                copied = false;
                refresh();
            });
        }
        if (policy == null && preview == null && !session.canShare()) {
            button(Lang.t("Polityka prywatności", "Privacy policy"), right, bottom - 24, half, () -> {
                try {
                    policy = PrivacyText.read(Lang.polish());
                } catch (IOException e) {
                    policy = Lang.t("Nie udało się odczytać polityki prywatności z pliku KRS.",
                            "Could not read the privacy policy from the KRS file.");
                }
                refresh();
            });
        }
        if (page > 0) button(Lang.t("Poprzednia", "Previous"), x, bottom - 48, half, () -> { page--; clearAndInit(); });
        if (page + 1 < pages) {
            button(Lang.t("Dalej", "Next"), right, bottom - 48, half, () -> { page++; clearAndInit(); });
            return;
        }

        if (policy != null) return;
        if (shown == MetricsSession.State.OFF && Sample.validRelease(release)) {
            button(Lang.t("Zmierz lokalnie", "Measure locally"), right, bottom, half, () -> {
                session.startLocal(release);
                refresh();
            });
        } else if (preview != null && session.canShare()) {
            button(Lang.t("Mam 18+, zgadzam się i wysyłam raz", "I am 18+, I consent and send once"), x, bottom - 24, 2 * half + 4, () -> {
                session.confirm(preview, true);
                preview = null;
                refresh();
            });
        } else if (session.result() != null) {
            button(copied ? Lang.t("Skopiowano", "Copied") : Lang.t("Kopiuj próbkę", "Copy sample"), x, bottom - 24, half, () -> {
                client.keyboard.setClipboard(session.result().json());
                copied = true;
                clearAndInit();
            });
            if (session.canShare()) button(Lang.t("Zasady wysyłki", "Sharing notice"), right, bottom - 24, half, () -> {
                preview = session.result();
                refresh();
            });
        }
    }

    private String describe() {
        if (preview != null) return notice(preview);
        if (shown == MetricsSession.State.OFF) return Lang.t(
                "Wyłączone. Dobrowolny pomiar pomaga ocenić płynność gry. Zajmuje 60 s aktywnej gry po rozgrzewce. W pamięci zostaną przedziały FPS i p99 czasu klatki, wersja KRS, stan limitu oraz jedna wylosowana cecha (procesory logiczne, piksele, zasięg lub woda). Bez danych konta, serwera i modelu sprzętu.\n\nNic nie wyślemy automatycznie. Wyłącz i usuń wynik tutaj lub zamknij grę.",
                "Off. An optional check measures game performance during 60 s of play after warm-up. It keeps FPS and p99 frame time ranges, KRS release, limit status and one random group (logical CPUs, pixels, view distance or water) in memory. No account, server or device model.\n\nNothing is sent automatically. Stop and clear here or quit the game.")
                + (Sample.validRelease(release) ? "" : Lang.t("\nNieznane wydanie. Pomiar niedostępny.", "\nUnknown build. Measurement unavailable."));
        if (shown == MetricsSession.State.MEASURING) return Lang.t(
                "Pomiar lokalny. Zamknij ustawienia i graj. Menu i utrata fokusu wstrzymują licznik. Po powrocie pomijamy 5 s. Zmiana świata, przedziału lub statusu limitu zaczyna próbkę od nowa. Wynik zobaczysz tutaj.",
                "Local check. Close settings and play. Menus and lost focus pause the counter. We skip 5 s on return. A world, group range or limit status change restarts the sample. Return here for the result.")
                + "\n\n" + session.window().seconds() + " / 60 s";
        String status = switch (shown) {
            case SENT -> Lang.t("Wysłano raz.", "Sent once.");
            case SENDING -> Lang.t("Wysyłanie. Wyłączenie próbuje przerwać połączenie.", "Sending. Stopping attempts to cancel the connection.");
            case FAILED -> Lang.t("Brak potwierdzenia. Bez ponawiania.", "No confirmation. No retry.");
            default -> session.canShare() ? Lang.t("Wynik tylko u Ciebie.", "Result on this device only.")
                    : Lang.t("Wynik lokalny. Wysyłka wyłączona.", "Local result. Sharing disabled.");
        };
        return status + "\n\n" + summary(session.result()) + "\n\n"
                + Lang.t("99% klatek zmieściło się w czasie p99. Kopiowanie zapisze tę próbkę w schowku systemu. Wyłączenie nie czyści schowka ani odebranych danych.",
                    "P99 is the time within which 99% of frames completed. Copy places this sample on the system clipboard. Stopping does not clear the clipboard or received data.");
    }

    private static String summary(Sample s) {
        String group = switch (s.group()) {
            case THREADS -> Lang.t("Procesory logiczne JVM ", "Logical CPUs for Java ") + List.of("1–4", "5–8", "9+").get(s.tier());
            case PIXELS -> Lang.t("Obraz ", "Resolution ") + List.of("≤1", ">1–2.1", ">2.1").get(s.tier()) + " MP";
            case VIEW -> Lang.t("Zasięg ", "View distance ") + List.of("≤8", "9–16", "17+").get(s.tier()) + Lang.t(" chunków", " chunks");
            case WATER -> Lang.t("Żywa woda ", "Living water ") + (s.tier() == 1 ? Lang.t("wł.", "on") : Lang.t("wył.", "off"));
        };
        return "KRS " + s.release() + " · " + s.fpsRange() + " FPS · p99 " + s.p99Range() + " ms\n"
                + group + "\n" + (s.limited() ? Lang.t("Limit lub VSync włączony", "Limit or VSync enabled")
                                              : Lang.t("Bez limitu i VSync", "No limit or VSync"));
    }

    private static String notice(Sample s) {
        var n = SharingNotice.CURRENT;
        return summary(s) + "\n\n" + Lang.t("Administrator ", "Controller ") + n.controller() + " · " + n.contact() + "\n"
                + Lang.t("Dobrowolna zgoda na jeden raport do api.krusejd.pl w celu poprawy wydajności. Serwer widzi IP. Aplikacja zapisuje tylko zbiorcze liczniki na bieżący i dwa poprzednie miesiące. Gra działa tak samo bez zgody. Możesz ją cofnąć tutaj. Nie zmieni to zgodności wcześniejszego przetwarzania z prawem. W liczniku nie można odszukać ani usunąć Twojego wkładu.\n",
                    "Optional consent for one report to api.krusejd.pl to improve performance. The server sees your IP. The application stores only totals for the current and two preceding months. Declining has no effect on play. Withdraw here at any time without affecting the lawfulness of earlier processing. Individual contributions cannot be found or removed from a counter.\n")
                + Lang.t(n.detailsPl(), n.detailsEn());
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(left, top, left + panel, height - top, 0xF5151621);
        context.drawCenteredTextWithShadow(textRenderer, heading(), width / 2, top + 8, 0xFF92E9DA);
        for (int i = 0; i < lines.size(); i++) {
            context.drawTextWithShadow(textRenderer, lines.get(i), left + 10, top + 24 + i * lineHeight, 0xFFF0F1F8);
        }
        super.render(context, mouseX, mouseY, delta);
    }
}
