package pl.krs.visuals.world;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

/** The world is grey and only the surroundings of the player keep their colours. Everything fades equally, nothing is singled out. */
public class GreyWorld extends Module {
    private static final RenderPipeline PIPELINE = ScreenPass.pipeline("grey_world");

    private final BoolSetting around = add(new BoolSetting("Colours around you", true));
    private final NumberSetting radius = add(new NumberSetting("Colour radius", 10, 2, 48, 1).when(() -> around.isOn()));
    private final NumberSetting softness = add(new NumberSetting("Soft edge", 3, 0.5, 12, 0.5).when(() -> around.isOn()));
    private final NumberSetting strength = add(new NumberSetting("Greyness", 1.0, 0.2, 1.0, 0.05));
    private final NumberSetting dim = add(new NumberSetting("Darker outside", 0.35, 0, 0.8, 0.05).when(() -> around.isOn()));
    private final BoolSetting sky = add(new BoolSetting("Grey sky", true));
    private final NumberSetting edge = add(new NumberSetting("Edge glow", 0.4, 0, 1.0, 0.05).when(() -> around.isOn()));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6));

    private double time, shown;
    private long last;

    public GreyWorld() { super("GreyWorld", "A grey world with colours only around you.", Category.WORLD); }

    @Override
    protected void onEnable() { shown = 0; }

    public static void draw(ScreenPass.View now) {
        GreyWorld m = ModuleManager.get(GreyWorld.class);
        if (m != null && m.isEnabled()) m.frame(now);
    }

    private final Matrix4f parameters = new Matrix4f().zero();
    private final Vector4f column = new Vector4f();
    private final Vector3f offset = new Vector3f();

    private void frame(ScreenPass.View now) {
        double dt = Math.min(0.1, (now.at() - last) / 1e9);
        last = now.at();
        time = (time + dt) % 3600;
        // the circle of colour grows out of the player and follows the slider softly
        // far below zero the circle and its soft edge are gone and everything is grey
        double goal = around.isOn() ? radius.get() : -14;
        shown += (goal - shown) * (1 - Math.exp(-3.5 * dt));
        Vec3d c = now.camera(), p = mc.player.getLerpedPos(mc.getRenderTickCounter().getTickProgress(true)).add(0, mc.player.getHeight() / 2, 0).subtract(c);
        parameters.setColumn(0, column.set((float) shown, softness.getFloat(), strength.getFloat(), sky.isOn() ? 1 : 0));
        parameters.setColumn(1, column.set(wrap(c.x), wrap(c.y), wrap(c.z), (float) time));
        // grey blocks look the same with and without colour, so the outside is also darker
        parameters.setColumn(2, column.set(around.isOn() ? dim.getFloat() : 0, 0, 0, 0));
        int rgb = useTheme.isOn() ? Bridges.STYLE.accent() : color.get();
        ScreenPass.draw(PIPELINE, parameters, column.set(ColorUtil.red(rgb) / 255f, ColorUtil.green(rgb) / 255f, ColorUtil.blue(rgb) / 255f, edge.getFloat()),
                offset.set((float) p.x, (float) p.y, (float) p.z), now.toSpace());
    }

    /** Small numbers for the shader, with the jump far from the middle of the world. */
    private static float wrap(double v) { return (float) (v - Math.floor((v + 16384) / 32768) * 32768); }
}
