package pl.krs.visuals.effect;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.mixin.BufferBuilderAccessor;
import pl.krs.visuals.render.Vtx;

import java.util.ArrayList;
import java.util.List;

/**
 * A blocky model made of boxes whose faces are painted pixel by pixel, like the game's own models.
 * Units are skin pixels: x to the player's right, y up, z towards the back; the front is at negative z.
 */
final class HatModel {
    enum Side { TOP, BOTTOM, FRONT, BACK, LEFT, RIGHT }

    /** Colour of one pixel; u and v count from the upper left corner, w and h are the size of the face. 0 leaves a hole. */
    interface Paint { int at(Side side, int u, int v, int w, int h); }

    /** Marks pixels that take the player's chosen colour; the lower bits hold the brightness (0-255). */
    static final int ACCENT = 0x01000000;

    /** The same for the second colour of a painted vehicle, {@link #second}. */
    static final int ACCENT2 = 0x02000000;
    static int second = 0xFFF1F3F7;
    /** A colour laid over the whole model while it is drawn, its alpha being how much of it. */
    static int wash;
    static int accent2(int brightness) { return ACCENT2 | brightness; }

    private record Quad(float[] p, int color, float nx, float ny, float nz) {}

    private final List<Quad> quads = new ArrayList<>();

    static int accent(int brightness) { return ACCENT | brightness; }

    /** One colour with the slight unevenness of game textures. */
    static Paint grain(int rgb) {
        return (s, u, v, w, h) -> shade(rgb, 1 + (noise(u, v, s.ordinal() + w * 7) - 0.5f) * 0.16f);
    }

    static Paint accentGrain(int brightness) {
        return (s, u, v, w, h) -> accent(Math.min(255, Math.round(brightness * (1 + (noise(u, v, s.ordinal() + w * 5) - 0.5f) * 0.16f))));
    }

    static float noise(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return ((n ^ n >>> 16) & 255) / 255f;
    }

    static int shade(int rgb, float k) {
        return 0xFF000000 | ch((rgb >> 16 & 255) * k) << 16 | ch((rgb >> 8 & 255) * k) << 8 | ch((rgb & 255) * k);
    }

    private static int ch(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    /** A box with one painted pixel per unit (the last pixel of a face may be narrower). */
    HatModel box(double x0, double y0, double z0, double x1, double y1, double z1, Paint paint) {
        float a = (float) x0, b = (float) y0, c = (float) z0, d = (float) x1, e = (float) y1, f = (float) z1;
        face(Side.FRONT, paint, d, e, c, a - d, 0, 0, 0, b - e, 0, 0, 0, -1);
        face(Side.BACK, paint, a, e, f, d - a, 0, 0, 0, b - e, 0, 0, 0, 1);
        face(Side.RIGHT, paint, d, e, f, 0, 0, c - f, 0, b - e, 0, 1, 0, 0);
        face(Side.LEFT, paint, a, e, c, 0, 0, f - c, 0, b - e, 0, -1, 0, 0);
        face(Side.TOP, paint, a, e, c, d - a, 0, 0, 0, 0, f - c, 0, 1, 0);
        face(Side.BOTTOM, paint, a, b, f, d - a, 0, 0, 0, 0, c - f, 0, -1, 0);
        return this;
    }

    /** A flat picture with thickness: one box per run of equal letters. key holds letter, colour pairs; '.' and ' ' are empty. Centred on 0,0,0. */
    static HatModel sprite(double depth, java.util.Map<Character, Integer> key, String... rows) {
        HatModel m = new HatModel();
        double w = rows[0].length() / 2.0, h = rows.length / 2.0;
        for (int y = 0; y < rows.length; y++) {
            String r = rows[y];
            for (int x = 0; x < r.length(); ) {
                int e = x + 1;
                while (e < r.length() && r.charAt(e) == r.charAt(x)) e++;
                Integer col = key.get(r.charAt(x));
                if (col != null) m.box(x - w, h - y - 1, -depth / 2, e - w, h - y, depth / 2, (s, u, v, fw, fh) -> col);
                x = e;
            }
        }
        return m;
    }

    /** Colour of the cube whose middle is at x, y, z; 0 is empty. */
    interface Cell { int at(int x, int y, int z); }

    static int mix(int a, int b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return 0xFF000000 | ch((float) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k)) << 16
                | ch((float) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k)) << 8
                | ch((float) ((a & 255) + ((b & 255) - (a & 255)) * k));
    }

    /**
     * A solid carved out of unit cubes. Only the outer faces are kept; hollows are darker and upper edges lighter,
     * so round shapes read well even in flat light.
     */
    static HatModel carve(int hx, int y0, int y1, int hz, Cell cell) {
        HatModel m = new HatModel();
        int w = hx * 2 + 3, h = y1 - y0 + 3, d = hz * 2 + 3;
        int[][][] g = new int[w][h][d];
        for (int x = -hx; x <= hx; x++) for (int y = y0; y <= y1; y++) for (int z = -hz; z <= hz; z++) g[x + hx + 1][y - y0 + 1][z + hz + 1] = cell.at(x, y, z);
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int i = 1; i < w - 1; i++) for (int j = 1; j < h - 1; j++) for (int k = 1; k < d - 1; k++) {
            int c = g[i][j][k];
            if (c == 0) continue;
            for (int[] n : dirs) {
                int a = i + n[0], b = j + n[1], e = k + n[2];
                if (g[a][b][e] != 0) continue;
                int close = 0;
                for (int s1 = -1; s1 <= 1; s1++) for (int s2 = -1; s2 <= 1; s2++) {
                    int x = a + (n[0] != 0 ? 0 : s1), y = b + (n[1] != 0 ? 0 : n[0] != 0 ? s1 : s2), z = e + (n[2] != 0 ? 0 : s2);
                    if (x >= 0 && y >= 0 && z >= 0 && x < w && y < h && z < d && g[x][y][z] != 0) close++;
                }
                float s = 1.06f - 0.026f * Math.min(5, close);
                if (n[1] == 0) s *= g[i][j + 1][k] == 0 ? 1.05f : g[i][j - 1][k] == 0 ? 0.93f : 1f;
                int col = (c & 0xFF000000) == ACCENT ? accent(ch((c & 255) * s)) : shade(c, s);
                float x = i - hx - 1, y = j + y0 - 1, z = k - hz - 1, fx = n[0] * .5f, fy = n[1] * .5f, fz = n[2] * .5f;
                float ux = n[0] != 0 ? 0 : .5f, uz = n[0] != 0 ? .5f : 0, vy = n[1] != 0 ? 0 : .5f, vz = n[1] != 0 ? .5f : 0;
                float[] p = {x + fx - ux, y + fy - vy, z + fz - uz - vz, x + fx + ux, y + fy - vy, z + fz + uz - vz,
                        x + fx + ux, y + fy + vy, z + fz + uz + vz, x + fx - ux, y + fy + vy, z + fz - uz + vz};
                // corners must run the same way round as seen from outside: the game lights a face by its front side
                float sx = 2 * ux, sz = 2 * uz, ty = 2 * vy, tz = 2 * vz;
                if (n[0] * -sz * ty + n[1] * -sx * tz + n[2] * sx * ty < 0) for (int i2 = 0; i2 < 3; i2++) { float h2 = p[3 + i2]; p[3 + i2] = p[9 + i2]; p[9 + i2] = h2; }
                m.quads.add(new Quad(p, col, n[0], n[1], n[2]));
            }
        }
        return m;
    }

    /**
     * The same as {@link #carve} for large things: neighbouring faces of one colour become one, so a whole car costs little.
     */
    static HatModel solid(int hx, int y0, int y1, int hz, Cell cell) {
        HatModel m = new HatModel();
        int[] size = {hx * 2 + 3, y1 - y0 + 3, hz * 2 + 3}, low = {-hx - 1, y0 - 1, -hz - 1};
        int[][][] g = new int[size[0]][size[1]][size[2]];
        for (int x = -hx; x <= hx; x++) for (int y = y0; y <= y1; y++) for (int z = -hz; z <= hz; z++) g[x + hx + 1][y - y0 + 1][z + hz + 1] = cell.at(x, y, z);
        for (int axis = 0; axis < 3; axis++) for (int way = -1; way <= 1; way += 2) {
            int b = axis == 0 ? 2 : 0, c = axis == 1 ? 2 : 1;
            int[] at = new int[3], n = new int[3];
            n[axis] = way;
            for (int layer = 1; layer < size[axis] - 1; layer++) {
                int[][] face = new int[size[b]][size[c]];
                for (int i = 1; i < size[b] - 1; i++) for (int j = 1; j < size[c] - 1; j++) {
                    at[axis] = layer; at[b] = i; at[c] = j;
                    int col = g[at[0]][at[1]][at[2]];
                    if (col == 0 || g[at[0] + n[0]][at[1] + n[1]][at[2] + n[2]] != 0) continue;
                    int close = 0;
                    for (int s = -1; s <= 1; s++) for (int t = -1; t <= 1; t++) {
                        int[] o = {at[0] + n[0], at[1] + n[1], at[2] + n[2]};
                        o[b] += s; o[c] += t;
                        if (g[o[0]][o[1]][o[2]] != 0) close++;
                    }
                    float s = 1.05f - 0.05f * Math.min(3, (close + 1) / 2);
                    if (axis != 1) s *= g[at[0]][at[1] + 1][at[2]] == 0 ? 1.06f : g[at[0]][at[1] - 1][at[2]] == 0 ? 0.92f : 1f;
                    int mark = col & 0xFF000000;
                    face[i][j] = mark == ACCENT || mark == ACCENT2 ? mark | ch((col & 255) * s) : shade(col, s);
                }
                for (int j = 1; j < size[c] - 1; j++) for (int i = 1; i < size[b] - 1; i++) {
                    int col = face[i][j];
                    if (col == 0) continue;
                    int w = 1, h = 1;
                    while (face[i + w][j] == col) w++;
                    grow:
                    while (true) {
                        for (int k = 0; k < w; k++) if (face[i + k][j + h] != col) break grow;
                        h++;
                    }
                    for (int k = 0; k < w; k++) for (int l = 0; l < h; l++) face[i + k][j + l] = 0;
                    float[] p = new float[12];
                    for (int k = 0; k < 4; k++) {
                        p[k * 3 + axis] = layer + low[axis] + way * 0.5f;
                        p[k * 3 + b] = i + low[b] - 0.5f + (k == 1 || k == 2 ? w : 0);
                        p[k * 3 + c] = j + low[c] - 0.5f + (k > 1 ? h : 0);
                    }
                    // seen from outside the corners run the same way round on every side
                    boolean turn = axis == 2 ? way < 0 : way > 0;
                    if (turn) for (int k = 0; k < 3; k++) { float q = p[3 + k]; p[3 + k] = p[9 + k]; p[9 + k] = q; }
                    m.quads.add(new Quad(p, col, n[0], n[1], n[2]));
                }
            }
        }
        return m;
    }

    /** A painted body: carved once for every paint that is really used. */
    static final class Painted {
        static final String[] PAINTS = {"Plain", "Two colours", "Racing stripes", "Camouflage", "Flames", "Carbon"};
        private final int hx, y0, y1, hz;
        private final Cell cell;
        private final HatModel[] made = new HatModel[PAINTS.length];

        Painted(int hx, int y0, int y1, int hz, Cell cell) { this.hx = hx; this.y0 = y0; this.y1 = y1; this.hz = hz; this.cell = cell; }

        HatModel of(int paint) { return made[paint] == null ? made[paint] = paint == 0 ? solid(hx, y0, y1, hz, cell) : solid(hx, y0, y1, hz, (x, y, z) -> {
            int c = cell.at(x, y, z);
            return (c & 0xFF000000) == ACCENT ? spray(paint, c & 255, x, y, z) : c;
        }) : made[paint]; }

        private int spray(int paint, int k, int x, int y, int z) {
            int side = Math.abs(x);
            switch (paint) {
                case 1 -> { return y < y0 + (y1 - y0) * 0.45 + z * 0.05 ? accent2(k) : accent(k); }
                case 2 -> { int in = Math.max(1, hx / 8), out = Math.max(2, hx / 4); return side >= in && side <= out ? accent2(k) : side == out + 2 && hx > 10 ? accent2(k * 3 / 4) : accent(k); }
                case 3 -> {
                    float n = noise(x + 60 >> 2, (y + 60 >> 1) / 2 + 31 * (z + 90 >> 2), 7) * 0.7f + noise(x + 61 >> 1, (y + 60 >> 1) + 17 * (z + 91 >> 1), 9) * 0.3f;
                    return n < 0.36f ? accent(k) : n < 0.62f ? accent(k * 5 / 8) : n < 0.80f ? accent2(k * 7 / 8) : shade(0xFF24262C, 0.8f + k / 500f);
                }
                case 4 -> {
                    // tongues that lick back from the front
                    double t = (z + hz) / (hz * 2.0), a = 0.30 + 0.20 * Math.sin(y * 1.15 + side * 0.4) + 0.10 * Math.sin(y * 2.7 + 1);
                    return t < a - 0.13 ? accent2(k) : t < a ? shade(mix(0xFFFFB13C, 0xFFFF5A1F, (t - a + 0.13) / 0.13), k / 235f) : accent(k);
                }
                default -> { return side == Math.max(2, hx / 4) ? accent(k) : shade(0xFF2A2C33, (((x + y) / 2 + (z + y) / 2 & 1) == 0 ? 1.15f : 0.9f) * k / 210f); }
            }
        }
    }

    int size() { return quads.size(); }

    private void face(Side side, Paint paint, float ox, float oy, float oz, float ux, float uy, float uz,
                      float vx, float vy, float vz, float nx, float ny, float nz) {
        float lu = Math.abs(ux + uy + uz), lv = Math.abs(vx + vy + vz);
        int w = Math.max(1, Math.round(lu)), h = Math.max(1, Math.round(lv));
        for (int v = 0; v < h; v++) {
            int from = 0, color = paint.at(side, 0, v, w, h);
            for (int u = 1; u <= w; u++) {
                int next = u < w ? paint.at(side, u, v, w, h) : ~color;
                if (next == color) continue;
                if (color == 0) open = true;
                if (color != 0) {
                    float u0 = from / (float) w, u1 = u / (float) w, v0 = v / (float) h, v1 = (v + 1) / (float) h;
                    float[] p = new float[12];
                    corner(p, 0, ox, oy, oz, ux, uy, uz, vx, vy, vz, u0, v0);
                    corner(p, 3, ox, oy, oz, ux, uy, uz, vx, vy, vz, u0, v1);
                    corner(p, 6, ox, oy, oz, ux, uy, uz, vx, vy, vz, u1, v1);
                    corner(p, 9, ox, oy, oz, ux, uy, uz, vx, vy, vz, u1, v0);
                    quads.add(new Quad(p, color, nx, ny, nz));
                }
                from = u;
                color = next;
            }
        }
    }

    private static void corner(float[] p, int i, float ox, float oy, float oz, float ux, float uy, float uz,
                               float vx, float vy, float vz, float u, float v) {
        p[i] = ox + ux * u + vx * v;
        p[i + 1] = oy + uy * u + vy * v;
        p[i + 2] = oz + uz * u + vz * v;
    }

    // the same faces laid out flat, sorted by nothing: x, y, z of four corners each
    private float[] at;
    private int[] colors;
    private byte[] sides;
    /** There are holes to look through, so the far side can be seen as well. */
    private boolean open;
    private static final float[] TURNED = new float[18];
    private static final org.joml.Vector3f V = new org.joml.Vector3f();
    private static final org.joml.Matrix4f BACK = new org.joml.Matrix4f();

    /** The farthest corner from the middle of the model. */
    private float radius;

    private void bake() {
        int n = quads.size();
        radius = 0;
        at = new float[n * 12]; colors = new int[n]; sides = new byte[n];
        for (int i = 0; i < n; i++) {
            Quad q = quads.get(i);
            System.arraycopy(q.p, 0, at, i * 12, 12);
            colors[i] = q.color;
            for (int k = 0; k < 12; k += 3) radius = Math.max(radius, (float) Math.sqrt(q.p[k] * q.p[k] + q.p[k + 1] * q.p[k + 1] + q.p[k + 2] * q.p[k + 2]));
            sides[i] = (byte) (q.nx != 0 ? q.nx > 0 ? 0 : 1 : q.ny != 0 ? q.ny > 0 ? 2 : 3 : q.nz > 0 ? 4 : 5);
        }
    }

    /** The colours as they are sent, worked out again only when the player's colours change. */
    private int[] ready;
    private int readyAccent, readySecond, readyAlpha, readyWash;
    private void dye(int accent, int alpha) {
        if (ready == null || ready.length != colors.length) ready = new int[colors.length];
        readyAccent = accent; readySecond = second; readyAlpha = alpha; readyWash = wash;
        int last = 0, made = 0;
        for (int i = 0; i < colors.length; i++) {
            int c = colors[i];
            if (i == 0 || c != last) {
                int mark = c & 0xFF000000;
                last = c;
                made = mark == ACCENT ? shade(accent, (c & 255) / 255f) : mark == ACCENT2 ? shade(second, (c & 255) / 255f) : c;
                // the light and dark places stay where they were
                if (wash != 0) made = mix(made, shade(wash, 0.35f + 0.75f * Math.max(made >> 16 & 255, Math.max(made >> 8 & 255, made & 255)) / 255f), (wash >>> 24) / 255.0 * 0.8);
                made = made & 0xFFFFFF | alpha << 24;
            }
            ready[i] = made;
        }
    }

    /** The same faces once more for the shine of an enchanted thing; it only lies where the model has just been drawn. pixel is the size of a cube in pixels of the game. */
    void glint(org.joml.Matrix4f p, VertexConsumer vc, float pixel) {
        if (colors == null || colors.length != quads.size()) bake();
        float[] a = at;
        if (a.length == 0) return;
        float k = pixel / 64;
        float m00 = p.m00(), m01 = p.m01(), m02 = p.m02(), m10 = p.m10(), m11 = p.m11(), m12 = p.m12(), m20 = p.m20(), m21 = p.m21(), m22 = p.m22(), m30 = p.m30(), m31 = p.m31(), m32 = p.m32();
        if (vc instanceof BufferBuilderAccessor b && b.krs$mode() == VertexFormat.DrawMode.QUADS && b.krs$format() == VertexFormats.POSITION_TEXTURE) {
            // the same bytes the game would write, without its questions at every corner (as in Recorded)
            int size = b.krs$format().getVertexSize(), n = a.length / 3;
            b.krs$check();
            b.krs$end();
            long to = b.krs$allocator().allocate(n * size);
            for (int i = 0; i < a.length; i += 3, to += size) {
                float x = a[i], y = a[i + 1], z = a[i + 2];
                MemoryUtil.memPutFloat(to, m00 * x + m10 * y + m20 * z + m30);
                MemoryUtil.memPutFloat(to + 4, m01 * x + m11 * y + m21 * z + m31);
                MemoryUtil.memPutFloat(to + 8, m02 * x + m12 * y + m22 * z + m32);
                MemoryUtil.memPutFloat(to + 12, (x + z) * k);
                MemoryUtil.memPutFloat(to + 16, (z * 0.5f - y) * k);
            }
            b.krs$last(to - size);
            b.krs$count(b.krs$count() + n);
            return;
        }
        for (int i = 0; i < a.length; i += 3) {
            float x = a[i], y = a[i + 1], z = a[i + 2];
            vc.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32).texture((x + z) * k, (z * 0.5f - y) * k);
        }
    }

    void draw(MatrixStack matrices, VertexConsumer vc, int light, int accent, int alpha) {
        if (colors == null || colors.length != quads.size()) bake();
        MatrixStack.Entry m = matrices.peek();
        org.joml.Matrix4f p = m.getPositionMatrix();
        // the sum of the three sides is never less than the real reach, whatever the model is turned or stretched by
        if (Vtx.world && Vtx.behind(p.m30(), p.m31(), p.m32(), radius * (float) Math.sqrt(p.m00() * p.m00() + p.m01() * p.m01() + p.m02() * p.m02()
                + p.m10() * p.m10() + p.m11() * p.m11() + p.m12() * p.m12() + p.m20() * p.m20() + p.m21() * p.m21() + p.m22() * p.m22()))) return;
        for (int i = 0; i < 6; i++) {
            m.transformNormal(i == 0 ? 1 : i == 1 ? -1 : 0, i == 2 ? 1 : i == 3 ? -1 : 0, i == 4 ? 1 : i == 5 ? -1 : 0, V);
            TURNED[i * 3] = V.x; TURNED[i * 3 + 1] = V.y; TURNED[i * 3 + 2] = V.z;
        }
        // faces turned away from the eye are covered by the rest of a closed model
        boolean cull = Vtx.world && !open && alpha >= 255 && Math.abs(p.determinant3x3()) > 1e-12f;
        float ex = 0, ey = 0, ez = 0, sx = 0, sy = 0, sz = 0;
        if (cull) {
            p.invertAffine(BACK);
            ex = BACK.m30(); ey = BACK.m31(); ez = BACK.m32();
            // how far the eye may move, in the units of the model
            sx = Vtx.SLACK * (float) Math.sqrt(BACK.m00() * BACK.m00() + BACK.m10() * BACK.m10() + BACK.m20() * BACK.m20());
            sy = Vtx.SLACK * (float) Math.sqrt(BACK.m01() * BACK.m01() + BACK.m11() * BACK.m11() + BACK.m21() * BACK.m21());
            sz = Vtx.SLACK * (float) Math.sqrt(BACK.m02() * BACK.m02() + BACK.m12() * BACK.m12() + BACK.m22() * BACK.m22());
        }
        if (ready == null || ready.length != colors.length || readyAccent != accent || readySecond != second || readyAlpha != alpha || readyWash != wash) dye(accent, alpha);
        float[] a = at;
        float m00 = p.m00(), m01 = p.m01(), m02 = p.m02(), m10 = p.m10(), m11 = p.m11(), m12 = p.m12(), m20 = p.m20(), m21 = p.m21(), m22 = p.m22(), m30 = p.m30(), m31 = p.m31(), m32 = p.m32();
        for (int i = 0, n = colors.length; i < n; i++) {
            int o = i * 12, s = sides[i];
            if (cull && switch (s) {
                case 0 -> ex < a[o] - sx; case 1 -> ex > a[o] + sx;
                case 2 -> ey < a[o + 1] - sy; case 3 -> ey > a[o + 1] + sy;
                case 4 -> ez < a[o + 2] - sz; default -> ez > a[o + 2] + sz;
            }) continue;
            int c = ready[i];
            float nx = TURNED[s * 3], ny = TURNED[s * 3 + 1], nz = TURNED[s * 3 + 2];
            for (int k = o; k < o + 12; k += 3) {
                float x = a[k], y = a[k + 1], z = a[k + 2];
                vc.vertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, c, 0.5f, 0.5f, OverlayTexture.DEFAULT_UV, light, nx, ny, nz);
            }
        }
    }
}
