package pl.krs.visuals.gui;

import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.preview.Preview;
import pl.krs.visuals.render.MenuScene;
import pl.krs.visuals.screen.GameMenu;
import pl.krs.visuals.update.Updater;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Pl;
import pl.krs.visuals.util.Png;
import pl.krs.visuals.world.LivingSky;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The start screen: the living sky, the wordmark, a few big entries and the player's own figure on a floating island, with everything it wears. */
public class TitleMenu extends TitleScreen {
    private record Item(String name, String hint, Icon icon, Runnable press) {}
    private record Hit(float x, float y, float w, float h, Runnable press) {}

    private final List<Item> items = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private final float[] links = new float[5];
    private float[] glow = new float[0];
    private final Doll doll = new Doll();
    private float news;
    private float figure, mark = -1, marked, risen, driftX, driftY;
    private boolean turning, turned;
    private double pressX, pressY;
    private final float[] motes = new float[MOTES * 4];
    private static final int MOTES = 54;
    private WorldIcon icon;
    private String pictured = "";
    private int key = -1;
    private double wasX, wasY;
    private long last = System.nanoTime();
    private GameMenu.Last before;

    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    // the game's own start screen would add its buttons and messages here
    @Override
    protected void init() { refreshWidgetPositions(); }

    @Override
    protected void refreshWidgetPositions() {
        before = GameMenu.last();
        items.clear();
        if (before != null) items.add(new Item(Lang.t("Kontynuuj", "Continue"), before.name(), Icon.PLAY, this::back));
        picture();
        items.add(new Item(Lang.t("Graj solo", "Play solo"), Lang.t("Twoje światy", "Your worlds"), Icon.PERSON, () -> mc().setScreen(new SelectWorldScreen(this))));
        items.add(new Item(Lang.t("Serwery", "Servers"), Lang.t("Graj z innymi", "Play with others"), Icon.GLOBE, this::servers));
        items.add(new Item(Lang.t("Opcje", "Options"), Lang.t("Obraz, dźwięk, klawisze", "Video, sound, keys"), Icon.GEAR, () -> mc().setScreen(new OptionsScreen(this, mc().options))));
        items.add(new Item("KRS Visuals", Lang.t("Efekty i wygląd", "Effects and looks"), Icon.SPARK, () -> mc().setScreen(new SettingsScreen())));
        items.add(new Item(Lang.t("Wyjdź", "Quit"), Lang.t("Do zobaczenia", "See you"), Icon.POWER, () -> mc().scheduleStop()));
        if (glow.length != items.size()) glow = new float[items.size()];
    }

    {
        // where a mote is, how near it is, when it glows
        for (int i = 0; i < motes.length; i++) motes[i] = (float) Math.random();
    }

    @Override public void tick() {}
    @Override public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {}

    private void servers() {
        if (mc().isMultiplayerEnabled()) mc().setScreen(mc().options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
    }

    private void back() {
        if (before.kind().equals("world")) { mc().createIntegratedServerLoader().start(before.id(), () -> mc().setScreen(this)); return; }
        if (!mc().isMultiplayerEnabled()) return;
        ServerList l = new ServerList(mc());
        l.loadFile();
        ServerInfo s = l.get(before.id());
        if (spot != null) JoinShow.from(spot[0], spot[1], spot[2], Ui.accent());
        ConnectScreen.connect(this, mc(), ServerAddress.parse(before.id()), s != null ? s : new ServerInfo(before.name(), before.id(), ServerInfo.ServerType.OTHER), false, null);
    }

    /** The picture of the last server or world, as it is kept on this computer. */
    private void picture() {
        String want = before == null ? "" : before.kind() + before.id();
        if (want.equals(pictured)) return;
        pictured = want;
        if (icon != null) icon.close();
        icon = null;
        if (before == null) return;
        byte[] bytes = null;
        try {
            if (before.kind().equals("server")) {
                ServerList l = new ServerList(mc());
                l.loadFile();
                ServerInfo s = l.get(before.id());
                if (s != null) bytes = s.getFavicon();
            } else {
                Path p = mc().getLevelStorage().getSavesDirectory().resolve(before.id()).resolve("icon.png");
                if (Files.isRegularFile(p)) bytes = pl.krs.visuals.util.Bounded.read(p, Png.ICON_BYTES);
            }
            if (bytes == null) return;
            icon = WorldIcon.forServer(mc().getTextureManager(), "title-" + want);
            icon.load(Png.icon(bytes));
        } catch (Exception | LinkageError e) {
            if (icon != null) icon.close();
            icon = null;
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (icon != null) icon.close();
        icon = null;
        pictured = "";
        Preview.straighten();
        Preview.home = false;
    }

    // ------------------------------------------------------------------ the island

    private float unit() { return Math.clamp(Math.min(width / 640f, height / 360f), 0.62f, 2.2f); }
    /** Where the free part of the screen begins, right of the entries. */
    private float free() { return Math.max(18, 46 * unit()) + 212 * unit(); }
    private boolean staged() { return GameMenu.island() && !Preview.broken() && width - free() > 150 * unit(); }

    /** Called before the screen is drawn, straight to the picture. The island comes up from below when the figure is ready. */
    void drawStage() {
        if (!staged() || MenuScene.shown() < 0.12) return;
        float from = free() / width;
        Preview.below = 1 - Ui.easeOut(risen);
        Preview.home = true;
        Preview.draw(null, from, 1 - from);
    }

    /** Fine dust in front of the sky; the near grains move further when the mouse does. */
    private void dust(Gfx g, double mx, double my, float u, float dt) {
        driftX = Ui.approach(driftX, (float) (mx / Math.max(1, width) - 0.5), 2.5f, dt);
        driftY = Ui.approach(driftY, (float) (my / Math.max(1, height) - 0.5), 2.5f, dt);
        double time = System.nanoTime() / 1e9;
        g.setAlpha(in(0.3, 1.2));
        for (int i = 0; i < MOTES; i++) {
            float near = 0.25f + motes[i * 4 + 2] * motes[i * 4 + 2], own = motes[i * 4 + 3];
            double px = motes[i * 4] + time * (0.004 + 0.010 * near) * (own < 0.5 ? 1 : -0.7) - driftX * 0.10 * near, py = motes[i * 4 + 1] - time * 0.007 * near - driftY * 0.08 * near + 0.008 * Math.sin(time * 0.6 + own * 40);
            px -= Math.floor(px);
            py -= Math.floor(py);
            float light = (float) (0.5 + 0.5 * Math.sin(time * (0.5 + own) + own * 60)), r = (1.4f + 4.2f * near) * u;
            g.glow((float) (px * 1.06 - 0.03) * width, (float) (py * 1.06 - 0.03) * height, r, r, Ui.fade(i % 3 == 0 ? Ui.mix(Ui.accent(), Ui.WHITE, 0.35f) : Ui.WHITE, (0.10f + 0.42f * light) * (0.35f + 0.5f * near)));
        }
        g.setAlpha(1);
    }

    // ------------------------------------------------------------------ drawing

    private static float in(double from, double time) { return Ui.easeOut((float) ((MenuScene.shown() * 2.6 - from) / time)); }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        double mx = mc().mouse.getScaledX(mc().getWindow()), my = mc().mouse.getScaledY(mc().getWindow());
        if (Math.abs(mx - wasX) + Math.abs(my - wasY) > 0.5) key = -1; // the mouse takes over from the keys
        wasX = mx;
        wasY = my;
        hits.clear();
        risen = Preview.ready() ? Math.min(1, risen + dt / 1.15f) : 0;
        float u = unit(), left = Math.max(18, 46 * u);
        Gfx g = new Gfx(c, textRenderer);
        g.begin();
        dust(g, mx, my, u, dt);
        int first = before != null ? 1 : 0;
        float row = 29 * u, big = first * 60 * u, tall = 84 * u + big + (items.size() - first) * row, y = Math.max(16, (height - tall) / 2 - 8 * u), w = 212 * u, bx = left - 10 * u;
        logo(g, left, y, 44 * u);
        y += 84 * u;
        float iconX = 0, iconY = 0, iconSize = 0, iconShown = 0;
        if (first == 1) { // the last game, one click away
            Item it = items.getFirst();
            float k = in(0.75, 0.6), ch = 48 * u;
            boolean over = key < 0 && mx >= bx && mx < bx + w && my >= y && my < y + ch;
            float h = glow[0] = Ui.approach(glow[0], over || key == 0 ? 1 : 0, 12, dt), cx = bx - (1 - k) * 34 * u;
            int a = Ui.accent();
            g.setAlpha(k);
            float breath = 0.5f + 0.5f * (float) Math.sin(now / 9e8);
            g.glow(cx + w * 0.4f, y + ch / 2, w * 0.72f, ch * 1.2f, Ui.fade(a, 0.16f + 0.08f * breath + 0.26f * h));
            if (h > 0.01f) g.rrect(cx - 2 * u, y - 2 * u, w + 4 * u, ch + 4 * u, 12 * u, Ui.fade(a, 0.28f * h));
            g.rrect(cx, y, w, ch, 10 * u, Ui.fade(Ui.mix(0xFF1A1826, a, 0.40f + 0.22f * h), 0.88f));
            // a band of light crosses the card now and then, and a light follows the mouse
            g.pushClip(cx + 5 * u, y, w - 10 * u, ch);
            float run = (float) (now / 1e9 % 5.2 / 1.3);
            if (run < 1) g.glow(cx - 40 * u + (w + 80 * u) * run, y + ch / 2, 44 * u, ch * 1.3f, Ui.fade(Ui.WHITE, 0.24f * (float) Math.sin(Math.PI * run)));
            if (h > 0.02f) g.glow((float) mx, (float) my, 80 * u, 46 * u, Ui.fade(Ui.WHITE, 0.20f * h));
            g.popClip();
            iconSize = ch - 14 * u; iconX = cx + 7 * u; iconY = y + 7 * u; iconShown = k;
            g.rrect(iconX, iconY, iconSize, iconSize, icon == null ? 6 * u : 0, 0x50000000);
            if (icon != null) g.image(icon.getTextureId(), iconX, iconY, iconSize, 1);
            if (icon == null) g.icon(before.kind().equals("server") ? Icon.GLOBE : Icon.LAYERS, iconX + iconSize / 2, iconY + iconSize / 2, 17 * u, Ui.WHITE);
            float tx = iconX + iconSize + 10 * u, pr = 12 * u, room = cx + w - tx - pr * 2 - 14 * u;
            g.textMid(Lang.t("Kontynuuj", "Continue"), tx, y + 16 * u, Weight.SEMIBOLD, 1.5f * u, Ui.WHITE);
            g.textMid(g.fit(it.hint, Weight.MEDIUM, 0.95f * u, room), tx, y + 32 * u, Weight.MEDIUM, 0.95f * u, 0xFFD6D3E6);
            float px = cx + w - pr - 9 * u;
            if (h > 0.02f) { float wave = (float) (now / 1e9 * 0.9 % 1); g.disc(px, y + ch / 2, pr * (1 + 0.9f * wave), Ui.fade(Ui.WHITE, 0.28f * h * (1 - wave))); }
            g.disc(px, y + ch / 2, pr * (1 + 0.10f * h), Ui.mix(Ui.fade(Ui.WHITE, 0.16f), Ui.WHITE, h));
            g.icon(Icon.PLAY, px + 0.8f * u, y + ch / 2, 11 * u, Ui.mix(Ui.WHITE, Ui.mix(a, 0xFF000000, 0.25f), h));
            if (k > 0.5f) hits.add(new Hit(bx, y, w, ch, it.press));
            y += big;
        }
        // one light slides along the list to where the mouse or the keys are
        int at = key >= first ? key : -1;
        if (key < 0) for (int i = first; i < items.size(); i++) if (mx >= bx && mx < bx + w && my >= y + (i - first) * row && my < y + (i - first + 1) * row) at = i;
        marked = Ui.approach(marked, at >= 0 ? 1 : 0, 12, dt);
        if (at >= 0) { float to = y + (at - first) * row; mark = mark < 0 || marked < 0.05f ? to : Ui.approach(mark, to, 20, dt); }
        if (marked > 0.01f && mark >= 0) {
            int a = Ui.accent();
            g.glow(left + 6 * u, mark + row / 2, 120 * u, row * 1.05f, Ui.fade(a, 0.40f * marked));
            g.gradH(bx, mark + 1.5f * u, w, row - 3 * u, Ui.fade(a, 0.42f * marked), Ui.fade(a, 0));
            g.rrect(bx, mark + 5 * u, 3 * u, row - 10 * u, 1.5f * u, Ui.fade(Ui.mix(a, Ui.WHITE, 0.35f), marked));
        }
        for (int i = first; i < items.size(); i++) {
            Item it = items.get(i);
            float k = in(0.85 + i * 0.08, 0.55), h = glow[i] = Ui.approach(glow[i], at == i ? 1 : 0, 13, dt), x = left - (1 - k) * 34 * u + 5 * u * h;
            g.setAlpha(k);
            moving(g, it.icon, x + 7 * u, y + row / 2, 12.5f * u, h, now / 1e9, Ui.mix(0xFFB9BCC9, Ui.WHITE, h));
            g.textMid(it.name, x + 22 * u, y + row / 2, Weight.SEMIBOLD, 1.38f * u, Ui.mix(0xFFDCDFE8, Ui.WHITE, h));
            float from = x + 22 * u + g.textWidth(it.name, Weight.SEMIBOLD, 1.38f * u) + 9 * u, room = bx + w - 6 * u - from;
            if (h > 0.02f && room > 20) g.textMid(g.fit(it.hint, Weight.MEDIUM, 0.88f * u, room), from - (1 - h) * 6 * u, y + row / 2 + 0.8f * u, Weight.MEDIUM, 0.88f * u, Ui.fade(0xFFD2D4DE, 0.9f * h));
            if (k > 0.5f) hits.add(new Hit(bx, y, w, row, it.press));
            y += row;
        }

        g.setAlpha(in(1.5, 0.8));
        float right = width - Math.max(10, 24 * u), by = height - 13 * u;
        g.rect(left, by - 15 * u, width - left - Math.max(10, 24 * u), g.hair(), 0x26FFFFFF);
        g.textRight("KRS Visuals " + KrsVisuals.VERSION + "   ·   Minecraft " + SharedConstants.getGameVersion().name() + " © Mojang AB", right, by, Weight.MEDIUM, 0.82f * u, 0xB0FFFFFF);
        links(g, left, by, u, mx, my, dt);
        news(g, right, Math.max(10, 20 * u), u, mx, my, dt);

        float fh = Math.min(height * 0.64f, 236 * u), fw = fh * 0.62f, fx = width - fw - 60 * u, fy = height / 2f - fh / 2 - 14 * u;
        boolean alone = !staged() && GameMenu.figure(), room = alone && fx > left + 230 * u;
        boolean over = room && mx >= fx && mx < fx + fw && my >= fy && my < fy + fh + 30 * u;
        figure = Ui.approach(figure, over ? 1 : 0, 10, dt);
        if (room) {
            g.setAlpha(in(1.2, 0.8));
            // the figure stands on a pool of light
            float fx2 = fx + fw / 2, fy2 = fy + fh * 0.955f;
            for (int i = 0; i < 30; i++) { float q = 1 - i / 30f, pw = fw * (0.16f + 0.80f * q), ph = 20 * u * (0.08f + 0.92f * q * q); g.rrect(fx2 - pw / 2, fy2 - ph / 2, pw, ph, ph / 2, Ui.fade(Ui.mix(Ui.accent(), Ui.WHITE, 0.3f), 0.018f + 0.012f * figure)); }
            if (figure > 0.02f) {
                g.setAlpha(figure);
                String skin = Lang.t("Zmień skórkę", "Change skin");
                float sw = g.textWidth(skin, Weight.MEDIUM, 0.9f * u);
                g.textMid(skin, fx + fw / 2 - sw / 2, fy + fh * 0.985f + 14 * u, Weight.MEDIUM, 0.9f * u, 0xFFE4E6EE);
            }
            hits.add(new Hit(fx, fy, fw, fh + 30 * u, () -> mc().setScreen(new SkinScreen(this))));
        }
        g.setAlpha(1);
        g.end();
        if (iconSize > 0 && iconShown > 0.9f) spot = new float[]{iconX, iconY, iconSize};
        if (room) doll.draw(c, fx, fy + (1 - in(1.0, 0.9)) * height * 0.9f, fw, fh, mx, my, figure, dt);
    }

    private float[] spot;

    /** The icons do what they stand for while they are pointed at. */
    private static void moving(Gfx g, Icon icon, float x, float y, float size, float h, double time, int color) {
        float turn = 0, big = 1 + 0.14f * h, by = 0;
        switch (icon) {
            case GEAR -> turn = h * (float) (time * 80 % 360);
            case SPARK -> { turn = h * 14 * (float) Math.sin(time * 3.2); big += 0.12f * h * (float) Math.sin(time * 6.4); }
            case PERSON -> by = -h * 2.2f * (float) Math.abs(Math.sin(time * 5));
            case GLOBE -> turn = h * 16 * (float) Math.sin(time * 2.4);
            case POWER -> big += 0.10f * h * (float) Math.sin(time * 7);
            default -> {}
        }
        if (h > 0.02f) g.glow(x, y, size * 1.5f, size * 1.5f, Ui.fade(Ui.mix(Ui.accent(), Ui.WHITE, 0.4f), 0.55f * h));
        g.turn(x, y + by, turn, big);
        g.icon(icon, x, y + by, size, color);
        g.unturn();
    }

    /** The wordmark: two layers of one drawing (scripts/logo.py), the arms of the K in the colour of the theme. h is its height. */
    private void logo(Gfx g, float x, float y, float h) {
        float w = h * 3.12f, k = in(0.2, 0.7), arms = in(0.45, 0.7);
        for (int pass = 0; pass < 2; pass++) {
            // the first pass is a soft shadow, so the letters stay readable on every sky
            int white = pass == 0 ? 0x46080910 : Ui.WHITE, tint = pass == 0 ? 0x46080910 : Ui.mix(Ui.accent(), Ui.WHITE, 0.12f);
            float d = pass == 0 ? h * 0.05f : 0;
            g.setAlpha(k);
            g.picture("logo_base", x - (1 - k) * h * 0.5f + d, y + d, w, h, white);
            g.setAlpha(arms);
            g.picture("logo_arms", x + (1 - arms) * h * 0.7f + d, y + d, w, h, tint);
        }
        // a light runs over the letters: once when they have come together, then from time to time
        double t = MenuScene.shown() * 2.6;
        float band = (float) (t < 2.6 ? (t - 1.15) / 1.0 : (System.nanoTime() / 1e9 % 6.5) / 1.3) * 1.5f - 0.25f;
        if (band > -0.25f && band < 1.25f) {
            g.setAlpha(1);
            g.shine("logo_base", x, y, w, h, band, 0.16f, Ui.mix(Ui.accent(), Ui.WHITE, 0.25f));
            g.shine("logo_arms", x, y, w, h, band, 0.16f, Ui.WHITE);
            float gx = x + w * band, near = Math.clamp(1 - Math.abs(band - 0.5f) * 1.7f, 0, 1);
            g.glow(gx, y + h * 0.5f, h * 0.9f, h * 0.9f, Ui.fade(Ui.mix(Ui.accent(), Ui.WHITE, 0.3f), 0.30f * near));
        }
        // the second word is as wide as the first one
        String word = "VISUALS";
        float size = h * 0.030f, from = x + h * 0.02f, to = x + w - h * 0.24f, sum = 0, at = from;
        for (int i = 0; i < word.length(); i++) sum += g.textWidth(word.substring(i, i + 1), Weight.MEDIUM, size);
        float gap = (to - from - sum) / (word.length() - 1);
        for (int i = 0; i < word.length(); i++) {
            String l = word.substring(i, i + 1);
            g.setAlpha(in(0.7 + i * 0.05, 0.5));
            g.textMid(l, at, y + h * 1.33f, Weight.MEDIUM, size, 0xFFE4E6EE);
            at += g.textWidth(l, Weight.MEDIUM, size) + gap;
        }
        g.setAlpha(1);
    }

    /** A new version of the mod: a small card in the corner, only while there is something to say. */
    private void news(Gfx g, float right, float y, float u, double mx, double my, float dt) {
        if (Updater.state() == Updater.State.NONE) return;
        String name = UpdateScreen.title(), says = UpdateScreen.says();
        float w = 40 * u + Math.max(g.textWidth(name, Weight.SEMIBOLD, 1.05f * u), g.textWidth(says, Weight.MEDIUM, 0.88f * u)), h = 32 * u, x = right - w;
        boolean over = mx >= x && mx < right && my >= y && my < y + h;
        news = Ui.approach(news, over ? 1 : 0, 13, dt);
        int a = Ui.accent();
        g.glow(x + w / 2, y + h / 2, w * 0.65f, h, Ui.fade(a, 0.14f + 0.16f * news));
        g.rrectBorder(x, y, w, h, 9 * u, Ui.fade(Ui.mix(0xFF1A1826, a, 0.12f + 0.16f * news), 0.92f), Ui.fade(a, 0.45f + 0.4f * news), g.hair());
        boolean busy = Updater.state() == Updater.State.FETCHING;
        g.turn(x + 16 * u, y + h / 2, busy ? (float) (System.nanoTime() / 1e9 * 200 % 360) : 0, 1 + 0.1f * news);
        g.icon(busy ? Icon.REFRESH : Icon.SPARK, x + 16 * u, y + h / 2, 13 * u, Ui.WHITE);
        g.unturn();
        g.textMid(name, x + 30 * u, y + 11.5f * u, Weight.SEMIBOLD, 1.05f * u, Ui.WHITE);
        g.textMid(says, x + 30 * u, y + 22 * u, Weight.MEDIUM, 0.88f * u, 0xFFD2D4DE);
        hits.add(new Hit(x, y, w, h, () -> mc().setScreen(new UpdateScreen(this))));
    }

    private void links(Gfx g, float x, float y, float u, double mx, double my, float dt) {
        String[] name = {Lang.t("Niebo", "Sky") + ": " + Pl.t(LivingSky.modes().get(GameMenu.get().sky())), Lang.t("Skórka", "Skin"), Lang.t("Odtwarzacz", "Music player"), "Realms", Lang.t("Język", "Language")};
        Icon[] icon = {Icon.SPARK, Icon.PERSON, Icon.NOTE, Icon.BOX, Icon.GLOBE};
        Runnable[] press = {GameMenu.get()::nextSky, () -> mc().setScreen(new SkinScreen(this)), () -> mc().setScreen(new PlayerScreen(this)), () -> mc().setScreen(new RealmsMainScreen(this)), () -> mc().setScreen(new LanguageOptionsScreen(this, mc().options, mc().getLanguageManager()))};
        for (int i = 0; i < name.length; i++) {
            float w = 16 * u + g.textWidth(name[i], Weight.MEDIUM, 0.95f * u);
            boolean over = mx >= x && mx < x + w && my >= y - 8 * u && my < y + 8 * u;
            links[i] = Ui.approach(links[i], over ? 1 : 0, 14, dt);
            int c = Ui.mix(0xC0FFFFFF, Ui.WHITE, links[i]);
            if (i == 1) g.face(doll.face(), x + 5 * u, y, 9 * u, Ui.mix(0xFFD0D0D0, Ui.WHITE, links[i])); // the player's own face leads to the skins
            else g.icon(icon[i], x + 5 * u, y, 10 * u, c);
            g.textMid(name[i], x + 14 * u, y, Weight.MEDIUM, 0.95f * u, c);
            if (links[i] > 0.02f) g.rect(x + 14 * u, y + 7 * u, (w - 16 * u) * links[i], Math.max(g.hair(), 0.8f * u), Ui.accent());
            hits.add(new Hit(x, y - 8 * u, w, 16 * u, press[i]));
            x += w + 10 * u;
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        for (Hit t : List.copyOf(hits)) if (click.x() >= t.x && click.x() < t.x + t.w && click.y() >= t.y && click.y() < t.y + t.h) {
            press(t.press);
            return true;
        }
        turning = staged() && Preview.ready() && click.x() > free();
        turned = false;
        pressX = click.x();
        pressY = click.y();
        return turning;
    }

    // the island can be turned by the mouse; a mere click makes the figure jump
    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (!turning) return false;
        if (Math.hypot(click.x() - pressX, click.y() - pressY) > 3) turned = true;
        if (turned) Preview.turn(dx, dy);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (turning && !turned) Preview.cheer();
        turning = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double across, double down) {
        if (!staged() || x < free()) return false;
        Preview.zoom(down);
        return true;
    }

    private static void press(Runnable r) {
        ClickableWidget.playClickSound(mc().getSoundManager());
        r.run();
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        int k = in.key(), n = items.size();
        if (k == GLFW.GLFW_KEY_DOWN || k == GLFW.GLFW_KEY_TAB && !in.hasShift()) key = (key + 1) % n;
        else if (k == GLFW.GLFW_KEY_UP || k == GLFW.GLFW_KEY_TAB) key = (Math.max(key, 0) + n - 1) % n;
        else if ((k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_SPACE) && key >= 0 && key < n) press(items.get(key).press);
        else if (k == GLFW.GLFW_KEY_RIGHT_SHIFT) mc().setScreen(new SettingsScreen());
        else return false;
        return true;
    }
}
