package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The pictures of the shine are laid side by side, so their edges must meet. */
class EnchantGlintTest {
    @Test
    void patternsRepeatWithoutASeam() {
        for (double a = 0; a < 6.2; a += 0.1) {
            assertEquals(EnchantGlint.silk(0, a), EnchantGlint.silk(Math.PI * 2, a), 1e-9);
            assertEquals(EnchantGlint.silk(a, 0), EnchantGlint.silk(a, Math.PI * 2), 1e-9);
        }
        for (double a = 0; a < 128; a += 1) {
            assertEquals(EnchantGlint.stars(0, a), EnchantGlint.stars(128, a), 1e-9);
            assertEquals(EnchantGlint.stars(a, 0), EnchantGlint.stars(a, 128), 1e-9);
        }
    }
}
