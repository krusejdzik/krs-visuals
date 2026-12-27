package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Windows;

/** The window comes up from a little below, over a world that may be blurred; the dimming behind it stays still. */
@Mixin(HandledScreen.class)
public abstract class WindowOpenMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"))
    private void krs$blur(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) { if (Windows.blurred()) ctx.applyBlur(); }

    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"))
    private void krs$down(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, Windows.drop());
    }

    @Inject(method = "renderBackground", at = @At("RETURN"))
    private void krs$back(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) { ctx.getMatrices().popMatrix(); }
}
