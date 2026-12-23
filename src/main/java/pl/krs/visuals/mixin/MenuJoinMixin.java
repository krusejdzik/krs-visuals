package pl.krs.visuals.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.CookieStorage;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.krs.visuals.gui.JoinShow;

/** The flight through the sky while the game connects. Connecting itself is the game's own and is only watched. */
@Mixin(ConnectScreen.class)
public abstract class MenuJoinMixin {
    @Shadow private Text status;

    @Inject(method = "connect(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/network/ServerAddress;Lnet/minecraft/client/network/ServerInfo;ZLnet/minecraft/client/network/CookieStorage;)V", at = @At("HEAD"))
    private static void krs$start(Screen parent, MinecraftClient mc, ServerAddress address, ServerInfo info, boolean quick, CookieStorage cookies, CallbackInfo ci) { JoinShow.start(info); }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void krs$show(DrawContext c, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (JoinShow.connecting((ConnectScreen) (Object) this, c, mouseX, mouseY, delta, status)) ci.cancel();
    }
}
