package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Small, quiet toasts in the bottom-right corner when an effect is switched on or off.
 * Registered lazily from {@link pl.krs.visuals.hud.Hud}; never shown while the settings screen is open.
 */
public final class Notifications {
    private static final long DURATION_MS = 2200L;
    private static final long IN_MS = 180L;
    private static final long OUT_MS = 220L;
    private static final int MAX_TOASTS = 3;
    private static final float HEIGHT = 24f;
    private static final float GAP = 6f;
    private static final float MARGIN = 12f;

    private static final List<Toast> TOASTS = new ArrayList<>();
    // An idle HUD must not take the queue lock or query two clocks every frame.
    private static volatile boolean showing;
    private static boolean initialized;
    private static long lastFrameNs = System.nanoTime();

    private Notifications() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        ModuleManager.addToggleListener(Notifications::onToggle);
    }

    private static void onToggle(Module module) {
        if (module == null || System.getProperty("krs.showcase") != null) return;
        // Toggling inside the settings screen is already visible there; don't queue toasts for later.
        if (MinecraftClient.getInstance().currentScreen instanceof SettingsScreen) return;
        long now = System.currentTimeMillis();
        synchronized (TOASTS) {
            for (Toast t : TOASTS) {
                if (t.module == module && (now - t.createdAt) < DURATION_MS - OUT_MS) {
                    t.enabled = module.isEnabled();
                    t.createdAt = now;
                    return;
                }
            }
            TOASTS.add(new Toast(module, module.isEnabled(), now));
            while (TOASTS.size() > MAX_TOASTS) TOASTS.remove(0);
            showing = true;
        }
    }

    public static void render(DrawContext ctx) {
        if (!showing) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.textRenderer == null) return;

        long nowNs = System.nanoTime();
        float dt = Math.min(0.05f, (nowNs - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = nowNs;

        long now = System.currentTimeMillis();
        List<Toast> snapshot;
        synchronized (TOASTS) {
            Iterator<Toast> it = TOASTS.iterator();
            while (it.hasNext()) {
                if (now - it.next().createdAt >= DURATION_MS) it.remove();
            }
            if (TOASTS.isEmpty()) { showing = false; return; }
            snapshot = new ArrayList<>(TOASTS);
        }

        Gfx g = new Gfx(ctx, mc.textRenderer);
        float screenW = ctx.getScaledWindowWidth();
        float screenH = ctx.getScaledWindowHeight();
        int accent = Ui.accent();
        g.begin();
        for (int idx = 0; idx < snapshot.size(); idx++) {
            Toast t = snapshot.get(idx);
            int stackIndex = snapshot.size() - 1 - idx; // newest at the bottom
            float targetY = screenH - MARGIN - HEIGHT - stackIndex * (HEIGHT + GAP);
            if (!t.yInit) {
                t.y = targetY + 6f;
                t.yInit = true;
            } else {
                t.y = Ui.approach(t.y, targetY, 16f, dt);
            }

            long age = now - t.createdAt;
            float in = Ui.easeOut(Math.min(1f, age / (float) IN_MS));
            float out = age > DURATION_MS - OUT_MS ? Ui.easeOut((DURATION_MS - age) / (float) OUT_MS) : 1f;
            float a = Math.min(in, out);
            if (a <= 0.01f) continue;
            g.setAlpha(a);

            String title = t.module.getTitle();
            String state = " " + (t.enabled ? UiText.ENABLED : UiText.DISABLED);
            float titleW = g.textWidth(title, Gfx.Weight.MEDIUM, 1f);
            float stateW = g.textWidth(state, Gfx.Weight.MEDIUM, 1f);
            float w = 12f + 6f + 8f + titleW + stateW + 12f;
            float x = screenW - MARGIN - w + (1f - a) * 10f;
            float y = t.y;
            float hair = g.hair();

            g.rrectBorder(x, y, w, HEIGHT, 8f, 0xFF202125, Ui.BORDER_STRONG, hair);
            g.disc(x + 12f + 3f, y + HEIGHT / 2f, 3f, t.enabled ? accent : Ui.TEXT3);
            float tx = x + 12f + 6f + 8f;
            g.textMid(title, tx, y + HEIGHT / 2f, Gfx.Weight.MEDIUM, 1f, Ui.TEXT);
            g.textMid(state, tx + titleW, y + HEIGHT / 2f, Gfx.Weight.MEDIUM, 1f, Ui.TEXT2);
        }
        g.end();
    }

    private static final class Toast {
        final Module module;
        boolean enabled;
        long createdAt;
        float y;
        boolean yInit;

        Toast(Module module, boolean enabled, long createdAt) {
            this.module = module;
            this.enabled = enabled;
            this.createdAt = createdAt;
        }
    }
}
