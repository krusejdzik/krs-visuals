package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.MenuSkin;

@Mixin(SliderWidget.class)
public abstract class MenuSliderMixin {
    @Shadow protected double value;

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIIII)V"))
    private void krs$slider(DrawContext c, RenderPipeline pipeline, Identifier id, int x, int y, int w, int h, int color, Operation<Void> original) {
        if (!GameMenu.buttons()) original.call(c, pipeline, id, x, y, w, h, color);
        else if (w > 8) MenuSkin.slider(c, (ClickableWidget) (Object) this, value);
    }
}
