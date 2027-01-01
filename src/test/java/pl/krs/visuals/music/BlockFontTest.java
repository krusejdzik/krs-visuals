package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlockFontTest {
    @Test void supportsRegularAndHighResolutionAtlases() {
        assertEquals(8, BlockFont.cellWidth(128, 128, 16, 16, 8, 7));
        assertEquals(8, BlockFont.cellWidth(1024, 1024, 16, 16, 8, 7));
        assertEquals(4, BlockFont.cellWidth(64, 128, 16, 16, 8, 7));
    }

    @Test void boundsTheNumberOfPixelsToReadForBitmapLetters() {
        assertEquals(0, BlockFont.cellWidth(128, 128, 16, 129, 8, 7));
        assertEquals(0, BlockFont.cellWidth(128, 128, 16, 16, Integer.MAX_VALUE, 7));
        assertEquals(0, BlockFont.cellWidth(128, 128, 16, 16, 8, 50));
        assertEquals(0, BlockFont.cellWidth(128, 128, 0, 0, 8, 7));
        assertEquals(0, BlockFont.cellWidth(128, 128, 128, 128, 128, 7));
        assertEquals(0, BlockFont.cellWidth(4096, 1, 1, 1, 4, 2));
    }
}
