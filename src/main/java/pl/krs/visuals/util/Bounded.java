package pl.krs.visuals.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Limits apply while reading, including streams without a length and files that grow after being opened. */
public final class Bounded {
    private Bounded() {}

    public static byte[] read(InputStream in, int limit) throws IOException {
        byte[] bytes = in.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("size limit exceeded");
        return bytes;
    }

    public static byte[] read(Path file, int limit) throws IOException {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("expected a regular file");
        try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            return read(in, limit);
        }
    }

    public static String text(Path file, int limit) throws IOException {
        return new String(read(file, limit), StandardCharsets.UTF_8);
    }

    public static JsonElement json(String text) {
        try (var in = new JsonReader(new StringReader(text))) {
            in.setNestingLimit(64);
            in.setStrictness(Strictness.STRICT);
            JsonElement value = JsonParser.parseReader(in);
            if (in.peek() != JsonToken.END_DOCUMENT) throw new JsonSyntaxException("unexpected trailing data");
            return value;
        } catch (IOException e) {
            throw new JsonSyntaxException(e);
        }
    }

    /** Publish complete settings in one move. A linked file is never followed or overwritten. */
    public static void write(Path file, String text) throws IOException {
        write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    public static void write(Path file, byte[] data) throws IOException {
        if (Files.isSymbolicLink(file)) throw new IOException("linked settings file");
        Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), ".krs-", ".tmp");
        try {
            Files.write(tmp, data, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
