package pl.krs.visuals.util;

import net.minecraft.client.texture.NativeImage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/** Check the signature and the mandatory first IHDR before asking the native decoder to allocate pixels. */
public final class Png {
    public static final int ICON_BYTES = 256 << 10;
    private Png() {}

    static void header(byte[] data, int bytes, int width, int height, boolean skin) throws IOException {
        if (data == null || data.length < 33 || data.length > bytes) throw new IOException("invalid PNG size");
        ByteBuffer b = ByteBuffer.wrap(data);
        if (b.getLong() != 0x89504E470D0A1A0AL || b.getInt() != 13 || b.getInt() != 0x49484452) throw new IOException("invalid PNG header");
        int w = b.getInt(), h = b.getInt();
        if (w < 1 || h < 1 || w > width || h > height || skin && (w != 64 || h != 64 && h != 32))
            throw new IOException("invalid PNG dimensions");
    }

    public static NativeImage skin(byte[] data) throws IOException {
        header(data, 200_000, 64, 64, true);
        return NativeImage.read(data);
    }

    public static NativeImage icon(byte[] data) throws IOException {
        header(data, ICON_BYTES, 64, 64, false);
        return NativeImage.read(data);
    }

    public static NativeImage cover(byte[] data) throws IOException {
        header(data, ICON_BYTES, 96, 96, false);
        return NativeImage.read(data);
    }

    /** Extra copies made for cosmetic effects. The game loads its own resources independently. */
    public static NativeImage texture(InputStream in, int maxEdge) throws IOException {
        if (maxEdge < 1 || maxEdge > 4096) throw new IllegalArgumentException("bad texture limit");
        int bytes = Math.min(16 << 20, maxEdge * maxEdge * 4 + 65536);
        byte[] data = Bounded.read(in, bytes);
        header(data, bytes, maxEdge, maxEdge, false);
        return NativeImage.read(data);
    }

    public static NativeImage wing(byte[] data) throws IOException {
        header(data, 16 << 20, 4096, 4096, false);
        return NativeImage.read(data);
    }
}
