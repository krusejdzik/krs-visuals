package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import pl.krs.visuals.gui.OptionsMenu;

/** The headers in the list of keys forget where the list begins; see {@link MenuRowsMixin}. */
@Mixin(targets = "net.minecraft.client.gui.screen.option.ControlsListWidget$CategoryEntry")
public abstract class MenuKeyHeadersMixin {
    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/NarratedMultilineTextWidget;setPosition(II)V"), index = 0)
    private int krs$besideColumn(int x) { return x + OptionsMenu.column(MinecraftClient.getInstance().currentScreen); }
}
