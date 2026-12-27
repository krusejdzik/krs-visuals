package pl.krs.visuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.PosSetting;
import pl.krs.visuals.setting.Setting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Saves module state, keybinds, settings and GUI panel positions to config/krsvisuals.json. */
public final class ConfigManager {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals.json");

    private ConfigManager() {}

    public static void save() {
        if (System.getProperty("krs.showcase") != null) return; // the tour changes every setting; keep the player's own
        JsonObject root = new JsonObject();
        root.add("modules", modulesToJson());
        root.add("gui", SettingsScreen.saveLayout());
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            KrsVisuals.LOGGER.error("Could not save config", e);
        }
    }

    static JsonObject modulesToJson() {
        JsonObject modules = new JsonObject();
        for (Module m : ModuleManager.getModules()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            o.addProperty("key", m.getKey());
            o.addProperty("visible", m.isVisible());
            JsonObject settings = new JsonObject();
            for (Setting<?> s : m.getSettings()) settings.add(s.getName(), s.toJson());
            o.add("settings", settings);
            modules.add(m.getName(), o);
        }
        return modules;
    }

    /** The present value of one setting. */
    static JsonElement setting(String module, String name) {
        for (Setting<?> s : ModuleManager.getByName(module).getSettings()) if (s.getName().equals(name)) return s.toJson();
        return JsonNull.INSTANCE;
    }

    /** Applies saved settings to the running effects; effects missing from the file stay as they are. */
    static void applyModules(JsonObject modules) {
        for (Module m : ModuleManager.getModules()) {
            if (!modules.has(m.getName())) continue;
            JsonObject o = modules.getAsJsonObject(m.getName());
            if (o.has("key")) m.setKey(o.get("key").getAsInt());
            if (o.has("visible")) m.setVisible(o.get("visible").getAsBoolean());
            if (o.has("settings")) {
                JsonObject settings = o.getAsJsonObject("settings");
                for (Setting<?> s : m.getSettings()) {
                    JsonElement e = settings.get(s.getName());
                    if (e != null) s.fromJson(e);
                    // Gson leaves nulls out of the file: no entry means the default place
                    else if (s instanceof PosSetting p) p.fromJson(JsonNull.INSTANCE);
                }
            }
            // last, so onEnable sees loaded settings
            if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
        }
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.has("modules")) applyModules(root.getAsJsonObject("modules"));
            if (root.has("gui")) SettingsScreen.loadLayout(root.getAsJsonObject("gui"));
        } catch (Exception e) {
            KrsVisuals.LOGGER.error("Could not load config, using defaults", e);
        }
    }
}
