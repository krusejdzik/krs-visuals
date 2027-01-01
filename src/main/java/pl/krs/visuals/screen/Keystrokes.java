package pl.krs.visuals.screen;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

/**
 * HUD widget showing the keys you are currently holding: WASD, space and (optionally) the
 * mouse buttons. Only reads KeyBinding.isPressed(); it never counts clicks or changes input.
 */
public class Keystrokes extends HudWidget {
    private static final int KEY = 18;
    private static final int GAP = 3;
    private static final int SPACE_H = 14;
    private static final int RADIUS = 4;
    private static final int BASE_W = 3 * KEY + 2 * GAP;
    private static final int MOUSE_W = (BASE_W - GAP) / 2;

    private static final int KW = 0, KA = 1, KS = 2, KD = 3, K_SPACE = 4, K_LMB = 5, K_RMB = 6;
    private static final int KEYS = 7;

    private static final int IDLE_BG = 0xB8181A1F;
    private static final int IDLE_TEXT = 0xFFE2E8F0;
    private static final int PRESSED_TEXT = 0xFFFFFFFF;

    private final ModeSetting position = add(new ModeSetting("Position", "Bottom left",
            "Top left", "Top right", "Bottom left", "Bottom right"));
    private final BoolSetting mouse = add(new BoolSetting("Mouse buttons", true));

    private final float[] anim = new float[KEYS];
    private long lastNs;

    public Keystrokes() {
        super("Keystrokes", "Movement and mouse keys you are holding.");
    }

    /** On-screen height in pixels including the Scale setting (used for stacking next to InfoPanel). */
    public int widgetHeight() {
        return Math.round(baseHeight() * scale.getFloat());
    }

    private int baseHeight() {
        int h = 2 * (KEY + GAP) + SPACE_H;
        if (mouse.isOn()) h += GAP + KEY;
        return h;
    }

    /** True while the keys sit in the given corner, so the info panel can stack next to them. */
    public boolean inCorner(String corner) { return isEnabled() && place.get() == null && position.is(corner); }

    @Override
    protected int[] measure() { return new int[]{BASE_W, baseHeight()}; }

    @Override
    protected int[] home(int sw, int sh, int w, int h) {
        String p = position.get();
        return new int[]{p.contains("right") ? sw - MARGIN - w : MARGIN, p.contains("Bottom") ? sh - MARGIN - h : MARGIN};
    }

    @Override
    protected void draw(DrawContext context, int w, int h) {
        TextRenderer tr = mc.textRenderer;

        long now = System.nanoTime();
        float dt = lastNs == 0L ? 0f : Math.min(0.1f, (now - lastNs) / 1_000_000_000f);
        lastNs = now;

        // one place per key, for its light and its label alike
        KeyBinding[] keys = new KeyBinding[KEYS];
        keys[KW] = mc.options.forwardKey;
        keys[KA] = mc.options.leftKey;
        keys[KS] = mc.options.backKey;
        keys[KD] = mc.options.rightKey;
        keys[K_SPACE] = mc.options.jumpKey;
        keys[K_LMB] = mc.options.attackKey;
        keys[K_RMB] = mc.options.useKey;
        for (int i = 0; i < KEYS; i++) {
            boolean tracked = i < K_LMB || mouse.isOn();
            anim[i] = HudDraw.approach(anim[i], tracked && keys[i].isPressed() ? 1f : 0f, 16f, dt);
        }

        int row2 = KEY + GAP;
        int row3 = row2 + KEY + GAP;
        drawTile(context, tr, KEY + GAP, 0, KEY, KEY, keys, KW);
        drawTile(context, tr, 0, row2, KEY, KEY, keys, KA);
        drawTile(context, tr, KEY + GAP, row2, KEY, KEY, keys, KS);
        drawTile(context, tr, 2 * (KEY + GAP), row2, KEY, KEY, keys, KD);
        drawTile(context, tr, 0, row3, BASE_W, SPACE_H, keys, K_SPACE);
        if (mouse.isOn()) {
            int row4 = row3 + SPACE_H + GAP;
            drawTile(context, tr, 0, row4, MOUSE_W, KEY, keys, K_LMB);
            drawTile(context, tr, MOUSE_W + GAP, row4, BASE_W - MOUSE_W - GAP, KEY, keys, K_RMB);
        }
    }

    private void drawTile(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, KeyBinding[] keys, int key) {
        String text = label(keys[key]);
        float t = anim[key];
        int accent = Bridges.STYLE.primary();
        int bg = ColorUtil.lerp(IDLE_BG, ColorUtil.withAlpha(accent, 180), t);
        HudDraw.tile(ctx, x, y, w, h, RADIUS, bg);
        if (text == null || text.isEmpty()) return;
        var label = Fonts.medium(text);
        int tw = tr.getWidth(label);
        if (tw > w - 4) return;
        int col = ColorUtil.lerp(IDLE_TEXT, PRESSED_TEXT, t);
        ctx.drawText(tr, label, x + (w - tw) / 2, y + (h - tr.fontHeight) / 2 + 1, col, false);
    }

    /** Bound label of a key: short Polish mouse labels, otherwise the game's localized key name. */
    private static String label(KeyBinding key) {
        if (key == null || key.isUnbound()) return "?";
        String tk = key.getBoundKeyTranslationKey();
        if (tk.startsWith("key.mouse.")) {
            if (tk.endsWith("left")) return Lang.t("LPM", "LMB");
            if (tk.endsWith("right")) return Lang.t("PPM", "RMB");
            if (tk.endsWith("middle")) return Lang.t("ŚPM", "MMB");
        }
        if (tk.equals("key.keyboard.space")) return Lang.t("Spacja", "Space");
        String s = key.getBoundKeyLocalizedText().getString();
        return s.isEmpty() ? "?" : s;
    }
}
