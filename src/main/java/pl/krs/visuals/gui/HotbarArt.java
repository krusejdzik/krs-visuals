package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.gui.Gfx.Weight;

/** What lies under the items of the bar. The bar is 182 x 22, a slot every 20, as in the game, so hearts and food keep their places. */
public final class HotbarArt {
    /** Colour at a place along the bar, 0-1. */
    public interface Tone { int at(float offset); }

    private HotbarArt() {}

    private static Gfx gfx(DrawContext ctx) { return new Gfx(ctx, MinecraftClient.getInstance().textRenderer); }
    private static int dark(int rgb, float opacity) { return rgb & 0xFFFFFF | Math.round(255 * Math.clamp(opacity, 0, 1)) << 24; }

    /** at is the chosen slot, between two of them while it glides; off is the side of the second hand's item, 0 without one. */
    public static void under(DrawContext ctx, String look, float at, float opacity, int off, Tone tone) {
        Gfx g = gfx(ctx);
        g.begin();
        float x = 1 + at * 20, offX = off < 0 ? -28 : 190;
        int a = tone.at(0), here = tone.at(x / 182 * 0.35f);
        float hair = Math.max(0.5f, g.hair());
        switch (look) {
            case "Islands" -> {
                // all the tiles first, then all their edges: two shapes instead of nearly two hundred
                g.gather();
                for (int i = 0; i < 9; i++) g.rrect(1.5f + i * 20, 1.5f, 19, 19, 5, dark(0x14151A, opacity));
                if (off != 0) g.rrect(offX + 0.5f, 1.5f, 19, 19, 5, dark(0x14151A, opacity));
                for (int i = 0; i < 9; i++) g.outline(1.5f + i * 20, 1.5f, 19, 19, 5, hair, 0x24FFFFFF, 0x24FFFFFF);
                if (off != 0) g.outline(offX + 0.5f, 1.5f, 19, 19, 5, hair, 0x24FFFFFF, 0x24FFFFFF);
                g.release();
                g.glow(x + 10, 13, 17, 14, Ui.fade(here, 0.42f));
                g.rrect(x + 0.5f, 1.5f, 19, 19, 5, Ui.fade(here, 0.34f));
                g.outline(x + 0.5f, 1.5f, 19, 19, 5, 1, here, here);
            }
            case "Neon" -> {
                g.rrect(0.5f, 1, 181, 20, 6, dark(0x0A0A10, opacity + 0.08f));
                // light along the edge: a wide soft one and a thin bright one, flowing through the colours of the theme
                rim(g, -0.5f, 0, 183, 22, 7, 2, tone, 0.28f);
                rim(g, 0.5f, 1, 181, 20, 6, 1, tone, 1);
                if (off != 0) {
                    g.rrect(offX, 1, 20, 20, 6, dark(0x0A0A10, opacity + 0.08f));
                    g.outline(offX, 1, 20, 20, 6, 1, a, a);
                }
                g.glow(x + 10, 11, 16, 14, Ui.fade(here, 0.55f));
                g.rrect(x + 2, 3, 16, 16, 4, Ui.fade(here, 0.26f));
            }
            case "Minimal" -> {
                g.glow(91, 16, 120, 16, dark(0x000000, opacity * 0.55f));
                g.glow(x + 10, 20, 13, 7, Ui.fade(here, 0.55f));
                g.rrect(x + 4, 20, 12, 1.5f, 0.75f, here);
            }
            case "Pixel" -> {
                // the shape of the game's own bar, in one calm tone and with the colour of the theme
                g.gather();
                pixels(g, 0, 0, 182, opacity);
                for (int i = 1; i < 9; i++) g.rect(i * 20, 2, 1, 18, dark(0x000000, 0.35f * opacity));
                if (off != 0) pixels(g, offX - 1, 0, 22, opacity);
                float sx = Math.round(x - 1);
                g.rect(sx, 0, 22, 22, Ui.fade(here, 0.30f));
                g.rect(sx, -1, 22, 1, here); // the corners stay open, as pixels like it
                g.rect(sx, 21, 22, 1, here);
                g.rect(sx - 1, 0, 1, 21, here);
                g.rect(sx + 22, 0, 1, 21, here);
                g.rect(sx, 0, 22, 1, 0x40FFFFFF);
                g.release();
            }
            default -> {
                g.rrect(0.5f, 1, 181, 20, 6.5f, dark(0x14151A, opacity));
                g.rrectC(0.5f, 1, 181, 8, 6.5f, Gfx.TL | Gfx.TR, dark(0xFFFFFF, 0.05f * opacity));
                g.outline(0.5f, 1, 181, 20, 6.5f, hair, 0x38FFFFFF, 0x18FFFFFF);
                if (off != 0) {
                    g.rrect(offX, 1, 20, 20, 6.5f, dark(0x14151A, opacity));
                    g.outline(offX, 1, 20, 20, 6.5f, hair, 0x38FFFFFF, 0x18FFFFFF);
                }
                g.rrect(x + 1.5f, 2.5f, 17, 17, 5, Ui.fade(here, 0.42f));
                g.outline(x + 1.5f, 2.5f, 17, 17, 5, hair, Ui.fade(Ui.mix(here, Ui.WHITE, 0.45f), 0.95f), here);
            }
        }
        g.end();
    }

    private static void pixels(Gfx g, float x, float y, float w, float opacity) {
        int edge = dark(0x08080B, opacity + 0.15f);
        g.rect(x + 1, y, w - 2, 1, edge);
        g.rect(x + 1, y + 21, w - 2, 1, edge);
        g.rect(x, y + 1, 1, 20, edge);
        g.rect(x + w - 1, y + 1, 1, 20, edge);
        g.rect(x + 1, y + 1, w - 2, 20, dark(0x202128, opacity));
        g.rect(x + 1, y + 1, w - 2, 1, dark(0xFFFFFF, 0.14f * opacity));
        g.rect(x + 1, y + 20, w - 2, 1, dark(0x000000, 0.30f * opacity));
    }

    /** An outline whose colour changes along the bar. */
    private static void rim(Gfx g, float x, float y, float w, float h, float r, float t, Tone tone, float k) {
        int n = 16;
        float len = (w - 2 * r) / n;
        g.gather();
        for (int i = 0; i < n; i++) {
            int c = Ui.fade(tone.at((i + 0.5f) / n * 0.5f), k);
            g.rectSpan(x + r + i * len, x + r + (i + 1) * len, y, t, c);
            g.rectSpan(x + r + i * len, x + r + (i + 1) * len, y + h - t, t, c);
        }
        g.ends(x, y, w, h, r, t, Ui.fade(tone.at(0), k), Ui.fade(tone.at(0.5f), k));
        g.release();
    }

    public static void numbers(DrawContext ctx, int chosen) {
        ctx.createNewRootLayer();
        Gfx g = gfx(ctx);
        g.begin();
        for (int i = 0; i < 9; i++) g.textMid(String.valueOf(i + 1), 3.2f + i * 20, 5.2f, Weight.SEMIBOLD, 0.6f, i == chosen ? 0xFFFFFFFF : 0x90FFFFFF);
        g.end();
    }

    /** How far the next blow has loaded, a thin column beside the bar. */
    public static void charge(DrawContext ctx, float x, float full, int color) {
        Gfx g = gfx(ctx);
        g.begin();
        g.rrect(x, 3, 4, 16, 2, 0xB014151A);
        float h = Math.max(4, 16 * full);
        g.rrect(x, 19 - h, 4, h, 2, color);
        g.end();
    }
}
