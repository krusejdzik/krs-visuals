package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.InventoryFigure;

/** Tells which figure is the player's own one in a window with items. */
@Mixin(InventoryScreen.class)
public abstract class InventoryFigureMixin {
    @Inject(method = "drawEntity(Lnet/minecraft/entity/LivingEntity;)Lnet/minecraft/client/render/entity/state/EntityRenderState;", at = @At("RETURN"))
    private static void krs$made(LivingEntity e, CallbackInfoReturnable<EntityRenderState> cir) { InventoryFigure.made(e, cir.getReturnValue()); }

    @ModifyVariable(method = "drawEntity(Lnet/minecraft/client/gui/DrawContext;IIIIIFFFLnet/minecraft/entity/LivingEntity;)V", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private static int krs$size(int same, DrawContext ctx, int x1, int y1, int x2, int y2, int size, float up, float mouseX, float mouseY, LivingEntity e) { return InventoryFigure.size(size, e); }
}
