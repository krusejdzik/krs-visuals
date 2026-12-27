package pl.krs.visuals.mixin;

import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Dance;
import pl.krs.visuals.effect.Emotes;
import pl.krs.visuals.effect.InventoryFigure;
import pl.krs.visuals.effect.Ride;
import pl.krs.visuals.render.Joints;

/** Jumps, turns and flips of the dancing player. The player itself stands still. */
@Mixin(PlayerEntityRenderer.class)
public abstract class DanceBodyMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
    private void krs$dance(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float height, CallbackInfo ci) {
        if (InventoryFigure.is(state)) return;
        Ride.before(state);
        Emotes.before(state);
        Dance.Body b = Dance.body(state);
        if (b == null) return;
        matrices.multiplyPositionMatrix(b.whole(1));
        state.light = b.light(state.light);
    }

    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("HEAD"))
    private void krs$calm(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float height, CallbackInfo ci) { if (!InventoryFigure.is(state)) Ride.calm(state); }

    /** The hand in first person is a part of the same model. */
    @Inject(method = "renderArm", at = @At("HEAD"))
    private void krs$straight(CallbackInfo ci) { Joints.straighten(); }
}
