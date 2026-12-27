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
import pl.krs.visuals.effect.OwnBody;

/** The head and the hands stay out of the own body seen from its eyes. One model draws many figures, so what was hidden comes back with the next one. */
@Mixin(BipedEntityModel.class)
public abstract class OwnBodyModelMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Unique private boolean krs$head, krs$right, krs$left;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
    private void krs$hide(BipedEntityRenderState state, CallbackInfo ci) {
        if (krs$head) { head.visible = true; krs$head = false; }
        if (krs$right) { rightArm.visible = true; krs$right = false; }
        if (krs$left) { leftArm.visible = true; krs$left = false; }
        if (!OwnBody.is(state)) return;
        if (head.visible) { head.visible = false; krs$head = true; }
        if (rightArm.visible && OwnBody.hidesRight()) { rightArm.visible = false; krs$right = true; }
        if (leftArm.visible && OwnBody.hidesLeft()) { leftArm.visible = false; krs$left = true; }
    }
}
