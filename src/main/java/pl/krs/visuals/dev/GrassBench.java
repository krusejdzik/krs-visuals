package pl.krs.visuals.dev;

import com.google.gson.JsonPrimitive;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.BiomeKeys;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Meadow;
import pl.krs.visuals.setting.Setting;

import java.util.Arrays;

/** -Dkrs.bench=grass: frames per second on an ordinary meadow without the living grass, with plants alone and with blades; also a picture of each. */
public final class GrassBench {
    private static final String[] WAYS = {"none", "plants", "all", "none", "plants", "all", "none"};
    private static final int STEP = 160, FROM = 60;
    private static final long[] times = new long[200000];
    private static int t = -60, frames, last = -1;
    private static long before;

    private GrassBench() {}

    public static void init() {
        if (!"grass".equals(System.getProperty("krs.bench"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(GrassBench::tick);
        WorldRenderEvents.END_MAIN.register(c -> { long n = System.nanoTime(); if (frames < times.length) times[frames++] = n - before; before = n; });
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.getServer() == null) return;
        t++;
        mc.options.pauseOnLostFocus = false;
        mc.options.getEnableVsync().setValue(false);
        mc.options.getMaxFps().setValue(260);
        if (t == -50) {
            for (Module m : ModuleManager.getModules()) if (m.isEnabled() && !m.getName().equals("Theme")) m.setEnabled(false);
            mc.getServer().execute(() -> {
                var w = mc.getServer().getOverworld();
                String biome = System.getProperty("krs.bench.biome", "plains");
                var found = w.locateBiome(b -> b.matchesId(net.minecraft.util.Identifier.ofVanilla(biome)), new BlockPos(0, 64, 0), 6400, 32, 64);
                BlockPos at = found == null ? BlockPos.ORIGIN : found.getFirst();
                w.getChunk(at);
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, at.getX(), at.getZ());
                var s = mc.getServer().getCommandSource().withSilent();
                for (String c : new String[]{"gamemode creative @a", "time set 3000", "weather clear 100000", "tp @a " + at.getX() + " " + (y + 1) + " " + at.getZ() + " 40 12"}) mc.getServer().getCommandManager().parseAndExecute(s, c);
            });
        }
        if (t < 400) return;
        int n = (t - 400) / STEP, k = (t - 400) % STEP;
        if (n >= WAYS.length) { mc.scheduleStop(); return; }
        Module grass = ModuleManager.getByName("LivingGrass");
        if (n != last) {
            last = n;
            for (Setting<?> s : grass.getSettings()) if (s.getName().equals("Grass blades")) s.fromJson(new JsonPrimitive(WAYS[n].equals("all")));
            if (grass.isEnabled() != !WAYS[n].equals("none")) grass.setEnabled(!WAYS[n].equals("none"));
        }
        if (k == FROM) frames = 0;
        if (k == STEP - 1) {
            long[] a = Arrays.copyOf(times, frames);
            Arrays.sort(a);
            long sum = Arrays.stream(a).sum();
            KrsVisuals.LOGGER.info("KRS BENCH {}: {} fps, middle {} us, 1% {} us; {}", WAYS[n], Math.round(frames * 1e9 / sum), a[frames / 2] / 1000, a[(int) (frames * 0.99)] / 1000, Meadow.size());
            ScreenshotRecorder.saveScreenshot(mc.runDirectory, "trawa-" + n + "-" + WAYS[n] + ".png", mc.getFramebuffer(), 1, x -> {});
        }
    }
}
