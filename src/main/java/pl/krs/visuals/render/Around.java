package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;

/**
 * The blocks around the camera as pictures the graphics card can walk through (shaders/include/around): a mirrored look that leaves the screen
 * still finds the tree or the wall it would meet. 128 x 64 x 128 blocks, kept section by section; only what has changed is read again,
 * for a moment per frame, and only while some water asks for it. Shows nothing that is not next to the player anyway.
 */
public final class Around {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final int WIDE = 8, HIGH = 4, SECTIONS = WIDE * WIDE * HIGH, SIZE = 1024, KINDS = 4096, UNIFORM = 16 * 4;
    private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;

    private static GpuTexture cells, kinds;
    private static GpuTextureView cellsView, kindsView;
    private static final long[] keys = new long[SECTIONS];
    private static final boolean[] stale = new boolean[SECTIONS];
    private static final boolean[] CLEAN = new boolean[SECTIONS];
    private static ClientWorld world;
    private static ByteBuffer sheet, row;
    private static long wantedAt, builtAt, generation;
    public static long generation() { return generation; }
    private static int turn;

    /** 0 = nothing to see there; -1 = not looked at yet; otherwise the number of the block, before its colour is known. */
    private static final Reference2IntOpenHashMap<BlockState> known = new Reference2IntOpenHashMap<>();
    private static final Long2IntOpenHashMap numbers = new Long2IntOpenHashMap();
    private static int count, next;

    static { known.defaultReturnValue(-1); numbers.defaultReturnValue(0); Arrays.fill(keys, Long.MIN_VALUE); }

    private Around() {}

    static void trim(long frame) {
        if (cells != null && frame - wantedAt > SceneCopy.IDLE) forget();
    }

    static void forget() {
        world = null;
        wantedAt = builtAt = 0;
        water = Double.NaN;
        held = false;
        again();
        if (cells != null) {
            cellsView.close();
            kindsView.close();
            cells.close();
            kinds.close();
            cells = kinds = null;
            cellsView = kindsView = null;
            MemoryUtil.memFree(sheet);
            MemoryUtil.memFree(row);
            sheet = row = null;
            generation++;
        }
        if (ring != null) {
            for (GpuBuffer b : ring) b.close();
            ring = null;
        }
        SkyMirror.release();
    }

    // ------------------------------------------------------------------ changes

    public static void changed(BlockPos pos) { mark(ChunkSectionPos.getSectionCoord(pos.getX()), ChunkSectionPos.getSectionCoord(pos.getY()), ChunkSectionPos.getSectionCoord(pos.getZ())); }

    /** Its light. A section below as well: it may have none of its own and take it from here. */
    public static void changed(ChunkSectionPos s) { mark(s.getX(), s.getY(), s.getZ()); mark(s.getX(), s.getY() - 1, s.getZ()); }

    /** Other textures: the numbers of the blocks mean nothing any more. */
    public static void again() {
        known.clear();
        numbers.clear();
        count = next = 0;
        Arrays.fill(keys, Long.MIN_VALUE);
        Arrays.fill(box, 0);
        Arrays.fill(stale, false);
    }

    private static void mark(int x, int y, int z) {
        int i = at(x, y, z);
        if (keys[i] == ChunkSectionPos.asLong(x, y, z)) stale[i] = true;
    }

    private static int at(int x, int y, int z) { return (y & HIGH - 1) * WIDE * WIDE + (z & WIDE - 1) * WIDE + (x & WIDE - 1); }

    // ------------------------------------------------------------------ reading the blocks

    /** Before the pass that uses it; the nearest missing sections are read first, for about half a millisecond. */
    public static void ready(Vec3d camera) {
        if (stage() && cells != null) return;
        // Water, puddles and underwater rays can all ask in one frame.
        long now = ScreenPass.frameStart;
        if (cells != null && world == mc.world && builtAt == now) return;
        if (world != mc.world || now - wantedAt > 2_000_000_000L) { world = mc.world; Arrays.fill(keys, Long.MIN_VALUE); Arrays.fill(box, 0); water = Double.NaN; }
        wantedAt = now;
        if (cells == null) {
            var device = RenderSystem.getDevice();
            cells = device.createTexture("KRS blocks around", USAGE, TextureFormat.RGBA8, SIZE, SIZE, 1, 1);
            kinds = device.createTexture("KRS kinds of blocks", USAGE, TextureFormat.RGBA8, 1024, KINDS / 256 + 64, 1, 1); // the water of the biomes lies below them, see Shades
            cellsView = device.createTextureView(cells);
            kindsView = device.createTextureView(kinds);
            sheet = MemoryUtil.memAlloc(64 * 64 * 4);
            row = MemoryUtil.memAlloc(16);
        }
        builtAt = now;
        settle(camera);
        int cx = MathHelper.floor(camera.x) >> 4, cy = low(camera), cz = MathHelper.floor(camera.z) >> 4;
        // light changes without a word: one section is read again now and then
        if ((++turn & 7) == 0) stale[(turn >>> 3) % SECTIONS] = true;
        if (complete(box, stale, cx, cy, cz)) return;
        long until = System.nanoTime() + 500_000L;
        do {
            int best = -1, bx = 0, by = 0, bz = 0;
            double least = Double.MAX_VALUE;
            for (int y = cy; y < cy + HIGH; y++) for (int z = cz - WIDE / 2; z < cz + WIDE / 2; z++) for (int x = cx - WIDE / 2; x < cx + WIDE / 2; x++) {
                int i = at(x, y, z);
                boolean missing = keys[i] != ChunkSectionPos.asLong(x, y, z);
                if (!missing && !stale[i]) continue;
                double dx = x * 16 + 8 - camera.x, dy = y * 16 + 8 - camera.y, dz = z * 16 + 8 - camera.z, d = dx * dx + dy * dy + dz * dz + (missing ? 0 : 400);
                if (d < least) { least = d; best = i; bx = x; by = y; bz = z; }
            }
            if (best < 0) break;
            read(bx, by, bz, best);
        } while (System.nanoTime() < until);
        grow(cx - WIDE / 2, cy, cz - WIDE / 2);
    }

    /** The part of the picture that is true: from (inclusive) and to (exclusive), in sections. What was left behind is overwritten bit by bit with what lies ahead,
     *  so the shaders must not look there before all of it is new; otherwise everything mirrored would flash while flying. */
    private static final int[] box = new int[6];

    /** The grow pass only includes fully uploaded sections. Do not scan 256 keys again for a stationary view. */
    static boolean complete(int[] bounds, boolean[] dirty, int cx, int low, int cz) {
        return bounds[0] == cx - WIDE / 2 && bounds[3] == cx + WIDE / 2
                && bounds[1] == low && bounds[4] == low + HIGH
                && bounds[2] == cz - WIDE / 2 && bounds[5] == cz + WIDE / 2
                && Arrays.equals(dirty, CLEAN);
    }

    private static final int[] most = new int[6];

    private static void grow(int x, int y, int z) {
        most[0] = x; most[1] = y; most[2] = z;
        most[3] = x + WIDE; most[4] = y + HIGH; most[5] = z + WIDE;
        for (int i = 0; i < 3; i++) { box[i] = Math.max(box[i], most[i]); box[i + 3] = Math.min(box[i + 3], most[i + 3]); }
        if (box[0] >= box[3] || box[1] >= box[4] || box[2] >= box[5]) {
            // nothing is left: begins anew around the middle
            for (int i = 0; i < 3; i++) { box[i] = most[i] + (i == 1 ? 1 : WIDE / 2); box[i + 3] = box[i]; }
            if (keys[at(box[0], box[1], box[2])] != ChunkSectionPos.asLong(box[0], box[1], box[2])) return;
            for (int i = 3; i < 6; i++) box[i]++;
        }
        boolean more = true;
        while (more) {
            more = false;
            for (int side = 0; side < 6; side++) {
                if (box[side] == most[side]) continue;
                int axis = side % 3, line = side < 3 ? box[side] - 1 : box[side];
                boolean all = true;
                for (int b = box[(axis + 1) % 3]; all && b < box[(axis + 1) % 3 + 3]; b++) for (int c = box[(axis + 2) % 3]; all && c < box[(axis + 2) % 3 + 3]; c++) {
                    int sx = axis == 0 ? line : axis == 1 ? c : b, sy = axis == 1 ? line : axis == 2 ? c : b, sz = axis == 2 ? line : axis == 0 ? c : b;
                    all = keys[at(sx, sy, sz)] == ChunkSectionPos.asLong(sx, sy, sz);
                }
                if (all) { box[side] += side < 3 ? -1 : 1; more = true; }
            }
        }
    }

    /** Height of the water around; over it the known blocks stay in one place, whatever the height of the flight. */
    private static double water = Double.NaN;
    private static boolean held;

    public static void water(double level) { if (!Double.isNaN(level)) water = level; }

    private static void settle(Vec3d camera) { held = !Double.isNaN(water) && camera.y > water - 14 && camera.y - water < (held ? 28 : 24); }

    /** The little world of the preview has no surroundings worth remembering. */
    private static boolean stage() { return mc.world instanceof pl.krs.visuals.preview.StageWorld; }

    private static int low(Vec3d camera) { return (MathHelper.floor(held ? water : camera.y) >> 4) - 1; }

    /** Which cubes of 2, 4 and 8 blocks hold something, one bit for each; 512 + 64 + 8. */
    private static final long[] filled = new long[10];

    static void fill(int x, int y, int z) {
        for (int size = 1, from = 0; size <= 3; from += 1 << 3 * (4 - size), size++) {
            int bit = from + cube(x, y, z, size);
            filled[bit >> 6] |= 1L << bit;
        }
    }

    private static int cube(int x, int y, int z, int size) { return ((y >> size) << 2 * (4 - size)) + ((z >> size) << 4 - size) + (x >> size); }

    static void clear() { Arrays.fill(filled, 0); }

    /** The largest empty cube around a block as a power of two, 0 to 3. */
    static int leap(int x, int y, int z) {
        for (int size = 3; size > 0; size--) {
            int bit = (size == 3 ? 576 : size == 2 ? 512 : 0) + cube(x, y, z, size);
            if ((filled[bit >> 6] >> bit & 1) == 0) return size;
        }
        return 0;
    }

    private static final byte[] above = new byte[256];
    private static final BlockPos.Mutable here = new BlockPos.Mutable();

    private static void read(int sx, int sy, int sz, int index) {
        keys[index] = ChunkSectionPos.asLong(sx, sy, sz);
        stale[index] = false;
        MemoryUtil.memSet(sheet, 0);
        clear();
        boolean empty = true;
        if (world.getChunkManager().isChunkLoaded(sx, sz)) {
            var chunk = world.getChunk(sx, sz);
            int s = chunk.sectionCoordToIndex(sy);
            ChunkSection section = s >= 0 && s < chunk.getSectionArray().length ? chunk.getSection(s) : null;
            ChunkSectionPos where = ChunkSectionPos.from(sx, sy, sz);
            ChunkNibbleArray sky = world.getLightingProvider().get(LightType.SKY).getLightSection(where), lamp = world.getLightingProvider().get(LightType.BLOCK).getLightSection(where);
            // the game keeps no light for the dark depths: it is as bright there as at the foot of what lies above, never as in the open
            if (sky == null) for (int i = 0; i < 256; i++) above[i] = (byte) world.getLightLevel(LightType.SKY, here.set(sx * 16 + (i & 15), sy * 16, sz * 16 + (i >> 4)));
            boolean solid = section != null && !section.isEmpty();
            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                int id = 0;
                if (solid) {
                    BlockState b = section.getBlockState(x, y, z);
                    if (!b.isAir()) id = number(b, pos.set(sx * 16 + x, sy * 16 + y, sz * 16 + z));
                }
                if (id != 0) {
                    fill(x, y, z);
                    empty = false;
                    if (section.getBlockState(x, y, z).isOpaqueFullCube()) id |= 1 << 24;
                }
                int at = place(x, y, z), light = (sky == null ? above[z << 4 | x] : sky.get(x, y, z)) << 4 | (lamp == null ? 0 : lamp.get(x, y, z));
                sheet.putInt(at, id | light << 16);
            }
            // how far a look may leap: over the largest empty cube it stands in
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (sheet.getShort(place(x, y, z)) == 0) sheet.put(place(x, y, z) + 3, (byte) (empty ? 4 : leap(x, y, z)));
        } else for (int i = 0; i < 64 * 64; i++) sheet.putInt(i * 4, 4 << 24 | 0xF0 << 16);
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(cells, sheet, NativeImage.Format.RGBA, 0, 0, (index & 15) * 64, (index >> 4) * 64, 64, 64);
    }

    private static int place(int x, int y, int z) { return (((y >> 2) * 16 + z) * 64 + (y & 3) * 16 + x) * 4; }

    // ------------------------------------------------------------------ what a block looks like

    private static boolean shows(BlockState s, BlockPos pos) {
        if (s.isOpaqueFullCube() || s.getBlock() instanceof LeavesBlock) return true;
        if (!s.getFluidState().isEmpty()) return false;
        var shape = s.getCollisionShape(world, pos);
        if (shape.isEmpty()) return false;
        if (Block.isShapeFullCube(shape)) return true;
        var box = shape.getBoundingBox();
        return box.minX <= 0 && box.minZ <= 0 && box.maxX >= 1 && box.maxZ >= 1 && box.maxY >= 1;
    }

    private static int number(BlockState s, BlockPos pos) {
        int base = known.getInt(s);
        if (base == 0) return 0;
        boolean fresh = base < 0;
        if (fresh) {
            base = shows(s, pos) ? ++next : 0;
            known.put(s, base);
            if (base == 0) return 0;
        }
        int tint = mc.getBlockColors().getColor(s, world, pos, 0);
        // leaves of two neighbouring biomes may be two kinds; small differences do not matter
        long key = (long) base << 32 | (tint == -1 ? 0xFFFFFF : tint & 0xF8F8F8);
        int id = numbers.get(key);
        if (id == 0) {
            if (count >= KINDS - 1) return 0;
            id = ++count;
            numbers.put(key, id);
            describe(id, s, pos, tint);
        }
        return id;
    }

    private static void describe(int id, BlockState s, BlockPos pos, int tint) {
        List<BlockModelPart> parts = mc.getBlockRenderManager().getModel(s).getParts(Random.create(s.getRenderingSeed(pos)));
        var atlas = mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).getGlTexture();
        int w = atlas.getWidth(0), h = atlas.getHeight(0), flags = 0, size = 16;
        row.clear();
        Direction[] faces = {Direction.NORTH, Direction.UP, Direction.DOWN};
        for (int i = 0; i < 3; i++) {
            Sprite sprite = mc.getBlockRenderManager().getModel(s).particleSprite();
            for (BlockModelPart p : parts) {
                var quads = p.getQuads(faces[i]);
                if (quads.isEmpty()) continue;
                sprite = quads.getFirst().sprite();
                if (quads.getFirst().hasTint()) flags |= 1 << i;
                break;
            }
            int x = Math.round(sprite.getMinU() * w), y = Math.round(sprite.getMinV() * h);
            size = Math.max(1, Math.round((sprite.getMaxU() - sprite.getMinU()) * w));
            row.put((byte) x).put((byte) (x >> 8)).put((byte) y).put((byte) (y >> 8));
        }
        row.put((byte) (tint >> 16)).put((byte) (tint >> 8)).put((byte) tint).put((byte) (MathHelper.floorLog2(size) | flags << 4));
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(kinds, row.flip(), NativeImage.Format.RGBA, 0, 0, (id & 255) * 4, id >> 8, 4, 1);
    }

    // ------------------------------------------------------------------ for the shaders

    /** What is met further away has faded out, see reach in around.glsl: no look needs to walk there. */
    private static final float SEEN = 46;
    private static GpuBuffer[] ring;
    private static int frame;

    /** Where the camera stands among the blocks. */
    public static GpuBufferSlice uniform(Vec3d camera) {
        if (ring == null) {
            ring = new GpuBuffer[4];
            for (int i = 0; i < ring.length; i++) ring[i] = RenderSystem.getDevice().createBuffer(() -> "KRS around", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM);
        }
        int x = ((MathHelper.floor(camera.x) >> 4) - WIDE / 2) * 16, y = low(camera) * 16, z = ((MathHelper.floor(camera.z) >> 4) - WIDE / 2) * 16;
        GpuBufferSlice to = ring[frame = (frame + 1) % ring.length].slice();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(to, Std140Builder.onStack(stack, UNIFORM)
                    .putVec4(stage() ? -9999 : (float) (camera.x - x), (float) (camera.y - y), (float) (camera.z - z), mc.world.getDimension().hasSkyLight() ? 1 : 0)
                    .putVec4(Math.floorMod(x, WIDE * 16), Math.floorMod(y, HIGH * 16), Math.floorMod(z, WIDE * 16), 0)
                    .putVec4(Math.max(box[0] * 16 - x, (float) (camera.x - x) - SEEN), box[1] * 16 - y, Math.max(box[2] * 16 - z, (float) (camera.z - z) - SEEN), 0)
                    .putVec4(Math.min(box[3] * 16 - x, (float) (camera.x - x) + SEEN), box[4] * 16 - y, Math.min(box[5] * 16 - z, (float) (camera.z - z) + SEEN), 0).get());
        }
        return to;
    }

    /** 64 by 64 points in the free place of the picture of kinds: a pass may have twelve pictures only. False when there is no picture yet. */
    public static boolean shades(java.nio.ByteBuffer points) {
        if (kinds == null) return false;
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(kinds, points, NativeImage.Format.RGBA, 0, 0, 0, KINDS / 256, 64, 64);
        return true;
    }

    /** Only which cells are filled and how light they are. */
    public static void bindCells(RenderPass pass, GpuBufferSlice uniform) {
        pass.setUniform("Around", uniform);
        pass.bindTexture("Cells", cellsView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
    }

    public static void bind(RenderPass pass, GpuBufferSlice uniform) {
        var samplers = RenderSystem.getSamplerCache();
        bindCells(pass, uniform);
        pass.bindTexture("Kinds", kindsView, samplers.get(FilterMode.NEAREST));
        pass.bindTexture("Blocks", mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).getGlTextureView(), samplers.get(FilterMode.NEAREST, true));
        pass.bindTexture("Light", mc.gameRenderer.getLightmapTextureManager().getGlTextureView(), samplers.get(FilterMode.LINEAR));
        SkyMirror.bind(pass);
    }
}
