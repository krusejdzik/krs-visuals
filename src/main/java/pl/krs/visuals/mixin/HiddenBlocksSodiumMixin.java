package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.render.HiddenBlocks;

/**
 * The same as HiddenBlocksMixin for players with Sodium, which builds chunks in its own way. Names are those of the
 * released game (method_8314 is getLightLevel), so it does nothing in the development environment or without Sodium.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class HiddenBlocksSodiumMixin {
    @ModifyReturnValue(method = "getBlockState(III)Lnet/minecraft/class_2680;", at = @At("RETURN"), require = 0, remap = false)
    private BlockState krs$hide(BlockState state, int x, int y, int z) {
        return HiddenBlocks.leavesOut(x, y, z, state) ? HiddenBlocks.instead(state) : state;
    }

    @ModifyReturnValue(method = "method_8314(Lnet/minecraft/class_1944;Lnet/minecraft/class_2338;)I", at = @At("RETURN"), require = 0, remap = false)
    private int krs$light(int own, LightType type, BlockPos pos) {
        return !HiddenBlocks.none() && HiddenBlocks.has(pos.asLong())
                ? HiddenBlocks.light((BlockRenderView) (Object) this, type, pos, own) : own;
    }
}
