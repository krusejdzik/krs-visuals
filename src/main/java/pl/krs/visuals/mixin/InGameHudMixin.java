package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.screen.Crosshair;
import pl.krs.visuals.screen.PotionTimers;
import pl.krs.visuals.screen.SlotLock;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    /** The stage of the preview covers the world, so nothing of the world is written over it. */
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$stage(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof pl.krs.visuals.gui.SettingsScreen s && s.staged()) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void krs$hideVanillaCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ModuleManager.isOn(Crosshair.class)) ci.cancel();
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void krs$hideVanillaEffects(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (PotionTimers.replacesVanilla()) ci.cancel();
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void krs$ownHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (pl.krs.visuals.screen.Hotbar.replaces()) ci.cancel();
    }

    @Inject(method = "renderHotbar", at = @At("TAIL"))
    private void krs$lockedSlots(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        SlotLock.drawBar(context, context.getScaledWindowWidth() / 2 - 88, context.getScaledWindowHeight() - 19);
    }

    @Inject(method = "renderMainHud", at = @At("HEAD"), cancellable = true)
    private void krs$filmView(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (pl.krs.visuals.effect.LiveEdit.hidesHotbar()) ci.cancel();
    }
}
