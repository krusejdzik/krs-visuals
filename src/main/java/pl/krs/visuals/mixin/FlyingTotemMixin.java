package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.effect.ClearView;

/** Where the totem flies after it has worked, and how large it is. */
@Mixin(InGameOverlayRenderer.class)
public abstract class FlyingTotemMixin {
    @Unique private static final Vector3f krs$at = new Vector3f();
    @Unique private boolean krs$shown = true;

    @WrapOperation(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private void krs$place(MatrixStack m, float x, float y, float z, Operation<Void> game) {
        krs$at.set(x, y, z);
        krs$shown = ClearView.totem(krs$at);
        game.call(m, krs$at.x, krs$at.y, krs$at.z);
    }

    @WrapOperation(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void krs$size(ItemRenderState item, MatrixStack m, OrderedRenderCommandQueue queue, int light, int overlay, int outline, Operation<Void> game) {
        if (!krs$shown) return;
        float k = ClearView.totemSize();
        if (k != 1) m.scale(k, k, k);
        game.call(item, m, queue, light, overlay, outline);
    }
}
