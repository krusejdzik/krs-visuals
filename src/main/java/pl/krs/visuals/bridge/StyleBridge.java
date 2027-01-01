package pl.krs.visuals.bridge;

import com.google.gson.JsonElement;

/** Read-only look and quality for features. Safe to read before the client has a world. */
public interface StyleBridge {
    boolean light();
    int primary();
    int secondary();
    int still();
    int accent(float offset);
    default int accent() { return accent(0); }

    /** A detached copy for sharing one effect without exporting local preferences. */
    JsonElement asColour();

    /** Client hooks kept separate from the feature API. */
    interface Client {
        void frame(long now);
        String updates();
        void stopUpdates();
    }
}
