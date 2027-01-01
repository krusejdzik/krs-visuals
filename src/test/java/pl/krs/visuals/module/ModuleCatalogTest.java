package pl.krs.visuals.module;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.assembly.ClientModules;
import pl.krs.visuals.bridge.Bridges;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

class ModuleCatalogTest {
    private static final class Sample extends Module {
        Sample() { super("Sample", "", Category.WORLD); }
    }

    private static final class Other extends Module {
        Other() { super("Other", "", Category.WORLD); }
    }

    private final ModulePack.Entry sample = entry(10, Sample.class, () -> {
        throw new AssertionError("A constructor ran during validation");
    });
    private final ModulePack.Section section = section("surface", sample);
    private final ModulePack pack = new ModulePack("water", 1, List.of(section));

    @Test void refusesAmbiguousOwnershipOrRenderOrderBeforeInitialization() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleCatalog(List.of(pack, pack)));
        assertThrows(IllegalArgumentException.class, () -> new ModuleCatalog(List.of(
                new ModulePack("world", 1, List.of(section, section)))));
        assertThrows(IllegalArgumentException.class, () -> new ModuleCatalog(List.of(pack,
                new ModulePack("extra", 1, List.of(section("terrain", entry(20, Sample.class, Sample::new)))))));
        assertThrows(IllegalArgumentException.class, () -> new ModuleCatalog(List.of(pack,
                new ModulePack("extra", 1, List.of(section("terrain", entry(10, Other.class, Other::new)))))));
    }

    @Test void refusesUnknownContractsAndMalformedDeclarations() {
        assertThrows(IllegalArgumentException.class, () -> new ModulePack("water", 2, List.of(section)));
        assertThrows(IllegalArgumentException.class, () -> new ModulePack("../file", 1, List.of(section)));
        assertThrows(IllegalArgumentException.class, () -> new ModulePack("empty", 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> section("empty"));
        assertThrows(IllegalArgumentException.class, () -> entry(-1, Sample.class, Sample::new));
        assertThrows(NullPointerException.class, () -> entry(10, Sample.class, null));
    }

    @Test void freezesDeclarationsAndOrdersAcrossSections() {
        var entries = new ArrayList<>(List.of(entry(2, Other.class, Other::new)));
        var earlier = new ModulePack.Section("early", entries);
        entries.clear();
        var catalog = new ModuleCatalog(List.of(new ModulePack("world", 1, List.of(section, earlier))));
        assertEquals(List.of("Other", "Sample"), catalog.entries().stream().map(ModulePack.Entry::key).toList());
        assertThrows(UnsupportedOperationException.class, () -> catalog.entries().clear());
        assertThrows(UnsupportedOperationException.class, () -> earlier.entries().clear());
        assertThrows(UnsupportedOperationException.class, () -> catalog.packs().clear());
    }

    @Test void preservesProductionDrawingOrderAndProfileKeys() {
        var catalog = ClientModules.catalog();
        var keys = catalog.entries().stream().map(ModulePack.Entry::key).toList();
        assertEquals("Theme", keys.getFirst());
        assertEquals("SlotLock", keys.get(keys.indexOf("Hotbar") + 1));
        assertTrue(keys.indexOf("Rain") < keys.indexOf("Fog"));
        assertTrue(keys.indexOf("LivingSky") < keys.indexOf("Rain"));
        assertTrue(keys.contains("LivingLight"));
        assertTrue(keys.indexOf("Fog") < keys.indexOf("LivingLight"));
        assertTrue(keys.indexOf("LivingLight") < keys.indexOf("GreyWorld"));
        assertTrue(keys.indexOf("MusicPanel") < keys.indexOf("LiveEdit"));
        assertEquals(Bridges.WATER.pack().isPresent(), keys.contains("LivingWater"));
        if (keys.contains("LivingWater")) {
            assertTrue(keys.indexOf("LivingWater") > keys.indexOf("LivingGrass"));
            assertTrue(keys.indexOf("LivingWater") < keys.indexOf("Rain"));
        } else {
            assertFalse(Bridges.WATER.underwater());
            assertDoesNotThrow(Bridges.WATER::leaveWorld);
        }
    }
}
