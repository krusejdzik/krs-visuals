package pl.krs.visuals.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.render.HiddenBlocks;

/**
 * The same as HiddenBlocksMixin for players with Sodium, which builds chunks in its own way. Names are those of the
 * released game (method_8314 is getLightLevel), so it does nothing in the development environment or without Sodium.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class HiddenBlocksSodiumMixin {
    @Inject(method = "getBlockState(III)Lnet/minecraft/class_2680;", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void krs$hide(int x, int y, int z, CallbackInfoReturnable<BlockState> cir) {
        if (HiddenBlocks.leavesOut(x, y, z, cir.getReturnValue())) cir.setReturnValue(HiddenBlocks.instead(cir.getReturnValue()));
    }

    @Inject(method = "method_8314(Lnet/minecraft/class_1944;Lnet/minecraft/class_2338;)I", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void krs$light(LightType type, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (!HiddenBlocks.none() && HiddenBlocks.has(pos.asLong()))
            cir.setReturnValue(HiddenBlocks.light((BlockRenderView) (Object) this, type, pos, cir.getReturnValueI()));
    }
}
