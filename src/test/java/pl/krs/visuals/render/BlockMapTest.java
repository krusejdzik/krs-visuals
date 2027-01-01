package pl.krs.visuals.render;

import net.minecraft.util.math.ChunkSectionPos;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The blocks around the camera that stop the light: how they are written down, read again, forgotten, and walked through. */
class BlockMapTest {
    private static float[] way(double x, double y, double z) {
        double size = Math.sqrt(x * x + y * y + z * z);
        return new float[]{(float) (x / size), (float) (y / size), (float) (z / size)};
    }

    // ------------------------------------------------------------------ shapes

    private static final float[] UV = {0, 0, 1, 0, 1, 1, 0, 1};
    private static final BlockShapes.Holes NONE = (u, v) -> false;

    private static int count(BlockShapes.Shape s) {
        int n = 0;
        for (int i = 0; i < 4096; i++) if (s.has(i & 15, i >> 8, i >> 4 & 15)) n++;
        return n;
    }

    /** Six sides of a box, in pixels, each turned outwards. */
    private static List<float[]> sides(float x0, float y0, float z0, float x1, float y1, float z1) {
        List<float[]> all = new ArrayList<>(List.of(
                new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, new float[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0},
                new float[]{x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0}, new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                new float[]{x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1}, new float[]{x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0}));
        for (float[] s : all) for (int i = 0; i < 12; i++) s[i] /= 16;
        return all;
    }

    @Test void railOfAFenceFillsItsOwnPixels() {
        var shape = new BlockShapes.Shape();
        var all = sides(7, 12, 0, 9, 15, 16);
        for (int i = 0; i < 6; i++) shape.side(all.get(i), UV, BlockShapes.twin(all, i), NONE);
        for (int i = 0; i < 4096; i++) {
            int x = i & 15, y = i >> 8, z = i >> 4 & 15;
            boolean rail = x >= 7 && x < 9 && y >= 12 && y < 15, skin = x == 7 || x == 8 || y == 12 || y == 14;
            assertEquals(rail && skin, shape.has(x, y, z), x + ", " + y + ", " + z);
        }
        var box = new BlockShapes.Shape();
        box.box(7 / 16.0, 12 / 16.0, 0, 9 / 16.0, 15 / 16.0, 1);
        assertEquals(2 * 3 * 16, count(box));
    }

    /** Both sides of a blade of grass are drawn, yet it is one pixel thick, and the holes of its picture stay holes. */
    @Test void crossedLeavesAreThinAndHaveHoles() {
        float a = 0.8f / 16, b = 15.2f / 16;
        float[] one = {a, 1, a, b, 1, b, b, 0, b, a, 0, a}, back = {b, 1, b, a, 1, a, a, 0, a, b, 0, b};
        var all = List.of(one, back);
        var shape = new BlockShapes.Shape();
        for (int i = 0; i < 2; i++) shape.side(all.get(i), UV, BlockShapes.twin(all, i), (u, v) -> v < 0.5f);
        for (int i = 0; i < 4096; i++) {
            int x = i & 15, y = i >> 8, z = i >> 4 & 15;
            if (shape.has(x, y, z)) assertTrue(Math.abs(x - z) <= 1 && y < 8, x + ", " + y + ", " + z);
        }
        for (int i = 1; i < 15; i++) assertTrue(shape.has(i, 3, i), "a gap in the blade");
    }

    /** Rails on the ground are drawn from both sides too: the pixel over them has to stay free, or they would lie in their own shadow. Dust and lilies are only painted on the ground. */
    @Test void flatThingsDoNotShadeThemselves() {
        float h = 1 / 16f;
        float[] up = {0, h, 1, 1, h, 1, 1, h, 0, 0, h, 0}, down = {0, h, 0, 1, h, 0, 1, h, 1, 0, h, 1};
        var all = List.of(up, down);
        var shape = new BlockShapes.Shape();
        for (int i = 0; i < 2; i++) {
            assertTrue(BlockShapes.twin(all, i));
            shape.side(all.get(i), UV, true, NONE);
        }
        assertEquals(256, count(shape));
        assertTrue(shape.has(3, 0, 3) && !shape.has(3, 1, 3));
        float d = 0.25f / 16;
        var dust = new BlockShapes.Shape();
        dust.side(new float[]{0, d, 1, 1, d, 1, 1, d, 0, 0, d, 0}, UV, false, NONE);
        assertTrue(dust.empty());
    }

    @Test void shapesAreSharedAndNeverMoreThanThereIsRoomFor() {
        var all = new BlockShapes();
        assertEquals(BlockShapes.EMPTY, all.number(new BlockShapes.Shape()));
        var whole = new BlockShapes.Shape();
        for (float[] s : sides(0, 0, 0, 16, 16, 16)) whole.side(s, UV, false, NONE);
        assertEquals(BlockShapes.FULL, all.number(whole), "closed on all sides");
        Set<Integer> known = new HashSet<>();
        for (int i = 0; i < BlockShapes.MOST + 50; i++) {
            BlockShapes.Shape a = new BlockShapes.Shape(), b = new BlockShapes.Shape();
            for (var s : List.of(a, b)) { s.add(i & 15, i >> 8 & 15, i >> 4 & 15); s.add(0, 15, 15); }
            int first = all.number(a), again = all.number(b);
            if (i < BlockShapes.MOST - 2) {
                assertTrue(first < 0 && known.add(first) && -first < BlockShapes.MOST, "new, with a number of its own");
                assertEquals(-first, again);
            } else assertEquals(BlockShapes.EMPTY, first, "no room: no shadow");
        }
        all.clear();
        assertTrue(BlockShapes.LEAFY >= BlockShapes.MOST && (BlockShapes.LEAFY | BlockShapes.MOST) <= Short.MAX_VALUE);
    }

    // ------------------------------------------------------------------ cells

    @Test void everySectionHasItsOwnPlace() {
        for (double camera : new double[]{0, 7.9, 8, -0.1, -8.1, -1000.5, 29_999_990}) {
            Set<Integer> places = new HashSet<>();
            int first = BlockCells.first(camera);
            for (int y = 0; y < 8; y++) for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++) {
                int i = BlockCells.index(first + x, first + y, first + z);
                assertTrue(i >= 0 && i < BlockCells.SECTIONS && places.add(i));
                assertTrue(BlockCells.left(i) + 64 <= BlockCells.WIDE && BlockCells.top(i) + 64 <= BlockCells.HIGH);
            }
            assertTrue(camera - first * 16 >= 56 && (first + 8) * 16 - camera >= 56, "less than 56 blocks are known around " + camera);
        }
        assertTrue(BlockMap.SEEN <= 56);
        String shader = shader("core/living_light.fsh");
        assertTrue(shader.contains("const float KNOWN_ENDS = " + BlockMap.SEEN + ".0;"));
    }

    private static String shader(String name) {
        try (var in = BlockMapTest.class.getResourceAsStream("/assets/krsvisuals/shaders/" + name)) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }

    @Test void emptyCubesAreReallyEmpty() {
        var random = new Random(3);
        for (int round = 0; round < 20; round++) {
            var cells = new BlockCells();
            boolean[] filled = new boolean[4096];
            for (int n = round * 3; n > 0; n--) filled[random.nextInt(4096)] = true;
            cells.clear();
            for (int i = 0; i < 4096; i++) cells.set(i & 15, i >> 8, i >> 4 & 15, filled[i] ? 2 : 0, 0, 15);
            var sheet = ByteBuffer.allocate(BlockCells.BYTES).order(ByteOrder.LITTLE_ENDIAN);
            cells.write(sheet);
            for (int i = 0; i < 4096; i++) {
                int x = i & 15, y = i >> 8, z = i >> 4 & 15, cell = sheet.getInt((((y >> 2) * 16 + z) * 64 + (y & 3) * 16 + x) * 4);
                assertEquals(BlockCells.KNOWN | 15, cell >>> 24);
                assertEquals(filled[i] ? 2 : 0, cell & 0xFFFF);
                if (filled[i]) continue;
                int side = cell >> 16 & 255;
                assertTrue(Integer.bitCount(side) == 1 && side <= 16);
                for (int j = 0; j < 4096; j++) if (filled[j]) assertFalse((j & 15) / side == x / side && (j >> 8) / side == y / side && (j >> 4 & 15) / side == z / side);
                if (round == 0) assertEquals(16, side);
            }
        }
    }

    // ------------------------------------------------------------------ the walk

    private static BlockWorld village(Random random, int blocks, int mx, int my, int mz) {
        var world = new BlockWorld();
        for (int n = 0; n < blocks; n++) {
            int x = mx + random.nextInt(40) - 20, y = my + random.nextInt(24) - 12, z = mz + random.nextInt(40) - 20;
            switch (n % 4) {
                case 0 -> world.box(x, y, z, x + 1, y + 1, z + 1);
                case 1 -> world.box(x + 6 / 16.0, y, z + 6 / 16.0, x + 10 / 16.0, y + 1, z + 10 / 16.0);
                case 2 -> world.box(x, y, z, x + 1, y + 0.5, z + 1);
                default -> world.box(x, y + 12 / 16.0, z + 7 / 16.0, x + 1, y + 15 / 16.0, z + 9 / 16.0);
            }
        }
        return world.write(mx, my, mz);
    }

    private static float[] inside(double x, double y, double z) { return new float[]{(float) (x - Math.floor(x / 128) * 128), (float) (y - Math.floor(y / 128) * 128), (float) (z - Math.floor(z / 128) * 128)}; }

    /** Compared with tiny steps through the blocks themselves, near and far from the middle of the world and where the picture begins anew. */
    @Test void walkFindsWhatIsThere() {
        for (int[] m : new int[][]{{0, 0, 0}, {-64, 70, 127}, {100_003, -40, -70_001}}) {
            var random = new Random(7);
            var world = village(random, 2600, m[0], m[1], m[2]);
            int hits = 0, wrong = 0;
            for (int n = 0; n < 3000; n++) {
                double x = m[0] + random.nextDouble() * 50 - 25, y = m[1] + random.nextDouble() * 30 - 15, z = m[2] + random.nextDouble() * 50 - 25;
                if (world.solid(x, y, z)) continue;
                float[] way = way(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
                double true_ = BlockWorld.NEVER, since = -1;
                for (double t = 0; t < 24; t += 1 / 400.0) {
                    if (!world.solid(x + way[0] * t, y + way[1] * t, z + way[2] * t)) { since = -1; continue; }
                    if (since < 0) since = t;
                    // what only cuts an edge off does not count
                    if (t - since > 0.5 / 16) { true_ = since; break; }
                }
                float found = world.blockAt(inside(x, y, z), way, 24);
                if (true_ < 23.9) hits++;
                if (Math.abs(Math.min(found, 24) - Math.min(true_, 24)) > 0.01) wrong++;
            }
            assertTrue(hits > 600, "nothing was met: " + hits);
            // whole blocks count at once, and a way that runs along an edge may be on either side of it
            assertTrue(wrong < 3000 * 0.012, wrong + " of 3000 are wrong");
        }
    }

    /** Four ways together give what four walks give, for much less reading. */
    @Test void fourWaysAtOnceAreTheSameAsFourWalks() {
        var random = new Random(11);
        BlockWorld world = village(random, 260, 0, 0, 0), dense = village(random, 2600, 0, 0, 0);
        int together = 0, alone = 0, different = 0, all = 0;
        for (int n = 0; n < 12000; n++) {
            if (n == 6000) {
                // as open as a meadow with a few trees; the crowded one is only compared
                assertTrue(together < alone * 0.5, together + " instead of " + alone);
                world = dense;
            }
            float[] middle = inside(Math.floor(random.nextDouble() * 800 - 400) / 16 + 1 / 32.0, random.nextInt(24) - 12 + 0.01, Math.floor(random.nextDouble() * 800 - 400) / 16 + 1 / 32.0);
            float[] way = way(random.nextDouble() * 2 - 1, 0.25 + random.nextDouble(), random.nextDouble() * 2 - 1);
            float[][] off = new float[4][];
            for (int i = 0; i < 4; i++) off[i] = new float[]{(random.nextFloat() - 0.5f) / 16, 0, (random.nextFloat() - 0.5f) / 16};
            world.reads = 0;
            float[] hits = world.blocksAt(middle, off, new float[]{1 / 32f, 0, 1 / 32f}, way, 24, null);
            together += world.reads;
            world.reads = 0;
            for (int i = 0; i < 4; i++) {
                float one = world.blockAt(new float[]{middle[0] + off[i][0], middle[1], middle[2] + off[i][2]}, way, 24);
                all++;
                if (Math.abs(Math.min(one, 24) - Math.min(hits[i], 24)) > 0.01) different++;
            }
            alone += world.reads;
        }
        // a way along the very edge of a pixel, where the last digit decides
        assertTrue(different <= 2, different + " of " + all);
        assertTrue(together < alone * 0.75, together + " instead of " + alone);
    }

    private static void sameAsAlone(BlockWorld world, float[] middle, float[] way, String where) {
        float h = 0.47f / 16;
        float[][] off = {{-h, 0, -h}, {h, 0, h}, {-h, 0, h}, {h, 0, -h}};
        float[] hits = world.blocksAt(middle, off, new float[]{1 / 32f, 0, 1 / 32f}, way, 24, null);
        for (int i = 0; i < 4; i++) {
            float one = world.blockAt(new float[]{middle[0] + off[i][0], middle[1], middle[2] + off[i][2]}, way, 24);
            assertEquals(Math.min(one, 24), Math.min(hits[i], 24), 0.01, where + ", way " + i);
        }
    }

    /** Exactly through the edges and corners of blocks the four leave by different sides, and none of them slips between two blocks that touch along an edge. */
    @Test void exactDiagonalsAreNotLost() {
        for (int sx = -1; sx < 2; sx += 2) for (int sz = -1; sz < 2; sz += 2) {
            var world = new BlockWorld();
            // two blocks that touch along an upright edge on the way, with a free one behind it
            world.box(3 * sx, 0, 2 * sz, 3 * sx + 1, 9, 2 * sz + 1).box(2 * sx, 0, 3 * sz, 2 * sx + 1, 9, 3 * sz + 1).write(0, 0, 0);
            float[] middle = {0.5f, 0.5f, 0.5f};
            for (float[] way : new float[][]{way(sx, 0, sz), way(sx, 1, sz), way(sx, 0.5, sz)}) {
                sameAsAlone(world, middle, way, "to " + sx + ", " + sz);
                assertTrue(world.blockAt(middle, way, 24) < 24, "between two blocks that touch");
            }
        }
        var steps = new BlockWorld();
        for (int i = 2; i < 12; i++) steps.box(i, i, i, i + 1, i + 1, i + 1);
        steps.write(0, 0, 0);
        for (int n = 0; n < 16; n++) sameAsAlone(steps, new float[]{n / 16f + 1 / 32f, 0.01f, n / 16f + 1 / 32f}, way(1, 1, 1), "along the steps from " + n);
    }

    /** A large empty cube is left by one side, but behind that side there are many blocks: the corner of one of them may be met by some of the four only. */
    @Test void cornerBehindALargeCubeIsNotLost() {
        for (int[] at : new int[][]{{20, 5, 7}, {16, 16, 3}, {12, 14, 11}}) {
            var world = new BlockWorld().box(at[0], at[1], at[2], at[0] + 1, at[1] + 1, at[2] + 1).write(0, 0, 0);
            int split = 0;
            // towards every pixel around the corner, from far enough to cross cubes of 16 and of 8
            for (int a = -24; a < 40; a++) for (int b = -24; b < 40; b++) {
                float[] middle = {2 + 1 / 32f, 0.01f, 3 + 1 / 32f}, way = way(at[0] + a / 16.0 / 2 - middle[0], at[1] + 0.3 - middle[1], at[2] + b / 16.0 / 2 - middle[2]);
                sameAsAlone(world, middle, way, "at " + a + ", " + b);
                float h = 0.47f / 16;
                if (world.blockAt(new float[]{middle[0] - h, middle[1], middle[2] - h}, way, 24) < 24 != world.blockAt(new float[]{middle[0] + h, middle[1], middle[2] + h}, way, 24) < 24) split++;
            }
            assertTrue(split > 20, "no edge was met: " + split);
        }
    }

    /** Nothing may keep a graphics card busy for long: the worst place there is, and a place nobody knows. */
    @Test void walkIsNeverLong() {
        var dense = new BlockWorld();
        for (int y = 0; y < 30; y++) for (int z = -30; z < 30; z++) for (int x = -30; x < 30; x++) dense.box(x + 0.5, y, z + 0.5, x + 9 / 16.0, y + 1 / 16.0, z + 9 / 16.0);
        dense.write(0, 0, 0);
        var random = new Random(5);
        int most = 0;
        for (int n = 0; n < 2000; n++) {
            dense.reads = 0;
            dense.blockAt(inside(random.nextDouble() * 8 - 4, 1.3, random.nextDouble() * 8 - 4), way(random.nextGaussian(), 0.4, random.nextGaussian()), 24);
            most = Math.max(most, dense.reads);
        }
        assertTrue(most < 450, "" + most);
        var unknown = new BlockWorld();
        assertEquals(BlockWorld.NEVER, unknown.blockAt(new float[]{1, 2, 3}, way(1, 1, 1), 24));
        assertTrue(unknown.reads < 10);
    }

    /** Plants stand where the game draws them, not in the middle of their blocks. */
    @Test void plantsAreMovedWithTheirModels() {
        var world = new BlockWorld().box(0.5, 0, 0.5, 9 / 16.0, 1, 9 / 16.0).move(0, 0, 0, -0.1875, 0, 0.125).write(0, 0, 0);
        assertEquals(BlockWorld.NEVER, world.blockAt(new float[]{0.53f, 0.5f, 0}, way(0, 0, 1), 2));
        assertTrue(world.blockAt(new float[]{0.53f - 0.1875f, 0.5f, 0}, way(0, 0, 1), 2) < 1);
        for (double v = -0.25; v <= 0.25; v += 0.01) {
            int by = BlockCells.moved(v, -0.1, v);
            assertEquals(Math.clamp(v, -0.25, 0.1875), ((by & 7) - 4) / 16.0, 0.0313);
            assertEquals(by & 7, by >> 3 & 7);
            assertTrue(by >= 0 && by < 256);
        }
        assertEquals(BlockCells.STILL, BlockCells.moved(0, 0, 0));
    }

    /** Caves are dark already. The light between two blocks changes evenly, and the wall beside a place does not count. */
    @Test void lightOfTheSkyIsSoft() {
        var world = new BlockWorld().box(5, 0, 0, 6, 1, 1);
        for (int x = 0; x < 5; x++) for (int z = -1; z < 2; z++) world.sky(x, 0, z, 4 + x);
        world.write(0, 0, 0);
        float before = world.skyAbove(1.5f, 0.5f, 0.5f);
        assertEquals(5, before, 1e-4);
        for (float x = 1.5f; x < 4; x += 0.05f) {
            float now = world.skyAbove(x, 0.5f, 0.5f);
            assertTrue(now >= before - 1e-4 && now - before < 0.06, "at " + x);
            before = now;
        }
        assertEquals(8, world.skyAbove(4.9f, 0.5f, 0.5f), 1e-4);
    }

    // ------------------------------------------------------------------ changes

    private static BlockMap.News full(double camera) {
        var news = new BlockMap.News();
        int f = BlockCells.first(camera);
        for (int y = f; y < f + 8; y++) for (int z = f; z < f + 8; z++) for (int x = f; x < f + 8; x++) news.done(x, y, z, true);
        news.settle(f, f, f, -1);
        return news;
    }

    @Test void onlyWhatHasChangedIsReadAgain() {
        var news = full(0);
        assertTrue(news.calm(-4, -4, -4, -1));
        assertFalse(news.wanted(1, 2, 3, true));
        news.mark(9, 2, 3);
        assertFalse(news.wanted(1, 2, 3, true), "the same place of the picture, but another part of the world");
        assertTrue(news.calm(-4, -4, -4, -1));
        news.mark(1, 2, 3);
        assertTrue(news.wanted(1, 2, 3, true));
        assertFalse(news.calm(-4, -4, -4, -1));
        news.done(1, 2, 3, true);
        assertFalse(news.wanted(1, 2, 3, true));
    }

    @Test void chunksComeAndGo() {
        var news = full(0);
        assertFalse(news.calm(-4, -4, -4, -2), "a chunk has gone");
        assertTrue(news.wanted(-1, 0, 2, false), "its blocks are still in the picture");
        news.done(-1, 0, 2, false);
        assertFalse(news.wanted(-1, 0, 2, false), "asked for over and over");
        assertTrue(news.wanted(-1, 0, 2, true), "it has come back");
        assertTrue(news.settled(0, 0, 0, 32), "nobody waits for a chunk that is not there");
    }

    /** After a leap only the near sections are waited for. What is still written farther away belongs to another place, and must not be met by any light. */
    @Test void oldPlacesAreNeverMet() {
        var news = full(0);
        double there = 1000;
        assertFalse(news.settled(there, there, there, 32));
        int f = BlockCells.first(there), lies = 0;
        for (int y = f; y < f + 8; y++) for (int z = f; z < f + 8; z++) for (int x = f; x < f + 8; x++) if (news.lies(x, y, z, there, there, there)) lies++;
        assertTrue(lies > 300, "old sections were not recognised: " + lies);
        // what wipe does, before anything is read
        news.forget();
        for (int y = f; y < f + 8; y++) for (int z = f; z < f + 8; z++) for (int x = f; x < f + 8; x++) assertFalse(news.lies(x, y, z, there, there, there));
        for (int y = f + 1; y < f + 7; y++) for (int z = f + 1; z < f + 7; z++) for (int x = f + 1; x < f + 7; x++) news.done(x, y, z, true);
        assertTrue(news.settled(there, there, there, 32));

        // walking brings new sections in, but none that is near enough to be met; only when nothing was read for long is there something to wipe
        news = full(0);
        for (double x = 0; x < 9; x += 0.25) assertEquals(0, lies(news, x), "at " + x);
        assertTrue(lies(news, 40) > 0);
        int fx = BlockCells.first(40), fy = BlockCells.first(0);
        for (int y = fy; y < fy + 8; y++) for (int z = fy; z < fy + 8; z++) for (int x = fx; x < fx + 8; x++) if (news.lies(x, y, z, 40, 0, 0)) news.wiped(x, y, z);
        assertEquals(0, lies(news, 40));
        assertTrue(news.wanted(fx + 7, fy, fy, true), "wiped, and still to be read");
    }

    private static int lies(BlockMap.News news, double cx) {
        int n = 0, fx = BlockCells.first(cx), f = BlockCells.first(0);
        for (int y = f; y < f + 8; y++) for (int z = f; z < f + 8; z++) for (int x = fx; x < fx + 8; x++) if (news.lies(x, y, z, cx, 0, 0)) n++;
        return n;
    }

    @Test void shadowsComeBackSoftly() {
        assertEquals(0, BlockMap.follow(1, true, true, 0), "hidden at once after a leap");
        float now = 0;
        for (int i = 0; i < 60; i++) {
            float next = BlockMap.follow(now, true, false, 1 / 60f);
            assertTrue(next - now < 0.06f);
            now = next;
        }
        assertEquals(1, now);
        assertTrue(BlockMap.follow(1, false, false, 0.1f) < 1);
    }

    /** Before it was asked for there is nothing to let go of, nor to mark. */
    @Test void nothingIsMadeUntilItIsAskedFor() {
        assertDoesNotThrow(() -> BlockMap.trim(0, true));
        assertDoesNotThrow(() -> BlockMap.changed(ChunkSectionPos.from(1, 2, 3)));
        assertDoesNotThrow(BlockMap::again);
    }
}
