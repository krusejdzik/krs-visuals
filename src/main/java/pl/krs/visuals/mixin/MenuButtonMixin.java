package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.MenuSkin;

@Mixin(PressableWidget.class)
public abstract class MenuButtonMixin {
    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void krs$button(DrawContext c, CallbackInfo ci) {
        if (!GameMenu.buttons()) return;
        MenuSkin.button(c, (ClickableWidget) (Object) this);
        ci.cancel();
    }
}
