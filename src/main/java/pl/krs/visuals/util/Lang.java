package pl.krs.visuals.util;

import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The language of everything the mod shows: Polish or English. The choice lives in its own small file ("pl" or "en"),
 * which the installer writes too, so a saved set of settings never changes the language.
 * Without the file: Polish on a Polish computer, English anywhere else.
 */
public final class Lang {
    private static final Locale PL = Locale.forLanguageTag("pl");
    private static final List<Runnable> CHANGED = new ArrayList<>();
    private static boolean polish = "pl".equals(Locale.getDefault().getLanguage());

    private Lang() {}

    public static boolean polish() { return polish; }

    /** One text in both languages. Ask for it when drawing, do not keep the answer in a constant. */
    public static String t(String pl, String en) { return polish ? pl : en; }

    /** For sorting and dates. */
    public static Locale locale() { return polish ? PL : Locale.ENGLISH; }

    /** A number with this many places after the point, which is a comma in Polish. */
    public static String number(double v, int places) { return String.format(locale(), "%." + places + "f", v); }

    /** Code of the game's own language file that matches. */
    public static String game() { return polish ? "pl_pl" : "en_us"; }

    /** For classes that must keep ready texts: runs after every change of the language. */
    public static void whenChanged(Runnable r) { CHANGED.add(r); }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-jezyk.txt"); }

    public static void load() {
        try {
            if (Files.exists(file())) use(!Files.readString(file()).strip().toLowerCase(Locale.ROOT).startsWith("en"));
        } catch (IOException e) {
            KrsVisuals.LOGGER.warn("Could not read the language", e);
        }
    }

    /** Changes the language at once, without a file. */
    public static void use(boolean toPolish) {
        if (polish == toPolish) return;
        polish = toPolish;
        CHANGED.forEach(Runnable::run);
    }

    public static void choose(boolean toPolish) {
        use(toPolish);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), toPolish ? "pl" : "en");
        } catch (IOException e) {
            KrsVisuals.LOGGER.warn("Could not save the language", e);
        }
    }
}
