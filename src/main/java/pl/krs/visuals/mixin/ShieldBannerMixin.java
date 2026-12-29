package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.block.entity.BannerBlockEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.krs.visuals.effect.ShieldColour;

/** The banner on the player's own shield takes the colour of the shield, pattern and all. */
@Mixin(BannerBlockEntityRenderer.class)
public abstract class ShieldBannerMixin {
    @ModifyExpressionValue(method = "renderLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/DyeColor;getEntityColor()I"))
    private static int krs$dye(int colour) { return ShieldColour.dye(colour); }

    @ModifyArg(method = "renderCanvas", index = 6, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"))
    private static int krs$frame(int colour) { return ShieldColour.frame(colour); }
}
