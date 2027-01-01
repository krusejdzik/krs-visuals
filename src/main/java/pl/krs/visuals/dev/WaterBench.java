package pl.krs.visuals.dev;

import com.google.gson.JsonPrimitive;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.Setting;

import java.util.Arrays;

/** -Dkrs.bench=water: frames per second on a shore, over open water and under it, with the water of the game and with ours; also a picture of each. */
public final class WaterBench {
    private static final String[] WAYS = System.getProperty("krs.ways") != null ? System.getProperty("krs.ways").replace("_", " ").split("/") : new String[]{"shore none", "shore full", "shore light", "shore none", "shore full", "fly none", "fly full", "fly light", "fly none", "fly full", "deep none", "deep full", "deep none", "deep full",
            "rain none", "rain full", "rain sky", "land none", "land full"};
    private static final int STEP = 200, FROM = 60;
    private static final long[] times = new long[200000];
    private static int t = -60, frames, last = -1;
    private static long before, spent, from, card, cardFrames;
    private static final java.util.ArrayDeque<com.mojang.blaze3d.systems.GpuQuery> asked = new java.util.ArrayDeque<>();
    private static com.mojang.blaze3d.systems.GpuQuery query;
    private static BlockPos start = BlockPos.ORIGIN, open = BlockPos.ORIGIN;
    private static float yaw;

    private WaterBench() {}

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

    public static void init() {
        if ("flash".equals(System.getProperty("krs.bench"))) { ClientTickEvents.END_CLIENT_TICK.register(WaterBench::flash); WorldRenderEvents.END_MAIN.register(c -> flashed()); return; }
        if ("look".equals(System.getProperty("krs.bench"))) { ClientTickEvents.END_CLIENT_TICK.register(WaterBench::look); return; }
        if (!"water".equals(System.getProperty("krs.bench"))) return;
        ClientTickEvents.END_CLIENT_TICK.register(WaterBench::tick);
        var last = net.minecraft.util.Identifier.of("krsvisuals", "bench");
        var first = net.minecraft.util.Identifier.of("krsvisuals", "bench_first");
        var event = WorldRenderEvents.BEFORE_TRANSLUCENT;
        event.addPhaseOrdering(first, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        event.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, last);
        event.register(first, c -> begin());
        event.register(last, c -> end());
        WorldRenderEvents.END_MAIN.register(c -> { long n = System.nanoTime(); if (frames < times.length) times[frames++] = n - before; before = n; });
    }

    /** A dry place beside the widest water, with some land and trees around. */
    private static void find(net.minecraft.server.world.ServerWorld w) {
        String biome = System.getProperty("krs.bench.biome", "beach");
        var found = w.locateBiome(b -> b.matchesId(net.minecraft.util.Identifier.ofVanilla(biome)), new BlockPos(0, 64, 0), 6400, 32, 64);
        BlockPos near = found == null ? BlockPos.ORIGIN : found.getFirst();
        int most = -1;
        for (int gz = -10; gz <= 10; gz++) for (int gx = -10; gx <= 10; gx++) {
            int x = near.getX() + gx * 9, z = near.getZ() + gz * 9, y = w.getChunk(x >> 4, z >> 4).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, x & 15, z & 15);
            if (!w.getFluidState(new BlockPos(x, y, z)).isEmpty() || y > 66 || y < 62) continue;
            for (int a = 0; a < 8; a++) {
                double dx = -Math.sin(a * Math.PI / 4), dz = Math.cos(a * Math.PI / 4);
                int wet = 0, woods = 0;
                for (int far = 3; far <= 60; far += 3) {
                    int px = (int) (x + dx * far), pz = (int) (z + dz * far), h = w.getChunk(px >> 4, pz >> 4).sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, px & 15, pz & 15);
                    var s = w.getBlockState(new BlockPos(px, h, pz));
                    if (s.getFluidState().isIn(FluidTags.WATER)) wet++;
                    else if (far > 15 && h > 66) woods += 2;
                }
                int score = Math.min(wet, 12) * 2 + Math.min(woods, 12);
                if (wet > 5 && score > most) { most = score; start = new BlockPos(x, y, z); yaw = a * 45; open = BlockPos.ofFloored(x + dx * 14, 62, z + dz * 14); }
            }
        }
        KrsVisuals.LOGGER.info("KRS BENCH place {} looking {} score {}", start, yaw, most);
    }

    private static boolean testWorld(MinecraftClient mc) {
        var server = mc.getServer();
        return mc.player != null && mc.world != null && server != null
                && server.getSavePath(WorldSavePath.ROOT).normalize().endsWith("KRS Water");
    }

    private static void run(MinecraftClient mc, String... commands) {
        if (!testWorld(mc)) return;
        var server = mc.getServer();
        server.execute(() -> {
            var s = server.getCommandSource().withSilent();
            for (String c : commands) server.getCommandManager().parseAndExecute(s, c);
        });
    }

    private static void tick(MinecraftClient mc) {
        if (!testWorld(mc)) return;
        t++;
        mc.options.pauseOnLostFocus = false;
        mc.options.getEnableVsync().setValue(false);
        mc.options.getMaxFps().setValue(260);
        if (t == -50) {
            for (Module m : ModuleManager.getModules()) if (m.isEnabled() && !m.getName().equals("Theme")) m.setEnabled(false);
            mc.getServer().execute(() -> {
                find(mc.getServer().getOverworld());
                run(mc, "gamemode creative @a", "time set 3000", "weather clear 100000", "tp @a " + start.getX() + " " + (start.getY() + 1) + " " + start.getZ() + " " + yaw + " 12");
            });
        }
        // whoever sits at the keyboard must not change what is measured
        mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
        if (mc.currentScreen != null) mc.setScreen(null);
        if (t < 700) return;
        int n = (t - 700) / STEP, k = (t - 700) % STEP;
        if (n >= WAYS.length) { mc.scheduleStop(); return; }
        Module water = ModuleManager.getByName("LivingWater"), sky = ModuleManager.getByName("LivingSky"), rain = ModuleManager.getByName("Rain");
        String way = WAYS[n];
        if (n != last) {
            last = n;
            boolean on = way.endsWith("full") || way.endsWith("light") || way.endsWith("sky");
            for (Setting<?> s : water.getSettings()) if (s.getName().equals("Quality")) s.fromJson(new JsonPrimitive(way.endsWith("light") ? "Light" : "Full"));
            if (water.isEnabled() != on) water.setEnabled(on);
            boolean wet = way.startsWith("rain");
            if (rain.isEnabled() != wet) rain.setEnabled(wet);
            if (sky.isEnabled() != way.endsWith("sky")) sky.setEnabled(way.endsWith("sky"));
            run(mc, wet ? "weather rain 100000" : "weather clear 100000");
        }
        boolean fly = way.startsWith("fly"), deep = way.startsWith("deep"), land = way.startsWith("land");
        if (k == 0) run(mc, fly ? "tp @a " + start.getX() + " " + (start.getY() + 14) + " " + start.getZ() : deep ? "tp @a " + open.getX() + " 58 " + open.getZ() : "tp @a " + start.getX() + " " + (start.getY() + 1) + " " + start.getZ());
        mc.player.setYaw(land ? yaw + 180 : yaw + (fly ? 0 : (float) Math.sin((k - FROM) * 0.045) * 35));
        mc.player.setPitch(fly ? 24 : deep ? (k < 130 ? -18 : 14) : 10);
        mc.player.getAbilities().flying = fly || deep;
        if (fly && k >= FROM - 20) mc.player.setVelocity(-Math.sin(Math.toRadians(yaw)) * 0.5, 0, Math.cos(Math.toRadians(yaw)) * 0.5);
        else if (deep) mc.player.setVelocity(0, 0, 0);
        if (k == FROM) { frames = 0; spent = card = cardFrames = 0; }
        if (deep && k == 125 || !deep && k == 95) picture(mc, n, way, "");
        if (k == STEP - 1) {
            long[] a = Arrays.copyOf(times, frames);
            Arrays.sort(a);
            long sum = Arrays.stream(a).sum();
            KrsVisuals.LOGGER.info("KRS BENCH {}: {} fps, mean {} us, own work {} us, card {} us, middle {} us, 1% {} us; {}", way, Math.round(frames * 1e9 / sum), sum / frames / 1000, spent / frames / 1000, card / Math.max(1, cardFrames) / 1000, a[frames / 2] / 1000, a[(int) (frames * 0.99)] / 1000, pl.krs.visuals.bridge.Bridges.WATER.statistics());
            picture(mc, n, way, "-b");
        }
    }

    /** -Dkrs.bench=flash: flies over the sea as with an elytra and keeps a small picture of every frame, to look for flashes between them. */
    private static double gone;
    private static BlockPos sea;

    private static void flash(MinecraftClient mc) {
        if (!testWorld(mc)) return;
        t++;
        mc.options.pauseOnLostFocus = false;
        mc.options.getEnableVsync().setValue(false);
        mc.options.getMaxFps().setValue(120);
        if (t == -50) {
            for (Module m : ModuleManager.getModules()) {
                boolean on = java.util.List.of("Theme", "LivingWater").contains(m.getName());
                if (m.isEnabled() != on) m.setEnabled(on);
            }
            mc.getServer().execute(() -> {
                var w = mc.getServer().getOverworld();
                String biome = System.getProperty("krs.bench.biome", "ocean");
                var found = w.locateBiome(b -> b.matchesId(net.minecraft.util.Identifier.ofVanilla(biome)), new BlockPos(0, 62, 0), 6400, 32, 64);
                BlockPos at = found == null ? BlockPos.ORIGIN : found.getFirst();
                String[] own = System.getProperty("krs.at", "").split("/");
                if (own.length == 2) at = new BlockPos(Integer.parseInt(own[0]), 62, Integer.parseInt(own[1]));
                KrsVisuals.LOGGER.info("KRS BENCH sea {}", at);
                run(mc, "gamemode spectator @a", "time set 3000", "weather clear 100000", "tp @a " + at.getX() + " 70 " + at.getZ());
                sea = at;
            });
        }
        if (t < 300 || sea == null) return;
        if (t > 380) { mc.scheduleStop(); return; }
        gone += Double.parseDouble(System.getProperty("krs.speed", "1.7"));
        mc.player.setVelocity(0, 0, 0);
        mc.player.setYaw(0);
        mc.player.setPitch(24);
        mc.player.setPosition(sea.getX() + 0.5, Double.parseDouble(System.getProperty("krs.high", "64")) + 2 * Math.cos((t - 300) * 0.06), sea.getZ() - Double.parseDouble(System.getProperty("krs.back", "60")) + gone);
    }

    private static void flashed() {
        if (t < 310 || t > 378 || !testWorld(MinecraftClient.getInstance())) return;
        ScreenshotRecorder.saveScreenshot(MinecraftClient.getInstance().runDirectory, String.format("klatka-%05d.png", frames++), MinecraftClient.getInstance().getFramebuffer(), 1, x -> {});
    }

    /** -Dkrs.bench=look: only pictures of the living water from many places, nothing is measured. */
    private static final String[] VIEWS = {"s 0 12", "s 0 30", "s -40 25", "s 40 25", "s 90 30", "s -90 30", "d 0 -30", "d 90 -30", "d 180 -30", "d 270 -30", "d 0 10", "d 180 35", "o 0 20", "o 180 20", "o 90 45", "j 0 40", "e 0 10", "e 90 14", "n 0 10", "r 0 16", "r 0 40", "f 180 40", "f 180 25", "g 0 24", "b 0 55", "b 25 60"};
    private static final String ONLY = System.getProperty("krs.look", "");

    private static void look(MinecraftClient mc) {
        if (!testWorld(mc)) return;
        t++;
        mc.options.pauseOnLostFocus = false;
        if (t == -50) {
            for (Module m : ModuleManager.getModules()) {
                boolean on = java.util.List.of("Theme", "LivingWater", "LivingSky").contains(m.getName());
                if (m.isEnabled() != on) m.setEnabled(on);
            }
            mc.getServer().execute(() -> { find(mc.getServer().getOverworld()); run(mc, "gamemode creative @a", "time set 3000", "weather clear 100000", "tp @a " + start.getX() + " " + (start.getY() + 1) + " " + start.getZ()); });
        }
        if (t < 200) return;
        int n = (t - 200) / 50, k = (t - 200) % 50;
        if (n >= VIEWS.length) { mc.scheduleStop(); return; }
        String[] v = VIEWS[n].split(" ");
        if (!ONLY.isEmpty() && !ONLY.contains(v[0])) { t += 49; return; }
        boolean jump = v[0].equals("j"), deep = v[0].equals("d"), fall = v[0].equals("f"), over = v[0].equals("o") || fall;
        if (k == 0) {
            run(mc, "time set " + (v[0].equals("e") ? 12300 : v[0].equals("n") ? 17000 : 3000), v[0].equals("r") ? "weather rain 100000" : "weather clear 100000",
                    jump ? "tp @a " + open.getX() + " 66 " + open.getZ() : deep ? "tp @a " + open.getX() + " 58.5 " + open.getZ() : over ? "tp @a " + open.getX() + (fall ? " 63.2 " : " 62.5 ") + open.getZ() : "tp @a " + start.getX() + " " + (start.getY() + 1) + " " + start.getZ());
            Module rain = ModuleManager.getByName("Rain");
            if (rain.isEnabled() != v[0].equals("r")) rain.setEnabled(v[0].equals("r"));
        }
        if (fall && k == 8) run(mc, "summon pig " + (open.getX() + 0.5 + Math.sin(Math.toRadians(yaw)) * 3) + " 67 " + (open.getZ() + 0.5 - Math.cos(Math.toRadians(yaw)) * 3));
        if (fall && k == 49) run(mc, "kill @e[type=pig,distance=..30]");
        mc.player.getAbilities().flying = deep || over;
        if (deep || over) mc.player.setVelocity(0, 0, 0);
        if (v[0].equals("g")) {
            // as fast as with an elytra, going down and up: one picture in every tick
            mc.player.getAbilities().flying = true;
            if (k == 0) run(mc, "gamemode spectator @a", "tp @a " + start.getX() + " " + (start.getY() + 22) + " " + start.getZ());
            if (k > 8) {
                double a = Math.toRadians(yaw);
                mc.player.setPosition(start.getX() - Math.sin(a) * (k - 8) * 1.7, start.getY() + 22 - Math.sin((k - 8) * 0.075) * 17, start.getZ() + Math.cos(a) * (k - 8) * 1.7);
                picture(mc, n, "lot-" + k, "");
            }
            if (k == 49) run(mc, "gamemode creative @a");
        }
        if (v[0].equals("r")) { mc.world.setRainGradient(1); pl.krs.visuals.bridge.Bridges.WATER.weather(1, 0); }
        mc.player.setYaw(yaw + Float.parseFloat(v[1]));
        mc.player.setPitch(Float.parseFloat(v[2]));
        if ((jump || fall) && k > 14 && k % 3 == 0) picture(mc, n, "look-" + k, "");
        if (k == 46) picture(mc, n, "look", VIEWS[n].replace(' ', '_'));
    }

    private static void picture(MinecraftClient mc, int n, String way, String more) {
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, "woda-" + n + "-" + way.replace(' ', '-') + more + ".png", mc.getFramebuffer(), 1, x -> {});
    }
}
