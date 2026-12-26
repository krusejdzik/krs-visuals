package pl.krs.visuals.setting;

import com.google.gson.JsonElement;

/** Base class for every module setting. Settings are rendered by the settings screen and saved by ConfigManager. */
public abstract class Setting<T> {
    private final String name;
    protected T value;
    private final T defaultValue;
    private java.util.function.BooleanSupplier shown = () -> true;

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.value = defaultValue;
        this.defaultValue = defaultValue;
    }

    /** Hides the setting in the panel while the condition is false; its value is kept. */
    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S when(java.util.function.BooleanSupplier condition) { shown = condition; return (S) this; }
    public boolean isShown() { return shown.getAsBoolean(); }

    public String getName() { return name; }
    public T get() { return value; }
    public void set(T value) { this.value = value; }
    public T getDefault() { return defaultValue; }
    public boolean isDefault() { return value.equals(defaultValue); }
    public void reset() { value = defaultValue; }

    public abstract JsonElement toJson();
    public abstract void fromJson(JsonElement element);
}
