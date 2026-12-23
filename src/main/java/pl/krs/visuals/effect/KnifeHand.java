package pl.krs.visuals.effect;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The arm that holds a knife: the player's own skin, but with a palm, four fingers and a thumb, each one pixel of the skin wide.
 * Centimetres; x along the grip towards the thumb, y back to the wrist, z to the back of the hand. A skin pixel is 2.2 cm.
 */
final class KnifeHand {
    static final float PX = 2.2f, SIZE = 0.86f;
    private static final Vector3f P = new Vector3f(), N = new Vector3f();

    private final Matrix4f m = new Matrix4f();
    private VertexConsumer vc;
    private int light;
    private float fat;
    private int sleeve;

    /** index, rest, thumb: 0 closed round the grip, 1 straight. arm: the frame of the forearm (y towards the elbow, starting at the wrist). */
    void draw(Matrix4f hand, Matrix4f arm, VertexConsumer vc, int light, boolean slim, float index, float rest, float thumb) {
        this.vc = vc;
        this.light = light;
        int w = slim ? 3 : 4;
        for (int layer = 0; layer < 2; layer++) {
            fat = layer * 0.42f;
            sleeve = layer * 16;
            float half = w * PX / 2;
            // forearm: nine rows of the skin, then the last row goes on out of the picture
            m.set(arm);
            tube(half, -1.2f, 18.6f, 20, 29, w);
            tube(half, 18.6f, 48f, 20, 21, w);
            m.set(hand);
            // palm: the back of the hand and the two sides
            float in = 1.0f, out = in + PX * 1.45f;
            box(-4.4f, -3.3f, in, 4.4f, 4.6f, out, 40, 29, 44, 32, 44, 29, 45.4f, 32);
            for (int i = 0; i < 4; i++) {
                float open = i == 3 ? index : rest, x = -4.4f + i * PX, gap = 0.09f;
                float lag = i == 3 ? 0 : (2 - i) * 0.05f * rest * (1 - rest) * 4;
                float a = (float) Math.toRadians(90 * (1 - open * 0.93f) + lag * 60), b = (float) Math.toRadians(92 * (1 - open * 0.90f) + lag * 40);
                float length = i == 0 ? 4.6f : i == 2 ? 5.6f : 5.2f;
                // the knuckle; closed, the first bone goes across the front of the grip and the second comes back over it
                m.set(hand).translate(x + PX / 2, -2.6f, out - PX / 2 - 0.1f).rotateX(a);
                bone(PX / 2 - gap, length, 40 + i, 30);
                m.translate(0, -length + PX * 0.35f, 0).rotateX(b);
                bone(PX / 2 - gap - 0.05f, length * 0.86f, 43 + w - i + (slim ? 4 : 4), 30);
            }
            float t = thumb;
            m.set(hand).translate(3.6f, 3.2f, 1.9f).rotateZ((float) Math.toRadians(16 + 26 * t)).rotateX((float) Math.toRadians(76 - 26 * t));
            bone(PX / 2 * 1.05f, 5.0f, 44, 30);
            m.translate(0, -5.0f + PX * 0.35f, 0).rotateX((float) Math.toRadians(-70 * (1 - t))).rotateZ((float) Math.toRadians(-14 * (1 - t)));
            bone(PX / 2, 4.0f, 45, 30);
        }
    }

    private void bone(float r, float length, int u, int v) { box(-r, -length, -r, r, r, r, u, v, u + 1, v + 2, u, v, u + 1, v + 2); }

    /** The arm of the skin: four sides, y0 is the wrist. */
    private void tube(float half, float y0, float y1, float v0, float v1, int w) {
        float h = 4.4f + fat, z = half + fat;
        if (y0 < 0) y0 -= fat;
        // outer, front, inner, back side of the skin arm
        side(new float[]{-h, y1, z, h, y1, z, h, y0, z, -h, y0, z}, 0, 0, 1, 40, v0, 44, v1);
        side(new float[]{h, y1, z, h, y1, -z, h, y0, -z, h, y0, z}, 1, 0, 0, 44, v0, 44 + w, v1);
        side(new float[]{h, y1, -z, -h, y1, -z, -h, y0, -z, h, y0, -z}, 0, 0, -1, 44 + w, v0, 48 + w, v1);
        side(new float[]{-h, y1, -z, -h, y1, z, -h, y0, z, -h, y0, -z}, -1, 0, 0, 48 + w, v0, 48 + 2 * w, v1);
        if (y0 < 0) side(new float[]{-h, y0, z, h, y0, z, h, y0, -z, -h, y0, -z}, 0, -1, 0, 40, v1 - 1, 44, v1);
    }

    /** A box; broad: picture of the two faces along z, narrow: of the other four. */
    private void box(float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1, float s0, float t0, float s1, float t1) {
        x0 -= fat; y0 -= fat; z0 -= fat; x1 += fat; y1 += fat; z1 += fat;
        side(new float[]{x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1}, 0, 0, 1, u0, v0, u1, v1);
        side(new float[]{x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0}, 0, 0, -1, u1, v0, u0, v1);
        side(new float[]{x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1}, 1, 0, 0, s0, t0, s1, t1);
        side(new float[]{x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0}, -1, 0, 0, s1, t0, s0, t1);
        side(new float[]{x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, 0, 1, 0, u0, v0, u1, v0 + 1);
        side(new float[]{x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}, 0, -1, 0, u0, v1 - 1, u1, v1);
    }

    private void side(float[] c, float nx, float ny, float nz, float u0, float v0, float u1, float v1) {
        m.transformDirection(nx, ny, nz, N).normalize();
        float e = 0.02f;
        for (int i = 0; i < 4; i++) {
            m.transformPosition(c[i * 3], c[i * 3 + 1], c[i * 3 + 2], P);
            float u = i == 0 || i == 3 ? u0 : u1, v = i < 2 ? v0 : v1;
            u += (u0 + u1) / 2 > u ? e : -e; v += (v0 + v1) / 2 > v ? e : -e;
            vc.vertex(P.x, P.y, P.z, -1, u / 64f, (v + sleeve) / 64f, OverlayTexture.DEFAULT_UV, light, N.x, N.y, N.z);
        }
    }
}
