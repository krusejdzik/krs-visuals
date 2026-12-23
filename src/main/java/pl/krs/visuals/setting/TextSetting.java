package pl.krs.visuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A text kept in the config and changed on a screen of its own; the settings panel does not list it. */
public class TextSetting extends Setting<String> {
    private final int most;

    public TextSetting(String name, String defaultValue, int most) { super(name, defaultValue); this.most = most; }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) { if (e.isJsonPrimitive() && e.getAsString().length() <= most) value = e.getAsString(); }
}
