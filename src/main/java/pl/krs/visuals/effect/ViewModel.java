package pl.krs.visuals.effect;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;

/** First-person hand/item position, rotation and scale offsets (applied by HeldItemRendererMixin). */
public class ViewModel extends Module {
    private final NumberSetting x = add(new NumberSetting("X", 0, -1, 1, 0.01));
    private final NumberSetting y = add(new NumberSetting("Y", 0, -1, 1, 0.01));
    private final NumberSetting z = add(new NumberSetting("Z", 0, -1, 1, 0.01));
    private final NumberSetting scale = add(new NumberSetting("Scale", 1, 0.5, 2, 0.05));
    private final NumberSetting rotX = add(new NumberSetting("RotX", 0, -180, 180, 5));
    private final NumberSetting rotY = add(new NumberSetting("RotY", 0, -180, 180, 5));
    private final NumberSetting rotZ = add(new NumberSetting("RotZ", 0, -180, 180, 5));

    private static boolean pushed;

    public ViewModel() {
        super("ViewModel", "Move, rotate and scale your first-person hand.", Category.SCREEN);
    }

    public static void beforeRender(MatrixStack matrices, net.minecraft.item.ItemStack stack) {
        pushed = false;
        ViewModel m = ModuleManager.get(ViewModel.class);
        float low = ClearView.shield(stack);
        if (low == 0 && (m == null || !m.isEnabled())) return;
        matrices.push();
        pushed = true;
        if (low != 0) matrices.translate(0, -low, 0);
        if (m == null || !m.isEnabled()) return;
        matrices.translate(m.x.getFloat(), m.y.getFloat(), m.z.getFloat());
        float rx = m.rotX.getFloat();
        if (rx != 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rx));
        float ry = m.rotY.getFloat();
        if (ry != 0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ry));
        float rz = m.rotZ.getFloat();
        if (rz != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rz));
        float s = m.scale.getFloat();
        if (s != 1f) matrices.scale(s, s, s);
    }

    public static void afterRender(MatrixStack matrices) {
        if (!pushed) return;
        pushed = false;
        matrices.pop();
    }
}
