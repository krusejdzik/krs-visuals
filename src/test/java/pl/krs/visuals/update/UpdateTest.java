package pl.krs.visuals.update;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** A new version is taken only when it is newer, signed and whole, and a failed change leaves the old file. */
class UpdateTest {
    @TempDir Path dir;

    private static String list(String version) {
        return "{\"schema\":1,\"released\":true,\"requires\":{\"minecraft\":\"1.21.11\",\"loaderVersion\":\"0.17.3\",\"java\":21},\"release\":{\"version\":\"" + version + "\",\"notes\":\"- a\\n\\n---\\n\\ntable\"}}";
    }

    @Test
    void readsTheList() {
        assertNull(Release.read("{\"schema\":1,\"released\":false,\"requires\":{},\"release\":null}"));
        Release r = Release.read(list("1.2.0"));
        assertEquals("1.2.0", r.version());
        assertEquals("- a", Updater.changes(r.notes()));
        for (String bad : new String[]{"../1.0.0", "1.2", "1.2.0/x", "1.2.0-nightly.1", "", "1.2.0\\n"}) assertThrows(RuntimeException.class, () -> Release.read(list(bad)), bad);
    }

    @Test
    void onlyNewerVersions() {
        assertTrue(Release.newer("1.0.1", "1.0.0"));
        assertTrue(Release.newer("1.10.0", "1.9.9"));
        assertTrue(Release.newer("1.1.0", "1.1.0-nightly.20270115+ab12cd3"));
        assertFalse(Release.newer("1.0.0", "1.0.0"));
        assertFalse(Release.newer("0.9.0", "1.0.0"));
        assertFalse(Release.newer("1.1.0", "1.1.1-nightly.20270115+ab12cd3"));
        assertFalse(Release.newer("x", "1.0.0"));
    }

    @Test
    void signatureBelongsToOneFileAndOneVersion() throws Exception {
        KeyPair k = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String key = Base64.getEncoder().encodeToString(k.getPublic().getEncoded()), sha = "a".repeat(64);
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(k.getPrivate());
        s.update(Release.words("1.1.0", sha));
        String sign = Base64.getEncoder().encodeToString(s.sign());
        assertTrue(Release.signed(key, "1.1.0", sha, sign + "\n"));
        assertFalse(Release.signed(key, "1.2.0", sha, sign));
        assertFalse(Release.signed(key, "1.1.0", "b".repeat(64), sign));
        assertFalse(Release.signed(Release.KEY, "1.1.0", sha, sign));
        assertFalse(Release.signed(key, "1.1.0", sha, ""));
        // the file .sig
        assertEquals(sha, Release.sha(key, "1.1.0", sha + "\n" + sign + "\n"));
        assertEquals(sha, Release.sha(key, "1.1.0", sha + "\r\n" + sign));
        for (String bad : new String[]{"", sign, sha, "b".repeat(64) + "\n" + sign, sha + "\n" + sign + "\nx"}) assertNull(Release.sha(key, "1.1.0", bad), bad);
        assertNull(Release.sha(key, "1.2.0", sha + "\n" + sign));
    }

    @Test
    void theButtonGivesTheFileItself() {
        assertTrue(Updater.pack(true, "Windows 11", "1.2.0").endsWith("/v1.2.0/KRS-Visuals-1.2.0.mrpack"));
        assertTrue(Updater.pack(false, "Windows 11", "1.2.0").endsWith("/latest/download/KRS-Visuals.exe"));
        assertTrue(Updater.pack(false, "Mac OS X", "1.2.0").endsWith("/latest/download/KRS-Visuals-Mac.zip"));
        assertEquals(Updater.PAGE, Updater.pack(false, "Linux", "1.2.0"));
        for (String os : new String[]{"Windows 11", "Mac OS X", "Linux"}) for (boolean m : new boolean[]{true, false}) assertTrue(Updater.OURS.test(URI.create(Updater.pack(m, os, "1.2.0"))));
    }

    @Test
    void asksOnlyOurHosts() throws Exception {
        for (String ok : new String[]{"https://github.com/a", "https://krusejdzik.github.io/a", "https://release-assets.githubusercontent.com/a"}) assertTrue(Updater.OURS.test(URI.create(ok)), ok);
        for (String no : new String[]{"http://github.com/a", "https://github.com.example.org/a", "https://evilgithubusercontent.com/a", "https://example.org/github.com", "file:///a"}) assertFalse(Updater.OURS.test(URI.create(no)), no);

        HttpServer web = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        web.createContext("/a", e -> { e.getResponseHeaders().add("Location", "/b"); e.sendResponseHeaders(302, -1); e.close(); });
        web.createContext("/b", e -> { e.sendResponseHeaders(200, 2); e.getResponseBody().write("ok".getBytes()); e.close(); });
        web.createContext("/out", e -> { e.getResponseHeaders().add("Location", "http://example.org/"); e.sendResponseHeaders(302, -1); e.close(); });
        web.createContext("/silent", e -> { e.sendResponseHeaders(200, 100); e.getResponseBody().write(1); e.getResponseBody().flush(); });
        web.start();
        int longest = Updater.LONGEST;
        try {
            String base = "http://127.0.0.1:" + web.getAddress().getPort();
            try (var in = Updater.open(URI.create(base + "/a"), u -> u.getHost().equals("127.0.0.1"))) { assertEquals("ok", new String(in.readAllBytes())); }
            assertThrows(IOException.class, () -> Updater.open(URI.create(base + "/out"), u -> u.getHost().equals("127.0.0.1")));
            assertThrows(IOException.class, () -> Updater.open(URI.create(base + "/none"), u -> true));
            Updater.LONGEST = 1;
            assertTimeoutPreemptively(java.time.Duration.ofSeconds(8), () -> {
                try (var in = Updater.open(URI.create(base + "/silent"), u -> true)) { assertThrows(IOException.class, in::readAllBytes); }
            });
        } finally {
            Updater.LONGEST = longest;
            web.stop(0);
        }
    }

    @Test
    void changesTheFile() throws Exception {
        Path old = Files.writeString(dir.resolve("krs-visuals-1.0.0.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new"), to = dir.resolve("krs-visuals-1.1.0.jar"), copy = dir.resolve("k/poprzednia.kopia");
        Swap.run(old, fresh, to, copy, Swap.sha256(fresh), 1);
        assertEquals("new", Files.readString(to));
        assertEquals("old", Files.readString(copy));
        assertFalse(Files.exists(old) || Files.exists(fresh));
        // the same name, as in the folder of the version
        Files.writeString(fresh, "newer");
        Swap.run(to, fresh, to, copy, Swap.sha256(fresh), 1);
        assertEquals("newer", Files.readString(to));
        assertEquals("new", Files.readString(copy));
        try (var all = Files.list(dir)) { assertEquals(1, all.filter(p -> p.toString().endsWith(".jar")).count()); }
    }

    /** Another program (an antivirus) holds the new file and does not let it be moved: the old one must stay. */
    @Test
    void neverWithoutTheMod() throws Exception {
        for (String name : new String[]{"a.jar", "b.jar"}) {
            Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new"), near = dir.resolve("a.jar.nowa");
            var stop = new java.util.concurrent.atomic.AtomicBoolean();
            var held = new java.util.concurrent.atomic.AtomicBoolean();
            Thread t = new Thread(() -> {
                while (!stop.get()) try (var in = java.nio.channels.FileChannel.open(near, java.nio.file.StandardOpenOption.READ, com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE)) {
                    held.set(true);
                    while (!stop.get()) Thread.sleep(5);
                } catch (Exception e) { Thread.onSpinWait(); }
            });
            t.start();
            try { Swap.run(old, fresh, dir.resolve(name), dir.resolve("kopia"), Swap.sha256(fresh), 3); } catch (IOException e) { assertTrue(held.get()); }
            finally { stop.set(true); t.join(); }
            Path there = Files.exists(old) ? old : dir.resolve(name);
            assertTrue(Files.readString(there).matches("old|new"));
            Files.deleteIfExists(there);
            Files.deleteIfExists(near);
        }
    }

    /** The place for the new name is taken: the new version stays under the old name. */
    @Test
    void theNameMayStay() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new"), to = Files.createDirectory(dir.resolve("b.jar"));
        Swap.run(old, fresh, to, dir.resolve("kopia"), Swap.sha256(fresh), 1);
        assertEquals("new", Files.readString(old));
    }

    @Test
    void anotherFileChangesNothing() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new");
        assertThrows(IllegalStateException.class, () -> Swap.run(old, fresh, old, dir.resolve("kopia"), "0".repeat(64), 1));
        assertEquals("old", Files.readString(old));
        assertFalse(Files.exists(dir.resolve("a.jar.nowa")));
    }
}
