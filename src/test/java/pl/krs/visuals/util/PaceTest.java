package pl.krs.visuals.util;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.render.FrameBudget;

import static org.junit.jupiter.api.Assertions.*;

class PaceTest {
    private static final class Sample {
        final FrameBudget budget = new FrameBudget();
        final Pace transition = new Pace();
        long now = 1;
        float share;
        void count(double seconds, int cap) {
            budget.frame(now += Math.round(seconds * 1e9), cap, 0);
            share = transition.update(seconds, budget.light());
        }
        boolean slow() { return budget.light(); }
        float share() { return share; }
    }

    @Test void boundedTransitionAndManualChoice() {
        Pace p = new Pace();
        assertEquals(0.5f, p.update(0.75, true));
        assertEquals(0.5f, p.update(0, true));
        assertEquals(0.5f, p.update(5, false));
        assertEquals(1f, p.select(true));
        assertEquals(0f, p.select(false));
    }

    private static void run(Sample p, double seconds, double fps, int cap) { for (double t = 0; t < seconds; t += 1 / fps) p.count(1 / fps, cap); }

    @Test void stuttersAndLimitsAreNoWeakness() {
        Sample p = new Sample();
        for (int i = 0; i < 60; i++) { run(p, 1, 140, 1000); for (int k = 0; k < 3; k++) p.count(0.12, 1000); }
        assertFalse(p.slow());
        run(p, 60, 60, 60);
        run(p, 60, 30, 30);
        assertFalse(p.slow());
    }

    @Test void aSlowComputerGetsTheLightLookAndKeepsIt() {
        Sample p = new Sample();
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
        Sample p = new Sample();
        run(p, 30, 40, 120);
        assertTrue(p.slow());
        run(p, 40, 119, 120);
        assertFalse(p.slow());
        assertEquals(0, p.share());
    }
}
