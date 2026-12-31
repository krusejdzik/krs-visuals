package pl.krs.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.effect.Effects;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.render.VertexConsumerProvider;
import pl.krs.visuals.gui.PlayerScreen;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.hud.Hud;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.music.Player;

public class KrsVisuals implements ClientModInitializer {
    public static final String MOD_ID = "krsvisuals";
    public static final String NAME = "KRS Visuals";
    public static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    public static final Logger LOGGER = LoggerFactory.getLogger(NAME);

    // M, N, H, V and G belong to Simple Voice Chat, which comes in the same packs
    private static KeyBinding guiKey, playerKey, petKey, rideKey, knifeKey, emoteKey;
    public static KeyBinding emoteKey() { return emoteKey; }
    public static KeyBinding playerKey() { return playerKey; }

    @Override
    public void onInitializeClient() {
        pl.krs.visuals.util.Lang.load();
        Effects.register();
        pl.krs.visuals.effect.Crystals.init();
        LOGGER.info("{} loaded {} effects", NAME, ModuleManager.getModules().size());

        ConfigManager.load();
        pl.krs.visuals.gui.EmoteDolls.init();
        pl.krs.visuals.update.Updater.init();
        // the tools for testing move, attack and type commands; they are not in the built jar at all (build.gradle)
        boolean dev = net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
        if (dev) {
            pl.krs.visuals.dev.SelfTest.init();
            pl.krs.visuals.dev.Showcase.init();
            pl.krs.visuals.dev.WindowBench.init();
            pl.krs.visuals.dev.PanelBench.init();
            pl.krs.visuals.dev.GrassBench.init();
            pl.krs.visuals.dev.WaterBench.init();
            pl.krs.visuals.dev.FightBench.init();
            pl.krs.visuals.dev.Together.init();
        }

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        playerKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.player", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        petKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.pet", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));
        rideKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.ride", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, category));
        emoteKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.emotes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, category));
        if (pl.krs.visuals.effect.Knives.READY) knifeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.krsvisuals.knife", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, category));
        Player.load();
        pl.krs.visuals.gui.OptionsMenu.register();
        pl.krs.visuals.preview.Preview.init();
        if (dev) pl.krs.visuals.dev.MenuShow.init();


        // after the solid blocks, before water and glass
        WorldRenderEvents.BEFORE_ENTITIES.register(context -> {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;
            pl.krs.visuals.effect.LivingGrass.draw(new Render3D.Ctx(context.matrices(), Render3D.buffers(), client.getRenderTickCounter().getTickProgress(true), Render3D.cameraPos()));
        });

        // the creatures in the water are there already, glass is not
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;
            pl.krs.visuals.effect.LivingWater.draw(new Render3D.Ctx(context.matrices(), Render3D.buffers(), client.getRenderTickCounter().getTickProgress(true), Render3D.cameraPos()));
        });

        WorldRenderEvents.END_MAIN.register(context -> {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            if (client.player == null) return;
            float td = client.getRenderTickCounter().getTickProgress(true);
            VertexConsumerProvider.Immediate buffers = Render3D.buffers();
            Render3D.Ctx ctx = new Render3D.Ctx(context.matrices(), buffers, td, Render3D.cameraPos());
            ModuleManager.worldRender(ctx);
            buffers.draw();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ModuleManager.tick(client);
            Player.tick();
            pl.krs.visuals.gui.UpdateScreen.tell(client);
            while (playerKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new PlayerScreen(null));
            }
            while (petKey.wasPressed()) pl.krs.visuals.effect.Companion.call();
            while (rideKey.wasPressed()) pl.krs.visuals.effect.Ride.call();
            while (emoteKey.wasPressed()) pl.krs.visuals.effect.Emotes.open();
            while (knifeKey != null && knifeKey.wasPressed()) pl.krs.visuals.effect.Knives.look();
            while (guiKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new SettingsScreen());
            }
        });

        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"),
                (context, tickCounter) -> {
                    Hud.render(context, tickCounter.getTickProgress(true));
                    pl.krs.visuals.gui.JoinShow.arrive();
                });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ConfigManager.save());

        // Dev check: ./gradlew runClient with -Dkrs.audit=true loads every mixin target, then exits.
        if (Boolean.getBoolean("krs.audit")) {
            try {
                org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
                LOGGER.info("KRS AUDIT OK");
                Runtime.getRuntime().halt(0);
            } catch (Throwable t) {
                LOGGER.error("KRS AUDIT FAILED", t);
                Runtime.getRuntime().halt(1);
            }
        }
    }
}
