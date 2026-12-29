package pl.krs.visuals.effect;

import net.minecraft.client.render.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.Vtx;
import pl.krs.visuals.util.ColorUtil;

/**
 * Neon edges and faces of small models made of light. The same look as Lines3D, but the corners are given in the space of the model
 * and written straight away, so a model with a hundred edges makes no objects. Render thread only.
 */
final class LaserPen {
    private static final LaserPen PEN = new LaserPen();

    /** From the space of the model to the place measured from the eye; set it before drawing. */
    final Matrix4f at = new Matrix4f();
    private Matrix4f view;
    private VertexConsumer tint, glow;
    private float day, night;
    private final Vector3f a = new Vector3f(), b = new Vector3f(), s = new Vector3f(), t = new Vector3f();
    private final Vector3f[] q = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};

    private LaserPen() {}

    static LaserPen of(Render3D.Ctx c) {
        PEN.view = c.matrix();
        PEN.day = 0.75f * c.daylight;
        PEN.night = 1 - 0.6f * c.daylight;
        PEN.tint = c.daylight > 0 ? c.buffer(Render3D.GLOW_TINT) : null;
        PEN.glow = c.buffer(Render3D.GLOW);
        PEN.at.identity();
        return PEN;
    }

    /** Inside an item, where the whole picture is one matrix and there is no daylight to fight. */
    static LaserPen of(Matrix4f view, VertexConsumer glow) {
        PEN.view = view;
        PEN.day = 0;
        PEN.night = 1;
        PEN.tint = null;
        PEN.glow = glow;
        PEN.at.identity();
        return PEN;
    }

    private static int fade(int argb, float k) { return ColorUtil.withAlpha(argb, Math.round((argb >>> 24) * k)); }

    private void put(float x, float y, float z, int color) {
        if (tint != null) Vtx.put(tint, view, x, y, z, fade(color, day));
    }

    private void quad(float ax, float ay, float az, int ca, float bx, float by, float bz, int cb, float cx, float cy, float cz, int cc, float dx, float dy, float dz, int cd) {
        if (tint != null) { put(ax, ay, az, ca); put(bx, by, bz, cb); put(cx, cy, cz, cc); put(dx, dy, dz, cd); }
        Vtx.put(glow, view, ax, ay, az, fade(ca, night));
        Vtx.put(glow, view, bx, by, bz, fade(cb, night));
        Vtx.put(glow, view, cx, cy, cz, fade(cc, night));
        Vtx.put(glow, view, dx, dy, dz, fade(cd, night));
    }

    private final Vector3f was = new Vector3f();
    private boolean joined;

    /** The next edge starts a curve: from then on each one takes over the end of the one before, so no seams are seen between them. */
    void curve() { joined = true; was.set(0); }
    void done() { joined = false; }

    /** A bright thread with a soft edge that always faces the eye; core and soft are half widths in blocks. */
    void edge(float x0, float y0, float z0, float x1, float y1, float z1, float core, float soft, int ca, int cb) {
        at.transformPosition(x0, y0, z0, a);
        at.transformPosition(x1, y1, z1, b);
        b.sub(a, t);
        // the eye is at the origin
        s.set(t).cross(-(a.x + b.x) / 2, -(a.y + b.y) / 2, -(a.z + b.z) / 2);
        float l = s.length();
        if (l < 1e-7f) return;
        s.div(l);
        float cx = s.x * core, cy = s.y * core, cz = s.z * core, w = core + soft, gx = s.x * w, gy = s.y * w, gz = s.z * w;
        // a sharp turn would twist the ribbon, so there it starts anew
        boolean on = joined && was.dot(s) > 0.3f;
        float ox = on ? was.x : s.x, oy = on ? was.y : s.y, oz = on ? was.z : s.z, ex = ox * core, ey = oy * core, ez = oz * core;
        was.set(s);
        quad(a.x - ex, a.y - ey, a.z - ez, ca, b.x - cx, b.y - cy, b.z - cz, cb, b.x + cx, b.y + cy, b.z + cz, cb, a.x + ex, a.y + ey, a.z + ez, ca);
        if (soft <= 0) return;
        int ha = fade(ca, 0.4f), hb = fade(cb, 0.4f), na = ca & 0xFFFFFF, nb = cb & 0xFFFFFF;
        quad(a.x + ex, a.y + ey, a.z + ez, ha, b.x + cx, b.y + cy, b.z + cz, hb, b.x + gx, b.y + gy, b.z + gz, nb, a.x + ox * w, a.y + oy * w, a.z + oz * w, na);
        quad(a.x - ox * w, a.y - oy * w, a.z - oz * w, na, b.x - gx, b.y - gy, b.z - gz, nb, b.x - cx, b.y - cy, b.z - cz, hb, a.x - ex, a.y - ey, a.z - ez, ha);
    }

    /** A see-through face; give the last corner twice for a triangle. */
    void face(float[] p, int i, int j, int k, int l, int ci, int cj, int ck, int cl) {
        at.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], q[0]);
        at.transformPosition(p[j * 3], p[j * 3 + 1], p[j * 3 + 2], q[1]);
        at.transformPosition(p[k * 3], p[k * 3 + 1], p[k * 3 + 2], q[2]);
        at.transformPosition(p[l * 3], p[l * 3 + 1], p[l * 3 + 2], q[3]);
        quad(q[0].x, q[0].y, q[0].z, ci, q[1].x, q[1].y, q[1].z, cj, q[2].x, q[2].y, q[2].z, ck, q[3].x, q[3].y, q[3].z, cl);
    }

    /** Edges of a shape: p holds corners, e pairs of them. */
    void wire(float[] p, int[] e, float core, float soft, int ca, int cb) {
        for (int i = 0; i < e.length; i += 2) {
            int u = e[i] * 3, v = e[i + 1] * 3;
            edge(p[u], p[u + 1], p[u + 2], p[v], p[v + 1], p[v + 2], core, soft, i % 4 == 0 ? ca : cb, i % 4 == 0 ? cb : ca);
        }
    }

    /** Part of a circle in the plane of x and z; from and to are turns, alpha runs from nothing to full when tail is set. */
    void arc(float radius, float from, float to, int parts, float core, float soft, int ca, int cb, boolean tail) {
        float px = 0, pz = 0;
        int pc = 0;
        curve();
        for (int i = 0; i <= parts; i++) {
            float k = i / (float) parts, w = (from + (to - from) * k) * 6.2831855f, x = (float) Math.cos(w) * radius, z = (float) Math.sin(w) * radius;
            int col = ColorUtil.lerp(ca, cb, 0.5f - 0.5f * (float) Math.cos(k * 6.2831855f));
            if (tail) col = fade(col, k * k);
            if (i > 0) edge(px, 0, pz, x, 0, z, core, soft, pc, col);
            px = x; pz = z; pc = col;
        }
        done();
    }

    static final float[] CUBE = {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1, -1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1};
    static final int[] CUBE_EDGES = {0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7};
    static final int[] CUBE_FACES = {0, 1, 2, 3, 4, 5, 6, 7, 0, 1, 5, 4, 1, 2, 6, 5, 2, 3, 7, 6, 3, 0, 4, 7};
    static final float[] GEM = {0, 1.35f, 0, 0, -1.35f, 0, 1, 0, 0, 0, 0, 1, -1, 0, 0, 0, 0, -1};
    static final int[] GEM_EDGES = {0, 2, 0, 3, 0, 4, 0, 5, 1, 2, 1, 3, 1, 4, 1, 5, 2, 3, 3, 4, 4, 5, 5, 2};
    static final int[] GEM_FACES = {0, 2, 3, 3, 0, 3, 4, 4, 0, 4, 5, 5, 0, 5, 2, 2, 1, 2, 3, 3, 1, 3, 4, 4, 1, 4, 5, 5, 1, 5, 2, 2};

    void faces(float[] p, int[] f, int ca, int cb) {
        for (int i = 0; i < f.length; i += 4) face(p, f[i], f[i + 1], f[i + 2], f[i + 3], ca, cb, cb, cb);
    }
}
