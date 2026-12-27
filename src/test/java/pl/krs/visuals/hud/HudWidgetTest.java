package pl.krs.visuals.hud;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudWidgetTest {
    private static final int M = HudWidget.MARGIN;

    private static int[] bar(int sw, int sh) { return new int[]{(sw - 184) / 2, sh - 50, 184, 50}; }
    private static boolean meet(int[] a, int[] b) { return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3]; }

    /** The song card and then the armour, both at home in the lower right corner, on every size of the screen people have. */
    @Test
    void nothingOverlaps() {
        for (int[] s : new int[][]{{1720, 720}, {960, 540}, {640, 360}, {480, 270}, {455, 256}, {427, 240}}) {
            List<int[]> taken = new ArrayList<>(List.of(bar(s[0], s[1])));
            int[] card = HudWidget.free(new int[]{s[0] - M - 168, s[1] - M - 61, 168, 61}, taken, s[0], s[1]);
            assertFalse(meet(card, taken.getFirst()), s[0] + "x" + s[1]);
            taken.add(card);
            int[] armour = HudWidget.free(new int[]{s[0] - M - 72, s[1] - M - 107, 72, 107}, taken, s[0], s[1]);
            for (int[] q : taken) assertFalse(meet(armour, q), s[0] + "x" + s[1]);
            for (int[] b : List.of(card, armour)) assertTrue(b[0] >= 0 && b[1] >= 0 && b[0] + b[2] <= s[0] && b[1] + b[3] <= s[1], s[0] + "x" + s[1]);
        }
    }

    @Test
    void staysWhenFreeOrWhenThereIsNoRoom() {
        int[] home = {846, 427, 108, 107};
        assertArrayEquals(home, HudWidget.free(home, List.of(bar(960, 540)), 960, 540));
        assertArrayEquals(home, HudWidget.free(home, List.of(new int[]{0, 0, 960, 540}), 960, 540));
    }

    /** At the top the way is down. */
    @Test
    void movesAwayFromItsEdge() {
        assertArrayEquals(new int[]{6, 60, 80, 40}, HudWidget.free(new int[]{6, 6, 80, 40}, List.of(new int[]{6, 6, 60, 50}), 960, 540));
    }
}
