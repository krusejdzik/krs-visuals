package pl.krs.visuals.hud;

import net.minecraft.client.gui.DrawContext;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.PosSetting;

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

    protected HudWidget(String name, String description) { super(name, description, Category.SCREEN); }

    /** Unscaled width and height for this frame, or null when there is nothing to show. */
    protected abstract int[] measure();

    /** Always called right after {@link #measure}, so what that has found out can be used again. */
    protected abstract void draw(DrawContext ctx, int w, int h);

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
            return new int[]{at[0], at[1], w, h};
        }
        return new int[]{Math.round(p[0] * Math.max(0, screenW - w)), Math.round(p[1] * Math.max(0, screenH - h)), w, h};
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
        int[] size = measure(), b = bounds(size, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
        if (b == null) return;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(b[0], b[1]);
        ctx.getMatrices().scale(scale.getFloat(), scale.getFloat());
        draw(ctx, size[0], size[1]);
        ctx.getMatrices().popMatrix();
    }
}
