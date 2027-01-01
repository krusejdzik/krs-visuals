package pl.krs.visuals.mixin;

import net.minecraft.client.network.ClientCommandSource;
import net.minecraft.command.CommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.screen.LiveMode;

import java.util.Collection;
import java.util.Collections;

/** Hints for commands offer the place of the block looked at; without it they offer "~ ~ ~", as they do when no block is there. */
@Mixin(ClientCommandSource.class)
public abstract class LivePlaceHintsMixin {
    @Inject(method = {"getBlockPositionSuggestions", "getPositionSuggestions"}, at = @At("HEAD"), cancellable = true)
    private void krs$here(CallbackInfoReturnable<Collection<CommandSource.RelativePosition>> cir) {
        if (LiveMode.hidesPlace()) cir.setReturnValue(Collections.singleton(CommandSource.RelativePosition.ZERO_WORLD));
    }
}
