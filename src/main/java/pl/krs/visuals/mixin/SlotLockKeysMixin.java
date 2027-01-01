package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;
import pl.krs.visuals.screen.SlotLock;

@Mixin(MinecraftClient.class)
public abstract class SlotLockKeysMixin {
    // Vanilla handles the offhand key inline. Consume the entire queue so a repeat cannot fire after switching slots.
    @WrapOperation(method = "handleInputEvents",
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;swapHandsKey:Lnet/minecraft/client/option/KeyBinding;"),
                    to = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;dropKey:Lnet/minecraft/client/option/KeyBinding;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/KeyBinding;wasPressed()Z"))
    private boolean krs$swapHands(KeyBinding key, Operation<Boolean> original) {
        if (!original.call(key)) return false;
        if (!SlotLock.blockHand()) return true;
        while (key.wasPressed()) {}
        return false;
    }
}
