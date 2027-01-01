package pl.krs.visuals.effect;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import pl.krs.visuals.render.Bendy;
import pl.krs.visuals.render.Fx;
import pl.krs.visuals.render.Joints;
import pl.krs.visuals.util.Lang;

import java.util.List;

import static pl.krs.visuals.effect.DancePose.*;
import static pl.krs.visuals.effect.RapMoves.arm;
import static pl.krs.visuals.effect.RapMoves.leg;
import static pl.krs.visuals.effect.RapMoves.mix;
import static pl.krs.visuals.effect.RapMoves.smooth;

/** The emotes of the wheel: how the figure stands t seconds after the beginning. Coming in and going out is done by {@link Emotes}. */
public final class EmoteMoves {
    /**
     * lasts is in seconds, 0 goes on until the player moves. walk: only the upper body takes part, so it works while running too.
     * still is the moment that says the most, for the picture on the wheel; size is how much of its frame the figure may take there.
     */
    public record Emote(String name, double lasts, boolean walk, double still, double size) {}

    private static Emote e(String name, double lasts, boolean walk, double still, double size) { return new Emote(name, lasts, walk, still, size); }

    /** Four pages of eight; the names are config keys. */
    public static final List<Emote> ALL = List.of(
            e("Wave", 2.6, true, 0.35, 1), e("Bow", 2.4, false, 1.1, 1), e("Salute", 2.3, true, 0.8, 1), e("Clap", 3.2, true, 0.16, 1),
            e("Yes", 1.9, true, 0.15, 1), e("No", 2.1, true, 0.3, 1), e("Point", 2.6, true, 0.9, 1), e("Come here", 2.6, true, 0.3, 1),
            e("Cheer", 3.5, false, 0.22, 0.86), e("Laugh", 3.4, false, 0.7, 1), e("Victory", 3.2, false, 1.6, 0.92), e("Flex", 3.5, false, 0.65, 1),
            e("Love", 3.0, true, 0.6, 1), e("Blow a kiss", 2.6, true, 1.35, 1), e("Hug", 3.2, false, 0.45, 1), e("Backflip", 1.45, false, 0.66, 0.74),
            e("Cry", 4.2, false, 1.0, 1), e("Sad", 0, false, 2.6, 1.25), e("Angry", 3.2, false, 0.2, 1), e("Facepalm", 2.8, true, 1.2, 1),
            e("Scared", 3.6, false, 0.7, 1), e("Shrug", 1.9, true, 0.8, 1), e("Shy", 3.4, false, 0.8, 1), e("Yawn", 3.6, false, 1.3, 0.92),
            e("Sit", 0, false, 1.0, 1.35), e("Lie down", 0, false, 1.0, 0.95), e("Sleep", 0, false, 1.0, 0.95), e("Meditate", 0, false, 1.0, 1.25),
            e("Push-ups", 0, false, 0.0, 0.95), e("Jumping jacks", 0, false, 0.36, 0.86), e("Zombie", 0, true, 0.4, 1), e("Disco", 0, false, 0.1, 0.95));
    public static final String[][] PAGES = {{"Gesty", "Gestures"}, {"Radość", "Joy"}, {"Emocje", "Emotions"}, {"Zabawa", "Fun"}};
    public static String page(int i) { return Lang.t(PAGES[i][0], PAGES[i][1]); }
    public static final int EACH = 8;

    static final int WAVE = 0, BOW = 1, SALUTE = 2, CLAP = 3, YES = 4, NO = 5, POINT = 6, COME = 7, CHEER = 8, LAUGH = 9, VICTORY = 10, FLEX = 11, LOVE = 12, KISS = 13, HUG = 14, BACKFLIP = 15,
            CRY = 16, SAD = 17, ANGRY = 18, FACEPALM = 19, SCARED = 20, SHRUG = 21, SHY = 22, YAWN = 23, SIT = 24, LIE = 25, SLEEP = 26, MEDITATE = 27, PUSH_UPS = 28, JACKS = 29, ZOMBIE = 30, DISCO = 31;
    private static final int[] DANCES = {64, 66, 61, 67};
    private static final double TAU = Math.PI * 2, HALF = Math.PI / 2;

    private EmoteMoves() {}

    /** The place of an emote in {@link #ALL}, or -1. */
    public static int find(String name) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).name.equals(name)) return i;
        return -1;
    }

    /** The upper body leans forward from the hips, the legs stay under it. */
    private static void bend(DancePose p, double a) {
        p.flip = (float) a;
        p.up += (float) (-0.15 * (1 - Math.cos(a)));
        p.ahead += (float) (0.15 * Math.sin(a));
        p.pitch[RIGHT_LEG] -= (float) a;
        p.pitch[LEFT_LEG] -= (float) a;
    }
    private static void legs(DancePose p, double right, double left, double wide) { leg(p, 1, right, wide); leg(p, -1, left, wide); }
    private static void arms(DancePose p, double lift, double in, double out) { arm(p, 1, lift, in, out); arm(p, -1, lift, in, out); }
    /**
     * Brings a hand to a point and bends the elbow as far as that needs. Pixels of the game's model: x to the left of the figure, y down from the neck, the front at -z;
     * the shoulders are at (-5, 2, 0) and (5, 2, 0). The elbow goes to the side given by ex, ey, ez.
     */
    static void reach(DancePose p, int side, double x, double y, double z, double ex, double ey, double ez) {
        int hand = side > 0 ? 0 : 1;
        Vector3d to = new Vector3d(x + 5 * side, y - 2 + p.lift[hand], z + p.fore[hand]), local = new Vector3d();
        double low = 0, high = 2.35, far = to.length();
        for (int i = 0; i < 24; i++) {
            double b = (low + high) / 2;
            if (palm(side, b, local).length() > far) low = b; else high = b;
        }
        double b = (low + high) / 2;
        palm(side, b, local);
        // the arm as it is made and as it should stand: along the hand, towards the elbow, across both
        Vector3d a1 = new Vector3d(local).normalize(), a2 = across(new Vector3d(0, 4, 2), a1), a3 = new Vector3d(a1).cross(a2);
        Vector3d b1 = to.normalize(), b2 = across(new Vector3d(ex, ey, ez), b1), b3 = new Vector3d(b1).cross(b2);
        double m20 = b1.z * a1.x + b2.z * a2.x + b3.z * a3.x, m21 = b1.z * a1.y + b2.z * a2.y + b3.z * a3.y, m22 = b1.z * a1.z + b2.z * a2.z + b3.z * a3.z;
        double m00 = b1.x * a1.x + b2.x * a2.x + b3.x * a3.x, m10 = b1.y * a1.x + b2.y * a2.x + b3.y * a3.x;
        double yaw = Math.asin(Math.max(-1, Math.min(1, -m20))), pitch = Math.atan2(m21, m22), roll = Math.atan2(m10, m00);
        // the same turn written the other way, if that is the shorter road from the hanging arm
        double pitch2 = pitch > 0 ? pitch - Math.PI : pitch + Math.PI, yaw2 = (yaw > 0 ? Math.PI : -Math.PI) - yaw, roll2 = roll > 0 ? roll - Math.PI : roll + Math.PI;
        if (Math.abs(pitch2) + Math.abs(yaw2) + Math.abs(roll2) < Math.abs(pitch) + Math.abs(yaw) + Math.abs(roll)) { pitch = pitch2; yaw = yaw2; roll = roll2; }
        int part = side > 0 ? RIGHT_ARM : LEFT_ARM;
        p.set(part, pitch, yaw, roll);
        p.bend[part] = (float) b;
    }
    /** The middle of the hand of an arm that hangs down with this elbow. */
    private static Vector3d palm(int side, double b, Vector3d out) { return out.set(-side, 4 + 5 * Math.cos(b) - 2 * Math.sin(b), 2 - 5 * Math.sin(b) - 2 * Math.cos(b)); }
    private static Vector3d across(Vector3d v, Vector3d axis) { return v.sub(new Vector3d(axis).mul(v.dot(axis))).normalize(); }

    private static void shoulder(DancePose p, int side, double lift, double fore) { p.lift[side > 0 ? 0 : 1] = (float) lift; p.fore[side > 0 ? 0 : 1] = (float) fore; }

    /** From the hanging arm (k 0) to a point (k 1). */
    private static void raise(DancePose p, int side, double k, double x, double y, double z, double ex, double ey, double ez) {
        reach(p, side, mix(-6 * side, x, k), mix(10.6, y, k), mix(-0.6, z, k), mix(-0.2 * side, ex, k), mix(0, ey, k), mix(1, ez, k));
    }
    /** The same with a point given on the head, which has been posed before: the hand stays on it when it nods. */
    private static void face(DancePose p, int side, double k, double x, double y, double z, double ex, double ey, double ez) {
        Vector3d v = new Vector3d(x, y, z).rotateX(p.pitch[HEAD]).rotateY(p.yaw[HEAD]).rotateZ(p.roll[HEAD]);
        raise(p, side, k, v.x, v.y, v.z, ex, ey, ez);
    }
    /** Emotes with hands at the head or a head that tells the story: it does not follow the look of the player meanwhile. */
    static boolean nearFace(int which) { return which == SALUTE || which == FLEX || which == SAD || which == FACEPALM || which == CRY || which == KISS || which == SCARED; }

    /** Up between a and b, down between c and d. */
    private static double held(double t, double a, double b, double c, double d) { return smooth((t - a) / (b - a)) * (1 - smooth((t - c) / (d - c))); }

    static void pose(int which, double t, DancePose p) {
        p.clear();
        double breath = Math.sin(t * 1.9);
        legs(p, 0, 0, 0.04);
        arms(p, 0.03 * breath, 0, 0.07 + 0.02 * breath);
        switch (which) {
            case WAVE -> {
                arm(p, 1, 0.12, 0, 2.58 + 0.34 * Math.sin(t * 12));
                p.set(HEAD, -0.05, 0, 0.13);
                p.set(BODY, 0, 0, 0.02);
            }
            case BOW -> {
                double a = held(t, 0.05, 0.75, 1.55, 2.2);
                bend(p, 1.05 * a);
                arm(p, 1, 1.15 * a, 1.0 * a, 0.07); arm(p, -1, -0.75 * a, 0.35 * a, 0.12 + 0.15 * a);
                p.set(HEAD, 0.30 * a, 0, 0);
            }
            case SALUTE -> {
                double off = smooth((t - 1.75) / 0.22), snap = Fx.pop(t / 0.28);
                // the fingers touch the brow from the side, the elbow points away: the face stays free
                double go = Math.min(1.03, snap) * (1 - off);
                p.set(HEAD, -0.02, 0.12 * go, 0); p.set(BODY, -0.04, 0, 0);
                shoulder(p, 1, 1.6 * go, 0.6 * go);
                face(p, 1, go, -6.0, -4.9, -5.2, -1, -0.10, 0.45);
                arm(p, -1, 0, 0, 0.02);
            }
            case CLAP -> {
                double c = 0.5 + 0.5 * Math.cos(t * TAU * 3.1);
                arms(p, 1.42 + 0.05 * c, 0.12 + 0.44 * c, 0.02);
                p.set(HEAD, 0.06 * c, 0, 0.10 * Math.sin(t * 3));
            }
            case YES -> {
                double n = Math.sin(t * 10.5);
                p.set(HEAD, 0.10 + 0.30 * n, 0, 0);
                arm(p, 1, 1.35 + 0.16 * n, 0.15, 0.10);
            }
            case NO -> {
                double n = Math.sin(t * 9.5);
                p.set(HEAD, 0.04, 0.55 * n, 0);
                arm(p, 1, 1.95, 0.05 - 0.28 * n, 0.12); arm(p, -1, 0.10, 0, 0.12);
            }
            case POINT -> {
                double go = Fx.pop(t / 0.32), jab = Math.max(0, Math.sin((t - 0.9) * 7)) * held(t, 0.9, 1.0, 1.8, 1.9);
                arm(p, 1, 1.56 * go + 0.10 * jab, 0.06, 0.04);
                arm(p, -1, 0.05, 0, 0.16);
                p.set(BODY, 0, -0.24 * go, 0); p.set(HEAD, 0.02, 0, 0.06);
            }
            case COME -> {
                double c = 0.5 - 0.5 * Math.cos(t * TAU * 1.5);
                arm(p, 1, 1.30 + 1.05 * c, 0.30 * c, 0.08);
                p.set(HEAD, -0.10 * c, 0, 0.16); p.set(BODY, 0, -0.12, 0);
            }
            case CHEER -> {
                double f = t * 2.2 - Math.floor(t * 2.2), air = Math.sin(Math.PI * Fx.part(f, 0.12, 0.88));
                p.up = (float) (0.42 * air);
                legs(p, -0.25 * air, 0.45 * air, 0.06 + 0.22 * air);
                arm(p, 1, 0, 0, 2.62 + 0.25 * Math.sin(t * 14)); arm(p, -1, 0, 0, 2.62 - 0.25 * Math.sin(t * 14));
                p.set(HEAD, -0.28, 0, 0.08 * Math.sin(t * 6.9));
            }
            case LAUGH -> {
                double shake = Math.sin(t * 24), down = held(t, 1.2, 1.7, 2.7, 3.2);
                bend(p, mix(-0.20, 0.62, down) + 0.035 * shake);
                arms(p, 0.98 + 0.06 * shake, 0.80, 0.02);
                if (down > 0) arm(p, 1, mix(0.98, 0.75 + 0.75 * Math.max(0, Math.sin(t * 11)), down), mix(0.80, 0.1, down), 0.06);
                p.set(HEAD, mix(-0.42, 0.25, down) + 0.07 * shake, 0, 0.10 * Math.sin(t * 5));
                p.up += (float) (0.012 * shake);
            }
            case VICTORY -> {
                double q = Fx.part(t, 0.15, 0.95), air = Math.sin(Math.PI * q), done = Fx.pop((t - 0.9) / 0.3);
                p.turn = (float) (TAU * smooth(q));
                p.up = (float) (0.62 * air - 0.08 * held(t, 0, 0.1, 0.12, 0.25));
                arm(p, 1, mix(1.2, 3.02 + 0.07 * Math.sin(t * 9), Fx.clamp(done)), mix(0.7, 0, Fx.clamp(done)), 0.06); arm(p, -1, mix(1.2, 0.35, Fx.clamp(done)), mix(0.7, 0.55, Fx.clamp(done)), 0.35 * done);
                legs(p, 0.3 * air, -0.2 * air, 0.06 + 0.14 * Fx.clamp(done));
                p.set(HEAD, -0.32 * Fx.clamp(done), 0, 0); p.set(BODY, -0.04 * done, 0, 0);
            }
            case FLEX -> {
                // both arms up and tensed twice, then one alone with the other hand on the hip and an admiring look
                double up = Fx.pop(t / 0.34), one = smooth((t - 1.75) / 0.35);
                double tense = Math.pow(Math.max(0, Math.sin((t - 0.45) * TAU * 1.25)), 0.7) * smooth((t - 0.4) / 0.1);
                p.set(HEAD, mix(-0.10, 0.02, one), 0.72 * one, 0.10 * one); p.set(BODY, -0.05 * up, 0, 0);
                shoulder(p, 1, 0.9 * Math.min(1, up), 0); shoulder(p, -1, 0.9 * Math.min(1, up) * (1 - one), 0);
                raise(p, 1, up, -9.6 + 1.0 * tense, -3.0 + 0.7 * tense, -0.8, -1, 0.25, 0);
                raise(p, -1, up, mix(9.6 - 1.0 * tense, 5.2, one), mix(-3.0 + 0.7 * tense, 8.4, one), mix(-0.8, -1.6, one), 1, mix(0.25, 0.1, one), mix(0, 0.55, one));
                p.swell[0] = (float) (0.05 + 0.24 * tense); p.swell[1] = (float) ((0.05 + 0.24 * tense) * (1 - one));
                p.lean = (float) (0.05 * one);
                p.up += (float) (-0.012 + 0.012 * tense);
                legs(p, 0, 0, 0.17);
            }
            case LOVE -> {
                double go = smooth((t - 1.35) / 0.55), beat = Math.pow(Math.max(0, Math.sin(t * TAU * 1.25)), 6);
                arm(p, 1, mix(1.28 + 0.10 * beat, 1.50, go), mix(0.85, -0.16, go), 0.04); arm(p, -1, mix(1.14 + 0.10 * beat, 1.50, go), mix(0.85, -0.16, go), 0.04);
                p.set(HEAD, mix(0.22, -0.08, go), 0, 0.12);
            }
            case KISS -> {
                double go = smooth((t - 0.95) / 0.28);
                p.set(HEAD, mix(0.10, -0.06, go), 0, 0.10 + 0.08 * go); p.set(BODY, 0.04, -0.10 * go, 0);
                shoulder(p, 1, 0.8 * smooth(t / 0.32), 1.6 * smooth(t / 0.32));
                face(p, 1, smooth(t / 0.32), mix(-0.9, -3.4, go), mix(-0.6, 2.6, go), mix(-7.8, -10.6, go), -1, 0.7, 0);
            }
            case HUG -> {
                double shut = smooth((t - 0.75) / 0.45), sway = Math.sin((t - 1.1) * 3.4) * shut;
                arms(p, mix(1.45, 1.32, shut), mix(-0.95, 0.66, shut), 0.04);
                p.lean = (float) (0.09 * sway); p.side = (float) (-0.02 * sway);
                p.set(HEAD, mix(-0.12, 0.16, shut), 0, 0.24 * shut); p.set(BODY, 0.03, 0, 0);
            }
            case BACKFLIP -> {
                double crouch = held(t, 0, 0.22, 0.24, 0.36), q = Fx.part(t, 0.30, 1.02), air = Math.sin(Math.PI * q), land = held(t, 1.0, 1.08, 1.12, 1.42);
                p.up = (float) (1.05 * air - 0.16 * crouch - 0.14 * land);
                p.flip = (float) (-TAU * (q + 0.5 * Math.sin(q * TAU) / TAU));
                double tuck = Math.sin(Math.PI * Fx.part(t, 0.38, 0.98));
                legs(p, 1.35 * tuck + 0.25 * (crouch + land), 1.35 * tuck - 0.25 * (crouch + land), 0.05);
                arms(p, mix(2.7 * held(t, 0.22, 0.34, 0.42, 0.6) - 0.9 * crouch, 1.0, tuck) + 1.1 * land, 0, 0.12 + 0.25 * land);
                p.set(HEAD, -0.25 * tuck, 0, 0);
            }
            case CRY -> {
                double sob = Math.sin(t * 15) * (0.6 + 0.4 * Math.sin(t * 2.3)), w = Math.sin(t * 5.2);
                bend(p, 0.24 + 0.02 * sob);
                p.set(HEAD, 0.38 + 0.04 * sob, 0.10 * Math.sin(t * 1.7), 0);
                for (int s = 1; s >= -1; s -= 2) shoulder(p, s, 1.6, 2.0);
                for (int s = 1; s >= -1; s -= 2) face(p, s, smooth(t / 0.3), -2.4 * s + 0.4 * w, -3.6 + 0.6 * w * s, -8.7, -s, 0.7, 0);
                p.up += (float) (0.010 * sob);
            }
            case SAD -> {
                // the head drops, the legs give way, then he sits holding his knees and cries quietly
                double drop = smooth(t / 0.7), down = smooth((t - 0.45) / 1.0), slow = Math.sin(t * 1.5), hug = smooth((t - 1.0) / 0.6);
                double cycle = t % 5.2, sob = Math.pow(Math.max(0, Math.sin((cycle - 2.6) * TAU * 1.6)), 2) * held(cycle, 2.6, 2.7, 4.3, 4.5) * down, sigh = held(cycle, 0.3, 1.2, 1.5, 2.4) * hug;
                double a = 0.14 * drop + 0.26 * down + 0.02 * slow + 0.05 * sob - 0.06 * sigh;
                bend(p, a);
                p.up += (float) (-0.52 * down + 0.012 * sob); p.ahead -= (float) (0.10 * down);
                p.set(HEAD, 0.42 * drop + 0.22 * down + 0.03 * slow + 0.07 * sob - 0.24 * sigh, 0.10 * Math.sin(t * 0.7) * hug, 0.05 * drop);
                for (int i = RIGHT_LEG; i <= LEFT_LEG; i++) { p.pitch[i] = (float) (-a - 2.02 * down); p.bend[i] = (float) (2.05 * down); p.roll[i] = (i == RIGHT_LEG ? 1 : -1) * 0.03f; }
                raise(p, 1, 0.12 * drop + 0.88 * hug, -1.2, 9.0 - 0.4 * sob, -8.6, -1, 0.5, 0.2);
                raise(p, -1, 0.12 * drop + 0.88 * hug, 2.4, 7.8 - 0.4 * sob, -9.0, 1, 0.5, 0.2);
            }
            case ANGRY -> {
                double s = t * 2.6, f = s - Math.floor(s), up = Math.sin(Math.PI * Math.min(1, f * 1.25));
                boolean right = (long) Math.floor(s) % 2 == 0;
                bend(p, 0.17);
                p.pitch[right ? RIGHT_LEG : LEFT_LEG] -= (float) (0.80 * up);
                p.up += (float) (0.03 * up);
                double rage = Math.sin(t * 38) * 0.03;
                arm(p, 1, right ? -0.35 : 0.55, 0.15, 0.32 + rage); arm(p, -1, right ? 0.55 : -0.35, 0.15, 0.32 - rage);
                p.set(HEAD, 0.05, 0.22 * Math.sin(t * 8), rage);
            }
            case FACEPALM -> {
                // the hand swings out, the palm lands on the face, the head sinks into it and shakes; the other arm holds the elbow
                double swing = smooth(t / 0.24), hit = smooth((t - 0.26) / 0.13), after = Math.sin(Math.max(0, t - 0.39) * 15) * Math.exp(-Math.max(0, t - 0.39) * 6), rest = smooth((t - 0.5) / 0.35);
                p.set(HEAD, -0.12 * swing * (1 - hit) + 0.38 * hit + 0.16 * rest + 0.10 * after, 0.38 * hit + 0.14 * Math.sin((t - 0.9) * 3.6) * smooth((t - 0.9) / 0.4), 0);
                p.set(BODY, 0.07 * hit, 0, 0);
                shoulder(p, 1, 1.4 * hit, 1.6 * hit);
                face(p, 1, swing, mix(-8.5, -0.5, hit), mix(-5.0, -3.4, hit), mix(-10.0, -7.6, hit), -0.8, 1, -0.2);
                raise(p, -1, rest, -1.6, 8.6, -4.6, 1, 0.6, 0.2);
            }
            case SCARED -> {
                double shiver = Math.sin(t * 46) * 0.018, look = Math.sin(t * 2.4);
                bend(p, 0.22);
                p.side = (float) shiver;
                p.set(HEAD, 0.02 + shiver, 0.62 * Math.signum(look) * smooth(Math.abs(look) * 2.2), 0);
                double fright = smooth(t / 0.25), turned = p.yaw[HEAD];
                for (int s = 1; s >= -1; s -= 2) shoulder(p, s, 1.6 * fright, 1.2 * fright);
                // the hands stay before the chin while the eyes search
                for (int s = 1; s >= -1; s -= 2) raise(p, s, fright, -2.2 * s + 3 * turned * -1, 0.6 + 14 * shiver * s, -8.2, -s, 0.8, 0);
                p.roll[RIGHT_LEG] = -0.03f; p.roll[LEFT_LEG] = 0.03f;
                p.pitch[RIGHT_LEG] += (float) (2 * shiver); p.pitch[LEFT_LEG] -= (float) (2 * shiver);
            }
            case SHRUG -> {
                double a = held(t, 0.08, 0.38, 1.25, 1.75);
                arms(p, 0.95 * a, -0.75 * a, 0.10 + 0.22 * a);
                p.set(HEAD, -0.04 * a, 0, 0.30 * a);
            }
            case SHY -> {
                double s = Math.sin(t * 2.6);
                p.turn = (float) (0.26 * s);
                arms(p, 0.62, 0.58, 0);
                p.set(HEAD, 0.34, -0.30 * s, 0.14 * s); p.set(BODY, 0.03, 0, 0);
                p.set(RIGHT_LEG, -0.22 - 0.08 * Math.cos(t * 5.2), -0.35 + 0.25 * Math.sin(t * 5.2), 0.10);
            }
            case YAWN -> {
                double up = held(t, 0.2, 1.0, 1.9, 2.5), drop = smooth((t - 2.3) / 0.4);
                arm(p, 1, 0.1 * up, 0, 0.07 + 2.80 * up); arm(p, -1, 0.1 * up, 0, 0.07 + 2.55 * up);
                bend(p, -0.10 * up + 0.16 * drop);
                p.lean = (float) (0.10 * Math.sin((t - 0.8) * 2.6) * up);
                p.set(HEAD, -0.38 * up + 0.42 * drop, 0, 0.08 * up);
                p.up += (float) (0.03 * up);
            }
            case SIT -> {
                cross(p);
                p.up = -0.63f;
                arms(p, 0.72, 0.12, 0.10);
                p.set(HEAD, 0.05 + 0.02 * breath, 0.25 * Math.sin(t * 0.55), 0.04 * Math.sin(t * 0.8));
                p.set(BODY, 0.02 * breath, 0, 0);
            }
            case MEDITATE -> {
                cross(p);
                p.up = (float) (-0.63 + smooth(t / 1.6) * (0.36 + 0.06 * Math.sin(t * 1.3)));
                arms(p, 0.62, -0.30, 0.42);
                p.set(HEAD, 0.10 + 0.02 * breath, 0, 0);
            }
            case LIE -> { // on the back, hands under the head, one leg over the other
                p.flip = (float) -HALF; p.up = -0.77f;
                leg(p, 1, 0.34 + 0.07 * Math.sin(t * 3.2), -0.13); leg(p, -1, 0.02, 0.03);
                p.set(HEAD, 0.16, 0, 0);
                for (int s = 1; s >= -1; s -= 2) face(p, s, 1, -3.0 * s, -4.2, 7.4, -s, 0, 0.25);
            }
            case SLEEP -> { // on the side, drawn up a little
                p.lean = (float) HALF; p.up = 0.25f; p.side = -0.9f;
                legs(p, 0.62, 0.42, 0.02);
                p.set(HEAD, 0.18 + 0.03 * breath, 0, -0.10);
                face(p, 1, 1, -6.6, -3.2, -1.2, 0, 0.3, -1); reach(p, -1, -1.0, 5.5 + 0.2 * breath, -6.5, 0.6, 1, -0.4); p.set(BODY, 0.02 * breath, 0, 0);
            }
            case PUSH_UPS -> {
                double low = 0.5 - 0.5 * Math.cos(t * TAU * 0.75), a = mix(0.40, 0.10, low);
                p.flip = (float) (HALF - a);
                p.up = (float) (0.12 + 0.9 * Math.sin(a) - 0.9);
                // straight arms reach the ground, bent ones go out to the sides
                arms(p, HALF - a * 0.4 - 0.15 * low, -0.95 * low, 0.05);
                legs(p, 0, 0, 0.03);
                p.set(HEAD, -0.55, 0, 0);
            }
            case JACKS -> {
                double f = t * 1.5 - Math.floor(t * 1.5), open = 0.5 - 0.5 * Math.cos(f * TAU), air = Math.abs(Math.sin(f * TAU));
                p.up = (float) (0.13 * air - 0.05 * open);
                arms(p, 0, 0, 0.10 + 2.75 * open);
                legs(p, 0, 0, 0.03 + 0.42 * open);
                p.set(HEAD, -0.05, 0, 0);
            }
            case ZOMBIE -> {
                double s = Math.sin(t * 2.4);
                arm(p, 1, 1.50 + 0.12 * Math.sin(t * 3.1), 0.05, 0.02); arm(p, -1, 1.42 + 0.12 * Math.sin(t * 2.7 + 1), 0.05, 0.02);
                p.set(HEAD, 0.12, 0.14 * s, 0.26 + 0.06 * s); p.set(BODY, 0.04, 0.10 * s, 0);
            }
            default -> {
                double b = t * 2;
                int k = (int) Math.floorMod((long) Math.floor(b / 8), (long) DANCES.length);
                p.clear();
                MoreMoves.move(DANCES[k], b, 1, k, 0, 0, 0, p);
                double turn = b / 8 - Math.floor(b / 8);
                if (turn > 0.92) { NEXT.clear(); MoreMoves.move(DANCES[(k + 1) % DANCES.length], b, 1, k + 1, 0, 0, 0, NEXT); p.mix(NEXT, (float) smooth((turn - 0.92) / 0.08)); }
            }
        }
    }
    private static final DancePose NEXT = new DancePose();

    /** Legs crossed before the body. */
    private static void cross(DancePose p) { p.set(RIGHT_LEG, -1.44, 0.50, 0); p.set(LEFT_LEG, -1.52, -0.50, 0); p.yaw[RIGHT_LEG] = -0.62f; p.yaw[LEFT_LEG] = 0.62f; }

    /** How high the middle of the figure is in the picture on the wheel, in blocks. */
    public static float middle(int which) {
        return switch (which) { case SIT, SAD -> 0.52f; case MEDITATE -> 0.62f; case LIE, SLEEP, PUSH_UPS -> 0.28f; case CHEER, VICTORY, YAWN, JACKS -> 1.12f; case BACKFLIP -> 1.45f; default -> 0.98f; };
    }

    // ------------------------------------------------------------------ the same figure on a screen

    private static final DancePose SHOWN = new DancePose();

    /** Puts a model used only on screens in the pose of an emote. */
    public static void pose(PlayerEntityModel m, int which, double t) {
        pose(which, t, SHOWN);
        DancePose p = SHOWN;
        m.resetTransforms();
        m.rightArm.originY -= p.lift[0]; m.rightArm.originZ -= p.fore[0]; m.leftArm.originY -= p.lift[1]; m.leftArm.originZ -= p.fore[1];
        ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < 6; i++) { parts[i].pitch = p.pitch[i]; parts[i].yaw = p.yaw[i]; parts[i].roll = p.roll[i]; }
        Joints j = ((Bendy) m).krs$joints(true);
        for (int i = 0; i < 4; i++) j.bend(i, p.bend[i + 2], i < 2 ? p.swell[i] : 0);
        // Dance.whole in the space of the model, which hangs upside down from the neck
        Matrix4f all = new Matrix4f().translation(0, 1.5f, 0).scale(-1, -1, 1)
                .translate(p.side, p.up, -p.ahead).rotateZ(-p.lean).rotateY(p.turn).translate(0, 0.9f, 0).rotateX(-p.flip).translate(0, -0.9f, 0)
                .scale(-1, -1, 1).translate(0, -1.5f, 0);
        ModelPart root = m.getRootPart();
        root.originX = all.m30() * 16; root.originY = all.m31() * 16; root.originZ = all.m32() * 16;
        root.pitch = p.flip; root.yaw = -p.turn; root.roll = -p.lean;
    }
}
