package pl.krs.visuals.mixin;

import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.LiveMode;

/** Dots in the chat field for a password. Only the drawing: the field keeps what was typed. */
@Mixin(TextFieldWidget.class)
public abstract class LiveChatFieldMixin {
    @Shadow public abstract String getText();

    @Inject(method = "format", at = @At("HEAD"), cancellable = true)
    private void krs$dots(String piece, int first, CallbackInfoReturnable<OrderedText> cir) {
        OrderedText t = LiveMode.typed(getText(), piece, first);
        if (t != null) cir.setReturnValue(t);
    }
}
