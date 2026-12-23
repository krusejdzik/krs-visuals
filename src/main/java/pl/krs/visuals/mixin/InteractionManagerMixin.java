package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.CombatEffects;

/** Only watches the attack the player makes; nothing about it is changed. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class InteractionManagerMixin {
    @Unique private boolean krs$critical;

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void krs$beforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        krs$critical = CombatEffects.isCritical(player, target); // the attack resets the cooldown, so look first
    }

    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void krs$afterAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (player == MinecraftClient.getInstance().player) CombatEffects.onAttack(target, krs$critical);
    }
}
