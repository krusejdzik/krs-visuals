package pl.krs.visuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import pl.krs.visuals.util.ColorUtil;

/**
 * ARGB colour with an optional animated rainbow or a flowing gradient to a second colour.
 * Use get() for the current (possibly animated) colour.
 * The GUI edits it through hue/saturation/brightness/alpha.
 */
public class ColorSetting extends Setting<Integer> {
    private boolean rainbow;
    private final boolean defaultRainbow;
    private static final int DEFAULT_SECOND = 0xFF06B6D4;
    private boolean gradient;
    private int second = DEFAULT_SECOND;

    public ColorSetting(String name, int defaultArgb) {
        this(name, defaultArgb, false);
    }

    public ColorSetting(String name, int defaultArgb, boolean rainbow) {
        super(name, defaultArgb);
        this.rainbow = rainbow;
        this.defaultRainbow = rainbow;
    }

    /** Current colour; animated when rainbow is on. */
    @Override
    public Integer get() { return get(0f); }

    /** Colour with a phase offset (0..1), so neighbouring elements of one effect differ in rainbow mode. */
    public int get(float offset) {
        if (rainbow) return ColorUtil.rainbow(offset, 4f, 0.7f, 1f, ColorUtil.alpha(value));
        if (gradient) return ColorUtil.wave(value, ColorUtil.withAlpha(second, ColorUtil.alpha(value)), offset, 3f);
        return value;
    }

    /** The stored colour, ignoring rainbow. */
    public int getRaw() { return value; }

    public boolean getDefaultRainbow() { return defaultRainbow; }
    public boolean isRainbow() { return rainbow; }
    public void setRainbow(boolean rainbow) {
        this.rainbow = rainbow;
        if (rainbow) gradient = false;
    }

    public boolean isGradient() { return gradient; }
    public void setGradient(boolean gradient) {
        this.gradient = gradient;
        if (gradient) rainbow = false;
    }

    /** The second gradient colour; it shares the opacity of the first one. */
    public int getSecond() { return second; }
    public void setSecond(int argb) { second = argb | 0xFF000000; }

    /** Replaces the colour but keeps the opacity. */
    public void setRgb(int rgb) { value = ColorUtil.withAlpha(rgb, ColorUtil.alpha(value)); }

    @Override
    public boolean isDefault() { return super.isDefault() && rainbow == defaultRainbow && !gradient && second == DEFAULT_SECOND; }

    @Override
    public void reset() {
        value = getDefault();
        rainbow = defaultRainbow;
        gradient = false;
        second = DEFAULT_SECOND;
    }

    public int getAlpha() { return ColorUtil.alpha(value); }
    public void setAlpha(int a) { value = ColorUtil.withAlpha(value, a); }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("argb", Integer.toHexString(value));
        o.addProperty("rainbow", rainbow);
        o.addProperty("gradient", gradient);
        o.addProperty("second", Integer.toHexString(second));
        return o;
    }

    @Override
    public void fromJson(JsonElement e) {
        if (!e.isJsonObject()) return;
        JsonObject o = e.getAsJsonObject();
        if (o.has("argb")) value = (int) Long.parseLong(o.get("argb").getAsString(), 16);
        if (o.has("rainbow")) rainbow = o.get("rainbow").getAsBoolean();
        if (o.has("second")) setSecond((int) Long.parseLong(o.get("second").getAsString(), 16));
        if (o.has("gradient")) setGradient(o.get("gradient").getAsBoolean());
    }
}
