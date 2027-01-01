package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.screen.Zoom;

@Mixin(GameRenderer.class)
public abstract class CameraEffectsMixin {
    /** worldFov is false for the hand, which keeps its size. */
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float krs$zoom(float fov, Camera camera, float tickDelta, boolean worldFov) {
        return worldFov ? pl.krs.visuals.effect.LiveEdit.fov(fov) * Zoom.factor() : fov;
    }
}
