package pl.krs.visuals.gui;

import java.text.Normalizer;
import java.util.Locale;

/** Polish UI strings and text helpers used by the settings screen. Config keys are never translated. */
final class UiText {
    private UiText() {}

    static final String BRAND_CAPTION = "Efekty widoczne tylko u Ciebie";
    static final String SEARCH = "Szukaj…";
    static final String SEARCH_RESULTS = "Wyniki wyszukiwania";
    static final String NO_RESULTS = "Brak wyników";
    static final String KEYBIND = "Skrót klawiszowy";
    static final String NONE = "Brak";
    static final String PRESETS = "Zestawy";
    static final String PRESETS_HINT = "Zapisz wszystkie ustawienia i wracaj do nich";
    static final String PLAYER = "Odtwarzacz";
    static final String LAYOUT = "Układ ekranu";
    static final String LOOK = "Wygląd panelu";
    static final String PREVIEW = "Podgląd na postaci";
    static final String PREVIEW_HINT = "Przeciągnij, aby obrócić   ·   kółko przybliża   ·   dwa kliknięcia cofają";
    static final String PREVIEW_WORLD = "Ten efekt zobaczysz po wejściu do świata";
    static final String CLOSE = "Zamknij";
    static final String PRESET = "Zestaw";
    static final String FREE_SLOT = "Pusty";
    static final String SAVE = "Zapisz";
    static final String LOAD = "Wczytaj";
    static final String OVERWRITE = "Nadpisać?";
    static final String SAVED = "Zapisano";
    static final String LOADED = "Wczytano";
    static final String FAILED = "Nie udało się wczytać";
    static final String PRESS_KEY = "Naciśnij klawisz";
    static final String RESET = "Przywróć domyślne";
    static final String RAINBOW = "Tęcza";
    static final String GRADIENT = "Gradient";
    static final String FIRST_COLOR = "Kolor 1";
    static final String SECOND_COLOR = "Kolor 2";
    static final String ENABLED = "włączono";
    static final String DISABLED = "wyłączono";

    /** "1 efekt", "2 efekty", "5 efektów", "22 efekty", "12 efektów". */
    static String effects(int n) {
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
