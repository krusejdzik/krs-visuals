package pl.krs.visuals.dev;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.MouseInput;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** A hand on the mouse for films of the menus: it goes from place to place like a person does, and its arrow is drawn into the picture. Places are parts of the screen, 0-1. */
final class Cursor {
    private record Go(double from, double to, double x, double y) {}
    private record Do(double at, Runnable what) {}

    private static Cursor on;
    private final List<Go> ways = new ArrayList<>();
    private final List<Do> things = new ArrayList<>();
    private double x = 0.62, y = 0.7, px, py, pressed = -9;
    private boolean down;
    private int done;
    private double clock;

    static {
        ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> ScreenEvents.afterRender(s).register((screen, c, mx, my, d) -> { if (on != null) on.draw(c, screen.width, screen.height); }));
    }

    /** Reaches the place at the time to, after a way of so many seconds. */
    Cursor go(double to, double way, double x, double y) { ways.add(new Go(to - way, to, x, y)); return this; }
    Cursor at(double t, Runnable r) { things.add(new Do(t, r)); return this; }
    Cursor click(double t) { return at(t, this::press).at(t + 0.08, this::release); }
    Cursor press(double t) { return at(t, this::press); }
    Cursor release(double t) { return at(t, this::release); }
    Cursor wheel(double t, double by) { return at(t, () -> { var mc = MinecraftClient.getInstance(); if (mc.currentScreen != null) mc.currentScreen.mouseScrolled(sx(mc), sy(mc), 0, by); }); }

    static void stop() { on = null; }

    private double sx(MinecraftClient mc) { return x * mc.getWindow().getScaledWidth(); }
    private double sy(MinecraftClient mc) { return y * mc.getWindow().getScaledHeight(); }
    private Click here(MinecraftClient mc) { return new Click(sx(mc), sy(mc), new MouseInput(0, 0)); }
    private void press() { var mc = MinecraftClient.getInstance(); down = true; pressed = clock; var s = mc.currentScreen; if (s != null && net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(s).invoker().allowMouseClick(s, here(mc))) s.mouseClicked(here(mc), false); }
    private void release() { var mc = MinecraftClient.getInstance(); down = false; if (mc.currentScreen != null) mc.currentScreen.mouseReleased(here(mc)); }

    void frame(MinecraftClient mc, double s) {
        on = this;
        clock = s;
        double x0 = 0.62, y0 = 0.7;
        x = x0; y = y0;
        for (Go g : ways) {
            if (s < g.from) break;
            double k = Math.clamp((s - g.from) / (g.to - g.from), 0, 1), e = k * k * k * (k * (k * 6 - 15) + 10), bow = 0.10 * Math.sin(Math.PI * e);
            double dx = g.x - x0, dy = g.y - y0;
            x = x0 + dx * e - dy * bow; y = y0 + dy * e + dx * bow * 0.6;
            x0 = g.x; y0 = g.y;
            if (k < 1) break;
        }
        var w = mc.getWindow();
        put(mc.mouse, "x", x * w.getWidth());
        put(mc.mouse, "y", y * w.getHeight());
        double nx = sx(mc), ny = sy(mc);
        if (down && mc.currentScreen != null && (nx != px || ny != py)) mc.currentScreen.mouseDragged(here(mc), nx - px, ny - py);
        px = nx; py = ny;
        while (done < things.size() && things.get(done).at <= s) things.get(done++).what.run();
    }

    private static void put(Mouse m, String name, double v) {
        try { Field f = Mouse.class.getDeclaredField(name); f.setAccessible(true); f.setDouble(m, v); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    // the arrow in eleven rows, drawn in steps finer than a pixel of the interface
    private static final String[] ARROW = {"#", "##", "#.#", "#..#", "#...#", "#....#", "#.....#", "#......#", "#.......#", "#........#", "#.....#####", "#..#..#", "#.# #..#", "##  #..#", "#    #..#", "     #..#", "      ##"};

    private void draw(DrawContext c, int w, int h) {
        double push = Math.max(0, 1 - Math.abs(clock - pressed - 0.05) / 0.12);
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate((float) (x * w), (float) (y * h));
        float k = (float) (0.72 * (1 - 0.18 * push));
        m.scale(k, k);
        for (int r = 0; r < ARROW.length; r++) for (int i = 0; i < ARROW[r].length(); i++) {
            char q = ARROW[r].charAt(i);
            if (q != ' ') c.fill(i, r, i + 1, r + 1, q == '#' ? 0xFF101116 : 0xFFFFFFFF);
        }
        m.popMatrix();
    }
}
