package pl.krs.visuals.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.client.util.ScreenshotRecorder;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.mixin.ItemLayersAccessor;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;

/**
 * Dev-only visual check. Run:
 *   JAVA_TOOL_OPTIONS="-Dkrs.selftest=Module1,Module2 [-Dkrs.selftest.gui=true]" ./gradlew runClient --args="--quickPlaySingleplayer 'New World'"
 * Enables the listed modules once in a world, looks down a bit, saves run/screenshots/selftest-world.png
 * (and selftest-gui.png with the settings screen open), then exits. Run it in a throwaway copy of a world: it moves the player.
 */
public final class SelfTest {
    private static int ticks;
    /** Demo entity shown by TargetMarker during a self-test; null in normal play. */
    public static net.minecraft.entity.Entity demo;

    private SelfTest() {}

    /** Runs with real transformed client classes, before the dev mixin audit exits. */
    private static void itemLayers() {
        var a = new ItemRenderState();
        var b = new ItemRenderState();
        var keyed = new KeyedItemRenderState();
        a.clear();
        if (((ItemLayersAccessor) a).krs$layers().length != 0 || ((ItemLayersAccessor) keyed).krs$layers().length != 1)
            throw new AssertionError("Unexpected empty or keyed layer allocation");
        if (a.isSideLit() || !a.isEmpty()) throw new AssertionError("Reading light must not add a visible layer");
        b.addLayers(3);
        if (!b.isEmpty()) throw new AssertionError("Reservation changed the layer count");
        var first = a.newLayer();
        first.setUseLight(true);
        var other = b.newLayer();
        if (other == first || other == b.newLayer() || !a.isSideLit() || b.isSideLit())
            throw new AssertionError("Item layers must have independent state");
        a.clear();
        b.clear();
        if (a.isSideLit() || !a.isEmpty() || !b.isEmpty()) throw new AssertionError("Item state not cleared");
        KrsVisuals.LOGGER.info("KRS ITEM LAYERS OK");
    }

    public static void init() {
        if (Boolean.getBoolean("krs.audit")) itemLayers();
        String list = System.getProperty("krs.selftest");
        if (list == null) return;
        for (Module m : ModuleManager.getModules()) {
            checkText(m.getName());
            if (m.getDescription().matches("[\\x00-\\x7F]*\\b(the|you|when|your|and)\\b.*")) missing(m.getDescription());
            for (var set : m.getSettings()) {
                checkText(set.getName());
                if (set instanceof pl.krs.visuals.setting.ModeSetting ms) ms.getModes().forEach(SelfTest::checkText);
            }
        }
        boolean gui = Boolean.getBoolean("krs.selftest.gui");
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null) return;
            ticks++;
            if (System.getProperty("krs.selftest.stage") != null) { stage(mc, list); return; }
            if (ticks == 40) {
                for (String n : list.split(",")) {
                    Module m = ModuleManager.getByName(n.trim());
                    if (m != null) m.setEnabled(true);
                }
                mc.player.setPitch(35);
                if (Boolean.getBoolean("krs.selftest.third")) mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            }
            if (ticks == 41) mc.player.setYaw(mc.player.getYaw() + 1);
            if (ticks >= 42 && ticks <= 50) { mc.player.setSprinting(true); mc.player.setYaw(mc.player.getYaw() + 9); mc.player.setVelocity(mc.player.getRotationVector().multiply(0.3, 0, 0.3).add(0, mc.player.getVelocity().y, 0)); }
            if (ticks == 47) mc.player.jump();
            if (ticks == 43) demoTarget(mc);
            if (ticks == 49 || ticks == 52 || ticks == 55 || ticks == 63 || ticks == 66) shot(mc, "selftest-" + ticks + ".png");
            if (gui && ticks == 60) mc.setScreen(new SettingsScreen());
            if (gui && ticks == 75) shot(mc, "selftest-gui.png");
            if (ticks == (gui ? 90 : 70)) {
                KrsVisuals.LOGGER.info("KRS SELFTEST DONE");
                Runtime.getRuntime().halt(0);
            }
        });
    }

    private static long start;
    private static int step;

    /** Scripted night scene on a platform; only in the throwaway world KRSTest. Shots are timed by the clock. */
    private static void stage(MinecraftClient mc, String list) {
        var server = mc.getServer();
        if (server == null || !server.getSavePath(net.minecraft.util.WorldSavePath.ROOT).normalize().getFileName().toString().equals("KRSTest")) return;
        if (ticks == 20) {
            server.execute(() -> {
                var src = server.getCommandSource().withSilent();
                for (String cmd : new String[]{"gamemode survival @a", "difficulty peaceful", "tp @a 140 201 -346 0 18",
                        "fill 120 200 -366 160 200 -326 minecraft:smooth_stone", System.getProperty("krs.selftest.stage").startsWith("day") ? "time set noon" : "time set midnight", "weather clear",
                        "kill @e[type=!player]"})
                    server.getCommandManager().parseAndExecute(src, cmd);
            });
            mc.options.hudHidden = true;
            mc.options.pauseOnLostFocus = false;
            mc.setScreen(null);
            mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            for (Module m : ModuleManager.getModules()) if (m.isEnabled()) m.setEnabled(false);
            start = System.currentTimeMillis() + 5000;
        }
        if (ticks < 21) return;
        long t = System.currentTimeMillis() - start;
        if (t < 0) return;
        mc.player.setPitch(22);
        mc.player.setYaw(0);
        int s = step;
        if (s == 0) {
            for (String n : list.split(",")) {
                Module m = ModuleManager.getByName(n.trim());
                if (m != null) m.setEnabled(true);
            }
            String mode = System.getProperty("krs.selftest.mode"); // Module.Mode value, e.g. TargetMarker=Spirits
            if (mode != null) for (String kv : mode.split(",")) {
                Module m = ModuleManager.getByName(kv.split("=")[0]);
                if (m != null) for (var set : m.getSettings())
                    if (set.getName().equals("Mode")) set.fromJson(new com.google.gson.JsonPrimitive(kv.split("=")[1]));
            }
            step++;
        } else if (s == 1) {
            demoTarget(mc);
            step++;
        }
        if (t > 900 && t < 2300) mc.player.setVelocity(t < 1600 ? -0.25 : 0.25, mc.player.getVelocity().y, 0.04);
        if (s == 2 && t > 2300) { mc.player.setVelocity(0, 0, 0); mc.player.jump(); pl.krs.visuals.effect.HitEffect.onAttack(demo, false); if (demo instanceof net.minecraft.entity.LivingEntity le) { le.maxHurtTime = 10; le.hurtTime = 10; } step++; }
        if (s == 3 && t > 2900) {
            pl.krs.visuals.effect.Deaths.onAttack(demo);
            if (ModuleManager.isOn(pl.krs.visuals.effect.DefeatEffect.class)) demo.discard();
            step++;
        }
        int[] at = {1500, 2420, 2600, 2850, 3100, 4200};
        if (shots < at.length && t > at[shots]) shot(mc, "stage-" + System.getProperty("krs.selftest.stage") + "-" + shots++ + ".png");
        if (t > 3500 && step < 9) { step = 9; mc.options.hudHidden = false; mc.options.forwardKey.setPressed(true); mc.inGameHud.getChatHud().clear(true); }
        if (t > 4400 && step < 10) { step = 10; SettingsScreen.openForTest(pl.krs.visuals.module.Category.PLAYER, null); }
        if (t > 4900 && step == 10) { step = 11; shot(mc, "krs-gui-1.png"); }
        if (t > 5200 && step == 11) { step = 12; SettingsScreen.openForTest(pl.krs.visuals.module.Category.PLAYER, "JumpCircles"); }
        if (t > 5700 && step == 12) { step = 13; shot(mc, "krs-gui-2.png"); }
        if (t > 6000 && step == 13) { step = 14; SettingsScreen.openForTest(pl.krs.visuals.module.Category.COMBAT, "HitColor", "Colour"); }
        if (t > 6500 && step == 14) { step = 15; shot(mc, "krs-gui-3.png"); }
        if (t > 7000) { KrsVisuals.LOGGER.info("KRS SELFTEST DONE"); Runtime.getRuntime().halt(0); }
    }
    private static int shots;

    /** Puts a client-only cow in view and fires the hit effect on it. */
    private static void demoTarget(MinecraftClient mc) {
        var cow = new net.minecraft.entity.passive.CowEntity(net.minecraft.entity.EntityType.COW, mc.world);
        var p = mc.player.getEntityPos().add(mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(3)).add(System.getProperty("krs.selftest.stage") != null ? 2.2 : 0, 0, 0);
        cow.setPosition(p.x, p.y, p.z);
        cow.setId(-300_000);
        mc.world.addEntity(cow);
        demo = cow;
        pl.krs.visuals.effect.TargetMarker.demo = cow;
        pl.krs.visuals.effect.HitEffect.onAttack(cow, false);
    }

    private static void checkText(String key) { if (!pl.krs.visuals.util.Pl.has(key)) missing(key); }
    private static void missing(String key) { KrsVisuals.LOGGER.warn("KRS UNTRANSLATED: {}", key); }

    private static void shot(MinecraftClient mc, String name) {
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, name, mc.getFramebuffer(), 1,
                t -> KrsVisuals.LOGGER.info("selftest screenshot: {}", t.getString()));
    }
}
