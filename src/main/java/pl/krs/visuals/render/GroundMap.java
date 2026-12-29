package pl.krs.visuals.render;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.texture.NativeImageBackedTexture;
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
    /** How long the sky has reached the ground there, 0 to 1: what was under a tree or has just been dug out gets wet and white step by step. */
    private final float[] soak = new float[SIZE * SIZE];
    private int drying;
    private long soakedAt = -1;
    private boolean painted;
    private static NativeImageBackedTexture picture;
    private static GroundMap inPicture;
    private int row, round, changes;
    private long sweptAt = -1;

    private GroundMap() {
        java.util.Arrays.fill(keys, Long.MIN_VALUE);
        java.util.Arrays.fill(soak, 1f);
    }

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

    /** Once per tick while rain or snow lies: fresh ground takes about thirteen seconds of it to become like the rest. */
    public void soak(ClientWorld w, boolean falls) {
        if (soakedAt == w.getTime()) return;
        soakedAt = w.getTime();
        if (drying == 0 || !falls) return;
        drying = 0;
        for (int i = 0; i < soak.length; i++) if (soak[i] < 1f) {
            soak[i] = Math.min(1f, soak[i] + 1 / 260f);
            if (soak[i] < 1f) drying++;
        }
        painted = false;
    }

    /** The picture of it for shaders, one point per column, repeated after 128 blocks: red for the ground, where the shade of a tree makes a soft edge, green for whatever is on top. Has to be up to date before the pass begins. */
    public static void paint(ClientWorld w) {
        GroundMap map = of(w);
        if (picture == null) picture = new NativeImageBackedTexture("krsvisuals soaked ground", SIZE, SIZE, false);
        if (inPicture == map && map.painted) return;
        for (int i = 0; i < map.soak.length; i++) picture.getImage().setColorArgb(i & MASK, i >> 7, 0xFF000000 | Math.round(map.soak[i] * 255) * 0x100
                | (map.states[i] != null && map.states[i].getBlock() instanceof LeavesBlock ? 0 : Math.round(map.soak[i] * 255) << 16));
        picture.upload();
        inPicture = map;
        map.painted = true;
    }

    public static void bind(RenderPass pass) {
        pass.bindTexture("Soaked", picture.getGlTextureView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR));
    }

    /** Showcase only. */
    public static float soaked(ClientWorld w, int x, int z) { return of(w).soak[at(x, z)]; }

    private void look(ClientWorld w, int x, int z, int i) {
        long key = (long) x << 32 | z & 0xFFFFFFFFL;
        int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        BlockState state = w.getBlockState(pos.set(x, y - 1, z));
        if (keys[i] == key && heights[i] == y && states[i] == state && (round & 7) != 0) return;
        boolean known = keys[i] == key, fresh = known && heights[i] != y;
        keys[i] = w.getChunkManager().isChunkLoaded(x >> 4, z >> 4) ? key : Long.MIN_VALUE;
        heights[i] = y;
        if (states[i] != state) painted = false;
        states[i] = state;
        tops[i] = y <= w.getBottomY() ? NONE : top(w, state, y);
        float was = soak[i];
        soak[i] = fresh ? 0f : known ? was : 1f;
        if (soak[i] != was) painted = false;
        if (fresh) drying++;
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
