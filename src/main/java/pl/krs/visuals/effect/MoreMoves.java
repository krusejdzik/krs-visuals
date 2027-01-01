package pl.krs.visuals.effect;

import pl.krs.visuals.render.Fx;

import static pl.krs.visuals.effect.DancePose.*;
import static pl.krs.visuals.effect.RapMoves.arm;
import static pl.krs.visuals.effect.RapMoves.bounce;
import static pl.krs.visuals.effect.RapMoves.flip;
import static pl.krs.visuals.effect.RapMoves.held;
import static pl.krs.visuals.effect.RapMoves.hit;
import static pl.krs.visuals.effect.RapMoves.leg;
import static pl.krs.visuals.effect.RapMoves.mic;
import static pl.krs.visuals.effect.RapMoves.mix;
import static pl.krs.visuals.effect.RapMoves.sin;
import static pl.krs.visuals.effect.RapMoves.smooth;

/** More moves for the live edit: 60-79 for dance music, 80-91 for rap, 92-97 for slow songs. b, w, one and two as in {@link RapMoves}. */
final class MoreMoves {
    static final int FIRST = 60, RAP = 80, SLOW = 92, COUNT = 38;
    static final int[] CALM = {66, 71, 73, 78, 79}, GROOVE = {60, 61, 63, 64, 65, 66, 67, 70, 73, 76, 77, 79}, HARD = {60, 62, 63, 68, 69, 72, 74, 75, 76},
            HIPHOP = {80, 81, 83, 85, 87, 88, 90, 62, 69}, RAGE = {82, 84, 86, 89, 91, 75, 80}, STORY = {81, 85, 88, 90}, SAD = {92, 93, 94, 95, 96, 97};
    private static final double TAU = Math.PI * 2;

    private MoreMoves() {}

    /** Whether the whole body is needed, so the arms of another move would spoil it. */
    static boolean whole(int which) { return which == 60 || which == 62 || which == 68 || which == 69 || which == 75 || which == 76 || which == 84; }

    private static void legs(DancePose p, double right, double left, double wide) { leg(p, 1, right, wide); leg(p, -1, left, wide); }

    static void move(int which, double b, double w, int seed, double one, double two, double tune, DancePose p) {
        double m = seed % 2 == 0 ? 1 : -1, h = hit(b), say = Math.max(one, two), f = b - Math.floor(b), air = Math.sin(Math.PI * f);
        switch (which) {
            case 60 -> { // squat kicks, arms folded on the chest
                double s = flip(b, 0.45);
                p.up = (float) (-0.40 + 0.16 * air * w);
                legs(p, 1.5 * Math.max(0, s), 1.5 * Math.max(0, -s), 0.10);
                arm(p, 1, 1.35, 0.95, 0.12); arm(p, -1, 1.20, 0.95, 0.12);
                p.set(BODY, -0.10, 0.10 * s, 0);
                p.set(HEAD, -0.10, 0.2 * s, 0.10 * s);
                p.turn = (float) (0.5 * sin(b / 16));
            }
            case 61 -> { // twist: the hips one way, the shoulders the other, slowly down and up
                double s = Math.sin(b * Math.PI), low = 0.5 - 0.5 * Math.cos(b / 8 * TAU);
                p.turn = (float) (0.55 * s * m);
                p.up = (float) (-0.22 * low);
                p.set(BODY, 0.05 + 0.15 * low, -0.75 * s * m, 0);
                p.set(HEAD, 0.05, -0.45 * s * m, 0);
                arm(p, 1, 0.9 + 0.5 * s * m, 0.25, 0.30); arm(p, -1, 0.9 - 0.5 * s * m, 0.25, 0.30);
                legs(p, 0.10 + 0.2 * low, -0.10 - 0.2 * low, 0.14);
            }
            case 62 -> { // turns upside down onto the hands, the legs scissor, and back on the feet
                double up = held(b, 8, 1.0, 6.4), s = sin(b / 2);
                p.flip = (float) (Math.PI * up);
                p.up = (float) (0.22 * up + 0.35 * Math.sin(Math.PI * up));
                arm(p, 1, mix(0.7 + 0.4 * h, Math.PI - 0.05, up), 0, 0.15); arm(p, -1, mix(0.7 + 0.4 * h, Math.PI - 0.05, up), 0, 0.15);
                legs(p, up * (0.75 * s), up * (-0.75 * s), 0.10 + 0.45 * up * Math.abs(sin(b / 4)));
                p.set(HEAD, -0.35 * up, 0, 0);
                p.turn = (float) (0.35 * sin(b / 8) * m);
            }
            case 63 -> { // gallops with a lasso over the head
                double s = flip(b * 2, 0.5);
                p.up = (float) (0.16 * Math.abs(Math.sin(b * TAU)) * w);
                legs(p, 0.35 + 0.45 * s, 0.35 - 0.45 * s, 0.10);
                arm(p, m, 2.75 + 0.30 * Math.cos(b * TAU), 0.35 * Math.sin(b * TAU), 0.25 + 0.30 * Math.sin(b * TAU));
                arm(p, -m, 1.15 - 0.20 * h, 0.55, 0);
                p.lean = (float) (0.10 * flip(b / 2, 0.3) * m);
                p.side = (float) (0.32 * Math.sin(b / 8 * TAU) * w);
                p.set(HEAD, 0.05 + 0.15 * h, 0.25 * m, 0);
                p.set(BODY, 0.05, 0.12 * s, 0);
            }
            case 64 -> { // disco: a finger to the sky, a finger to the floor
                double s = flip(b, 0.35), up = 0.5 + 0.5 * s;
                arm(p, m, mix(0.7, 2.55, up), mix(0.85, 0, up), mix(0, 0.50, up));
                arm(p, -m, 0.25, 0, 0.55 + 0.1 * h);
                leg(p, m, 0, 0.12 + 0.20 * up); leg(p, -m, 0.12 * (1 - up), 0.08);
                p.lean = (float) (-0.16 * m * s * w);
                p.side = (float) (0.14 * m * s * w);
                p.set(HEAD, -0.30 * up + 0.15 * (1 - up), -0.5 * m * up, 0);
                p.set(BODY, 0, 0.30 * m * s, 0);
            }
            case 65 -> { // the sprinkler: one hand behind the head, the other sweeps in small jumps
                double n = Math.floor(b * 2) % 8, q = smooth((b * 2 - Math.floor(b * 2)) / 0.4), sweep = n == 7 ? 1 - q : (n + q) / 7;
                arm(p, m, 1.55, 0, 0); arm(p, -m, 2.6, 0.55, 0.25);
                p.turn = (float) ((sweep - 0.5) * 1.7 * m);
                p.set(HEAD, 0.05 + 0.2 * h, 0, 0);
                p.set(BODY, 0.05, 0, 0);
                p.up = (float) (-0.05 * h);
                legs(p, 0.12, -0.12, 0.16);
            }
            case 66 -> { // side step, the arms roll around each other
                double s = flip(b / 2, 0.3) * m, r = b * TAU;
                p.side = (float) (0.34 * s * w);
                p.lean = (float) (-0.10 * s);
                arm(p, 1, 1.25 + 0.30 * Math.sin(r), 0.75, 0.05); arm(p, -1, 1.25 - 0.30 * Math.sin(r), 0.75, 0.05);
                leg(p, s > 0 ? 1 : -1, 0, 0.10 + 0.25 * h); leg(p, s > 0 ? -1 : 1, 0, 0.10);
                p.set(HEAD, 0.05 + 0.18 * h, 0.35 * s, 0.10 * s);
                p.set(BODY, 0.08, 0.2 * s, 0);
                p.up = (float) (-0.05 * h);
            }
            case 67 -> { // swings both arms to one side and heels to the other, then "glasses"
                double glasses = held(b, 8, 5.6, 7.4), s = Math.sin(b * Math.PI);
                arm(p, 1, mix(0.35 + 0.75 * s, 2.15, glasses), mix(0, 0.55, glasses), 0.12); arm(p, -1, mix(0.35 + 0.75 * s, 2.15, glasses), mix(0, 0.55, glasses), 0.12);
                double k = flip(b, 0.4) * (1 - glasses);
                leg(p, 1, 0.75 * Math.max(0, k) * w, 0.06 + 0.3 * Math.max(0, k)); leg(p, -1, 0.75 * Math.max(0, -k) * w, 0.06 + 0.3 * Math.max(0, -k));
                p.up = (float) (0.09 * air * w);
                p.set(BODY, 0.12 - 0.15 * glasses, 0, 0);
                p.set(HEAD, 0.10 - 0.25 * glasses, 0.25 * k, 0.12 * k);
                p.side = (float) (0.2 * sin(b / 8) * w);
            }
            case 68 -> { // spins on the head with open legs
                double up = held(b, 8, 0.8, 6.6);
                p.flip = (float) (Math.PI * up);
                p.up = (float) (-0.02 * up + 0.4 * Math.sin(Math.PI * up));
                p.turn = (float) (TAU * smooth((b - Math.floor(b / 8) * 8 - 0.5) / 6.8) * 5 * m);
                arm(p, 1, 0.3 + 0.5 * up, 0, 0.4 + 0.9 * up); arm(p, -1, 0.3 + 0.5 * up, 0, 0.4 + 0.9 * up);
                double open = 0.5 + 0.5 * sin(b / 4);
                legs(p, 0.3 * up * open, -0.3 * up * open, 0.12 + (0.35 + 0.55 * open) * up);
            }
            case 69 -> { // low spinning sweep, then a jump out of it
                double q = b / 4 - Math.floor(b / 4), low = Fx.part(q, 0, 0.12) * (1 - Fx.part(q, 0.62, 0.74)), jump = Math.sin(Math.PI * Fx.part(q, 0.68, 0.98));
                p.up = (float) (-0.42 * low + 0.65 * jump * w);
                p.turn = (float) (TAU * (2 * smooth(Fx.part(q, 0.05, 0.7)) + smooth(Fx.part(q, 0.7, 0.98))) * m);
                leg(p, m, 1.35 * low + 0.3 * jump, 0.15 + 0.6 * jump); leg(p, -m, -0.2 * low, 0.1 + 0.6 * jump);
                arm(p, 1, 0.4 + 0.5 * low, 0, 0.5 + 1.5 * jump); arm(p, -1, 0.4 + 0.5 * low, 0, 0.5 + 1.5 * jump);
                p.set(BODY, 0.35 * low, 0, 0);
                p.set(HEAD, 0.15 * low - 0.3 * jump, 0, 0);
            }
            case 70 -> { // walks on the spot as a robot, every joint stops with a click
                double n = Math.floor(b * 2), q = smooth((b * 2 - n) / 0.25), s = n % 2 == 0 ? 1 : -1, k = mix(-s, s, q), look = Math.floorMod((long) Math.floor(b / 2), 3L) - 1;
                arm(p, 1, 1.57 * (0.5 + 0.5 * k), 0, 0.05); arm(p, -1, 1.57 * (0.5 - 0.5 * k), 0, 0.05);
                legs(p, 0.35 * k, -0.35 * k, 0.05);
                p.set(HEAD, 0, 0.8 * look * smooth((b / 2 - Math.floor(b / 2)) / 0.12), 0);
                p.turn = (float) (Math.PI / 4 * (Math.floorMod((long) Math.floor(b / 4), 3L) - 1) * m);
                p.lean = (float) (0.05 * k);
                p.up = (float) (0.02 * (1 - q));
            }
            case 71 -> { // at the decks: one hand scratches, the other holds the headphones
                double s = Math.sin(b * 2 * TAU) * (Math.floorMod((long) Math.floor(b), 4L) == 3 ? 1 : 0.35);
                arm(p, m, 2.45, 0.55, 0.45); arm(p, -m, 1.15 + 0.10 * s, 0.35 * s, 0.12);
                bounce(p, b, 0.8 * w, 0.14);
                p.set(HEAD, 0.15 + 0.30 * h, 0.25 * m, 0.25 * m);
                p.set(BODY, 0.16 + 0.05 * h, 0.10 * s, 0);
            }
            case 72 -> { // air guitar: strums the notes, a leg up on the big one
                double big = held(b, 8, 3.8, 5.2), n = Math.max(say, 0.5 * h);
                arm(p, m, 0.95 - 0.55 * n, 0.55, 0.05); arm(p, -m, 1.45 + 0.12 * tune, -0.55, 0.25);
                p.set(BODY, mix(0.20, -0.32, big), 0.2 * m, 0);
                p.set(HEAD, mix(0.15 + 0.45 * h, -0.55, big), 0.15 * m, 0.15 * sin(b) * (1 - big));
                leg(p, m, 0.9 * big, 0.22); leg(p, -m, -0.15, 0.22);
                p.lean = (float) (-0.12 * m * big);
                p.up = (float) (0.10 * big - 0.05 * h);
                p.turn = (float) (0.4 * sin(b / 16));
            }
            case 73 -> { // hands behind the head, the hips draw a circle
                double r = b / 2 * TAU;
                arm(p, 1, 2.75, 0.5, 0.45); arm(p, -1, 2.75, 0.5, 0.45);
                p.side = (float) (0.13 * Math.cos(r) * w); p.ahead = (float) (0.09 * Math.sin(r) * w);
                p.lean = (float) (-0.14 * Math.cos(r));
                p.set(BODY, -0.10 * Math.sin(r), 0.15 * Math.cos(r), 0);
                p.set(HEAD, 0.08 * Math.sin(r), 0.2 * Math.cos(r / 4), 0.12 * Math.cos(r));
                legs(p, 0.05 * Math.sin(r), 0.05 * Math.sin(r), 0.15 + 0.03 * Math.cos(r));
            }
            case 74 -> { // boxes: two straight ones, a hook, ducks under the answer
                double q = b - Math.floor(b / 4) * 4, jab = held(q, 4, 0.0, 0.25) + held(q, 4, 0.5, 0.75), cross = held(q, 4, 1.0, 1.3), hook = held(q, 4, 2.0, 2.35), duck = held(q, 4, 2.8, 3.5);
                arm(p, m, 1.75 - 0.15 * jab, mix(0.55, 0.05, Math.min(1, jab)), 0.15);
                arm(p, -m, 1.80 - 0.15 * cross - 0.25 * hook, mix(0.6, 0.0, cross) + 0.7 * hook, 0.15 + 0.5 * hook * (1 - hook) * 4);
                p.set(BODY, 0.15 + 0.35 * duck, m * (0.35 * jab - 0.55 * cross - 0.75 * hook), 0);
                p.set(HEAD, 0.15 + 0.2 * duck, -m * 0.2 * (jab - cross - hook), 0);
                p.lean = (float) (0.35 * duck * m); p.up = (float) (-0.20 * duck + 0.05 * Math.abs(sin(b)));
                p.ahead = (float) (0.16 * (Math.min(1, jab) + cross + hook) * w);
                leg(p, m, 0.30, 0.14); leg(p, -m, -0.30, 0.14 + 0.12 * duck);
                p.turn = (float) (0.35 * sin(b / 8));
            }
            case 75 -> { // a spinning kick, and one with the other leg
                double q = b / 4 - Math.floor(b / 4), k = Math.sin(Math.PI * Fx.part(q, 0.25, 0.75)), s = Math.floorMod((long) Math.floor(b / 4), 2L) == 0 ? m : -m;
                p.turn = (float) (TAU * smooth(Fx.part(q, 0.2, 0.8)) * s);
                p.up = (float) (0.55 * k * w - 0.10 * hit(b) * (1 - k));
                leg(p, s, 0.35 * k, 0.12 + 1.35 * k); leg(p, -s, 0.5 * k, 0.10);
                p.lean = (float) (-0.45 * s * k);
                arm(p, 1, mix(1.75, 0.6, k), mix(0.5, 0, k), 0.15 + 0.9 * k); arm(p, -1, mix(1.65, 0.6, k), mix(0.5, 0, k), 0.15 + 0.9 * k);
                p.set(BODY, 0.1, 0, 0);
            }
            case 76 -> { // pogo with half turns, knees up
                double n = Math.floor(b);
                p.up = (float) (0.42 * air * w);
                p.turn = (float) (Math.PI * (n + smooth(f)) * m);
                legs(p, 0.95 * air, 0.95 * air, 0.10 + 0.1 * h);
                arm(p, 1, 0.4, 0, 0.35 + 1.3 * air); arm(p, -1, 0.4, 0, 0.35 + 1.3 * air);
                p.set(HEAD, 0.35 * h - 0.2 * air, 0, 0);
            }
            case 77 -> { // walks like a pharaoh, hands flat to the front and to the back
                double s = flip(b / 4, 0.12), k = flip(b, 0.5);
                p.turn = (float) (1.35 * s * m);
                arm(p, 1, 1.75 + 0.15 * k, 0, 0.05); arm(p, -1, -0.85 + 0.15 * k, 0, 0.12);
                p.set(HEAD, 0.05, 0.12 * k, 0);
                p.ahead = (float) (0.05 * k);
                legs(p, 0.42 * k, -0.42 * k, 0.03);
                p.up = (float) (0.03 * air);
            }
            case 78 -> { // waltz with somebody who is not there
                double r = b / 8 * TAU * m, step = sin(b / 2);
                p.side = (float) (0.32 * Math.cos(r) * w); p.ahead = (float) (0.32 * Math.sin(r) * w);
                p.turn = (float) (-r * 0.5);
                arm(p, m, 1.55, -0.45, 0.35); arm(p, -m, 1.25, 0.65, 0.20);
                p.set(HEAD, -0.05, 0.35 * m, 0.10 * sin(b / 4));
                legs(p, 0.28 * step, -0.28 * step, 0.07);
                p.lean = (float) (0.09 * sin(b / 4)); p.up = (float) (0.05 * Math.abs(step));
            }
            case 79 -> { // shoulders in turns, each snap goes to another corner of the room
                double n = Math.floor(b), q = smooth(f / 0.3), s = Math.floorMod((long) n, 2L) == 0 ? 1 : -1, k = mix(-s, s, q);
                arm(p, 1, 0.75 + 0.35 * k, 0.35, 0.25 + 0.15 * k); arm(p, -1, 0.75 - 0.35 * k, 0.35, 0.25 - 0.15 * k);
                p.set(BODY, 0.05, 0.38 * k * w, 0);
                p.set(HEAD, 0.05 + 0.15 * h, -0.30 * k, 0.12 * k);
                p.lean = (float) (0.10 * k); p.up = (float) (-0.06 * h);
                legs(p, 0.10 * k, -0.10 * k, 0.12);
            }
            case 80 -> { // one leg kicks low and rocks, the hand cuts sideways
                double n = Math.floor(b / 2), q = b / 2 - n, s = Math.floorMod((long) n, 2L) == 0 ? m : -m, k = Math.sin(Math.PI * Math.min(1, q * 1.25));
                leg(p, s, 0.85 * k * w, 0.10 + 0.25 * k); leg(p, -s, -0.18 * k, 0.16);
                p.lean = (float) (-0.24 * s * k); p.side = (float) (-0.12 * s * k * w);
                p.up = (float) (-0.08 * h + 0.06 * k);
                arm(p, s, 1.45 - 0.35 * say, 0.75 * (1 - k) - 0.3 * k, 0.15); arm(p, -s, 0.45, 0.35, 0.35);
                p.set(BODY, 0.15 + 0.10 * h, 0.28 * s * k, 0);
                p.set(HEAD, 0.10 + 0.28 * h, -0.25 * s * k, 0.10 * s);
            }
            case 81 -> { // counts on the fingers, bar by bar the hand goes higher
                double n = Math.floorMod((long) Math.floor(b), 4L), up = (n + smooth(f / 0.25)) / 4;
                bounce(p, b, 0.8 * w, 0.12);
                arm(p, m, 1.25 + 1.0 * up + 0.15 * say, 0.20, 0.10 + 0.25 * up); arm(p, -m, 1.10, 0.70 - 0.25 * say, 0.05);
                p.yaw[HEAD] = (float) (0.35 * m * up); p.pitch[HEAD] -= (float) (0.15 * up);
                p.lean = (float) (0.10 * flip(b / 2, 0.3)); p.turn = (float) (0.3 * sin(b / 16));
            }
            case 82 -> { // opens the pit: pushes everybody apart, then runs into it
                double q = b - Math.floor(b / 8) * 8, open = smooth(q / 3.5) * (1 - smooth((q - 3.8) / 0.4)), wild = smooth((q - 4) / 0.4) * (1 - smooth((q - 7.6) / 0.4));
                arm(p, 1, mix(mix(0.8, 1.5, open), 1.2 + 1.3 * sin(b), wild), mix(0.6 * (1 - open), 0.2, wild), 0.2 + 1.2 * open); arm(p, -1, mix(mix(0.8, 1.5, open), 1.2 - 1.3 * sin(b), wild), mix(0.6 * (1 - open), 0.2, wild), 0.2 + 1.2 * open);
                p.up = (float) (0.30 * air * wild * w - 0.06 * h);
                p.turn = (float) (TAU * smooth((q - 4) / 4) * 2 * m);
                legs(p, 0.6 * sin(b) * wild, -0.6 * sin(b) * wild, 0.16 + 0.12 * open);
                p.set(BODY, 0.30 * wild, 0.2 * sin(b) * wild, 0);
                p.set(HEAD, 0.1 + 0.4 * h * wild, 0.4 * sin(b / 4) * open, 0);
            }
            case 83 -> { // rolls the arms and stops with the shoulders to one side
                double n = Math.floor(b), s = Math.floorMod((long) n, 2L) == 0 ? m : -m, r = Math.PI * smooth(f / 0.8);
                arm(p, s, 0.9 + 0.9 * Math.sin(r), 0.35 - 0.8 * Math.cos(r), 0.15); arm(p, -s, 0.55, 0.15, 0.40);
                bounce(p, b, 0.9 * w, 0.15);
                p.set(BODY, 0.10, -0.35 * s * Math.cos(r), 0);
                p.lean = (float) (0.17 * s * -Math.cos(r)); p.side = (float) (0.15 * s * -Math.cos(r) * w);
            }
            case 84 -> { // falls backwards into the crowd, it carries him and throws him back
                double up = held(b, 16, 2, 13);
                p.flip = (float) (-Math.PI / 2 * up);
                p.up = (float) (0.55 * up + 0.12 * up * sin(b / 2) + 0.03 * up * sin(b));
                p.turn = (float) (0.35 * up * sin(b / 8)); p.lean = (float) (0.10 * up * sin(b / 4));
                p.side = (float) (0.35 * up * sin(b / 12) * w);
                arm(p, 1, mix(1.9 - 0.6 * h, 0.3, up), 0, mix(0.3, 1.45 + 0.15 * sin(b / 2), up)); arm(p, -1, mix(1.9 - 0.6 * h, 0.3, up), 0, mix(0.3, 1.45 - 0.15 * sin(b / 2), up));
                legs(p, 0.15 * sin(b) * up, -0.15 * sin(b) * up, 0.14 + 0.12 * up);
                p.set(HEAD, 0.3 * h * (1 - up) - 0.2 * up, 0, 0);
            }
            case 85 -> { // struts in a circle, shoulders wide, a chin for everybody
                double r = b / 16 * TAU * m, step = sin(b / 2);
                p.side = (float) (0.35 * Math.sin(r) * w); p.ahead = (float) (0.35 * (Math.cos(r) - 1) * w);
                p.turn = (float) (-r + 0.25 * step);
                legs(p, 0.45 * step, -0.45 * step, 0.09);
                arm(p, 1, 0.15 - 0.45 * step + 0.4 * one, 0, 0.35); arm(p, -1, 0.15 + 0.45 * step + 0.4 * two, 0, 0.35);
                p.set(BODY, -0.06, 0.22 * step, 0.05 * step);
                p.set(HEAD, -0.12 + 0.22 * h, 0.4 * sin(b / 8), 0);
                p.lean = (float) (0.08 * step);
            }
            case 86 -> { // claps over the head and the crowd with him
                double c = Math.pow(Math.abs(Math.cos(b * Math.PI)), 1.5);
                arm(p, 1, 2.95, 0, 0.85 * (1 - c) - 0.18 * c); arm(p, -1, 2.95, 0, 0.85 * (1 - c) - 0.18 * c);
                p.up = (float) (0.22 * air * w);
                legs(p, 0.25 * flip(b, 0.5) * air, -0.25 * flip(b, 0.5) * air, 0.20);
                p.set(HEAD, -0.20 + 0.40 * h, 0.35 * sin(b / 8), 0);
                p.set(BODY, 0.05 * h, 0, 0);
                p.turn = (float) (0.6 * sin(b / 16));
            }
            case 87 -> { // brushes dust off one shoulder, then off the other
                double n = Math.floor(b / 4), q = b / 4 - n, s = Math.floorMod((long) n, 2L) == 0 ? m : -m, on = Fx.part(q, 0.05, 0.2) * (1 - Fx.part(q, 0.8, 0.95)), flick = Math.max(0, Math.sin(b * TAU));
                bounce(p, b, 0.7 * w, 0.12);
                arm(p, s, 0.35, 0, 0.18); arm(p, -s, mix(0.5, 1.75, on), mix(0.2, 1.05 - 0.45 * flick, on), 0.10);
                p.yaw[HEAD] = (float) (0.75 * s * on); p.roll[HEAD] = (float) (0.10 * s * on);
                p.yaw[BODY] = (float) (-0.22 * s * on); p.lean = (float) (0.10 * s * on);
            }
            case 88 -> { // conducts the crowd: both hands to one half, then to the other
                double s = flip(b / 2, 0.3) * m, push = 0.5 - 0.5 * Math.cos(b * TAU);
                bounce(p, b, 0.9 * w, 0.14);
                p.turn = (float) (0.65 * s);
                arm(p, 1, 1.75 + 0.45 * push, 0.05, 0.22); arm(p, -1, 1.75 + 0.45 * push, 0.05, 0.22);
                p.yaw[HEAD] = (float) (0.3 * s); p.lean = (float) (0.10 * s);
            }
            case 89 -> { // screams into the microphone bent over it, one leg on the speaker
                double shakeIt = Math.sin(b * 8 * Math.PI) * say;
                mic(p, m, b); arm(p, -m, 1.95 + 0.25 * say, 0.45, 0.35 + 0.2 * say);
                p.set(BODY, 0.42 + 0.12 * h, 0.06 * shakeIt, 0);
                p.set(HEAD, 0.25 - 0.35 * say, 0.12 * shakeIt, 0.10 * m);
                leg(p, m, 0.85, 0.10); leg(p, -m, -0.25, 0.14);
                p.up = (float) (-0.06 - 0.06 * h); p.ahead = (float) (0.12 + 0.10 * say);
                p.lean = (float) (0.08 * flip(b, 0.3));
            }
            case 90 -> { // hands in the pockets, only the shoulders and the head do the work
                double s = flip(b / 2, 0.4);
                bounce(p, b, w, 0.10);
                arm(p, 1, 0.12, 0.10, 0.10 + 0.04 * h); arm(p, -1, 0.12, 0.10, 0.10 + 0.04 * h);
                p.set(BODY, 0.02 - 0.12 * say, 0.24 * s, 0);
                p.lean = (float) (0.14 * s); p.side = (float) (0.14 * s * w);
                p.yaw[HEAD] = (float) (-0.2 * s + 0.3 * sin(b / 16)); p.roll[HEAD] = (float) (-0.10 * s);
            }
            case 91 -> { // throws a stone far into the crowd: three steps back, a run, a swing
                double q = b - Math.floor(b / 8) * 8, back = smooth(q / 3) * (1 - smooth((q - 3) / 1)), swing = held(q, 8, 3.9, 5.6), wind = smooth((q - 2) / 1.2) * (1 - smooth((q - 3.8) / 0.3));
                p.ahead = (float) (-0.45 * back + 0.35 * swing); p.up = (float) (0.35 * Math.sin(Math.PI * Fx.part(q, 3.2, 4.2)) * w - 0.10 * swing);
                arm(p, m, mix(0.4 + 0.4 * h, 1.5, swing) + 1.9 * wind, 0.1 + 0.5 * swing, 0.30); arm(p, -m, mix(0.4 + 0.4 * h, 1.5, wind) - 0.6 * swing, 0, 0.30);
                p.set(BODY, 0.05 + 0.5 * swing - 0.25 * wind, m * (0.45 * wind - 0.45 * swing), 0);
                p.set(HEAD, 0.25 * h * (1 - wind), 0, 0);
                leg(p, m, 0.35 * sin(b / 2) * back - 0.5 * swing, 0.12); leg(p, -m, -0.35 * sin(b / 2) * back + 0.6 * swing + 0.4 * wind, 0.12);
            }
            case 92 -> { // catches the rain: palms up, the face too
                double s = sin(b / 8);
                arm(p, 1, 1.05 + 0.20 * tune + 0.10 * s + 0.15 * one, -0.30, 0.45); arm(p, -1, 1.05 + 0.20 * tune - 0.10 * s + 0.15 * two, -0.30, 0.45);
                p.set(HEAD, -0.55 + 0.12 * s, 0.18 * sin(b / 16), 0.08 * s);
                p.set(BODY, -0.10, 0.08 * s, 0);
                p.turn = (float) (b / 48 * TAU * m); p.up = (float) (0.02 + 0.02 * s);
                legs(p, 0.05, -0.05, 0.09);
            }
            case 93 -> { // reaches for something, almost has it, lets it go
                double q = b / 8 - Math.floor(b / 8), go = smooth(q / 0.45) * (1 - smooth((q - 0.62) / 0.25));
                arm(p, m, 0.10 + 1.75 * go + 0.12 * say * go, 0.10, 0.12); arm(p, -m, 0.10 - 0.35 * go, 0, 0.15 + 0.10 * go);
                p.set(BODY, 0.06 + 0.16 * go, -0.35 * m * go, 0);
                p.set(HEAD, 0.45 - 0.60 * go, 0.10 * m * go, 0.08 * sin(b / 8));
                p.ahead = (float) (0.28 * go * w); p.lean = (float) (0.05 * sin(b / 8));
                leg(p, m, 0.38 * go, 0.07); leg(p, -m, -0.35 * go, 0.07);
            }
            case 94 -> { // on one knee, a hand on the ground, gets up with the melody
                double low = 1 - smooth((tune + 0.35) / 0.9);
                p.up = (float) (-0.42 * low);
                leg(p, m, 1.05 * low, 0.08); leg(p, -m, -0.95 * low, 0.08);
                arm(p, m, mix(0.7, 0.45, low), 0.25, mix(0.5, 0.05, low)); arm(p, -m, mix(0.7, 1.35, low) + 0.1 * say, 0.15, mix(0.5, 0.05, low));
                p.set(BODY, 0.42 * low - 0.06, 0.05 * sin(b / 8), 0);
                p.set(HEAD, mix(-0.35, 0.50, low), 0.10 * sin(b / 8), 0);
            }
            case 95 -> { // a slow turn, the arms trail behind it like cloth
                double q = b / 16 - Math.floor(b / 16), v = 0.5 - 0.5 * Math.cos(q * TAU);
                p.turn = (float) (TAU * (q - Math.sin(q * TAU) / TAU) * m);
                arm(p, m, 0.35 + 0.25 * v, -0.35 * v, 0.25 + 1.10 * v + 0.10 * one); arm(p, -m, 0.35 + 0.65 * v, 0.55 * v, 0.20 + 0.55 * v + 0.10 * two);
                p.set(HEAD, 0.10 - 0.25 * v, 0.40 * m * v, 0.12 * m * v);
                p.set(BODY, 0, 0.25 * m * v, 0);
                leg(p, m, -0.22 * v, 0.10); leg(p, -m, 0.12 * v, 0.06);
                p.lean = (float) (0.09 * v * m); p.up = (float) (0.05 * v);
            }
            case 96 -> { // plays a piano that is not there
                double s = sin(b / 8);
                arm(p, 1, 1.15 - 0.22 * one, 0.10 + 0.25 * tune, 0.14); arm(p, -1, 1.15 - 0.22 * two, 0.10 - 0.25 * tune, 0.14);
                p.set(BODY, 0.16 + 0.06 * say, 0.12 * tune, 0);
                p.set(HEAD, 0.30 - 0.30 * Math.max(0, tune) + 0.10 * say, 0.20 * tune, 0.12 * s);
                p.lean = (float) (0.09 * s); p.side = (float) (0.06 * s);
                legs(p, 0.10, -0.10, 0.10);
            }
            default -> { // hides the face in the hands, slowly looks out again
                double open = smooth((sin(b / 16) + 0.2) / 0.8);
                arm(p, 1, mix(2.20, 0.60, open), mix(0.58, -0.10, open), 0.10 + 0.25 * open); arm(p, -1, mix(2.20, 0.60, open), mix(0.58, -0.10, open), 0.10 + 0.25 * open);
                p.set(HEAD, mix(0.55, -0.20, open) + 0.08 * say, 0.12 * sin(b / 8), 0);
                p.set(BODY, mix(0.24, 0, open), 0, 0);
                p.lean = (float) (0.06 * sin(b / 8)); p.side = (float) (0.05 * sin(b / 8));
                legs(p, 0.04, -0.04, 0.07);
            }
        }
    }
}
