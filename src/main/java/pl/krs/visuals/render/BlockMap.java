package pl.krs.visuals.render;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.BlockRenderLayers;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.Vector2f;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The blocks within 56 blocks of the camera for include/blockmap.glsl, so that a shadow does not depend on what is on the screen: a tree behind the player still throws one.
 * Only what the game already has is read, section by section for a moment of each frame, the nearest first, and only while Living light asks for it. It is used for
 * places that are seen anyway, and tells of nothing but the daylight there. Its own picture, for the one of {@link Around} has neither fences nor plants and follows the water.
 */
public final class BlockMap {
    public static final String CELLS = "BlockMap", SHAPES = "BlockShapes";
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, ACROSS = BlockCells.ACROSS, SECTIONS = BlockCells.SECTIONS;
    /** Time for reading in one frame. At least one section is always read. */
    private static final long SHARE = 400_000;
    /** What is farther than this does not matter for the shadows that are seen best. */
    private static final int NEAR = 32;
    /** KNOWN_ENDS in the shader: nothing farther away has a shadow. A section that comes into the cube while walking is farther than this. */
    static final int SEEN = 55;
    private static final long NOWHERE = Long.MIN_VALUE;

    /** The blocks of the game, and those of the preview, which is drawn in the same frame. */
    private static final BlockMap GAME = new BlockMap(false), STAGE = new BlockMap(true);
    private static BlockMap bound = GAME;

    /** Places of the sections from the middle outwards. */
    private static final int[] ORDER = order();

    private final boolean stage;
    private final BlockCells cells = new BlockCells();
    private final BlockShapes shapes = new BlockShapes();
    private final News news = new News();
    /** Shape of each state of a block by its number in the game, -1 before it was looked at. */
    private short[] known = {};
    private GpuTexture cellsPicture, shapesPicture;
    private GpuTextureView cellsView, shapesView;
    private ByteBuffer sheet, bits;
    private ClientWorld world;
    private Vec3d last;
    private long wantedAt;
    private float strength;
    private int turn;

    private BlockMap(boolean stage) { this.stage = stage; }

    /** Which sections are in the picture, and which of them are old. */
    static final class News {
        final long[] keys = new long[SECTIONS];
        final boolean[] stale = new boolean[SECTIONS], blank = new boolean[SECTIONS];

        /** Where nothing was left to do, and which chunks there were. Until one of these changes there is no need to go through all the sections again. */
        private int x, y, z;
        private long chunks;
        private boolean calm;

        News() { forget(); }

        boolean calm(int fx, int fy, int fz, long loaded) { return calm && fx == x && fy == y && fz == z && loaded == chunks; }

        void settle(int fx, int fy, int fz, long loaded) {
            x = fx;
            y = fy;
            z = fz;
            chunks = loaded;
            calm = true;
        }

        void forget() {
            calm = false;
            Arrays.fill(keys, NOWHERE);
            Arrays.fill(stale, false);
            Arrays.fill(blank, false);
        }

        void mark(int sx, int sy, int sz) {
            int i = BlockCells.index(sx, sy, sz);
            if (keys[i] != ChunkSectionPos.asLong(sx, sy, sz)) return;
            stale[i] = true;
            calm = false;
        }

        boolean here(int sx, int sy, int sz) { return keys[BlockCells.index(sx, sy, sz)] == ChunkSectionPos.asLong(sx, sy, sz); }

        /** A section is read when another one is in its place, when it has changed, and when its chunk has come or gone. */
        boolean wanted(int sx, int sy, int sz, boolean loaded) {
            int i = BlockCells.index(sx, sy, sz);
            return !here(sx, sy, sz) || stale[i] || blank[i] == loaded;
        }

        void done(int sx, int sy, int sz, boolean loaded) {
            int i = BlockCells.index(sx, sy, sz);
            keys[i] = ChunkSectionPos.asLong(sx, sy, sz);
            stale[i] = false;
            blank[i] = !loaded;
        }

        /** Whether the picture still has another place here, which the light could come upon. What has been wiped tells no lies, it is only not known yet. */
        boolean lies(int sx, int sy, int sz, double x, double y, double z) {
            return !here(sx, sy, sz) && keys[BlockCells.index(sx, sy, sz)] != NOWHERE && reaches(sx, x) && reaches(sy, y) && reaches(sz, z);
        }

        private static boolean reaches(int section, double at) { return section * 16 <= at + SEEN && section * 16 + 16 >= at - SEEN; }

        void wiped(int sx, int sy, int sz) {
            int i = BlockCells.index(sx, sy, sz);
            keys[i] = NOWHERE;
            stale[i] = false;
        }

        /** Whether everything within so many blocks is that of this place, and not what was there before. */
        boolean settled(double x, double y, double z, int within) {
            for (int sy = section(y - within); sy <= section(y + within); sy++) for (int sz = section(z - within); sz <= section(z + within); sz++) for (int sx = section(x - within); sx <= section(x + within); sx++)
                if (!here(sx, sy, sz)) return false;
            return true;
        }

        private static int section(double v) { return (int) Math.floor(v / 16); }
    }

    private static int[] order() {
        var all = new ArrayList<Integer>();
        for (int i = 0; i < SECTIONS; i++) all.add(i);
        all.sort(java.util.Comparator.comparingInt(i -> off(i % ACROSS) + off(i / ACROSS % ACROSS) + off(i / (ACROSS * ACROSS))));
        return all.stream().mapToInt(i -> i).toArray();
    }

    private static int off(int i) { return (2 * i + 1 - ACROSS) * (2 * i + 1 - ACROSS); }

    // ------------------------------------------------------------------ changes

    public static void changed(BlockPos pos) { GAME.news.mark(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4); }

    /** Its light, or a chunk that has just come. The section below may have no light of its own and take it from here. */
    public static void changed(ChunkSectionPos s) {
        GAME.news.mark(s.getX(), s.getY(), s.getZ());
        GAME.news.mark(s.getX(), s.getY() - 1, s.getZ());
    }

    /** Other textures or models: the shapes mean nothing any more. */
    public static void again() {
        GAME.restart();
        STAGE.restart();
    }

    private void restart() {
        shapes.clear();
        known = new short[0];
        news.forget();
        strength = 0;
        last = null;
    }

    static void trim(long now, boolean leaving) {
        for (BlockMap m : new BlockMap[]{GAME, STAGE}) if (m.cellsPicture != null && (leaving || now - m.wantedAt > SceneCopy.IDLE)) m.release();
    }

    private void release() {
        restart();
        world = null;
        cellsView.close();
        shapesView.close();
        cellsPicture.close();
        shapesPicture.close();
        cellsPicture = shapesPicture = null;
        cellsView = shapesView = null;
        MemoryUtil.memFree(sheet);
        MemoryUtil.memFree(bits);
        sheet = bits = null;
    }

    // ------------------------------------------------------------------ for the one who draws

    /** Before the passes that use it. How much may be seen of the shadows: 0 until the blocks nearby are known, then softly more. dt = seconds since the last time. */
    public static float ready(boolean stage, Vec3d camera, long now, double dt) {
        bound = stage ? STAGE : GAME;
        return bound.update(camera, now, (float) dt);
    }

    /** Of the one that was made ready. shapes = false for what only asks about the light of the sky. */
    static void bind(RenderPass pass, boolean shapes) {
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        pass.bindTexture(CELLS, bound.cellsView, nearest);
        if (shapes) pass.bindTexture(SHAPES, bound.shapesView, nearest);
    }

    /** Softly, for the world may still be on its way; a leap into another place hides everything at once. */
    static float follow(float strength, boolean settled, boolean leapt, float dt) {
        if (leapt) strength = 0;
        return Math.clamp(strength + (settled ? 3 : -6) * dt, 0, 1);
    }

    private float update(Vec3d camera, long now, float dt) {
        boolean leapt = world != mc.world || last == null || last.squaredDistanceTo(camera) > NEAR * NEAR;
        world = mc.world;
        last = camera;
        wantedAt = now;
        if (cellsPicture == null) create();
        else if (leapt) wipe();
        int fx = BlockCells.first(camera.x), fy = BlockCells.first(camera.y), fz = BlockCells.first(camera.z);
        // the few blocks of the preview come and go without a word, so they are read over and over
        if (stage) news.mark(News.section(camera.x) - 1 + turn % 3, -(turn / 3 % 2), News.section(camera.z) - 1 + turn++ / 6 % 3);
        // each chunk is asked about once, for all the sections over each other
        long chunks = 0;
        for (int i = 0; i < ACROSS * ACROSS; i++) if (loaded(camera, fx + i % ACROSS, fz + i / ACROSS)) chunks |= 1L << i;
        if (!news.calm(fx, fy, fz, chunks) && read(camera, fx, fy, fz, chunks)) news.settle(fx, fy, fz, chunks);
        // with nothing behind the preview there is nothing to wait for either
        strength = stage ? 1 : follow(strength, news.settled(camera.x, camera.y, camera.z, NEAR), leapt, dt);
        return strength;
    }

    /** True when nothing is left to be read. */
    private boolean read(Vec3d camera, int fx, int fy, int fz, long chunks) {
        long until = System.nanoTime() + SHARE;
        boolean first = true, late = false;
        for (int i : ORDER) {
            int sx = fx + i % ACROSS, sz = fz + i / ACROSS % ACROSS, sy = fy + i / (ACROSS * ACROSS);
            boolean loaded = (chunks >> i % (ACROSS * ACROSS) & 1) != 0 && (!stage || sy == 0 || sy == -1);
            if (!news.wanted(sx, sy, sz, loaded)) continue;
            late = late || !first && System.nanoTime() > until;
            // a new shape may take as long as a whole section: the rest of it is read in the next frame
            if (!late && read(sx, sy, sz, loaded, until)) {
                news.done(sx, sy, sz, loaded);
                first = false;
                continue;
            }
            late = true;
            // only in a flight so fast that there was no time to read what lies ahead
            if (news.lies(sx, sy, sz, camera.x, camera.y, camera.z)) {
                blank(BlockCells.index(sx, sy, sz));
                news.wiped(sx, sy, sz);
            }
        }
        return !late;
    }

    private boolean loaded(Vec3d camera, int sx, int sz) { return stage ? near(sx, camera.x) && near(sz, camera.z) : world.getChunkManager().isChunkLoaded(sx, sz); }

    private static boolean near(int section, double at) { return section * 16 < at + 16 && section * 16 + 16 > at - 16; }

    private void create() {
        var device = RenderSystem.getDevice();
        cellsPicture = device.createTexture("KRS block map", USAGE, TextureFormat.RGBA8, BlockCells.WIDE, BlockCells.HIGH, 1, 1);
        shapesPicture = device.createTexture("KRS block shapes", USAGE, TextureFormat.RGBA8, BlockShapes.WIDE, BlockShapes.HIGH, 1, 1);
        cellsView = device.createTextureView(cellsPicture);
        shapesView = device.createTextureView(shapesPicture);
        sheet = MemoryUtil.memAlloc(BlockCells.BYTES);
        bits = MemoryUtil.memAlloc(BlockShapes.BYTES);
        wipe();
    }

    /** Another world, another place or other shapes: until it is read again, nothing is known anywhere. Without this the far sections would show the old ones, for only the near ones are waited for. */
    private void wipe() {
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(cellsPicture, 0);
        news.forget();
    }

    private void blank(int index) {
        MemoryUtil.memSet(sheet.clear(), 0);
        upload(index);
    }

    private void upload(int index) {
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(cellsPicture, sheet.position(0).limit(BlockCells.BYTES), NativeImage.Format.RGBA, 0, 0, BlockCells.left(index), BlockCells.top(index), BlockCells.TILE, BlockCells.TILE);
    }

    // ------------------------------------------------------------------ reading the blocks

    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private final byte[] above = new byte[256];

    /** False when there was no time for all of it; what is already known is kept. */
    private boolean read(int sx, int sy, int sz, boolean loaded, long until) {
        int index = BlockCells.index(sx, sy, sz);
        if (!loaded) {
            blank(index);
            return true;
        }
        ChunkSection section = null;
        if (!stage) {
            var chunk = world.getChunk(sx, sz);
            int s = chunk.sectionCoordToIndex(sy);
            if (s >= 0 && s < chunk.getSectionArray().length) section = chunk.getSection(s);
            if (section != null && section.isEmpty()) section = null;
        }
        ChunkNibbleArray sky = stage ? null : world.getLightingProvider().get(LightType.SKY).getLightSection(ChunkSectionPos.from(sx, sy, sz));
        // where the game keeps no light it is the same as at the foot of what lies above
        if (sky == null) for (int i = 0; i < 256; i++) above[i] = (byte) world.getLightLevel(LightType.SKY, pos.set(sx * 16 + (i & 15), sy * 16, sz * 16 + (i >> 4)));
        cells.clear();
        BlockState before = null;
        int shape = BlockShapes.EMPTY;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int moved = BlockCells.STILL;
            if (stage || section != null) {
                pos.set(sx * 16 + x, sy * 16 + y, sz * 16 + z);
                BlockState b = stage ? world.getBlockState(pos) : section.getBlockState(x, y, z);
                if (b != before) {
                    before = b;
                    shape = b.isAir() ? BlockShapes.EMPTY : known(b);
                    if (shape < 0) {
                        shape = learn(b);
                        if (System.nanoTime() > until) return false;
                    }
                }
                if (shape > BlockShapes.FULL && b.hasModelOffset()) {
                    Vec3d by = b.getModelOffset(pos);
                    moved = BlockCells.moved(by.x, by.y, by.z);
                }
            }
            cells.set(x, y, z, shape, moved, sky == null ? above[z << 4 | x] : sky.get(x, y, z));
        }
        cells.write(sheet);
        upload(index);
        return true;
    }

    private int known(BlockState b) {
        if (known.length == 0) {
            known = new short[Block.STATE_IDS.size()];
            Arrays.fill(known, (short) -1);
        }
        int id = Block.STATE_IDS.getRawId(b);
        return id >= 0 && id < known.length ? known[id] : BlockShapes.EMPTY;
    }

    private int learn(BlockState b) {
        BlockShapes.Shape shape = shape(b);
        int number = shape == null ? BlockShapes.FULL : shapes.number(shape);
        if (number < 0) {
            number = -number;
            bits.clear();
            shape.write(bits);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(shapesPicture, bits.flip(), NativeImage.Format.RGBA, 0, 0,
                    number % BlockShapes.ROW * BlockShapes.TILE_WIDE, number / BlockShapes.ROW * BlockShapes.TILE_HIGH, BlockShapes.TILE_WIDE, BlockShapes.TILE_HIGH);
        }
        if (number > BlockShapes.FULL && b.getBlock() instanceof LeavesBlock) number |= BlockShapes.LEAFY;
        known[Block.STATE_IDS.getRawId(b)] = (short) number;
        return number;
    }

    /** What a block looks like, null for a whole one. Coloured glass, ice and water let the light through. */
    private static BlockShapes.Shape shape(BlockState b) {
        var shape = new BlockShapes.Shape();
        BlockRenderLayer layer = BlockRenderLayers.getBlockLayer(b);
        if (layer == BlockRenderLayer.TRANSLUCENT || layer == BlockRenderLayer.TRIPWIRE) return shape;
        if (b.isOpaqueFullCube()) return null;
        try {
            List<BakedQuad> sides = new ArrayList<>();
            for (BlockModelPart part : mc.getBlockRenderManager().getModel(b).getParts(Random.create(b.getRenderingSeed(BlockPos.ORIGIN)))) {
                for (Direction d : Direction.values()) sides.addAll(part.getQuads(d));
                sides.addAll(part.getQuads(null));
            }
            if (sides.isEmpty() && b.hasBlockEntity()) {
                // chests, beds and signs are drawn in a way of their own
                b.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).forEachBox(shape::box);
                return shape;
            }
            List<float[]> corners = sides.stream().map(BlockMap::corners).toList();
            for (int i = 0; i < corners.size(); i++) side(shape, sides.get(i), corners, i, layer != BlockRenderLayer.SOLID);
        } catch (RuntimeException e) {
            // a model of another mod that needs a world: better no shadow than a wrong one
            return new BlockShapes.Shape();
        }
        return shape;
    }

    private static float[] corners(BakedQuad q) {
        float[] all = new float[12];
        for (int i = 0; i < 4; i++) {
            var p = q.getPosition(i);
            all[i * 3] = p.x();
            all[i * 3 + 1] = p.y();
            all[i * 3 + 2] = p.z();
        }
        return all;
    }

    private static void side(BlockShapes.Shape shape, BakedQuad q, List<float[]> all, int which, boolean holes) {
        Sprite sprite = q.sprite();
        var picture = sprite.getContents();
        float u = sprite.getMinU(), v = sprite.getMinV(), wide = sprite.getMaxU() - u, high = sprite.getMaxV() - v;
        float[] uv = new float[8];
        for (int i = 0; i < 4; i++) {
            long packed = q.getTexcoords(i);
            uv[i * 2] = (Vector2f.getX(packed) - u) / wide;
            uv[i * 2 + 1] = (Vector2f.getY(packed) - v) / high;
        }
        int w = picture.getWidth(), h = picture.getHeight();
        shape.side(all.get(which), uv, BlockShapes.twin(all, which), (a, b) -> holes && picture.isPixelTransparent(0, Math.clamp((int) (a * w), 0, w - 1), Math.clamp((int) (b * h), 0, h - 1)));
    }
}
