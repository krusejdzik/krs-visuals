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

    /** How deep, in pixels, a hand and its forearm go into the head; a shoulder may touch it. */
    private static double inHead(DancePose p, int part) {
        int side = part == DancePose.RIGHT_ARM ? 1 : -1;
        var head = new org.joml.Quaterniond().rotationZYX(p.roll[0], p.yaw[0], p.pitch[0]).conjugate();
        var arm = new org.joml.Quaterniond().rotationZYX(p.roll[part], p.yaw[part], p.pitch[part]);
        double deep = 0;
        for (double x = -3; x <= 1; x++) for (double z = -2; z <= 2; z++) for (double y = 4; y <= 10; y += 0.5) {
            var v = new org.joml.Vector3d(x * side, y, z);
            if (y > 4) v.sub(0, 4, 2).rotateX(-p.bend[part]).add(0, 4, 2);
            arm.transform(v).add(-5 * side, 2 - p.lift[part - 2], -p.fore[part - 2]);
            head.transform(v);
            deep = Math.max(deep, Math.min(Math.min(4 - Math.abs(v.x), 4 - Math.abs(v.z)), Math.min(-v.y, v.y + 8)));
        }
        return deep;
    }

    @Test
    void handsStayOutOfTheFace() {
        DancePose p = new DancePose();
        var bad = new StringBuilder();
        for (int i = 0; i < EmoteMoves.ALL.size(); i++) {
            double worst = 0, when = 0;
            double end = EmoteMoves.ALL.get(i).lasts();
            for (double t = 0; t < (end > 0 ? end : 6); t += 0.05) {
                EmoteMoves.pose(i, t, p);
                double d = Math.max(inHead(p, DancePose.RIGHT_ARM), inHead(p, DancePose.LEFT_ARM));
                if (d > worst) { worst = d; when = t; }
            }
            // an arm put straight up brushes the side of the head; lying, the head rests on the hands, and the last one is a dance
            if (i != EmoteMoves.DISCO && i != EmoteMoves.LIE && worst > (EmoteMoves.nearFace(i) ? 0.6 : 1.15)) bad.append(String.format(java.util.Locale.ROOT, "%n%s %.1f px at %.2f", EmoteMoves.ALL.get(i).name(), worst, when));
        }
        assertEquals("", bad.toString());
    }

    @Test
    void theHandComesWhereItIsSent() {
        DancePose p = new DancePose();
        for (int side : new int[]{1, -1}) for (double[] at : new double[][]{{-7, -5.6, -4.2}, {-1, 6, -7}, {-10.4, -4.4, -0.6}}) {
            EmoteMoves.reach(p, side, at[0] * side, at[1], at[2], -side, 0.5, 0);
            int part = side > 0 ? DancePose.RIGHT_ARM : DancePose.LEFT_ARM;
            var v = new org.joml.Vector3d(-side, 9, 0).sub(0, 4, 2).rotateX(-p.bend[part]).add(0, 4, 2);
            new org.joml.Quaterniond().rotationZYX(p.roll[part], p.yaw[part], p.pitch[part]).transform(v).add(-5 * side, 2 - p.lift[part - 2], -p.fore[part - 2]);
            assertEquals(0, v.distance(at[0] * side, at[1], at[2]), 0.05);
        }
    }
}
