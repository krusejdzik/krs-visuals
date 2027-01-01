package pl.krs.visuals.config;

import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** Numbered sets of all effect settings, one JSON file each in config/krsvisuals-zestawy. The arrangement of the panel stays as it is. */
public final class Presets {
    public static final int SLOTS = 4;
    /** What the player had before a ready set was switched on. */
    public static final int BEFORE = 0;
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-zestawy");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").withZone(ZoneId.systemDefault());
    private static final String[] INFO = new String[SLOTS + 1];

    static { Lang.whenChanged(() -> Arrays.fill(INFO, null)); }

    private Presets() {}

    private static Path file(int slot) { return DIR.resolve("zestaw-" + slot + ".json"); }

    public static boolean exists(int slot) { return !info(slot).isEmpty(); }

    /** Number of effects that are on and the save date, or an empty string for a free slot. Cached. */
    public static String info(int slot) {
        if (INFO[slot] == null) INFO[slot] = read(slot);
        return INFO[slot];
    }

    private static String read(int slot) {
        if (!Files.exists(file(slot))) return "";
        try {
            JsonObject o = load(slot);
            return Lang.t("Włączone efekty: ", "Active effects: ") + o.get("active").getAsInt() + "  ·  " + DATE.withLocale(Lang.locale()).format(Instant.ofEpochMilli(o.get("saved").getAsLong()));
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("Unreadable preset {}", slot, e);
            return Lang.t("Nie można odczytać pliku", "Could not read the file");
        }
    }

    private static JsonObject load(int slot) throws IOException {
        return Bounded.json(Bounded.text(file(slot), 2 << 20)).getAsJsonObject();
    }

    public static void save(int slot) {
        JsonObject o = new JsonObject();
        o.addProperty("saved", System.currentTimeMillis());
        o.addProperty("active", ModuleManager.getModules().stream().filter(m -> m.isEnabled() && m.isVisible()).count());
        JsonObject modules = ConfigManager.modulesToJson();
        keepLocal(modules);
        o.add("modules", modules);
        try {
            Files.createDirectories(DIR);
            Bounded.write(file(slot), ConfigManager.GSON.toJson(o));
        } catch (IOException e) {
            KrsVisuals.LOGGER.error("Could not save preset {}", slot, e);
        }
        INFO[slot] = null;
    }

    /** A visual preset must not change the player's slot locks, update policy, performance tier or privacy choices. */
    static void keepLocal(JsonObject modules) {
        modules.remove("SlotLock");
        modules.remove("LiveMode");
        modules.remove("ServerPacks");
        modules.remove("SharedEffects");
        omit(modules, "Theme", "Panel layout", "Live preview", "Performance", "Updates");
        omit(modules, "CustomSkin", "Skins from Ely.by");
        // A key binding from a file should not launch a helper on the player's next keystroke.
        for (String name : SERVICES) {
            if (modules.has(name) && modules.get(name).isJsonObject()) modules.getAsJsonObject(name).remove("key");
        }
    }

    private static void omit(JsonObject modules, String name, String... keys) {
        if (!modules.has(name) || !modules.get(name).isJsonObject()) return;
        JsonObject module = modules.getAsJsonObject(name);
        if (!module.has("settings") || !module.get("settings").isJsonObject()) return;
        for (String key : keys) module.getAsJsonObject("settings").remove(key);
    }

    private static final List<String> SERVICES = List.of("SongText", "MusicPanel", "MusicPulse", "LiveEdit", "CustomSkin");

    /** The dialog and the load use the same snapshot, even if the preset file changes meanwhile. */
    public static final class Pending {
        private final JsonObject modules;
        private final List<String> starts = new ArrayList<>();

        Pending(JsonObject modules, Predicate<String> active, boolean onlineSkins) {
            keepLocal(modules);
            this.modules = modules;
            for (String name : SERVICES) {
                if (name.equals("CustomSkin") && !onlineSkins) continue;
                if (!modules.has(name) || !modules.get(name).isJsonObject() || active.test(name)) continue;
                var enabled = modules.getAsJsonObject(name).get("enabled");
                if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean() && enabled.getAsBoolean()) starts.add(name);
            }
        }

        public boolean music() { return starts.stream().anyMatch(name -> !name.equals("CustomSkin")); }
        public boolean lyrics() { return starts.contains("SongText"); }
        public boolean skins() { return starts.contains("CustomSkin"); }

        JsonObject approved(boolean allow) {
            if (!allow) for (String name : starts) modules.getAsJsonObject(name).remove("enabled");
            return modules;
        }

        public boolean apply(boolean allow) {
            try {
                ConfigManager.applyModules(approved(allow));
                ConfigManager.save();
                return true;
            } catch (Exception e) {
                KrsVisuals.LOGGER.error("Could not apply preset", e);
                return false;
            }
        }
    }

    public static Pending prepare(int slot) {
        try {
            return new Pending(load(slot).getAsJsonObject("modules"),
                    name -> {
                        Module module = ModuleManager.getByName(name);
                        return module == null || module.isEnabled();
                    }, Bridges.EFFECTS.onlineSkins());
        } catch (Exception e) {
            KrsVisuals.LOGGER.error("Could not load preset {}", slot, e);
            return null;
        }
    }
}
