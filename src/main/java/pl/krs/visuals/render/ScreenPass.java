package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/**
 * Effects over the finished picture of the world. They run before the hand and the screen elements are drawn, so those stay as they are.
 * Every shader reads the preceding colour and the original depth and replaces the entire picture.
 */
public final class ScreenPass {
    private static GpuBuffer triangle;
    static long frameStart;
    static final Matrix4f projection = new Matrix4f();
    private static long trimmedAt;
    private static RenderPipeline pending;
    private static GpuBufferSlice pendingUniforms;

    public static void leaveWorld() {
        SceneCopy.trim(System.nanoTime(), true);
        Ripples.trim(0, true);
        RainMap.clear();
        Bridges.WATER.leaveWorld();
        Around.forget();
    }

    /** Water and puddles can run far apart in the same frame on a slow GPU. */
    public static void beginWorld(Matrix4fc currentProjection) {
        projection.set(currentProjection);
        frameStart = System.nanoTime();
        Bridges.PREFERENCES.frame(frameStart);
        Bridges.METRICS.frame(frameStart);
        if (frameStart - trimmedAt > 2_000_000_000L) {
            SceneCopy.trim(frameStart, false);
            Ripples.trim(frameStart, false);
            Around.trim(frameStart);
            trimmedAt = frameStart;
        }
    }

    private ScreenPass() {}

    public static long frameTime() { return frameStart; }
    public static Matrix4fc projection() { return projection; }

    /** All passes for one view share a lazy inverse. Motion blur can keep the view across frames. */
    public static final class View {
        private final Matrix4d screen;
        private final Vec3d camera;
        private final long at;
        private Matrix4d inverse;
        private Matrix4f space;

        /** Takes ownership of this frame's projection times rotation. */
        public View(Matrix4d screen, Vec3d camera, long at) {
            this.screen = screen;
            this.camera = camera;
            this.at = at;
        }

        public Matrix4dc screen() { return screen; }
        public Vec3d camera() { return camera; }
        public long at() { return at; }

        public Matrix4dc inverse() {
            if (inverse == null) inverse = new Matrix4d(screen).invert();
            return inverse;
        }

        public Matrix4fc toSpace() {
            if (space == null) space = new Matrix4f(inverse());
            return space;
        }
    }

    public static void afterWorld(Matrix4fc rotation, Matrix4fc projection, Vec3d camera) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        boolean wet = Bridges.WATER.underwater();
        if (!wet && !Bridges.WORLD.greyscale() && !Bridges.SCREEN.motionBlur() && !Bridges.EFFECTS.liveEdit()) return;
        View view = new View(new Matrix4d(projection).mul(new Matrix4d(rotation)), camera, System.nanoTime());
        try {
            if (wet) Bridges.WATER.drawUnderwater(view);
            Bridges.WORLD.drawGreyscale(view);
            Bridges.SCREEN.drawMotionBlur(view);
            Bridges.EFFECTS.drawEdit(view);
            if (pending != null) {
                // One unpaired effect needs the original colour copied exactly once.
                var screen = mc.getFramebuffer();
                SceneCopy.update(true, false);
                pass(pending, pendingUniforms, SceneCopy.scratch(screen), screen.getColorAttachmentView());
            }
        } finally {
            pending = null;
            pendingUniforms = null;
        }
    }

    public static RenderPipeline pipeline(String name) { return pipeline(name, "screen"); }

    public static RenderPipeline pipeline(String name, String vertex) {
        return RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/" + vertex))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + name))
                .withSampler("SceneColor")
                .withSampler("SceneDepth")
                .withoutBlend()
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
                .build();
    }

    /** One triangle over the whole picture, for core/screen.vsh. */
    public static GpuBuffer triangle() {
        if (triangle == null) {
            var buf = BufferUtils.createByteBuffer(36);
            for (float v : new float[]{-1, -1, 0, 3, -1, 0, -1, 3, 0}) buf.putFloat(v);
            triangle = RenderSystem.getDevice().createBuffer(() -> "KRS screen", GpuBuffer.USAGE_VERTEX, buf.flip());
        }
        return triangle;
    }

    /** The meaning of the parameters is described in each shader; the names are those of the standard transform block. */
    public static void draw(RenderPipeline pipeline, Matrix4fc modelView, Vector4f color, Vector3f offset, Matrix4fc texture) {
        var uniforms = RenderSystem.getDynamicUniforms().write(modelView, color, offset, texture);
        if (pending == null) {
            pending = pipeline;
            pendingUniforms = uniforms;
            return;
        }
        // A pair can write directly into each other's input, with no full-resolution blits.
        var target = MinecraftClient.getInstance().getFramebuffer();
        var main = target.getColorAttachmentView();
        var other = SceneCopy.scratch(target);
        pass(pending, pendingUniforms, main, other);
        pass(pipeline, uniforms, other, main);
        pending = null;
        pendingUniforms = null;
    }

    private static void pass(RenderPipeline pipeline, GpuBufferSlice uniforms, GpuTextureView source, GpuTextureView dest) {
        var target = MinecraftClient.getInstance().getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS screen effect",
                dest, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.bindTexture("SceneColor", source, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            // the depth is not part of this pass, so it can be read as it is, without a copy
            pass.bindTexture("SceneDepth", target.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setVertexBuffer(0, triangle());
            pass.draw(0, 3);
        }
    }
}
