package pl.krs.visuals.mixin;

import net.minecraft.client.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.util.Fonts;

@Mixin(FontManager.class)
public abstract class FontWidthsMixin {
    @Inject(method = {"reload(Lnet/minecraft/client/font/FontManager$ProviderIndex;Lnet/minecraft/util/profiler/Profiler;)V",
            "setActiveFilters", "close"}, at = @At("TAIL"))
    private void krs$clearWidths(CallbackInfo ci) {
        Fonts.clearWidths();
    }
}
