package pl.krs.visuals.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for all modules.
 *
 * Lifecycle: onEnable()/onDisable() on toggle, onTick() every client tick while enabled
 * (only when a player and world exist), onHudRender() every frame while enabled.
 * Settings must be created in the constructor through add(...).
 */
public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<Setting<?>> settingsView = Collections.unmodifiableList(settings);
    private int key;          // GLFW key code, -1 = unbound
    private boolean enabled;
    private boolean visible = true; // shown in the HUD array list

    protected Module(String name, String description, Category category) {
        this(name, description, category, -1);
    }

    protected Module(String name, String description, Category category, int defaultKey) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.key = defaultKey;
    }

    private net.minecraft.client.network.AbstractClientPlayerEntity owner;
    /** Makes this a copy that belongs to another player, who shares their effects. */
    public void wornBy(net.minecraft.client.network.AbstractClientPlayerEntity other) { owner = other; }
    /** True for a copy that belongs to another player: no keys, no sounds, no first person. */
    protected boolean foreign() { return owner != null; }
    /** The player this effect is on. */
    protected net.minecraft.client.network.AbstractClientPlayerEntity me() { return owner != null ? owner : mc.player; }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public void toggle() { setEnabled(!enabled); }

    /** True when the key works only while it is held (zoom) instead of switching the effect on and off. */
    public boolean isHoldKey() { return false; }
    private boolean held;
    protected boolean isHeld() { return held; }
    void setHeld(boolean held) { this.held = held; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
        ModuleManager.fireToggle(this);
    }

    /** Switches a copy on the stage of the preview, without telling anybody. */
    public void setOnStage(boolean value) {
        if (enabled == value) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    protected void onEnable() {}
    protected void onDisable() {}
    /** Called even for disabled effects. Cached players and entities retain their entire client world. */
    public void leaveWorld() { owner = null; }
    public void onTick() {}

    /** Can skip allocating a world pass when the effect has nothing to draw this frame. */
    public boolean hasWorldWork() { return true; }

    /** World-space rendering (trails, circles, ESP shapes). See Render3D. */
    public void onWorldRender(Render3D.Ctx ctx) {}

    public void onHudRender(DrawContext context, float tickDelta) {}

    /** Optional suffix shown in the HUD array list, e.g. the current mode. */
    public String getDisplayInfo() { return null; }

    /** What is going on with this effect now, shown above its settings; null when there is nothing to say. */
    public String getNote() { return null; }

    protected boolean inGame() { return mc.player != null && mc.world != null; }

    /** Stable English key used in the config. Show {@link #getTitle()} to the player. */
    public String getName() { return name; }
    public String getTitle() { return pl.krs.visuals.util.Pl.t(name); }
    public String getDescription() { return pl.krs.visuals.util.Pl.t(description); }
    public Category getCategory() { return category; }
    public List<Setting<?>> getSettings() { return settingsView; }
    public int getKey() { return key; }
    public void setKey(int key) { this.key = key; }
    public boolean isEnabled() { return enabled || ModuleManager.forced == this; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
}
