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
        for (String ok : new String[]{"https://github.com/a", "https://krusejdzik.github.io/a", "https://release-assets.githubusercontent.com/a", "https://objects.githubusercontent.com:443/a"}) assertTrue(Updater.OURS.test(URI.create(ok)), ok);
        for (String no : new String[]{"http://github.com/a", "https://github.com.example.org/a", "https://evilgithubusercontent.com/a", "https://example.org/github.com", "file:///a", "https://github.com:8443/a", "https://user@github.com/a",
                "https://other.githubusercontent.com/a", "https://github.com/a#ignored"}) assertFalse(Updater.OURS.test(URI.create(no)), no);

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
        Swap.run(old, fresh, to, copy, Swap.sha256(old), Swap.sha256(fresh), 1);
        assertEquals("new", Files.readString(to));
        assertEquals("old", Files.readString(copy));
        assertFalse(Files.exists(old) || Files.exists(fresh));
        // the same name, as in the folder of the version
        Files.writeString(fresh, "newer");
        Swap.run(to, fresh, to, copy, Swap.sha256(to), Swap.sha256(fresh), 1);
        assertEquals("newer", Files.readString(to));
        assertEquals("new", Files.readString(copy));
        try (var all = Files.list(dir)) { assertEquals(1, all.filter(p -> p.toString().endsWith(".jar")).count()); }
    }

    /** A backup which cannot be committed must leave the installed mod usable. */
    @Test
    void neverWithoutTheMod() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new");
        Path occupied = Files.createDirectory(dir.resolve("occupied"));
        Files.writeString(occupied.resolve("keep"), "keep");
        assertThrows(IOException.class, () -> Swap.run(old, fresh, old, occupied, Swap.sha256(old), Swap.sha256(fresh), 1));
        assertEquals("old", Files.readString(old));
        assertEquals("new", Files.readString(fresh));
        assertEquals("keep", Files.readString(occupied.resolve("keep")));
        try (var all = Files.list(dir)) { assertEquals(3, all.count()); }
        if (System.getProperty("os.name").startsWith("Windows")) {
            try (var held = java.nio.channels.FileChannel.open(old, java.nio.file.StandardOpenOption.READ, com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE)) {
                assertThrows(IOException.class, () -> Swap.run(old, fresh, old, dir.resolve("backup"), Swap.sha256(old), Swap.sha256(fresh), 1));
            }
            assertEquals("old", Files.readString(old));
        }
    }

    @Test
    void newerInstallationWinsEvenIfAnOlderProcessLeavesLast() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new");
        String before = Swap.sha256(old);
        Files.writeString(old, "even newer");
        assertThrows(IllegalStateException.class, () -> Swap.run(old, fresh, old, dir.resolve("backup"), before, Swap.sha256(fresh), 1));
        assertEquals("even newer", Files.readString(old));
        assertFalse(Files.exists(dir.resolve("backup")));
        assertThrows(IOException.class, () -> Swap.run(old, fresh, dir.resolve("elsewhere/b.jar"), dir.resolve("backup"), Swap.sha256(old), Swap.sha256(fresh), 1));
    }

    @Test
    void symlinksAreNotDataOrBackupFiles() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new");
        Path protectedFile = Files.writeString(dir.resolve("keep"), "keep");
        Path link = dir.resolve("linked.jar");
        try { Files.createSymbolicLink(link, protectedFile); }
        catch (IOException | UnsupportedOperationException e) {
            org.junit.jupiter.api.Assumptions.abort("symlinks unavailable on this filesystem");
        }
        String before = Swap.sha256(old), after = Swap.sha256(fresh);
        assertThrows(IOException.class, () -> Swap.run(old, fresh, old, link, before, after, 1));
        assertThrows(IOException.class, () -> Swap.run(link, fresh, link, dir.resolve("backup"), before, after, 1));
        assertThrows(IOException.class, () -> Swap.run(old, link, old, dir.resolve("backup"), before, after, 1));
        assertEquals("keep", Files.readString(protectedFile));
        assertEquals("old", Files.readString(old));
        assertTrue(Files.isSymbolicLink(link));
    }

    @Test
    void standaloneHelperUsesThePipeAndOnlyTheJdk() throws Exception {
        Path profile = Files.createDirectories(dir.resolve("Gra Łąka łąź"));
        Path updates = Files.createDirectories(profile.resolve("config/krsvisuals-aktualizacja"));
        Path old = Files.writeString(profile.resolve("mój mod.jar"), "old"), fresh = Files.writeString(updates.resolve("nowa.jar"), "new");
        Path target = profile.resolve("mój mod 1.2.3.jar");
        // The helper waits for a process which has already exited.
        Process finished = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-version")
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        assertTrue(finished.waitFor(15, java.util.concurrent.TimeUnit.SECONDS));
        long pid = finished.pid();
        Process bad = Updater.launch(updates, pid, old, target, Swap.sha256(old), "0".repeat(64), "1.2.3");
        assertTrue(bad.waitFor(15, java.util.concurrent.TimeUnit.SECONDS));
        assertNotEquals(0, bad.exitValue());
        assertEquals("old", Files.readString(old));
        assertFalse(Files.exists(updates.resolve("zrobione.txt")));
        Process good = Updater.launch(updates, pid, old, target, Swap.sha256(old), Swap.sha256(fresh), "1.2.3");
        assertTrue(good.waitFor(15, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(0, good.exitValue());
        assertEquals("new", Files.readString(target));
        assertEquals("old", Files.readString(updates.resolve("poprzednia.kopia")));
        assertEquals("1.2.3", Files.readString(updates.resolve("zrobione.txt")));
        try (var all = Files.list(updates)) {
            assertFalse(all.anyMatch(p -> p.getFileName().toString().matches("(swap-|zadanie-).*")));
        }
    }

    @Test
    void refusesOversizedOrUnrelatedMetadata() throws Exception {
        for (String entry : new String[]{"x".repeat(300_000), "{\"id\":\"other\",\"version\":\"1.2.3\"}"}) {
            Path jar = dir.resolve("a.jar");
            try (var zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
                zip.putNextEntry(new java.util.zip.ZipEntry("fabric.mod.json"));
                zip.write(entry.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            assertThrows(IOException.class, () -> Updater.metadata(jar, "1.2.3"));
        }
        assertFalse(Release.stable("1.2.3+build"));
        assertFalse(Release.stable("1.2.3-test"));
        assertTrue(Release.stable("1.2.3"));
    }

    /** The place for the new name is taken: the new version stays under the old name. */
    @Test
    void theNameMayStay() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new"), to = Files.createDirectory(dir.resolve("b.jar"));
        Swap.run(old, fresh, to, dir.resolve("kopia"), Swap.sha256(old), Swap.sha256(fresh), 1);
        assertEquals("new", Files.readString(old));
    }

    @Test
    void anotherFileChangesNothing() throws Exception {
        Path old = Files.writeString(dir.resolve("a.jar"), "old"), fresh = Files.writeString(dir.resolve("nowa.jar"), "new");
        assertThrows(IllegalStateException.class, () -> Swap.run(old, fresh, old, dir.resolve("kopia"), Swap.sha256(old), "0".repeat(64), 1));
        assertEquals("old", Files.readString(old));
        assertFalse(Files.exists(dir.resolve("a.jar.nowa")));
    }
}
