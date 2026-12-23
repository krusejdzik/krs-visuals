package pl.krs.visuals.mixin;

import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.gui.MenuSkin;

/** Labels of widgets: our typeface, and Polish whatever the language of the game. */
@Mixin(ClickableWidget.class)
public abstract class MenuTextMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static Text krs$first(Text t) { return MenuSkin.text(t); }

    @ModifyVariable(method = "setMessage", at = @At("HEAD"), argsOnly = true)
    private Text krs$later(Text t) { return MenuSkin.text(t); }
}
