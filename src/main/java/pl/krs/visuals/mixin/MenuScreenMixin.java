package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.gui.MenuSkin;

/** The sky under every screen outside a world, and no tiled dirt over it. */
@Mixin(Screen.class)
public abstract class MenuScreenMixin {
    @Inject(method = "renderWithTooltip", at = @At("HEAD"))
    private void krs$sky(DrawContext c, int mouseX, int mouseY, float delta, CallbackInfo ci) { MenuSkin.before((Screen) (Object) this); }

    @Inject(method = "renderWithTooltip", at = @At("RETURN"))
    private void krs$done(DrawContext c, int mouseX, int mouseY, float delta, CallbackInfo ci) { MenuSkin.after(); }

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void krs$panorama(DrawContext c, float delta, CallbackInfo ci) { if (GameMenu.landscape()) ci.cancel(); }

    @Inject(method = "renderDarkening(Lnet/minecraft/client/gui/DrawContext;IIII)V", at = @At("HEAD"), cancellable = true)
    private void krs$darkening(DrawContext c, int x, int y, int w, int h, CallbackInfo ci) {
        if (!GameMenu.landscape() && !GameMenu.buttons()) return;
        if (MinecraftClient.getInstance().world != null) c.fillGradient(x, y, x + w, y + h, 0x8012131A, 0xB012131A);
        ci.cancel();
    }
}
