package pl.krs.visuals.gui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * What a picture of one of the game's windows is made of: the frame, the hollows for items and the small drawings between them
 * (arrows, a hammer). Read from the picture itself, so every window works the same way and nothing has to be measured by hand.
 */
final class WindowPlan {
    static final int PANEL = 0xC6C6C6, HOLLOW = 0x8B8B8B, LIGHT = 0xFFFFFF, DARK = 0x373737, SHADE = 0x555555, EDGE = 0;

    final int w, h;
    /** Of every hollow: x, y, width, height. */
    final List<int[]> hollows = new ArrayList<>();
    /** What is left, without the frame and the hollows; 0 where there is nothing. */
    final int[] rest;
    /** Whether this drawing keeps its own colours, as the hammer does. */
    final boolean[] own;

    private WindowPlan(int[] px, int w, int h) {
        this.w = w;
        this.h = h;
        rest = px;
        own = new boolean[px.length];
    }

    private int at(int x, int y) { return x < 0 || y < 0 || x >= w || y >= h || rest[y * w + x] >>> 24 < 128 ? -1 : rest[y * w + x] & 0xFFFFFF; }

    /** Null when the picture is not the game's own, for example from a resource pack or a server: then it stays as it is. */
    static WindowPlan read(int[] argb, int w, int h, boolean window) {
        WindowPlan p = new WindowPlan(argb.clone(), w, h);
        // a few windows were drawn with greys of their own
        for (int i = 0; i < p.rest.length; i++) switch (p.rest[i]) {
            case 0xFF383838 -> p.rest[i] = 0xFF000000 | DARK;
            case 0xFFADADAD, 0xFF737373, 0xFF8C8C8C -> p.rest[i] = 0xFF000000 | HOLLOW;
            case 0xFFC5C5C5 -> p.rest[i] = 0xFF000000 | PANEL;
            default -> {}
        }
        int grey = 0, all = 0;
        for (int c : argb) if (c >>> 24 > 128) { all++; if (plain(c & 0xFFFFFF)) grey++; }
        if (all == 0 || grey < all * 0.4f) return null;
        int m = w / 2;
        if (window && (p.at(m, 0) != EDGE || p.at(m, 1) != LIGHT || p.at(m, 3) != PANEL || p.at(m, h - 1) != EDGE || p.at(m, h - 2) != SHADE)) return null;
        p.hollows();
        if (window) for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if ((x < 4 || y < 4 || x >= w - 4 || y >= h - 4) && plain(p.at(x, y))) p.rest[y * w + x] = 0;
        p.drawings();
        return p;
    }

    static boolean plain(int c) { return c == PANEL || c == HOLLOW || c == LIGHT || c == DARK || c == SHADE || c == EDGE; }

    private void hollows() {
        List<int[]> found = new ArrayList<>();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (at(x, y) != DARK || at(x - 1, y) == DARK || at(x, y - 1) == DARK) continue;
            int a = 1, b = 1;
            while (at(x + a, y) == DARK) a++;
            while (at(x, y + b) == DARK) b++;
            if (a < 9 || b < 9) continue;
            // closed by the light edges on the other two sides
            int right = 0, low = 0;
            for (int j = 1; j <= b; j++) if (at(x + a, y + j) == LIGHT) right++;
            for (int i = 1; i <= a; i++) if (at(x + i, y + b) == LIGHT) low++;
            if (right > b * 0.6f && low > a * 0.6f) found.add(new int[]{x, y, a + 1, b + 1});
        }
        // slots that pipes run into, as in the brewing stand
        for (int y = 0; y < h - 17; y++) for (int x = 0; x < w - 17; x++) {
            int cx = x, cy = y;
            if (at(x + 8, y + 8) != HOLLOW || found.stream().anyMatch(f -> cx < f[0] + f[2] && cy < f[1] + f[3] && f[0] < cx + 18 && f[1] < cy + 18)) continue;
            int fit = 0, full = 0;
            for (int i = 0; i < 17; i++) {
                if (at(x + i, y) == DARK) fit++;
                if (at(x, y + i) == DARK) fit++;
                if (at(x + 17, y + 1 + i) == LIGHT) fit++;
                if (at(x + 1 + i, y + 17) == LIGHT) fit++;
            }
            if (fit < 48) continue;
            for (int j = 1; j < 17; j++) for (int i = 1; i < 17; i++) if (at(x + i, y + j) == HOLLOW) full++;
            if (full > 250) found.add(new int[]{x, y, 18, 18});
        }
        boards(found);
        // the dark board of the beacon has a frame of its own
        int x1 = w, y1 = h, x2 = -1, y2 = -1, n = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (at(x, y) == 0x212121) { x1 = Math.min(x1, x); y1 = Math.min(y1, y); x2 = Math.max(x2, x); y2 = Math.max(y2, y); n++; }
        boolean board = n > 2000;
        if (board) found.add(new int[]{x1 - 2, y1 - 2, x2 - x1 + 5, y2 - y1 + 5});
        for (int[] f : found) {
            boolean inside = false;
            for (int[] o : found) inside |= within(f, o) && filled(o, found);
            if (!inside && filled(f, found)) hollows.add(f);
        }
        for (int[] f : hollows) for (int y = f[1]; y < f[1] + f[3]; y++) for (int x = f[0]; x < f[0] + f[2]; x++) {
            int c = at(x, y);
            if (c < 0) continue;
            boolean edge = x == f[0] || y == f[1] || x == f[0] + f[2] - 1 || y == f[1] + f[3] - 1;
            if (edge || plain(c) || (f[2] > 30 || f[3] > 30) && !vivid(c)) rest[y * w + x] = 0;
            else own[y * w + x] = true;
        }
    }

    private static boolean within(int[] f, int[] o) { return o != f && o[2] * o[3] > f[2] * f[3] && o[0] <= f[0] && o[1] <= f[1] && o[0] + o[2] >= f[0] + f[2] && o[1] + o[3] >= f[1] + f[3]; }

    /** A frame around slots, as in the loom, is only a drawing. */
    private boolean filled(int[] f, List<int[]> all) {
        boolean holds = false;
        for (int[] o : all) holds |= within(o, f);
        if (!holds) return true;
        int ground = 0;
        for (int y = f[1]; y < f[1] + f[3]; y++) for (int x = f[0]; x < f[0] + f[2]; x++) if (at(x, y) == PANEL) ground++;
        return ground < f[2] * f[3] / 20;
    }

    /** The brown fields of the loom, the stonecutter and the enchanting table. */
    private void boards(List<int[]> found) {
        boolean[] seen = new boolean[rest.length];
        for (int s = 0; s < rest.length; s++) {
            if (seen[s] || !brown(rest[s] & 0xFFFFFF)) continue;
            int x1 = w, y1 = h, x2 = 0, y2 = 0, n = 0;
            var todo = new ArrayDeque<Integer>();
            todo.add(s);
            seen[s] = true;
            while (!todo.isEmpty()) {
                int i = todo.poll(), x = i % w, y = i / w;
                if (brown(rest[i] & 0xFFFFFF)) n++;
                x1 = Math.min(x1, x);
                y1 = Math.min(y1, y);
                x2 = Math.max(x2, x);
                y2 = Math.max(y2, y);
                for (int d = 0; d < 4; d++) {
                    int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0), v = at(nx, ny);
                    if (v >= 0 && !plain(v) && !seen[ny * w + nx]) { seen[ny * w + nx] = true; todo.add(ny * w + nx); }
                }
            }
            if (n < 400 || n < (x2 - x1 + 1) * (y2 - y1 + 1) / 2) continue;
            if (at(x1 - 1, y2) == DARK) x1--;
            if (at(x2, y1 - 1) == DARK) y1--;
            if (at(x2 + 1, y2) == LIGHT) x2++;
            if (at(x2 - 1, y2 + 1) == LIGHT) y2++;
            found.add(new int[]{x1, y1, x2 - x1 + 1, y2 - y1 + 1});
        }
    }
    private static boolean brown(int c) { return c == 0x51493A || c == 0xA09172; }

    /** Colours that say something, as the green steps of the beacon do; not the browns of the fillings. */
    private static boolean vivid(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, top = Math.max(r, Math.max(g, b)), low = Math.min(r, Math.min(g, b));
        return top > 90 && top - low > top * 0.35f && !(r == 255 && g == 0);
    }

    /** Joined points are one drawing; one that has colours keeps all of them. */
    private void drawings() {
        boolean[] seen = new boolean[rest.length];
        for (int s = 0; s < rest.length; s++) {
            int c = rest[s] & 0xFFFFFF;
            if (rest[s] >>> 24 < 128 || c == PANEL || c == 0xADADAD || c == 0xFF0000) { rest[s] = 0; continue; }
            if (seen[s] || own[s]) continue;
            var todo = new ArrayDeque<Integer>();
            var all = new ArrayList<Integer>();
            int coloured = 0;
            todo.add(s);
            seen[s] = true;
            while (!todo.isEmpty()) {
                int i = todo.poll(), x = i % w, y = i / w, v = rest[i] & 0xFFFFFF;
                all.add(i);
                if (!plain(v) && Math.max(v >> 16, v & 255) - Math.min(v >> 16, v & 255) > 6) coloured++;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int k = (y + dy) * w + x + dx, v2 = at(x + dx, y + dy);
                    if (v2 >= 0 && v2 != PANEL && !seen[k] && !own[k]) { seen[k] = true; todo.add(k); }
                }
            }
            if (coloured > all.size() * 0.08f) for (int i : all) own[i] = true;
        }
    }
}
