package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.Knives;

/** The own figure holds the chosen knife instead of its sword; only the picture on this computer changes. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class KnifeBodyMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void krs$knife(ItemRenderState item, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int outline, Operation<Void> original,
                           @Local(argsOnly = true) ArmedEntityRenderState state, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) Arm arm) {
        if (state instanceof PlayerEntityRenderState p && Knives.body(p, stack, arm, matrices, queue, light)) return;
        original.call(item, matrices, queue, light, overlay, outline);
    }
}
