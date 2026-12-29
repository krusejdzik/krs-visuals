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
import pl.krs.visuals.effect.Shields;

/** Another model in the place of the shield; where it is held, also when raised, stays as in the model of the game. */
@Mixin(ItemModelManager.class)
public abstract class ShieldItemMixin {
    @Inject(method = "update", at = @At("RETURN"))
    private void krs$shield(ItemRenderState state, ItemStack stack, ItemDisplayContext where, World world, HeldItemContext holder, int seed, CallbackInfo ci) {
        if (!stack.isOf(Items.SHIELD) || state.isEmpty()) return;
        Shields.Worn worn = Shields.worn(stack, holder == null ? null : holder.getEntity(), where);
        if (worn == null) return;
        ((ItemLayersAccessor) state).krs$layers()[0].setSpecialModel(Shields.ITEM, worn);
        state.addModelKey(worn);
    }
}
