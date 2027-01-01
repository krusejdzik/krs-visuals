package pl.krs.visuals.effect;

import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Render3D;

import static pl.krs.visuals.effect.HatModel.accent;
import static pl.krs.visuals.effect.HatModel.carve;
import static pl.krs.visuals.effect.HatModel.mix;
import static pl.krs.visuals.effect.HatModel.noise;
import static pl.krs.visuals.effect.HatModel.shade;

/** Blocky auras in the style of the game's own textures: solid pieces painted pixel by pixel, lit by the world.
 *  All designs are original, the models are built once, and everything is a function of time. */
final class ModelAuras {
    static final String[] NAMES = {"Cherry petals", "Ore orbit", "Souls", "Music notes", "Hearts", "Redstone", "Bubbles", "Snowstorm"};

    /** Size of one model pixel in blocks. */
    private static final double PIXEL = 0.025;

    private ModelAuras() {}

    static void draw(Render3D.Ctx c, String name, Vec3d f, double tall, double s, double t, double pieces, int accent) {
        switch (name) {
            case "Ore orbit" -> oreOrbit(c, f, tall, s, t);
            case "Souls" -> souls(c, f, tall, s, t, pieces);
            case "Music notes" -> notes(c, f, tall, s, t, pieces, accent);
            case "Hearts" -> hearts(c, f, tall, s, t, pieces);
            case "Redstone" -> redstone(c, f, tall, s, t, pieces);
            case "Bubbles" -> bubbles(c, f, tall, s, t, pieces);
            case "Snowstorm" -> snowstorm(c, f, tall, s, t, pieces);
            default -> petals(c, f, tall, s, t, pieces);
        }
    }

    // ------------------------------------------------------------------ shared helpers

    /** Intensity turns into a number of pieces. */
    private static int count(int base, double pieces) { return Math.max(2, (int) Math.round(base * (0.35 + 0.65 * pieces))); }

    private static double hash(double n) {
        double v = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return v - Math.floor(v);
    }

    /** 0 at both ends of a piece's cycle, so nothing pops. */
    private static double env(double y) { return Math.pow(Math.max(0, Math.sin(Math.PI * y)), 0.45); }

    private static Quaternionf rot(double x, double y, double z) { return new Quaternionf().rotationXYZ((float) x, (float) y, (float) z); }

    /** Yaw that turns the model's front (negative z) towards the camera. */
    private static Quaternionf facing(Render3D.Ctx c, Vec3d at) {
        return new Quaternionf().rotationY((float) Math.atan2(at.x - c.camera.x, at.z - c.camera.z));
    }

    private static Vec3d ring(Vec3d f, double a, double r, double y) { return new Vec3d(f.x + Math.cos(a) * r, f.y + y, f.z + Math.sin(a) * r); }

    private static void put(Render3D.Ctx c, HatModel m, Vec3d at, Quaternionf q, double grow, boolean lit, int accent) {
        if (grow > 0.03) Fx.model(c, m, at, q, PIXEL * grow, lit ? Fx.FULL : Fx.light(at), accent, 255);
    }

    private static int turn(double life) { return (int) Math.floor(life); }

    // ------------------------------------------------------------------ cherry petals

    private static void petals(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        int n = count(20, pieces);
        for (int k = 0; k < n; k++) {       // petals sail down, rocking like real ones: flat, tilt, slide, flat
            double life = t * (0.14 + 0.07 * hash(k + 3)) + hash(k * 9 + 1), y = life - Math.floor(life), id = k + turn(life) * 31;
            double rock = Math.sin(t * 2.1 + k * 1.7), a = hash(id * 7 + 2) * Math.PI * 2 + y * 2.4 + rock * 0.13, r = s * (0.62 + 0.42 * hash(id * 3 + 5));
            Vec3d at = ring(f, a, r, tall * 1.3 * (1 - y) + 0.03 * Math.abs(rock));
            put(c, Voxels.PETALS[k % 3], at, rot(rock * .8, hash(id) * 6.28 + t * .7, Math.cos(t * 2.1 + k) * .5), (0.75 + 0.35 * hash(k + 8)) * env(y), false, 0);
        }
        int m = count(5, pieces);
        for (int k = 0; k < m; k++) {       // whole blossoms spin slowly around the body
            double a = t * 0.55 + Math.PI * 2 * k / m, y = tall * (0.32 + 0.42 * hash(k + 60)) + 0.09 * Math.sin(t * 1.2 + k * 2);
            put(c, Voxels.BLOSSOM, ring(f, a, s * .82, y), rot(-1.0 + .25 * Math.sin(t + k), -Math.PI / 2 - a, t * .8 + k), .85, false, 0);
        }
        for (int k = 0; k < 9; k++) {       // a few lie at the feet and are swept along
            double a = t * 0.9 + k * Math.PI * 2 / 9 + .4 * Math.sin(t * .8 + k), r = s * (0.7 + 0.16 * Math.sin(k * 2.4 + t * .6));
            put(c, Voxels.PETALS[(k + 1) % 3], ring(f, a, r, 0.03 + 0.05 * Math.pow(Math.max(0, Math.sin(t * 1.8 + k * 1.3)), 2)), rot(.2 * Math.sin(t * 3 + k), k + t, 0), .7, false, 0);
        }
    }

    // ------------------------------------------------------------------ ore orbit

    private static final HatModel PEBBLE = Voxels.cube(1, y -> y > 0 ? 0x9A9A9A : 0x747474);

    private static void oreOrbit(Render3D.Ctx c, Vec3d f, double tall, double s, double t) {
        for (int k = 0; k < 6; k++) {       // two tilted circles running against each other
            boolean low = k % 2 == 0;
            double a = (low ? t * 0.9 : -t * 0.75) + Math.PI * 2 * k / 6, lean = low ? .34 : -.4;
            Vec3d at = ring(f, a, s * .85, tall * .52 + Math.sin(a + (low ? 0 : 1.2)) * lean * s + 0.03 * Math.sin(t * 2 + k));
            put(c, Voxels.ORES[k], at, rot(t * .5 + k, t * .8 + k * 2, .3), 1.05, false, 0);
            double g = (t * 0.6 + k * 0.37) % 1;
            if (g < .35) {                  // a glint runs over the gems
                double b = Math.sin(Math.PI * g / .35);
                Render3D.glowDot(c, at.x, at.y, at.z, .2, (int) (80 * b) << 24 | GEMS[k]);
            }
            for (int j = 1; j < 4; j++) {   // stone chips follow
                double w = a - (low ? 1 : -1) * j * .16;
                put(c, PEBBLE, ring(f, w, s * .85, tall * .52 + Math.sin(w + (low ? 0 : 1.2)) * lean * s), rot(t * 2 + j, t + k, 0), .62 - j * .13, false, 0);
            }
        }
    }

    private static final int[] GEMS = {0x7CFFF2, 0x6BFFA0, 0xFFE27A, 0xFF6A58, 0x7FA2FF, 0xFFB07A};

    // ------------------------------------------------------------------ souls

    /** A small hooded ghost; the hem is ragged and the tail follows in pieces. */
    private static final HatModel SOUL = carve(4, -5, 5, 4, (x, y, z) -> {
        double wide = y >= 1 ? 4.4 * Math.sqrt(Math.max(0, 1 - Math.pow((y - 1) / 4.6, 2))) : 4.1 - (y < -2 ? (-2 - y) * .55 : 0);
        double r = Math.hypot(x, z * 1.15);
        if (r > wide || y < -3 && Math.floorMod(x * 3 + z * 5 + 40, 4) < -y - 3) return 0;
        if (z < 0 && r > wide - 1.5) {
            if (Math.abs(Math.abs(x) - 2) < .6 && (y == 1 || y == 2)) return y == 2 && x < 0 || y == 2 ? 0xFF0B3440 : 0xFF062028;
            if (Math.abs(x) <= 1 && y == -1 || x == 0 && y == -2) return 0xFF0A2C36;
        }
        return shade(mix(0x2FA8B8, 0xD6FFFA, (y + 4) / 8.5), 1 + Voxels.grain(x, y, z, 12) * .1f);
    });
    private static final HatModel TAIL = Voxels.ball(2.1, (x, y, z) -> shade(0x3DB9C6, 1 + y * .08f));
    /** A tongue of blue fire. */
    private static final HatModel FLAME = carve(2, 0, 8, 2, (x, y, z) -> {
        double r = Math.abs(x) + Math.abs(z), w = y < 2 ? 2.2 : 2.6 - (y - 2) * .42;
        return r > w ? 0 : shade(mix(0xE8FFFF, 0x1E8FC8, y / 8.0 + r * .16), 1);
    });

    private static void souls(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        int n = count(5, pieces);
        for (int k = 0; k < n; k++) {
            double a = -t * 0.5 + Math.PI * 2 * k / n, r = s * (0.84 + 0.1 * Math.sin(t * 0.9 + k * 2)), y = tall * (0.5 + 0.28 * Math.sin(t * 0.7 + k * 2.4));
            Vec3d at = ring(f, a, r, y);
            // it looks where it floats, now and then it turns to the viewer
            double look = Math.pow(Math.max(0, Math.sin(t * 0.45 + k * 1.9)), 3);
            Quaternionf way = rot(0, -a, 0), q = way.slerp(facing(c, at), (float) look).rotateZ((float) (.14 * Math.sin(t * 1.6 + k))).rotateX(-.12f);
            put(c, SOUL, at, q, 1.05 + .05 * Math.sin(t * 2.4 + k), true, 0);
            for (int j = 1; j < 5; j++) {
                double w = a + j * .1;
                put(c, TAIL, ring(f, w, r, y - .1 - j * .035 + .03 * Math.sin(t * 4 - j + k)), rot(t + j, t, 0), .95 - j * .19, true, 0);
            }
        }
        int m = count(12, pieces);
        for (int k = 0; k < m; k++) {       // soul fire licks around the feet
            double a = Math.PI * 2 * k / m + hash(k) * .3, h = .5 + .35 * Math.sin(t * 5.2 + k * 2.3) + .2 * Math.sin(t * 8.1 + k);
            Vec3d at = ring(f, a, s * (.86 + .08 * hash(k + 5)), .01);
            Fx.model(c, FLAME, at, rot(.1 * Math.sin(t * 4 + k), a, .12 * Math.sin(t * 5 + k)), PIXEL * (.85 + .55 * Math.max(0, h)), Fx.FULL, 0, 255);
        }
    }

    // ------------------------------------------------------------------ music notes

    private static final int[] TONES = {0x6BE04B, 0xF5D13C, 0xF58A32, 0xEF4A6B, 0xC45BF0, 0x5A78F5, 0x35C4E8};
    private static final HatModel[] NOTES = new HatModel[TONES.length], PAIRS = new HatModel[TONES.length];
    static { for (int k = 0; k < TONES.length; k++) { NOTES[k] = Voxels.note(TONES[k]); PAIRS[k] = Voxels.pair(TONES[k]); } }

    private static void notes(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces, int accent) {
        int n = count(9, pieces);
        double beat = Math.pow(Math.abs(Math.cos(t * Math.PI)), 6);
        for (int k = 0; k < n; k++) {       // a melody climbs in a spiral, every note hops on the beat
            double life = t * 0.13 + k / (double) n, y = life - Math.floor(life), a = y * Math.PI * 3 + t * .25;
            int id = Math.floorMod(k + turn(life) * n, TONES.length);
            double hop = .05 * Math.abs(Math.sin(t * Math.PI + k * .5));
            Vec3d at = ring(f, a, s * (0.78 + .12 * y), tall * (0.05 + 1.1 * y) + hop);
            put(c, k % 3 == 0 ? PAIRS[id] : NOTES[id], at, facing(c, at).rotateY((float) (.5 * Math.sin(t * 1.4 + k))).rotateZ((float) (.22 * Math.sin(t * Math.PI + k))), (.85 + .12 * beat) * env(y), true, 0);
        }
        for (int j = 0; j < 2; j++) {       // two records spin beside the player
            double a = -t * 0.6 + j * Math.PI, y = tall * (.42 + .2 * j) + .05 * Math.sin(t * 1.5 + j * 2);
            put(c, Voxels.DISC, ring(f, a, s * .95, y), rot(1.05 + .15 * Math.sin(t + j), Math.PI / 2 - a, .2).rotateY((float) (t * 3.5)), .95, false, accent);
        }
    }

    // ------------------------------------------------------------------ hearts

    private static void hearts(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        double b = t * 1.15 % 1, pump = Math.exp(-b * 9) + .65 * Math.exp(-Math.pow((b - .22) * 11, 2));     // two thumps, then rest
        int n = count(4, pieces);
        for (int k = 0; k < n; k++) {       // big hearts circle and beat
            double a = t * 0.6 + Math.PI * 2 * k / n, y = tall * .55 + .16 * Math.sin(t * 1.1 + k * Math.PI);
            Vec3d at = ring(f, a, s * .86, y);
            put(c, k == 0 ? Voxels.GOLD_HEART : Voxels.HEART, at, facing(c, at).rotateY((float) (.6 * Math.sin(t * .8 + k))).rotateZ((float) (.08 * Math.sin(t * 2 + k))), 1.05 + .24 * pump, false, 0);
        }
        int m = count(8, pieces);
        for (int k = 0; k < m; k++) {       // little ones rise like bubbles
            double life = t * (0.2 + 0.08 * hash(k + 6)) + hash(k * 3 + 2), y = life - Math.floor(life), id = k + turn(life) * 17;
            double a = hash(id * 5 + 1) * Math.PI * 2 + .35 * Math.sin(t * 1.7 + k), r = s * (0.55 + 0.3 * hash(id * 9 + 4));
            Vec3d at = ring(f, a, r, tall * (0.05 + 1.2 * y));
            put(c, Voxels.HEART, at, facing(c, at).rotateZ((float) (.25 * Math.sin(t * 2.2 + k * 2.4))), (.42 + .2 * hash(k + 7)) * env(y), false, 0);
        }
    }

    // ------------------------------------------------------------------ redstone

    private static final HatModel TORCH = carve(2, -7, 5, 2, (x, y, z) -> {
        int r = Math.max(Math.abs(x), Math.abs(z));
        if (y <= 1) return r > 1 || Math.abs(x) + Math.abs(z) > 1 ? 0 : shade(y % 3 == 0 ? 0x6B4A28 : 0x94703F, 1 + Voxels.grain(x, y, z, 6) * .2f);
        if (r > (y == 5 ? 1 : 2) || r == 2 && Math.abs(x) == Math.abs(z)) return 0;
        return shade(y == 5 || y == 4 && r < 2 ? 0xFFD0B0 : y == 2 ? 0xB01208 : 0xFF3A20, 1);
    });
    private static final HatModel DUST = new HatModel().box(-1.6, 0, -1.6, 1.6, .7, 1.6, (s, u, v, w, h) -> accent(s == HatModel.Side.TOP ? 200 + (int) (55 * noise(u, v, 3)) : 170));
    private static final HatModel GRIT = new HatModel().box(-.7, -.7, -.7, .7, .7, .7, (s, u, v, w, h) -> 0xFFFF4A2A);

    private static HatModel lamp(boolean on) {
        return carve(5, -5, 5, 5, (x, y, z) -> {
            int[] d = {Math.abs(x), Math.abs(y), Math.abs(z)};
            int edge = (d[0] == 5 ? 1 : 0) + (d[1] == 5 ? 1 : 0) + (d[2] == 5 ? 1 : 0);
            if (edge == 0) return d[0] == 4 || d[1] == 4 || d[2] == 4 ? shade(on ? 0xFFC860 : 0x5A3A20, 1) : 0;     // glass, one cube deeper
            if (edge > 1) return shade(on ? 0x9A6A34 : 0x4A3220, 1);
            int u = d[0] == 5 ? z : x, v = d[1] == 5 ? z : y;
            if (Math.abs(u) == Math.abs(v) || u == 0 && v == 0) return shade(on ? 0xE8A648 : 0x6B4526, 1);           // the lattice
            return Math.abs(u) + Math.abs(v) < 3 ? 0 : shade(on ? 0xFFF0B8 : 0x7A5230, 1);
        });
    }

    private static final HatModel LIT = lamp(true), DARK = lamp(false);

    private static void redstone(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        int n = 36;
        double signal = t * 0.45 % 1;
        for (int k = 0; k < n; k++) {       // a circuit on the ground; the signal runs around and fades behind itself
            double a = Math.PI * 2 * k / n, behind = (signal - k / (double) n + 1) % 1, power = Math.pow(1 - behind, 2.2);
            double r = s * .86 + (k % 6 == 0 ? .05 : 0);
            put(c, DUST, ring(f, a, r, .012), rot(0, -a, 0), .82 + .22 * power, power > .3, mix(0x5A0A06, 0xFF3A1E, power));
        }
        for (int k = 0; k < 3; k++) {       // lamps light up when the signal passes under them
            double a = Math.PI * 2 * k / 3, behind = (signal - k / 3.0 + 1) % 1;
            boolean on = behind < .3;
            Vec3d at = ring(f, a, s * .9, tall * .42 + .05 * Math.sin(t * 1.6 + k * 2) + .08 * Math.exp(-behind * 12));
            put(c, on ? LIT : DARK, at, rot(.2, t * .5 + k, .12), .98 + .12 * Math.exp(-behind * 14), on, 0);
            if (on) Render3D.glowDot(c, at.x, at.y, at.z, .34, (int) (70 * (1 - behind / .3)) << 24 | 0xFFB850);
        }
        for (int k = 0; k < 3; k++) {
            double a = -t * 0.8 + Math.PI * 2 * k / 3;
            Vec3d at = ring(f, a, s * .74, tall * .8 + .07 * Math.sin(t * 1.9 + k * 2.1));
            put(c, TORCH, at, rot(.18 * Math.sin(t * 1.3 + k), -a, .2), 1, true, 0);
            Render3D.glowDot(c, at.x, at.y + PIXEL * 4, at.z, .16, 0x46FF3A20);
        }
        int m = count(12, pieces);
        for (int k = 0; k < m; k++) {       // sparks jump out of the wire
            double life = t * (0.5 + 0.3 * hash(k + 3)) + hash(k * 7 + 2), y = life - Math.floor(life), a = hash(k * 11 + turn(life) * 5 + 4) * Math.PI * 2;
            put(c, GRIT, ring(f, a, s * (.86 + .1 * y), .04 + .42 * Math.sin(Math.PI * y) * hash(k + turn(life))), rot(t * 3 + k, t * 2, 0), env(y) * .8, true, 0);
        }
    }

    // ------------------------------------------------------------------ bubbles

    private static HatModel fish(int body, int band, int fin) {
        return carve(2, -4, 5, 6, (x, y, z) -> {
            double half = 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow((z + .5) / 5.4, 2)));
            if (Math.abs(y) <= half) {
                double thick = 1.9 * Math.sqrt(Math.max(0, 1 - Math.pow(y / 4.2, 2))) * (z > 2 ? .55 : 1);
                if (Math.abs(x) <= thick) {
                    if (z == -4 && y == 1 || z == -3 && y == 1) return z == -4 ? 0xFFFFFFFF : 0xFF14141C;
                    return shade(z == -2 || z == 2 ? band : body, 1 + y * .04f);
                }
                return Math.abs(x) == 2 && z == 0 && y >= -1 && y <= 0 ? shade(fin, 1) : 0;
            }
            if (x == 0 && y > 0 && y <= half + 1.8 && z > -3 && z < 4) return shade(fin, 1);
            return x == 0 && y < 0 && -y <= half + 1.2 && z > -1 && z < 3 ? shade(fin, .85f) : 0;
        });
    }

    private static HatModel fin(int rgb) {
        return carve(0, -3, 3, 4, (x, y, z) -> z < 0 || Math.abs(y) > z * .8 + .6 || z == 4 && y == 0 ? 0 : shade(rgb, z == 4 ? .8f : 1));
    }

    private static final HatModel[] FISH = {fish(0xFF8A1E, 0xFFFFFF, 0xE0600C), fish(0x2F8BF0, 0xFFE04A, 0x1D5CC0), fish(0xF06AA8, 0xFFE3F0, 0xC63C80)};
    private static final HatModel[] FINS = {fin(0xE0600C), fin(0xFFD23A), fin(0xC63C80)};
    private static final HatModel DROPLET = new HatModel().box(-.6, -.6, -.6, .6, .6, .6, (s, u, v, w, h) -> 0xFFDDF6FF);

    private static void bubbles(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        int n = count(14, pieces);
        for (int k = 0; k < n; k++) {
            double life = t * (0.14 + 0.08 * hash(k + 2)) + hash(k * 7 + 9), y = life - Math.floor(life), id = k + turn(life) * 23, big = .35 + .75 * hash(id + 4);
            double a = hash(id * 5 + 3) * Math.PI * 2 + .3 * Math.sin(t * 1.4 + k * 1.3), r = s * (0.6 + 0.35 * hash(id + 8));
            Vec3d at = ring(f, a, r, tall * 1.2 * y);
            if (y < .92) {
                double wob = .06 * Math.sin(t * 5 + k);
                put(c, Voxels.BUBBLE, at, facing(c, at).rotateZ((float) wob), big * Math.min(1, y * 9) * (1 + wob), true, 0);
            } else for (int j = 0; j < 6; j++) {    // it bursts into droplets
                double p = (y - .92) / .08, w = j * Math.PI / 3;
                put(c, DROPLET, at.add(Fx.camera(c, Math.cos(w) * .16 * big * (1 + p), Math.sin(w) * .16 * big * (1 + p) - .05 * p * p)), rot(p * 3, 0, 0), 1 - p, true, 0);
            }
        }
        for (int k = 0; k < 3; k++) {       // fish swim around, in little spurts
            double w = t * .62 + .22 * Math.sin(t * 1.9 + k * 2), a = (k == 1 ? -1 : 1) * w + k * 2.2, y = tall * (.28 + .26 * k) + .08 * Math.sin(t * 1.3 + k * 2);
            double dir = k == 1 ? 0 : Math.PI, wag = .5 * Math.sin(t * 9 + k * 2);
            Vec3d at = ring(f, a, s * .9, y);
            Quaternionf q = rot(.12 * Math.sin(t * 1.3 + k), -a + dir, 0).rotateY((float) (-wag * .18));
            put(c, FISH[k], at, q, .95, false, 0);
            Vector3f tail = q.transform(new Vector3f(0, 0, (float) (4.4 * PIXEL * .95)));
            put(c, FINS[k], at.add(tail.x, tail.y, tail.z), new Quaternionf(q).rotateY((float) wag), .95, false, 0);
        }
    }

    // ------------------------------------------------------------------ snowstorm

    private static final HatModel SNOW = Voxels.ball(1.7, (x, y, z) -> shade(y < 0 ? 0xC4DCEE : 0xFFFFFF, 1));
    private static final HatModel DRIFT = Voxels.ball(3.3, (x, y, z) -> y < 0 ? 0 : shade(0xF4FAFF, 1 + Voxels.grain(x, y, z, 2) * .08f));
    /** A double-ended ice crystal. */
    private static final HatModel ICE = carve(2, -8, 8, 2, (x, y, z) -> {
        double w = 2.5 * (1 - Math.abs(y) / 9.0) + .2, r = Math.abs(x) + Math.abs(z) * .9;
        return r > w ? 0 : shade(mix(0x6FB8EA, 0xF2FCFF, (y + 8) / 16.0), x > 0 ? .9f : z > 0 ? .95f : 1.05f);
    });

    private static void snowstorm(Render3D.Ctx c, Vec3d f, double tall, double s, double t, double pieces) {
        int n = count(11, pieces);
        for (int k = 0; k < n; k++) {
            double life = t * (0.12 + 0.06 * hash(k + 1)) + hash(k * 7 + 5), y = life - Math.floor(life), id = k + turn(life) * 13;
            double a = hash(id * 3 + 2) * Math.PI * 2 + y * 3.2, r = s * (0.62 + 0.36 * hash(id + 6));
            Vec3d at = ring(f, a, r, tall * 1.35 * (1 - y));
            put(c, Voxels.FLAKES[k % 3], at, facing(c, at).rotateY((float) (.9 * Math.sin(t * 1.1 + k))).rotateZ((float) (t * .7 + k)), (.6 + .5 * hash(id + 2)) * env(y), true, 0);
        }
        for (int k = 0; k < 26; k++) {      // snow blown around in two rising bands
            double u = k / 26.0, w = (u + t * .11) % 1, a = w * Math.PI * 4 + (k % 2) * Math.PI + t * .8;
            put(c, SNOW, ring(f, a, s * (.7 + .22 * w + .05 * Math.sin(k * 5)), tall * 1.15 * w + .05 * Math.sin(k * 3 + t)), rot(t + k, t * 1.3, 0), (.35 + .4 * hash(k + 5)) * env(w), true, 0);
        }
        for (int j = 0; j < 3; j++) {
            double a = t * .7 + j * Math.PI * 2 / 3;
            put(c, ICE, ring(f, a, s * .84, tall * .55 + .1 * Math.sin(t * 1.4 + j * 2)), rot(.25, -a + t * .8, .25 * Math.sin(t + j)), .95, true, 0);
        }
        for (int k = 0; k < 14; k++) {      // a low bank of snow around the feet
            double a = Math.PI * 2 * k / 14 + .2 * hash(k);
            put(c, DRIFT, ring(f, a, s * (.84 + .1 * hash(k + 3)), 0), rot(0, k * 1.3, 0), .8 + .5 * hash(k + 9) + .06 * Math.sin(t * 1.5 + k), true, 0);
        }
    }
}
