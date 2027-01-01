package pl.krs.visuals.metrics;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PrivacyTextTest {
    @Test void bothEditionsIncludeTheReviewedPoliciesWithoutNetworkAccess() throws IOException {
        for (boolean pl : new boolean[]{true, false}) {
            String name = pl ? "PRIVACY.md" : "PRIVACY.en.md";
            try (var in = PrivacyText.class.getResourceAsStream(name)) {
                assertNotNull(in);
                assertArrayEquals(Files.readAllBytes(Path.of(name)), in.readAllBytes());
            }
            String text = PrivacyText.read(pl);
            assertTrue(text.startsWith(pl ? "Polityka prywatności KRS Visuals" : "KRS Visuals privacy policy"));
            assertTrue(text.contains(pl ? "Wyłącz i usuń" : "Stop and clear"));
            assertTrue(text.contains(pl ? "Jedna losowo dobrana cecha — " : "One random group — "));
            assertTrue(text.contains(pl ? "art. 399" : "Article 399"));
            assertTrue(text.contains("Simple Voice Chat"));
            assertFalse(text.contains("**") || text.contains("](") || text.contains("| ---") || text.contains("https://"));
        }
    }
}
