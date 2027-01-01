package pl.krs.visuals.mixin;

import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.screen.LiveMode;

/** Remembers for a few seconds that a password has been sent, in case the server repeats it. The message itself goes on unchanged. */
@Mixin(ChatScreen.class)
public abstract class LiveChatSentMixin {
    @Inject(method = "sendMessage", at = @At("HEAD"))
    private void krs$sent(String message, boolean history, CallbackInfo ci) { LiveMode.sent(message); }
}
