package pl.krs.visuals.effect;

/**
 * One moment of a dance. Angles are radians in the space of the game's player model (y points down, the front is -z):
 * pitch &lt; 0 lifts a limb forward, roll &gt; 0 lifts the right arm sideways, roll &lt; 0 the left one.
 */
final class DancePose {
    static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;

    final float[] pitch = new float[6], yaw = new float[6], roll = new float[6];
    /** Elbows and knees, 0 is straight; only the four limbs have them. */
    final float[] bend = new float[6];
    /** How much thicker the right and the left upper arm are. */
    final float[] swell = new float[2];
    /** The right and the left shoulder raised and brought forward, in pixels of the model. */
    final float[] lift = new float[2], fore = new float[2];
    /** The whole figure, in blocks: up from the ground, to its right, forward. */
    float up, side, ahead;
    /** The whole figure, in radians: turned around its own axis, tilted to its right, rolled forward around its middle (-2 pi is a backflip). */
    float turn, lean, flip;

    void clear() {
        for (int i = 0; i < 6; i++) pitch[i] = yaw[i] = roll[i] = bend[i] = 0;
        for (int i = 0; i < 2; i++) swell[i] = lift[i] = fore[i] = 0;
        up = side = ahead = turn = lean = flip = 0;
    }

    void set(int part, double pitch, double yaw, double roll) {
        this.pitch[part] = (float) pitch;
        this.yaw[part] = (float) yaw;
        this.roll[part] = (float) roll;
    }

    void copy(DancePose o) { mix(o, 1); }

    /** Moves this pose towards another one; 1 makes them equal. */
    void mix(DancePose o, float k) {
        for (int i = 0; i < 6; i++) {
            pitch[i] += (o.pitch[i] - pitch[i]) * k;
            yaw[i] += (o.yaw[i] - yaw[i]) * k;
            roll[i] += (o.roll[i] - roll[i]) * k;
            bend[i] += (o.bend[i] - bend[i]) * k;
        }
        for (int i = 0; i < 2; i++) { swell[i] += (o.swell[i] - swell[i]) * k; lift[i] += (o.lift[i] - lift[i]) * k; fore[i] += (o.fore[i] - fore[i]) * k; }
        up += (o.up - up) * k; side += (o.side - side) * k; ahead += (o.ahead - ahead) * k;
        turn += (o.turn - turn) * k; lean += (o.lean - lean) * k; flip += (o.flip - flip) * k;
    }
}
