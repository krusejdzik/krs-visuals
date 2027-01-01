package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.screen.SlotLock;

@Mixin(HandledScreen.class)
public abstract class SlotLockScreenMixin {
    @Shadow private boolean cancelNextRelease;
    @Shadow private boolean doubleClicking;

    // Stop a gesture before vanilla remembers a source for touch dragging or Shift + double-click.
    @Inject(method = "mouseClicked", cancellable = true, at = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;lastClickedSlot:Lnet/minecraft/screen/slot/Slot;"))
    private void krs$start(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir, @Local Slot slot) {
        if ((click.button() == 0 || click.button() == 1) && SlotLock.blockClick(slot, click.button(), SlotActionType.PICKUP)) {
            doubleClicking = false;
            cancelNextRelease = true;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "drawSlot", at = @At("TAIL"))
    private void krs$mark(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        SlotLock.drawSlot(context, slot);
    }
}
