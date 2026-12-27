package pl.krs.visuals.util;

import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

import java.util.Arrays;

/** Finds a name in a text and puts another one in its place, whatever the size of its letters. Works on what is about to be drawn, the text itself stays. */
public final class Cover {
    /** Shorter names are too often a part of ordinary words, so these are only replaced where they stand alone. */
    private static final int SHORT = 3;

    private final int[] name, instead;

    public Cover(String name, String instead) {
        this.name = name.codePoints().map(Cover::plain).toArray();
        this.instead = instead.codePoints().toArray();
    }

    private static int plain(int c) { return Character.toLowerCase(Character.toUpperCase(c)); }
    private static boolean word(int c) { return c == '_' || Character.isLetterOrDigit(c); }

    /** Where the name begins at or after from, -1 when it is not there. */
    private int find(int[] in, int n, int from) {
        int len = name.length;
        if (len == 0) return -1;
        next:
        for (int i = from; i + len <= n; i++) {
            for (int k = 0; k < len; k++) if (plain(in[i + k]) != name[k]) continue next;
            if (len <= SHORT && (i > 0 && word(in[i - 1]) || i + len < n && word(in[i + len]))) continue;
            return i;
        }
        return -1;
    }

    public String text(String s) {
        if (s == null || s.length() < name.length) return s;
        int[] in = s.codePoints().toArray();
        int at = find(in, in.length, 0);
        if (at < 0) return s;
        StringBuilder b = new StringBuilder(s.length() + 16);
        int from = 0;
        for (; at >= 0; at = find(in, in.length, from)) {
            b.append(new String(in, from, at - from)).append(new String(instead, 0, instead.length));
            from = at + name.length;
        }
        return b.append(new String(in, from, in.length - from)).toString();
    }

    /** One text read letter by letter; kept, so that a picture full of texts makes no garbage. */
    private static final class Letters implements CharacterVisitor {
        int[] code = new int[256];
        Style[] style = new Style[256];
        int n;
        @Override public boolean accept(int index, Style s, int c) {
            if (n == code.length) { code = Arrays.copyOf(code, n * 2); style = Arrays.copyOf(style, n * 2); }
            code[n] = c;
            style[n++] = s;
            return true;
        }
    }
    private static final ThreadLocal<Letters> LETTERS = ThreadLocal.withInitial(Letters::new);

    /** The new name takes the look of the first letter of the old one. */
    public OrderedText text(OrderedText t) {
        if (t == null) return null;
        Letters l = LETTERS.get();
        l.n = 0;
        t.accept(l);
        int at = find(l.code, l.n, 0);
        if (at < 0) return t;
        Letters out = new Letters();
        int from = 0;
        for (; at >= 0; at = find(l.code, l.n, from)) {
            for (int i = from; i < at; i++) out.accept(i, l.style[i], l.code[i]);
            for (int c : instead) out.accept(0, l.style[at], c);
            from = at + name.length;
        }
        for (int i = from; i < l.n; i++) out.accept(i, l.style[i], l.code[i]);
        return to -> {
            for (int i = 0; i < out.n; i++) if (!to.accept(i, out.style[i], out.code[i])) return false;
            return true;
        };
    }
}
