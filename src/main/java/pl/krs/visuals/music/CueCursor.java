package pl.krs.visuals.music;

import pl.krs.visuals.bridge.MusicBridge;

import java.util.List;

/** A read-only cursor over already available captions. Remember only the current row on the client thread. */
final class CueCursor {
    private Lyrics.Line current;
    private String[] words;

    void clear() {
        current = null;
        words = null;
    }

    MusicBridge.Cue read(List<Lyrics.Line> lines, double time, int previous) {
        if (lines == null || lines.isEmpty() || !Double.isFinite(time)) {
            clear();
            return null;
        }
        int lo = 0, hi = lines.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).time() <= time) lo = mid + 1;
            else hi = mid;
        }
        if (lo == 0) return null;
        int row = lo - 1;
        Lyrics.Line line = lines.get(row);
        if (line != current) {
            current = line;
            words = line.text().isBlank() ? null : line.text().trim().split("\\s+");
        }
        if (words == null) return null;
        double elapsed = time - line.time();
        double span = lo < lines.size() ? Math.min(lines.get(lo).time() - line.time(), 6) : 4;
        int word = -1;
        for (int i = 0; i < words.length; i++) {
            // WordTimes stores offsets from the row, not absolute timestamps.
            double from = line.words() != null && i < line.words().length ? line.words()[i] : span * 0.85 * i / words.length;
            if (from <= elapsed) word = i;
        }
        int id = row * 1000 + word;
        return word < 0 || id == previous ? null : new MusicBridge.Cue(id, words[word]);
    }
}
