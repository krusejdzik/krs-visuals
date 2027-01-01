package pl.krs.visuals.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.SmallResponse;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Song texts with the time of every line: with the time of every word where {@link WordTimes} has it, from YouTube Music, then from the free database lrclib.net. Only the title and artist are sent there. */
public final class Lyrics {
    /** words: seconds from the start of the line to each word and to the end of the last one; null when nobody has measured them. */
    public record Line(double time, String text, double[] words) {
        public Line(double time, String text) { this(time, text, null); }
    }

    private static final String API = "https://lrclib.net/api/search?";
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-teksty");
    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)]");
    private static final Pattern EXTRAS = Pattern.compile("(?i)\\s*[(\\[][^)\\]]*\\b(official|oficjalny|video|audio|lyrics?|tekst|teledysk|visualizer|hd|4k|feat\\.?|ft\\.?|prod\\.?|remaster(ed)?)\\b[^)\\]]*[)\\]]");
    /** How far the length of the found recording may be off; a different version would be out of step. */
    static final double SAME = 4;
    private static final Map<NowPlaying.Song, List<Line>> FOUND = new LinkedHashMap<>();
    private static NowPlaying.Song asking;
    private static long retry;
    private static int failures;
    private static HttpClient http;

    private Lyrics() {}

    /** The same, only when they were found before; nothing is looked up. */
    public static synchronized List<Line> known(NowPlaying.Song s) { return s == null ? null : FOUND.get(s); }

    /** Lines of the current song; null while they are being looked up, empty when there are none. */
    public static synchronized List<Line> of(NowPlaying.Song s) {
        if (s == null) return null;
        List<Line> known = FOUND.get(s);
        if (known != null) return known;
        // a moment to wait: the length arrives a little later than the title
        if (!s.equals(asking)) { asking = s; failures = 0; retry = System.nanoTime() + 900_000_000L; }
        if (retry == 0 || System.nanoTime() < retry) return null;
        retry = 0;
        double len = NowPlaying.length();
        Thread t = new Thread(() -> ask(s, len), "krs-lyrics");
        t.setDaemon(true);
        t.start();
        return null;
    }

    private static void ask(NowPlaying.Song s, double len) {
        List<Line> lines;
        try {
            lines = find(s, len);
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS lyrics: {}", e.toString());
            lines = null;
        }
        synchronized (Lyrics.class) {
            if (lines == null && ++failures < 3) { if (s.equals(asking)) retry = System.nanoTime() + 10_000_000_000L; return; }
            put(s, lines == null ? List.of() : lines);
        }
    }

    private static void put(NowPlaying.Song s, List<Line> lines) {
        if (FOUND.size() > 60) FOUND.remove(FOUND.keySet().iterator().next());
        FOUND.put(s, lines);
    }

    /** The player's own text: a .lrc file whose name has the title and the artist in it. */
    private static List<Line> own(String title, String artist) {
        try {
            Files.createDirectories(DIR);
            for (Path dir : List.of(Player.DIR, DIR)) if (Files.isDirectory(dir)) try (var files = Files.list(dir)) {
                for (Path p : (Iterable<Path>) files::iterator) {
                    String name = " " + fold(p.getFileName().toString()) + " ";
                    if (!name.endsWith(" lrc ") || !name.contains(" " + fold(title) + " ")) continue;
                    boolean by = fold(artist).isEmpty();
                    for (String one : artist.split(JOIN)) by |= !fold(one).isEmpty() && name.contains(" " + fold(one) + " ");
                    if (by) return parse(Bounded.text(p, 2 << 20));
                }
            }
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS lyrics: {}", e.toString());
        }
        return List.of();
    }

    private static List<Line> find(NowPlaying.Song s, double len) throws Exception {
        String title = EXTRAS.matcher(s.title()).replaceAll("").strip();
        String artist = s.artist().replaceAll("(?i)( - topic|vevo)$", "").strip();
        List<Line> mine = own(title, artist);
        if (!mine.isEmpty()) return mine;
        // ordinary videos are called "artist - title"
        String[] parts = title.split("\\s+[-–—|]\\s+", 2);
        String name = parts.length == 2 ? parts[1] : title, by = parts.length == 2 ? parts[0] + ", " + artist : artist;
        YtMusic.Found yt = new YtMusic.Found(List.of(), List.of());
        Exception trouble = null;
        try {
            yt = YtMusic.find(http(), name, parts.length == 2 ? parts[0] : artist, len);
        } catch (Exception e) {
            trouble = e;
            KrsVisuals.LOGGER.warn("KRS lyrics: {}", e.toString());
        }
        try {
            List<Line> exact = WordTimes.find(http(), name, (parts.length == 2 ? parts[0] : artist).split(JOIN)[0], len);
            if (!exact.isEmpty() && WordTimes.alike(exact, yt.timed().isEmpty() ? yt.plain() : yt.timed().stream().map(Line::text).toList())) return exact;
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS lyrics: {}", e.toString());
        }
        if (!yt.timed().isEmpty()) return yt.timed();
        JsonArray same = new JsonArray();
        for (String q : List.of("track_name=" + enc(name) + "&artist_name=" + enc(by.split(JOIN)[0]), "q=" + enc(name))) {
            for (JsonElement e : get(q)) {
                JsonObject o = e.getAsJsonObject();
                if (sameSong(name, by, text(o, "trackName"), text(o, "artistName"))) same.add(o);
            }
            List<Line> l = best(same, len);
            if (!l.isEmpty()) return l;
        }
        if (trouble != null) throw trouble; // worth another try later
        return spread(yt.plain(), len);
    }

    /** Text without times: shared out over the song by the length of the lines. Only roughly in step. */
    private static List<Line> spread(List<String> rows, double len) {
        if (rows.isEmpty() || len < 30) return List.of();
        double from = Math.min(12, len * 0.07), room = len * 0.94 - from, total = 0, at = from;
        for (String r : rows) total += r.length() + 12;
        List<Line> out = new ArrayList<>();
        for (String r : rows) { out.add(new Line(at, r)); at += room * (r.length() + 12) / total; }
        return List.copyOf(out);
    }

    /** The title must agree, apart from additions, and at least one of the artists. */
    static boolean sameSong(String title, String artist, String theirTitle, String theirArtist) {
        String a = " " + fold(title) + " ", b = " " + fold(EXTRAS.matcher(theirTitle).replaceAll("")) + " ";
        if (a.isBlank() || b.isBlank() || !a.contains(b) && !b.contains(a)) return false;
        String theirs = " " + fold(theirArtist) + " " + fold(theirTitle) + " ";
        for (String one : artist.split(JOIN)) if (!fold(one).isEmpty() && theirs.contains(" " + fold(one) + " ")) return true;
        return fold(artist).isEmpty();
    }

    static String clean(String s) { return s.replaceAll("[♪♫♬]", "").replaceAll("\\s+", " ").strip(); }

    private static synchronized HttpClient http() {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        return http;
    }

    private static final String JOIN = "(?i)\\s*[,;/]\\s*|\\s+(?:&|x|i|and|oraz|feat\\.?|ft\\.?|z|with|vs\\.?)\\s+";

    private static String text(JsonObject o, String key) { return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : ""; }

    /** Small letters without accents and signs. */
    static String fold(String s) {
        return java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT).replace('ł', 'l'), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    private static List<Line> best(JsonArray list, double len) {
        List<JsonObject> fit = new ArrayList<>();
        for (JsonElement e : list) {
            JsonObject o = e.getAsJsonObject();
            if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) continue;
            if (len <= 0 || off(o, len) <= SAME) fit.add(o);
        }
        if (len > 0) fit.sort(Comparator.comparingDouble(o -> off(o, len)));
        for (JsonObject o : fit) {
            List<Line> l = parse(o.get("syncedLyrics").getAsString());
            if (l.size() > 2) return l;
        }
        return List.of();
    }

    private static double off(JsonObject o, double len) { return o.has("duration") && !o.get("duration").isJsonNull() ? Math.abs(o.get("duration").getAsDouble() - len) : 1e9; }

    private static JsonArray get(String query) throws Exception {
        HttpRequest r = HttpRequest.newBuilder(URI.create(API + query)).timeout(Duration.ofSeconds(15)).header("User-Agent", "minecraft-lyrics/1.0").GET().build();
        HttpResponse<byte[]> a = SmallResponse.get(http(), r, 2 << 20);
        if (a.statusCode() == 404) return new JsonArray();
        if (a.statusCode() != 200) throw new java.io.IOException("lrclib.net: " + a.statusCode());
        return Bounded.json(new String(a.body(), StandardCharsets.UTF_8)).getAsJsonArray();
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** Reads the LRC format; a line may have several times. */
    public static List<Line> parse(String lrc) {
        List<Line> out = new ArrayList<>();
        for (String row : lrc.split("\\R")) {
            Matcher m = STAMP.matcher(row);
            List<Double> at = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                at.add(Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2).replace(':', '.')));
                end = m.end();
                while (end < row.length() && row.charAt(end) == ' ') end++;
            }
            if (at.isEmpty()) continue;
            String text = row.substring(end).replaceAll("<\\d+:\\d+(\\.\\d+)?>", ""); text = clean(text);
            for (double t : at) out.add(new Line(t, text));
        }
        out.sort(Comparator.comparingDouble(Line::time));
        return List.copyOf(out);
    }

    public static synchronized void demo(NowPlaying.Song s, String lrc) { FOUND.put(s, parse(lrc)); }
}
