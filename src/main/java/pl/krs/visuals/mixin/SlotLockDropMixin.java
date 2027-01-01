package pl.krs.visuals.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.screen.SlotLock;

@Mixin(ClientPlayerEntity.class)
public abstract class SlotLockDropMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void krs$drop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        if (SlotLock.blockHand()) cir.setReturnValue(false);
    }
}
