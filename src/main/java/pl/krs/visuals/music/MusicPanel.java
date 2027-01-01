package pl.krs.visuals.music;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

/** Small card with the song that is playing: cover, title, artist, how far it is, and buttons that can be clicked while the chat is open. */
public class MusicPanel extends HudWidget {
    private static final int W = 168, H = 44, COVER = 32, PAD = 6, ROW = 17;
    private static final String[] BUTTONS = {"BACK", "TOGGLE", "NEXT"};

    private final BoolSetting buttons = add(new BoolSetting("Buttons", true));
    private long pressed;
    private int which;

    public MusicPanel() {
        super("MusicPanel", "Cover, title and progress of the song playing on your computer. Open the chat to click its buttons.");
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> click.button() != 0 || !click(click.x(), click.y()));
        });
    }

    /** The button under this point of the screen, or -1. */
    private int button(double x, double y) {
        if (!isEnabled() || !buttons.isOn() || NowPlaying.song() == null) return -1;
        int[] b = bounds(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        double u = (x - b[0]) / scale.get(), v = (y - b[1]) / scale.get();
        if (v < H - 3 || v > H + ROW) return -1;
        for (int i = 0; i < 3; i++) if (Math.abs(u - middle(i)) <= 12) return i;
        return -1;
    }

    private static int middle(int i) { return W / 2 + (i - 1) * 28; }

    private boolean click(double x, double y) {
        int i = button(x, y);
        if (i < 0) return false;
        NowPlaying.press(BUTTONS[i]);
        pressed = System.nanoTime();
        which = i;
        return true;
    }

    @Override
    public void onTick() { NowPlaying.want(); }

    @Override
    protected int[] measure() { return new int[]{W, buttons.isOn() && (NowPlaying.song() != null || editing) ? H + ROW : H}; }

    @Override
    protected int[] home(int sw, int sh, int w, int h) { return new int[]{sw - MARGIN - w, sh - MARGIN - h}; }

    @Override
    protected void draw(DrawContext ctx, int w, int h) {
        boolean none = NowPlaying.song() == null && !editing;
        NowPlaying.Song s = none ? new NowPlaying.Song(Lang.t("Nic nie gra", "Nothing is playing"), Lang.t("Włącz piosenkę na komputerze", "Play a song on your computer")) : NowPlaying.song() == null ? new NowPlaying.Song(Lang.t("Tytuł piosenki", "Song title"), Lang.t("Wykonawca", "Artist")) : NowPlaying.song();
        HudDraw.tile(ctx, 0, 0, w, h, 6, TILE);
        Identifier cover = NowPlaying.cover();
        if (cover != null) ctx.drawTexture(RenderPipelines.GUI_TEXTURED, cover, PAD, PAD, 0, 0, COVER, COVER, 96, 96, 96, 96);
        else HudDraw.tile(ctx, PAD, PAD, COVER, COVER, 4, 0xFF2A2D35);
        int x = PAD + COVER + 7, room = w - x - PAD;
        line(ctx, s.title(), true, x, 7, room, VALUE);
        line(ctx, s.artist(), false, x, 18, room, LABEL);
        if (none) return;
        double len = NowPlaying.length(), t = len > 0 ? Math.min(len, NowPlaying.time()) : NowPlaying.time();
        Text clock = Fonts.medium(NowPlaying.isPlaying() || editing ? time(t) : Lang.t("Pauza", "Paused"));
        int cw = mc.textRenderer.getWidth(clock), bar = room - cw - 6;
        ctx.drawText(mc.textRenderer, clock, w - PAD - cw, 29, LABEL, false);
        HudDraw.tile(ctx, x, 32, bar, 3, 1.5f, 0xFF3A3E48);
        if (len > 0 && t > 0) HudDraw.tile(ctx, x, 32, Math.max(3, (float) (bar * t / len)), 3, 1.5f, Bridges.STYLE.accent(0) | 0xFF000000);
        if (!buttons.isOn()) return;
        boolean open = mc.currentScreen instanceof ChatScreen;
        int over = open ? button(mc.mouse.getScaledX(mc.getWindow()), mc.mouse.getScaledY(mc.getWindow())) : -1;
        for (int i = 0; i < 3; i++) {
            int m = middle(i), y = H + 4;
            boolean now = which == i && System.nanoTime() - pressed < 160_000_000L;
            if (i == over || now) HudDraw.tile(ctx, m - 12, H - 2, 24, 15, 4, now ? Bridges.STYLE.accent(0) | 0xFF000000 : 0xFF343842);
            int col = open || now ? VALUE : LABEL;
            if (i == 1 && NowPlaying.isPlaying()) { ctx.fill(m - 3, y - 2, m - 1, y + 6, col); ctx.fill(m + 1, y - 2, m + 3, y + 6, col); continue; }
            // triangles, row by row; the bar stands on the side they point to
            for (int r = 0; r < 8; r++) {
                int wide = Math.min(r, 7 - r) + 1, from = m - (i == 1 ? 1 : 2);
                if (i == 0) ctx.fill(m + 3 - wide, y - 2 + r, m + 3, y - 1 + r, col);
                else ctx.fill(from, y - 2 + r, from + wide, y - 1 + r, col);
            }
            if (i != 1) ctx.fill(i == 0 ? m - 3 : m + 3, y - 2, i == 0 ? m - 2 : m + 4, y + 6, col);
        }
    }

    private static String time(double t) { return (int) t / 60 + ":" + (t % 60 < 10 ? "0" : "") + (int) (t % 60); }

    private record Cut(String s, boolean bold, int room) {}
    private final java.util.Map<Cut, Text> cuts = new java.util.HashMap<>();

    private void line(DrawContext ctx, String s, boolean bold, int x, int y, int room, int color) {
        if (cuts.size() > 16) cuts.clear();
        ctx.drawText(mc.textRenderer, cuts.computeIfAbsent(new Cut(s, bold, room), MusicPanel::fit), x, y, color, false);
    }

    private static Text fit(Cut c) {
        String s = c.s;
        boolean bold = c.bold;
        Text t = bold ? Fonts.semibold(s) : Fonts.medium(s);
        for (int n = s.length(); mc.textRenderer.getWidth(t) > c.room && n > 1; ) {
            n--;
            String cut = s.substring(0, n).stripTrailing() + "…";
            t = bold ? Fonts.semibold(cut) : Fonts.medium(cut);
        }
        return t;
    }
}
