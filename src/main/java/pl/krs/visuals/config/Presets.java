package pl.krs.visuals.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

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
        return JsonParser.parseString(Files.readString(file(slot), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    public static void save(int slot) {
        JsonObject o = new JsonObject();
        o.addProperty("saved", System.currentTimeMillis());
        o.addProperty("active", pl.krs.visuals.module.ModuleManager.getModules().stream().filter(m -> m.isEnabled() && m.isVisible()).count());
        o.add("modules", ConfigManager.modulesToJson());
        try {
            Files.createDirectories(DIR);
            Files.writeString(file(slot), ConfigManager.GSON.toJson(o), StandardCharsets.UTF_8);
        } catch (IOException e) {
            KrsVisuals.LOGGER.error("Could not save preset {}", slot, e);
        }
        INFO[slot] = null;
    }

    public static boolean apply(int slot) {
        try {
            JsonObject modules = load(slot).getAsJsonObject("modules");
            if (modules.has("Theme")) for (String own : new String[]{"Panel layout", "Live preview"}) modules.getAsJsonObject("Theme").getAsJsonObject("settings").add(own, ConfigManager.setting("Theme", own));
            ConfigManager.applyModules(modules);
            ConfigManager.save();
            return true;
        } catch (Exception e) {
            KrsVisuals.LOGGER.error("Could not load preset {}", slot, e);
            return false;
        }
    }
}
