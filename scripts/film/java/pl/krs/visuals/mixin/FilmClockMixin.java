package pl.krs.visuals.mixin;

import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.dev.Clock;

@Mixin(RenderTickCounter.Dynamic.class)
abstract class FilmClockMixin {
    @Shadow private float dynamicDeltaTicks;
    @Shadow private float tickProgress;
    @Shadow private long lastTimeMillis;

    @Inject(method = "beginRenderTick(J)I", at = @At("HEAD"), cancellable = true)
    private void film(long ms, CallbackInfoReturnable<Integer> cir) {
        if (!Clock.on()) return;
        lastTimeMillis = ms;
        int each = Clock.FPS / 20;
        dynamicDeltaTicks = 1f / each;
        Clock.sub = (Clock.sub + 1) % each;
        tickProgress = Clock.sub / (float) each;
        cir.setReturnValue(Clock.sub == 0 ? 1 : 0);
    }
}
