package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.screen.ServerPacks;

import java.util.List;

/** The pack of a server really is loaded, only below the textures of the game and of the player instead of above them. */
@Mixin(ResourcePackManager.class)
public abstract class ServerPacksOrderMixin {
    @ModifyExpressionValue(method = "createResourcePacks", at = @At(value = "FIELD", target = "Lnet/minecraft/resource/ResourcePackManager;enabled:Ljava/util/List;"))
    private List<ResourcePackProfile> krs$below(List<ResourcePackProfile> enabled) { return ServerPacks.order(enabled); }
}
