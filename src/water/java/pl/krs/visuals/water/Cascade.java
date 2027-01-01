package pl.krs.visuals.water;

import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.List;

/** A flowing block can turn over a ledge or reach a pool before Minecraft sets FALLING. */
enum Cascade {
    SURFACE, SHEET, FOOT;

    /** Only called for water, once per exposed cell while building its mesh. */
    static Cascade classify(BlockView world, BlockPos pos, FluidState water, BlockPos.Mutable probe) {
        if (water.isStill()) return SURFACE;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        FluidState below = world.getFluidState(probe.set(x, y - 1, z));
        if (below.isIn(FluidTags.WATER)) return below.isStill() ? FOOT : SHEET;
        if (falling(water) || feeds(world.getFluidState(probe.set(x - 1, y, z)))
                || feeds(world.getFluidState(probe.set(x + 1, y, z)))
                || feeds(world.getFluidState(probe.set(x, y, z - 1)))
                || feeds(world.getFluidState(probe.set(x, y, z + 1)))) return SHEET;
        return SURFACE;
    }

    private static boolean falling(FluidState fluid) {
        return fluid.contains(Properties.FALLING) && fluid.get(Properties.FALLING);
    }

    private static boolean feeds(FluidState fluid) { return fluid.isIn(FluidTags.WATER) && falling(fluid); }

    /** Spray starts on the open side of the edge, never inside the falling column or a bank. */
    record Impact(double x, double y, double z, int dx, int dz) {}

    static void edges(BlockView world, BlockPos pos, BlockPos.Mutable probe, List<Impact> out) {
        edge(world, pos, probe, out, -1, 0);
        edge(world, pos, probe, out, 1, 0);
        edge(world, pos, probe, out, 0, -1);
        edge(world, pos, probe, out, 0, 1);
    }

    private static void edge(BlockView world, BlockPos pos, BlockPos.Mutable probe, List<Impact> out, int dx, int dz) {
        int x = pos.getX() + dx, y = pos.getY(), z = pos.getZ() + dz;
        if (!world.getBlockState(probe.set(x, y, z)).isAir()) return;
        FluidState pool = world.getFluidState(probe.set(x, y - 1, z));
        if (!pool.isIn(FluidTags.WATER) || !pool.isStill()) return;
        out.add(new Impact(x + 0.5 - dx * 0.4, y - 1 + pool.getHeight(world, probe), z + 0.5 - dz * 0.4, dx, dz));
    }
}
