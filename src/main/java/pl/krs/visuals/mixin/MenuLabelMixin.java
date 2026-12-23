package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.gui.MenuSkin;

/** Words the game's menus draw themselves: names of keys, headers of lists. */
@Mixin(DrawContext.class)
public abstract class MenuLabelMixin {
    @ModifyVariable(method = {"drawCenteredTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V", "drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"},
            at = @At("HEAD"), argsOnly = true)
    private Text krs$words(Text t) { return MenuSkin.label(t); }
}
