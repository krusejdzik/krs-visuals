package pl.krs.visuals.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.HeldArm;
import pl.krs.visuals.effect.ViewModel;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void krs$beforeRenderItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                      float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                                      OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (pl.krs.visuals.effect.Ride.hidesHand(item)) { ci.cancel(); return; }
        ViewModel.beforeRender(matrices);
        if (hand == Hand.MAIN_HAND && pl.krs.visuals.effect.Knives.first(player, item, equipProgress, swingProgress, matrices, queue, light)) {
            ViewModel.afterRender(matrices);
            ci.cancel();
            return;
        }
        HeldArm.before(player, item, hand == Hand.MAIN_HAND, matrices);
    }

    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V", at = @At("HEAD"))
    private void krs$arm(LivingEntity entity, ItemStack stack, ItemDisplayContext context, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        HeldArm.draw(entity, stack, context, matrices, queue, light);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void krs$afterRenderItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                     float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                                     OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        HeldArm.after(matrices);
        ViewModel.afterRender(matrices);
    }
}
