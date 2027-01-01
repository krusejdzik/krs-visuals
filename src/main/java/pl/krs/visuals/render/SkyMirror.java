package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/**
 * The sky above the head in a small picture, painted by the same shaders as the one on the screen: water shows the sky also where the camera
 * does not look. Seen straight up with a wide view, see shaders/include/around. Painted only while somebody asks for it.
 */
public final class SkyMirror {
    private static final int SIZE = 512, EVERY = 3;
    private static Framebuffer picture;
    private static long wantedAt;
    private static int turn;
    private static boolean due;

    private SkyMirror() {}

    static void release() {
        if (picture != null) picture.delete();
        picture = null;
        due = false;
        wantedAt = 0;
    }

    /** Has to be asked for in every frame it is used in. */
    static void want() { wantedAt = System.nanoTime(); }

    /** The plain sky of the game; the living one is painted over it when it is on. */
    public static void begin() {
        due = System.nanoTime() - wantedAt < 500_000_000L && (picture == null || turn++ % EVERY == 0);
        if (!due) return;
        if (picture == null) picture = new SimpleFramebuffer("KRS sky mirror", SIZE, SIZE, false);
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(picture.getColorAttachment(), Bridges.WORLD.skyBase());
    }

    public static boolean due() { return due; }
    public static Framebuffer picture() { return picture; }

    static RenderPipeline pipeline(String fragment) {
        return RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/mirror_" + fragment))
                .withVertexShader(Identifier.of("krsvisuals", "core/sky_mirror"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + fragment))
                .withSampler("Noise")
                .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
                .build();
    }

    static void paint(RenderPipeline pipeline, GpuBufferSlice uniforms) {
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS sky mirror", picture.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Noise.bind(pass);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }

    /** Before the first picture is ready there is the plain sky. Call before the pass begins. */
    public static void ready() {
        want();
        if (picture != null) return;
        picture = new SimpleFramebuffer("KRS sky mirror", SIZE, SIZE, false);
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(picture.getColorAttachment(), Bridges.WORLD.skyBase());
    }

    static void bind(RenderPass pass) { pass.bindTexture("Sky", picture.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR)); }
}
