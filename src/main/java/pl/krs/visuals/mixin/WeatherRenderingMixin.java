package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.render.state.WeatherRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Rain;
import pl.krs.visuals.effect.Snow;

/** Only the drawing of rain is changed; the world itself keeps its real weather. */
@Mixin(WeatherRendering.class)
public abstract class WeatherRenderingMixin {
    @ModifyExpressionValue(method = "buildPrecipitationPieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getRainGradient(F)F"))
    private float krs$drops(float real) { return Rain.drops(real); }

    @ModifyExpressionValue(method = "addParticlesAndSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;getRainGradient(F)F"))
    private float krs$splashes(float real) { return Rain.drops(real); }

    /** The vanilla sheets give way to our own drops and flakes. */
    @Inject(method = "buildPrecipitationPieces", at = @At("RETURN"))
    private void krs$ownDrops(World world, int ticks, float delta, Vec3d camera, WeatherRenderState state, CallbackInfo ci) {
        if (Rain.replacesVanilla()) state.rainPieces.clear();
        if (Snow.replacesVanilla()) state.snowPieces.clear();
    }

    @WrapWithCondition(method = "addParticlesAndSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private boolean krs$ownSplashes(ClientWorld world, ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz) {
        return effect != ParticleTypes.RAIN || !Rain.replacesVanilla();
    }

    @ModifyReturnValue(method = "getPrecipitationAt", at = @At("RETURN"))
    private Biome.Precipitation krs$dryBiomes(Biome.Precipitation real) { return Rain.kind(real); }
}
