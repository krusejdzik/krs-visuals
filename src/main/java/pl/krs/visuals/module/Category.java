package pl.krs.visuals.module;

import pl.krs.visuals.util.Lang;

public enum Category {
    PLAYER("Postać", "Player", 0xFF8B5CF6),
    COMBAT("Trafienia", "Hits", 0xFFEC4899),
    WORLD("Świat", "World", 0xFF06B6D4),
    SCREEN("Ekran", "Screen", 0xFFF59E0B);

    private final String polish, english;
    public final int color;

    Category(String polish, String english, int color) {
        this.polish = polish;
        this.english = english;
        this.color = color;
    }

    public String displayName() { return Lang.t(polish, english); }
}
