package pl.krs.visuals.music;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Cuts words into the pieces one hears as separate hits: syllables, or single letters when a word is spelled out ("CK", "M-A-T-A"). */
public final class Syllables {
    public enum Tongue { POLISH, ENGLISH, OTHER }

    private static final String VOWELS = "aąeęioóuyäöüéèêëáàâíîúùû";
    private static final String POLISH = "ąćęłńśźż", ABRUPT = "pbtdkgcqćx";
    /** Letters that are one sound. */
    private static final Set<String> PAIRS_PL = Set.of("ch", "cz", "sz", "rz", "dz", "dź", "dż"), PAIRS = Set.of("ch", "sh", "th", "ph", "wh", "ck", "ng", "gh");
    /** Written in capitals for emphasis, or sounds without a vowel; nobody spells these. */
    private static final Set<String> WHOLE = Set.of("nie", "tak", "ja", "ty", "my", "wy", "on", "ona", "oni", "to", "ten", "ta", "te", "co", "jak", "już", "no", "ej", "hej", "za", "na", "do", "od", "ku", "we", "ze", "se", "bo", "by", "ale", "czy", "a", "i", "o", "u",
            "yes", "the", "you", "me", "he", "she", "it", "is", "am", "are", "go", "oh", "ah", "uh", "ay", "hey", "yo", "ya", "in", "an", "and", "or", "at", "up", "so", "all", "who", "why", "how", "now", "not", "out", "off", "get", "got", "let", "for", "but", "can", "man", "bad", "big", "new", "one", "two", "day", "way", "say",
            "hm", "hmm", "mm", "mhm", "sh", "shh", "pst", "psst", "brr", "grr", "pff", "skr", "skrt", "tss", "mr", "mrs", "ms", "dr", "st", "nd", "rd", "th", "vs", "ft", "w", "z", "ł", "bzz", "trr", "cii", "ciś");

    private Syllables() {}

    public static Tongue tongue(List<Lyrics.Line> all) {
        int polish = 0, english = 0;
        for (Lyrics.Line l : all) {
            String s = " " + l.text().toLowerCase(java.util.Locale.ROOT) + " ";
            for (int i = 0; i < s.length(); i++) if (POLISH.indexOf(s.charAt(i)) >= 0) polish++;
            for (String w : new String[]{" the ", " you ", " and ", " my ", " i'm ", " is "}) if (s.contains(w)) english++;
        }
        return polish > 2 && polish >= english ? Tongue.POLISH : english > 2 ? Tongue.ENGLISH : polish > 0 ? Tongue.POLISH : Tongue.OTHER;
    }

    private static boolean vowel(char c) { return VOWELS.indexOf(c) >= 0; }

    static String core(String word) { return word.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$", ""); }

    static boolean capitals(String s) { return s.equals(s.toUpperCase(java.util.Locale.ROOT)) && !s.equals(s.toLowerCase(java.util.Locale.ROOT)); }

    /** shouted: the whole line is in capitals, so they mean nothing. */
    static boolean spelled(String word, boolean shouted) {
        String s = core(word);
        if (s.matches("\\p{L}([.\\-–]\\p{L}){1,11}")) return s.chars().filter(Character::isLetter).map(Character::toLowerCase).distinct().count() > 1;
        if (!s.matches("\\p{L}{2,5}") || WHOLE.contains(s.toLowerCase(java.util.Locale.ROOT))) return false;
        String low = s.toLowerCase(java.util.Locale.ROOT);
        if (low.chars().distinct().count() == 1) return false;
        boolean vowels = low.chars().anyMatch(c -> vowel((char) c));
        // "NATO" is read as a word, "USA" and "CU" letter by letter
        return vowels ? !shouted && capitals(s) && s.length() <= 3 : capitals(s) || s.length() <= 3;
    }

    static List<String> letters(String word) {
        List<String> out = new ArrayList<>();
        for (char c : word.toCharArray()) if (Character.isLetterOrDigit(c)) out.add(String.valueOf(c));
        return out;
    }

    /** The syllables of a word, with its signs left where they are. */
    static List<String> split(String word, Tongue in) {
        List<String> out = new ArrayList<>();
        int from = 0;
        for (int cut : cuts(word.toLowerCase(java.util.Locale.ROOT), in)) { out.add(word.substring(from, cut)); from = cut; }
        out.add(word.substring(from));
        return out;
    }

    private static List<Integer> cuts(String w, Tongue in) {
        // the middles of the syllables, as {start, end}
        List<int[]> mid = new ArrayList<>();
        int n = w.length(), end = n;
        while (end > 0 && !Character.isLetterOrDigit(w.charAt(end - 1))) end--;
        for (int i = 0; i < n; i++) {
            char c = w.charAt(i);
            if (Character.isDigit(c)) { mid.add(new int[]{i, i + 1}); continue; }
            if (!vowel(c)) continue;
            char next = i + 1 < n ? w.charAt(i + 1) : ' ', prev = i > 0 ? w.charAt(i - 1) : ' ';
            if (in == Tongue.POLISH) {
                // "i" before a vowel only softens
                if (c == 'i' && vowel(next) && next != 'i' && Character.isLetter(prev)) continue;
                boolean one = (c == 'a' || c == 'e') && next == 'u' && !(w.startsWith("nau") || w.startsWith("zau"));
                mid.add(new int[]{i, one ? i + 2 : i + 1});
                if (one) i++;
                continue;
            }
            if (c == 'u' && prev == 'q') continue;
            int j = i + 1;
            while (j < n && vowel(w.charAt(j))) j++;
            if (in == Tongue.ENGLISH && !mid.isEmpty() && j == i + 1 && c == 'e' && !vowel(prev)) {
                String rest = w.substring(j, Math.max(j, end)), soft = w.substring(Math.max(0, i - 2), i);
                boolean le = prev == 'l' && i > 1 && !vowel(w.charAt(i - 2));
                if (rest.isEmpty() && !le) continue;
                if (rest.equals("d") && prev != 't' && prev != 'd') continue;
                if (rest.equals("s") && !le && "sxzgc".indexOf(prev) < 0 && !soft.equals("ch") && !soft.equals("sh")) continue;
            }
            mid.add(new int[]{i, j});
            i = j - 1;
        }
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k + 1 < mid.size(); k++) {
            int a = mid.get(k)[1], b = mid.get(k + 1)[0], cut = -1;
            for (int i = a; i < b; i++) if (!Character.isLetterOrDigit(w.charAt(i)) && w.charAt(i) != '\'' && w.charAt(i) != '’') cut = i + 1;
            if (cut < 0) {
                List<Integer> sounds = new ArrayList<>(); // where each consonant begins
                for (int i = a; i < b; i++) {
                    sounds.add(i);
                    if (i + 1 < b && (in == Tongue.POLISH ? PAIRS_PL : PAIRS).contains(w.substring(i, i + 2))) i++;
                    // the softening "i" belongs to the consonant before it
                    while (i + 1 < b && w.charAt(i + 1) == 'i') i++;
                }
                int m = sounds.size();
                if (m == 0) cut = b;
                else if (m == 1) cut = sounds.getFirst();
                else {
                    char last = w.charAt(sounds.get(m - 1)), one = w.charAt(sounds.get(m - 2));
                    boolean together = "lrłwj".indexOf(last) >= 0 && "pbtdkgcfhsśzw".indexOf(one) >= 0 && one != last || "sśz".indexOf(one) >= 0 && "tpkcć".indexOf(last) >= 0;
                    cut = sounds.get(together ? m - 2 : m - 1);
                }
            }
            if (cut > 0 && cut < n) out.add(cut);
        }
        return out;
    }

    /** How many consonants stand before the vowel: the beat of a syllable is heard at its vowel. */
    static int lead(String piece) {
        int n = 0;
        for (char c : piece.toLowerCase(java.util.Locale.ROOT).toCharArray()) { if (vowel(c)) return n; if (Character.isLetter(c)) n++; }
        return 1;
    }

    /** How long a syllable is, about 1; many consonants make it longer. */
    static double weight(String piece) {
        int vowels = 0, rest = 0;
        for (char c : piece.toLowerCase(java.util.Locale.ROOT).toCharArray()) if (Character.isDigit(c)) return 1.8; else if (vowel(c)) vowels++; else if (Character.isLetter(c)) rest++;
        return 1 + 0.11 * Math.min(4, Math.max(0, rest - 1)) + 0.05 * Math.min(2, Math.max(0, vowels - 1));
    }

    /** Begins with a burst (p, t, k...) and not softly (s, m, l...). */
    public static boolean abrupt(String piece) {
        for (char c : piece.toLowerCase(java.util.Locale.ROOT).toCharArray()) if (Character.isLetterOrDigit(c)) return ABRUPT.indexOf(c) >= 0 || Character.isDigit(c);
        return false;
    }
}
