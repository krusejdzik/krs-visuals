package pl.krs.visuals.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Undo and redo for the settings panel. After every click or key the state of all effects is compared with the one before,
 * and only the values that differ are kept, so going back never touches anything else. Lives until the game closes.
 */
public final class History {
    /** One changed value: "enabled", "key", "visible" or, with setting true, the name of a setting. */
    public record Change(String module, String name, boolean setting, JsonElement old, JsonElement now) {}
    /** Everything that one click has changed; the label is null when the changes speak for themselves. */
    public record Step(String label, List<Change> changes) {}

    /** The look of the panel itself, changed by its own buttons. */
    private static final Set<String> PANEL = Set.of("Panel layout", "Live preview");

    private static final List<Step> past = new ArrayList<>(), next = new ArrayList<>();
    private static JsonObject last;

    private History() {}

    /** The panel has been opened: what has changed elsewhere since the last time is not its business. */
    public static void begin() { last = ConfigManager.modulesToJson(); }

    /** Called after an input; remembers what it has changed. */
    public static void settle(String label) {
        JsonObject now = ConfigManager.modulesToJson();
        if (last != null) {
            List<Change> c = diff(last, now);
            if (!c.isEmpty()) {
                past.add(new Step(label, c));
                next.clear();
            }
        }
        last = now;
    }

    public static Step undoable() { return past.isEmpty() ? null : past.getLast(); }
    public static Step redoable() { return next.isEmpty() ? null : next.getLast(); }

    public static Step undo() { return move(past, next, false); }
    public static Step redo() { return move(next, past, true); }

    private static Step move(List<Step> from, List<Step> to, boolean forward) {
        if (from.isEmpty()) return null;
        Step s = from.removeLast();
        to.add(s);
        // settings first, so that an effect that is being switched on finds them ready
        for (Change c : s.changes) if (c.setting) set(c, forward ? c.now : c.old);
        for (Change c : s.changes) if (!c.setting) set(c, forward ? c.now : c.old);
        last = ConfigManager.modulesToJson();
        return s;
    }

    private static void set(Change c, JsonElement to) {
        Module m = ModuleManager.getByName(c.module);
        if (m == null) return;
        if (c.setting) {
            for (Setting<?> s : m.getSettings()) if (s.getName().equals(c.name)) s.fromJson(to);
        } else switch (c.name) {
            case "enabled" -> m.setEnabled(to.getAsBoolean());
            case "key" -> m.setKey(to.getAsInt());
            case "visible" -> m.setVisible(to.getAsBoolean());
            default -> { }
        }
    }

    static List<Change> diff(JsonObject a, JsonObject b) {
        List<Change> out = new ArrayList<>();
        for (String module : b.keySet()) {
            if (!a.has(module)) continue;
            JsonObject was = a.getAsJsonObject(module), is = b.getAsJsonObject(module);
            for (String n : is.keySet()) {
                JsonElement x = was.get(n), y = is.get(n);
                if (y instanceof JsonPrimitive && x != null && !x.equals(y)) out.add(new Change(module, n, false, x, y));
            }
            JsonObject from = was.getAsJsonObject("settings"), to = is.getAsJsonObject("settings");
            for (String n : to.keySet()) {
                JsonElement x = from.get(n), y = to.get(n);
                if (x != null && !x.equals(y) && !PANEL.contains(n)) out.add(new Change(module, n, true, x, y));
            }
        }
        return out;
    }
}
