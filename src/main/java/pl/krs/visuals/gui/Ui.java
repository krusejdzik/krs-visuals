package pl.krs.visuals.gui;

import pl.krs.visuals.effect.Theme;
import pl.krs.visuals.util.ColorUtil;

/** Shared palette and small colour helpers. Neutral solid surfaces, one accent taken from the theme. */
final class Ui {
    private Ui() {}

    // surfaces
    static final int SIDE = 0xFF121316;
    static final int WIN = 0xFF18191C;
    static final int CARD = 0xFF222328;
    static final int CARD_HOVER = 0xFF292A30;
    static final int FIELD = 0xFF2C2D33;
    static final int FIELD_HOVER = 0xFF36373E;
    static final int FIELD_DEEP = 0xFF1B1C20;
    static final int RAISED = 0xFF4A4B54;
    static final int SEG_ON = 0xFF3B3C45;
    static final int TRACK = 0xFF40414A;
    static final int POPUP = 0xFF2A2B31;
    static final int NAV_SELECTED = 0xFF25262B;
    static final int NAV_HOVER = 0xFF1B1C20;
    // lines
    static final int BORDER = 0xFF2D2E34;
    static final int BORDER_STRONG = 0xFF3D3E46;
    static final int SEP = 0xFF2E2F35;
    // text
    static final int TEXT = 0xFFF3F4F6;
    static final int TEXT2 = 0xFFA9ABB4;
    static final int TEXT3 = 0xFF7F818B;
    static final int KNOB_OFF = 0xFFC8CAD1;
    static final int WHITE = 0xFFFFFFFF;

    /** Opaque accent from the theme. */
    static int accent() {
        return ColorUtil.withAlpha(Theme.primary(), 255);
    }

    /** White or near-black, whichever reads better on top of {@code c}. */
    static int onAccent(int c) {
        double lum = 0.299 * ColorUtil.red(c) + 0.587 * ColorUtil.green(c) + 0.114 * ColorUtil.blue(c);
        return lum > 175 ? 0xFF16171A : WHITE;
    }

    static int mix(int a, int b, float t) {
        return ColorUtil.lerp(a, b, t);
    }

    /** Multiplies the alpha channel. */
    static int fade(int c, float m) {
        m = Math.max(0f, Math.min(1f, m));
        return ColorUtil.withAlpha(c, Math.round(ColorUtil.alpha(c) * m));
    }

    static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float easeOut(float t) {
        t = clamp01(t);
        float i = 1f - t;
        return 1f - i * i * i;
    }

    static float easeInOut(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    /** Exponential approach, frame-rate independent. */
    static float approach(float cur, float target, float speed, float dt) {
        if (Math.abs(target - cur) < 0.002f) return target;
        return cur + (target - cur) * (1f - (float) Math.exp(-speed * Math.max(0f, dt)));
    }
}
