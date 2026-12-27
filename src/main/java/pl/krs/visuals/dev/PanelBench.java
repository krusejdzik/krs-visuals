package pl.krs.visuals.dev;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.Setting;

import com.google.gson.JsonPrimitive;

import java.lang.management.ManagementFactory;

/** -Dkrs.bench=panel: what the settings panel costs over the player's own game: the older side panel, two panels without and with the blur. Keep it under a minute: a game left alone draws 30 frames per second. */
public final class PanelBench {
    private static final String[] WAYS = {"bez panelu", "Side", "Two panels", "Two panels+rozmycie", "Two panels", "bez panelu"};
    private static final int STEP = 140, FROM = 40;
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static int t = -100, frames, all;
    private static long work, memory, began, t0, m0;

    private PanelBench() {}

    public static void init() {
        if (!"panel".equals(System.getProperty("krs.bench"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(PanelBench::tick);
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(c -> all++);
        ScreenEvents.BEFORE_INIT.register((mc, s, w, h) -> {
            ScreenEvents.beforeRender(s).register((a, b, c, d, e) -> { m0 = THREADS.getCurrentThreadAllocatedBytes(); t0 = System.nanoTime(); });
            ScreenEvents.afterRender(s).register((a, b, c, x, e) -> { work += System.nanoTime() - t0; memory += THREADS.getCurrentThreadAllocatedBytes() - m0; frames++; });
        });
    }

    private static void set(String name, JsonPrimitive to) {
        for (Setting<?> s : ModuleManager.getByName("Theme").getSettings()) if (s.getName().equals(name)) s.fromJson(to);
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || t++ < 0) return;
        mc.options.pauseOnLostFocus = false;
        mc.options.getEnableVsync().setValue(false);
        mc.options.getMaxFps().setValue(260);
        int n = (t - 1) / STEP, k = (t - 1) % STEP;
        if (n >= WAYS.length) { mc.scheduleStop(); return; }
        String way = WAYS[n];
        if (k == 0) {
            mc.setScreen(null);
            set("Live preview", new JsonPrimitive(false));
            set("Panel layout", new JsonPrimitive(way.split("\\+")[0]));
            set("GUI blur", new JsonPrimitive(way.contains("+")));
            if (!way.startsWith("bez")) SettingsScreen.openForTest(null, "Crosshair");
        }
        if (k == FROM) { frames = all = 0; work = memory = 0; began = System.nanoTime(); }
        if (k == STEP - 1) KrsVisuals.LOGGER.info("KRS BENCH {}: {} fps, {} us, {} KB", way, Math.round(all * 1e9 / (System.nanoTime() - began)), work / Math.max(1, frames) / 1000, memory / Math.max(1, frames) / 1024);
    }
}
