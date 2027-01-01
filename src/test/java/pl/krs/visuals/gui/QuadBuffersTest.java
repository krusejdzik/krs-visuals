package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuadBuffersTest {
    @Test void delayedShapesRemainIndependentUntilTheirOwnFrameEnds() {
        var main = new QuadBuffers();
        var other = new QuadBuffers();
        var first = main.take();
        first.at[0] = 3.25f;
        first.tint[1] = 0xFFAABBCC;
        first.grow();
        assertNotSame(first, main.take());
        assertNotSame(first, other.take());
        other.clear();
        assertNotSame(first, main.take());
        assertEquals(3.25f, first.at[0]);
        assertEquals(0xFFAABBCC, first.tint[1]);
        main.clear();
        assertSame(first, main.take());
    }

    @Test void largeAndOverflowBatchesAreNotRetained() {
        var pool = new QuadBuffers();
        var large = pool.take();
        for (int i = 0; i < 4; i++) large.grow();
        for (int i = 1; i < 256; i++) pool.take();
        var extra = pool.take();
        assertNotSame(extra, pool.take());
        pool.clear();
        assertNotSame(large, pool.take());
        for (int i = 1; i < 256; i++) pool.take();
        assertNotSame(extra, pool.take());
    }
}
