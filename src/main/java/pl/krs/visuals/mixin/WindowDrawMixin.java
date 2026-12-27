package pl.krs.visuals.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Windows;

/** The pictures of a window with items are drawn in the chosen look. Outside such a window each of these is one glance at an empty field. */
@Mixin(DrawContext.class)
public abstract class WindowDrawMixin {
    @Inject(method = "drawTexturedQuad(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIFFFFI)V", at = @At("HEAD"), cancellable = true)
    private void krs$window(RenderPipeline pipeline, Identifier id, int x1, int x2, int y1, int y2, float u1, float u2, float v1, float v2, int color, CallbackInfo ci) {
        if (Windows.window((DrawContext) (Object) this, id, x1, x2, y1, y2, u1, v1)) ci.cancel();
    }

    @Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V", at = @At("HEAD"), cancellable = true)
    private void krs$sprite(RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, int color, CallbackInfo ci) {
        if (Windows.sprite((DrawContext) (Object) this, id, x, y, w, h, color)) ci.cancel();
    }

    @Inject(method = "drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIIIIIII)V", at = @At("HEAD"), cancellable = true)
    private void krs$part(RenderPipeline pipeline, Identifier id, int tw, int th, int u, int v, int x, int y, int w, int h, int color, CallbackInfo ci) {
        if (Windows.part((DrawContext) (Object) this, id, tw, th, u, v, x, y, w, h, color)) ci.cancel();
    }

    /** The player's figure is drawn apart from the rest and does not know that the window is still coming up. */
    @ModifyVariable(method = "addEntity", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int krs$top(int y) { return y + Math.round(Windows.drop()); }

    @ModifyVariable(method = "addEntity", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private int krs$bottom(int y) { return y + Math.round(Windows.drop()); }

    @ModifyVariable(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V", at = @At("HEAD"), argsOnly = true)
    private OrderedText krs$words(OrderedText t, TextRenderer r, OrderedText same, int x, int y, int color, boolean shadow) { return Windows.words(t, color, shadow); }

    @ModifyVariable(method = "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/OrderedText;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int krs$ink(int c, TextRenderer r, OrderedText t, int x, int y, int color, boolean shadow) { return Windows.ink(c, shadow); }
}
