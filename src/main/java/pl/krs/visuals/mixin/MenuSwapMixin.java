package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.render.MenuShift;

/** Our start screen, servers and options in the place of the game's. */
@Mixin(MinecraftClient.class)
public abstract class MenuSwapMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen krs$swap(Screen s) {
        Screen to = GameMenu.swap(s);
        MenuShift.leave(((MinecraftClient) (Object) this).currentScreen, to);
        return to;
    }

    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "()Lnet/minecraft/client/gui/screen/TitleScreen;"))
    private TitleScreen krs$title(TitleScreen s) { return (TitleScreen) GameMenu.swap(s); }
}
