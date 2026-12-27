package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The parts of the wheel are cut out quickly; every pixel has to be the one the plain formula gives. */
class EmoteWedgeTest {
    private static int plain(int r, int n, int x, int y) {
        double in = r * 0.44, gap = r * 0.012, round = r * 0.055, half = Math.PI / 8, mid = (r + in) / 2, wide = (r - in) / 2 - 1;
        double dx = x + 0.5 - r, dy = r - y - 0.5, d = Math.hypot(dx, dy);
        if (d > r || d < in - 1) return 0;
        double a = Math.atan2(dx, dy) - n * 2 * half;
        a = Math.abs(a - Math.rint(a / (2 * Math.PI)) * 2 * Math.PI);
        if (a > half * 1.05) return 0;
        double qx = gap - d * Math.sin(half - a) + round, qy = Math.abs(d - mid) - wide + round;
        double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - round;
        return (int) Math.round(255 * Math.max(0, Math.min(1, 0.5 - sd)));
    }

    @Test
    void everyPixelStays() {
        for (int r : new int[]{53, 211, 238, 475, 598, 700}) for (int n = 0; n < 8; n++) {
            EmoteWedge q = EmoteWedge.of(r, n, 8);
            for (int y = 0; y < 2 * r; y++) for (int x = 0; x < 2 * r; x++) {
                int col = x - q.x(), row = y - q.y();
                int got = col < 0 || row < 0 || col >= q.w() || row >= q.h() ? 0 : q.alpha()[row * q.w() + col] & 255;
                if (got != plain(r, n, x, y)) fail("r " + r + ", part " + n + ", pixel " + x + " " + y + ": " + got + " and not " + plain(r, n, x, y));
            }
        }
    }
}
