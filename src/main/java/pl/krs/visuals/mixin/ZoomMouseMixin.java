package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Zoom;

/** While zooming the wheel changes the magnification and the view turns slower, like with a spyglass. */
@Mixin(Mouse.class)
public abstract class ZoomMouseMixin {
    @Inject(method = "onMouseScroll", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/input/Scroller;update(DD)Lorg/joml/Vector2i;"))
    private void krs$wheel(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Zoom.scroll(vertical)) ci.cancel();
    }

    @WrapOperation(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void krs$turn(ClientPlayerEntity player, double dx, double dy, Operation<Void> original) {
        double k = Zoom.turn();
        original.call(player, dx * k, dy * k);
    }
}
