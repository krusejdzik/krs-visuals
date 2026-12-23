package pl.krs.visuals.render;

import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the sky falls on around the camera: the height of every column, the flat top it has and whether rain or snow falls there.
 * Only new columns are asked for at once; the known ones are looked at again a few rows per tick, so a change shows within a second and no frame has to wait.
 */
public final class GroundMap {
    public static final int NONE = Integer.MIN_VALUE;
    private static final int SIZE = 128, MASK = SIZE - 1, SWEEP = 16;
    private static final Map<ClientWorld, GroundMap> MAPS = new WeakHashMap<>();
    private static final Biome.Precipitation[] KINDS = Biome.Precipitation.values();

    private final long[] keys = new long[SIZE * SIZE];
    private final int[] tops = new int[SIZE * SIZE], heights = new int[SIZE * SIZE];
    private final byte[] kinds = new byte[SIZE * SIZE];
    private final BlockState[] states = new BlockState[SIZE * SIZE];
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private int row, round, changes;
    private long sweptAt = -1;

    private GroundMap() { java.util.Arrays.fill(keys, Long.MIN_VALUE); }

    public static GroundMap of(ClientWorld world) { return MAPS.computeIfAbsent(world, w -> new GroundMap()); }

    /** Grows with every change of the ground that was noticed. */
    public int changes() { return changes; }

    private static int at(int x, int z) { return (z & MASK) << 7 | x & MASK; }

    private int find(ClientWorld w, int x, int z) {
        int i = at(x, z);
        if (keys[i] != ((long) x << 32 | z & 0xFFFFFFFFL)) look(w, x, z, i);
        return i;
    }

    /** Height of the flat top in sixteenths of a block, so slabs and paths count too; NONE where nothing can lie. */
    public int top(ClientWorld w, int x, int z) { return tops[find(w, x, z)]; }
    /** The first free block above the ground, leaves or a roof. */
    public int height(ClientWorld w, int x, int z) { return heights[find(w, x, z)]; }
    /** What falls there according to the biome. */
    public Biome.Precipitation kind(ClientWorld w, int x, int z) { return KINDS[kinds[find(w, x, z)]]; }
    public BlockState state(ClientWorld w, int x, int z) { return states[find(w, x, z)]; }

    /** Once per tick; several effects may ask for it. */
    public void sweep(ClientWorld w, Vec3d camera, int range) {
        if (sweptAt == w.getTime()) return;
        sweptAt = w.getTime();
        row = row + 1 & SWEEP - 1;
        if (row == 0) round++;
        int cx = MathHelper.floor(camera.x), cz = MathHelper.floor(camera.z), r = Math.min(range + 1, SIZE / 2 - 1);
        for (int z = cz - r; z <= cz + r; z++) {
            if ((z & SWEEP - 1) != row) continue;
            for (int x = cx - r; x <= cx + r; x++) {
                int i = at(x, z), top = tops[i], high = heights[i];
                byte kind = kinds[i];
                boolean known = keys[i] == ((long) x << 32 | z & 0xFFFFFFFFL);
                look(w, x, z, i);
                if (known && (top != tops[i] || high != heights[i] || kind != kinds[i])) changes++;
            }
        }
    }

    private void look(ClientWorld w, int x, int z, int i) {
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        BlockState state = w.getBlockState(pos.set(x, y - 1, z));
        if (keys[i] == key && heights[i] == y && states[i] == state && (round & 7) != 0) return;
        keys[i] = w.getChunkManager().isChunkLoaded(x >> 4, z >> 4) ? key : Long.MIN_VALUE;
        heights[i] = y;
        states[i] = state;
        tops[i] = y <= w.getBottomY() ? NONE : top(w, state, y);
        kinds[i] = (byte) RainMap.kind(w, pos.set(x, y, z)).ordinal();
    }

    private int top(ClientWorld w, BlockState state, int y) {
        if (!state.getFluidState().isEmpty() || state.getBlock() instanceof LeavesBlock) return NONE;
        var shape = state.getCollisionShape(w, pos);
        if (shape.isEmpty()) return NONE;
        var box = shape.getBoundingBox();
        if (box.minX > 0 || box.minZ > 0 || box.maxX < 1 || box.maxZ < 1 || box.maxY > 1) return NONE;
        // stairs and the like have a gap in the top
        if (shape.getEndingCoord(Direction.Axis.Y, 0.25, 0.25) < box.maxY || shape.getEndingCoord(Direction.Axis.Y, 0.75, 0.75) < box.maxY
                || shape.getEndingCoord(Direction.Axis.Y, 0.25, 0.75) < box.maxY || shape.getEndingCoord(Direction.Axis.Y, 0.75, 0.25) < box.maxY) return NONE;
        return (y - 1) * 16 + (int) Math.round(box.maxY * 16);
    }
}
