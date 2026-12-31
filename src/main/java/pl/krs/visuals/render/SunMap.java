package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/**
 * Which part of the water around the camera is in the sun and how deep its light gets there, found by walking through the known blocks ({@link Around}).
 * Without it rays and the net of light would shine through walls. One picture seen along the light, renewed every few frames; read by include/sun.glsl.
 */
final class SunMap {
    private static final int SIZE = 512, EVERY = 5;
    private static final double WIDE = 96, STEP = WIDE / SIZE;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/sun_map"))
            .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
            .withFragmentShader(Identifier.of("krsvisuals", "core/sun_map"))
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Around", UniformType.UNIFORM_BUFFER)
            .withSampler("Cells").withSampler("Kinds").withSampler("Blocks").withSampler("Light").withSampler("Sky")
            .withoutBlend().withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();
    private static Framebuffer picture;
    private static double x, y = Double.NaN, z;
    private static int turn;

    private SunMap() {}

    /** Call before the pass that reads it, after {@link Around#ready} and {@link SkyMirror#ready}. */
    static void update(Vec3d camera, Water.Look look, GpuBufferSlice around) {
        if (picture == null) { picture = new SimpleFramebuffer("KRS sun map", SIZE, SIZE, false); turn = 0; }
        boolean fresh = Double.isNaN(y) != Double.isNaN(look.level) || Math.abs(look.level - y) > 0.01 || Math.abs(camera.x - x) > 12 || Math.abs(camera.z - z) > 12;
        if (Double.isNaN(look.level)) { y = Double.NaN; return; }
        if (!fresh && turn++ % EVERY != 0) return;
        // in whole points, or the edges of shadows would crawl while walking
        x = Math.floor(camera.x / STEP) * STEP;
        z = Math.floor(camera.z / STEP) * STEP;
        y = look.level;
        Matrix4f more = new Matrix4f().zero();
        more.setColumn(0, place(camera));
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(), new Vector4f(look.sun), new Vector3f(), more);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS sun map", picture.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Around.bind(pass, around);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }

    static Vector4f place(Vec3d camera) {
        return Double.isNaN(y) ? new Vector4f() : new Vector4f((float) (x - camera.x), (float) (z - camera.z), (float) (y - camera.y), 1);
    }

    static boolean ready() { return picture != null; }

    static void bind(RenderPass pass) { pass.bindTexture("SunMap", picture.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST)); }
}
