package pl.krs.visuals.world;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.dimension.DimensionType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.BlockMap;
import pl.krs.visuals.render.Creatures;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.render.ScreenTarget;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.Pace;

/**
 * Stylized light of a world of blocks: faces turned to the sun are warm, the others cool, and blocks throw shadows made of whole pixels
 * of their textures, longer with a low sun. Only what is on the screen is lit or shaded; what stands between it and the sun is found among the blocks around the camera,
 * so shadows stay in their places however the player turns. Creatures throw the shadow of the very boxes that they are drawn with, but only as far as the picture really shows them.
 */
public class LivingLight extends Module {
    /** Made with the first frame that needs them. */
    private static final class Pass { static final RenderPipeline PIPELINE = ScreenPass.foggy("living_light", "living_light"); }
    private static final class Shadowed {
        static final RenderPipeline PIPELINE = ScreenPass.foggy("living_light", "living_light", false, "SHADOWS");
        static final RenderPipeline MAP = ScreenPass.mapping("living_light", "living_light", "SHADOWS", "SHADOW_MAP");
    }
    /** Only once there is a creature whose own boxes can throw its shadow. */
    private static final class Among {
        static final RenderPipeline MARK = ScreenPass.boxes("living_light", "living_light", "MARK_BOXES", false, "SHADOWS", "SHADOW_MAP");
        static final RenderPipeline CAST = ScreenPass.boxes("living_light", "living_light", "CAST_BOXES", true, "SHADOWS", "SHADOW_MAP");
        static final RenderPipeline PIPELINE = ScreenPass.foggy("living_light", "living_light", true, "SHADOWS");
    }
    /** The map of shadows has one pixel for so many of the screen: EVERY in the shader. */
    static final int EVERY_X = 3, EVERY_Y = 2;

    private final NumberSetting strength = add(new NumberSetting("Strength", 0.7, 0, 1.0, 0.05));
    private final ModeSetting quality = add(new ModeSetting("Quality", "Automatic", "Automatic", "Full", "Light"));

    private final LightTones tones = new LightTones();
    private final Pace pace = new Pace();
    private final Matrix4f parameters = new Matrix4f().zero();
    private final Vector4f sun = new Vector4f(), column = new Vector4f();
    private final Vector3f corner = new Vector3f();
    /** How much sky the camera sees, following softly; below zero before the first look. */
    private float open = -1, goal;
    private long last;

    public LivingLight() { super("LivingLight", "Warm sunlight and cool shadows shift with the time of day.", Category.WORLD); }

    @Override protected void onEnable() { open = -1; }
    @Override public void leaveWorld() { super.leaveWorld(); open = -1; }

    /** False when there is nothing to draw, so that the frame does not even prepare for it. */
    public static boolean active() {
        LivingLight m = ModuleManager.get(LivingLight.class);
        return m != null && m.isEnabled() && m.wanted();
    }

    /** Only in a frame in which {@link #active} has said yes: the question is not asked twice. */
    public static void draw(ScreenPass.View now) { ModuleManager.get(LivingLight.class).frame(now); }

    /** Under water, in lava or snow, and with blindness or darkness the game keeps its own picture. */
    boolean wanted() {
        if (strength.get() <= 0) return false;
        if (mc.world == null) return false;
        DimensionType d = mc.world.getDimension();
        if (!sunny(d.hasSkyLight(), d.hasCeiling(), d.skybox())) return false;
        Camera camera = mc.gameRenderer.getCamera();
        return camera.getSubmersionType() == CameraSubmersionType.NONE
                && !(camera.getFocusedEntity() instanceof LivingEntity e && (e.hasStatusEffect(StatusEffects.BLINDNESS) || e.hasStatusEffect(StatusEffects.DARKNESS)));
    }

    /** The End has sky light too, but no sun. */
    static boolean sunny(boolean skyLight, boolean ceiling, DimensionType.Skybox sky) { return skyLight && !ceiling && sky == DimensionType.Skybox.OVERWORLD; }

    /** 0 in a cave, 1 where the sky is near. The picture alone cannot tell a cave from a dark wall. */
    static float openness(int skyLight) { return Math.clamp((skyLight - 3) / 9f, 0, 1); }

    /** Softly towards the goal, and really there once the rest is too small to be seen: otherwise a cave would be lit by a trace of the sun for good. */
    static float follow(float open, float goal, double dt) {
        float next = open + (float) ((goal - open) * (1 - Math.exp(-2.5 * dt)));
        return Math.abs(goal - next) < 0.002f ? goal : next;
    }

    private float look() { return openness(mc.world.getLightLevel(LightType.SKY, mc.gameRenderer.getCamera().getBlockPos())); }

    @Override
    public void onTick() { if (strength.get() > 0) goal = look(); }

    private float light(double dt) { return quality.is("Automatic") ? pace.update(dt, Bridges.STYLE.light()) : pace.select(quality.is("Light")); }

    private void frame(ScreenPass.View now) {
        double dt = Math.clamp((now.at() - last) / 1e9, 0, 0.1);
        last = now.at();
        if (open < 0) open = goal = look();
        open = follow(open, goal, dt);
        float rain = 0, storm = 0;
        // the world of the preview stands still at midnight, and behind it is the panel instead of a sky
        boolean stage = ModuleManager.onStage();
        if (stage) sun.set(0.56f, 0.83f, 0, 0);
        else {
            LivingSky.sun(sun);
            rain = LivingSky.rain();
            storm = LivingSky.storm();
        }
        LightTones t = tones.set(sun, rain, storm, open, strength.getFloat(), light(dt), !stage && !ModuleManager.isOn(LivingSky.class));
        parameters.setColumn(0, column.set(t.direction, t.depth));
        parameters.setColumn(1, column.set(t.lit, t.sky));
        parameters.setColumn(2, column.set(t.shade, t.glowing));
        parameters.setColumn(3, column.set(t.late, t.glow.y, t.glow.z, t.height));
        Vec3d c = now.camera();
        // less than this is not looked for by the shader either
        boolean shadows = t.shadow > 0.01f, among = false;
        float shadow = t.shadow;
        if (shadows) {
            if (!stage) Creatures.wish();
            shadow *= BlockMap.ready(stage, c, now.at(), dt);
            shadows = shadow > 0.01f;
            among = shadows && Creatures.any();
        }
        column.set(t.torch, t.saturation, t.haze, shadow);
        corner.set(wrap(c.x), wrap(c.y), wrap(c.z));
        if (shadows) ScreenPass.map(Shadowed.MAP, ScreenTarget.SHADOWS, EVERY_X, EVERY_Y, parameters, column, corner, now.toSpace());
        if (among) ScreenPass.creatures(Among.MARK, Among.CAST, EVERY_X, EVERY_Y, parameters, column, corner, now.toSpace());
        ScreenPass.draw(among ? Among.PIPELINE : shadows ? Shadowed.PIPELINE : Pass.PIPELINE, parameters, column, corner, now.toSpace());
    }

    /** Small numbers for the shader. The map of the blocks repeats every 128 blocks as well, so the jump is not seen. */
    static float wrap(double v) { return (float) (v - Math.floor(v / 128) * 128); }
}
