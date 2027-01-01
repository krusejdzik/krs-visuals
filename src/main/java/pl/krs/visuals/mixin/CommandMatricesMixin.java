package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.command.BatchingRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.render.CommandMatrices;

@Mixin(BatchingRenderCommandQueue.class)
public abstract class CommandMatricesMixin {
    @Unique private CommandMatrices krs$poses;

    @WrapOperation(method = {"submitModel", "submitModelPart", "submitItem", "submitFire", "submitBlock", "submitBlockStateModel"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack$Entry;copy()Lnet/minecraft/client/util/math/MatrixStack$Entry;"))
    private MatrixStack.Entry krs$pose(MatrixStack.Entry pose, Operation<MatrixStack.Entry> copy) {
        if (krs$poses == null) krs$poses = new CommandMatrices();
        return krs$poses.copy(pose, copy);
    }

    @Inject(method = "clear", at = @At("TAIL"))
    private void krs$free(CallbackInfo ci) {
        if (krs$poses != null) krs$poses.clear();
    }
}
