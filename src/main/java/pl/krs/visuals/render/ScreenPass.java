package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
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

import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * Effects over the finished picture of the world. They run before the hand and the screen elements are drawn, so those stay as they are.
 * Every shader reads the preceding colour and the original depth and replaces the entire picture.
 */
public final class ScreenPass {
    /** The sampler of what is in {@link ScreenTarget#SHADOWS}. */
    public static final String SHADOW_MAP = "ShadowMap";
    /** The sampler of what is in {@link ScreenTarget#CASTS}. */
    public static final String CAST_MAP = "CastMap";
    private static GpuBuffer triangle;
    static long frameStart;
    static final Matrix4f projection = new Matrix4f();
    private static long trimmedAt;
    private static RenderPipeline pending;
    private static GpuBufferSlice pendingUniforms;

    public static void leaveWorld() {
        SceneCopy.trim(System.nanoTime(), true);
        Ripples.trim(0, true);
        Creatures.trim(0, true);
        RainMap.clear();
        Bridges.WATER.leaveWorld();
        Around.forget();
        BlockMap.trim(0, true);
    }

    /** Water and puddles can run far apart in the same frame on a slow GPU. */
    public static void beginWorld(Matrix4fc currentProjection) {
        projection.set(currentProjection);
        Creatures.begin();
        frameStart = System.nanoTime();
        Bridges.PREFERENCES.frame(frameStart);
        Bridges.METRICS.frame(frameStart);
        if (frameStart - trimmedAt > 2_000_000_000L) {
            SceneCopy.trim(frameStart, false);
            Ripples.trim(frameStart, false);
            Creatures.trim(frameStart, false);
            Around.trim(frameStart);
            BlockMap.trim(frameStart, false);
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
        Creatures.end();
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        // finding out where the camera is costs a few lookups of blocks, so each answer is used for the whole frame
        boolean wet = Bridges.WATER.underwater(), light = !wet && Bridges.WORLD.livingLight();
        if (!wet && !light && !Bridges.WORLD.greyscale() && !Bridges.SCREEN.motionBlur() && !Bridges.EFFECTS.liveEdit()) return;
        View view = new View(new Matrix4d(projection).mul(new Matrix4d(rotation)), camera, System.nanoTime());
        try {
            if (wet) Bridges.WATER.drawUnderwater(view);
            // it belongs to the world, so it comes before everything that changes the picture as a whole
            if (light) Bridges.WORLD.drawLivingLight(view);
            Bridges.WORLD.drawGreyscale(view);
            Bridges.SCREEN.drawMotionBlur(view);
            Bridges.EFFECTS.drawEdit(view);
            finish();
        } finally {
            forget();
            Creatures.forget();
        }
    }

    /** For passes outside the world: an unpaired one is finished here, and nothing waits for the next frame, even after a failure. */
    public static void run(View view, Consumer<View> passes) {
        try {
            passes.accept(view);
            finish();
        } finally {
            forget();
            Creatures.forget();
        }
    }

    private static void finish() {
        if (pending == null) return;
        // One unpaired effect needs the original colour copied exactly once.
        var screen = MinecraftClient.getInstance().getFramebuffer();
        SceneCopy.update(true, false);
        pass(pending, pendingUniforms, SceneCopy.scratch(screen), screen.getColorAttachmentView());
    }

    private static void forget() {
        pending = null;
        pendingUniforms = null;
    }

    public static RenderPipeline pipeline(String name) { return pipeline(name, "screen"); }

    public static RenderPipeline pipeline(String name, String vertex) { return builder(name, vertex).build(); }

    /** For a shader that has to know how much of a place the fog of the game already covers. */
    public static RenderPipeline foggy(String name, String vertex) { return builder(name, vertex).withUniform("Fog", UniformType.UNIFORM_BUFFER).build(); }

    /** The same shader with a part of it switched on, which reads the map of shadows; among = and the one of {@link Creatures}. */
    public static RenderPipeline foggy(String name, String vertex, boolean among, String part) {
        var b = builder(name, vertex).withLocation(Identifier.of("krsvisuals", "pipeline/" + name + "_" + part.toLowerCase(Locale.ROOT) + (among ? "_among" : "")))
                .withUniform("Fog", UniformType.UNIFORM_BUFFER).withShaderDefine(part).withSampler(SHADOW_MAP);
        if (among) b.withShaderDefine("CREATURES").withSampler(CAST_MAP);
        return b.build();
    }

    /** For a small picture made from the depth and the {@link BlockMap}. */
    public static RenderPipeline mapping(String name, String vertex, String... parts) {
        var b = plain(name, vertex).withLocation(Identifier.of("krsvisuals", "pipeline/" + name + "_map")).withSampler(BlockMap.CELLS).withSampler(BlockMap.SHAPES);
        for (String part : parts) b.withShaderDefine(part);
        return b.build();
    }

    /** For the boxes of {@link Creatures}, one instance for each of them. They are marked where they are seen, the nearest in front; their shadows are laid over each other, and the light goes through none of them. */
    public static RenderPipeline boxes(String name, String vertex, String kind, boolean shadows, String... parts) {
        var b = plain(name, vertex).withLocation(Identifier.of("krsvisuals", "pipeline/" + name + "_" + kind.toLowerCase(Locale.ROOT))).withShaderDefine(kind)
                .withUniform(Creatures.BLOCK, UniformType.UNIFORM_BUFFER).withCull(true);
        if (shadows) b.withSampler(Creatures.MAP).withSampler(BlockMap.CELLS).withBlend(new BlendFunction(SourceFactor.ZERO, DestFactor.SRC_COLOR, SourceFactor.ZERO, DestFactor.SRC_ALPHA));
        else b.withDepthTestFunction(DepthTestFunction.LESS_DEPTH_TEST).withDepthWrite(true);
        for (String part : parts) b.withShaderDefine(part);
        return b.build();
    }

    private static RenderPipeline.Builder builder(String name, String vertex) { return plain(name, vertex).withSampler("SceneColor"); }

    private static RenderPipeline.Builder plain(String name, String vertex) {
        return RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/" + vertex))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + name))
                .withSampler("SceneDepth")
                .withoutBlend()
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES);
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

    /** The last pixels of a screen whose size is not a multiple get one of their own. */
    public static int mapped(int size, int every) { return (size + every - 1) / every; }

    /** Draws one pixel for every so many of the screen, now, for a later pass of the same frame. */
    public static void map(RenderPipeline pipeline, ScreenTarget to, int everyX, int everyY, Matrix4fc modelView, Vector4f color, Vector3f offset, Matrix4fc texture) {
        var screen = MinecraftClient.getInstance().getFramebuffer();
        var small = to.use(mapped(screen.textureWidth, everyX), mapped(screen.textureHeight, everyY), frameStart);
        pass(pipeline, RenderSystem.getDynamicUniforms().write(modelView, color, offset, texture), null, small.getColorAttachmentView());
    }

    /** In a frame with {@link Creatures}, besides {@link #map}: first where they are seen, then their shadows. */
    public static void creatures(RenderPipeline mark, RenderPipeline cast, int everyX, int everyY, Matrix4fc modelView, Vector4f color, Vector3f offset, Matrix4fc texture) {
        var screen = MinecraftClient.getInstance().getFramebuffer();
        int width = mapped(screen.textureWidth, everyX), height = mapped(screen.textureHeight, everyY);
        var uniforms = RenderSystem.getDynamicUniforms().write(modelView, color, offset, texture);
        Creatures.mark(mark, width, height, uniforms);
        Creatures.cast(cast, width, height, uniforms);
    }

    private static void pass(RenderPipeline pipeline, GpuBufferSlice uniforms, GpuTextureView source, GpuTextureView dest) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS screen effect",
                dest, OptionalInt.empty())) {
            fill(pass, pipeline, uniforms, source);
        }
    }

    private static void fill(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniforms, GpuTextureView source) {
        var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", uniforms);
        if (source != null) pass.bindTexture("SceneColor", source, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
        // the depth is not part of this pass, so it can be read as it is, without a copy
        pass.bindTexture("SceneDepth", MinecraftClient.getInstance().getFramebuffer().getDepthAttachmentView(), nearest);
        if (pipeline.getSamplers().contains(SHADOW_MAP)) pass.bindTexture(SHADOW_MAP, ScreenTarget.SHADOWS.current().getColorAttachmentView(), nearest);
        if (pipeline.getSamplers().contains(CAST_MAP)) pass.bindTexture(CAST_MAP, ScreenTarget.CASTS.current().getColorAttachmentView(), nearest);
        if (pipeline.getSamplers().contains(BlockMap.CELLS)) BlockMap.bind(pass, pipeline.getSamplers().contains(BlockMap.SHAPES));
        pass.setVertexBuffer(0, triangle());
        pass.draw(0, 3);
    }
}
