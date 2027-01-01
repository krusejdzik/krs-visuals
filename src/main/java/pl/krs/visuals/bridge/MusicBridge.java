package pl.krs.visuals.bridge;

import net.minecraft.client.gui.DrawContext;

/** Existing local signals only. The dance cannot start a lyric search or read playback files. */
public interface MusicBridge {
    record Cue(int position, String word) {}

    Cue cueAfter(int previous);
    boolean popChoreography();
    void cameraCut();
    void extraPanel(DrawContext context, float tickDelta);

    /** Additive visual responses, zero when the pulse effect is off. */
    double sky();
    double skySpeed();
    double aura();
    double wings();
    double pet();

    /** Only an active listener requests audio analysis. Reading signals never starts it. */
    void want();
    double energy();
    double beat();
    double period();
    double kick();
    double lively();
    double feel();
    int drops();
    int notes();
    boolean sounds();
    double club();
    double snare();
    double tune();
    double note(int side);
}
