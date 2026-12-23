package pl.krs.visuals.mixin;

import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.gui.MenuSkin;

/** Buttons that cannot be pressed now keep a second, grey label. */
@Mixin(ClickableWidget.InactivityIndicatingWidget.class)
public abstract class MenuInactiveMixin {
    @ModifyVariable(method = "makeInactive", at = @At("HEAD"), argsOnly = true)
    private static Text krs$grey(Text t) { return MenuSkin.text(t); }
}
