package pl.krs.visuals.gui;

import pl.krs.visuals.util.Lang;

import java.text.Normalizer;
import java.util.Locale;

/** UI strings of the settings screen in both languages, and text helpers. Config keys are never translated. */
final class UiText {
    private UiText() {}

    static String BRAND_CAPTION, SEARCH, SEARCH_RESULTS, NO_RESULTS, KEYBIND, NONE, PRESETS, PRESETS_HINT, PLAYER,
            LAYOUT, LOOK, PREVIEW, PREVIEW_HINT, PREVIEW_WORLD, CLOSE, PRESET, FREE_SLOT, SAVE, LOAD, OVERWRITE,
            SAVED, LOADED, FAILED, PRESS_KEY, RESET, RAINBOW, GRADIENT, FIRST_COLOR, SECOND_COLOR, ENABLED, DISABLED;

    static {
        load();
        Lang.whenChanged(UiText::load);
    }

    private static void load() {
        BRAND_CAPTION = Lang.t("Efekty wizualne do Minecrafta", "Visual effects for Minecraft");
        SEARCH = Lang.t("Szukaj…", "Search…");
        SEARCH_RESULTS = Lang.t("Wyniki wyszukiwania", "Search results");
        NO_RESULTS = Lang.t("Brak wyników", "No results");
        KEYBIND = Lang.t("Skrót klawiszowy", "Keybind");
        NONE = Lang.t("Brak", "None");
        PRESETS = Lang.t("Zestawy", "Presets");
        PRESETS_HINT = Lang.t("Zapisz wszystkie ustawienia i wracaj do nich", "Save every setting and come back to it");
        PLAYER = Lang.t("Odtwarzacz", "Music player");
        LAYOUT = Lang.t("Układ ekranu", "Screen layout");
        LOOK = Lang.t("Wygląd panelu", "Panel look");
        PREVIEW = Lang.t("Podgląd na postaci", "Player preview");
        PREVIEW_HINT = Lang.t("Przeciągnij, aby obrócić   ·   kółko przybliża   ·   dwa kliknięcia cofają", "Drag to turn   ·   wheel zooms   ·   double click resets");
        PREVIEW_WORLD = Lang.t("Ten efekt zobaczysz po wejściu do świata", "You will see this effect after entering a world");
        CLOSE = Lang.t("Zamknij", "Close");
        PRESET = Lang.t("Zestaw", "Preset");
        FREE_SLOT = Lang.t("Pusty", "Empty");
        SAVE = Lang.t("Zapisz", "Save");
        LOAD = Lang.t("Wczytaj", "Load");
        OVERWRITE = Lang.t("Nadpisać?", "Overwrite?");
        SAVED = Lang.t("Zapisano", "Saved");
        LOADED = Lang.t("Wczytano", "Loaded");
        FAILED = Lang.t("Nie udało się wczytać", "Could not load");
        PRESS_KEY = Lang.t("Naciśnij klawisz", "Press a key");
        RESET = Lang.t("Przywróć domyślne", "Reset to defaults");
        RAINBOW = Lang.t("Tęcza", "Rainbow");
        GRADIENT = Lang.t("Gradient", "Gradient");
        FIRST_COLOR = Lang.t("Kolor 1", "Color 1");
        SECOND_COLOR = Lang.t("Kolor 2", "Color 2");
        ENABLED = Lang.t("włączono", "on");
        DISABLED = Lang.t("wyłączono", "off");
    }

    /** "1 efekt", "2 efekty", "5 efektów", "22 efekty", "12 efektów" in Polish, "1 effect", "5 effects" in English. */
    static String effects(int n) {
        if (!Lang.polish()) return n == 1 ? "1 effect" : n + " effects";
        int mod10 = n % 10, mod100 = n % 100;
        String word;
        if (n == 1) word = "efekt";
        else if (mod10 >= 2 && mod10 <= 4 && !(mod100 >= 12 && mod100 <= 14)) word = "efekty";
        else word = "efektów";
        return n + " " + word;
    }

    /** Lower case, without diacritics (including ł), for diacritics-insensitive search. */
    static String fold(String s) {
        if (s == null) return "";
        String t = s.toLowerCase(Locale.ROOT).replace('ł', 'l');
        t = Normalizer.normalize(t, Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) b.append(c);
        }
        return b.toString();
    }
}
