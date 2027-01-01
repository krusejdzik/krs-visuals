package pl.krs.visuals.project;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Everything the player reads exists in Polish and in English. */
class LanguageTest {
    private static final Path MOD = Path.of("src/main/java/pl/krs/visuals");
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern POLISH = Pattern.compile("[ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]");
    /** Words of songs, ids of crosshairs, the dictionary itself and the effect that was put away. */
    private static final Set<String> OTHER = Set.of("Pl.java", "En.java", "Syllables.java", "Gestures.java", "CrosshairStyle.java", "Knives.java");

    /** Right after the Polish text comes the English one: {"Świat", "World"}. */
    private static final Pattern PAIR = Pattern.compile("^, \"[^\"ąćęłńóśźżĄĆĘŁŃÓŚŹŻ]+\"");

    /** The Polish plural forms, after the English ones have already been returned. */
    private static boolean counted(String[] rows, int i) {
        for (int j = Math.max(0, i - 8); j < i; j++) if (rows[j].contains("if (!Lang.polish()) return")) return true;
        return false;
    }

    private static Set<String> keys(String file) throws IOException {
        Set<String> out = new TreeSet<>();
        Matcher m = Pattern.compile("\\bp\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*,").matcher(Files.readString(MOD.resolve("util/" + file)));
        while (m.find()) assertTrue(out.add(m.group(1)), "twice in " + file + ": " + m.group(1));
        assertFalse(out.isEmpty());
        return out;
    }

    @Test
    void everyPolishTextHasAnEnglishTwin() throws IOException {
        List<String> alone = new ArrayList<>();
        for (var root : List.of(MOD, Path.of("src/water/java"), Path.of("src/classic/java"))) try (var all = Files.walk(root)) {
            for (Path p : (Iterable<Path>) all.filter(f -> f.toString().endsWith(".java"))::iterator) {
                String name = p.getFileName().toString();
                if (OTHER.contains(name) || p.toString().replace('\\', '/').contains("/dev/")) continue;
                String[] rows = Files.readString(p).split("\r?\n");
                for (int i = 0; i < rows.length; i++) {
                    String row = rows[i].strip();
                    if (row.startsWith("//") || row.startsWith("*") || row.startsWith("/*")) continue;
                    if (row.contains("Lang.t(") || i > 0 && rows[i - 1].contains("Lang.t(")) continue;
                    for (Matcher m = LITERAL.matcher(row); m.find(); ) if (POLISH.matcher(m.group(1)).find() && !PAIR.matcher(row.substring(m.end())).find() && !counted(rows, i)) alone.add(name + ":" + (i + 1) + " " + m.group());
                }
            }
        }
        assertEquals(List.of(), alone);
    }

    @Test
    void englishTextsBelongToKeysAndAreEnglish() throws IOException {
        Set<String> polish = keys("Pl.java"), english = keys("En.java");
        for (String k : english) assertTrue(polish.contains(k), "no such key: " + k);
        Matcher m = LITERAL.matcher(Files.readString(MOD.resolve("util/En.java")));
        while (m.find()) assertFalse(POLISH.matcher(m.group(1)).find(), m.group());
        for (String k : polish) if (!english.contains(k)) {
            assertFalse(k.matches("\\w*[a-z][A-Z]\\w*"), "a name from the code would be shown: " + k);
            assertFalse(k.matches("(?i).*(colour|grey|centre).*"), "British spelling: " + k);
        }
    }

    @Test
    void namesOfKeysInBothLanguages() throws IOException {
        Pattern key = Pattern.compile("\"(key\\.[a-z.]+)\"\\s*:");
        List<Set<String>> found = new ArrayList<>();
        for (String f : List.of("pl_pl", "en_us")) {
            Set<String> s = new TreeSet<>();
            for (Matcher m = key.matcher(Files.readString(Path.of("src/main/resources/assets/krsvisuals/lang/" + f + ".json"))); m.find(); ) s.add(m.group(1));
            found.add(s);
        }
        assertEquals(found.get(0), found.get(1));
    }
}
