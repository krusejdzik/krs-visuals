package pl.krs.visuals.world;

import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The colours of {@link LivingLight} for one moment: how much a face turned to the light and one turned away are multiplied by,
 * and the glow around the sun. Plain arithmetic without the game. One instance is filled anew every frame.
 */
final class LightTones {
    private static final Vector3f NONE = new Vector3f(1);
    private static final Vector3f SUN = new Vector3f(1.48f, 1.34f, 1.00f), AMBER = new Vector3f(1.98f, 1.60f, 0.86f), MOON = new Vector3f(1.02f, 1.24f, 1.55f);
    private static final Vector3f SHADE = new Vector3f(0.77f, 0.84f, 0.89f), DUSK = new Vector3f(0.80f, 0.84f, 0.94f), NIGHT = new Vector3f(0.86f, 1.04f, 1.34f), CLOUDY = new Vector3f(0.90f, 0.96f, 1.02f);
    private static final Vector3f DAY_GLOW = new Vector3f(1.00f, 0.95f, 0.78f), PEACH = new Vector3f(1.00f, 0.64f, 0.36f);
    /** Light never comes lower than this, or the ground would lie in the dark for the whole golden hour. */
    private static final float LOWEST = 0.30f;
    /** Below this height the light comes from the moon. Neither of them gives any there, so nobody sees the change. */
    private static final float HANDOVER = -0.17f;

    /** Towards the sun, or towards the moon at night. */
    final Vector3f direction = new Vector3f(0, 1, 0);
    /** Where the sun really is on the sky, for its glow: the height, the rest follows from the direction. */
    float height = 1;
    /** Multipliers of a face in full light and of one without any. */
    final Vector3f lit = new Vector3f(1), shade = new Vector3f(1);
    /** Thrown shadows, 0 to 1, the longer the lower the sun. At zero the shader does not look for them at all. */
    float shadow;
    /** How much darker than a face turned away a place in a shadow is, 0 to 1. */
    float depth;
    /** Warm highlights of torches, 0 to 1. */
    float torch;
    float saturation = 1, haze;
    /** Colour and strength of the light around the sun, in the haze and on the sky. Its red is always 1. */
    final Vector3f glow = new Vector3f(1);
    float glowing;
    /** How much of an evening or of a morning it is: 0 by day and at night, 1 with a low sun. */
    float late;
    /** How much of the sky may be touched, 0 = it stays exactly as the game has drawn it. */
    float sky;

    /**
     * @param sun      direction of the sun, in w how far the night has got (see LivingSky.sun)
     * @param open     how much of the sky reaches the camera: 0 in a cave, 1 outside
     * @param strength chosen by the player; 0 leaves the picture as it is
     * @param light    share of the light quality, 1 = no shadows
     * @param ownSky   false when something else paints the sky
     */
    LightTones set(Vector4f sun, float rain, float storm, float open, float strength, float light, boolean ownSky) {
        float high = sun.y, night = sun.w, wet = Math.clamp(rain, 0, 1);
        boolean moon = high < HANDOVER;
        float turn = moon ? -1 : 1, level = (float) Math.hypot(sun.x, sun.z), up = Math.clamp(Math.abs(high), LOWEST, 1);
        float aside = level < 1e-4f ? 0 : turn * (float) Math.sqrt(1 - up * up) / level;
        direction.set(sun.x * aside, level < 1e-4f ? 1 : up, sun.z * aside);
        height = high;
        float clear = (1 - 0.88f * wet) * (1 - 0.6f * Math.clamp(storm, 0, 1));
        // the sun goes on shining until it is well under the horizon, as the sky does
        float direct = (moon ? 0.5f * smooth(0.19f, 0.40f, -high) : smooth(-0.16f, 0.04f, high)) * clear;
        float amber = (1 - smooth(0.12f, 0.60f, high)) * smooth(-0.26f, -0.02f, high);

        shade.set(SHADE).lerp(DUSK, amber).lerp(NIGHT, night * (1 - 0.6f * amber)).lerp(CLOUDY, wet * (1 - 0.7f * night));
        if (moon) lit.set(MOON); else lit.set(SUN).lerp(AMBER, amber);
        lit.lerp(shade, 1 - direct);

        float amount = strength * open;
        lit.lerp(NONE, 1 - amount);
        shade.lerp(NONE, 1 - amount);
        // the multipliers above already carry the strength
        // looking for shadows costs the most, so it ends before the last trace of the sun does, when a shadow could not be seen any more
        shadow = direct * (1 - light) * smooth(0.01f, 0.04f, amount);
        depth = 0.06f * amount;
        torch = strength * Math.max(night, 1 - open);
        saturation = 1 + 0.06f * amount * (1 - 0.6f * night) * (1 - 0.8f * wet);
        haze = (0.20f + 0.16f * amber) * amount * (1 - 0.5f * night * (1 - amber));
        late = amber;
        glow.set(DAY_GLOW).lerp(PEACH, amber);
        // gone before the handover, where the direction turns to the other side of the sky
        float shining = amount * clear * (1 - wet) * smooth(-0.165f, -0.01f, high);
        glowing = (0.22f + 0.63f * amber) * shining;
        sky = ownSky ? shining : 0;
        return this;
    }

    private static float smooth(float from, float to, float v) {
        float x = Math.clamp((v - from) / (to - from), 0, 1);
        return x * x * (3 - 2 * x);
    }
}
