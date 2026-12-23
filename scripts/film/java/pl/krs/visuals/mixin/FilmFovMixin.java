package pl.krs.visuals.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.dev.Film;

/** Before the mod's own zoom, which ends the method. */
@Mixin(value = GameRenderer.class, priority = 500)
abstract class FilmFovMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void film(Camera camera, float td, boolean changing, CallbackInfoReturnable<Float> cir) {
        Film.Cam c = changing ? Film.camera(td) : null;
        if (c != null && c.fov() > 0) cir.setReturnValue((float) c.fov());
    }
}
