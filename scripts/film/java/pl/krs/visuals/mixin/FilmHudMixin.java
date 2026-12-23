package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.dev.Film;

/** The hand stays in the picture, the hotbar and the crosshair do not. */
@Mixin(InGameHud.class)
abstract class FilmHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void film(DrawContext c, RenderTickCounter t, CallbackInfo ci) { if (Film.clean()) ci.cancel(); }
}
