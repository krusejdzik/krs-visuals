package pl.krs.visuals.effect;

import pl.krs.visuals.module.ModuleManager;

/** Registrar for the Visuals category. Add one ModuleManager.register(...) line per module in this package. */
public final class Effects {
    private Effects() {}

    public static void register() {
        ModuleManager.register(new Theme());
        ModuleManager.register(new JumpCircles());
        ModuleManager.register(new Trails());
        ModuleManager.register(new TargetMarker());
        ModuleManager.register(new ConeHat());
        ModuleManager.register(new Wings());
        ModuleManager.register(new Halo());
        ModuleManager.register(new Aura());
        ModuleManager.register(new Cape());
        ModuleManager.register(new CustomSkin());
        ModuleManager.register(new SharedEffects());
        ModuleManager.register(new Emotes());
        ModuleManager.register(new OwnBody());
        ModuleManager.register(new HitEffect());
        ModuleManager.register(new HitColor());
        ModuleManager.register(new Crystals());
        ModuleManager.register(new Totems());
        ModuleManager.register(new SwingAnimation());
        ModuleManager.register(new EnchantGlint());
        ModuleManager.register(new GlowMotes());
        ModuleManager.register(new BlockOutline());
        ModuleManager.register(new PlaceAnimation());
        ModuleManager.register(new GameMenu());
        ModuleManager.register(new Crosshair());
        ModuleManager.register(new Zoom());
        ModuleManager.register(new Hotbar());
        ModuleManager.register(new Windows());
        ModuleManager.register(new Keystrokes());
        ModuleManager.register(new InfoPanel());
        ModuleManager.register(new MusicPanel());
        ModuleManager.register(new Compass());
        ModuleManager.register(new ChatPlace());
        ModuleManager.register(new ArmorStatus());
        ModuleManager.register(new TotemCount());
        ModuleManager.register(new ClearView());
        ModuleManager.register(new Shields());
        ModuleManager.register(new ShieldColour());
        ModuleManager.register(new PotionTimers());
        ModuleManager.register(new LowFire());
        ModuleManager.register(new MotionBlur());
        ModuleManager.register(new LivingSky());
        ModuleManager.register(new LivingGrass());
        ModuleManager.register(new LivingWater());
        ModuleManager.register(new Rain()); // before the fog, which covers the puddles
        ModuleManager.register(new Snow());
        ModuleManager.register(new Fog());
        ModuleManager.register(new GreyWorld());
        ModuleManager.register(new Fullbright());
        ModuleManager.register(new SongText());
        ModuleManager.register(new Ambience());
        ModuleManager.register(new ViewModel());
        ModuleManager.register(new HeldArm());
        ModuleManager.register(new DefeatEffect());
        ModuleManager.register(new Fatality());
        ModuleManager.register(new SwordTrail());
        if (Knives.READY) ModuleManager.register(new Knives());
        ModuleManager.register(new Companion());
        ModuleManager.register(new Footprints());
        ModuleManager.register(new Ride());
        ModuleManager.register(new MusicPulse());
        ModuleManager.register(new LiveEdit());
        ModuleManager.register(new ServerPacks());
        ModuleManager.register(new LiveMode());
        Deaths.init();
        EnchantGlint.init();
        Windows.init();
    }
}
