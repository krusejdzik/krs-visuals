package pl.krs.visuals.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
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
        ViewModel.beforeRender(matrices, item);
        if (hand == Hand.MAIN_HAND && pl.krs.visuals.effect.Knives.first(player, item, equipProgress, swingProgress, matrices, queue, light)) {
            ViewModel.afterRender(matrices);
            ci.cancel();
            return;
        }
        if (HeldArm.render((HeldItemRenderer) (Object) this, player, hand, tickDelta, swingProgress, item, equipProgress, matrices, queue, light)) {
            ViewModel.afterRender(matrices);
            ci.cancel();
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void krs$afterRenderItem(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                     float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                                     OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        ViewModel.afterRender(matrices);
    }
}
