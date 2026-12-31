package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.fluid.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.Water;

/** The same as HiddenWaterMixin for players with Sodium, which has its own way of drawing water. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.fabric.render.FluidRendererImpl", remap = false)
public abstract class HiddenWaterSodiumMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void krs$hide(CallbackInfo ci, @Local(argsOnly = true) FluidState fluid) {
        if (Water.hides(fluid)) ci.cancel();
    }
}
