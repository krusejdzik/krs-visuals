package pl.krs.visuals.water;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShadesTest {
    private static Shades.Shade biome(String name) { return Shades.of(name, 0x3f76e4, 0.8f); }

    @Test void siltAffectsSwampsAboveAndBelowTheSurface() {
        var swamp = biome("swamp");
        var mangrove = biome("mangrove_swamp");
        var river = biome("river");
        var sea = biome("warm_ocean");
        assertTrue(swamp.clear() < river.clear() && river.clear() < sea.clear());
        assertTrue(mangrove.r() > mangrove.b() && sea.b() > sea.r());
        assertTrue(swamp.waves() < river.waves() && river.waves() < sea.waves());
        assertTrue(Shades.silt(swamp.clear(), 1.91f) > 0.8f);
        assertEquals(0, Shades.silt(river.clear(), 1.91f));
        assertEquals(0, Shades.silt(sea.clear(), 1.91f));
        assertTrue(Shades.silt(swamp.clear(), 0.3f) > Shades.silt(swamp.clear(), 2.6f));
    }

    @Test void customWaterAndUnknownBiomesHaveFiniteBoundedAbsorption() {
        var custom = Shades.of("alien_lake", 0x529e71, 0.6f);
        assertTrue(custom.g() > custom.r() && custom.g() > custom.b());
        for (var shade : java.util.List.of(custom, biome("frozen_ocean"), biome("bayou"), biome(""),
                Shades.of("mod", 0, 0.1f))) {
            assertTrue(shade.clear() > 0 && shade.clear() <= 2);
            assertTrue(shade.r() + shade.g() + shade.b() > 0);
            for (float slider = 0.3f; slider <= 2.61f; slider += 0.1f) {
                float haze = Shades.silt(shade.clear(), slider);
                assertTrue(haze >= 0 && haze <= 1);
            }
        }
    }
}
