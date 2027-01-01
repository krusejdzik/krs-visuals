package pl.krs.visuals.gui;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.*;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.screen.GameMenu;
import pl.krs.visuals.util.Lang;

import java.util.List;
import java.util.function.Function;

/**
 * The options: first the ones people change most, and on every options screen of the game a column on the left that leads to the others.
 * The screens themselves stay the game's own, so nothing they can do is lost.
 */
public class OptionsMenu extends GameOptionsScreen {
    /** One part of the column: its name in both languages and where it leads. */
    private record Part(String pl, String en, Icon icon, Function<Screen, Screen> open, List<Class<?>> screens) {
        Part(String pl, String en, Icon icon, Function<Screen, Screen> open, Class<?>... screens) { this(pl, en, icon, open, List.of(screens)); }
        String name() { return Lang.t(pl, en); }
    }

    /** Width of the column: full, a little narrower, or icons alone where the options need the room; below LEAST the game's own screens stay. */
    private static final int WIDE = 138, NARROW = 112, ICONS = 32, LEAST = ICONS + 326;
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final List<Part> PARTS = List.of(
            new Part("Najważniejsze", "Essentials", Icon.SPARK, home -> home, OptionsMenu.class),
            new Part("Obraz", "Video", Icon.MONITOR, home -> new VideoOptionsScreen(home, mc, mc.options), VideoOptionsScreen.class),
            new Part("Dźwięk", "Sound", Icon.VOLUME, home -> new SoundOptionsScreen(home, mc.options), SoundOptionsScreen.class),
            new Part("Sterowanie", "Controls", Icon.KEYBOARD, home -> new ControlsOptionsScreen(home, mc.options), ControlsOptionsScreen.class, MouseOptionsScreen.class, KeybindsScreen.class),
            new Part("Czat", "Chat", Icon.CHAT, home -> new ChatOptionsScreen(home, mc.options), ChatOptionsScreen.class),
            new Part("Postać", "Skin", Icon.PERSON, home -> new SkinOptionsScreen(home, mc.options), SkinOptionsScreen.class),
            new Part("Dostępność", "Accessibility", Icon.EYE, home -> new AccessibilityOptionsScreen(home, mc.options), AccessibilityOptionsScreen.class),
            new Part("Język", "Language", Icon.GLOBE, home -> new LanguageOptionsScreen(home, mc.options, mc.getLanguageManager()), LanguageOptionsScreen.class),
            new Part("Paczki zasobów", "Resource packs", Icon.BOX, home -> new PackScreen(mc.getResourcePackManager(), m -> { mc.options.refreshResourcePacks(m); mc.setScreen(home); }, mc.getResourcePackDir(), Text.translatable("resourcePack.title"))),
            new Part("KRS Visuals", "KRS Visuals", Icon.LAYERS, home -> new SettingsScreen()),
            new Part("Reszta opcji", "More options", Icon.GEAR, home -> new OptionsScreen(home, mc.options)));

    private SimpleOption<?>[] shown = {};
    private static OptionsMenu home;
    private static boolean wantsOld;
    private static final float[] hover = new float[PARTS.size() + 1];
    private static long last = System.nanoTime();
    private static float mark = -1, in;

    public OptionsMenu(Screen parent) {
        super(parent, mc.options, Text.translatable("options.title"));
        home = this;
    }

    /** True while the game's own first screen is asked for; it still holds the rare things: online, telemetry, credits. */
    public static boolean wantsOld() { return wantsOld; }

    @Override
    protected void addOptions() {
        GameOptions o = gameOptions;
        if (mc.world != null && mc.isIntegratedServerRunning() && !mc.world.getLevelProperties().isHardcore() && !mc.world.getLevelProperties().isDifficultyLocked())
            body.addWidgetEntry(OptionsScreen.createDifficultyButtonWidget(0, 0, "options.difficulty", mc), null);
        body.addSingleOptionEntry(o.getFov());
        body.addAll(shown = new SimpleOption<?>[]{o.getViewDistance(), o.getMaxFps(), o.getGuiScale(), o.getGamma(), o.getFullscreen(), o.getEnableVsync(), o.getMouseSensitivity(), o.getSoundVolumeOption(SoundCategory.MASTER),
                o.getSoundVolumeOption(SoundCategory.MUSIC), o.getSoundVolumeOption(SoundCategory.HOSTILE), o.getSprintToggled(), o.getSneakToggled(), o.getBobView(), o.getFovEffectScale(), o.getChatScale(), o.getMenuBackgroundBlurriness()});
    }

    /**
     * This screen is kept while the others are open and the game writes down whatever its sliders show when it closes,
     * so they have to show what was set in the meantime; otherwise the old values come back.
     */
    @Override
    public void onDisplayed() {
        super.onDisplayed();
        if (body != null) { body.update(gameOptions.getFov()); for (SimpleOption<?> o : shown) body.update(o); }
    }

    // ------------------------------------------------------------------ the column

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, s, w, h) -> {
            if (!(s instanceof GameOptionsScreen)) return;
            ScreenEvents.afterRender(s).register((screen, c, mx, my, delta) -> { if (wide(screen)) rail(screen, c, mx, my); });
            ScreenMouseEvents.allowMouseClick(s).register((screen, click) -> !(wide(screen) && click.x() < column(screen) && click(screen, click.y())));
        });
    }

    private static boolean wide(Screen s) { return column(s) > 0; }

    /** How much of the screen the column takes, 0 without it. */
    public static int column(Screen s) {
        if (!(s instanceof GameOptionsScreen) || s.width < LEAST || !GameMenu.rail()) return 0;
        return s.width >= WIDE + 368 ? WIDE : s.width >= NARROW + 368 ? NARROW : ICONS;
    }

    /** Whether the column fits at all; without it our first screen would lead nowhere. */
    public static boolean fits() { return mc.getWindow().getScaledWidth() >= LEAST && GameMenu.rail(); }

    /** Height of one row: all of them and the way back always fit under each other. */
    private static float row(Screen s) { return Math.min(25, (s.height - 50f) / (PARTS.size() + 1)); }

    /** Moves the content of the screen to the right of the column; the game puts it back in the middle whenever the window changes. */
    static void arrange(Screen s) {
        int rail = column(s);
        if (rail == 0) return;
        boolean moved = false;
        for (var e : s.children()) if (e instanceof EntryListWidget<?> l && l.getX() < rail) {
            l.position(s.width - rail, l.getHeight(), rail, l.getY());
            moved = true;
        }
        if (moved) for (var e : s.children()) if (e instanceof ClickableWidget w && !(e instanceof EntryListWidget<?>)) w.setX(w.getX() + rail / 2);
    }

    private static float top(Screen s) { return Math.max(40, (s.height - PARTS.size() * row(s)) * 0.32f); }

    private static void rail(Screen s, DrawContext c, double mx, double my) {
        final int RAIL = column(s);
        final float ROW = row(s);
        boolean icons = RAIL == ICONS;
        float left = icons ? 16 : RAIL == NARROW ? 18 : 22, text = left + 14;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f), top = top(s);
        // the column comes in once and stays while the screens beside it change
        in = now - last > 300_000_000L ? 0 : Ui.approach(in, 1, 9, dt);
        last = now;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(-(1 - in) * RAIL, 0);
        Gfx g = new Gfx(c, mc.textRenderer);
        g.begin();
        g.rect(0, 0, RAIL, s.height, 0xD8121319);
        g.vline(RAIL - g.hair(), 0, s.height, 0x2EFFFFFF);
        if (!icons) g.textMid(Lang.t("Opcje", "Options"), left - 6, top - 20, Weight.SEMIBOLD, 1.5f, Ui.TEXT);
        float edge = icons ? 4 : 7;
        // one light slides to the part that is open
        int at = -1;
        for (int i = 0; i < PARTS.size(); i++) if (PARTS.get(i).screens.contains(s.getClass())) at = i;
        if (at >= 0) {
            float to = top + at * ROW;
            mark = mark < 0 || in < 0.1f ? to : Ui.approach(mark, to, 15, dt);
            g.glow(icons ? left : 24, mark + ROW / 2f, icons ? 26 : 90, 22, Ui.fade(Ui.accent(), 0.30f));
            g.rrect(edge, mark + 1, RAIL - 2 * edge, ROW - 2, 7, Ui.fade(Ui.accent(), 0.30f));
            g.rrect(edge, mark + 6, 2.5f, ROW - 12, 1.25f, Ui.accent());
        }
        for (int i = 0; i <= PARTS.size(); i++) {
            boolean back = i == PARTS.size(), on = !back && PARTS.get(i).screens.contains(s.getClass());
            float y = back ? s.height - ROW - 10 : top + i * ROW;
            boolean over = mx >= 0 && mx < RAIL && my >= y && my < y + ROW;
            float k = hover[i] = Ui.approach(hover[i], on ? 1 : over ? 0.55f : 0, 16, dt);
            if (k > 0.01f && !on) g.rrect(edge, y + 1, RAIL - 2 * edge, ROW - 2, 7, Ui.fade(Ui.RAISED, 0.7f * k));
            int ink = Ui.mix(Ui.TEXT2, Ui.WHITE, k);
            g.icon(back ? Icon.BACK : PARTS.get(i).icon, icons ? left : left + 2 * k, y + ROW / 2f, 13, on ? Ui.mix(Ui.accent(), Ui.WHITE, 0.35f) : ink);
            String name = back ? Lang.t("Wróć", "Back") : PARTS.get(i).name();
            if (!icons) g.textMid(name, text + 2 * k, y + ROW / 2f, Weight.MEDIUM, RAIL == NARROW ? 1 : 1.05f, ink);
            else if (over) {
                // the name comes out beside the icon
                float w = g.textWidth(name, Weight.MEDIUM, 1) + 16;
                g.rrect(RAIL + 4, y, w, ROW, 6, 0xF0121319);
                g.textMid(name, RAIL + 12, y + ROW / 2f, Weight.MEDIUM, 1, Ui.TEXT);
            }
        }
        g.end();
        c.getMatrices().popMatrix();
    }

    private static boolean click(Screen s, double y) {
        // while a key is being chosen, the click is the key
        if (s instanceof KeybindsScreen k && k.selectedKeyBinding != null) return false;
        float row = row(s);
        if (y >= s.height - row - 10) { press(); s.close(); return true; }
        int i = (int) Math.floor((y - top(s)) / row);
        if (i < 0 || i >= PARTS.size() || i == 0 && s instanceof OptionsMenu) return true;
        press();
        if (home == null) home = new OptionsMenu(null);
        Screen base = home;
        // lets the screen apply what was changed
        if (s instanceof OptionsMenu o) o.body.applyAllPendingValues();
        else s.close();
        Screen next = PARTS.get(i).open.apply(base);
        wantsOld = next instanceof OptionsScreen;
        mc.setScreen(next);
        wantsOld = false;
        return true;
    }

    private static void press() { ClickableWidget.playClickSound(mc.getSoundManager()); }

    /** For the showcase. */
    public static void open(int part) { click(mc.currentScreen, top(mc.currentScreen) + row(mc.currentScreen) * (part + 0.5)); }
}
