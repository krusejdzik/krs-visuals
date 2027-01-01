package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.Collections;

/** Leaf parts can use the shared empty iterator. Never cache the contents of a model. */
@Mixin(ModelPart.class)
public abstract class ModelChildrenMixin {
    @ModifyExpressionValue(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<ModelPart> krs$leaves(Collection<ModelPart> children) {
        return children.isEmpty() ? Collections.emptyList() : children;
    }
}
