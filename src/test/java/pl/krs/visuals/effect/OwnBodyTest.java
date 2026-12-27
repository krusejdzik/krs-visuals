package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The body may be left out only when no part of it can reach the picture. */
class OwnBodyTest {
    private static final double PIXEL = 0.9375 / 16, EYES = 1.62;

    /** The smallest angle under the horizon, seen from the side, of a limb in armour that hangs from a joint and swings. */
    private static double lowest(double joint, double top, double bottom, double swing, double shift, double back) {
        double best = 180;
        for (double a = -swing; a <= swing; a += 0.02) for (double z : new double[]{-3, 3}) for (double y : new double[]{-top - 1, bottom + 1}) {
            double ahead = (Math.sin(a) * y + Math.cos(a) * z + shift) * PIXEL - back, down = EYES - (joint - Math.cos(a) * y + Math.sin(a) * z) * PIXEL;
            best = Math.min(best, Math.toDegrees(Math.atan2(down, ahead)));
        }
        return best;
    }

    @Test
    void nothingSeenIsLeftOut() {
        for (double back = 0.15; back < 0.51; back += 0.05) for (double run = 0; run <= 1; run += 0.1) {
            // arms hang from 22, legs from 12, both to 1.0 and 1.4 radians in the fastest run; a blow turns the shoulders by a pixel
            double body = Math.min(lowest(22, 2, 10, 0.05 + run, 1, back), Math.min(lowest(12, 0, 12, 1.4 * run, 0, back), lowest(24, 0, 12, 0, 0, back)));
            for (double half = 15; half <= 60; half += 5) for (double pitch = -90; pitch <= 90; pitch += 0.5)
                if (OwnBody.hidden(pitch, half, back, run)) assertTrue(pitch + half < body - 1, "back " + back + ", pitch " + pitch + ", half " + half + ", body from " + body);
        }
        assertTrue(OwnBody.hidden(0, 35, 0.30, 1));
        assertFalse(OwnBody.hidden(30, 35, 0.30, 1));
    }
}
