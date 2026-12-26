package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuelTest {
    @Test
    void endsByItself() {
        assertTrue(Duel.still(100 + Duel.LASTS, 100));
        assertTrue(Duel.still(100 + Duel.LASTS, 99 + Duel.LASTS));
        assertFalse(Duel.still(100 + Duel.LASTS, 100 + Duel.LASTS));
    }

    @Test
    void doesNotSurviveADeath() { assertFalse(Duel.still(50_000, 3)); }
}
