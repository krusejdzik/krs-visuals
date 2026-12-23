package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.gui.SettingsScreen;

/** The blur behind our panel comes and goes together with it. */
@Mixin(GameRenderer.class)
public abstract class PanelBlurMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/GameOptions;getMenuBackgroundBlurrinessValue()I"))
    private int krs$blur(int radius) { return Math.round(radius * SettingsScreen.blurAmount()); }
}
