package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.effect.CustomSkin;
import pl.krs.visuals.effect.EmoteMoves;
import pl.krs.visuals.effect.Emotes;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Pl;

/** Which emotes are on the first page of the wheel: choose a slot, then an emote. */
public class EmoteScreen extends PlainWindow {
    private static int tab, slot;
    private int over = -1;
    private long since;

    public EmoteScreen(Screen parent) { super(parent, Lang.t("Emotki na kole", "Emotes on the wheel"), 470, 312); }

    public static void show(int page) { tab = page; }

    @Override public void close() { ConfigManager.save(); super.close(); }

    static SkinTextures skin() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) return mc.player.getSkin();
        return CustomSkin.apply(mc.getSession().getUsername(), DefaultSkinHelper.getSkinTextures(mc.getGameProfile()));
    }

    @Override
    protected void body(float right) {
        button(Icon.REFRESH, Lang.t("Przywróć", "Restore"), right, y + 12, false, Emotes::ownAgain);
        int[] own = Emotes.own();
        SkinTextures skin = skin();
        float bx = x + 14, bw = w - 28, gap = 5, cell = (bw - gap * 7) / 8, top = y + 44;
        for (int i = 0; i < 8; i++) {
            int n = i;
            float cx = bx + i * (cell + gap);
            boolean on = slot == i, hv = over(cx, top, cell, 62);
            g.rrectBorder(cx, top, cell, 62, 8, hv ? Ui.CARD_HOVER : Ui.CARD, on ? Ui.accent() : Ui.BORDER, on ? 1.5f : g.hair());
            if (own[i] < 0) g.icon(Icon.PLUS, cx + cell / 2, top + 27, 12, Ui.TEXT3);
            else {
                EmoteMoves.Emote e = EmoteMoves.ALL.get(own[i]);
                later.add(c -> EmoteDolls.draw(c, skin, own[n], e.still(), cx + 2, top + 2, cell - 4, 47, 36 * (float) e.size(), 0));
                centred(Pl.t(e.name()), cx + 3, cell - 6, top + 54, 0.74f, on ? Ui.TEXT : Ui.TEXT2);
            }
            hit(cx, top, cell, 62, b -> { slot = n; if (b == 1) { own[n] = -1; Emotes.own(own); } });
        }
        g.textMid(Lang.t("Kliknij miejsce, a potem emotkę. Prawy przycisk opróżnia miejsce.", "Click a slot, then an emote. Right click empties the slot."), bx, top + 74, Weight.MEDIUM, 0.85f, Ui.TEXT3);
        String[] pages = new String[EmoteMoves.PAGES.length];
        for (int p = 0; p < pages.length; p++) pages[p] = EmoteMoves.page(p);
        tabs(pages, tab, bx, top + 86, bw, i -> tab = i);
        float list = top + 118, th = (y + h - 14 - list - gap) / 2, tw = (bw - gap * 3) / 4;
        int seen = -1;
        for (int i = 0; i < 8; i++) {
            int e = tab * 8 + i;
            EmoteMoves.Emote q = EmoteMoves.ALL.get(e);
            float cx = bx + i % 4 * (tw + gap), cy = list + i / 4 * (th + gap);
            boolean hv = over(cx, cy, tw, th), on = own[slot] == e;
            if (hv) seen = e;
            g.rrectBorder(cx, cy, tw, th, 8, hv ? Ui.CARD_HOVER : Ui.CARD, on ? Ui.accent() : Ui.BORDER, on ? 1.5f : g.hair());
            double t = hv && over == e ? (System.nanoTime() - since) / 1e9 : q.still();
            double at = q.lasts() > 0 ? t % (q.lasts() + 0.25) : t;
            later.add(c -> EmoteDolls.draw(c, skin, e, at, cx + 2, cy + 2, tw * 0.46f, th - 4, (th - 12) * 0.80f * (float) q.size(), 0));
            float tx = cx + tw * 0.46f, room = tw * 0.54f - 5;
            var lines = g.wrap(Pl.t(q.name()), Weight.MEDIUM, 0.84f, room, 2);
            for (int l = 0; l < lines.size(); l++) g.textMid(lines.get(l), tx, cy + th / 2 + (l - (lines.size() - 1) / 2f) * 10, Weight.MEDIUM, 0.84f, hv || on ? Ui.TEXT : Ui.TEXT2);
            hit(cx, cy, tw, th, b -> { own[slot] = e; Emotes.own(own); slot = (slot + 1) % 8; });
        }
        if (seen != over) { over = seen; since = System.nanoTime(); }
    }
}
