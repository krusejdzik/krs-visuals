package pl.krs.visuals.effect;

import pl.krs.visuals.render.Fx;

import static pl.krs.visuals.effect.DancePose.*;

/**
 * The moves of the live edit. Everything is a function of the beat clock b, whose whole numbers are the beats: an accent is reached there, not started.
 * Angles as in {@link DancePose}.
 */
final class DanceMoves {
    static final int[] CALM = {0, 1, 2, 3, 4}, GROOVE = {5, 6, 7, 8, 9, 10, 11}, HARD = {12, 13, 14, 15, 16, 17, 7};
    static final int TRICKS = 5;
    private static final double TAU = Math.PI * 2;

    private DanceMoves() {}

    private static double sin(double turns) { return Math.sin(turns * TAU); }
    /** 1 on every beat, 0 half way between. */
    private static double hit(double b) { return 0.5 + 0.5 * Math.cos(b * TAU); }
    private static double smooth(double t) { t = Fx.clamp(t); return t * t * (3 - 2 * t); }
    private static double mix(double a, double b, double k) { return a + (b - a) * k; }
    /** Goes from -1 to 1 and back, changing side on each beat and staying there. */
    private static double flip(double b, double quick) {
        double n = Math.floor(b + quick), f = smooth((b + quick - n) / quick), to = Math.floorMod((long) n, 2L) == 0 ? 1 : -1;
        return mix(-to, to, f);
    }

    /** Legs apart and the body a little lower, as far as a body without knees can crouch. */
    private static void crouch(DancePose p, double k) {
        p.up -= (float) (0.10 * k);
        p.roll[RIGHT_LEG] += (float) (0.34 * k);
        p.roll[LEFT_LEG] -= (float) (0.34 * k);
    }

    static void move(int which, double b, double w, int seed, double say1, double say2, DancePose p) {
        if (which >= RapMoves.FIRST) { RapMoves.move(which, b, w, seed, say1, say2, p); return; }
        double m = seed % 2 == 0 ? 1 : -1; // the mirrored version
        switch (which) {
            case 0 -> { // slow sway, the arms float
                double s = sin(b / 8) * m;
                p.lean = (float) (0.13 * s * w);
                p.side = (float) (0.16 * s * w);
                p.set(HEAD, 0.12 + 0.1 * hit(b / 2), -0.25 * s, 0.16 * s);
                p.set(RIGHT_ARM, -0.35 - 0.3 * sin(b / 8 + 0.2) * w, 0, 0.7 + 0.45 * sin(b / 8) * w);
                p.set(LEFT_ARM, -0.35 + 0.3 * sin(b / 8 + 0.2) * w, 0, -0.7 + 0.45 * sin(b / 8) * w);
                p.set(RIGHT_LEG, 0, 0, 0.06 - 0.10 * s);
                p.set(LEFT_LEG, 0, 0, -0.06 - 0.10 * s);
            }
            case 1 -> { // both hands wave slowly from below to above the head
                double up = 0.5 - 0.5 * Math.cos(b / 8 * TAU), s = sin(b / 4);
                p.set(RIGHT_ARM, -0.2, 0, mix(0.4, 2.5, up) + 0.22 * s * w);
                p.set(LEFT_ARM, -0.2, 0, -mix(0.4, 2.5, up) + 0.22 * s * w);
                p.set(HEAD, -0.35 * up, 0.15 * s, 0);
                p.turn = (float) (b / 32 * TAU * m);
                p.up = (float) (0.06 * up);
                p.set(RIGHT_LEG, 0.06, 0, 0.07);
                p.set(LEFT_LEG, -0.06, 0, -0.07);
            }
            case 2 -> { // floats above the ground with crossed legs
                double s = sin(b / 8);
                p.up = (float) (0.30 + 0.10 * s);
                p.turn = (float) (b / 32 * TAU * m);
                p.set(RIGHT_LEG, -1.35, 0.55, 0.25);
                p.set(LEFT_LEG, -1.35, -0.55, -0.25);
                p.set(RIGHT_ARM, -0.5 + 0.1 * s, 0, 0.75 + 0.15 * s);
                p.set(LEFT_ARM, -0.5 + 0.1 * s, 0, -0.75 - 0.15 * s);
                p.set(HEAD, 0.18 + 0.12 * s, 0, 0.06 * sin(b / 16));
            }
            case 3 -> { // listens: a hand at the ear, the head nods
                int one = m > 0 ? RIGHT_ARM : LEFT_ARM, two = m > 0 ? LEFT_ARM : RIGHT_ARM;
                p.set(one, -2.5, -0.45 * m, 0.25 * m);
                p.set(two, -0.25 - 0.25 * hit(b), 0, -(0.18 + 0.15 * hit(b)) * m);
                p.set(HEAD, 0.10 + 0.30 * hit(b) * w, 0.2 * m, 0.16 * m);
                p.lean = (float) (0.07 * sin(b / 4));
                p.set(m > 0 ? RIGHT_LEG : LEFT_LEG, -0.22 * hit(b) * w, 0, 0.12 * m);
            }
            case 4 -> { // turns slowly with open arms, looking up
                p.turn = (float) (b / 16 * TAU * m);
                p.set(RIGHT_ARM, 0.1, 0, 1.45 + 0.16 * sin(b / 4));
                p.set(LEFT_ARM, 0.1, 0, -1.45 + 0.16 * sin(b / 4));
                p.set(HEAD, -0.5, 0, 0.1 * sin(b / 8));
                p.set(RIGHT_LEG, 0.10 * sin(b / 2), 0, 0.05);
                p.set(LEFT_LEG, -0.10 * sin(b / 2), 0, -0.05);
                p.up = (float) (0.03 + 0.03 * sin(b / 4));
            }
            case 5 -> { // two-step with swinging arms
                double s = flip(b, 0.45) * m, up = 1 - hit(b);
                p.side = (float) (0.42 * s * w);
                p.up = (float) (0.09 * up * w);
                p.lean = (float) (0.14 * s);
                p.set(RIGHT_ARM, -1.1 * s * w, 0, 0.35 + 0.35 * hit(b));
                p.set(LEFT_ARM, 1.1 * s * w, 0, -0.35 - 0.35 * hit(b));
                p.set(RIGHT_LEG, 0, 0, 0.10 + 0.38 * Math.max(0, -s) * up + 0.1 * Math.max(0, s));
                p.set(LEFT_LEG, 0, 0, -0.10 - 0.38 * Math.max(0, s) * up - 0.1 * Math.max(0, -s));
                p.set(HEAD, 0.2 * hit(b), 0.35 * s, 0);
            }
            case 6 -> { // robot: snaps into a pose and waits
                double q = 0.14, n = Math.floor(b + q), k = smooth((b + q - n) / q);
                robot((int) Math.floorMod((long) n + 3, 4L), 1 - k, m, p);
                robot((int) Math.floorMod((long) n, 4L), k, m, p);
            }
            case 7 -> { // running man
                double s = sin(b / 2 + 0.25) * w;
                p.set(RIGHT_LEG, -1.15 * Math.max(0, s) + 0.75 * Math.max(0, -s), 0, 0.04);
                p.set(LEFT_LEG, -1.15 * Math.max(0, -s) + 0.75 * Math.max(0, s), 0, -0.04);
                p.set(RIGHT_ARM, 1.3 * s - 0.5, 0, 0.12);
                p.set(LEFT_ARM, -1.3 * s - 0.5, 0, -0.12);
                p.up = (float) (0.15 * (1 - hit(b)) * w);
                p.set(BODY, 0.10, 0.12 * s, 0);
                p.set(HEAD, 0.05 + 0.25 * hit(b), 0, 0);
                p.ahead = (float) (0.10 * sin(b / 4));
            }
            case 8 -> { // floss: the arms to one side of the hips, the hips to the other
                double s = flip(b * 2, 0.5) * m, x = 0.75 * s * w, z = -0.5 * flip(b, 0.4);
                p.side = (float) (-0.13 * s * w);
                p.lean = (float) (0.16 * s * w);
                p.set(RIGHT_ARM, z, 0, x);
                p.set(LEFT_ARM, z, 0, x);
                p.set(RIGHT_LEG, 0, 0, 0.14 - 0.14 * s);
                p.set(LEFT_LEG, 0, 0, -0.14 - 0.14 * s);
                p.set(HEAD, 0.08, 0.15 * s, -0.08 * s);
                crouch(p, 0.25 * hit(b));
            }
            case 9 -> { // a wave runs from one hand to the other
                double f = b / 4;
                p.set(RIGHT_ARM, -0.35 * sin(f + 0.1), 0, 1.5 + 0.75 * sin(f) * w);
                p.set(LEFT_ARM, -0.35 * sin(f - 0.35), 0, -1.5 - 0.75 * sin(f - 0.45) * w);
                p.set(BODY, 0, 0, 0.10 * sin(f - 0.2));
                p.set(HEAD, 0.05, 0.5 * sin(f - 0.2), 0.14 * sin(f - 0.2));
                p.lean = (float) (0.13 * sin(f - 0.2) * m);
                crouch(p, 0.8 * hit(b) * w);
                p.turn = (float) (0.35 * sin(b / 8));
            }
            case 10 -> { // moonwalk: slides back, then steps forward again
                double f = b / 8 - Math.floor(b / 8), back = f < 0.75 ? smooth(f / 0.75) : 1 - smooth((f - 0.75) / 0.25), s = sin(b / 2 + 0.25);
                p.ahead = (float) (0.5 - back);
                p.set(RIGHT_LEG, 0.5 * s, 0, 0.03);
                p.set(LEFT_LEG, -0.5 * s, 0, -0.03);
                p.set(RIGHT_ARM, -0.45 * s - 0.1, 0, 0.15);
                p.set(LEFT_ARM, 0.45 * s - 0.1, 0, -0.15);
                p.set(BODY, 0.14, 0, 0);
                p.set(HEAD, 0.3 + 0.2 * hit(b), 0, 0);
            }
            case 11 -> { // bounce with arms crossing in front of the chest and opening
                double open = 0.5 + 0.5 * flip(b, 0.4);
                p.set(RIGHT_ARM, mix(-1.45, -0.6, open), mix(-0.75, 0, open), 1.25 * open);
                p.set(LEFT_ARM, mix(-1.45, -0.6, open), mix(0.75, 0, open), -1.25 * open);
                crouch(p, 1.1 * hit(b) * w);
                p.up += (float) (0.10 * (1 - hit(b)) * w);
                p.set(HEAD, 0.32 * hit(b), 0.3 * sin(b / 4) * m, 0);
                p.lean = (float) (0.1 * sin(b / 4) * m);
            }
            case 12 -> { // bangs the head, fists pump
                double h = hit(b), s = flip(b, 0.3);
                p.set(HEAD, -0.35 + 1.05 * h * w, 0, 0.12 * s);
                p.set(BODY, 0.28 * h, 0, 0);
                p.set(RIGHT_ARM, -2.7 + (1.0 + 0.3 * s) * h * w, 0, 0.25);
                p.set(LEFT_ARM, -2.7 + (1.0 - 0.3 * s) * h * w, 0, -0.25);
                crouch(p, 1.2 * h * w);
                p.up += (float) (0.07 * (1 - h));
            }
            case 13 -> { // jumps on every beat with the arms up
                double air = 1 - Math.pow(Math.abs(Math.cos(b * Math.PI)), 1.5), s = flip(b, 0.5);
                p.up = (float) (0.48 * air * w);
                p.set(RIGHT_ARM, -0.3, 0, 2.2 + 0.45 * air);
                p.set(LEFT_ARM, -0.3, 0, -2.2 - 0.45 * air);
                p.set(RIGHT_LEG, 0.35 * air * s, 0, 0.10 + 0.25 * air);
                p.set(LEFT_LEG, -0.35 * air * s, 0, -0.10 - 0.25 * air);
                p.set(HEAD, 0.25 - 0.55 * air, 0, 0);
                p.turn = (float) (b / 8 * TAU * m);
            }
            case 14 -> { // shuffle: kicks in turns, spins on every fourth beat
                double s = flip(b, 0.35), h = hit(b), bar = Math.floor(b / 4), f = b - bar * 4;
                p.set(RIGHT_LEG, -1.05 * Math.max(0, s) * h * w, 0, 0.10 + 0.25 * Math.max(0, -s));
                p.set(LEFT_LEG, -1.05 * Math.max(0, -s) * h * w, 0, -0.10 - 0.25 * Math.max(0, s));
                p.set(RIGHT_ARM, -0.9 * Math.max(0, -s) + 0.5 * Math.max(0, s), 0, 0.55);
                p.set(LEFT_ARM, -0.9 * Math.max(0, s) + 0.5 * Math.max(0, -s), 0, -0.55);
                p.side = (float) (0.25 * s * w);
                p.up = (float) (0.14 * (1 - h) * w);
                p.lean = (float) (-0.16 * s);
                p.turn = (float) ((bar + smooth(f - 3)) * TAU * m);
                p.set(HEAD, 0.2 * h, 0, 0.1 * s);
            }
            case 15 -> { // stomps and slams the arms down
                double f = b - Math.floor(b), fall = f < 0.72 ? smooth(f / 0.72) : 1 - Math.pow((f - 0.72) / 0.28, 2), s = flip(b, 0.28);
                p.set(RIGHT_ARM, mix(-0.5, -3.0, fall), 0, 0.2);
                p.set(LEFT_ARM, mix(-0.5, -3.0, fall), 0, -0.2);
                p.set(RIGHT_LEG, -0.95 * fall * Math.max(0, s) * w, 0, 0.16);
                p.set(LEFT_LEG, -0.95 * fall * Math.max(0, -s) * w, 0, -0.16);
                p.set(BODY, 0.26 * (1 - fall), 0, 0);
                p.set(HEAD, mix(0.55, -0.35, fall), 0, 0);
                p.up = (float) (0.16 * fall * w - 0.05 * (1 - fall));
                p.turn = (float) (0.4 * flip(b / 2, 0.15) * m);
            }
            case 16 -> { // a new strong pose on every beat, then it holds and trembles
                double q = 0.16, n = Math.floor(b + q), f = b + q - n, k = Fx.out(f / q);
                freeze((int) Math.floorMod((long) n + seed + 5, 6L), 1 - k, p);
                freeze((int) Math.floorMod((long) n + seed, 6L), k, p);
                double shake = f < q ? 0 : 0.035 * Math.exp(-(f - q) * 6) * Math.sin((f - q) * 90);
                p.lean += (float) shake;
                for (int i = 2; i < 4; i++) p.pitch[i] += (float) (shake * 3);
            }
            default -> { // low spin with one leg out, like a breakdancer
                p.turn = (float) (b / 2 * TAU * m);
                p.lean = (float) (0.28 * m);
                p.up = (float) (-0.05 + 0.10 * (1 - hit(b)));
                p.set(m > 0 ? RIGHT_LEG : LEFT_LEG, -0.5, 0, (1.0 + 0.2 * hit(b)) * m);
                p.set(m > 0 ? LEFT_LEG : RIGHT_LEG, 0.15, 0, -0.1 * m);
                p.set(RIGHT_ARM, -0.5, 0, 1.75 + 0.5 * hit(b) * w);
                p.set(LEFT_ARM, -0.5, 0, -1.75 - 0.5 * hit(b) * w);
                p.set(HEAD, 0.25, 0.4 * m, 0);
            }
        }
    }

    private static void add(DancePose p, double k, int part, double pitch, double yaw, double roll) {
        p.pitch[part] += (float) (pitch * k);
        p.yaw[part] += (float) (yaw * k);
        p.roll[part] += (float) (roll * k);
    }

    private static void robot(int n, double k, double m, DancePose p) {
        double h = Math.PI / 2;
        switch (n) {
            case 0 -> { add(p, k, RIGHT_ARM, -h, 0, 0); add(p, k, LEFT_ARM, 0, 0, -0.15); add(p, k, HEAD, 0, 0.7 * m, 0); p.turn += (float) (0.4 * m * k); }
            case 1 -> { add(p, k, RIGHT_ARM, -h, 0, h); add(p, k, LEFT_ARM, -h, 0, 0); add(p, k, HEAD, 0.35, 0, 0); p.lean += (float) (0.15 * m * k); }
            case 2 -> { add(p, k, RIGHT_ARM, 0, 0, h); add(p, k, LEFT_ARM, -Math.PI, 0, 0); add(p, k, HEAD, 0, -0.7 * m, 0); p.turn -= (float) (0.4 * m * k); }
            default -> { add(p, k, RIGHT_ARM, 0.5, 0, 0.2); add(p, k, LEFT_ARM, 0, 0, -h); add(p, k, HEAD, -0.3, 0, 0.25 * m); p.lean -= (float) (0.15 * m * k); }
        }
        add(p, k, RIGHT_LEG, n % 2 == 0 ? -0.35 : 0, 0, 0.08);
        add(p, k, LEFT_LEG, n % 2 == 0 ? 0 : -0.35, 0, -0.08);
    }

    private static void freeze(int n, double k, DancePose p) {
        switch (n) {
            case 0 -> { // points to the sky
                add(p, k, RIGHT_ARM, -2.9, 0, 0.35); add(p, k, LEFT_ARM, 0.5, 0, -0.5); add(p, k, HEAD, -0.6, -0.3, 0);
                add(p, k, RIGHT_LEG, -0.45, 0, 0.15); add(p, k, LEFT_LEG, 0.45, 0, -0.1); p.lean -= (float) (0.12 * k);
            }
            case 1 -> { // arms crossed, chin down
                add(p, k, RIGHT_ARM, -1.35, -0.85, 0); add(p, k, LEFT_ARM, -1.25, 0.85, 0); add(p, k, HEAD, 0.45, 0, 0);
                add(p, k, RIGHT_LEG, 0, 0, 0.35); add(p, k, LEFT_LEG, 0, 0, -0.35); p.up -= (float) (0.07 * k);
            }
            case 2 -> { // an archer
                add(p, k, RIGHT_ARM, -1.45, 1.1, 0.2); add(p, k, LEFT_ARM, -0.2, 0, -1.6); add(p, k, HEAD, 0, -1.0, 0);
                add(p, k, RIGHT_LEG, 0, 0, 0.45); add(p, k, LEFT_LEG, 0, 0, -0.25); p.lean += (float) (0.14 * k); p.turn += (float) (0.5 * k);
            }
            case 3 -> { // a star in the air
                add(p, k, RIGHT_ARM, 0, 0, 2.2); add(p, k, LEFT_ARM, 0, 0, -2.2); add(p, k, HEAD, -0.25, 0, 0);
                add(p, k, RIGHT_LEG, 0, 0, 0.6); add(p, k, LEFT_LEG, 0, 0, -0.6); p.up += (float) (0.22 * k);
            }
            case 4 -> { // lands low with a fist towards the ground
                add(p, k, RIGHT_ARM, -0.75, 0, 0.1); add(p, k, LEFT_ARM, 1.1, 0, -0.5); add(p, k, HEAD, 0.6, 0, 0); add(p, k, BODY, 0.3, 0, 0);
                add(p, k, RIGHT_LEG, -0.95, 0, 0.15); add(p, k, LEFT_LEG, 0.8, 0, -0.15); p.up -= (float) (0.12 * k); p.turn -= (float) (0.4 * k);
            }
            default -> { // leans back with open arms
                add(p, k, RIGHT_ARM, 0.6, 0, 1.2); add(p, k, LEFT_ARM, 0.6, 0, -1.2); add(p, k, HEAD, -0.7, 0, 0); add(p, k, BODY, -0.2, 0, 0);
                add(p, k, RIGHT_LEG, -0.3, 0, 0.1); add(p, k, LEFT_LEG, 0.25, 0, -0.1); p.ahead -= (float) (0.12 * k);
            }
        }
    }

    /** Big accents over k from 0 to 1. The turns end at whole circles. */
    static void trick(int which, double k, double w, DancePose p) {
        k = Fx.clamp(k);
        double air = 4 * k * (1 - k), land = Fx.part(k, 0.88, 0.97) * (1 - Fx.part(k, 0.97, 1));
        switch (which) {
            case 0 -> { // high, with a full turn
                double arms = Math.min(1, air * 2);
                p.up = (float) (1.2 * air * w);
                p.turn = (float) (TAU * smooth(k));
                p.set(RIGHT_ARM, -0.2, 0, 0.3 + 2.4 * arms);
                p.set(LEFT_ARM, -0.2, 0, -0.3 - 2.4 * arms);
                p.set(RIGHT_LEG, -0.5 * air, 0, 0.05);
                p.set(LEFT_LEG, 0.5 * air, 0, -0.05);
                p.set(HEAD, -0.4 * air, 0, 0);
            }
            case 1, 2 -> { // backflip and front flip
                double way = which == 1 ? -1 : 1;
                p.up = (float) (1.25 * air * w);
                p.flip = (float) (way * TAU * smooth(Fx.part(k, 0.1, 0.9)));
                p.set(RIGHT_LEG, -1.5 * air, 0, 0.08);
                p.set(LEFT_LEG, -1.2 * air, 0, -0.08);
                p.set(RIGHT_ARM, -2.2 * air, 0, 0.35);
                p.set(LEFT_ARM, -2.2 * air, 0, -0.35);
                p.set(HEAD, 0.4 * air * way, 0, 0);
            }
            case 3 -> { // two fast turns on one leg
                p.turn = (float) (2 * TAU * smooth(k));
                p.up = (float) (0.15 * air);
                p.lean = (float) (0.2 * air);
                p.set(RIGHT_ARM, -0.3, 0, 0.3 + 1.2 * air);
                p.set(LEFT_ARM, -0.3, 0, -0.3 - 1.2 * air);
                p.set(RIGHT_LEG, -0.3 * air, 0, 0.9 * air);
                p.set(LEFT_LEG, 0, 0, -0.1);
                p.set(HEAD, 0.3, 0, 0);
            }
            default -> { // a star
                p.up = (float) (1.3 * air * w);
                p.set(RIGHT_ARM, 0, 0, 0.2 + 2.0 * air);
                p.set(LEFT_ARM, 0, 0, -0.2 - 2.0 * air);
                p.set(RIGHT_LEG, 0, 0, 0.05 + 0.85 * air);
                p.set(LEFT_LEG, 0, 0, -0.05 - 0.85 * air);
                p.set(HEAD, -0.45 * air, 0, 0);
            }
        }
        crouch(p, 1.1 * land);
    }
}
