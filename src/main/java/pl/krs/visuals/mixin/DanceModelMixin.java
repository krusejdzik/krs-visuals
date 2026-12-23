package pl.krs.visuals.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Dance;

/** Limbs of the dancing player and of the armour worn. Only the picture on this computer changes. */
@Mixin(BipedEntityModel.class)
public abstract class DanceModelMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void krs$dance(BipedEntityRenderState state, CallbackInfo ci) {
        if (!Dance.dances(state)) return;
        Dance.limb(0, head);
        Dance.limb(1, body);
        Dance.limb(2, rightArm);
        Dance.limb(3, leftArm);
        Dance.limb(4, rightLeg);
        Dance.limb(5, leftLeg);
    }
}
