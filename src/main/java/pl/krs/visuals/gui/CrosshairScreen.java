package pl.krs.visuals.gui;

import com.google.gson.JsonArray;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.screen.Crosshair;
import pl.krs.visuals.screen.CrosshairStyle;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/** Ready crosshairs to take, your own ones, and a grid for drawing one. */
public class CrosshairScreen extends PlainWindow {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-celowniki.json");
    private static final int MOST = 24, G = CrosshairStyle.GRID;
    private static List<CrosshairStyle> own;
    private static int tab;
    private static boolean mirror = true;

    private String notice = "";
    private long noticeAt;
    private float gridX, gridY, cell;
    private int brush = -1;

    public CrosshairScreen(Screen parent) { super(parent, Lang.t("Celowniki", "Crosshairs"), 480, 300); }

    /** For the showcase. */
    public static void show(int page) { tab = page; }

    @Override
    protected void init() { if (own == null) own = load(); }

    @Override
    public void close() { ConfigManager.save(); super.close(); }

    private void say(String s) { notice = s; noticeAt = System.currentTimeMillis(); }

    @Override
    protected void body(float right) {
        Crosshair m = Crosshair.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        right = button(null, Lang.t("Wklej kod", "Paste"), right, y + 12, false, () -> {
            CrosshairStyle s = CrosshairStyle.fromCode(mc.keyboard.getClipboard());
            if (s == null) say(Lang.t("Brak kodu w schowku", "No code in the clipboard")); else { m.apply(s); say(Lang.t("Wczytano z kodu", "Loaded from the code")); }
        }) - 6;
        button(null, Lang.t("Kopiuj kod", "Copy code"), right, y + 12, false, () -> { mc.keyboard.setClipboard(m.style().code()); say(Lang.t("Kod skopiowany", "Code copied")); });

        float side = Math.min(120, w * 0.27f), bx = x + 14, bw = w - 28 - side - 12, top = y + 76, bh = h - 76 - 14;
        tabs(new String[]{Lang.t("Gotowe", "Ready"), Lang.t("Moje", "Mine"), Lang.t("Rysuj", "Draw")}, tab, bx, y + 44, bw, i -> tab = i);
        if (tab == 2) draw(m, bx, top, bw, bh); else tiles(m, bx, top, bw, bh);
        preview(m, x + w - 14 - side, y + 44, side, h - 58);
    }

    private void tiles(Crosshair m, float bx, float top, float bw, float bh) {
        List<CrosshairStyle> all = tab == 1 ? own : CrosshairStyle.READY.stream().map(CrosshairStyle.Named::style).toList();
        if (all.isEmpty()) {
            centred(Lang.t("Nie masz jeszcze swoich celowników", "No crosshairs of your own yet"), bx, bw, top + bh / 2 - 8, 1.1f, Ui.TEXT);
            centred(Lang.t("Ustaw celownik i kliknij „Zapisz do moich”", "Set a crosshair and click “Save to mine”"), bx, bw, top + bh / 2 + 8, 1, Ui.TEXT2);
        }
        int cols = 6;
        float gap = 5, tw = (bw - gap * (cols - 1)) / cols, th = (bh - gap * 3) / 4;
        CrosshairStyle now = m.style();
        for (int i = 0; i < all.size() && i < MOST; i++) {
            CrosshairStyle s = all.get(i);
            int n = i;
            float tx = bx + i % cols * (tw + gap), ty = top + i / cols * (th + gap), foot = tab == 0 ? 13 : 0;
            boolean hv = over(tx, ty, tw, th), on = m.isEnabled() && s.equals(now);
            g.rrectBorder(tx, ty, tw, th, 8, hv ? Ui.CARD_HOVER : Ui.CARD, on ? Ui.accent() : Ui.BORDER, on ? 1.5f : g.hair());
            if (tab == 0) centred(CrosshairStyle.READY.get(i).label(), tx + 3, tw - 6, ty + th - 8, 0.82f, on ? Ui.TEXT : Ui.TEXT2);
            double scale = Math.min(1.6, (Math.min(tw, th - foot) / 2 - 4) / Math.max(4, s.reach()));
            float cx = tx + tw / 2, cy = ty + (th - foot) / 2 + (tab == 0 ? 1 : 0);
            later.add(c -> s.draw(c, cx, cy, scale, 0, 0, m.colorOf(s), false));
            hit(tx, ty, tw, th, b -> {
                if (b == 0) m.apply(s);
                else if (b == 1 && tab == 1) { own.remove(n); save(); say(Lang.t("Usunięto", "Deleted")); }
            });
        }
    }

    /** How the chosen one looks over something dark, bright and colourful. */
    private void preview(Crosshair m, float px, float py, float pw, float ph) {
        float foot = 46, each = (ph - foot - 8) / 3;
        int[] back = {0xFF23262E, 0xFFBFD9F2, 0xFF5C8A3C};
        CrosshairStyle s = m.style();
        for (int i = 0; i < 3; i++) {
            float ty = py + i * (each + 4), cx = px + pw / 2, cy = ty + each / 2;
            g.rrect(px, ty, pw, each, 8, back[i]);
            double scale = Math.min(1.5, (each / 2 - 3) / Math.max(4, s.reach()));
            later.add(c -> s.draw(c, cx, cy, scale, 0, 0, m.colorOf(s), false));
        }
        String note = System.currentTimeMillis() - noticeAt < 4000 ? notice : tab == 1 && !own.isEmpty() ? Lang.t("Prawy przycisk usuwa", "Right click deletes") : "";
        centred(note, px - 4, pw + 8, py + ph - foot + 11, 0.85f, Ui.TEXT2);
        String label = Lang.t("Zapisz do moich", "Save to mine");
        float bw = g.textWidth(label, Weight.MEDIUM, 1) + 30;
        button(Icon.PLUS, label, px + pw / 2 + bw / 2, py + ph - 22, true, () -> {
            CrosshairStyle now = m.style();
            if (own.contains(now)) say(Lang.t("Ten już masz", "You already have this one"));
            else if (own.size() >= MOST) say(Lang.t("Masz już " + MOST + ", usuń któryś", "You already have " + MOST + ", delete one"));
            else { own.add(now); save(); say(Lang.t("Zapisano w „Moje”", "Saved to “Mine”")); }
        });
    }

    private void draw(Crosshair m, float bx, float top, float bw, float bh) {
        cell = (float) Math.floor(Math.min(bh / G, (bw - 100) / G));
        gridX = bx;
        gridY = top;
        CrosshairStyle s = m.style();
        BitSet b = CrosshairStyle.bits(s.pixels());
        int ink = m.colorOf(s);
        for (int i = 0; i < G * G; i++) {
            int cx = i % G, cy = i / G;
            boolean mid = cx == G / 2 || cy == G / 2, on = b.get(i) && s.shape().equals("Own drawing");
            g.rect(bx + cx * cell, top + cy * cell, cell - 0.5f, cell - 0.5f, on ? ink : over(bx + cx * cell, top + cy * cell, cell, cell) ? Ui.RAISED : mid ? Ui.FIELD_HOVER : Ui.FIELD_DEEP);
        }
        hit(bx, top, cell * G, cell * G, button -> { brush = button == 1 ? 0 : 1; paint(); });
        float tx = bx + cell * G + 12, tw = bx + bw - tx;
        g.textMid(g.fit(Lang.t("Lewy: rysuj", "Left: draw"), Weight.MEDIUM, 0.95f, tw), tx, top + 8, Weight.MEDIUM, 0.95f, Ui.TEXT2);
        g.textMid(g.fit(Lang.t("Prawy: zmaż", "Right: erase"), Weight.MEDIUM, 0.95f, tw), tx, top + 22, Weight.MEDIUM, 0.95f, Ui.TEXT2);
        String sym = mirror ? Lang.t("Lustro: tak", "Mirror: on") : Lang.t("Lustro: nie", "Mirror: off");
        button(null, sym, tx + g.textWidth(sym, Weight.MEDIUM, 1) + 18, top + 36, mirror, () -> mirror = !mirror);
        button(null, Lang.t("Wyczyść", "Clear"), tx + g.textWidth(Lang.t("Wyczyść", "Clear"), Weight.MEDIUM, 1) + 18, top + 64, false, () -> set(new BitSet()));
    }

    private static void set(BitSet b) {
        CrosshairStyle s = Crosshair.get().style();
        Crosshair.get().apply(new CrosshairStyle("Own drawing", s.size(), s.gap(), s.length(), s.thickness(), 0, s.dot(), s.dotSize(), s.outline(), s.theme(), s.color(), CrosshairStyle.hex(b)));
    }

    private void paint() {
        int cx = (int) Math.floor((mx - gridX) / cell), cy = (int) Math.floor((my - gridY) / cell);
        if (cx < 0 || cy < 0 || cx >= G || cy >= G) return;
        CrosshairStyle s = Crosshair.get().style();
        BitSet b = s.shape().equals("Own drawing") ? CrosshairStyle.bits(s.pixels()) : new BitSet();
        b.set(cy * G + cx, brush == 1);
        if (mirror) b.set(cy * G + G - 1 - cx, brush == 1);
        set(b);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (brush < 0) return false;
        // a fast hand leaves no holes
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) / (cell * 0.5)));
        for (int i = n - 1; i >= 0; i--) {
            mx = click.x() - dx * i / n;
            my = click.y() - dy * i / n;
            paint();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) { brush = -1; return true; }

    private static List<CrosshairStyle> load() {
        List<CrosshairStyle> l = new ArrayList<>();
        if (Files.exists(FILE)) try {
            for (var e : Bounded.json(Bounded.text(FILE, 1 << 20)).getAsJsonArray()) {
                if (l.size() >= MOST) break;
                CrosshairStyle s = CrosshairStyle.fromJson(e.getAsJsonObject());
                if (s != null) l.add(s);
            }
        } catch (IOException | RuntimeException e) {
            KrsVisuals.LOGGER.warn("KRS crosshairs: {}", e.toString());
        }
        return l;
    }

    private static void save() {
        JsonArray a = new JsonArray();
        own.forEach(s -> a.add(s.toJson()));
        try { Bounded.write(FILE, a.toString()); } catch (IOException e) { KrsVisuals.LOGGER.warn("KRS crosshairs: {}", e.toString()); }
    }
}
