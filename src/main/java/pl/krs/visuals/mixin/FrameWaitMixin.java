package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.style.Theme;

/** The game skips this call entirely when uncapped. Preserve its timing and event processing. */
@Mixin(MinecraftClient.class)
public abstract class FrameWaitMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V", remap = false), require = 0)
    private void krs$wait(int fps, Operation<Void> original) {
        long start = System.nanoTime();
        original.call(fps);
        Theme.waited(fps, start, System.nanoTime());
    }
}
