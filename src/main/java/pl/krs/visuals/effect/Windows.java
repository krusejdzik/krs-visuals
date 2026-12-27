package pl.krs.visuals.effect;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.HudDraw;
import pl.krs.visuals.gui.WindowArt;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;

import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * The backpack, chests and every other window with items in another look. Only the pictures change: places, clicks and what is shown stay the game's.
 * A window drawn by a server or a resource pack is left alone.
 */
public class Windows extends Module {
    private final ModeSetting look = add(new ModeSetting("Look", "Like the hotbar", "Like the hotbar", "Glass", "Islands", "Neon", "Minimal", "Pixel", "Frost", "Slate", "Night sky", "Parchment"));
    private final NumberSetting opacity = add(new NumberSetting("Background opacity", 80, 20, 100, 5));
    private final BoolSetting glide = add(new BoolSetting("Gliding selection", true));
    private final BoolSetting open = add(new BoolSetting("Smooth opening", true));
    private final BoolSetting tips = add(new BoolSetting("Item descriptions too", true));
    private final BoolSetting blur = add(new BoolSetting("Blur the world behind", false));
    private final BoolSetting theme = add(new BoolSetting("Use theme", true));
    private final ColorSetting color = add(new ColorSetting("Colour", 0xFF8B5CF6).when(() -> !theme.isOn()));

    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of(KrsVisuals.MOD_ID, "medium")));

    /** The look while one of these windows is being drawn, otherwise null. */
    private static WindowArt.Skin skin;
    private static Windows now;
    private static WeakReference<Screen> screen = new WeakReference<>(null);
    private static boolean fits, broken, inside, pointed;
    private static long opened, last;
    private static float atX, atY, seen, step;

    public Windows() { super("Windows", "Another look of the backpack, chests, furnaces and other windows with items.", Category.SCREEN); }

    static void init() {
        ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(Identifier.of(KrsVisuals.MOD_ID, "windows"), (SynchronousResourceReloader) m -> reloaded());
    }

    private WindowArt.Skin skin() {
        String name = look.get().equals("Like the hotbar") ? Hotbar.look() : look.get();
        return new WindowArt.Skin(name, opacity.getFloat() / 100f, (theme.isOn() ? Theme.still() : color.getRaw()) | 0xFF000000, VisualUtil.color(theme.isOn(), color, 0, 1) | 0xFF000000);
    }

    /** Turned off and on again, it also tries once more after a failure. */
    @Override
    public void onEnable() { broken = false; }

    @Override
    public void onTick() {
        if (!broken && mc.world != null && mc.currentScreen == null) WindowArt.ahead(skin());
    }

    /** After new resource packs. */
    private static void reloaded() {
        WindowArt.forget();
        broken = false;
        screen.clear();
    }

    public static void begin(Screen s, DrawContext ctx) {
        skin = null;
        if (broken || !(s instanceof HandledScreen<?>)) return;
        Windows m = ModuleManager.get(Windows.class);
        if (m == null || !m.isEnabled()) return;
        long t = System.nanoTime();
        if (screen.get() != s) {
            screen = new WeakReference<>(s);
            fits = ordinary(s.getTitle());
            opened = t;
            seen = 0;
        }
        if (!fits) return;
        now = m;
        skin = m.skin();
        WindowArt.prepare(skin);
        step = Math.min(0.1f, (t - last) / 1e9f);
        last = t;
        if (!pointed) seen = 0;
        pointed = false;
    }

    public static void end() { skin = null; }

    public static boolean blurred() { return skin != null && now.blur.isOn(); }

    /** Servers draw whole windows of their own with the letters of the title; those stay as they are. */
    static boolean ordinary(Text title) {
        return title.visit((style, words) -> {
            boolean font = style.getFont() instanceof StyleSpriteSource.Font f && !f.id().equals(Identifier.ofVanilla("default"));
            return font || words.codePoints().anyMatch(c -> c >= 0xE000 && c <= 0xF8FF || c >= 0xF0000) ? Optional.of(false) : Optional.<Boolean>empty();
        }, Style.EMPTY).orElse(true);
    }

    /** How far below its place the window still is while it opens. */
    public static float drop() {
        if (skin == null || !now.open.isOn()) return 0;
        float k = 1 - Math.min(1, (System.nanoTime() - opened) / 170e6f);
        return 10 * k * k * k;
    }

    // ------------------------------------------------------------------ from the drawing of the game

    /** True when the picture has been drawn in the look instead. */
    public static boolean window(DrawContext ctx, Identifier id, int x1, int x2, int y1, int y2, float u1, float v1) {
        if (skin == null || inside || !id.getNamespace().equals("minecraft")) return false;
        String p = id.getPath();
        if (!p.startsWith("textures/gui/container/") && !p.equals("textures/gui/recipe_book.png")) return false;
        return safely(() -> {
            if (WindowArt.window(ctx, skin, id, x1, y1, x2 - x1, y2 - y1, u1, v1)) return true;
            fits = false; // the picture belongs to a resource pack, so the whole window stays as the pack wants it
            skin = null;
            return false;
        });
    }

    public static boolean sprite(DrawContext ctx, Identifier id, int x, int y, int w, int h, int color) {
        if (skin == null || inside || !id.getNamespace().equals("minecraft")) return false;
        String p = id.getPath();
        if (p.equals("container/slot_highlight_front")) return true;
        if (p.equals("container/slot_highlight_back")) return safely(() -> { highlight(ctx, x + 4, y + 4); return true; });
        if (p.startsWith("tooltip/")) {
            if (!now.tips.isOn()) return false;
            if (p.equals("tooltip/frame")) return true;
            return p.equals("tooltip/background") && safely(() -> { WindowArt.tooltip(ctx, skin, x + 9, y + 9, w - 18, h - 18); return true; });
        }
        return safely(() -> WindowArt.sprite(ctx, skin, p, x, y, w, h, color));
    }

    public static boolean part(DrawContext ctx, Identifier id, int tw, int th, int u, int v, int x, int y, int w, int h, int color) {
        return skin != null && !inside && id.getNamespace().equals("minecraft") && safely(() -> WindowArt.part(ctx, skin, id.getPath(), tw, th, u, v, x, y, w, h, color));
    }

    private static void highlight(DrawContext ctx, float x, float y) {
        if (seen < 0.05f || !now.glide.isOn()) { atX = x; atY = y; }
        atX = HudDraw.approach(atX, x, 30, step);
        atY = HudDraw.approach(atY, y, 30, step);
        seen = now.glide.isOn() ? HudDraw.approach(Math.max(seen, 0.2f), 1, 26, step) : 1;
        pointed = true;
        WindowArt.chosen(ctx, skin, atX, atY, seen);
    }

    /** The dark words of the game on a dark window would not be seen. */
    public static int ink(int c, boolean shadow) {
        if (skin == null || inside || shadow || c >>> 24 == 0) return c;
        if ((c & 0xFFFFFF) == 0x404040) return skin.text() & 0xFFFFFF | c & 0xFF000000;
        int light = (299 * (c >> 16 & 255) + 587 * (c >> 8 & 255) + 114 * (c & 255)) / 1000;
        return skin.light() || light > 125 ? c : c & 0xFF000000 | soft(c >> 16 & 255) << 16 | soft(c >> 8 & 255) << 8 | soft(c & 255);
    }
    private static int soft(int v) { return v + (255 - v) * 11 / 20; }

    /** The names of the windows in the letters of the mod; the looks made of pixels keep the game's. */
    public static OrderedText words(OrderedText t, int c, boolean shadow) {
        if (skin == null || inside || shadow || (c & 0xFFFFFF) != 0x404040 || skin.square()) return t;
        return v -> t.accept((i, style, code) -> v.accept(i, FONT.withParent(style), code));
    }

    private static boolean safely(BooleanSupplier t) {
        inside = true;
        try { return t.getAsBoolean(); } catch (RuntimeException e) {
            broken = true;
            skin = null;
            KrsVisuals.LOGGER.error("The look of the windows is off", e);
            return false;
        } finally { inside = false; }
    }
}
