package pl.krs.visuals.effect;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import pl.krs.visuals.render.Vtx;
import pl.krs.visuals.render.Render3D;

import java.util.HashMap;
import java.util.Map;

import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/**
 * Wings with a body, lit by the world: pictures painted pixel by pixel and given a thickness, like the items of the game.
 * Every wing has a few such sheets behind each other. All pictures are original and painted once, on first use.
 */
final class ModelWings {
    static final String[] NAMES = {"Angel", "Raven", "Parrot", "Fire bird", "Dragon wings", "Bat", "Monarch", "Bee", "Copper", "Bones",
            "Shadow", "Galaxy", "Sakura", "Autumn", "Frost", "Magma", "Peacock", "Stained glass", "Demon", "Rainbow", "Sculk", "Pages"};

    /** Maps wing space to the world; see Wings.Wing. */
    interface Space { Vec3d at(double u, double v, double lift); }

    /** A pixel with this in place of its alpha shines in the dark. */
    static final int LIT = 0xFE000000;

    /** Repaints one pixel on every frame; gets and returns a colour of the picture. */
    interface Live { int at(int x, int y, int col, double time); }

    private static final double THICK = 0.042;
    private static final Identifier WHITE = Identifier.of("krsvisuals", "textures/white.png");
    private static final Map<String, Sheet[]> SHEETS = new HashMap<>();

    private ModelWings() {}

    // ------------------------------------------------------------------ drawing

    static void draw(Render3D.Ctx c, Space w, String name, int light, int accent) {
        Sheet[] sheets = SHEETS.computeIfAbsent(name, ModelWings::paint);
        double time = System.nanoTime() / 1e9 % 3600;
        for (Sheet s : sheets) s.draw(c, w, s.glowing ? 0xF000F0 : light, accent, time);
        WingPack.dust(c, w, name, light, time);
        if (name.equals("Fire bird")) {
            double t = System.nanoTime() / 1e9 % 3600;
            for (int k = 0; k < 8; k++) {
                double life = (t * (.4 + .05 * k) + k * .37) % 1, f = k * .618 % 1;
                Vec3d p = w.at(.3 + .9 * f + .05 * Math.sin(t * 3 + k), -.35 + .9 * life, .06 + .1 * life);
                Render3D.glowDot(c, p.x, p.y, p.z, .03 * (1 - .5 * life), (int) (220 * Math.sin(Math.PI * life)) << 24 | 0xFFB03A);
            }
        }
    }

    static final class Sheet {
        final int W, H;
        final double E, LEFT = 0, TOP;
        final int[] px;
        final double lift;
        Live live;
        boolean glowing;
        int alpha = 255;

        Sheet(double lift) { this(lift, 28, 30, 0.058, 0.84); }

        /** A picture of w by h pixels, each e blocks big, whose upper edge is at top. */
        Sheet(double lift, int w, int h, double e, double top) {
            this.lift = lift;
            W = w;
            H = h;
            E = e;
            TOP = top;
            px = new int[w * h];
        }

        int get(int x, int y) { return x < 0 || y < 0 || x >= W || y >= H ? 0 : px[y * W + x]; }

        void draw(Render3D.Ctx c, Space w, int worldLight, int accent, double time) {
            RenderLayer layer = alpha < 255 ? RenderLayers.entityTranslucent(WHITE) : RenderLayers.entityCutoutNoCull(WHITE);
            VertexConsumer vc = c.buffer(layer);
            MatrixStack.Entry m = c.matrices.peek();
            int n = (W + 1) * (H + 1);
            if (near == null) { near = new float[n * 3]; far = new float[n * 3]; known = new int[n]; }
            round++;
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                int col = get(x, y);
                if (col == 0) continue;
                if (live != null) col = live.at(x, y, col, time);
                int light = (col & 0xFF000000) == LIT ? 0xF000F0 : worldLight;
                if ((col & 0xFF000000) == HatModel.ACCENT) col = shade(accent, (col & 255) / 255f);
                col = col & 0xFFFFFF | alpha << 24;
                int a = y * (W + 1) + x, b = a + 1, d = a + W + 1, e = d + 1;
                corner(c, w, a); corner(c, w, b); corner(c, w, d); corner(c, w, e);
                // the edges of the pixel: to the right, down, and through the sheet
                int A = a * 3, B = b * 3, D = d * 3, F = e * 3;
                unit(O, far, A, near, A);
                boolean cull = Vtx.world && alpha >= 255;
                side(vc, m, near, A, near, D, near, F, near, B, col, light, O, -1, cull);
                side(vc, m, far, A, far, B, far, F, far, D, col, light, O, 1, cull);
                boolean l = get(x - 1, y) == 0, r = get(x + 1, y) == 0, t = get(x, y - 1) == 0, u = get(x, y + 1) == 0;
                if (!(l || r || t || u)) continue; // inside the picture there are no edges to draw
                int edge = shadeArgb(col, .8f);
                if (l || r) unit(R, near, B, near, A);
                if (t || u) unit(U, near, D, near, A);
                if (l) side(vc, m, near, A, far, A, far, D, near, D, edge, light, R, -1, cull);
                if (r) side(vc, m, near, B, near, F, far, F, far, B, edge, light, R, 1, cull);
                if (t) side(vc, m, near, A, near, B, far, B, far, A, edge, light, U, -1, cull);
                if (u) side(vc, m, near, D, far, D, far, F, near, F, edge, light, U, 1, cull);
            }
        }

        // corners of the current picture; kept between pictures so they do not have to be made anew
        private float[] near, far;
        private int[] known;
        private int round;
        private static final float[] R = new float[3], U = new float[3], O = new float[3];

        private void corner(Render3D.Ctx c, Space w, int i) {
            if (known[i] == round) return;
            known[i] = round;
            double u = LEFT + i % (W + 1) * E, v = TOP - i / (W + 1) * E;
            Vec3d p = w.at(u, v, lift);
            near[i * 3] = (float) (p.x - c.camera.x); near[i * 3 + 1] = (float) (p.y - c.camera.y); near[i * 3 + 2] = (float) (p.z - c.camera.z);
            p = w.at(u, v, lift + THICK);
            far[i * 3] = (float) (p.x - c.camera.x); far[i * 3 + 1] = (float) (p.y - c.camera.y); far[i * 3 + 2] = (float) (p.z - c.camera.z);
        }

        private static void unit(float[] to, float[] p, int i, float[] q, int j) {
            float x = p[i] - q[j], y = p[i + 1] - q[j + 1], z = p[i + 2] - q[j + 2], l = (float) Math.sqrt(x * x + y * y + z * z);
            if (l < 1e-6f) l = 1;
            to[0] = x / l; to[1] = y / l; to[2] = z / l;
        }

        /** One face; n times way points out of the sheet. */
        private static void side(VertexConsumer vc, MatrixStack.Entry m, float[] pa, int a, float[] pb, int b, float[] pc, int c, float[] pd, int d, int col, int light, float[] n, int way, boolean cull) {
            float nx = n[0] * way, ny = n[1] * way, nz = n[2] * way, ax = pa[a], ay = pa[a + 1], az = pa[a + 2];
            if (cull && ax * nx + ay * ny + az * nz > Vtx.SLACK) return;
            float bx = pb[b] - ax, by = pb[b + 1] - ay, bz = pb[b + 2] - az, cx = pc[c] - ax, cy = pc[c + 1] - ay, cz = pc[c + 2] - az;
            // the game darkens a face seen from behind, so the corners must go round the same way on both wings
            boolean turned = (by * cz - bz * cy) * nx + (bz * cx - bx * cz) * ny + (bx * cy - by * cx) * nz < 0;
            // leaning towards the sky keeps white feathers white on the side away from the sun
            nx *= .35f; ny = ny * .35f + 1; nz *= .35f;
            float l = 1 / (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx *= l; ny *= l; nz *= l;
            if (turned) { put(vc, m, pd, d, col, light, nx, ny, nz); put(vc, m, pc, c, col, light, nx, ny, nz); put(vc, m, pb, b, col, light, nx, ny, nz); put(vc, m, pa, a, col, light, nx, ny, nz); }
            else { put(vc, m, pa, a, col, light, nx, ny, nz); put(vc, m, pb, b, col, light, nx, ny, nz); put(vc, m, pc, c, col, light, nx, ny, nz); put(vc, m, pd, d, col, light, nx, ny, nz); }
        }
        private static void put(VertexConsumer vc, MatrixStack.Entry m, float[] p, int i, int col, int light, float x, float y, float z) { Vtx.put(vc, m, p[i], p[i + 1], p[i + 2], col, light, x, y, z); }

        // ---- painting ----

        /** A straight strip; the width is given along it, the colour by the place along (0-1) and across (-1 to 1). */
        Sheet strip(double u, double v, double deg, double len, Width width, Ink ink) {
            double ca = Math.cos(Math.toRadians(deg)), sa = Math.sin(Math.toRadians(deg));
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                double pu = LEFT + (x + .5) * E - u, pv = TOP - (y + .5) * E - v, s = (pu * ca + pv * sa) / len, o = -pu * sa + pv * ca;
                if (s < 0 || s > 1) continue;
                double half = width.at(s);
                if (Math.abs(o) <= half) put(x, y, ink.at(s, o / half, x, y));
            }
            return this;
        }

        Sheet polygon(double[][] p, Ink ink) {
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                double u = LEFT + (x + .5) * E, v = TOP - (y + .5) * E;
                boolean in = false;
                for (int i = 0, j = p.length - 1; i < p.length; j = i++)
                    if (p[i][1] > v != p[j][1] > v && u < (p[j][0] - p[i][0]) * (v - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
                if (in) put(x, y, ink.at(u, v, x, y));
            }
            return this;
        }

        void put(int x, int y, int col) { if (x >= 0 && y >= 0 && x < W && y < H) px[y * W + x] = col; }

        /** Darkens the pixels at the edge of the picture. */
        Sheet rim(float k) {
            int[] old = px.clone();
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
                int i = y * W + x;
                if (old[i] == 0) continue;
                boolean edge = x == 0 || y == 0 || x == W - 1 || y == H - 1 || old[i - 1] == 0 || old[i + 1] == 0 || old[i - W] == 0 || old[i + W] == 0;
                if (edge) px[i] = shadeArgb(old[i], k);
            }
            return this;
        }
    }

    interface Width { double at(double s); }
    interface Ink { int at(double s, double o, int x, int y); }

    static int shadeArgb(int col, float k) {
        if ((col & 0xFF000000) == HatModel.ACCENT) return HatModel.ACCENT | Math.min(255, Math.round((col & 255) * k));
        return shade(col, k) & 0xFFFFFF | col & 0xFF000000;
    }

    private static void put(VertexConsumer vc, MatrixStack.Entry m, Vec3d p, int col, int light, float x, float y, float z) { Vtx.put(vc, m, (float) p.x, (float) p.y, (float) p.z, col, light, x, y, z); }

    static void quad(VertexConsumer vc, MatrixStack.Entry m, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int col, int light, Vec3d n) {
        // the game darkens a face seen from behind, so the corners must go round the same way on both wings
        boolean turned = b.subtract(a).crossProduct(c.subtract(a)).dotProduct(n) < 0;
        // leaning towards the sky keeps white feathers white on the side away from the sun
        double nx = n.x * .35, ny = n.y * .35 + 1, nz = n.z * .35, l = 1 / Math.sqrt(nx * nx + ny * ny + nz * nz);
        float x = (float) (nx * l), y = (float) (ny * l), z = (float) (nz * l);
        put(vc, m, turned ? d : a, col, light, x, y, z); put(vc, m, turned ? c : b, col, light, x, y, z);
        put(vc, m, turned ? b : c, col, light, x, y, z); put(vc, m, turned ? a : d, col, light, x, y, z);
    }

    // ------------------------------------------------------------------ pictures

    private static Sheet[] paint(String name) {
        return switch (name) {
            case "Raven" -> feathers(false, (row, f, s) -> mix(mix(0x2A2C38, 0x15161D, s), 0x3C3A7A, row == 0 ? .35 * f : .12));
            case "Parrot" -> feathers(false, (row, f, s) -> row == 2 ? mix(0xD92A23, 0xE8452C, s) : row == 1 ? mix(0xF2C12E, 0x58B83A, s) : mix(0x2E86D8, 0x1B3F9E, s));
            case "Fire bird" -> feathers(true, (row, f, s) -> mix(mix(0xFFE27A, 0xFF8A1F, Math.min(1, s * 1.7)), 0xC4231A, Math.max(0, s * 1.6 - .6)));
            case "Dragon wings" -> membrane(0x2B2433, 0x6A2FA0, 0x341650, 0xB79BE0, true);
            case "Bat" -> membrane(0x3A2B22, 0x6B4A36, 0x3D281D, 0x9A7A5E, false);
            case "Monarch" -> monarch();
            case "Bee" -> bee();
            case "Copper" -> copper();
            case "Bones" -> bones();
            case "Angel" -> feathers(false, (row, f, s) -> mix(0xFFFFFF, row == 0 ? 0xC3CEE0 : 0xDDE4EF, s));
            default -> WingPack.paint(name);
        };
    }

    interface Plume { int at(int row, double f, double s); }

    static int mix(int a, int b, double f) { return pl.krs.visuals.util.ColorUtil.lerp(a | 0xFF000000, b | 0xFF000000, (float) Math.max(0, Math.min(1, f))); }

    static double[] arm(double s) { return new double[]{.06 + .98 * s, .06 + .62 * Math.sin(Math.PI * .62 * s) - .10 * s * s}; }

    /** Three rows of feathers, the short ones on top, and the arm above them. */
    static Sheet[] feathers(boolean glowing, Plume plume) {
        double[][] row = {{11, .98, .075}, {9, .58, .078}, {8, .30, .080}};
        Sheet[] out = new Sheet[3];
        for (int r = 0; r < 3; r++) {
            Sheet sheet = out[r] = new Sheet(r * .036);
            sheet.glowing = glowing;
            int n = (int) row[r][0], which = r;
            for (int k = 0; k < n; k++) {
                double f = k / (double) (n - 1);
                double[] base = arm(.05 + .95 * f);
                double deg = -96 + 88 * Math.pow(f, 1.5), len = row[r][1] * (.5 + .5 * Math.min(1, f * 3.5)) * (.55 + .45 * Math.sin(Math.PI * (.18 + .62 * f))), half = row[r][2];
                float own = .93f + .1f * (k % 2);
                sheet.strip(base[0], base[1], deg, len, s -> half * (s > .88 ? .62 : 1), (s, o, x, y) -> {
                    // the shaded lower edge tells the feathers apart
                    float k2 = own * (o < -.35 ? .80f : o > .5 ? 1.06f : 1) * (.95f + .08f * noise(x, y, which));
                    return shade(plume.at(which, f, s), k2);
                });
            }
            if (r == 2) for (int k = 0; k < 24; k++) {
                double[] a = arm(k / 24.0);
                sheet.strip(a[0], a[1] + .02, 20 - 70 * k / 24.0, .10, s -> .05, (s, o, x, y) -> shade(plume.at(2, 0, .1), .94f + .1f * noise(x, y, 5)));
            }
            sheet.rim(.80f);
        }
        return out;
    }

    private static final double[][] FINGERS = {{1.38, .36}, {1.25, -.18}, {.90, -.54}, {.48, -.66}, {.06, -.44}};
    private static final double WU = .46, WV = .62;

    static Sheet[] membrane(int bone, int skin, int deep, int claw, boolean spikes) {
        Sheet back = new Sheet(0), front = new Sheet(.036);
        for (int k = 0; k < FINGERS.length - 1; k++) {
            double[] a = FINGERS[k], b = FINGERS[k + 1];
            // the hem is drawn in between two fingers
            double hu = (a[0] + b[0]) / 2, hv = (a[1] + b[1]) / 2;
            double[] hem = {hu + (WU - hu) * .24, hv + (WV - hv) * .24};
            double[] q1 = {(a[0] + hem[0]) / 2 + (WU - hu) * .05, (a[1] + hem[1]) / 2 + (WV - hv) * .05}, q2 = {(b[0] + hem[0]) / 2 + (WU - hu) * .05, (b[1] + hem[1]) / 2 + (WV - hv) * .05};
            int which = k;
            back.polygon(new double[][]{{WU, WV}, a, q1, hem, q2, b}, (u, v, x, y) -> {
                double d = Math.hypot(u - WU, v - WV) / 1.25;
                return shade(mix(deep, skin, d), (which % 2 == 0 ? 1 : .92f) * (.9f + .18f * noise(x, y, which)) * (noise(x / 2, y / 3, 9) > .8f ? 1.12f : 1));
            });
        }
        back.polygon(new double[][]{{.02, .06}, {WU, WV}, {.06, -.44}}, (u, v, x, y) -> shade(deep, .9f + .2f * noise(x, y, 3)));
        back.rim(.74f);
        bone(front, .02, .02, WU, WV, .062, bone);
        for (double[] f : FINGERS) {
            bone(front, WU, WV, f[0], f[1], .036, bone);
            double d = Math.toDegrees(Math.atan2(f[1] - WV, f[0] - WU));
            if (spikes) front.strip(f[0] - .03 * Math.cos(Math.toRadians(d)), f[1] - .03 * Math.sin(Math.toRadians(d)), d, .10, s -> .035, (s, o, x, y) -> shade(claw, 1));
        }
        front.strip(WU, WV, 72, .20, s -> .045 * (1.2 - s), (s, o, x, y) -> shade(claw, 1.1f - .2f * (float) s));
        return new Sheet[]{back, front};
    }

    static void bone(Sheet sheet, double u0, double v0, double u1, double v1, double half, int col) {
        double len = Math.hypot(u1 - u0, v1 - v0);
        sheet.strip(u0, v0, Math.toDegrees(Math.atan2(v1 - v0, u1 - u0)), len, s -> Math.max(.031, half * (1 - .35 * s)), (s, o, x, y) -> shade(col, (o > .2 ? 1.25f : .95f) * (.92f + .16f * noise(x, y, 2))));
    }

    private static Sheet[] monarch() {
        Sheet back = new Sheet(0), front = new Sheet(.036);
        lobe(front, 40, 50, 1.26, .04);
        lobe(back, -46, 44, .88, -.04);
        return new Sheet[]{back, front};
    }

    /** A rounded wing: dark rim with pale dots, the player's colour inside, dark veins. */
    private static void lobe(Sheet sheet, double mid, double half, double reach, double rootV) {
        for (int y = 0; y < sheet.H; y++) for (int x = 0; x < sheet.W; x++) {
            double u = (x + .5) * sheet.E - .02, v = sheet.TOP - (y + .5) * sheet.E - rootV, r = Math.hypot(u, v), k = (Math.toDegrees(Math.atan2(v, u)) - mid) / half;
            if (Math.abs(k) >= 1) continue;
            double edge = reach * Math.pow(Math.cos(k * Math.PI / 2 * .98), .42), f = r / edge;
            if (f > 1) continue;
            boolean vein = Math.abs((k + 1) * 3.5 - Math.round((k + 1) * 3.5)) * half * 2 / 7 * Math.PI / 180 * r < .022 && f > .18;
            float g = .93f + .12f * noise(x, y, 4);
            int col = f > .84 ? ((x + y * 2) % 5 == 0 && f < .95 ? 0xFFF4F4F0 : shade(0x1C1A20, g * 1.1f)) : vein ? shade(0x26222B, g)
                    : HatModel.accent(Math.min(255, Math.round((f < .35 ? 255 : 225) * g)));
            sheet.put(x, y, col);
        }
    }

    private static Sheet[] bee() {
        Sheet big = new Sheet(.03), small = new Sheet(0);
        big.alpha = 165;
        small.alpha = 150;
        glass(big, 34, 1.28, .27);
        glass(small, -22, .88, .20);
        return new Sheet[]{small, big};
    }

    private static void glass(Sheet sheet, double deg, double len, double half) {
        sheet.strip(.03, .02, deg, len, s -> half * Math.pow(Math.sin(Math.PI * Math.min(1, .06 + .88 * Math.pow(s, .8))), .6), (s, o, x, y) -> {
            boolean vein = Math.abs(o) < .14 || (int) (s * 22) % 6 == 5;
            return vein ? shade(0x8FA9BE, 1) : shade(0xDDEFFA, .96f + .08f * noise(x, y, 1));
        }).rim(.62f);
    }

    private static Sheet[] copper() {
        Sheet plates = new Sheet(0), over = new Sheet(.036);
        double[][] j = {{.06, .04}, {.36, .44}, {.80, .52}};
        for (int k = 0; k < 9; k++) {
            double f = k / 8.0, on = f * 2, i = Math.min(1, Math.floor(on)), s0 = on - i;
            double[] p = j[(int) i], q = j[(int) i + 1];
            int base = k % 3 == 0 ? 0x5BA58B : k % 3 == 1 ? 0xC8694A : 0xB65A3E; // some plates have turned green
            (k % 2 == 0 ? plates : over).strip(p[0] + (q[0] - p[0]) * s0, p[1] + (q[1] - p[1]) * s0, -98 + 100 * Math.pow(f, 1.2), .52 + .42 * Math.sin(Math.PI * (.12 + .62 * f)), s -> .072, (s, o, x, y) ->
                    shade(base, (Math.abs(s - .12) < .05 || Math.abs(s - .88) < .05 ? (Math.abs(o) < .45 ? 1.35f : .72f) : o < -.4 ? .78f : o > .4 ? 1.12f : 1) * (.94f + .12f * noise(x, y, 7))));
        }
        plates.rim(.8f);
        over.rim(.8f);
        Sheet frame = new Sheet(.072);
        for (int i = 0; i < 2; i++) bone(frame, j[i][0], j[i][1], j[i + 1][0], j[i + 1][1], .05, 0x8C9099);
        for (double[] p : j) for (int y = 0; y < frame.H; y++) for (int x = 0; x < frame.W; x++) {
            double r = Math.hypot((x + .5) * frame.E - p[0], frame.TOP - (y + .5) * frame.E - p[1]);
            if (r < .115) frame.put(x, y, r < .045 ? 0xFF4A3A22 : shade(0xE0B04A, r > .085 ? .78f : 1.05f));
        }
        return new Sheet[]{plates, over, frame};
    }

    private static Sheet[] bones() {
        Sheet back = new Sheet(0), front = new Sheet(.036);
        int c = 0xE6E1D0;
        bone(front, .04, .02, WU, WV, .06, c);
        for (int k = 0; k < 5; k++) {
            double[] f = FINGERS[k];
            double mu = WU + (f[0] - WU) * .52 + .05, mv = WV + (f[1] - WV) * .52 + .04;
            Sheet s = k % 2 == 0 ? front : back;
            bone(s, WU, WV, mu, mv, .036, c);
            bone(s, mu, mv, f[0], f[1], .032, c);
            for (double[] p : new double[][]{{mu, mv}, {f[0], f[1]}}) s.strip(p[0] - .05, p[1], 0, .10, q -> .05, (q, o, x, y) -> shade(c, 1.06f));
        }
        front.strip(WU - .07, WV, 0, .14, s -> .07, (s, o, x, y) -> shade(c, 1.08f));
        return new Sheet[]{back.rim(.84f), front.rim(.84f)};
    }
}
