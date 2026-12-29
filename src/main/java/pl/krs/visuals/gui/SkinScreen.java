package pl.krs.visuals.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.effect.CustomSkin;
import pl.krs.visuals.effect.Skins;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.util.Lang;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Choosing a skin from the folder. Files can be dropped on the window. */
public class SkinScreen extends PlainWindow {
    private final Doll doll = new Doll();
    private int ticks, page;

    public SkinScreen(Screen parent) { this(parent, Lang.t("Własna skórka", "Custom skin")); }
    protected SkinScreen(Screen parent, String title) { super(parent, title, 480, 310); }

    /** What the chosen file is for; an empty name stands for the first tile. */
    protected String chosen() { return CustomSkin.get().isEnabled() ? CustomSkin.get().chosen() : ""; }
    protected void choose(String name) { CustomSkin.get().choose(name); }
    protected String plain() { return Lang.t("Zwykła", "Default"); }

    @Override protected void init() { Skins.refresh(); }
    @Override public void tick() { if (++ticks % 40 == 0) Skins.refresh(); }
    @Override public void close() { ConfigManager.save(); super.close(); }
    @Override public void onFilesDropped(List<Path> files) { Skins.add(files, this::choose); }
    @Override protected void enter() { if (!typed.isBlank()) Skins.fetch(typed.strip(), this::choose); }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double across, double down) { page += down < 0 ? 1 : -1; return true; }

    private static void folder() {
        try { Files.createDirectories(Skins.DIR); } catch (IOException e) { return; }
        Util.getOperatingSystem().open(Skins.DIR);
    }

    @Override
    protected void body(float right) {
        right = button(Icon.FOLDER, Lang.t("Folder", "Folder"), right, y + 12, false, SkinScreen::folder) - 6;
        button(Icon.PLUS, Lang.t("Dodaj", "Add"), right, y + 12, true, () -> files(Lang.t("Wybierz skórkę", "Choose a skin"), "*.png", Lang.t("Skórka PNG", "PNG skin"), l -> Skins.add(l, this::choose)));

        float side = Math.min(130, w * 0.3f), bx = x + 14, bw = w - 28 - side - 12, top = y + 44, foot = 62, bh = h - 44 - foot - 8;
        List<Skins.Skin> all = Skins.list();
        int cols = Math.max(2, (int) (bw / 62)), rows = Math.max(1, (int) (bh / 78));
        float gap = 6, tw = (bw - gap * (cols - 1)) / cols, th = (bh - gap * (rows - 1)) / rows;
        int each = cols * rows, pages = (all.size() + each) / each; // the first tile is the ordinary skin
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * each; i <= all.size() && i < (page + 1) * each; i++) {
            Skins.Skin s = i == 0 ? null : all.get(i - 1);
            String name = s == null ? "" : s.name();
            int n = i - page * each;
            float tx = bx + n % cols * (tw + gap), ty = top + n / cols * (th + gap);
            boolean hv = over(tx, ty, tw, th), on = chosen().equalsIgnoreCase(name);
            g.rrectBorder(tx, ty, tw, th, 8, hv ? Ui.CARD_HOVER : Ui.CARD, on ? Ui.accent() : Ui.BORDER, on ? 1.5f : g.hair());
            centred(s == null ? plain() : name, tx + 4, tw - 8, ty + th - 8, 0.85f, on ? Ui.TEXT : Ui.TEXT2);
            if (s == null) g.icon(Icon.PERSON, tx + tw / 2, ty + (th - 12) / 2, 24, Ui.TEXT3);
            else {
                float k = Math.min((th - 22) / 32, (tw - 8) / 16);
                later.add(c -> front(c, s.id(), s.slim(), tx + tw / 2 - 8 * k, ty + 5, k));
            }
            hit(tx, ty, tw, th, b -> { if (b == 0) choose(name); });
        }
        float fy = y + h - foot;
        g.hline(x + g.hair(), fy, w - 2 * g.hair(), Ui.BORDER);
        float end = button(null, Lang.t("Pobierz", "Get"), bx + bw, fy + 8, false, this::enter);
        field(Lang.t("Pobierz skórkę po nicku", "Download a skin by name"), bx, fy + 8, end - bx - 6);
        String note = Skins.notice(), hint = pages > 1 ? Lang.t("Strona " + (page + 1) + " z " + pages + ", przewijaj kółkiem", "Page " + (page + 1) + " of " + pages + ", scroll to browse") : Lang.t("Przeciągnij na okno plik PNG 64×64", "Drop a 64×64 PNG file on the window");
        g.textMid(g.fit(note.isEmpty() ? hint : note, Weight.MEDIUM, 0.95f, bw), bx, fy + 44, Weight.MEDIUM, 0.95f, note.isEmpty() ? Ui.TEXT2 : Ui.accent());

        side(x + w - 14 - side, top, side, h - 44 - foot - 8, fy);
    }

    /** What stands beside the tiles: how it looks when worn. */
    protected void side(float px, float top, float side, float ph, float fy) {
        g.rrect(px, top, side, ph, 10, Ui.FIELD_DEEP);
        var player = MinecraftClient.getInstance().player;
        if (player == null) later.add(c -> doll.draw(c, px + 8, top + 12, side - 16, ph - 24, mx, my, 0, 0.016f));
        else later.add(c -> InventoryScreen.drawEntity(c, (int) px, (int) top, (int) (px + side), (int) (top + ph), (int) (ph * 0.4f), 0.0625f, (float) mx, (float) my, player));
        g.textMid(g.fit(Lang.t("Kolega z tym modem zobaczy ją,", "A friend with this mod will see it"), Weight.MEDIUM, 0.8f, side + 8), px, fy + 14, Weight.MEDIUM, 0.8f, Ui.TEXT2);
        g.textMid(g.fit(Lang.t("gdy ma u siebie ten plik jako:", "when they have this file as:"), Weight.MEDIUM, 0.8f, side + 8), px, fy + 27, Weight.MEDIUM, 0.8f, Ui.TEXT2);
        g.textMid(g.fit(MinecraftClient.getInstance().getSession().getUsername() + ".png", Weight.SEMIBOLD, 0.95f, side), px, fy + 43, Weight.SEMIBOLD, 0.95f, Ui.TEXT);
    }

    /** The front of a skin, put together from its sheet. k is the size of one of its pixels. */
    private static void front(DrawContext c, Identifier id, boolean slim, float x, float y, float k) {
        int a = slim ? 3 : 4;
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(k, k);
        int[][] part = {{4, 0, 8, 8, 8, 8}, {4, 8, 20, 20, 8, 12}, {4 - a, 8, 44, 20, a, 12}, {12, 8, 36, 52, a, 12}, {4, 20, 4, 20, 4, 12}, {8, 20, 20, 52, 4, 12},
                {4, 0, 40, 8, 8, 8}, {4, 8, 20, 36, 8, 12}, {4 - a, 8, 44, 36, a, 12}, {12, 8, 52, 52, a, 12}, {4, 20, 4, 36, 4, 12}, {8, 20, 4, 52, 4, 12}};
        for (int[] p : part) c.drawTexture(RenderPipelines.GUI_TEXTURED, id, p[0], p[1], p[2], p[3], p[4], p[5], 64, 64);
        m.popMatrix();
    }
}
