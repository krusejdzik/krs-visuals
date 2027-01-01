package pl.krs.visuals.project;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.assembly.ClientModules;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;

import static org.junit.jupiter.api.Assertions.*;

/** Read compiled dependencies including fully qualified uses, nested classes and method references. */
class ModuleBoundaryTest {
    private static final String ROOT = "pl.krs.visuals.";
    // Only the declared entry points may be wired directly. A feature named e.g. JetPack is not an entry point.
    private static final Map<String, String> PROVIDERS = Map.of(
            "effects", "effect.EffectsPack",
            "metrics", "metrics.MetricsPack",
            "music", "music.MusicPack",
            "screen", "screen.ScreenPack",
            "style", "style.StylePack",
            "water", "water.WaterPack",
            "world", "world.WorldPack");
    private static final Pattern EDGE = Pattern.compile("^\\s+pl\\.krs\\.visuals\\.(\\S+)\\s+-> pl\\.krs\\.visuals\\.(\\S+)\\s+.*$");

    private static String area(String name) { return name.substring(0, Math.max(0, name.indexOf('.'))); }

    private static boolean forbidden(String owner, String target, Set<String> domains) {
        String from = area(owner), to = area(target);
        if (target.equals("bridge.MetricsBridge")) {
            return !Set.of("bridge", "metrics", "style", "gui", "assembly", "render").contains(from);
        }
        if (target.equals("bridge.StyleBridge$Client")) {
            return !Set.of("bridge", "style", "config", "update", "render").contains(from);
        }
        if (!domains.contains(to) || from.equals(to)) return false;
        if (owner.equals("bridge.Bridges") || from.equals("assembly")) return !PROVIDERS.containsValue(target);
        if (to.equals("metrics")) return true;
        return !Set.of("dev", "gui", "preview", "mixin").contains(from);
    }

    @Test void portableContractsCannotReachImplementations() {
        Set<String> domains = Set.of("effect", "water", "music", "style", "metrics");
        assertTrue(forbidden("music.MusicPanel", "metrics.MetricsPack", domains));
        assertTrue(forbidden("gui.SettingsScreen", "metrics.MetricsSession", domains));
        assertTrue(forbidden("effect.Wings", "bridge.MetricsBridge", domains));
        assertTrue(forbidden("config.Presets", "bridge.MetricsBridge", domains));
        assertFalse(forbidden("bridge.Bridges", "metrics.MetricsPack", domains));
        assertTrue(forbidden("water.LivingWater$Look", "music.Rhythm", domains));
        assertTrue(forbidden("water.LivingWater", "style.Theme", domains));
        assertTrue(forbidden("music.MusicPanel", "bridge.StyleBridge$Client", domains));
        assertFalse(forbidden("screen.GameMenu", "bridge.StyleBridge", domains));
        assertFalse(forbidden("config.ConfigManager", "bridge.StyleBridge$Client", domains));
        assertTrue(forbidden("bridge.MusicBridge", "music.MusicPack", domains));
        assertTrue(forbidden("bridge.Bridges", "effect.Wings", domains));
        assertTrue(forbidden("bridge.Bridges", "effect.JetPack", domains));
        assertFalse(forbidden("assembly.ClientModules", "style.StylePack", domains));
        assertTrue(forbidden("assembly.ClientModules", "music.Player", domains));
        assertTrue(forbidden("render.ScreenPass", "water.LivingWater", domains));
        assertTrue(forbidden("config.Presets", "effect.CustomSkin", domains));
        assertTrue(forbidden("KrsVisuals", "music.Player", domains));
        assertFalse(forbidden("bridge.Bridges", "music.MusicPack", domains));
        assertFalse(forbidden("effect.Wings", "bridge.MusicBridge", domains));
        assertFalse(forbidden("effect.Wings", "effect.WingPack", domains));
    }

    @Test void featuresCommunicateOnlyThroughBridges() throws Exception {
        Set<String> domains = new HashSet<>();
        for (var pack : ClientModules.catalog().packs()) {
            String provider = PROVIDERS.get(pack.id());
            assertNotNull(provider, () -> "Declare the package boundary for " + pack.id());
            String domain = area(provider);
            assertTrue(domains.add(domain), () -> "Packages must have distinct owners: " + domain);
            for (var section : pack.sections()) for (var entry : section.entries()) {
                String name = entry.type().getName();
                assertTrue(name.startsWith(ROOT + domain + "."), () -> "Wrong package for " + pack.id() + ": " + name);
            }
        }
        assertTrue(domains.contains("style"));
        domains.add("metrics"); // opt-in service, never a portable effect
        domains.add("water"); // also protect the fallback in the classic edition
        var root = Path.of(ClientModules.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var output = new StringWriter();
        var messages = new PrintWriter(output);
        int status = ToolProvider.findFirst("jdeps").orElseThrow().run(messages, messages,
                "--multi-release", "21", "-verbose:class", "-filter:none", root.toString());
        assertEquals(0, status, output::toString);
        var violations = new TreeSet<String>();
        var inspected = new HashSet<String>();
        for (String line : output.toString().lines().toList()) {
            var edge = EDGE.matcher(line);
            if (!edge.matches()) continue;
            String source = edge.group(1), target = edge.group(2);
            inspected.add(area(source));
            if (forbidden(source, target, domains)) violations.add(source + " -> " + target);
        }
        assertTrue(inspected.containsAll(domains), () -> "Incomplete jdeps output for " + domains + " in " + root);
        assertEquals(Set.of(), violations, "Add a typed bridge or move shared code to the common layer");
    }
}
