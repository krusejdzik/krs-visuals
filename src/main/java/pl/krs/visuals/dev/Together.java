package pl.krs.visuals.dev;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Hand;
import net.minecraft.util.Uuids;
import net.minecraft.world.GameMode;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.effect.SharedEffects;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.Setting;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Several games on one computer, joined in the world "KRS Pokaz": -Dkrs.together=host (watches and takes pictures), killer, victim.
 * -Dkrs.together=crowd measures what twenty dressed players cost. The page is given with -Dkrs.api and -Dkrs.api.room.
 */
public final class Together {
    private static final String ROLE = System.getProperty("krs.together", "");
    private static final List<OtherClientPlayerEntity> CROWD = new ArrayList<>();
    static final String[] LOOKS = {
            "{'wings':{'Kind':'Laser','Mode':'Dragon','Colour':{'argb':'ffff3b5c','gradient':true,'second':'ffffa03b'}},'hat':{'Kind':'Laser','Laser hat':'Neon crown','Colour':{'argb':'ffffa03b'}}}",
            "{'wings':{'Kind':'Model','Model wings':'Angel'},'hat':{'Kind':'Model','Hat':'Royal crown'}}",
            "{'wings':{'Kind':'Laser','Mode':'Butterfly','Colour':{'argb':'ff36d6ff','gradient':true,'second':'ffc04bff'}},'hat':{'Kind':'Model','Hat':'Flowers'}}",
            "{'wings':{'Kind':'Model','Model wings':'Galaxy','Wing animation':'Blazingback'},'hat':{'Kind':'Model','Hat':'Witch'}}",
            "{'wings':{'Kind':'Laser','Mode':'Phoenix','Colour':{'argb':'ffff6a1a'}},'hat':{'Kind':'Laser','Laser hat':'Fire','Colour':{'argb':'ffff6a1a'}}}",
            "{'wings':{'Kind':'Laser','Mode':'Feathers','Colour':{'argb':'ff5dff9a'}},'hat':{'Kind':'Model','Hat':'Top hat'}}"};

    /** Only the killer is dressed and every tick is kept. */
    private static final boolean FILM = Boolean.getBoolean("krs.film");
    private static int t = -1, joined, phase;
    private static long frames, since;

    private Together() {}

    public static void init() {
        if (ROLE.isEmpty() || !FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        ClientTickEvents.END_CLIENT_TICK.register(Together::tick);
        WorldRenderEvents.END_MAIN.register(c -> frames++);
    }

    private static void set(String module, String... values) {
        Module m = ModuleManager.getByName(module);
        for (int i = 0; i < values.length; i += 2) for (Setting<?> s : m.getSettings()) if (s.getName().equals(values[i])) s.fromJson(JsonParser.parseString(values[i + 1]));
        m.setEnabled(true);
    }

    private static void run(MinecraftClient mc, String... list) {
        var server = mc.getServer();
        server.execute(() -> { for (String c : list) server.getCommandManager().parseAndExecute(server.getCommandSource().withSilent(), c); });
    }

    private static void picture(MinecraftClient mc, String name) {
        File dir = new File(mc.runDirectory, "together");
        dir.mkdirs();
        ScreenshotRecorder.saveScreenshot(dir, name + ".png", mc.getFramebuffer(), 1, x -> {});
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        mc.options.pauseOnLostFocus = false;
        if (mc.currentScreen != null && !mc.player.isDead()) mc.setScreen(null);
        t++;
        switch (ROLE) {
            case "host" -> host(mc);
            case "killer" -> killer(mc);
            case "victim" -> { if (mc.player.isDead() && t < 200) mc.player.requestRespawn(); if (t == 0) for (Module m : ModuleManager.getModules()) m.setEnabled(false); if (t == 900) mc.scheduleStop(); }
            case "crowd" -> bench(mc);
            default -> { }
        }
    }

    private static void host(MinecraftClient mc) {
        if (t == 20) {
            for (Module m : ModuleManager.getModules()) m.setEnabled(false);
            mc.getServer().setOnlineMode(false);
            KrsVisuals.LOGGER.info("KRS TOGETHER open {}", mc.getServer().openToLan(GameMode.SURVIVAL, false, 25577));
            set("SharedEffects");
            if (!FILM) set("Wings", "Others", "true", "Mode", "\"Fairy\""); // one's own on everybody: the killer must have the killer's instead
            mc.options.hudHidden = true;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        }
        if (mc.world.getPlayers().size() < 3 && joined == 0) return;
        joined++;
        if (joined == 1) run(mc, "gamemode creative Kasia", "gamerule show_death_messages false", "time set noon", "tp Kasia 0.5 -59 " + (FILM ? "-0.6 0 6" : "-1.5 0 4"), "tp Bartek -0.7 -59 2.6 -25 0", "tp Ola 1.7 -59 3.9 160 0",
                "item replace entity Bartek weapon.mainhand with netherite_sword", "effect give Bartek strength 600 200 true");
        if (joined > 60 && joined % (FILM ? 1 : 10) == 0) picture(mc, String.format("%04d", joined));
        if (joined % 100 == 0) KrsVisuals.LOGGER.info("KRS TOGETHER {} relay {} seen {}", joined, pl.krs.visuals.share.Relay.state(), ModuleManager.getByName("SharedEffects").getDisplayInfo());
        if (joined == 760) mc.scheduleStop();
    }

    private static void killer(MinecraftClient mc) {
        if (t == 10) {
            for (Module m : ModuleManager.getModules()) m.setEnabled(false);
            set("Theme", "Style", "\"Gradient\"", "Primary", "{\"argb\":\"ffff3b5c\"}", "Secondary", "{\"argb\":\"ffffa03b\"}");
            set("Wings", "Kind", "\"Laser\"", "Mode", "\"Dragon\"", "Use theme", "true");
            set("ConeHat", "Kind", "\"Model\"", "Hat", "\"Royal crown\"");
            set("Fatality", "Fatality", "\"Giant fist\"");
            set("SharedEffects");
        }
        if (t == 240) { set("Wings", "Kind", "\"Model\"", "Model wings", "\"Galaxy\""); set("ConeHat", "Hat", "\"Witch\""); }
        if (t > 440 && t % 15 == 0 && t < 520) for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p.getGameProfile().name().equals("Ola") && !p.isDead()) {
            mc.interactionManager.attackEntity(mc.player, p);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        if (t == 700) mc.scheduleStop();
    }

    // ------------------------------------------------------------------ twenty players at once

    /** Figures that exist only in this game, dressed as if the page had told us. */
    static void crowd(MinecraftClient mc, int n) {
        SharedEffects s = (SharedEffects) ModuleManager.getByName("SharedEffects");
        for (int i = 0; i < n; i++) {
            UUID id = Uuids.getOfflinePlayerUuid("Gracz" + i);
            OtherClientPlayerEntity p = new OtherClientPlayerEntity(mc.world, new GameProfile(id, "Gracz" + i));
            int row = i / 5;
            p.refreshPositionAndAngles(mc.player.getX() + (i % 5 - 2) * 2.6 + (row % 2) * 1.1, mc.player.getY(), mc.player.getZ() + 4.5 + row * 2.6, 20 * (i % 3 - 1), 0);
            p.setBodyYaw(p.getYaw()); p.setHeadYaw(p.getYaw());
            p.lastBodyYaw = p.bodyYaw; p.lastHeadYaw = p.headYaw;
            mc.world.addEntity(p);
            CROWD.add(p);
            s.demo(id, look(i));
        }
    }

    static JsonObject look(int i) { return JsonParser.parseString(LOOKS[i % LOOKS.length].replace('\'', '"')).getAsJsonObject(); }
    static void home() { for (var p : CROWD) p.discard(); CROWD.clear(); }

    private static final String[] PHASES = System.getProperty("krs.phases", "warm,off,on,wings,hats,off,on").split(",");

    private static void bench(MinecraftClient mc) {
        if (t == 0) for (Module m : ModuleManager.getModules()) m.setEnabled(false);
        if (t == 60) { mc.options.getMaxFps().setValue(260); mc.options.getEnableVsync().setValue(false); mc.options.getInactivityFpsLimit().setValue(net.minecraft.client.option.InactivityFpsLimit.MINIMIZED); mc.options.hudHidden = true; run(mc, "tp @a 0.5 -59 -1.5 0 6", "time set noon"); }
        if (t == 90) { set("SharedEffects"); crowd(mc, 20); }
        if (t < 130) return;
        if ((t - 130) % 160 == 0) {
            if (t > 130) {
                double ms = (System.nanoTime() - since) / 1e6 / frames;
                KrsVisuals.LOGGER.info("KRS TOGETHER {} {} ms {} fps", PHASES[phase - 1], String.format("%.3f", ms), Math.round(1000 / ms));
                picture(mc, "tlum-" + phase + "-" + PHASES[phase - 1]);
            }
            if (phase == PHASES.length) { mc.scheduleStop(); return; }
            String p = PHASES[phase++];
            set("SharedEffects", "Wings of others", String.valueOf(!p.equals("off") && !p.equals("hats")), "Hats of others", String.valueOf(!p.equals("off") && !p.equals("wings")));
            frames = 0;
            since = System.nanoTime();
        }
    }
}
