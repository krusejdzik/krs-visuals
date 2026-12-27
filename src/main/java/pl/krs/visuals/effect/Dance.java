package pl.krs.visuals.effect;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import pl.krs.visuals.music.Lyrics;
import pl.krs.visuals.music.NowPlaying;
import pl.krs.visuals.music.Rhythm;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

/** Picks the moves of the live edit and mixes them into one pose per frame. {@link DanceMoves} has the moves themselves. */
public final class Dance {
    private static final DancePose next = new DancePose(), old = new DancePose(), trick = new DancePose(), other = new DancePose();
    private static final Random RND = new Random();
    private static int move = -1, before = -1, seed, beforeSeed, kind = -1;
    private static double since, lasts, trickFrom = -100, trickLasts = 2;
    private static boolean on;
    private static String style = "";
    /** The notes that move the hands, left and right in turns. */
    private static double one, two;
    private static double tune, silent;
    private static int notes;
    // the gesture laid over the move
    private static int gesture = -1, lastGesture = -1, roll, shots, lastWord = -1;
    private static double gestureFrom, gestureLasts, gestureSide = 1, right, left, gap, laid, bar;
    private static boolean rolling;
    /** The arms of another move, for most of the dance; -1 when the move keeps its own. */
    private static int arms = -1, armsSeed;
    /** The last moves, so the dance does not come back to the same few. */
    private static final int[] SEEN = new int[7];
    private static int seen;
    /** For the showcase: always this move or this gesture; -1 is the usual dance. */
    public static int demoMove = -1, demoGesture = -1;
    /** How much room there is for steps and jumps. */
    static double wide = 1, high = 1.5;

    private Dance() {}

    /** How one figure is held. The player's own comes from the dance, a vehicle or an emote; the others who share their effects have one each. */
    public static final class Body {
        final DancePose pose = new DancePose();
        float amount;
        // riding: the pose comes from {@link Ride}
        private Matrix4f seat;
        private float arms = 1;
        // an emote: the pose comes from {@link Emotes}
        private boolean emote, upper, face;

        /** The pose of somebody riding; seat moves the whole figure in its own space (blocks), hands is how much the arms hold on. Null ends it. */
        void ride(DancePose p, Matrix4f where, double how, double hands) {
            if (where == null) { if (seat != null) { seat = null; amount = 0; } return; }
            emote = false;
            seat = where;
            amount = (float) how;
            arms = (float) hands;
            pose.copy(p);
        }
        boolean riding() { return seat != null; }
        private void take(Body b) { pose.copy(b.pose); amount = b.amount; seat = b.seat; arms = b.arms; emote = b.emote; upper = b.upper; face = b.face; }

        /** The pose of an emote; hands leaves the legs to the game, so it works while running; near holds the head where the hands expect it. Null ends it. */
        void emote(DancePose p, double how, boolean hands, boolean near) {
            if (p == null) { if (emote) { emote = false; amount = 0; } return; }
            emote = true;
            upper = hands;
            face = near;
            seat = null;
            amount = (float) how;
            pose.copy(p);
        }
        /** The head still looks where the player looks. */
        boolean looks() { return seat != null || emote && !face; }

        public boolean bends() { for (int i = 2; i < 6; i++) if (pose.bend[i] > 0) return true; return false; }
        public float bend(int i) { return emote && upper && i > 3 ? 0 : pose.bend[i] * amount; }
        public float swell(int arm) { return pose.swell[arm] * amount; }

        public void limb(int i, ModelPart part) {
            if (seat != null) {
                // the head keeps looking where the player looks
                if (i == 0) { part.pitch += pose.pitch[0] * amount; part.yaw += pose.yaw[0] * amount; part.roll += pose.roll[0] * amount; return; }
                float k = amount * (i == 2 || i == 3 ? arms : 1);
                part.pitch = MathHelper.lerp(k, part.pitch, pose.pitch[i]);
                part.yaw = MathHelper.lerp(k, part.yaw, pose.yaw[i]);
                part.roll = MathHelper.lerp(k, part.roll, pose.roll[i]);
                return;
            }
            if (emote && (i == 0 && !face || upper && i == 1)) { part.pitch += pose.pitch[i] * amount; part.yaw += pose.yaw[i] * amount; part.roll += pose.roll[i] * amount; return; }
            if (emote && upper && i > 3) return;
            if (i == 2 || i == 3) { part.originY -= pose.lift[i - 2] * amount; part.originZ -= pose.fore[i - 2] * amount; }
            part.pitch = MathHelper.lerp(amount, part.pitch, pose.pitch[i]);
            part.yaw = MathHelper.lerp(amount, part.yaw, pose.yaw[i]);
            part.roll = MathHelper.lerp(amount, part.roll, pose.roll[i]);
        }

        /** Movement of the whole figure around its feet: x to its right, y up, the front at -z. unit is blocks per unit of the space it is used in. */
        public Matrix4f whole(double unit) {
            float k = (float) (1 / unit), a = amount;
            if (seat != null) return new Matrix4f(seat).setTranslation(seat.m30() * k, seat.m31() * k, seat.m32() * k);
            return new Matrix4f().translation(pose.side * a * k, pose.up * a * k, -pose.ahead * a * k)
                    .rotateZ(-pose.lean * a).rotateY(pose.turn * a)
                    .translate(0, 0.9f * k, 0).rotateX(-pose.flip * a).translate(0, -0.9f * k, 0);
        }

        /** A lamp of the film crew: the dancer can be seen at night too. */
        public int light(int packed) { return seat != null || emote ? packed : packed & 0xFFFF0000 | Math.max(packed & 0xFFFF, (int) (13 * amount) << 4); }

        /** Where the fingers of a hand are: to the right, up, ahead, from the feet. */
        Vector3f hand(int side) {
            int i = side == 0 ? DancePose.RIGHT_ARM : DancePose.LEFT_ARM;
            double out = pose.roll[i], b = pose.bend[i], reach = 0.068;
            // the arm hangs down, then roll, yaw and pitch of the model turn it
            Vector3f v = new Vector3f(0, (float) (-reach * (4 + 6 * Math.cos(b) - 2 * Math.sin(b))), (float) (reach * (2 - 6 * Math.sin(b) - 2 * Math.cos(b)))).rotateX(-pose.pitch[i]).rotateY(-pose.yaw[i]).rotateZ((float) out);
            v.add(side == 0 ? 0.29f : -0.29f, 1.29f + pose.lift[i - 2] * 0.0586f, -pose.fore[i - 2] * 0.0586f);
            whole(1).transformPosition(v);
            return new Vector3f(v.x, v.y, -v.z);
        }

    }

    /** The figure of the player of this computer. */
    static final Body MINE = new Body();
    private static final DancePose pose = MINE.pose;

    /** The figure of this player, null when it only moves the way the game moves it. */
    static Body body(PlayerEntity p) {
        Body b = p == MinecraftClient.getInstance().player ? MINE : SharedEffects.body(p.getId());
        return b != null && b.amount > 0.001f ? b : null;
    }
    public static Body body(BipedEntityRenderState s) {
        var me = MinecraftClient.getInstance().player;
        if (me == null || !(s instanceof PlayerEntityRenderState p) || InventoryFigure.is(s)) return null;
        Body b = p.id == me.getId() ? MINE : SharedEffects.body(p.id);
        return b != null && b.amount > 0.001f ? b : null;
    }

    /** How the figure of the preview is held, while the player's own waits, and the other way round. */
    private static final Body AWAY = new Body(), HELD = new Body();
    /** Called on the way to the stage of the preview and on the way back, so that neither figure takes over the pose of the other. */
    public static void swap() { HELD.take(MINE); MINE.take(AWAY); AWAY.take(HELD); }

    static double amount() { return MINE.amount; }
    static boolean riding() { return MINE.riding(); }
    static DancePose pose() { return pose; }
    static Matrix4f whole(double unit) { return MINE.whole(unit); }
    static Vector3f hand(int side) { return MINE.hand(side); }

    static void stop() { on = MINE.emote = false; MINE.amount = 0; move = -1; trickFrom = -100; gesture = -1; laid = 0; }

    /** Light at the hand that shoots, 0-1. Nothing leaves it. */
    static double muzzle(int side) { return MINE.amount * laid * (Gestures.shoots(gesture) ? side == 0 ? right : left : 0) * (gesture == Gestures.PISTOLS || (side == 0) == (gestureSide > 0) ? 1 : 0); }

    /** A big accent: a jump, a flip or a fast spin. */
    static void trick(double beat, double beats) {
        int k;
        do k = RND.nextInt(DanceMoves.TRICKS); while (k == kind);
        kind = k;
        trickFrom = beat;
        trickLasts = beats;
    }

    static boolean tricking(double beat) { return beat - trickFrom < trickLasts; }

    /** beat is the clock of the song, lively how wild this part is (0-1). */
    static void frame(double beat, double lively, double power, double dt, String wish) {
        boolean rode = MINE.seat != null;
        if (rode) Ride.leap();
        MINE.seat = null;
        MINE.emote = false;
        if (!on) { on = true; since = -100; MINE.amount = rode ? 1 : 0; }
        MINE.amount += (float) ((1 - MINE.amount) * (1 - Math.exp(-dt * 8)));
        listen(beat, dt);
        // without a drum on every beat a fast count is felt at half the speed
        double slow = Rhythm.club() < 0.5 && Rhythm.period() < 0.56 ? beat / 2 : beat;
        if (demoMove >= 0 && move != demoMove) move = -1;
        if (move < 0 || beat - since >= lasts || beat < since - 1 || !wish.equals(style)) {
            style = wish;
            int[] from = choose(lively);
            before = move;
            beforeSeed = seed;
            int m;
            int tries = 0;
            do m = from[RND.nextInt(from.length)]; while (tries++ < 24 && (m == before || tries < 20 && seen(m)));
            if (demoMove >= 0) m = demoMove;
            SEEN[seen++ % SEEN.length] = m + 1;
            move = m;
            // half of the time the arms do something else than the legs: a few dozen moves give hundreds
            arms = -1;
            if (demoMove < 0 && RND.nextInt(5) < 2 && free(m)) {
                int a = from[RND.nextInt(from.length)];
                if (a != m && free(a)) { arms = a; armsSeed = RND.nextInt(1000); }
            }
            seed = RND.nextInt(1000);
            since = Math.floor(beat);
            lasts = slowMove(move) ? 16 : lively < 0.3 ? move >= RapMoves.FIRST ? 8 : 16 : lively > 0.68 && RND.nextInt(3) == 0 ? 4 : 8;
        }
        pose.clear();
        act(move, beat, slow, power, seed, pose);
        if (arms >= 0) {
            other.clear();
            act(arms, beat, slow, power, armsSeed, other);
            for (int i : new int[]{DancePose.RIGHT_ARM, DancePose.LEFT_ARM}) pose.set(i, other.pitch[i], other.yaw[i], other.roll[i]);
        }
        double mix = Fx.part(beat, since, since + (slowMove(move) ? 2 : 0.6));
        if (mix < 1 && before >= 0) {
            old.clear();
            act(before, beat, slow, power, beforeSeed, old);
            // whole turns do not have to be unwound
            old.turn = near(old.turn, pose.turn);
            old.flip = near(old.flip, pose.flip);
            old.mix(pose, (float) (mix * mix * (3 - 2 * mix)));
            pose.copy(old);
        }
        gesture(beat, slow, dt);
        double k = (beat - trickFrom) / trickLasts;
        if (k >= 0 && k < 1) {
            trick.clear();
            // fast off the ground, slow at the top, fast down
            DanceMoves.trick(kind, k + 0.7 * Math.sin(k * Math.PI * 2) / (Math.PI * 2), Math.max(0.7, power), trick);
            pose.turn = near(pose.turn, 0);
            pose.flip = near(pose.flip, 0);
            pose.mix(trick, (float) (Fx.part(k, 0, 0.1) * (1 - Fx.part(k, 0.9, 1))));
        }
        pose.side *= (float) wide;
        pose.ahead *= (float) wide;
        pose.up = (float) Math.min(pose.up, high);
        Ride.leap(pose);
    }

    private static boolean slowMove(int m) { return m >= FeelMoves.FIRST && m < MoreMoves.FIRST || m >= MoreMoves.SLOW && m < PopMoves.FIRST; }
    private static boolean seen(int m) { for (int s : SEEN) if (s == m + 1) return true; return false; }
    /** Moves that stand on the feet; the big ones need their own arms. */
    private static boolean free(int m) { return m >= PopMoves.FIRST ? !PopMoves.whole(m) : m >= MoreMoves.FIRST ? !MoreMoves.whole(m) : m != 2 && m != 13 && m != 16; }

    private static void begin(int which, double beat, double beats) {
        gesture = lastGesture = which;
        gestureFrom = beat;
        gestureLasts = beats;
        gestureSide = RND.nextBoolean() ? 1 : -1;
    }

    /** A roll of fast notes is answered with shots or drums, a word with its sign, and now and then there is one just so. */
    private static void gesture(double beat, double slow, double dt) {
        boolean soft = slowMove(move);
        rolling = roll >= 4 && silent < 0.24;
        double t = beat - gestureFrom;
        boolean busy = gesture >= 0 && t < gestureLasts;
        if (demoGesture >= 0) { if (!busy || gesture != demoGesture) begin(demoGesture, beat, 8); }
        else {
            int say = word();
            if (say >= 0 && !(busy && say == gesture) && (Gestures.shoots(say) || t > gestureLasts + (say == lastGesture ? 12 : 3))) { begin(say, beat, Gestures.shoots(say) ? 2 : 2.5); busy = true; }
            else if (busy && say == gesture) gestureLasts = Math.max(gestureLasts, t + 1.5);
            if (rolling && !soft) {
                if (!busy && t > gestureLasts + 2) {
                    int[] from = Rhythm.club() > 0.6 ? Gestures.CLUB_ROLL : Gestures.ROLL;
                    begin(from[RND.nextInt(from.length)], beat, 1.5);
                } else if (busy && (Gestures.shoots(gesture) || gesture == Gestures.DRUMS)) gestureLasts = Math.min(8, Math.max(gestureLasts, t + 0.6));
            }
            double now = Math.floor(beat / 8);
            if (now != bar) {
                bar = now;
                if (!busy && !soft && t > 12 && RND.nextInt(3) == 0) {
                    int g;
                    do g = Gestures.FILL[RND.nextInt(Gestures.FILL.length)]; while (g == lastGesture);
                    begin(g, Math.floor(beat), 3);
                }
            }
        }
        t = beat - gestureFrom;
        double to = gesture >= 0 && t < gestureLasts ? 1 : 0;
        laid += (to - laid) * (1 - Math.exp(-dt * (to > 0 ? 16 : 8)));
        // shots: every note is one, and in between they follow quarters of the beat, at most eleven a second
        double falls = Math.exp(-dt * 15);
        right *= falls;
        left *= falls;
        gap += dt;
        if (Gestures.shoots(gesture) && to > 0 && gap > Math.max(0.09, Rhythm.period() / 4 * (Rhythm.period() > 0.62 ? 0.5 : 1)) - 0.004) shoot();
        if (laid > 0.01 && gesture >= 0) Gestures.lay(gesture, t, beat, laid, right, left, one, two, gestureSide, pose);
    }

    private static void shoot() {
        gap = 0;
        shots++;
        if (gesture != Gestures.PISTOLS || shots % 2 == 0) right = 1;
        if (gesture != Gestures.PISTOLS || shots % 2 == 1) left = 1;
    }

    /** The gesture of the word sung right now, only when the lyrics are already known; nothing is asked for here. */
    private static int word() {
        var lines = Lyrics.known(NowPlaying.song());
        if (lines == null || !NowPlaying.isPlaying()) return -1;
        double at = NowPlaying.time() + 0.06;
        int row = -1;
        for (int i = 0; i < lines.size() && lines.get(i).time() <= at; i++) row = i;
        if (row < 0) return -1;
        var line = lines.get(row);
        String[] words = line.text().trim().split("\\s+");
        double end = row + 1 < lines.size() ? Math.min(lines.get(row + 1).time(), line.time() + 6) : line.time() + 4;
        int which = -1;
        for (int i = 0; i < words.length; i++) {
            double from = line.words() != null && i < line.words().length ? line.words()[i] : line.time() + (end - line.time()) * 0.85 * i / words.length;
            if (from <= at) which = i;
        }
        int id = row * 1000 + which;
        if (which < 0 || id == lastWord) return -1;
        lastWord = id;
        return Gestures.of(words[which]);
    }

    private static int[] choose(double lively) {
        // while the style is automatic, one of his songs makes the whole dance his
        if (style.equals("Mixed") && kingSong()) return PopMoves.KING;
        int[] a = base(lively), b = more(lively);
        if (b.length == 0) return a;
        int[] all = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, all, a.length, b.length);
        return all;
    }

    /** True when the song playing is his: the artist or the title says so. Nothing is asked for, only what Windows already shows is read. */
    private static boolean kingSong() {
        NowPlaying.Song s = NowPlaying.song();
        if (s == null) return false;
        String a = s.artist().toLowerCase(java.util.Locale.ROOT), t = s.title().toLowerCase(java.util.Locale.ROOT);
        return a.contains("michael jackson") || a.contains("jackson 5") || a.contains("the jacksons")
                || t.contains("billie jean") || t.contains("smooth criminal") || t.contains("thriller")
                || t.contains("beat it") || t.contains("moonwalk");
    }

    private static int pops;
    /** Dance music now and then gets a bit of his groove. */
    private static int[] popGroove(int[] moves) {
        if (++pops % 4 != 0) return moves;
        int[] all = java.util.Arrays.copyOf(moves, moves.length + PopMoves.GROOVE.length);
        System.arraycopy(PopMoves.GROOVE, 0, all, moves.length, PopMoves.GROOVE.length);
        return all;
    }

    private static int[] more(double lively) {
        boolean slow = lively < 0.3;
        return switch (style) {
            case "Hip-hop" -> slow ? new int[]{81, 85, 87, 90} : MoreMoves.HIPHOP;
            case "Hard rap" -> slow ? new int[]{80, 85, 89, 90} : MoreMoves.RAGE;
            case "Street story" -> MoreMoves.STORY;
            case "Emotional" -> MoreMoves.SAD;
            case "King of pop" -> new int[0];
            default -> switch (kindOf) {
                case 0 -> slow ? MoreMoves.CALM : lively < 0.68 ? popGroove(MoreMoves.GROOVE) : MoreMoves.HARD;
                case 1 -> MoreMoves.SAD;
                default -> slow ? MoreMoves.STORY : lively < 0.68 ? MoreMoves.HIPHOP : MoreMoves.RAGE;
            };
        };
    }
    /** What the song called for in {@link #base}: 0 dance music, 1 a melody, 2 rap. */
    private static int kindOf;

    private static int[] base(double lively) {
        double club = Rhythm.club();
        int part = lively < 0.3 ? 0 : lively < 0.68 ? 1 : 2, dice = RND.nextInt(10);
        return switch (style) {
            case "Hip-hop" -> part == 0 ? new int[]{18, 21, 22, 30} : part == 2 && dice < 3 ? new int[]{14, 16, 13, 27} : RapMoves.HIPHOP;
            case "Hard rap" -> part == 0 ? new int[]{18, 26, 33, 28} : RapMoves.HARD;
            case "Street story" -> part == 2 && dice < 4 ? new int[]{33, 18, 25, 26} : RapMoves.STORY;
            case "Emotional" -> lively < 0.5 ? FeelMoves.QUIET : FeelMoves.FULL;
            case "King of pop" -> PopMoves.KING;
            // the song decides: dance music is danced, a melody is felt, the rest is rapped
            default -> (kindOf = club > 0.6 ? 0 : RND.nextDouble() < Rhythm.feel() * 1.4 ? 1 : 2) == 0 ? part == 0 ? DanceMoves.CALM : part == 1 ? DanceMoves.GROOVE : DanceMoves.HARD
                    : kindOf == 1 ? lively < 0.5 ? FeelMoves.QUIET : FeelMoves.FULL
                    : part == 0 ? RapMoves.STORY : part == 1 ? dice < 3 ? RapMoves.STORY : RapMoves.HIPHOP : dice < 4 ? RapMoves.HIPHOP : RapMoves.HARD;
        };
    }
    /** The hands follow the notes of the melody; while there are none they follow half beats. */
    private static void listen(double beat, double dt) {
        if (Rhythm.notes() != notes) {
            notes = Rhythm.notes();
            roll = silent < 0.19 ? roll + 1 : 1;
            silent = 0;
            if (Gestures.shoots(gesture) && gap > 0.05) shoot();
        } else silent += dt;
        double quiet = Fx.part(silent, 1.5, 2.5), f = beat - Math.floor(beat), g = f < 0.5 ? f + 0.5 : f - 0.5, k = 1 - Math.exp(-dt * 16);
        one += (Math.max(Rhythm.note(0), 0.7 * quiet * Math.exp(-f * 4.5) * Math.min(1, f * 14)) - one) * k;
        two += (Math.max(Rhythm.note(1), 0.7 * quiet * Math.exp(-g * 4.5) * Math.min(1, g * 14)) - two) * k;
        tune += (Rhythm.tune() - tune) * (1 - Math.exp(-dt * 5));
    }

    private static void act(int which, double beat, double slow, double power, int seed, DancePose to) {
        if (which >= PopMoves.FIRST) PopMoves.move(which, flow(beat), power, seed, one, two, tune, to);
        else if (which >= MoreMoves.FIRST) MoreMoves.move(which, which >= MoreMoves.SLOW ? slow : flow(which >= MoreMoves.RAP ? slow : beat), power, seed, one, two, tune, to);
        else if (which >= FeelMoves.FIRST) FeelMoves.move(which, slow, power, seed, tune, Math.max(one, two), one, two, to);
        else DanceMoves.move(which, flow(which >= RapMoves.FIRST ? slow : beat), power, seed, one, two, to);
    }

    private static float near(float a, float to) {
        double full = Math.PI * 2;
        return (float) (a - Math.rint((a - to) / full) * full);
    }

    /** Runs fast through every beat and slows down in between, like the speed of such edits. */
    static double flow(double beat) {
        double f = beat - Math.floor(beat);
        return Math.floor(beat) + f + 0.8 * Math.sin(f * Math.PI * 2) / (Math.PI * 2);
    }
}
