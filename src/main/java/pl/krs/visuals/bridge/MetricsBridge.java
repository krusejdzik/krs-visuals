package pl.krs.visuals.bridge;

/** The shared client can open the information page or deliver a frame. Only the player can start or send. */
public interface MetricsBridge {
    void open();
    void frame(long now);
    void leaveWorld();
    void disable();
}
