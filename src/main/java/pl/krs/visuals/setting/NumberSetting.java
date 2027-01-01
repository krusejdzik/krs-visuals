package pl.krs.visuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A double in [min, max], snapped to step. Use getInt()/getFloat() for convenience. */
public class NumberSetting extends Setting<Double> {
    private final double min, max, step;

    public NumberSetting(String name, double defaultValue, double min, double max, double step) {
        super(name, defaultValue);
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public double getMin() { return min; }
    public double getMax() { return max; }
    public double getStep() { return step; }
    public int getInt() { return (int) Math.round(value); }
    public float getFloat() { return value.floatValue(); }

    @Override
    public void set(Double v) {
        if (v == null || !Double.isFinite(v)) return;
        double clamped = Math.max(min, Math.min(max, v));
        if (step > 0) clamped = Math.round(clamped / step) * step;
        // avoid 0.30000000000000004 style values
        this.value = Math.clamp(Math.round(clamped * 1000.0) / 1000.0, min, max);
    }

    public String format() {
        return step >= 1 ? String.valueOf(getInt()) : String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) { if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) set(e.getAsDouble()); }
}
