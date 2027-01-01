package pl.krs.visuals.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WindowSizeTest {
    @Test void boundsTheScaledSurfaceBeforeAllocating() {
        assertTrue(WindowArt.fits(176, 222, 4));
        assertTrue(WindowArt.fits(176, 222, 12));
        assertTrue(WindowArt.fits(2000, 2000, 2));
        assertFalse(WindowArt.fits(2001, 2000, 2));
        assertFalse(WindowArt.fits(Integer.MAX_VALUE, Integer.MAX_VALUE, 32));
        assertFalse(WindowArt.fits(256, 256, Integer.MAX_VALUE));
        assertFalse(WindowArt.fits(-1, -1, 1));
    }
}
