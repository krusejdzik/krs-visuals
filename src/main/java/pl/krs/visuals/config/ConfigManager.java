package pl.krs.visuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.PosSetting;
import pl.krs.visuals.setting.Setting;

import java.io.IOException;

/** Saves module state, keybinds, settings and GUI panel positions to config/krsvisuals.json. */
public final class ConfigManager {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ConfigFile FILE = new ConfigFile(FabricLoader.getInstance().getConfigDir().resolve("krsvisuals.json"));

    /** Local settings for modules absent in this edition never enter exported presets. */
    private static JsonObject inactive = new JsonObject();

    static JsonObject inactiveModules(JsonObject saved, java.util.function.Predicate<String> installed) {
        JsonObject inactive = new JsonObject();
        for (var e : saved.entrySet()) {
            if (!installed.test(e.getKey()) && e.getValue().isJsonObject()) inactive.add(e.getKey(), e.getValue().deepCopy());
        }
        return inactive;
    }

    private ConfigManager() {}

    public static void save() {
        if (System.getProperty("krs.showcase") != null) return; // the tour changes every setting; keep the player's own
        JsonObject root = new JsonObject();
        JsonObject local = inactive.deepCopy();
        modulesToJson().entrySet().forEach(e -> local.add(e.getKey(), e.getValue()));
        root.add("modules", local);
        root.add("gui", SettingsScreen.saveLayout());
        try {
            FILE.save(GSON.toJson(root));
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

    private static boolean bool(JsonObject data, String key) {
        return data.has(key) && data.get(key).isJsonPrimitive() && data.getAsJsonPrimitive(key).isBoolean();
    }

    /** Applies saved settings to the running effects; effects missing from the file stay as they are. */
    static void applyModules(JsonObject modules) {
        for (Module m : ModuleManager.getModules()) {
            if (!modules.has(m.getName()) || !modules.get(m.getName()).isJsonObject()) continue;
            JsonObject o = modules.getAsJsonObject(m.getName());
            if (o.has("key") && o.get("key").isJsonPrimitive() && o.getAsJsonPrimitive("key").isNumber()) {
                double key = o.get("key").getAsDouble();
                if (key == Math.rint(key) && key >= -1 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_LAST) m.setKey((int) key);
            }
            if (bool(o, "visible")) m.setVisible(o.get("visible").getAsBoolean());
            if (o.has("settings") && o.get("settings").isJsonObject()) {
                JsonObject settings = o.getAsJsonObject("settings");
                for (Setting<?> s : m.getSettings()) {
                    JsonElement e = settings.get(s.getName());
                    if (e != null) {
                        try { s.fromJson(e); }
                        catch (RuntimeException invalid) { KrsVisuals.LOGGER.warn("Ignoring malformed setting {}.{}", m.getName(), s.getName()); }
                    }
                    // Gson leaves nulls out of the file: no entry means the default place
                    else if (s instanceof PosSetting p) p.fromJson(JsonNull.INSTANCE);
                }
            }
            // last, so onEnable sees loaded settings
            if (bool(o, "enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
        }
    }

    /** An existing file has to explicitly restore the user's sharing choices. Never infer them from malformed data. */
    static void protectSharing(JsonObject modules) {
        JsonObject sharing = object(modules, "SharedEffects");
        if (!bool(sharing, "enabled")) sharing.addProperty("enabled", false);
        JsonObject settings = object(sharing, "settings");
        if (!bool(settings, "Show mine to others")) settings.addProperty("Show mine to others", false);
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) parent.add(key, new JsonObject());
        return parent.getAsJsonObject(key);
    }

    public static void load() {
        try {
            JsonObject root = FILE.load();
            if (root == null) return;
            JsonObject modules = root.getAsJsonObject("modules");
            inactive = inactiveModules(modules, key -> ModuleManager.getByName(key) != null);
            protectSharing(modules);
            // ModeSetting restores a recognized value only. A missing or unreadable update preference stays off.
            Bridges.PREFERENCES.stopUpdates();
            applyModules(modules);
            if (root.has("gui") && root.get("gui").isJsonObject()) SettingsScreen.loadLayout(root.getAsJsonObject("gui"));
        } catch (Exception e) {
            // Unknown sharing or update preferences must not opt the player back into either service.
            Bridges.EFFECTS.stopSharing();
            Bridges.PREFERENCES.stopUpdates();
            KrsVisuals.LOGGER.error("Could not load config, sharing and updates are off", e);
        }
    }
}
