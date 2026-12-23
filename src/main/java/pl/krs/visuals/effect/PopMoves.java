package pl.krs.visuals.effect;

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

/** Moves of the king of pop for the live edit: sharp isolations, glides and freezes on the beat, phrases of four or eight. b, w, one and two as in {@link RapMoves}. */
final class PopMoves {
    static final int FIRST = 98, COUNT = 10;
    static final int[] KING = {98, 99, 100, 101, 102, 103, 104, 105, 106, 107}, GROOVE = {98, 100, 101, 103, 104, 105};
    private static final double TAU = Math.PI * 2;

    private PopMoves() {}

    /** Whether the whole body is needed, so the arms of another move would spoil it. */
    static boolean whole(int which) { return which == 98 || which == 99 || which == 100 || which == 105 || which == 107; }

    private static void legs(DancePose p, double right, double left, double wide) { leg(p, 1, right, wide); leg(p, -1, left, wide); }

    static void move(int which, double b, double w, int seed, double one, double two, double tune, DancePose p) {
        double m = seed % 2 == 0 ? 1 : -1, h = hit(b), say = Math.max(one, two), f = b - Math.floor(b), air = Math.sin(Math.PI * f);
        switch (which) {
            case 98 -> { // moonwalk: the feet walk forward, the floor slides him back
                double q = b - Math.floor(b / 8) * 8, glide = smooth(q / 3.5) * (1 - smooth((q - 4) / 3.5));
                p.ahead = (float) (0.8 * Math.min(w, 1.1) * (1 - 2 * glide));
                // half a turn in the middle, and back to the front on the last beat, so the phrase can start over
                p.turn = (float) (Math.PI * (smooth((q - 3.5) / 0.5) + smooth((q - 7.5) / 0.45)) * m);
                double s = flip(b, 0.5), step = (s + 1) * 0.5;
                // one leg straight sliding back, the other on its toe, swapped every beat
                legs(p, mix(0.22, -0.34, step), mix(-0.34, 0.22, step), 0.06);
                p.up = (float) (-0.06 + 0.05 * h);
                arm(p, m, 0.30 + 0.28 * (0.5 - step), 0.08, 0.16); arm(p, -m, 0.30 + 0.28 * (step - 0.5), 0.08, 0.16);
                p.set(HEAD, 0.06 + 0.10 * h, 0.12 * m, 0.06 * m);
                p.set(BODY, 0.05, 0.08 * s, 0);
            }
            case 99 -> { // the whole straight body leans to the front around its feet, a hand at the hat
                double lean = 0.7 * Math.min(w, 1.15) * held(b, 8, 1.0, 3.0), idle = 1 - lean;
                p.flip = (float) lean;
                // flip rolls around the middle, so the feet are brought back to where they stood
                p.up = (float) (-0.9 * (1 - Math.cos(lean)));
                p.ahead = (float) (0.9 * Math.sin(lean));
                arm(p, m, mix(0.15, 2.75, lean), mix(0.05, 0.55, lean), 0.10);
                arm(p, -m, 0.10, 0, 0.12);
                legs(p, 0, 0, 0.03);
                p.set(HEAD, -0.12 * lean + 0.10 * idle * h, 0, 0);
                p.set(BODY, 0.10 * idle, 0, 0);
                p.up -= (float) (0.06 * idle * h);
            }
            case 100 -> { // three fast turns in two beats, then a freeze on the toes with an arm to the sky
                double q = b - Math.floor(b / 4) * 4, rise = Fx.part(q, 0.15, 2.0),
                       freeze = smooth(Fx.part(q, 2.0, 2.2)) * (1 - smooth(Fx.part(q, 3.6, 3.9)));
                p.turn = (float) (TAU * 3 * smooth(rise) * m);
                p.up = (float) (0.12 * freeze - 0.08 * Math.sin(Math.PI * rise) - 0.02 * h);
                arm(p, m, mix(1.15, 3.0, freeze), mix(0.90, 0, freeze), mix(0.10, 0.15, freeze));
                arm(p, -m, mix(1.15, 0.55, freeze), mix(0.90, 0.50, freeze), 0.10);
                leg(p, m, 0.35 * (1 - freeze), 0.10); leg(p, -m, 0, 0.06);
                p.set(HEAD, -0.25 * freeze + 0.12 * (1 - freeze) * h, 0, 0.10 * m * freeze);
                p.set(BODY, 0.05, 0, 0);
            }
            case 101 -> { // a side kick under the hand at the hat brim, then everything snaps back
                double q = b - Math.floor(b / 4) * 4, kick = Math.sin(Math.PI * Fx.part(q, 0.6, 1.15)),
                       snap = Math.sin(Math.PI * Fx.part(q, 1.15, 1.65));
                leg(p, m, 0.15 + 0.30 * kick, 0.10 + 1.15 * kick);
                leg(p, -m, 0, 0.12);
                arm(p, m, 2.85, 0.50, 0.10);
                arm(p, -m, 0.90 - 0.75 * kick + 0.35 * snap, 0.20, 0.30 + 0.35 * kick);
                p.lean = (float) (-0.14 * m * (kick - 0.9 * snap));
                p.side = (float) (-0.10 * m * kick * w);
                p.set(BODY, 0.05 + 0.12 * kick, -0.18 * m * kick, 0);
                p.set(HEAD, 0.10, 0.15 * m, 0.12 * m);
                p.up = (float) (-0.03 * kick + 0.05 * snap);
            }
            case 102 -> { // zombie march: claws to one side and the other, stamps, the head tilted
                double s = flip(b, 0.5), stomp = Math.pow(Math.abs(Math.sin(b * Math.PI)), 3);
                arm(p, 1, 1.45 + 0.10 * h, -0.45 * s, 0.08);
                arm(p, -1, 1.45 + 0.10 * h, 0.45 * s, 0.08);
                p.set(BODY, 0.10, 0.14 * s, 0.04 * s);
                p.set(HEAD, 0.18 + 0.10 * stomp, 0.28 * m, 0.22);
                legs(p, 0.45 * Math.max(0, s), 0.45 * Math.max(0, -s), 0.10);
                p.up = (float) (-0.02 - 0.09 * stomp);
                p.ahead = (float) (0.05 * sin(b / 2) * w);
                p.turn = (float) (0.20 * sin(b / 16));
            }
            case 103 -> { // the hips pop alone, a hand at the belt, one heel lifts with the knee on the beat
                double s = flip(b, 0.5);
                bounce(p, b, 0.4 * w, 0.12);
                p.set(BODY, 0.02, 0.18 * s, 0.05 * s);
                p.side = (float) (0.08 * s * w);
                p.ahead = (float) (0.05 * Math.sin(b * Math.PI) * m);
                arm(p, m, 0.95, 0.70, 0.05);
                arm(p, -m, 1.50 + 0.10 * say, 0, 0.55 + 0.15 * say);
                leg(p, m, 0.42 * h, 0.10);
                p.set(HEAD, 0.05 + 0.10 * h, -0.18 * m, 0.10 * m);
            }
            case 104 -> { // shoulder pops; both hands pull the jacket open and shut at the chest
                double open = Math.pow(Math.abs(Math.sin(b * Math.PI)), 1.2), s = flip(b, 0.5);
                arm(p, 1, 1.20 - 0.45 * open, 0.85 - 0.55 * open, 0.10 + 0.45 * open);
                arm(p, -1, 1.20 - 0.45 * open, 0.85 - 0.55 * open, 0.10 + 0.45 * open);
                p.set(BODY, 0.06, 0.10 * s, 0.14 * s);
                p.set(HEAD, 0.08 + 0.12 * h, -0.10 * s, 0.08 * s);
                p.up = (float) (-0.02 - 0.05 * h);
                legs(p, 0.08 * s, -0.08 * s, 0.15);
            }
            case 105 -> { // circle glide: the feet scissor on the spot, the whole figure turns slowly
                double s = Math.sin(b * Math.PI);
                legs(p, 0.28 * s, -0.28 * s, 0.08);
                p.turn = (float) (m * TAU * b / 32);
                arm(p, 1, 0.30 + 0.15 * s, 0.08, 0.18); arm(p, -1, 0.30 - 0.15 * s, 0.08, 0.18);
                p.set(HEAD, 0.04 + 0.08 * h, -0.30 * m, 0);
                p.set(BODY, 0.04, 0, 0.05 * s);
                p.up = (float) (-0.02 - 0.03 * h);
                p.lean = (float) (0.04 * s);
            }
            case 106 -> { // a wave from one hand, through the shoulders, to the other hand
                double ph = b * Math.PI, o1 = Math.max(0, Math.sin(ph) * m), o2 = Math.max(0, -Math.sin(ph) * m),
                       r = Math.sin(ph - Math.PI / 2) * m;
                arm(p, m, 0.15, 0.06, 0.20 + 0.85 * o1 + 0.10 * say);
                arm(p, -m, 0.15, 0.06, 0.20 + 0.85 * o2);
                p.set(BODY, 0.02, 0, 0.16 * r);
                p.set(HEAD, 0.10 + 0.10 * h, -0.25 * m, -0.10 * r);
                legs(p, 0, 0, 0.16);
                p.up = (float) (-0.02 - 0.03 * h);
                p.side = (float) (0.05 * r * w);
            }
            default -> { // 107: crouch, stomp, hands thrown open to the sky, chest up, head back, held
                double q = b - Math.floor(b / 8) * 8,
                       crouch = 1 - smooth((q - 1.2) / 0.4), stomp = Math.sin(Math.PI * Fx.part(q, 1.2, 1.7)),
                       sky = smooth((q - 1.7) / 0.35) * (1 - smooth((q - 6.2) / 0.6));
                p.up = (float) (-0.42 * crouch - 0.08 * stomp + 0.06 * sky - 0.02 * h * (1 - sky));
                p.set(BODY, 0.38 * crouch + 0.04 - 0.30 * sky, 0, 0);
                p.set(HEAD, 0.30 * crouch - 0.45 * sky, 0, 0);
                arm(p, 1, mix(1.05 - 0.50 * crouch, 2.95, sky), 0.85 - 0.95 * sky, 0.10 + 0.55 * sky);
                arm(p, -1, mix(1.05 - 0.50 * crouch, 2.95, sky), 0.85 - 0.95 * sky, 0.10 + 0.55 * sky);
                legs(p, 0.55 * crouch, 0.55 * crouch, 0.28 * crouch + 0.05);
                p.turn = (float) (0.15 * m * sky);
            }
        }
    }
}
