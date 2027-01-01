package pl.krs.visuals.world;

import org.joml.Vector3f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The same arithmetic at every hour and in every weather, without the game. */
class LightTonesTest {
    /** As LivingSky.sun gives it, by the height of the sun. */
    private static Vector4f sun(double high) {
        double x = Math.clamp((0.24 - high) / 0.50, 0, 1);
        return new Vector4f((float) Math.sqrt(1 - high * high), (float) high, 0, (float) (x * x * (3 - 2 * x)));
    }

    private static LightTones at(double high, float rain, float storm, float open, float strength, float light) {
        return new LightTones().set(sun(high), rain, storm, open, strength, light, true);
    }

    private static LightTones clear(double high) { return at(high, 0, 0, 1, 1, 0); }
    private static float luma(Vector3f c) { return c.x * 0.2126f + c.y * 0.7152f + c.z * 0.0722f; }
    private static float warmth(Vector3f c) { return c.x - c.z; }

    @Test void zeroStrengthChangesNothing() {
        for (double high = -1; high <= 1; high += 0.1) {
            var t = at(high, 0.5f, 0.2f, 0.7f, 0, 0);
            assertTrue(t.lit.equals(new Vector3f(1), 1e-6f));
            assertTrue(t.shade.equals(new Vector3f(1), 1e-6f));
            assertEquals(0, t.shadow);
            assertEquals(0, t.depth);
            assertEquals(0, t.torch);
            assertEquals(0, t.haze);
            assertEquals(1, t.saturation);
            assertEquals(0, t.glowing);
            assertEquals(0, t.sky);
        }
    }

    @Test void sunIsWarmAndShadeIsCoolByDay() {
        var t = clear(0.9);
        assertTrue(warmth(t.lit) > 0.1 && warmth(t.shade) < -0.1);
        assertTrue(luma(t.lit) / luma(t.shade) > 1.5, "both sides of a block have to differ");
        assertTrue(luma(t.lit) > 1.25, "the sunny side has to be brighter than in the game");
        assertTrue(t.shadow > 0.9);
    }

    @Test void lowSunIsAmber() {
        assertTrue(warmth(clear(0.18).lit) > warmth(clear(0.9).lit) * 1.5);
        assertTrue(clear(0.18).glowing > clear(0.9).glowing * 2);
        assertTrue(warmth(clear(0.1).glow) > warmth(clear(0.9).glow) * 2);
    }

    /** Ticks 12500 and 13000: the disc touches the horizon, and then the last light is still on its side. */
    @Test void goldenHourLastsIntoTwilight() {
        var sunset = clear(0.08);
        assertTrue(luma(sunset.lit) > 1.25 && warmth(sunset.lit) > 0.9);
        assertTrue(luma(sunset.lit) / luma(sunset.shade) > 1.45);
        assertTrue(sunset.shadow > 0.95 && sunset.glowing > 0.7);
        var twilight = clear(-0.06);
        assertTrue(warmth(twilight.lit) > 0.2 && twilight.glowing > 0.3);
        for (var t : new LightTones[]{sunset, clear(0), twilight}) {
            assertTrue(t.direction.x > 0.9, "the light still comes from where the sun is");
            assertTrue(t.direction.y > 0.29, "flat light would leave the ground dark");
            assertEquals(1, t.direction.length(), 1e-5);
        }
    }

    @Test void skyStaysAsDrawnWhenItIsNotOurs() {
        assertTrue(clear(0.9).sky > 0.99);
        assertEquals(0, new LightTones().set(sun(0.08), 0, 0, 1, 1, 0, false).sky, "another effect paints it");
        assertEquals(0, at(0.9, 1, 0, 1, 1, 0).sky, "rain");
        assertEquals(0, clear(-0.3).sky, "night");
        assertEquals(0, at(0.9, 0, 0, 0, 1, 0).sky, "a cave");
        assertEquals(0, at(0.08, 1, 0, 1, 1, 0).glowing);
        assertEquals(0, clear(-0.3).glowing);
    }

    @Test void nightIsCoolAndReadable() {
        var t = clear(-0.9);
        assertTrue(warmth(t.lit) < 0 && warmth(t.shade) < 0);
        assertTrue(luma(t.shade) > 0.9 && luma(t.lit) >= luma(t.shade), "the night of the game must not get darker");
        assertEquals(1, t.torch);
        assertEquals(0, clear(0.9).torch);
        assertTrue(t.direction.y > 0, "light comes from the moon");
    }

    @Test void rainTakesTheSunAway() {
        var dry = clear(0.9);
        var wet = at(0.9, 1, 0, 1, 1, 0);
        var storm = at(0.9, 1, 1, 1, 1, 0);
        assertTrue(wet.shadow < dry.shadow * 0.2 && storm.shadow < wet.shadow);
        assertTrue(luma(wet.lit) - luma(wet.shade) < (luma(dry.lit) - luma(dry.shade)) * 0.25);
        assertTrue(wet.saturation < dry.saturation);
    }

    @Test void caveHasNoSunButKeepsTorches() {
        var t = at(0.9, 0, 0, 0, 0.7f, 0);
        assertTrue(t.lit.equals(new Vector3f(1), 1e-6f) && t.shade.equals(new Vector3f(1), 1e-6f));
        assertEquals(0, t.shadow);
        assertEquals(0, t.haze);
        assertEquals(0.7f, t.torch);
    }

    /** The search for shadows is the dearest part: it ends with a trace of the sun left, and nobody may see it end. */
    @Test void unseenSunlightIsNotSearchedForShadows() {
        for (double high : new double[]{0.9, 0.08, -0.9}) {
            for (float open : new float[]{0, 1e-6f, 0.002f, 0.01f}) assertEquals(0, at(high, 0, 0, open, 1, 0).shadow, high + ", " + open);
            // the weakest strength that can be chosen still has its shadows outside
            assertEquals(clear(high).shadow, at(high, 0, 0, 1, 0.05f, 0).shadow, 1e-6);
            float before = 0;
            for (float open = 0; open <= 1; open += 0.001f) {
                var t = at(high, 0, 0, open, 1, 0);
                // what a full shadow takes away from a lit face
                float seen = t.shadow * (luma(t.lit) - luma(t.shade) * (1 - t.depth));
                assertTrue(t.shadow >= 0 && seen >= before - 1e-5f && seen - before < 0.006f, "shadow jumps at " + high + ", " + open);
                before = seen;
            }
        }
    }

    @Test void lightQualityOnlyLeavesShadowsOut() {
        var full = clear(0.7);
        var light = at(0.7, 0, 0, 1, 1, 1);
        assertEquals(0, light.shadow);
        assertEquals(full.lit, light.lit);
        assertEquals(full.shade, light.shade);
    }

    /** What the shader multiplies level ground by, in the light and in a shadow. */
    private static Vector3f[] ground(LightTones t) {
        float x = Math.clamp((t.direction.y + 0.35f) / 1.03f, 0, 1);
        return new Vector3f[]{new Vector3f(t.shade).lerp(t.lit, x * x * (3 - 2 * x)), new Vector3f(t.shade).mul(1 - t.depth)};
    }

    /** Shade was once half as bright and nearly cyan: textures ran together and grass lost its colour. */
    @Test void shadeIsLitByTheSky() {
        for (double high : new double[]{0.9, 0.752, 0.417, 0.2, 0.08}) {
            var t = at(high, 0, 0, 1, 0.7f, 0);
            var ground = ground(t);
            float left = luma(ground[1]) / luma(ground[0]);
            assertTrue(left > 0.58 && left < 0.80, high + ": shade keeps " + left);
            assertTrue(t.shade.z > t.shade.y && t.shade.y > t.shade.x, "blue of the sky at " + high);
            assertTrue(t.shade.y / t.shade.x < 1.15 && t.shade.z / t.shade.x < 1.35, "no dye at " + high);
            // grass stays green and does not turn blue
            var grass = new Vector3f(0.45f, 0.62f, 0.25f).mul(ground[1]);
            assertTrue(grass.y > grass.x * 1.2 && grass.x > grass.z * 1.3, high + ": " + grass);
        }
    }

    /** The shader gets this instead of the red of the glow, so that has to stay 1. */
    @Test void eveningComesAndGoesSoftly() {
        assertEquals(0, clear(0.9).late);
        assertEquals(1, clear(0.08).late, 1e-5);
        assertEquals(0, clear(-0.9).late);
        float before = 0;
        for (double high = 1; high >= -1; high -= 0.002) {
            var t = clear(high);
            assertEquals(1, t.glow.x);
            assertTrue(t.late >= 0 && t.late <= 1 && Math.abs(t.late - before) < 0.02f, t.late + " at " + high);
            before = t.late;
        }
    }

    /** The direction turns over on the horizon, and weather and time may not flash either. */
    @Test void nothingJumpsThroughTheDay() {
        var before = clear(1);
        int turns = 0;
        for (double high = 1; high >= -1; high -= 0.002) {
            var t = clear(high);
            assertTrue(t.lit.equals(before.lit, 0.02f) && t.shade.equals(before.shade, 0.02f), "jump at " + high);
            assertEquals(before.shadow, t.shadow, 0.03, "shadow jumps at " + high);
            assertEquals(before.glowing, t.glowing, 0.03, "glow jumps at " + high);
            assertEquals(before.sky, t.sky, 0.03, "sky jumps at " + high);
            assertTrue(t.glow.equals(before.glow, 0.02f), "glow changes colour at " + high);
            if (t.direction.dot(before.direction) < 0.99) {
                assertTrue(t.shadow < 0.001 && t.lit.equals(t.shade, 0.001f) && t.glowing < 0.001, "the change of sides is seen at " + high);
                turns++;
            }
            // above 2 the shoulder of the shader would fold bright colours over dark ones
            for (float v : new float[]{t.lit.x, t.lit.y, t.lit.z, t.shade.x, t.shade.y, t.shade.z}) assertTrue(v > 0.6 && v < 2, high + ": " + v);
            before = t;
        }
        assertEquals(1, turns, "once, from the sun to the moon");
    }

    @Test void weatherOutsideItsRangeIsHarmless() {
        assertEquals(at(0.5, 1, 1, 1, 1, 0).lit, at(0.5, 3, 7, 1, 1, 0).lit);
        assertEquals(at(0.5, 0, 0, 1, 1, 0).lit, at(0.5, -1, -2, 1, 1, 0).lit);
    }
}
