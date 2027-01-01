package pl.krs.visuals.water;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

/** Stream complete quads through a bounded staging buffer, even for an ocean at high view distance. */
final class FarSheets {
    static final int MAX_BYTES = 4 << 20;
    static final int VERTEX_BYTES = 32;
    private static final int QUAD = 4 * VERTEX_BYTES;

    private FarSheets() {}

    static void append(ByteBuffer target, byte[] vertices, Consumer<ByteBuffer> upload) {
        if (vertices.length % QUAD != 0 || target.remaining() % QUAD != 0 || target.limit() == 0) {
            throw new IllegalArgumentException("Expected a complete set of water quads");
        }
        for (int at = 0; at < vertices.length; ) {
            int take = Math.min(vertices.length - at, target.remaining());
            target.put(vertices, at, take);
            at += take;
            if (!target.hasRemaining()) flush(target, upload);
        }
    }

    /** The device copies each page synchronously. Keep the staging limit across pages. */
    static void flush(ByteBuffer target, Consumer<ByteBuffer> upload) {
        if (target.position() == 0) return;
        int limit = target.limit();
        upload.accept(target.flip());
        target.clear().limit(limit);
    }
}
