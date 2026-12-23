package pl.krs.visuals.mixin;

import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.effect.LivingSky;

/** The clouds made of blocks fade away while a sky of the day shows its own. */
@Mixin(WorldRenderer.class)
public abstract class BlockCloudsMixin {
    @ModifyVariable(method = "renderClouds", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int krs$fewerClouds(int color) {
        float left = LivingSky.blockClouds();
        return left >= 1f ? color : Math.round((color >>> 24) * left) << 24 | color & 0xFFFFFF;
    }
}
