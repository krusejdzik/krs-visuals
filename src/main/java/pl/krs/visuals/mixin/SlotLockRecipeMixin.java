package pl.krs.visuals.mixin;

import net.minecraft.client.gui.screen.recipebook.RecipeBookWidget;
import net.minecraft.client.gui.screen.recipebook.RecipeResultCollection;
import net.minecraft.recipe.NetworkRecipeId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.screen.SlotLock;

@Mixin(RecipeBookWidget.class)
public abstract class SlotLockRecipeMixin {
    @Inject(method = "select", at = @At("HEAD"), cancellable = true)
    private void krs$autofill(RecipeResultCollection results, NetworkRecipeId id, boolean craftAll, CallbackInfoReturnable<Boolean> cir) {
        if (!ModuleManager.isOn(SlotLock.class)) return;
        for (var entry : results.getAllRecipes()) {
            if (entry.id().equals(id)) {
                if (SlotLock.blockRecipe(entry)) cir.setReturnValue(false);
                return;
            }
        }
    }
}
