package pl.krs.visuals.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Dance;
import pl.krs.visuals.render.Bendy;
import pl.krs.visuals.render.Joints;

/** Limbs of the dancing player and of the armour worn. Only the picture on this computer changes. */
@Mixin(BipedEntityModel.class)
public abstract class DanceModelMixin implements Bendy {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Unique private Joints krs$joints;

    @Override
    public Joints krs$joints(boolean make) {
        if (krs$joints == null && make) krs$joints = new Joints(rightArm, leftArm, rightLeg, leftLeg);
        return krs$joints;
    }

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void krs$dance(BipedEntityRenderState state, CallbackInfo ci) {
        boolean mine = Dance.dances(state);
        Joints j = krs$joints(mine && Dance.bends());
        if (j != null) for (int i = 0; i < 4; i++) j.bend(i, mine ? Dance.bend(i + 2) : 0, mine && i < 2 ? Dance.swell(i) : 0);
        if (!mine) return;
        Dance.limb(0, head);
        Dance.limb(1, body);
        Dance.limb(2, rightArm);
        Dance.limb(3, leftArm);
        Dance.limb(4, rightLeg);
        Dance.limb(5, leftLeg);
    }
}
