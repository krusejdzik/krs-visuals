package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.util.Pl;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class EmoteMovesTest {
    @Test
    void everyPageOfTheWheelIsFull() {
        assertEquals(EmoteMoves.PAGES.length * EmoteMoves.EACH, EmoteMoves.ALL.size());
    }

    @Test
    void namesAreKeysAndHavePolishTexts() {
        var seen = new HashSet<String>();
        for (var e : EmoteMoves.ALL) {
            assertTrue(seen.add(e.name()), e.name());
            assertFalse(e.name().contains(","), "the wheel is stored with commas");
            assertTrue(Pl.has(e.name()), e.name());
            assertEquals(e, EmoteMoves.ALL.get(EmoteMoves.find(e.name())));
        }
        assertEquals(-1, EmoteMoves.find("nie ma takiej"));
        assertEquals(-1, EmoteMoves.find(""));
    }

    @Test
    void posesAreNumbersAtEveryMoment() {
        DancePose p = new DancePose();
        for (int i = 0; i < EmoteMoves.ALL.size(); i++) for (double t = 0; t < 12; t += 0.05) {
            EmoteMoves.pose(i, t, p);
            float sum = p.up + p.side + p.ahead + p.turn + p.flip + p.lean;
            for (int k = 0; k < p.pitch.length; k++) sum += p.pitch[k] + p.yaw[k] + p.roll[k];
            assertTrue(Float.isFinite(sum), EmoteMoves.ALL.get(i).name() + " at " + t);
            assertTrue(p.up > -1.6 && p.up < 1.8, EmoteMoves.ALL.get(i).name() + " leaves the ground too far: " + p.up);
        }
    }
}
