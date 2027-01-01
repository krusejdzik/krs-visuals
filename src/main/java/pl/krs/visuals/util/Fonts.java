package pl.krs.visuals.util;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import pl.krs.visuals.bridge.Bridges;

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

    private static final Reference2IntOpenHashMap<Text> WIDTHS = new Reference2IntOpenHashMap<>();
    private static TextRenderer measuredBy;

    /** Render thread only. The keys are immutable labels returned by medium and semibold. */
    public static int labelWidth(TextRenderer renderer, Text label) {
        // Live mode can change the text in the renderer itself, even when the label stays the same.
        if (Bridges.SCREEN.masksNick()) return renderer.getWidth(label);
        if (measuredBy != renderer) {
            clearWidths();
            measuredBy = renderer;
        }
        int width = WIDTHS.getOrDefault(label, -1);
        if (width >= 0) return width;
        width = renderer.getWidth(label);
        if (WIDTHS.size() >= MOST) WIDTHS.clear();
        WIDTHS.put(label, width);
        return width;
    }

    public static void clearWidths() {
        WIDTHS.clear();
        measuredBy = null;
    }

    private static Text kept(Map<String, Text> all, String s, Style style) {
        Text t = all.get(s);
        if (t != null) return t;
        if (all.size() >= MOST) all.clear();
        all.put(s, t = Text.literal(s).setStyle(style));
        return t;
    }
}
