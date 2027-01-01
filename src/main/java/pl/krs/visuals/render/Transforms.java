package pl.krs.visuals.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

/** Render thread only. DynamicUniforms.write copies all four inputs before returning in 1.21.11. */
public final class Transforms {
    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final Vector4fc WHITE = new Vector4f(1);
    private static final Vector3fc ORIGIN = new Vector3f();
    private static final Matrix4f model = new Matrix4f();
    private static final Vector4f params = new Vector4f();
    private static final Vector3f shift = new Vector3f();

    private Transforms() {}

    public static GpuBufferSlice plain(Matrix4fc view) {
        return RenderSystem.getDynamicUniforms().write(view, WHITE, ORIGIN, IDENTITY);
    }

    static GpuBufferSlice flat(float r, float g, float b, float a, float x, float y) {
        return RenderSystem.getDynamicUniforms().write(IDENTITY, params.set(r, g, b, a), shift.set(x, y, 0), IDENTITY);
    }

    public static GpuBufferSlice world(Matrix4fc pose, Vector4fc color) {
        return world(pose, color, ORIGIN, IDENTITY);
    }

    static GpuBufferSlice world(Matrix4fc pose, Vector4fc color, Vector3fc offset, Matrix4fc texture) {
        return RenderSystem.getDynamicUniforms().write(model.set(RenderSystem.getModelViewMatrix()).mul(pose), color, offset, texture);
    }
}
