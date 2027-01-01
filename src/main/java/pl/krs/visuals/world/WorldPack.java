package pl.krs.visuals.world;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.biome.Biome;
import org.joml.Vector4f;
import pl.krs.visuals.bridge.WorldBridge;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.render.ScreenPass;

import java.util.List;

import static pl.krs.visuals.module.ModulePack.entry;
import static pl.krs.visuals.module.ModulePack.section;

public enum WorldPack implements WorldBridge {
    INSTANCE;

    public static ModulePack definition() {
        return new ModulePack("world", 1, List.of(
                section("terrain",
                        entry(200, GlowMotes.class, GlowMotes::new),
                        entry(210, BlockOutline.class, BlockOutline::new),
                        entry(220, PlaceAnimation.class, PlaceAnimation::new),
                        entry(420, LivingGrass.class, LivingGrass::new)),
                section("weather",
                        entry(410, LivingSky.class, LivingSky::new),
                        entry(440, Rain.class, Rain::new),
                        entry(450, Snow.class, Snow::new),
                        entry(460, Fog.class, Fog::new),
                        entry(500, Ambience.class, Ambience::new)),
                section("lighting",
                        entry(465, LivingLight.class, LivingLight::new),
                        entry(470, GreyWorld.class, GreyWorld::new),
                        entry(480, Fullbright.class, Fullbright::new))));
    }

    @Override public float rain(float real) { return Rain.drops(real); }
    @Override public Vector4f sun(Vector4f destination) { return LivingSky.sun(destination); }
    @Override public List<String> skies() { return LivingSky.modes(); }
    @Override public int sky() { return LivingSky.mode(); }

    public static void initialize() {
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            var client = MinecraftClient.getInstance();
            if (client.player != null && client.world != null) LivingGrass.draw(context.matrices());
        });
    }

    @Override public Biome.Precipitation precipitation(Biome.Precipitation actual) { return Rain.kind(actual); }
    @Override public int skyBase() { return LivingSky.base(); }
    @Override public int dayMode() { return LivingSky.dayMode(); }
    @Override public int[] colours() { return LivingSky.colours(); }
    @Override public float light() { return LivingSky.light(); }
    @Override public float amount() { return LivingSky.amount(); }
    @Override public boolean falling() { return LivingSky.falling(); }
    @Override public float clouds() { return LivingSky.clouds(); }
    @Override public float dayLight() { return LivingSky.dayLight(); }

    @Override public boolean livingLight() { return LivingLight.active(); }
    @Override public void drawLivingLight(ScreenPass.View view) { LivingLight.draw(view); }
    @Override public boolean greyscale() { return ModuleManager.isOn(GreyWorld.class); }
    @Override public void drawGreyscale(ScreenPass.View view) { GreyWorld.draw(view); }
}
