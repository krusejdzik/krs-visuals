package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.SwingAnimation;

@Mixin(HeldItemRenderer.class)
public abstract class SwingAnimationMixin {
    @Inject(method = "swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V",
            at = @At("HEAD"), cancellable = true)
    private void krs$swingArm(float swingProgress, MatrixStack matrices, int side, Arm arm, CallbackInfo ci) {
        if (SwingAnimation.item(matrices, swingProgress, arm)) ci.cancel();
    }

    /** The empty hand does not go through swingArm. */
    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderArmHoldingItem(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IFFLnet/minecraft/util/Arm;)V"))
    private void krs$emptyHand(HeldItemRenderer self, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, float equip, float swing, Arm arm, Operation<Void> original) {
        matrices.push();
        boolean ours = SwingAnimation.hand(matrices, swing, arm);
        original.call(self, matrices, queue, light, equip, ours ? 0f : swing, arm);
        matrices.pop();
    }
}
