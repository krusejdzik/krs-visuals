package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import pl.krs.visuals.effect.GreyWorld;
import pl.krs.visuals.effect.LiveEdit;
import pl.krs.visuals.effect.LivingWater;
import pl.krs.visuals.effect.MotionBlur;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/**
 * Effects over the finished picture of the world. They run before the hand and the screen elements are drawn, so those stay as they are.
 * Every shader gets a copy of the colour and the depth itself and replaces the whole picture.
 */
public final class ScreenPass {
    private static GpuBuffer triangle;

    private ScreenPass() {}

    /** What the camera saw in one frame. */
    public record View(Matrix4d screen, Vec3d camera, long at) {
        public Matrix4f toSpace() { return new Matrix4f(new Matrix4d(screen).invert()); }
    }

    public static void afterWorld(Matrix4fc rotation, Matrix4fc projection, Vec3d camera) {
        if (MinecraftClient.getInstance().player == null) return;
        View view = new View(new Matrix4d(projection).mul(new Matrix4d(rotation)), camera, System.nanoTime());
        LivingWater.under(view);
        GreyWorld.draw(view);
        MotionBlur.draw(view);
        LiveEdit.draw(view);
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
    static GpuBuffer triangle() {
        if (triangle == null) {
            var buf = BufferUtils.createByteBuffer(36);
            for (float v : new float[]{-1, -1, 0, 3, -1, 0, -1, 3, 0}) buf.putFloat(v);
            triangle = RenderSystem.getDevice().createBuffer(() -> "KRS screen", GpuBuffer.USAGE_VERTEX, buf.flip());
        }
        return triangle;
    }

    /** The meaning of the parameters is described in each shader; the names are those of the standard transform block. */
    public static void draw(RenderPipeline pipeline, Matrix4fc modelView, Vector4f color, Vector3f offset, Matrix4fc texture) {
        SceneCopy.update(true, false);
        var uniforms = RenderSystem.getDynamicUniforms().write(modelView, color, offset, texture);
        var target = MinecraftClient.getInstance().getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS screen effect",
                target.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            SceneCopy.bindColor(pass);
            // the depth is not part of this pass, so it can be read as it is, without a copy
            pass.bindTexture("SceneDepth", target.getDepthAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setVertexBuffer(0, triangle());
            pass.draw(0, 3);
        }
    }
}
