package pl.krs.visuals.world;

import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector4d;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;
import pl.krs.visuals.render.BlockWorld;
import pl.krs.visuals.render.ScreenPass;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The shadows of living_light.fsh on the processor: blocks are written down by the classes of the game's own map, the numbers and the places that are asked about are read from the shader itself,
 * and what is found is compared with the true shadow of the same boxes. {@link BlockWorld} has the steps of include/blockmap.glsl.
 */
class CastShadowTest {
    private static final int W = 960, H = 540;
    private static final String FRAGMENT = source("fsh"), VERTEX = source("vsh");
    private static final double FADES = number(FRAGMENT, "FADES"), BLOCK_FADES = number(FRAGMENT, "BLOCK_FADES"), BLOCK_ENDS = number(FRAGMENT, "BLOCK_ENDS"), KNOWN_ENDS = number(FRAGMENT, "KNOWN_ENDS"), LIFT = number(FRAGMENT, "LIFT"),
            REACH = number(VERTEX, "REACH"), LEAN = number(VERTEX, "LEAN"), LOW_LEAN = number(VERTEX, "LOW_LEAN"), LOWEST = number(VERTEX, "LOWEST");
    private static final double[][] SPOTS = spots();
    /** The sun at the tick 2500, as in the picture that showed one dark stripe instead of a fence. */
    private static final double HIGH = 0.752;

    /** leaves = with holes of whole pixels in its sides, beast = a part of a creature. */
    private record Box(double x0, double y0, double z0, double x1, double y1, double z1, boolean leaves, boolean beast) {
        Box(double x0, double y0, double z0, double x1, double y1, double z1) { this(x0, y0, z0, x1, y1, z1, false, false); }
        static Box leaf(int x, int y, int z) { return new Box(x, y, z, x + 1, y + 1, z + 1, true, false); }
        static Box beast(double x0, double y0, double z0, double x1, double y1, double z1) { return new Box(x0, y0, z0, x1, y1, z1, false, true); }

        /** Where a line enters, infinity when it does not or comes upon a hole. */
        double enter(Vector3d from, Vector3d way) {
            double t = side(from, way);
            if (!leaves || t == Double.POSITIVE_INFINITY) return t;
            // a little inside, or the pixel would change along the side
            int[] p = new int[3];
            for (int i = 0; i < 3; i++) p[i] = (int) Math.floor((from.get(i) + way.get(i) * t + Math.signum(way.get(i)) * 1e-4) * 16);
            return leafAt(p[0], p[1], p[2]) ? t : Double.POSITIVE_INFINITY;
        }

        /** Whether a pixel of the leaves is there; nearly three of ten are holes. */
        static boolean leafAt(int x, int y, int z) {
            long h = ((17L * 1_000_003 + x) * 1_000_003 + y) * 1_000_003 + z;
            h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
            return ((h ^ h >>> 32) & 1023) >= 290;
        }

        private double side(Vector3d from, Vector3d way) {
            double near = 1e-6, far = Double.POSITIVE_INFINITY;
            double[] o = {from.x, from.y, from.z}, d = {way.x, way.y, way.z}, lo = {x0, y0, z0}, hi = {x1, y1, z1};
            for (int i = 0; i < 3; i++) {
                double a = (lo[i] - o[i]) / d[i], b = (hi[i] - o[i]) / d[i];
                near = Math.max(near, Math.min(a, b));
                far = Math.min(far, Math.max(a, b));
            }
            return near < far ? near : Double.POSITIVE_INFINITY;
        }
    }

    private static String source(String kind) { return text("/assets/krsvisuals/shaders/core/living_light." + kind); }

    private static String text(String path) {
        try (var in = CastShadowTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new AssertionError(e); }
    }

    private static double number(String text, String name) {
        Matcher m = Pattern.compile("const (?:float|int) " + name + " = ([0-9.]+);").matcher(text);
        assertTrue(m.find(), name);
        return Double.parseDouble(m.group(1));
    }

    private static double smooth(double from, double to, double v) {
        double x = Math.clamp((v - from) / (to - from), 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static double mix(double a, double b, double share) { return a + (b - a) * share; }

    /** The whole way towards the sun, as in living_light.vsh. */
    private static Vector3d way(double high, double lean) {
        var light = new LightTones().set(new Vector4f((float) Math.sqrt(1 - high * high), (float) high, 0, 0), 0, 0, 1, 0.7f, 0, true).direction;
        double up = Math.clamp(Math.abs(high), LOWEST, 1), level = Math.sqrt(1 - up * up) / Math.max(Math.hypot(light.x, light.z), 1e-4);
        return new Vector3d(light.x * level, up, light.z * level + up * lean + 1e-9).mul(REACH / up);
    }

    private static double steep(double high) { return smooth(0.35, 0.70, Math.clamp(Math.abs(high), LOWEST, 1)); }
    private static double lean(double high) { return mix(LOW_LEAN, LEAN, steep(high)); }

    private static double[][] spots() {
        String text = FRAGMENT.substring(FRAGMENT.indexOf("const vec2 SPOTS[16]"));
        Matcher m = Pattern.compile("vec2\\(([0-9.]+), ([0-9.]+)\\)").matcher(text.substring(0, text.indexOf(';')));
        List<double[]> all = new ArrayList<>();
        while (m.find()) all.add(new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))});
        assertEquals(16, all.size());
        return all.toArray(double[][]::new);
    }

    /** Posts and rails of a row of oak fences from west to east, with the sizes of the game. */
    private static List<Box> fence() {
        List<Box> all = new ArrayList<>();
        for (int x = 3; x <= 7; x++) all.add(new Box(x + 6 / 16.0, 0, 4 + 6 / 16.0, x + 10 / 16.0, 1, 4 + 10 / 16.0));
        for (double y : new double[]{6 / 16.0, 12 / 16.0}) all.add(new Box(3.5, y, 4 + 7 / 16.0, 7.5, y + 3 / 16.0, 4 + 9 / 16.0));
        return all;
    }

    private static BlockWorld write(List<Box> boxes, Vector3d eye) {
        var world = new BlockWorld();
        for (Box b : boxes) {
            if (b.leaves) world.leaves((int) b.x0, (int) b.y0, (int) b.z0, Box::leafAt);
            else world.box(b.x0, b.y0, b.z0, b.x1, b.y1, b.z1);
        }
        return world.write(eye.x, eye.y, eye.z);
    }

    /** startAt, spotAt and the loops over the places of the shader for level ground at height 0, in its own precision: everything is relative to the camera first. */
    private static double dark(BlockWorld world, List<Box> boxes, Vector3d cast, double x, double z, Vector3d eye) {
        float[] rel = {(float) (x - eye.x), (float) -eye.y, (float) (z - eye.z)}, off = {LivingLight.wrap(eye.x), LivingLight.wrap(eye.y), LivingLight.wrap(eye.z)}, corner = new float[3], way = new float[3];
        for (int i = 0; i < 3; i++) {
            float cell = (float) Math.floor((rel[i] + off[i] - (i == 1 ? 0.03f : 0)) * 16), high = (rel[i] + off[i]) * 16, whole = (float) Math.floor(high + 0.5f);
            if (i == 1) assertTrue(Math.abs(high - whole) <= 0.1f, "the ground is not on the grid: " + high);
            corner[i] = (i == 1 ? whole / 16 + (float) LIFT : cell / 16) - off[i];
            way[i] = (float) (cast.get(i) / cast.length());
        }
        double dark = 0;
        if (world == null) {
            for (double[] spot : SPOTS) {
                Vector3d at = new Vector3d(corner[0] + spot[0] / 16, corner[1], corner[2] + spot[1] / 16).add(eye);
                dark += 1 - smooth(FADES, number(FRAGMENT, "ENDS"), boxes.stream().mapToDouble(b -> b.enter(at, cast)).min().orElse(1e3));
            }
            return dark / SPOTS.length;
        }
        float half = 1 / 32f;
        float[] middle = {corner[0] + half + off[0], corner[1] + off[1], corner[2] + half + off[2]};
        for (int group = 0; group < 4; group++) {
            float[][] by = new float[4][];
            for (int i = 0; i < 4; i++) by[i] = new float[]{(float) SPOTS[group * 4 + i][0] / 16 - half, 0, (float) SPOTS[group * 4 + i][1] / 16 - half};
            for (float hit : world.blocksAt(middle, by, new float[]{half, 0, half}, way, (float) BLOCK_ENDS, null)) dark += 1 - smooth(BLOCK_FADES, BLOCK_ENDS, hit);
        }
        return dark / SPOTS.length;
    }

    /** One view of boxes on level ground. Yaw 0 looks along +z, as the camera of the game does. */
    private static final class View {
        final List<Box> boxes;
        final Vector3d eye;
        final Matrix4d toScreen, toSpace;
        final Vector3d cast;
        /** Boxes that are blocks are written into the map of the blocks, those of creatures are asked one by one, as their own pass does. */
        final BlockWorld world;

        View(List<Box> boxes, Vector3d eye, double yaw, double pitch, double lean) { this(boxes, eye, yaw, pitch, HIGH, lean); }

        View(List<Box> boxes, Vector3d eye, double yaw, double pitch, double high, double lean) {
            this.boxes = boxes;
            this.eye = eye;
            toScreen = new Matrix4d().perspective(Math.toRadians(70), W / (double) H, 0.05, 2048).rotateX(Math.toRadians(pitch)).rotateY(Math.toRadians(180 + yaw));
            toSpace = new Matrix4d(toScreen).invert();
            cast = way(high, lean);
            world = boxes.stream().anyMatch(b -> b.beast) ? null : write(boxes, eye);
        }

        /** What the screen shows at a pixel, seen from the eye; null for the sky. */
        Vector3d placeAt(double px, double py) {
            double x = (Math.floor(Math.clamp(px, 0.5, W - 0.5)) + 0.5) / W * 2 - 1, y = (Math.floor(Math.clamp(py, 0.5, H - 0.5)) + 0.5) / H * 2 - 1;
            Vector4d far = toSpace.transform(new Vector4d(x, y, 1, 1));
            Vector3d way = new Vector3d(far.x, far.y, far.z).div(far.w).normalize();
            double t = way.y < 0 ? -eye.y / way.y : Double.POSITIVE_INFINITY;
            for (Box b : boxes) t = Math.min(t, b.enter(eye, way));
            return t == Double.POSITIVE_INFINITY ? null : way.mul(t);
        }

        double frontAt(double px, double py) {
            Vector3d p = placeAt(px, py);
            return p == null ? 1e6 : toScreen.transform(new Vector4d(p, 1)).w;
        }

        double behindAt(Vector4d q) {
            if (q.w < 0.06 || Math.abs(q.x) >= q.w || Math.abs(q.y) >= q.w) return -1e9;
            return q.w - frontAt((q.x / q.w * 0.5 + 0.5) * W, (q.y / q.w * 0.5 + 0.5) * H);
        }

        /** How dark the shader makes a pixel of a texture on level ground: all sixteen places in it. */
        double darkAt(double x, double z) { return dark(world, boxes, cast, x, z, eye); }

        boolean found(double x, double z) { return darkAt(x, z) > 0.5; }

        /** Whether the boxes really stand between a place on the ground and the light. */
        boolean shaded(double x, double z) {
            Vector3d from = new Vector3d(x, 0.001, z);
            return boxes.stream().anyMatch(b -> b.enter(from, cast) < 1e9);
        }

        boolean visible(double x, double z) {
            Vector4d q = toScreen.transform(new Vector4d(x - eye.x, -eye.y, z - eye.z, 1));
            if (boxes.stream().anyMatch(b -> x > b.x0 && x < b.x1 && z > b.z0 && z < b.z1)) return false;
            return q.w > 0.1 && Math.abs(q.x) < q.w * 0.95 && Math.abs(q.y) < q.w * 0.95 && Math.abs(behindAt(q)) < 0.1;
        }
    }

    private interface Place { boolean test(double x, double z); }

    /** The middle of a pixel of a texture. */
    private static double pixel(int i) { return (i + 0.5) / 16; }

    /** Lengths of the dark and lit stretches from the fence towards the eye, in pixels of a texture; the first and the last one are lit. */
    private static List<Integer> stretches(Place dark, Vector3d way, int bay) {
        List<Integer> all = new ArrayList<>(List.of(0));
        boolean now = false;
        for (int z = 4 * 16 + 5; z >= 2 * 16 + 8; z--) {
            // along the way of the light, so that it crosses both rails in the middle between two posts
            if (dark.test(4 + bay - way.x / way.z * (4.5 - pixel(z)), pixel(z)) != now) { now = !now; all.add(0); }
            all.set(all.size() - 1, all.getLast() + 1);
        }
        return all;
    }

    private static View showcase(double dx, double dy, double dz) { return new View(fence(), new Vector3d(0.5 + dx, 1.62 + dy, -2 + dz), 0, 10, LEAN); }

    /** Without leaning the sun lays both rails on one line, however well the shadow is found. */
    @Test void leaningKeepsRailsApart() {
        for (int bay = 0; bay < 4; bay++) {
            View straight = new View(fence(), new Vector3d(0.5, 1.62, -2), 0, 10, 0), leaning = showcase(0, 0, 0);
            assertTrue(stretches(straight::shaded, leaning.cast, bay).size() <= 3);
            assertEquals(5, stretches(leaning::shaded, leaning.cast, bay).size());
        }
        assertTrue(LEAN >= 1.1 && LEAN <= 1.4);
    }

    /** Two rails with light between them, also when the player moves a little. */
    @Test void railsHaveLightBetweenThem() {
        for (double[] move : new double[][]{{0, 0, 0}, {0.03, 0, 0.04}, {0.11, 0.05, -0.07}, {-0.2, 0, 0.31}, {0.5, 0.4, -0.5}}) {
            View v = showcase(move[0], move[1], move[2]);
            for (int bay = 0; bay < 4; bay++) {
                List<Integer> s = stretches(v::found, v.cast, bay);
                assertEquals(5, s.size(), "lit, rail, lit, rail, lit: " + s);
                assertTrue(s.get(1) >= 2 && s.get(1) <= 6 && s.get(3) >= 2 && s.get(3) <= 6, "rails " + s);
                assertTrue(s.get(2) >= 3, "light between the rails " + s);
            }
        }
    }

    /** Behind a post or under a rail the ground once got stripes and dark patches that nothing throws. */
    @Test void fenceThrowsNothingThatIsNotThere() {
        View[] views = {showcase(0, 0, 0), showcase(0.03, 0, 0.04), new View(fence(), new Vector3d(5.5, 1.62, 1.5), 0, 30, LEAN), new View(fence(), new Vector3d(5, 1.62, 7), 180, 14, LEAN), new View(fence(), new Vector3d(9.5, 1.62, 1), 50, 15, LEAN)};
        for (View v : views) {
            int lit = 0, wrong = 0, dark = 0, kept = 0;
            for (int z = 40; z < 90; z++) for (int x = 32; x < 128; x++) {
                double px = pixel(x), pz = pixel(z);
                if (!v.visible(px, pz)) continue;
                boolean found = v.found(px, pz);
                if (v.shaded(px, pz)) { dark++; if (found) kept++; } else { lit++; if (found) wrong++; }
            }
            assertTrue(lit > 500 && dark > 50, "nothing to look at from " + v.eye);
            assertTrue(wrong < lit * 0.05, v.eye + ": " + wrong + " of " + lit + " lit places are dark");
            assertTrue(kept > dark * 0.4, v.eye + ": " + kept + " of " + dark + " places keep their shadow");
        }
    }

    /** A wall is not a fence: light that would enter it from the side nobody sees is stopped too. */
    @Test void solidBlocksKeepTheirShadow() {
        List<Box> wall = List.of(new Box(0, 0, 4, 2, 2, 5));
        for (View v : new View[]{new View(wall, new Vector3d(1, 1.62, 9), 180, 10, LEAN), new View(wall, new Vector3d(1, 1.62, -1), 0, 10, LEAN), new View(wall, new Vector3d(-4, 2.6, 8), -135, 15, LEAN)}) {
            int dark = 0, kept = 0, lit = 0, wrong = 0;
            for (int z = 16; z < 100; z++) for (int x = -40; x < 60; x++) {
                double px = pixel(x), pz = pixel(z);
                if (!v.visible(px, pz)) continue;
                boolean found = v.found(px, pz);
                if (v.shaded(px, pz)) { dark++; if (found) kept++; } else { lit++; if (found) wrong++; }
            }
            assertTrue(dark > 50, "nothing to look at from " + v.eye);
            assertTrue(kept > dark * 0.8, v.eye + ": " + kept + " of " + dark);
            assertTrue(wrong < lit * 0.05, v.eye + ": " + wrong + " of " + lit);
        }
    }

    /** From straight above only the top of a block is seen. The light that came in right at its edge was once refused there and never asked about again inside: a bright slit across the shadow. */
    @Test void blockSeenFromAboveHasNoSlitInItsShadow() {
        List<Box> block = List.of(new Box(0, 0, 0, 1, 1, 1));
        for (double high : new double[]{0.25, 0.29336214820105944, 0.417}) for (double dx : new double[]{0, 0.13, -0.21, 0.4}) {
            View v = new View(block, new Vector3d(2.5 + dx, 11.62, 2.7), 0, 90, high, lean(high));
            // the sun of the evening is in the west
            v.cast.x *= -1;
            // up to the light that passes a tenth of a block under the far edge of the top: closer to it, it only grazes the block
            int tip = (int) ((1 - v.cast.x / v.cast.y * 0.9) * 16);
            assertTrue(tip > 40);
            for (int x = 17; x < tip; x++) {
                int dark = 0, missed = 0;
                for (int z = -24; z < 24; z++) if (v.visible(pixel(x), pixel(z)) && v.shaded(pixel(x), pixel(z))) {
                    dark++;
                    if (!v.found(pixel(x), pixel(z))) missed++;
                }
                // the outline may be a pixel off
                assertTrue(dark > 8, high + ", " + dx + ": nothing to look at in column " + x);
                assertTrue(missed <= dark * 0.3, high + ", " + dx + ": " + missed + " of " + dark + " are lit in column " + x);
            }
        }
    }

    /** A player stands anywhere on the grid: once the lines of the grid that cross one were taken for sides of blocks and threw long dark stripes. */
    @Test void playerThrowsOnlyItsOwnShadow() {
        double u = 0.9375 / 16;
        for (double[] at : new double[][]{{0.5, -2}, {0.3, -2.2}, {0.62, -1.9}, {0.97, -2.7}}) {
            double x = at[0], z = at[1];
            List<Box> player = List.of(Box.beast(x - 4 * u, 0, z - 2 * u, x + 4 * u, 12 * u, z + 2 * u), Box.beast(x - 8 * u, 12 * u, z - 2 * u, x + 8 * u, 24 * u, z + 2 * u), Box.beast(x - 4 * u, 24 * u, z - 4 * u, x + 4 * u, 32 * u, z + 4 * u));
            // from behind, as in third person
            View v = new View(player, new Vector3d(x, 2.31, z - 3.94), 0, 10, LEAN);
            int dark = 0, kept = 0, lit = 0, wrong = 0;
            for (int pz = -80; pz < 16; pz++) for (int px = -50; px < 40; px++) {
                double gx = pixel(px), gz = pixel(pz);
                if (!v.visible(gx, gz)) continue;
                boolean found = v.found(gx, gz);
                if (v.shaded(gx, gz)) { dark++; if (found) kept++; } else { lit++; if (found) wrong++; }
            }
            assertTrue(dark > 100 && lit > 1000, "nothing to look at from " + v.eye);
            assertTrue(wrong < lit * 0.01, v.eye + ": " + wrong + " of " + lit + " lit places are dark");
            assertTrue(kept > dark * 0.7, v.eye + ": " + kept + " of " + dark + " places keep their shadow");
        }
    }

    /** Places on the ground in rows from (x0, z0), and what is found at each of them. */
    private record Ground(boolean[][] seen, boolean[][] dark, boolean[][] found) {
        static Ground look(View v, int x0, int z0, int wide, int deep) {
            var g = new Ground(new boolean[deep][wide], new boolean[deep][wide], new boolean[deep][wide]);
            IntStream.range(0, deep).parallel().forEach(z -> {
                for (int x = 0; x < wide; x++) {
                    double px = pixel(x0 + x), pz = pixel(z0 + z);
                    if (!v.visible(px, pz)) continue;
                    g.seen[z][x] = true;
                    g.dark[z][x] = v.shaded(px, pz);
                    g.found[z][x] = v.found(px, pz);
                }
            });
            return g;
        }

        private interface At { boolean test(int z, int x); }

        int count(At what) {
            int n = 0;
            for (int z = 1; z < seen.length - 1; z++) for (int x = 1; x < seen[0].length - 1; x++) if (seen[z][x] && what.test(z, x)) n++;
            return n;
        }

        /** A lit place in the middle of a shadow. */
        boolean hole(int z, int x) {
            int around = 0;
            for (int i = 0; i < 9; i++) if (found[z - 1 + i / 3][x - 1 + i % 3]) around++;
            return dark[z][x] && !found[z][x] && around >= 6;
        }
    }

    /** From the distance that many blocks away, looking at the same place from above. */
    private static View around(List<Box> boxes, double x, double y, double z, double away, double yaw, double pitch) {
        double a = Math.toRadians(yaw), p = Math.toRadians(pitch);
        return new View(boxes, new Vector3d(x + away * Math.cos(p) * Math.sin(a), y + away * Math.sin(p), z - away * Math.cos(p) * Math.cos(a)), yaw, pitch, LEAN);
    }

    private static List<Box> sheep() {
        double x = 0.37, z = 0.21;
        List<Box> all = new ArrayList<>(List.of(Box.beast(x - 0.36, 0.62, z - 0.61, x + 0.36, 1.25, z + 0.61), Box.beast(x - 0.22, 0.94, z - 1, x + 0.22, 1.38, z - 0.5)));
        for (int i = 0; i < 4; i++) {
            double lx = x + (i % 2 - 0.5) * 0.38, lz = z + (i / 2 - 0.5) * 0.76;
            all.add(Box.beast(lx - 0.14, 0, lz - 0.14, lx + 0.14, 0.75, lz + 0.14));
        }
        return all;
    }

    /** Longer steps far away once cut it into bright stripes, each time in other places. */
    @Test void sheepKeepsOneWholeShadow() {
        int allDark = 0, allKept = 0;
        for (double away : new double[]{5, 9, 14}) for (int yaw = 10; yaw < 360; yaw += 60) {
            Ground g = Ground.look(around(sheep(), 0.37, 0.6, 0.21, away, yaw, 35), -40, -50, 70, 70);
            int dark = g.count((z, x) -> g.dark[z][x]), kept = g.count((z, x) -> g.dark[z][x] && g.found[z][x]), holes = g.count(g::hole), wrong = g.count((z, x) -> !g.dark[z][x] && g.found[z][x]);
            String from = away + " blocks at " + yaw + ": dark " + dark + ", kept " + kept + ", holes " + holes + ", wrong " + wrong;
            assertTrue(dark > 100, from);
            assertTrue(kept > dark * 0.5, from);
            assertTrue(holes < dark * 0.05, from);
            assertTrue(wrong < dark * 0.08, from);
            allDark += dark;
            allKept += kept;
        }
        // the rest comes in from below and goes out at the back, through no side that is on the screen
        assertTrue(allKept > allDark * 0.69, allKept + " of " + allDark);
    }

    /** A crown of leaves with holes: the same place on the ground keeps its answer while the player turns and walks. */
    @Test void crownKeepsItsShadowInMotion() {
        List<Box> tree = new ArrayList<>(List.of(new Box(0, 0, 0, 1, 5, 1)));
        for (int y = 3; y < 5; y++) for (int x = -2; x < 3; x++) for (int z = -2; z < 3; z++) if (x != 0 || z != 0) tree.add(Box.leaf(x, y, z));
        Ground last = null;
        int either = 0, flips = 0, dark = 0, kept = 0, holes = 0;
        for (int i = 0; i < 6; i++) {
            Ground g = Ground.look(new View(tree, new Vector3d(-2 + i * 0.2, 3.22, -9), -9 + i * 2, 12, LEAN), -80, -112, 112, 80), before = last;
            dark += g.count((z, x) -> g.dark[z][x]);
            kept += g.count((z, x) -> g.dark[z][x] && g.found[z][x]);
            holes += g.count(g::hole);
            if (before != null) {
                either += g.count((z, x) -> before.seen[z][x] && (before.found[z][x] || g.found[z][x]));
                flips += g.count((z, x) -> before.seen[z][x] && before.found[z][x] != g.found[z][x]);
            }
            last = g;
        }
        String all = "dark " + dark + ", kept " + kept + ", holes " + holes + ", flips " + flips + " of " + either;
        assertTrue(dark > 2000, all);
        assertTrue(kept > dark * 0.9, all);
        assertTrue(holes < dark * 0.05, all);
        assertTrue(either > 2000, all);
        assertEquals(0, flips, all);
    }

    /** Kept, dark, wrong and lit places of the ground. */
    private static int[] compare(View v, int x0, int z0, int wide, int deep) {
        Ground g = Ground.look(v, x0, z0, wide, deep);
        return new int[]{g.count((z, x) -> g.dark[z][x] && g.found[z][x]), g.count((z, x) -> g.dark[z][x]), g.count((z, x) -> !g.dark[z][x] && g.found[z][x]), g.count((z, x) -> !g.dark[z][x])};
    }

    /** How far from a post of one block its shadow is found, in blocks. */
    private static double reach(double high) {
        View v = new View(List.of(new Box(0.3, 0, 4.3, 0.7, 1, 4.7)), new Vector3d(-1.5, 2.6, -1.5), 0, 22, high, lean(high));
        double far = 0, level = Math.hypot(v.cast.x, v.cast.z);
        for (double d = 0.3; d < 5; d += 1 / 32.0) if (v.found(0.5 - v.cast.x / level * d, 4.5 - v.cast.z / level * d)) far = d;
        return far;
    }

    @Test void lowSunThrowsLongShadowsAlongItsOwnWay() {
        double noon = reach(0.95), morning = reach(HIGH), afternoon = reach(0.417), evening = reach(0.2);
        String all = noon + ", " + morning + ", " + afternoon + ", " + evening;
        assertTrue(morning > noon && afternoon > morning * 1.25 && evening > afternoon * 1.4 && evening > 3, all);
        // the sun goes along x: at most this far from it in the evening, and by day as far as the rails of a fence need
        assertTrue(Math.abs(way(0.2, lean(0.2)).z / way(0.2, lean(0.2)).x) < 0.2);
        assertEquals(LEAN, lean(HIGH));
    }

    /** No hour may make the shadows leap, and every one of them has to reach the crowns of trees. */
    @Test void wayOfTheLightFollowsTheSunSoftly() {
        Vector3d before = way(1, lean(1)).normalize();
        for (double high = 1; high >= -0.16; high -= 0.002) {
            Vector3d way = way(high, lean(high));
            assertTrue(way.y * FADES > 3.5, "crowns are out of reach at " + high);
            assertTrue(way.normalize().distance(before) < 0.07, "leaps at " + high);
            before = way;
        }
    }

    /** Ticks 11200 and 12050: once only the trunks had a shadow, for the crowns were too high for the search. */
    @Test void crownsHaveAShadowInTheEvening() {
        List<Box> tree = new ArrayList<>(List.of(new Box(0, 0, 0, 1, 5, 1)));
        for (int y = 3; y < 5; y++) for (int x = -2; x < 3; x++) for (int z = -2; z < 3; z++) if (x != 0 || z != 0) tree.add(Box.leaf(x, y, z));
        for (double high : new double[]{0.417, 0.2}) {
            double far = way(high, lean(high)).x / way(high, lean(high)).y;
            // the middle of the shadow of the lower leaves
            int x = (int) ((0.5 - 3.4 * far) * 16), z = (int) ((0.5 - 3.4 * lean(high)) * 16);
            int[] n = compare(new View(tree, new Vector3d(0.5 - 1.7 * far, 3, -12), 0, 8, high, lean(high)), x - 24, z - 20, 48, 40);
            String all = high + ": kept " + n[0] + " of " + n[1] + ", wrong " + n[2] + " of " + n[3];
            assertTrue(n[1] > 500, all);
            assertTrue(n[0] > n[1] * 0.6, all);
        }
    }

    /** Blades of two crossed leaves of grass, a pixel wide and with no thickness to speak of. */
    @Test void grassThrowsItsOwnShape() {
        List<Box> grass = new ArrayList<>();
        int[] tall = {5, 9, 3, 11, 7, 12, 4, 10, 6, 12, 8, 3, 9, 5};
        for (int i = 0; i < tall.length; i++) {
            double at = (i + 1) / 16.0;
            grass.add(new Box(at, 0, 2.53, at + 1 / 16.0, tall[i] / 16.0, 2.532));
            grass.add(new Box(0.53, 0, 2 + at, 0.532, tall[i] / 16.0, 2 + at + 1 / 16.0));
        }
        for (double high : new double[]{HIGH, 0.417, 0.2}) {
            int[] n = compare(new View(grass, new Vector3d(-0.6, 1.62, -0.6), 0, 25, high, lean(high)), -56, 4, 80, 50);
            String all = high + ": kept " + n[0] + " of " + n[1] + ", wrong " + n[2] + " of " + n[3];
            assertTrue(n[1] > 60, all);
            assertTrue(n[0] > n[1] * 0.6, all);
            assertTrue(n[2] < n[1] * 0.25, all);
        }
    }

    // ------------------------------------------------------------------ what the player saw: shadows that went along with the camera, and pixels that leapt

    /** What is on the screen has no say in where the light is stopped. */
    @Test void blocksAreNeverLookedForOnTheScreen() {
        String walk = text("/assets/krsvisuals/shaders/include/blockmap.glsl");
        assertFalse(walk.contains("SceneDepth") || walk.contains("TextureMat") || walk.contains("gl_FragCoord"));
        assertTrue(walk.contains("const int WALK = " + BlockWorld.WALK + ";") && walk.contains("const int PIXELS = " + BlockWorld.PIXELS + ";"));
        assertFalse(FRAGMENT.contains("toScreen"));
    }

    /** Walking, flying and turning away: a tree that leaves the screen keeps throwing the same shadow, also where the numbers of the world are large, below zero, or begin anew. */
    @Test void shadowStaysWhereItIsWhereverTheCameraGoes() {
        for (int[] middle : new int[][]{{0, 0}, {-40, 25}, {127, -129}, {1_000_003, -2_000_001}}) {
            List<Box> tree = new ArrayList<>(List.of(new Box(middle[0], 0, middle[1], middle[0] + 1, 5, middle[1] + 1)));
            for (int y = 3; y < 5; y++) for (int x = -2; x < 3; x++) for (int z = -2; z < 3; z++) if (x != 0 || z != 0) tree.add(Box.leaf(middle[0] + x, y, middle[1] + z));
            Vector3d cast = way(HIGH, LEAN);
            double[] before = null;
            for (double[] to : new double[][]{{0, 1.62, 0}, {0.013, 1.62, -0.007}, {-5.37, 2.9, 3.33}, {11.2, 17.3, -14.9}, {-22.01, 6.5, 9.99}}) {
                Vector3d eye = new Vector3d(middle[0] - 6.3 + to[0], to[1], middle[1] - 6.1 + to[2]);
                BlockWorld world = write(tree, eye);
                double[] now = new double[96 * 96];
                IntStream.range(0, now.length).parallel().forEach(i -> now[i] = dark(world, tree, cast, middle[0] + pixel(i % 96 - 110), middle[1] + pixel(i / 96 - 130), eye));
                if (before == null) assertTrue(java.util.Arrays.stream(now).filter(d -> d > 0.5).count() > 1000, "nothing to look at");
                else for (int i = 0; i < now.length; i++) assertEquals(before[i], now[i], 1 / 16.0 + 1e-6, "at pixel " + i % 96 + ", " + i / 96 + " seen from " + eye);
                if (before == null) before = now;
            }
        }
    }

    /** The sun moves all the time: the edge of a shadow has to come and go in small parts of a pixel. One look at the middle of it would be all or nothing. */
    @Test void edgesFollowTheSunInSmallSteps() {
        List<Box> all = new ArrayList<>(fence());
        all.add(new Box(9, 0, 4, 10, 2, 5));
        Vector3d eye = new Vector3d(5, 1.62, -2);
        BlockWorld world = write(all, eye);
        double[][] last = {null};
        int moved = 0;
        double largest = 0;
        String where = "";
        // one tick is 0.000314 of a turn; the sun is at its fastest along the ground when it is low
        for (double turn = 0.60; turn < 0.66; turn += 0.000314) {
            Vector3d cast = way(Math.sin(turn), lean(Math.sin(turn)));
            double[] now = new double[130 * 50];
            IntStream.range(0, now.length).parallel().forEach(i -> now[i] = dark(world, all, cast, pixel(i % 130 + 10), pixel(i / 130 + 14), eye));
            if (last[0] != null) for (int i = 0; i < now.length; i++) {
                double by = Math.abs(now[i] - last[0][i]);
                if (by > 0) moved++;
                if (by > largest) where = "from " + last[0][i] + " to " + now[i] + " at pixel " + (i % 130 + 10) + ", " + (i / 130 + 14) + " with the sun at " + turn;
                largest = Math.max(largest, by);
            }
            last[0] = now;
        }
        assertTrue(moved > 2000, "nothing moves: " + moved);
        assertTrue(largest <= 0.1876, "a pixel leaps " + where);
    }

    /** What one pixel of the map asks about is spread over the whole pixel of the texture, and so is what its neighbours ask about. */
    @Test void placesAreSpreadEvenly() {
        for (int axis = 0; axis < 2; axis++) {
            Set<Integer> all = new HashSet<>();
            for (int i = 0; i < 16; i++) assertTrue(all.add((int) (SPOTS[i][axis] * 16)), "two in one line");
            for (int g = 0; g < 4; g++) {
                Set<Integer> quarter = new HashSet<>();
                for (int i = 0; i < 4; i++) assertTrue(quarter.add((int) (SPOTS[g * 4 + i][axis] * 4)), "two in one quarter");
            }
        }
        Set<Integer> squares = new HashSet<>();
        for (double[] s : SPOTS) assertTrue(squares.add((int) (s[0] * 4) * 4 + (int) (s[1] * 4)));
    }

    /** A shadow ends softly with the distance from what throws it, and never where the known blocks end. */
    @Test void shadowsEndSoftly() {
        Vector3d cast = way(0.2, lean(0.2));
        List<Box> wall = List.of(new Box(0, 0, -30, 1, 40, 30));
        Vector3d eye = new Vector3d(-12, 1.62, 0);
        BlockWorld world = write(wall, eye);
        double before = 1;
        for (int i = 1; i < 30 * 16; i++) {
            double now = dark(world, wall, cast, pixel(-i), 0.03, eye);
            assertTrue(now <= before + 1e-6 && before - now < 0.03, "leaps at " + i / 16.0 + ": " + before + " to " + now);
            before = now;
        }
        assertEquals(0, before);
        assertTrue(KNOWN_ENDS <= 56 && BLOCK_FADES > 15 && BLOCK_FADES < BLOCK_ENDS);
    }

    /** The picture of the shadows has to cover screens of any size, also those that are not a multiple. */
    @Test void mapCoversTheWholeScreen() {
        Matcher m = Pattern.compile("const ivec2 EVERY = ivec2\\((\\d+), (\\d+)\\);").matcher(FRAGMENT);
        assertTrue(m.find());
        assertEquals(LivingLight.EVERY_X, Integer.parseInt(m.group(1)));
        assertEquals(LivingLight.EVERY_Y, Integer.parseInt(m.group(2)));
        for (int every : new int[]{LivingLight.EVERY_X, LivingLight.EVERY_Y}) for (int size : new int[]{1, 2, 3, 630, 766, 958, 1080, 1120, 1238, 1362, 1706, 1920, 2160, 2202, 3840}) {
            int looks = ScreenPass.mapped(size, every);
            for (int p = 0; p < size; p++) {
                int nearest = size;
                for (int i = 0; i < 2; i++) {
                    // as sharedShadow reads them and main of the map makes them
                    int look = Math.clamp(Math.floorDiv(p - every / 2, every) + i, 0, looks - 1), at = Math.min(look * every + every / 2, size - 1);
                    assertTrue(look >= 0 && at >= 0, size + " at " + p);
                    nearest = Math.min(nearest, Math.abs(at - p));
                }
                assertTrue(nearest <= every / 2, size + " at " + p + ": " + nearest);
            }
        }
    }

    /** nameOf of the shader: three bytes. */
    private static int[] name(int[] cell, int side) {
        int[] all = new int[3];
        for (int i = 0; i < 3; i++) all[i] = cell[i] & 127 | (side >> i & 1) << 7;
        return all;
    }

    /** An answer may be taken only from the very pixel it was made for, or from one that is known to be near. */
    @Test void namesTellNeighboursApart() {
        assertTrue(FRAGMENT.contains("& 127) | (ivec3(side, side >> 1, side >> 2) & 1) << 7"));
        for (int axis = 0; axis < 3; axis++) {
            Set<Integer> known = new HashSet<>();
            for (int side = 1; side < 8; side++) for (int c = -64; c < 64; c++) {
                int[] cell = {5, -3, 1023};
                cell[axis] += c;
                int[] n = name(cell, side), middle = name(new int[]{5, -3, 1023}, side);
                for (int v : n) assertTrue(v >= 0 && v <= 255);
                assertTrue(known.add(n[0] << 16 | n[1] << 8 | n[2]), "twice: " + axis + " " + side + " " + c);
                assertFalse(known.contains(0), "0 is an empty place of the map");
                assertEquals(c, (n[axis] - middle[axis] + 64 & 127) - 64, "distance");
            }
        }
        // the camera is given within 128 blocks, and nothing changes where that starts again
        assertArrayEquals(name(new int[]{0, 0, 0}, 3), name(new int[]{128 * 16, -128 * 16, 0}, 3));
    }
}
