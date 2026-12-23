package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.GameMenu;

/** The game keeps its menus at 60 frames; the sky moves as smoothly as the monitor can show, never above the player's own limit. */
@Mixin(InactivityFpsLimiter.class)
public abstract class MenuFpsMixin {
    @Shadow private int maxFps;

    @Shadow public abstract InactivityFpsLimiter.LimitReason getLimitReason();

    @ModifyReturnValue(method = "update", at = @At("RETURN"))
    private int krs$smooth(int fps) {
        if (getLimitReason() != InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU || !GameMenu.landscape()) return fps;
        return Math.max(fps, Math.min(maxFps, Math.clamp(MinecraftClient.getInstance().getWindow().getRefreshRate(), 60, 240)));
    }
}
