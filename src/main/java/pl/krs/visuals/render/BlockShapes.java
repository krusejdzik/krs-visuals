package pl.krs.visuals.render;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What blocks are made of, in pixels of their textures: 16 x 16 x 16 bits for each shape. A rail, a stair and a leaf with its holes are all the same to the light then.
 * Blocks that look alike share a shape. Knows nothing of the game, so that the shadows can be tested without it; {@link BlockMap} fills it in.
 */
final class BlockShapes {
    /** Nothing that could stop the light, and a whole block that needs no bits. The bits of all the others are in the picture. */
    static final int EMPTY = 0, FULL = 1;
    /**
     * Added to the number of leaves: only the pixel that the light comes in by counts. Their sides are as thin as paper, and with the thickness of a pixel on each of them
     * no light at all would get through a tree.
     */
    static final int LEAFY = 0x4000;
    /** Shapes in the picture, 32 in a row, each of 16 x 8 pixels with 32 bits. The same numbers are in include/blockmap.glsl. */
    static final int MOST = 1024, ROW = 32, TILE_WIDE = 16, TILE_HIGH = 8, WIDE = ROW * TILE_WIDE, HIGH = MOST / ROW * TILE_HIGH, BYTES = TILE_WIDE * TILE_HIGH * 4;
    /** Flat things closer to the side of their block than this, in pixels, are painted on it rather than standing before it. */
    private static final float PAINTED = 0.6f;

    /** Whether a picture has a hole at a place, both from 0 to 1. */
    interface Holes { boolean at(float u, float v); }

    /** Bits of one block: x, then z, then y. */
    static final class Shape {
        private final long[] bits = new long[64];

        boolean has(int x, int y, int z) { return (bits[y << 2 | z >> 2] >> ((z & 3) << 4 | x) & 1) != 0; }

        void add(int x, int y, int z) { if ((x | y | z) >= 0 && (x | y | z) < 16) bits[y << 2 | z >> 2] |= 1L << ((z & 3) << 4 | x); }

        /** Everything between two corners, in blocks. Thinner than a pixel is a pixel. */
        void box(double x0, double y0, double z0, double x1, double y1, double z1) {
            int ax = low(x0), ay = low(y0), az = low(z0), bx = Math.max(high(x1), ax + 1), by = Math.max(high(y1), ay + 1), bz = Math.max(high(z1), az + 1);
            for (int y = ay; y < by; y++) for (int z = az; z < bz; z++) for (int x = ax; x < bx; x++) add(x, y, z);
        }

        private static int low(double v) { return Math.clamp((int) Math.floor(v * 16 + 1e-3), 0, 15); }
        private static int high(double v) { return Math.clamp((int) Math.ceil(v * 16 - 1e-3), 0, 16); }

        /**
         * One side of a model: its four corners in blocks, one after another around it, and where its picture is at each of them.
         * twin = the same side is drawn from behind as well, so there is nothing between the two.
         */
        void side(float[] corners, float[] uv, boolean twin, Holes holes) {
            float[] n = normal(corners);
            int axis = axis(n);
            // the pixels lie behind the side; a leaf of grass that goes across the block has none there
            float back = axis < 0 ? 1e-3f : 0.5f;
            if (axis >= 0) {
                boolean ahead = n[axis] > 0;
                float at = corners[axis] * 16;
                if (ahead ? at < PAINTED : at > 16 - PAINTED) return;
                // both sides of a flat thing would be two pixels thick, and one of them would lie in its own shadow
                if (twin && !ahead) return;
            }
            float longest = 0;
            for (int i = 0; i < 4; i++) for (int a = 0; a < 3; a++) longest = Math.max(longest, Math.abs(corners[i * 3 + a] - corners[(i * 3 + 3 + a) % 12]));
            int looks = Math.clamp((int) Math.ceil(longest * 32), 1, 64);
            for (int j = 0; j < looks; j++) for (int i = 0; i < looks; i++) {
                float s = (i + 0.5f) / looks, t = (j + 0.5f) / looks, a = (1 - s) * (1 - t), b = s * (1 - t), c = s * t, d = (1 - s) * t;
                if (holes.at(uv[0] * a + uv[2] * b + uv[4] * c + uv[6] * d, uv[1] * a + uv[3] * b + uv[5] * c + uv[7] * d)) continue;
                add(pixel(corners, 0, a, b, c, d, n[0] * back), pixel(corners, 1, a, b, c, d, n[1] * back), pixel(corners, 2, a, b, c, d, n[2] * back));
            }
        }

        private static int pixel(float[] corners, int axis, float a, float b, float c, float d, float back) {
            return (int) Math.floor((corners[axis] * a + corners[3 + axis] * b + corners[6 + axis] * c + corners[9 + axis] * d) * 16 - back);
        }

        boolean empty() { for (long b : bits) if (b != 0) return false; return true; }

        /** No way through it from any side. What is inside then does not matter. */
        boolean closed() {
            for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++)
                if (!has(0, i, k) || !has(15, i, k) || !has(i, 0, k) || !has(i, 15, k) || !has(i, k, 0) || !has(i, k, 15)) return false;
            return true;
        }

        /** As the shader reads it: a pixel has the bits of 4 x 2 x 4 places. */
        void write(ByteBuffer to) {
            for (int v = 0; v < TILE_HIGH; v++) for (int u = 0; u < TILE_WIDE; u++) {
                int all = 0;
                for (int i = 0; i < 32; i++) if (has((u & 3) * 4 + (i & 3), v * 2 + (i >> 4), (u >> 2) * 4 + (i >> 2 & 3))) all |= 1 << i;
                for (int b = 0; b < 4; b++) to.put((byte) (all >> b * 8));
            }
        }

        @Override public boolean equals(Object o) { return o instanceof Shape s && Arrays.equals(bits, s.bits); }
        @Override public int hashCode() { return Arrays.hashCode(bits); }
    }

    static float[] normal(float[] c) {
        float ax = c[6] - c[0], ay = c[7] - c[1], az = c[8] - c[2], bx = c[9] - c[3], by = c[10] - c[4], bz = c[11] - c[5];
        float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, size = (float) Math.sqrt(x * x + y * y + z * z);
        return size < 1e-9f ? new float[3] : new float[]{x / size, y / size, z / size};
    }

    /** 0 to 2 for a side that looks straight along x, y or z, otherwise -1. */
    static int axis(float[] n) {
        for (int i = 0; i < 3; i++) if (Math.abs(n[i]) > 0.999f) return i;
        return -1;
    }

    /** Whether the same side is drawn once more, looking the other way. */
    static boolean twin(List<float[]> all, int which) {
        float[] own = all.get(which), n = normal(own);
        int axis = axis(n);
        if (axis < 0) return false;
        for (float[] other : all) {
            float[] m = normal(other);
            if (axis(m) != axis || m[axis] * n[axis] > 0 || Math.abs(other[axis] - own[axis]) > 1e-3f) continue;
            boolean same = true;
            for (int a = 0; a < 3; a++) same &= Math.abs(least(other, a) - least(own, a)) < 1e-3f && Math.abs(most(other, a) - most(own, a)) < 1e-3f;
            if (same) return true;
        }
        return false;
    }

    private static float least(float[] c, int a) { return Math.min(Math.min(c[a], c[3 + a]), Math.min(c[6 + a], c[9 + a])); }
    private static float most(float[] c, int a) { return Math.max(Math.max(c[a], c[3 + a]), Math.max(c[6 + a], c[9 + a])); }

    private final Map<Shape, Integer> numbers = new HashMap<>();
    private int next = FULL + 1;

    /** Number of a shape. Below zero when it is new: then its bits are still to be written. */
    int number(Shape s) {
        if (s.empty()) return EMPTY;
        if (s.closed()) return FULL;
        Integer known = numbers.get(s);
        if (known != null) return known;
        // more kinds than there are in any place: the light goes past it, as if it had no shadow
        if (next == MOST) return EMPTY;
        numbers.put(s, next);
        return -next++;
    }

    void clear() {
        numbers.clear();
        next = FULL + 1;
    }
}
