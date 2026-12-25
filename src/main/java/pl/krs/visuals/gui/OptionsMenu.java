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
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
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

    private static final int RAIL = 138, ROW = 25;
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
        body.addAll(new SimpleOption<?>[]{o.getViewDistance(), o.getMaxFps(), o.getGuiScale(), o.getGamma(), o.getFullscreen(), o.getEnableVsync(), o.getMouseSensitivity(), o.getSoundVolumeOption(SoundCategory.MASTER),
                o.getSoundVolumeOption(SoundCategory.MUSIC), o.getSoundVolumeOption(SoundCategory.HOSTILE), o.getSprintToggled(), o.getSneakToggled(), o.getBobView(), o.getFovEffectScale(), o.getChatScale(), o.getMenuBackgroundBlurriness()});
    }

    // ------------------------------------------------------------------ the column

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, s, w, h) -> {
            if (!(s instanceof GameOptionsScreen)) return;
            ScreenEvents.afterRender(s).register((screen, c, mx, my, delta) -> { if (wide(screen)) rail(screen, c, mx, my); });
            ScreenMouseEvents.allowMouseClick(s).register((screen, click) -> !(wide(screen) && click.x() < RAIL && click(screen, click.y())));
        });
    }

    private static boolean wide(Screen s) { return s instanceof GameOptionsScreen && s.width >= RAIL + 330 && GameMenu.rail(); }

    /** Moves the content of the screen to the right of the column; the game puts it back in the middle whenever the window changes. */
    static void arrange(Screen s) {
        if (!wide(s)) return;
        boolean moved = false;
        for (var e : s.children()) if (e instanceof EntryListWidget<?> l && l.getX() < RAIL) {
            l.position(s.width - RAIL, l.getHeight(), RAIL, l.getY());
            moved = true;
        }
        if (moved) for (var e : s.children()) if (e instanceof ClickableWidget w && !(e instanceof EntryListWidget<?>)) w.setX(w.getX() + RAIL / 2);
    }

    private static float top(Screen s) { return Math.max(40, (s.height - PARTS.size() * ROW) * 0.32f); }

    private static void rail(Screen s, DrawContext c, double mx, double my) {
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
        g.textMid(Lang.t("Opcje", "Options"), 16, top - 20, Weight.SEMIBOLD, 1.5f, Ui.TEXT);
        // one light slides to the part that is open
        int at = -1;
        for (int i = 0; i < PARTS.size(); i++) if (PARTS.get(i).screens.contains(s.getClass())) at = i;
        if (at >= 0) {
            float to = top + at * ROW;
            mark = mark < 0 || in < 0.1f ? to : Ui.approach(mark, to, 15, dt);
            g.glow(24, mark + ROW / 2f, 90, 22, Ui.fade(Ui.accent(), 0.30f));
            g.rrect(7, mark + 1, RAIL - 14, ROW - 2, 7, Ui.fade(Ui.accent(), 0.30f));
            g.rrect(7, mark + 6, 2.5f, ROW - 12, 1.25f, Ui.accent());
        }
        for (int i = 0; i <= PARTS.size(); i++) {
            boolean back = i == PARTS.size(), on = !back && PARTS.get(i).screens.contains(s.getClass());
            float y = back ? s.height - ROW - 10 : top + i * ROW;
            boolean over = mx >= 0 && mx < RAIL && my >= y && my < y + ROW;
            float k = hover[i] = Ui.approach(hover[i], on ? 1 : over ? 0.55f : 0, 16, dt);
            if (k > 0.01f && !on) g.rrect(7, y + 1, RAIL - 14, ROW - 2, 7, Ui.fade(Ui.RAISED, 0.7f * k));
            int ink = Ui.mix(Ui.TEXT2, Ui.WHITE, k);
            g.icon(back ? Icon.BACK : PARTS.get(i).icon, 22 + 2 * k, y + ROW / 2f, 13, on ? Ui.mix(Ui.accent(), Ui.WHITE, 0.35f) : ink);
            g.textMid(back ? Lang.t("Wróć", "Back") : PARTS.get(i).name(), 36 + 2 * k, y + ROW / 2f, Weight.MEDIUM, 1.05f, ink);
        }
        g.end();
        c.getMatrices().popMatrix();
    }

    private static boolean click(Screen s, double y) {
        // while a key is being chosen, the click is the key
        if (s instanceof KeybindsScreen k && k.selectedKeyBinding != null) return false;
        if (y >= s.height - ROW - 10) { press(); s.close(); return true; }
        int i = (int) Math.floor((y - top(s)) / ROW);
        if (i < 0 || i >= PARTS.size() || i == 0 && s instanceof OptionsMenu) return true;
        press();
        if (home == null) home = new OptionsMenu(null);
        Screen base = home;
        if (!(s instanceof OptionsMenu)) s.close(); // lets the screen apply what was changed
        Screen next = PARTS.get(i).open.apply(base);
        wantsOld = next instanceof OptionsScreen;
        mc.setScreen(next);
        wantsOld = false;
        return true;
    }

    private static void press() { ClickableWidget.playClickSound(mc.getSoundManager()); }

    /** For the showcase. */
    public static void open(int part) { click(mc.currentScreen, top(mc.currentScreen) + ROW * (part + 0.5)); }
}
