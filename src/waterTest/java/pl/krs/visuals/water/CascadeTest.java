package pl.krs.visuals.water;

import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagGroupLoader.RegistryTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@Isolated
class CascadeTest {
    private static RegistryTags<Fluid> original;

    @BeforeAll static void loadWaterTag() {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        // Unit tests have no server loading the water tag from its data pack.
        var fluids = Registries.FLUID.freeze();
        if (Fluids.WATER.getDefaultState().isIn(FluidTags.WATER)) return;
        original = new RegistryTags<>(fluids.getKey(), fluids.streamTags().collect(
                Collectors.toMap(tag -> tag.getTag(), tag -> tag.stream().toList())));
        var tags = new HashMap<>(original.tags());
        tags.put(FluidTags.WATER, List.of(fluids.getEntry(Fluids.WATER), fluids.getEntry(Fluids.FLOWING_WATER)));
        fluids.startTagReload(new RegistryTags<>(fluids.getKey(), tags)).apply();
    }

    @AfterAll static void restoreTags() {
        if (original != null) Registries.FLUID.startTagReload(original).apply();
    }

    private final BlockPos at = new BlockPos(-16, 63, 15);
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private final Map<BlockPos, FluidState> cells = new HashMap<>();
    private final BlockView world = new BlockView() {
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public int getHeight() { return 384; }
        @Override public int getBottomY() { return -64; }
        @Override public FluidState getFluidState(BlockPos pos) {
            return cells.getOrDefault(pos, Fluids.EMPTY.getDefaultState());
        }
        @Override public BlockState getBlockState(BlockPos pos) {
            return pos.equals(at.west()) ? Blocks.STONE.getDefaultState() : getFluidState(pos).getBlockState();
        }
    };

    private Cascade classify(FluidState state) { return Cascade.classify(world, at, state, probe); }

    @Test void horizontalRunoffCanReachThePoolWithoutTheFallingFlag() {
        cells.put(at.down(), Fluids.WATER.getStill(false));
        assertEquals(Cascade.FOOT, classify(Fluids.WATER.getFlowing(6, false)));
        assertEquals(Cascade.FOOT, classify(Fluids.WATER.getFlowing(7, false)));
        assertEquals(Cascade.FOOT, classify(Fluids.WATER.getFlowing(8, true)));
        assertEquals(Cascade.SURFACE, classify(Fluids.WATER.getStill(false)));
    }

    @Test void aLedgeAndItsDropShareTheSheetButLavaAndFlatFlowDoNot() {
        var flow = Fluids.WATER.getFlowing(7, false);
        var fall = Fluids.WATER.getFlowing(8, true);
        assertEquals(Cascade.SURFACE, classify(flow));
        assertEquals(Cascade.SHEET, classify(fall));
        cells.put(at.south(), Fluids.LAVA.getFlowing(8, true));
        assertEquals(Cascade.SURFACE, classify(flow));
        cells.put(at.south(), fall);
        assertEquals(Cascade.SHEET, classify(flow));
        cells.clear();
        cells.put(at.down(), flow);
        assertEquals(Cascade.SHEET, classify(flow));
    }

    @Test void sprayFacesOpenWaterAndSkipsTheBankAndCoveredPool() {
        var pool = Fluids.WATER.getStill(false);
        cells.put(at.east().down(), pool);
        cells.put(at.west().down(), pool);
        cells.put(at.north().down(), pool);
        cells.put(at.north(), Fluids.WATER.getFlowing(7, false));
        var hits = new ArrayList<Cascade.Impact>();
        Cascade.edges(world, at, probe, hits);
        assertEquals(1, hits.size());
        var hit = hits.getFirst();
        assertEquals(1, hit.dx());
        assertEquals(0, hit.dz());
        assertEquals(-14.9, hit.x(), 0.0001);
        assertEquals(62 + 8.0 / 9.0, hit.y(), 0.0001);
        assertEquals(15.5, hit.z());
    }

    @Test void longWaterfallsShareATickBudgetAndRemovedEdgesStopImmediately() {
        var life = new WaterLife();
        var hits = new ArrayList<Cascade.Impact>();
        for (int i = 0; i < 10; i++) hits.add(new Cascade.Impact(i, 63, 1, 1, 0));
        life.falls(hits);
        assertEquals(4, life.touches);
        life.falls(hits);
        life.falls(hits);
        for (int i = 0; i < 12; i++) assertEquals(i % 10, life.touchX[i]);
        life.falls(List.of());
        assertEquals(12, life.touches);
        life.clear();
        life.falls(hits);
        assertEquals(0, life.touchX[0]);
    }
}
