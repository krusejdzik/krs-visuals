package pl.krs.visuals.music;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * When each syllable of a line is sung. Most sources tell only when a line starts; then its time is shared out by syllables,
 * with room for breaths at commas, at a pace learned from the whole song.
 */
public final class Timing {
    /** A line, or a block of a few words of it; beats are the seconds from its start to each of its words. exact: somebody has measured the words. */
    public record Part(Lyrics.Line line, double[] beats, List<Word> words, boolean exact) {}

    /** One word cut into what is heard as separate hits; hits are the seconds from the start of the block. A spelled word is cut into letters. */
    public record Word(String text, List<String> pieces, double[] hits, double at, double end, boolean spelled) {}

    private Timing() {}

    /** How much of the time of the line a word takes: its syllables, a little for its beginning, and a breath after a comma. */
    private static double weight(String word, Syllables.Tongue in, boolean shouted, boolean last) {
        double w = voiced(word, in, shouted) + 0.2;
        if (last) return w;
        if (word.matches(".*[.!?…]+[\"”)]*$") && !Syllables.spelled(word, shouted)) return w + 1.2;
        return word.matches(".*[,;:–-][\"”)]*$") ? w + 0.7 : w;
    }

    private static double voiced(String word, Syllables.Tongue in, boolean shouted) {
        if (Syllables.spelled(word, shouted)) return Syllables.letters(word).size() * 1.15;
        double sum = 0;
        for (String p : Syllables.split(word, in)) sum += Syllables.weight(p);
        return sum;
    }

    private static double until(List<Lyrics.Line> all, int i) { return i + 1 < all.size() ? all.get(i + 1).time() : all.get(i).time() + 8; }

    /** The usual pace of the song in weights a second, from the lines that fill their time. */
    private static double pace(List<Lyrics.Line> all, Syllables.Tongue in) {
        List<Double> rates = new ArrayList<>();
        for (int i = 0; i + 1 < all.size(); i++) {
            double lasts = until(all, i) - all.get(i).time();
            if (!all.get(i).text().isEmpty() && lasts > 0.4) rates.add(total(all.get(i).text().split(" "), in, shouted(all.get(i).text())) / lasts);
        }
        if (rates.size() < 4) return 5;
        rates.sort(null);
        return Math.max(1.5, Math.min(14, rates.get((int) (rates.size() * 0.6))));
    }

    private static boolean shouted(String line) { return Syllables.capitals(line) && line.length() > 6; }

    private static double total(String[] words, Syllables.Tongue in, boolean shouted) {
        double sum = 0;
        for (int i = 0; i < words.length; i++) sum += weight(words[i], in, shouted, i == words.length - 1);
        return sum;
    }

    /** With blocks, a line is cut into one to four words at a time, at commas where it can be. */
    public static List<Part> split(List<Lyrics.Line> all, boolean blocks) {
        Syllables.Tongue in = Syllables.tongue(all);
        double pace = pace(all, in);
        List<Part> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Lyrics.Line line = all.get(i);
            if (line.text().isEmpty()) { out.add(new Part(line, new double[0], List.of(), false)); continue; }
            String[] words = line.text().split(" ");
            boolean shouted = shouted(line.text());
            double lasts = until(all, i) - line.time(), total = total(words, in, shouted);
            // a line with a long rest after it is sung at the pace of the song, not stretched over the rest
            double second = Math.min(lasts * 0.96, total / (pace * 0.8)) / total;
            double[] at = new double[words.length + 1];
            for (int w = 0; w < words.length; w++) at[w + 1] = at[w] + weight(words[w], in, shouted, w == words.length - 1) * second;
            boolean exact = line.words() != null && line.words().length == at.length;
            if (exact) at = line.words();
            if (!blocks) { out.add(new Part(line, Arrays.copyOf(at, words.length), List.of(), exact)); continue; }
            blocks(out, line, sung(words, at, in, shouted, exact, second, 1.6 / pace), exact);
        }
        return out;
    }

    /** Cuts the words of a line into pieces with times; a row of single letters becomes one spelled word. */
    private static List<Word> sung(String[] words, double[] at, Syllables.Tongue in, boolean shouted, boolean exact, double second, double slow) {
        List<Word> out = new ArrayList<>();
        for (int w = 0; w < words.length; w++) {
            int to = run(words, w);
            if (to > w) {
                List<String> letters = new ArrayList<>();
                for (int k = w; k <= to; k++) letters.add(Syllables.core(words[k]));
                out.add(new Word(String.join("", letters), letters, Arrays.copyOfRange(at, w, to + 1), at[w], at[to + 1], true));
                w = to;
                continue;
            }
            boolean spelled = Syllables.spelled(words[w], shouted);
            List<String> pieces = spelled ? Syllables.letters(words[w]) : Syllables.split(words[w], in);
            double all = 0, t = at[w];
            for (String p : pieces) all += spelled ? 1.15 : Syllables.weight(p);
            // a long note is held on the last syllable, the ones before it keep the pace of the song
            double unit = exact ? Math.min((at[w + 1] - at[w]) * 0.95 / all, slow) : second;
            double[] hits = new double[pieces.size()];
            for (int k = 0; k < hits.length; k++) {
                hits[k] = t + (spelled ? 0 : Math.min(0.06, Math.min(unit * 0.3, 0.018 * Syllables.lead(pieces.get(k)))));
                t += (spelled ? 1.15 : Syllables.weight(pieces.get(k))) * unit;
            }
            out.add(new Word(spelled ? String.join("", pieces) : words[w], pieces, hits, at[w], at[w + 1], spelled));
        }
        return out;
    }

    /** The last of the single letters that begin here, or the word itself: "M A T A", "C K", but not "i w". */
    private static int run(String[] words, int from) {
        int to = from;
        boolean capitals = true, odd = false;
        for (int k = from; k < words.length; k++) {
            String c = Syllables.core(words[k]);
            if (c.length() != 1 || !Character.isLetter(c.charAt(0)) || k > from && Character.isUpperCase(c.charAt(0)) != capitals) break;
            if (k == from) capitals = Character.isUpperCase(c.charAt(0));
            odd |= "AIOUWZ".indexOf(Character.toUpperCase(c.charAt(0))) < 0;
            to = k;
        }
        return odd && (to - from >= 2 || to - from == 1 && capitals) ? to : from;
    }

    private static void blocks(List<Part> out, Lyrics.Line line, List<Word> words, boolean exact) {
        for (int from = 0, w = 0; w < words.size(); w++) {
            int count = w - from + 1, letters = count - 1;
            for (int k = from; k <= w; k++) letters += words.get(k).text().length();
            Word first = words.get(from), here = words.get(w);
            double time = here.end - first.at, rest = words.getLast().end - here.end;
            boolean pause = here.text.matches(".*[,.!?;:…]$");
            boolean full = count == 4 || letters >= 15 || time > 0.9 || pause && time > 0.35;
            // letters spelled out get a block of their own
            boolean other = w + 1 < words.size() && words.get(w + 1).spelled != here.spelled && (here.spelled ? here.pieces.size() : words.get(w + 1).pieces.size()) > 2;
            // "pa, pa, pa, pa" stays together
            if (w + 1 < words.size() && count < 4 && Syllables.core(here.text).equalsIgnoreCase(Syllables.core(words.get(w + 1).text))) full = false;
            // nothing too short to be read is left for the end
            if (w < words.size() - 1 && !(full && (rest > 0.3 || count == 4) || other)) continue;
            List<Word> block = new ArrayList<>();
            double[] beats = new double[count];
            StringBuilder text = new StringBuilder();
            for (int k = from; k <= w; k++) {
                Word x = words.get(k);
                beats[k - from] = x.at - first.at;
                block.add(new Word(x.text, x.pieces, Arrays.stream(x.hits).map(h -> h - first.at).toArray(), x.at - first.at, x.end - first.at, x.spelled));
                text.append(k > from ? " " : "").append(x.text);
            }
            out.add(new Part(new Lyrics.Line(line.time() + first.at, text.toString()), beats, List.copyOf(block), exact));
            from = w + 1;
        }
    }
}
