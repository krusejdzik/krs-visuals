package pl.krs.visuals.world;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Box3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

/** Replaces the thin black outline of the block you look at; glides from block to block. Hidden behind walls as usual. */
public class BlockOutline extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Both", "Outline", "Fill", "Both"));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", 1.0, 0.5, 3.0, 0.1));
    private final NumberSetting smooth = add(new NumberSetting("Smoothness", 0.5, 0, 1.0, 0.05));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    /** Outline box the game wanted to draw this frame, set by the mixin. */
    private static Box wanted;
    private Box shown;
    private float alpha;
    private long last = System.nanoTime();

    public BlockOutline() { super("BlockOutline", "Glowing outline of the block you look at.", Category.WORLD); }

    /** Called by the world renderer instead of drawing its own outline; null when no block is targeted. */
    public static boolean replace(Box box) {
        if (!ModuleManager.isOn(BlockOutline.class)) return false;
        wanted = box;
        return true;
    }

    @Override
    protected void onDisable() { shown = wanted = null; alpha = 0; }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        Box to = wanted;
        wanted = null;
        double k = smooth.get() <= 0 ? 1 : 1 - Math.exp(-(42 - 32 * smooth.get()) * dt);
        alpha += (float) (((to != null ? 1 : 0) - alpha) * (1 - Math.exp(-16 * dt)));
        if (to != null) {
            // far jumps start at the new block, otherwise the box would fly across the view
            boolean jump = shown == null || alpha < 0.05f || shown.getCenter().squaredDistanceTo(to.getCenter()) > 16;
            shown = jump ? to : mix(shown, to, k);
        }
        if (shown == null || alpha < 0.02f) return;
        double far = Math.max(1, shown.getCenter().distanceTo(c.camera) / 4);
        Box b = shown.expand(0.003 * far);
        float spin = (float) (VisualUtil.now() * 0.15 % 1);
        if (!mode.is("Outline")) Box3D.faces(c, b, i -> VisualUtil.color(useTheme.isOn(), color, i / 2500f + spin, 0.16f * alpha));
        if (!mode.is("Fill")) Box3D.edges(c, b, 0.006 * thickness.get() * far, 0.028 * thickness.get(), i -> VisualUtil.color(useTheme.isOn(), color, i / 2500f + spin, 0.95f * alpha));
    }

    private static Box mix(Box a, Box b, double k) {
        Vec3d lo = a.getMinPos().lerp(b.getMinPos(), k), hi = a.getMaxPos().lerp(b.getMaxPos(), k);
        return new Box(lo, hi);
    }
}
