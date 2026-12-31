package pl.krs.visuals.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.FluidRenderer;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.Water;

/** Leaves water out of the drawn chunk while the living water draws it. */
@Mixin(FluidRenderer.class)
public abstract class HiddenWaterMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$hide(BlockRenderView world, BlockPos pos, VertexConsumer to, BlockState block, FluidState fluid, CallbackInfo ci) {
        if (Water.hides(fluid)) ci.cancel();
    }
}
