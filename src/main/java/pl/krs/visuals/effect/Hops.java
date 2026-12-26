package pl.krs.visuals.effect;

import net.minecraft.entity.player.PlayerEntity;

/** Jumps of another player, read from how they move: their keys and speed are not known here. */
final class Hops {
    /** On the ground now; left it by a jump, or came back to it, in this tick. */
    boolean ground = true, jumped, landed;
    /** Hops without a break, the way one does with the jump key held. */
    boolean held;
    /** Hangs in the air without falling: flies, and nothing that rolls fits under them. */
    boolean floats;
    private double left, last;
    private int air, rest = 100, still;
    private boolean told;

    void tick(PlayerEntity p) {
        double y = p.getY();
        boolean on = p.isOnGround();
        jumped = landed = false;
        if (on) {
            landed = !ground;
            rest = landed ? 0 : rest + 1;
            if (rest > 3) held = false;
            left = y;
            air = still = 0;
            told = false;
        } else {
            // their place comes a few ticks late and smoothed, so the rise is counted from where they left the ground
            if (++air <= 7 && !told && y - left > 0.25) {
                jumped = told = true;
                held = rest <= 2;
            }
            still = Math.abs(y - last) < 0.04 ? still + 1 : 0;
        }
        floats = still > 12;
        last = y;
        ground = on;
    }
}
