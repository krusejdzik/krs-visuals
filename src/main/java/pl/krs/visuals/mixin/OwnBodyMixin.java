package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.OwnBody;

/** Lets the game draw the own figure in first person as well. */
@Mixin(WorldRenderer.class)
public abstract class OwnBodyMixin {
    @ModifyExpressionValue(method = "fillEntityRenderStates", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;isThirdPerson()Z"))
    private boolean krs$ownBody(boolean third) { return third || OwnBody.shows(); }

    @ModifyReturnValue(method = "getAndUpdateRenderState", at = @At("RETURN"))
    private EntityRenderState krs$shape(EntityRenderState state, Entity entity, float tickProgress) {
        OwnBody.shape(entity, state, tickProgress);
        return state;
    }
}
