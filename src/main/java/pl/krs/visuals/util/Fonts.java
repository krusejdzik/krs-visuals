package pl.krs.visuals.util;

import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Poppins (SIL OFL), used by the settings screen and the on-screen panels instead of the pixel font. */
public final class Fonts {
    private static final Style MEDIUM = style("medium"), SEMIBOLD = style("semibold");

    private Fonts() {}

    private static Style style(String id) {
        return Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("krsvisuals", id)));
    }

    public static MutableText medium(String s) { return Text.literal(s).setStyle(MEDIUM); }
    public static MutableText semibold(String s) { return Text.literal(s).setStyle(SEMIBOLD); }
}
