package pl.krs.visuals.bridge;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.render.ScreenPass;

import java.util.Optional;

/** The classic build does not take ownership of fluid rendering. */
public interface WaterBridge {
    default Optional<ModulePack> pack() { return Optional.empty(); }
    default void initialize() {}
    default void blockChanged(BlockPos pos, BlockState state) {}
    default void reload() {}
    default void leaveWorld() {}
    default boolean enabled() { return false; }
    default boolean underwater() { return false; }
    default void drawUnderwater(ScreenPass.View view) {}

    /** Local showcase controls. No movement, world mutations or packets. */
    default void weather(float rain, float storm) {}
    default String statistics() { return ""; }
}
