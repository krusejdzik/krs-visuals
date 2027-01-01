package pl.krs.visuals.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.SmallResponse;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The lyrics YouTube Music itself shows under a song, without an account. These are the requests its own page makes, not a documented
 * interface, so they may stop working one day; {@link Lyrics} then goes on to the next source.
 */
final class YtMusic {
    /** Lines with their times, or only the text when nobody has timed the song. */
    record Found(List<Lyrics.Line> timed, List<String> plain) {}

    private static final String API = "https://music.youtube.com/youtubei/v1/";
    private static final String PAGE = "\"WEB_REMIX\",\"clientVersion\":\"1.20250101.01.00\"", PHONE = "\"ANDROID_MUSIC\",\"clientVersion\":\"7.21.50\"";
    private static final String ONLY_SONGS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D";
    private static final Pattern LENGTH = Pattern.compile("(?:(\\d+):)?(\\d+):(\\d\\d)$");

    private YtMusic() {}

    /** len is the length of the song in seconds, 0 when unknown. */
    static Found find(HttpClient http, String title, String artist, double len) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("query", (artist + " " + title).strip());
        body.addProperty("params", ONLY_SONGS);
        List<String> plain = List.of();
        int tried = 0;
        for (JsonElement e : all(call(http, "search", body, PAGE), "musicResponsiveListItemRenderer")) {
            JsonObject item = e.getAsJsonObject();
            JsonArray cols = item.getAsJsonArray("flexColumns");
            if (cols == null || cols.size() < 2) continue;
            String name = runs(cols.get(0)), about = runs(cols.get(1));
            if (!Lyrics.sameSong(title, artist, name, about.split(" • ")[0])) continue;
            Matcher m = LENGTH.matcher(about);
            if (len > 0 && m.find()) {
                int s = (m.group(1) == null ? 0 : Integer.parseInt(m.group(1)) * 3600) + Integer.parseInt(m.group(2)) * 60 + Integer.parseInt(m.group(3));
                if (Math.abs(s - len) > Lyrics.SAME) continue;
            }
            List<JsonElement> video = all(item, "videoId");
            if (video.isEmpty()) continue;
            if (++tried > 3) break;
            Found f = lyrics(http, video.get(0).getAsString());
            if (f.timed.size() > 2) return f;
            if (plain.isEmpty()) plain = f.plain;
        }
        return new Found(List.of(), plain);
    }

    private static Found lyrics(HttpClient http, String video) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("videoId", video);
        body.addProperty("isAudioOnly", true);
        String page = null;
        for (JsonElement b : all(call(http, "next", body, PAGE), "browseId")) if (b.getAsString().startsWith("MPLY")) { page = b.getAsString(); break; }
        if (page == null) return new Found(List.of(), List.of());
        body = new JsonObject();
        body.addProperty("browseId", page);
        JsonElement answer = call(http, "browse", body, PHONE); // only the phone version gets the times
        List<Lyrics.Line> timed = new ArrayList<>();
        for (JsonElement data : all(answer, "timedLyricsData")) {
            double until = 0;
            for (JsonElement e : data.getAsJsonArray()) {
                JsonObject line = e.getAsJsonObject(), cue = line.getAsJsonObject("cueRange");
                if (cue == null || !line.has("lyricLine")) continue;
                double from = cue.get("startTimeMilliseconds").getAsLong() / 1000.0;
                if (until > 0 && from - until > 0.8) timed.add(new Lyrics.Line(until + 0.3, "")); // silence between two lines
                timed.add(new Lyrics.Line(from, Lyrics.clean(line.get("lyricLine").getAsString())));
                until = cue.has("endTimeMilliseconds") ? cue.get("endTimeMilliseconds").getAsLong() / 1000.0 : 0;
            }
            if (until > 0) timed.add(new Lyrics.Line(until + 0.3, ""));
            break;
        }
        List<String> plain = new ArrayList<>();
        if (timed.isEmpty()) {
            for (JsonElement shelf : all(call(http, "browse", body, PAGE), "musicDescriptionShelfRenderer"))
                for (String row : runs(shelf.getAsJsonObject().get("description")).split("\\R")) if (!Lyrics.clean(row).isEmpty()) plain.add(Lyrics.clean(row));
        }
        return new Found(List.copyOf(timed), List.copyOf(plain));
    }

    private static JsonElement call(HttpClient http, String what, JsonObject body, String client) throws Exception {
        body.add("context", Bounded.json("{\"client\":{\"clientName\":" + client + ",\"hl\":\"pl\",\"gl\":\"PL\"}}"));
        HttpRequest r = HttpRequest.newBuilder(URI.create(API + what + "?prettyPrint=false")).timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json").header("User-Agent", "Mozilla/5.0").header("Origin", "https://music.youtube.com")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build();
        HttpResponse<byte[]> a = SmallResponse.get(http, r, 4 << 20);
        if (a.statusCode() != 200) throw new java.io.IOException("music.youtube.com: " + a.statusCode());
        return Bounded.json(new String(a.body(), StandardCharsets.UTF_8));
    }

    /** The texts of all "runs" inside, joined. */
    private static String runs(JsonElement e) {
        StringBuilder b = new StringBuilder();
        for (JsonElement list : all(e, "runs")) for (JsonElement r : list.getAsJsonArray()) if (r.getAsJsonObject().has("text")) b.append(r.getAsJsonObject().get("text").getAsString());
        return b.toString();
    }

    private static List<JsonElement> all(JsonElement e, String key) {
        List<JsonElement> out = new ArrayList<>();
        walk(e, key, out::add);
        return out;
    }

    private static void walk(JsonElement e, String key, Consumer<JsonElement> to) {
        if (e == null) return;
        if (e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) walk(x, key, to);
        else if (e.isJsonObject()) for (var x : e.getAsJsonObject().entrySet()) {
            if (x.getKey().equals(key)) to.accept(x.getValue());
            walk(x.getValue(), key, to);
        }
    }
}
