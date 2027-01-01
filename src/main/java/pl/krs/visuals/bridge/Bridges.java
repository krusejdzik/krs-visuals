package pl.krs.visuals.bridge;

import pl.krs.visuals.effect.EffectsPack;
import pl.krs.visuals.metrics.MetricsPack;
import pl.krs.visuals.music.MusicPack;
import pl.krs.visuals.screen.ScreenPack;
import pl.krs.visuals.style.StylePack;
import pl.krs.visuals.water.WaterPack;
import pl.krs.visuals.world.WorldPack;

/** Static wiring of trusted, compiled-in implementations. No class names or paths from config. */
public final class Bridges {
    public static final EffectsBridge EFFECTS = EffectsPack.INSTANCE;
    public static final MetricsBridge METRICS = MetricsPack.INSTANCE;
    public static final MusicBridge MUSIC = MusicPack.INSTANCE;
    public static final ScreenBridge SCREEN = ScreenPack.INSTANCE;
    public static final WorldBridge WORLD = WorldPack.INSTANCE;
    public static final StyleBridge STYLE = StylePack.INSTANCE;
    public static final StyleBridge.Client PREFERENCES = StylePack.INSTANCE;
    public static final WaterBridge WATER = WaterPack.INSTANCE;

    private Bridges() {}
}
