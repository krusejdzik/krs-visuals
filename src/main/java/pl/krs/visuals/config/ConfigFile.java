package pl.krs.visuals.config;

import com.google.gson.JsonObject;
import pl.krs.visuals.util.Bounded;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Arrays;

/** Never overwrite unreadable settings at shutdown. Preserve invalid but readable data verbatim. */
final class ConfigFile {
    private static final int LIMIT = 2 << 20;
    private final Path path;
    private boolean readOnly;
    private byte[] damaged;

    ConfigFile(Path path) { this.path = path; }

    JsonObject load() throws IOException {
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return null;
        readOnly = true;
        byte[] bytes = Bounded.read(path, LIMIT);
        readOnly = false;
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            JsonObject root = Bounded.json(text).getAsJsonObject();
            if (!root.has("modules") || !root.get("modules").isJsonObject()) throw new IOException("missing modules");
            return root;
        } catch (IOException | RuntimeException invalid) {
            damaged = bytes;
            throw new IOException("invalid settings", invalid);
        }
    }

    void save(String text) throws IOException {
        if (readOnly) throw new IOException("settings could not be read");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > LIMIT) throw new IOException("settings too large");
        Files.createDirectories(path.getParent());
        if (damaged != null) {
            if (!Arrays.equals(damaged, Bounded.read(path, LIMIT))) throw new IOException("settings changed on disk");
            Path backup = Files.createTempFile(path.getParent(), "krsvisuals-", ".broken");
            Bounded.write(backup, damaged);
            damaged = null;
        }
        Bounded.write(path, bytes);
    }
}
