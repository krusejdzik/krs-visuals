package pl.krs.visuals.util;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class BoundedTest {
    @TempDir Path temp;

    @Test void strictDocumentsAndLimits() throws Exception {
        assertTrue(Bounded.json("{\"water\":true}").getAsJsonObject().get("water").getAsBoolean());
        for (String invalid : new String[]{"[]{}", "[NaN]", "[Infinity]", "[".repeat(80) + "0" + "]".repeat(80)})
            assertThrows(RuntimeException.class, () -> Bounded.json(invalid));
        assertEquals(5, Bounded.read(new ByteArrayInputStream(new byte[5]), 5).length);
        assertThrows(IOException.class, () -> Bounded.read(new ByteArrayInputStream(new byte[6]), 5));
        Path file = temp.resolve("ustawienia.json");
        Bounded.write(file, "old");
        Bounded.write(file, "woda");
        assertEquals("woda", Bounded.text(file, 4));
        assertThrows(IOException.class, () -> Bounded.text(file, 3));
        try (var all = Files.list(temp)) { assertEquals(1, all.count()); }
    }

    private static byte[] header(int width, int height) {
        return ByteBuffer.allocate(33).putLong(0x89504E470D0A1A0AL).putInt(13).putInt(0x49484452)
                .putInt(width).putInt(height).array();
    }

    @Test void rejectOversizedTexturesBeforeNativeDecode() {
        for (int h : new int[]{64, 32}) assertDoesNotThrow(() -> Png.header(header(64, h), 500, 64, 64, true));
        for (byte[] b : new byte[][]{null, new byte[1], new byte[33], header(-1, 64), header(64, 0), header(Integer.MAX_VALUE, Integer.MAX_VALUE),
                header(63, 64), header(64, 63), header(128, 128), new byte[501]})
            assertThrows(IOException.class, () -> Png.header(b, 500, 64, 64, true));
        assertThrows(IOException.class, () -> Png.header(header(1024, 1024), 500, 64, 64, false));
    }

    @Test void resourceCopiesHaveIndependentLimits() {
        assertThrows(IOException.class, () -> Png.texture(new ByteArrayInputStream(header(2049, 1)), 2048));
        assertThrows(IOException.class, () -> Png.texture(new ByteArrayInputStream(header(1, 4097)), 4096));
        assertThrows(IOException.class, () -> Png.texture(new ByteArrayInputStream(new byte[70_000]), 16));
        assertThrows(IllegalArgumentException.class, () -> Png.texture(new ByteArrayInputStream(new byte[1]), Integer.MAX_VALUE));
    }

    @Test void limitChunkedResponsesAndStopWaitingForSilentBodies() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chunked", e -> {
            try (e) {
                e.sendResponseHeaders(200, 0);
                e.getResponseBody().write(new byte[4000]);
                e.getResponseBody().flush();
                e.getResponseBody().write(new byte[4000]);
            }
        });
        server.createContext("/stall", e -> {
            e.sendResponseHeaders(200, 100);
            e.getResponseBody().write(1);
            e.getResponseBody().flush();
        });
        server.start();
        try (var client = HttpClient.newHttpClient()) {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var chunked = HttpRequest.newBuilder(URI.create(base + "/chunked")).timeout(Duration.ofSeconds(3)).build();
            assertEquals(8000, SmallResponse.get(client, chunked, 8000).body().length);
            assertThrows(IOException.class, () -> SmallResponse.get(client, chunked, 7999));
            var stall = HttpRequest.newBuilder(URI.create(base + "/stall")).timeout(Duration.ofMillis(450)).build();
            assertTimeoutPreemptively(Duration.ofSeconds(3), () -> assertThrows(IOException.class, () -> SmallResponse.get(client, stall, 1000)));
        } finally {
            server.stop(0);
        }
    }
}
