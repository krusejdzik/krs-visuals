package pl.krs.visuals.style;

import com.google.gson.JsonElement;
import pl.krs.visuals.bridge.StyleBridge;
import pl.krs.visuals.module.ModulePack;

import java.util.List;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum StylePack implements StyleBridge, StyleBridge.Client {
    INSTANCE;

    public static ModulePack definition() {
        return new ModulePack("style", 1, List.of(
                section("preferences",
                        entry(10, Theme.class, Theme::new))));
    }

    public static void leaveWorld() { Theme.resetBudget(); }

    @Override public boolean light() { return Theme.light(); }
    @Override public int primary() { return Theme.primary(); }
    @Override public int secondary() { return Theme.secondary(); }
    @Override public int still() { return Theme.still(); }
    @Override public int accent(float offset) { return Theme.accent(offset); }
    @Override public JsonElement asColour() { return Theme.asColour(); }
    @Override public void frame(long now) { Theme.frame(now); }
    @Override public String updates() { return Theme.updates(); }
    @Override public void stopUpdates() { Theme.stopUpdates(); }
}
