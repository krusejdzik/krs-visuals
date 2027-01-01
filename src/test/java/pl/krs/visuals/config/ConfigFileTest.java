package pl.krs.visuals.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigFileTest {
    @TempDir Path temp;
    private static final String VALID = "{\"modules\":{}}";

    @Test void absentModulesKeepAnIndependentLocalCopy() {
        var saved = com.google.gson.JsonParser.parseString("""
                {"Theme":{},"LivingWater":{"enabled":true,"settings":{"Wave size":0.4}},"bad":7}
                """).getAsJsonObject();
        var kept = ConfigManager.inactiveModules(saved, "Theme"::equals);
        assertEquals(java.util.Set.of("LivingWater"), kept.keySet());
        saved.getAsJsonObject("LivingWater").remove("settings");
        assertEquals(0.4, kept.getAsJsonObject("LivingWater").getAsJsonObject("settings").get("Wave size").getAsDouble());
        assertTrue(ConfigManager.inactiveModules(saved, name -> true).isEmpty());
    }

    @Test void newAndValidSettingsRoundTripWithoutBackups() throws Exception {
        var file = new ConfigFile(temp.resolve("krsvisuals.json"));
        assertNull(file.load());
        file.save(VALID);
        assertTrue(file.load().has("modules"));
        try (var all = Files.list(temp)) { assertEquals(1, all.count()); }
    }

    @Test void invalidTextIsBackedUpExactlyOnce() throws Exception {
        byte[] broken = {(byte) 0xff, 1, 0};
        var path = Files.write(temp.resolve("krsvisuals.json"), broken);
        var file = new ConfigFile(path);
        assertThrows(IOException.class, file::load);
        assertArrayEquals(broken, Files.readAllBytes(path));
        file.save(VALID);
        file.save(VALID);
        assertEquals(VALID, Files.readString(path));
        try (var all = Files.list(temp)) {
            var backups = all.filter(p -> p.toString().endsWith(".broken")).toList();
            assertEquals(1, backups.size());
            assertArrayEquals(broken, Files.readAllBytes(backups.getFirst()));
        }
    }

    @Test void refusesUnboundedAndExternallyRepairedFiles() throws Exception {
        var path = Files.write(temp.resolve("krsvisuals.json"), new byte[(2 << 20) + 1]);
        var file = new ConfigFile(path);
        assertThrows(IOException.class, file::load);
        assertThrows(IOException.class, () -> file.save(VALID));
        assertEquals((2 << 20) + 1, Files.size(path));
        Files.writeString(path, "{\"modules\":[]}");
        assertThrows(IOException.class, file::load);
        Files.writeString(path, VALID);
        assertThrows(IOException.class, () -> file.save("{}"));
        assertEquals(VALID, Files.readString(path));
    }
}
