package pl.krs.visuals.world;

import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.GroundMist;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.util.ColorUtil;

/** Coloured fog and a drifting mist near the ground. Fog can only get thicker than in the vanilla game, never thinner. */
public class Fog extends Module {
    private final NumberSetting distance = add(new NumberSetting("Distance", 96, 16, 256, 8));
    private final NumberSetting tint = add(new NumberSetting("Colour strength", 0.6, 0, 1.0, 0.05));
    private final NumberSetting mist = add(new NumberSetting("Ground mist", 0.6, 0, 1.0, 0.05));
    private final NumberSetting mistHeight = add(new NumberSetting("Mist height", 3, 1, 8, 0.5));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFFB8C4D6));

    /** Fog colour of the current frame, already adapted to the time of day. */
    private final Vector3f shown = new Vector3f(0.5f, 0.5f, 0.5f);
    private double ground = Double.NaN, time;
    private float open;
    private long last;

    public Fog() {
        super("Fog", "Coloured fog and mist drifting near the ground.", Category.WORLD);
    }

    @Override
    protected void onDisable() {
        ground = Double.NaN;
        open = 0;
    }

    /** Water, lava, powder snow, blindness and darkness keep their own fog. */
    private static Fog active(Camera camera) {
        Fog m = ModuleManager.get(Fog.class);
        if (m == null || !m.isEnabled() || camera.getSubmersionType() != CameraSubmersionType.NONE) return null;
        if (camera.getFocusedEntity() instanceof LivingEntity e && (e.hasStatusEffect(StatusEffects.BLINDNESS) || e.hasStatusEffect(StatusEffects.DARKNESS))) return null;
        return m;
    }

    public static Vector4f color(Camera camera, Vector4f vanilla) {
        float o = Rain.overcast() * 0.8f;
        float light = Math.max(vanilla.x, Math.max(vanilla.y, vanilla.z));
        Vector4f c = new Vector4f(vanilla);
        if (o > 0 && camera.getSubmersionType() == CameraSubmersionType.NONE) c.lerp(new Vector4f(0.52f * light, 0.56f * light, 0.61f * light, c.w), o);
        float s = Snow.haze(camera);
        if (s > 0) c.lerp(new Vector4f(0.76f * light, 0.81f * light, 0.88f * light, c.w), Math.min(1f, s * 1.6f));
        Fog m = active(camera);
        if (m == null) return c;
        int rgb = m.useTheme.isOn() ? Bridges.STYLE.primary() : m.color.get();
        // night stays night: the chosen colour is as bright as the fog it replaces
        float bright = Math.min(1f, light * 0.95f + 0.05f);
        Vector4f own = new Vector4f(ColorUtil.red(rgb) / 255f * bright, ColorUtil.green(rgb) / 255f * bright, ColorUtil.blue(rgb) / 255f * bright, c.w);
        c.lerp(own, m.tint.getFloat());
        m.shown.set(c.x, c.y, c.z);
        return c;
    }

    public static void shape(Camera camera, FogData fog) {
        float snow = Snow.haze(camera);
        if (snow > 0) {
            // falling snow hides the distance
            float far = 300f - 225f * snow;
            fog.environmentalStart = Math.min(fog.environmentalStart, far * 0.08f);
            fog.environmentalEnd = Math.min(fog.environmentalEnd, far);
            fog.skyEnd = Math.min(fog.skyEnd, 520f - 380f * snow);
            fog.cloudEnd = Math.min(fog.cloudEnd, 520f - 380f * snow);
        }
        Fog m = active(camera);
        if (m == null) return;
        float end = m.distance.getFloat();
        fog.environmentalStart = Math.min(fog.environmentalStart, end * 0.05f);
        fog.environmentalEnd = Math.min(fog.environmentalEnd, end);
        // the sky closes in together with the land
        fog.skyEnd = Math.min(fog.skyEnd, Math.max(48f, end * 1.6f));
        fog.cloudEnd = Math.min(fog.cloudEnd, Math.max(96f, end * 2.5f));
    }

    @Override
    public void onTick() {
        BlockPos pos = mc.player.getBlockPos();
        int top = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        // under a roof or in a cave the mist thins out
        boolean outside = mc.world.getLightLevel(LightType.SKY, pos.up()) > 6;
        open = Math.max(0f, Math.min(1f, open + (outside ? 0.05f : -0.05f)));
        double target = Math.min(top, mc.player.getY());
        ground = Double.isNaN(ground) || Math.abs(target - ground) > 16 ? target : ground + (target - ground) * 0.08;
    }

    @Override
    public void onWorldRender(Render3D.Ctx ctx) {
        long now = System.nanoTime();
        time = (time + Math.min(0.1, (now - last) / 1e9)) % 3600;
        last = now;
        float strength = mist.getFloat() * open;
        if (strength <= 0.01f || Double.isNaN(ground) || active(mc.gameRenderer.getCamera()) == null) return;
        Vector3f glow = new Vector3f(shown).mul(0.9f).add(0.08f, 0.08f, 0.09f);
        GroundMist.draw(ctx, glow, Math.min(1f, strength * 1.3f), (float) ground, mistHeight.getFloat(), (float) time);
    }
}
