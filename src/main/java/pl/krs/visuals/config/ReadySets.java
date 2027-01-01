package pl.krs.visuals.config;

import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.util.Lang;

import java.util.List;

/**
 * Sets of effects that go together, for players who do not want to look through all of them. They only switch effects on and off:
 * what the player has set in each effect stays, and so does everything that is not a decoration.
 */
public enum ReadySets {
    CALM("LivingSky", "Crosshair", "Hotbar"),
    FIGHT("SwordTrail", "HitEffect", "HitColor", "TargetMarker", "Fatality", "Crystals", "Totems", "TotemCount", "Shields", "ShieldColour", "ClearView", "HeldArm", "Crosshair", "ArmorStatus"),
    FILM("LivingSky", "Rain", "Wings", "Aura", "MotionBlur");

    /** The decorations a set may switch off; the rest is a matter of habit or comfort. */
    public static final List<String> DECORATIONS = List.of("Wings", "ConeHat", "Halo", "Aura", "Cape", "Companion", "Trails", "Footprints", "JumpCircles", "HitEffect", "HitColor", "TargetMarker",
            "Fatality", "DefeatEffect", "Crystals", "Totems", "TotemCount", "Shields", "ShieldColour", "ClearView", "SwordTrail", "HeldArm", "LivingSky", "LivingLight", "LivingGrass", "LivingWater", "Rain", "Snow", "Fog", "GlowMotes", "GreyWorld", "PlaceAnimation", "SongText", "MusicPulse", "LiveEdit", "Crosshair",
            "Hotbar", "ArmorStatus", "MotionBlur");

    public final List<String> effects;

    ReadySets(String... effects) { this.effects = List.of(effects); }

    public String title() {
        return switch (this) {
            case CALM -> Lang.t("Spokojny", "Calm");
            case FIGHT -> Lang.t("Do walki", "Combat");
            case FILM -> Lang.t("Filmowy", "Cinematic");
        };
    }

    public String hint() {
        return switch (this) {
            case CALM -> Lang.t("Tylko niebo, celownik i pasek", "Just the sky, crosshair and hotbar");
            case FIGHT -> Lang.t("Miecz, trafienia i zbroja", "Sword, hits and armor");
            case FILM -> Lang.t("Niebo, deszcz i skrzydła", "Sky, rain and wings");
        };
    }

    /** True while exactly the decorations of this set are on. */
    public boolean active() {
        for (String n : DECORATIONS) {
            Module m = ModuleManager.getByName(n);
            if (m != null && m.isEnabled() != effects.contains(n)) return false;
        }
        return true;
    }

    /** Remembers what the player had, unless it was another of these sets, and switches the effects. */
    public void apply() {
        boolean own = true;
        for (ReadySets s : values()) own &= !s.active();
        if (own) Presets.save(Presets.BEFORE);
        for (String n : DECORATIONS) {
            Module m = ModuleManager.getByName(n);
            if (m != null) m.setEnabled(effects.contains(n));
        }
        ConfigManager.save();
    }
}
