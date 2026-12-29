package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CrystalModelsTest {
    /** A dozen crystals may stand together, so each look has to stay light. */
    @Test
    void looksAreCheap() {
        for (String name : CrystalModels.NAMES) {
            CrystalModels.Look l = CrystalModels.of(name);
            int faces = 0;
            for (HatModel m : new HatModel[]{l.outer(), l.inner(), l.core()}) if (m != null) faces += m.size();
            assertTrue(faces > 50 && faces < 1800, name + ": " + faces);
        }
    }
}
