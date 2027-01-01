package pl.krs.visuals.hud;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.Fonts;
import pl.krs.visuals.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** Drag the enabled on-screen elements around; they snap to the edges, the middle and each other. */
public class HudEditor extends Screen {
    private static final int SNAP = 5;

    private final Screen parent;
    private HudWidget held;
    private double grabX, grabY;
    private int guideX = -1, guideY = -1;

    public HudEditor(Screen parent) {
        super(Text.literal(Lang.t("Układ ekranu", "Screen layout")));
        this.parent = parent;
    }

    private static List<HudWidget> widgets() {
        List<HudWidget> out = new ArrayList<>();
        for (Module m : ModuleManager.getModules()) if (m instanceof HudWidget w && m.isEnabled()) out.add(w);
        return out;
    }

    private HudWidget at(double x, double y) {
        HudWidget found = null;
        for (HudWidget w : widgets()) {
            int[] b = w.bounds(width, height);
            if (b != null && x >= b[0] - 2 && x < b[0] + b[2] + 2 && y >= b[1] - 2 && y < b[1] + b[3] + 2) found = w;
        }
        return found;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) { ctx.fill(0, 0, width, height, client.world == null ? 0x40000000 : 0x70000000); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        HudWidget.editing = true;
        List<HudWidget> all = widgets();
        HudWidget hover = held != null ? held : at(mouseX, mouseY);
        int accent = ColorUtil.withAlpha(Bridges.STYLE.primary(), 255);
        if (held != null && guideX >= 0) ctx.fill(guideX, 0, guideX + 1, height, ColorUtil.withAlpha(accent, 150));
        if (held != null && guideY >= 0) ctx.fill(0, guideY, width, guideY + 1, ColorUtil.withAlpha(accent, 150));
        for (HudWidget w : all) {
            int[] b = w.bounds(width, height);
            if (b == null) continue;
            w.onHudRender(ctx, delta);
            frame(ctx, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4, w == hover ? accent : 0x60FFFFFF);
            if (w != hover) continue;
            var name = Fonts.medium(w.getTitle());
            int tw = textRenderer.getWidth(name) + 10, ty = b[1] >= 20 ? b[1] - 18 : b[1] + b[3] + 4;
            int tx = Math.max(2, Math.min(width - tw - 2, b[0] + b[2] / 2 - tw / 2));
            HudDraw.tile(ctx, tx, ty, tw, 14, 4, 0xF0181A1F);
            ctx.drawText(textRenderer, name, tx + 5, ty + 3, 0xFFF4F4F5, false);
        }
        if (held == null) help(ctx, all.isEmpty());
    }

    private void help(DrawContext ctx, boolean empty) {
        String[] lines = empty
                ? new String[]{Lang.t("Brak elementów do przesunięcia", "No elements to move"), Lang.t("Włącz je w zakładce Ekran, np. Kompas albo Stan zbroi", "Turn them on in the Screen tab, like Compass or Armor status")}
                : new String[]{Lang.t("Przeciągnij, aby przesunąć", "Drag to move"), Lang.t("Kółko myszy: wielkość    Prawy przycisk: przywróć    Esc: gotowe", "Wheel: size    Right click: reset    Esc: done")};
        var a = Fonts.semibold(lines[0]);
        var b = Fonts.medium(lines[1]);
        int w = Math.max(textRenderer.getWidth(a), textRenderer.getWidth(b)) + 24, x = (width - w) / 2, y = height / 2 - 18;
        HudDraw.tile(ctx, x, y, w, 36, 8, 0xE0181A1F);
        ctx.drawText(textRenderer, a, (width - textRenderer.getWidth(a)) / 2, y + 7, 0xFFF4F4F5, false);
        ctx.drawText(textRenderer, b, (width - textRenderer.getWidth(b)) / 2, y + 20, 0xFFA1A1AA, false);
    }

    private static void frame(DrawContext ctx, int x, int y, int w, int h, int c) {
        ctx.fill(x, y, x + w, y + 1, c);
        ctx.fill(x, y + h - 1, x + w, y + h, c);
        ctx.fill(x, y + 1, x + 1, y + h - 1, c);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        HudWidget w = at(click.x(), click.y());
        if (w == null) return true;
        if (click.button() == 1) {
            w.resetPlace();
            return true;
        }
        if (click.button() != 0) return true;
        int[] b = w.bounds(width, height);
        held = w;
        grabX = click.x() - b[0];
        grabY = click.y() - b[1];
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (held == null) return true;
        int[] b = held.bounds(width, height);
        if (b == null) return true;
        List<Integer> xs = new ArrayList<>(List.of(HudWidget.MARGIN, width / 2, width - HudWidget.MARGIN));
        List<Integer> ys = new ArrayList<>(List.of(HudWidget.MARGIN, height / 2, height - HudWidget.MARGIN));
        for (HudWidget o : widgets()) {
            int[] q = o == held ? null : o.bounds(width, height);
            if (q == null) continue;
            xs.add(q[0]);
            xs.add(q[0] + q[2]);
            ys.add(q[1]);
            ys.add(q[1] + q[3]);
        }
        int[] sx = snap((int) Math.round(click.x() - grabX), b[2], xs), sy = snap((int) Math.round(click.y() - grabY), b[3], ys);
        guideX = sx[1];
        guideY = sy[1];
        held.moveTo(sx[0], sy[0], width, height, b[2], b[3]);
        return true;
    }

    /** Snapped start and the guide it snapped to (-1 for none); start, middle and end of the element all snap. */
    private static int[] snap(int start, int size, List<Integer> guides) {
        int best = SNAP + 1, at = start, line = -1;
        for (int g : guides) for (int off : new int[]{0, size / 2, size}) {
            int d = Math.abs(start + off - g);
            if (d < best) {
                best = d;
                at = g - off;
                line = g;
            }
        }
        return new int[]{at, line};
    }

    @Override
    public boolean mouseReleased(Click click) {
        held = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        HudWidget w = held != null ? held : at(x, y);
        if (w != null && vertical != 0) w.zoomBy(vertical > 0 ? 1 : -1);
        return true;
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public void removed() {
        HudWidget.editing = false;
        ConfigManager.save();
    }

    @Override
    public boolean shouldPause() { return false; }
}
