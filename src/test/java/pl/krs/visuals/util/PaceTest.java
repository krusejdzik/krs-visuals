package pl.krs.visuals.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaceTest {
    private static void run(Pace p, double seconds, double fps, int cap) { for (double t = 0; t < seconds; t += 1 / fps) p.count(1 / fps, cap); }

    @Test void stuttersAndLimitsAreNoWeakness() {
        Pace p = new Pace();
        for (int i = 0; i < 60; i++) { run(p, 1, 140, 1000); for (int k = 0; k < 3; k++) p.count(0.12, 1000); }
        assertFalse(p.slow());
        run(p, 60, 60, 60);
        run(p, 60, 30, 30);
        assertFalse(p.slow());
    }

    @Test void aSlowComputerGetsTheLightLookAndKeepsIt() {
        Pace p = new Pace();
        run(p, 30, 40, 1000);
        assertTrue(p.slow());
        assertEquals(1, p.share());
        int changes = 0;
        boolean was = true;
        // fast enough only with the light look
        for (int i = 0; i < 600; i++) { run(p, 1, p.slow() ? 200 : 45, 1000); if (p.slow() != was) { was = !was; changes++; } }
        assertTrue(changes <= 6, "changes: " + changes);
    }

    @Test void theWayBackWorksWithALimitOfFrames() {
        Pace p = new Pace();
        run(p, 30, 40, 120);
        assertTrue(p.slow());
        run(p, 40, 119, 120);
        assertFalse(p.slow());
        assertEquals(0, p.share());
    }
}
