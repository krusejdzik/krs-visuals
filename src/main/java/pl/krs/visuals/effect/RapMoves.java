package pl.krs.visuals.effect;

import pl.krs.visuals.render.Fx;

import static pl.krs.visuals.effect.DancePose.*;

/**
 * Moves of a rapper for the live edit: hip-hop, hard rap and a street story. The body follows the beat, the hands follow the melody:
 * one and two are its notes, taking turns (1 when played, then falling).
 */
final class RapMoves {
    static final int FIRST = 18, COUNT = 18;
    static final int[] HIPHOP = {18, 19, 20, 21, 22, 23}, HARD = {24, 25, 26, 27, 28, 29}, STORY = {30, 31, 32, 33, 34, 35};
    private static final double TAU = Math.PI * 2;

    private RapMoves() {}

    static double sin(double turns) { return Math.sin(turns * TAU); }
    static double hit(double b) { return 0.5 + 0.5 * Math.cos(b * TAU); }
    static double smooth(double t) { t = Fx.clamp(t); return t * t * (3 - 2 * t); }
    static double mix(double a, double b, double k) { return a + (b - a) * k; }
    static double flip(double b, double quick) {
        double n = Math.floor(b + quick), f = smooth((b + quick - n) / quick), to = Math.floorMod((long) n, 2L) == 0 ? 1 : -1;
        return mix(-to, to, f);
    }
    /** Up fast, held, down fast, once in so many beats. */
    static double held(double b, double every, double from, double to) {
        double f = b - Math.floor(b / every) * every;
        return smooth((f - from) / 0.25) * (1 - smooth((f - to) / 0.35));
    }

    /** side 1 is the right arm, -1 the left; lift 0 hangs down, 1.57 points ahead; in is towards the middle, out to the side. */
    static void arm(DancePose p, double side, double lift, double in, double out) { p.set(side > 0 ? RIGHT_ARM : LEFT_ARM, -lift, -in * side, out * side); }
    static void leg(DancePose p, double side, double lift, double out) { p.set(side > 0 ? RIGHT_LEG : LEFT_LEG, -lift, 0, out * side); }

    /** The head nods and the body sinks on the beat; everything a rapper does stands on this. */
    static void bounce(DancePose p, double b, double k, double wide) {
        double h = hit(b);
        p.up -= (float) (0.11 * k * h);
        leg(p, 1, 0, wide + 0.16 * k * h);
        leg(p, -1, 0, wide + 0.16 * k * h);
        p.set(BODY, 0.06 + 0.10 * k * h, 0, 0);
        p.set(HEAD, 0.02 + 0.34 * k * h, 0, 0);
    }

    /** A fist at the mouth, as if holding a microphone. */
    static void mic(DancePose p, double side, double b) { arm(p, side, 2.05 + 0.08 * hit(b), 0.62, 0); }

    static void move(int which, double b, double w, int seed, double one, double two, DancePose p) {
        double m = seed % 2 == 0 ? 1 : -1, say = Math.max(one, two), h = hit(b);
        switch (which) {
            case 18 -> { // microphone in one hand, the other chops every syllable
                bounce(p, b, w, 0.14);
                mic(p, m, b);
                arm(p, -m, 1.75 - 0.85 * say, 0.15 + 0.35 * sin(b / 8), 0.25);
                p.lean = (float) (0.13 * flip(b / 2, 0.3) * m);
                p.side = (float) (0.16 * flip(b / 2, 0.3) * m * w);
                p.yaw[HEAD] = (float) (0.3 * sin(b / 8) * m);
                p.turn = (float) (0.3 * sin(b / 16));
            }
            case 19 -> { // both hands push the words down in turns
                bounce(p, b, w, 0.12);
                arm(p, 1, 1.85 - 0.95 * one, 0.1, 0.18);
                arm(p, -1, 1.85 - 0.95 * two, 0.1, 0.18);
                p.yaw[BODY] = (float) (0.22 * (one - two));
                p.side = (float) (0.30 * flip(b, 0.45) * m * w);
                p.lean = (float) (0.10 * flip(b, 0.45) * m);
            }
            case 20 -> { // toprock: a leg crosses in front, the arms open against it
                double s = flip(b, 0.4) * m, up = 1 - h;
                p.side = (float) (0.28 * s * w);
                p.up = (float) (0.10 * up * w);
                leg(p, s > 0 ? -1 : 1, 0.85 * h * Math.abs(s) * w, -0.30 * h);
                leg(p, s > 0 ? 1 : -1, -0.15 * h, 0.12);
                arm(p, 1, 0.5 + 0.5 * h, 0.9 * h, 1.0 * up + 0.25);
                arm(p, -1, 0.5 + 0.5 * h, 0.9 * h, 1.0 * up + 0.25);
                p.set(BODY, 0.12, 0.22 * s, 0);
                p.set(HEAD, 0.15 * h, 0.3 * s, 0);
                p.lean = (float) (-0.12 * s);
            }
            case 21 -> { // leans on one shoulder and rocks it, the loose arm swings
                double s = flip(b / 2, 0.35) * m;
                bounce(p, b, w * 0.9, 0.16);
                p.lean = (float) (0.26 * s + 0.05 * sin(b) * s);
                p.side = (float) (0.20 * s * w);
                arm(p, s > 0 ? 1 : -1, 0.2 + 0.5 * h, 0, 0.55);
                arm(p, s > 0 ? -1 : 1, 1.3 - 0.7 * say, 0.75, 0.1);
                p.roll[HEAD] = (float) (0.22 * s);
                p.yaw[BODY] = (float) (0.2 * s);
            }
            case 22 -> { // one hand in the air, from side to side with the crowd
                double s = Math.sin(b / 2 * TAU * 0.5);
                bounce(p, b, w * 0.8, 0.12);
                arm(p, m, 2.85, 0, 0.1 + 0.55 * s * m);
                mic(p, -m, b);
                p.lean = (float) (0.15 * s);
                p.side = (float) (0.18 * s * w);
                p.pitch[HEAD] -= 0.15f;
            }
            case 23 -> { // the hands swirl for a beat, then everything locks
                double n = Math.floor(b / 2), f = b - n * 2, lock = smooth((f - 0.85) / 0.15), go = (1 - lock) * f, s = Math.floorMod((long) n, 2L) == 0 ? m : -m;
                arm(p, 1, mix(1.1 + 0.6 * Math.sin(go * 9), 1.45, lock), mix(0.4 + 0.5 * Math.cos(go * 9), s > 0 ? -0.5 : 0.85, lock), 0.15);
                arm(p, -1, mix(1.1 + 0.6 * Math.cos(go * 9), 1.45, lock), mix(0.4 + 0.5 * Math.sin(go * 9), s > 0 ? 0.85 : -0.5, lock), 0.15);
                p.lean = (float) (0.28 * s * lock * w);
                p.up = (float) (0.10 * Math.sin(Math.min(1, f) * Math.PI) - 0.10 * lock);
                leg(p, 1, 0, 0.12 + 0.25 * lock);
                leg(p, -1, 0, 0.12 + 0.25 * lock);
                p.set(BODY, 0.15 * lock, 0.3 * s * lock, 0);
                p.set(HEAD, 0.42 * lock, -0.3 * s * lock, 0);
            }
            case 24 -> { // mosh: bent forward, hops, both arms thrown down, the hair flies
                double f = b - Math.floor(b), air = Math.sin(Math.PI * f);
                p.up = (float) (0.30 * air * w);
                p.set(BODY, 0.38, 0.16 * flip(b, 0.4), 0);
                arm(p, 1, mix(0.7, 2.7, air), 0.15, 0.25);
                arm(p, -1, mix(0.7, 2.7, air), 0.15, 0.25);
                leg(p, 1, -0.55 * air, 0.14 + 0.15 * h);
                leg(p, -1, -0.35 * air, 0.14 + 0.15 * h);
                p.set(HEAD, 0.25 + 0.35 * h, 0.75 * sin(b) * w, 0.3 * sin(b + 0.25) * w);
                p.ahead = (float) (0.16 * sin(b / 4));
                p.turn = (float) (0.35 * flip(b / 4, 0.1) * m);
            }
            case 25 -> { // stomps at the camera, chest out, the shoulders jerk
                double s = flip(b, 0.4), f = b / 8 - Math.floor(b / 8), go = f < 0.8 ? f / 0.8 : 1 - smooth((f - 0.8) / 0.2);
                p.ahead = (float) ((go - 0.5) * 0.9);
                leg(p, 1, 0.9 * Math.max(0, s) * (1 - h) + 0.15 * s, 0.14);
                leg(p, -1, 0.9 * Math.max(0, -s) * (1 - h) - 0.15 * s, 0.14);
                arm(p, 1, 0.25 + 0.75 * one, 0, 0.85);
                arm(p, -1, 0.25 + 0.75 * two, 0, 0.85);
                p.set(BODY, -0.12, 0.32 * s * w, 0);
                p.set(HEAD, -0.15 + 0.35 * h, -0.15 * s, 0);
                p.lean = (float) (0.12 * s);
                p.up = (float) (0.05 - 0.10 * h);
            }
            case 26 -> { // jabs at the camera, a hand for every syllable
                arm(p, 1, 0.75 + 0.85 * one, 0.25, 0.2 * (1 - one));
                arm(p, -1, 0.75 + 0.85 * two, 0.25, 0.2 * (1 - two));
                p.set(BODY, 0.18 + 0.12 * say, 0.35 * (two - one), 0);
                p.set(HEAD, 0.10 + 0.25 * h, 0.2 * (one - two), 0);
                leg(p, m, 0.45, 0.16);
                leg(p, -m, -0.40, 0.16);
                p.ahead = (float) (0.12 * say * w);
                p.up = (float) (-0.07 - 0.07 * h);
                p.lean = (float) (0.10 * flip(b, 0.3) * m);
            }
            case 27 -> { // lifts the crowd: both arms wave up and slam down twice a beat
                double up = 0.5 - 0.5 * Math.cos(b * 2 * TAU);
                arm(p, 1, mix(2.15, 3.0, up), 0, 0.45);
                arm(p, -1, mix(2.15, 3.0, up), 0, 0.45);
                double air = Math.pow(Math.abs(Math.sin(b * Math.PI)), 0.8);
                p.up = (float) (0.34 * air * w);
                leg(p, 1, 0.3 * air * flip(b, 0.5), 0.12 + 0.12 * air);
                leg(p, -1, -0.3 * air * flip(b, 0.5), 0.12 + 0.12 * air);
                p.set(HEAD, -0.25 + 0.45 * h, 0.25 * sin(b / 4), 0);
                p.turn = (float) (b / 16 * TAU * m);
            }
            case 28 -> { // shakes the shoulders low, arms out, as fast as the hats
                double s = flip(b * 2, 0.5), f = Math.sin(b * 4 * Math.PI);
                p.set(BODY, 0.28, 0.34 * s * w, 0);
                arm(p, 1, 0.55 + 0.35 * s, 0, 0.75 + 0.1 * f);
                arm(p, -1, 0.55 - 0.35 * s, 0, 0.75 - 0.1 * f);
                leg(p, 1, 0, 0.42);
                leg(p, -1, 0, 0.42);
                p.up = (float) (-0.14 - 0.06 * h);
                p.set(HEAD, 0.1 + 0.3 * h, -0.3 * s, 0);
                p.lean = (float) (0.16 * sin(b / 4) * m);
                p.side = (float) (0.22 * sin(b / 4) * m * w);
            }
            case 29 -> { // a kick, a stomp, and the head thrown back
                double kick = held(b, 4, 0.7, 1.15), slam = held(b, 4, 1.8, 2.6), scream = held(b, 4, 2.9, 3.7);
                leg(p, m, 1.45 * kick, 0.12);
                leg(p, -m, -0.15 * kick, 0.14 + 0.2 * slam);
                arm(p, 1, 0.5 + 1.0 * h * (1 - slam) + 0.2 * slam - 1.1 * scream, 0, 0.35 + 1.0 * scream);
                arm(p, -1, 0.5 + 1.0 * (1 - h) * (1 - slam) + 0.2 * slam - 1.1 * scream, 0, 0.35 + 1.0 * scream);
                p.set(BODY, 0.45 * slam - 0.25 * scream, 0, 0);
                p.set(HEAD, 0.6 * slam - 0.75 * scream + 0.15 * h, 0.35 * sin(b * 2) * scream, 0);
                p.up = (float) (0.08 * kick - 0.12 * slam);
                p.ahead = (float) (0.15 * scream);
            }
            case 30 -> { // walks and talks, an open palm puts down every word
                double s = Math.sin(b / 8 * TAU), step = sin(b / 2);
                p.side = (float) (0.40 * s * w);
                p.turn = (float) (-0.55 * Math.cos(b / 8 * TAU));
                leg(p, 1, 0.38 * step, 0.04);
                leg(p, -1, -0.38 * step, 0.04);
                arm(p, m, 1.35 - 0.60 * say, -0.25, 0.1);
                arm(p, -m, 0.15 - 0.25 * step * m, 0, 0.1);
                p.set(HEAD, 0.05 + 0.18 * say, 0.45 * Math.cos(b / 8 * TAU), 0);
                p.up = (float) (0.02 * Math.abs(step));
            }
            case 31 -> { // a hand on the heart, the other one reaches out with the words
                double up = 0.5 - 0.5 * Math.cos(b / 8 * TAU);
                arm(p, m, 1.05, 0.95, 0);
                arm(p, -m, 0.6 + 0.8 * up + 0.35 * say, -0.35 * up, 0.15);
                p.set(HEAD, mix(0.5, -0.15, up) + 0.12 * say, 0.2 * m * up, 0.10 * m);
                p.set(BODY, mix(0.16, -0.06, up), 0, 0);
                leg(p, -m, 0.25 * up, 0.08);
                leg(p, m, -0.20 * up, 0.08);
                p.lean = (float) (0.07 * sin(b / 8) * m);
                p.ahead = (float) (0.10 * up);
            }
            case 32 -> { // a finger up: warns, and shakes the head
                arm(p, m, 2.35 + 0.35 * say, 0.15, 0.15 * sin(b / 2));
                arm(p, -m, 0.2, 0, 0.35);
                p.set(HEAD, 0.12, 0.42 * sin(b / 2 + 0.25) * w, 0.06 * m);
                p.set(BODY, 0.10 + 0.08 * say, 0.12 * sin(b / 8), 0);
                leg(p, m, 0.22, 0.1);
                leg(p, -m, -0.18, 0.1);
                p.lean = (float) (0.09 * sin(b / 8));
                p.up = (float) (-0.05 * h * w);
            }
            case 33 -> { // a fist for the cause: head down, the arm goes up for a bar
                double up = held(b, 8, 0, 6.6);
                arm(p, m, mix(0.15, 3.05, up) - 0.22 * h * up, 0, 0.12);
                arm(p, -m, 0.05, 0, 0.12);
                p.set(HEAD, mix(0.2, 0.55, up), 0, 0);
                p.set(BODY, 0.05, 0, 0);
                leg(p, 1, 0, 0.26);
                leg(p, -1, 0, 0.26);
                p.up = (float) (-0.06 - 0.04 * h * w);
            }
            case 34 -> { // "what is this": both arms out, looks to one side and to the other
                double s = flip(b / 2, 0.25) * m;
                arm(p, 1, 0.55 + 0.25 * say, -0.3, 0.95 + 0.25 * h);
                arm(p, -1, 0.55 + 0.25 * say, -0.3, 0.95 + 0.25 * h);
                p.set(HEAD, -0.12 + 0.15 * h, 0.75 * s, 0.14 * s);
                p.set(BODY, -0.06, 0.22 * s, 0);
                leg(p, 1, 0.12 * s, 0.12);
                leg(p, -1, -0.12 * s, 0.12);
                p.lean = (float) (0.10 * s);
                p.up = (float) (0.05 * (1 - h));
            }
            default -> { // holds the head in both hands, then throws it all away
                double off = held(b, 8, 5.0, 7.2), s = sin(b / 4);
                arm(p, 1, mix(2.55, 0.5, off), mix(0.45, -0.5, off), mix(0.35, 1.25, off));
                arm(p, -1, mix(2.55, 0.5, off), mix(0.45, -0.5, off), mix(0.35, 1.25, off));
                p.set(HEAD, mix(0.55, -0.55, off), 0.15 * s * (1 - off), 0.18 * s * (1 - off));
                p.set(BODY, mix(0.28, -0.20, off), 0, 0);
                leg(p, 1, 0, mix(0.08, 0.28, off));
                leg(p, -1, 0, mix(0.08, 0.28, off));
                p.lean = (float) (0.12 * s * (1 - off));
                p.up = (float) (-0.05 * h + 0.08 * off);
                p.ahead = (float) (0.15 * off);
            }
        }
    }
}
