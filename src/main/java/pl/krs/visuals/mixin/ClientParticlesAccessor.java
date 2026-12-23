package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleSpriteManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftClient.class)
public interface ClientParticlesAccessor {
    @Final @Mutable @Accessor("particleManager") void krs$particles(ParticleManager m);
    @Accessor("particleSpriteManager") ParticleSpriteManager krs$sprites();
}
