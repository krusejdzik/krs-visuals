package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.CustomSkin;

/** Faces on the player list. */
@Mixin(PlayerListEntry.class)
public abstract class TabSkinMixin {
    @ModifyReturnValue(method = "getSkinTextures", at = @At("RETURN"))
    private SkinTextures krs$skin(SkinTextures skin) {
        return CustomSkin.apply(((PlayerListEntry) (Object) this).getProfile().name(), skin);
    }
}
