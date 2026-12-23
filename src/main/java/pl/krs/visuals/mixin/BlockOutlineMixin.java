package pl.krs.visuals.mixin;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.WorldRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.BlockOutline;

@Mixin(WorldRenderer.class)
public abstract class BlockOutlineMixin {
    @Inject(method = "renderTargetBlockOutline", at = @At("HEAD"), cancellable = true)
    private void krs$outline(VertexConsumerProvider.Immediate consumers, MatrixStack matrices, boolean translucent,
                             WorldRenderState state, CallbackInfo ci) {
        var o = state.outlineRenderState;
        if (o == null || o.shape().isEmpty()) return;
        if (BlockOutline.replace(o.shape().getBoundingBox().offset(o.pos()))) ci.cancel();
    }
}
