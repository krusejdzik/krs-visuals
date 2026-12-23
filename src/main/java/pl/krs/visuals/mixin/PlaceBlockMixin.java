package pl.krs.visuals.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.BlockItem;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.krs.visuals.effect.PlaceAnimation;

/** Only watches what an ordinary click did to the world; the interaction itself is untouched. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class PlaceBlockMixin {
    @Unique private BlockPos krs$hit, krs$next;
    @Unique private BlockState krs$hitBefore, krs$nextBefore;

    @Inject(method = "interactBlock", at = @At("HEAD"))
    private void krs$before(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
        var world = MinecraftClient.getInstance().world;
        krs$hit = null;
        if (world == null || !(player.getStackInHand(hand).getItem() instanceof BlockItem)) return;
        krs$hit = hit.getBlockPos();
        krs$next = krs$hit.offset(hit.getSide());
        krs$hitBefore = world.getBlockState(krs$hit);
        krs$nextBefore = world.getBlockState(krs$next);
    }

    @Inject(method = "interactBlock", at = @At("RETURN"))
    private void krs$after(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
        var world = MinecraftClient.getInstance().world;
        if (krs$hit == null || world == null || !cir.getReturnValue().isAccepted()) return;
        BlockState next = world.getBlockState(krs$next), same = world.getBlockState(krs$hit);
        if (next != krs$nextBefore && !next.isAir()) PlaceAnimation.onPlaced(krs$next, next);
        // grass, snow and other replaceable blocks are replaced in place
        else if (same.getBlock() != krs$hitBefore.getBlock() && !same.isAir()) PlaceAnimation.onPlaced(krs$hit, same);
        krs$hit = null;
    }
}
