package pl.krs.visuals.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.ShieldColour;

/** Tells whose things are being drawn. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class ShieldHolderMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ArmedEntityRenderState;FF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void krs$from(MatrixStack m, OrderedRenderCommandQueue queue, int light, ArmedEntityRenderState state, float a, float b, CallbackInfo ci) {
        if (state instanceof PlayerEntityRenderState p) ShieldColour.holder(p.id);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void krs$to(MatrixStack m, OrderedRenderCommandQueue queue, int light, ArmedEntityRenderState state, float a, float b, CallbackInfo ci) { ShieldColour.nobody(); }
}
