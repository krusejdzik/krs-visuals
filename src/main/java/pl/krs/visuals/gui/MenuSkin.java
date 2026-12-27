package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.text.MutableText;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import pl.krs.visuals.effect.GameMenu;
import pl.krs.visuals.render.MenuScene;
import pl.krs.visuals.util.Lang;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How the game's own buttons, sliders, lists and fields look in our menus. */
public final class MenuSkin {
    private static final StyleSpriteSource FONT = new StyleSpriteSource.Font(Identifier.of("krsvisuals", "medium"));
    private static final Pattern HOLE = Pattern.compile("%(?:(\\d+)\\$)?([sd%])");
    private static final Map<ClickableWidget, float[]> GLOW = new WeakHashMap<>();
    private static long frame = System.nanoTime();
    private static float dt;
    private static Screen shown;
    private static long born;
    private static TranslationStorage words;
    static { Lang.whenChanged(() -> words = null); }

    private MenuSkin() {}

    /** Runs before every screen. */
    public static void before(Screen s) {
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - frame) / 1e9f);
        frame = now;
        if (shown != s) { shown = s; born = now; }
        boolean stage = s instanceof SettingsScreen p && p.staged();
        boolean joins = JoinShow.covers(s);
        if (GameMenu.landscape() || stage || joins) {
            JoinShow.seen(s, joins);
            if (joins) MenuScene.look(0, 6, 0);
            else if (s instanceof TitleMenu) MenuScene.look(0, 0, 0);
            else if (s instanceof ServersMenu) MenuScene.look(-13, 4, 9);
            else if (s instanceof GameOptionsScreen || s instanceof OptionsMenu) MenuScene.look(14, 5, 6);
            else if (s instanceof WorldsMenu || s instanceof net.minecraft.client.gui.screen.world.SelectWorldScreen) MenuScene.look(-9, -5, 7);
            else MenuScene.look(6, -3, 4);
            boolean title = s instanceof TitleMenu, own = s instanceof SettingsScreen || s instanceof PlainWindow || s instanceof PlayerScreen;
            MenuScene.draw(title ? 0.45f : s instanceof CardsMenu ? 0.25f : 0, title || joins ? 0 : s instanceof CardsMenu ? 0.16f : own ? stage ? 0 : 0.10f : 0.30f);
            if (stage) ((SettingsScreen) s).drawStage();
            else if (s instanceof TitleMenu t) t.drawStage();
        }
        OptionsMenu.arrange(s);
        String from = s.getClass().getName();
        labels = GameMenu.buttons() && (s instanceof GameOptionsScreen || s instanceof PackScreen || s instanceof GameMenuScreen || from.startsWith("net.minecraft.client.gui.screen.world.") || from.startsWith("net.minecraft.client.gui.screen.multiplayer."));
    }

    /** One step of a list on its way to where the wheel has sent it. */
    public static double slide(double now, double to) { return Math.abs(to - now) < 0.4 ? to : now + (to - now) * (1 - Math.exp(-16 * dt)); }

    /** How far to the right a row still is; at is its place down the list, 0-1. */
    public static float late(float at) {
        float k = Ui.easeOut(((System.nanoTime() - born) / 1e9f - 0.28f * Math.clamp(at, 0, 1)) / 0.38f);
        return k >= 1 ? 0 : (1 - k) * 60;
    }

    /** A light under the mouse, kept inside the button. */
    private static void light(Gfx g, float x, float y, float w, float h, float k) {
        if (k < 0.02f) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        float mx = (float) mc.mouse.getScaledX(mc.getWindow()), my = (float) mc.mouse.getScaledY(mc.getWindow());
        if (mx < x - 2 || mx > x + w + 2 || my < y - 2 || my > y + h + 2) return;
        g.pushClip(x + 2, y + 1, w - 4, h - 2);
        g.glow(mx, my, 54, 30, Ui.fade(Ui.WHITE, 0.30f * k));
        g.popClip();
    }

    private static Gfx gfx(DrawContext c) { return new Gfx(c, MinecraftClient.getInstance().textRenderer); }

    private static float glow(ClickableWidget w, boolean on) {
        float[] v = GLOW.computeIfAbsent(w, k -> new float[1]);
        return v[0] = Ui.approach(v[0], on ? 1 : 0, 14, dt);
    }

    private static void plate(Gfx g, float x, float y, float w, float h, float r, float k, boolean active) {
        float hair = g.hair();
        int a = Ui.accent();
        if (k > 0.02f) g.rrect(x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, Ui.fade(a, 0.22f * k));
        g.rrect(x, y, w, h, r, active ? Ui.mix(0xFF3A3C47, a, k) : 0xFF26272E);
        g.rrect(x + hair, y + hair, w - 2 * hair, h - 2 * hair, r - hair, active ? Ui.mix(0xFF1D1E25, Ui.mix(0xFF1D1E25, a, 0.55f), k) : 0xFF17181D);
    }

    public static void button(DrawContext c, ClickableWidget w) {
        Gfx g = gfx(c);
        g.setAlpha(w.getAlpha());
        g.begin();
        float k = glow(w, w.active && w.isSelected());
        plate(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), Math.min(7, w.getHeight() / 2f), k, w.active);
        if (w.active) light(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), k);
        g.end();
    }

    public static void slider(DrawContext c, ClickableWidget w, double value) {
        Gfx g = gfx(c);
        g.setAlpha(w.getAlpha());
        g.begin();
        float k = glow(w, w.active && w.isSelected()), x = w.getX(), y = w.getY(), h = w.getHeight(), all = w.getWidth();
        plate(g, x, y, all, h, 7, k * 0.35f, w.active);
        float at = x + 3 + (all - 8) * (float) Math.clamp(value, 0, 1);
        if (w.active) {
            g.rrect(x + 2, y + 2, at - x, h - 4, 5, Ui.mix(0xFF1D1E25, Ui.accent(), 0.42f + 0.18f * k));
            light(g, x, y, all, h, 0.6f * k);
            if (k > 0.02f) g.glow(at + 1, y + h / 2, 12, h * 0.62f, Ui.fade(Ui.accent(), 0.55f * k));
            g.rrect(at, y + 3, 2, h - 6, 1, Ui.mix(Ui.accent(), Ui.WHITE, 0.30f + 0.5f * k));
        }
        g.end();
    }

    public static void tab(DrawContext c, ClickableWidget w, boolean open) {
        Gfx g = gfx(c);
        g.begin();
        float k = glow(w, open || w.isSelected());
        plate(g, w.getX() + 2, w.getY() + 2, w.getWidth() - 4, w.getHeight() - 4, 7, open ? k : 0.4f * k, true);
        g.end();
    }

    public static void field(DrawContext c, ClickableWidget w) {
        Gfx g = gfx(c);
        g.begin();
        g.rrectBorder(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 7, 0xFF15161B, w.isFocused() ? Ui.accent() : w.isHovered() ? Ui.BORDER_STRONG : Ui.BORDER, w.isFocused() ? 1 : g.hair());
        g.end();
    }

    public static void scrollbar(DrawContext c, int x, int y, int w, int h, boolean thumb) {
        Gfx g = gfx(c);
        g.begin();
        if (thumb) g.rrect(x + 1, y, w - 2, h, (w - 2) / 2f, Ui.mix(Ui.accent(), Ui.WHITE, 0.15f));
        else g.rrect(x + w / 2f - 1, y + 2, 2, h - 4, 1, 0x30FFFFFF);
        g.end();
    }

    public static void list(DrawContext c, int x, int y, int w, int h) { c.fill(x, y, x + w, y + h, 0x4A101116); }

    public static void chosen(DrawContext c, int x, int y, int w, int h) {
        Gfx g = gfx(c);
        g.begin();
        g.rrectBorder(x, y, w, h, 7, Ui.mix(0xFF1D1E25, Ui.accent(), 0.25f), Ui.accent(), 1);
        g.end();
    }

    // ------------------------------------------------------------------ texts

    /** The same text in our typeface, and in the language of the mod when the player wants the menus so. */
    public static Text text(Text t) {
        if (t == null || !GameMenu.buttons()) return t;
        Text p = GameMenu.polish() ? translated(t) : t;
        // pictures and rare alphabets have typefaces of their own
        return StyleSpriteSource.DEFAULT.equals(p.getStyle().getFont()) ? p.copy().styled(s -> s.withFont(FONT)) : p;
    }

    private static boolean labels;

    /** Words drawn straight on the screen, only while a menu is being drawn: never chat, signs, the HUD or windows of servers. */
    public static Text label(Text t) { return labels ? text(t) : t; }
    public static void after() { labels = false; }

    private static Text translated(Text t) {
        if (!(t.getContent() instanceof TranslatableTextContent c)) {
            if (t.getSiblings().stream().noneMatch(s -> s.getContent() instanceof TranslatableTextContent)) return t;
            MutableText out = t.copyContentOnly().setStyle(t.getStyle());
            t.getSiblings().forEach(s -> out.append(translated(s)));
            return out;
        }
        if (words == null) {
            var r = MinecraftClient.getInstance().getResourceManager();
            if (r == null) return t;
            TranslationStorage s = TranslationStorage.load(r, List.of(Lang.game()), false);
            if (!s.hasTranslation("gui.done")) return t;
            words = s;
        }
        if (!words.hasTranslation(c.getKey())) return t;
        String p = words.get(c.getKey(), c.getKey());
        MutableText out = Text.empty().setStyle(t.getStyle());
        Matcher m = HOLE.matcher(p);
        int at = 0, n = 0;
        while (m.find()) {
            if (m.start() > at) out.append(p.substring(at, m.start()));
            at = m.end();
            if (m.group(2).equals("%")) { out.append("%"); continue; }
            int i = m.group(1) != null ? Integer.parseInt(m.group(1)) - 1 : n++;
            if (i >= 0 && i < c.getArgs().length) out.append(c.getArgs()[i] instanceof Text a ? translated(a) : Text.literal(String.valueOf(c.getArgs()[i])));
        }
        if (at < p.length()) out.append(p.substring(at));
        t.getSiblings().forEach(s -> out.append(translated(s)));
        return out;
    }
}
