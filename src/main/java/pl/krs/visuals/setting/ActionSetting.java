package pl.krs.visuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

/** A button in the panel that opens something; it keeps no value. */
public class ActionSetting extends Setting<Object> {
    private final String label;
    private final Runnable action;

    public ActionSetting(String name, String label, Runnable action) {
        super(name, null);
        this.label = label;
        this.action = action;
    }

    public String getLabel() { return label; }
    public void run() { action.run(); }

    @Override public JsonElement toJson() { return JsonNull.INSTANCE; }
    @Override public void fromJson(JsonElement e) {}
}
