package pl.krs.visuals.mixin;

import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.gui.MenuSkin;

/** A title measures itself before it gets its message, so it has to know the final words at once. */
@Mixin(TextWidget.class)
public abstract class MenuTitleMixin {
    @ModifyVariable(method = "<init>(Lnet/minecraft/text/Text;Lnet/minecraft/client/font/TextRenderer;)V", at = @At("HEAD"), argsOnly = true)
    private static Text krs$words(Text t) { return MenuSkin.text(t); }
}
