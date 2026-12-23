package pl.krs.visuals.mixin;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.HitColor;

@Mixin(GameRenderer.class)
public abstract class HitColorRenderMixin {
    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V", at = @At("HEAD"))
    private void krs$hitColor(RenderTickCounter tickCounter, boolean renderWorld, CallbackInfo ci) {
        HitColor.onRenderFrame();
    }
}
