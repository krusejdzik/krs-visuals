package pl.krs.visuals.mixin;

import net.minecraft.client.gui.hud.debug.DebugHudLines;
import net.minecraft.client.gui.hud.debug.LookingAtBlockDebugHudEntry;
import net.minecraft.client.gui.hud.debug.LookingAtFluidDebugHudEntry;
import net.minecraft.client.gui.hud.debug.PlayerPositionDebugHudEntry;
import net.minecraft.client.gui.hud.debug.PlayerSectionPositionDebugHudEntry;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.LiveMode;

/** The lines of F3 with a place in them: the player's own and that of the block looked at. */
@Mixin({PlayerPositionDebugHudEntry.class, PlayerSectionPositionDebugHudEntry.class, LookingAtBlockDebugHudEntry.class, LookingAtFluidDebugHudEntry.class})
public abstract class LiveDebugMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$hidden(DebugHudLines lines, World world, WorldChunk client, WorldChunk server, CallbackInfo ci) { if (LiveMode.hidesPlace()) ci.cancel(); }
}
