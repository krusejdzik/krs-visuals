package pl.krs.visuals.render;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.texture.NativeImageBackedTexture;

import java.util.Random;

/**
 * Random values for shaders, which would otherwise compute them again for every pixel. Every point also holds its three neighbours
 * (red = itself, green = x + 1, blue = y + 1, alpha = both), so one exact read is enough for smooth noise.
 */
public final class Noise {
    private static final int N = 256;
    private static NativeImageBackedTexture picture;

    private Noise() {}

    public static void bind(RenderPass pass) {
        pass.bindTexture("Noise", picture().getGlTextureView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.NEAREST));
    }

    /** Has to exist before the pass begins. */
    public static NativeImageBackedTexture picture() {
        if (picture != null) return picture;
        byte[] v = new byte[N * N];
        new Random(23).nextBytes(v);
        picture = new NativeImageBackedTexture("krsvisuals noise", N, N, false);
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
            int r = v[y * N + x] & 255, g = v[y * N + (x + 1) % N] & 255, b = v[(y + 1) % N * N + x] & 255, a = v[(y + 1) % N * N + (x + 1) % N] & 255;
            picture.getImage().setColorArgb(x, y, a << 24 | r << 16 | g << 8 | b);
        }
        picture.upload();
        return picture;
    }
}
