package pl.krs.visuals.mixin;

import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.gui.QuadBuffers;

@Mixin(GuiRenderState.class)
public abstract class GuiBuffersMixin implements QuadBuffers.Owner {
    @Unique private QuadBuffers krs$shapes;

    @Override public QuadBuffers krs$buffers() {
        if (krs$shapes == null) krs$shapes = new QuadBuffers();
        return krs$shapes;
    }

    @Inject(method = "clear", at = @At("TAIL"))
    private void krs$resetShapes(CallbackInfo ci) {
        if (krs$shapes != null) krs$shapes.clear();
    }
}
