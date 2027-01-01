package pl.krs.visuals.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FrameBudgetTest {
    private final FrameBudget budget = new FrameBudget();
    private long now = 1;

    private void run(int seconds, int fps, int cap, int refresh) {
        for (int i = 0; i < fps * seconds; i++) budget.frame(now += Math.ceilDiv(1_000_000_000L, fps), cap, refresh);
    }

    @Test void menuNeverExceedsTheUsersLimitOrADetectedDisplayRate() {
        assertEquals(30, FrameBudget.menuLimit(30, 144));
        assertEquals(48, FrameBudget.menuLimit(120, 48));
        assertEquals(144, FrameBudget.menuLimit(260, 144));
        assertEquals(240, FrameBudget.menuLimit(260, 360));
        assertEquals(60, FrameBudget.menuLimit(260, 0));
        assertEquals(30, FrameBudget.menuLimit(30, -1));
    }

    @Test void honoursFrameLimitsAndVsync() {
        run(20, 30, 30, 0);
        assertFalse(budget.light());
        run(20, 60, 260, 60);
        assertFalse(budget.light());
        run(20, 40, 40, 144);
        assertFalse(budget.light());
        run(9, 26, 40, 144);
        assertTrue(budget.light());
        run(15, 40, 40, 144);
        assertTrue(budget.light());
        run(12, 40, 40, 144);
        assertFalse(budget.light());
    }

    @Test void requiresSustainedPressureAndRecoversSlowly() {
        run(4, 45, 260, 0);
        assertFalse(budget.light());
        run(3, 45, 260, 0);
        assertTrue(budget.light());
        run(20, 94, 260, 0);
        assertTrue(budget.light());
        run(6, 160, 260, 0);
        assertTrue(budget.light());
        run(4, 160, 260, 0);
        assertFalse(budget.light());
    }

    @Test void isolatedSpikesLoadingMenusAndWorldChanges() {
        for (int i = 0; i < 12; i++) {
            run(1, 100, 260, 0);
            budget.frame(now += 210_000_000, 260, 0);
        }
        assertFalse(budget.light());
        now += 5_000_000_000L;
        run(4, 35, 260, 0);
        budget.pause();
        run(4, 35, 260, 0);
        assertFalse(budget.light());
        run(4, 35, 260, 0);
        assertTrue(budget.light());
        budget.pause();
        assertTrue(budget.light());
        budget.reset();
        assertFalse(budget.light());
    }

    @Test void canRecoverAtLimitsBetweenGoalAndHeadroom() {
        for (int cap : new int[]{91, 100, 110, 119}) {
            run(8, 50, 260, cap);
            assertTrue(budget.light());
            run(26, cap, 260, cap);
            assertFalse(budget.light());
        }
    }

    @Test void recoversFromPressureAtRealisticSoftwareLimiterRates() {
        for (int[] rates : new int[][]{{30, 29}, {60, 57}, {100, 91}, {120, 106}, {130, 112}}) {
            int cap = rates[0], limited = rates[1];
            run(8, 20, cap, 0);
            assertTrue(budget.light());
            run(12, limited, cap, 0);
            assertTrue(budget.light());
            run(18, limited, cap, 0);
            assertFalse(budget.light(), "Frame limit " + cap);
        }
    }

    @Test void slowOrUnevenFramesDoNotTriggerCappedRecovery() {
        run(9, 25, 60, 0);
        run(60, 55, 60, 0);
        assertTrue(budget.light());
        for (int i = 0; i < 1800; i++) {
            // Average above 57 FPS, but every sixth frame is still late.
            budget.frame(now += i % 6 == 0 ? 23_000_000L : 16_000_000L, 60, 0);
        }
        assertTrue(budget.light());
        run(10, 57, 60, 0);
        assertFalse(budget.light());
    }

    private void withWait(int frames, int workMs, int waitMs, int actualLimit) {
        for (int i = 0; i < frames; i++) {
            now += workMs * 1_000_000L;
            long start = now;
            now += waitMs * 1_000_000L;
            budget.waited(actualLimit, start, now);
            budget.frame(now, 60, 0);
        }
    }

    @Test void excludesOversleepWithoutHidingSlowRendering() {
        withWait(600, 5, 14, 60);
        assertFalse(budget.light());
        withWait(400, 23, 1, 60);
        assertTrue(budget.light());
        withWait(1600, 5, 14, 60);
        assertFalse(budget.light());
        run(9, 48, 60, 0);
        assertTrue(budget.light());
    }

    @Test void ignoresAnInactivityLimitAndDiscardsOldWaits() {
        withWait(90, 8, 192, 5);
        assertFalse(budget.light());
        withWait(400, 24, 0, 60);
        assertTrue(budget.light());
        withWait(400, 8, 192, 5);
        assertTrue(budget.light());
        budget.reset();
        run(5, 60, 60, 0);
        for (int i = 0; i < 300; i++) {
            budget.waited(60, now - 20_000_000, now);
            budget.frame(now += 20_000_000L, 60, 0);
        }
        assertTrue(budget.light());
    }

    @Test void canHelpVerySlowHardwareEvenWithMissesLongerThan250ms() {
        run(10, 3, 260, 0);
        assertTrue(budget.light());
        run(11, 144, 260, 0);
        assertFalse(budget.light());
        for (int i = 0; i < 10; i++) {
            run(1, 180, 260, 0);
            budget.frame(now += 490_000_000L, 260, 0);
        }
        assertFalse(budget.light());
    }

    @Test void noOscillationAfterAProbeFailsWithVsync() {
        run(8, 38, 260, 60);
        run(25, 60, 260, 60);
        assertFalse(budget.light());
        run(5, 37, 260, 60);
        run(60, 60, 260, 60);
        assertTrue(budget.light());
    }
}
