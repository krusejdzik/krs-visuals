package pl.krs.visuals.gui;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.render.MenuScene;
import pl.krs.visuals.util.Lang;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A list of cards with everything about the chosen one beside it (servers, worlds). Cards glide to their places, so sorting, searching and dragging can be followed with the eye. */
public abstract class CardsMenu<T> extends PlainWindow {
    protected static final int ROW = 58, GOOD = 0xFF5BD68A, SO_SO = 0xFFE7C24C, BAD = 0xFFE5705F, PANEL = 0xFF14161C, SOFT = 0xFFC4C6D0;

    /** What a card remembers from one frame to the next. */
    protected static final class Life { float y = Float.NaN, glow, in, lift, press, count, bars; long since; }

    private final Map<T, Life> lives = new IdentityHashMap<>();
    protected T chosen, held;
    private T before, pressed;
    private float scroll, wanted, end, markY = Float.NaN, marked, grab, top, lh, hover;
    private double pressX, pressY;
    private long clickAt, last = System.nanoTime(), opened = System.nanoTime();
    private final long entered = System.nanoTime();
    /** 0-1 after another card has been chosen; how far the screen itself has come in; seconds since the last frame. */
    protected float change, come, dt;
    private int hue;

    CardsMenu(Screen parent, String name) {
        super(parent, name, 1160, 640);
        most = 128;
    }

    /** The cards to show now, in their order. */
    protected abstract List<T> shown();
    protected abstract void open(T t);
    protected abstract int color(T t);
    /** The buttons of the title row, from the right; returns where the last one starts. */
    protected abstract float buttons(float right);
    protected abstract String summary(List<T> all);
    protected abstract String[] nothing();
    protected abstract String hint();
    protected abstract void card(T t, Life l, float cx, float cy, float cw, float ch, boolean start);
    protected abstract void details(T t, float dx, float dy, float dw, float dh, int hue);
    /** Whether cards may be dragged now, and what happens when one passes another. */
    protected boolean movable(T t) { return false; }
    protected void swapped(int from, int to) {}
    protected void dropped() {}

    protected Life life(T t) { return lives.computeIfAbsent(t, k -> new Life()); }
    protected void again() { opened = System.nanoTime(); lives.values().forEach(l -> l.since = 0); }
    protected void see(int i) { wanted = Math.max(Math.min(wanted, i * ROW), (i + 1) * ROW - (h - 50)); }
    protected void toEnd() { wanted = 1e6f; }

    @Override protected boolean bare() { return true; }

    /** The callers pass the words of both languages; English needs only the one and the many. */
    static String many(long n, String one, String few, String lot) { return number(n) + " " + (n == 1 ? one : !Lang.polish() ? lot : n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? few : lot); }

    /** 32619 as 32 619 in Polish, 32,619 in English. */
    static String number(long n) {
        if (n <= 9999) return Long.toString(n);
        if (!Lang.polish()) return String.format(Locale.ENGLISH, "%,d", n);
        StringBuilder b = new StringBuilder(Long.toString(n));
        for (int i = b.length() - 3; i > 0; i -= 3) b.insert(i, ' ');
        return b.toString();
    }

    /** Runs to its value like a counter. */
    protected static float roll(float now, float to, float dt) { return Math.abs(to - now) < 0.6f ? to : now + (to - now) * (1 - (float) Math.exp(-4.2 * dt)); }

    @Override
    protected void body(float right) {
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        come = Ui.easeOut((float) ((now - entered) / 0.5e9));
        List<T> all = shown();
        g.setAlpha(come);
        g.textMid(title.getString(), x - (1 - come) * 24, y + 13, Weight.SEMIBOLD, 2.1f, Ui.WHITE);
        g.textMid(summary(all), x - (1 - come) * 40, y + 32, Weight.MEDIUM, 1, SOFT);
        boolean hv = over(right - 24, y + 6, 24, 24);
        g.rrect(right - 24, y + 6, 24, 24, 8, hv ? 0xF03A3C47 : 0xB0202229);
        g.icon(Icon.CLOSE, right - 12, y + 18, 12, Ui.TEXT);
        hit(right - 24, y + 6, 24, 24, b -> close());
        right = buttons(right - 32);
        float find = Math.max(90, Math.min(210, right - x - 190));
        field(hint(), right - find, y + 7, find);

        float side = Math.clamp(w * 0.37f, 190, 330), lx = x, lw = w - side - 14;
        top = y + 50;
        lh = h - 50;
        end = Math.max(0, all.size() * ROW - 6 - lh);
        if (held != null) { drag(all); all = shown(); }
        wanted = Math.clamp(wanted, 0, end);
        scroll = Ui.approach(scroll, wanted, 14, dt);
        if (all.isEmpty()) {
            String[] s = nothing();
            g.glow(lx + lw / 2, top + lh / 2 - 36, 60, 60, Ui.fade(Ui.accent(), 0.35f));
            g.icon(Icon.GLOBE, lx + lw / 2, top + lh / 2 - 36 + 3 * (float) Math.sin(now / 6e8), 34, SOFT);
            centred(s[0], lx, lw, top + lh / 2, 1.25f, Ui.WHITE);
            centred(s[1], lx, lw, top + lh / 2 + 18, 1, SOFT);
        }
        float cw = lw - (end > 0 ? 10 : 0), ch = ROW - 6;
        g.pushClip(lx - 8, top - 4, lw + 12, lh + 8);
        // the places first: every card is on its way to its own
        for (int i = 0; i < all.size(); i++) {
            T t = all.get(i);
            Life l = life(t);
            if (l.since == 0) {
                l.since = Math.max(now, opened) + (long) (0.045e9 * Math.clamp(i - (int) (scroll / ROW), 0, 11));
                if (Float.isNaN(l.y)) l.y = i * ROW;
            }
            l.in = Ui.easeOut((now - l.since) / 0.45e9f);
            if (t != held) l.y = Ui.approach(l.y, i * ROW, 11, dt);
            l.lift = Ui.approach(l.lift, t == held ? 1 : 0, 14, dt);
        }
        // the light of the chosen card slides from one to the next
        if (chosen != null && all.contains(chosen)) {
            Life l = life(chosen);
            markY = Float.isNaN(markY) || marked < 0.02f || chosen == held ? l.y : Ui.approach(markY, l.y, 17, dt);
            marked = Ui.approach(marked, 1, 8, dt);
            g.setAlpha(marked * l.in);
            float my = top + markY - scroll;
            g.glow(lx + cw * 0.30f, my + ch / 2, cw * 0.62f, ch * 1.15f, Ui.fade(hue, 0.42f));
            g.rrect(lx - 1.5f, my - 1.5f, cw + 3, ch + 3, 11.5f, Ui.fade(hue, 0.60f));
        } else marked = 0;
        T front = null;
        for (T t : all) if (t == held || life(t).lift > 0.01f) front = t; else one(t, lx, cw, ch);
        if (front != null) one(front, lx, cw, ch);
        g.setAlpha(1);
        g.popClip();
        if (end > 0) {
            float th = Math.max(24, lh * lh / (lh + end));
            g.rrect(lx + lw - 4, top, 3, lh, 1.5f, 0x30FFFFFF);
            g.rrect(lx + lw - 4, top + (lh - th) * Math.clamp(scroll / end, 0, 1), 3, th, 1.5f, 0xB0FFFFFF);
        }
        if (chosen != before) { before = chosen; change = 0; }
        change = Ui.approach(change, 1, 5, dt);
        int own = chosen == null ? Ui.accent() : color(chosen);
        hue = hue == 0 ? own : Ui.mix(hue, own, 1 - (float) Math.exp(-dt * 7));
        MenuScene.tint(own);
        g.setAlpha(come);
        // the light of the chosen one falls from above
        float dx = x + w - side + (1 - come) * 40;
        int lit = Ui.mix(PANEL, hue, 0.46f);
        g.glow(dx + side * 0.5f, top + 30, side * 0.72f, 110, Ui.fade(hue, 0.30f));
        g.rrectC(dx, top, side, 16, 14, Gfx.TL | Gfx.TR, lit);
        g.gradV(dx, top + 14, side, 92, lit, PANEL);
        g.rrectC(dx, top + 104, side, lh - 104, 14, Gfx.BL | Gfx.BR, PANEL);
        if (chosen == null) centred(Lang.t("Wybierz z listy", "Pick from the list"), dx, side, top + lh / 2, 1, Ui.TEXT2);
        else details(chosen, dx, top, side, lh, hue);
        g.setAlpha(1);
    }

    private void one(T t, float lx, float cw, float ch) {
        Life l = life(t);
        float cy = top + l.y - scroll + (1 - l.in) * 14, y0 = Math.max(cy, top), y1 = Math.min(cy + ch, top + lh), cx = lx + (1 - l.in) * 46;
        if (y1 < top - 4 || y0 > top + lh + 4 || l.in <= 0) return;
        boolean over = held == null && l.in > 0.6f && over(lx, y0, cw, y1 - y0), start = over && mx < lx + ch + 6;
        l.glow = Ui.approach(l.glow, t == chosen ? 1 : over ? 0.45f : 0, 14, dt);
        l.press = Ui.approach(l.press, over ? 1 : 0, 10, dt);
        g.setAlpha(l.in);
        if (l.lift > 0.01f) {
            g.glow(cx + cw / 2, cy + ch / 2 + 7, cw * 0.60f, ch * 1.25f, Ui.fade(0xFF000000, 0.75f * l.lift));
            g.turn(cx + cw / 2, cy + ch / 2, 0, 1 + 0.025f * l.lift);
        }
        int own = color(t);
        g.rrect(cx, cy, cw, ch, 10, Ui.mix(0xD214161D, Ui.fade(Ui.mix(0xFF14161D, own, 0.34f), 0.96f), Math.max(l.glow, l.lift)));
        // a light under the hand
        if (l.press > 0.02f && l.lift < 0.5f && y1 - y0 > 4) {
            g.pushClip(cx + 4, y0, cw - 8, y1 - y0);
            g.glow((float) mx, (float) my, 130, 62, Ui.fade(Ui.mix(own, Ui.WHITE, 0.35f), 0.26f * l.press));
            g.popClip();
        }
        float bar = (ch - 18) * (0.55f + 0.45f * l.glow);
        g.rrect(cx, cy + ch / 2 - bar / 2, 2.6f, bar, 1.3f, Ui.fade(own, 0.35f + 0.65f * l.glow));
        card(t, l, cx, cy, cw, ch, start);
        if (l.lift > 0.01f) g.unturn();
        g.setAlpha(1);
        if (over) hit(lx, y0, cw, y1 - y0, b -> {
            long now = System.nanoTime();
            boolean twice = chosen == t && now - clickAt < 350_000_000L;
            chosen = t;
            if (start || twice) { open(t); return; }
            clickAt = now;
            pressed = t;
            pressX = mx;
            pressY = my;
            grab = (float) my - cy;
        });
    }

    /** The picture of a card with the arrow that starts it. */
    protected void picture(Identifier id, float px, float py, float size, float alpha, boolean start) {
        face(id, px, py, size, alpha);
        if (!start) return;
        g.rect(px, py, size, size, 0x90101116);
        g.icon(Icon.PLAY, px + size / 2 + 1, py + size / 2, 17, Ui.WHITE);
    }

    /** A picture, or a quiet sign in its place when there is none. */
    private void face(Identifier id, float px, float py, float size, float alpha) {
        if (id != null) { g.image(id, px, py, size, alpha); return; }
        g.rect(px, py, size, size, 0xFF1B1D26);
        g.icon(blank(), px + size / 2, py + size / 2, size * 0.44f, Ui.mix(Ui.TEXT3, SOFT, 0.5f + 0.5f * (float) Math.sin(System.nanoTime() / 4e8 + py * 0.05)));
    }
    protected Icon blank() { return Icon.GLOBE; }

    // ------------------------------------------------------------------ dragging

    private void drag(List<T> all) {
        int i = all.indexOf(held);
        if (i < 0) { held = null; return; }
        // near the edge the list goes along
        if (my < top + 24) wanted -= 420 * dt;
        if (my > top + lh - 24) wanted += 420 * dt;
        Life l = life(held);
        l.y = Math.clamp((float) my - grab - top + scroll, -8, (all.size() - 1) * ROW + 8);
        int to = Math.clamp(Math.round(l.y / ROW), 0, all.size() - 1);
        while (to != i) {
            int next = i + Integer.signum(to - i);
            if (!movable(all.get(next))) return;
            swapped(i, next);
            i = next;
        }
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (pressed != null && held == null && movable(pressed) && Math.hypot(click.x() - pressX, click.y() - pressY) > 5) held = pressed;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        pressed = null;
        if (held != null) { held = null; dropped(); }
        return true;
    }

    // ------------------------------------------------------------------ parts of the side panel

    /** Parts of the panel come in one after another when something else is chosen. */
    protected float part(int n) { return Ui.easeOut(change * 1.9f - 0.13f * n); }

    protected void head(Identifier face, String name, String under, float tx, float cy, float pic, float tw, int hue) {
        float k = part(0), s = pic * (0.82f + 0.18f * k), px = tx + (pic - s) / 2, py = cy + (pic - s) / 2, light = pic * (1.10f + 0.06f * (float) Math.sin(System.nanoTime() / 9e8)), was = g.alpha();
        g.glow(tx + pic / 2, cy + pic / 2, light, light, Ui.fade(Ui.mix(hue, Ui.WHITE, 0.25f), 0.55f));
        g.rrect(px - 1.5f, py - 1.5f, s + 3, s + 3, 3, Ui.fade(Ui.mix(hue, Ui.WHITE, 0.35f), 0.8f));
        face(face, px, py, s, 1);
        float nx = tx + pic + 12, nw = tw - pic - 12, slide = (1 - k) * 14;
        g.setAlpha(was * k);
        List<String> lines = g.wrap(name, Weight.SEMIBOLD, 1.4f, nw, 2);
        float ny = cy + pic / 2 - (lines.size() * 15 + 12) / 2f + 7;
        for (String l : lines) { g.textMid(l, nx + slide, ny, Weight.SEMIBOLD, 1.4f, Ui.WHITE); ny += 15; }
        g.textMid(g.fit(under, Weight.MEDIUM, 0.95f, nw), nx + slide * 1.6f, ny, Weight.MEDIUM, 0.95f, 0xFFD0D2DB);
        g.setAlpha(was);
    }

    protected void tile(int n, float tx, float ty, float tw, String value, String name, int color) {
        float k = part(n), was = g.alpha();
        g.setAlpha(was * k);
        ty += (1 - k) * 12;
        g.rrect(tx, ty, tw, 34, 8, 0x66000000);
        g.textMid(g.fit(value, Weight.SEMIBOLD, 1.25f, tw - 12), tx + 8, ty + 12, Weight.SEMIBOLD, 1.25f, color);
        g.textMid(g.fit(name, Weight.MEDIUM, 0.82f, tw - 12), tx + 8, ty + 25, Weight.MEDIUM, 0.82f, Ui.TEXT3);
        g.setAlpha(was);
    }

    /** The large button at the bottom of the panel. */
    protected void main(String label, float tx, float ty, float tw, Runnable press) {
        int a = Ui.accent();
        hover = Ui.approach(hover, over(tx, ty, tw, 36) ? 1 : 0, 12, dt);
        g.glow(tx + tw / 2, ty + 18, tw * 0.62f, 40, Ui.fade(a, 0.20f + 0.06f * (float) Math.sin(System.nanoTime() / 6e8) + 0.40f * hover));
        g.rrect(tx, ty, tw, 36, 10, Ui.mix(a, Ui.WHITE, 0.10f * hover));
        g.pushClip(tx + 5, ty, tw - 10, 36);
        if (hover > 0.02f) g.glow((float) mx, (float) my, 70, 40, Ui.fade(Ui.WHITE, 0.30f * hover));
        // a band of light runs over the button from time to time
        float run = (float) (System.nanoTime() / 1e9 % 3.4);
        if (run < 1) g.glow(tx - 30 + (tw + 60) * run, ty + 18, 34, 60, Ui.fade(Ui.WHITE, 0.34f * (float) Math.sin(Math.PI * run)));
        g.popClip();
        float lw = g.textWidth(label, Weight.SEMIBOLD, 1.35f), jx = tx + tw / 2 - lw / 2 + 8;
        g.icon(Icon.PLAY, jx - 13 + 3 * hover, ty + 18, 13, Ui.onAccent(a));
        g.textMid(label, jx + 1.5f * hover, ty + 18, Weight.SEMIBOLD, 1.35f, Ui.onAccent(a));
        hit(tx, ty, tw, 36, b -> press.run());
    }

    /** The main colour of a picture, so every card has a light of its own. */
    static int main(NativeImage m) {
        double r = 0, gr = 0, b = 0, all = 0;
        for (int i = 0; i < m.getWidth(); i += 2) for (int k = 0; k < m.getHeight(); k += 2) {
            int c = m.getColorArgb(i, k), red = c >> 16 & 255, green = c >> 8 & 255, blue = c & 255, hi = Math.max(red, Math.max(green, blue)), lo = Math.min(red, Math.min(green, blue));
            double how = (c >>> 24) / 255.0 * (hi == 0 ? 0 : (hi - lo) / (double) hi) * hi / 255.0;
            how *= how;
            r += red * how; gr += green * how; b += blue * how; all += how;
        }
        if (all < 1.5) return 0xFF8A90A0; // a grey picture
        double top = Math.max(r, Math.max(gr, b)) / all, k = 215 / Math.max(1, top);
        return 0xFF000000 | (int) Math.min(255, r / all * k) << 16 | (int) Math.min(255, gr / all * k) << 8 | (int) Math.min(255, b / all * k);
    }

    // ------------------------------------------------------------------ input

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double across, double down) { wanted = Math.clamp(wanted - (float) down * 62, 0, end); return true; }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (typing) return super.keyPressed(in);
        int key = in.key();
        if (key == GLFW.GLFW_KEY_ENTER && chosen != null) open(chosen);
        else if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            List<T> l = shown();
            if (l.isEmpty()) return true;
            int i = l.indexOf(chosen), to = Math.clamp(i + (key == GLFW.GLFW_KEY_UP ? -1 : 1), 0, l.size() - 1);
            if (in.hasShift()) {
                if (i < 0 || to == i || !movable(chosen) || !movable(l.get(to))) return true;
                swapped(i, to);
                dropped();
            } else chosen = l.get(to);
            see(to);
        } else return super.keyPressed(in);
        return true;
    }
}
