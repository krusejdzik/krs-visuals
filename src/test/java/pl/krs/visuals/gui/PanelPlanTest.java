package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.config.ReadySets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Nothing gets lost in the panel: every effect has one place and the lists name things that exist. */
class PanelPlanTest {
    private static final Path EFFECTS = Path.of("src/main/java/pl/krs/visuals/effect");

    private static TreeSet<String> registered() throws IOException {
        TreeSet<String> out = new TreeSet<>();
        for (String row : Files.readAllLines(EFFECTS.resolve("Effects.java"))) {
            Matcher m = Pattern.compile("^\\s*ModuleManager\\.register\\(new (\\w+)\\(\\)\\)").matcher(row);
            if (m.find()) out.add(m.group(1));
        }
        assertTrue(out.size() > 40);
        return out;
    }

    @Test
    void everyEffectIsInExactlyOneGroup() throws IOException {
        List<String> placed = new ArrayList<>();
        PanelPlan.GROUPS.forEach(g -> placed.addAll(g.effects()));
        assertEquals(placed.size(), new TreeSet<>(placed).size(), "an effect is listed twice");
        assertEquals(registered(), new TreeSet<>(placed));
    }

    @Test
    void firstSettingsExist() throws IOException {
        for (var e : PanelPlan.FIRST.entrySet()) {
            String code = Files.readString(EFFECTS.resolve(e.getKey() + ".java"));
            // four at once; an effect in two kinds shows only the half that belongs to the chosen one
            assertTrue(e.getValue().size() <= (e.getValue().contains("Kind") ? 6 : 4), e.getKey());
            for (String s : e.getValue()) assertTrue(code.contains("Setting(\"" + s + "\""), e.getKey() + ": " + s);
        }
    }

    @Test
    void readySetsNameDecorationsOnly() throws IOException {
        TreeSet<String> all = registered();
        assertTrue(all.containsAll(ReadySets.DECORATIONS));
        assertTrue(all.containsAll(PanelPlan.FROM_THE_EYES));
        for (ReadySets s : ReadySets.values()) assertTrue(ReadySets.DECORATIONS.containsAll(s.effects), s.name());
        for (String own : List.of("Theme", "GameMenu", "SharedEffects", "ServerPacks", "CustomSkin", "Zoom", "ViewModel")) assertFalse(ReadySets.DECORATIONS.contains(own), own);
    }
}
