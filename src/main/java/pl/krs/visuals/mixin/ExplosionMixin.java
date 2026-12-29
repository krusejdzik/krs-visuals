package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.util.collection.WeightedPool;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.ClearView;
import pl.krs.visuals.effect.Crystals;

/** Only the smoke of an explosion is changed; its sound and the push stay as the server sent them. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ExplosionMixin {
    @Unique private boolean krs$own;

    @WrapOperation(method = "onExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private void krs$smoke(ClientWorld world, ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, Operation<Void> game) {
        krs$own = Crystals.explode(new Vec3d(x, y, z));
        if (!krs$own && !ClearView.smoke(effect, x, y, z)) game.call(world, effect, x, y, z, vx, vy, vz);
    }

    @WrapOperation(method = "onExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;addBlockParticleEffects(Lnet/minecraft/util/math/Vec3d;FILnet/minecraft/util/collection/WeightedPool;)V"))
    private void krs$dust(ClientWorld world, Vec3d center, float radius, int blocks, WeightedPool<BlockParticleEffect> pool, Operation<Void> game) {
        int n = krs$own ? 0 : Math.round(blocks * ClearView.dust());
        if (n > 0) game.call(world, center, radius, n, pool);
    }
}
