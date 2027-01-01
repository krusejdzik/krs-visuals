package pl.krs.visuals.metrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FrameWindowTest {
    private static final long SECOND = 1_000_000_000L;
    private static final long START = 5 * SECOND;

    private static FrameWindow warm() {
        var w = new FrameWindow("1.0.5", Sample.Group.THREADS);
        assertTrue(w.needsContext(0));
        w.context(0, true, 1);
        for (long now = 0; now <= START; now += SECOND) assertNull(w.frame(now));
        assertEquals(0, w.seconds());
        return w;
    }

    private static Sample measure(long dt) {
        var w = warm();
        for (long n = 1; n <= 12000; n++) {
            Sample result = w.frame(START + n * dt);
            if (result != null) {
                assertTrue(n * dt >= 60 * SECOND);
                return result;
            }
        }
        throw new AssertionError("Sample did not finish");
    }

    @Test void displayedFrameTimesKeepWaitsAndUseHalfOpenBins() {
        assertEquals(new Sample("1.0.5", true, Sample.Group.THREADS, 1, 4, 1), measure(10_000_000));
        assertEquals(6, measure(5_000_000).fps());
        assertEquals(0, measure(50_000_000).fps());
        assertEquals(1, measure(8_000_000).p99());
        assertEquals(2, measure(12_000_000).p99());
        assertEquals(3, measure(17_000_000).p99());
        assertEquals(4, measure(25_000_000).p99());
        assertEquals(5, measure(34_000_000).p99());
        assertEquals(6, measure(50_000_000).p99());
    }

    @Test void p99IsTheNearestRankAcrossAllFrames() {
        for (int slow : new int[]{1, 2}) {
            FrameWindow w = warm();
            long now = START;
            Sample result = null;
            // Each block of 100 averages 10 ms and has exactly one or two outliers.
            for (int i = 0; i < 6000; i++) {
                int ms = i % 100 < slow ? 40 : i % 100 < slow * 11 ? 7 : 10;
                now += ms * 1_000_000L;
                result = w.frame(now);
                if (i < 5999) assertNull(result);
            }
            assertNotNull(result);
            assertEquals(slow == 1 ? 1 : 5, result.p99());
        }
    }

    @Test void pausesAndLongGapsDoNotBecomeSlowFrames() {
        FrameWindow w = warm();
        for (int i = 1; i <= 20; i++) w.frame(START + i * SECOND);
        assertEquals(20, w.seconds());
        w.pause();
        for (int i = 50; i <= 55; i++) w.frame(i * SECOND);
        w.frame(95 * SECOND);
        assertEquals(20, w.seconds());
        w.frame(96 * SECOND);
        w.frame(96 * SECOND);
        assertEquals(20, w.seconds());
        w.context(96 * SECOND, true, 1);
        assertEquals(20, w.seconds());
        w.context(96 * SECOND, false, 1);
        assertEquals(0, w.seconds());
        for (int i = 96; i <= 106; i++) w.frame(i * SECOND);
        assertEquals(5, w.seconds());
        w.context(106 * SECOND, false, 2);
        assertEquals(0, w.seconds());
        w.reset();
        assertTrue(w.needsContext(107 * SECOND));
        assertNull(w.frame(107 * SECOND));
    }

    @Test void hardwareAndClientSettingsOnlyHaveBroadRanges() {
        assertEquals(0, Sample.Group.threads(4));
        assertEquals(1, Sample.Group.threads(5));
        assertEquals(1, Sample.Group.threads(8));
        assertEquals(2, Sample.Group.threads(9));
        assertEquals(0, Sample.Group.pixels(1280, 720));
        assertEquals(1, Sample.Group.pixels(1920, 1080));
        assertEquals(2, Sample.Group.pixels(3840, 2160));
        assertEquals(2, Sample.Group.pixels(65536, 65536));
        assertEquals(0, Sample.Group.view(8));
        assertEquals(1, Sample.Group.view(12));
        assertEquals(2, Sample.Group.view(17));
    }
}
