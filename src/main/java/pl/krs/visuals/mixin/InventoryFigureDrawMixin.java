package pl.krs.visuals.mixin;

import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.InventoryFigure;

/** The figure in a window has its own small picture; what the player wears goes there too. */
@Mixin(EntityGuiElementRenderer.class)
public abstract class InventoryFigureDrawMixin extends SpecialGuiElementRenderer<EntityGuiElementRenderState> {
    private InventoryFigureDrawMixin(VertexConsumerProvider.Immediate consumers) { super(consumers); }

    @Inject(method = "render(Lnet/minecraft/client/gui/render/state/special/EntityGuiElementRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V", at = @At("TAIL"))
    private void krs$worn(EntityGuiElementRenderState state, MatrixStack matrices, CallbackInfo ci) { InventoryFigure.draw(state.renderState(), matrices.peek().getPositionMatrix(), vertexConsumers); }
}
