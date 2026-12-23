package pl.krs.visuals.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.Deaths;

/** A dead body is not drawn while an effect plays in its place. Living entities are never hidden. */
@Mixin(EntityRenderManager.class)
public abstract class HideBodyMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void krs$hideBody(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (Deaths.isHidden(entity)) cir.setReturnValue(false);
    }
}
