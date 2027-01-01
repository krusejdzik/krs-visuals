package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Wet ground around the camera: flat tops under the open sky, shaped and lit by shaders/core/puddle. */
public final class Puddles {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/puddle");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/puddle"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Around", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneColor")
            .withSampler("SceneDepth")
            .withSampler("SmallDepth")
            .withSampler("Cells").withSampler("Kinds").withSampler("Blocks").withSampler("Light").withSampler("Sky")
            .withSampler("Noise")
            .withSampler("Soaked")
            .withSampler("Ripples")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final RenderPipeline JOIN = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/puddle_join"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/puddle_join"))
            .withSampler("Small")
            .withSampler("SmallDepth")
            .withSampler("SceneDepth")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static final int NONE = GroundMap.NONE;
    private static final int[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}};

    private GpuBuffer mesh;
    private int vertices;
    private BlockPos origin = BlockPos.ORIGIN;

    public void clear() {
        if (mesh != null) mesh.close();
        mesh = null;
        vertices = 0;
    }

    /** Lays the wet surface over the flat, rained-on block tops again: after a few blocks of the way or when the ground has changed. */
    public void rebuild(ClientWorld world, Vec3d camera, int range) {
        clear();
        int cx = MathHelper.floor(camera.x), cy = MathHelper.floor(camera.y), cz = MathHelper.floor(camera.z);
        int size = range * 2 + 3; // one extra column on each side, so edges know their neighbours
        int[] top = new int[size * size];
        GroundMap map = GroundMap.of(world);
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++)
        {
            int wx = cx - range - 1 + x, wz = cz - range - 1 + z, y = map.top(world, wx, wz);
            top[z * size + x] = y == NONE || Math.abs((y >> 4) - cy) > 24 || Bridges.WORLD.precipitation(map.kind(world, wx, wz)) != Biome.Precipitation.RAIN ? NONE : y;
        }
        origin = new BlockPos(cx, cy, cz);

        int[] shore = new int[4];
        ByteBuffer buf = MemoryUtil.memAlloc(range * 2 * range * 2 * 6 * 16 + (range * 4 + 1) * 6 * 16);
        try {
            for (int z = 1; z < size - 1; z++) for (int x = 1; x < size - 1; x++) {
                int y = top[z * size + x];
                if (y == NONE) continue;
                for (int k = 0; k < 4; k++) {
                    int dx = k & 1, dz = k >> 1;
                    boolean flat = true;
                    for (int n = 0; n < 4; n++) flat &= top[(z + dz - (n >> 1)) * size + x + dx - (n & 1)] == y;
                    shore[k] = flat ? 255 : 0;
                }
                byte thirst = (byte) thirst(map.state(world, cx - range - 1 + x, cz - range - 1 + z));
                for (int[] c : CORNERS)
                    buf.putFloat(x - range - 1 + c[0]).putFloat(y / 16f - cy).putFloat(z - range - 1 + c[1])
                            .put(thirst).put((byte) 255).put((byte) 255).put((byte) shore[c[1] * 2 + c[0]]);
                vertices += 6;
            }
            if (vertices > 0) mesh = RenderSystem.getDevice().createBuffer(() -> "KRS puddles", GpuBuffer.USAGE_VERTEX, buf.flip());
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    /** Sand lets the water through at once, on stone it stays. */
    private static int thirst(BlockState s) {
        if (s.isIn(BlockTags.SAND) || s.isIn(BlockTags.WOOL)) return 255;
        if (s.isOf(net.minecraft.block.Blocks.GRAVEL) || s.isIn(BlockTags.LOGS)) return 150;
        return s.isIn(BlockTags.DIRT) ? 70 : 0;
    }

    /** Wraps far away from the middle of the world, so the puddles do not change shape when someone walks through 0. */
    private static int far(int v) { return Math.floorMod(v + 16384, 32768) - 16384; }

    public void draw(Render3D.Ctx ctx, float wet, float rain, float time, float amount, float reflections, boolean ripples, int range, boolean half) {
        if (mesh == null || wet <= 0.01f) return;
        if (!half) SceneCopy.update(true);
        GroundMap.paint(MinecraftClient.getInstance().world);
        SceneCopy.shrink(1);
        Around.ready(ctx.camera);
        SkyMirror.ready();
        var around = Around.uniform(ctx.camera);
        boolean rings = ripples && rain > 0.01f;
        if (rings) Ripples.update(rain);
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, new Vector4f(far(origin.getX()), far(origin.getZ()), time, rain));
        extra.setColumn(2, new Vector4f(Math.floorMod(origin.getX() + 512, 1024), Math.floorMod(origin.getZ() + 512, 1024), 0, 0));
        extra.setColumn(1, new Vector4f(amount, reflections, rings ? 1 : 0, range));
        var uniforms = Transforms.world(ctx.matrix(),
                new Vector4f(1, 1, 1, wet),
                new Vector3f((float) (origin.getX() - ctx.camera.x), (float) (origin.getY() - ctx.camera.y), (float) (origin.getZ() - ctx.camera.z)), extra);
        var screen = MinecraftClient.getInstance().getFramebuffer();
        var target = half ? SceneCopy.shrink(0) : screen;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS puddles",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            if (half) SceneCopy.bindScene(pass, screen, true);
            else SceneCopy.bind(pass, true);
            SceneCopy.bindSmall(pass, 1);
            Around.bind(pass, around);
            Noise.bind(pass);
            GroundMap.bind(pass);
            if (rings) Ripples.bind(pass);
            else pass.bindTexture("Ripples", Noise.picture().getGlTextureView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setVertexBuffer(0, mesh);
            pass.draw(0, vertices);
        }
        if (!half) return;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS puddles join", screen.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(JOIN);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Small", target.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            SceneCopy.bindSmall(pass, 0);
            SceneCopy.bindScene(pass, screen, false);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }
}
