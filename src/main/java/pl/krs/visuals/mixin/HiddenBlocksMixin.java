package pl.krs.visuals.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.render.HiddenBlocks;

/** Leaves a block out of the drawn chunk while PlaceAnimation or the living grass draws it. */
@Mixin(ChunkRendererRegion.class)
public abstract class HiddenBlocksMixin implements BlockRenderView {
    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void krs$hide(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (HiddenBlocks.leavesOut(pos.getX(), pos.getY(), pos.getZ(), cir.getReturnValue())) cir.setReturnValue(HiddenBlocks.instead(cir.getReturnValue()));
    }

    @Override
    public int getLightLevel(LightType type, BlockPos pos) {
        int own = getLightingProvider().get(type).getLightLevel(pos);
        return !HiddenBlocks.none() && HiddenBlocks.has(pos.asLong()) ? HiddenBlocks.light(this, type, pos, own) : own;
    }
}
