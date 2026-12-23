package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.dev.Film;

@Mixin(MinecraftClient.class)
abstract class FilmLoopMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void film(boolean tick, CallbackInfo ci) { Film.frame(); }
}
