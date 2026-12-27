package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.LiveMode;

/** The hints above the chat field repeat the end of the command when something is wrong with it. */
@Mixin(ChatInputSuggestor.class)
public abstract class LiveSuggestMixin {
    @Shadow @Final TextFieldWidget textField;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$quiet(DrawContext ctx, int mouseX, int mouseY, CallbackInfo ci) { if (LiveMode.hidesHints(textField.getText())) ci.cancel(); }
}
