package pl.krs.visuals.water;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.render.SceneCopy;
import pl.krs.visuals.render.ScreenPass;
import pl.krs.visuals.render.ScreenTarget;

import java.util.OptionalInt;

/** Under water: rays of light coming down from the surface (in half of the size, they are soft) and the moving net of light on everything below it. */
public final class Depths {
    private static final RenderPipeline RAYS = pipeline("deep_rays", false), OVER = pipeline("deep", true);

    private static final Matrix4f parameters = new Matrix4f().zero();
    private static final Vector4f column = new Vector4f();
    private static final Vector3f tint = new Vector3f();

    private Depths() {}

    private static RenderPipeline pipeline(String name, boolean over) {
        var b = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + name))
                .withSampler("SceneDepth").withSampler("Swell").withSampler("SunMap");
        if (over) b.withSampler("SceneColor").withSampler("Small").withSampler("Moved");
        return b.withoutBlend().withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    }

    /** top is the height of the surface above the camera. */
    public static void draw(ScreenPass.View view, Water.Look look, float top, boolean rays, boolean caustics) {
        if (!Swell.ready() || !SunMap.ready()) return;
        var target = MinecraftClient.getInstance().getFramebuffer();
        rays &= look.sun.w > 0;
        caustics &= look.sun.w > 0;
        int divisor = look.light >= 0.99f ? 3 : 2;
        Framebuffer small = rays ? ScreenTarget.RAYS.use(Math.max(1, target.textureWidth / divisor),
                Math.max(1, target.textureHeight / divisor), ScreenPass.frameTime()) : null;
        parameters.setColumn(0, column.set((float) Math.floorMod((long) Math.floor(view.camera().x), 512L) + (float) (view.camera().x - Math.floor(view.camera().x)),
                (float) Math.floorMod((long) Math.floor(view.camera().z), 512L) + (float) (view.camera().z - Math.floor(view.camera().z)), look.time, top));
        float silt = Shades.silt(look.biomes, look.clear);
        parameters.setColumn(1, column.set(rays ? 1 : 0, caustics ? 1 : 0, silt, (float) (view.camera().y - Math.floor(view.camera().y))));
        parameters.setColumn(2, SunMap.place(view.camera(), column));
        parameters.setColumn(3, Basin.place(view.camera(), column));
        Shades.Shade s = Shades.here();
        float most = Math.max(s.r(), Math.max(s.g(), s.b()));
        if (look.biomes && most > 0) tint.set(s.r() / most, s.g() / most, s.b() / most);
        else tint.set(0.2f, 0.85f, 1);
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().write(view.toSpace(), look.sun, tint, parameters);
        if (rays) pass(small, RAYS, uniforms, null);
        SceneCopy.update(true, false);
        pass(target, OVER, uniforms, small);
    }

    private static void pass(Framebuffer to, RenderPipeline pipeline, GpuBufferSlice uniforms, Framebuffer small) {
        var samplers = RenderSystem.getSamplerCache();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS under water", to.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Swell.bind(pass);
            SunMap.bind(pass);
            pass.bindTexture("SceneDepth", MinecraftClient.getInstance().getFramebuffer().getDepthAttachmentView(), samplers.get(FilterMode.NEAREST));
            if (pipeline == OVER) {
                Basin.bind(pass);
                SceneCopy.bindColor(pass);
                if (small != null) pass.bindTexture("Small", small.getColorAttachmentView(), samplers.get(FilterMode.LINEAR));
                else SceneCopy.bindColor(pass, "Small");
            }
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }
}
