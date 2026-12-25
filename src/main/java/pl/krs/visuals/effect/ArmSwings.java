package pl.krs.visuals.effect;

import java.util.Map;

/**
 * Swings of the visible arm ({@link HeldArm}). Keyframes: time, way of the fist from its rest (x to the right, y up, z towards the eyes), direction of
 * the blade; an optional 1 arrives fast. The first and the last moment are the rest and are not written down.
 */
final class ArmSwings {
    private static final Map<String, float[][]> ALL = Map.ofEntries(
            // without the option "Swing animation": a cut, a blow of a tool, a nudge with anything else, a jab
            Map.entry("cut", new float[][]{{.20f, .07f, .16f, .08f, .55f, .80f, .22f}, {.42f, -.36f, .16f, -.20f, -.46f, .42f, -.78f, 1}, {.58f, -.60f, .13f, -.10f, -.88f, .22f, -.42f}}),
            Map.entry("dig", new float[][]{{.28f, .02f, .20f, .08f, .25f, .88f, .40f}, {.52f, -.18f, .04f, -.20f, -.15f, .05f, -.98f, 1}, {.64f, -.17f, .07f, -.17f, -.12f, .20f, -.97f}}),
            Map.entry("nudge", new float[][]{{.40f, -.16f, .09f, -.16f, .04f, .86f, -.50f}}),
            Map.entry("jab", new float[][]{{.24f, .02f, .04f, .14f, -.06f, .10f, -.99f}, {.44f, -.18f, .12f, -.40f, -.14f, .08f, -.99f, 1}, {.60f, -.18f, .12f, -.36f, -.14f, .08f, -.99f}}),

            Map.entry("Smooth", new float[][]{{.38f, -.34f, .10f, -.18f, -.25f, .38f, -.89f}, {.54f, -.44f, .02f, -.14f, -.50f, .20f, -.84f}}),
            Map.entry("Slide", new float[][]{{.20f, .06f, .26f, .06f, .50f, .85f, .20f}, {.44f, -.45f, .10f, -.24f, -.40f, .10f, -.90f, 1}, {.60f, -.68f, .08f, -.12f, -.90f, -.18f, -.40f}}),
            Map.entry("Sweep", new float[][]{{.22f, .10f, .12f, 0, .92f, .32f, -.22f}, {.42f, -.32f, .16f, -.28f, -.10f, .15f, -.98f, 1}, {.58f, -.82f, .12f, -.06f, -.98f, .12f, -.16f}}),
            Map.entry("Chop", new float[][]{{.28f, -.10f, .36f, .08f, .10f, .90f, .42f}, {.46f, -.22f, .02f, -.28f, -.10f, -.10f, -.99f, 1}, {.62f, -.22f, -.02f, -.25f, -.10f, -.20f, -.97f}}),
            Map.entry("Uppercut", new float[][]{{.24f, -.05f, -.10f, -.05f, .10f, -.25f, -.96f}, {.48f, -.28f, .30f, -.24f, -.20f, .60f, -.77f, 1}, {.66f, -.30f, .40f, -.10f, -.32f, .94f, .10f}}),
            Map.entry("Push", new float[][]{{.22f, -.06f, .06f, .16f, -.10f, .18f, -.98f}, {.40f, -.26f, .16f, -.46f, -.16f, .10f, -.98f, 1}, {.56f, -.26f, .16f, -.42f, -.16f, .10f, -.98f}}),
            Map.entry("Spin", new float[][]{{.26f, -.24f, .18f, -.12f, -.05f, .92f, -.38f}, {.72f, -.24f, .16f, -.12f, -.05f, .92f, -.38f}}),
            Map.entry("Flip", new float[][]{{.18f, -.12f, -.05f, -.08f, .06f, .95f, -.30f}, {.32f, -.16f, .14f, -.12f, 0, .97f, -.24f, 1}, {.66f, -.16f, .10f, -.12f, 0, .97f, -.24f}, {.76f, -.14f, -.02f, -.10f, .06f, .95f, -.30f}}),
            Map.entry("Double slash", new float[][]{{.14f, .08f, .22f, .04f, .60f, .78f, .15f}, {.32f, -.55f, .08f, -.24f, -.70f, .10f, -.70f, 1}, {.42f, -.76f, .10f, -.08f, -.96f, .22f, -.15f}, {.60f, -.05f, .16f, -.26f, .45f, .15f, -.88f, 1}, {.72f, .10f, .14f, -.08f, .90f, .36f, -.22f}}),
            Map.entry("Whirlwind", new float[][]{{.18f, -.24f, .34f, -.10f, .50f, .22f, -.84f}, {.74f, -.24f, .34f, -.10f, .50f, .22f, -.84f}}),
            Map.entry("Hammer", new float[][]{{.36f, -.10f, .40f, .12f, .08f, .78f, .62f}, {.50f, -.10f, .43f, .14f, .08f, .70f, .70f}, {.60f, -.22f, -.04f, -.30f, -.08f, -.25f, -.96f, 1}, {.68f, -.22f, -.02f, -.28f, -.08f, -.18f, -.98f}, {.77f, -.20f, .07f, -.20f, -.05f, .12f, -.99f}, {.85f, -.21f, .01f, -.24f, -.06f, -.06f, -.99f}}),
            Map.entry("Reverse grip", new float[][]{{.16f, -.06f, .22f, -.04f, -.55f, .45f, -.70f}, {.32f, .02f, .46f, .02f, -.86f, -.28f, -.42f}, {.50f, -.34f, .10f, -.30f, -.74f, -.58f, -.34f, 1}, {.62f, -.44f, .06f, -.24f, -.80f, -.52f, -.30f}, {.80f, -.20f, .12f, -.10f, -.62f, .40f, -.66f}}),
            Map.entry("Thrust combo", new float[][]{{.12f, .02f, .05f, .12f, -.10f, .15f, -.98f}, {.23f, -.24f, .10f, -.34f, -.28f, .12f, -.95f, 1}, {.34f, -.05f, .08f, .06f, -.02f, .16f, -.98f}, {.45f, -.12f, .20f, -.38f, .02f, .05f, -.99f, 1}, {.56f, -.10f, .08f, .10f, -.12f, .18f, -.97f}, {.67f, -.28f, .16f, -.52f, -.18f, .08f, -.98f, 1}, {.76f, -.27f, .15f, -.46f, -.18f, .08f, -.98f}}),
            Map.entry("Backhand", new float[][]{{.20f, -.74f, .12f, -.02f, -.96f, .26f, -.05f}, {.26f, -.78f, .13f, 0, -.97f, .22f, .06f}, {.44f, -.12f, .14f, -.28f, .40f, .12f, -.90f, 1}, {.58f, .12f, .10f, -.08f, .94f, .22f, -.26f}, {.76f, .06f, .05f, 0, .66f, .74f, -.12f}}),
            Map.entry("Meteor", new float[][]{{.28f, -.16f, .40f, .06f, .02f, .97f, .22f}, {.48f, -.16f, .43f, .08f, .02f, .95f, .32f}, {.60f, -.22f, -.06f, -.32f, -.06f, -.30f, -.95f, 1}, {.70f, -.22f, -.04f, -.29f, -.06f, -.24f, -.96f}}),
            Map.entry("Katana", new float[][]{{.20f, -.62f, .10f, -.02f, -.94f, .06f, -.20f}, {.36f, -.66f, .12f, 0, -.96f, .04f, -.10f}, {.47f, -.14f, .16f, -.28f, .35f, .16f, -.92f, 1}, {.58f, .12f, .20f, -.08f, .88f, .44f, -.18f}, {.76f, .06f, .10f, 0, .58f, .80f, -.10f}}));

    private ArmSwings() {}

    /** Writes the way of the fist (0-2) and the direction of the blade (3-5, not yet of length 1). */
    static void at(String name, float t, float reach, float[] rest, float[] out) {
        float[][] k = ALL.get(name);
        int i = 0;
        while (i < k.length && t > k[i][0]) i++;
        float[] a = i == 0 ? null : k[i - 1], b = i == k.length ? null : k[i];
        float from = a == null ? 0 : a[0], to = b == null ? 1 : b[0], f = (t - from) / (to - from);
        float e = b != null && b.length > 7 ? f * f * (1.6f - 0.6f * f) : f * f * (3 - 2 * f), little = Math.min(1, reach);
        for (int n = 0; n < 6; n++) {
            float base = n < 3 ? 0 : rest[n - 3], x = a == null ? base : a[n + 1], y = b == null ? base : b[n + 1];
            out[n] = base + (x + (y - x) * e - base) * (n < 3 ? reach : little);
        }
    }

    /** How far a whole turn of the blade is, 0-1; the sword of "Flip" flies above the hand meanwhile. */
    static float turn(String name, float t) {
        return switch (name) {
            case "Spin" -> ease(t, .14f, .84f);
            case "Flip" -> ease(t, .26f, .74f);
            case "Meteor" -> ease(t, .06f, .48f);
            case "Whirlwind" -> ease(t, .14f, .80f);
            default -> 0;
        };
    }

    private static float ease(float t, float from, float to) {
        float f = Math.clamp((t - from) / (to - from), 0, 1);
        return f * f * (3 - 2 * f) * 0.4f + f * 0.6f;
    }
}
