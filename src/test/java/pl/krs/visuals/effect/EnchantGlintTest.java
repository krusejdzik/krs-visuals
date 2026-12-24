package pl.krs.visuals.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The pictures of the shine are laid side by side, so their edges must meet. */
class EnchantGlintTest {
    /** The short way to a pixel gives the same as the long one through the colour. */
    @Test
    void coloursStay() {
        for (int t : new int[]{0, 0xFFFFFF, 0x22D3EE, 0x8B5CF6, 0x010203}) for (int b = 0; b < 256; b++) {
            int argb = 0xFF000000 | (t >> 16 & 255) * b / 255 << 16 | (t >> 8 & 255) * b / 255 << 8 | (t & 255) * b / 255;
            assertEquals(net.minecraft.util.math.ColorHelper.toAbgr(argb), EnchantGlint.tint(t, b));
        }
    }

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
