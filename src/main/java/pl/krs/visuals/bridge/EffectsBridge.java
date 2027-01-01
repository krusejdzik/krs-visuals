package pl.krs.visuals.bridge;

import pl.krs.visuals.render.ScreenPass;

/** The camera view needed by the HUD and spatial subtitles. */
public interface EffectsBridge {
    boolean inventoryFigure();
    boolean hidesHotbar();
    double halfFov(double normal);
    double dancerLift();

    boolean liveEdit();
    void drawEdit(ScreenPass.View view);
    boolean onlineSkins();
    void stopSharing();
}
