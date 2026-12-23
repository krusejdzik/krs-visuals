package pl.krs.visuals.render;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Corners written the short way. The game's own vertex(matrix, ...) makes new objects for every corner; with a hundred
 * thousand corners per picture that is most of the garbage, and collecting it is what makes a game stutter.
 * Render thread only.
 */
public final class Vtx {
    private static final Vector3f P = new Vector3f(), N = new Vector3f();
    /**
     * True while the effects are drawn into the real world: there the eye is the origin of every matrix, so faces that look
     * away from it can be left out before they cost anything. Never set for previews and menus, which have other cameras.
     */
    public static boolean world;
    /** The picture sways a little with every step, and that is not in the matrices: only faces clearly turned away are left out. */
    public static final float SLACK = 0.25f;

    private Vtx() {}

    public static void put(VertexConsumer vc, MatrixStack.Entry m, float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        m.getPositionMatrix().transformPosition(x, y, z, P);
        m.transformNormal(nx, ny, nz, N);
        vc.vertex(P.x, P.y, P.z, color, u, v, overlay, light, N.x, N.y, N.z);
    }

    /** A corner without a picture. */
    public static void put(VertexConsumer vc, MatrixStack.Entry m, float x, float y, float z, int color, int light, float nx, float ny, float nz) {
        put(vc, m, x, y, z, color, 0.5f, 0.5f, OverlayTexture.DEFAULT_UV, light, nx, ny, nz);
    }

    public static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, int color) {
        m.transformPosition(x, y, z, P);
        vc.vertex(P.x, P.y, P.z).color(color);
    }
}
