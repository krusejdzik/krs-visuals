package pl.krs.visuals.mixin;

import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.Around;
import pl.krs.visuals.render.BlockMap;

/** The light of a section has changed or has only just come: what the water and the shadows know about it is old. */
@Mixin(ClientChunkManager.class)
public abstract class LightNewsMixin {
    @Inject(method = "onLightUpdate", at = @At("HEAD"))
    private void krs$light(LightType type, ChunkSectionPos where, CallbackInfo ci) {
        Around.changed(where);
        BlockMap.changed(where);
    }
}
