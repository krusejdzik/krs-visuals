package pl.krs.visuals.effect;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.util.WorldSavePath;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.OptionsMenu;
import pl.krs.visuals.gui.ServersMenu;
import pl.krs.visuals.gui.TitleMenu;
import pl.krs.visuals.gui.WorldsMenu;
import pl.krs.visuals.mixin.OptionsParentAccessor;
import pl.krs.visuals.mixin.ServersParentAccessor;
import pl.krs.visuals.mixin.WorldsParentAccessor;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.TextSetting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** The game's own menus in the style of the pack: start screen, servers, options, and the look of buttons everywhere else. */
public class GameMenu extends Module {
    /** Where the player was last time; kind is "server" or "world". */
    public record Last(String kind, String id, String name) {}

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-menu.properties");

    private final ModeSetting sky = add(new ModeSetting("Menu sky", "As in world", "As in world", "Random", "Galaxy", "Aurora", "Nebula", "Black hole", "Planets", "Constellations", "Storm", "Silk"));
    private final int chance = (int) (Math.random() * 8);
    private final NumberSetting speed = add(new NumberSetting("Speed", 1, 0, 4, 0.1));
    private final ModeSetting detail = add(new ModeSetting("Sky quality", "High", "Low", "Medium", "High"));
    private final BoolSetting start = add(new BoolSetting("New start screen", true));
    private final BoolSetting servers = add(new BoolSetting("New server list", true));
    private final BoolSetting worlds = add(new BoolSetting("New world list", true));
    private final BoolSetting options = add(new BoolSetting("New options", true));
    private final ModeSetting figure = add(new ModeSetting("Start screen figure", "Island", "Island", "Simple", "None"));
    private final BoolSetting shifts = add(new BoolSetting("Menu transitions", true));
    private final BoolSetting buttons = add(new BoolSetting("New look of buttons", true));
    private final BoolSetting join = add(new BoolSetting("Joining animation", true));
    private final BoolSetting polish = add(new BoolSetting("Menu in Polish", true));
    private final TextSetting order = add(new TextSetting("Server order", "own", 10));
    private static Last last;

    public GameMenu() {
        super("GameMenu", "Start screen, servers and options in the style of the pack.", Category.SCREEN);
        setEnabled(true);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            var server = client.getCurrentServerEntry();
            if (server != null) remember(new Last("server", server.address, server.name));
            else if (client.getServer() != null) {
                Path folder = client.getServer().getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
                remember(new Last("world", folder.getFileName().toString(), client.getServer().getSaveProperties().getLevelName()));
            }
        });
    }

    public static GameMenu get() { return ModuleManager.get(GameMenu.class); }
    private static boolean on() { GameMenu m = get(); return m != null && m.isEnabled(); }
    public static boolean buttons() { return on() && get().buttons.isOn(); }
    public static boolean polish() { return on() && get().polish.isOn(); }
    /** The sky is shown on every screen outside a world. */
    public static boolean landscape() { return on() && mc.world == null; }
    public static boolean join() { return on() && get().join.isOn(); }
    public static boolean shifts() { return on() && get().shifts.isOn(); }
    /** The figure on the start screen: on its island with all effects, alone, or none. */
    public static boolean island() { return get() != null && get().figure.is("Island"); }
    public static boolean figure() { return get() != null && !get().figure.is("None"); }
    /** How the servers are sorted: own, players, ping. */
    public static String order() { return get() == null ? "own" : get().order.get(); }
    public static void order(String s) { if (get() != null) get().order.set(s); }
    public static boolean rail() { return on() && get().options.isOn(); }

    public double speed() { return speed.get(); }
    public int detail() { return detail.is("Low") ? 720 : detail.is("High") ? 4320 : 1080; }

    /** Number of the sky shown now, in the order of the module "Living sky". */
    public int sky() {
        if (sky.is("As in world")) return LivingSky.mode();
        if (sky.is("Random")) return chance;
        return Math.max(0, LivingSky.modes().indexOf(sky.get()));
    }

    /** The button on the start screen. */
    public void nextSky() { sky.set(LivingSky.modes().get((sky() + 1) % LivingSky.modes().size())); }

    /** Puts our screens in the place of the game's; everything else passes unchanged. */
    public static Screen swap(Screen s) {
        if (s == null) return null;
        GameMenu m = get();
        boolean on = on();
        if (s.getClass() == TitleScreen.class && on && m.start.isOn()) return new TitleMenu();
        if (s instanceof TitleMenu && !(on && m.start.isOn())) return new TitleScreen();
        if (s.getClass() == MultiplayerScreen.class && on && m.servers.isOn()) return new ServersMenu(((ServersParentAccessor) s).krs$parent());
        if (s.getClass() == SelectWorldScreen.class && on && m.worlds.isOn()) return new WorldsMenu(((WorldsParentAccessor) s).krs$parent());
        if (s.getClass() == OptionsScreen.class && on && m.options.isOn() && !OptionsMenu.wantsOld() && OptionsMenu.fits()) return new OptionsMenu(((OptionsParentAccessor) s).krs$parent());
        return s;
    }

    // ------------------------------------------------------------------ the last game

    private static void remember(Last l) {
        last = l;
        Properties p = new Properties();
        p.setProperty("kind", l.kind);
        p.setProperty("id", l.id);
        p.setProperty("name", l.name);
        try (var out = Files.newBufferedWriter(FILE)) { p.store(out, null); } catch (IOException e) { KrsVisuals.LOGGER.warn("KRS menu: {}", e.toString()); }
    }

    /** Null when there is nothing to go back to. */
    public static Last last() {
        if (last == null && Files.exists(FILE)) {
            Properties p = new Properties();
            try (var in = Files.newBufferedReader(FILE)) { p.load(in); } catch (IOException | RuntimeException e) { return null; }
            last = new Last(p.getProperty("kind", ""), p.getProperty("id", ""), p.getProperty("name", ""));
        }
        if (last == null || last.id.isEmpty()) return null;
        return last.kind.equals("world") && !mc.getLevelStorage().levelExists(last.id) ? null : last;
    }
}
