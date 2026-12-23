package pl.krs.visuals.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.Zoom;

@Mixin(GameRenderer.class)
public abstract class CameraEffectsMixin {
    /** worldFov is false for the hand, which keeps its size. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void krs$zoom(Camera camera, float tickDelta, boolean worldFov, CallbackInfoReturnable<Float> cir) {
        if (!worldFov) return;
        cir.setReturnValue(pl.krs.visuals.effect.LiveEdit.fov(cir.getReturnValue()));
        float k = Zoom.factor();
        if (k != 1f) cir.setReturnValue(cir.getReturnValue() * k);
    }
}
