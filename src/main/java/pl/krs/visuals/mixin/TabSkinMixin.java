package pl.krs.visuals.mixin;

import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.CustomSkin;

/** Faces on the player list. */
@Mixin(PlayerListEntry.class)
public abstract class TabSkinMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void krs$skin(CallbackInfoReturnable<SkinTextures> cir) {
        cir.setReturnValue(CustomSkin.apply(((PlayerListEntry) (Object) this).getProfile().name(), cir.getReturnValue()));
    }
}
