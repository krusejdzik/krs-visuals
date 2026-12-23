package pl.krs.visuals.module;

public enum Category {
    PLAYER("Postać", 0xFF8B5CF6),
    COMBAT("Trafienia", 0xFFEC4899),
    WORLD("Świat", 0xFF06B6D4),
    SCREEN("Ekran", 0xFFF59E0B);

    public final String displayName;
    public final int color;

    Category(String displayName, int color) {
        this.displayName = displayName;
        this.color = color;
    }
}
