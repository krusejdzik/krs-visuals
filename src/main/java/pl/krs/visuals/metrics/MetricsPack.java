package pl.krs.visuals.metrics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.bridge.MetricsBridge;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.ModuleManager;

/** Client service outside the toggle/binding/preset catalog. All state belongs to this game process. */
public enum MetricsPack implements MetricsBridge {
    INSTANCE;

    private final MetricsSession session = new MetricsSession(SharingNotice.CURRENT, MetricsUpload::send);

    @Override public void open() {
        String release = KrsVisuals.VERSION + (Bridges.WATER.pack().isEmpty() ? "-classic" : "");
        MinecraftClient.getInstance().setScreen(new MetricsScreen(new SettingsScreen(), session, release));
    }

    @Override public void frame(long now) {
        FrameWindow window = session.window();
        if (window == null) return;
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || mc.currentScreen != null || mc.getOverlay() != null
                || mc.isPaused() || !mc.isWindowFocused() || ModuleManager.onStage()) {
            window.pause();
            return;
        }
        if (window.needsContext(now)) {
            boolean limited = mc.options.getEnableVsync().getValue() || mc.options.getMaxFps().getValue() < GameOptions.MAX_FPS_LIMIT;
            int tier = switch (window.group) {
                case THREADS -> Sample.Group.threads(Runtime.getRuntime().availableProcessors());
                case PIXELS -> Sample.Group.pixels(mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
                case VIEW -> Sample.Group.view(mc.options.getViewDistance().getValue());
                case WATER -> Bridges.WATER.enabled() ? 1 : 0;
            };
            window.context(now, limited, tier);
        }
        session.frame(now);
    }

    @Override public void leaveWorld() {
        if (session.window() != null) session.window().reset();
    }

    @Override public void disable() { session.disable(); }
}
