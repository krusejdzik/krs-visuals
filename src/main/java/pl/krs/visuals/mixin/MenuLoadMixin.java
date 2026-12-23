package pl.krs.visuals.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.gui.JoinShow;

/** The same flight goes on while the first chunks arrive; later loading (portals, death) looks as in the game. */
@Mixin(LevelLoadingScreen.class)
public abstract class MenuLoadMixin {
    @Shadow private float loadProgress;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$show(DrawContext c, int mouseX, int mouseY, float delta, CallbackInfo ci) { if (JoinShow.loading((LevelLoadingScreen) (Object) this, c, loadProgress)) ci.cancel(); }

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void krs$back(DrawContext c, int mouseX, int mouseY, float delta, CallbackInfo ci) { if (JoinShow.covers((LevelLoadingScreen) (Object) this)) ci.cancel(); }
}
