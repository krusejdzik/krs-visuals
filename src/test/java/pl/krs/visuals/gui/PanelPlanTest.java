package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.assembly.ClientModules;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.config.ReadySets;
import pl.krs.visuals.module.ModuleCatalog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** Nothing gets lost in the panel: every effect has one place and the lists name things that exist. */
class PanelPlanTest {
    private static final ModuleCatalog CATALOG = ClientModules.catalog();

    private static TreeSet<String> registered() {
        var out = new TreeSet<String>();
        for (var entry : CATALOG.entries()) out.add(entry.key());
        assertTrue(out.size() > 40);
        return out;
    }

    /** Defaults also describe placements in the other build. Only that optional pack may be absent. */
    private static List<String> installed(List<String> known) {
        return Bridges.WATER.pack().isPresent() ? known : known.stream().filter(k -> !k.equals("LivingWater")).toList();
    }

    private static Path sourceOf(String key) {
        var type = CATALOG.entries().stream().filter(e -> e.key().equals(key)).findFirst().orElseThrow().type();
        String path = type.getName().replace('.', '/') + ".java";
        for (String root : List.of("src/main/java", "src/water/java")) {
            Path file = Path.of(root, path);
            if (Files.isRegularFile(file)) return file;
        }
        throw new AssertionError(path);
    }

    @Test
    void everyEffectIsInExactlyOneGroup() throws IOException {
        List<String> placed = new ArrayList<>();
        PanelPlan.GROUPS.forEach(g -> placed.addAll(installed(g.effects())));
        assertEquals(placed.size(), new TreeSet<>(placed).size(), "an effect is listed twice");
        assertEquals(registered(), new TreeSet<>(placed));
    }

    @Test
    void firstSettingsExist() throws IOException {
        for (var e : PanelPlan.FIRST.entrySet()) {
            if (installed(List.of(e.getKey())).isEmpty()) continue;
            String code = Files.readString(sourceOf(e.getKey()));
            // four at once; an effect in two kinds shows only the half that belongs to the chosen one
            assertTrue(e.getValue().size() <= (e.getValue().contains("Kind") ? 6 : 4), e.getKey());
            for (String s : e.getValue()) assertTrue(code.contains("Setting(\"" + s + "\""), e.getKey() + ": " + s);
        }
    }

    @Test
    void readySetsNameDecorationsOnly() throws IOException {
        TreeSet<String> all = registered();
        assertTrue(all.containsAll(installed(ReadySets.DECORATIONS)));
        assertTrue(all.containsAll(PanelPlan.FROM_THE_EYES));
        for (ReadySets s : ReadySets.values()) assertTrue(ReadySets.DECORATIONS.containsAll(s.effects), s.name());
        for (String own : List.of("Theme", "GameMenu", "SharedEffects", "ServerPacks", "CustomSkin", "Zoom", "ViewModel", "SlotLock")) assertFalse(ReadySets.DECORATIONS.contains(own), own);
    }
}
