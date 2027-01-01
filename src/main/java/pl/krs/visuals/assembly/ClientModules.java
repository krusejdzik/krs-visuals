package pl.krs.visuals.assembly;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.effect.EffectsPack;
import pl.krs.visuals.module.ModuleCatalog;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.module.ModulePack;
import pl.krs.visuals.music.MusicPack;
import pl.krs.visuals.screen.ScreenPack;
import pl.krs.visuals.style.StylePack;
import pl.krs.visuals.world.WorldPack;

import java.util.ArrayList;

/** Composition root. No resource side effects while describing or checking the catalog. */
public final class ClientModules {
    private ClientModules() {}

    public static ModuleCatalog catalog() {
        var packs = new ArrayList<ModulePack>();
        packs.add(StylePack.definition());
        packs.add(EffectsPack.definition());
        packs.add(WorldPack.definition());
        packs.add(ScreenPack.definition());
        packs.add(MusicPack.definition());
        Bridges.WATER.pack().ifPresent(packs::add);
        return new ModuleCatalog(packs);
    }

    public static void register() {
        catalog().install();
        EffectsPack.initialize();
        WorldPack.initialize();
        Bridges.WATER.initialize();
        ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(Identifier.of(KrsVisuals.MOD_ID, "windows"),
                (SynchronousResourceReloader) resources -> {
                    ScreenPack.reload();
                    EffectsPack.reload();
                    MusicPack.reload();
                });
    }

    public static void leaveWorld() {
        ModuleManager.leaveWorld();
        EffectsPack.leaveWorld();
        MusicPack.leaveWorld();
        StylePack.leaveWorld();
        Bridges.METRICS.leaveWorld();
    }

    public static void bind(KeyBinding.Category category) {
        EffectsPack.bind(category);
        MusicPack.initialize();
    }

    public static KeyBinding emoteKey() { return EffectsPack.emoteKey(); }
    public static void pollKeys() { EffectsPack.pollKeys(); }
    public static void tickPlayer() { MusicPack.tickPlayer(); }

    public static void stop() { Bridges.METRICS.disable(); }

    public static void disconnect() {
        ScreenPack.disconnect();
        EffectsPack.disconnect();
    }
}
