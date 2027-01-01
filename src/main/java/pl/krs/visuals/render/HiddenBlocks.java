package pl.krs.visuals.render;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;

import java.util.Arrays;

/**
 * Blocks left out of the drawn world for a moment, because an effect draws them itself.
 * Only the picture changes: the world, collisions and everything sent to the server stay as they are.
 * Read by the threads that build chunk pictures, so the list is replaced as a whole.
 */
public final class HiddenBlocks {
    private static volatile long[] list = {};

    private HiddenBlocks() {}

    /** The old world no longer needs a rebuild. No hidden positions carry over. */
    public static void forget() { if (list.length != 0) list = new long[0]; }

    public static boolean none() { return list.length == 0; }

    public static boolean has(long pos) {
        for (long l : list) if (l == pos) return true;
        return false;
    }

    public static boolean has(int x, int y, int z) { return list.length > 0 && has(BlockPos.asLong(x, y, z)); }

    public static void hide(BlockPos pos) {
        long p = pos.asLong();
        if (has(p)) return;
        long[] a = Arrays.copyOf(list, list.length + 1);
        a[a.length - 1] = p;
        list = a;
    }

    /** Puts the block back into the picture of the world. */
    public static void show(BlockPos pos) {
        long p = pos.asLong();
        if (!has(p)) return;
        list = Arrays.stream(list).filter(l -> l != p).toArray();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        BlockState s = mc.world.getBlockState(pos);
        mc.worldRenderer.updateBlock(mc.world, pos, s, s, 8);
    }

    /** Also true for the plants that render/Meadow draws. */
    public static boolean leavesOut(int x, int y, int z, BlockState real) { return has(x, y, z) || Meadow.hides(x, y, z, real); }

    /** What is there instead: nothing, or the water the block stands in. */
    public static BlockState instead(BlockState real) { return real.getFluidState().getBlockState(); }

    /** An opaque block is dark inside; while it is hidden its neighbours need the light from around it. */
    public static int light(BlockRenderView view, LightType type, BlockPos pos, int own) {
        for (Direction d : Direction.values()) {
            BlockPos next = pos.offset(d);
            if (!has(next.asLong())) own = Math.max(own, view.getLightLevel(type, next));   // a hidden one would ask back
        }
        return own;
    }
}
