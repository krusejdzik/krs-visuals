package pl.krs.visuals.mixin;

import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import pl.krs.visuals.render.Bendy;
import pl.krs.visuals.render.Joints;

/** A held item stays in the hand of a bent arm. */
@Mixin({PlayerEntityModel.class, BipedEntityModel.class})
public abstract class BendyHandMixin {
    @Inject(method = {"setArmAngle(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;)V",
            "setArmAngle(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;)V"}, at = @At("TAIL"))
    private void krs$elbow(@Coerce BipedEntityRenderState state, Arm arm, MatrixStack matrices, CallbackInfo ci) {
        Joints j = ((Bendy) this).krs$joints(false);
        if (j != null) j.hold(arm == Arm.RIGHT, matrices);
    }
}
