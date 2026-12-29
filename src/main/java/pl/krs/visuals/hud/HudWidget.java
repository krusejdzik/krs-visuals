package pl.krs.visuals.hud;

import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.PosSetting;

import java.util.ArrayList;
import java.util.List;

/**
 * Base of every movable on-screen element. Subclasses report their unscaled size and draw at (0, 0);
 * position and scale are handled here and edited in {@link HudEditor}.
 */
public abstract class HudWidget extends Module {
    public static final int MARGIN = 6;
    protected static final int TILE = 0xD8181A1F, LABEL = 0xFF94A3B8, VALUE = 0xFFF1F5F9;

    /** True while the layout editor draws: elements that would be empty show sample content. */
    protected static boolean editing;

    protected final PosSetting place = add(new PosSetting("Place"));
    protected final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.5, 2.0, 0.1));

    /** Between two elements that make room for each other, and the space of the hotbar with the hearts above it. */
    private static final int GAP = 4, BAR_W = 184, BAR_H = 50;
    /** Where it was drawn last and when. */
    private int[] drawn;
    private long drawnAt;

    protected HudWidget(String name, String description) { super(name, description, Category.SCREEN); }

    /** Unscaled width and height for this frame, or null when there is nothing to show. */
    protected abstract int[] measure();

    /** Always called right after {@link #measure}, so what that has found out can be used again. */
    protected abstract void draw(DrawContext ctx, int w, int h);

    /** Drawn over the whole screen, also when the element itself has nothing to show. */
    protected void around(DrawContext ctx) {}

    /** Default top left corner in screen pixels for an element of the given scaled size. */
    protected abstract int[] home(int screenW, int screenH, int w, int h);

    /** Screen rectangle x, y, w, h after scaling; null when hidden. */
    public final int[] bounds(int screenW, int screenH) {
        return bounds(measure(), screenW, screenH);
    }

    private int[] bounds(int[] size, int screenW, int screenH) {
        if (size == null) return null;
        int w = Math.round(size[0] * scale.getFloat()), h = Math.round(size[1] * scale.getFloat());
        float[] p = place.get();
        if (p == null) {
            int[] at = home(screenW, screenH, w, h);
            int[] b = {at[0], at[1], w, h};
            return makesRoom() ? free(b, taken(screenW, screenH), screenW, screenH) : b;
        }
        return new int[]{Math.round(p[0] * Math.max(0, screenW - w)), Math.round(p[1] * Math.max(0, screenH - h)), w, h};
    }

    /** False for what belongs to one place, like the hotbar. */
    protected boolean makesRoom() { return true; }

    /** What an element in its default place has to leave free: the hotbar, elements placed by the player and those earlier in the list. */
    private List<int[]> taken(int screenW, int screenH) {
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{(screenW - BAR_W) / 2, screenH - BAR_H, BAR_W, BAR_H});
        boolean before = true;
        long now = System.nanoTime();
        for (Module m : ModuleManager.getModules()) {
            if (m == this) before = false;
            else if (m instanceof HudWidget o && o.makesRoom() && o.isEnabled() && o.drawn != null && now - o.drawnAt < 300_000_000L && (before || o.place.get() != null)) out.add(o.drawn);
        }
        return out;
    }

    /** The nearest free place: away from the edge it stands at, else beside, else where it was. */
    static int[] free(int[] home, List<int[]> taken, int screenW, int screenH) {
        boolean low = home[1] + home[3] / 2 > screenH / 2, right = home[0] + home[2] / 2 > screenW / 2;
        for (boolean upright : new boolean[]{true, false}) {
            int[] b = home.clone();
            for (int i = 0; i <= taken.size(); i++) {
                int[] q = hit(b, taken);
                if (q == null) return b;
                if (upright) b[1] = low ? q[1] - GAP - b[3] : q[1] + q[3] + GAP;
                else b[0] = right ? q[0] - GAP - b[2] : q[0] + q[2] + GAP;
                if (b[0] < 0 || b[1] < 0 || b[0] + b[2] > screenW || b[1] + b[3] > screenH) break;
            }
        }
        return home;
    }

    private static int[] hit(int[] b, List<int[]> taken) {
        for (int[] q : taken) if (b[0] < q[0] + q[2] && q[0] < b[0] + b[2] && b[1] < q[1] + q[3] && q[1] < b[1] + b[3]) return q;
        return null;
    }

    public final void moveTo(int x, int y, int screenW, int screenH, int w, int h) {
        place.place(x / (float) Math.max(1, screenW - w), y / (float) Math.max(1, screenH - h));
    }

    public final void resetPlace() {
        place.set(null);
        scale.set(scale.getDefault());
    }

    /** Back to the default place, keeping the size. */
    public final void clearPlace() { place.set(null); }

    public final void zoomBy(int steps) { scale.set(scale.get() + steps * scale.getStep()); }

    /** Sample content in the middle of the given place, at most as large as it allows. */
    public final void sample(DrawContext ctx, float cx, float cy, float maxW, float maxH) {
        editing = true;
        try {
            int[] size = measure();
            if (size == null) return;
            float k = Math.min(scale.getFloat() * 1.8f, Math.min(maxW / size[0], maxH / size[1]));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(cx - size[0] * k / 2, cy - size[1] * k / 2);
            ctx.getMatrices().scale(k, k);
            draw(ctx, size[0], size[1]);
            ctx.getMatrices().popMatrix();
        } finally { editing = false; }
    }

    @Override
    public final void onHudRender(DrawContext ctx, float tickDelta) {
        if (!inGame() && !editing) return;
        if (!editing) around(ctx);
        int[] size = measure(), b = bounds(size, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
        drawn = b;
        drawnAt = System.nanoTime();
        if (b == null) return;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(b[0], b[1]);
        ctx.getMatrices().scale(scale.getFloat(), scale.getFloat());
        draw(ctx, size[0], size[1]);
        ctx.getMatrices().popMatrix();
    }
}
