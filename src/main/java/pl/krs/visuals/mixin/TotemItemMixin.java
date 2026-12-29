package pl.krs.visuals.mixin;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.Totems;

/** Another model in the place of the totem; where and how large it is stays as in the model of the game or of a texture pack. */
@Mixin(ItemModelManager.class)
public abstract class TotemItemMixin {
    @Inject(method = "update", at = @At("RETURN"))
    private void krs$totem(ItemRenderState state, ItemStack stack, ItemDisplayContext where, World world, HeldItemContext holder, int seed, CallbackInfo ci) {
        if (!stack.isOf(Items.TOTEM_OF_UNDYING) || state.isEmpty()) return;
        Totems.Worn worn = Totems.worn(holder == null ? null : holder.getEntity());
        if (worn == null) return;
        ((ItemLayersAccessor) state).krs$layers()[0].setSpecialModel(Totems.ITEM, worn);
        state.addModelKey(worn);
    }
}
