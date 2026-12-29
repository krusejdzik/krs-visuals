package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.ClearView;

@Mixin(LivingEntity.class)
public abstract class PotionSwirlsMixin {
    @WrapOperation(method = "tickStatusEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private void krs$swirl(World world, ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, Operation<Void> game) {
        if (!world.isClient() || ClearView.swirls((LivingEntity) (Object) this)) game.call(world, effect, x, y, z, vx, vy, vz);
    }
}
