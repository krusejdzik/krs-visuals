package pl.krs.visuals.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

/**
 * Where a HUD element sits, as fractions (0..1) of the free screen space, so it stays visible at every window size.
 * Null means the element's default place. Changed in the layout editor; the settings panel does not list it.
 */
public class PosSetting extends Setting<float[]> {
    public PosSetting(String name) { super(name, null); }

    public void place(float x, float y) {
        if (!Float.isFinite(x) || !Float.isFinite(y)) return;
        value = new float[]{Math.max(0f, Math.min(1f, x)), Math.max(0f, Math.min(1f, y))};
    }

    @Override
    public JsonElement toJson() {
        if (value == null) return JsonNull.INSTANCE;
        JsonArray a = new JsonArray();
        a.add(value[0]);
        a.add(value[1]);
        return a;
    }

    @Override
    public void fromJson(JsonElement e) {
        if (e.isJsonArray() && e.getAsJsonArray().size() == 2) place(e.getAsJsonArray().get(0).getAsFloat(), e.getAsJsonArray().get(1).getAsFloat());
        else value = null;
    }
}
