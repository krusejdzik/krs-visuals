package pl.krs.visuals.bridge;

import pl.krs.visuals.render.ScreenPass;

/** Events from the effects module. Neither event changes player input. */
public interface ScreenBridge {
    void hit(boolean critical);
    void cameraCut();

    interface Menu {
        double speed();
        int detail();
        int sky();
    }

    Menu menu();
    boolean shifts();
    boolean masksNick();
    boolean motionBlur();
    void drawMotionBlur(ScreenPass.View view);
}
