package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ScrollableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.MenuSkin;

/** The wheel moves the lists of the menus smoothly instead of in jumps. */
@Mixin(ScrollableWidget.class)
public abstract class MenuSlideMixin {
    @Shadow public abstract double getScrollY();
    @Shadow public abstract void setScrollY(double y);
    @Shadow public abstract int getMaxScrollY();

    @Unique private double krs$to;
    @Unique private boolean krs$slides, krs$own;

    @WrapOperation(method = "mouseScrolled", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/ScrollableWidget;setScrollY(D)V"))
    private void krs$wheel(ScrollableWidget w, double y, Operation<Void> original) {
        if (!GameMenu.buttons()) { original.call(w, y); return; }
        krs$to = Math.clamp((krs$slides ? krs$to : getScrollY()) + y - getScrollY(), 0, Math.max(0, getMaxScrollY()));
        krs$slides = true;
    }

    // anything else that moves the list (keys, the bar) wins at once
    @Inject(method = "setScrollY", at = @At("HEAD"))
    private void krs$other(double y, CallbackInfo ci) { if (!krs$own) krs$slides = false; }

    @Inject(method = "drawScrollbar", at = @At("HEAD"))
    private void krs$step(DrawContext c, int mouseX, int mouseY, CallbackInfo ci) {
        if (!krs$slides) return;
        double now = getScrollY(), next = MenuSkin.slide(now, krs$to);
        krs$own = true;
        setScrollY(next);
        krs$own = false;
        if (next == krs$to || Math.abs(getScrollY() - next) > 0.01) krs$slides = false;
    }
}
