package pl.krs.visuals.mixin;

import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.screen.SlotLock;

@Mixin(MerchantScreen.class)
public abstract class SlotLockTradeMixin {
    @Shadow private int selectedIndex;
    @Unique private int krs$previousOffer;

    @Inject(method = "syncRecipeIndex", at = @At("HEAD"), cancellable = true)
    private void krs$autofill(CallbackInfo ci) {
        var offers = ((MerchantScreen) (Object) this).getScreenHandler().getRecipes();
        if (selectedIndex >= 0 && selectedIndex < offers.size() && SlotLock.blockTrade(offers.get(selectedIndex))) {
            selectedIndex = krs$previousOffer;
            ci.cancel();
        } else {
            krs$previousOffer = selectedIndex;
        }
    }
}
