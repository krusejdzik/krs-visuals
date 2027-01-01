package pl.krs.visuals.screen;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.zip.DeflaterOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class CrosshairStyleTest {
    @Test
    void codeGivesTheSameCrosshairBack() {
        for (var n : CrosshairStyle.READY) assertEquals(n.style(), CrosshairStyle.fromCode(n.style().code()), n.name());
    }

    @Test
    void expandedCodesMustFitAndUseFiniteNumbers() throws Exception {
        var json = CrosshairStyle.READY.getFirst().style().toJson();
        var out = new ByteArrayOutputStream();
        try (var z = new DeflaterOutputStream(out)) {
            z.write((json.toString() + " ".repeat(5000)).getBytes(StandardCharsets.UTF_8));
        }
        assertNull(CrosshairStyle.fromCode("KRS-C1-" + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())));
        json.addProperty("gap", "Infinity");
        assertNull(CrosshairStyle.fromJson(json));
    }

    @Test
    void badCodesAreRefused() {
        for (String s : List.of("", "KRS-C1-", "KRS-C1-!!!", "hello", "KRS-C1-" + "A".repeat(3000))) assertNull(CrosshairStyle.fromCode(s), s);
        assertNull(CrosshairStyle.fromCode(null));
    }
}
