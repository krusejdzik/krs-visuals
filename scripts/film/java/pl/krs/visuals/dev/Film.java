package pl.krs.visuals.dev;

import com.google.gson.JsonPrimitive;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.Setting;

import java.io.File;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

/**
 * Records films of the effects: -Dkrs.film=<regex of takes>. Every frame is drawn at twice the final size (-Dkrs.film.scale) at the times of
 * {@link Clock} and goes straight to ffmpeg, so nothing is ever dropped and edges are smooth.
 */
public final class Film {
    public record Cam(Vec3d eye, Vec3d target, double fov, float roll) {}
    interface Eye { Cam at(double s, Vec3d player); }

    static final class Take {
        final String id; final int w, h; final double seconds;
        long time = 1500; int warm = 50; int gui = 4; boolean hud, first, hand, clouds = true, world = true;
        double x = 0.5, y = -59, z = 0.5; float yaw, pitch = 6;
        String item = "";
        final List<String> modules = new ArrayList<>(), sets = new ArrayList<>(), commands = new ArrayList<>(), after = new ArrayList<>();
        BiConsumer<MinecraftClient, Integer> tick = (mc, t) -> {}; // t < 0 while warming up
        BiConsumer<MinecraftClient, Double> frame = (mc, s) -> {};
        Eye eye;
        Take(String id, int w, int h, double seconds) { this.id = id; this.w = w; this.h = h; this.seconds = seconds; }
        Take on(String... m) { modules.addAll(List.of(m)); return this; }
        Take set(String... s) { for (String v : s) if (!v.isEmpty()) sets.add(v); return this; }
        Take cmd(String... s) { commands.addAll(List.of(s)); return this; }
        Take end(String... s) { after.addAll(List.of(s)); return this; }
        Take time(long t) { time = t; return this; }
        Take night() { clouds = false; return time(18000); }
        Take warm(int t) { warm = t; return this; }
        Take gui(int g) { gui = g; return this; }
        Take hud() { hud = true; return this; }
        Take first() { first = true; return this; }
        /** first person with the hand but without the hotbar */
        Take hand() { first = hand = true; return this; }
        Take clear() { clouds = false; return this; }
        Take menu() { world = false; return this; }
        Take item(String i) { item = i; return this; }
        Take at(double x, double y, double z, float yaw) { this.x = x; this.y = y; this.z = z; this.yaw = yaw; return this; }
        Take pitch(float p) { pitch = p; return this; }
        Take tick(BiConsumer<MinecraftClient, Integer> t) { tick = t; return this; }
        Take frame(BiConsumer<MinecraftClient, Double> f) { frame = f; return this; }
        Take cam(Eye e) { eye = e; return this; }
        int frames() { return (int) Math.round(seconds * Clock.FPS); }
    }

    /** One file being written. */
    private static final class Reel {
        final Process p; final WritableByteChannel out; final OutputStream raw; int left;
        Reel(Take t, int w, int h) throws Exception {
            File dir = new File(System.getProperty("krs.film.out", "film")); dir.mkdirs();
            p = new ProcessBuilder(System.getProperty("krs.film.ffmpeg", "ffmpeg"), "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "" + Clock.FPS, "-i", "-",
                    "-vf", "scale=" + t.w + ":" + t.h + ":flags=area:out_color_matrix=bt709:out_range=tv,format=yuv444p10le", "-c:v", "libx264", "-preset", "veryfast", "-crf", "7",
                    "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv", new File(dir, t.id + ".mkv").getPath())
                    .redirectError(new File(dir, t.id + ".log")).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            raw = p.getOutputStream(); out = Channels.newChannel(raw); left = t.frames();
        }
        void write(NativeImage img) {
            try (img) {
                var b = MemoryUtil.memByteBuffer(PTR.getLong(img), img.getWidth() * img.getHeight() * 4);
                while (b.hasRemaining()) out.write(b);
                if (--left == 0) { raw.close(); p.waitFor(60, TimeUnit.SECONDS); }
            } catch (Exception e) { KrsVisuals.LOGGER.error("FILM write", e); }
            finally { ROOM.release(); }
        }
    }

    private static final Field PTR;
    static { try { PTR = NativeImage.class.getDeclaredField("pointer"); PTR.setAccessible(true); } catch (Exception e) { throw new IllegalStateException(e); } }
    private static final Semaphore ROOM = new Semaphore(5);
    private static final ExecutorService WRITE = Executors.newSingleThreadExecutor();
    /** The name of the figure and the picture it wears: a file of that name in config/krsvisuals-skiny. */
    static final String NICK = System.getProperty("krs.film.nick", "KRS"), SKIN = NICK.equals("KRS") ? "krs-film" : NICK;
    static final List<Take> TAKES = new ArrayList<>();
    private static final double SCALE = Double.parseDouble(System.getProperty("krs.film.scale", "2"));

    private static int index = -1, wait, warm, tick, n, shown = -1;
    private static boolean building, active, rolling, armed;
    private static long since, began;
    private static Take take;
    private static Reel reel;

    private Film() {}

    public static void init() {
        String only = System.getProperty("krs.film");
        if (only == null) return;
        active = true;
        FilmTakes.all();
        TAKES.removeIf(t -> !t.id.matches(only));
        ClientTickEvents.END_CLIENT_TICK.register(Film::tick);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            // nobody sees this window and nobody can type into it
            long h = mc.getWindow().getHandle();
            GLFW.glfwHideWindow(h);
            GLFW.glfwSetKeyCallback(h, null); GLFW.glfwSetCharModsCallback(h, null); GLFW.glfwSetCharCallback(h, null); GLFW.glfwSetMouseButtonCallback(h, null);
            GLFW.glfwSetCursorPosCallback(h, null); GLFW.glfwSetScrollCallback(h, null); GLFW.glfwSetWindowFocusCallback(h, null); GLFW.glfwSetFramebufferSizeCallback(h, null); GLFW.glfwSetWindowIconifyCallback(h, null);
        });
    }

    public static boolean clean() { return take != null && take.hand && !take.hud; }
    static Vec3d dir(double yaw, double pitch) { double a = Math.toRadians(yaw), b = Math.toRadians(pitch); return new Vec3d(-Math.sin(a) * Math.cos(b), -Math.sin(b), Math.cos(a) * Math.cos(b)); }
    /** Looks at a point from the given side: yaw 0 is from behind a player who faces south, pitch above 0 is from above. */
    static Cam orbit(Vec3d target, double yaw, double pitch, double dist, double fov) { return new Cam(target.subtract(dir(yaw, pitch).multiply(dist)), target, fov, 0); }
    static double ease(double a, double b, double s) { double k = Math.max(0, Math.min(1, (s - a) / (b - a))); return k * k * k * (k * (k * 6 - 15) + 10); }

    public static Cam camera(float td) {
        var mc = MinecraftClient.getInstance();
        if (take == null || take.eye == null || mc.player == null || shown == -1) return null;
        return take.eye.at(now(), Render3D.lerpPos(mc.player, td));
    }
    /** seconds since the first saved frame, below zero while warming up */
    private static double now() { return rolling ? n / (double) Clock.FPS : -(warm * 3 - Clock.sub) / (double) Clock.FPS; }

    /** Before anything of a new frame is done: the finished picture of the last one is taken, then the time moves. */
    public static void frame() {
        if (!active) return;
        var mc = MinecraftClient.getInstance();
        if (armed && rolling) {
            armed = false;
            ROOM.acquireUninterruptibly();
            Reel r = reel;
            ScreenshotRecorder.takeScreenshot(mc.getFramebuffer(), img -> WRITE.execute(() -> r.write(img)));
            if (++n >= take.frames()) finish(mc);
        }
        Clock.frame();
        if (take != null && shown != -1) {
            if (rolling) armed = true;
            take.frame.accept(mc, now());
        }
    }

    private static void finish(MinecraftClient mc) {
        rolling = false;
        shown = -1;
        FilmTakes.keys(mc);
        if (mc.player != null) commands(mc, take.after.toArray(String[]::new));
        KrsVisuals.LOGGER.info("FILM {} done, {} frames in {} s", take.id, n, (System.nanoTime() - began) / 1_000_000_000L);
        take = null;
    }

    private static void tick(MinecraftClient mc) {
        if (mc.getOverlay() != null) return;
        if (index < 0) {
            boolean world = TAKES.isEmpty() || TAKES.getFirst().world;
            if (world && (mc.world == null || mc.player == null || mc.getServer() == null)) return;
            if (world && !building) {
                building = true;
                mc.options.pauseOnLostFocus = false;
                since = System.nanoTime();
                var server = mc.getServer();
                commands(mc, "gamemode survival @a", "difficulty peaceful", "gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule fall_damage false", "gamerule random_tick_speed 0", "weather clear", "kill @e[type=!player]", "time set 1500", "tp @a 0.5 -40 0.5 0 10");
                server.execute(() -> {
                    var w = server.getOverworld();
                    if (!FilmWorld.built(w)) { FilmWorld.build(w); KrsVisuals.LOGGER.info("FILM world built"); }
                    commands(mc, "kill @e[type=!player]", "tp @a 0.5 -59 0.5 0 10");
                    since = -System.nanoTime();
                });
                return;
            }
            if (world && (since > 0 || System.nanoTime() + since < 6_000_000_000L)) return;
            if (!world && ++wait < 40) return;
            Clock.start();
            next(mc);
            return;
        }
        mc.getToastManager().clear();
        if (take == null) { if (ROOM.availablePermits() == 5) next(mc); return; }
        if (rolling) { take.tick.accept(mc, ++tick); return; }
        // real time for the chunks, then the warm-up in film time
        if (shown == -1) {
            if (System.nanoTime() - since < (take.world ? 1_500_000_000L : 300_000_000L)) return;
            if (take.world && !mc.worldRenderer.isTerrainRenderComplete() && System.nanoTime() - since < 20_000_000_000L) return;
            warm = take.warm;
            shown = 0;
            ready(mc);
        }
        if (warm > 0) { take.tick.accept(mc, -warm); warm--; return; }
        try { reel = new Reel(take, mc.getFramebuffer().textureWidth, mc.getFramebuffer().textureHeight); }
        catch (Exception e) { throw new IllegalStateException(e); }
        n = 0;
        tick = 0;
        rolling = true;
        armed = true;
        began = System.nanoTime();
        take.tick.accept(mc, 0);
        take.frame.accept(mc, 0.0);
    }

    private static void next(MinecraftClient mc) {
        if (++index >= TAKES.size()) {
            WRITE.shutdown();
            try { WRITE.awaitTermination(120, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
            KrsVisuals.LOGGER.info("FILM END");
            mc.scheduleStop();
            active = false;
            return;
        }
        take = TAKES.get(index);
        for (Module m : ModuleManager.getModules()) {
            if (m.isEnabled() && !m.getName().equals("GameMenu")) m.setEnabled(false);
            for (Setting<?> s : m.getSettings()) reset(s);
        }
        if (mc.world != null) mc.setScreen(null);
        mc.options.getGuiScale().setValue(Math.max(1, (int) Math.round(take.gui * SCALE / 2)));
        mc.getWindow().setFramebufferWidth((int) (take.w * SCALE));
        mc.getWindow().setFramebufferHeight((int) (take.h * SCALE));
        mc.onResolutionChanged();
        since = System.nanoTime();
        if (mc.world == null) return;
        mc.options.hudHidden = !take.hud && !take.hand;
        mc.options.getCloudRenderMode().setValue(take.clouds ? net.minecraft.client.option.CloudRenderMode.FANCY : net.minecraft.client.option.CloudRenderMode.OFF);
        mc.options.setPerspective(take.first ? Perspective.FIRST_PERSON : Perspective.THIRD_PERSON_BACK);
        mc.inGameHud.getChatHud().clear(true);
        commands(mc, "tp @a " + take.x + " " + take.y + " " + take.z + " " + take.yaw + " " + take.pitch, "kill @e[type=!player]", "time set " + take.time, "clear @a", "effect clear @a",
                take.item.isEmpty() ? "" : "item replace entity @a weapon.mainhand with minecraft:" + take.item);
        commands(mc, take.commands.toArray(String[]::new));
    }

    private static void ready(MinecraftClient mc) {
        for (String s : take.sets) set(s);
        for (String m : take.modules) ModuleManager.getByName(m).setEnabled(true);
        if (mc.player == null) return;
        pl.krs.visuals.effect.CustomSkin.get().choose(SKIN);
        turn(mc, take.yaw, take.pitch);
        mc.player.setBodyYaw(take.yaw); mc.player.lastBodyYaw = take.yaw;
    }

    static void turn(MinecraftClient mc, double yaw, double pitch) {
        mc.player.setYaw((float) yaw); mc.player.setPitch((float) pitch);
        mc.player.lastYaw = (float) yaw; mc.player.lastPitch = (float) pitch;
        mc.player.setHeadYaw((float) yaw); mc.player.lastHeadYaw = (float) yaw;
    }

    static void commands(MinecraftClient mc, String... list) {
        var server = mc.getServer();
        if (server == null) return;
        server.execute(() -> {
            var src = server.getCommandSource().withSilent();
            for (String c : list) if (!c.isEmpty()) server.getCommandManager().parseAndExecute(src, c);
        });
    }

    @SuppressWarnings("unchecked")
    private static void reset(Setting<?> s) { ((Setting<Object>) s).set(s.getDefault()); }

    static void number(String module, String setting, double v) {
        for (Setting<?> s : ModuleManager.getByName(module).getSettings()) if (s.getName().equals(setting)) ((NumberSetting) s).fromJson(new JsonPrimitive(v));
    }

    static void set(String kv) {
        String name = kv.substring(0, kv.indexOf('.')), key = kv.substring(kv.indexOf('.') + 1, kv.indexOf('=')), v = kv.substring(kv.indexOf('=') + 1);
        for (Setting<?> s : ModuleManager.getByName(name).getSettings()) {
            if (!s.getName().equals(key)) continue;
            s.fromJson(v.matches("-?[0-9.]+") ? new JsonPrimitive(Double.parseDouble(v)) : v.equals("true") || v.equals("false") ? new JsonPrimitive(Boolean.parseBoolean(v)) : new JsonPrimitive(v));
            return;
        }
        KrsVisuals.LOGGER.warn("FILM: unknown setting {}", kv);
    }
}
