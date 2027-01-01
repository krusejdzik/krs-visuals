package pl.krs.visuals.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.render.Around;
import pl.krs.visuals.render.BlockMap;
import pl.krs.visuals.render.Meadow;

/** Tells the living grass and the mirrors which blocks have changed. */
@Mixin(WorldRenderer.class)
public abstract class MeadowMixin {
    @Inject(method = "updateBlock", at = @At("HEAD"))
    private void krs$changed(BlockView world, BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo ci) {
        Meadow.changed(pos, before, after);
        Around.changed(pos);
        BlockMap.changed(pos);
        Bridges.WATER.blockChanged(pos, after);
    }

    @Inject(method = "setWorld", at = @At("HEAD"))
    private void krs$leave(ClientWorld world, CallbackInfo ci) {
        if (pl.krs.visuals.module.ModuleManager.onStage()) return;
        pl.krs.visuals.assembly.ClientModules.leaveWorld();
        Meadow.forget();
        pl.krs.visuals.render.ScreenPass.leaveWorld();
    }

    /** Other textures or options: everything is made again. */
    @Inject(method = "reload()V", at = @At("HEAD"))
    private void krs$again(CallbackInfo ci) { Meadow.again(); Around.again(); BlockMap.again(); Bridges.WATER.reload(); }
}
