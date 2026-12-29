package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.ClearView;
import pl.krs.visuals.effect.Totems;

/** The server has told that a totem saved somebody; the sound and the totem flying over the screen stay. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class TotemPopMixin {
    @WrapOperation(method = "onEntityStatus", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V"))
    private void krs$pop(ParticleManager particles, Entity who, ParticleEffect effect, int ticks, Operation<Void> game) {
        if (Totems.pop(who)) return;
        int n = ClearView.totemDust(ticks);
        if (n > 0) game.call(particles, who, effect, n);
    }
}
