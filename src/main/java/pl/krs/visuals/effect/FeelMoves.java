package pl.krs.visuals.effect;

import pl.krs.visuals.render.Fx;

import static pl.krs.visuals.effect.DancePose.*;

/**
 * Slow, heavy moves for sad and floating songs, led by the melody: tune is how high it is now (-1 to 1), note swells with every note,
 * one and two are the notes in turns. b counts slow beats (about one a second); nothing here snaps or hops like at a disco.
 */
final class FeelMoves {
    static final int FIRST = 40;
    static final int[] QUIET = {40, 41, 42, 44, 45, 46, 49, 50}, FULL = {41, 43, 44, 47, 48, 48, 50, 51};
    private static final double TAU = Math.PI * 2;

    private FeelMoves() {}

    private static double sin(double turns) { return Math.sin(turns * TAU); }
    private static double smooth(double t) { t = Fx.clamp(t); return t * t * (3 - 2 * t); }
    private static double mix(double a, double b, double k) { return a + (b - a) * k; }
    private static void arm(DancePose p, double side, double lift, double in, double out) { p.set(side > 0 ? RIGHT_ARM : LEFT_ARM, -lift, -in * side, out * side); }
    private static void leg(DancePose p, double side, double lift, double out) { p.set(side > 0 ? RIGHT_LEG : LEFT_LEG, -lift, 0, out * side); }

    static void move(int which, double b, double w, int seed, double tune, double note, double one, double two, DancePose p) {
        double m = seed % 2 == 0 ? 1 : -1, sway = sin(b / 4) * m, late = sin(b / 4 - 0.09) * m, up = 0.5 + 0.5 * tune;
        // the weight goes from one leg to the other; the arms hang and come a little later
        p.side = (float) (0.16 * sway * w);
        p.lean = (float) (0.09 * sway);
        leg(p, 1, 0.05 * sway, 0.07 - 0.07 * sway);
        leg(p, -1, -0.05 * sway, 0.07 + 0.07 * sway);
        p.set(BODY, 0.05 + 0.05 * note, 0.10 * late, 0);
        switch (which) {
            case 40 -> { // head down, everything hangs and sways
                arm(p, 1, 0.12 + 0.22 * late + 0.20 * one, 0, 0.12 + 0.08 * sway);
                arm(p, -1, 0.12 - 0.22 * late + 0.20 * two, 0, 0.12 - 0.08 * sway);
                p.set(HEAD, 0.55 - 0.30 * up + 0.12 * note, 0.18 * late, 0.16 * late);
            }
            case 41 -> { // one hand rises and falls with the melody, the other rests on the heart
                arm(p, m, 1.35 + 1.25 * tune, 0.15 * late, 0.18 + 0.12 * note);
                arm(p, -m, 1.0, 0.95, 0);
                p.set(HEAD, mix(0.45, -0.45, up), -0.2 * m * up, 0.08 * late);
                p.pitch[BODY] += (float) (0.06 - 0.12 * up);
                p.up = (float) (0.05 * up);
            }
            case 42 -> { // holds himself and rocks; a high note opens the arms
                double open = smooth((tune - 0.1) / 0.8);
                arm(p, 1, mix(1.20, 0.55, open), mix(0.95, -0.2, open), 0.75 * open);
                arm(p, -1, mix(1.05, 0.55, open), mix(0.95, -0.2, open), 0.75 * open);
                p.set(HEAD, mix(0.60, -0.25, open) + 0.08 * note, 0.12 * late, 0.20 * late * (1 - open));
                p.pitch[BODY] += (float) (0.12 * (1 - open));
                p.lean *= 1.5f;
            }
            case 43 -> { // both hands at the microphone, bends into every note
                arm(p, 1, 1.95 + 0.10 * note, 0.60, 0);
                arm(p, -1, 1.80 + 0.10 * note, 0.62, 0);
                p.pitch[BODY] = (float) (0.08 + 0.24 * note * w - 0.10 * up);
                p.set(HEAD, 0.25 + 0.25 * note - 0.5 * up, 0.15 * late, 0.14 * late);
                p.up = (float) (-0.09 * note * w);
                leg(p, m, 0.20, 0.12);
                leg(p, -m, -0.18, 0.12);
                p.ahead = (float) (0.08 * sin(b / 8));
            }
            case 44 -> { // the arms open as wide as the melody is high, a slow turn, face up
                arm(p, 1, 0.15, 0, 0.30 + 1.35 * up + 0.12 * one);
                arm(p, -1, 0.15, 0, 0.30 + 1.35 * up + 0.12 * two);
                p.set(HEAD, 0.25 - 0.80 * up, 0, 0.10 * late);
                p.pitch[BODY] = (float) (0.04 - 0.12 * up);
                p.turn = (float) (b / 16 * TAU * m);
                p.up = (float) (0.10 * up);
            }
            case 45 -> { // a hand in the hair, the other one hangs
                arm(p, m, 2.60 + 0.10 * note, 0.42, 0.20);
                arm(p, -m, 0.15 + 0.25 * late * m + 0.25 * note, 0, 0.14);
                p.set(HEAD, 0.45 - 0.35 * up, 0.25 * late, 0.22 * m);
                p.lean += (float) (0.08 * m);
                p.pitch[BODY] += 0.06f;
            }
            case 46 -> { // walks slowly towards the camera and drifts back
                double f = b / 16 - Math.floor(b / 16), go = f < 0.7 ? smooth(f / 0.7) : 1 - smooth((f - 0.7) / 0.3), step = sin(b / 2);
                p.ahead = (float) (0.9 * go - 0.45);
                leg(p, 1, 0.34 * step, 0.04);
                leg(p, -1, -0.34 * step, 0.04);
                arm(p, 1, -0.20 * step + 0.30 * one, 0, 0.10);
                arm(p, -1, 0.20 * step + 0.30 * two, 0, 0.10);
                p.set(HEAD, 0.42 - 0.40 * up, 0.12 * late, 0.06 * late);
                p.yaw[BODY] = (float) (0.12 * step);
            }
            case 47 -> { // the hands float up with the notes in turns, as if under water
                arm(p, 1, 0.50 + 1.10 * one + 0.45 * up, 0.15, 0.30 + 0.25 * late);
                arm(p, -1, 0.50 + 1.10 * two + 0.45 * up, 0.15, 0.30 - 0.25 * late);
                p.set(HEAD, 0.20 - 0.35 * up, 0.35 * (two - one), 0.10 * late);
                p.yaw[BODY] = (float) (0.25 * (one - two));
                p.up = (float) (0.06 * up - 0.05 * note);
            }
            case 48 -> { // the slow trap bounce: sinks on the beat, comes up heavily, loose hands low in front
                double f = b - Math.floor(b), sink = smooth((f + 0.12) / 0.12) * Math.exp(-f * 2.6) * (f < 0.88 ? 1 : 0) + (f < 0.88 ? 0 : mix(Math.exp(-0.88 * 2.6), 1, smooth((f - 0.88) / 0.12)));
                p.up = (float) (-0.14 * sink * w);
                leg(p, 1, 0, 0.16 + 0.18 * sink);
                leg(p, -1, 0, 0.16 + 0.18 * sink);
                p.set(BODY, 0.08 + 0.16 * sink, 0.14 * late, 0);
                p.set(HEAD, 0.10 + 0.45 * sink - 0.20 * up, 0.15 * late, 0.12 * late);
                arm(p, 1, 0.75 + 0.55 * one - 0.25 * sink, 0.25, 0.22);
                arm(p, -1, 0.75 + 0.55 * two - 0.25 * sink, 0.25, 0.22);
                p.lean = (float) (0.13 * sway);
            }
            case 49 -> { // falls back slowly, hangs there and comes back
                double f = b / 8 - Math.floor(b / 8), fall = smooth(f / 0.35) * (1 - smooth((f - 0.65) / 0.35));
                p.flip = (float) (-0.42 * fall);
                p.up = (float) (0.22 * fall);
                arm(p, 1, 0.1 - 0.3 * fall, 0, 0.15 + 1.25 * fall + 0.15 * one);
                arm(p, -1, 0.1 - 0.3 * fall, 0, 0.15 + 1.25 * fall + 0.15 * two);
                p.set(HEAD, 0.35 - 0.85 * fall, 0, 0.1 * late);
                leg(p, 1, 0.25 * fall, 0.05);
                leg(p, -1, -0.10 * fall, 0.05);
            }
            case 50 -> { // a hand draws the melody in the air
                arm(p, m, 1.50 + 0.85 * tune, 0.75 * sin(b / 4 + 0.12), 0.10 + 0.10 * note);
                arm(p, -m, 0.10 + 0.15 * note, 0, 0.16);
                p.set(HEAD, 0.05 - 0.45 * tune, -0.45 * m * sin(b / 4 + 0.08), 0.08 * late);
                p.yaw[BODY] = (float) (-0.22 * m * sin(b / 4 + 0.10));
            }
            default -> { // lets it all out: leans forward, slow heavy hops, the head swings
                double f = b - Math.floor(b), air = Math.sin(Math.PI * f);
                p.up = (float) (0.16 * air * w);
                p.set(BODY, 0.30, 0.18 * late, 0);
                p.set(HEAD, 0.45 - 0.45 * air, 0.40 * late, 0.25 * late);
                arm(p, 1, 0.45 + 0.70 * air + 0.35 * one, 0, 0.35 + 0.15 * late);
                arm(p, -1, 0.45 + 0.70 * air + 0.35 * two, 0, 0.35 - 0.15 * late);
                leg(p, 1, -0.22 * air, 0.14);
                leg(p, -1, 0.12 * air, 0.14);
            }
        }
    }
}
