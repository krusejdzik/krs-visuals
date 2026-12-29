package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2FloatOpenHashMap;
import net.minecraft.block.*;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Plants near the camera, drawn here instead of in the picture of the chunk, so that shaders/core/meadow can bend them, and blades that grow
 * on blocks of grass. One mesh per section of 16 blocks, made once and moved by the graphics card alone. The chunk leaves a plant out only when
 * its section is ready here; at the edge of the range the wind dies down, so the change from one to the other cannot be seen.
 * Only the picture changes: the world, the outlines and everything sent to the server stay as they are.
 */
public final class Meadow {
    private static final RenderPipeline PLANTS = pipeline("meadow", true), BLADES = pipeline("meadow_blades", false);
    private static final int BYTES = 32, STRIPS = 3, UP = 2, FEET = 12, UNIFORM = 16 * (6 + FEET), MOST = 48;
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private Meadow() {}

    private static RenderPipeline pipeline(String name, boolean cull) {
        return RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/meadow"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/meadow"))
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withUniform("Meadow", UniformType.UNIFORM_BUFFER)
                .withSampler("Blocks").withSampler("Light").withSampler("Noise").withSampler("Soaked")
                .withoutBlend()
                .withCull(cull)
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .build();
    }

    /** What the wind and the weather are like now; filled in by effect/LivingGrass. */
    public static final class Air {
        public float dirX = 1, dirZ, strength, gusts;
        public float blownX, blownZ, phase;
        public float rain, wet, snow, droop, day, height = 1;
        public final Vector3f sun = new Vector3f();
        /** Whoever walks here: place seen from the camera, and how strongly the plants give way. */
        public final List<Vector4f> feet = new ArrayList<>();
        public int range, bladeRange;
    }

    private static final class Patch {
        final int x, y, z;
        GpuBuffer mesh;
        int plants, blades;
        boolean dirty = true, hidden;
        long leavesAt, light;

        Patch(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }

        void close() {
            if (mesh != null) mesh.close();
            mesh = null;
            plants = blades = 0;
        }
    }

    // ------------------------------------------------------------------ which blocks

    /** How easily each plant bends. Read by the threads that build chunk pictures, so never changed after it is made. */
    private static volatile Reference2FloatOpenHashMap<Block> bends;

    private static Reference2FloatOpenHashMap<Block> bends() {
        var known = bends;
        if (known != null) return known;
        var b = new Reference2FloatOpenHashMap<Block>();
        for (Block block : Registries.BLOCK) if (block instanceof PlantBlock) {
            float k = bend(block);
            if (k > 0) b.put(block, k);
        }
        return bends = b;
    }

    /** 0 = stays in the picture of the chunk: things on water, flat on the ground, woody or in the sea. */
    private static float bend(Block b) {
        if (b instanceof LilyPadBlock || b instanceof LeafLitterBlock || b instanceof AzaleaBlock || b instanceof MushroomPlantBlock || b instanceof FungusBlock
                || b instanceof SeagrassBlock || b instanceof TallSeagrassBlock || b instanceof SeaPickleBlock || b instanceof StemBlock
                || b instanceof AttachedStemBlock || b instanceof CactusFlowerBlock || b instanceof NetherWartBlock) return 0;
        if (b instanceof SaplingBlock) return 0.28f;
        if (b instanceof SweetBerryBushBlock) return 0.30f;
        if (b instanceof CropBlock) return 0.75f;
        if (b instanceof FlowerbedBlock) return 0.6f;
        if (b instanceof FlowerBlock) return 0.72f;
        if (b instanceof TallFlowerBlock) return 0.55f;
        if (b instanceof TallPlantBlock) return 0.85f;
        return 1;
    }

    private static boolean sways(BlockState s) { return s.getBlock() instanceof PlantBlock && s.getFluidState().isEmpty() && bends().containsKey(s.getBlock()); }

    /** Sections whose plants are drawn here. */
    private static volatile LongOpenHashSet hidden = new LongOpenHashSet();

    /** True when the picture of the chunk has to leave this plant out. */
    public static boolean hides(int x, int y, int z, BlockState state) {
        LongOpenHashSet h = hidden;
        return !h.isEmpty() && sways(state) && h.contains(ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4));
    }

    // ------------------------------------------------------------------ patches

    private static final Long2ObjectOpenHashMap<Patch> patches = new Long2ObjectOpenHashMap<>();
    /** Drawn until the chunk shows its plants again. */
    private static final List<Patch> leaving = new ArrayList<>();
    private static final LongOpenHashSet lit = new LongOpenHashSet();
    private static ClientWorld world;
    /** Positions in the meshes count from here; far away from it everything is made anew, so they stay exact. */
    private static BlockPos origin = BlockPos.ORIGIN;
    private static boolean hiddenChanged, own, atOnce;
    private static int turn, density;
    private static long[] order = {};

    /** A block has changed: its section is made anew in the next frame. */
    public static void changed(BlockPos pos, BlockState before, BlockState after) {
        if (own || patches.isEmpty()) return;
        int x = pos.getX() >> 4, y = pos.getY() >> 4, z = pos.getZ() >> 4;
        touch(x, y, z);
        if ((pos.getY() & 15) == 0) touch(x, y - 1, z);
        // a lamp shines into the neighbours too, a moment later
        if (before.getLuminance() != after.getLuminance() || before.isOpaqueFullCube() != after.isOpaqueFullCube()) lit.add(ChunkSectionPos.asLong(x, y, z));
    }

    /** The pictures of the blocks may be different now. */
    public static void again() { for (Patch p : patches.values()) p.dirty = true; }

    /** Something is still drawn, though the effect may be off already. */
    public static boolean busy() { return !leaving.isEmpty(); }

    private static void touch(int x, int y, int z) {
        Patch p = patches.get(ChunkSectionPos.asLong(x, y, z));
        if (p != null) p.dirty = true;
    }

    /** Gives everything back to the chunks. */
    public static void clear() {
        for (Patch p : patches.values()) leave(p, 500);
        patches.clear();
        lit.clear();
        order = new long[0];
        publish();
    }

    private static void leave(Patch p, int millis) {
        if (p.hidden) hiddenChanged = true;
        if (p.mesh == null) return;
        if (!p.hidden) { p.close(); return; }
        p.leavesAt = System.currentTimeMillis() + millis;
        leaving.add(p);
    }

    private static void forget() {
        for (Patch p : patches.values()) p.close();
        for (Patch p : leaving) p.close();
        patches.clear();
        leaving.clear();
        lit.clear();
        hidden = new LongOpenHashSet();
        hiddenChanged = false;
        order = new long[0];
        world = null;
    }

    /** Tells the threads that build chunks what is drawn here, and has the sections that change built anew. */
    private static void publish() {
        if (!hiddenChanged) return;
        hiddenChanged = false;
        LongOpenHashSet old = hidden, now = new LongOpenHashSet();
        for (var e : patches.long2ObjectEntrySet()) if (e.getValue().hidden) now.add(e.getLongKey());
        hidden = now;
        if (world == null || mc.world != world) return;
        own = true;
        try {
            for (long k : now) if (!old.contains(k)) redraw(k);
            for (long k : old) if (!now.contains(k)) redraw(k);
        } finally { own = false; }
    }

    private static void redraw(long key) {
        // from the middle of a section the change does not reach the next one
        BlockPos at = new BlockPos(ChunkSectionPos.unpackX(key) * 16 + 8, ChunkSectionPos.unpackY(key) * 16 + 8, ChunkSectionPos.unpackZ(key) * 16 + 8);
        BlockState s = world.getBlockState(at);
        mc.worldRenderer.updateBlock(world, at, s, s, 8);
    }

    /** Once per tick: which sections belong to the meadow now. Density 0 = no blades. */
    public static void tick(ClientWorld w, Vec3d camera, int range, int blades) {
        if (w != world) { forget(); world = w; origin = BlockPos.ofFloored(camera.x, 0, camera.z); }
        else if (Math.abs(camera.x - origin.getX()) > 2000 || Math.abs(camera.z - origin.getZ()) > 2000) {
            for (Patch p : patches.values()) p.close();
            for (Patch p : leaving) p.close();
            leaving.clear();
            origin = BlockPos.ofFloored(camera.x, 0, camera.z);
            // the same sections stay hidden, so they are filled again before the next picture
            for (Patch p : patches.values()) p.dirty = true;
            atOnce = true;
        }
        if (blades != density) { density = blades; for (Patch p : patches.values()) p.dirty = true; }
        int cx = MathHelper.floor(camera.x) >> 4, cy = MathHelper.floor(camera.y) >> 4, cz = MathHelper.floor(camera.z) >> 4, r = (range + 15 >> 4) + 1;
        var gone = patches.long2ObjectEntrySet().iterator();
        while (gone.hasNext()) {
            Patch p = gone.next().getValue();
            if (away(p, camera) > range + 14 || Math.abs(p.y - cy) > UP + 1 || !w.getChunkManager().isChunkLoaded(p.x, p.z)) { gone.remove(); leave(p, 1500); }
        }
        for (int z = cz - r; z <= cz + r; z++) for (int x = cx - r; x <= cx + r; x++) {
            if (!w.getChunkManager().isChunkLoaded(x, z)) continue;
            for (int y = Math.max(cy - UP, w.getBottomSectionCoord()); y <= Math.min(cy + UP, w.getTopSectionCoord()); y++) {
                long key = ChunkSectionPos.asLong(x, y, z);
                if (patches.containsKey(key)) continue;
                Patch p = new Patch(x, y, z);
                if (away(p, camera) > range + 2) continue;
                patches.put(key, p);
                // back before the chunk has shown its plants
                leaving.removeIf(l -> { if (l.x != p.x || l.y != p.y || l.z != p.z) return false; p.mesh = l.mesh; p.plants = l.plants; p.blades = l.blades; p.hidden = l.hidden; hiddenChanged = true; return true; });
            }
        }
        for (long k : lit) for (int d = 0; d < 27; d++) touch(ChunkSectionPos.unpackX(k) + d % 3 - 1, ChunkSectionPos.unpackY(k) + d / 3 % 3 - 1, ChunkSectionPos.unpackZ(k) + d / 9 - 1);
        lit.clear();
        // light changes without a word, so every section is looked at again now and then
        if (turn >= order.length) { order = patches.keySet().toLongArray(); turn = 0; }
        else if ((w.getTime() & 1) == 0) { Patch p = patches.get(order[turn++]); if (p != null && p.mesh != null && !p.dirty && light(p) != p.light) p.dirty = true; }
        publish();
    }

    /** From the camera to the nearest point of the section, along the ground. */
    private static double away(Patch p, Vec3d c) {
        double dx = Math.max(0, Math.max(p.x * 16 - c.x, c.x - p.x * 16 - 16)), dz = Math.max(0, Math.max(p.z * 16 - c.z, c.z - p.z * 16 - 16));
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ------------------------------------------------------------------ meshes

    /** Corners of a model as the game writes them, with its colours, light and place. */
    private static final class Catch implements VertexConsumer {
        final float[] x = new float[4], y = new float[4], z = new float[4], u = new float[4], v = new float[4];
        final int[] colour = new int[4], light = new int[4];
        int n, rank;
        float ox, oy, oz, foot, bend;

        /** A corner is complete when the next one begins, or at the end of the model. */
        void done() { if (n == 4) { n = 0; sheet.plant(this); } }

        @Override public VertexConsumer vertex(float px, float py, float pz) { done(); x[n] = px + ox; y[n] = py + oy; z[n] = pz + oz; colour[n] = -1; light[n] = 0xF000F0; n++; return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return color(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer color(int argb) { colour[n - 1] = argb; return this; }
        @Override public VertexConsumer texture(float a, float b) { u[n - 1] = a; v[n - 1] = b; return this; }
        @Override public VertexConsumer overlay(int a, int b) { return this; }
        @Override public VertexConsumer light(int a, int b) { light[n - 1] = a & 0xFFFF | b << 16; return this; }
        @Override public VertexConsumer normal(float a, float b, float c) { return this; }
        @Override public VertexConsumer lineWidth(float w) { return this; }
    }

    /** Memory for one mesh, kept from one to the next. */
    private static final class Sheet {
        ByteBuffer buf = MemoryUtil.memAlloc(1 << 20);

        void room(int bytes) { while (buf.remaining() < bytes) buf = MemoryUtil.memRealloc(buf, buf.capacity() * 2); }

        /** height above the root in blocks; kind 0 = plant, -1 and 1 = lower and upper end of a blade. */
        void put(float x, float y, float z, int argb, int rank, float u, float v, int light, float height, float bend, int kind) {
            buf.putFloat(x).putFloat(y).putFloat(z)
                    .put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) rank)
                    .putFloat(u).putFloat(v).putShort((short) light).putShort((short) (light >>> 16))
                    .put((byte) Math.round(Math.clamp(height * 0.5f, 0, 1) * 127)).put((byte) Math.round(bend * 127)).put((byte) (kind * 127)).put((byte) 0);
        }

        /** Cuts a tall face into strips, so it can bend and not only lean. */
        void plant(Catch c) {
            boolean down = Math.abs(c.y[0] - c.y[1]) >= Math.abs(c.y[1] - c.y[2]);
            int a0 = down ? 0 : 1, a1 = down ? 1 : 2, b0 = down ? 3 : 0, b1 = down ? 2 : 3;
            int strips = Math.abs(c.y[a0] - c.y[a1]) > 0.3f ? STRIPS : 1;
            room(strips * 4 * BYTES);
            for (int i = 0; i < strips; i++) {
                float s = (float) i / strips, t = (float) (i + 1) / strips;
                // the same way round as the face itself
                point(c, a0, a1, s);
                point(c, a0, a1, t);
                point(c, b0, b1, t);
                point(c, b0, b1, s);
            }
        }

        private void point(Catch c, int a, int b, float t) {
            float y = MathHelper.lerp(t, c.y[a], c.y[b]);
            put(MathHelper.lerp(t, c.x[a], c.x[b]), y, MathHelper.lerp(t, c.z[a], c.z[b]), c.colour[a], c.rank,
                    MathHelper.lerp(t, c.u[a], c.u[b]), MathHelper.lerp(t, c.v[a], c.v[b]), c.light[a], Math.max(0, y - c.foot), c.bend, 0);
        }
    }

    private static Sheet sheet;
    private static final Catch caught = new Catch();

    private static float hash(int x, int y, int z, int n) {
        int h = x * 0x9E3779B9 ^ y * 0x85EBCA6B ^ z * 0xC2B2AE35 ^ n * 0x27D4EB2F;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h >>> 8) / 16777216f;
    }

    /** One number for the light on everything drawn in the section. */
    private static long light(Patch p) {
        var chunk = world.getChunk(p.x, p.z);
        ChunkSection section = chunk.getSection(chunk.sectionCoordToIndex(p.y));
        BlockPos.Mutable pos = new BlockPos.Mutable();
        long sum = 1;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState s = section.getBlockState(x, y, z);
            boolean ground = s.isOf(Blocks.GRASS_BLOCK);
            if (!ground && !sways(s)) continue;
            pos.set(p.x * 16 + x, p.y * 16 + y + (ground ? 1 : 0), p.z * 16 + z);
            sum = sum * 31 + world.getLightLevel(LightType.SKY, pos) * 16 + world.getLightLevel(LightType.BLOCK, pos);
        }
        return sum;
    }

    private static void build(Patch p) {
        p.dirty = false;
        boolean had = p.hidden;
        p.close();
        p.hidden = false;
        var chunk = world.getChunk(p.x, p.z);
        ChunkSection section = chunk.getSection(chunk.sectionCoordToIndex(p.y));
        if (!section.isEmpty() && section.hasAny(s -> s.isOf(Blocks.GRASS_BLOCK) || sways(s))) {
            if (sheet == null) sheet = new Sheet();
            sheet.buf.clear();
            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState s = section.getBlockState(x, y, z);
                if (!sways(s)) continue;
                p.hidden = true;
                pos.set(p.x * 16 + x, p.y * 16 + y, p.z * 16 + z);
                if (!HiddenBlocks.has(pos.asLong())) plant(s, pos);
            }
            p.plants = sheet.buf.position() / BYTES;
            if (density > 0) p.blades = blades(p, section, pos);
            if (sheet.buf.position() > 0) {
                p.mesh = RenderSystem.getDevice().createBuffer(() -> "KRS meadow", GpuBuffer.USAGE_VERTEX, sheet.buf.flip());
                p.light = light(p);
            }
        }
        if (had != p.hidden) hiddenChanged = true;
    }

    private static void plant(BlockState s, BlockPos pos) {
        boolean upper = s.contains(Properties.DOUBLE_BLOCK_HALF) && s.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
        caught.n = 0;
        caught.ox = pos.getX() - origin.getX();
        caught.oy = pos.getY();
        caught.oz = pos.getZ() - origin.getZ();
        caught.foot = pos.getY() - (upper ? 1 : 0);
        caught.bend = bends().getFloat(s.getBlock());
        caught.rank = (int) (hash(pos.getX(), 0, pos.getZ(), 1) * 255);
        int from = sheet.buf.position();
        try {
            var parts = mc.getBlockRenderManager().getModel(s).getParts(Random.create(s.getRenderingSeed(pos)));
            mc.getBlockRenderManager().renderBlock(s, pos, world, new MatrixStack(), caught, false, parts);
            caught.done();
        } catch (RuntimeException e) {
            sheet.buf.position(from);
        }
    }

    private record Blade(float x, float y, float z, float high, float turn, float rank, int colour, float u, float v, int light) {}

    /** Short blades on top of the block, each in the colour of the pixel it grows from. The ones that stay in the distance come first. */
    private static int blades(Patch p, ChunkSection section, BlockPos.Mutable pos) {
        List<Blade> all = new ArrayList<>();
        Random random = Random.create(1);
        int per = Math.min(MOST, density);
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState s = section.getBlockState(x, y, z);
            if (!s.isOf(Blocks.GRASS_BLOCK) || s.get(Properties.SNOWY)) continue;
            int wx = p.x * 16 + x, wy = p.y * 16 + y + 1, wz = p.z * 16 + z;
            BlockState above = world.getBlockState(pos.set(wx, wy, wz));
            if (!above.isAir() && !sways(above) || HiddenBlocks.has(wx, wy - 1, wz)) continue;
            int light = WorldRenderer.getLightmapCoordinates(world, pos);
            boolean west = solid(pos.set(wx - 1, wy, wz)), east = solid(pos.set(wx + 1, wy, wz)), north = solid(pos.set(wx, wy, wz - 1)), south = solid(pos.set(wx, wy, wz + 1));
            pos.set(wx, wy - 1, wz);
            random.setSeed(s.getRenderingSeed(pos));
            var parts = mc.getBlockRenderManager().getModel(s).getParts(random);
            var quads = parts.isEmpty() ? null : parts.getFirst().getQuads(Direction.UP);
            if (quads == null || quads.isEmpty()) continue;
            var top = quads.getFirst();
            int tint = top.hasTint() ? mc.getBlockColors().getColor(s, world, pos, top.tintIndex()) : -1;
            for (int n = 0; n < per; n++) {
                int cell = (int) (hash(wx, wy, wz, n * 5) * 256);
                float px = ((cell & 15) + 0.5f) / 16f, pz = ((cell >> 4) + 0.5f) / 16f, rank = hash(wx, wy, wz, n * 5 + 1);
                // tufts: taller here, shorter there
                float tuft = 0.5f + 0.25f * (float) (Math.sin((wx + px) * 1.9 + wz * 0.35) + Math.sin((wz + pz) * 2.3 - wx * 0.45));
                float high = (0.10f + 0.17f * hash(wx, wy, wz, n * 5 + 2)) * (0.65f + 0.75f * tuft);
                float shade = 0.90f + 0.18f * hash(wx, wy, wz, n * 5 + 4);
                // walls make corners darker, as they do on the block below
                if (west) shade *= 0.72f + 0.28f * px;
                if (east) shade *= 1 - 0.28f * px;
                if (north) shade *= 0.72f + 0.28f * pz;
                if (south) shade *= 1 - 0.28f * pz;
                int c = 0xFF000000 | tone(tint >> 16 & 255, shade) << 16 | tone(tint >> 8 & 255, shade) << 8 | tone(tint & 255, shade);
                all.add(new Blade(wx - origin.getX() + px, wy, wz - origin.getZ() + pz, high, hash(wx, wy, wz, n * 5 + 3) * 3.1416f, rank, c,
                        top.sprite().getFrameU(px), top.sprite().getFrameV(pz), light));
            }
        }
        all.sort((a, b) -> Float.compare(b.rank, a.rank));
        sheet.room(all.size() * 4 * BYTES);
        for (Blade b : all) {
            int rank = (int) (b.rank * 255);
            float cos = MathHelper.cos(b.turn) / 32f, sin = MathHelper.sin(b.turn) / 32f, thin = 0.45f;
            sheet.put(b.x - cos, b.y, b.z - sin, b.colour, rank, b.u, b.v, b.light, 0, 1, -1);
            sheet.put(b.x + cos, b.y, b.z + sin, b.colour, rank, b.u, b.v, b.light, 0, 1, -1);
            sheet.put(b.x + cos * thin, b.y + b.high, b.z + sin * thin, b.colour, rank, b.u, b.v, b.light, b.high, 1, 1);
            sheet.put(b.x - cos * thin, b.y + b.high, b.z - sin * thin, b.colour, rank, b.u, b.v, b.light, b.high, 1, 1);
        }
        return all.size() * 4;
    }

    private static int tone(int c, float shade) { return Math.min(255, Math.round(c * shade)); }

    private static boolean solid(BlockPos pos) { return world.getBlockState(pos).isOpaqueFullCube(); }

    // ------------------------------------------------------------------ drawing

    private static GpuBuffer[] air;
    private static int frame;

    private static GpuBufferSlice air(Air a, float sx, float sy, float sz) {
        if (air == null) {
            air = new GpuBuffer[4];
            for (int i = 0; i < air.length; i++) air[i] = RenderSystem.getDevice().createBuffer(() -> "KRS meadow air", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM);
        }
        GpuBufferSlice to = air[frame = (frame + 1) % air.length].slice();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, UNIFORM)
                    .putVec4(sx, sy, sz, a.phase)
                    .putVec4(a.dirX, a.dirZ, a.strength, a.gusts)
                    .putVec4(a.blownX, a.blownZ, Math.floorMod(origin.getX(), 2048), Math.floorMod(origin.getZ(), 2048))
                    .putVec4(a.rain, a.wet, a.snow, a.droop)
                    .putVec4(a.sun.x, a.sun.y, a.sun.z, a.day)
                    .putVec4(a.range, a.bladeRange, a.height, Math.min(a.feet.size(), FEET));
            for (int i = 0; i < FEET; i++) {
                if (i >= a.feet.size()) { b.putVec4(0, 0, 0, 0); continue; }
                Vector4f f = a.feet.get(i);
                b.putVec4(f.x, f.y, f.z, f.w);
            }
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(to, b.get());
        }
        return to;
    }

    /** After the solid blocks and before anything one can look through. */
    public static void draw(Render3D.Ctx ctx, Air a) {
        if (mc.world != world || world == null) { forget(); return; }
        long now = System.currentTimeMillis();
        leaving.removeIf(p -> { if (p.leavesAt > now) return false; p.close(); return true; });
        // the nearest changed ones first, as many as fit into a moment
        long until = System.nanoTime() + 1_500_000L;
        do {
            Patch next = null;
            double best = Double.MAX_VALUE;
            for (Patch p : patches.values()) if (p.dirty) {
                double d = away(p, ctx.camera);
                if (d < best) { best = d; next = p; }
            }
            if (next == null) break;
            build(next);
        } while (atOnce || System.nanoTime() < until);
        atOnce = false;
        publish();
        if (patches.isEmpty() && leaving.isEmpty()) return;

        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(ctx.matrix());
        float sx = (float) (origin.getX() - ctx.camera.x), sy = (float) -ctx.camera.y, sz = (float) (origin.getZ() - ctx.camera.z);
        FrustumIntersection seen = new FrustumIntersection(new Matrix4f(mc.gameRenderer.getBasicProjectionMatrix(120)).mul(view));
        List<Patch> list = new ArrayList<>(patches.size() + leaving.size());
        int most = 0;
        for (int i = 0; i < 2; i++) for (Patch p : i == 0 ? patches.values() : leaving) {
            if (p.mesh == null) continue;
            float x = p.x * 16 - origin.getX() + sx, y = p.y * 16 + sy, z = p.z * 16 - origin.getZ() + sz;
            if (!seen.testAab(x - 1, y - 1, z - 1, x + 17, y + 18, z + 17)) continue;
            list.add(p);
            most = Math.max(most, Math.max(p.plants, p.blades));
        }
        if (list.isEmpty()) return;
        Noise.picture();
        GroundMap.paint(world);
        GpuBufferSlice wind = air(a, sx, sy, sz), transforms = RenderSystem.getDynamicUniforms().write(view, new Vector4f(1), new Vector3f(), new Matrix4f());
        var shape = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        GpuBuffer index = shape.getIndexBuffer(most / 4 * 6);
        var atlas = mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        var target = mc.getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS meadow",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            for (int kind = 0; kind < 2; kind++) {
                pass.setPipeline(kind == 0 ? PLANTS : BLADES);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("Meadow", wind);
                pass.bindTexture("Blocks", atlas.getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST, true));
                pass.bindTexture("Light", mc.gameRenderer.getLightmapTextureManager().getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                Noise.bind(pass);
                GroundMap.bind(pass);
                pass.setIndexBuffer(index, shape.getIndexType());
                for (Patch p : list) {
                    int first = 0, count = p.plants;
                    if (kind == 1) {
                        // thinner with the distance; the shader lets each blade sink before it is left out here
                        double d = away(p, ctx.camera) / Math.max(1, a.bladeRange);
                        first = p.plants;
                        count = d >= 1 ? 0 : Math.min(p.blades, (int) Math.ceil(p.blades / 4 * Math.min(1, 1.05 - Math.max(0, d - 0.3) / 0.7)) * 4);
                    }
                    if (count <= 0) continue;
                    pass.setVertexBuffer(0, p.mesh);
                    pass.drawIndexed(first, 0, count / 4 * 6, 1);
                }
            }
        }
    }

    /** For measuring. */
    public static String size() {
        long faces = 0;
        int full = 0;
        for (Patch p : patches.values()) { faces += (p.plants + p.blades) / 4; if (p.mesh != null) full++; }
        return patches.size() + " sections, " + full + " with plants, " + faces + " faces, " + hidden.size() + " hidden";
    }
}
