package pl.krs.visuals.music;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Base64;

/**
 * The song the system shows in its media panel: YouTube Music in a browser, Spotify and others alike. No account; {@link #press} uses the buttons of that same panel.
 * A small helper (music.ps1 on Windows, music.js on macOS, chosen by itself) does the reading; it runs only while an effect asks for it with {@link #want()}.
 */
public final class NowPlaying {
    public record Song(String title, String artist) {}

    private static final Identifier COVER = Identifier.of("krsvisuals", "music_cover");
    private static volatile Song song;
    private static volatile boolean playing;
    private static volatile double length;
    /** Song time at a moment of the computer's clock. */
    private static volatile double base;
    private static volatile long stamp = System.nanoTime();
    private static volatile boolean cover;
    private static volatile long wanted;
    private static Process helper;
    private static boolean rhythm;
    private static long started;
    private static volatile boolean demo;
    /** The song comes from {@link Player}, not from another program. */
    private static volatile boolean own;
    private static volatile String from = "";

    private NowPlaying() {}

    private static final String SYSTEM = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
    /** macOS calls itself "Mac OS X"; "darwin" would contain "win". */
    static final boolean MAC = SYSTEM.startsWith("mac"), WINDOWS = SYSTEM.startsWith("windows");
    /** Commands for the helper on macOS, which cannot read them from its input without stopping. */
    private static Path orders;

    public static boolean supported() { return WINDOWS || MAC; }

    public static Song song() { return song; }
    public static boolean isPlaying() { return playing; }
    /** Length in seconds, 0 when the player does not tell. */
    public static double length() { return length; }
    public static Identifier cover() { return cover ? COVER : null; }

    /** Seconds since the beginning of the song. */
    public static double time() { return playing ? base + (System.nanoTime() - stamp) / 1e9 : base; }

    /** Called every tick by the effects that need the music. */
    public static synchronized void want() {
        wanted = System.nanoTime();
        if (rhythm != Rhythm.wanted() && helper != null && helper.isAlive()) { rhythm = !rhythm; tell(rhythm ? "RHYTHM 1" : "RHYTHM 0"); }
        if (demo || !supported() || helper != null && helper.isAlive() || System.nanoTime() - started < 5_000_000_000L && started != 0) return;
        started = System.nanoTime();
        try {
            Path config = FabricLoader.getInstance().getConfigDir().toAbsolutePath();
            Path dir = Files.createTempDirectory(config, "krsvisuals-muzyka-");
            Path script = dir.resolve(MAC ? "music.js" : "music.ps1"), commands = dir.resolve("commands.txt");
            try {
                try (InputStream in = NowPlaying.class.getResourceAsStream(MAC ? "/assets/krsvisuals/music.js" : "/assets/krsvisuals/music.ps1")) {
                    if (in == null) throw new java.io.IOException("no media helper");
                    Files.copy(in, script);
                }
                String game = String.valueOf(ProcessHandle.current().pid());
                if (MAC) orders = Files.createFile(commands);
                // Never look for an executable in the game folder or in a mod-supplied path.
                helper = new ProcessBuilder(MAC ? java.util.List.of("/usr/bin/osascript", "-l", "JavaScript", script.toString(), commands.toString(), game)
                        : java.util.List.of(Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString(),
                        "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", script.toString(), "-game", game))
                        .directory(dir.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                helper.onExit().thenRun(() -> clean(dir, script, commands));
            } catch (Exception e) {
                clean(dir, script, commands);
                throw e;
            }
            rhythm = false;
            Process mine = helper;
            Thread t = new Thread(() -> listen(mine), "krs-music");
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS music: {}", e.toString());
        }
    }

    private static void clean(Path dir, Path script, Path commands) {
        try {
            Files.deleteIfExists(commands);
            Files.deleteIfExists(script);
            Files.deleteIfExists(dir);
        } catch (java.io.IOException ignored) {}
    }

    /** Pause or play: TOGGLE, the next song: NEXT, the one before: BACK. Only when the player clicks. */
    public static synchronized void press(String button) {
        if (demo) { if (button.equals("TOGGLE")) { base = time(); stamp = System.nanoTime(); playing = !playing; } return; }
        if (own && Player.active()) {
            switch (button) { case "NEXT" -> Player.next(); case "BACK" -> Player.back(); default -> Player.toggle(); }
            return;
        }
        tell(button);
    }

    /** The program that plays, as the system calls it, such as "opera.exe"; empty for the player's own files. */
    public static String program() { return from; }
    public static void seek(double to) {
        if (own && Player.active()) { Player.seek(to); return; }
        tell(String.format(java.util.Locale.ROOT, "SEEK %.2f", Math.max(0, to)));
        moved(Math.max(0, to));
    }
    /** The source has been changed; the next reading tells what plays there. */
    static void forget() { if (demo) return; own = false; from = ""; playing = false; song = null; cover = false; }

    static synchronized boolean ready() { return !demo && helper != null && helper.isAlive(); }
    static String pack(String s) { return s.isEmpty() ? "-" : Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    /** What the player did shows at once, before the helper answers. */
    static void turned() { base = time(); stamp = System.nanoTime(); playing = !playing; }
    static void moved(double to) { base = to; stamp = System.nanoTime(); }

    static synchronized void tell(String what) {
        try {
            if (helper == null || !helper.isAlive() || what.indexOf('\n') >= 0 || what.indexOf('\r') >= 0) return;
            if (MAC) { Files.writeString(orders, what + "\n", java.nio.file.StandardOpenOption.APPEND, LinkOption.NOFOLLOW_LINKS); return; }
            helper.getOutputStream().write((what + "\n").getBytes(StandardCharsets.US_ASCII));
            helper.getOutputStream().flush();
        } catch (java.io.IOException e) {
            KrsVisuals.LOGGER.warn("KRS music: {}", e.toString());
        }
    }

    static String line(BufferedReader reader) throws java.io.IOException {
        StringBuilder text = new StringBuilder();
        for (int c; (c = reader.read()) != -1; ) {
            if (c == '\n') return text.toString();
            if (text.length() >= 128 * 1024) throw new java.io.IOException("media helper line too long");
            if (c != '\r') text.append((char) c);
        }
        return text.isEmpty() ? null : text.toString();
    }

    private static void listen(Process p) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.US_ASCII))) {
            int errors = 0;
            for (String line; (line = line(r)) != null && !demo; ) {
                if (System.nanoTime() - wanted > 5_000_000_000L && !Player.active()) break; // the effects were turned off
                String[] f = line.split("\t", -1);
                if (f[0].equals("BEAT") && f.length == 8) { double[] v = new double[7]; for (int i = 0; i < 7; i++) v[i] = Double.parseDouble(f[i + 1]); Rhythm.feed(v[0], v[1], v[2], v[3], v[4], v[5], v[6]); }
                else if (f[0].equals("QUIET")) KrsVisuals.LOGGER.warn("KRS music: no rhythm, {}", line);
                else if (f[0].equals("ENDED")) Player.ended();
                else if (f[0].equals("BAD")) { KrsVisuals.LOGGER.warn("KRS player: {}", line); Player.failed(); }
                else if (f[0].equals("COVER") && f.length == 2) picture(Base64.getDecoder().decode(f[1]));
                else if (f[0].equals("NONE") || f[0].equals("ERROR") && ++errors > 4) { playing = false; song = null; cover = false; }
                else if (f.length >= 5) {
                    errors = 0;
                    own = f.length == 6 && f[5].equals("OWN");
                    from = own || f.length < 6 ? "" : text(f[5]);
                    read(f[0].equals("PLAYING"), Double.parseDouble(f[1]), Double.parseDouble(f[2]), new Song(text(f[3]), text(f[4])));
                }
            }
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS music: {}", e.toString());
        }
        p.destroy();
        if (demo) return;
        Player.lost(own ? time() : 0);
        playing = false;
        song = null;
        cover = false;
    }

    private static String text(String b64) { return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8).strip(); }

    private static void read(boolean on, double pos, double len, Song now) {
        if (now.title.isEmpty() || !Double.isFinite(pos) || !Double.isFinite(len)) return;
        boolean other = !now.equals(song);
        if (other) cover = false;
        double mine = time();
        if (len <= 0) pos = other ? 0 : mine; // the player does not tell the time, so it is counted from the start of the song
        // small differences are evened out slowly, so the text does not jerk
        double next = other || Math.abs(pos - mine) > 0.35 || !on ? pos : mine + (pos - mine) * 0.15;
        stamp = System.nanoTime();
        base = next;
        playing = on;
        length = len;
        song = now;
        if (other && own) { byte[] png = Player.cover(); if (png != null) picture(png); }
    }

    private static void picture(byte[] png) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.execute(() -> {
            try {
                mc.getTextureManager().registerTexture(COVER, new NativeImageBackedTexture(() -> "krs music cover", pl.krs.visuals.util.Png.cover(png)));
                cover = true;
            } catch (Exception e) {
                cover = false;
            }
        });
    }

    /** The same from a named program; without a title nothing plays. */
    public static void demo(String title, String artist, double len, String program) { demo(title, artist, len); from = program; if (title.isEmpty()) { song = null; playing = false; } }

    /** A made-up song for the showcase. */
    public static void demo(String title, String artist, double len) {
        demo = true;
        song = new Song(title, artist);
        length = len;
        base = 0;
        stamp = System.nanoTime();
        playing = true;
    }
}
