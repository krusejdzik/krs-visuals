package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.Cape;
import pl.krs.visuals.effect.CustomSkin;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class PlayerSkinMixin {
    @ModifyReturnValue(method = "getSkin", at = @At("RETURN"))
    private SkinTextures krs$cape(SkinTextures skin) {
        var player = (AbstractClientPlayerEntity) (Object) this;
        skin = CustomSkin.apply(player.getGameProfile().name(), skin);
        return player == MinecraftClient.getInstance().player ? Cape.apply(skin) : Cape.applyOther(player, skin);
    }
}
