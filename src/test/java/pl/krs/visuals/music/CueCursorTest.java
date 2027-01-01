package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.bridge.MusicBridge;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CueCursorTest {
    @Test void perWordTimesAreRelativeAndAChangeIsReportedOnce() {
        var cursor = new CueCursor();
        var rows = List.of(new Lyrics.Line(60, "one two", new double[]{0, 0.5, 1}), new Lyrics.Line(62, "   "));
        assertNull(cursor.read(rows, 59, -1));
        assertEquals(new MusicBridge.Cue(0, "one"), cursor.read(rows, 60.25, -1));
        assertNull(cursor.read(rows, 60.45, 0));
        assertEquals(new MusicBridge.Cue(1, "two"), cursor.read(rows, 60.5, 0));
        assertNull(cursor.read(rows, 63, 1));
        assertEquals("one", cursor.read(rows, 60, 1).word());
    }

    @Test void seekingThroughTiesAndChangingTheSourceCannotReuseText() {
        var cursor = new CueCursor();
        var rows = List.of(new Lyrics.Line(1, "A"), new Lyrics.Line(1, "B  C"));
        assertEquals("B", cursor.read(rows, 1.01, -1).word());
        assertEquals("C", cursor.read(rows, 3.2, -1).word());
        assertEquals("D", cursor.read(List.of(new Lyrics.Line(1, "D")), 1.1, -1).word());
        assertNull(cursor.read(null, 3.5, -1));
        assertNull(cursor.read(rows, Double.NaN, -1));
        assertNull(cursor.read(List.of(), 0, -1));
    }
}
