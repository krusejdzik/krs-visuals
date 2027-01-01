package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.render.MenuScene;
import pl.krs.visuals.screen.GameMenu;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Png;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Joining a server or opening a world: a flight through the sky of the menu, the picture of the server with a comet around it, three steps, and in the end
 * the world opening in a circle. It only shows what the game is doing and never makes joining longer.
 */
public final class JoinShow {
    private static final String[][] STEPS = {{"Łączenie", "Connecting"}, {"Logowanie", "Logging in"}, {"Świat", "World"}};

    private static String step(int i) { return Lang.t(STEPS[i][0], STEPS[i][1]); }

    private static boolean active;
    private static ServerInfo server;
    private static String name = "";
    private static WorldIcon icon;
    private static boolean pictured;
    private static int step;
    private static long from, last, arrived, asked;
    private static float bar, shown, ring = 1;
    private static int color;
    // where the picture lay in the menu, so it can fly from there to the middle
    private static float[] place;
    private static long placed;

    /** The menu tells where the picture of the server is and what light it has, right before joining. */
    static void from(float x, float y, float size, int hue) { place = new float[]{x, y, size}; placed = System.nanoTime(); color = hue; }

    private JoinShow() {}

    /** The game begins to connect. */
    public static void start(ServerInfo s) {
        begin();
        server = s;
        name = s == null ? "" : s.name.isBlank() ? s.address : s.name.replaceAll("§.", "");
    }

    private static void begin() {
        active = true;
        server = null;
        name = "";
        step = 0;
        bar = shown = 0;
        ring = 1;
        if (System.nanoTime() - placed > 1_500_000_000L) { place = null; color = 0; }
        pictured = false;
        from = last = asked = System.nanoTime();
        arrived = 0;
        drop();
    }

    private static void drop() { if (icon != null) icon.close(); icon = null; }

    /** Whether the flight is shown on this screen instead of the game's own picture. */
    public static boolean covers(Screen s) {
        if (!GameMenu.join()) return false;
        if (s instanceof ConnectScreen) return true;
        return s instanceof LevelLoadingScreen && (active || MinecraftClient.getInstance().world == null);
    }

    /** Called before every screen in front of the sky. */
    static void seen(Screen s, boolean joins) {
        if (joins) { if (!active) begin(); asked = System.nanoTime(); return; }
        // short messages of the game may come in between; any menu ends it
        if (s instanceof TitleMenu || s instanceof PlainWindow || s instanceof net.minecraft.client.gui.screen.DisconnectedScreen || System.nanoTime() - asked > 1_500_000_000L) { active = false; MenuScene.fly(0); }
    }

    /** Draws over the finished world right after joining; called once per picture of the HUD. */
    public static void arrive() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active || mc.world == null || mc.currentScreen != null) return;
        long now = System.nanoTime();
        if (now - asked > 3_000_000_000L && arrived == 0) { active = false; MenuScene.fly(0); return; }
        if (arrived == 0) arrived = now;
        double t = (now - arrived) / 1.05e9;
        if (t >= 1) { active = false; MenuScene.fly(0); drop(); return; }
        MenuScene.fly(1);
        MenuScene.draw(0, 0, 0.02 + 1.25 * t * t * (1.6 - 0.6 * t));
    }

    public static boolean connecting(ConnectScreen s, DrawContext c, int mouseX, int mouseY, float delta, Text status) {
        if (!covers(s)) return false;
        String key = status != null && status.getContent() instanceof TranslatableTextContent t ? t.getKey() : "";
        // the game names its own steps; an encrypted login comes before the last one
        int now = key.contains("joining") || key.contains("transferring") ? 2 : key.contains("authorizing") || key.contains("encrypting") || key.contains("negotiating") ? 1 : 0;
        if (now > step) { step = now; ring = 0; }
        MenuScene.fly(0.45 + 0.2 * step);
        float bottom = draw(s, c, MenuSkin.text(status).getString(), -1);
        for (var e : s.children()) if (e instanceof ClickableWidget w) {
            w.setWidth(110);
            w.setPosition(s.width / 2 - 55, Math.round(Math.min(s.height - 34, bottom + 22)));
            w.render(c, mouseX, mouseY, delta);
        }
        return true;
    }

    public static boolean loading(LevelLoadingScreen s, DrawContext c, float progress) {
        if (!covers(s)) return false;
        if (step < 2) { step = 2; ring = 0; }
        MenuScene.fly(1);
        draw(s, c, server == null ? Lang.t("Wczytuję świat", "Loading world") : Lang.t("Wczytuję okolicę", "Loading the area"), progress);
        return true;
    }

    private static void picture() {
        if (pictured) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        byte[] bytes = null;
        String id = null;
        if (server != null) { bytes = server.getFavicon(); id = "join-" + server.address; }
        else if (mc.getServer() != null) {
            name = mc.getServer().getSaveProperties().getLevelName();
            Path p = mc.getServer().getSavePath(WorldSavePath.ROOT).resolve("icon.png");
            try { if (Files.isRegularFile(p)) bytes = pl.krs.visuals.util.Bounded.read(p, Png.ICON_BYTES); } catch (Exception ignored) {}
            id = "join-world";
        } else return;
        pictured = true;
        if (bytes == null) return;
        try {
            icon = WorldIcon.forServer(mc.getTextureManager(), id);
            icon.load(Png.icon(bytes));
        } catch (Throwable e) { drop(); }
    }

    /** Returns where the drawing ends. */
    private static float draw(Screen s, DrawContext c, String status, float progress) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        picture();
        shown = Ui.approach(shown, 1, 5, dt);
        // each step has its part; the last one is as full as the world is
        float goal = step == 0 ? 0.24f : step == 1 ? 0.56f : progress < 0 ? 0.72f : 0.72f + 0.28f * progress;
        bar = Ui.approach(bar, goal, step == 0 ? 1.4f : 3.2f, dt);
        double time = (now - from) / 1e9;
        float u = Math.clamp(Math.min(s.width / 640f, s.height / 360f), 0.7f, 1.8f), cx = s.width / 2f, cy = s.height * 0.40f, size = 62 * u, in = Ui.easeOut(shown), breath = 1 + 0.018f * (float) Math.sin(time * 2.6);
        int a = color == 0 ? Ui.accent() : color;
        MenuScene.tint(a);
        // the picture flies in from the list on a light curve, everything else waits for it
        float go = place == null ? 1 : Ui.easeInOut((float) ((now - placed) / 0.62e9)), px = cx, py = cy;
        if (go < 1) { px = Ui.lerp(place[0] + place[2] / 2, cx, go); py = Ui.lerp(place[1] + place[2] / 2, cy, go) - (float) Math.sin(Math.PI * go) * 26 * u; in = Ui.easeOut(go * 1.6f - 0.6f); }
        ring = Ui.approach(ring, 1, 2.6f, dt);
        Gfx g = new Gfx(c, mc.textRenderer);
        g.begin();
        g.glow(px, py, size * (1.9f + 0.1f * (float) Math.sin(time * 2.6)), size * (1.9f + 0.1f * (float) Math.sin(time * 2.6)), Ui.fade(a, 0.42f));
        // every finished step sends a wave of light out
        if (ring < 0.99f) for (int i = 0; i < 96; i++) {
            double at = i * Math.PI / 48;
            float r = size * (0.9f + 2.2f * ring);
            g.glow(cx + (float) Math.cos(at) * r, cy + (float) Math.sin(at) * r, 9 * u, 9 * u, Ui.fade(Ui.mix(a, Ui.WHITE, 0.4f), 0.55f * (1 - ring) * (1 - ring)));
        }
        g.setAlpha(in);
        // two comets circle the picture
        for (int k = 0; k < 2; k++) for (int i = 0; i < 90; i++) {
            double at = time * (k == 0 ? 2.3 : -1.6) + k * 2.1 - i * 0.022 * (k == 0 ? 1 : -1), tail = 1 - i / 90.0;
            float r = (size * (k == 0 ? 0.86f : 1.02f)) * breath;
            g.disc(cx + (float) Math.cos(at) * r, cy + (float) Math.sin(at) * r, (float) ((k == 0 ? 2.1 : 1.3) * u * (0.35 + 0.65 * tail)), Ui.fade(i < 4 ? Ui.WHITE : k == 0 ? Ui.mix(a, Ui.WHITE, 0.2f) : Ui.WHITE, (float) (tail * tail * (k == 0 ? 0.9 : 0.4))));
        }
        float half = go < 1 ? Ui.lerp(place[2] / 2, size * 0.5f, go) : size * 0.5f * (place == null ? 0.8f + 0.2f * in : 1) * breath;
        g.setAlpha(go < 1 ? 1 : in);
        g.rrect(px - half - 3 * u, py - half - 3 * u, half * 2 + 6 * u, half * 2 + 6 * u, 7 * u, Ui.fade(a, 0.85f));
        g.rrect(px - half - 2 * u, py - half - 2 * u, half * 2 + 4 * u, half * 2 + 4 * u, 6 * u, 0xFF14151B);
        if (icon == null) g.icon(server == null ? Gfx.Icon.LAYERS : Gfx.Icon.GLOBE, px, py, half * 1.1f, Ui.WHITE);
        else g.image(icon.getTextureId(), px - half, py - half, half * 2, 1);
        g.setAlpha(in);
        cy += (1 - in) * 10 * u;
        float y = cy + size * 1.02f + 22 * u;
        String title = g.fit(name.isEmpty() ? server == null ? Lang.t("Twój świat", "Your world") : Lang.t("Serwer", "Server") : name, Weight.SEMIBOLD, 2 * u, s.width - 40);
        g.textMid(title, cx - g.textWidth(title, Weight.SEMIBOLD, 2 * u) / 2, y, Weight.SEMIBOLD, 2 * u, Ui.WHITE);
        y += 18 * u;
        long seconds = (long) time;
        String under = status.replaceAll("[.…]+$", "") + (seconds >= 6 ? "  ·  " + seconds + " s" : "");
        g.textMid(under, cx - g.textWidth(under, Weight.MEDIUM, 1.02f * u) / 2, y, Weight.MEDIUM, 1.02f * u, 0xFFC9CBD6);
        y += 20 * u;
        // the steps
        float w = 246 * u, x = cx - w / 2, gap = 5 * u, part = (w - gap * 2) / 3;
        float[] ends = {0.33f, 0.66f, 1};
        for (int i = 0; i < 3; i++) {
            float bx = x + i * (part + gap), low = i == 0 ? 0 : ends[i - 1], k = Math.clamp((bar - low) / (ends[i] - low), 0, 1);
            g.rrect(bx, y, part, 3.2f * u, 1.6f * u, 0x38FFFFFF);
            if (k > 0.03f) g.rrect(bx, y, Math.max(3.2f * u, part * k), 3.2f * u, 1.6f * u, Ui.mix(a, Ui.WHITE, 0.15f));
            // a light runs over the step that is going on
            if (i == step && k > 0.03f) {
                float run = (float) (time * 0.9 % 1) * part * k, wide = Math.min(16 * u, part * k - run);
                if (wide > 1) g.rrect(bx + run, y, wide, 3.2f * u, 1.6f * u, 0x90FFFFFF);
            }
            g.textMid(step(i), bx + part / 2 - g.textWidth(step(i), Weight.MEDIUM, 0.86f * u) / 2, y + 12 * u, Weight.MEDIUM, 0.86f * u, i < step ? 0xFFC9CBD6 : i == step ? Ui.WHITE : 0x80FFFFFF);
        }
        g.end();
        return y + 12 * u;
    }

    static void image(DrawContext c, Identifier id, float x, float y, float size, float alpha) {
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(size / 64, size / 64);
        c.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, 64, 64, 64, 64, Math.round(alpha * 255) << 24 | 0xFFFFFF);
        m.popMatrix();
    }
}
