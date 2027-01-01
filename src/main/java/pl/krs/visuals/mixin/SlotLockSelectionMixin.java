package pl.krs.visuals.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.screen.SlotLock;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class SlotLockSelectionMixin {
    @Inject(method = "onUpdateSelectedSlot", at = @At("TAIL"))
    private void krs$selected(CallbackInfo ci) {
        SlotLock.selectionSynced();
    }
}
