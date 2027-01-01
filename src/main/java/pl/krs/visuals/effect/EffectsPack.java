package pl.krs.visuals.effect;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.bridge.EffectsBridge;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.render.ScreenPass;

import java.util.ArrayList;
import java.util.List;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum EffectsPack implements EffectsBridge {
    INSTANCE;

    public static ModulePack definition() {
        var sections = new ArrayList<>(List.of(
                section("appearance",
                        entry(50, ConeHat.class, ConeHat::new),
                        entry(60, Wings.class, Wings::new),
                        entry(70, Halo.class, Halo::new),
                        entry(80, Aura.class, Aura::new),
                        entry(90, Cape.class, Cape::new),
                        entry(100, CustomSkin.class, CustomSkin::new),
                        entry(110, SharedEffects.class, SharedEffects::new),
                        entry(570, Companion.class, Companion::new)),
                section("motion",
                        entry(20, JumpCircles.class, JumpCircles::new),
                        entry(30, Trails.class, Trails::new),
                        entry(120, Emotes.class, Emotes::new),
                        entry(130, OwnBody.class, OwnBody::new),
                        entry(580, Footprints.class, Footprints::new),
                        entry(590, Ride.class, Ride::new)),
                section("combat",
                        entry(40, TargetMarker.class, TargetMarker::new),
                        entry(140, HitEffect.class, HitEffect::new),
                        entry(150, HitColor.class, HitColor::new),
                        entry(160, Crystals.class, Crystals::new),
                        entry(170, Totems.class, Totems::new),
                        entry(340, TotemCount.class, TotemCount::new),
                        entry(350, ClearView.class, ClearView::new),
                        entry(360, Shields.class, Shields::new),
                        entry(370, ShieldColour.class, ShieldColour::new),
                        entry(530, DefeatEffect.class, DefeatEffect::new),
                        entry(540, Fatality.class, Fatality::new),
                        entry(550, SwordTrail.class, SwordTrail::new)),
                section("equipment",
                        entry(180, SwingAnimation.class, SwingAnimation::new),
                        entry(190, EnchantGlint.class, EnchantGlint::new),
                        entry(510, ViewModel.class, ViewModel::new),
                        entry(520, HeldArm.class, HeldArm::new)),
                section("cinema",
                        entry(610, LiveEdit.class, LiveEdit::new))));
        if (Knives.READY) sections.add(section("knives", entry(560, Knives.class, Knives::new)));
        return new ModulePack("effects", 1, sections);
    }

    public static void initialize() {
        Deaths.init();
        EnchantGlint.init();
        Crystals.init();
    }

    public static void reload() {
        EnchantGlint.reloaded();
        Look.forget();
    }

    public static void leaveWorld() {
        Deaths.forget();
        Duel.forget();
        InventoryFigure.forget();
    }

    @Override public boolean inventoryFigure() { return InventoryFigure.drawing; }
    @Override public boolean hidesHotbar() { return LiveEdit.hidesHotbar(); }
    @Override public double halfFov(double normal) { return LiveEdit.half(normal); }
    @Override public double dancerLift() { return LiveEdit.lifted(); }

    public static void disconnect() { SharedEffects.disconnected(); }

    @Override public boolean liveEdit() { return LiveEdit.active(); }
    @Override public void drawEdit(ScreenPass.View view) { LiveEdit.draw(view); }
    @Override public boolean onlineSkins() { return CustomSkin.get().onlineSkins(); }
    @Override public void stopSharing() { ModuleManager.get(SharedEffects.class).setEnabled(false); }

    private static KeyBinding petKey, rideKey, knifeKey, emoteKey;

    public static KeyBinding emoteKey() { return emoteKey; }

    public static void bind(KeyBinding.Category category) {
        petKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.pet", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        rideKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.ride", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        emoteKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.emotes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, category));
        if (Knives.READY) knifeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.knife", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
    }

    public static void pollKeys() {
        while (petKey.wasPressed()) Companion.call();
        while (rideKey.wasPressed()) Ride.call();
        while (emoteKey.wasPressed()) Emotes.open();
        while (knifeKey != null && knifeKey.wasPressed()) Knives.look();
    }
}
