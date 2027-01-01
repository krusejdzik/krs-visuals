package pl.krs.visuals.render;

import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;

/** Only the render thread creates, resizes and retires these off-screen images. */
public enum ScreenTarget {
    MENU("KRS menu", false),
    DAY("KRS day sky", false),
    RAYS("KRS rays", false),
    GLASS("KRS glass 1", false),
    BLUR("KRS glass 2", false),
    HALF("KRS half depth", true),
    QUARTER("KRS quarter depth", true),
    SHADOWS("KRS shadows", false),
    CREATURES("KRS creatures", true),
    CASTS("KRS shadows of creatures", false);

    private final String label;
    private final boolean depth;
    private long used;
    private Framebuffer buffer;

    ScreenTarget(String label, boolean depth) {
        this.label = label;
        this.depth = depth;
    }

    public Framebuffer use(int width, int height, long now) {
        used = now;
        if (buffer == null) buffer = new SimpleFramebuffer(label, width, height, depth);
        else if (buffer.textureWidth != width || buffer.textureHeight != height) buffer.resize(width, height);
        return buffer;
    }

    /** Available to later passes of the same frame. */
    Framebuffer current() { return buffer; }

    static void trim(long now, boolean leaving) {
        for (ScreenTarget t : values()) {
            if (t.buffer == null) continue;
            // The join animation still uses MENU during the first frames in the level.
            if ((!leaving || t == MENU) && now - t.used <= SceneCopy.IDLE) continue;
            t.buffer.delete();
            t.buffer = null;
        }
    }
}
