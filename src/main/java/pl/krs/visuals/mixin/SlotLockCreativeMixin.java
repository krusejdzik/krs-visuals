package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.screen.SlotLock;

/** Creative tabs can edit the inventory directly, bypassing the regular interaction manager. */
@Mixin(CreativeInventoryScreen.class)
public abstract class SlotLockCreativeMixin {
    @Shadow private Slot deleteItemSlot;

    @Inject(method = "onMouseClick", at = @At("HEAD"), cancellable = true)
    private void krs$click(Slot slot, int slotId, int button, SlotActionType action, CallbackInfo ci) {
        boolean clearAll = slot != null && slot == deleteItemSlot && action == SlotActionType.QUICK_MOVE;
        if ((clearAll && SlotLock.blockReplacement()) || SlotLock.blockClick(slot, button, action)) ci.cancel();
    }

    @Inject(method = "onHotbarKeyPress", at = @At("HEAD"), cancellable = true)
    private static void krs$load(MinecraftClient client, int toolbar, boolean load, boolean save, CallbackInfo ci) {
        if (load && SlotLock.blockReplacement()) ci.cancel();
    }
}
