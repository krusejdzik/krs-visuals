package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Windows;

/** The look of windows with items lasts exactly as long as such a window is being drawn. */
@Mixin(Screen.class)
public abstract class WindowScreenMixin {
    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void krs$begin(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) { Windows.begin((Screen) (Object) this, ctx); }

    @Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V"))
    private void krs$down(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, Windows.drop());
    }

    @Inject(method = "renderWithTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(Lnet/minecraft/client/gui/DrawContext;IIF)V", shift = At.Shift.AFTER))
    private void krs$back(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) { ctx.getMatrices().popMatrix(); }

    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void krs$end(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) { Windows.end(); }
}
