package pl.krs.visuals.effect;

import org.joml.Vector3f;
import pl.krs.visuals.KrsVisuals;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Movements of hand and knife from assets/krsvisuals/knife/moves.txt.
 * A movement is a list of moments; every channel has its own keys and runs smoothly through them, starting and ending at rest.
 */
final class KnifeMoves {
    /** Offsets of the fist in cm (right, up, forward), its turns in degrees as seen by the eye (tip up, to the left, against the clock), then the knife in the hand:
     * spin round the finger ring or the palm, twist round its long axis, tilt, offsets along the hand; how far index, other fingers, thumb are open; angles of moving parts. */
    private static final List<String> NAMES = List.of("x", "y", "z", "pitch", "yaw", "roll", "spin", "twist", "tilt", "kx", "ky", "kz", "f1", "f2", "th", "a", "b");
    static final int X = 0, Y = 1, Z = 2, PITCH = 3, YAW = 4, ROLL = 5, SPIN = 6, TWIST = 7, TILT = 8, KX = 9, KY = 10, KZ = 11, INDEX = 12, REST = 13, THUMB = 14, A = 15, B = 16, COUNT = 17;

    static final class Move {
        String name;
        float length;
        final float[][] times = new float[COUNT][], values = new float[COUNT][], slopes = new float[COUNT][];
        final List<Object[]> sounds = new ArrayList<>();
    }

    /** How a knife rests in the hand. */
    static final class Hold {
        final Vector3f at = new Vector3f(12, -12, -28), tip = new Vector3f(-.4f, .7f, -.5f), edge = new Vector3f(-.6f, -.1f, -.6f), elbow = new Vector3f(24, -36, 4);
        /** The place of the knife round which it spins (its ring), and how far it is pushed through the fist. */
        float rx, ry, shift, back, big = 1;
    }

    private static Map<String, Move> moves;
    private static Map<String, Hold> holds;

    /** Only for tests: read from this file again and again. */
    static Path live;

    static Move find(String knife, String name) {
        load();
        Move m = moves.get(knife + "." + name);
        return m != null ? m : moves.get("any." + name);
    }

    static Hold hold(String knife) { load(); return holds.getOrDefault(knife, new Hold()); }

    static void reload() { moves = null; }

    private static void load() {
        if (moves != null) return;
        moves = new HashMap<>();
        holds = new HashMap<>();
        try (InputStream in = live != null ? Files.newInputStream(live) : KnifeMoves.class.getResourceAsStream("/assets/krsvisuals/knife/moves.txt")) {
            read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (Exception e) { KrsVisuals.LOGGER.error("Movements of the knives could not be read", e); }
    }

    private static void read(String text) {
        Move m = null;
        List<List<float[]>> keys = null;
        for (String raw : text.split("\n")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] w = line.split("\\s+");
            if (w[0].equals("hold")) {
                Hold h = new Hold();
                for (int i = 2; i < w.length; i++) switch (w[i]) {
                    case "at" -> { vec(h.at, w, i); i += 3; }
                    case "tip" -> { vec(h.tip, w, i); i += 3; }
                    case "edge" -> { vec(h.edge, w, i); i += 3; }
                    case "elbow" -> { vec(h.elbow, w, i); i += 3; }
                    case "pivot" -> { h.rx = num(w[++i]); h.ry = num(w[++i]); }
                    case "shift" -> h.shift = num(w[++i]);
                    case "big" -> h.big = num(w[++i]);
                    case "back" -> h.back = num(w[++i]);
                    default -> throw new IllegalArgumentException(line);
                }
                for (String k : w[1].split(",")) holds.put(k, h);
            } else if (w[0].startsWith("@")) {
                close(m, keys);
                m = new Move();
                m.name = w[1];
                m.length = num(w[2]);
                keys = new ArrayList<>();
                for (int i = 0; i < COUNT; i++) keys.add(new ArrayList<>());
                for (String k : w[0].substring(1).split(",")) moves.put(k + "." + w[1], m);
            } else {
                float t = num(w[0]);
                for (int i = 1; i < w.length; i++) {
                    if (w[i].startsWith("!")) { m.sounds.add(new Object[]{t, w[i].substring(1)}); continue; }
                    int e = w[i].indexOf('=');
                    int c = NAMES.indexOf(w[i].substring(0, e));
                    if (c < 0) throw new IllegalArgumentException(line);
                    keys.get(c).add(new float[]{t, num(w[i].substring(e + 1))});
                }
            }
        }
        close(m, keys);
    }

    private static float num(String s) { return Float.parseFloat(s); }
    private static void vec(Vector3f v, String[] w, int i) { v.set(num(w[i + 1]), num(w[i + 2]), num(w[i + 3])); }

    private static void close(Move m, List<List<float[]>> keys) {
        if (m == null) return;
        for (int c = 0; c < COUNT; c++) {
            List<float[]> l = keys.get(c);
            if (l.isEmpty()) continue;
            if (l.getFirst()[0] > 0) l.addFirst(new float[]{0, 0});
            if (l.getLast()[0] < m.length - 1e-4f) l.add(new float[]{m.length, rest(c, l.getLast()[1])});
            int n = l.size();
            float[] t = new float[n], v = new float[n], s = new float[n];
            for (int i = 0; i < n; i++) { t[i] = l.get(i)[0]; v[i] = l.get(i)[1]; }
            // slopes that never overshoot a key: flat at a turning point, otherwise between the slopes on both sides
            for (int i = 1; i < n - 1; i++) {
                float h0 = t[i] - t[i - 1], h1 = t[i + 1] - t[i], d0 = (v[i] - v[i - 1]) / h0, d1 = (v[i + 1] - v[i]) / h1;
                if (d0 * d1 > 0) { float w0 = 2 * h1 + h0, w1 = h1 + 2 * h0; s[i] = (w0 + w1) / (w0 / d0 + w1 / d1); }
            }
            m.times[c] = t; m.values[c] = v; m.slopes[c] = s;
        }
    }

    /** Whole turns are as good as none. */
    private static float rest(int channel, float last) { return channel >= SPIN && channel <= TILT || channel == A || channel == B || channel >= PITCH && channel <= ROLL ? Math.round(last / 360) * 360 : 0; }

    static void sample(Move m, float t, float[] out) {
        for (int c = 0; c < COUNT; c++) {
            float[] ts = m.times[c];
            if (ts == null) { out[c] = 0; continue; }
            float[] v = m.values[c], s = m.slopes[c];
            if (t <= ts[0]) { out[c] = v[0]; continue; }
            int i = ts.length - 1;
            if (t >= ts[i]) { out[c] = v[i]; continue; }
            i = 0;
            while (t > ts[i + 1]) i++;
            float h = ts[i + 1] - ts[i], x = (t - ts[i]) / h, x2 = x * x, x3 = x2 * x;
            out[c] = (2 * x3 - 3 * x2 + 1) * v[i] + (x3 - 2 * x2 + x) * h * s[i] + (3 * x2 - 2 * x3) * v[i + 1] + (x3 - x2) * h * s[i + 1];
        }
    }
}
