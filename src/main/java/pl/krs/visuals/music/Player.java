package pl.krs.visuals.music;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * Plays the player's own music files from config/krsvisuals-mp3. The sound itself is made by the system in the helper of {@link NowPlaying},
 * so everything that follows the music (the card, the lyrics, the live edit) works with it like with any other player.
 */
public final class Player {
    /** length in seconds, 0 when unknown until it has been played. */
    public record Track(Path file, String title, String artist, double length) {}
    public enum Repeat { OFF, ALL, ONE }
    /** Where the music comes from: the player's files, or another program on this computer. */
    public enum Source { FILES, YOUTUBE, SPOTIFY }

    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-mp3");
    private static final Path STATE = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-odtwarzacz.properties");
    public static final List<String> KINDS = List.of("mp3", "m4a", "aac", "flac", "wav", "wma");
    private static final ExecutorService FILES = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "krs-files"); t.setDaemon(true); return t; });
    private static final Random RND = new Random();

    private static volatile List<Track> tracks = List.of();
    private static volatile String seen = "";
    private static volatile String notice = "";
    private static volatile long noticeAt = System.nanoTime() - 60_000_000_000L;
    private static volatile Track current;
    private static volatile boolean waiting;
    private static double startAt;
    private static int volume = 60, sentVolume = -1, failures;
    private static boolean shuffle;
    private static Repeat repeat = Repeat.ALL;
    private static Source source = Source.FILES;
    private static boolean told = true, carryOn;
    /** The own song left behind when another source was chosen. */
    private static Track resting;
    private static double restAt;
    private static final List<Track> played = new ArrayList<>();

    private Player() {}

    // ------------------------------------------------------------------ files

    public static List<Track> tracks() { return tracks; }
    /** A short message about the last thing done, or nothing. */
    public static String notice() { return System.nanoTime() - noticeAt < 5_000_000_000L ? notice : ""; }
    private static void say(String s) { notice = s; noticeAt = System.nanoTime(); }

    public static void load() {
        Properties p = new Properties();
        if (Files.exists(STATE)) try (var in = new java.io.ByteArrayInputStream(pl.krs.visuals.util.Bounded.read(STATE, 16384))) {
            p.load(in);
            volume = Math.max(0, Math.min(100, Integer.parseInt(p.getProperty("volume", "60"))));
            shuffle = Boolean.parseBoolean(p.getProperty("shuffle"));
            repeat = Repeat.valueOf(p.getProperty("repeat", "ALL"));
            source = Source.valueOf(p.getProperty("source", "FILES"));
            told = source == Source.FILES;
        } catch (IOException | IllegalArgumentException e) {
            KrsVisuals.LOGGER.warn("KRS player: {}", e.toString());
        }
        refresh();
    }

    private static void save() {
        int v = volume;
        boolean s = shuffle;
        Repeat r = repeat;
        Source from = source;
        FILES.execute(() -> {
            Properties p = new Properties();
            p.setProperty("volume", String.valueOf(v));
            p.setProperty("shuffle", String.valueOf(s));
            p.setProperty("repeat", r.name());
            p.setProperty("source", from.name());
            try {
                var out = new java.io.StringWriter();
                p.store(out, null);
                pl.krs.visuals.util.Bounded.write(STATE, out.toString());
            } catch (IOException e) { KrsVisuals.LOGGER.warn("KRS player: {}", e.toString()); }
        });
    }

    private static boolean music(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return KINDS.contains(n.substring(n.lastIndexOf('.') + 1)) && Files.isRegularFile(p);
    }

    /** Looks into the folder again; the tags are read only when something in it has changed. */
    public static void refresh() { FILES.execute(Player::scan); }

    private static void scan() {
        if (seen.equals("demo")) return;
        try {
            Files.createDirectories(DIR);
            List<Path> files;
            try (Stream<Path> all = Files.walk(DIR, 4)) { files = all.filter(Player::music).limit(5000).toList(); }
            StringBuilder key = new StringBuilder();
            for (Path f : files) key.append(f).append(Files.size(f)).append(Files.getLastModifiedTime(f).toMillis()).append('\n');
            if (key.toString().equals(seen)) return;
            List<Track> out = new ArrayList<>();
            for (Path f : files) {
                Tags t = Tags.read(f, false);
                out.add(new Track(f, t.title, t.artist, t.length));
            }
            var order = java.text.Collator.getInstance(Locale.forLanguageTag("pl"));
            out.sort((a, b) -> { int c = order.compare(a.artist, b.artist); return c != 0 ? c : order.compare(a.title, b.title); });
            tracks = List.copyOf(out);
            seen = key.toString();
        } catch (IOException | RuntimeException e) {
            KrsVisuals.LOGGER.warn("KRS player: {}", e.toString());
        }
    }

    /** Copies files, or whole folders, into the music folder. The originals stay where they are. */
    public static void add(List<Path> from) {
        FILES.execute(() -> {
            int added = 0, known = 0, other = 0;
            for (Path one : from) {
                List<Path> files = List.of(one);
                if (Files.isDirectory(one)) try (Stream<Path> all = Files.walk(one, 4)) { files = all.filter(Player::music).limit(2000).toList(); } catch (IOException | RuntimeException e) { files = List.of(); }
                for (Path f : files) {
                    if (!music(f)) { other++; continue; }
                    try {
                        Files.createDirectories(DIR);
                        Path to = DIR.resolve(f.getFileName().toString());
                        if (f.toAbsolutePath().startsWith(DIR.toAbsolutePath())) { known++; continue; }
                        String name = to.getFileName().toString();
                        int dot = name.lastIndexOf('.');
                        for (int n = 2; Files.exists(to) && Files.size(to) != Files.size(f); n++) to = DIR.resolve(name.substring(0, dot) + " (" + n + ")" + name.substring(dot));
                        if (Files.exists(to)) { known++; continue; }
                        say(Lang.t("Kopiuję: ", "Copying: ") + name);
                        Files.copy(f, to);
                        added++;
                    } catch (IOException | RuntimeException e) {
                        other++;
                        KrsVisuals.LOGGER.warn("KRS player: {}", e.toString());
                    }
                }
            }
            scan();
            say(added > 0 ? Lang.t("Dodano: ", "Added: ") + added + (other > 0 ? Lang.t(", pominięto: ", ", skipped: ") + other : "") : known > 0 ? Lang.t("Te piosenki już tu są", "These songs are already here") : Lang.t("To nie są pliki z muzyką", "These are not music files"));
        });
    }

    // ------------------------------------------------------------------ playing

    public static Track current() { return current; }
    public static int volume() { return volume; }
    public static boolean shuffle() { return shuffle; }
    public static Repeat repeat() { return repeat; }
    /** A song from the folder is loaded, playing or paused. */
    static boolean active() { return current != null; }

    public static Source source() { return source; }

    /** Goes over to another source. Music that was playing goes on there; silence stays silence. */
    public static void choose(Source s) {
        if (s == source) return;
        boolean on = NowPlaying.isPlaying();
        source = s;
        save();
        if (s == Source.FILES) {
            told = false;
            carryOn = false;
            if (resting != null && on) { double at = restAt; play(resting); startAt = at; }
            return;
        }
        if (current != null) {
            resting = current;
            restAt = NowPlaying.time();
            current = null;
            waiting = false;
            NowPlaying.tell("STOP");
        }
        NowPlaying.forget();
        told = false;
        carryOn = on;
        tick();
    }

    public static void play(Track t) {
        if (t == null) return;
        source = Source.FILES;
        resting = null;
        Track was = current;
        if (was != null && was != t) { played.add(was); if (played.size() > 200) played.removeFirst(); }
        current = t;
        startAt = 0;
        waiting = true;
    }

    /** Every tick of the game, also in its menus. */
    public static void tick() {
        if (!told && NowPlaying.ready()) {
            told = true;
            NowPlaying.tell("SOURCE " + (source == Source.FILES ? "any" : source.name().toLowerCase(Locale.ROOT)) + (carryOn ? " 1" : " 0"));
            carryOn = false;
        }
        if (current == null) return;
        if (!NowPlaying.supported()) { say(Lang.t("Odtwarzacz działa w systemach Windows i macOS", "The player works on Windows and macOS")); current = null; return; }
        NowPlaying.want();
        if (!NowPlaying.ready()) return;
        if (volume != sentVolume) { sentVolume = volume; NowPlaying.tell("VOLUME " + volume); }
        if (waiting) {
            waiting = false;
            NowPlaying.tell("OPEN " + NowPlaying.pack(current.file.toAbsolutePath().toString()) + " " + NowPlaying.pack(current.title) + " " + NowPlaying.pack(current.artist) + " " + String.format(Locale.ROOT, "%.2f", startAt));
        }
    }

    public static void toggle() {
        if (current == null && resting != null && tracks.contains(resting)) { double at = restAt; play(resting); startAt = at; return; }
        if (current == null) { List<Track> all = tracks; if (!all.isEmpty()) play(shuffle ? all.get(RND.nextInt(all.size())) : all.getFirst()); return; }
        NowPlaying.tell("TOGGLE");
        NowPlaying.turned();
    }

    /** Ends the music and lets the panel show other players again. */
    public static void stop() { current = null; waiting = false; played.clear(); NowPlaying.tell("STOP"); }

    public static void next() { step(1, true); }

    public static void back() {
        if (NowPlaying.time() > 4) { seek(0); return; }
        if (shuffle && !played.isEmpty()) {
            Track t = played.removeLast();
            if (tracks.contains(t)) { current = null; play(t); return; }
        }
        step(-1, true);
    }

    private static void step(int way, boolean asked) {
        List<Track> all = tracks;
        if (all.isEmpty()) { stop(); return; }
        int i = all.indexOf(current);
        if (shuffle && way > 0 && all.size() > 1) {
            // not one of those heard a moment ago
            List<Track> fresh = new ArrayList<>(all);
            fresh.remove(current);
            for (int k = played.size() - 1, n = 0; k >= 0 && n < all.size() / 2 && fresh.size() > 1; k--, n++) fresh.remove(played.get(k));
            play(fresh.get(RND.nextInt(fresh.size())));
            return;
        }
        if (!asked && i == all.size() - 1 && repeat == Repeat.OFF) { stop(); return; }
        play(all.get(Math.floorMod(i + way, all.size())));
    }

    public static void seek(double to) {
        if (current == null) return;
        NowPlaying.tell(String.format(Locale.ROOT, "SEEK %.2f", Math.max(0, to)));
        NowPlaying.moved(Math.max(0, to));
    }

    public static void setVolume(int v) { volume = Math.max(0, Math.min(100, v)); }
    /** After the slider has been let go. */
    public static void keep() { save(); }
    public static void setShuffle(boolean on) { shuffle = on; played.clear(); save(); }
    public static void nextRepeat() { repeat = Repeat.values()[(repeat.ordinal() + 1) % 3]; save(); }

    // ------------------------------------------------------------------ news from the helper, on its own thread

    static void ended() {
        MinecraftClient.getInstance().execute(() -> {
            failures = 0;
            if (current == null) return;
            if (repeat == Repeat.ONE) { startAt = 0; waiting = true; } else step(1, false);
        });
    }

    static void failed() {
        MinecraftClient.getInstance().execute(() -> {
            if (current == null) return;
            say(Lang.t("Nie da się odtworzyć: ", "Can't play: ") + current.title);
            if (++failures >= Math.min(5, tracks.size())) { failures = 0; stop(); } else step(1, false);
        });
    }

    /** The helper is gone; the song goes on in a new one. */
    static void lost(double at) {
        sentVolume = -1;
        told = source == Source.FILES;
        if (current != null) { startAt = at; waiting = true; }
    }

    static byte[] cover() { Track t = current; return t == null ? null : Tags.read(t.file, true).cover; }

    /** Made-up songs for the showcase. */
    public static void demo(List<Track> list, int which) { tracks = list; current = list.get(which); seen = "demo"; }
}
