package pl.krs.visuals.music;

import com.google.gson.JsonObject;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.SmallResponse;

import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Lyrics with the time of every single word, from the open service behind the Better Lyrics browser extension. Without a key it answers
 * only for songs somebody has asked about before, so it is an improvement when it works and nothing more.
 */
final class WordTimes {
    private static final String API = "https://lyrics-api.boidu.dev/getLyrics?";

    private WordTimes() {}

    /** Empty when the song is not known there or is timed only by lines. */
    static List<Lyrics.Line> find(HttpClient http, String title, String artist, double len) throws Exception {
        String q = "s=" + URLEncoder.encode(title, StandardCharsets.UTF_8) + "&a=" + URLEncoder.encode(artist, StandardCharsets.UTF_8) + (len > 0 ? "&d=" + Math.round(len) : "");
        HttpRequest r = HttpRequest.newBuilder(URI.create(API + q)).timeout(Duration.ofSeconds(8)).header("User-Agent", "Mozilla/5.0").GET().build();
        HttpResponse<byte[]> a = SmallResponse.get(http, r, 2 << 20);
        if (a.statusCode() != 200) return List.of();
        JsonObject o = Bounded.json(new String(a.body(), StandardCharsets.UTF_8)).getAsJsonObject();
        return o.has("ttml") && o.get("ttml").isJsonPrimitive() ? read(o.get("ttml").getAsString(), len) : List.of();
    }

    /** The TTML format: a p for each line, a span for each word or a part of it. */
    static List<Lyrics.Line> read(String ttml, double len) throws Exception {
        var f = DocumentBuilderFactory.newInstance();
        f.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
        f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        f.setAttribute("jdk.xml.maxElementDepth", "64");
        f.setXIncludeAware(false);
        f.setExpandEntityReferences(false);
        Element root = f.newDocumentBuilder().parse(new org.xml.sax.InputSource(new StringReader(ttml))).getDocumentElement();
        Element body = (Element) root.getElementsByTagName("body").item(0);
        if (body == null || len > 0 && !body.getAttribute("dur").isEmpty() && seconds(body.getAttribute("dur")) > len + Lyrics.SAME) return List.of();
        List<Lyrics.Line> out = new ArrayList<>();
        var rows = body.getElementsByTagName("p");
        double until = 0;
        int timed = 0;
        for (int i = 0; i < rows.getLength(); i++) {
            Element p = (Element) rows.item(i);
            List<String> words = new ArrayList<>();
            List<Double> at = new ArrayList<>();
            double end = p.hasAttribute("end") ? seconds(p.getAttribute("end")) : 0;
            boolean open = false; // the last word goes on in the next span
            for (Node n = p.getFirstChild(); n != null; n = n.getNextSibling()) {
                if (n.getNodeType() == Node.TEXT_NODE) { if (!n.getTextContent().isEmpty() && n.getTextContent().isBlank()) open = false; continue; }
                if (!(n instanceof Element e) || !e.hasAttribute("begin") || e.getAttribute("ttm:role").equals("x-bg")) continue;
                String raw = e.getTextContent(), text = Lyrics.clean(raw);
                if (text.isEmpty()) { open = false; continue; }
                if (raw.startsWith(" ")) open = false;
                String[] parts = text.split(" ");
                double from = seconds(e.getAttribute("begin")), to = e.hasAttribute("end") ? seconds(e.getAttribute("end")) : from;
                for (int k = 0; k < parts.length; k++) {
                    if (open && k == 0) words.set(words.size() - 1, words.getLast() + parts[0]);
                    else { words.add(parts[k]); at.add(from + (to - from) * k / parts.length); }
                }
                end = Math.max(end, to);
                open = !raw.endsWith(" ");
            }
            if (words.isEmpty()) continue;
            double start = at.getFirst();
            if (until > 0 && start - until > 0.8) out.add(new Lyrics.Line(until + 0.3, ""));
            double[] beats = new double[words.size() + 1];
            for (int k = 0; k < words.size(); k++) beats[k] = Math.max(k == 0 ? 0 : beats[k - 1], at.get(k) - start);
            beats[words.size()] = Math.max(beats[words.size() - 1] + 0.1, end - start);
            out.add(new Lyrics.Line(start, String.join(" ", words), beats));
            until = end;
            timed++;
        }
        if (until > 0) out.add(new Lyrics.Line(until + 0.3, ""));
        out.sort(java.util.Comparator.comparingDouble(Lyrics.Line::time));
        return timed > 2 ? List.copyOf(out) : List.of();
    }

    /** "12.3", "1:02.3" or "1:00:02.3" */
    private static double seconds(String s) {
        double v = 0;
        for (String part : s.replace("s", "").split(":")) v = v * 60 + Double.parseDouble(part);
        return v;
    }

    /** Whether two texts are of the same song, by the words they share. */
    static boolean alike(List<Lyrics.Line> a, List<String> b) {
        Set<String> x = words(a.stream().map(Lyrics.Line::text).toList()), y = words(b);
        if (y.size() < 5) return true;
        int both = 0;
        for (String w : x) if (y.contains(w)) both++;
        return both > 0.5 * Math.min(x.size(), y.size());
    }

    private static Set<String> words(List<String> rows) {
        Set<String> out = new HashSet<>();
        for (String r : rows) for (String w : Lyrics.fold(r).split(" ")) if (!w.isEmpty()) out.add(w);
        return out;
    }
}
