package pl.krs.visuals.water;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import pl.krs.visuals.bridge.WaterBridge;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.ScreenPass;

import java.util.List;
import java.util.Optional;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum WaterPack implements WaterBridge {
    INSTANCE;

    @Override public Optional<ModulePack> pack() {
        return Optional.of(new ModulePack("water", 1, List.of(
                section("surface", entry(430, LivingWater.class, LivingWater::new)))));
    }

    @Override public void initialize() {
        // Creatures in the water are present already, glass is not.
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            var client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null || !Water.busy()) return;
            LivingWater.draw(new Render3D.Ctx(context.matrices(), Render3D.buffers(),
                    client.getRenderTickCounter().getTickProgress(true), Render3D.cameraPos()));
        });
    }

    @Override public void blockChanged(BlockPos pos, BlockState state) { Water.changed(pos, state); }
    @Override public void reload() { Water.again(); }
    @Override public void leaveWorld() { Water.leaveWorld(); }

    @Override public boolean enabled() { return Water.active() && ModuleManager.isOn(LivingWater.class); }

    @Override public boolean underwater() {
        return enabled() && MinecraftClient.getInstance().gameRenderer.getCamera()
                .getSubmersionType() == CameraSubmersionType.WATER;
    }

    @Override public void drawUnderwater(ScreenPass.View view) { LivingWater.under(view); }
    @Override public void weather(float rain, float storm) { ModuleManager.get(LivingWater.class).now(rain, storm); }
    @Override public String statistics() { return Water.size(); }
}
