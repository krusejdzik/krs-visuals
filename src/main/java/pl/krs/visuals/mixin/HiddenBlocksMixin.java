package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.render.HiddenBlocks;

/** Leaves a block out of the drawn chunk while PlaceAnimation or the living grass draws it. */
@Mixin(ChunkRendererRegion.class)
public abstract class HiddenBlocksMixin implements BlockRenderView {
    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState krs$hide(BlockState state, BlockPos pos) {
        return HiddenBlocks.leavesOut(pos.getX(), pos.getY(), pos.getZ(), state) ? HiddenBlocks.instead(state) : state;
    }

    @Override
    public int getLightLevel(LightType type, BlockPos pos) {
        int own = getLightingProvider().get(type).getLightLevel(pos);
        return !HiddenBlocks.none() && HiddenBlocks.has(pos.asLong()) ? HiddenBlocks.light(this, type, pos, own) : own;
    }
}
