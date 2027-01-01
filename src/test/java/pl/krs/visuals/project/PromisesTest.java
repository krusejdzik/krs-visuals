package pl.krs.visuals.project;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What README and SECURITY.md promise the players, checked in the source on every build. When one of these fails, the promise
 * is changed first, in the open, and only then the list here.
 */
class PromisesTest {
    private static final Path MAIN = Path.of("src/main");
    private static final Pattern ADDRESS = Pattern.compile("https?://([a-zA-Z0-9.-]+)");

    private static Map<String, String> sources(String... ends) throws IOException {
        Map<String, String> out = new TreeMap<>();
        // Scan both compilations, including sources omitted from the current build.
        for (Path root : java.util.List.of(MAIN, Path.of("src/water"), Path.of("src/classic"))) try (var all = Files.walk(root)) {
            for (Path p : (Iterable<Path>) all.filter(Files::isRegularFile)::iterator) {
                String name = Path.of("src").relativize(p).toString().replace('\\', '/');
                if (name.contains("/visuals/dev/")) continue; // testing tools, never in the jar
                for (String e : ends) if (name.endsWith(e)) out.put(name, Files.readString(p));
            }
        }
        assertFalse(out.isEmpty());
        return out;
    }

    private static Set<String> filesWith(String regex) throws IOException {
        Set<String> out = new TreeSet<>();
        Pattern p = Pattern.compile(regex);
        for (var e : sources(".java").entrySet()) if (p.matcher(e.getValue()).find()) out.add(e.getKey().substring(e.getKey().lastIndexOf('/') + 1));
        return out;
    }

    @Test
    void talksOnlyToTheHostsFromSecurityMd() throws IOException {
        Set<String> found = new TreeSet<>();
        for (String s : sources(".java", ".ps1", ".js").values()) for (Matcher m = ADDRESS.matcher(s); m.find(); ) found.add(m.group(1));
        found.remove("apache.org"); // the name of a setting of the XML reader, not an address
        String page = Files.readString(Path.of("SECURITY.md"));
        for (String host : found) assertTrue(page.contains(host), host + " is not described in SECURITY.md");
        assertEquals(Set.of("skinsystem.ely.by", "api.mojang.com", "sessionserver.mojang.com", "music.youtube.com", "open.spotify.com", "lrclib.net", "lyrics-api.boidu.dev", "github.com", "krusejdzik.github.io", "api.krusejd.pl"), found);
    }

    @Test
    void performanceSamplesHaveNoAccountOrPersistentStorageAccess() throws IOException {
        var forbidden = Pattern.compile("getSession|SessionService|getUuid|getCurrentServerEntry|getServerAddress|"
                + "getGameProfile|getConfigDir|getGameDir|System\\.(getenv|getProperty)|getDevice|glGetString|"
                + "java\\.(nio\\.file|io\\.File)|\\b(LOGGER|Preferences|Presets|ConfigManager)\\b");
        var network = new TreeSet<String>();
        for (var entry : sources(".java").entrySet()) {
            if (!entry.getKey().contains("/visuals/metrics/")) continue;
            assertFalse(forbidden.matcher(entry.getValue()).find(), entry.getKey());
            if (entry.getValue().contains("java.net.")) network.add(Path.of(entry.getKey()).getFileName().toString());
        }
        assertEquals(Set.of("MetricsUpload.java"), network);
        assertEquals(Set.of("MetricsScreen.java"), filesWith("session\\.confirm\\(preview,"));
        assertTrue(Files.readString(Path.of("SECURITY.md")).contains("https://api.krusejd.pl/v1/performance"));
    }

    @Test
    void sendsNoPackets() throws IOException {
        // StageWorld throws away what the pretended world of the preview would send
        assertEquals(Set.of("StageWorld.java"), filesWith("sendPacket\\(|ClientPlayNetworking|sendChatMessage|sendChatCommand"));
    }

    @Test
    void startsOnlyTheMusicHelperAndTheSwapOfTheFile() throws IOException {
        assertEquals(Set.of("NowPlaying.java", "Updater.java"), filesWith("ProcessBuilder|\\.exec\\("));
    }

    @Test
    void neverReadsTheAccount() throws IOException {
        assertEquals(Set.of(), filesWith("getAccessToken|launcher_accounts|accessToken"));
    }

    @Test
    void loadsNoCodeFromOutside() throws IOException {
        assertEquals(Set.of(), filesWith("URLClassLoader|defineClass|ObjectInputStream|ScriptEngine|System\\.load(Library)?\\("));
    }

    @Test
    void everyMixinIsListed() throws IOException {
        String list = Files.readString(MAIN.resolve("resources/krsvisuals.mixins.json"));
        for (var e : sources(".java").entrySet())
            if (e.getKey().contains("/mixin/") && e.getValue().contains("@Mixin(")) {
                String n = e.getKey().substring(e.getKey().lastIndexOf('/') + 1).replace(".java", "");
                assertTrue(list.contains('"' + n + '"'), n);
            }
    }
}
