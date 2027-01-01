package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TagsTest {
    @TempDir Path dir;

    private static void frame(ByteArrayOutputStream out, String id, String text) {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        out.writeBytes(id.getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(new byte[]{0, 0, 0, (byte) (b.length + 1), 0, 0, 3});
        out.writeBytes(b);
    }

    @Test
    void readsTitleAndArtist() throws Exception {
        var frames = new ByteArrayOutputStream();
        frame(frames, "TIT2", "Zażółć");
        frame(frames, "TPE1", "Zespół");
        var file = new ByteArrayOutputStream();
        file.writeBytes(new byte[]{'I', 'D', '3', 4, 0, 0, 0, 0, 0, (byte) frames.size()});
        file.writeBytes(frames.toByteArray());
        file.writeBytes(new byte[256]);
        Tags t = Tags.read(Files.write(dir.resolve("a.mp3"), file.toByteArray()), true);
        assertEquals("Zażółć", t.title);
        assertEquals("Zespół", t.artist);
    }

    @Test
    void takesTheNameOfTheFileWhenThereAreNoTags() throws Exception {
        Tags t = Tags.read(Files.write(dir.resolve("Zespół - Piosenka.mp3"), new byte[64]), false);
        assertEquals("Piosenka", t.title);
        assertEquals("Zespół", t.artist);
    }

    @Test
    void skipsLargeArtworkAndFindsLaterTextFrames() throws Exception {
        var frames = new ByteArrayOutputStream();
        frames.writeBytes(new byte[]{'A', 'P', 'I', 'C', 0, 16, 0, 0, 0, 0});
        frames.writeBytes(new byte[1 << 20]);
        frame(frames, "TIT2", "Próba");
        frame(frames, "TPE1", "Plik testowy");
        var file = new ByteArrayOutputStream();
        int n = frames.size();
        file.writeBytes(new byte[]{'I', 'D', '3', 3, 0, 0, (byte) (n >>> 21), (byte) (n >>> 14 & 127),
                (byte) (n >>> 7 & 127), (byte) (n & 127)});
        file.writeBytes(frames.toByteArray());
        Tags t = Tags.read(Files.write(dir.resolve("a.mp3"), file.toByteArray()), false);
        assertEquals("Próba", t.title);
        assertEquals("Plik testowy", t.artist);
        assertNull(t.cover);
    }

    @Test
    void readsOldUnsynchronisedFramesAndRejectsTruncation() throws Exception {
        var file = new ByteArrayOutputStream();
        file.writeBytes(new byte[]{'I', 'D', '3', 3, 0, -128, 0, 0, 0, 27,
                'A', 'P', 'I', 'C', 0, 0, 0, 3, 0, 0, 0, -1, 0, 1});
        frame(file, "TIT2", "OK");
        var p = Files.write(dir.resolve("old.mp3"), file.toByteArray());
        assertEquals("OK", Tags.read(p, false).title);
        Files.write(p, java.util.Arrays.copyOf(file.toByteArray(), file.size() - 1));
        assertEquals("old", Tags.read(p, false).title);
    }

    @Test
    void helperInputHasAHardLimitAndAcceptsBothLineEndings() throws Exception {
        try (var in = new BufferedReader(new StringReader("first\r\nsecond\nlast"))) {
            assertEquals("first", NowPlaying.line(in));
            assertEquals("second", NowPlaying.line(in));
            assertEquals("last", NowPlaying.line(in));
            assertNull(NowPlaying.line(in));
        }
        try (var in = new BufferedReader(new StringReader("x".repeat(128 * 1024 + 1)))) {
            assertThrows(IOException.class, () -> NowPlaying.line(in));
        }
    }

    @Test
    void survivesBrokenFiles() throws Exception {
        Random r = new Random(7);
        for (int i = 0; i < 300; i++) {
            byte[] b = new byte[r.nextInt(400)];
            r.nextBytes(b);
            if (b.length > 10) System.arraycopy(new byte[]{'I', 'D', '3', (byte) (2 + i % 3)}, 0, b, 0, 4);
            Path p = Files.write(dir.resolve("b" + i + ".mp3"), b);
            assertDoesNotThrow(() -> Tags.read(p, true));
        }
    }
}
