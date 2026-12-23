package pl.krs.visuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Random;

/** Drifting layer of mist close to the ground. It only ever covers the scene, see shaders/core/mist. */
public final class GroundMist {
    private static final Identifier SHADER = Identifier.of("krsvisuals", "core/mist");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
            .withLocation(Identifier.of("krsvisuals", "pipeline/mist"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("SceneDepth")
            .withSampler("Noise")
            .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES)
            .build();

    private static NativeImageBackedTexture noise;

    private GroundMist() {}

    /** Random values the shader would otherwise compute again for every pixel. */
    private static NativeImageBackedTexture noise() {
        if (noise != null) return noise;
        int n = 256;
        byte[] v = new byte[n * n];
        new Random(11).nextBytes(v);
        noise = new NativeImageBackedTexture("krsvisuals mist noise", n, n, false);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++)
            noise.getImage().setColorArgb(x, y, 0xFF000000 | (v[y * n + x] & 255) << 16 | (v[(y + 239 & 255) * n + (x + 37 & 255)] & 255) << 8);
        noise.upload();
        return noise;
    }

    public static void draw(Render3D.Ctx ctx, Vector3f color, float strength, float ground, float height, float time) {
        noise();
        SceneCopy.update(false);
        Matrix4f extra = new Matrix4f().zero();
        extra.setColumn(0, new Vector4f((float) (ctx.camera.x - Math.floor((ctx.camera.x + 16384) / 32768) * 32768),
                (float) (ctx.camera.z - Math.floor((ctx.camera.z + 16384) / 32768) * 32768), (float) ctx.camera.y - ground, time));
        extra.setColumn(1, new Vector4f(height, 0, 0, 0));
        var uniforms = RenderSystem.getDynamicUniforms().write(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(ctx.matrix()),
                new Vector4f(color, strength), new Vector3f(), extra);
        var target = MinecraftClient.getInstance().getFramebuffer();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS ground mist",
                target.getColorAttachmentView(), OptionalInt.empty(), target.getDepthAttachmentView(), OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            SceneCopy.bind(pass, false);
            pass.bindTexture("Noise", noise().getGlTextureView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR));
            pass.setVertexBuffer(0, SkyDome.box());
            pass.draw(0, SkyDome.VERTICES);
        }
    }
}
