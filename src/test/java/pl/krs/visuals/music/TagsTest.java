package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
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
