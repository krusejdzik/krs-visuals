package pl.krs.visuals.effect;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Vtx;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Footprints left on soft ground; they stay in the world and slowly wear away. */
public class Footprints extends Module {
    private static final int MAX = 400;
    private static final float CELL = 1f / 32f;
    private static final double RADIUS = 48;

    private static final String[] SAND_GRID = {".+####+.", "+######+", "+######+", ".+####+.", "........", ".+####+.",
            "+######+", "+######+", "+#----#+", "+######+", "+######+", "..+##+.."};
    private static final String[] EARTH_GRID = {"..####..", ".######.", ".#----#.", "..####..", "........", "..####..",
            ".######.", "#--##--#", "#--##--#", ".######.", ".#----#.", "..####.."};
    private static final String[] MUD_GRID = {"..####..", ".######.", ".###~~#.", "..####..", "........", "..####..",
            ".######.", "########", "##~~####", ".######.", ".######.", "..####.."};
    private static final String[] GRASS_GRID = {"..~#~#..", ".~####~.", ".#-##-~.", "..#~##..", "...+....", "..~##~+.",
            ".######.", ".~#-##~.", "+##~-##.", ".#-###~.", ".~####~.", "..#~#.+."};
    private static final String[] SNOW_GRID = {"..+##+..", ".+####+.", ".+####+.", "..+##+..", "........", "..+##+..",
            ".+####+.", "+##--##+", "+##--##+", ".+####+.", ".+####+.", "..+##+.."};

    private final ModeSetting style = add(new ModeSetting("Style", "Natural", "Natural", "Glowing"));
    private final NumberSetting lifetime = add(new NumberSetting("Lifetime", 20, 4, 60, 1));
    private final NumberSetting strength = add(new NumberSetting("Strength", 1, 0.3, 1.5, 0.05));
    private final NumberSetting size = add(new NumberSetting("Size", 1.3, 0.8, 2, 0.05));
    private final BoolSetting others = add(new BoolSetting("Others", true));
    private final BoolSetting grains = add(new BoolSetting("Grains", true));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> style.is("Glowing")));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6, true).when(() -> style.is("Glowing")));

    /** How far a block has dropped and shrunk (offset, size) while the ground of the preview falls away; null in the game, where the ground stays. */
    public interface Falling { double[] at(int x, int z); }
    public static Falling falling;
    private static final double[] FIRM = {0, 1};

    private final List<Print> prints = new ArrayList<>();
    private final Map<UUID, Track> tracks = new HashMap<>();
    private final Debris debris = new Debris();
    private final Random rnd = new Random();
    private World lastWorld;
    private long lastNano = System.nanoTime();
    private int serial, checkCursor;

    public Footprints() {
        super("Footprints", "Footprints on sand, earth, grass, clay and snow. None on hard ground.", Category.PLAYER);
    }
    private enum Surface {
        SAND, EARTH, MUD, GRASS, SNOW;

        String[] grid() {
            return this == SAND ? SAND_GRID : this == EARTH ? EARTH_GRID : this == MUD ? MUD_GRID : this == GRASS ? GRASS_GRID : SNOW_GRID;
        }
        float lifeFactor() { return this == MUD ? 1.6f : this == GRASS ? 0.6f : this == SNOW ? 1.3f : 1f; }
        static Surface of(Block b) {
            if (b == Blocks.SAND || b == Blocks.RED_SAND || b == Blocks.SUSPICIOUS_SAND || b == Blocks.SOUL_SAND || b == Blocks.SOUL_SOIL) return SAND;
            if (b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.ROOTED_DIRT || b == Blocks.FARMLAND
                    || b == Blocks.DIRT_PATH || b == Blocks.PODZOL || b == Blocks.MYCELIUM || b == Blocks.GRAVEL) return EARTH;
            if (b == Blocks.MUD || b == Blocks.CLAY || b == Blocks.MUDDY_MANGROVE_ROOTS) return MUD;
            if (b == Blocks.GRASS_BLOCK || b == Blocks.MOSS_BLOCK) return GRASS;
            return b == Blocks.SNOW_BLOCK || b == Blocks.SNOW || b == Blocks.POWDER_SNOW ? SNOW : null;
        }
    }
    private record Run(float u0, float u1, float v0, float v1, int rgb, int rank) {}
    private record Hit(BlockPos pos, BlockState state, Surface surface, double top) {}
    private static final class Print {
        BlockPos pos; BlockState state; Surface surface;
        double x, y, z, blockTop; float fx, fz, sx, sz, alpha, deep = 1f, life, age, phase; int grainRgb;
        Run[] runs; boolean fill, rain; long lightTime; int light;
    }
    private static final class Track { double x, z, prevY, dist, peakY; boolean init, air, left = true; }
    @Override
    protected void onEnable() { clear(); lastWorld = mc.world; lastNano = System.nanoTime(); }
    @Override
    protected void onDisable() { clear(); }
    private void clear() { prints.clear(); tracks.clear(); debris.clear(); checkCursor = 0; }
    @Override
    public void onTick() {
        if (!inGame()) return;
        if (mc.world != lastWorld) { lastWorld = mc.world; clear(); }
        Vec3d self = mc.player.getEntityPos();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p.isSpectator() || p.isInvisible()) continue;
            if (p != mc.player && !others.isOn()) continue;
            Vec3d pos = p.getEntityPos();
            if (p != mc.player && pos.squaredDistanceTo(self) > RADIUS * RADIUS) continue;
            Track t = tracks.computeIfAbsent(p.getUuid(), k -> new Track());
            boolean ground = p.isOnGround();
            boolean blocked = p.isTouchingWater() || p.isGliding() || p.isSwimming() || p.hasVehicle()
                    || p == mc.player && Ride.rides() || p.isClimbing() || p.getAbilities().flying;
            if (!t.init) { t.init = true; t.x = pos.x; t.z = pos.z; t.prevY = pos.y; t.peakY = pos.y; }
            double dx = pos.x - t.x, dz = pos.z - t.z, moved = Math.hypot(dx, dz);
            if (moved > 4 || Math.abs(pos.y - t.prevY) > 4) { // teleport
                t.x = pos.x; t.z = pos.z; t.prevY = pos.y; t.peakY = pos.y; t.dist = 0; t.air = false;
                continue;
            }
            if (!ground && !blocked) {
                if (!t.air) { t.air = true; t.peakY = pos.y; }
                else if (pos.y > t.peakY) t.peakY = pos.y;
            } else if (ground) {
                if (t.air) {
                    if (!blocked && t.peakY - pos.y > 0.5) landing(p, pos);
                    t.air = false;
                }
            } else t.air = false;
            if (ground && !blocked && moved > 1e-4) {
                double th = p.isSneaking() ? 0.5 : p.isSprinting() ? 1.05 : 0.75;
                double ux = dx / moved, uz = dz / moved, base = t.dist;
                t.dist += moved;
                int n = 0;
                while (t.dist >= th) {
                    double frac = (n + 1) * th - base;
                    frac = Math.max(0, Math.min(1, frac / moved));
                    placeFoot(t.x + dx * frac, pos.y, t.z + dz * frac, ux, uz, t.left, false, p.isSprinting());
                    t.left = !t.left;
                    t.dist -= th;
                    n++;
                }
            } else t.dist = 0;
            t.x = pos.x; t.z = pos.z; t.prevY = pos.y;
        }
        checkPrints();
    }
    private void landing(PlayerEntity pl, Vec3d pos) {
        float yaw = pl.getBodyYaw();
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        Print a = placeFoot(pos.x, pos.y, pos.z, fx, fz, true, true, false);
        Print b = placeFoot(pos.x, pos.y, pos.z, fx, fz, false, true, false);
        Print one = a != null ? a : b;
        if (one == null || !grains.isOn()) return;
        for (int i = 0; i < 5; i++) {
            double a0 = rnd.nextDouble() * Math.PI * 2, sp = 0.4 + rnd.nextDouble() * 1.1;
            Debris.Piece q = debris.add(new Vec3d(pos.x + Math.cos(a0) * 0.1, pos.y + 0.04, pos.z + Math.sin(a0) * 0.1),
                    new Vec3d(Math.cos(a0) * sp, 1.0 + rnd.nextDouble() * 1.2, Math.sin(a0) * sp),
                    0.018 + rnd.nextDouble() * 0.022, 0.45 + rnd.nextDouble() * 0.45);
            q.rgb = 0xFF000000 | (i % 2 == 0 ? one.grainRgb : mixWhite(one.grainRgb));
        }
    }
    private Print placeFoot(double x, double feetY, double z, double dirX, double dirZ, boolean left, boolean deep, boolean sprint) {
        double len = Math.hypot(dirX, dirZ);
        if (len < 1e-6) return null;
        double ux = dirX / len, uz = dirZ / len, lx = uz, lz = -ux, side = left ? 1 : -1;
        double gap = 0.12 * Math.sqrt(size.get()) * side, cx = x + lx * gap, cz = z + lz * gap;
        double c = Math.cos(Math.toRadians(6)), s = Math.sin(Math.toRadians(6));
        double fx = ux * c + lx * side * s, fz = uz * c + lz * side * s, fl = Math.hypot(fx, fz);
        if (fl < 1e-6) return null;
        return addPrint(cx, feetY, cz, fx / fl, fz / fl, deep, sprint);
    }
    private Print addPrint(double x, double feetY, double z, double fx, double fz, boolean deep, boolean sprint) {
        World w = mc.world;
        if (w == null) return null;
        Hit h = surfaceAt(w, x, feetY, z);
        if (h == null) return null;
        Surface sf = h.surface();
        int[] pal = palette(h.state().getBlock(), sf);
        double sx = fz, sz = -fx;
        String[] grid = sf.grid();
        boolean fill = sf == Surface.MUD && (h.state().isOf(Blocks.MUD) || h.state().isOf(Blocks.MUDDY_MANGROVE_ROOTS));
        int[][] rank = new int[12][8];
        if (sf == Surface.SAND) sandRanks(grid, rank); else if (fill) fillRanks(rank);
        boolean[][] drop = new boolean[12][8];
        float cell = CELL * size.getFloat();
        int by = h.pos().getY();
        for (int r = 0; r < 12; r++) for (int c = 0; c < 8; c++) {
            if (grid[r].charAt(c) == '.') continue;
            double u0 = (c - 4) * cell, v0 = (r - 6) * cell;
            drop[r][c] = !cornersMatch(w, x, z, sx, sz, fx, fz, u0, u0 + cell, v0, v0 + cell, by, h.top());
        }
        List<Run> runs = new ArrayList<>();
        for (int r = 0; r < 12; r++) for (int c = 0; c < 8; ) {
            char ch = grid[r].charAt(c);
            if (ch == '.' || drop[r][c]) { c++; continue; }
            int rk = rank[r][c], rgb = roleColor(ch, pal), start = c;
            while (c < 8 && !drop[r][c] && grid[r].charAt(c) == ch && rank[r][c] == rk) c++;
            float u0 = (start - 4) * cell, u1 = (c - 4) * cell, v0 = (r - 6) * cell;
            runs.add(new Run(u0, u1, v0, v0 + cell, rgb, rk));
        }
        if (runs.isEmpty()) return null;
        Print p = new Print();
        p.pos = h.pos(); p.state = h.state(); p.surface = sf; p.fill = fill;
        p.x = x; p.z = z; p.blockTop = h.top();
        p.y = h.top() + 0.004 + ((serial++) & 7) * 0.0008;
        p.fx = (float) fx; p.fz = (float) fz; p.sx = (float) sx; p.sz = (float) sz;
        p.runs = runs.toArray(new Run[0]);
        p.alpha = switch (sf) {
            case SAND -> 0.68f; case EARTH -> 0.85f; case MUD -> h.state().isOf(Blocks.CLAY) ? 0.58f : 0.74f;
            case GRASS -> 0.8f; case SNOW -> 0.62f;
        };
        p.deep = deep ? 1.12f : 1f; p.life = (float) (lifetime.get() * sf.lifeFactor());
        p.phase = rnd.nextFloat() * 6.283f; p.grainRgb = pal[1];
        if (prints.size() >= MAX) prints.remove(0);
        prints.add(p);
        if (sprint && sf == Surface.SAND && grains.isOn()) for (int i = 0; i < 3; i++) {
            double bx = -p.fx, bz = -p.fz;
            Vec3d v = new Vec3d(bx * (0.9 + rnd.nextDouble() * 1.1) - bz * (rnd.nextDouble() - 0.5) * 0.9,
                    1.0 + rnd.nextDouble() * 1.1, bz * (0.9 + rnd.nextDouble() * 1.1) + bx * (rnd.nextDouble() - 0.5) * 0.9);
            Debris.Piece q = debris.add(new Vec3d(p.x, p.blockTop + 0.03, p.z), v,
                    0.016 + rnd.nextDouble() * 0.02, 0.4 + rnd.nextDouble() * 0.4);
            q.rgb = 0xFF000000 | (i == 0 ? pal[0] : pal[1]);
        }
        return p;
    }
    private void checkPrints() {
        if (prints.isEmpty()) { checkCursor = 0; return; }
        for (int k = 0; k < 8 && !prints.isEmpty(); k++) {
            if (checkCursor >= prints.size()) checkCursor = 0;
            Print p = prints.get(checkCursor);
            if (mc.world.getBlockState(p.pos) != p.state) prints.remove(checkCursor);
            else checkCursor++;
        }
    }
    /** The colour a wheel leaves on soft ground here, 0 on hard ground. */
    static int track(Vec3d at) {
        Hit h = surfaceAt(net.minecraft.client.MinecraftClient.getInstance().world, at.x, at.y, at.z);
        return h == null ? 0 : 0xFF000000 | palette(h.state().getBlock(), h.surface())[h.surface() == Surface.SNOW ? 3 : 0];
    }

    private static Hit surfaceAt(World w, double x, double feetY, double z) {
        BlockPos low = new BlockPos(MathHelper.floor(x), MathHelper.floor(feetY - 0.05), MathHelper.floor(z));
        Hit above = probe(w, low.up(), feetY);
        if (above != null && above.surface() == Surface.SNOW && above.top() - feetY <= 0.2) return above;
        Hit base = probe(w, low, feetY);
        return base != null ? base : above;
    }
    private static Hit probe(World w, BlockPos pos, double feetY) {
        BlockState st = w.getBlockState(pos);
        Surface sf = Surface.of(st.getBlock());
        if (sf == null) return null;
        double t = shapeTop(w, pos, st);
        if (Double.isNaN(t)) return null;
        double top = pos.getY() + t;
        if (top < feetY - 0.35 || top > feetY + 0.35) return null;
        return new Hit(pos, st, sf, top);
    }
    private static double shapeTop(World w, BlockPos pos, BlockState st) {
        VoxelShape c = st.getCollisionShape(w, pos), o = st.getOutlineShape(w, pos);
        double tc = c.isEmpty() ? -1 : c.getMax(Direction.Axis.Y), to = o.isEmpty() ? -1 : o.getMax(Direction.Axis.Y);
        double t = Math.max(tc, to);
        VoxelShape sh = tc >= to ? c : o;
        if (t <= 0 || sh.isEmpty()) return Double.NaN;
        Box b = sh.getBoundingBox();
        if (b.minX > 1e-3 || b.minZ > 1e-3 || b.maxX < 1 - 1e-3 || b.maxZ < 1 - 1e-3) return Double.NaN;
        return t;
    }
    private static boolean cornersMatch(World w, double x, double z, double sx, double sz, double fx, double fz,
                                        double u0, double u1, double v0, double v1, int by, double baseTop) {
        return sameTop(w, x + sx * u0 + fx * v0, z + sz * u0 + fz * v0, by, baseTop)
                && sameTop(w, x + sx * u0 + fx * v1, z + sz * u0 + fz * v1, by, baseTop)
                && sameTop(w, x + sx * u1 + fx * v1, z + sz * u1 + fz * v1, by, baseTop)
                && sameTop(w, x + sx * u1 + fx * v0, z + sz * u1 + fz * v0, by, baseTop);
    }
    private static boolean sameTop(World w, double wx, double wz, int by, double baseTop) {
        BlockPos np = new BlockPos(MathHelper.floor(wx), by, MathHelper.floor(wz));
        double t = shapeTop(w, np, w.getBlockState(np));
        return !Double.isNaN(t) && Math.abs(np.getY() + t - baseTop) < 0.02;
    }
    private static int[] palette(Block b, Surface sf) {
        switch (sf) {
            case SAND -> {
                if (b == Blocks.RED_SAND) return new int[]{0xB07048, 0xD69A6C, 0xC98A5C, 0x8A5234};
                if (b == Blocks.SOUL_SAND || b == Blocks.SOUL_SOIL) return new int[]{0x4A3A32, 0x6B5548, 0x5A463C, 0x332722};
                return new int[]{0xB89B62, 0xD9C18C, 0xC7AC76, 0x8F7648};
            }
            case EARTH -> {
                int main = b == Blocks.PODZOL ? 0x6B4828 : b == Blocks.MYCELIUM ? 0x5E4B55 : b == Blocks.GRAVEL ? 0x6A6563
                        : b == Blocks.DIRT_PATH ? 0x6A4B2E : b == Blocks.FARMLAND ? 0x4E3524 : 0x4A301E;
                return new int[]{main, scale(main, 1.25f), scale(main, 1.1f), scale(main, 0.68f)};
            }
            case MUD -> {
                if (b == Blocks.CLAY) return new int[]{0x7F8593, 0xC2CBD9, 0x9BA3B4, 0x5F6574};
                if (b == Blocks.MUDDY_MANGROVE_ROOTS) return new int[]{0x33291F, 0x5A4A3A, 0x463A2E, 0x201812};
                return new int[]{0x1B1719, 0x8A8488, 0x67616A, 0x100E0F};
            }
            case GRASS -> { return new int[]{0x2C471B, 0x86B04E, 0x3C5B24, 0x1E3312}; }
            default -> { return new int[]{0x9DB3CC, 0xFFFFFF, 0xBDD0E4, 0x7E96B3}; }
        }
    }
    private static int roleColor(char ch, int[] pal) {
        return switch (ch) { case '+' -> pal[1]; case '~' -> pal[2]; case '-' -> pal[3]; default -> pal[0]; };
    }
    private static int scale(int rgb, float k) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * k));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * k));
        int b = Math.min(255, Math.round((rgb & 255) * k));
        return (r << 16) | (g << 8) | b;
    }
    private static int mixWhite(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        return ((r + (255 - r) / 3) << 16) | ((g + (255 - g) / 3) << 8) | (b + (255 - b) / 3);
    }
    private static void sandRanks(String[] grid, int[][] rank) {
        int[][] dist = new int[12][8];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int r = 0; r < 12; r++) for (int c = 0; c < 8; c++) {
            if (grid[r].charAt(c) == '.') continue;
            boolean edge = r == 0 || r == 11 || c == 0 || c == 7
                    || grid[r - 1].charAt(c) == '.' || grid[r + 1].charAt(c) == '.'
                    || grid[r].charAt(c - 1) == '.' || grid[r].charAt(c + 1) == '.';
            if (edge) { dist[r][c] = 1; q.add(new int[]{r, c}); }
        }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] d : dirs) {
                int r = p[0] + d[0], c = p[1] + d[1];
                if (r < 0 || r >= 12 || c < 0 || c >= 8 || grid[r].charAt(c) == '.' || dist[r][c] != 0) continue;
                dist[r][c] = dist[p[0]][p[1]] + 1;
                q.add(new int[]{r, c});
            }
        }
        for (int r = 0; r < 12; r++) for (int c = 0; c < 8; c++) if (dist[r][c] > 0) rank[r][c] = Math.min(2, dist[r][c] - 1);
    }
    private static void fillRanks(int[][] rank) {
        for (int r = 0; r < 12; r++) for (int c = 0; c < 8; c++) {
            double dx = (c + 0.5) / 4.0 - 1, dy = (r + 0.5) / 6.0 - 1;
            rank[r][c] = Math.min(3, (int) (Math.sqrt(dx * dx + dy * dy) / 1.4142 * 4));
        }
    }
    private static float ss(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }
    private static float keep(Print p, int rank, float t) {
        if (p.surface == Surface.SAND) {
            if (rank == 0) return 1f - ss(0.15f, 0.55f, t);
            if (rank == 1) return 1f - ss(0.40f, 0.80f, t);
            return 1f;
        }
        if (p.surface == Surface.MUD && p.fill) {
            float start = 0.10f + rank * 0.17f;
            return 1f - ss(start, start + 0.16f, t);
        }
        return 1f;
    }
    @Override
    public void onWorldRender(Render3D.Ctx c) {
        long nowN = System.nanoTime();
        double dt = Math.max(0, Math.min(0.1, (nowN - lastNano) / 1e9));
        lastNano = nowN;
        if (prints.isEmpty()) { debris.render(c); return; }
        boolean natural = !style.is("Glowing");
        float str = strength.getFloat();
        VertexConsumer vc = natural ? c.buffer(Fx.clear()) : null;
        MatrixStack.Entry m = c.matrices.peek();
        double now = VisualUtil.now();
        Iterator<Print> it = prints.iterator();
        while (it.hasNext()) {
            Print p = it.next();
            float rate = !p.rain ? 1f : p.surface == Surface.SNOW ? 2f : 1.6f;
            p.age += (float) (dt * rate);
            if (p.age >= p.life) { it.remove(); continue; }
            double dx = p.x - c.camera.x, dz = p.z - c.camera.z;
            if (dx * dx + dz * dz > RADIUS * RADIUS) continue;
            refresh(p);
            float t = p.age / p.life;
            float env = ss(0f, 0.1f, p.age) * (1f - ss(0.85f, 1f, t));
            float base = Math.min(0.92f, p.alpha * p.deep * str) * env;
            if (base <= 0.004f) continue;
            // no print is longer than this
            if (Vtx.behind(dx, p.y - c.camera.y, dz, falling == null ? 1.5 * size.getFloat() : 1000)) continue;
            if (natural) {
                for (Run r : p.runs) {
                    float a = base * keep(p, r.rank(), t);
                    double[] g = ground(p, r);
                    a *= held(g);
                    if (a * 255f < 2f) continue;
                    int argb = ((Math.min(255, Math.round(a * 255f)) & 0xFF) << 24) | r.rgb();
                    double x00 = p.x + p.sx * r.u0() + p.fx * r.v0(), z00 = p.z + p.sz * r.u0() + p.fz * r.v0();
                    double x01 = p.x + p.sx * r.u0() + p.fx * r.v1(), z01 = p.z + p.sz * r.u0() + p.fz * r.v1();
                    double x11 = p.x + p.sx * r.u1() + p.fx * r.v1(), z11 = p.z + p.sz * r.u1() + p.fz * r.v1();
                    double x10 = p.x + p.sx * r.u1() + p.fx * r.v0(), z10 = p.z + p.sz * r.u1() + p.fz * r.v0();
                    if (g == FIRM) {
                        double y = p.y - c.camera.y, cx = c.camera.x, cz = c.camera.z;
                        Vtx.put(vc, m, (float) (x00 - cx), (float) y, (float) (z00 - cz), argb, p.light, 0f, 1f, 0f);
                        Vtx.put(vc, m, (float) (x01 - cx), (float) y, (float) (z01 - cz), argb, p.light, 0f, 1f, 0f);
                        Vtx.put(vc, m, (float) (x11 - cx), (float) y, (float) (z11 - cz), argb, p.light, 0f, 1f, 0f);
                        Vtx.put(vc, m, (float) (x10 - cx), (float) y, (float) (z10 - cz), argb, p.light, 0f, 1f, 0f);
                        continue;
                    }
                    vertex(vc, m, sunk(x00, p.y, z00, g), c, argb, p.light);
                    vertex(vc, m, sunk(x01, p.y, z01, g), c, argb, p.light);
                    vertex(vc, m, sunk(x11, p.y, z11, g), c, argb, p.light);
                    vertex(vc, m, sunk(x10, p.y, z10, g), c, argb, p.light);
                }
            } else {
                float pulse = 0.68f + 0.26f * (float) Math.sin(now * 2.3 + p.phase);
                float a = base * pulse;
                for (Run r : p.runs) {
                    double[] g = ground(p, r);
                    float k = keep(p, r.rank(), t) * held(g);
                    if (k <= 0.01f) continue;
                    int col = VisualUtil.color(useTheme.isOn(), color, p.phase * 0.1f, a * k);
                    if ((col >>> 24) < 2) continue;
                    Vec3d a0 = sunk(p.x + p.sx * r.u0() + p.fx * r.v0(), p.y, p.z + p.sz * r.u0() + p.fz * r.v0(), g);
                    Vec3d a1 = sunk(p.x + p.sx * r.u0() + p.fx * r.v1(), p.y, p.z + p.sz * r.u0() + p.fz * r.v1(), g);
                    Vec3d a2 = sunk(p.x + p.sx * r.u1() + p.fx * r.v1(), p.y, p.z + p.sz * r.u1() + p.fz * r.v1(), g);
                    Vec3d a3 = sunk(p.x + p.sx * r.u1() + p.fx * r.v0(), p.y, p.z + p.sz * r.u1() + p.fz * r.v0(), g);
                    Render3D.quad(c, Render3D.GLOW, a0, a1, a2, a3, col, col, col, col);
                }
            }
        }
        debris.render(c);
    }
    /** The block under a piece of the print: {how far it dropped, its size, its corner x and z}. */
    private static double[] ground(Print p, Run r) {
        if (falling == null) return FIRM;
        double u = (r.u0() + r.u1()) / 2, v = (r.v0() + r.v1()) / 2;
        int bx = MathHelper.floor(p.x + p.sx * u + p.fx * v), bz = MathHelper.floor(p.z + p.sz * u + p.fz * v);
        double[] g = falling.at(bx, bz);
        return new double[]{g[0], g[1], bx, bz};
    }
    /** The print goes out before its block is gone. */
    private static float held(double[] g) { return g == FIRM ? 1 : ss(0.55f, 0.98f, (float) g[1]); }
    /** A point of the print carried along by its block, which shrinks around its middle. */
    private static Vec3d sunk(double x, double y, double z, double[] g) {
        if (g == FIRM) return new Vec3d(x, y, z);
        double mx = g[2] + 0.5, my = Math.ceil(y - 0.02) - 0.5, mz = g[3] + 0.5;
        return new Vec3d(mx + (x - mx) * g[1], my + g[0] + (y - my) * g[1], mz + (z - mz) * g[1]);
    }
    private static void vertex(VertexConsumer vc, MatrixStack.Entry m, Vec3d p, Render3D.Ctx c,
                               int argb, int light) {
        Vtx.put(vc, m, (float) (p.x - c.camera.x), (float) (p.y - c.camera.y), (float) (p.z - c.camera.z), argb, light, 0f, 1f, 0f);
    }
    private void refresh(Print p) {
        long now = System.currentTimeMillis();
        if (p.lightTime != 0 && now - p.lightTime < 1000) return;
        p.lightTime = now;
        p.light = Fx.light(new Vec3d(p.x, p.blockTop + 0.05, p.z));
        p.rain = mc.world != null && mc.world.isRaining() && mc.world.isSkyVisible(p.pos.up());
    }
}
