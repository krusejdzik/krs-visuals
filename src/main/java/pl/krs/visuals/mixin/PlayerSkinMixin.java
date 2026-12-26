package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.Cape;
import pl.krs.visuals.effect.CustomSkin;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void krs$cape(CallbackInfoReturnable<SkinTextures> cir) {
        cir.setReturnValue(CustomSkin.apply(((AbstractClientPlayerEntity) (Object) this).getGameProfile().name(), cir.getReturnValue()));
        if ((Object) this == MinecraftClient.getInstance().player) cir.setReturnValue(Cape.apply(cir.getReturnValue()));
        else cir.setReturnValue(Cape.applyOther((AbstractClientPlayerEntity) (Object) this, cir.getReturnValue()));
    }
}
