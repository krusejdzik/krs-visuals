package pl.krs.visuals.effect;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.Map;

/**
 * Replaces the look of the first-person swing. The game cuts a swing short when the next one starts (fast clicking,
 * mining), which would make every style look the same, so the animation runs on its own clock and always plays to the end.
 */
public class SwingAnimation extends Module {
    /** Keyframes: time, offset x y z, turn around x (tip forward is negative), y (left is positive), z; optional 1 arrives fast. */
    private static final Map<String, float[][]> POSES = Map.ofEntries(
            Map.entry("Smooth", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.40f, -.16f, .08f, -.16f, -82, 22, 8}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Slide", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, .10f, .20f, .05f, 18, -10, -38}, {.46f, -.46f, .16f, -.26f, -66, 30, 40}, {.64f, -.62f, .04f, -.24f, -70, 38, 54}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Sweep", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.22f, .12f, .14f, -.05f, -74, -58, 0}, {.58f, -.62f, .12f, -.22f, -84, 74, 0}, {.70f, -.64f, .08f, -.18f, -80, 80, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Chop", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.28f, -.14f, .34f, .04f, 46, 6, 0}, {.48f, -.28f, .06f, -.34f, -106, 10, 0}, {.64f, -.28f, .02f, -.32f, -100, 10, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Uppercut", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.24f, .0f, -.06f, -.16f, -122, -18, 0}, {.55f, -.34f, .30f, -.24f, 12, 24, 42}, {.68f, -.34f, .32f, -.20f, 18, 24, 46}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Push", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.22f, -.06f, .06f, .24f, -72, 8, 0}, {.42f, -.26f, .14f, -.58f, -88, 12, 0}, {.58f, -.26f, .14f, -.54f, -88, 12, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Spin", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.5f, -.30f, .20f, -.16f, 0, 0, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Flip", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.5f, -.14f, .34f, -.22f, 0, 0, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Double slash", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.18f, .18f, .30f, -.08f, -50, -55, -45}, {.34f, -.58f, .02f, -.26f, -88, 58, 52, 1}, {.42f, -.60f, .04f, -.24f, -86, 62, 54}, {.54f, .16f, .34f, -.24f, -72, -62, -50, 1}, {.64f, .12f, .30f, -.20f, -68, -58, -46}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Whirlwind", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.16f, .18f, .18f, -.06f, -60, -70, -12}, {.38f, -.58f, .16f, -.24f, -82, 65, 8, 1}, {.62f, -.34f, .26f, -.18f, -70, 20, -8}, {.76f, .10f, .18f, -.12f, -58, -35, 10}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Hammer", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.36f, -.08f, .42f, .10f, 105, -8, -12}, {.52f, -.12f, .45f, .08f, 120, -6, -16}, {.60f, -.30f, -.10f, -.40f, -125, 8, 6, 1}, {.68f, -.30f, -.08f, -.36f, -118, 8, 6}, {.76f, -.28f, .06f, -.28f, -82, 6, 2}, {.84f, -.28f, -.02f, -.30f, -96, 6, 4}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Reverse grip", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, -.50f, .02f, .08f, 112, 48, -62}, {.34f, -.62f, .10f, -.04f, 118, 58, -68}, {.52f, .20f, .22f, -.30f, 105, -52, 58, 1}, {.62f, .24f, .20f, -.26f, 108, -48, 54}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Thrust combo", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.14f, -.02f, .08f, .12f, -60, 4, 0}, {.24f, -.16f, .10f, -.34f, -86, 6, 0, 1}, {.34f, -.08f, .10f, -.12f, -70, 5, 0}, {.44f, -.22f, .12f, -.48f, -94, 8, 0, 1}, {.54f, -.12f, .12f, -.18f, -74, 6, 0}, {.66f, -.30f, .14f, -.62f, -105, 10, 0, 1}, {.74f, -.30f, .14f, -.60f, -102, 10, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Backhand", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.18f, -.62f, .18f, .02f, -55, 68, 78}, {.22f, -.68f, .22f, -.02f, -60, 74, 84}, {.38f, .24f, .16f, -.34f, -96, -62, -70, 1}, {.48f, .28f, .14f, -.30f, -100, -66, -74}, {.68f, .10f, .20f, -.16f, -74, -30, -34}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Meteor", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.30f, -.08f, .44f, .18f, 20, -10, 0}, {.46f, -.10f, .45f, .20f, 30, 0, 0}, {.58f, -.24f, -.12f, -.50f, -120, 0, 0, 1}, {.66f, -.24f, -.10f, -.46f, -116, 0, 0}, {.78f, -.20f, .02f, -.30f, -80, 0, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Katana", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, -.60f, -.18f, .10f, -20, 55, 88}, {.34f, -.64f, .06f, -.02f, -48, 68, 92}, {.42f, .26f, .06f, -.40f, -82, -70, -92, 1}, {.50f, .28f, .08f, -.36f, -80, -72, -90}, {.64f, .20f, .10f, -.24f, -68, -52, -62}, {.82f, .06f, .06f, -.10f, -34, -20, -24}, {1, 0, 0, 0, 0, 0, 0}}));

    /** The bare arm is long and has a cut end, so it turns only a little and moves more, around the elbow. */
    private static final Map<String, float[][]> HAND = Map.ofEntries(
            Map.entry("Smooth", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.40f, -.30f, .12f, -.26f, -10, 16, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Slide", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, .06f, .26f, .02f, 8, -10, 0}, {.48f, -.50f, -.02f, -.28f, -14, 26, 0}, {.64f, -.58f, -.10f, -.24f, -16, 28, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Sweep", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.22f, .16f, .04f, -.02f, -4, -20, 0}, {.56f, -.64f, .12f, -.22f, -8, 36, 0}, {.68f, -.68f, .10f, -.18f, -8, 38, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Chop", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.28f, -.10f, .22f, .02f, 12, 4, 0}, {.48f, -.28f, -.06f, -.30f, -24, 10, 0}, {.62f, -.28f, -.10f, -.28f, -24, 10, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Uppercut", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.24f, -.04f, -.22f, .02f, -14, 2, 0}, {.55f, -.34f, .20f, -.18f, 12, 14, 0}, {.68f, -.34f, .21f, -.16f, 12, 14, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Push", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.22f, .02f, -.04f, .18f, 0, 0, 0}, {.42f, -.32f, .06f, -.38f, -2, 12, 0}, {.58f, -.32f, .06f, -.35f, -2, 12, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Spin", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.25f, -.06f, .18f, -.06f, 6, 2, 0}, {.5f, -.42f, .18f, -.18f, 2, 18, 0}, {.75f, -.44f, -.02f, -.20f, -10, 20, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Flip", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.25f, -.10f, -.18f, -.20f, -14, 4, 0}, {.5f, -.22f, .04f, -.36f, -6, 10, 0}, {.75f, -.18f, .22f, -.10f, 12, 8, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Double slash", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.18f, .12f, .26f, -.04f, 8, -18, -8}, {.34f, -.52f, .02f, -.22f, -18, 22, 14, 1}, {.42f, -.54f, .04f, -.20f, -16, 24, 14}, {.54f, .14f, .30f, -.22f, 12, -20, -12, 1}, {.64f, .12f, .26f, -.18f, 10, -18, -10}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Whirlwind", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.16f, .12f, .14f, -.02f, -6, -20, 0}, {.38f, -.58f, .10f, -.20f, -12, 28, 8, 1}, {.62f, -.30f, .20f, -.14f, -4, 14, -4}, {.76f, .08f, .14f, -.08f, 4, -12, 4}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Hammer", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.36f, -.06f, .34f, .04f, 30, -4, -4}, {.52f, -.08f, .38f, .04f, 38, -4, -6}, {.60f, -.28f, -.12f, -.30f, -28, 8, 4, 1}, {.68f, -.28f, -.10f, -.28f, -26, 8, 4}, {.76f, -.26f, .06f, -.20f, -12, 6, 2}, {.84f, -.26f, -.02f, -.22f, -20, 6, 3}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Reverse grip", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, -.46f, .02f, .04f, 26, 20, -16}, {.34f, -.56f, .08f, -.02f, 30, 24, -20}, {.52f, .16f, .18f, -.24f, 24, -20, 16, 1}, {.62f, .18f, .16f, -.22f, 26, -18, 14}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Thrust combo", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.14f, 0, .04f, .10f, -4, 2, 0}, {.24f, -.16f, .06f, -.28f, -10, 4, 0, 1}, {.34f, -.08f, .06f, -.10f, -6, 3, 0}, {.44f, -.22f, .08f, -.38f, -14, 6, 0, 1}, {.54f, -.10f, .08f, -.14f, -8, 4, 0}, {.66f, -.28f, .10f, -.50f, -20, 8, 0, 1}, {.74f, -.28f, .10f, -.48f, -18, 8, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Backhand", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.18f, -.56f, .14f, .02f, -12, 26, 20}, {.22f, -.62f, .18f, 0, -14, 28, 24}, {.38f, .18f, .12f, -.26f, -22, -24, -20, 1}, {.48f, .22f, .12f, -.24f, -24, -26, -22}, {.68f, .08f, .16f, -.12f, -10, -12, -8}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Meteor", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.30f, -.06f, .36f, .10f, 24, -4, 0}, {.46f, -.08f, .40f, .12f, 30, 0, 0}, {.58f, -.24f, -.12f, -.36f, -28, 4, 0, 1}, {.66f, -.24f, -.10f, -.34f, -26, 4, 0}, {.78f, -.18f, .02f, -.22f, -12, 2, 0}, {1, 0, 0, 0, 0, 0, 0}}),
            Map.entry("Katana", new float[][]{{0, 0, 0, 0, 0, 0, 0}, {.20f, -.54f, -.14f, .06f, -4, 20, 18}, {.34f, -.58f, .04f, -.02f, -10, 26, 22}, {.42f, .20f, .04f, -.28f, -18, -26, -22, 1}, {.50f, .22f, .06f, -.26f, -16, -26, -20}, {.64f, .16f, .08f, -.18f, -10, -18, -14}, {.82f, .04f, .04f, -.08f, -4, -8, -6}, {1, 0, 0, 0, 0, 0, 0}}));

    private final ModeSetting mode = add(new ModeSetting("Mode", "Smooth", "Smooth", "Slide", "Sweep", "Chop", "Uppercut", "Push", "Spin", "Flip", "Double slash", "Whirlwind", "Hammer", "Reverse grip", "Thrust combo", "Backhand", "Meteor", "Katana"));
    private final NumberSetting strength = add(new NumberSetting("Strength", 1.0, 0.2, 2.0, 0.1));
    private final NumberSetting duration = add(new NumberSetting("Duration", 0.40, 0.2, 1.0, 0.05));

    private final SwingClock clock = new SwingClock();

    public SwingAnimation() { super("SwingAnimation", "Other styles for the hand swing.", Category.SCREEN); }

    @Override
    protected void onDisable() { clock.reset(); }

    /** The swing of a held item. False leaves the vanilla swing alone. */
    public static boolean item(MatrixStack matrices, float swing, Arm arm) {
        SwingAnimation m = active(arm);
        if (m == null) return false;
        ItemStack stack = mc.player.getMainHandStack();
        if (stack.isEmpty() || stack.contains(DataComponentTypes.MAP_ID)) return false;
        m.pose(matrices, m.clock(swing), arm, POSES);
        return true;
    }

    /** The bare hand: a calmer movement around the elbow. The caller draws the arm without its own swing. */
    public static boolean hand(MatrixStack matrices, float swing, Arm arm) {
        SwingAnimation m = active(arm);
        if (m == null) return false;
        float side = arm == Arm.RIGHT ? 1 : -1;
        matrices.translate(side * 0.80f, -0.95f, -0.30f);
        m.pose(matrices, m.clock(swing), arm, HAND);
        matrices.translate(side * -0.80f, 0.95f, 0.30f);
        return true;
    }

    private static SwingAnimation active(Arm arm) {
        SwingAnimation m = ModuleManager.get(SwingAnimation.class);
        ClientPlayerEntity p = mc.player;
        if (m == null || !m.isEnabled() || p == null || arm != p.getMainArm()) return null;
        return p.isUsingItem() && p.getActiveHand() == Hand.MAIN_HAND || p.isUsingRiptide() ? null : m;
    }

    /** How far the swing on the screen is, whichever clock it runs on; 0 at rest. */
    static double progress(float swing) {
        if (mc.player == null) return swing;
        double arm = HeldArm.progress(mc.player.getMainHandStack());
        if (arm >= 0) return arm;
        SwingAnimation m = active(mc.player.getMainArm());
        return m == null ? swing : m.clock.progress >= 1 ? 0 : m.clock.progress;
    }

    private float clock(float swing) { return clock.step(swing, length()); }

    private double length() {
        boolean longer = mode.is("Hammer") || mode.is("Thrust combo") || mode.is("Double slash") || mode.is("Meteor");
        return duration.get() * (longer ? 1.35 : 1);
    }

    /** For the visible arm, which has its own movements: the chosen style, or null when the game swings. */
    static String style() {
        SwingAnimation m = active(mc.player.getMainArm());
        return m == null ? null : m.mode.get();
    }

    static double seconds() { return ModuleManager.get(SwingAnimation.class).length(); }

    static float reach() {
        float s = ModuleManager.get(SwingAnimation.class).strength.getFloat();
        return s > 1 ? 1 + (s - 1) * 0.25f : s;
    }

    private void pose(MatrixStack matrices, float t, Arm arm, Map<String, float[][]> poses) {
        if (t <= 0 || t >= 1) return;
        float[][] keys = poses.get(mode.get());
        int i = 0;
        while (i < keys.length - 2 && t > keys[i + 1][0]) i++;
        float[] a = keys[i], b = keys[i + 1];
        float f = (t - a[0]) / (b[0] - a[0]);
        float e = b.length > 7 && b[7] != 0 ? f * f : f * f * (3 - 2 * f), side = arm == Arm.RIGHT ? 1 : -1;
        // above 1 the hand reaches further, but turns hardly more: doubled angles would be a whole turn
        float s = strength.getFloat(), reach = s > 1 ? 1 + (s - 1) * 0.30f : s, bend = s > 1 ? 1 + (s - 1) * 0.12f : s;
        float[] v = new float[7];
        for (int k = 1; k < 7; k++) v[k] = (a[k] + (b[k] - a[k]) * e) * (k < 4 ? reach : bend);
        // whole turns always end where they began, whatever the strength
        float turn = -360 * t * t * (3 - 2 * t);
        if (poses == POSES && mode.is("Spin")) v[6] -= turn;
        if (poses == POSES && mode.is("Flip")) v[4] += turn;
        if (poses == POSES && mode.is("Whirlwind")) v[5] -= turn;
        if (poses == POSES && mode.is("Meteor")) v[4] += turn;
        matrices.translate(side * v[1], v[2], v[3]);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * v[5]));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(v[4]));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * v[6]));
    }
}
