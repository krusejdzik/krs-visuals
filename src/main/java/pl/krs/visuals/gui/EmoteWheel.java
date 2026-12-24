package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.effect.EmoteMoves;
import pl.krs.visuals.effect.Emotes;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.util.Pl;

/** The wheel of emotes: hold the key, point, let go. A short press leaves it open for a click. Five pages: the player's own and all the others. */
public class EmoteWheel extends Screen {
    private static final int SLOTS = EmoteMoves.EACH, PAGES = EmoteMoves.PAGES.length + 1;
    private static int page;
    private static final Identifier[] WEDGES = new Identifier[SLOTS];
    private static int made;
    private static final EmoteDolls DOLLS = new EmoteDolls();

    private final long opened = System.nanoTime();
    private final float[] hot = new float[SLOTS];
    private float open, slide;
    private int pointed = -1, before = -1;
    private long since = System.nanoTime(), last = System.nanoTime();
    private boolean closing;
    private final double[] atX = new double[1], atY = new double[1];
    /** For tests: the mouse is here. */
    public double demoX = Double.NaN, demoY;

    public EmoteWheel() { super(Text.literal("Emotki")); }

    public static void show(int p) { page = p; }

    @Override public boolean shouldPause() { return false; }
    @Override public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {}

    private static int emote(int slot) { return page == 0 ? Emotes.own()[slot] : (page - 1) * SLOTS + slot; }

    /** On a large screen the writing grows with the wheel. */
    private float unit() { return Math.clamp(outer() / 118, 0.9f, 2.4f); }
    private float outer() { return Math.min(height * 0.44f, width * 0.36f); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        open = Ui.approach(open, 1, 16, dt);
        slide = Ui.approach(slide, 0, 14, dt);
        Gfx g = new Gfx(ctx, textRenderer);
        float cx = width / 2f, cy = height / 2f - 4, out = outer(), in = out * 0.44f, u = unit(), k = 0.90f + 0.10f * open;
        // asked for directly: a fast flick may take the mouse out of the window, where the game hears nothing of it
        GLFW.glfwGetCursorPos(mc.getWindow().getHandle(), atX, atY);
        double mx = Double.isNaN(demoX) ? atX[0] * width / Math.max(1, mc.getWindow().getWidth()) : demoX, my = Double.isNaN(demoX) ? atY[0] * height / Math.max(1, mc.getWindow().getHeight()) : demoY;
        double far = Math.hypot(mx - cx, my - cy);
        pointed = far < in * 0.62 ? -1 : (int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(mx - cx, cy - my)) / 360 * SLOTS), (long) SLOTS);
        if (pointed >= 0 && emote(pointed) < 0) pointed = -1;
        if (pointed != before) { before = pointed; since = now; }

        g.begin();
        g.setAlpha(open);
        g.rect(0, 0, width, height, 0x66080910);
        g.glow(cx, cy, out * 1.55f, out * 1.55f, 0x70060710);
        float r = out * k;
        wedges(Math.round(outer() * g.F));
        int accent = Ui.accent();
        for (int i = 0; i < SLOTS; i++) {
            hot[i] = Ui.approach(hot[i], i == pointed ? 1 : 0, 18, dt);
            float push = hot[i] * 4;
            double a = i * Math.PI * 2 / SLOTS;
            float ox = (float) Math.sin(a) * push, oy = (float) -Math.cos(a) * push;
            boolean empty = emote(i) < 0;
            wedge(ctx, g, i, cx + ox, cy + oy, r, Ui.mix(empty ? 0x8016171B : 0xE01B1C22, Ui.mix(0xFF1B1C22, accent, 0.62f), hot[i]));
        }
        g.end();

        SkinTextures skin = mc.player.getSkin();
        DOLLS.frame();
        float mid = (r + in) / 2, box = (r - in) * 0.86f;
        for (int i = 0; i < SLOTS; i++) {
            int e = emote(i);
            if (e < 0) continue;
            double a = i * Math.PI * 2 / SLOTS;
            float at = mid + hot[i] * 4, x = cx + (float) Math.sin(a) * at + slide * 14, y = cy - (float) Math.cos(a) * at - 4;
            EmoteMoves.Emote q = EmoteMoves.ALL.get(e);
            double t = hot[i] > 0.02 && i == pointed ? (now - since) / 1e9 : q.still();
            if (q.lasts() > 0) t %= q.lasts() + 0.25;
            if (open > 0.35f) DOLLS.draw(ctx, skin, e, t, x - box / 2, y - box / 2, box, box, box * 0.70f * (float) q.size() * k * (1 + 0.10f * hot[i]), 0);
        }
        // the names lie over the figures
        ctx.createNewRootLayer();
        g.begin();
        for (int i = 0; i < SLOTS; i++) {
            int e = emote(i);
            double a = i * Math.PI * 2 / SLOTS;
            float at = mid + hot[i] * 4, x = cx + (float) Math.sin(a) * at, y = cy - (float) Math.cos(a) * at;
            if (e < 0) { g.icon(Icon.PLUS, x, y, 12 * u, 0x60FFFFFF); continue; }
            String name = g.fit(Pl.t(EmoteMoves.ALL.get(e).name()), Weight.MEDIUM, 0.72f * u, (r - in) * 1.02f);
            g.textMid(name, x - g.textWidth(name, Weight.MEDIUM, 0.72f * u) / 2 + slide * 14, y + box * 0.39f, Weight.MEDIUM, 0.72f * u, Ui.mix(0xFFC9CBD4, Ui.WHITE, hot[i]));
        }
        String head = page == 0 ? "Moje emotki" : EmoteMoves.PAGES[page - 1];
        middle(g, head, cx, cy - 7 * u, 1.12f * u, Weight.SEMIBOLD, Ui.TEXT);
        for (int i = 0; i < PAGES; i++) g.disc(cx + (i - (PAGES - 1) / 2f) * 9 * u, cy + 7 * u, (i == page ? 2.4f : 1.7f) * u, i == page ? accent : 0xFF63656F);
        middle(g, "Rolka: strona", cx, cy + 19 * u, 0.70f * u, Weight.MEDIUM, Ui.TEXT3);
        boolean gear = far < in * 0.62 && my > cy + 26 * u;
        g.icon(Icon.GEAR, cx, cy + 33 * u, 11 * u, gear ? Ui.WHITE : Ui.TEXT3);
        if (!Emotes.free()) {
            String no = "Teraz się nie da: postać musi stać na ziemi";
            float tw = g.textWidth(no, Weight.MEDIUM, 0.9f);
            g.rrect(cx - tw / 2 - 10, 10, tw + 20, 20, 10, 0xD0202127);
            middle(g, no, cx, 20, 0.9f, Weight.MEDIUM, Ui.TEXT);
        }
        g.end();
    }

    private static void middle(Gfx g, String s, float x, float y, float size, Weight w, int color) { g.textMid(s, x - g.textWidth(s, w, size) / 2, y, w, size, color); }

    // ------------------------------------------------------------------ the parts of the ring, painted once per size

    private void wedge(DrawContext ctx, Gfx g, int i, float cx, float cy, float r, int color) {
        if (WEDGES[i] == null) return;
        int s = Math.round(2 * r * g.F), a = Math.round((color >>> 24) * g.alpha());
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, WEDGES[i], Math.round((cx - r) * g.F), Math.round((cy - r) * g.F), 0f, 0f, s, s, s, s, color & 0xFFFFFF | a << 24);
    }

    private static void wedges(int r) {
        r = Math.min(r, 700);
        if (made == r) return;
        made = r;
        MinecraftClient mc = MinecraftClient.getInstance();
        double in = r * 0.44, gap = r * 0.012, round = r * 0.055, half = Math.PI / SLOTS, mid = (r + in) / 2, wide = (r - in) / 2 - 1;
        for (int n = 0; n < SLOTS; n++) {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, 2 * r, 2 * r, true);
            for (int y = 0; y < 2 * r; y++) for (int x = 0; x < 2 * r; x++) {
                double dx = x + 0.5 - r, dy = r - y - 0.5, d = Math.hypot(dx, dy);
                if (d > r || d < in - 1) continue;
                double a = Math.atan2(dx, dy) - n * 2 * half;
                a = Math.abs(a - Math.rint(a / (2 * Math.PI)) * 2 * Math.PI);
                if (a > half * 1.05) continue;
                double qx = gap - d * Math.sin(half - a) + round, qy = Math.abs(d - mid) - wide + round;
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - round;
                int al = (int) Math.round(255 * Math.max(0, Math.min(1, 0.5 - sd)));
                if (al > 0) img.setColorArgb(x, y, al << 24 | 0xFFFFFF);
            }
            Identifier id = Identifier.of(KrsVisuals.MOD_ID, "gen/wedge_" + n);
            mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "krsvisuals wedge", img));
            WEDGES[n] = id;
        }
    }

    // ------------------------------------------------------------------ hands

    private void choose(int slot) {
        if (closing) return;
        int e = slot < 0 ? -1 : emote(slot);
        closing = true;
        MinecraftClient.getInstance().setScreen(null);
        if (e >= 0) Emotes.play(e);
    }

    private void turn(int by) { page = Math.floorMod(page + by, PAGES); slide = by; before = -1; since = System.nanoTime(); }

    @Override
    public boolean mouseClicked(Click c, boolean doubled) {
        float cy = height / 2f - 4, in = outer() * 0.44f;
        if (Math.hypot(c.x() - width / 2f, c.y() - cy) < in * 0.62) {
            if (c.y() > cy + 26 * unit()) MinecraftClient.getInstance().setScreen(new EmoteScreen(null)); else turn(c.button() == 1 ? -1 : 1);
        } else if (c.button() == 0) choose(pointed); else choose(-1);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) { if (v != 0) turn(v > 0 ? -1 : 1); return true; }

    @Override
    public boolean keyPressed(KeyInput in) {
        int n = in.key() - GLFW.GLFW_KEY_1;
        if (n >= 0 && n < SLOTS) { choose(n); return true; }
        if (KrsVisuals.emoteKey().matchesKey(in)) { if (tapped) choose(-1); return true; } // while it is held the key only repeats itself
        return super.keyPressed(in);
    }

    @Override
    public boolean keyReleased(KeyInput in) {
        // held and let go: that is the choice; a short press leaves the wheel open
        if (KrsVisuals.emoteKey().matchesKey(in) && System.nanoTime() - opened > 280_000_000L && !tapped) { choose(pointed); return true; }
        if (KrsVisuals.emoteKey().matchesKey(in)) tapped = true;
        return super.keyReleased(in);
    }
    private boolean tapped;
}
