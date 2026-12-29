package pl.krs.visuals.dev;

import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.Setting;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * -Dkrs.bench=fight: twelve crystals in view, all blown up and put back every second, as the game draws them and as ours. -Dkrs.bench.ways
 * lists the ways: names of effects with settings, "game" is none of them.
 */
public final class FightBench {
    private static final String WAYS = "game|Crystals.Kind=Laser|Crystals.Kind=Minecraft";
    private static final int STEP = 200, FROM = 40, ROUNDS = 3;
    private static final long[] times = new long[400000];
    private static final ArrayDeque<GpuQuery> asked = new ArrayDeque<>();
    private static GpuQuery query;
    private static long before, spent, from, card, cards;
    private static int t = -60, frames, last = -1;
    private static String[] ways;

    private FightBench() {}

    public static void init() {
        if (!"fight".equals(System.getProperty("krs.bench"))) return;
        ways = System.getProperty("krs.bench.ways", WAYS).split("\\|");
        ClientTickEvents.END_CLIENT_TICK.register(FightBench::tick);
        Identifier a = Identifier.of("krsvisuals", "bench_from"), b = Identifier.of("krsvisuals", "bench_to");
        WorldRenderEvents.END_MAIN.addPhaseOrdering(a, Event.DEFAULT_PHASE);
        WorldRenderEvents.END_MAIN.addPhaseOrdering(Event.DEFAULT_PHASE, b);
        WorldRenderEvents.END_MAIN.register(a, c -> {
            while (!asked.isEmpty() && asked.peek().getValue().isPresent()) { card += asked.peek().getValue().getAsLong(); cards++; asked.poll().close(); }
            query = RenderSystem.getDevice().createCommandEncoder().timerQueryBegin();
            from = System.nanoTime();
        });
        WorldRenderEvents.END_MAIN.register(b, c -> {
            long n = System.nanoTime();
            spent += n - from;
            RenderSystem.getDevice().createCommandEncoder().timerQueryEnd(query);
            asked.add(query);
            if (frames < times.length) times[frames++] = n - before;
            before = n;
        });
    }

    private static void run(MinecraftClient mc, String... list) {
        mc.getServer().execute(() -> { var s = mc.getServer().getCommandSource().withSilent(); for (String c : list) mc.getServer().getCommandManager().parseAndExecute(s, c); });
    }

    private static void use(String way) {
        for (Module m : ModuleManager.getModules()) if (m.isEnabled() && !m.getName().equals("Theme")) m.setEnabled(false);
        if (way.equals("game")) return;
        for (String part : way.split(";")) {
            Module m = ModuleManager.getByName(part.split("\\.")[0]);
            if (!m.isEnabled()) m.setEnabled(true);
            if (!part.contains(".")) continue;
            String key = part.substring(part.indexOf('.') + 1, part.indexOf('=')), v = part.substring(part.indexOf('=') + 1);
            for (Setting<?> s : m.getSettings()) if (s.getName().equals(key)) s.fromJson(v.matches("-?[0-9.]+") ? new JsonPrimitive(Double.parseDouble(v)) : v.matches("true|false") ? new JsonPrimitive(v.equals("true")) : new JsonPrimitive(v));
        }
    }

    private static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.getServer() == null) return;
        t++;
        mc.options.pauseOnLostFocus = false;
        mc.options.getEnableVsync().setValue(false);
        mc.options.getMaxFps().setValue(260);
        if (t == -50) run(mc, "gamemode creative @a", "time set 6000", "weather clear 100000", "tp @a 0 200 0 0 8");
        if (t == 300) run(mc, "fill -10 199 -6 10 199 16 obsidian", "tp @a 0 200 0 0 8");
        if (t < 400) { mc.player.getAbilities().flying = true; return; }
        int n = (t - 400) / STEP, k = (t - 400) % STEP;
        if (n >= ways.length * ROUNDS) { mc.scheduleStop(); return; }
        String way = ways[n % ways.length];
        if (n != last) { last = n; use(way); }
        // the same view for everybody; the blast would push it about
        mc.player.getAbilities().flying = true;
        mc.player.setVelocity(0, 0, 0);
        mc.player.setPosition(0, 200, 0);
        mc.player.setYaw(0);
        mc.player.setPitch(8);
        if (k % 20 == 0) {
            String[] c = new String[14];
            c[0] = "tp @a 0 200 0 0 8";
            c[1] = "kill @e[type=item]";
            for (int i = 0; i < 12; i++) c[2 + i] = "summon end_crystal " + (i % 4 * 2 - 3) + " 200 " + (5 + i / 4 * 2) + " {ShowBottom:0b}";
            run(mc, c);
        }
        if (k % 20 == 1 && Boolean.getBoolean("krs.bench.shield")) run(mc, "item replace entity @p weapon.offhand with shield[enchantments={unbreaking:3}]");
        // two totems in the hands and one used every second, told the way a server does
        if (k % 20 == 1 && Boolean.getBoolean("krs.bench.totem")) {
            run(mc, "item replace entity @p weapon.mainhand with totem_of_undying", "item replace entity @p weapon.offhand with totem_of_undying");
            new net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket(mc.player, (byte) 35).apply(mc.getNetworkHandler());
        }
        if (k % 20 == 12) for (int i = 0; i < 12; i++) run(mc, "damage @e[type=end_crystal,limit=1] 1 player_attack by @p");
        if (k == FROM) { frames = 0; spent = card = cards = 0; }
        if (k == STEP - 1) {
            long[] a = Arrays.copyOf(times, frames);
            Arrays.sort(a);
            long sum = Arrays.stream(a).sum();
            KrsVisuals.LOGGER.info("KRS BENCH {}: {} fps, mean {} us, own work {} us, card {} us, middle {} us, 1% {} us", way, Math.round(frames * 1e9 / sum), sum / frames / 1000, spent / frames / 1000, card / Math.max(1, cards) / 1000, a[frames / 2] / 1000, a[(int) (frames * 0.99)] / 1000);
        }
        if (n < ways.length && (k == 115 || k == 135)) ScreenshotRecorder.saveScreenshot(mc.runDirectory, "trawa-" + n + "-" + k + ".png", mc.getFramebuffer(), 1, x -> {});
    }
}
