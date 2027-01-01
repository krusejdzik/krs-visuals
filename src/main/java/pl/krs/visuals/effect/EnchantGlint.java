package pl.krs.visuals.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.render.Render3D;
import pl.krs.visuals.render.VisualUtil;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.util.Arrays;

/** The shine of enchanted things in another colour. The two small pictures the game draws it with are painted over; the game does the rest, so it is right everywhere. */
public class EnchantGlint extends Module {
    private final ModeSetting pattern = add(new ModeSetting("Shine pattern", "As in the pack", "As in the pack", "Soft silk", "Tiny stars"));
    private final BoolSetting theme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF22D3EE).when(() -> !theme.isOn()));
    private final NumberSetting strength = add(new NumberSetting("Strength", 100, 10, 200, 10));

    public EnchantGlint() { super("EnchantGlint", "The shine of enchanted items and armour in your colour.", Category.PLAYER); }

    private static final Picture[] PICTURES = {new Picture(ItemRenderer.ITEM_ENCHANTMENT_GLINT), new Picture(ItemRenderer.ENTITY_ENCHANTMENT_GLINT)};
    private static final int STEPS = 64;
    private static final int[] table = new int[STEPS];
    private static long asked, drawn;
    private static int turn;
    private static String shape = "";
    private static boolean over, broken;

    /** Whoever asked for the colours last, the real effect or its copy in the preview; when nobody does, the game's pictures come back. */
    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (over && System.nanoTime() - asked > 500_000_000L) back(); });
    }

    static void reloaded() {
        for (Picture p : PICTURES) p.close();
        over = broken = false;
        shape = "";
    }

    private static void back() {
        over = false;
        shape = "";
        for (Picture p : PICTURES) p.back();
    }

    @Override
    public void onWorldRender(Render3D.Ctx c) {
        long now = System.nanoTime();
        asked = now;
        if (broken || over && now - drawn < 16_500_000L) return;
        drawn = now;
        // the game multiplies the picture by itself, hence the root
        float k = strength.getFloat() / 100f;
        for (int i = 0; i < STEPS; i++) {
            int a = VisualUtil.color(theme.isOn(), color, i / (float) STEPS, 1);
            float alpha = (a >>> 24) / 255f * k;
            table[i] = root(a >> 16 & 255, alpha) << 16 | root(a >> 8 & 255, alpha) << 8 | root(a & 255, alpha);
        }
        boolean fresh = !over || !shape.equals(pattern.get());
        for (Picture p : PICTURES) fresh |= p.changed();
        shape = pattern.get();
        over = true;
        turn ^= 1;
        // each picture thirty times a second, in turns, so no single frame has the work of both
        try { for (int i = 0; i < PICTURES.length; i++) if (fresh || i == turn) PICTURES[i].paint(shape); } catch (Throwable t) {
            broken = true;
            back();
            KrsVisuals.LOGGER.error("The colour of the enchantment shine is off", t);
        }
    }

    private static int root(int v, float k) { return Math.min(255, Math.round(255 * (float) Math.sqrt(v / 255f * k))); }

    /** A colour at a brightness of 0-255, with red in the lowest byte, as the pictures of the game keep it. */
    static int tint(int rgb, int b) { return 0xFF000000 | (rgb & 255) * b / 255 << 16 | (rgb >> 8 & 255) * b / 255 << 8 | (rgb >> 16 & 255) * b / 255; }

    /** One of the two pictures: how bright each point of it is, and the original to give back. */
    private static final class Picture {
        final Identifier id;
        GpuTexture on;
        NativeImage was, out;
        /** Of every point: its place in the table and how bright it is. */
        short[] points;
        final int[] painted = new int[STEPS];
        String made = "";

        Picture(Identifier id) { this.id = id; }

        GpuTexture now() { return mc.getTextureManager().getTexture(id).getGlTexture(); }

        /** After a change of resource packs the game has new pictures. */
        boolean changed() { return on != now(); }

        void paint(String shape) throws Exception {
            if (changed()) {
                close();
                try (var in = mc.getResourceManager().open(id)) { was = pl.krs.visuals.util.Png.texture(in, 2048); }
                on = now();
                made = "";
                if (was.getWidth() != on.getWidth(0) || was.getHeight() != on.getHeight(0)) { was.close(); was = null; }
            }
            if (was == null) return;
            int w = was.getWidth(), h = was.getHeight();
            if (out == null) out = new NativeImage(NativeImage.Format.RGBA, w, h, false);
            if (made.equals(shape) && Arrays.equals(table, painted)) return;
            System.arraycopy(table, 0, painted, 0, STEPS);
            if (!made.equals(shape)) {
                byte[] bright = shape(shape, was);
                points = new short[w * h];
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) points[y * w + x] = (short) ((x * STEPS * 3 / w + y * STEPS * 2 / h) % STEPS << 8 | bright[y * w + x] & 255);
                made = shape;
            }
            long to = out.imageId();
            for (int i = 0; i < points.length; i++, to += 4) MemoryUtil.memPutInt(to, tint(table[points[i] >> 8], points[i] & 255));
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(on, out);
        }

        void back() {
            if (was != null && !changed()) RenderSystem.getDevice().createCommandEncoder().writeToTexture(on, was);
            close();
        }

        void close() {
            if (was != null) was.close();
            if (out != null) out.close();
            points = null;
            was = out = null;
            on = null;
            made = "";
        }
    }

    /** Brightness 0-255 of a pattern. The pictures repeat, so everything here does too. */
    private static byte[] shape(String kind, NativeImage was) {
        int w = was.getWidth(), h = was.getHeight();
        float[] v = new float[w * h];
        float peak = 0, top = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = was.getColorArgb(x, y), m = Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
            top = Math.max(top, m / 255f);
            v[y * w + x] = m / 255f;
        }
        if (!kind.equals("As in the pack")) for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
            v[y * w + x] = (float) (kind.equals("Soft silk") ? silk(Math.PI * 2 * x / w, Math.PI * 2 * y / h) : stars(x * 128.0 / w, y * 128.0 / h));
        for (float q : v) peak = Math.max(peak, q);
        byte[] out = new byte[w * h];
        // as bright as the picture of the pack at its brightest point
        for (int i = 0; i < out.length; i++) out[i] = (byte) Math.round(255 * (peak <= 0 ? 0 : v[i] / peak) * Math.max(0.65f, top));
        return out;
    }

    /** Soft folds that run across. */
    static double silk(double a, double b) {
        double s = Math.sin(5 * a + 7 * b + 1.3 * Math.sin(3 * b - 2 * a) + 0.8 * Math.sin(6 * a + b)), t = Math.sin(9 * a - 4 * b + 1.1 * Math.sin(4 * a + 3 * b));
        return 0.10 + 0.75 * Math.pow(0.5 + 0.5 * s, 3) + 0.25 * Math.pow(0.5 + 0.5 * t, 4);
    }

    /** Small stars with four rays, one in every field of 8 x 8, on a faint light. */
    static double stars(double x, double y) {
        double out = 0.30;
        int cx = (int) Math.floor(x / 8), cy = (int) Math.floor(y / 8);
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
            int n = Math.floorMod(cx + i, 16) * 31 + Math.floorMod(cy + j, 16) * 57, r = n * n * 15731 + n * 789221 + 13763;
            double px = (cx + i) * 8 + 1.5 + (r >> 4 & 31) / 31.0 * 5, py = (cy + j) * 8 + 1.5 + (r >> 9 & 31) / 31.0 * 5, big = 0.9 + (r >> 14 & 15) / 12.0;
            double dx = Math.abs(x + 0.5 - px), dy = Math.abs(y + 0.5 - py), ray = Math.exp(-(dx * dy * 3 + (dx + dy) * 0.75) / big);
            out += ray * 0.9;
        }
        return Math.min(1, out);
    }
}
