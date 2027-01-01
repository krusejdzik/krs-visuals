package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.CombatEffects;
import pl.krs.visuals.screen.SlotLock;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class InteractionManagerMixin {
    @Unique private boolean krs$critical;

    @Inject(method = "syncSelectedSlot", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;lastSelectedSlot:I"))
    private void krs$selected(CallbackInfo ci) {
        SlotLock.selectionSynced();
    }

    @Inject(method = {"pickItemFromBlock", "pickItemFromEntity"}, at = @At("HEAD"), cancellable = true)
    private void krs$pick(CallbackInfo ci) {
        if (SlotLock.blockPick()) ci.cancel();
    }

    @Inject(method = "clickSlot", at = @At("HEAD"), cancellable = true)
    private void krs$slot(int syncId, int slotId, int button, SlotActionType action, PlayerEntity player, CallbackInfo ci) {
        var handler = player.currentScreenHandler;
        if (player != MinecraftClient.getInstance().player || syncId != handler.syncId || slotId < 0 || slotId >= handler.slots.size()) return;
        if (SlotLock.blockClick(handler.getSlot(slotId), button, action)) ci.cancel();
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void krs$beforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        krs$critical = CombatEffects.isCritical(player, target); // the attack resets the cooldown, so look first
    }

    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void krs$afterAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (player == MinecraftClient.getInstance().player) CombatEffects.onAttack(target, krs$critical);
    }
}
