package pl.krs.visuals.screen;

import pl.krs.visuals.bridge.ScreenBridge;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.render.ScreenPass;

import java.util.List;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum ScreenPack implements ScreenBridge {
    INSTANCE;

    public static ModulePack definition() {
        return new ModulePack("screen", 1, List.of(
                section("controls",
                        entry(240, Crosshair.class, Crosshair::new),
                        entry(250, Zoom.class, Zoom::new),
                        entry(265, SlotLock.class, SlotLock::new),
                        entry(280, Keystrokes.class, Keystrokes::new)),
                section("hud",
                        entry(260, Hotbar.class, Hotbar::new),
                        entry(290, InfoPanel.class, InfoPanel::new),
                        entry(310, Compass.class, Compass::new),
                        entry(320, ChatPlace.class, ChatPlace::new),
                        entry(330, ArmorStatus.class, ArmorStatus::new),
                        entry(380, PotionTimers.class, PotionTimers::new)),
                section("interface",
                        entry(230, GameMenu.class, GameMenu::new),
                        entry(270, Windows.class, Windows::new),
                        entry(390, LowFire.class, LowFire::new),
                        entry(400, MotionBlur.class, MotionBlur::new)),
                section("privacy",
                        entry(620, ServerPacks.class, ServerPacks::new),
                        entry(630, LiveMode.class, LiveMode::new))));
    }

    public static void reload() { Windows.reloaded(); }

    @Override public void hit(boolean critical) { Crosshair.onAttack(critical); }
    @Override public void cameraCut() { MotionBlur.cut(); }

    public static void disconnect() { LiveMode.forgetEcho(); }

    @Override public Menu menu() { return GameMenu.get(); }
    @Override public boolean shifts() { return GameMenu.shifts(); }
    @Override public boolean masksNick() { return LiveMode.masksNick(); }
    @Override public boolean motionBlur() { return ModuleManager.isOn(MotionBlur.class); }
    @Override public void drawMotionBlur(ScreenPass.View view) { MotionBlur.draw(view); }
}
