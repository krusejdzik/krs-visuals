package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.gui.CardsMenu;
import pl.krs.visuals.gui.TitleMenu;

/** In-Game Account Switcher writes the name of the account where the vanilla menu has free space; in ours that is the middle of the picture. */
@Pseudo
@Mixin(targets = "ru.vidtu.ias.IASMinecraft", remap = false)
public abstract class MenuAccountsMixin {
    @Inject(method = "onDraw", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void krs$clean(CallbackInfo ci) {
        var s = MinecraftClient.getInstance().currentScreen;
        if (s instanceof TitleMenu || s instanceof CardsMenu) ci.cancel();
    }
}
