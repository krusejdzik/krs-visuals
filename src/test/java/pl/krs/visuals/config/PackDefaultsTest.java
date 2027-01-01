package pl.krs.visuals.config;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.PosSetting;
import pl.krs.visuals.util.Bounded;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PackDefaultsTest {
    @TempDir Path config;

    @Test void voiceSettingsAreOnlySeededOnceAndOnlyInThePack() throws Exception {
        Path voice = config.resolve("voicechat/voicechat-client.properties");
        PackDefaults.initialize(config, false);
        assertFalse(Files.exists(voice));
        Files.writeString(config.resolve("krsvisuals-pack"), "KRS Visuals");
        PackDefaults.initialize(config, false);
        assertEquals("config_version=1\nrun_local_server=false\n", Files.readString(voice));
        Files.writeString(voice, "run_local_server=true\n");
        PackDefaults.initialize(config, true);
        assertEquals("run_local_server=true\n", Files.readString(voice));
        Files.delete(voice);
        PackDefaults.initialize(config, true);
        assertTrue(Files.readString(voice).contains("run_local_server=false"));
    }

    @Test void damagedSharingChoicesCannotOptBackIn() {
        for (String invalid : java.util.List.of("{}", "{\"SharedEffects\":null}",
                "{\"SharedEffects\":{\"enabled\":\"false\",\"settings\":[]}}")) {
            JsonObject modules = Bounded.json(invalid).getAsJsonObject();
            ConfigManager.protectSharing(modules);
            JsonObject sharing = modules.getAsJsonObject("SharedEffects");
            assertFalse(sharing.get("enabled").getAsBoolean());
            assertFalse(sharing.getAsJsonObject("settings").get("Show mine to others").getAsBoolean());
        }
        JsonObject valid = Bounded.json("""
                {"SharedEffects":{"enabled":true,"settings":{"Show mine to others":true}}}
                """).getAsJsonObject();
        var original = valid.deepCopy();
        ConfigManager.protectSharing(valid);
        assertEquals(original, valid);
    }

    @Test void applyingAVisualPresetKeepsLocalChoices() {
        JsonObject preset = Bounded.json("""
                {"Theme":{"settings":{"Updates":"In the background","Performance":"Full","Style":"Rainbow"}},
                "SlotLock":{"enabled":false,"key":81,"settings":{"Lock slot 1":false}},
                "ServerPacks":{},"SharedEffects":{"enabled":true},"LiveMode":{"enabled":false},"LivingWater":{"enabled":true}}
                """).getAsJsonObject();
        Presets.keepLocal(preset);
        assertEquals(java.util.Set.of("LivingWater", "Theme"), preset.keySet());
        assertEquals(java.util.Set.of("Style"), preset.getAsJsonObject("Theme").getAsJsonObject("settings").keySet());
    }

    @Test void aPresetCannotSilentlyStartMusicOrSendNames() {
        var modules = Bounded.json("""
                {"MusicPanel":{"key":77,"enabled":true},"LiveEdit":{"enabled":true},"MusicPulse":{"enabled":true},
                 "SongText":{"key":76,"enabled":true,"settings":{"Song title":true}},
                 "CustomSkin":{"enabled":true,"settings":{"Skins from Ely.by":true,"Arms":"Wide arms"}},
                 "LivingWater":{"enabled":true,"key":72}}
                """).getAsJsonObject();
        var pending = new Presets.Pending(modules, name -> name.equals("MusicPulse"), true);
        assertTrue(pending.music());
        assertTrue(pending.lyrics());
        assertTrue(pending.skins());
        var safe = pending.approved(false);
        for (String name : java.util.List.of("MusicPanel", "LiveEdit", "SongText", "CustomSkin")) {
            assertFalse(safe.getAsJsonObject(name).has("enabled"));
            assertFalse(safe.getAsJsonObject(name).has("key"));
        }
        assertTrue(safe.getAsJsonObject("MusicPulse").get("enabled").getAsBoolean());
        assertEquals(java.util.Set.of("Arms"), safe.getAsJsonObject("CustomSkin").getAsJsonObject("settings").keySet());
        assertEquals(72, safe.getAsJsonObject("LivingWater").get("key").getAsInt());
        assertTrue(safe.getAsJsonObject("LivingWater").get("enabled").getAsBoolean());
    }

    @Test void allowAppliesTheChosenPresetWithoutSwitchingOnElyBy() {
        var modules = Bounded.json("""
                {"SongText":{"enabled":true},"CustomSkin":{"enabled":true,"settings":{"Skins from Ely.by":true}}}
                """).getAsJsonObject();
        var pending = new Presets.Pending(modules, name -> false, false);
        assertTrue(pending.lyrics());
        assertFalse(pending.skins());
        var allowed = pending.approved(true);
        assertTrue(allowed.getAsJsonObject("SongText").get("enabled").getAsBoolean());
        assertTrue(allowed.getAsJsonObject("CustomSkin").getAsJsonObject("settings").isEmpty());
        var alreadyOn = new Presets.Pending(allowed, name -> true, false);
        assertFalse(alreadyOn.music());
        assertFalse(alreadyOn.skins());
    }

    @Test void numbersCannotInjectNonFinitePositionsOrExceedBoundsAfterSnapping() {
        var number = new NumberSetting("Distance", 40, 8, 63, 8);
        number.set(Double.NaN);
        number.set(Double.NEGATIVE_INFINITY);
        number.fromJson(Bounded.json("1e999"));
        assertEquals(40, number.getInt());
        number.set(65d);
        assertEquals(63, number.getInt());
        var pos = new PosSetting("Place");
        pos.place(0.23f, 0.41f);
        pos.place(Float.NaN, 0.2f);
        assertArrayEquals(new float[]{0.23f, 0.41f}, pos.get());
    }
}
