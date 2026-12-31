package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;

import java.util.OptionalInt;

/** Under water: rays of light coming down from the surface (in half of the size, they are soft) and the moving net of light on everything below it. */
public final class Depths {
    private static final RenderPipeline RAYS = pipeline("deep_rays", false), OVER = pipeline("deep", true);
    private static Framebuffer small;

    private Depths() {}

    private static RenderPipeline pipeline(String name, boolean over) {
        var b = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + name))
                .withUniform("Around", UniformType.UNIFORM_BUFFER)
                .withSampler("SceneDepth").withSampler("Swell").withSampler("Cells").withSampler("SunMap").withSampler("Moved");
        if (over) b.withSampler("SceneColor").withSampler("Small");
        return b.withoutBlend().withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    }

    /** top is the height of the surface above the camera. */
    public static void draw(ScreenPass.View view, Water.Look look, float top, boolean rays, boolean caustics) {
        if (!Swell.ready() || !SunMap.ready()) return;
        var target = MinecraftClient.getInstance().getFramebuffer();
        int wide = Math.max(1, target.textureWidth / 2), high = Math.max(1, target.textureHeight / 2);
        if (small == null) small = new SimpleFramebuffer("KRS rays", wide, high, false);
        else if (small.textureWidth != wide || small.textureHeight != high) small.resize(wide, high);
        Around.ready(view.camera());
        Matrix4f more = new Matrix4f().zero();
        more.setColumn(0, new Vector4f((float) Math.floorMod((long) Math.floor(view.camera().x), 512L) + (float) (view.camera().x - Math.floor(view.camera().x)),
                (float) Math.floorMod((long) Math.floor(view.camera().z), 512L) + (float) (view.camera().z - Math.floor(view.camera().z)), look.time, top));
        more.setColumn(1, new Vector4f(rays ? 1 : 0, caustics ? 1 : 0, look.waves, look.rain));
        more.setColumn(2, SunMap.place(view.camera()));
        more.setColumn(3, Basin.place(view.camera()));
        Shades.Shade s = Shades.here();
        float most = Math.max(s.r(), Math.max(s.g(), s.b()));
        GpuBufferSlice around = Around.uniform(view.camera()),
                uniforms = RenderSystem.getDynamicUniforms().write(view.toSpace(), new Vector4f(look.sun), look.biomes ? new Vector3f(s.r() / most, s.g() / most, s.b() / most) : new Vector3f(0.2f, 0.85f, 1), more);
        if (rays) pass(small, RAYS, uniforms, around, false);
        SceneCopy.update(true, false);
        pass(target, OVER, uniforms, around, true);
    }

    private static void pass(Framebuffer to, RenderPipeline pipeline, GpuBufferSlice uniforms, GpuBufferSlice around, boolean over) {
        var samplers = RenderSystem.getSamplerCache();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS under water", to.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            Around.bindCells(pass, around);
            Swell.bind(pass);
            SunMap.bind(pass);
            Basin.bind(pass);
            pass.bindTexture("SceneDepth", MinecraftClient.getInstance().getFramebuffer().getDepthAttachmentView(), samplers.get(FilterMode.NEAREST));
            if (over) {
                SceneCopy.bindColor(pass);
                pass.bindTexture("Small", small.getColorAttachmentView(), samplers.get(FilterMode.LINEAR));
            }
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }
}
