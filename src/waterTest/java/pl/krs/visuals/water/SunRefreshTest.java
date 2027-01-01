package pl.krs.visuals.water;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SunRefreshTest {
    @Test void highFpsDoesNotMultiplyShadowTraces() {
        for (boolean light : new boolean[]{false, true}) {
            SunRefresh refresh = new SunRefresh();
            int updates = 0;
            for (int ms = 0; ms < 1000; ms++) {
                if (refresh.due(ms * 1_000_000L, false, light)) updates++;
            }
            assertEquals(light ? 10 : 20, updates);
        }
    }

    @Test void lowFpsStillSpreadsWorkAndTeleportsBypassBothLimits() {
        SunRefresh refresh = new SunRefresh();
        assertTrue(refresh.due(0, false, false));
        for (int n = 1; n <= 10; n++) assertEquals(n % 5 == 0, refresh.due(n * 90_000_000L, false, true));
        assertTrue(refresh.due(900_000_001L, true, true));
        assertFalse(refresh.due(900_000_002L, false, false));
        assertTrue(refresh.due(900_000_003L, true, false));
    }
}
