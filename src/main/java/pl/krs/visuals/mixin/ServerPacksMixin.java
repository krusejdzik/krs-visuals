package pl.krs.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.resource.server.ServerResourcePackLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import pl.krs.visuals.screen.ServerPacks;

import java.net.URL;
import java.util.UUID;

/** A pack offered while playing. The saved list of servers is not changed. */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class ServerPacksMixin {
    @Shadow @Final protected ServerInfo serverInfo;

    @WrapOperation(method = "onResourcePackSend", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ServerInfo;getResourcePackPolicy()Lnet/minecraft/client/network/ServerInfo$ResourcePackPolicy;"))
    private ServerInfo.ResourcePackPolicy krs$skip(ServerInfo info, Operation<ServerInfo.ResourcePackPolicy> chosen) { return ServerPacks.policy(chosen.call(info)); }

    /** Switched on after joining, the loader still waits for the player's answer and the server for ours: decline first, as the game's own "No" does. */
    @WrapOperation(method = "onResourcePackSend", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resource/server/ServerResourcePackLoader;addResourcePack(Ljava/util/UUID;Ljava/net/URL;Ljava/lang/String;)V"))
    private void krs$answer(ServerResourcePackLoader loader, UUID id, URL url, String hash, Operation<Void> add) {
        if (serverInfo != null && ServerPacks.policy(serverInfo.getResourcePackPolicy()) != serverInfo.getResourcePackPolicy()) loader.declineAll();
        add.call(loader, id, url, hash);
    }
}
