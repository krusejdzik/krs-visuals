package pl.krs.visuals.mixin;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.PlayerSkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own preparation of a skin: old 64x32 skins are widened and the body is made solid. Closes the picture and throws when the size is wrong. */
@Mixin(PlayerSkinTextureDownloader.class)
public interface SkinRemapInvoker {
    @Invoker("remapTexture")
    static NativeImage krs$remap(NativeImage image, String name) { throw new AssertionError(); }
}
