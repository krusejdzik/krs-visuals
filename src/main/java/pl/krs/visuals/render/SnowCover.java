package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.effect.Rain;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** A thin layer of snow on everything the sky can see, with a hem over the edges (shaders/core/snow_cover). Blocks of the world stay as they are. */
public final class SnowCover {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/snow_cover");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/snow_cover"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("Noise")
            .withSampler("Soaked")
            .withSampler("Light")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withCull(true)
            .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final int NONE = GroundMap.NONE, BYTES = 16;
    private static final int[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}};
    /** Neighbour, and the two corners of the edge towards it, in the order that turns the face outwards: from inside it would show through the seams of the blocks. */
    private static final int[][] EDGES = {{1, 0, 1, 1, 1, 0}, {-1, 0, 0, 0, 0, 1}, {0, 1, 0, 1, 1, 1}, {0, -1, 1, 0, 0, 0}};
    private static final float HEM = 0.25f;

    private GpuBuffer mesh;
    private int vertices;
    private BlockPos origin = BlockPos.ORIGIN;

    public void clear() {
        if (mesh != null) mesh.close();
        mesh = null;
        vertices = 0;
    }

    /** Snow also lies on leaves, but not on water or where the game has put its own. */
    private static int top(GroundMap map, ClientWorld world, int x, int z) {
        BlockState state = map.state(world, x, z);
        if (state == null || state.isOf(Blocks.SNOW) || state.isOf(Blocks.SNOW_BLOCK) || state.isOf(Blocks.POWDER_SNOW)) return NONE;
        if (state.getBlock() instanceof LeavesBlock) return state.getFluidState().isEmpty() ? map.height(world, x, z) * 16 : NONE;
        int y = map.top(world, x, z);
        if (y != NONE || !(state.getBlock() instanceof FenceBlock || state.getBlock() instanceof WallBlock || state.getBlock() instanceof PaneBlock || state.getBlock() instanceof LanternBlock)) return y;
        // it lies around a post as well
        int foot = map.height(world, x, z) - 1;
        BlockPos under = new BlockPos(x, foot - 1, z);
        return world.getBlockState(under).isSideSolidFullSquare(world, under, Direction.UP) ? foot * 16 : NONE;
    }

    public void rebuild(ClientWorld world, Vec3d camera, int range) {
        clear();
        int cx = MathHelper.floor(camera.x), cy = MathHelper.floor(camera.y), cz = MathHelper.floor(camera.z), size = range * 2 + 3;
        int[] top = new int[size * size], high = new int[size * size];
        GroundMap map = GroundMap.of(world);
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
            int wx = cx - range - 1 + x, wz = cz - range - 1 + z, i = z * size + x, y = top(map, world, wx, wz);
            high[i] = y == NONE ? map.height(world, wx, wz) * 16 : y;
            if (y == NONE && map.state(world, wx, wz) != null && map.state(world, wx, wz).getBlock() instanceof StairsBlock) y = high[i];
            top[i] = y == NONE || Math.abs((y >> 4) - cy) > 40 || Rain.kind(map.kind(world, wx, wz)) != Biome.Precipitation.SNOW ? NONE : y;
        }
        origin = new BlockPos(cx, cy, cz);
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int[] shade = new int[4];
        // light above every column; corners take the mean of the four around them, as the game does it
        byte[] lamps = new byte[size * size], skies = new byte[size * size];
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
            int i = z * size + x;
            pos.set(cx + x - range - 1, high[i] + 15 >> 4, cz + z - range - 1);
            lamps[i] = (byte) world.getLightLevel(LightType.BLOCK, pos);
            skies[i] = (byte) world.getLightLevel(LightType.SKY, pos);
        }
        byte[] lamp = new byte[4], sky = new byte[4];
        int far = range * range;
        ByteBuffer buf = MemoryUtil.memAlloc(range * range * 4 * 6 * BYTES * 3 + 4096);
        try {
            for (int z = 1; z < size - 1; z++) for (int x = 1; x < size - 1; x++) {
                int i = z * size + x, y = top[i], ox = x - range - 1, oz = z - range - 1;
                if (y == NONE || ox * ox + oz * oz > far || buf.remaining() < 20 * 6 * BYTES) continue;
                for (int k = 0; k < 4; k++) {
                    // walls beside a corner take away some of the sky
                    int dx = (k & 1) * 2 - 1, dz = (k >> 1) * 2 - 1, walls = 0;
                    if (high[i + dx] > y + 4) walls++;
                    if (high[i + dz * size] > y + 4) walls++;
                    if (walls == 2 || high[i + dx + dz * size] > y + 4) walls++;
                    shade[k] = 255 - walls * 62;
                    int l = 0, s = 0, n = 0;
                    for (int h = 0; h < 4; h++) { int q = i + (h & 1) * dx + (h >> 1) * dz * size; if (Math.abs(high[q] - y) < 24) { l += lamps[q]; s += skies[q]; n++; } }
                    lamp[k] = (byte) (l * 17 / n);
                    sky[k] = (byte) (s * 17 / n);
                }
                float py = y / 16f - cy;
                BlockState state = map.state(world, cx + ox, cz + oz);
                if (state.getBlock() instanceof StairsBlock && map.top(world, cx + ox, cz + oz) == NONE) {
                    stairs(buf, state.getCollisionShape(world, pos.set(cx + ox, (y >> 4) - 1, cz + oz)), high, i, size, y - 16, cy, ox, oz, lamp, sky);
                    continue;
                }
                for (int[] c : CORNERS) { int k = c[1] * 2 + c[0]; put(buf, ox + c[0], py, oz + c[1], lamp[k], sky[k], shade[k], 255); }
                for (int[] e : EDGES) {
                    int next = high[i + e[0] + e[1] * size];
                    if (next >= y) continue;
                    float hem = Math.min(HEM, (y - next) / 16f), out = 0.003f;
                    int a = e[3] * 2 + e[2], b = e[5] * 2 + e[4];
                    hem(buf, e, ox + e[2] + e[0] * out, oz + e[3] + e[1] * out, ox + e[4] + e[0] * out, oz + e[5] + e[1] * out, py, hem, lamp[a], sky[a], lamp[b], sky[b]);
                }
            }
            vertices = buf.position() / BYTES;
            if (vertices > 0) mesh = RenderSystem.getDevice().createBuffer(() -> "KRS snow cover", GpuBuffer.USAGE_VERTEX, buf.flip());
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /** Snow hanging over the edge from a to b. */
    private static void hem(ByteBuffer buf, int[] e, float ax, float az, float bx, float bz, float py, float hem, byte lampA, byte skyA, byte lampB, byte skyB) {
        int face = e[0] != 0 ? 165 : 210, low = Math.round(127 * (1 - hem / HEM));
        put(buf, ax, py, az, lampA, skyA, face, 127);
        put(buf, ax, py - hem, az, lampA, skyA, face, low);
        put(buf, bx, py - hem, bz, lampB, skyB, face, low);
        put(buf, ax, py, az, lampA, skyA, face, 127);
        put(buf, bx, py - hem, bz, lampB, skyB, face, low);
        put(buf, bx, py, bz, lampB, skyB, face, 127);
    }

    /** Stairs, most often roofs: four quarters of the block, each with its own height. */
    private static void stairs(ByteBuffer buf, VoxelShape shape, int[] high, int i, int size, int floor, int cy, int ox, int oz, byte[] lamp, byte[] sky) {
        int[] h = new int[4];
        for (int q = 0; q < 4; q++) h[q] = floor + (int) Math.round(shape.getEndingCoord(Direction.Axis.Y, 0.25 + 0.5 * (q >> 1), 0.25 + 0.5 * (q & 1)) * 16);
        for (int q = 0; q < 4; q++) {
            int qx = q & 1, qz = q >> 1;
            float x = ox + qx * 0.5f, z = oz + qz * 0.5f, py = h[q] / 16f - cy;
            for (int[] c : CORNERS) {
                // darker where the next step rises
                boolean wall = c[0] != qx && h[q ^ 1] > h[q] || c[1] != qz && h[q ^ 2] > h[q];
                put(buf, x + c[0] * 0.5f, py, z + c[1] * 0.5f, lamp[q], sky[q], wall ? 193 : 255, 255);
            }
            for (int[] e : EDGES) {
                boolean inside = e[0] != 0 ? qx == 0 == e[0] > 0 : qz == 0 == e[1] > 0;
                int next = inside ? h[e[0] != 0 ? q ^ 1 : q ^ 2] : high[i + e[0] + e[1] * size];
                if (next >= h[q]) continue;
                float out = 0.003f;
                hem(buf, e, x + e[2] * 0.5f + e[0] * out, z + e[3] * 0.5f + e[1] * out, x + e[4] * 0.5f + e[0] * out, z + e[5] * 0.5f + e[1] * out, py,
                        Math.min(HEM, (h[q] - next) / 16f), lamp[q], sky[q], lamp[q], sky[q]);
            }
        }
    }

    private static void put(ByteBuffer buf, float x, float y, float z, byte lamp, byte sky, int shade, int edge) {
        buf.putFloat(x).putFloat(y).putFloat(z).put(lamp).put(sky).put((byte) shade).put((byte) edge);
    }

    public void draw(Render3D.Ctx ctx, float amount, float sparkles, int range, Vector3f sun) {
        if (mesh == null || amount <= 0.01f) return;
        Noise.picture();
        GroundMap.paint(MinecraftClient.getInstance().world);
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, new Vector4f(Math.floorMod(origin.getX(), 256), Math.floorMod(origin.getY(), 256), Math.floorMod(origin.getZ(), 256), 0));
        extra.setColumn(1, new Vector4f(sun, 0));
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(ctx.matrix()),
                new Vector4f(ctx.daylight, amount, sparkles, range),
                new Vector3f((float) (origin.getX() - ctx.camera.x), (float) (origin.getY() - ctx.camera.y), (float) (origin.getZ() - ctx.camera.z)), extra);
        var mc = MinecraftClient.getInstance();
        var target = mc.getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS snow cover",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            GroundMap.bind(pass);
            pass.bindTexture("Light", mc.gameRenderer.getLightmapTextureManager().getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.setVertexBuffer(0, mesh);
            pass.draw(0, vertices);
        }
    }
}
