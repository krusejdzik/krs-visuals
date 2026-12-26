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
            "{'wings':{'Kind':'Laser','Mode':'Dragon','Colour':{'argb':'ffff3b5c','gradient':true,'second':'ffffa03b'}},'hat':{'Kind':'Laser','Laser hat':'Neon crown','Colour':{'argb':'ffffa03b'}},'halo':{'Mode':'Crown'},'aura':{'Mode':'Flame'},'cape':{'Design':'Galaxy'},'pet':{'Pet':'Ghost'}}",
            "{'wings':{'Kind':'Model','Model wings':'Angel'},'hat':{'Kind':'Model','Hat':'Royal crown'},'halo':{'Kind':'Minecraft'},'aura':{'Kind':'Minecraft'},'cape':{'Design':'Lava'},'pet':{'Pet':'Cat'},'ride':{'Vehicle':'Motorcycle'}}",
            "{'wings':{'Kind':'Laser','Mode':'Butterfly','Colour':{'argb':'ff36d6ff','gradient':true,'second':'ffc04bff'}},'hat':{'Kind':'Model','Hat':'Flowers'},'halo':{},'cape':{},'pet':{'Pet':'Panda'},'emote':{'Emote':'Disco','Turn':1}}",
            "{'wings':{'Kind':'Model','Model wings':'Galaxy','Wing animation':'Blazingback'},'hat':{'Kind':'Model','Hat':'Witch'},'aura':{'Mode':'Galaxy'},'pet':{'Pet':'Robot'},'ride':{'Vehicle':'Drift coupe','Paint':'Flames'}}",
            "{'wings':{'Kind':'Laser','Mode':'Phoenix','Colour':{'argb':'ffff6a1a'}},'hat':{'Kind':'Laser','Laser hat':'Fire','Colour':{'argb':'ffff6a1a'}},'halo':{'Mode':'Sunburst'},'aura':{'Mode':'Spiral'},'cape':{'Design':'Portal'},'emote':{'Emote':'Sit','Turn':1}}",
            "{'wings':{'Kind':'Laser','Mode':'Feathers','Colour':{'argb':'ff5dff9a'}},'hat':{'Kind':'Model','Hat':'Top hat'},'halo':{'Mode':'Eclipse'},'cape':{'Design':'Waves'},'pet':{'Pet':'Penguin'},'ride':{'Vehicle':'Electric scooter'}}"};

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
            case "victim" -> { if (mc.player.isDead() && t < 200) mc.player.requestRespawn(); if (t == 0) for (Module m : ModuleManager.getModules()) m.setEnabled(false); if (t == 1500) mc.scheduleStop(); }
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
            if (!FILM) set("Wings", "Mode", "\"Fairy\""); // one's own must not appear on the others
            mc.options.hudHidden = true;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        }
        if (mc.world.getPlayers().size() < 3 && joined == 0) return;
        joined++;
        if (joined == 1) run(mc, "gamemode creative Kasia", "gamerule show_death_messages false", "time set noon", "tp Kasia 0.5 -59 " + (FILM ? "-0.6 0 6" : "-1.5 0 4"), "tp Bartek -0.7 -59 2.6 -25 0", "tp Ola 2.2 -59 4.4 160 0",
                "item replace entity Bartek weapon.mainhand with netherite_sword", "effect give Bartek strength 600 200 true");
        if (joined > 60 && joined % (FILM ? 1 : 10) == 0) picture(mc, String.format("%04d", joined));
        if (joined % 100 == 0) KrsVisuals.LOGGER.info("KRS TOGETHER {} relay {} seen {}", joined, pl.krs.visuals.share.Relay.state(), ModuleManager.getByName("SharedEffects").getDisplayInfo());
        if (joined == 620) run(mc, "tp Bartek -4 -59 7 -90 0");
        if (joined == 1150) mc.scheduleStop();
    }

    private static void killer(MinecraftClient mc) {
        if (t == 10) {
            for (Module m : ModuleManager.getModules()) m.setEnabled(false);
            set("Theme", "Style", "\"Gradient\"", "Primary", "{\"argb\":\"ffff3b5c\"}", "Secondary", "{\"argb\":\"ffffa03b\"}");
            set("Wings", "Kind", "\"Laser\"", "Mode", "\"Dragon\"", "Use theme", "true");
            set("ConeHat", "Kind", "\"Model\"", "Hat", "\"Royal crown\"");
            set("Fatality", "Fatality", "\"Giant fist\"");
            set("Halo", "Kind", "\"Laser\"", "Mode", "\"Orbit\"");
            set("Cape", "Design", "\"Creeper\"");
            set("Companion", "Pet", "\"Robot\"");
            set("SharedEffects");
        }
        if (t == 240) { set("Wings", "Kind", "\"Model\"", "Model wings", "\"Galaxy\""); set("ConeHat", "Hat", "\"Witch\""); }
        if (t > 440 && t % 15 == 0 && t < 520) for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p.getGameProfile().name().equals("Ola") && !p.isDead()) {
            mc.interactionManager.attackEntity(mc.player, p);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        if (t == 320) { set("Emotes"); mc.player.setYaw(170); }
        if (t == 330) pl.krs.visuals.effect.Emotes.play(pl.krs.visuals.effect.EmoteMoves.find("Cheer"));
        // then a ride there and back, with jumps
        if (t == 640) { ModuleManager.getByName("ConeHat").setEnabled(false); set("Trails", "Mode", "\"Fire\""); set("Ride", "Vehicle", "\"Motorcycle\"", "Garage", "false"); }
        if (t >= 740 && t < 980) {
            mc.options.forwardKey.setPressed(true);
            mc.player.setYaw(t < 860 ? -90 + (t - 740) * 0.0f : 90);
            mc.options.jumpKey.setPressed(t % 40 < 3);
        }
        if (t == 980) { mc.options.forwardKey.setPressed(false); mc.options.jumpKey.setPressed(false); }
        if (t == 1100) mc.scheduleStop();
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
            p.setOnGround(true);
            mc.world.addEntity(p);
            CROWD.add(p);
            s.demo(id, look(i));
        }
    }

    /** One other player on a vehicle, right before this one. */
    static void rider(MinecraftClient mc, String vehicle, double away) {
        UUID id = Uuids.getOfflinePlayerUuid("Jezdziec");
        OtherClientPlayerEntity p = new OtherClientPlayerEntity(mc.world, new GameProfile(id, "Jezdziec"));
        p.refreshPositionAndAngles(mc.player.getX(), mc.player.getY(), mc.player.getZ() + away, 140, 0);
        p.setBodyYaw(140); p.setHeadYaw(140);
        p.lastBodyYaw = p.bodyYaw; p.lastHeadYaw = p.headYaw;
        p.setOnGround(true);
        mc.world.addEntity(p);
        CROWD.add(p);
        ((SharedEffects) ModuleManager.getByName("SharedEffects")).demo(id, JsonParser.parseString("{\"ride\":{\"Vehicle\":\"" + vehicle + "\"},\"trail\":{\"Mode\":\"Fire\"}}").getAsJsonObject());
    }

    static JsonObject look(int i) { return JsonParser.parseString(LOOKS[i % LOOKS.length].replace('\'', '"')).getAsJsonObject(); }
    static void home() { for (var p : CROWD) p.discard(); CROWD.clear(); }

    private static final String[] PHASES = System.getProperty("krs.phases", "on,off,on,Wings,Hats,Auras and halos,Capes,Companions,Vehicles,Emotes,off,on").split(",");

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
            for (String kind : new String[]{"Wings", "Hats", "Auras and halos", "Capes", "Companions", "Sword trails", "Vehicles", "Emotes"}) set("SharedEffects", kind + " of others", String.valueOf(p.equals("on") || ("+" + p + "+").contains("+" + kind + "+")));
            frames = 0;
            since = System.nanoTime();
        }
    }
}
