package pl.krs.visuals.world;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.HiddenBlocks;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The block you have just placed appears in motion: its own texture fades in, grows, falls into place.
 * For that moment the real block is only left out of the picture (HiddenBlocks); it is there from the start,
 * so building, walking on it and breaking it work as always.
 */
public class PlaceAnimation extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Fade",
            "Fade", "Pop", "Rise", "Drop", "Bounce", "Spin", "From pixels", "Assemble", "Scan", "Ring", "Unfold", "Vortex", "Jelly wave", "From light"));
    private final NumberSetting duration = add(new NumberSetting("Duration", 0.5, 0.2, 2, 0.05));
    private final BoolSetting useTheme = add(new BoolSetting("Use theme", true).when(() -> mode.is("Scan") || mode.is("Ring") || mode.is("From light")));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(() -> mode.is("Scan") || mode.is("Ring") || mode.is("From light")));

    /** The finished block stays drawn this long, until the world has it in its own picture again. */
    private static final double LINGER = 0.25;
    private static final Random SEEDS = new Random();

    static final class Placed {
        final List<BlockPos> cells = new ArrayList<>();
        final List<BlockState> states = new ArrayList<>();
        final boolean stage;
        final long at = System.nanoTime();
        final int seed = SEEDS.nextInt();
        PlaceEffects.Mesh mesh;     // null: only light on the block (chests, beds and others with their own drawing)
        Box box;
        boolean shown;

        Placed(boolean stage) { this.stage = stage; }
    }

    private final List<Placed> list = new ArrayList<>();
    private ClientWorld world;

    @Override public void leaveWorld() { super.leaveWorld(); list.clear(); world = null; HiddenBlocks.forget(); }

    public PlaceAnimation() { super("PlaceAnimation", "Blocks you place appear in motion.", Category.WORLD); }

    @Override
    protected void onDisable() { clear(); }

    private void clear() {
        for (Placed p : list) show(p);
        list.clear();
    }

    private static void show(Placed p) {
        if (p.shown || p.stage) return;
        p.shown = true;
        if (p.mesh != null) for (BlockPos c : p.cells) HiddenBlocks.show(c);
    }

    /** The interaction changed the block at pos. */
    public static void onPlaced(BlockPos pos, BlockState state) { placed(pos, state, false); }

    /** The same on the stage of the settings panel, where blocks are not part of a drawn world. */
    public static void onStage(BlockPos pos, BlockState state) { placed(pos, state, true); }

    /** True while the block on the stage is drawn here. */
    public static boolean draws(BlockPos pos) {
        PlaceAnimation m = ModuleManager.get(PlaceAnimation.class);
        if (m == null || !m.isEnabled()) return false;
        for (Placed p : m.list) if (p.mesh != null && p.cells.contains(pos)) return true;
        return false;
    }

    private static void placed(BlockPos pos, BlockState state, boolean stage) {
        PlaceAnimation m = ModuleManager.get(PlaceAnimation.class);
        if (m == null || !m.isEnabled()) return;
        Placed p = new Placed(stage);
        p.cells.add(pos.toImmutable());
        p.states.add(state);
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {     // doors and tall plants move as one
            BlockPos other = state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.up() : pos.down();
            BlockState s = mc.world.getBlockState(other);
            if (s.isOf(state.getBlock())) { p.cells.add(other); p.states.add(s); }
        }
        for (int i = 0; i < p.cells.size(); i++) {
            VoxelShape s = p.states.get(i).getOutlineShape(mc.world, p.cells.get(i));
            Box b = s.isEmpty() ? new Box(p.cells.get(i)) : s.getBoundingBox().offset(p.cells.get(i));
            p.box = p.box == null ? b : p.box.union(b);
        }
        m.list.removeIf(o -> {                                  // placed again on the same spot
            if (o.cells.stream().noneMatch(p.cells::contains)) return false;
            show(o);
            return true;
        });
        while (m.list.size() > 31) show(m.list.removeFirst());
        if (state.getRenderType() == BlockRenderType.MODEL && !state.hasBlockEntity()) p.mesh = PlaceEffects.capture(p);
        if (p.mesh != null && !stage) p.cells.forEach(HiddenBlocks::hide);
        m.list.add(p);
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        if (world != mc.world) { clear(); world = mc.world; }
        long now = System.nanoTime();
        for (Iterator<Placed> it = list.iterator(); it.hasNext(); ) {
            Placed p = it.next();
            double s = (now - p.at) / 1e9, t = s / duration.get();
            boolean same = true;
            for (int i = 0; i < p.cells.size() && !p.stage; i++) {
                BlockState is = mc.world.getBlockState(p.cells.get(i));
                if (is == p.states.get(i)) continue;
                if (!is.isOf(p.states.get(i).getBlock())) { same = false; break; }
                p.states.set(i, is);                            // a fence that has joined its new neighbour
                if (p.mesh != null) p.mesh = PlaceEffects.capture(p);
            }
            if (t >= 1) show(p);
            if (!same || t >= 1 && (p.mesh == null || s > duration.get() + LINGER)) {
                show(p);
                it.remove();
                continue;
            }
            if (p.mesh == null) PlaceEffects.light(c, p, Math.min(1, t), this);
            else PlaceEffects.draw(c, p, t >= 1 ? "" : mode.get(), Math.min(1, t), this);
        }
    }

    /** Theme colour or the module's own Colour setting. */
    int col(double phase, double alpha) {
        return VisualUtil.color(useTheme.isOn(), color, (float) (phase - Math.floor(phase)), (float) Math.max(0, Math.min(1, alpha)));
    }
}
