package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.Deaths;

/** A dead body is not drawn while an effect plays in its place. Living entities are never hidden. */
@Mixin(EntityRenderManager.class)
public abstract class HideBodyMixin {
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean krs$hideBody(boolean visible, Entity entity, Frustum frustum, double x, double y, double z) {
        return visible && !Deaths.isHidden(entity);
    }
}
