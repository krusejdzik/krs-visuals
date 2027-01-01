package pl.krs.visuals.screen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.krs.visuals.screen.GameMenu.Last;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LastGameTest {
    @TempDir Path temp;

    @Test void preservesUnicodeAndUnderstandsTheOldPropertiesFormat() throws IOException {
        Path file = temp.resolve("last.properties");
        var world = new Last("world", "Łąka (2)", "Łódź i las");
        world.write(file);
        assertEquals(world, Last.read(file));
        Files.writeString(file, "kind=server\nid=localhost\\:25565\nname=Mój serwer\n");
        assertEquals(new Last("server", "localhost:25565", "Mój serwer"), Last.read(file));
        assertTrue(new Last("server", "[::1]:25565", "Local").valid());
    }

    @Test void onlyOneWorldFolderOrAnActualServerAddress() throws IOException {
        for (String id : new String[]{"", " ", ".", "..", ".. ", "/tmp", "a/b", "a\\b", "C:level", "file\nname"})
            assertFalse(new Last("world", id, "Test").valid(), id);
        for (String id : new String[]{"", "a b", "a/b", "localhost:65536"})
            assertFalse(new Last("server", id, "Test").valid(), id);
        Path file = temp.resolve("last.properties");
        Files.writeString(file, "kind=unknown\nid=localhost\n");
        assertNull(Last.read(file));
        Files.writeString(file, "kind=world\nid=.." + "/other\n");
        assertNull(Last.read(file));
        Files.write(file, new byte[16385]);
        assertThrows(IOException.class, () -> Last.read(file));
    }
}
