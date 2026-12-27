package pl.krs.visuals.util;

import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Poppins (SIL OFL), used by the settings screen and the on-screen panels instead of the pixel font. */
public final class Fonts {
    private static final Style MEDIUM = style("medium"), SEMIBOLD = style("semibold");

    private Fonts() {}

    private static Style style(String id) {
        return Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("krsvisuals", id)));
    }

    /** The same words are drawn in every frame, and a text that is kept also remembers the order of its letters. */
    private static final Map<String, Text> MEDIUMS = new ConcurrentHashMap<>(), SEMIBOLDS = new ConcurrentHashMap<>();
    private static final int MOST = 2000;

    public static Text medium(String s) { return kept(MEDIUMS, s, MEDIUM); }
    public static Text semibold(String s) { return kept(SEMIBOLDS, s, SEMIBOLD); }

    private static Text kept(Map<String, Text> all, String s, Style style) {
        Text t = all.get(s);
        if (t != null) return t;
        if (all.size() >= MOST) all.clear();
        all.put(s, t = Text.literal(s).setStyle(style));
        return t;
    }
}
