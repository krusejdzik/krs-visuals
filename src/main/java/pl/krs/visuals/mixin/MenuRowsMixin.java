package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.gui.OptionsMenu;

/** Rows of options stand in the middle of the screen, not of their list; beside our column they have to move with the list. */
@Mixin(targets = {"net.minecraft.client.gui.widget.OptionListWidget$WidgetEntry", "net.minecraft.client.gui.widget.OptionListWidget$Header"})
public abstract class MenuRowsMixin {
    @WrapOperation(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screen/Screen;width:I"))
    private int krs$besideColumn(Screen s, Operation<Integer> width) { return width.call(s) + OptionsMenu.column(s); }
}
