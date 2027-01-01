package pl.krs.visuals.gui;

import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.util.Lang;

import java.util.List;
import java.util.Map;

/**
 * Where everything is in the two-panel layout: groups named after what the player wants to change, and the few settings of an effect
 * that are shown at once. Names are config keys; PanelPlanTest checks that every effect has its place and every setting exists.
 */
final class PanelPlan {
    /** One group of the list; the key stays the same in both languages. */
    record Group(String key, Icon icon, List<String> effects) {
        String title() {
            return switch (key) {
                case "figure" -> Lang.t("Postać", "Character");
                case "fight" -> Lang.t("Walka", "Combat");
                case "world" -> Lang.t("Świat", "World");
                case "music" -> Lang.t("Muzyka", "Music");
                case "screen" -> Lang.t("Ekran", "Screen");
                default -> Lang.t("Ustawienia", "Settings");
            };
        }
    }

    static final List<Group> GROUPS = List.of(
            new Group("figure", Icon.PERSON, List.of("Wings", "ConeHat", "Halo", "Aura", "Cape", "CustomSkin", "Companion", "Trails", "Footprints", "JumpCircles", "Ride", "Emotes")),
            new Group("fight", Icon.TARGET, List.of("HitEffect", "HitColor", "TargetMarker", "Fatality", "DefeatEffect", "Crystals", "Totems", "TotemCount", "Shields", "ShieldColour", "ClearView", "SwordTrail", "SwingAnimation", "HeldArm", "ViewModel", "EnchantGlint")),
            new Group("world", Icon.GLOBE, List.of("LivingSky", "LivingLight", "LivingGrass", "LivingWater", "Ambience", "Rain", "Snow", "Fog", "Fullbright", "GlowMotes", "GreyWorld", "PlaceAnimation", "BlockOutline")),
            new Group("music", Icon.NOTE, List.of("MusicPanel", "SongText", "MusicPulse", "LiveEdit")),
            new Group("screen", Icon.MONITOR, List.of("Crosshair", "Hotbar", "SlotLock", "ArmorStatus", "PotionTimers", "Compass", "InfoPanel", "Keystrokes", "ChatPlace", "Windows", "Zoom", "OwnBody", "MotionBlur", "LowFire")),
            new Group("settings", Icon.GEAR, List.of("Theme", "LiveMode", "GameMenu", "SharedEffects", "ServerPacks")));

    /** Effects whose first settings cannot be guessed from their kinds; colours come on their own. */
    static final Map<String, List<String>> FIRST = Map.ofEntries(
            Map.entry("Wings", List.of("Kind", "Model wings", "Mode", "Size")),
            Map.entry("ConeHat", List.of("Kind", "Hat", "Laser hat", "Hat size")),
            Map.entry("Crosshair", List.of("Ready crosshairs", "Crosshair shape", "Crosshair size", "Thickness")),
            Map.entry("Ride", List.of("Vehicle", "Paint", "Tricks on jump key", "Engine volume")),
            Map.entry("LivingSky", List.of("Mode", "Day sky", "When", "Brightness")),
            Map.entry("SongText", List.of("Text place", "Text motion", "Letter style", "Size")),
            Map.entry("LiveEdit", List.of("Intensity", "Dance style", "Dance", "Camera shake")),
            Map.entry("Companion", List.of("Pet", "Size", "In view")),
            Map.entry("Theme", List.of("Performance", "Style", "Panel layout", "Live preview")),
            Map.entry("GameMenu", List.of("Menu sky", "Start screen figure", "New start screen", "New server list")),
            Map.entry("LiveMode", List.of("Hide my coordinates", "Hide my nick", "Instead of my nick", "Hide passwords")),
            Map.entry("SharedEffects", List.of("Show mine to others", "Seen from")),
            Map.entry("Fatality", List.of("Fatality", "Whose kills", "Volume")),
            Map.entry("Crystals", List.of("Kind", "Crystal model", "Laser crystal", "Model explosion", "Laser explosion", "Size")),
            Map.entry("Totems", List.of("Kind", "Skin on the totem", "Totem model", "Laser totem", "Totem particles", "Effect after use")),
            Map.entry("Shields", List.of("Kind", "Shield model", "Laser shield", "Size")),
            Map.entry("ClearView", List.of("Explosion smoke", "Block dust", "Flying totem", "Shield lower by")),
            Map.entry("TotemCount", List.of("Warn after the last one", "See the warning", "Red edges", "Also with none left")),
            Map.entry("ViewModel", List.of("X", "Y", "Z", "Scale")),
            Map.entry("LivingLight", List.of("Strength", "Quality")),
            Map.entry("GreyWorld", List.of("Greyness", "Colours around you", "Colour radius", "Grey sky")),
            Map.entry("Windows", List.of("Look", "Background opacity")),
            Map.entry("Rain", List.of("When", "Rain amount", "Puddles", "Quality")),
            Map.entry("LivingGrass", List.of("Wind strength", "Grass blades", "Blade height", "Blade density")),
            Map.entry("LivingWater", List.of("Wave size", "Water clarity", "Reflections", "Splashes")),
            Map.entry("Snow", List.of("When", "Amount of snow", "Snow on the ground", "Range")));

    /** Seen from the eyes only, so the camera stays there while they are being set. */
    static final List<String> FROM_THE_EYES = List.of("HeldArm", "ViewModel", "SwingAnimation", "EnchantGlint", "TotemCount", "Shields", "ShieldColour", "ClearView", "Zoom", "Crosshair", "Hotbar", "SlotLock", "OwnBody", "LowFire", "ArmorStatus", "PotionTimers",
            "Compass", "InfoPanel", "Keystrokes", "ChatPlace", "LiveMode", "Windows", "MusicPanel", "SongText", "BlockOutline", "PlaceAnimation", "MotionBlur");

    private PanelPlan() {}

    /** The group of an effect; one that nobody has placed yet lands at the end, among the settings. */
    static Group of(String effect) {
        for (Group g : GROUPS) if (g.effects.contains(effect)) return g;
        return GROUPS.getLast();
    }
}
