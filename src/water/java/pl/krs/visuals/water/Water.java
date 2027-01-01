package pl.krs.visuals.water;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.render.Around;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Ripples;
import pl.krs.visuals.render.SceneCopy;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.render.SkyMirror;
import pl.krs.visuals.render.Transforms;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * All the water in sight, drawn here instead of in the picture of the chunks. The game itself says where its faces lie, how high they are and in
 * which colour, so every slope, waterfall and shore is the same; only the look is ours (shaders/core/water). Near sections have a mesh each and
 * move with the waves, the far ones are laid together into large still sheets of one mesh.
 */
public final class Water {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final int BYTES = FarSheets.VERTEX_BYTES, UNIFORM = 16 * 8, CLOSE = 56, APART = 72;
    // Chunk workers check water visibility even when the effect is off.
    private static final class Pipeline {
        private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/water"))
                .withVertexShader(Identifier.of("krsvisuals", "core/water"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/water"))
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withUniform("Around", UniformType.UNIFORM_BUFFER)
                .withUniform("Water", UniformType.UNIFORM_BUFFER)
                .withSampler("SceneColor").withSampler("SceneDepth").withSampler("SmallDepth")
                .withSampler("Cells").withSampler("Kinds").withSampler("Blocks").withSampler("Light").withSampler("Sky")
                .withSampler("Swell").withSampler("Ripples").withSampler("SunMap").withSampler("Moved")
                .withoutBlend()
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .build();
    }

    private Water() {}

    /** Weather, light and settings; filled in by LivingWater. */
    public static final class Look {
        public float time, waves, clear, reflections, rain, storm;
        public boolean caustics, rings, submerged;
        /** 1 = fewer things are looked for in the mirror. */
        public float light;
        public final Vector4f sun = new Vector4f();
        /** How far light is bent by the surface, 0 to 1. */
        public float bend;
        public boolean biomes;
        /** How fast the player goes, 0 on foot, 1 with an elytra. */
        public float hurry;
        public double seconds;
        /** What has touched the water since the last step: place, radius and depth of the push, radius and amount of foam. */
        public int count;
        public final double[] x = new double[64], y = new double[64], z = new double[64];
        public final float[] wide = new float[64], push = new float[64], foamWide = new float[64], foam = new float[64];
        /** Height of the water next to the player, NaN when there is none. */
        public double level = Double.NaN;
    }

    private static final class Patch {
        final int x, y, z;
        GpuBuffer mesh;
        int corners;
        byte[] flat;
        ArrayList<Cascade.Impact> impacts;
        boolean dirty, far, inSheet, redraw;
        long[] lit = {};
        int light;
        double distance2;

        Patch(int x, int y, int z) { this.x = x; this.y = y; this.z = z; invalidate(); }

        void invalidate() { dirty = needsRebuild = true; }

        void close() {
            if (mesh != null) mesh.close();
            mesh = null;
            corners = 0;
        }
    }

    // ------------------------------------------------------------------ what the chunks leave out

    private static volatile boolean hiding;
    private static final ArrayList<Patch> visible = new ArrayList<>();
    private static final ArrayList<Patch> dirty = new ArrayList<>();
    private static final ArrayList<Patch> rebuilt = new ArrayList<>();
    private static final ArrayList<Cascade.Impact> nearbyImpacts = new ArrayList<>();

    private static final Comparator<Patch> NEAREST = Comparator.comparingDouble(p -> p.distance2);
    private static final FrustumIntersection sight = new FrustumIntersection();
    private static final Vector4f mapPosition = new Vector4f();
    private static final Matrix4f clip = new Matrix4f(), view = new Matrix4f();
    private static final BlockPos.Mutable probe = new BlockPos.Mutable();
    /** The effect was switched on in the middle of the game: the water already drawn by the chunks has to go. */
    private static boolean late;
    private static int secondly;
    private static boolean own;

    /** True when the picture of a chunk has to leave this water out. Asked by the threads that build chunks. */
    public static boolean hides(FluidState fluid) { return hiding && fluid.isIn(FluidTags.WATER) && !(own && RenderSystem.isOnRenderThread()); }

    static boolean active() { return hiding; }

    public static boolean busy() { return hiding || until != 0; }

    // ------------------------------------------------------------------ sections

    private static final Long2ObjectOpenHashMap<Patch> patches = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<WorldChunk> seen = new Long2ObjectOpenHashMap<>();
    private static ClientWorld world;
    private static BlockPos origin = BlockPos.ORIGIN;
    private static boolean telling, sheetOld, needsRebuild;
    private static long until;
    private static int turn, sheetWait, corners;
    private static long[] order = {};
    private record Sheet(GpuBuffer mesh, int corners) {}
    private static final ArrayList<Sheet> sheets = new ArrayList<>();
    private static int largestSheet;

    private static boolean wet(BlockState s) { return !s.getFluidState().isEmpty() && s.getFluidState().isIn(FluidTags.WATER); }

    public static void changed(BlockPos pos, BlockState after) {
        if (telling || !hiding || world == null) return;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (wet(after)) patches.computeIfAbsent(ChunkSectionPos.asLong(x >> 4, y >> 4, z >> 4), k -> new Patch(x >> 4, y >> 4, z >> 4));
        // the height of water depends on its neighbours
        for (int sz = z - 1 >> 4; sz <= z + 1 >> 4; sz++) for (int sy = y - 1 >> 4; sy <= y + 1 >> 4; sy++) for (int sx = x - 1 >> 4; sx <= x + 1 >> 4; sx++) {
            Patch p = patches.get(ChunkSectionPos.asLong(sx, sy, sz));
            if (p != null) p.invalidate();
        }
    }

    public static void again() { for (Patch p : patches.values()) p.invalidate(); }

    /** Has to be known before the first chunk is built: a section drawn with its water a moment earlier would keep it under ours, and both would flicker. */
    public static void on() {
        if (hiding) return;
        late = mc.world != null;
        // Chunks keep regular water until the asynchronous wave texture is ready.
        hiding = Swell.ready();
        until = 0;
    }

    /** Gives the water back to the chunks; ours stays for the moment they need. */
    public static void off() {
        late = false;
        if (!hiding) {
            Swell.release();
            return;
        }
        hiding = false;
        until = System.currentTimeMillis() + 1500;
        redraw(patches.values());
        secondly = 1;
    }

    private static void redraw(Iterable<Patch> which) {
        if (world == null || world != mc.world) return;
        telling = true;
        try {
            for (Patch p : which) {
                BlockPos at = new BlockPos(p.x * 16 + 8, p.y * 16 + 8, p.z * 16 + 8);
                BlockState s = world.getBlockState(at);
                mc.worldRenderer.updateBlock(world, at, s, s, 8);
            }
        } finally { telling = false; }
    }

    /** May run on a dimension change without a preceding toggle or disconnect. */
    static void leaveWorld() {
        forget();
        if (buf != null) MemoryUtil.memFree(buf);
        buf = null;
        flowing = null;
        if (ring != null) {
            for (GpuBuffer b : ring) b.close();
            ring = null;
        }
        if (!hiding) Swell.release();
        Shades.forget();
        Spray.release();
        Basin.release();
        SunMap.release();
    }

    private static void forget() {
        visible.clear();
        nearbyImpacts.clear();
        dirty.clear();
        rebuilt.clear();
        secondly = sheetWait = 0;
        sheetOld = needsRebuild = false;
        for (Patch p : patches.values()) p.close();
        patches.clear();
        seen.clear();
        order = new long[0];
        releaseSheets();
        world = null;
        until = 0;
    }

    static List<Cascade.Impact> impacts() { return nearbyImpacts; }

    /** Once per tick while the effect is on. */
    static void tick(ClientWorld w, Vec3d camera, boolean splashes) {
        if (!hiding && !Swell.ready()) return;
        boolean fresh = !hiding || late, all = fresh || w != world;
        if (w != world) { forget(); world = w; origin = BlockPos.ofFloored(camera.x, 0, camera.z); }
        else if (Math.abs(camera.x - origin.getX()) > 3000 || Math.abs(camera.z - origin.getZ()) > 3000) {
            origin = BlockPos.ofFloored(camera.x, 0, camera.z);
            for (Patch p : patches.values()) { p.close(); p.flat = null; p.invalidate(); }
            sheetOld = true;
        }
        hiding = true;
        late = false;
        until = 0;
        // Sodium forgets the order to draw a section again when that section is only just being made, so it is told twice
        if (fresh) secondly = turn + 60;
        else if (secondly != 0 && turn - secondly > 0) { secondly = 0; redraw(patches.values()); }
        int cx = MathHelper.floor(camera.x) >> 4, cz = MathHelper.floor(camera.z) >> 4, r = mc.options.getClampedViewDistance() + 2;
        turn++;
        for (int z = cz - r; z <= cz + r; z++) {
            if (!all && Math.floorMod(z, 5) != turn % 5) continue;
            for (int x = cx - r; x <= cx + r; x++) look(w, x, z, fresh);
        }
        if (turn % 20 == 0) {
            var gone = seen.long2ObjectEntrySet().iterator();
            while (gone.hasNext()) {
                long k = gone.next().getLongKey();
                int x = net.minecraft.util.math.ChunkPos.getPackedX(k), z = net.minecraft.util.math.ChunkPos.getPackedZ(k);
                if (Math.abs(x - cx) <= r + 1 && Math.abs(z - cz) <= r + 1 && w.getChunkManager().isChunkLoaded(x, z)) continue;
                gone.remove();
                for (int y = w.getBottomSectionCoord(); y <= w.getTopSectionCoord(); y++) {
                    Patch p = patches.remove(ChunkSectionPos.asLong(x, y, z));
                    if (p != null) { p.close(); sheetOld |= p.inSheet; }
                }
            }
        }
        nearbyImpacts.clear();
        for (Patch p : patches.values()) {
            double d = distanceSquared(p, camera);
            if (splashes && p.impacts != null && !p.dirty && d < 16 * 16) {
                for (int i = 0; i < p.impacts.size(); i++) {
                    Cascade.Impact hit = p.impacts.get(i);
                    if (Math.abs(hit.x() - camera.x) < 15 && Math.abs(hit.z() - camera.z) < 15
                            && hit.y() > camera.y - 18 && hit.y() < camera.y + 3) nearbyImpacts.add(hit);
                }
            }
            if (p.far ? d < CLOSE * CLOSE : d > APART * APART) { p.far = !p.far; p.invalidate(); }
        }
        // light changes without a word, so a few sections are looked at again in every tick
        if (turn % 100 == 0 || order.length == 0) order = patches.keySet().toLongArray();
        for (int i = 0; i < Math.min(24, order.length); i++) {
            Patch p = patches.get(order[Math.floorMod(turn * 24 + i, order.length)]);
            if (p != null && !p.dirty && p.lit.length > 0 && light(p) != p.light) p.invalidate();
        }
    }

    /** A chunk that has just come: which of its sections hold water. Its neighbours have to be there, or it would end in walls of water. */
    private static void look(ClientWorld w, int x, int z, boolean redraw) {
        if (!w.getChunkManager().isChunkLoaded(x, z)) return;
        long key = net.minecraft.util.math.ChunkPos.toLong(x, z);
        WorldChunk chunk = w.getChunk(x, z);
        if (seen.get(key) == chunk) return;
        for (int d = 0; d < 9; d++) if (!w.getChunkManager().isChunkLoaded(x + d % 3 - 1, z + d / 3 - 1)) return;
        seen.put(key, chunk);
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            int y = chunk.sectionIndexToCoord(i);
            long at = ChunkSectionPos.asLong(x, y, z);
            boolean any = !sections[i].isEmpty() && sections[i].hasAny(Water::wet);
            Patch p = patches.get(at);
            if (any && p == null) { patches.put(at, p = new Patch(x, y, z)); p.redraw = redraw; p.far = true; }
            else if (any) p.invalidate();
            else if (p != null) { patches.remove(at).close(); sheetOld |= p.inSheet; }
        }
    }

    private static double distanceSquared(Patch p, Vec3d c) {
        double dx = Math.max(0, Math.max(p.x * 16 - c.x, c.x - p.x * 16 - 16)), dz = Math.max(0, Math.max(p.z * 16 - c.z, c.z - p.z * 16 - 16));
        return dx * dx + dz * dz;
    }

    private static int light(Patch p) {
        int sum = 1;
        BlockPos.Mutable pos = probe;
        for (long l : p.lit) { pos.set(l); sum = sum * 31 + world.getLightLevel(LightType.SKY, pos) * 16 + world.getLightLevel(LightType.BLOCK, pos); }
        return sum;
    }

    // ------------------------------------------------------------------ meshes

    private static ByteBuffer buf = null;
    private static final BlockPos.Mutable meshPosition = new BlockPos.Mutable();
    private static final long[] lightPositions = new long[8];
    private static final long[] still = new long[16 * 256];
    private static boolean anyStill;

    /** Normal.x stores the face type in four steps of 40 signed units, decoded by water.vsh. */
    private static void put(float x, float y, float z, int colour, float u, float v, int light, int kind, float lift) {
        buf.putFloat(x).putFloat(y).putFloat(z).put((byte) (colour >> 16)).put((byte) (colour >> 8)).put((byte) colour).put((byte) 255)
                .putFloat(u).putFloat(v).putShort((short) light).putShort((short) (light >>> 16))
                .put((byte) (kind * 40)).put((byte) Math.round(lift * 127)).put((byte) 0).put((byte) 0);
    }

    private static void room(int bytes) { while (buf.remaining() < bytes) buf = MemoryUtil.memRealloc(buf, buf.capacity() * 2); }

    /** Faces as the game writes them. Those seen from the other side are left out: ours have no back. */
    private static final class Catch implements VertexConsumer {
        final float[] x = new float[4], y = new float[4], z = new float[4], u = new float[4], v = new float[4];
        final int[] colour = new int[4], light = new int[4];
        final float[] side = new float[6], bounds = new float[6];
        int n, bx, by, bz;
        float ox, oz;
        boolean merge, cascade;

        void begin(BlockPos pos, boolean far, boolean cascade) {
            this.cascade = cascade;
            bx = pos.getX() & 15;
            by = pos.getY();
            bz = pos.getZ() & 15;
            ox = (pos.getX() & ~15) - origin.getX();
            oz = (pos.getZ() & ~15) - origin.getZ();
            merge = far;
            n = 0;
            Arrays.fill(side, -1);
        }

        void done() { if (n == 4) { n = 0; face(); } }

        private void face() {
            // Only a wall has zero projected area. Even a steep lip still has an upward face.
            float ny = (z[1] - z[0]) * (x[2] - x[0]) - (x[1] - x[0]) * (z[2] - z[0]);
            float foot = by & 15, low = Math.min(Math.min(y[0], y[1]), Math.min(y[2], y[3])) - foot, top = Math.max(Math.max(y[0], y[1]), Math.max(y[2], y[3])) - foot;
            boolean wall = ny == 0;
            int kind = 2;
            if (!wall && top > 0.05f) {
                if (ny < 0) return;
                kind = u[0] >= flowing.getMinU() && u[0] <= flowing.getMaxU() && v[0] >= flowing.getMinV() && v[0] <= flowing.getMaxV() ? 1 : 0;
                if (merge && !cascade && kind == 0 && top - low < 0.001f && light[0] == light[1] && light[0] == light[2] && light[0] == light[3]) {
                    still[(by & 15) * 256 + bz * 16 + bx] = 1L << 63 | (long) (colour[0] & 0xFFFFFF) << 32 | (light[0] & 0xFF) << 16 | light[0] >> 16 & 0xFF | (long) Math.round(top * 63) << 56;
                    anyStill = true;
                    return;
                }
            } else if (wall) {
                bounds[0] = Math.min(x[0], x[2]);
                bounds[1] = Math.max(x[0], x[2]);
                bounds[2] = Math.min(z[0], z[2]);
                bounds[3] = Math.max(z[0], z[2]);
                bounds[4] = low;
                bounds[5] = top;
                if (Arrays.equals(bounds, side)) return;
                System.arraycopy(bounds, 0, side, 0, 6);
            }
            if (cascade) kind = 3;
            room(4 * BYTES);
            for (int i = 0; i < 4; i++) {
                float h = y[i] - foot;
                float px = x[i], pz = z[i];
                // The fluid renderer insets walls by 0.001. Close these seams only on the sheet.
                if (cascade && wall) {
                    px = Math.round(px);
                    pz = Math.round(pz);
                }
                // A pool corner under a falling column shares its exact height with the foot.
                if (h > 0.998f) h = 1;
                if (cascade && h < 0.002f) h = 0;
                float lift = !cascade && h > 0.02f && h < 1 ? Math.min(1, h * 1.1f) : 0;
                put(px + ox, h + by, pz + oz, colour[i], u[i], v[i], light[i], kind, lift);
            }
        }

        @Override public VertexConsumer vertex(float px, float py, float pz) { done(); x[n] = px; y[n] = py; z[n] = pz; colour[n] = -1; light[n] = 0xF000F0; n++; return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return color(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer color(int argb) { colour[n - 1] = argb; return this; }
        @Override public VertexConsumer texture(float a, float b) { u[n - 1] = a; v[n - 1] = b; return this; }
        @Override public VertexConsumer overlay(int a, int b) { return this; }
        @Override public VertexConsumer light(int a, int b) { light[n - 1] = a & 0xFFFF | b << 16; return this; }
        @Override public VertexConsumer normal(float a, float b, float c) { return this; }
        @Override public VertexConsumer lineWidth(float w) { return this; }
    }

    private static final Catch caught = new Catch();
    private static Sprite flowing;

    private static BlockState near(ChunkSection s, BlockPos.Mutable pos, int wx, int wy, int wz, int x, int y, int z) {
        return x >= 0 && x < 16 && y >= 0 && y < 16 && z >= 0 && z < 16 ? s.getBlockState(x, y, z) : world.getBlockState(pos.set(wx + x, wy + y, wz + z));
    }

    /** Nothing of it can be seen: water or stone on every side. */
    private static boolean closed(BlockState s) { return s.isOpaqueFullCube() || s.getFluidState().isStill() && wet(s); }

    private static void build(Patch p) {
        p.dirty = false;
        if (p.impacts != null) p.impacts.clear();
        var chunk = world.getChunk(p.x, p.z);
        ChunkSection s = chunk.getSection(chunk.sectionCoordToIndex(p.y));
        if (buf == null) buf = MemoryUtil.memAlloc(1 << 20);
        buf.clear();
        if (anyStill) Arrays.fill(still, 0);
        anyStill = false;
        BlockPos.Mutable pos = meshPosition;
        int wx = p.x * 16, wy = p.y * 16, wz = p.z * 16, lit = 0;
        own = true;
        try {
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState b = s.getBlockState(x, y, z);
                if (!wet(b)) continue;
                if (closed(near(s, pos, wx, wy, wz, x, y + 1, z)) && closed(near(s, pos, wx, wy, wz, x + 1, y, z)) && closed(near(s, pos, wx, wy, wz, x - 1, y, z))
                        && closed(near(s, pos, wx, wy, wz, x, y, z + 1)) && closed(near(s, pos, wx, wy, wz, x, y, z - 1)) && closed(near(s, pos, wx, wy, wz, x, y - 1, z))) continue;
                pos.set(wx + x, wy + y, wz + z);
                int from = buf.position();
                boolean was = anyStill;
                FluidState water = b.getFluidState();
                Cascade part = Cascade.classify(world, pos, water, probe);
                if (part == Cascade.FOOT && !p.far) {
                    if (p.impacts == null) p.impacts = new ArrayList<>();
                    Cascade.edges(world, pos, probe, p.impacts);
                }
                caught.begin(pos, p.far, part != Cascade.SURFACE);
                mc.getBlockRenderManager().renderFluid(pos, world, caught, b, water);
                caught.done();
                if ((buf.position() != from || anyStill != was || p.far) && (lit < 8 ? lit == 0 || x % 5 == 0 : false)) lightPositions[lit++] = BlockPos.asLong(wx + x, wy + y + 1, wz + z);
            }
        } catch (RuntimeException e) {
            pl.krs.visuals.KrsVisuals.LOGGER.warn("Water at {} {} {} could not be drawn", p.x, p.y, p.z, e);
        } finally { own = false; }
        if (p.lit.length != lit) p.lit = new long[lit];
        System.arraycopy(lightPositions, 0, p.lit, 0, lit);
        p.light = light(p);
        if (anyStill) merge(p);
        buf.flip();
        if (p.far) {
            if (p.flat == null || p.flat.length != buf.remaining()) p.flat = new byte[buf.remaining()];
            buf.get(p.flat);
            sheetOld = true;
        } else {
            p.close();
            p.corners = buf.remaining() / BYTES;
            if (p.corners > 0) p.mesh = RenderSystem.getDevice().createBuffer(() -> "KRS water", GpuBuffer.USAGE_VERTEX, buf);
            if (p.flat != null) { p.flat = null; sheetOld = true; }
        }
    }

    /** Still water of one height, colour and light becomes as few rectangles as possible. */
    private static void merge(Patch p) {
        float ox = p.x * 16 - origin.getX(), oz = p.z * 16 - origin.getZ();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            long k = still[y * 256 + z * 16 + x];
            if (k == 0) continue;
            int wide = 1, deep = 1;
            // no wider than the points of the biome picture, or its colours would jump when a section comes near
            while ((x + wide & 3) != 0 && still[y * 256 + z * 16 + x + wide] == k) wide++;
            grow:
            while ((z + deep & 3) != 0) {
                for (int i = 0; i < wide; i++) if (still[y * 256 + (z + deep) * 16 + x + i] != k) break grow;
                deep++;
            }
            for (int j = 0; j < deep; j++) Arrays.fill(still, y * 256 + (z + j) * 16 + x, y * 256 + (z + j) * 16 + x + wide, 0);
            int colour = (int) (k >> 32) & 0xFFFFFF, light = (int) (k >> 16 & 0xFF) | (int) (k & 0xFF) << 16;
            float high = p.y * 16 + y + (k >>> 56 & 63) / 63f;
            room(4 * BYTES);
            put(ox + x, high, oz + z, colour, 0, 0, light, 0, 1);
            put(ox + x, high, oz + z + deep, colour, 0, 0, light, 0, 1);
            put(ox + x + wide, high, oz + z + deep, colour, 0, 0, light, 0, 1);
            put(ox + x + wide, high, oz + z, colour, 0, 0, light, 0, 1);
        }
    }

    private static void releaseSheets() {
        for (Sheet sheet : sheets) sheet.mesh.close();
        sheets.clear();
        largestSheet = 0;
    }

    private static void uploadSheet(ByteBuffer page) {
        int count = page.remaining() / BYTES;
        var mesh = RenderSystem.getDevice().createBuffer(() -> "KRS far water", GpuBuffer.USAGE_VERTEX, page);
        sheets.add(new Sheet(mesh, count));
        largestSheet = Math.max(largestSheet, count);
    }

    private static void lay() {
        sheetOld = false;
        sheetWait = 12;
        releaseSheets();
        // A far patch is built in buf before a sheet can be requested.
        if (buf == null) return;
        buf.clear().limit(Math.min(buf.capacity(), FarSheets.MAX_BYTES));
        for (Patch p : patches.values()) {
            p.inSheet = p.flat != null;
            if (!p.inSheet) continue;
            FarSheets.append(buf, p.flat, Water::uploadSheet);
            p.close();
        }
        FarSheets.flush(buf, Water::uploadSheet);
    }

    // ------------------------------------------------------------------ drawing

    private static GpuBuffer[] ring;
    private static int frame;

    private static GpuBufferSlice uniform(Look l, Vec3d camera, float sx, float sy, float sz) {
        if (ring == null) {
            ring = new GpuBuffer[4];
            for (int i = 0; i < ring.length; i++) ring[i] = RenderSystem.getDevice().createBuffer(() -> "KRS water look", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM);
        }
        GpuBufferSlice to = ring[frame = (frame + 1) % ring.length].slice();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, UNIFORM)
                    .putVec4(sx, sy, sz, l.time)
                    .putVec4(Math.floorMod(origin.getX(), 512), Math.floorMod(origin.getZ(), 512), l.waves, l.clear)
                    .putVec4(l.sun.x, l.sun.y, l.sun.z, l.sun.w)
                    .putVec4(l.rain, l.storm, l.reflections, l.rings ? 1 : 0)
                    .putVec4(l.bend, l.caustics ? 1 : 0, l.submerged ? 1 : 0, l.light)
                    .putVec4(SunMap.place(camera, mapPosition)).putVec4(Basin.place(camera, mapPosition)).putVec4(l.biomes ? 1 : 0, l.hurry, 0, 0);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(to, b.get());
        }
        return to;
    }

    /** After the solid blocks and the creatures, before glass. */
    public static void draw(Render3D.Ctx ctx, Look look) {
        if (!hiding && secondly != 0 && until - System.currentTimeMillis() < 800) { secondly = 0; redraw(patches.values()); }
        if (!hiding && (until == 0 || System.currentTimeMillis() > until)) { if (until != 0 || !patches.isEmpty()) leaveWorld(); return; }
        if (world == null || mc.world != world || !Swell.ready()) return;
        work(ctx.camera);
        if (patches.isEmpty()) return;

        view.set(RenderSystem.getModelViewMatrix()).mul(ctx.matrix());
        float sx = (float) (origin.getX() - ctx.camera.x), sy = (float) -ctx.camera.y, sz = (float) (origin.getZ() - ctx.camera.z);
        sight.set(clip.set(ScreenPass.projection()).mul(view));
        visible.clear();
        int most = largestSheet;
        for (Patch p : patches.values()) {
            if (p.mesh == null || p.inSheet) continue;
            float x = p.x * 16 - origin.getX() + sx, y = p.y * 16 + sy, z = p.z * 16 - origin.getZ() + sz;
            if (!sight.testAab(x, y - 0.2f, z, x + 16, y + 16.2f, z + 16)) continue;
            p.distance2 = distanceSquared(p, ctx.camera);
            visible.add(p);
            most = Math.max(most, p.corners);
        }
        if (visible.isEmpty() && sheets.isEmpty()) return;
        SceneCopy.update(true);
        // The reduced depth is sampled only by the full screen-space reflection path.
        boolean trace = look.light < 0.99f && look.reflections > 0.01f;
        if (trace) SceneCopy.shrink(1);
        Around.water(look.level);
        Around.ready(ctx.camera);
        SkyMirror.ready();
        boolean rings = look.rings && look.rain > 0.01f;
        if (rings) Ripples.update(look.rain);
        GpuBufferSlice around = Around.uniform(ctx.camera);
        Shades.update();
        SunMap.update(ctx.camera, look, around);
        Basin.update(ctx.camera, look, around, look.seconds);
        GpuBufferSlice water = uniform(look, ctx.camera, sx, sy, sz),
                transforms = Transforms.plain(view);
        var shape = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        GpuBuffer index = shape.getIndexBuffer(most / 4 * 6);
        var target = mc.getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS water",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(Pipeline.PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("Water", water);
            SceneCopy.bind(pass, true);
            if (trace) SceneCopy.bindSmall(pass, 1);
            else SceneCopy.bindFullDepth(pass, "SmallDepth");
            Around.bind(pass, around);
            Swell.bind(pass);
            if (rings) Ripples.bind(pass);
            else Swell.bindStill(pass);
            SunMap.bind(pass);
            Basin.bind(pass);
            pass.setIndexBuffer(index, shape.getIndexType());
            corners = 0;
            // the nearest first, so that hidden water costs nothing
            visible.sort(NEAREST);
            for (Patch p : visible) {
                pass.setVertexBuffer(0, p.mesh);
                pass.drawIndexed(0, 0, p.corners / 4 * 6, 1);
                corners += p.corners;
            }
            for (int i = 0; i < sheets.size(); i++) {
                Sheet sheet = sheets.get(i);
                pass.setVertexBuffer(0, sheet.mesh);
                pass.drawIndexed(0, 0, sheet.corners / 4 * 6, 1);
                corners += sheet.corners;
            }
        }
    }

    /** New and changed sections, the nearest first, as many as fit into a moment. */
    private static void work(Vec3d camera) {
        if (needsRebuild) rebuild(camera);
        if (sheetWait > 0) sheetWait--;
        if (sheetOld && sheetWait == 0) lay();
    }

    private static void rebuild(Vec3d camera) {
        needsRebuild = false;
        for (Patch p : patches.values()) {
            if (!p.dirty) continue;
            p.distance2 = distanceSquared(p, camera);
            dirty.add(p);
        }
        if (!dirty.isEmpty()) {
            flowing = flowing();
            dirty.sort(NEAREST);
            long end = System.nanoTime() + (dirty.size() > 60 ? 3_000_000L : 1_500_000L);
            for (int i = 0; i < dirty.size(); i++) {
                Patch p = dirty.get(i);
                build(p);
                if (p.redraw) {
                    p.redraw = false;
                    rebuilt.add(p);
                }
                if (i + 1 < dirty.size() && System.nanoTime() > end) {
                    needsRebuild = true;
                    break;
                }
            }
        }
        if (!rebuilt.isEmpty()) redraw(rebuilt);
        dirty.clear();
        rebuilt.clear();
    }

    private static Sprite flowing() {
        return mc.getAtlasManager().getSprite(new net.minecraft.client.util.SpriteIdentifier(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE, Identifier.ofVanilla("block/water_flow")));
    }

    /** For measuring. */
    public static String size() {
        int full = 0;
        for (Patch p : patches.values()) if (p.mesh != null) full++;
        return patches.size() + " sections with water, " + full + " near, " + corners / 4 + " faces";
    }
}
