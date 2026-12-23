package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EntryListWidget;
import net.minecraft.client.gui.widget.Widget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.MenuSkin;

@Mixin(EntryListWidget.class)
public abstract class MenuListMixin {
    @Inject(method = "drawMenuListBackground", at = @At("HEAD"), cancellable = true)
    private void krs$back(DrawContext c, CallbackInfo ci) {
        if (!GameMenu.buttons()) return;
        EntryListWidget<?> l = (EntryListWidget<?>) (Object) this;
        MenuSkin.list(c, l.getX(), l.getY(), l.getWidth(), l.getHeight());
        ci.cancel();
    }

    // the rows of a screen that has just been opened come in one after another
    @WrapOperation(method = "renderList", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/EntryListWidget;renderEntry(Lnet/minecraft/client/gui/DrawContext;IIFLnet/minecraft/client/gui/widget/EntryListWidget$Entry;)V"))
    private void krs$row(EntryListWidget<?> l, DrawContext c, int mouseX, int mouseY, float delta, @Coerce Widget e, Operation<Void> original) {
        float by = GameMenu.buttons() ? MenuSkin.late((e.getY() - l.getY()) / (float) Math.max(1, l.getHeight())) : 0;
        if (by <= 0) { original.call(l, c, mouseX, mouseY, delta, e); return; }
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(by, 0);
        original.call(l, c, mouseX, mouseY, delta, e);
        c.getMatrices().popMatrix();
    }

    @Inject(method = "drawHeaderAndFooterSeparators", at = @At("HEAD"), cancellable = true)
    private void krs$lines(DrawContext c, CallbackInfo ci) { if (GameMenu.buttons()) ci.cancel(); }

    // two rectangles, the edge and a black middle
    @WrapOperation(method = "drawSelectionHighlight", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private void krs$chosen(DrawContext c, int x0, int y0, int x1, int y1, int color, Operation<Void> original) {
        if (!GameMenu.buttons()) original.call(c, x0, y0, x1, y1, color);
        else if (color != 0xFF000000) MenuSkin.chosen(c, x0, y0, x1 - x0, y1 - y0);
    }
}
