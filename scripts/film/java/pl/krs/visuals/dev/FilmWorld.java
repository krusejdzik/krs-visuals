package pl.krs.visuals.dev;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

/** The film set: a clearing between hills with cherry trees, a road through a valley (x=70) and a lake (x=-62). */
final class FilmWorld {
    static final int G = -60, R = 150; // the top block of the flat ground, the reach of the hills
    private static final int F = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;

    private FilmWorld() {}

    static double smooth(double a, double b, double v) { double k = Math.max(0, Math.min(1, (v - a) / (b - a))); return k * k * (3 - 2 * k); }
    private static double hash(int x, int z, int s) { long h = x * 374761393L + z * 668265263L + s * 2147483647L; h = (h ^ (h >> 13)) * 1274126177L; return ((h ^ (h >> 16)) & 0xFFFFFF) / (double) 0xFFFFFF; }
    static double noise(double x, double z, int s) {
        int X = (int) Math.floor(x), Z = (int) Math.floor(z);
        double u = x - X, v = z - Z; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return (hash(X, Z, s) * (1 - u) + hash(X + 1, Z, s) * u) * (1 - v) + (hash(X, Z + 1, s) * (1 - u) + hash(X + 1, Z + 1, s) * u) * v;
    }
    private static double lake(int x, int z) { return Math.hypot((x + 62) / 24.0, (z - 4) / 38.0); }
    /** how far a place is from everything that has to stay flat */
    private static double free(int x, int z) {
        double road = Math.abs(x - 70) - 15, stage = Math.min(Math.hypot(x, z) - 27, Math.hypot(x, z - 100) - 24), shore = (lake(x, z) - 1) * 26 - 5;
        return Math.max(0, Math.min(Math.min(road, stage), shore));
    }
    static int height(int x, int z) {
        double d = free(x, z), n = 0.55 * noise(x / 38.0, z / 38.0, 1) + 0.3 * noise(x / 17.0, z / 17.0, 2) + 0.15 * noise(x / 7.0, z / 7.0, 3);
        return G + (int) Math.round(smooth(0, 46, d) * (4 + 38 * n * n * 1.5));
    }

    static void build(ServerWorld w) {
        Random r = Random.create(41);
        BlockPos.Mutable p = new BlockPos.Mutable();
        BlockState grass = Blocks.GRASS_BLOCK.getDefaultState(), dirt = Blocks.DIRT.getDefaultState(), stone = Blocks.STONE.getDefaultState(), air = Blocks.AIR.getDefaultState();
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            int h = height(x, z);
            double l = lake(x, z);
            boolean steep = Math.abs(height(x + 1, z) - h) + Math.abs(height(x, z + 1) - h) >= 3;
            for (int y = -63; y <= h; y++) w.setBlockState(p.set(x, y, z), y == h ? steep && noise(x / 3.0, z / 3.0, 9) > 0.5 ? stone : grass : y > h - 3 ? dirt : stone, F);
            for (int y = h + 1; y < -48; y++) if (!w.getBlockState(p.set(x, y, z)).isAir()) w.setBlockState(p, air, F);
            if (l < 1) {
                int bed = l < 0.5 ? -63 : l < 0.8 ? -62 : -61;
                for (int y = -63; y <= G; y++) w.setBlockState(p.set(x, y, z), y <= bed ? Blocks.SAND.getDefaultState() : y < G ? Blocks.WATER.getDefaultState() : air, F);
            } else if (l < 1.14) w.setBlockState(p.set(x, G, z), Blocks.SAND.getDefaultState(), F);
            int road = Math.abs(x - 70);
            if (road <= 5) w.setBlockState(p.set(x, G, z), (road == 5 ? Blocks.SMOOTH_STONE : road == 0 && Math.floorMod(z, 8) < 4 ? Blocks.WHITE_CONCRETE : road == 4 ? Blocks.LIGHT_GRAY_CONCRETE : hash(x, z, 5) > 0.5 ? Blocks.GRAY_CONCRETE : Blocks.GRAY_CONCRETE_POWDER).getDefaultState(), F);
        }
        // lamps: along the road and around the clearing
        for (int z = -R + 6; z < R; z += 18) for (int side : new int[]{-8, 8}) lamp(w, 70 + side, z);
        for (int i = 0; i < 7; i++) { double a = i * Math.PI * 2 / 7 + 0.3; lamp(w, (int) Math.round(Math.cos(a) * 21), (int) Math.round(Math.sin(a) * 21)); }
        // trees
        var reg = w.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE);
        for (int gx = -R + 6; gx < R - 6; gx += 8) for (int gz = -R + 6; gz < R - 6; gz += 8) {
            int x = gx + r.nextInt(6), z = gz + r.nextInt(6);
            double d = free(x, z), near = Math.min(Math.hypot(x, z), Math.hypot(x, z - 100));
            if (d < 2.5 || hash(x, z, 7) > 0.74) continue;
            double kind = noise(x / 30.0, z / 30.0, 11);
            RegistryKey<ConfiguredFeature<?, ?>> key = near < 62 ? kind > 0.28 ? TreeConfiguredFeatures.CHERRY : TreeConfiguredFeatures.BIRCH
                    : kind > 0.62 ? TreeConfiguredFeatures.CHERRY : kind > 0.45 ? TreeConfiguredFeatures.FANCY_OAK : kind > 0.3 ? TreeConfiguredFeatures.BIRCH : TreeConfiguredFeatures.SPRUCE;
            BlockPos at = new BlockPos(x, height(x, z) + 1, z);
            w.setBlockState(at.down(), grass, F);
            reg.get(key).generate(w, w.getChunkManager().getChunkGenerator(), r, at);
        }
        // grass and flowers
        Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM};
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            int h = height(x, z);
            p.set(x, h + 1, z);
            if (!w.getBlockState(p.down()).isOf(Blocks.GRASS_BLOCK) || !w.getBlockState(p).isAir()) continue;
            double near = Math.min(Math.hypot(x, z), Math.hypot(x, z - 100)), thick = noise(x / 6.0, z / 6.0, 13), v = r.nextDouble();
            if (near < 5 || near < 13 && v > 0.12 + near / 60 || Math.abs(x - 70) < 13 && v > 0.4) continue;
            if (near < 60 && noise(x / 9.0, z / 9.0, 15) > 0.56 && v < 0.55)
                w.setBlockState(p, Blocks.PINK_PETALS.getDefaultState().with(net.minecraft.state.property.Properties.FLOWER_AMOUNT, 1 + r.nextInt(4)).with(net.minecraft.state.property.Properties.HORIZONTAL_FACING, Direction.fromHorizontalQuarterTurns(r.nextInt(4))), F);
            else if (thick > 0.45 && v < 0.35) w.setBlockState(p, Blocks.SHORT_GRASS.getDefaultState(), F);
            else if (v < 0.4 && v > 0.37) w.setBlockState(p, flowers[(int) (noise(x / 14.0, z / 14.0, 17) * flowers.length) % flowers.length].getDefaultState(), F);
        }
        w.setBlockState(new BlockPos(0, -64, 0), Blocks.LODESTONE.getDefaultState(), F); // built
    }

    static boolean built(ServerWorld w) { return w.getBlockState(new BlockPos(0, -64, 0)).isOf(Blocks.LODESTONE); }

    private static void lamp(ServerWorld w, int x, int z) {
        int h = height(x, z);
        for (int i = 1; i <= 3; i++) w.setBlockState(new BlockPos(x, h + i, z), (i == 1 ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.DARK_OAK_FENCE).getDefaultState(), F);
        w.setBlockState(new BlockPos(x, h + 4, z), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, false), F);
    }
}
