package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every living entity starts each frame with a head item state, almost always empty.
 * A layer can own a large mesh even without any quads. Let vanilla addLayers allocate
 * it on first use. Never share a mutable layer between items or queued render commands.
 */
@Mixin(ItemRenderState.class)
public abstract class EmptyItemLayerMixin {
    @Unique private static final LayerRenderState[] KRS_EMPTY = new LayerRenderState[0];
    @Shadow private LayerRenderState[] layers;
    @Shadow public abstract void addLayers(int count);

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "net/minecraft/client/render/item/ItemRenderState$LayerRenderState"))
    private LayerRenderState krs$defer(ItemRenderState owner, Operation<LayerRenderState> create) {
        return owner.getClass() == ItemRenderState.class ? null : create.call(owner);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void krs$empty(CallbackInfo ci) {
        if (layers.length == 1 && layers[0] == null) layers = KRS_EMPTY;
    }

    // isSideLit can ask for the first layer before newLayer. Reserving one keeps layerCount at zero.
    @ModifyExpressionValue(method = "getFirstLayer", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/render/item/ItemRenderState;layers:[Lnet/minecraft/client/render/item/ItemRenderState$LayerRenderState;"))
    private LayerRenderState[] krs$first(LayerRenderState[] current) {
        if (current.length != 0) return current;
        addLayers(1);
        return layers;
    }
}
