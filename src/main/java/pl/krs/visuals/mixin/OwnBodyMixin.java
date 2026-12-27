package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.OwnBody;

/** Lets the game draw the own figure in first person as well. */
@Mixin(WorldRenderer.class)
public abstract class OwnBodyMixin {
    @ModifyExpressionValue(method = "fillEntityRenderStates", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;isThirdPerson()Z"))
    private boolean krs$ownBody(boolean third) { return third || OwnBody.shows(); }

    @Inject(method = "getAndUpdateRenderState", at = @At("RETURN"))
    private void krs$shape(Entity entity, float tickProgress, CallbackInfoReturnable<EntityRenderState> cir) { OwnBody.shape(entity, cir.getReturnValue(), tickProgress); }
}
