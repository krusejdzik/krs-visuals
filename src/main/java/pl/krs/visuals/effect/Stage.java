package pl.krs.visuals.effect;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Lines3D;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.util.ColorUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** The lights of {@link LiveEdit}: lit blocks on the ground and the walls, a show in the sky, afterimages of the dancer. Hidden behind blocks like everything else. */
final class Stage {
    private static final int REACH = 9, FLOOR = 7, MOST = 620;

    /** One lit side of a block. far is the distance from the player, turn the direction (0-1), row the height over the ground. */
    private record Cell(Vec3d a, Vec3d b, Vec3d c, Vec3d d, boolean floor, float far, float turn, int row, int x, int z, int column) {}
    private record Ghost(Figure body, Vec3d at, long from, float hue) {}
    /** Below zero: a soft one, from a note. */
    private record Wave(long from, double power, float hue) {}
    private record Bolt(Vec3d a, Vec3d b, long from, long seed) {}

    private final LiveEdit edit;
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final List<Cell> cells = new ArrayList<>();
    private final ArrayDeque<Ghost> bodies = new ArrayDeque<>();
    private final ArrayDeque<Wave> waves = new ArrayDeque<>();
    private final List<Bolt> bolts = new ArrayList<>();
    private final Debris debris = new Debris();
    private final Random rnd = new Random();
    private Vec3d middle = Vec3d.ZERO;
    private BlockPos at;
    private int age, number, pattern;
    /** Room for steps (0-1) and for jumps (blocks). */
    double wide = 1, high = 1.5;

    Stage(LiveEdit edit) { this.edit = edit; }

    void begin() { at = null; tick(); }

    void end() { cells.clear(); bodies.clear(); waves.clear(); bolts.clear(); debris.clear(); }

    void tick() {
        BlockPos p = mc.player.getBlockPos();
        if (p.equals(at) && ++age % 20 != 0) return;
        at = p;
        middle = mc.player.getEntityPos();
        scan();
        // the dancer does not go into a wall or the ceiling
        wide = 1;
        Vec3d chest = middle.add(0, 1, 0);
        for (int i = 0; i < 8; i++) wide = Math.min(wide, Math.max(0, free(chest, Vec3d.fromPolar(0, i * 45), 1.6) - 0.5) / 0.75);
        high = Math.max(0, free(chest, new Vec3d(0, 1, 0), 2.6) - 1.0);
    }

    private double free(Vec3d from, Vec3d way, double most) {
        HitResult h = mc.world.raycast(new RaycastContext(from, from.add(way.multiply(most)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return h.getType() == HitResult.Type.MISS ? most : h.getPos().distanceTo(from);
    }

    private void scan() {
        cells.clear();
        BlockPos.Mutable n = new BlockPos.Mutable();
        List<Cell> walls = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) {
            if (x * x + z * z > REACH * REACH) continue;
            for (int y = -3; y <= 5; y++) {
                BlockPos b = at.add(x, y, z);
                BlockState s = mc.world.getBlockState(b);
                if (s.isAir()) continue;
                if (y <= 1 && x * x + z * z <= FLOOR * FLOOR) side(cells, b, s, Direction.UP, n);
                if (y < 0) continue;
                // only the sides that look towards the player
                if (x > 0) side(walls, b, s, Direction.WEST, n);
                if (x < 0) side(walls, b, s, Direction.EAST, n);
                if (z > 0) side(walls, b, s, Direction.NORTH, n);
                if (z < 0) side(walls, b, s, Direction.SOUTH, n);
            }
        }
        walls.sort(Comparator.comparingDouble(Cell::far));
        for (Cell c : walls) { if (cells.size() >= MOST) break; cells.add(c); }
    }

    private void side(List<Cell> to, BlockPos b, BlockState s, Direction d, BlockPos.Mutable n) {
        n.set(b, d);
        if (!s.isSideSolidFullSquare(mc.world, b, d) || mc.world.getBlockState(n).isOpaqueFullCube()) return;
        boolean floor = d == Direction.UP;
        Vec3d out = Vec3d.of(d.getVector()), c = Vec3d.ofCenter(b).add(out.multiply(0.512));
        Vec3d u = floor ? new Vec3d(0.45, 0, 0) : new Vec3d(out.z * 0.45, 0, -out.x * 0.45), v = floor ? new Vec3d(0, 0, 0.45) : new Vec3d(0, 0.45, 0);
        double dx = c.x - middle.x, dz = c.z - middle.z;
        to.add(new Cell(c.subtract(u).subtract(v), c.add(u).subtract(v), c.add(u).add(v), c.subtract(u).add(v), floor, (float) Math.hypot(dx, dz),
                (float) (Math.atan2(dz, dx) / Math.PI / 2 + 0.5), b.getY() - at.getY(), b.getX() - at.getX(), b.getZ() - at.getZ(), d.getAxis() == Direction.Axis.X ? b.getZ() : b.getX()));
    }

    // ------------------------------------------------------------------ events

    void beat(int n, double lively) {
        number = n;
        if (n % 8 == 0) pattern = rnd.nextInt(5);
        if (edit.soft() < 0.6 || n % 4 == 0) waves.addLast(new Wave(System.nanoTime(), (0.5 + 0.5 * lively) * (1 - 0.6 * edit.soft()), n * 0.13f % 1));
        if (waves.size() > 5) waves.removeFirst();
        if (lively > 0.72 && n % 4 == 0 && edit.soft() < 0.5) sparks(14, 4.5);
    }

    /** A note of the melody: a wide, slow breath of light. */
    void note(double soft) {
        waves.addLast(new Wave(System.nanoTime(), -(0.35 + 0.25 * soft), 0));
        if (waves.size() > 7) waves.removeFirst();
    }

    void drop() {
        waves.addLast(new Wave(System.nanoTime(), 1.6, 0));
        sparks(70, 8);
        for (int i = 0; i < 5; i++) {
            double a = i / 5.0 * Math.PI * 2 + rnd.nextDouble(), r = 7 + rnd.nextDouble() * 8;
            Vec3d b = middle.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            bolts.add(new Bolt(b.add(rnd.nextGaussian() * 4, 34, rnd.nextGaussian() * 4), Fx.ground(b), System.nanoTime() + i * 70_000_000L, rnd.nextLong()));
        }
    }

    /** Cubes of light thrown up around the player. */
    private void sparks(int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, r = 0.7 + rnd.nextDouble();
            Debris.Piece p = debris.add(middle.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), new Vec3d(Math.cos(a), 1.1 + rnd.nextDouble(), Math.sin(a)).multiply(speed * (0.4 + rnd.nextDouble() * 0.6)),
                    0.03 + rnd.nextDouble() * 0.05, 0.9 + rnd.nextDouble() * 0.7);
            p.rgb = edit.tint(rnd.nextFloat(), 1) | 0xFF000000;
        }
    }

    /** The pose of this moment stays behind for a while. */
    void ghost() {
        if (Dance.amount() < 0.5 || mc.player == null) return;
        Figure f = new Figure(mc.player);
        DancePose d = Dance.pose();
        for (int i = 0; i < 6; i++) {
            f.tiltX[i] = (float) -Math.toDegrees(d.pitch[i]);
            f.tiltY[i] = (float) -Math.toDegrees(d.yaw[i]);
            f.tiltZ[i] = (float) Math.toDegrees(d.roll[i]);
        }
        f.pose = Dance.whole(Figure.PIXEL);
        bodies.addLast(new Ghost(f, mc.player.getEntityPos(), System.nanoTime(), number * 0.21f % 1));
        if (bodies.size() > 5) bodies.removeFirst();
    }

    // ------------------------------------------------------------------ picture

    void render(Render3D.Ctx c, boolean ground, boolean sky) {
        long now = System.nanoTime();
        if (now - keptAt > 900_000_000L) keptAt = now - 90_000_000L;
        for (; now - keptAt >= 90_000_000L; keptAt += 90_000_000L) tunes[kept++ % tunes.length] = Bridges.MUSIC.tune();
        waves.removeIf(w -> now - w.from > 1_800_000_000L);
        if (ground) blocks(c, now);
        if (sky) sky(c, now);
        bodies.removeIf(g -> now - g.from > 620_000_000L);
        for (Ghost g : bodies) {
            double t = (now - g.from) / 0.62e9;
            int col = edit.tint(g.hue, 0.34 * (1 - t) * (1 - t) * Math.min(1, t * 8));
            if (col >>> 24 > 2) g.body.glow(c, g.at, 1.04 + 0.40 * Fx.out(t), col);
        }
        bolts.removeIf(b -> now - b.from > 420_000_000L);
        for (Bolt b : bolts) {
            double t = (now - b.from) / 0.42e9;
            if (t < 0) continue;
            double a = (1 - t) * (t < 0.25 || t > 0.4 ? 1 : 0.4);
            Fx.bolt(c, b.a, b.b, 14, 1.3, b.seed, 0.05, 0.8, edit.tint(0.4, 0.9 * a));
            Fx.shockwave(c, b.b, 3.2, t, 0.8, i -> edit.tint(i / 56.0, 0.8));
        }
        debris.render(c);
        for (int side = 0; side < 2; side++) {
            double m = Dance.muzzle(side);
            if (m < 0.08) continue;
            var h = Dance.hand(side);
            double yaw = Math.toRadians(edit.dancer().bodyYaw), sin = Math.sin(yaw), cos = Math.cos(yaw);
            Vec3d at = Render3D.lerpPos(edit.dancer(), c.tickDelta).add(-cos * h.x - sin * h.z, h.y, -sin * h.x + cos * h.z);
            Render3D.glowDot(c, at.x, at.y, at.z, 0.10 + 0.22 * m, ColorUtil.withAlpha(0xFFFFD28A, (int) (255 * m)));
            Render3D.glowDot(c, at.x, at.y, at.z, 0.05 + 0.08 * m, ColorUtil.withAlpha(0xFFFFFFFF, (int) (255 * m)));
        }
    }

    private final double[] tunes = new double[96];
    private int kept;
    private long keptAt = System.nanoTime();

    /** The melody of the last seconds, laid around the dancer to both sides, the newest note in front; turn 0-1. */
    private double history(double turn) {
        double ago = Math.abs(MathHelper.wrapDegrees(turn * 360 - (mc.player.bodyYaw + 90))) / 180 * (tunes.length - 4);
        int a = (int) ago;
        double f = ago - a;
        return tunes[Math.floorMod(kept - 1 - a, tunes.length)] * (1 - f) + tunes[Math.floorMod(kept - 2 - a, tunes.length)] * f;
    }

    private static double hash(int a, int b, int c) {
        int h = a * 374761393 + b * 668265263 + c * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    private void blocks(Render3D.Ctx c, long now) {
        double beat = edit.beatClock(), f = beat - Math.floor(beat), glow = Math.min(1.2, edit.power()) * (0.25 + 0.75 * edit.lively());
        double fall = Math.pow(1 - f, 1.4), loud = Bridges.MUSIC.energy(), kick = edit.kick(), disco = 1 - edit.soft();
        int n = (int) Math.floor(beat);
        for (Cell q : cells) {
            double v = 0, hue = q.far * 0.05 + n * 0.07;
            for (Wave w : waves) {
                if (w.power < 0) continue;
                double r = (now - w.from) / 1e9 * 10, off = (q.far + Math.max(0, q.row) * 0.6 - r) / (q.floor ? 0.9 : 1.1);
                if (Math.abs(off) < 3) v += 0.85 * w.power * Math.exp(-off * off) * Math.max(0, 1 - r / 14);
            }
            if (q.floor) {
                boolean lit = switch (pattern) {
                    case 0 -> (q.x + q.z + n & 1) == 0;                                  // chequered
                    case 1 -> hash(q.x, q.z, n) > 0.66;                                  // scattered
                    case 2 -> Math.abs(q.x) == n % 4 || Math.abs(q.z) == n % 4;          // lines
                    case 3 -> ((int) (q.turn * 12) + n) % 3 == 0;                        // rays
                    default -> ((int) q.far + n) % 3 == 0;                               // circles
                };
                if (lit && loud > 0.03) v += 0.42 * fall * disco;
                v *= 1 - 0.6 * Fx.part(q.far, 4.5, 8);
            } else {
                // columns of sound climbing the wall
                // and the melody as a line of light that rises and falls
                double line = (q.row - 1.8 - 1.8 * history(q.turn)) / 0.9;
                v += 0.6 * (1 - disco) * Math.min(1, loud * 3) * Math.exp(-line * line);
                double tall = disco * (0.35 + 0.65 * hash(q.column, 3, n)) * loud * 4.2 * (0.45 + 0.55 * fall) + disco * kick * 1.6;
                if (q.row < tall) v += 0.5 * Math.min(1, tall - q.row);
                hue += q.row * 0.08;
            }
            if (disco < 0.99) {
                double hued = 0.5 + 0.3 * Bridges.MUSIC.tune();
                if (q.floor) pool(c, q, now, hued, glow * (1 - disco)); else v += breath(q.far + Math.max(0, q.row) * 0.8, now) * (1 - disco);
                hue = hue % 1 * disco + hued * (1 - disco);
            }
            double a = Math.min(0.75, v * glow * 0.8);
            if (a < 0.015) continue;
            int col = edit.tint(hue % 1, a);
            Render3D.quad(c, Render3D.GLOW, q.a, q.b, q.c, q.d, col, col, col, col);
        }
    }

    /** The light of the last notes at some distance from the dancer. */
    private double breath(double far, long now) {
        double v = 0;
        for (Wave w : waves) if (w.power < 0) {
            double t = (now - w.from) / 1.8e9, off = (far - 1 - t * 7) / 2.4;
            v -= w.power * Math.exp(-off * off) * Math.min(1, t * 10) * (1 - t) * (1 - t);
        }
        return v;
    }

    /** Light without edges on the ground, not squares of a dance floor. */
    private void pool(Render3D.Ctx c, Cell q, long now, double hue, double glow) {
        Vec3d mid = q.a.add(q.c).multiply(0.5);
        Vec3d[] p = new Vec3d[4];
        int[] col = new int[4];
        int seen = 0;
        for (int i = 0; i < 4; i++) {
            Vec3d one = i == 0 ? q.a : i == 1 ? q.b : i == 2 ? q.c : q.d;
            p[i] = mid.add(one.subtract(mid).multiply(0.5 / 0.45));
            double far = Math.hypot(p[i].x - middle.x, p[i].z - middle.z);
            col[i] = edit.tint(hue, Math.min(0.5, 0.55 * glow * breath(far, now) * (1 - Fx.part(far, 3, 7))));
            seen = Math.max(seen, col[i] >>> 24);
        }
        if (seen > 2) Render3D.quad(c, Render3D.GLOW, p[0], p[1], p[2], p[3], col[0], col[1], col[2], col[3]);
    }

    private void sky(Render3D.Ctx c, long now) {
        double beat = edit.beatClock(), live = edit.lively(), kick = edit.kick(), loud = Bridges.MUSIC.energy(), power = Math.min(1.3, edit.power()), awake = Math.min(1, loud * 3);
        int n = (int) Math.floor(beat);
        Vec3d o = middle;
        // a ring of columns far away, like an equaliser around the horizon
        int columns = 56;
        double r = 58, f = Math.min(1, (beat - n) * 3);
        for (int i = 0; i < columns && awake > 0.02; i++) {
            double a = i / (double) columns * Math.PI * 2, b = a + Math.PI * 2 / columns * (0.62 + 0.38 * Fx.part(edit.soft(), 0.4, 0.6));
            // a calm song draws its melody around the horizon
            double soft = edit.soft(), tune = (7 + 6 * history(i / (double) columns)) * Math.min(1, loud * 2.5);
            double tall = soft * tune + (soft > 0.6 ? 0 : 1 - soft) * (2 + 22 * loud * MathHelper.lerp(f, hash(i, 7, n - 1), hash(i, 7, n)) * (0.5 + 0.5 * live) + 9 * kick * (i % 2 == 0 ? 1 : 0.5)), next = soft < 0.6 ? tall : tall + soft * 6 * (history((i + 1) / (double) columns) - history(i / (double) columns)) * Math.min(1, loud * 2.5);
            int low = edit.tint(soft > 0.6 ? 0.5 : i / (double) columns * 2 % 1, 0.42 * power * awake), top = low & 0xFFFFFF;
            Vec3d p = o.add(Math.cos(a) * r, -3, Math.sin(a) * r), q = o.add(Math.cos(b) * r, -3, Math.sin(b) * r);
            Render3D.quad(c, Render3D.GLOW, p, q, q.add(0, next + 3, 0), p.add(0, tall + 3, 0), low, low, top, top);
        }
        // rings opening overhead with the waves
        for (Wave w : waves) {
            if (w.power < 0) continue;
            double t = (now - w.from) / 1.8e9, a = Math.min(1, t * 6) * Math.pow(1 - t, 1.5) * w.power * 0.7 * power;
            Render3D.glowRing(c, o.x, o.y + 34, o.z, 4 + 52 * Fx.out(t), 0.25, 3.6, 72, i -> edit.tint((w.hue + i / 72.0) % 1, a));
        }
        // search lights swinging to the beat
        int lights = 8;
        double flow = Dance.flow(beat);
        for (int i = 0; i < lights && awake > 0.02; i++) {
            double a = i / (double) lights * Math.PI * 2 + flow * 0.05, lean = 0.35 + 0.28 * Math.sin(flow * Math.PI / 4 + i * 0.8);
            Vec3d from = o.add(Math.cos(a) * 21, -1, Math.sin(a) * 21), to = from.add(Math.cos(a) * 46 * lean, 46, Math.sin(a) * 46 * lean);
            int col = edit.tint(i / (double) lights, power * (0.10 + 0.35 * live) * (0.45 + 0.55 * kick) * awake * (1 - 0.65 * edit.soft()));
            Lines3D.line(c, from, to, 0.05, 0.9, col, col & 0xFFFFFF);
        }
        // falling stars, one with every beat
        for (int i = 0; i < 4 && awake > 0.02; i++) {
            int one = n - i;
            double t = (beat - one) / 3.5, a = hash(one, 1, 5) * Math.PI * 2;
            if (t < 0 || t > 1) continue;
            Vec3d from = o.add(Math.cos(a) * 46, 30 + 16 * hash(one, 2, 5), Math.sin(a) * 46), way = new Vec3d(-Math.sin(a) * 34, -12, Math.cos(a) * 34);
            double head = Fx.out(t);
            int col = edit.tint(hash(one, 3, 5), 0.9 * power * Math.sin(t * Math.PI));
            Lines3D.line(c, from.add(way.multiply(Math.max(0, head - 0.28))), from.add(way.multiply(head)), 0.06, 0.7, col & 0xFFFFFF, col);
        }
    }
}
