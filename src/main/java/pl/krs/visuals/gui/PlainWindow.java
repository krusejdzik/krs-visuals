package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** A small window in the style of the panel: title, buttons, one text field. Pictures go into {@link #later} and are drawn over the rest. */
abstract class PlainWindow extends Screen {
    private record Hit(float x, float y, float w, float h, IntConsumer press) {}

    private static volatile boolean choosing;

    protected final Screen parent;
    protected Gfx g;
    protected double mx, my;
    protected float x, y, w, h;
    protected String typed = "";
    protected boolean typing;
    protected int most = 16;
    protected final List<Consumer<DrawContext>> later = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private final String name;
    private final int wide, tall;

    PlainWindow(Screen parent, String name, int wide, int tall) {
        super(Text.literal(name));
        this.parent = parent;
        this.name = name;
        this.wide = wide;
        this.tall = tall;
    }

    /** Draws everything below the title; right is where the buttons of the title row may end. */
    protected abstract void body(float right);
    /** Without the window and its title: the whole screen belongs to {@link #body}. */
    protected boolean bare() { return false; }
    /** The text field has been confirmed. */
    protected void enter() {}

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { MinecraftClient.getInstance().setScreen(parent); }
    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) { ctx.fill(0, 0, width, height, MinecraftClient.getInstance().world == null ? 0x30000000 : 0x78000000); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mx = mc.mouse.getScaledX(mc.getWindow());
        my = mc.mouse.getScaledY(mc.getWindow());
        hits.clear();
        later.clear();
        g = new Gfx(ctx, textRenderer);
        w = (float) Math.floor(Math.min(width - 16, wide));
        h = (float) Math.floor(Math.min(height - 16, tall));
        x = Math.round((width - w) / 2);
        y = Math.round((height - h) / 2);
        if (bare()) {
            float edge = Math.max(14, Math.min(width, height) * 0.05f);
            w = (float) Math.floor(Math.min(width - 2 * edge, wide));
            h = (float) Math.floor(Math.min(height - 2 * edge, tall));
            x = Math.round((width - w) / 2);
            y = Math.round((height - h) / 2);
            g.begin();
            body(x + w);
            g.end();
            for (var l : List.copyOf(later)) l.accept(ctx);
            return;
        }
        g.begin();
        float hair = g.hair();
        g.rrect(x, y, w, h, 12, Ui.BORDER);
        g.rrect(x + hair, y + hair, w - 2 * hair, h - 2 * hair, 12 - hair, Ui.WIN);
        g.textMid(name, x + 14, y + 23, Weight.SEMIBOLD, 1.25f, Ui.TEXT);
        boolean hv = over(x + w - 36, y + 12, 22, 22);
        if (hv) g.rrect(x + w - 36, y + 12, 22, 22, 7, Ui.FIELD);
        g.icon(Icon.CLOSE, x + w - 25, y + 23, 13, hv ? Ui.TEXT : Ui.TEXT2);
        hit(x + w - 36, y + 12, 22, 22, b -> close());
        body(x + w - 42);
        g.end();
        for (var l : List.copyOf(later)) l.accept(ctx);
    }

    protected boolean over(float x, float y, float w, float h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    protected void hit(float x, float y, float w, float h, IntConsumer press) { hits.add(new Hit(x, y, w, h, press)); }

    /** A button that ends at right; returns its left edge. */
    protected float button(Icon icon, String label, float right, float y, boolean strong, Runnable press) {
        float w = g.textWidth(label, Weight.MEDIUM, 1) + (icon == null ? 18 : 30), x = right - w;
        boolean hv = over(x, y, w, 22);
        int a = Ui.accent(), fill = strong ? hv ? Ui.mix(a, Ui.WHITE, 0.12f) : a : hv ? Ui.FIELD_HOVER : Ui.FIELD, ink = strong ? Ui.onAccent(a) : Ui.TEXT;
        g.rrect(x, y, w, 22, 8, fill);
        if (icon != null) g.icon(icon, x + 13, y + 11, 12, ink);
        g.textMid(label, x + (icon == null ? 9 : 22), y + 11, Weight.MEDIUM, 1, ink);
        hit(x, y, w, 22, b -> { if (b == 0) press.run(); });
        return x;
    }

    protected void field(String empty, float x, float y, float w) {
        g.rrectBorder(x, y, w, 22, 8, Ui.FIELD_DEEP, typing ? Ui.accent() : over(x, y, w, 22) ? Ui.BORDER_STRONG : Ui.BORDER, g.hair());
        boolean hint = typed.isEmpty() && !typing;
        g.textMid(g.fit(hint ? empty : typed + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "|" : ""), Weight.MEDIUM, 1, w - 18), x + 9, y + 11, Weight.MEDIUM, 1, hint ? Ui.TEXT3 : Ui.TEXT);
        hit(x, y, w, 22, b -> typing = true);
    }

    protected void tabs(String[] name, int on, float x, float y, float w, IntConsumer pick) {
        float cell = w / name.length;
        g.rrect(x, y, w, 24, 8, Ui.FIELD_DEEP);
        for (int i = 0; i < name.length; i++) {
            int n = i;
            boolean hv = over(x + i * cell, y, cell, 24);
            if (on == i) g.rrect(x + i * cell + 2, y + 2, cell - 4, 20, 6.5f, Ui.RAISED);
            g.textMid(name[i], x + (i + 0.5f) * cell - g.textWidth(name[i], Weight.MEDIUM, 1) / 2, y + 12, Weight.MEDIUM, 1, on == i || hv ? Ui.TEXT : Ui.TEXT2);
            hit(x + i * cell, y, cell, 24, b -> pick.accept(n));
        }
    }

    protected void centred(String s, float x, float w, float y, float size, int color) {
        s = g.fit(s, Weight.MEDIUM, size, w);
        g.textMid(s, x + w / 2 - g.textWidth(s, Weight.MEDIUM, size) / 2, y, Weight.MEDIUM, size, color);
    }

    /** The window of the system for choosing files, on its own thread. */
    protected static void files(String title, String kind, String label, Consumer<List<Path>> got) {
        if (choosing) return;
        choosing = true;
        Thread t = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer kinds = stack.mallocPointer(1);
                kinds.put(0, stack.UTF8(kind));
                String s = TinyFileDialogs.tinyfd_openFileDialog(title, "", kinds, label, true);
                if (s != null) got.accept(Arrays.stream(s.split("\\|")).map(Path::of).toList());
            } finally {
                choosing = false;
            }
        }, "krs-choose");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        mx = click.x();
        my = click.y();
        typing = false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit t = hits.get(i);
            if (mx >= t.x && mx < t.x + t.w && my >= t.y && my < t.y + t.h) { t.press.accept(click.button()); break; }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput in) {
        if (!typing || typed.length() >= most) return false;
        typed += Character.toString(in.codepoint());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (!typing) return super.keyPressed(in);
        int key = in.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) typing = false;
        else if (key == GLFW.GLFW_KEY_ENTER) { typing = false; enter(); }
        else if (key == GLFW.GLFW_KEY_BACKSPACE && !typed.isEmpty()) typed = typed.substring(0, typed.offsetByCodePoints(typed.length(), -1));
        else if (in.isPaste()) {
            typed += MinecraftClient.getInstance().keyboard.getClipboard().strip();
            if (typed.length() > most) typed = typed.substring(0, most);
        }
        return true;
    }
}
