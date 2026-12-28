package pl.krs.visuals.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.effect.Theme;
import pl.krs.visuals.gui.OptionsMenu;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.gui.SkinScreen;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.ModeSetting;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** -Dkrs.menu=true (world: the pause menu and "go back to" as well) goes through the menus outside a world and saves what they look like to run/menu/; with -Dkrs.menu.still=true it only writes the fps, which saving pictures spoils. */
public final class MenuShow {
    private static final Map<Integer, Consumer<MinecraftClient>> STEPS = new LinkedHashMap<>();
    private static int t = -1;
    private static String name = "tytul";

    private MenuShow() {}

    private static void step(int at, String name, Consumer<MinecraftClient> what) { STEPS.put(at, mc -> { MenuShow.name = name; what.accept(mc); }); }

    public static void init() {
        String what = System.getProperty("krs.menu", "");
        if (what.isEmpty() || !FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        if (what.equals("world")) { world(); return; }
        if (what.equals("join")) { join(); return; }
        if (what.equals("lang")) { languages(); return; }
        if (what.equals("options")) { options(); return; }
        if (what.equals("update")) { update(); return; }
        if (what.startsWith("stage")) { stage(what); return; }
        step(45, "aurora", mc -> sky("Aurora"));
        step(72, "mglawica", mc -> sky("Nebula"));
        step(99, "dziura", mc -> sky("Black hole"));
        step(126, "planety", mc -> sky("Planets"));
        step(153, "gwiazdozbiory", mc -> sky("Constellations"));
        step(180, "burza", mc -> sky("Storm"));
        step(207, "jedwab", mc -> { sky("Silk"); for (int i = 0; i < 3; i++) mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_DOWN, 0, 0)); });
        step(232, "serwery0", mc -> sky("Galaxy"));
        step(235, "serwery", mc -> mc.setScreen(new MultiplayerScreen(new TitleScreen())));
        step(295, "opcje", mc -> mc.setScreen(new OptionsScreen(new TitleScreen(), mc.options)));
        step(320, "obraz", mc -> OptionsMenu.open(1));
        step(340, "dzwiek", mc -> OptionsMenu.open(2));
        step(360, "sterowanie", mc -> OptionsMenu.open(3));
        step(380, "klawisze", mc -> mc.setScreen(new KeybindsScreen(mc.currentScreen, mc.options)));
        step(400, "postac", mc -> OptionsMenu.open(5));
        step(420, "jezyk", mc -> OptionsMenu.open(7));
        step(440, "paczki", mc -> { mc.setScreen(new OptionsScreen(null, mc.options)); OptionsMenu.open(8); });
        step(460, "reszta", mc -> { mc.setScreen(new OptionsScreen(null, mc.options)); OptionsMenu.open(10); });
        step(480, "swiaty", mc -> mc.setScreen(new SelectWorldScreen(new TitleScreen())));
        step(505, "panel", mc -> mc.setScreen(new SettingsScreen()));
        step(535, "skorka", mc -> mc.setScreen(new SkinScreen(new TitleScreen())));
        step(575, "uklad-ekranu", mc -> {
            for (var m : ModuleManager.getModules()) if (m instanceof pl.krs.visuals.hud.HudWidget) { m.setEnabled(true); for (var s : m.getSettings()) if (s instanceof pl.krs.visuals.setting.BoolSetting b) b.set(true); }
            mc.setScreen(new pl.krs.visuals.hud.HudEditor(new SettingsScreen()));
        });
        step(605, "", mc -> { mc.currentScreen.close(); });
        step(615, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    /** -Dkrs.menu=stage: every effect on the stage of the panel; stage:Trails,Wings only these; stage+world:... inside the last world. */
    private static void stage(String what) {
        boolean in = what.startsWith("stage+world");
        String[] only = what.contains(":") ? what.substring(what.indexOf(':') + 1).split(",") : ModuleManager.getModules().stream().map(Module::getName).toArray(String[]::new);
        int at = 45, each = Integer.getInteger("krs.menu.each", 60);
        if (in) {
            step(45, "", mc -> { mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_DOWN, 0, 0)); mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_ENTER, 0, 0)); });
            at = 220;
        }
        for (String n : only) {
            step(at, "e-" + n, mc -> { SettingsScreen.openForTest(null, n); });
            at += each;
        }
        if (Boolean.getBoolean("krs.menu.mouse")) {
            // the same way a hand does it: press beside the panel, drag, wheel, then switch the preview off and close
            Click press = new Click(120, 120, new MouseInput(0, 0));
            step(at, "mysz", mc -> mc.currentScreen.mouseClicked(press, false));
            for (int i = 1; i <= 20; i++) { int k = i; step(at + i, "mysz", mc -> { mc.currentScreen.mouseDragged(new Click(120 + k * 8, 120 + k, new MouseInput(0, 0)), 8, 1); if (k % 4 == 0) mc.currentScreen.mouseScrolled(150, 120, 0, 1); }); }
            step(at + 40, "bez", mc -> { mc.currentScreen.mouseReleased(press); Theme.togglePreview(); });
            step(at + 60, "zamkniete", mc -> { Theme.togglePreview(); mc.currentScreen.close(); });
            // every arrangement right after another one, with an effect open and closed: this once broke the columns
            int k = 0;
            for (String look : new String[]{"Columns", "Side", "Window", "Two panels", "Columns"}) for (String n : new String[]{"Trails", null, "Rain"}) {
                step(at + 65 + k++ * 6, "uklad", mc -> { Theme.togglePreview(); SettingsScreen.openForTest(null, n); });
                step(at + 65 + k++ * 6, "uklad", mc -> { for (int i = 0; i < 4 && !Theme.panelLayout().equals(look); i++) Theme.nextPanelLayout(); if (Theme.preview()) Theme.togglePreview(); });
            }
            at += 70 + k * 6;
            // a double click on a row in the columns: opened and closed before it has finished opening
            step(at, "dwuklik", mc -> toggle(mc, "Trails"));
            step(at + 2, "dwuklik", mc -> toggle(mc, "Trails"));
            at += 30;
        }
        step(at, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    /** -Dkrs.menu=update: a new version on the start screen, in its window and in every arrangement of the panel. */
    private static void update() {
        var states = pl.krs.visuals.update.Updater.State.values();
        if (Boolean.getBoolean("krs.menu.small")) step(20, "", mc -> { mc.getWindow().setWindowedSize(854, 480); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged(); });
        step(30, "", mc -> { pl.krs.visuals.util.Lang.choose(true); ModuleManager.getByName("GameMenu").setEnabled(true); });
        int at = 45;
        for (var s : states) {
            step(at, "", mc -> { pl.krs.visuals.update.Updater.pretend(s, s == states[0] ? "" : "1.1.0", s == states[0] ? "" : "### Dodane\n- Dwa pojazdy: rower i sanki.", 0.62f); mc.setScreen(new TitleScreen()); });
            step(at + 40, "n-karta-" + s, mc -> {});
            step(at + 41, "", mc -> {});
            step(at + 44, "", mc -> mc.setScreen(new pl.krs.visuals.gui.UpdateScreen(mc.currentScreen)));
            step(at + 64, "n-okno-" + s, mc -> {});
            step(at + 65, "", mc -> {});
            at += 70;
        }
        for (String look : new String[]{"Two panels", "Columns", "Side", "Window"}) {
            step(at, "", mc -> {
                pl.krs.visuals.update.Updater.pretend(pl.krs.visuals.update.Updater.State.FOUND, "1.1.0", "", 0);
                for (int i = 0; i < 4 && !Theme.panelLayout().equals(look); i++) Theme.nextPanelLayout();
                mc.setScreen(new SettingsScreen());
            });
            step(at + 40, "n-panel-" + look, mc -> {});
            step(at + 41, "", mc -> {});
            at += 45;
        }
        step(at, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    /** Every screen of ours in English and then, without opening it again, in Polish; -Dkrs.menu.small=true in a low window. */
    private static void languages() {
        Map<String, Consumer<MinecraftClient>> all = new LinkedHashMap<>();
        all.put("tytul", mc -> mc.setScreen(new TitleScreen()));
        for (var s : pl.krs.visuals.update.Updater.State.values()) if (s != pl.krs.visuals.update.Updater.State.NONE) all.put("wersja-" + s, mc -> {
            pl.krs.visuals.update.Updater.pretend(s, "1.1.0", "### Dodane\n- **Nowe skrzydła:** trzy pary z papieru, z ruchomymi piórami, które składają się przy wsiadaniu do pojazdu.\n- Dwa pojazdy: rower i sanki.\n\n### Poprawione\n- Śnieg nie znika przy krawędzi chunka.", 0.62f);
            mc.setScreen(s.ordinal() % 4 == 0 ? new TitleScreen() : new pl.krs.visuals.gui.UpdateScreen(new TitleScreen()));
        });
        all.put("serwery", mc -> mc.setScreen(new MultiplayerScreen(new TitleScreen())));
        all.put("swiaty", mc -> mc.setScreen(new SelectWorldScreen(new TitleScreen())));
        all.put("opcje", mc -> mc.setScreen(new OptionsScreen(new TitleScreen(), mc.options)));
        all.put("obraz", mc -> OptionsMenu.open(1));
        for (String look : new String[]{"Window", "Columns", "Side", "Two panels"}) all.put("panel-" + look, mc -> { for (int i = 0; i < 4 && !Theme.panelLayout().equals(look); i++) Theme.nextPanelLayout(); mc.setScreen(new SettingsScreen()); });
        for (String n : new String[]{"SongText", "Ride", "Crosshair", "Companion", "LivingSky", "Fatality"}) all.put("e-" + n, mc -> SettingsScreen.openForTest(null, n));
        all.put("skorka", mc -> mc.setScreen(new SkinScreen(new TitleScreen())));
        all.put("celowniki", mc -> mc.setScreen(new pl.krs.visuals.gui.CrosshairScreen(new TitleScreen())));
        all.put("odtwarzacz", mc -> mc.setScreen(new pl.krs.visuals.gui.PlayerScreen(new TitleScreen())));
        all.put("emotki", mc -> mc.setScreen(new pl.krs.visuals.gui.EmoteScreen(new TitleScreen())));
        all.put("uklad", mc -> mc.setScreen(new pl.krs.visuals.hud.HudEditor(new TitleScreen())));
        if (Boolean.getBoolean("krs.menu.small")) step(20, "", mc -> { mc.getWindow().setWindowedSize(854, 480); mc.options.getGuiScale().setValue(2); mc.onResolutionChanged(); });
        int at = 45;
        for (var e : all.entrySet()) {
            step(at, "", mc -> { pl.krs.visuals.util.Lang.choose(false); e.getValue().accept(mc); });
            step(at + 28, "l-" + e.getKey() + "-en", mc -> {});
            step(at + 29, "", mc -> pl.krs.visuals.util.Lang.choose(true));
            step(at + 36, "l-" + e.getKey() + "-pl", mc -> {});
            step(at + 37, "", mc -> {});
            at += 40;
        }
        step(at, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    // ------------------------------------------------------------------ do the options stay the way they were set

    private static net.minecraft.client.gui.widget.ClickableWidget find(net.minecraft.client.gui.ParentElement p, String text) {
        for (var e : p.children()) {
            if (e instanceof net.minecraft.client.gui.widget.ClickableWidget w && !(e instanceof net.minecraft.client.gui.ParentElement) && w.getMessage().getString().contains(text)) return w;
            if (e instanceof net.minecraft.client.gui.ParentElement q) { var w = find(q, text); if (w != null) return w; }
        }
        return null;
    }

    /** Clicks a widget of the open screen, a slider at the given part of its width. */
    private static void press(MinecraftClient mc, String key, double part) {
        var w = find(mc.currentScreen, Text.translatable(key).getString());
        if (w == null) { KrsVisuals.LOGGER.error("KRS OPCJE BŁĄD: nie ma {} na {}", key, mc.currentScreen.getClass().getSimpleName()); return; }
        Click c = new Click(w.getX() + 4 + part * (w.getWidth() - 8), w.getY() + w.getHeight() / 2.0, new MouseInput(0, 0));
        w.mouseClicked(c, false);
        w.mouseReleased(c);
    }

    private static void same(String what, Object is, Object should) { KrsVisuals.LOGGER.info("KRS OPCJE {}: {} ({}, ma być {})", is.equals(should) ? "OK" : "BŁĄD", what, is, should); }

    /** -Dkrs.menu=options (the log says OK or BŁĄD): sets things in one part of the options, goes back the way a player does and looks whether they stayed. */
    private static void options() {
        var master = net.minecraft.sound.SoundCategory.MASTER;
        double[] set = new double[1];
        Object[] far = new Object[2];
        step(45, "", mc -> { GameMenu.get().setEnabled(true); GameMenu.get().getSettings().stream().filter(x -> x.getName().equals("Menu in Polish")).forEach(x -> ((pl.krs.visuals.setting.BoolSetting) x).set(false)); far[0] = mc.options.getViewDistance().getValue(); mc.options.getSoundVolumeOption(master).setValue(1.0); mc.options.getSprintToggled().setValue(false); mc.setScreen(new OptionsScreen(new TitleScreen(), mc.options)); });
        step(50, "", mc -> same("nasz pierwszy ekran opcji", mc.currentScreen instanceof OptionsMenu, true));
        // the way from the report: Sound, quieter, Done, back
        step(55, "", mc -> OptionsMenu.open(2));
        step(65, "o-dzwiek", mc -> { press(mc, "soundCategory.master", 0.3); set[0] = mc.options.getSoundVolumeOption(master).getValue(); same("suwak ściszył", set[0] < 0.4, true); });
        step(75, "o-wrocil", mc -> press(mc, "gui.done", 0.5));
        step(85, "", mc -> { same("po Gotowe widać pierwszy ekran opcji", mc.currentScreen instanceof OptionsMenu, true); same("głośność po Gotowe", mc.options.getSoundVolumeOption(master).getValue(), set[0]); mc.currentScreen.close(); });
        step(95, "", mc -> same("głośność po wyjściu z opcji", mc.options.getSoundVolumeOption(master).getValue(), set[0]));
        // by the column, a switch as well
        step(100, "", mc -> { mc.setScreen(new OptionsScreen(new TitleScreen(), mc.options)); OptionsMenu.open(2); });
        step(110, "", mc -> { press(mc, "soundCategory.master", 0.6); set[0] = mc.options.getSoundVolumeOption(master).getValue(); OptionsMenu.open(3); mc.options.getSprintToggled().setValue(true); });
        step(120, "", mc -> OptionsMenu.open(0));
        step(130, "o-kolumna", mc -> {
            same("suwak pokazuje nową głośność", find(mc.currentScreen, Text.translatable("soundCategory.master").getString()).getMessage().getString().contains(Math.round(set[0] * 100) + "%"), true);
            same("przełącznik pokazuje nową wartość", find(mc.currentScreen, Text.translatable("key.sprint").getString()).getMessage().getString().contains(Text.translatable("options.key.toggle").getString()), true);
            // a slider that waits a moment before it is applied, left at once
            press(mc, "options.renderDistance", 0.1);
            OptionsMenu.open(2);
            far[1] = mc.options.getViewDistance().getValue();
            same("zasięg zmieniony tuż przed wyjściem", far[1].equals(far[0]), false);
        });
        step(140, "", mc -> { OptionsMenu.open(0); });
        step(150, "", mc -> { mc.currentScreen.close(); same("zasięg został", mc.options.getViewDistance().getValue(), far[1]); same("głośność została", mc.options.getSoundVolumeOption(master).getValue(), set[0]); });
        step(155, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    private static void sky(String s) { GameMenu.get().getSettings().stream().filter(x -> x instanceof ModeSetting && x.getName().equals("Menu sky")).forEach(x -> ((ModeSetting) x).set(s)); }

    /** Expects the last game in the config, as the button "Kontynuuj" does. */
    private static void world() {
        step(60, "kontynuuj", mc -> { mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_DOWN, 0, 0)); mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_ENTER, 0, 0)); });
        step(200, "pauza", mc -> mc.setScreen(new GameMenuScreen(true)));
        step(215, "w-opcje", mc -> mc.setScreen(new OptionsScreen(new GameMenuScreen(true), mc.options)));
        step(230, "w-obraz", mc -> OptionsMenu.open(1));
        step(245, "w-skorka", mc -> mc.setScreen(new SkinScreen(null)));
        step(260, "w-plecak", mc -> mc.setScreen(new InventoryScreen(mc.player)));
        step(275, "w-stare", mc -> { GameMenu.get().setEnabled(false); mc.setScreen(new OptionsScreen(new GameMenuScreen(true), mc.options)); });
        step(290, "wyjscie", mc -> { GameMenu.get().setEnabled(true); mc.world.disconnect(Text.literal("KRS")); mc.disconnectWithProgressScreen(); mc.setScreen(new TitleScreen()); });
        step(340, "nowy-swiat", mc -> CreateWorldScreen.show(mc, () -> mc.setScreen(new TitleScreen())));
        step(380, "dodaj", mc -> mc.setScreen(new AddServerScreen(new TitleScreen(), Text.translatable("manageServer.add.title"), b -> {}, new ServerInfo("", "", ServerInfo.ServerType.OTHER))));
        step(395, "ostrzezenie", mc -> mc.setScreen(new MultiplayerWarningScreen(new TitleScreen())));
        step(410, "wylaczone", mc -> { GameMenu.get().setEnabled(false); mc.setScreen(new TitleScreen()); });
        step(440, "", mc -> { GameMenu.get().setEnabled(true); mc.scheduleStop(); });
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    /** The list of servers used by a mouse and a server that never lets anybody in, so the flight can be watched. */
    private static void join() {
        step(40, "serwery", mc -> mc.setScreen(new MultiplayerScreen(new TitleScreen())));
        for (int i = 0; i < 4; i++) { int key = i < 2 ? GLFW.GLFW_KEY_DOWN : GLFW.GLFW_KEY_UP; step(75 + i * 22, "serwery", mc -> mc.currentScreen.keyPressed(new KeyInput(key, 0, 0))); }
        step(165, "dolacz", mc -> mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_ENTER, 0, 0)));
        step(265, "", MinecraftClient::scheduleStop);
        ClientTickEvents.END_CLIENT_TICK.register(MenuShow::tick);
    }

    private static void toggle(MinecraftClient mc, String name) {
        try {
            var m = SettingsScreen.class.getDeclaredMethod("toggleExpand", pl.krs.visuals.module.Module.class);
            m.setAccessible(true);
            m.invoke(mc.currentScreen, pl.krs.visuals.module.ModuleManager.getByName(name));
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static void tick(MinecraftClient mc) {
        if (mc.getOverlay() != null || mc.currentScreen == null && t < 0 || t > 60 && t < 199 && mc.world == null && System.getProperty("krs.menu").contains("world") && t > 64) return;
        t++;
        var s = STEPS.get(t);
        if (s != null) s.accept(mc);
        if (t % 20 == 10) KrsVisuals.LOGGER.info("KRS MENU {} {} {} fps", name, mc.currentScreen == null ? "-" : mc.currentScreen.getClass().getSimpleName(), mc.getCurrentFps());
        File dir = new File(mc.runDirectory, "menu/" + name);
        dir.mkdirs();
        int n = t;
        if (!name.isEmpty() && !Boolean.getBoolean("krs.menu.still")) ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> Util.getIoWorkerExecutor().execute(() -> {
            try (img) { img.writeTo(new File(dir, String.format("%03d.png", n))); } catch (Exception e) { KrsVisuals.LOGGER.error("menu", e); }
        }));
    }
}
