package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.music.NowPlaying;
import pl.krs.visuals.music.Player;
import pl.krs.visuals.util.Lang;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The music player: the player's own files, with the song that is playing at the bottom. Files can be dropped on the window. */
public class PlayerScreen extends Screen {
    private record Hit(float x, float y, float w, float h, Runnable press) {}
    private enum Drag { NONE, TIME, VOLUME, SCROLL }

    private static final List<String> BROWSERS = List.of("opera", "chrome", "msedge", "firefox", "brave", "vivaldi", "308046b0af4a39cb");

    private static String query = "";
    private static float scroll;
    private static boolean choosing;

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private Gfx g;
    private Drag drag = Drag.NONE;
    private boolean typing;
    private double mx, my, seekTo = -1;
    private float target = scroll, barX, barW, volX, volW, listY, listH, most;
    private int ticks;
    private long last = System.nanoTime();

    public PlayerScreen(Screen parent) {
        super(Text.literal(Lang.t("Odtwarzacz", "Music player")));
        this.parent = parent;
    }

    @Override
    protected void init() { Player.refresh(); }

    @Override
    public void tick() {
        if (++ticks % 40 == 0) Player.refresh();
        if (Player.source() != Player.Source.FILES) NowPlaying.want();
    }

    private static boolean files() { return Player.source() == Player.Source.FILES; }

    /** A song of the chosen source. A browser does not tell which page plays, so it counts for both. */
    private static NowPlaying.Song heard() {
        String from = NowPlaying.program().toLowerCase(Locale.ROOT);
        NowPlaying.Song s = NowPlaying.song();
        if (s == null || from.isEmpty()) return null;
        boolean app = from.contains("spotify");
        return Player.source() == Player.Source.SPOTIFY ? app || BROWSERS.stream().anyMatch(from::contains) ? s : null : app ? null : s;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() { MinecraftClient.getInstance().setScreen(parent); }

    @Override
    public void onFilesDropped(List<Path> files) { Player.add(files); }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) { ctx.fill(0, 0, width, height, MinecraftClient.getInstance().world == null ? 0x30000000 : 0x78000000); }

    private List<Player.Track> shown() {
        String q = UiText.fold(query.strip());
        return q.isEmpty() ? Player.tracks() : Player.tracks().stream().filter(t -> UiText.fold(t.artist() + " " + t.title()).contains(q)).toList();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mx = mc.mouse.getScaledX(mc.getWindow());
        my = mc.mouse.getScaledY(mc.getWindow());
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        hits.clear();
        g = new Gfx(ctx, textRenderer);
        float w = (float) Math.floor(Math.min(width - 16, 460)), h = (float) Math.floor(Math.min(height - 16, 340)), x = Math.round((width - w) / 2), y = Math.round((height - h) / 2);
        float foot = 78;
        g.begin();
        float hair = g.hair();
        g.rrect(x, y, w, h, 12, Ui.BORDER);
        g.rrect(x + hair, y + hair, w - 2 * hair, h - 2 * hair, 12 - hair, Ui.WIN);
        g.rrectC(x + hair, y + h - foot, w - 2 * hair, foot - hair, 12 - hair, Gfx.BL | Gfx.BR, Ui.SIDE);
        g.hline(x + hair, y + h - foot, w - 2 * hair, Ui.BORDER);
        head(x + 14, y + 12, w - 28);
        sources(x + 14, y + 44, w - 28);
        listY = y + 74;
        listH = h - foot - 74;
        List<Player.Track> all = shown();
        most = Math.max(0, all.size() * 26 + 8 - listH);
        target = Math.max(0, Math.min(most, target));
        scroll = Ui.approach(Math.min(scroll, most), target, 22, dt);
        Identifier big = null;
        if (!files()) big = other(x, w); else if (all.isEmpty()) empty(x, w); else list(all, x + 8, w - 16);
        Identifier cover = playing(x + 14, y + h - foot, w - 28, foot);
        g.end();
        if (big != null) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, big, Math.round(x + w / 2 - 36), Math.round(listY + listH / 2 - 62), 0, 0, 72, 72, 96, 96, 96, 96);
        if (cover != null) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, cover, (int) (x + 14), (int) (y + h - foot + 13), 0, 0, 52, 52, 96, 96, 96, 96);
    }

    private boolean over(float x, float y, float w, float h) { return drag == Drag.NONE && mx >= x && mx < x + w && my >= y && my < y + h; }

    private void head(float x, float y, float w) {
        g.textMid(Lang.t("Odtwarzacz", "Music player"), x, y + 11, Weight.SEMIBOLD, 1.25f, Ui.TEXT);
        float right = x + w;
        button(Icon.CLOSE, right - 22, y, 22, false, this::close);
        right -= 28;
        if (!files()) {
            String go = Player.source() == Player.Source.SPOTIFY ? Lang.t("Otwórz Spotify", "Open Spotify") : Lang.t("Otwórz YouTube Music", "Open YouTube Music");
            float gw = g.textWidth(go, Weight.MEDIUM, 1) + 30;
            wide(Icon.GLOBE, go, right - gw, y, gw, false, PlayerScreen::open);
            return;
        }
        float fw = g.textWidth(Lang.t("Folder", "Folder"), Weight.MEDIUM, 1) + 30;
        wide(Icon.FOLDER, Lang.t("Folder", "Folder"), right - fw, y, fw, false, PlayerScreen::folder);
        right -= fw + 6;
        float aw = g.textWidth(Lang.t("Dodaj", "Add"), Weight.MEDIUM, 1) + 30;
        wide(Icon.PLUS, Lang.t("Dodaj", "Add"), right - aw, y, aw, true, PlayerScreen::choose);
        right -= aw + 6;
        float from = x + g.textWidth(Lang.t("Odtwarzacz", "Music player"), Weight.SEMIBOLD, 1.25f) + 12, sw = Math.min(150, right - from);
        if (sw < 50) return;
        float sx = right - sw;
        g.rrectBorder(sx, y, sw, 22, 8, Ui.FIELD_DEEP, typing ? Ui.accent() : over(sx, y, sw, 22) ? Ui.BORDER_STRONG : Ui.BORDER, g.hair());
        g.icon(Icon.SEARCH, sx + 12, y + 11, 11, typing ? Ui.TEXT2 : Ui.TEXT3);
        String s = query.isEmpty() && !typing ? UiText.SEARCH : query + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : "");
        g.textMid(g.fit(s, Weight.MEDIUM, 1, sw - 28), sx + 22, y + 11, Weight.MEDIUM, 1, query.isEmpty() && !typing ? Ui.TEXT3 : Ui.TEXT);
        hits.add(new Hit(sx, y, sw, 22, () -> typing = true));
    }

    /** Where the music comes from. */
    private void sources(float x, float y, float w) {
        String[] name = {Lang.t("Moje pliki", "My files"), "YouTube Music", "Spotify"};
        float cell = w / 3;
        g.rrect(x, y, w, 24, 8, Ui.FIELD_DEEP);
        for (int i = 0; i < 3; i++) {
            Player.Source s = Player.Source.values()[i];
            boolean on = Player.source() == s, hv = over(x + i * cell, y, cell, 24);
            if (on) g.rrect(x + i * cell + 2, y + 2, cell - 4, 20, 6.5f, Ui.RAISED);
            g.textMid(name[i], x + (i + 0.5f) * cell - g.textWidth(name[i], Weight.MEDIUM, 1) / 2, y + 12, Weight.MEDIUM, 1, on || hv ? Ui.TEXT : Ui.TEXT2);
            hits.add(new Hit(x + i * cell, y, cell, 24, () -> { typing = false; Player.choose(s); }));
        }
    }

    private void centred(String s, float x, float w, float y, Weight weight, float size, int color) {
        s = g.fit(s, weight, size, w - 40);
        g.textMid(s, x + w / 2 - g.textWidth(s, weight, size) / 2, y, weight, size, color);
    }

    /** What another program plays. Returns the cover for the middle of the window. */
    private Identifier other(float x, float w) {
        NowPlaying.Song s = heard();
        float cy = listY + listH / 2;
        boolean spotify = Player.source() == Player.Source.SPOTIFY;
        if (s == null) {
            g.icon(Icon.NOTE, x + w / 2, cy - 26, 26, Ui.TEXT3);
            centred(spotify ? Lang.t("Włącz piosenkę w Spotify", "Play a song on Spotify") : Lang.t("Włącz piosenkę w YouTube Music", "Play a song on YouTube Music"), x, w, cy + 2, Weight.SEMIBOLD, 1.15f, Ui.TEXT);
            centred(spotify ? Lang.t("W aplikacji albo w przeglądarce, pojawi się tu sama", "In the app or in a browser, it will show up here on its own") : Lang.t("W przeglądarce, pojawi się tu sama", "In a browser, it will show up here on its own"), x, w, cy + 18, Weight.MEDIUM, 1, Ui.TEXT2);
            return null;
        }
        Identifier cover = NowPlaying.cover();
        if (cover == null) { g.rrect(x + w / 2 - 36, cy - 62, 72, 72, 8, Ui.FIELD); g.icon(Icon.NOTE, x + w / 2, cy - 26, 28, Ui.TEXT3); }
        centred(s.title(), x, w, cy + 25, Weight.SEMIBOLD, 1.2f, Ui.TEXT);
        centred(s.artist(), x, w, cy + 41, Weight.MEDIUM, 1, Ui.TEXT2);
        return cover;
    }

    private static void open() {
        boolean spotify = Player.source() == Player.Source.SPOTIFY;
        String app = System.getenv("APPDATA"), store = System.getenv("LOCALAPPDATA");
        boolean there = app != null && java.nio.file.Files.exists(Path.of(app, "Spotify", "Spotify.exe")) || store != null && java.nio.file.Files.exists(Path.of(store, "Microsoft", "WindowsApps", "Spotify.exe"), java.nio.file.LinkOption.NOFOLLOW_LINKS)
                || java.nio.file.Files.exists(Path.of("/Applications/Spotify.app"));
        Util.getOperatingSystem().open(java.net.URI.create(!spotify ? "https://music.youtube.com" : there ? "spotify:" : "https://open.spotify.com"));
    }

    private void wide(Icon icon, String label, float x, float y, float w, boolean strong, Runnable press) {
        boolean hv = over(x, y, w, 22);
        int a = Ui.accent(), fill = strong ? hv ? Ui.mix(a, Ui.WHITE, 0.12f) : a : hv ? Ui.FIELD_HOVER : Ui.FIELD, ink = strong ? Ui.onAccent(a) : Ui.TEXT;
        g.rrect(x, y, w, 22, 8, fill);
        g.icon(icon, x + 13, y + 11, 12, ink);
        g.textMid(label, x + 22, y + 11, Weight.MEDIUM, 1, ink);
        hits.add(new Hit(x, y, w, 22, press));
    }

    private void button(Icon icon, float x, float y, float s, boolean on, Runnable press) {
        boolean hv = over(x, y, s, s);
        if (hv) g.rrect(x, y, s, s, 7, Ui.FIELD);
        g.icon(icon, x + s / 2, y + s / 2, 13, on ? Ui.accent() : hv ? Ui.TEXT : Ui.TEXT2);
        hits.add(new Hit(x, y, s, s, press));
    }

    private void empty(float x, float w) {
        float cx = x + w / 2, cy = listY + listH / 2;
        boolean none = Player.tracks().isEmpty();
        g.icon(none ? Icon.NOTE : Icon.SEARCH, cx, cy - 26, 26, Ui.TEXT3);
        String a = none ? Lang.t("Przeciągnij tutaj pliki MP3", "Drag MP3 files here") : UiText.NO_RESULTS, b = none ? Lang.t("Możesz upuścić całe foldery albo kliknąć „Dodaj”", "Drop whole folders or click Add") : Lang.t("Spróbuj wpisać inaczej", "Try typing something else");
        g.textMid(a, cx - g.textWidth(a, Weight.SEMIBOLD, 1.15f) / 2, cy + 2, Weight.SEMIBOLD, 1.15f, Ui.TEXT);
        g.textMid(b, cx - g.textWidth(b, Weight.MEDIUM, 1) / 2, cy + 18, Weight.MEDIUM, 1, Ui.TEXT2);
    }

    private void list(List<Player.Track> all, float x, float w) {
        g.pushClip(x, listY, w, listH);
        Player.Track now = Player.current();
        int first = Math.max(0, (int) ((scroll - 4) / 26));
        for (int i = first; i < all.size(); i++) {
            float y = listY + 4 + i * 26 - scroll;
            if (y > listY + listH) break;
            Player.Track t = all.get(i);
            boolean on = now != null && t.file().equals(now.file()), hv = over(x, Math.max(y, listY), w - 6, 25) && my < listY + listH && my >= y && my < y + 25;
            if (on || hv) g.rrect(x, y, w - 6, 25, 8, on ? Ui.NAV_SELECTED : Ui.NAV_HOVER);
            float cy = y + 12.5f;
            if (hv) g.icon(on && NowPlaying.isPlaying() ? Icon.PAUSE : Icon.PLAY, x + 15, cy, 11, Ui.TEXT);
            else if (on) g.icon(Icon.NOTE, x + 15, cy, 12, Ui.accent());
            else { String n = String.valueOf(i + 1); g.textMid(n, x + 15 - g.textWidth(n, Weight.MEDIUM, 0.9f) / 2, cy, Weight.MEDIUM, 0.9f, Ui.TEXT3); }
            double len = t.length() > 0 ? t.length() : on ? NowPlaying.length() : 0;
            String clock = len > 0 ? time(len) : "";
            float end = x + w - 16, tx = x + 30, room = end - 40 - tx, aw = t.artist().isEmpty() ? 0 : Math.min(room * 0.38f, g.textWidth(t.artist(), Weight.MEDIUM, 1));
            g.textRight(clock, end, cy, Weight.MEDIUM, 0.95f, Ui.TEXT3);
            g.textMid(g.fit(t.title(), Weight.MEDIUM, 1, room - aw - 10), tx, cy, Weight.MEDIUM, 1, on ? Ui.accent() : Ui.TEXT);
            if (aw > 0) g.textMid(g.fit(t.artist(), Weight.MEDIUM, 1, aw), end - 40 - aw, cy, Weight.MEDIUM, 1, Ui.TEXT2);
            float top = Math.max(y, listY), low = Math.min(y + 25, listY + listH);
            if (low > top) hits.add(new Hit(x, top, w - 6, low - top, () -> { if (on) Player.toggle(); else Player.play(t); }));
        }
        g.popClip();
        if (most > 0) {
            float size = Math.max(18, listH * listH / (listH + most)), at = listY + (listH - size) * scroll / most;
            g.rrect(x + w - 3, at, 3, size, 1.5f, drag == Drag.SCROLL ? Ui.RAISED : Ui.TRACK);
            hits.add(new Hit(x + w - 5, listY, 8, listH, () -> { drag = Drag.SCROLL; pull(); }));
        }
    }

    /** The strip at the bottom. Returns the cover, which is drawn after everything else. */
    private Identifier playing(float x, float y, float w, float h) {
        NowPlaying.Song s = files() ? null : heard();
        Player.Track t = files() ? Player.current() : s == null ? null : new Player.Track(Path.of(""), s.title(), s.artist(), 0);
        Identifier cover = t != null ? NowPlaying.cover() : null;
        if (cover == null) { g.rrect(x, y + 13, 52, 52, 6, Ui.FIELD); g.icon(Icon.NOTE, x + 26, y + 39, 22, Ui.TEXT3); }
        float tx = x + 64, right = x + w, volume = Math.min(64, w * 0.16f), mid = right - volume - 26;
        String note = Player.notice();
        // buttons on the right of the names, volume at the very end
        float bx = mid - 5 * 25 - 8;
        g.textMid(g.fit(t == null ? Lang.t("Nic nie gra", "Nothing playing") : t.title(), Weight.SEMIBOLD, 1.05f, bx - tx - 6), tx, y + 20, Weight.SEMIBOLD, 1.05f, Ui.TEXT);
        String under = !note.isEmpty() ? note : t == null ? files() ? Lang.t("Wybierz piosenkę z listy", "Pick a song from the list") : "" : t.artist();
        g.textMid(g.fit(under, Weight.MEDIUM, 0.95f, bx - tx - 6), tx, y + 33, Weight.MEDIUM, 0.95f, note.isEmpty() ? Ui.TEXT2 : Ui.accent());
        float by = y + 14;
        if (files()) button(Icon.SHUFFLE, bx, by, 23, Player.shuffle(), () -> Player.setShuffle(!Player.shuffle()));
        button(Icon.BACK, bx + 25, by, 23, false, () -> press("BACK"));
        int a = Ui.accent();
        boolean hv = over(bx + 50, by, 23, 23);
        g.disc(bx + 61.5f, by + 11.5f, 12, hv ? Ui.mix(a, Ui.WHITE, 0.15f) : a);
        g.icon(t != null && NowPlaying.isPlaying() ? Icon.PAUSE : Icon.PLAY, bx + 61.5f, by + 11.5f, 12, Ui.onAccent(a));
        hits.add(new Hit(bx + 49, by - 1, 25, 25, () -> press("TOGGLE")));
        button(Icon.NEXT, bx + 75, by, 23, false, () -> press("NEXT"));
        if (files()) button(Icon.REPEAT, bx + 100, by, 23, Player.repeat() != Player.Repeat.OFF, Player::nextRepeat);
        if (files() && Player.repeat() == Player.Repeat.ONE) { g.disc(bx + 119, by + 5, 4.5f, a); g.textMid("1", bx + 119 - g.textWidth("1", Weight.SEMIBOLD, 0.7f) / 2, by + 5.3f, Weight.SEMIBOLD, 0.7f, Ui.onAccent(a)); }
        volX = right - volume;
        volW = volume;
        if (files()) {
        button(Icon.VOLUME, volX - 24, by, 20, false, () -> { Player.setVolume(Player.volume() > 0 ? 0 : 60); Player.keep(); });
        slider(volX, by + 11.5f, volW, Player.volume() / 100f, drag == Drag.VOLUME);
        hits.add(new Hit(volX - 3, by, volW + 6, 23, () -> { drag = Drag.VOLUME; pull(); }));
        }
        // how far the song is
        double len = t == null ? 0 : NowPlaying.length() > 0 ? NowPlaying.length() : t.length(), at = t == null ? 0 : drag == Drag.TIME && seekTo >= 0 ? seekTo : Math.min(len > 0 ? len : 1e9, NowPlaying.time());
        String from = time(at), to = time(len);
        float cw = Math.max(g.textWidth("00:00", Weight.MEDIUM, 0.9f), g.textWidth(to, Weight.MEDIUM, 0.9f)) + 6, ty = y + 56;
        g.textMid(from, tx, ty, Weight.MEDIUM, 0.9f, Ui.TEXT2);
        g.textRight(to, right, ty, Weight.MEDIUM, 0.9f, Ui.TEXT2);
        barX = tx + cw;
        barW = right - cw - barX;
        slider(barX, ty, barW, len > 0 ? (float) (at / len) : 0, drag == Drag.TIME);
        if (len > 0) hits.add(new Hit(barX - 3, ty - 8, barW + 6, 16, () -> { drag = Drag.TIME; pull(); }));
        return cover;
    }

    private static void press(String button) {
        if (!files()) { if (heard() != null) NowPlaying.press(button); return; }
        switch (button) { case "BACK" -> Player.back(); case "NEXT" -> Player.next(); default -> Player.toggle(); }
    }

    private void slider(float x, float cy, float w, float v, boolean held) {
        v = Ui.clamp01(v);
        g.rrect(x, cy - 2, w, 4, 2, Ui.TRACK);
        if (v > 0) g.rrect(x, cy - 2, Math.max(4, w * v), 4, 2, Ui.accent());
        if (held || over(x - 3, cy - 8, w + 6, 16)) g.disc(x + w * v, cy, 5, Ui.WHITE);
    }

    private static String time(double t) { return (int) t / 60 + ":" + (t % 60 < 10 ? "0" : "") + (int) (t % 60); }

    private static void folder() {
        try { java.nio.file.Files.createDirectories(Player.DIR); } catch (java.io.IOException e) { return; }
        Util.getOperatingSystem().open(Player.DIR);
    }

    /** The window of the system for choosing files; on its own thread, so the game goes on behind it. */
    private static void choose() {
        if (choosing) return;
        choosing = true;
        Thread t = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer kinds = stack.mallocPointer(Player.KINDS.size());
                for (String k : Player.KINDS) kinds.put(stack.UTF8("*." + k));
                kinds.flip();
                String got = TinyFileDialogs.tinyfd_openFileDialog(Lang.t("Wybierz piosenki", "Choose songs"), "", kinds, Lang.t("Muzyka", "Music"), true);
                if (got != null) Player.add(java.util.Arrays.stream(got.split("\\|")).map(Path::of).toList());
            } finally {
                choosing = false;
            }
        }, "krs-choose");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ input

    private void pull() {
        switch (drag) {
            case TIME -> seekTo = Ui.clamp01((float) (mx - barX) / barW) * (NowPlaying.length() > 0 ? NowPlaying.length() : Player.current() == null ? 0 : Player.current().length());
            case VOLUME -> Player.setVolume(Math.round(Ui.clamp01((float) (mx - volX) / volW) * 100));
            case SCROLL -> target = scroll = Ui.clamp01((float) (my - listY) / listH) * most;
            default -> {}
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        mx = click.x();
        my = click.y();
        typing = false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) { h.press.run(); return true; }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag == Drag.NONE) return false;
        mx = click.x();
        my = click.y();
        pull();
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag == Drag.TIME && seekTo >= 0) NowPlaying.seek(seekTo);
        if (drag == Drag.VOLUME) Player.keep();
        drag = Drag.NONE;
        seekTo = -1;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double down) {
        if (files() && y > listY + listH && x > volX - 24) { Player.setVolume(Player.volume() + (down > 0 ? 5 : -5)); Player.keep(); } else target -= (float) down * 52;
        return true;
    }

    @Override
    public boolean charTyped(CharInput in) {
        if (!typing || query.length() > 40) return false;
        query += Character.toString(in.codepoint());
        target = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        int key = in.key();
        if (typing) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) typing = false;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) query = query.substring(0, query.offsetByCodePoints(query.length(), -1));
            return true;
        }
        if (KrsVisuals.playerKey().matchesKey(in)) { close(); return true; }
        switch (key) {
            case GLFW.GLFW_KEY_SPACE -> press("TOGGLE");
            case GLFW.GLFW_KEY_RIGHT -> NowPlaying.seek(NowPlaying.time() + 5);
            case GLFW.GLFW_KEY_LEFT -> NowPlaying.seek(NowPlaying.time() - 5);
            default -> { return super.keyPressed(in); }
        }
        return true;
    }
}
