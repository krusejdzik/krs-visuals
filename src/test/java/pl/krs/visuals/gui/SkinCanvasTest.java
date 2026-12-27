package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The painter of windows and the reading of the game's pictures, on small ones drawn here. */
class SkinCanvasTest {
    @Test
    void roundedShapeIsFullInsideAndEmptyInCorners() {
        SkinCanvas c = new SkinCanvas(200, 120);
        c.round(0, 0, 200, 120, 24, 0x80FFFFFF, 0x80FFFFFF);
        assertEquals(0, c.c[0]);
        for (int y = 30; y < 90; y++) for (int x = 0; x < 200; x++) assertEquals(0x80FFFFFF, c.c[y * 200 + x], x + "," + y);
        for (int x = 30; x < 170; x++) assertEquals(0x80FFFFFF, c.c[x]);
    }

    @Test
    void ringLeavesTheMiddleAlone() {
        SkinCanvas c = new SkinCanvas(200, 120);
        c.ring(0, 0, 200, 120, 24, 2, 0xFFFFFFFF, 0xFFFFFFFF);
        for (int x = 40; x < 160; x++) for (int y : new int[]{0, 1, 118, 119}) assertEquals(0xFFFFFFFF, c.c[y * 200 + x], x + "," + y);
        for (int y = 40; y < 80; y++) for (int x : new int[]{0, 1, 198, 199}) assertEquals(0xFFFFFFFF, c.c[y * 200 + x], x + "," + y);
        for (int y = 4; y < 116; y++) assertEquals(0, c.c[y * 200 + 100]);
    }

    /** A window of 60x40 with one slot, in the greys of the game. */
    private static int[] window() {
        int w = 60, h = 40;
        int[] p = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = WindowPlan.PANEL;
            if (y == 0 || x == 0 || y == h - 1 || x == w - 1) c = WindowPlan.EDGE;
            else if (y < 3 || x < 3) c = WindowPlan.LIGHT;
            else if (y > h - 4 || x > w - 4) c = WindowPlan.SHADE;
            int sx = x - 20, sy = y - 10;
            if (sx >= 0 && sy >= 0 && sx < 18 && sy < 18) c = (sx == 0 && sy < 17) || (sy == 0 && sx < 17) ? WindowPlan.DARK : sx == 17 && sy > 0 || sy == 17 && sx > 0 ? WindowPlan.LIGHT : WindowPlan.HOLLOW;
            p[y * w + x] = 0xFF000000 | c;
        }
        return p;
    }

    @Test
    void findsTheSlotAndNothingElse() {
        WindowPlan p = WindowPlan.read(window(), 60, 40, true);
        assertNotNull(p);
        assertEquals(1, p.hollows.size());
        int[] s = p.hollows.getFirst();
        assertTrue(s[0] == 20 && s[1] == 10 && s[2] == 18 && s[3] == 18);
        for (int c : p.rest) assertEquals(0, c);
    }

    @Test
    void picturesOfPacksStayAsTheyAre() {
        int[] p = window();
        for (int i = 0; i < p.length; i++) p[i] = p[i] & 0xFF00FF00 | 0x300010;
        assertNull(WindowPlan.read(p, 60, 40, true));
    }
}
