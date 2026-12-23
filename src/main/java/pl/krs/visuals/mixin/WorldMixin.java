package pl.krs.visuals.mixin;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.Ambience;

@Mixin(World.class)
public abstract class WorldMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void krs$rainGradient(float delta, CallbackInfoReturnable<Float> cir) {
        if (((Object) this) instanceof ClientWorld && Ambience.clearWeather()) cir.setReturnValue(0.0f);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void krs$thunderGradient(float delta, CallbackInfoReturnable<Float> cir) {
        if (((Object) this) instanceof ClientWorld && Ambience.clearWeather()) cir.setReturnValue(0.0f);
    }

    @Inject(method = "isRaining", at = @At("HEAD"), cancellable = true)
    private void krs$isRaining(CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this) instanceof ClientWorld && Ambience.clearWeather()) cir.setReturnValue(false);
    }

    @Inject(method = "isThundering", at = @At("HEAD"), cancellable = true)
    private void krs$isThundering(CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this) instanceof ClientWorld && Ambience.clearWeather()) cir.setReturnValue(false);
    }
}
