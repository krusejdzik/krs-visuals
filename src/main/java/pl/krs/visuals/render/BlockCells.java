package pl.krs.visuals.render;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * How the blocks around the camera are written down in the picture that include/blockmap.glsl walks through: section by section, each in a place that follows from where it is in the world,
 * so that nothing has to be moved when the player does. Knows nothing of the game; {@link BlockMap} reads the blocks.
 */
final class BlockCells {
    /** Sections along each side of the cube, and the size of the picture. */
    static final int ACROSS = 8, SECTIONS = ACROSS * ACROSS * ACROSS, ROW = 32, TILE = 64, WIDE = ROW * TILE, HIGH = SECTIONS / ROW * TILE, BYTES = TILE * TILE * 4;
    /** Set in every place that has been read. Without it nobody knows what is there, and the light goes through. */
    static final int KNOWN = 128;

    private final int[] cells = new int[4096];
    /** Cubes of 2, 4 and 8 blocks that hold something, and the whole section. */
    private final boolean[][] filled = {null, new boolean[512], new boolean[64], new boolean[8], new boolean[1]};

    static int index(int sx, int sy, int sz) { return ((sy & ACROSS - 1) * ACROSS + (sz & ACROSS - 1)) * ACROSS + (sx & ACROSS - 1); }
    static int left(int index) { return index % ROW * TILE; }
    static int top(int index) { return index / ROW * TILE; }

    /** Section whose lower edge is half of the cube away from the camera: at least 56 blocks are known on every side. */
    static int first(double camera) { return (int) Math.floor(camera / 16 + 0.5) - ACROSS / 2; }

    void clear() { for (int i = 1; i < filled.length; i++) Arrays.fill(filled[i], false); }

    /** One block: its shape, how far its model is moved from its place, and the light of the sky in it. */
    void set(int x, int y, int z, int shape, int moved, int sky) {
        cells[(y << 4 | z) << 4 | x] = shape | moved << 16 | (KNOWN | sky) << 24;
        if (shape == BlockShapes.EMPTY) return;
        for (int size = 1; size < 5; size++) filled[size][cube(x, y, z, size)] = true;
    }

    private static int cube(int x, int y, int z, int size) { return ((y >> size) << 4 - size | z >> size) << 4 - size | x >> size; }

    /** Side of the largest empty cube around an empty place. */
    private int leap(int x, int y, int z) {
        for (int size = 4; size > 0; size--) if (!filled[size][cube(x, y, z, size)]) return 1 << size;
        return 1;
    }

    void write(ByteBuffer to) {
        to.clear();
        for (int v = 0; v < TILE; v++) for (int u = 0; u < TILE; u++) {
            int x = u & 15, y = (v >> 4) << 2 | u >> 4, z = v & 15, cell = cells[(y << 4 | z) << 4 | x];
            if ((cell & 0xFFFF) == BlockShapes.EMPTY) cell = cell & 0xFF000000 | leap(x, y, z) << 16;
            to.put((byte) cell).put((byte) (cell >> 8)).put((byte) (cell >> 16)).put((byte) (cell >> 24));
        }
        to.flip();
    }

    /** Plants do not stand in the middle of their blocks. In pixels: 3 bits for x, 3 for z, 2 downwards. */
    static int moved(double x, double y, double z) { return eighth(x) | eighth(z) << 3 | Math.clamp(Math.round(-y * 16), 0, 3) << 6; }
    private static int eighth(double v) { return (int) Math.clamp(Math.round(v * 16) + 4, 0, 7); }
    /** What is not moved at all. */
    static final int STILL = 4 | 4 << 3;
}
