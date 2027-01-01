package pl.krs.visuals.effect;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.carve;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Blocky halos in the style of the game, lit by the world like the player's skin. All designs are original. */
final class ModelHalos {
    static final String[] NAMES = {"Golden halo", "Blaze rods", "Amethyst", "Enchanted books", "Ender eyes",
            "Flower wreath", "Rain cloud", "Block planets"};

    /** Colours of the little lights each model adds. */
    interface Tint { int at(double phase, float alpha); }

    /** Radius of the main ring in model pixels; the unit below makes it follow Size. */
    private static final double RAD = 14.5;

    private final Render3D.Ctx c;
    private final BodyPose pose;
    private final double unit, lift, t;
    private final Quaternionf q;
    private final int light, accent;
    private final Tint tint;

    private ModelHalos(Render3D.Ctx c, BodyPose pose, double size, double lift, double t, Tint tint) {
        this.c = c;
        this.pose = pose;
        this.unit = 0.022 * (size / 0.32);
        this.lift = lift;
        this.t = t;
        // the head's own frame: x to its right, y out of the crown, z behind; the model front is at -z
        this.q = new Quaternionf().setFromNormalized(new Matrix3f(v(pose.headRight), v(pose.headUp), v(pose.headBack)));
        this.light = Fx.light(pose.crown);
        this.accent = tint.at(0, 1f) & 0xFFFFFF;
        this.tint = tint;
    }

    static void draw(Render3D.Ctx c, PlayerEntity p, String name, double size, double lift, Tint tint) {
        BodyPose pose = BodyPose.of(p, c.tickDelta);
        if (pose == null) return;
        ModelHalos m = new ModelHalos(c, pose, size, lift, VisualUtil.now(), tint);
        switch (name) {
            case "Golden halo" -> m.golden();
            case "Blaze rods" -> m.blaze();
            case "Amethyst" -> m.amethyst();
            case "Enchanted books" -> m.books();
            case "Ender eyes" -> m.ender();
            case "Flower wreath" -> m.wreath();
            case "Rain cloud" -> m.cloud();
            case "Block planets" -> m.planets();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ tools

    private static Vector3f v(Vec3d d) { return new Vector3f((float) d.x, (float) d.y, (float) d.z); }

    private Vec3d world(double x, double y, double z) { return pose.head(x * unit, lift + y * unit, z * unit); }

    private Quaternionf yaw(double a) { return new Quaternionf().rotationY((float) a); }

    private void put(HatModel part, double x, double y, double z, Quaternionf local, double grow, int light) {
        if (grow > 0.02) Fx.model(c, part, world(x, y, z), local == null ? q : q.mul(new Quaternionf(local), new Quaternionf()), unit * grow, light, accent, 255);
    }

    private static Quaternionf rot(double x, double y, double z) { return new Quaternionf().rotationY((float) y).rotateX((float) x).rotateZ((float) z); }

    /** Yaw that turns a model's front (negative z) outwards at angle a of the ring. */
    private static double out(double a) { return -Math.PI / 2 - a; }

    // ------------------------------------------------------------------ golden halo

    /** A gold band with a raised ridge, eight long rays with gems at their roots and eight short ones between. */
    private static final HatModel GOLD = carve(24, -1, 2, 24, (x, y, z) -> {
        double r = Math.hypot(x, z), a = Math.atan2(z, x), step = Math.PI / 8;
        int k = (int) Math.round(a / step);
        boolean longRay = Math.floorMod(k, 2) == 0;
        double off = Math.abs(a - k * step) * r;
        if (longRay) {
            double gx = x - Math.cos(k * step) * 15, gz = z - Math.sin(k * step) * 15, g = Math.hypot(gx, gz);
            if (g < 1.6 && y >= 1) return y == 2 ? g < 1.1 ? accent(255) : 0 : g < 1.1 ? accent(210) : shade(0xFFF0B0, 1);
        }
        float n = Voxels.grain(x, y, z, 11) * .08f;
        if (Math.abs(r - 15) < 1.1 && Math.abs(y) <= 1) return shade(y == 1 ? 0xFFE58A : 0xF2B632, 1 + n);
        if (Math.abs(r - 15) < 2.4 && y == 0) return shade(r < 15 ? 0xFFD35A : 0xD9942A, 1 + n);
        double len = longRay ? 7 : 3.6, f = (r - 17) / len;
        if (y == 0 && f >= -.2 && f <= 1 && off < (longRay ? 1.9 : 1.4) * (1 - f) + .35) return mix(0xE8A62E, 0xFFF3BE, f + n);
        return 0;
    });

    private void golden() {
        Quaternionf lean = new Quaternionf().rotationX((float) (-0.3 + 0.05 * Math.sin(t * 0.9))).rotateZ((float) (0.05 * Math.cos(t * 0.7))).rotateY((float) (t * 0.35));
        put(GOLD, 0, 1.5, 0, lean, 1, Fx.FULL);
        for (int i = 0; i < 4; i++) {       // small golden sparks lift off the rays
            double life = (t * 0.4 + i / 4.0) % 1, a = i * 1.7 + Math.floor(t * 0.4 + i / 4.0) * 2.4;
            put(SPARK, Math.cos(a) * 18, 2 + life * 9, Math.sin(a) * 18, rot(t * 2, t * 3 + i, 0), Math.sin(Math.PI * life), Fx.FULL);
        }
    }

    // ------------------------------------------------------------------ blaze rods

    private static final HatModel SPARK = new HatModel().box(-.6, -.6, -.6, .6, .6, .6, (s, u, v, w, h) -> 0xFFFFE48A);
    private static final HatModel EMBER = new HatModel().box(-.7, -.7, -.7, .7, .7, .7, (s, u, v, w, h) -> s == HatModel.Side.TOP ? 0xFFFFD24A : 0xFFF07818);
    private static final HatModel SMOKE = Voxels.ball(1.6, (x, y, z) -> shade(0x3A3634, 1 + Voxels.grain(x, y, z, 5) * .4f));
    private static final HatModel ROD = carve(1, -7, 7, 1, (x, y, z) -> {
        boolean corner = x != 0 && z != 0;
        if (Math.abs(y) == 7 && corner) return 0;
        if (y == 3 || y == -3) return corner ? shade(0xA8560E, 1) : shade(0xC87414, 1);
        float n = noise(x * 3 + z + 9, y + 20, 21);
        if (Math.abs(y) == 7) return shade(0xFFF2A0, 1);
        return corner ? shade(0xE8931E, .9f + n * .2f) : shade(n > .6f ? 0xFFF08A : 0xFFC83A, 1);
    });

    private void blaze() {
        for (int k = 0; k < 6; k++) {       // the upper circle stands, the lower one runs the other way and leans
            double a = t * 0.9 + Math.PI * k / 3, y = 5.5 + 2.2 * Math.sin(t * 1.7 + k * 2.1);
            put(ROD, Math.cos(a) * 14, y, Math.sin(a) * 14, rot(0.12, out(a), 0.16 * Math.sin(t * 1.3 + k)), 1, Fx.FULL);
        }
        for (int k = 0; k < 5; k++) {
            double a = -t * 1.25 + Math.PI * 2 * k / 5, y = 1 + 1.4 * Math.sin(t * 2.1 + k * 1.3);
            put(ROD, Math.cos(a) * 19, y, Math.sin(a) * 19, rot(0, out(a), Math.PI / 2 - 0.35), 0.72, Fx.FULL);
        }
        for (int i = 0; i < 9; i++) {
            double life = (t * 0.55 + i / 9.0) % 1, a = i * 2.4 + Math.floor(t * 0.55 + i / 9.0) * 1.7 + life * 0.8, r = 15 - life * 6;
            boolean smoke = i % 3 == 0;
            put(smoke ? SMOKE : EMBER, Math.cos(a) * r, -3 + life * 19, Math.sin(a) * r, rot(t * 1.5 + i, t * 2 + i, 0), Math.sin(Math.PI * life) * (smoke ? .8 : 1), smoke ? light : Fx.FULL);
        }
    }

    // ------------------------------------------------------------------ amethyst

    /** A ring of geode stone with crystals growing out of it, tall ones between short ones. */
    private static final HatModel GEODE;
    static {
        int n = 16;
        double[][] cr = new double[n][];
        for (int k = 0; k < n; k++) {
            double a = Math.PI * 2 * k / n + (noise(k, 1, 3) - .5) * .2, lean = .25 + .5 * noise(k, 2, 3), tall = k % 4 == 0 ? 13 : k % 2 == 0 ? 8.5 : 5;
            cr[k] = new double[]{Math.cos(a) * 14.5, Math.sin(a) * 14.5, Math.cos(a) * Math.sin(lean), Math.cos(lean), Math.sin(a) * Math.sin(lean), tall + noise(k, 5, 3) * 2, k % 4 == 0 ? 1.9 : 1.45};
        }
        GEODE = carve(23, -3, 15, 23, (x, y, z) -> {
            for (double[] g : cr) {
                double px = x - g[0], pz = z - g[1], h = px * g[2] + y * g[3] + pz * g[4];
                if (h < 0 || h > g[5]) continue;
                double qx = px - g[2] * h, qy = y - g[3] * h, qz = pz - g[4] * h, r = Math.sqrt(qx * qx + qy * qy + qz * qz), f = h / g[5];
                if (r > g[6] * Math.min(1, (g[5] - h) / 3.2 + .15) + .15) continue;
                float side = (float) (1 + (qx * .5 + qz * .3) * .16);        // facets catch the light differently
                return shade(mix(mix(0x54288C, 0xA765E8, f * 1.5), 0xF6DCFF, Math.max(0, f - .55) * 2.1), side);
            }
            double r = Math.hypot(x, z), a = Math.atan2(z, x), edge = 2 + noise((int) (a * 9 + 40), 2, 8) * .9;
            if (Math.hypot(r - 14.5, y * 1.25 + .4) > edge) return 0;
            float s = noise(x * 3 + z + 90, y * 5 + z + 90, 6);
            return s > .8f ? shade(0xB47BE6, 1) : s > .55f ? shade(0x6B4596, 1) : shade(0x453458, .9f + s * .3f);
        });
    }
    private static final HatModel GLEAM = carve(3, -3, 3, 0, (x, y, z) -> x * y == 0 && Math.abs(x) + Math.abs(y) <= 3 ? Math.abs(x) + Math.abs(y) > 2 ? 0xFFE7B8FF : 0xFFFFFFFF : 0);

    private void amethyst() {
        put(GEODE, 0, -1 + 0.8 * Math.sin(t * 1.1), 0, rot(-0.1, t * 0.3, 0), 1, light);
        for (int i = 0; i < 4; i++) {       // four-pointed glints on the tips
            double sc = t * 0.45 + i / 4.0, life = sc - Math.floor(sc);
            double a = Math.PI * 2 * Math.floorMod((int) Math.floor(sc) * 3 + i, 4) / 4 - t * 0.3;
            put(GLEAM, Math.cos(a) * 18.5, 11, Math.sin(a) * 18.5, rot(0, out(a), life * 1.6), Math.pow(Math.sin(Math.PI * life), 3) * .9, Fx.FULL);
        }
    }

    // ------------------------------------------------------------------ enchanted books

    private static final HatModel COVER = new HatModel(), LEAVES = new HatModel(), PAGE = new HatModel(), SPINE = new HatModel();
    private static final HatModel[] RUNES = new HatModel[6];
    static {
        HatModel.Paint leather = (s, u, v, w, h) -> {
            boolean face = s == HatModel.Side.FRONT || s == HatModel.Side.BACK, corner = (u < 2 || u >= w - 2) && (v < 2 || v >= h - 2) && !(u == 1 && v == 1);
            if (face && corner) return shade(0xF2C24A, 1 + noise(u, v, 4) * .15f);
            if (face && (u == 0 || v == 0 || u == w - 1 || v == h - 1)) return shade(0x3E1A5E, 1);
            if (face && Math.abs(u - w / 2) + Math.abs(v - h / 2) < 3) return Math.abs(u - w / 2) + Math.abs(v - h / 2) == 2 ? shade(0xF2C24A, 1) : accent(240);
            return shade(0x6E2F9E, .92f + noise(u, v, 31) * .2f);
        };
        HatModel.Paint page = (s, u, v, w, h) -> {
            if (s != HatModel.Side.FRONT && s != HatModel.Side.BACK) return shade(u % 2 == 0 ? 0xE9DDBC : 0xCDBE97, 1);
            boolean ink = v > 1 && v < h - 2 && v % 2 == 0 && u > 0 && u < w - 1 && noise(u, v, 77) > .28f;
            return ink ? shade(0x8A78A8, 1) : shade(u == 0 || u == w - 1 ? 0xDCCDA4 : 0xF8EFD6, 1);
        };
        COVER.box(0, -6.5, 0, 9.5, 6.5, 0.8, leather);
        LEAVES.box(0.3, -5.7, -1.4, 8.6, 5.7, 0, page);
        PAGE.box(0.3, -5.6, -0.12, 8.4, 5.6, 0.12, page);
        SPINE.box(-0.9, -6.5, -0.2, 0.9, 6.5, 0.9, (s, u, v, w, h) -> v == 2 || v == h - 3 ? shade(0xF2C24A, 1) : shade(0x542279, 1));
        String[][] r = {{"XXX.X", "X...X", "X.XXX", "X....", "XXX.X"}, {"X.X.X", "X.X.X", "XXX.X", "....X", "XXXXX"}, {"..X..", ".X.X.", "X...X", ".XXX.", "..X.."},
                {"XX.XX", "X...X", "..X..", "X...X", "XX.XX"}, {"XXXX.", "...X.", ".XXX.", ".X...", ".XXXX"}, {"X..X.", "XX.X.", "X.XX.", "X..X.", "...XX"}};
        for (int k = 0; k < 6; k++) {
            String[] g = r[k];
            RUNES[k] = carve(2, -2, 2, 0, (x, y, z) -> g[2 - y].charAt(x + 2) == 'X' ? accent(255) : 0);
        }
    }

    private void books() {
        for (int k = 0; k < 3; k++) {
            double a = t * 0.5 + Math.PI * 2 * k / 3, y = 5 + 1.6 * Math.sin(t * 1.3 + k * 2.1), px = Math.cos(a) * 17, pz = Math.sin(a) * 17;
            double open = 0.42 + 0.18 * Math.sin(t * 0.9 + k * 2);          // the covers breathe
            Quaternionf stand = rot(0.22, out(a), 0.08 * Math.sin(t * 1.1 + k));
            put(SPINE, px, y, pz, stand, 1, light);
            for (int side = 0; side < 2; side++) {
                Quaternionf half = side == 0 ? new Quaternionf(stand).rotateY((float) open) : new Quaternionf(stand).rotateZ((float) Math.PI).rotateY((float) open);
                put(COVER, px, y, pz, half, 1, light);
                put(LEAVES, px, y, pz, half, 1, light);
            }
            double flip = (t * 0.55 + k * 0.37) % 1;                        // now and then a page turns over
            if (flip < 0.45) put(PAGE, px, y, pz, new Quaternionf(stand).rotateX(0).rotateY((float) (open + 0.3 + smooth(flip / 0.45) * (Math.PI - 2 * open - 0.6))), 1, light);
            for (int i = 0; i < 3; i++) {   // runes drift from the pages to the head
                double sc = t * 0.42 + i / 3.0 + k * 0.21, life = sc - Math.floor(sc);
                double r = 15 - life * 12, w = a + 0.5 * Math.sin(life * 3 + i * 2);
                put(RUNES[Math.floorMod((int) Math.floor(sc) * 5 + i * 2 + k, 6)], Math.cos(w) * r, y + 3 + 7 * Math.sin(Math.PI * life * .8), Math.sin(w) * r,
                        rot(0, out(w), 0.3 * Math.sin(t * 2 + i)), Math.sin(Math.PI * life) * .72, Fx.FULL);
            }
        }
    }

    private static double smooth(double v) { v = Fx.clamp(v); return v * v * (3 - 2 * v); }

    // ------------------------------------------------------------------ ender eyes

    private static HatModel eye(boolean open) {
        return Voxels.ball(4.6, (x, y, z) -> {
            float n = Voxels.grain(x, y, z, 40);
            double r = Math.hypot(x, y);
            if (z < 0 && open) {
                if (Math.abs(x) < 1 && Math.abs(y) <= 2 && z < -2) return 0xFF061410;
                if (x == -1 && y == 2 && z < -2) return 0xFFFFFFFF;
                if (r < 2.4) return shade(0xD8F27A, 1 + n * .2f);
                if (r < 3.4) return shade(0x5FD08A, 1 + n * .2f);
            }
            if (z < 0 && !open && Math.abs(y) < 1 && r < 4) return shade(0x0C2A22, 1);
            return shade(n > .3f ? 0x2F9C80 : n < -.25f ? 0x124438 : 0x1D6E5A, 1);
        });
    }

    private static final HatModel EYE = eye(true), SHUT = eye(false);
    private static final HatModel PORTAL = new HatModel().box(-.6, -.6, -.6, .6, .6, .6, (s, u, v, w, h) -> s == HatModel.Side.TOP ? 0xFFE59BFF : 0xFF9A35DC);

    private void ender() {
        for (int k = 0; k < 5; k++) {
            double a = t * 0.55 + Math.PI * 2 * k / 5, y = 4 + 1.8 * Math.sin(t * 1.5 + k * 2.3), blink = (t * 0.28 + k * 0.37) % 1;
            // each eye glances around: holds a direction, then moves quickly to the next
            double g = t * 0.7 + k * 0.6, f = smooth((g - Math.floor(g)) * 5);
            double yaw = glance((int) Math.floor(g), k) * (1 - f) + glance((int) Math.floor(g) + 1, k) * f, up = glance((int) Math.floor(g) + 7, k) * (1 - f) + glance((int) Math.floor(g) + 8, k) * f;
            put(blink < 0.045 ? SHUT : EYE, Math.cos(a) * 15.5, y, Math.sin(a) * 15.5, rot(up * .5, out(a) + yaw, 0), 1.05, Fx.FULL);
        }
        for (int i = 0; i < 12; i++) {      // portal dust is drawn into the eyes
            double sc = t * 0.6 + i / 12.0, life = 1 - (sc - Math.floor(sc)), a = t * 0.55 + Math.PI * 2 * (i % 5) / 5, w = i * 2.4 + Math.floor(sc);
            put(PORTAL, Math.cos(a) * 15.5 + Math.cos(w) * life * 9, 4 + Math.sin(w * 1.7) * life * 8, Math.sin(a) * 15.5 + Math.sin(w) * life * 9,
                    rot(t + i, t * 2, 0), Math.sin(Math.PI * life), Fx.FULL);
        }
    }

    private static double glance(int n, int k) { return (noise(n + 50, k, 44) - .5) * 1.5; }

    // ------------------------------------------------------------------ flower wreath

    /** Two twigs wound around each other. */
    private static final HatModel VINE = carve(18, -2, 2, 18, (x, y, z) -> {
        double r = Math.hypot(x, z), a = Math.atan2(z, x);
        for (int k = 0; k < 2; k++) {
            double w = a * 7 + k * Math.PI;
            if (Math.hypot(r - 14.5 - Math.cos(w) * 1.3, y - Math.sin(w) * 1.3) < 1.05) return shade(k == 0 ? 0x7A5A34 : 0x55752E, 1 + Voxels.grain(x, y, z, 5) * .25f);
        }
        return 0;
    });
    private static final HatModel WING = carve(7, 0, 0, 5, (x, y, z) -> {      // the right half of a butterfly
        if (x < 1) return 0;
        double fore = Math.hypot((x - 3.6) / 3.3, (z + 1.9) / 2.7), hind = Math.hypot((x - 2.8) / 2.4, (z - 2.2) / 2.3), d = Math.min(fore, hind);
        if (d > 1) return 0;
        return d > .72 ? shade(0x231A2E, 1) : x == 4 && z == -2 || x == 3 && z == 2 ? 0xFFFFFFFF : accent(fore < hind ? 255 : 215);
    });
    private static final HatModel BODY = carve(1, 0, 0, 4, (x, y, z) -> x == 0 && z > -4 || Math.abs(x) == 1 && z == -4 ? shade(0x2A2030, 1) : 0);

    private void wreath() {
        double turn = t * 0.16;
        put(VINE, 0, 0, 0, yaw(-turn), 1, light);
        for (int k = 0; k < 20; k++) {
            double a = Math.PI * 2 * k / 20 + turn, r = 14.5 + (k % 2 == 0 ? 1.8 : -1.8);
            put(Voxels.LEAF, Math.cos(a) * r, (k % 3 - 1) * 1.1, Math.sin(a) * r, rot(0, -a + (k % 2 == 0 ? .7 : 2.4), .35 + .1 * Math.sin(t * 1.4 + k)), .95, light);
        }
        for (int k = 0; k < 10; k++) {      // flowers look up and outwards and sway a little
            double a = Math.PI * 2 * k / 10 + turn, sway = 0.09 * Math.sin(t * 1.2 + k * 1.7);
            put(Voxels.FLOWERS[k % 6], Math.cos(a) * 15.5, 1.9 + (k % 2) * .8, Math.sin(a) * 15.5, rot(-.62 - (k % 3) * .16 + sway, out(a), sway), k % 2 == 0 ? .92 : .76, light);
        }
        for (int k = 0; k < 2; k++) {       // two butterflies visit the flowers
            double a = -t * 0.55 + k * 2.6, r = 21 + 3 * Math.sin(t * 0.9 + k), y = 9 + 4 * Math.sin(t * 1.3 + k * 2), flap = .25 + .95 * Math.abs(Math.sin(t * 8 + k));
            Quaternionf fly = rot(-.35, -a, 0.25);
            for (int s = 0; s < 2; s++) put(WING, Math.cos(a) * r, y, Math.sin(a) * r, s == 0 ? new Quaternionf(fly).rotateZ((float) flap) : new Quaternionf(fly).rotateZ((float) (Math.PI - flap)), .72, light);
            put(BODY, Math.cos(a) * r, y, Math.sin(a) * r, fly, .72, light);
        }
    }

    // ------------------------------------------------------------------ rain cloud

    private static HatModel cloud(double[][] b, int seed) {
        return carve(17, -5, 8, 12, (x, y, z) -> {
            boolean in = false;
            for (double[] e : b) if (Math.pow((x - e[0]) / e[3], 2) + Math.pow((y - e[1]) / (y < e[1] ? e[4] * .6 : e[4]), 2) + Math.pow((z - e[2]) / e[5], 2) <= 1) in = true;
            return in ? shade(mix(0x67728A, 0xEEF4FF, (y + 5) / 12.0), 1 + Voxels.grain(x / 2, y / 2, z / 2, seed) * .09f) : 0;
        });
    }

    private static final HatModel STORM = cloud(new double[][]{{0, 0, 0, 9, 7.6, 7.5}, {-8, -1, 1, 6.5, 5, 6}, {8.5, -1.2, -1, 6.5, 4.8, 6}, {3.5, 1, -5, 6, 5, 5}, {-4, 0, 5, 6.5, 4.6, 5.5}, {-13, -2, 0, 3.8, 3, 4}, {13, -2, 1, 3.6, 2.8, 4}}, 61);
    private static final HatModel WISP = cloud(new double[][]{{0, 0, 0, 5, 3.6, 4}, {4.5, -.6, 1, 3.6, 2.4, 3}, {-4, -.6, 0, 3.4, 2.2, 3}}, 62);
    private static final HatModel DROP = carve(1, -1, 2, 1, (x, y, z) -> Math.abs(x) + Math.abs(z) > (y < 1 ? 1 : 0) ? 0 : shade(y == 2 ? 0xCDEBFF : y == 1 ? 0x8CC8F5 : 0x4E94E0, 1));
    private static final HatModel FLASH = carve(4, -7, 4, 0, (x, y, z) -> {
        int m = y >= 1 ? (4 - y) / 2 - 1 : y >= -1 ? -(y + 1) + 2 : (-2 - y) / 2 - 1;       // two bends
        int d = x + m;
        return d == 0 || d == 1 && y > -6 || d == -1 && y < 3 && y > -4 ? d == 0 ? 0xFFFFFBD0 : 0xFFFFD83A : 0;
    });

    private void cloud() {
        double bob = 1.1 * Math.sin(t * 0.9);
        put(STORM, 0, 13 + bob, 0, rot(0, .12 * Math.sin(t * .4), .03 * Math.sin(t * 1.1)), 1, light);
        put(WISP, -13 + 2 * Math.sin(t * .5), 19 + bob, 5, rot(0, .4, 0), .9, light);
        put(WISP, 14 + 2 * Math.cos(t * .4), 9 + bob * .5, -6, rot(0, 2.6, 0), .8, light);
        for (int i = 0; i < 16; i++) {
            double sc = t * 1.15 + noise(i, 1, 9) * 5, life = sc - Math.floor(sc);
            int turn = (int) Math.floor(sc);
            double x = (noise(i, turn, 65) - .5) * 23, z = (noise(i, turn, 66) - .5) * 15, end = Math.abs(x) < 9 && Math.abs(z) < 9 ? -3 : -13;
            put(DROP, x, 8 + (end - 8) * life * life, z, null, life > .93 ? 0 : Math.min(1, life * 6), light);
            if (life < .3 && end > -5) for (int j = 0; j < 3; j++) {   // splashes on the hair
                double w = j * 2.1 + i, g = life / .3;
                double ox = (noise(i, turn - 1, 65) - .5) * 23, oz = (noise(i, turn - 1, 66) - .5) * 15;
                if (Math.abs(ox) < 9 && Math.abs(oz) < 9) put(DROP, ox + Math.cos(w) * 2.4 * g, -3 + 2.6 * Math.sin(Math.PI * g), oz + Math.sin(w) * 2.4 * g, null, .5 * (1 - g), light);
            }
        }
        double f = t % 5.5, b = f < 0.5 ? Math.sin(Math.PI * f / 0.5) : 0;     // one soft flash now and then
        if (b > 0.02) {
            put(FLASH, 5, 2.5, -4, rot(0, .5, 0), .4 + .75 * Math.min(1, b * 1.6), Fx.FULL);
            Vec3d at = world(3, 10, -2);
            Render3D.glowDot(c, at.x, at.y, at.z, 14 * unit, (int) (70 * b) << 24 | 0xCFE4FF);
        }
    }

    // ------------------------------------------------------------------ block planets

    private static final HatModel SUN = Voxels.ball(5.4, (x, y, z) -> {
        double n = Voxels.field(x, y, z, .75, 3);
        return shade(n > .75 ? 0xFFF6C0 : n > .1 ? 0xFFD24A : n > -.8 ? 0xFFA826 : 0xF27A18, 1);
    });
    private static final HatModel EARTH = Voxels.ball(4.3, (x, y, z) -> {
        if (Math.abs(y) == 4) return shade(0xF4FAFF, 1);
        double n = Voxels.field(x, y, z, .62, 1);
        return shade(n > .75 ? 0x8A7A48 : n > .2 ? 0x4FA83E : n > .02 ? 0xE2D08A : n > -.6 ? 0x2F74D8 : 0x2258B4, 1);
    });
    private static final HatModel WEATHER = Voxels.ball(5.2, (x, y, z) -> x * x + y * y + z * z > 18.6 && Voxels.field(x, y * 1.8, z, .8, 7) > .95 ? shade(0xFFFFFF, 1) : 0);
    private static final HatModel MARS = Voxels.ball(3.2, (x, y, z) -> {
        double n = Voxels.field(x, y, z, .9, 5);
        return y == 3 ? shade(0xF2E4DA, 1) : shade(n > .5 ? 0xE88A54 : n > -.5 ? 0xC95E33 : 0x94401F, 1);
    });
    private static final HatModel SATURN = Voxels.ball(4.1, (x, y, z) -> shade(new int[]{0xB98F56, 0xE8CE94, 0xD6B273, 0xF2DFB0, 0xC9A163, 0xEBD39C, 0xD9B87C, 0xB98F56, 0xC9A163}[y + 4], 1));
    private static final HatModel RINGS = carve(9, 0, 0, 9, (x, y, z) -> {
        double r = Math.hypot(x, z);
        return r < 5.4 || r > 9.2 || r > 7 && r < 7.7 ? 0 : shade(r < 6.3 ? 0xA68E68 : r < 7 ? 0xDCC79C : 0xC2AB80, 1);
    });
    private static final HatModel NEPTUNE = Voxels.ball(3.3, (x, y, z) -> shade(x > 0 && z < 0 && y == 0 ? 0x274BB0 : y % 2 == 0 ? 0x4F86F0 : 0x6BA4FF, 1));
    private static final HatModel MOON = Voxels.ball(1.6, (x, y, z) -> shade(noise(x + 5, y + z * 3 + 9, 4) > .6f ? 0x9C9CA6 : 0xD2D2DA, 1));

    private void planets() {
        put(SUN, 0, 11, 0, rot(.2, t * .4, 0), 1 + .03 * Math.sin(t * 2.2), Fx.FULL);
        Vec3d s = world(0, 11, 0);
        Render3D.glowDot(c, s.x, s.y, s.z, 11 * unit, 0x50FFB640);
        HatModel[] set = {MARS, EARTH, SATURN, NEPTUNE};
        double[] far = {10.5, 16, 23, 28.5}, speed = {1.15, .75, .48, .36}, tilt = {.12, -.1, .16, -.06};
        for (int k = 0; k < 4; k++) {
            double a = t * speed[k] + k * 1.9, x = Math.cos(a) * far[k], z = Math.sin(a) * far[k], y = 11 + x * tilt[k] + z * .12;
            put(set[k], x, y, z, rot(.3, t * (.9 - k * .12), 0), 1, light);
            if (k == 1) {
                put(WEATHER, x, y, z, rot(.3, t * .55, 0), 1, light);
                put(MOON, x + Math.cos(t * 2.1) * 7.5, y + 1.4 * Math.sin(t * 2.1), z + Math.sin(t * 2.1) * 7.5, yaw(-t * 2.1), 1, light);
            }
            if (k == 2) put(RINGS, x, y, z, rot(.42, t * .2, .18), 1, light);
        }
    }
}
