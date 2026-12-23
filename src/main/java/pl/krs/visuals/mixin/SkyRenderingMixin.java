package pl.krs.visuals.mixin;

import net.minecraft.client.render.SkyRendering;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.LivingSky;
import pl.krs.visuals.effect.Rain;

@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Inject(method = "renderTopSky", at = @At("TAIL"))
    private void krs$livingSky(int color, CallbackInfo ci) { LivingSky.draw(); }

    /** Our own rain also makes the sky grey and hides the sun, the way real rain does. */
    @ModifyVariable(method = "renderTopSky", at = @At("HEAD"), argsOnly = true)
    private int krs$cloudySky(int color) { return Rain.cloudy(color, 0.85f); }

    @ModifyVariable(method = "renderCelestialBodies", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float krs$hiddenSun(float alpha) { return alpha * (1f - Rain.overcast()); }

    @ModifyVariable(method = "renderCelestialBodies", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private float krs$hiddenStars(float brightness) { return brightness * (1f - Rain.overcast()) * (1f - LivingSky.covers()); }
}
