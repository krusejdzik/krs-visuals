package pl.krs.visuals.mixin;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.MenuShift;

/** The menu that is being left, over the finished picture of the new one. */
@Mixin(GameRenderer.class)
public abstract class MenuShiftMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;incrementFrame()V", shift = At.Shift.AFTER))
    private void krs$old(RenderTickCounter ticks, boolean tick, CallbackInfo ci) { MenuShift.draw(); }
}
