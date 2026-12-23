package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrosshairStyleTest {
    @Test
    void codeGivesTheSameCrosshairBack() {
        for (var n : CrosshairStyle.READY) assertEquals(n.style(), CrosshairStyle.fromCode(n.style().code()), n.name());
    }

    @Test
    void badCodesAreRefused() {
        for (String s : List.of("", "KRS-C1-", "KRS-C1-!!!", "hello", "KRS-C1-" + "A".repeat(3000))) assertNull(CrosshairStyle.fromCode(s), s);
        assertNull(CrosshairStyle.fromCode(null));
    }
}
