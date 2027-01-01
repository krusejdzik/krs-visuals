package pl.krs.visuals.gui;

import java.util.Arrays;

/**
 * Scratch space belonging to exactly one GuiRenderState. Minecraft may sort and consume shapes
 * after the screen returns, so a batch remains exclusive to its shape until that state is cleared.
 * Retain only primitive data and bound the cache even when a screen has many large outlines.
 */
public final class QuadBuffers {
    public interface Owner { QuadBuffers krs$buffers(); }

    static final class Batch {
        // Screen corners and texture coordinates, then the colors of the upper and lower edges.
        float[] at = new float[8 * 8];
        int[] tint = new int[2 * 8];

        void grow() {
            at = Arrays.copyOf(at, at.length * 2);
            tint = Arrays.copyOf(tint, tint.length * 2);
        }
    }

    private final Batch[] saved = new Batch[256];
    private int used;

    Batch take() {
        if (used == saved.length) return new Batch();
        int slot = used++;
        if (saved[slot] == null) saved[slot] = new Batch();
        return saved[slot];
    }

    public void clear() {
        while (used > 0) {
            int slot = --used;
            if (saved[slot].tint.length > 2 * 64) saved[slot] = null;
        }
    }
}
