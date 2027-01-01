package pl.krs.visuals.render;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A few blocks written down by the very classes that do it in the game, and include/blockmap.glsl on the processor: the same steps over the same bytes, in the same precision.
 * A change of the steps in the shader has to be made here as well.
 */
public final class BlockWorld {
    public static final float NEVER = 1e3f;
    private static final float THICK = 0.5f / 16;
    public static final int WALK = 56, PIXELS = 44;

    private final Map<Long, BlockShapes.Shape> blocks = new HashMap<>();
    private final Map<Long, Integer> moved = new HashMap<>(), sky = new HashMap<>();
    private final Set<Long> leafy = new HashSet<>();
    private final BlockShapes shapes = new BlockShapes();
    public final byte[] cells = new byte[BlockCells.WIDE * BlockCells.HIGH * 4], bits = new byte[BlockShapes.WIDE * BlockShapes.HIGH * 4];
    /** Pixels of the two pictures read since the last time it was set to 0. */
    public int reads;

    private static long key(int x, int y, int z) { return ((long) x & 0x1FFFFF) << 42 | ((long) y & 0x1FFFFF) << 21 | (long) z & 0x1FFFFF; }

    /** Everything between two corners in the world, a pixel thin at least. It may reach over several blocks. */
    public BlockWorld box(double x0, double y0, double z0, double x1, double y1, double z1) {
        for (int y = (int) Math.floor(y0); y < y1; y++) for (int z = (int) Math.floor(z0); z < z1; z++) for (int x = (int) Math.floor(x0); x < x1; x++)
            blocks.computeIfAbsent(key(x, y, z), k -> new BlockShapes.Shape()).box(Math.max(x0 - x, 0), Math.max(y0 - y, 0), Math.max(z0 - z, 0), Math.min(x1 - x, 1), Math.min(y1 - y, 1), Math.min(z1 - z, 1));
        return this;
    }

    /** Pixels of a texture in the world. */
    public interface Pixels { boolean at(int x, int y, int z); }

    /** A block of leaves: on its six sides, what is there. */
    public BlockWorld leaves(int x, int y, int z, Pixels there) {
        var shape = new BlockShapes.Shape();
        for (int i = 0; i < 4096; i++) {
            int a = i & 15, b = i >> 8, c = i >> 4 & 15;
            if ((a % 15 == 0 || b % 15 == 0 || c % 15 == 0) && there.at(x * 16 + a, y * 16 + b, z * 16 + c)) shape.add(a, b, c);
        }
        return leafy(x, y, z, shape);
    }

    BlockWorld leafy(int x, int y, int z, BlockShapes.Shape shape) { leafy.add(key(x, y, z)); return shape(x, y, z, shape); }
    BlockWorld shape(int x, int y, int z, BlockShapes.Shape shape) { blocks.put(key(x, y, z), shape); return this; }
    public BlockWorld move(int x, int y, int z, double dx, double dy, double dz) { moved.put(key(x, y, z), BlockCells.moved(dx, dy, dz)); return this; }
    public BlockWorld sky(int x, int y, int z, int light) { sky.put(key(x, y, z), light); return this; }

    /** Writes down the cube of sections that belongs to a camera. */
    public BlockWorld write(double cx, double cy, double cz) {
        var cell = new BlockCells();
        ByteBuffer sheet = ByteBuffer.allocate(BlockCells.BYTES), shape = ByteBuffer.allocate(BlockShapes.BYTES);
        Map<BlockShapes.Shape, Integer> known = new HashMap<>();
        int fx = BlockCells.first(cx), fy = BlockCells.first(cy), fz = BlockCells.first(cz);
        for (int sy = fy; sy < fy + BlockCells.ACROSS; sy++) for (int sz = fz; sz < fz + BlockCells.ACROSS; sz++) for (int sx = fx; sx < fx + BlockCells.ACROSS; sx++) {
            cell.clear();
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, y = i >> 8, z = i >> 4 & 15;
                long k = key(sx * 16 + x, sy * 16 + y, sz * 16 + z);
                var s = blocks.get(k);
                int number = s == null ? BlockShapes.EMPTY : known.computeIfAbsent(s, n -> {
                    int found = shapes.number(n);
                    if (found >= 0) return found;
                    shape.clear();
                    n.write(shape);
                    paste(shape.array(), BlockShapes.TILE_WIDE, BlockShapes.TILE_HIGH, bits, BlockShapes.WIDE, -found % BlockShapes.ROW * BlockShapes.TILE_WIDE, -found / BlockShapes.ROW * BlockShapes.TILE_HIGH);
                    return -found;
                });
                cell.set(x, y, z, leafy.contains(k) ? number | BlockShapes.LEAFY : number, moved.getOrDefault(k, BlockCells.STILL), sky.getOrDefault(k, number == BlockShapes.FULL ? 0 : 15));
            }
            cell.write(sheet);
            int at = BlockCells.index(sx, sy, sz);
            paste(sheet.array(), BlockCells.TILE, BlockCells.TILE, cells, BlockCells.WIDE, BlockCells.left(at), BlockCells.top(at));
        }
        return this;
    }

    private static void paste(byte[] from, int wide, int high, byte[] to, int row, int left, int top) {
        for (int v = 0; v < high; v++) System.arraycopy(from, v * wide * 4, to, ((top + v) * row + left) * 4, wide * 4);
    }

    /** Whether a place in the world is inside of something, asked of the blocks themselves and not of the pictures. */
    public boolean solid(double x, double y, double z) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        var s = blocks.get(key(bx, by, bz));
        return s != null && s.has((int) ((x - bx) * 16), (int) ((y - by) * 16), (int) ((z - bz) * 16));
    }

    /** The red, green, blue and alpha of a block, as the shader gets them. */
    public int known(int x, int y, int z) {
        reads++;
        x &= 127; y &= 127; z &= 127;
        int i = ((y >> 4) * 8 + (z >> 4)) * 8 + (x >> 4);
        return pixel(cells, 2048, (i & 31) * 64 + (y & 3) * 16 + (x & 15), (i >> 5) * 64 + ((y & 15) >> 2) * 16 + (z & 15));
    }

    private static int pixel(byte[] all, int row, int x, int y) { return ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN).getInt((y * row + x) * 4); }

    /** sideAlong: the one side that a way leaves by. */
    private static int side(float[] leaves, float at) { return leaves[0] == at ? 0 : leaves[1] == at ? 1 : 2; }

    /** nextAt, along one axis. */
    private static int step(float way, int low, int size, float from, boolean leaves, float at) {
        return leaves ? way > 0 ? low + size : low - 1 : Math.clamp((int) Math.floor(from + way * at), low, low + size - 1);
    }

    private float pixelAt(int shape, float[] from, float[] way, float[] per, float at, float until) {
        for (int a = 0; a < 3; a++) {
            at = Math.max(at, ((way[a] >= 0 ? 0 : 16) - from[a]) * per[a]);
            until = Math.min(until, ((way[a] >= 0 ? 16 : 0) - from[a]) * per[a]);
        }
        if (at >= until) return NEVER;
        int[] p = new int[3], low = new int[3], size = new int[3], brick = {4, 2, 4};
        float[] leaves = new float[3];
        for (int a = 0; a < 3; a++) p[a] = Math.clamp((int) Math.floor(from[a] + way[a] * at), 0, 15);
        int known = -1, all = 0;
        float since = NEVER;
        for (int i = 0; i < PIXELS; i++) {
            int bx = p[0] >> 2, by = p[1] >> 1, bz = p[2] >> 2, name = by << 4 | bz << 2 | bx;
            if (name != known) {
                reads++;
                all = pixel(bits, 512, (shape & 31) * 16 + bz * 4 + bx, (shape >> 5) * 8 + by);
                known = name;
            }
            since = (all >> ((p[1] & 1) * 16 + (p[2] & 3) * 4 + (p[0] & 3)) & 1) == 1 ? Math.min(since, at) : NEVER;
            for (int a = 0; a < 3; a++) {
                size[a] = all == 0 ? brick[a] : 1;
                low[a] = p[a] / size[a] * size[a];
                leaves[a] = (low[a] + (way[a] >= 0 ? size[a] : 0) - from[a]) * per[a];
            }
            at = Math.min(leaves[0], Math.min(leaves[1], leaves[2]));
            if (at - since >= THICK) return since;
            if (at >= until) return NEVER;
            for (int a = 0; a < 3; a++) {
                p[a] = step(way[a], low[a], size[a], from[a], a == side(leaves, at), at);
                if (p[a] < 0 || p[a] > 15) return NEVER;
            }
        }
        return NEVER;
    }

    private float insideAt(int block, int[] p, float[] from, float[] way, float[] per, float at, float until) {
        int shape = block & 0xFFFF, by = block >> 16 & 255;
        if (shape >= BlockShapes.LEAFY) {
            reads++;
            int s = shape - BlockShapes.LEAFY, x = in16(from[0] + way[0] * at - p[0]), y = in16(from[1] + way[1] * at - p[1]), z = in16(from[2] + way[2] * at - p[2]);
            return (pixel(bits, 512, (s & 31) * 16 + (z >> 2) * 4 + (x >> 2), (s >> 5) * 8 + (y >> 1)) >> ((y & 1) * 16 + (z & 3) * 4 + (x & 3)) & 1) == 1 ? at : NEVER;
        }
        int[] off = {(by & 7) - 4, -(by >> 6), (by >> 3 & 7) - 4};
        float[] f = new float[3], w = new float[3], q = new float[3];
        for (int a = 0; a < 3; a++) {
            f[a] = (from[a] - (p[a] + off[a] / 16f)) * 16;
            w[a] = way[a] * 16;
            q[a] = per[a] / 16;
        }
        return pixelAt(shape, f, w, q, at, until);
    }

    private static int in16(float v) { return Math.clamp((int) Math.floor(v * 16), 0, 15); }
    private static int side(int block) { return (block & 0xFFFF) != 0 ? 1 : block >>> 24 > 0 ? Math.max(block >> 16 & 255, 1) : 16; }
    private static float[] safe(float[] way) {
        float[] all = way.clone();
        for (int a = 0; a < 3; a++) if (Math.abs(all[a]) < 1e-6f) all[a] = 1e-6f;
        return all;
    }

    /** One walk from a place alone. */
    public float blockAt(float[] from, float[] towards, float until) {
        return blockAt(from, safe(towards), new int[]{(int) Math.floor(from[0]), (int) Math.floor(from[1]), (int) Math.floor(from[2])}, 0, until);
    }

    private float blockAt(float[] from, float[] way, int[] p, float at, float until) {
        float[] per = {1 / way[0], 1 / way[1], 1 / way[2]}, leaves = new float[3];
        for (int i = 0; i < WALK && at < until; i++) {
            int block = known(p[0], p[1], p[2]), side = side(block);
            if ((block & 0xFFFF) == 1) return at;
            for (int a = 0; a < 3; a++) leaves[a] = ((p[a] & -side) + (way[a] >= 0 ? side : 0) - from[a]) * per[a];
            float next = Math.min(leaves[0], Math.min(leaves[1], leaves[2]));
            if ((block & 0xFFFF) != 0) {
                float found = insideAt(block, p, from, way, per, at, next);
                if (found < NEVER) return found;
            }
            for (int a = 0; a < 3; a++) p[a] = step(way[a], p[a] & -side, side, from[a], a == side(leaves, next), next);
            at = next;
        }
        return NEVER;
    }

    /** blocksAt: four ways at once. */
    public float[] blocksAt(float[] middle, float[][] off, float[] reach, float[] towards, float until, int[] passed) {
        float[] way = safe(towards), per = {1 / way[0], 1 / way[1], 1 / way[2]}, leaves = new float[3], hits = {NEVER, NEVER, NEVER, NEVER};
        int[] p = {(int) Math.floor(middle[0]), (int) Math.floor(middle[1]), (int) Math.floor(middle[2])}, low = p.clone();
        float at = 0;
        int size = 1, out = 0;
        for (int i = 0; i < WALK && at < until; i++) {
            int block = known(p[0], p[1], p[2]), shape = block & 0xFFFF, wide = side(block);
            boolean same = true;
            for (int a = 0; a < 3 && i > 0; a++) {
                float in = middle[a] + way[a] * at, around = reach[a] + Math.abs(way[a]) * reach[out] * Math.abs(per[out]) + 1e-4f;
                same &= a == out || in - around >= Math.max(low[a], p[a] & -wide) && in + around <= Math.min(low[a] + size, (p[a] & -wide) + wide);
            }
            if (!same) {
                for (int k = 0; k < 4; k++) {
                    if (hits[k] < NEVER) continue;
                    float[] l = new float[3], from = new float[3];
                    for (int a = 0; a < 3; a++) {
                        l[a] = leaves[a] - off[k][a] * per[a];
                        from[a] = middle[a] + off[k][a];
                    }
                    float own = Math.min(l[0], Math.min(l[1], l[2]));
                    int[] to = new int[3];
                    for (int a = 0; a < 3; a++) to[a] = step(way[a], low[a], size, from[a], a == side(l, own), own);
                    hits[k] = blockAt(from, way, to, own, until);
                }
                return hits;
            }
            boolean counts = shape > 0 && !(passed != null && java.util.Arrays.equals(p, passed));
            if (counts && shape == 1) {
                for (int k = 0; k < 4; k++) hits[k] = Math.min(hits[k], i == 0 ? at : Math.max(at - off[k][out] * per[out], 0));
                return hits;
            }
            size = wide;
            for (int a = 0; a < 3; a++) {
                low[a] = p[a] & -size;
                leaves[a] = (low[a] + (way[a] >= 0 ? size : 0) - middle[a]) * per[a];
            }
            float next = Math.min(leaves[0], Math.min(leaves[1], leaves[2]));
            if (counts) {
                boolean all = true;
                for (int k = 0; k < 4; k++) {
                    if (hits[k] < NEVER) continue;
                    float enter = 0, leave = Float.MAX_VALUE;
                    for (int a = 0; a < 3; a++) {
                        enter = Math.max(enter, (p[a] + (way[a] >= 0 ? 0 : 1) - middle[a]) * per[a] - off[k][a] * per[a]);
                        leave = Math.min(leave, leaves[a] - off[k][a] * per[a]);
                    }
                    hits[k] = insideAt(block, p, new float[]{middle[0] + off[k][0], middle[1] + off[k][1], middle[2] + off[k][2]}, way, per, enter, leave);
                    all &= hits[k] < NEVER;
                }
                if (all) return hits;
            }
            out = side(leaves, next);
            for (int a = 0; a < 3; a++) p[a] = step(way[a], low[a], size, middle[a], a == out, next);
            at = next;
        }
        return hits;
    }

    /** skyAt for a side that looks along y. */
    public float skyAbove(float x, float y, float z) {
        int own = known((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        float level = own >>> 24 > 0 ? (own >>> 24) - 128 : 15;
        if (level > 12.5f && (own & 0xFFFF) != 1) return level;
        float all = 0, sum = 0, px = x - 0.5f, pz = z - 0.5f, u = px - (float) Math.floor(px), v = pz - (float) Math.floor(pz);
        for (int i = 0; i < 4; i++) {
            int block = known((int) Math.floor(px) + (i & 1), (int) Math.floor(y), (int) Math.floor(pz) + (i >> 1));
            if (block >>> 24 == 0 || (block & 0xFFFF) == 1) continue;
            float share = ((i & 1) == 0 ? 1 - u : u) * (i < 2 ? 1 - v : v);
            all += share;
            sum += share * ((block >>> 24) - 128);
        }
        return all > 1e-3f ? sum / all : level;
    }
}
