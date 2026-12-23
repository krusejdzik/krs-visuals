package pl.krs.visuals.effect;

import java.util.Locale;
import java.util.regex.Pattern;

import static pl.krs.visuals.effect.DancePose.*;
import static pl.krs.visuals.effect.RapMoves.arm;
import static pl.krs.visuals.effect.RapMoves.hit;
import static pl.krs.visuals.effect.RapMoves.leg;
import static pl.krs.visuals.effect.RapMoves.mix;
import static pl.krs.visuals.effect.RapMoves.sin;
import static pl.krs.visuals.effect.RapMoves.smooth;

/** Short gestures laid over a move of the live edit: the answer to a fast roll of notes ("ratatata") or to a word. Hands only, nothing is held in them. */
final class Gestures {
    static final int RIFLE = 0, PISTOLS = 1, ONE_HAND = 2, WHEEL = 3, BLAST = 4, MONEY = 5, PLANE = 6, TEARS = 7, PHONE = 8, HEART = 9, CROWN = 10, DRUMS = 11, YOU = 12, HUSH = 13, COLD = 14, TURNTABLE = 15, COUNT = 16;
    static final int[] ROLL = {RIFLE, PISTOLS, RIFLE, ONE_HAND, DRUMS}, CLUB_ROLL = {DRUMS, TURNTABLE, PISTOLS}, FILL = {YOU, HUSH, CROWN, BLAST, TURNTABLE, MONEY, PLANE};

    private record Word(Pattern is, int gesture) {}
    private static Word word(String is, int g) { return new Word(Pattern.compile("^(?:" + is + ").*"), g); }
    /** The beginnings of words that ask for a gesture; Polish and English. */
    private static final Word[] WORDS = {
            word("r+a+t+a|t+r+a+t+a|b+r{2,}|g+r+a+h|g+r{3,}|tra+ta|dra+ta|strzel|kul[ei]|serie\\b|shoot|shot|bullet|glock|gun", RIFLE),
            word("pif|paf|pow|bang|pew", PISTOLS), word("skr+t|skrr|wrum|vroom|drift|fur[aąęy]\\b|auto\\b|autem|bmw|merc|beem|ferrari|porsche|whip\\b", WHEEL),
            word("boom|bum\\b|bomb|wybuch|explo", BLAST), word("money|cash|hajs|kas[aąęy]\\b|siano|flot[aąęy]\\b|pieni|dollar|euro\\b|racks|bands\\b", MONEY),
            word("lec[eę]\\b|lecimy|lataj|latam|fly|flight|samolot|skrzyd|wings", PLANE), word("łz[ayę]|płacz|cry|tear", TEARS), word("telefon|dzwoni|phone|call", PHONE),
            word("serc|heart|kocha|love", HEART), word("kr[oó]l|koron|king|crown", CROWN), word("cii|ciszej|cicho|shh|hush|quiet", HUSH), word("zimn|mr[oó]z|cold|ice\\b|lód", COLD)};

    private Gestures() {}

    /** The gesture for a word of the song, or -1. */
    static int of(String word) {
        String s = word.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "");
        if (s.length() < 2) return -1;
        for (Word w : WORDS) if (w.is.matcher(s).matches()) return w.gesture;
        return -1;
    }

    static boolean shoots(int which) { return which >= RIFLE && which <= ONE_HAND; }

    /**
     * Changes the pose towards the gesture. t counts beats from its beginning, k is how much of it there is (0-1), shot jumps to 1 with every shot of the right
     * and the left hand and falls, m is the side.
     */
    static void lay(int which, double t, double beat, double k, double right, double left, double one, double two, double m, DancePose p) {
        double h = hit(beat), say = Math.max(one, two);
        DancePose g = LAID;
        g.clear();
        g.copy(p);
        switch (which) {
            case RIFLE -> { // both hands on it, sweeps over the whole room, every shot kicks into the shoulder
                double kick = Math.max(right, left), sweep = Math.sin(t * 0.9) * 0.75 * m;
                arm(g, m, 1.50 + 0.10 * kick, 0.22, 0.10); arm(g, -m, 1.52 + 0.16 * kick, 0.62, 0);
                g.turn += (float) sweep;
                g.set(BODY, 0.16 - 0.12 * kick, -0.30 * m, 0);
                g.set(HEAD, 0.10 - 0.06 * kick, 0.10 * m, 0.14 * m);
                g.ahead -= (float) (0.07 * kick); g.up -= 0.08f;
                leg(g, -m, 0.38, 0.14); leg(g, m, -0.38, 0.14);
            }
            case PISTOLS -> { // one in each hand, in turns
                arm(g, 1, 1.50 + 0.42 * right, 0.08, 0.14); arm(g, -1, 1.50 + 0.42 * left, 0.08, 0.14);
                g.set(BODY, 0.05 - 0.08 * Math.max(right, left), 0.20 * (left - right), 0);
                g.set(HEAD, 0.05, 0.35 * Math.sin(t * 1.3), 0);
                g.turn += (float) (0.55 * Math.sin(t * 0.8) * m); g.lean += (float) (0.06 * (right - left));
                leg(g, 1, 0.05, 0.26); leg(g, -1, -0.05, 0.26);
            }
            case ONE_HAND -> { // one hand, held flat, the body leans away from it
                double kick = Math.max(right, left);
                arm(g, m, 1.62 + 0.40 * kick, 0.05, 0.12); g.roll[m > 0 ? RIGHT_ARM : LEFT_ARM] += (float) (0.10 * m);
                arm(g, -m, 0.30, 0.45, 0.30);
                g.set(BODY, -0.05, -0.45 * m, 0); g.set(HEAD, 0.10, 0.20 * m, 0.22 * m);
                g.lean -= (float) (0.12 * m); g.turn += (float) (0.35 * Math.sin(t * 0.7));
            }
            case WHEEL -> { // hands on a wheel, a long bend and a snap back
                double s = Math.sin(t * Math.PI / 2) * m;
                arm(g, 1, 1.45 + 0.42 * s, 0.22, 0.05); arm(g, -1, 1.45 - 0.42 * s, 0.22, 0.05);
                g.lean += (float) (0.30 * s); g.side += (float) (0.22 * s); g.turn -= (float) (0.35 * s);
                g.set(BODY, 0.02, 0.12 * s, 0); g.set(HEAD, 0.05, 0.25 * s, -0.12 * s); g.up -= 0.10f;
            }
            case BLAST -> { // everything into the fists, then it goes off
                double go = smooth((t - 0.85) / 0.2), in = smooth(t / 0.5) * (1 - go), out = go * (1 - 0.35 * smooth((t - 1.4) / 0.6));
                arm(g, 1, mix(1.35, 1.75, go), 0.75 * in - 0.45 * out, 0.10 + 1.0 * out); arm(g, -1, mix(1.35, 1.75, go), 0.75 * in - 0.45 * out, 0.10 + 1.0 * out);
                g.set(BODY, 0.38 * in - 0.18 * out, 0, 0); g.set(HEAD, 0.45 * in - 0.35 * out, 0, 0);
                g.up += (float) (-0.16 * in + 0.14 * out); leg(g, 1, 0, 0.12 + 0.35 * out); leg(g, -1, 0, 0.12 + 0.35 * out);
            }
            case MONEY -> { // one hand holds the pile, the other sends the notes off
                double f = t * 2 - Math.floor(t * 2), flick = f < 0.35 ? smooth(f / 0.35) : 1 - smooth((f - 0.35) / 0.65);
                arm(g, -m, 1.55, 0.35, 0.05); arm(g, m, 1.75 - 0.10 * flick, 0.75 - 0.85 * flick, 0.05);
                g.set(HEAD, -0.08, 0.35 * m * flick, 0.08 * m); g.lean += (float) (0.08 * sin(t / 4)); g.yaw[BODY] = (float) (-0.15 * m);
            }
            case PLANE -> { // wings, and a slow bend
                double s = Math.sin(t * Math.PI / 4) * m;
                arm(g, 1, 0.10, 0, 1.50 + 0.38 * s); arm(g, -1, 0.10, 0, 1.50 - 0.38 * s);
                g.lean += (float) (0.32 * s); g.turn += (float) (0.6 * s); g.set(HEAD, -0.25, 0.25 * s, 0); g.set(BODY, 0.22, 0, 0); g.up += (float) (0.06 + 0.04 * sin(t / 2));
            }
            case TEARS -> { // wipes one eye
                double w = Math.sin(t * Math.PI) * 0.14;
                arm(g, m, 2.10, 0.50 + w, 0.08); arm(g, -m, 0.10, 0, 0.08);
                g.set(HEAD, 0.42, 0.10 * m, 0.10 * m); g.pitch[BODY] += 0.08f;
            }
            case PHONE -> { // a phone at the ear
                arm(g, m, 2.45, 0.42, 0.42); g.set(HEAD, 0.12 + 0.12 * h, 0.12 * m, 0.24 * m); arm(g, -m, 0.75 + 0.5 * say, -0.25, 0.30);
            }
            case HEART -> { // both hands on the heart, then towards you
                double go = smooth((t - 1.0) / 0.6);
                arm(g, 1, mix(1.12, 1.50, go), mix(0.90, -0.10, go), 0.05); arm(g, -1, mix(1.02, 1.50, go), mix(0.90, -0.10, go), 0.05);
                g.set(HEAD, mix(0.32, -0.08, go), 0.08 * m, 0.10 * m); g.ahead += (float) (0.12 * go); g.pitch[BODY] = (float) mix(0.14, 0, go);
            }
            case CROWN -> { // puts a crown on, slowly, chin up
                double on = smooth(t / 0.9);
                arm(g, 1, mix(1.6, 2.72, on), 0.48, 0.38); arm(g, -1, mix(1.6, 2.72, on), 0.48, 0.38);
                g.set(HEAD, -0.16 * on, 0.3 * Math.sin(t), 0); g.set(BODY, -0.08, 0, 0);
            }
            case DRUMS -> { // sticks in both hands, the notes are the strokes
                arm(g, 1, 1.75 - 0.75 * Math.max(right, one), 0.30, 0.10); arm(g, -1, 1.75 - 0.75 * Math.max(left, two), 0.30, 0.10);
                g.set(BODY, 0.20, 0.14 * (right - left), 0); g.set(HEAD, 0.25 + 0.2 * h, 0.2 * (left - right), 0); g.up -= 0.06f;
            }
            case YOU -> { // points: at you, and up
                double up = smooth((t - 1.4) / 0.4);
                arm(g, m, mix(1.52, 2.95, up) + 0.10 * say, 0.12, 0.05); g.set(HEAD, mix(0.12, -0.35, up), -0.05 * m, 0.08 * m);
                g.ahead += (float) (0.16 * (1 - up)); g.yaw[BODY] = (float) (-0.35 * m * (1 - up));
            }
            case HUSH -> { // a finger on the lips, the other hand calms everybody down
                arm(g, m, 2.02, 0.60, 0.02); arm(g, -m, 1.15 - 0.20 * Math.sin(t * Math.PI), -0.10, 0.25);
                g.set(HEAD, 0.15, 0.25 * Math.sin(t * 1.5), 0.06 * m); g.up -= 0.08f; g.set(BODY, 0.18, 0, 0);
            }
            case COLD -> { // shivers with folded arms
                double s = Math.sin(t * 9 * Math.PI) * 0.035;
                arm(g, 1, 1.18, 0.95, 0); arm(g, -1, 1.05, 0.95, 0);
                g.set(BODY, 0.18, s, 0); g.set(HEAD, 0.28, s * 2, 0); g.side += (float) (s * 0.4);
            }
            default -> { // two records
                double s = Math.sin(t * 2 * Math.PI);
                arm(g, 1, 1.10, 0.10 + 0.22 * s, 0.05); arm(g, -1, 1.10, 0.10 - 0.22 * Math.sin(t * Math.PI), 0.05);
                g.set(BODY, 0.20, 0.10 * s, 0); g.set(HEAD, 0.30 * h, 0.35 * m, 0.10 * m);
            }
        }
        p.mix(g, (float) k);
    }

    private static final DancePose LAID = new DancePose();
}
