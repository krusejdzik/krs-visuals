package pl.krs.visuals.mixin;

import net.minecraft.client.util.ChatMessages;
import net.minecraft.text.StringVisitable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.effect.LiveMode;

/** Lines of the chat are broken with the name that will be seen. */
@Mixin(ChatMessages.class)
public abstract class LiveChatLinesMixin {
    @ModifyVariable(method = "breakRenderedChatMessageLines", at = @At("HEAD"), argsOnly = true)
    private static StringVisitable krs$name(StringVisitable t) { return LiveMode.text(t); }
}
