package pl.krs.visuals.render;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AroundTest {
    @Test void onlyAFullyUploadedAndCleanRegionCanSkipTheSearch() {
        int[] box = {-7, -2, 5, 1, 2, 13};
        boolean[] dirty = new boolean[256];
        assertTrue(Around.complete(box, dirty, -3, -2, 9));
        assertFalse(Around.complete(box, dirty, -2, -2, 9));
        assertFalse(Around.complete(box, dirty, -3, -1, 9));
        assertFalse(Around.complete(box, dirty, -3, -2, 8));
        for (int i = 0; i < box.length; i++) {
            box[i]++;
            assertFalse(Around.complete(box, dirty, -3, -2, 9));
            box[i]--;
        }
        for (int i = 0; i < dirty.length; i++) {
            dirty[i] = true;
            assertFalse(Around.complete(box, dirty, -3, -2, 9));
            dirty[i] = false;
        }
    }

    /** A look must never leap over a block, and should leap as far as it can. */
    @Test void leapsOverTheLargestEmptyCube() {
        Random random = new Random(7);
        for (int many : new int[]{1, 3, 20, 400}) {
            boolean[][][] block = new boolean[16][16][16];
            Around.clear();
            for (int i = 0; i < many; i++) {
                int x = random.nextInt(16), y = random.nextInt(16), z = random.nextInt(16);
                block[x][y][z] = true;
                Around.fill(x, y, z);
            }
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                int best = 0;
                for (int size = 1; size <= 3; size++) {
                    boolean empty = true;
                    int n = 1 << size;
                    for (int i = 0; i < n * n * n; i++) empty &= !block[(x & -n) + i % n][(y & -n) + i / n % n][(z & -n) + i / n / n];
                    if (empty) best = size;
                }
                assertEquals(best, Around.leap(x, y, z), x + " " + y + " " + z);
            }
        }
    }
}
