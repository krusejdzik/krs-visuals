package pl.krs.visuals.gui;

import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The player's own worlds. Opening, editing, copying and deleting them is done by the entries of the game's own list, with all their warnings. */
public class WorldsMenu extends CardsMenu<LevelSummary> {
    /** What has to be looked up on the disk: size, time played in ticks. */
    private record More(long bytes, long ticks) {}
    private static final class Face { WorldIcon icon; int color; }

    private static final Locale PL = Locale.forLanguageTag("pl");
    private static final Map<String, More> MORE = new HashMap<>();
    private final Map<String, Face> faces = new HashMap<>();
    private final Map<String, CompletableFuture<More>> asked = new HashMap<>();
    private List<LevelSummary> worlds = List.of();
    private CompletableFuture<List<LevelSummary>> loading;
    private float[] picture;
    private String keep;

    public WorldsMenu(Screen parent) { super(parent, "Twoje światy"); }

    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    @Override
    public void onDisplayed() {
        keep = chosen == null ? null : chosen.getName();
        asked.clear();
        try {
            var storage = mc().getLevelStorage();
            loading = storage.loadSummaries(storage.getLevelList());
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS worlds: {}", e.toString());
        }
    }

    @Override
    public void removed() {
        faces.values().forEach(f -> f.icon.close());
        faces.clear();
    }

    private void take() {
        if (loading == null || !loading.isDone()) return;
        try {
            worlds = new ArrayList<>(loading.join());
            worlds.sort(null); // the last one played comes first
        } catch (Exception e) { KrsVisuals.LOGGER.warn("KRS worlds: {}", e.toString()); }
        loading = null;
        chosen = worlds.isEmpty() ? null : worlds.stream().filter(w -> w.getName().equals(keep)).findFirst().orElse(worlds.getFirst());
    }

    // ------------------------------------------------------------------ doing

    /** The entry of the game's list knows how to open, edit and delete a world. */
    private WorldListWidget.WorldEntry entry(LevelSummary w) {
        WorldListWidget list = new WorldListWidget.Builder(mc(), this).width(Math.max(300, width)).height(Math.max(100, height)).toWidget();
        return list.new WorldEntry(list, w);
    }

    @Override
    protected void open(LevelSummary w) {
        if (!w.isSelectable()) return;
        if (picture != null) JoinShow.from(picture[0], picture[1], picture[2], color(w));
        entry(w).play();
    }

    private void fresh() { CreateWorldScreen.show(mc(), () -> mc().setScreen(this)); }

    // ------------------------------------------------------------------ what is known about a world

    private Face face(LevelSummary w) {
        return faces.computeIfAbsent(w.getName(), n -> {
            Face f = new Face();
            f.icon = WorldIcon.forWorld(mc().getTextureManager(), n);
            Path p = w.getIconPath();
            if (p != null && Files.isRegularFile(p)) try { NativeImage m = NativeImage.read(Files.readAllBytes(p)); f.color = main(m); f.icon.load(m); } catch (Throwable e) { f.icon.destroy(); }
            return f;
        });
    }

    @Override
    protected int color(LevelSummary w) {
        int c = face(w).color;
        return c == 0 ? Ui.accent() : c;
    }

    private More more(LevelSummary w) {
        String n = w.getName();
        var f = asked.computeIfAbsent(n, k -> {
            Path dir = mc().getLevelStorage().getSavesDirectory().resolve(k);
            return CompletableFuture.supplyAsync(() -> look(dir), Util.getIoWorkerExecutor());
        });
        if (f.isDone()) MORE.put(n, f.join());
        return MORE.get(n);
    }

    private static More look(Path dir) {
        long bytes = 0, ticks = 0;
        try (var all = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) all::iterator) if (Files.isRegularFile(p)) bytes += Files.size(p);
        } catch (IOException | RuntimeException ignored) {}
        Path stats = dir.resolve("stats");
        if (Files.isDirectory(stats)) try (var all = Files.list(stats)) {
            for (Path p : (Iterable<Path>) all::iterator) {
                var made = JsonParser.parseString(Files.readString(p)).getAsJsonObject().getAsJsonObject("stats").getAsJsonObject("minecraft:custom");
                if (made != null && made.has("minecraft:play_time")) ticks = Math.max(ticks, made.get("minecraft:play_time").getAsLong());
            }
        } catch (IOException | RuntimeException ignored) {}
        return new More(bytes, ticks);
    }

    private static String mode(LevelSummary w) {
        if (w.isHardcore()) return "Hardcore";
        return switch (w.getGameMode()) { case SURVIVAL -> "Przetrwanie"; case CREATIVE -> "Kreatywny"; case ADVENTURE -> "Przygodowy"; case SPECTATOR -> "Widz"; };
    }

    private static String version(LevelSummary w) { String v = w.getVersionInfo().getVersionName(); return v == null || v.isBlank() ? "—" : v; }

    private static String when(long ms, boolean hour) {
        if (ms <= 0) return "jeszcze nie grane";
        LocalDateTime t = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault());
        long days = ChronoUnit.DAYS.between(t.toLocalDate(), LocalDate.now());
        String at = hour ? ", " + t.format(DateTimeFormatter.ofPattern("HH:mm")) : "";
        return days <= 0 ? "dzisiaj" + at : days == 1 ? "wczoraj" + at : days < 7 ? days + " dni temu" : t.format(DateTimeFormatter.ofPattern(t.getYear() == LocalDate.now().getYear() ? "d MMMM" : "d MMM yyyy", PL));
    }

    private static String size(long b) { return b < 1L << 20 ? Math.max(1, b >> 10) + " kB" : b < 1L << 30 ? (b >> 20) + " MB" : String.format(PL, "%.1f GB", b / 1073741824.0); }

    private static String time(long ticks) {
        long min = ticks / 1200;
        return min < 1 ? "chwila" : min < 60 ? min + " min" : min < 600 ? min / 60 + " h " + min % 60 + " min" : min / 60 + " h";
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected List<LevelSummary> shown() {
        take();
        String q = UiText.fold(typed.strip());
        if (q.isEmpty()) return worlds;
        return worlds.stream().filter(w -> UiText.fold(w.getDisplayName() + " " + w.getName()).contains(q)).toList();
    }

    @Override protected String hint() { return "Szukaj świata"; }
    @Override protected String summary(List<LevelSummary> all) { return loading != null ? "Wczytuję…" : all.isEmpty() ? "Czas stworzyć pierwszy świat" : many(all.size(), "świat", "światy", "światów"); }
    @Override protected String[] nothing() { return loading != null ? new String[]{"Wczytuję światy", ""} : worlds.isEmpty() ? new String[]{"Nie masz jeszcze żadnego świata", "Kliknij „Nowy świat” u góry"} : new String[]{"Nic nie pasuje", "Sprawdź nazwę świata"}; }
    @Override protected float buttons(float right) { return button(Icon.PLUS, "Nowy świat", right, y + 7, true, this::fresh) - 6; }

    @Override
    protected void card(LevelSummary w, Life l, float cx, float cy, float cw, float ch, boolean start) {
        float pic = ch - 12, tx = cx + pic + 18, room = cw - pic - 30, right = cx + cw - 12;
        boolean usable = w.isSelectable();
        String day = when(w.getLastPlayed(), false);
        float dw = g.textWidth(day, Weight.MEDIUM, 0.9f);
        g.textMid(g.fit(w.getDisplayName().isBlank() ? w.getName() : w.getDisplayName(), Weight.SEMIBOLD, 1.15f, room - dw - 14), tx, cy + 15, Weight.SEMIBOLD, 1.15f, usable ? Ui.WHITE : Ui.TEXT2);
        g.textRight(day, right, cy + 15, Weight.MEDIUM, 0.9f, SOFT);
        g.textMid(g.fit(usable ? mode(w) + "  ·  " + version(w) : w.isLocked() ? "Świat jest otwarty w innym oknie" : "Nie da się go otworzyć w tej wersji", Weight.MEDIUM, 0.95f, room), tx, cy + 33, Weight.MEDIUM, 0.95f, usable ? 0xFFB6B8C2 : 0xFFD98B80);
        Face f = face(w);
        picture(f.color == 0 ? null : f.icon.getTextureId(), cx + 9, cy + 6, pic, 1, start && usable);
    }

    @Override protected Icon blank() { return Icon.LAYERS; }

    @Override
    protected void details(LevelSummary w, float dx, float dy, float dw, float dh, int hue) {
        float pad = 14, tx = dx + pad, tw = dw - pad * 2, pic = Math.min(58, tw * 0.3f), cy = dy + pad, bottom = dy + dh - pad, part = (tw - 6) / 2;
        picture = new float[]{tx, cy, pic};
        head(face(w).color == 0 ? null : face(w).icon.getTextureId(), w.getDisplayName().isBlank() ? w.getName() : w.getDisplayName(), when(w.getLastPlayed(), true), tx, cy, pic, tw, hue);
        cy += pic + 14;
        More m = more(w);
        tile(1, tx, cy, part, mode(w), "tryb gry", Ui.WHITE);
        tile(2, tx + part + 6, cy, part, version(w), "wersja", w.isVersionAvailable() ? Ui.WHITE : SO_SO);
        cy += 40;
        if (cy + 34 < bottom - 70) {
            tile(3, tx, cy, part, m == null ? "…" : time(m.ticks), "czas gry", Ui.WHITE);
            tile(4, tx + part + 6, cy, part, m == null ? "…" : size(m.bytes), "na dysku", Ui.WHITE);
            cy += 44;
        }
        if (cy + 14 < bottom - 70) {
            float px = tx, was = g.alpha();
            g.setAlpha(was * part(5));
            for (String s : new String[]{w.hasCheats() ? "Komendy włączone" : "", w.isExperimental() ? "Eksperymentalny" : "", w.getName().equals(w.getDisplayName()) ? "" : "Folder: " + w.getName()}) {
                if (s.isEmpty()) continue;
                String t = g.fit(s, Weight.MEDIUM, 0.88f, tx + tw - px - 12);
                float pw = g.textWidth(t, Weight.MEDIUM, 0.88f) + 12;
                if (px + pw > tx + tw + 1) break;
                g.rrect(px, cy, pw, 14, 7, 0xFF24262F);
                g.textMid(t, px + 6, cy + 7, Weight.MEDIUM, 0.88f, 0xFFD0D2DB);
                px += pw + 4;
            }
            g.setAlpha(was);
        }
        main("Graj", tx, bottom - 36, tw, () -> open(w));
        float row = bottom - 64, left = tx + tw;
        if (w.isDeletable()) left = button(Icon.TRASH, "Usuń", left, row, false, () -> entry(w).deleteIfConfirmed()) - 6;
        if (w.isEditable()) left = button(Icon.EDIT, "Edytuj", left, row, false, () -> entry(w).edit()) - 6;
        if (w.isRecreatable() && left - tx > g.textWidth("Odtwórz", Weight.MEDIUM, 1) + 30) button(Icon.REFRESH, "Odtwórz", left, row, false, () -> entry(w).recreate());
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (!typing && in.key() == GLFW.GLFW_KEY_DELETE && chosen != null && chosen.isDeletable()) { entry(chosen).deleteIfConfirmed(); return true; }
        return super.keyPressed(in);
    }
}
