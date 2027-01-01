package pl.krs.visuals.world;

import com.google.gson.JsonPrimitive;
import net.minecraft.world.dimension.DimensionType;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.Setting;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LivingLightTest {
    @Test void startsSwitchedOffWithoutAKey() {
        var m = new LivingLight();
        assertEquals("LivingLight", m.getName());
        assertEquals(Category.WORLD, m.getCategory());
        assertFalse(m.isEnabled());
        assertEquals(-1, m.getKey());
        assertFalse(LivingLight.active());
    }

    @Test void settingsKeepTheirKeysAndChoices() {
        var settings = new LivingLight().getSettings();
        assertEquals(List.of("Strength", "Quality"), settings.stream().map(Setting::getName).toList());
        var quality = (ModeSetting) settings.get(1);
        assertEquals("Automatic", quality.get());
        assertEquals(List.of("Automatic", "Full", "Light"), quality.getModes());
        var strength = (NumberSetting) settings.get(0);
        strength.fromJson(new JsonPrimitive(9));
        assertEquals(1.0, strength.get());
        strength.fromJson(new JsonPrimitive(-3));
        assertEquals(0.0, strength.get());
    }

    /** There is no world in this test: reading anything from it would fail. */
    @Test void zeroStrengthIsSkippedBeforeTheWorldIsAsked() {
        var m = new LivingLight();
        ((NumberSetting) m.getSettings().get(0)).set(0.0);
        assertFalse(m.wanted());
        assertDoesNotThrow(m::onTick);
    }

    @Test void onlyDimensionsWithASunAreLit() {
        assertTrue(LivingLight.sunny(true, false, DimensionType.Skybox.OVERWORLD));
        assertFalse(LivingLight.sunny(false, true, DimensionType.Skybox.NONE), "the Nether");
        assertFalse(LivingLight.sunny(true, false, DimensionType.Skybox.END), "the End has sky light without a sun");
        assertFalse(LivingLight.sunny(true, true, DimensionType.Skybox.OVERWORLD), "caves under a ceiling");
    }

    @Test void cavesCloseSoftly() {
        assertEquals(0, LivingLight.openness(0));
        assertEquals(0, LivingLight.openness(3));
        assertEquals(1, LivingLight.openness(12));
        assertEquals(1, LivingLight.openness(15));
        for (int i = 1; i < 16; i++) assertTrue(LivingLight.openness(i) >= LivingLight.openness(i - 1));
    }

    /** Coming close for ever would keep the whole search for shadows running in a cave. */
    @Test void wayIntoACaveAndOutOfItEnds() {
        for (int fps : new int[]{10, 60, 1000}) for (float goal : new float[]{0, 1, 1 / 9f}) {
            float open = goal == 0 ? 1 : 0;
            for (int i = 0; i < fps * 3; i++) {
                float next = LivingLight.follow(open, goal, 1.0 / fps);
                assertTrue(Math.abs(next - open) <= 2.5f / fps + 0.002f, "jump at " + fps + " fps");
                assertTrue(Math.abs(goal - next) <= Math.abs(goal - open), "turns back at " + fps + " fps");
                open = next;
            }
            assertEquals(goal, open, fps + " fps");
        }
        assertEquals(0.5f, LivingLight.follow(0.5f, 1, 0), "no time, no change");
    }

    /** What is left in a settled cave: torches, and nothing that needs the faces of blocks. */
    @Test void settledCaveHasOnlyTorches() {
        float open = 1;
        for (int i = 0; i < 180; i++) open = LivingLight.follow(open, LivingLight.openness(0), 1 / 60.0);
        var t = new LightTones().set(new Vector4f(0.43f, 0.9f, 0, 0), 0, 0, open, 0.7f, 0, true);
        assertEquals(0.7f, t.torch);
        assertEquals(0, t.shadow);
        assertEquals(0, t.haze);
        assertEquals(0, t.sky);
        assertTrue(t.lit.equals(t.shade, 1e-6f));
    }

    @Test void shadowPixelsStayInPlaceFarFromTheMiddle() {
        for (double v : new double[]{0, 63.999, 64, 127.999, 128, -0.001, -64.5, -128.5, 29_999_999.3, -29_999_999.3}) {
            float w = LivingLight.wrap(v);
            assertTrue(w >= 0 && w <= 128, v + " -> " + w);
            assertEquals(0, Math.IEEEremainder(v - w, 128), 1e-4);
        }
    }
}
