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
    private static final String[] WAYS = {"none", "all", "plants", "none", "all", "plants", "none", "all", "none", "fly none", "fly all", "fly none", "fly all"};
    private static final int STEP = 220, FROM = 60;
    private static final long[] times = new long[200000];
    private static int t = -60, frames, last = -1;
    private static long before;

    private static final java.util.ArrayDeque<com.mojang.blaze3d.systems.GpuQuery> asked = new java.util.ArrayDeque<>();
    private static com.mojang.blaze3d.systems.GpuQuery query;
    private static long spent, from, card, cardFrames;

    private GrassBench() {}

    /** Around everything the mod draws there: time of this thread and, some frames later, of the graphics card. */
    private static void begin() {
        while (!asked.isEmpty()) {
            var v = asked.peek().getValue();
            if (v.isEmpty()) break;
            card += v.getAsLong();
            cardFrames++;
            asked.poll().close();
        }
        query = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().timerQueryBegin();
        from = System.nanoTime();
    }

    private static void end() {
        spent += System.nanoTime() - from;
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().timerQueryEnd(query);
        asked.add(query);
    }

    /** The widest open field of grass around the place. */
    private static BlockPos field(net.minecraft.server.world.ServerWorld w, BlockPos near) {
        BlockPos best = near;
        int most = -1;
        for (int gz = -6; gz <= 6; gz++) for (int gx = -6; gx <= 6; gx++) {
            int x = near.getX() + gx * 32, z = near.getZ() + gz * 32, y = w.getChunk(x >> 4, z >> 4).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x & 15, z & 15), n = 0;
            for (int dz = -32; dz <= 32; dz += 8) for (int dx = -32; dx <= 32; dx += 8) {
                int h = w.getChunk(x + dx >> 4, z + dz >> 4).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x + dx & 15, z + dz & 15);
                if (Math.abs(h - y) <= 4 && w.getBlockState(new BlockPos(x + dx, h, z + dz)).isOf(net.minecraft.block.Blocks.GRASS_BLOCK)) n++;
            }
            if (n > most) { most = n; best = new BlockPos(x, y, z); }
        }
        KrsVisuals.LOGGER.info("KRS BENCH place {} {} of 81", best, most);
        return best;
    }

    public static void init() {
        if (!"grass".equals(System.getProperty("krs.bench"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(GrassBench::tick);
        var last = net.minecraft.util.Identifier.of("krsvisuals", "bench");
        WorldRenderEvents.BEFORE_ENTITIES.register(c -> begin());
        WorldRenderEvents.BEFORE_ENTITIES.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, last);
        WorldRenderEvents.BEFORE_ENTITIES.register(last, c -> end());
        WorldRenderEvents.END_MAIN.register(c -> { long n = System.nanoTime(); if (frames < times.length) times[frames++] = n - before; before = n; });
    }

    private static BlockPos start = BlockPos.ORIGIN;

    private static void home(MinecraftClient mc, int up) {
        mc.getServer().execute(() -> {
            int y = mc.getServer().getOverworld().getTopY(Heightmap.Type.MOTION_BLOCKING, start.getX(), start.getZ()) + 1 + up;
            mc.getServer().getCommandManager().parseAndExecute(mc.getServer().getCommandSource().withSilent(), "tp @a " + start.getX() + " " + y + " " + start.getZ());
        });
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
                BlockPos at = field(w, found == null ? BlockPos.ORIGIN : found.getFirst());
                w.getChunk(at);
                start = at;
                int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING, at.getX(), at.getZ());
                var s = mc.getServer().getCommandSource().withSilent();
                for (String c : new String[]{"gamemode creative @a", "time set 3000", "weather clear 100000", "tp @a " + at.getX() + " " + (y + 1) + " " + at.getZ() + " 40 12"}) mc.getServer().getCommandManager().parseAndExecute(s, c);
            });
        }
        if (t < 700) return;
        int n = (t - 700) / STEP, k = (t - 700) % STEP;
        if (n >= WAYS.length) { mc.scheduleStop(); return; }
        Module grass = ModuleManager.getByName("LivingGrass");
        if (n != last) {
            last = n;
            for (Setting<?> s : grass.getSettings()) if (s.getName().equals("Grass blades")) s.fromJson(new JsonPrimitive(WAYS[n].endsWith("all")));
            if (grass.isEnabled() == WAYS[n].endsWith("none")) grass.setEnabled(!WAYS[n].endsWith("none"));
        }
        // the same round for each; in flight always the same way from the same place
        boolean fly = WAYS[n].startsWith("fly");
        mc.player.setYaw(fly ? 40 : 40 + (k - FROM) * 360f / (STEP - FROM));
        mc.player.setPitch(fly ? 20 : 14);
        if (k == 0) home(mc, fly ? 8 : 0);
        mc.player.getAbilities().flying = fly;
        if (fly && k >= FROM - 20) mc.player.setVelocity(-0.386, 0, 0.460);
        if (k == FROM) { frames = 0; spent = card = cardFrames = 0; }
        if (k == STEP - 1) {
            long[] a = Arrays.copyOf(times, frames);
            Arrays.sort(a);
            long sum = Arrays.stream(a).sum();
            KrsVisuals.LOGGER.info("KRS BENCH {}: {} fps, mean {} us, own work {} us, card {} us, middle {} us, 1% {} us; {}", WAYS[n], Math.round(frames * 1e9 / sum), sum / frames / 1000, spent / frames / 1000, card / Math.max(1, cardFrames) / 1000, a[frames / 2] / 1000, a[(int) (frames * 0.99)] / 1000, Meadow.size());
            ScreenshotRecorder.saveScreenshot(mc.runDirectory, "trawa-" + n + "-" + WAYS[n].replace(' ', '-') + ".png", mc.getFramebuffer(), 1, x -> {});
        }
    }
}
