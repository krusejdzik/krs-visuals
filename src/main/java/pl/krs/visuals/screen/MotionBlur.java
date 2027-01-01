package pl.krs.visuals.screen;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayDeque;

/**
 * Blur along the movement of the camera. It compares the view with the one a fixed time ago, not with the last frame,
 * so it looks the same at 60 and at 300 frames a second.
 */
public class MotionBlur extends Module {
    private static final RenderPipeline PIPELINE = ScreenPass.pipeline("motion_blur", "motion_blur");

    private final NumberSetting strength = add(new NumberSetting("Strength", 0.4, 0.1, 1.0, 0.05));

    private final ArrayDeque<ScreenPass.View> past = new ArrayDeque<>();
    private final Matrix4d previous = new Matrix4d();
    private final Matrix4f back = new Matrix4f();
    private final Vector4f control = new Vector4f();
    private final Vector3f offset = new Vector3f();
    private boolean third;

    public MotionBlur() { super("MotionBlur", "Soft blur when you turn and move.", Category.SCREEN); }

    @Override
    protected void onDisable() { past.clear(); }

    /** The view was cut, so there is no movement to blur. */
    static void cut() {
        MotionBlur m = ModuleManager.get(MotionBlur.class);
        if (m != null) m.past.clear();
    }

    public static void draw(ScreenPass.View now) {
        MotionBlur m = ModuleManager.get(MotionBlur.class);
        if (m != null && m.isEnabled()) m.frame(now);
    }

    private void frame(ScreenPass.View now) {
        boolean thirdNow = !mc.options.getPerspective().isFirstPerson();
        // a teleport or a change of view is a cut, not a movement
        if (thirdNow != third || !past.isEmpty() && past.peekLast().camera().squaredDistanceTo(now.camera()) > 6) past.clear();
        third = thirdNow;
        long shutter = (long) (strength.get() * 33_000_000L);
        // keep exactly one view that is older than the shutter time
        while (past.size() > 1) {
            var first = past.pollFirst();
            if (now.at() - past.peekFirst().at() < shutter) { past.addFirst(first); break; }
        }
        ScreenPass.View then = past.peekFirst();
        past.addLast(now);
        if (then == null) return;
        long age = now.at() - then.at();
        if (age <= 0 || age > 250_000_000L) return;
        Vec3d moved = now.camera().subtract(then.camera());
        if (moved.lengthSquared() < 1e-7 && then.screen().equals(now.screen(), 1e-5)) return;

        back.set(previous.set(then.screen()).translate(moved.x, moved.y, moved.z).mul(now.inverse()));
        Vec3d body = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickProgress(true)).add(0, mc.player.getHeight() / 2, 0).subtract(now.camera());
        ScreenPass.draw(PIPELINE, back, control.set(Math.min(1f, shutter / (float) age), 0.06f, third ? 1 : 0, Bridges.STYLE.light() ? 8 : 16),
                offset.set((float) body.x, (float) body.y, (float) body.z), now.toSpace());
    }
}
