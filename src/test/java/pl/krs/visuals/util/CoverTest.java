package pl.krs.visuals.util;

import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class CoverTest {
    private final Cover c = new Cover("Mkbs_1", "NickProtect");

    @Test
    void theNickIsReplacedWhateverItsLetters() {
        assertEquals("<NickProtect> hej", c.text("<Mkbs_1> hej"));
        assertEquals("NickProtect i NickProtect", c.text("mkbs_1 i MKBS_1"));
        assertEquals("NickProtectowi", c.text("mkbs_1owi"));
    }

    @Test
    void otherTextsStayTheSameObject() {
        String s = "ktoś inny: cześć";
        assertSame(s, c.text(s));
        OrderedText t = OrderedText.styledForwardsVisitedString(s, Style.EMPTY);
        assertSame(t, c.text(t));
    }

    @Test
    void aShortNickIsNotLookedForInsideWords() {
        Cover kot = new Cover("Kot", "X");
        assertEquals("X je kotlet, X!", kot.text("kot je kotlet, Kot!"));
    }

    @Test
    void aNickInTwoColoursIsFoundToo() {
        Style red = Style.EMPTY.withColor(0xFF0000), blue = Style.EMPTY.withColor(0x0000FF);
        OrderedText t = OrderedText.concat(OrderedText.styledForwardsVisitedString("a Mkb", red), OrderedText.styledForwardsVisitedString("s_1 b", blue));
        StringBuilder text = new StringBuilder();
        StringBuilder colours = new StringBuilder();
        c.text(t).accept((i, s, p) -> { text.appendCodePoint(p); colours.append(s.equals(red) ? 'r' : 'b'); return true; });
        assertEquals("a NickProtect b", text.toString());
        assertEquals("r".repeat(13) + "bb", colours.toString());
    }
}
