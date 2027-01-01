package pl.krs.visuals.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.mixin.OverlayTextureAccessor;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.util.ColorUtil;

public class HitColor extends Module {
    private static final int VANILLA = 0xB2FF0000;
    private static final int TEXTURE_SIZE = 16;
    private static final int HURT_ROWS = 8;

    private final ModeSetting style = add(new ModeSetting("Flash style", "Steady", "Steady", "Fading", "White flash", "Pulse", "Rainbow"));
    private final ColorSetting color = add(new ColorSetting("Colour", 0x80FF5577));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> !style.is("Rainbow")));

    private static OverlayTexture lastOverlay;
    private static int lastColor = VANILLA;
    private static LivingEntity lastHit;

    @Override public void leaveWorld() { super.leaveWorld(); lastHit = null; }

    public HitColor() {
        super("HitColor", "Your own color and flash animation on hit.", Category.COMBAT);
    }

    public static void onAttack(Entity target) { lastHit = target instanceof LivingEntity e ? e : null; }

    /** 0 at the moment of the hit, 1 when the flash ends; -1 when nothing you hit is flashing. */
    private static float progress(MinecraftClient client) {
        LivingEntity e = lastHit;
        if (e == null || e.hurtTime <= 0 || e.isRemoved()) return -1;
        float left = e.hurtTime - client.getRenderTickCounter().getTickProgress(false);
        return Math.max(0, Math.min(1, 1 - left / Math.max(1, e.maxHurtTime)));
    }

    private int colour(MinecraftClient client) {
        int base = useTheme.isOn() ? Bridges.STYLE.accent(0f) : color.get();
        float strength = color.getAlpha() / 255f, t = progress(client);
        // every mob shares one colour, so the course of the flash follows the one you hit last
        switch (style.get()) {
            case "Fading" -> { if (t >= 0) strength *= (1 - t) * (1 - t) * 1.2f; }
            case "White flash" -> { if (t >= 0 && t < 0.45f) { float k = 1 - t / 0.45f; base = ColorUtil.lerp(base, 0xFFFFFFFF, k * 1.4f); strength += (0.95f - strength) * k; } }
            case "Pulse" -> { if (t >= 0) strength *= 0.35f + 0.75f * (float) Math.abs(Math.cos(t * Math.PI * 2)); }
            case "Rainbow" -> base = ColorUtil.rainbow(0, 0.9f, 0.75f, 1f, 255);
            default -> {}
        }
        // the overlay shader keeps alpha of the ORIGINAL colour, so invert it: more alpha = stronger tint
        return ColorUtil.withAlpha(base, 255 - Math.round(Math.max(0, Math.min(1, strength)) * 255));
    }

    public static void onRenderFrame() {
        if (!RenderSystem.isOnRenderThread()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.gameRenderer == null) return;
        OverlayTexture overlay = client.gameRenderer.getOverlayTexture();
        if (overlay == null) return;

        HitColor m = ModuleManager.get(HitColor.class);
        int desired = m != null && m.isEnabled() ? m.colour(client) : VANILLA;

        if (overlay == lastOverlay && desired == lastColor) return;
        if (overlay != lastOverlay) {
            lastOverlay = overlay;
            if (desired == VANILLA) {
                lastColor = VANILLA;
                return;
            }
        }

        NativeImageBackedTexture texture = ((OverlayTextureAccessor) (Object) overlay).krs$getTexture();
        if (texture == null) return;
        NativeImage image = texture.getImage();
        if (image == null || image.getWidth() < TEXTURE_SIZE || image.getHeight() < TEXTURE_SIZE) return;
        for (int y = 0; y < HURT_ROWS; y++) {
            for (int x = 0; x < TEXTURE_SIZE; x++) {
                image.setColorArgb(x, y, desired);
            }
        }
        texture.upload();
        lastColor = desired;
    }
}
