package pl.krs.visuals.water;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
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
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import pl.krs.visuals.mixin.RenderPipelinesAccessor;
import pl.krs.visuals.render.Around;
import pl.krs.visuals.render.ScreenPass;

import java.util.OptionalInt;

/**
 * The water around the player as it really moves: 32 by 32 blocks of surface, sixty steps a second, each point pulled by its neighbours. Waves run
 * from whatever touches the water, cross each other and come back from the banks; foam stays where it was made, spreads and thins out.
 * Everything happens on the graphics card; the shaders of the water read the finished picture (include/basin.glsl).
 */
final class Basin {
    private static final int N = 512, PER_BLOCK = 16, TOUCHES = 64, UNIFORM = 16 * (3 + 2 * TOUCHES);
    private static final double STEP = 1 / 60.0;
    private static final RenderPipeline WAVES = pipeline("basin_waves", true, false);
    private static final RenderPipeline FOAM = pipeline("basin_foam", false, true);
    private static final RenderPipeline LOOK = pipeline("basin_look", true, true);
    private static Framebuffer[] waves, foam;
    private static Framebuffer look;
    private static GpuBuffer[] ring;
    private static int frame, now;
    private static long x, z;
    private static double level = Double.NaN, owed;
    private static final int[] mine = new int[TOUCHES];

    static void release() {
        if (waves != null) {
            for (Framebuffer f : waves) f.delete();
            for (Framebuffer f : foam) f.delete();
            look.delete();
            waves = foam = null;
            look = null;
        }
        if (ring != null) {
            for (GpuBuffer b : ring) b.close();
            ring = null;
        }
        level = Double.NaN;
        owed = 0;
    }

    private Basin() {}

    private static RenderPipeline pipeline(String name, boolean waves, boolean foam) {
        var builder = RenderPipeline.builder(RenderPipelinesAccessor.krs$transforms())
                .withLocation(Identifier.of("krsvisuals", "pipeline/" + name))
                .withVertexShader(Identifier.of("krsvisuals", "core/screen"))
                .withFragmentShader(Identifier.of("krsvisuals", "core/" + name))
                .withUniform("Around", UniformType.UNIFORM_BUFFER).withUniform("Basin", UniformType.UNIFORM_BUFFER)
                .withSampler("Cells");
        if (waves) builder.withSampler("Waves");
        if (foam) builder.withSampler("Foam");
        if (!waves) builder.withSampler("Swell");
        return builder.withoutBlend().withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false)
                .withVertexFormat(VertexFormats.POSITION, VertexFormat.DrawMode.TRIANGLES).build();
    }

    private static void still() {
        var to = RenderSystem.getDevice().createCommandEncoder();
        // height and the one before it take two numbers each, their middle is calm water
        for (Framebuffer f : waves) to.clearColorTexture(f.getColorAttachment(), 0x00800080);
        for (Framebuffer f : foam) to.clearColorTexture(f.getColorAttachment(), 0);
        to.clearColorTexture(look.getColorAttachment(), 0x00808080);
    }

    /** Call after {@link Around#ready}. Takes the touches out of the look once they are in the water. */
    static void update(Vec3d camera, Water.Look l, GpuBufferSlice around, double dt) {
        if (waves == null) {
            waves = new Framebuffer[]{new SimpleFramebuffer("KRS waves 0", N, N, false), new SimpleFramebuffer("KRS waves 1", N, N, false)};
            foam = new Framebuffer[]{new SimpleFramebuffer("KRS foam 0", N, N, false), new SimpleFramebuffer("KRS foam 1", N, N, false)};
            look = new SimpleFramebuffer("KRS moving water", N, N, false);
            level = Double.NaN;
        }
        if (Double.isNaN(l.level)) { level = Double.NaN; l.count = 0; return; }
        long nx = (long) Math.floor(camera.x * PER_BLOCK), nz = (long) Math.floor(camera.z * PER_BLOCK);
        if (Double.isNaN(level) || Math.abs(level - l.level) > 0.3 || Math.abs(nx - x) > N / 2 || Math.abs(nz - z) > N / 2) {
            still();
            x = nx;
            z = nz;
            owed = STEP;
        }
        level = l.level;
        owed = Math.min(owed + dt, STEP * 3);
        int steps = (int) (owed / STEP);
        if (steps == 0) return;
        owed -= steps * STEP;
        int count = 0;
        double cx = (double) nx / PER_BLOCK, cz = (double) nz / PER_BLOCK;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, UNIFORM);
            for (int i = 0; i < l.count && count < TOUCHES; i++) if (Math.abs(l.y[i] - level) < 0.6) mine[count++] = i;
            b.putVec4((float) (cx - camera.x), (float) (cz - camera.z), (float) (level - camera.y), l.time);
            b.putVec4(nx - x, nz - z, (float) (steps * STEP), count);
            b.putVec4((float) (cx - Math.floor(cx / 512) * 512), (float) (cz - Math.floor(cz / 512) * 512), l.waves, 0);
            for (int k = 0; k < TOUCHES; k++) {
                if (k < count) b.putVec4((float) (l.x[mine[k]] - cx), (float) (l.z[mine[k]] - cz), l.wide[mine[k]], l.push[mine[k]]);
                else b.putVec4(0, 0, 1, 0);
            }
            for (int k = 0; k < TOUCHES; k++) b.putVec4(k < count ? l.foamWide[mine[k]] : 0, k < count ? l.foam[mine[k]] : 0, 0, 0);
            write(b);
        }
        l.count = 0;
        x = nx;
        z = nz;
        GpuBufferSlice first = ring[frame].slice();
        pass(waves[1 - now], WAVES, first, around);
        now = 1 - now;
        if (steps > 1) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Std140Builder b = Std140Builder.onStack(stack, UNIFORM);
                b.putVec4((float) (cx - camera.x), (float) (cz - camera.z), (float) (level - camera.y), l.time).putVec4(0, 0, 0, 0).putVec4(0, 0, 0, 0);
                for (int k = 0; k < 2 * TOUCHES; k++) b.putVec4(0, 0, 1, 0);
                write(b);
            }
            for (int i = 1; i < steps; i++) {
                pass(waves[1 - now], WAVES, ring[frame].slice(), around);
                now = 1 - now;
            }
        }
        pass(foam[1], FOAM, first, around);
        Framebuffer f = foam[0];
        foam[0] = foam[1];
        foam[1] = f;
        pass(look, LOOK, first, around);
    }

    private static void write(Std140Builder b) {
        if (ring == null) {
            ring = new GpuBuffer[8];
            for (int i = 0; i < ring.length; i++) ring[i] = RenderSystem.getDevice().createBuffer(() -> "KRS basin", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM);
        }
        frame = (frame + 1) % ring.length;
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(ring[frame].slice(), b.get());
    }

    private static void pass(Framebuffer to, RenderPipeline pipeline, GpuBufferSlice uniform, GpuBufferSlice around) {
        var near = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "KRS basin", to.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("Basin", uniform);
            Around.bindCells(pass, around);
            if (pipeline == FOAM) Swell.bind(pass);
            if (pipeline != FOAM) pass.bindTexture("Waves", waves[now].getColorAttachmentView(), near);
            if (pipeline != WAVES) pass.bindTexture("Foam", foam[0].getColorAttachmentView(), near);
            pass.setVertexBuffer(0, ScreenPass.triangle());
            pass.draw(0, 3);
        }
    }

    /** Middle of the picture and the surface seen from the camera, 1 when it can be used. */
    static Vector4f place(Vec3d camera, Vector4f dest) {
        return Double.isNaN(level) ? dest.zero() : dest.set((float) ((double) x / PER_BLOCK - camera.x), (float) ((double) z / PER_BLOCK - camera.z), (float) (level - camera.y), 1);
    }

    static void bind(RenderPass pass) { pass.bindTexture("Moved", look.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR)); }
}
