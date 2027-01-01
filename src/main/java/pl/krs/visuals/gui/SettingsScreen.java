package pl.krs.visuals.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.config.ConfigManager;
import pl.krs.visuals.config.History;
import pl.krs.visuals.config.Presets;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.hud.HudEditor;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.preview.Preview;
import pl.krs.visuals.render.Glass;
import pl.krs.visuals.render.MenuScene;
import pl.krs.visuals.screen.Crosshair;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.ColorSetting;
import pl.krs.visuals.setting.ModeSetting;
import pl.krs.visuals.setting.NumberSetting;
import pl.krs.visuals.setting.PosSetting;
import pl.krs.visuals.setting.Setting;
import pl.krs.visuals.setting.TextSetting;
import pl.krs.visuals.style.Theme;
import pl.krs.visuals.update.Updater;
import pl.krs.visuals.util.ColorUtil;
import pl.krs.visuals.util.KeyNames;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Pl;
import pl.krs.visuals.world.LivingSky;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Settings page of KRS Visuals. The usual arrangement, a list and the settings of one effect with the figure between them, is drawn by
 * {@link TwoPanels}; the three older ones are here: category navigation on the left, a list of effect rows on the right.
 * A row expands inline to its settings. Drawn immediate-mode through {@link Gfx}; every interactive element
 * registers a hit region while it is drawn, and mouse events are dispatched against the previous frame's regions.
 */
public class SettingsScreen extends Screen {
    static final int LEFT = GLFW.GLFW_MOUSE_BUTTON_LEFT;
    static final int RIGHT = GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    private static final long OPEN_MS = 300L;
    private static final long CLOSE_MS = 170L;


    // animation slots
    static final int A_EXPAND = 0, A_TOGGLE = 1, A_HOVER = 2, A_BOOL = 3, A_SLIDER = 4, A_SEG = 5,
            A_COLOR = 6, A_RAINBOW = 7, A_NAV = 8, A_GRADIENT = 9;

    private static Category savedCategory = Category.PLAYER;
    /** The "Zestawy" page is open instead of a category. */
    private static boolean presetsPage;
    private int confirmSlot;
    private String slotNote = "";
    /** Where the player left each page: the open effect and the scroll position. Kept until the game closes. */
    private static final Map<Category, Module> savedExpanded = new EnumMap<>(Category.class);
    private static final Map<Category, Float> savedScroll = new EnumMap<>(Category.class);
    static final Set<ColorSetting> colorOpen = new HashSet<>();

    // ------------------------------------------------------------------ state

    private Category category = savedCategory;
    Module expanded;
    private Module reveal;
    private boolean snapReveal;
    String query = "";
    boolean searchFocused;
    Module bindingModule;
    /** The "Use theme" switch that belongs to a colour; picking a colour turns it off. */
    final Map<ColorSetting, BoolSetting> themeOf = new IdentityHashMap<>();
    private final Set<ColorSetting> editSecond = new HashSet<>();
    private ColorSetting hexEdit;
    /** A colour picker that was just opened and should be scrolled into view. */
    ColorSetting revealColor;
    private String hexText = "";
    private final Map<ColorSetting, Hsb> hsbs = new IdentityHashMap<>();

    ModeSetting popup;
    boolean popupSeen;
    private float popupX, popupY, popupW, popupH;

    float scroll, scrollTarget, maxScroll;

    /** One column of the "Columns" layout: how far it is scrolled, and where its list is on the screen. */
    private static final class Column { float scroll, target, max, x, y, w, h; }
    private static final Map<Category, Column> columns = new EnumMap<>(Category.class);
    /** This frame: a panel at the edge of the screen with a narrow strip of icons, or one column per category. */
    private boolean rail, split;
    /** The arrangement drawn by {@link TwoPanels}; null in the older ones. */
    private TwoPanels duo;
    /** A window in the middle takes all clicks while it is open; inside is true while it is being drawn. */
    boolean modal, inside;
    String tip;
    float tipX, tipY;

    private long openTimeMs;
    /** When the cards of the current page started to slide in. */
    private long pageTimeMs;
    boolean closing;
    private long closeTimeMs;
    private long lastNs = System.nanoTime();

    private final Map<AnimKey, Float> anims = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    Drag drag;
    private NumberSetting dragNumber;

    // per-frame
    Gfx g;
    float dt;
    double mx, my;
    int accent;
    private boolean compact;
    private float px, py, pw, ph, sideW, pad;
    float viewX, viewY, viewW, viewH;

    public SettingsScreen() {
        super(Text.literal(KrsVisuals.NAME));
        this.openTimeMs = System.currentTimeMillis();
        this.pageTimeMs = openTimeMs + 70;
        if (Theme.panelLayout().equals("Two panels")) {
            duo = new TwoPanels(this);
            expanded = TwoPanels.last();
        } else restorePage();
    }

    @Override
    protected void init() { History.begin(); }

    private void restorePage() {
        expanded = savedExpanded.get(category);
        reveal = null;
        scroll = scrollTarget = savedScroll.getOrDefault(category, 0f);
    }

    private void rememberPage() {
        if (duo != null || split) return; // the columns write to savedExpanded themselves
        if (!query.isBlank()) {
            // opened from the search results: come back to that effect on its own page
            if (expanded == null) return;
            savedCategory = expanded.getCategory();
            presetsPage = false;
            savedExpanded.put(savedCategory, expanded);
            savedScroll.remove(savedCategory);
            return;
        }
        if (presetsPage) return;
        savedCategory = category;
        if (expanded == null) savedExpanded.remove(category);
        else savedExpanded.put(category, expanded);
        savedScroll.put(category, scrollTarget);
    }

    /** Opens the screen on a page with one effect expanded and every animation finished (for screenshots). */
    public static void openForTest(Category c, String expandedModuleName) {
        openForTest(c, expandedModuleName, null);
    }

    /** Same, and also opens the colour picker of the named colour setting (config key, e.g. "Colour"). */
    public static void openForTest(Category c, String expandedModuleName, String colorSettingName) {
        SettingsScreen s = new SettingsScreen();
        s.openTimeMs = s.pageTimeMs = 0L;
        TwoPanels.wholeList();
        Module m = null;
        if (expandedModuleName != null) {
            m = ModuleManager.getByName(expandedModuleName);
            if (m == null) {
                String q = UiText.fold(expandedModuleName);
                for (Module cand : ModuleManager.getModules()) {
                    if (UiText.fold(cand.getTitle()).equals(q)) {
                        m = cand;
                        break;
                    }
                }
            }
        }
        if (c != null) s.category = c;
        else if (m != null) s.category = m.getCategory();
        presetsPage = false;
        s.expanded = null;
        s.scroll = s.scrollTarget = 0f;
        if (m != null) {
            s.expanded = m;
            s.reveal = m;
            s.snapReveal = true;
            s.anims.put(new AnimKey(m, A_EXPAND), 1f);
            if (colorSettingName != null) {
                for (Setting<?> set : m.getSettings()) {
                    if (set instanceof ColorSetting cs && cs.getName().equals(colorSettingName)) {
                        s.colorOpen.add(cs);
                        s.anims.put(new AnimKey(cs, A_COLOR), 1f);
                    }
                }
            }
        }
        if (m != null) savedExpanded.put(m.getCategory(), m);
        MinecraftClient.getInstance().setScreen(s);
    }

    // ------------------------------------------------------------------ frame

    /** Strength of the blur behind the panel; other screens keep theirs. */
    public static float blurAmount() {
        return MinecraftClient.getInstance().currentScreen instanceof SettingsScreen s ? s.openAlpha() : 1f;
    }

    /** Grows past its size by a hair and settles, on the way out it only shrinks a little. */
    private float openScale() {
        long now = System.currentTimeMillis();
        if (closing) return 1f - 0.05f * Ui.easeInOut((now - closeTimeMs) / (float) CLOSE_MS);
        float t = Ui.clamp01((now - openTimeMs) / (float) OPEN_MS) - 1f;
        return 0.90f + 0.10f * (1f + 2.4f * t * t * t + 1.4f * t * t);
    }

    /** 0 before a card has arrived, 1 when it is in place; every next one comes a moment later. */
    private float cardIn(int order) {
        return Ui.easeOut((System.currentTimeMillis() - pageTimeMs - Math.min(order, 9) * 28L) / 240f);
    }

    float openAlpha() {
        long now = System.currentTimeMillis();
        float t = closing
                ? 1f - Ui.clamp01((now - closeTimeMs) / (float) CLOSE_MS)
                : Ui.clamp01((now - openTimeMs) / (float) OPEN_MS);
        return Ui.easeOut(t);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        float a = openAlpha();
        arrange();
        // beside the side panel and between the columns the game stays clear, to watch the effects
        boolean window = !rail && !split && duo == null;
        if (window && Theme.guiBlur()) this.applyBlur(context);
        int tint = Math.round((window ? 120 : split ? 60 : 0) * a);
        if (tint > 0) context.fill(0, 0, this.width, this.height, tint << 24);
    }

    private void arrange() {
        String l = Theme.panelLayout();
        boolean stage = Theme.preview();
        if (l.equals("Two panels") != (duo != null)) switchTo(duo == null);
        if (duo != null) {
            rail = split = false;
            return;
        }
        rail = stage || l.equals("Side"); // the figure needs the free place beside the panel
        split = !stage && l.equals("Columns") && !presetsPage; // the saved sets open in the window
    }

    /** Between the two panels and the older arrangements the open effect stays the same. */
    private void switchTo(boolean two) {
        popup = null;
        modal = false;
        query = "";
        pageTimeMs = System.currentTimeMillis();
        if (two) {
            duo = new TwoPanels(this);
            if (expanded == null) expanded = TwoPanels.last();
            return;
        }
        duo.leave();
        duo = null;
        presetsPage = false;
        if (expanded == null) return;
        category = savedCategory = expanded.getCategory();
        savedExpanded.put(category, expanded);
        reveal = expanded;
    }

    // ------------------------------------------------------------------ preview

    /** True while the figure is shown beside the panel instead of the game. */
    public boolean staged() { return (Theme.preview() || duo != null && MinecraftClient.getInstance().world == null) && !closing && Preview.fits(expanded) && !Preview.broken() && (duo == null || duo.hasMiddle()); }

    private float freeLeft() { return duo != null ? duo.left() : Theme.panelOnRight() ? 0 : stagePw() + 8f; }
    private float freeWidth() { return duo != null ? duo.right() - duo.left() : this.width - stagePw() - 8f; }
    private float stagePw() { return (float) Math.floor(Math.max(236f, Math.min(this.width * 0.36f, 320f))); }

    /** Called before the panel is drawn, straight to the screen. */
    void drawStage() {
        MenuScene.own = expanded instanceof LivingSky;
        Preview.below = Ui.approach(Preview.below, 0, 6, 0.016f);
        Preview.draw(expanded, (freeLeft() + freeWidth() / 2f) / this.width * 2f - 1f, freeWidth() / this.width);
    }

    /** Things that belong on the screen and not on the figure. */
    private void drawStageSamples(DrawContext ctx) {
        float w = freeWidth(), cx = freeLeft() + w / 2f;
        if (expanded instanceof HudWidget h) Preview.inside(() -> h.sample(ctx, cx, this.height * 0.82f, w * 0.7f, this.height * 0.26f));
        if (expanded instanceof Crosshair m) m.style().draw(ctx, cx, this.height * 0.46f, 3, 0, 0, m.colorOf(m.style()), false);
    }

    private void drawStageNotes() {
        float w = freeWidth(), cx = freeLeft() + w / 2f, low = duo != null ? duo.low() : this.height - 24f;
        boolean world = Preview.needsWorld(expanded);
        float a = world ? 1f : 1f - Ui.clamp01((System.currentTimeMillis() - openTimeMs - 6000) / 900f);
        if (a <= 0.01f || expanded instanceof HudWidget) return;
        String s = world ? UiText.PREVIEW_WORLD : UiText.PREVIEW_HINT;
        float size = world ? 1f : 0.85f, tw = g.textWidth(s, Weight.MEDIUM, size), room = w - (duo != null ? 24f : 32f), old = g.alpha();
        // on a small screen the last hints give way first, then the letters get smaller
        for (int cut; tw > room && (cut = s.lastIndexOf("   ·   ")) > 0; tw = g.textWidth(s, Weight.MEDIUM, size)) s = s.substring(0, cut);
        if (tw > room) { size *= room / tw; tw = room; }
        g.setAlpha(old * a);
        g.rrect(cx - tw / 2f - 10f, low - 9f, tw + 20f, 18f, 9f, 0x80101118);
        g.textMid(s, cx - tw / 2f, low, Weight.MEDIUM, size, 0xFFE4E6EE);
        g.setAlpha(old);
    }

    private void togglePreview() {
        rememberPage();
        Theme.togglePreview();
        popup = null;
        pageTimeMs = System.currentTimeMillis();
        arrange();
        if (!split) restorePage();
    }

    void nextLayout() {
        rememberPage();
        Theme.nextPanelLayout();
        popup = null;
        presetsPage = false;
        pageTimeMs = System.currentTimeMillis();
        arrange();
        if (!split) restorePage();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        if (closing && now - closeTimeMs >= CLOSE_MS) {
            super.close();
            return;
        }
        long ns = System.nanoTime();
        dt = Math.min(0.05f, (ns - lastNs) / 1_000_000_000f);
        lastNs = ns;

        MinecraftClient mc = MinecraftClient.getInstance();
        mx = mc.mouse.getScaledX(mc.getWindow());
        my = mc.mouse.getScaledY(mc.getWindow());
        accent = Ui.accent();

        float a = openAlpha();
        hits.clear();
        popupSeen = false;
        tip = null;
        arrange();

        if (staged()) drawStageSamples(ctx);
        g = new Gfx(ctx, this.textRenderer);
        g.setAlpha(a);
        float k = rail || duo != null ? 1f : openScale();
        if (duo != null && Theme.guiBlur()) Glass.update();
        boolean zoomed = Math.abs(k - 1f) > 0.0005f;
        if (zoomed) g.beginZoom(k, this.width / 2f, this.height / 2f);
        g.begin();
        try {
            computeGeometry(a);
            if (duo != null) duo.draw(a);
            else if (split) drawColumns();
            else drawWindow();
            if (staged()) drawStageNotes();
            if (duo != null) duo.drawOver();
            drawPopup();
            drawTip();
        } finally {
            g.end();
            if (zoomed) g.endZoom();
        }
    }

    private void computeGeometry(float openA) {
        float w = this.width, h = this.height;
        compact = w < 520 || h < 290;
        pw = (float) Math.floor(Math.max(300f, Math.min(w - (compact ? 16 : 48), 920f)));
        ph = (float) Math.floor(Math.max(180f, Math.min(h - (compact ? 16 : 40), 500f)));
        px = Math.round((w - pw) / 2f);
        py = Math.round((h - ph) / 2f) + (closing ? 0f : (1f - openA) * 14f);
        sideW = pw < 360 ? 96f : (compact ? 108f : 164f);
        pad = compact ? 12f : 24f;
        if (split || duo != null) compact = true;
        if (rail) {
            compact = true;
            pw = (float) Math.floor(Math.max(236f, Math.min(w * 0.36f, 320f)));
            ph = h - 16f;
            float away = (1f - openA) * 26f;
            px = Theme.panelOnRight() ? w - pw - 8f + away : 8f - away;
            py = 8f;
            sideW = 38f;
            pad = 10f;
        }
    }

    // ------------------------------------------------------------------ window

    private void drawWindow() {
        float hair = g.hair();
        float radius = compact ? 10f : 12f;
        g.rrect(px, py, pw, ph, radius, Ui.BORDER);
        g.rrect(px + hair, py + hair, pw - 2 * hair, ph - 2 * hair, radius - hair, Ui.WIN);
        g.rrectC(px + hair, py + hair, sideW, ph - 2 * hair, radius - hair, Gfx.TL | Gfx.BL, Ui.SIDE);
        g.vline(px + sideW, py + hair, ph - 2 * hair, Ui.BORDER);

        drawSidebar();
        drawContent();
    }

    // ------------------------------------------------------------------ sidebar

    void openPresets() {
        rememberPage();
        presetsPage = true;
        query = "";
        popup = null;
        confirmSlot = 0;
        slotNote = "";
    }

    private static Icon icon(Category c) {
        return switch (c) {
            case PLAYER -> Icon.PERSON;
            case COMBAT -> Icon.TARGET;
            case WORLD -> Icon.GLOBE;
            case SCREEN -> Icon.MONITOR;
        };
    }

    private static String lookName() { return UiText.LOOK + ": " + Pl.t(Theme.panelLayout()).toLowerCase(Locale.ROOT); }

    static void openPlayer() { MinecraftClient.getInstance().setScreen(new PlayerScreen(new SettingsScreen())); }

    static void openUpdate() { MinecraftClient.getInstance().setScreen(new UpdateScreen(new SettingsScreen())); }

    static void openLayoutEditor() { MinecraftClient.getInstance().setScreen(new HudEditor(new SettingsScreen())); }

    /** The strip of icons of the side panel; names appear next to the pointed icon. */
    private void drawRail() {
        // smaller icons on a low window, so that the last one still fits
        boolean fresh = Updater.waits();
        float s = Math.clamp((ph - 26f) / (Category.values().length + (fresh ? 7 : 6)) - 4f, 14f, 28f), x = px + (sideW - s) / 2f, y = py + 10f;
        for (Category c : Category.values()) {
            railItem(c, icon(c), c.displayName(), query.isBlank() && !presetsPage && c == category, x, y, s, () -> selectCategory(c));
            y += s + 4f;
        }
        y += 3f;
        g.hline(x + 5f, y, s - 10f, Ui.BORDER);
        y += 7f;
        railItem("presets", Icon.LAYERS, UiText.PRESETS, presetsPage && query.isBlank(), x, y, s, this::openPresets);
        y += s + 4f;
        railItem("player", Icon.NOTE, UiText.PLAYER, false, x, y, s, SettingsScreen::openPlayer);
        y += s + 4f;
        railItem("layout", Icon.MOVE, UiText.LAYOUT, false, x, y, s, SettingsScreen::openLayoutEditor);
        y += s + 4f;
        railItem("preview", Icon.EYE, UiText.PREVIEW, Theme.preview(), x, y, s, this::togglePreview);
        y += s + 4f;
        if (!Theme.preview()) {
            railItem("look", Icon.PANELS, lookName(), false, x, y, s, this::nextLayout);
            y += s + 4f;
        }
        railItem("lang", Icon.GLOBE, Lang.t("Zmień język na angielski", "Change language to Polish"), false, x, y, s, () -> Lang.choose(!Lang.polish()));
        if (fresh) railItem("update", Icon.REFRESH, updateName(), true, x, y + s + 4f, s, SettingsScreen::openUpdate);
    }

    private static String updateName() { return UpdateScreen.title() + ". " + UpdateScreen.says(); }

    void railItem(Object key, Icon icon, String label, boolean selected, float x, float y, float s, Runnable action) {
        boolean hv = hov(x, y, s, s);
        float sel = anim(key, A_NAV, selected ? 1f : 0f, 16f), hover = anim(key, A_HOVER, hv ? 1f : 0f, 18f), show = Math.max(sel, hover * 0.8f);
        if (show > 0.01f) g.rrect(x, y, s, s, 8f, Ui.fade(Ui.mix(Ui.NAV_HOVER, Ui.NAV_SELECTED, sel), show));
        if (sel > 0.02f) g.rrect(x + 2f, y + s / 2f - 6.5f * sel, 2.5f, 13f * sel, 1.25f, Ui.fade(accent, sel));
        g.icon(icon, x + s / 2f, y + s / 2f, 13f, Ui.mix(Ui.TEXT2, Ui.TEXT, Math.max(sel, hover)));
        if (hv) { tip = label; tipX = x + s / 2f; tipY = y + s / 2f; }
        hit(x, y, s, s, (hx, hy, bt) -> {
            if (bt == LEFT) action.run();
        });
    }

    /** The name of the pointed icon: beside the side panel, above the bar of the columns. */
    private void drawTip() {
        if (tip == null) return;
        float w = g.textWidth(tip, Weight.MEDIUM, 0.95f) + 16f, h = 20f, x, y;
        if (rail) {
            x = Theme.panelOnRight() ? px - w - 6f : px + pw + 6f;
            y = tipY - h / 2f;
        } else if (tipY < 60f) {
            x = Math.max(4f, Math.min(this.width - w - 4f, tipX - w / 2f));
            y = tipY + 20f;
        } else {
            x = Math.max(4f, Math.min(this.width - w - 4f, tipX - w / 2f));
            y = tipY - 18f - h;
        }
        g.rrectBorder(x, y, w, h, 7f, Ui.POPUP, Ui.BORDER_STRONG, g.hair());
        g.textMid(tip, x + 8f, y + h / 2f, Weight.MEDIUM, 0.95f, Ui.TEXT);
    }

    // ------------------------------------------------------------------ columns

    private List<Module> modules(Category c) {
        if (query.isBlank()) return ModuleManager.getByCategory(c);
        String q = UiText.fold(query.trim());
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.getByCategory(c)) if (UiText.fold(m.getTitle()).contains(q)) out.add(m);
        return out;
    }

    private void drawColumns() {
        viewW = 0f;
        Category[] all = Category.values();
        float gap = 8f, w = (float) Math.floor(Math.max(112f, Math.min((this.width - 20f - gap * (all.length - 1)) / all.length, 216f)));
        float x = Math.round((this.width - w * all.length - gap * (all.length - 1)) / 2f);
        float base = g.alpha();
        for (int i = 0; i < all.length; i++) {
            float in = cardIn(i * 2);
            PosSetting place = Theme.column(i);
            float[] p = place.get();
            float cx = p == null ? x + i * (w + gap) : Math.round(p[0] * (this.width - w)), cy = p == null ? 10f : Math.round(p[1] * (this.height - 90f));
            g.setAlpha(base * in);
            drawColumn(all[i], place, cx, cy + (1f - in) * 14f, w, this.height - 46f - cy);
            g.setAlpha(base);
        }
        drawBar();
    }

    private void drawColumn(Category c, PosSetting place, float x, float y, float w, float most) {
        Column col = columns.computeIfAbsent(c, k -> new Column());
        List<Module> mods = modules(c);
        Module open = savedExpanded.get(c);
        float head = 28f, rowH = 26f, gap = 3f, in = 5f, cardW = w - 2 * in, total = 0f, hair = g.hair();
        int n = mods.size();
        float[] heights = new float[n], expand = new float[n];
        Body[] bodies = new Body[n];
        for (int i = 0; i < n; i++) {
            Module m = mods.get(i);
            float e = expand[i] = anim(m, A_EXPAND, m == open ? 1f : 0f, 14f);
            heights[i] = rowH;
            if (e > 0.002f || m == open) {
                bodies[i] = layoutBody(m, cardW - 16f);
                heights[i] += bodies[i].h * Ui.easeInOut(e);
            }
            // left over from the other layout, where another effect was open
            if (m == reveal && m != open) reveal = null;
            if (m == open && (m == reveal || revealColor != null)) {
                float bottom = total + rowH + bodies[i].h, top = total;
                if (m != reveal) {
                    for (Cell cell : bodies[i].cells) if (cell.s == revealColor) {
                        top = total + rowH + 8f + cell.y - 4f;
                        bottom = top + 44f + pickerHeight(revealColor);
                        if (cell.open > 0.995f) revealColor = null;
                        break;
                    }
                } else if (e > 0.995f) reveal = null;
                if (bottom > col.target + col.h) col.target = bottom - col.h;
                if (top < col.target) col.target = top;
            }
            total += heights[i] + gap;
        }
        float list = Math.max(30f, Math.min(total, Math.max(60f, most - head - in)));
        g.rrectBorder(x, y, w, head + list + in, 10f, Ui.WIN, Ui.BORDER, hair);
        boolean grip = hov(x, y, w, head);
        g.icon(icon(c), x + 15f, y + head / 2f, 12f, grip ? Ui.TEXT : accent);
        g.textMid(g.fit(c.displayName(), Weight.SEMIBOLD, 1.05f, w - 34f), x + 26f, y + head / 2f, Weight.SEMIBOLD, 1.05f, Ui.TEXT);
        hit(x, y, w, head, (hx, hy, bt) -> {
            popup = null;
            if (bt == RIGHT) place.set(null);
            if (bt != LEFT) return;
            double ox = hx - x, oy = hy - y;
            drag = (dx, dy) -> place.place((float) (dx - ox) / (this.width - w), (float) (dy - oy) / (this.height - 90f));
        });
        col.x = x; col.y = y + head; col.w = w; col.h = list;
        col.max = Math.max(0f, total - list);
        col.target = Math.max(0f, Math.min(col.max, col.target));
        col.scroll = Math.max(0f, Math.min(col.max, Ui.approach(col.scroll, col.target, 20f, dt)));
        viewY = col.y; viewH = list; // an open list closes when its button leaves this part
        g.pushClip(x, col.y, w, list);
        float cy = col.y - col.scroll;
        for (int i = 0; i < n; i++) {
            if (cy + heights[i] > col.y - 2f && cy < col.y + list + 2f) drawCard(mods.get(i), x + in, cy, cardW, heights[i], rowH, 7f, expand[i], bodies[i]);
            cy += heights[i] + gap;
        }
        if (n == 0) g.textMid(g.fit(UiText.NO_RESULTS, Weight.MEDIUM, 0.9f, cardW), x + 12f, col.y + list / 2f, Weight.MEDIUM, 0.9f, Ui.TEXT3);
        g.popClip();
        if (col.max > 0.5f) {
            float thumb = Math.max(18f, list * list / total);
            g.rrect(x + w - 3.5f, col.y + (list - thumb) * (col.scroll / col.max), 2f, thumb, 1f, Ui.TRACK);
        }
    }

    /** Search and the other pages, at the bottom of the screen. */
    private void drawBar() {
        boolean fresh = Updater.waits();
        float s = 24f, w = 150f + (fresh ? 8 : 7) * (s + 4f) + 12f, x = Math.round((this.width - w) / 2f), y = this.height - 38f;
        g.rrectBorder(x, y, w, 32f, 10f, Ui.WIN, Ui.BORDER, g.hair());
        drawSearch(x + 5f, y + 4f, 150f, s);
        x += 150f + 11f;
        railItem("presets", Icon.LAYERS, UiText.PRESETS, false, x, y + 4f, s, this::openPresets);
        railItem("player", Icon.NOTE, UiText.PLAYER, false, x + s + 4f, y + 4f, s, SettingsScreen::openPlayer);
        x += s + 4f;
        railItem("layout", Icon.MOVE, UiText.LAYOUT, false, x + s + 4f, y + 4f, s, SettingsScreen::openLayoutEditor);
        railItem("look", Icon.PANELS, lookName(), false, x + 2 * (s + 4f), y + 4f, s, this::nextLayout);
        railItem("lang", Icon.GLOBE, Lang.t("Zmień język na angielski", "Change language to Polish"), false, x + 3 * (s + 4f), y + 4f, s, () -> Lang.choose(!Lang.polish()));
        railItem("preview", Icon.EYE, UiText.PREVIEW, false, x + 4 * (s + 4f), y + 4f, s, this::togglePreview);
        if (fresh) {
            railItem("update", Icon.REFRESH, updateName(), true, x + 5 * (s + 4f), y + 4f, s, SettingsScreen::openUpdate);
            x += s + 4f;
        }
        railItem("close", Icon.CLOSE, UiText.CLOSE, false, x + 5 * (s + 4f), y + 4f, s, this::close);
    }

    private void drawSidebar() {
        if (rail) { drawRail(); return; }
        float sp = compact ? 12f : 18f;
        float x = px + sp;
        float y = py + (compact ? 14f : 22f);

        float titleScale = compact ? 1.1f : 1.2f;
        g.text(KrsVisuals.NAME, x, y, Weight.SEMIBOLD, titleScale, Ui.TEXT);
        y += g.lineHeight(titleScale) + 3f;

        float capScale = compact ? 0.78f : 0.82f;
        List<String> lines = g.wrap(UiText.BRAND_CAPTION, Weight.MEDIUM, capScale, sideW - 2 * sp, 2);
        for (String line : lines) {
            g.text(line, x, y, Weight.MEDIUM, capScale, Ui.TEXT3);
            y += g.lineHeight(capScale) + 1.5f;
        }
        y += compact ? 8f : 16f;

        float inset = sp - 4f;
        float fx = px + inset;
        float fw = sideW - 2 * inset;
        float fh = compact ? 24f : 28f;
        drawSearch(fx, y, fw, fh);
        y += fh + (compact ? 8f : 14f);

        float gap = 2f;
        boolean fresh = Updater.waits();
        int count = Category.values().length, tools = fresh ? 7 : 6;
        // lower rows on a low window, and when that is not enough, one row of icons instead of the tools
        float room = py + ph - 6f - y - (compact ? 5f : 13f), least = 17f, icon = Math.min(fw / tools, 20f);
        boolean icons = room / (count + tools) - gap < least;
        float navH = Math.clamp(icons ? (room - icon) / count - gap : room / (count + tools) - gap, 12f, compact ? 24f : 30f);
        for (Category c : Category.values()) {
            drawNavItem(c, fx, y, fw, navH);
            y += navH + gap;
        }
        y += compact ? 2f : 6f;
        g.hline(fx + 4f, y, fw - 8f, Ui.BORDER);
        y += compact ? 3f : 7f;
        if (icons) {
            float step = (fw - icon) / (tools - 1);
            railItem("presets", Icon.LAYERS, UiText.PRESETS, presetsPage && query.isBlank(), fx, y, icon, this::openPresets);
            railItem("player", Icon.NOTE, UiText.PLAYER, false, fx + step, y, icon, SettingsScreen::openPlayer);
            railItem("layout", Icon.MOVE, UiText.LAYOUT, false, fx + step * 2, y, icon, SettingsScreen::openLayoutEditor);
            railItem("look", Icon.PANELS, lookName(), false, fx + step * 3, y, icon, this::nextLayout);
            railItem("lang", Icon.GLOBE, Lang.t("Zmień język na angielski", "Change language to Polish"), false, fx + step * 4, y, icon, () -> Lang.choose(!Lang.polish()));
            railItem("preview", Icon.EYE, UiText.PREVIEW, Theme.preview(), fx + step * 5, y, icon, this::togglePreview);
            if (fresh) railItem("update", Icon.REFRESH, updateName(), true, fx + step * 6, y, icon, SettingsScreen::openUpdate);
            return;
        }
        navRow("presets", Icon.LAYERS, UiText.PRESETS, presetsPage && query.isBlank(), fx, y, fw, navH, this::openPresets);
        y += navH + gap;
        navRow("player", Icon.NOTE, UiText.PLAYER, false, fx, y, fw, navH, SettingsScreen::openPlayer);
        y += navH + gap;
        navRow("layout", Icon.MOVE, UiText.LAYOUT, false, fx, y, fw, navH, SettingsScreen::openLayoutEditor);
        y += navH + gap;
        navRow("look", Icon.PANELS, UiText.LOOK, false, fx, y, fw, navH, this::nextLayout);
        y += navH + gap;
        navRow("lang", Icon.GLOBE, Lang.t("Język: polski", "Language: English"), false, fx, y, fw, navH, () -> Lang.choose(!Lang.polish()));
        y += navH + gap;
        navRow("preview", Icon.EYE, Lang.t("Podgląd", "Preview"), false, fx, y, fw, navH, this::togglePreview);
        y += navH + gap;
        if (fresh) {
            navRow("update", Icon.REFRESH, UpdateScreen.title(), true, fx, y, fw, navH, SettingsScreen::openUpdate);
            y += navH + gap;
        }

        float footY = py + ph - sp - g.lineHeight(0.8f) + 2f;
        if (footY > y + 8f) {
            g.text("v" + KrsVisuals.VERSION, x, footY, Weight.MEDIUM, 0.8f, Ui.TEXT3);
        }
    }

    private void drawNavItem(Category c, float x, float y, float w, float h) {
        navRow(c, icon(c), c.displayName(), query.isBlank() && !presetsPage && c == category, x, y, w, h, () -> selectCategory(c));
    }

    private void navRow(Object c, Icon icon, String label, boolean selected, float x, float y, float w, float h, Runnable action) {
        boolean hv = hov(x, y, w, h);
        float sel = anim(c, A_NAV, selected ? 1f : 0f, 16f);
        float hover = anim(c, A_HOVER, hv ? 1f : 0f, 18f);
        float show = Math.max(sel, hover * 0.8f);
        if (show > 0.01f) {
            g.rrect(x, y, w, h, 8f, Ui.fade(Ui.mix(Ui.NAV_HOVER, Ui.NAV_SELECTED, sel), show));
        }
        float cy = y + h / 2f;
        if (sel > 0.02f) {
            g.rrect(x + 3f, cy - 6.5f * sel, 2.5f, 13f * sel, 1.25f, Ui.fade(accent, sel));
        }
        int col = Ui.mix(Ui.TEXT2, Ui.TEXT, Math.max(sel, hover));
        float iconSize = compact ? 12f : 14f;
        float ix = x + (compact ? 14f : 17f);
        g.icon(icon, ix, cy, iconSize, col);
        float tx = ix + iconSize / 2f + (compact ? 7f : 9f);
        g.textMid(g.fit(label, Weight.MEDIUM, 1f, x + w - 6f - tx), tx, cy, Weight.MEDIUM, 1f, col);
        hit(x, y, w, h, (hx, hy, bt) -> {
            if (bt == LEFT) action.run();
        });
    }

    private void selectCategory(Category c) {
        rememberPage();
        category = c;
        savedCategory = c;
        presetsPage = false;
        query = "";
        searchFocused = false;
        popup = null;
        pageTimeMs = System.currentTimeMillis();
        restorePage();
    }

    void drawSearch(float x, float y, float w, float h) {
        boolean hv = hov(x, y, w, h);
        float focus = anim("search", A_HOVER, searchFocused ? 1f : 0f, 18f);
        int border = Ui.mix(hv ? Ui.BORDER_STRONG : Ui.BORDER, accent, focus);
        float bw = Math.max(g.hair(), Ui.lerp(g.hair(), 1.5f, focus));
        g.rrectBorder(x, y, w, h, 8f, Ui.FIELD_DEEP, border, bw);

        // registered first so the clear button below wins where they overlap
        hit(x, y, w, h, (hx, hy, bt) -> {
            if (bt == LEFT) searchFocused = true;
        });

        float cy = y + h / 2f;
        g.icon(Icon.SEARCH, x + 12f, cy, 12f, searchFocused ? Ui.TEXT2 : Ui.TEXT3);
        float tx = x + 24f;
        float right = x + w - (query.isEmpty() ? 8f : 22f);
        if (query.isEmpty()) {
            g.textMid(g.fit(UiText.SEARCH, Weight.MEDIUM, 0.95f, right - tx), tx, cy, Weight.MEDIUM, 0.95f, Ui.TEXT3);
            if (searchFocused && caretOn()) g.rect(tx, cy - 6f, 1.2f, 12f, Ui.TEXT);
        } else {
            String shown = g.fitTail(query, Weight.MEDIUM, 0.95f, right - tx);
            g.textMid(shown, tx, cy, Weight.MEDIUM, 0.95f, Ui.TEXT);
            if (searchFocused && caretOn()) {
                float cx = tx + g.textWidth(shown, Weight.MEDIUM, 0.95f) + 1f;
                g.rect(cx, cy - 6f, 1.2f, 12f, Ui.TEXT);
            }
            float bx = x + w - 20f;
            boolean hc = hov(bx, y + 2f, 18f, h - 4f);
            g.icon(Icon.CLOSE, bx + 9f, cy, 10f, hc ? Ui.TEXT : Ui.TEXT2);
            hit(bx, y + 2f, 18f, h - 4f, (hx, hy, bt) -> {
                if (bt != LEFT) return;
                query = "";
                scrollTarget = 0f;
                searchFocused = true;
            });
        }
    }

    static boolean caretOn() {
        return (System.currentTimeMillis() / 530L) % 2L == 0L;
    }

    // ------------------------------------------------------------------ content (title + list)

    private List<Module> modules() {
        if (query.isBlank()) return ModuleManager.getByCategory(category);
        String q = UiText.fold(query.trim());
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.getModules()) {
            if (UiText.fold(m.getTitle()).contains(q)) out.add(m);
        }
        return out;
    }

    private void drawContent() {
        List<Module> mods = modules();
        boolean searching = !query.isBlank();
        float cx = px + sideW + pad;

        // title
        float ty = py + (compact ? 14f : 24f);
        float titleScale = compact ? 1.25f : 1.5f;
        boolean slots = presetsPage && !searching;
        String title = searching ? UiText.SEARCH_RESULTS : slots ? UiText.PRESETS : category.displayName();
        float closeS = compact ? 22f : 26f;
        float closeX = px + pw - (compact ? 10f : 16f) - closeS;
        float closeY = py + (compact ? 8f : 16f);
        g.text(g.fit(title, Weight.SEMIBOLD, titleScale, closeX - cx - 8f), cx, ty, Weight.SEMIBOLD, titleScale, Ui.TEXT);
        float cy2 = ty + g.lineHeight(titleScale) + (compact ? 2f : 4f);
        g.text(g.fit(slots ? UiText.PRESETS_HINT : UiText.effects(mods.size()), Weight.MEDIUM, 0.85f, px + pw - pad - cx), cx, cy2, Weight.MEDIUM, 0.85f, Ui.TEXT2);
        if (rail) {
            drawSearch(cx, cy2 + g.lineHeight(0.85f) + 6f, px + pw - pad - cx, 24f);
            cy2 += 30f;
        }

        // close button
        boolean hc = hov(closeX, closeY, closeS, closeS);
        float hcv = anim("close", A_HOVER, hc ? 1f : 0f, 18f);
        if (hcv > 0.01f) g.rrect(closeX, closeY, closeS, closeS, 8f, Ui.fade(Ui.FIELD, hcv));
        g.icon(Icon.CLOSE, closeX + closeS / 2f, closeY + closeS / 2f, compact ? 12f : 14f, Ui.mix(Ui.TEXT2, Ui.TEXT, hcv));
        hit(closeX, closeY, closeS, closeS, (hx, hy, bt) -> {
            if (bt == LEFT) close();
        });

        if (slots) {
            drawSlots(cx, cy2 + g.lineHeight(0.85f) + (compact ? 8f : 16f), px + pw - pad - cx);
            return;
        }

        // list viewport
        float listTop = cy2 + g.lineHeight(0.85f) + (compact ? 8f : 16f);
        viewX = px + sideW + 1f;
        viewY = listTop;
        viewW = px + pw - viewX - 2f;
        viewH = py + ph - (compact ? 6f : 10f) - listTop;

        float cardX = cx;
        float cardW = px + pw - pad - cx;
        float rowH = compact ? 46f : 58f;
        float gap = compact ? 6f : 8f;
        float cardR = compact ? 9f : 11f;
        float bodyW = cardW - 28f;

        int n = mods.size();
        float[] heights = new float[n];
        float[] expand = new float[n];
        Body[] bodies = new Body[n];
        float total = 2f;
        for (int i = 0; i < n; i++) {
            Module m = mods.get(i);
            float e = anim(m, A_EXPAND, m == expanded ? 1f : 0f, 14f);
            expand[i] = e;
            if (e > 0.002f || m == expanded) {
                bodies[i] = layoutBody(m, bodyW);
                heights[i] = rowH + bodies[i].h * Ui.easeInOut(e);
            } else {
                heights[i] = rowH;
            }
            total += heights[i] + (i < n - 1 ? gap : 0f);
        }
        total += 4f;

        // keep a freshly expanded row in view
        if (reveal != null) {
            int idx = mods.indexOf(reveal);
            if (idx < 0 || reveal != expanded) {
                reveal = null;
            } else {
                float top = 2f;
                for (int i = 0; i < idx; i++) top += heights[i] + gap;
                float full = rowH + (bodies[idx] != null ? bodies[idx].h : 0f);
                float bottom = top + full;
                if (top < scrollTarget) scrollTarget = top;
                else if (bottom > scrollTarget + viewH - 4f) scrollTarget = Math.min(top, bottom - viewH + 4f);
                if (expand[idx] > 0.995f) reveal = null;
            }
        }
        int open = revealColor == null ? -1 : mods.indexOf(expanded);
        if (open >= 0 && bodies[open] != null) {
            float top = 2f + rowH + 8f;
            for (int i = 0; i < open; i++) top += heights[i] + gap;
            for (Cell c : bodies[open].cells) {
                if (c.s != revealColor) continue;
                float bottom = top + c.y + 32f + pickerHeight(revealColor) + 8f;
                if (bottom > scrollTarget + viewH) scrollTarget = Math.min(top + c.y - 4f, bottom - viewH);
                if (c.open > 0.995f) revealColor = null;
                break;
            }
        } else {
            revealColor = null;
        }
        maxScroll = Math.max(0f, total - viewH);
        scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget));
        if (snapReveal) {
            scroll = scrollTarget;
            snapReveal = false;
        } else {
            scroll = Ui.approach(scroll, scrollTarget, 20f, dt);
        }
        scroll = Math.max(0f, Math.min(maxScroll, scroll));

        g.pushClip(viewX, viewY, viewW, viewH);
        float y = viewY + 2f - scroll;
        int order = 0;
        float base = g.alpha();
        for (int i = 0; i < n; i++) {
            float h = heights[i];
            if (y + h > viewY - 2f && y < viewY + viewH + 2f) {
                float in = cardIn(order++);
                g.setAlpha(base * in);
                drawCard(mods.get(i), cardX, y + (1f - in) * 16f, cardW, h, rowH, cardR, expand[i], bodies[i]);
                g.setAlpha(base);
            }
            y += h + gap;
        }
        if (n == 0) drawEmpty(cx, viewY, px + pw - pad - cx);
        g.popClip();

        if (maxScroll > 0.5f) {
            float trackY = viewY + 4f, trackH = viewH - 8f;
            float thumbH = Math.max(24f, trackH * viewH / total);
            float thumbY = trackY + (trackH - thumbH) * (scroll / maxScroll);
            g.rrect(px + pw - (compact ? 8f : 11f), thumbY, 3.5f, thumbH, 1.75f, Ui.TRACK);
        }
    }

    private void drawSlots(float x, float y, float w) {
        viewW = 0f;
        float h = compact ? 40f : 54f, btnH = 26f;
        for (int i = 1; i <= Presets.SLOTS; i++) {
            int slot = i;
            boolean used = Presets.exists(slot);
            g.rrectBorder(x, y, w, h, compact ? 9f : 11f, Ui.CARD, Ui.BORDER, g.hair());
            float by = y + (h - btnH) / 2f, right = x + w - 12f;
            String save = confirmSlot == slot ? UiText.OVERWRITE : UiText.SAVE;
            right = button(save, right, by, btnH, confirmSlot == slot, () -> {
                if (Presets.exists(slot) && confirmSlot != slot) {
                    confirmSlot = slot;
                    return;
                }
                Presets.save(slot);
                confirmSlot = 0;
                slotNote = slot + UiText.SAVED;
            }) - 6f;
            if (used) {
                right = button(UiText.LOAD, right, by, btnH, false, () -> {
                    confirmSlot = 0;
                    loadPreset(slot, ok -> slotNote = slot + (ok ? UiText.LOADED : UiText.FAILED));
                }) - 6f;
            }
            String info = slotNote.startsWith(String.valueOf(slot)) ? slotNote.substring(1) : used ? Presets.info(slot) : UiText.FREE_SLOT;
            float cy = y + h / 2f, tw = right - x - 18f;
            g.textMid(UiText.PRESET + " " + slot, x + 14f, cy - 7f, Weight.SEMIBOLD, 1f, Ui.TEXT);
            g.textMid(g.fit(info, Weight.MEDIUM, 0.85f, tw), x + 14f, cy + 7f, Weight.MEDIUM, 0.85f, Ui.TEXT2);
            y += h + (compact ? 5f : 8f);
        }
    }

    /** Right-aligned button; returns its left edge. */
    float button(String text, float right, float y, float h, boolean strong, Runnable action) {
        float tw = g.textWidth(text, Weight.MEDIUM, 0.95f), w = tw + 26f, x = right - w;
        boolean hv = hov(x, y, w, h);
        g.rrectBorder(x, y, w, h, 8f, hv ? Ui.FIELD_HOVER : Ui.FIELD, strong ? accent : Ui.BORDER, strong ? 1.5f : g.hair());
        g.textMid(text, x + 13f, y + h / 2f, Weight.MEDIUM, 0.95f, Ui.TEXT);
        hit(x, y, w, h, (hx, hy, bt) -> {
            if (bt == LEFT) action.run();
        });
        return x;
    }

    private void drawEmpty(float x, float top, float w) {
        float cy = top + Math.min(viewH / 2f, 70f);
        g.icon(Icon.SEARCH, x + w / 2f, cy - 18f, 22f, Ui.TEXT3);
        String a = UiText.NO_RESULTS;
        g.text(a, x + (w - g.textWidth(a, Weight.SEMIBOLD, 1.1f)) / 2f, cy, Weight.SEMIBOLD, 1.1f, Ui.TEXT);
        String b = g.fit(Lang.polish() ? "„" + query.trim() + "”" : "“" + query.trim() + "”", Weight.MEDIUM, 0.9f, w - 20f);
        g.text(b, x + (w - g.textWidth(b, Weight.MEDIUM, 0.9f)) / 2f, cy + 16f, Weight.MEDIUM, 0.9f, Ui.TEXT2);
    }

    // ------------------------------------------------------------------ effect rows

    private void drawCard(Module m, float x, float y, float w, float h, float rowH, float r, float e, Body body) {
        float ee = Ui.easeInOut(e);
        boolean hvHead = hov(x, y, w, rowH);
        float hv = anim(m, A_HOVER, hvHead ? 1f : 0f, 18f);
        int border = Ui.mix(Ui.BORDER, Ui.BORDER_STRONG, Math.max(ee, hv * 0.6f));
        g.rrectBorder(x, y, w, h, r, Ui.mix(Ui.CARD, Ui.CARD_HOVER, hv * (1f - ee)), border, g.hair());

        float cy = y + rowH / 2f;
        boolean slim = rowH < 40f; // in a column: only the name and the switch
        float inset = slim ? 8f : 14f;
        float left = x + inset;
        float right = x + w - inset;
        boolean always = m instanceof Theme; // the theme is permanently on, so it has no switch
        float swW = 32f, swH = 18f;
        float swX = right - swW;
        float chevX = always ? right - 6f : swX - 22f;
        float textRight = slim ? (always ? right : swX) - 6f : chevX - 6f - 14f;
        if (slim) g.textMid(g.fit(m.getTitle(), Weight.MEDIUM, 0.98f, textRight - left), left, cy, Weight.MEDIUM, 0.98f, ee > 0.5f ? Ui.TEXT : Ui.mix(Ui.TEXT2, Ui.TEXT, Math.max(hv, m.isEnabled() ? 1f : 0f)));
        else {

        float avail = textRight - left;
        float titleScale = 1f, descScale = 0.85f;
        float block = g.lineHeight(titleScale) + 3f + g.lineHeight(descScale);
        float tY = cy - block / 2f;
        g.text(g.fit(m.getTitle(), Weight.SEMIBOLD, titleScale, avail), left, tY, Weight.SEMIBOLD, titleScale, Ui.TEXT);
        g.text(g.fit(m.getDescription(), Weight.MEDIUM, descScale, avail), left, tY + g.lineHeight(titleScale) + 3f,
                Weight.MEDIUM, descScale, Ui.TEXT2);

        int chevCol = Ui.mix(Ui.TEXT3, Ui.TEXT, Math.max(hv, ee));
        g.icon(Icon.CHEVRON_DOWN, chevX, cy, 14f, Ui.fade(chevCol, 1f - ee));
        g.icon(Icon.CHEVRON_UP, chevX, cy, 14f, Ui.fade(chevCol, ee));
        }

        hit(x, y, w, rowH, (hx, hy, bt) -> {
            if (bt == LEFT) toggleExpand(m);
        });

        if (!always) {
            boolean hs = hov(swX - 6f, cy - 14f, swW + 12f, 28f);
            float on = anim(m, A_TOGGLE, m.isEnabled() ? 1f : 0f, 16f);
            drawSwitch(swX, cy - swH / 2f, swW, swH, on, hs);
            hit(swX - 6f, cy - 14f, swW + 12f, 28f, (hx, hy, bt) -> {
                if (bt == LEFT) m.toggle();
            });
        }

        if (ee > 0.002f && body != null) {
            float bodyY = y + rowH;
            g.hline(left, bodyY, right - left, Ui.fade(Ui.SEP, Math.min(1f, ee * 3f)));
            g.pushClip(x, bodyY, w, Math.max(0f, h - rowH - 1f));
            float prev = g.alpha();
            g.setAlpha(prev * Ui.clamp01(ee * 1.5f - 0.25f));
            drawBody(m, body, left, bodyY + 8f, right - left);
            g.setAlpha(prev);
            g.popClip();
        }
    }

    private void toggleExpand(Module m) {
        popup = null;
        searchFocused = false;
        if (split) {
            if (savedExpanded.get(m.getCategory()) == m) savedExpanded.remove(m.getCategory());
            else { savedExpanded.put(m.getCategory(), m); reveal = m; }
            return;
        }
        if (expanded == m) {
            expanded = null;
            reveal = null;
        } else {
            expanded = m;
            reveal = m;
        }
    }

    void drawSwitch(float x, float y, float w, float h, float on, boolean hover) {
        int track = Ui.mix(hover ? 0xFF4A4B54 : Ui.TRACK, accent, on);
        g.rrect(x, y, w, h, h / 2f, track);
        float r = h / 2f - 3.2f;
        float kx = Ui.lerp(x + h / 2f, x + w - h / 2f, on);
        g.disc(kx, y + h / 2f, r + (hover ? 0.6f : 0f), Ui.mix(Ui.KNOB_OFF, Ui.onAccent(accent), on));
    }

    // ------------------------------------------------------------------ expanded body: layout

    static final class Cell {
        Setting<?> s;
        float x, y, w, h, open;
    }

    private static final class Body {
        final List<Cell> cells = new ArrayList<>();
        float gridH, h;
        boolean oneRow;
        List<String> note = List.of();
    }

    private static final float NOTE = 0.92f;

    private Body layoutBody(Module m, float bw) {
        Body b = new Body();
        int cols = bw >= 540f ? 2 : 1;
        float colGap = 28f;
        float vgap = compact ? 5f : 10f;
        String note = m.getNote();
        if (note != null) b.note = g.wrap(note, Weight.MEDIUM, NOTE, bw - 24f, 4);
        float cy = b.note.isEmpty() ? 0f : b.note.size() * (g.lineHeight(NOTE) + 2f) + 14f + vgap, rowMax = 0f;
        int col = 0;
        BoolSetting theme = null;
        for (Setting<?> s : m.getSettings()) if (s instanceof BoolSetting bs && bs.getName().equals("Use theme")) theme = bs;
        for (Setting<?> s : m.getSettings()) {
            if (s instanceof PosSetting || s instanceof TextSetting || !s.isShown()) continue; // positions are edited on the layout screen
            if (s instanceof ColorSetting cs && theme != null && !cs.getName().equals("Target colour")) themeOf.put(cs, theme);
            boolean full = cols == 1 || s instanceof ColorSetting;
            float cw = full ? bw : (bw - colGap) / 2f;
            Cell c = new Cell();
            c.s = s;
            c.w = cw;
            c.h = cellHeight(c, cw);
            b.cells.add(c);
            if (full) {
                if (col != 0) {
                    cy += rowMax + vgap;
                    col = 0;
                    rowMax = 0f;
                }
                c.x = 0f;
                c.y = cy;
                cy += c.h + vgap;
            } else {
                c.x = col * (cw + colGap);
                c.y = cy;
                rowMax = Math.max(rowMax, c.h);
                col++;
                if (col == cols) {
                    cy += rowMax + vgap;
                    col = 0;
                    rowMax = 0f;
                }
            }
        }
        if (col != 0) cy += rowMax + vgap;
        b.gridH = b.cells.isEmpty() ? 0f : Math.max(0f, cy - vgap);
        b.oneRow = bw >= 380f;
        float footerRows = b.oneRow ? 34f : 68f;
        b.h = 8f + b.gridH + (b.cells.isEmpty() ? 0f : 10f) + 1f + 8f + footerRows + 6f;
        return b;
    }

    float cellHeight(Cell c, float w) {
        Setting<?> s = c.s;
        if (s instanceof BoolSetting) return compact ? 28f : 32f;
        if (s instanceof NumberSetting) return compact ? 38f : 42f;
        if (s instanceof ModeSetting ms) {
            int kind = modeKind(ms, w);
            return kind % 2 == 0 ? 34f : duo == null ? 58f : kind == 1 ? 52f : 46f;
        }
        if (s instanceof ColorSetting cs) {
            c.open = anim(cs, A_COLOR, colorOpen.contains(cs) ? 1f : 0f, 14f);
            return 32f + pickerHeight(cs) * Ui.easeInOut(c.open);
        }
        return 30f;
    }

    private float sbHeight() {
        return compact ? 54f : 78f;
    }

    float pickerHeight(ColorSetting cs) {
        return (themeOf.containsKey(cs) ? 32f : 0f) + 6f + sbHeight() + 10f + 12f + 10f + 12f + 10f + 22f + 2f;
    }

    // ------------------------------------------------------------------ expanded body: drawing

    private void drawBody(Module m, Body body, float bx, float by, float bw) {
        if (!body.note.isEmpty()) {
            float line = g.lineHeight(NOTE) + 2f;
            g.rrect(bx, by, bw, body.note.size() * line + 14f, 8f, Ui.fade(accent, 0.14f));
            for (int i = 0; i < body.note.size(); i++) g.text(body.note.get(i), bx + 12f, by + 8f + i * line, Weight.MEDIUM, NOTE, Ui.TEXT);
        }
        for (Cell c : body.cells) drawCell(c, bx + c.x, by + c.y);
        float fy = by + body.gridH + (body.cells.isEmpty() ? 0f : 10f);
        g.hline(bx, fy, bw, Ui.SEP);
        drawFooter(m, bx, fy + 1f + 8f, bw, body.oneRow);
    }

    void drawCell(Cell c, float x, float y) {
        Setting<?> s = c.s;
        if (s instanceof BoolSetting b) drawBool(b, x, y, c.w, c.h);
        else if (s instanceof NumberSetting n) drawNumber(n, x, y, c.w, c.h);
        else if (s instanceof ModeSetting ms) drawMode(ms, x, y, c.w, c.h);
        else if (s instanceof ColorSetting cs) drawColor(cs, c, x, y, c.w);
        else if (s instanceof ActionSetting a) {
            float left = button(Pl.t(a.getLabel()), x + c.w, y + 3f, c.h - 6f, true, a::run);
            g.textMid(g.fit(Pl.t(a.getName()), Weight.MEDIUM, 1f, left - x - 10f), x, y + c.h / 2f, Weight.MEDIUM, 1f, Ui.TEXT);
        }
    }

    void drawBool(BoolSetting b, float x, float y, float w, float h) {
        float cy = y + h / 2f;
        float swW = 32f, swH = 18f;
        g.textMid(g.fit(Pl.t(b.getName()), Weight.MEDIUM, 1f, w - swW - 14f), x, cy, Weight.MEDIUM, 1f, Ui.TEXT);
        boolean hv = hov(x, y, w, h);
        float on = anim(b, A_BOOL, b.isOn() ? 1f : 0f, 16f);
        drawSwitch(x + w - swW, cy - swH / 2f, swW, swH, on, hv);
        hit(x, y, w, h, (hx, hy, bt) -> {
            if (bt == LEFT) b.toggle();
        });
    }

    void drawNumber(NumberSetting n, float x, float y, float w, float h) {
        String val = Lang.polish() ? n.format().replace('.', ',') : n.format();
        float vw = g.textWidth(val, Weight.MEDIUM, 0.95f);
        float labelCy = y + 9f;
        g.textMid(g.fit(Pl.t(n.getName()), Weight.MEDIUM, 1f, w - vw - 14f), x, labelCy, Weight.MEDIUM, 1f, Ui.TEXT);
        g.textRight(val, x + w, labelCy, Weight.MEDIUM, 0.95f, Ui.TEXT2);

        float trackX = x + 7f, trackW = w - 14f;
        float ty = y + h - 9f;
        double range = n.getMax() - n.getMin();
        float target = range <= 0 ? 0f : (float) ((n.get() - n.getMin()) / range);
        boolean dragging = dragNumber == n;
        float pct = anim(n, A_SLIDER, target, 26f);
        if (dragging) {
            anims.put(new AnimKey(n, A_SLIDER), target);
            pct = target;
        }
        boolean hv = dragging || hov(x, y + 16f, w, h - 16f);
        float hover = anim(n, A_HOVER, hv ? 1f : 0f, 20f);

        g.rrect(trackX, ty - 2f, trackW, 4f, 2f, Ui.TRACK);
        g.rrect(trackX, ty - 2f, trackW * pct, 4f, 2f, accent);
        float thumbX = trackX + trackW * pct;
        if (hover > 0.01f) g.disc(thumbX, ty, 11f, Ui.fade(accent, 0.22f * hover));
        float r = 6f + hover;
        g.disc(thumbX, ty, r + 1f, 0x55000000);
        g.disc(thumbX, ty, r, Ui.WHITE);

        hit(x, y + 14f, w, h - 14f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            dragNumber = n;
            setNumber(n, hx, trackX, trackW);
            drag = (dx, dy) -> setNumber(n, dx, trackX, trackW);
        });
    }

    private static void setNumber(NumberSetting n, double mouseX, float trackX, float trackW) {
        double t = Math.max(0.0, Math.min(1.0, (mouseX - trackX) / Math.max(1.0, trackW)));
        n.set(n.getMin() + t * (n.getMax() - n.getMin()));
    }

    /** 0 = segmented control next to the label, 1 = segmented control below it, 2 = dropdown. */
    private int modeKind(ModeSetting ms, float w) {
        List<String> modes = ms.getModes();
        boolean tight = tight(w);
        float side = tight ? 14f : 22f;
        float labelW = g.textWidth(Pl.t(ms.getName()), Weight.MEDIUM, 1f);
        float total = 4f, widest = 0f;
        for (String mode : modes) {
            float tw = g.textWidth(Pl.t(mode), Weight.MEDIUM, 0.95f);
            total += tw + side;
            widest = Math.max(widest, tw);
        }
        if (total <= w - labelW - (tight ? 8f : 20f)) return 0;
        if (modes.size() <= 4 && modes.size() * (widest + side) + 4f <= w) return 1;
        return labelW + (tight ? widest + 58f : 116f) > w ? 3 : 2;    // 3: no room beside the label, the list goes under it
    }

    /** Two panels in a small window leave little room for each setting. */
    private boolean tight(float w) { return duo != null && w < 170f; }

    void drawMode(ModeSetting ms, float x, float y, float w, float h) {
        int kind = modeKind(ms, w);
        List<String> modes = ms.getModes();
        int n = modes.size();
        String label = Pl.t(ms.getName());
        float ctrlH = 26f;
        if (kind >= 2) {
            float labelW = g.textWidth(label, Weight.MEDIUM, 1f);
            float cy = kind == 3 ? y + 18f + ctrlH / 2f : y + h / 2f;
            String cur = Pl.t(ms.get());
            float bw = kind == 3 ? w : Math.max(tight(w) ? 70f : 100f, Math.min(w - labelW - 16f, g.textWidth(cur, Weight.MEDIUM, 0.95f) + 42f));
            float bx = x + w - bw, by = cy - ctrlH / 2f;
            g.textMid(g.fit(label, Weight.MEDIUM, 1f, kind == 3 ? w : w - bw - 14f), x, kind == 3 ? y + 9f : cy, Weight.MEDIUM, 1f, Ui.TEXT);
            boolean open = popup == ms;
            boolean hv = hov(bx, by, bw, ctrlH);
            int border = open ? accent : (hv ? Ui.BORDER_STRONG : Ui.BORDER);
            g.rrectBorder(bx, by, bw, ctrlH, 8f, hv || open ? Ui.FIELD_HOVER : Ui.FIELD, border, open ? 1.5f : g.hair());
            g.textMid(g.fit(cur, Weight.MEDIUM, 0.95f, bw - 34f), bx + 12f, cy, Weight.MEDIUM, 0.95f, Ui.TEXT);
            g.icon(open ? Icon.CHEVRON_UP : Icon.CHEVRON_DOWN, bx + bw - 14f, cy, 12f, Ui.TEXT2);
            if (open) {
                popupX = bx;
                popupY = by;
                popupW = bw;
                popupH = ctrlH;
                popupSeen = cy >= viewY && cy <= viewY + viewH; // half of it in sight is enough
            }
            hit(bx, by, bw, ctrlH, (hx, hy, bt) -> {
                if (bt == LEFT) popup = popup == ms ? null : ms;
            });
            return;
        }

        float bx, by, bw;
        float[] segX = new float[n], segW = new float[n];
        if (kind == 0) {
            float total = 4f;
            for (int i = 0; i < n; i++) {
                segW[i] = g.textWidth(Pl.t(modes.get(i)), Weight.MEDIUM, 0.95f) + (tight(w) ? 14f : 22f);
                total += segW[i];
            }
            bw = total;
            bx = x + w - bw;
            by = y + (h - ctrlH) / 2f;
            g.textMid(g.fit(label, Weight.MEDIUM, 1f, bx - x - 12f), x, y + h / 2f, Weight.MEDIUM, 1f, Ui.TEXT);
            float cx = bx + 2f;
            for (int i = 0; i < n; i++) {
                segX[i] = cx;
                cx += segW[i];
            }
        } else {
            g.textMid(g.fit(label, Weight.MEDIUM, 1f, w), x, y + 9f, Weight.MEDIUM, 1f, Ui.TEXT);
            bx = x;
            bw = w;
            by = y + 24f;
            float each = (bw - 4f) / n;
            for (int i = 0; i < n; i++) {
                segX[i] = bx + 2f + i * each;
                segW[i] = each;
            }
        }
        g.rrectBorder(bx, by, bw, ctrlH, 8f, Ui.FIELD_DEEP, Ui.BORDER, g.hair());

        int idx = Math.max(0, indexOf(modes, ms.get()));
        float f = anim(ms, A_SEG, idx, 18f);
        int i0 = Math.max(0, Math.min(n - 1, (int) Math.floor(f)));
        int i1 = Math.min(n - 1, i0 + 1);
        float t = f - i0;
        float selX = Ui.lerp(segX[i0], segX[i1], t), selW = Ui.lerp(segW[i0], segW[i1], t);
        g.rrect(selX, by + 2f, selW, ctrlH - 4f, 6f, Ui.SEG_ON);
        for (int i = 0; i < n; i++) {
            String name = Pl.t(modes.get(i));
            float near = 1f - Math.min(1f, Math.abs(f - i));
            boolean hv = hov(segX[i], by, segW[i], ctrlH);
            int col = Ui.mix(hv ? Ui.TEXT : Ui.TEXT2, Ui.TEXT, near);
            float tw = g.textWidth(name, Weight.MEDIUM, 0.95f);
            String shown = tw > segW[i] - 8f ? g.fit(name, Weight.MEDIUM, 0.95f, segW[i] - 8f) : name;
            float sw = g.textWidth(shown, Weight.MEDIUM, 0.95f);
            g.textMid(shown, segX[i] + (segW[i] - sw) / 2f, by + ctrlH / 2f, Weight.MEDIUM, 0.95f, col);
            String mode = modes.get(i);
            hit(segX[i], by, segW[i], ctrlH, (hx, hy, bt) -> {
                if (bt == LEFT) setMode(ms, mode);
            });
        }
    }

    private void setMode(ModeSetting ms, String mode) {
        ms.set(mode);
        // choosing a corner overrides a place set by dragging
        if (ms.getName().equals("Position") && expanded instanceof HudWidget w) w.clearPlace();
    }

    private static int indexOf(List<String> modes, String value) {
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).equalsIgnoreCase(value)) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ colour

    private static final class Hsb {
        float h, s, b;
        int rgb = -1;
    }

    private Hsb hsb(ColorSetting cs) {
        Hsb st = hsbs.computeIfAbsent(cs, k -> new Hsb());
        int rgb = edited(cs);
        if (st.rgb != rgb) {
            float[] f = Color.RGBtoHSB(rgb >> 16, rgb >> 8 & 255, rgb & 255, null);
            if (f[1] > 0.001f && f[2] > 0.001f) st.h = f[0];
            st.s = f[1];
            st.b = f[2];
            st.rgb = rgb;
        }
        return st;
    }

    private boolean second(ColorSetting cs) { return cs.isGradient() && editSecond.contains(cs); }

    /** The colour the picker currently changes, without alpha. */
    private int edited(ColorSetting cs) { return (second(cs) ? cs.getSecond() : cs.getRaw()) & 0xFFFFFF; }

    /** Stores a picked colour and makes sure it is really used: the theme and the rainbow step aside. */
    private void pick(ColorSetting cs, int rgb) {
        if (second(cs)) cs.setSecond(rgb);
        else cs.setRgb(rgb);
        cs.setRainbow(false);
        ownColour(cs);
    }

    private void ownColour(ColorSetting cs) {
        BoolSetting theme = themeOf.get(cs);
        if (theme != null) theme.set(false);
    }

    private static final int[] PRESETS = {0xF43F5E, 0xF97316, 0xFACC15, 0x22C55E, 0x06B6D4, 0x3B82F6, 0x8B5CF6, 0xEC4899, 0xFFFFFF};

    private void drawPresets(ColorSetting cs, float x, float cy) {
        boolean own = !cs.isRainbow() && (themeOf.get(cs) == null || !themeOf.get(cs).isOn());
        for (int i = 0; i < PRESETS.length; i++) {
            int rgb = PRESETS[i];
            float dx = x + 9f + i * 19f;
            boolean hv = hov(dx - 9.5f, cy - 12f, 19f, 24f);
            if (own && edited(cs) == rgb) {
                g.disc(dx, cy, 8.5f, Ui.TEXT);
                g.disc(dx, cy, 7.2f, Ui.CARD);
            }
            g.disc(dx, cy, hv ? 6.6f : 5.8f, 0xFF000000 | rgb);
            hit(dx - 9.5f, cy - 12f, 19f, 24f, (hx, hy, bt) -> {
                if (bt == LEFT) pick(cs, rgb);
            });
        }
    }

    /** What the effect really shows now: theme, rainbow, gradient or one colour. */
    private void drawSwatch(ColorSetting cs, float x, float y, float w, float h, boolean open) {
        BoolSetting theme = themeOf.get(cs);
        boolean themed = theme != null && theme.isOn();
        int a = themed ? Theme.accent(0f) : cs.get(0f), b = themed ? Theme.accent(0.35f) : cs.get(0.35f);
        float t = open ? 1.5f : g.hair();
        g.rrect(x, y, w, h, 7f, open ? accent : Ui.BORDER_STRONG);
        float half = w / 2f - t;
        g.rrectC(x + t, y + t, half + 0.5f, h - 2 * t, 7f - t, Gfx.TL | Gfx.BL, a | 0xFF000000);
        g.rrectC(x + w / 2f, y + t, half, h - 2 * t, 7f - t, Gfx.TR | Gfx.BR, b | 0xFF000000);
    }

    void drawColor(ColorSetting cs, Cell c, float x, float y, float w) {
        float rowH = 32f;
        float cy = y + rowH / 2f;
        float swW = 36f, swH = 20f;
        boolean open = colorOpen.contains(cs);
        float sx = x + w - swW;
        float presetW = PRESETS.length * 19f;
        boolean presets = w >= presetW + swW + 110f;
        float labelW = w - swW - 14f - (presets ? presetW + 12f : 0f);
        g.textMid(g.fit(Pl.t(cs.getName()), Weight.MEDIUM, 1f, labelW), x, cy, Weight.MEDIUM, 1f, Ui.TEXT);
        drawSwatch(cs, sx, cy - swH / 2f, swW, swH, open);
        hit(x, y, w, rowH, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            boolean opened = !colorOpen.remove(cs) && colorOpen.add(cs);
            revealColor = opened ? cs : null;
            hexEdit = null;
        });
        if (presets) drawPresets(cs, sx - 12f - presetW, cy);

        if (c.open > 0.002f) {
            float vis = pickerHeight(cs) * Ui.easeInOut(c.open);
            g.pushClip(x, y + rowH, w, vis);
            float prev = g.alpha();
            g.setAlpha(prev * Ui.clamp01(c.open * 1.4f - 0.2f));
            float pickW = Math.min(w, 300f);
            drawPicker(cs, x + w - pickW, y + rowH + 6f, pickW);
            g.setAlpha(prev);
            g.popClip();
        }
    }

    private void drawPicker(ColorSetting cs, float x, float y, float w) {
        Hsb st = hsb(cs);
        boolean rb = cs.isRainbow();
        float sbH = sbHeight();

        if (themeOf.containsKey(cs)) {
            drawGradientRow(cs, x, y, w);
            y += 32f;
        }
        drawPickerBody(cs, st, rb, sbH, x, y, w);
    }

    /** "Gradient" switch and, while it is on, the choice of which of the two colours is being edited. */
    private void drawGradientRow(ColorSetting cs, float x, float y, float w) {
        float cy = y + 13f, swW = 32f, swH = 18f, swX = x + w - swW;
        float on = anim(cs, A_GRADIENT, cs.isGradient() ? 1f : 0f, 16f);
        drawSwitch(swX, cy - swH / 2f, swW, swH, on, hov(swX - 80f, y, swW + 80f, 26f));
        g.textRight(UiText.GRADIENT, swX - 10f, cy, Weight.MEDIUM, 0.95f, Ui.TEXT);
        hit(swX - 80f, y, swW + 80f, 26f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            cs.setGradient(!cs.isGradient());
            if (cs.isGradient()) {
                editSecond.add(cs);
                ownColour(cs);
            }
        });
        if (!cs.isGradient()) return;
        for (int i = 0; i < 2; i++) {
            boolean sec = i == 1, sel = second(cs) == sec;
            float bw = 76f, bx = x + i * (bw + 6f);
            g.rrectBorder(bx, y, bw, 26f, 8f, hov(bx, y, bw, 26f) ? Ui.FIELD_HOVER : Ui.FIELD, sel ? accent : Ui.BORDER, sel ? 1.5f : g.hair());
            g.disc(bx + 14f, cy, 5.5f, 0xFF000000 | (sec ? cs.getSecond() : cs.getRaw()));
            g.textMid(sec ? UiText.SECOND_COLOR : UiText.FIRST_COLOR, bx + 25f, cy, Weight.MEDIUM, 0.9f, sel ? Ui.TEXT : Ui.TEXT2);
            hit(bx, y, bw, 26f, (hx, hy, bt) -> {
                if (bt != LEFT) return;
                hexEdit = null;
                if (sec) editSecond.add(cs);
                else editSecond.remove(cs);
            });
        }
    }

    private void drawPickerBody(ColorSetting cs, Hsb st, boolean rb, float sbH, float x, float y, float w) {
        // saturation / brightness square
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            float x1 = x + w * i / steps, x2 = x + w * (i + 1) / steps;
            int top = ColorUtil.hsb(st.h, (i + 0.5f) / steps, 1f, 255);
            g.gradSpan(x1, x2, y, sbH, top, 0xFF000000);
        }
        if (rb) g.rect(x, y, w, sbH, Ui.fade(Ui.CARD, 0.7f));
        g.maskCorners(x, y, w, sbH, 8f, Ui.CARD);
        if (!rb) {
            float cx = x + st.s * w, cy = y + (1f - st.b) * sbH;
            g.disc(cx, cy, 6.5f, 0x66000000);
            g.disc(cx, cy, 5.5f, Ui.WHITE);
            g.disc(cx, cy, 4f, ColorUtil.hsb(st.h, st.s, st.b, 255));
        }
        hit(x, y, w, sbH, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            setSb(cs, hx, hy, x, y, w, sbH);
            drag = (dx, dy) -> setSb(cs, dx, dy, x, y, w, sbH);
        });

        // hue
        float hy1 = y + sbH + 10f;
        int hsteps = 72;
        for (int i = 0; i < hsteps; i++) {
            float x1 = x + w * i / hsteps, x2 = x + w * (i + 1) / hsteps;
            g.rectSpan(x1, x2, hy1, 12f, ColorUtil.hsb((i + 0.5f) / hsteps, 1f, 1f, 255));
        }
        if (rb) g.rect(x, hy1, w, 12f, Ui.fade(Ui.CARD, 0.7f));
        g.maskCorners(x, hy1, w, 12f, 6f, Ui.CARD);
        if (!rb) drawMarker(x + 2.5f + st.h * (w - 5f), hy1);
        hit(x, hy1 - 3f, w, 18f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            setHue(cs, hx, x, w);
            drag = (dx, dy) -> setHue(cs, dx, x, w);
        });

        // alpha
        float ay = hy1 + 12f + 10f;
        g.rect(x, ay, w, 12f, 0xFF53555D);
        float cell = 6f;
        for (int j = 0; j * cell < w; j++) {
            float x1 = x + j * cell, x2 = Math.min(x + w, x1 + cell);
            if (j % 2 == 0) g.rectSpan(x1, x2, ay, cell, 0xFF777983);
            else g.rectSpan(x1, x2, ay + cell, cell, 0xFF777983);
        }
        int rgb = edited(cs);
        int asteps = 48;
        for (int i = 0; i < asteps; i++) {
            float x1 = x + w * i / asteps, x2 = x + w * (i + 1) / asteps;
            g.rectSpan(x1, x2, ay, 12f, ColorUtil.withAlpha(0xFF000000 | rgb, Math.round(255f * (i + 0.5f) / asteps)));
        }
        g.maskCorners(x, ay, w, 12f, 6f, Ui.CARD);
        drawMarker(x + 2.5f + (cs.getAlpha() / 255f) * (w - 5f), ay);
        hit(x, ay - 3f, w, 18f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            setAlphaFromMouse(cs, hx, x, w);
            drag = (dx, dy) -> setAlphaFromMouse(cs, dx, x, w);
        });

        // hex readout + rainbow
        float fy = ay + 12f + 10f;
        float fcy = fy + 11f;
        boolean typing = hexEdit == cs;
        String hex = typing ? "#" + hexText : String.format(Locale.ROOT, "#%06X", rgb);
        float hexW = 66f;
        g.rrectBorder(x, fy, hexW, 22f, 7f, Ui.FIELD_DEEP, typing ? accent : hov(x, fy, hexW, 22f) ? Ui.BORDER_STRONG : Ui.BORDER, typing ? 1.5f : g.hair());
        g.textMid(hex, x + 8f, fcy, Weight.MEDIUM, 0.9f, Ui.TEXT);
        if (typing && caretOn()) g.rect(x + 9f + g.textWidth(hex, Weight.MEDIUM, 0.9f), fcy - 5f, 1.2f, 10f, Ui.TEXT);
        hit(x, fy, hexW, 22f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            hexEdit = cs;
            hexText = "";
        });
        g.textMid(Math.round(cs.getAlpha() * 100f / 255f) + "%", x + hexW + 8f, fcy, Weight.MEDIUM, 0.9f, Ui.TEXT2);
        float swW = 32f, swH = 18f;
        float swX = x + w - swW;
        float on = anim(cs, A_RAINBOW, rb ? 1f : 0f, 16f);
        boolean hv = hov(swX - 80f, fy, swW + 80f, 22f);
        drawSwitch(swX, fcy - swH / 2f, swW, swH, on, hv);
        g.textRight(UiText.RAINBOW, swX - 10f, fcy, Weight.MEDIUM, 0.95f, Ui.TEXT);
        hit(swX - 90f, fy, swW + 90f, 22f, (hx, hy, bt) -> {
            if (bt != LEFT) return;
            cs.setRainbow(!cs.isRainbow());
            if (cs.isRainbow()) ownColour(cs);
        });
    }

    private void drawMarker(float cx, float y) {
        g.rrect(cx - 3.6f, y - 2.6f, 7.2f, 17.2f, 3.6f, 0x88000000);
        g.rrect(cx - 2.4f, y - 1.4f, 4.8f, 14.8f, 2.4f, Ui.WHITE);
    }

    private void setSb(ColorSetting cs, double mouseX, double mouseY, float x, float y, float w, float h) {
        Hsb st = hsb(cs);
        st.s = (float) Math.max(0.0, Math.min(1.0, (mouseX - x) / w));
        st.b = 1f - (float) Math.max(0.0, Math.min(1.0, (mouseY - y) / h));
        pick(cs, Color.HSBtoRGB(st.h, st.s, st.b));
        st.rgb = edited(cs);
    }

    private void setHue(ColorSetting cs, double mouseX, float x, float w) {
        Hsb st = hsb(cs);
        st.h = (float) Math.max(0.0, Math.min(0.999, (mouseX - (x + 2.5)) / Math.max(1.0, w - 5.0)));
        pick(cs, Color.HSBtoRGB(st.h, st.s, st.b));
        st.rgb = edited(cs);
    }

    private void setAlphaFromMouse(ColorSetting cs, double mouseX, float x, float w) {
        double t = Math.max(0.0, Math.min(1.0, (mouseX - (x + 2.5)) / Math.max(1.0, w - 5.0)));
        cs.setAlpha((int) Math.round(t * 255.0));
    }

    // ------------------------------------------------------------------ footer: key binding + reset

    private void drawFooter(Module m, float x, float y, float w, boolean oneRow) {
        float rowH = 34f;
        float btnH = 26f;
        boolean binding = bindingModule == m;
        String keyText = binding ? UiText.PRESS_KEY : KeyNames.name(m.getKey());
        float keyW = Math.max(72f, g.textWidth(keyText, Weight.MEDIUM, 0.95f) + 28f);
        String resetText = UiText.RESET;
        float resetW = g.textWidth(resetText, Weight.MEDIUM, 0.95f) + 30f;

        float keyRowY = y;
        float resetRowY = oneRow ? y : y + rowH;
        float keyX = x + w - keyW;
        float keyBtnY = keyRowY + (rowH - btnH) / 2f;

        // key button
        boolean hvKey = hov(keyX, keyBtnY, keyW, btnH);
        g.rrectBorder(keyX, keyBtnY, keyW, btnH, 8f, hvKey ? Ui.FIELD_HOVER : Ui.FIELD,
                binding ? accent : Ui.BORDER, binding ? 1.5f : g.hair());
        float kw = g.textWidth(keyText, Weight.MEDIUM, 0.95f);
        g.textMid(keyText, keyX + (keyW - kw) / 2f, keyBtnY + btnH / 2f, Weight.MEDIUM, 0.95f, Ui.TEXT);
        hit(keyX, keyBtnY, keyW, btnH, (hx, hy, bt) -> {
            if (bt == LEFT) bindingModule = binding ? null : m;
            else if (bt == RIGHT) m.setKey(-1);
        });

        float labelRight = keyX - 12f;
        if (m.getKey() >= 0 && !binding) {
            float cb = btnH;
            float cx = keyX - 6f - cb;
            boolean hc = hov(cx, keyBtnY, cb, cb);
            if (hc) g.rrect(cx, keyBtnY, cb, cb, 8f, Ui.FIELD);
            g.icon(Icon.CLOSE, cx + cb / 2f, keyBtnY + cb / 2f, 11f, hc ? Ui.TEXT : Ui.TEXT2);
            hit(cx, keyBtnY, cb, cb, (hx, hy, bt) -> {
                if (bt == LEFT) m.setKey(-1);
            });
            labelRight = cx - 8f;
        }
        float labelLeft = oneRow ? x + resetW + 16f : x;
        float lw = labelRight - labelLeft;
        String label = g.fit(UiText.KEYBIND, Weight.MEDIUM, 1f, lw);
        g.textMid(label, oneRow ? labelRight - g.textWidth(label, Weight.MEDIUM, 1f) : labelLeft,
                keyBtnY + btnH / 2f, Weight.MEDIUM, 1f, Ui.TEXT);

        // reset button
        float rx = oneRow ? x : x + w - resetW;
        float ry = resetRowY + (rowH - btnH) / 2f;
        boolean hvReset = hov(rx, ry, resetW, btnH);
        g.rrectBorder(rx, ry, resetW, btnH, 8f, hvReset ? Ui.FIELD_HOVER : Ui.FIELD, Ui.BORDER, g.hair());
        float rw = g.textWidth(resetText, Weight.MEDIUM, 0.95f);
        g.textMid(resetText, rx + (resetW - rw) / 2f, ry + btnH / 2f, Weight.MEDIUM, 0.95f, Ui.TEXT);
        hit(rx, ry, resetW, btnH, (hx, hy, bt) -> {
            if (bt == LEFT) resetModule(m);
        });
    }

    void resetModule(Module m) {
        for (Setting<?> s : m.getSettings()) resetSetting(m, s);
    }

    @SuppressWarnings("unchecked")
    private static void resetSetting(Module m, Setting<?> s) {
        if (s instanceof ColorSetting cs) cs.reset();
        else ((Setting<Object>) s).set(s.getDefault());
    }

    // ------------------------------------------------------------------ dropdown popup (drawn last, on top)

    private void drawPopup() {
        if (popup == null) return;
        if (!popupSeen) {
            popup = null;
            return;
        }
        ModeSetting ms = popup;
        List<String> modes = ms.getModes();
        float itemH = compact ? 25f : 28f;
        float widest = 0f;
        for (String mode : modes) widest = Math.max(widest, g.textWidth(Pl.t(mode), Weight.MEDIUM, 0.95f));
        int cols = modes.size() > 8 ? 2 : 1, perCol = (modes.size() + cols - 1) / cols;
        float colW = Math.max(popupW / cols, widest + 40f), w = colW * cols;
        float h = perCol * itemH + 8f;
        float x = Math.max(6f, Math.min(this.width - w - 6f, popupX + popupW - w));
        float y = popupY + popupH + 4f;
        if (y + h > this.height - 6f) y = popupY - h - 4f;
        y = Math.max(6f, y);

        g.rrectBorder(x, y, w, h, 10f, Ui.POPUP, Ui.BORDER_STRONG, g.hair());
        addHit(x, y, w, h, true, (hx, hy, bt) -> { });
        for (int i = 0; i < modes.size(); i++) {
            String mode = modes.get(i);
            float iy = y + 4f + i % perCol * itemH, ix = x + i / perCol * colW;
            boolean sel = ms.is(mode);
            boolean hv = mx >= ix + 4f && mx < ix + colW - 4f && my >= iy && my < iy + itemH;
            if (hv) g.rrect(ix + 4f, iy, colW - 8f, itemH, 7f, Ui.FIELD_HOVER);
            if (sel) g.rrect(ix + 9f, iy + itemH / 2f - 6f, 2.5f, 12f, 1.25f, accent);
            g.textMid(g.fit(Pl.t(mode), Weight.MEDIUM, 0.95f, colW - 32f), ix + 20f, iy + itemH / 2f,
                    Weight.MEDIUM, 0.95f, sel || hv ? Ui.TEXT : Ui.TEXT2);
            addHit(ix + 4f, iy, colW - 8f, itemH, true, (hx, hy, bt) -> {
                if (bt != LEFT) return;
                setMode(ms, mode);
                popup = null;
            });
        }
    }

    // ------------------------------------------------------------------ hit testing + animation helpers

    record AnimKey(Object o, int slot) {}

    private record Hit(float x1, float y1, float x2, float y2, boolean overlay, Press press) {}

    @FunctionalInterface
    interface Press {
        void on(double mouseX, double mouseY, int button);
    }

    @FunctionalInterface
    interface Drag {
        void to(double mouseX, double mouseY);
    }

    float anim(Object o, int slot, float target, float speed) {
        AnimKey k = new AnimKey(o, slot);
        Float cur = anims.get(k);
        float v = cur == null ? target : Ui.approach(cur, target, speed, dt);
        anims.put(k, v);
        return v;
    }

    /** Mouse over the rectangle, inside the current clip, and not blocked by the open dropdown. */
    boolean hov(float x, float y, float w, float h) {
        if (popup != null || closing || modal && !inside) return false;
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false;
        int[] c = g.clip();
        return c == null || (mx >= c[0] && mx < c[2] && my >= c[1] && my < c[3]);
    }

    void hit(float x, float y, float w, float h, Press press) {
        addHit(x, y, w, h, inside, press);
    }

    void addHit(float x, float y, float w, float h, boolean overlay, Press press) {
        float x1 = x, y1 = y, x2 = x + w, y2 = y + h;
        if (!overlay) {
            int[] c = g.clip();
            if (c != null) {
                x1 = Math.max(x1, c[0]);
                y1 = Math.max(y1, c[1]);
                x2 = Math.min(x2, c[2]);
                y2 = Math.min(y2, c[3]);
            }
        }
        if (x2 <= x1 || y2 <= y1) return;
        hits.add(new Hit(x1, y1, x2, y2, overlay, press));
    }

    private Hit topHit(double x, double y, boolean overlayOnly) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (overlayOnly && !h.overlay) continue;
            if (x >= h.x1 && x < h.x2 && y >= h.y1 && y < h.y2) return h;
        }
        return null;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        double x = click.x(), y = click.y();
        int button = click.button();
        if (bindingModule != null) {
            bindingModule = null;
            return true;
        }
        if (popup != null) {
            Hit h = topHit(x, y, true);
            if (h != null) h.press.on(x, y, button);
            else popup = null;
            return true;
        }
        if (modal) {
            Hit h = topHit(x, y, true);
            if (h != null) h.press.on(x, y, button);
            else modal = false;
            return true;
        }
        searchFocused = false;
        hexEdit = null;
        Hit h = topHit(x, y, false);
        if (h != null) h.press.on(x, y, button);
        else if (staged() && (duo != null || x < px || x >= px + pw)) {
            if (doubled) Preview.straighten();
            else {
                double[] was = {x, y};
                drag = (nx, ny) -> { Preview.turn(nx - was[0], ny - was[1]); was[0] = nx; was[1] = ny; };
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        drag = null;
        dragNumber = null;
        if (duo != null) duo.settle();
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (drag != null) drag.to(click.x(), click.y());
        return true;
    }

    /** For the showcase: opens the window with the sets. */
    public void setsForTest() { if (duo != null) duo.openSets(); }

    /** For the showcase: opens the list of this setting; then tells where it is and how far everything behind it has been scrolled. */
    public double[] listForTest(Module m, String setting) {
        for (Setting<?> s : m.getSettings()) if (setting != null && s instanceof ModeSetting ms && s.getName().equals(setting)) popup = ms;
        Column col = columns.get(m.getCategory());
        return new double[]{popupX, popupY, popupH, duo != null ? duo.scrolled() : split && col != null ? col.target : scrollTarget, popup == null ? 0 : 1};
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (closing) return true;
        if (popup != null) { // an open list may stick out of its column: the wheel still moves what is behind it
            mouseX = popupX + popupW / 2;
            mouseY = popupY + popupH / 2;
        }
        if (duo != null) {
            if (!modal && !duo.wheel(mouseX, mouseY, verticalAmount) && staged()) Preview.zoom(verticalAmount);
            return true;
        }
        if (split) for (Category c : Category.values()) {
            Column col = columns.get(c);
            if (col == null || mouseX < col.x || mouseX >= col.x + col.w || mouseY < col.y || mouseY >= col.y + col.h) continue;
            popup = null;
            reveal = null;
            revealColor = null;
            col.target = Math.max(0f, Math.min(col.max, col.target - (float) verticalAmount * 34f));
            return true;
        }
        if (mouseX >= viewX && mouseX < viewX + viewW && mouseY >= viewY && mouseY < viewY + viewH) {
            popup = null;
            reveal = null;
            revealColor = null;
            scrollTarget = Math.max(0f, Math.min(maxScroll, scrollTarget - (float) verticalAmount * 40f));
        } else if (staged() && (mouseX < px || mouseX >= px + pw)) Preview.zoom(verticalAmount);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        TwoPanels two = duo;
        if (two != null && !closing && bindingModule == null && hexEdit == null && two.key(input)) return true;
        boolean done = pressed(input);
        if (two != null) two.settle();
        return done;
    }

    private boolean pressed(KeyInput input) {
        int key = input.key();
        if (bindingModule != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) bindingModule.setKey(-1);
            else if (key != GLFW.GLFW_KEY_ESCAPE) bindingModule.setKey(key);
            bindingModule = null;
            return true;
        }
        if (hexEdit != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) hexEdit = null;
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !hexText.isEmpty()) hexText = hexText.substring(0, hexText.length() - 1);
            else if (input.isPaste()) {
                String clip = MinecraftClient.getInstance().keyboard.getClipboard();
                hexText = "";
                if (clip != null) typeHex(clip);
            }
            return true;
        }
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                if (!query.isEmpty()) query = "";
                else searchFocused = false;
                scrollTarget = 0f;
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocused = false;
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
                scrollTarget = 0f;
            } else if (input.isPaste()) {
                String clip = MinecraftClient.getInstance().keyboard.getClipboard();
                if (clip != null) {
                    String joined = query + clip.replaceAll("\\p{Cntrl}", "");
                    query = joined.substring(0, Math.min(30, joined.length()));
                    scrollTarget = 0f;
                }
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_F && input.hasCtrl()) {
            searchFocused = true;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (popup != null) popup = null;
            else close();
            return true;
        }
        return super.keyPressed(input);
    }

    void hexOff() { hexEdit = null; }

    /** Adds hex digits; the colour applies as soon as all six are there. */
    private void typeHex(String text) {
        for (char ch : text.toCharArray()) {
            if (Character.digit(ch, 16) < 0 || hexText.length() >= 6) continue;
            hexText += Character.toUpperCase(ch);
        }
        if (hexText.length() < 6) return;
        pick(hexEdit, Integer.parseInt(hexText, 16));
        hexEdit = null;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (closing || bindingModule != null) return true;
        if (!input.isValidChar()) return true;
        if (hexEdit != null) {
            typeHex(input.asString());
            if (duo != null) duo.settle();
            return true;
        }
        if (searchFocused) {
            if (query.length() < 30) {
                query += input.asString();
                scrollTarget = 0f;
            }
            return true;
        }
        if (input.codepoint() == '/') {
            searchFocused = true;
        }
        return true;
    }

    void loadPreset(int slot, java.util.function.Consumer<Boolean> done) {
        Presets.Pending preset = Presets.prepare(slot);
        if (preset == null) { done.accept(false); return; }
        if (!preset.music() && !preset.skins()) { done.accept(preset.apply(false)); return; }
        String message = "";
        if (preset.music()) message += Lang.t("Efekty muzyczne odczytują informacje o odtwarzanym utworze. ",
                "Music effects read information about the current track. ");
        if (preset.lyrics()) message += Lang.t("Wyszukiwanie tekstu przesyła tytuł i wykonawcę do YouTube Music i LRCLIB. ",
                "Looking up lyrics sends the title and artist to YouTube Music and LRCLIB. ");
        if (preset.skins()) message += Lang.t("Skórki online wysyłają nicki graczy do Ely.by.",
                "Online skins send player names to Ely.by.");
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.setScreen(new ConfirmScreen(allow -> {
            mc.setScreen(this);
            done.accept(preset.apply(allow));
            History.settle(Lang.t("Zestaw", "Preset"));
        }, Text.literal(Lang.t("Włączyć też te funkcje?", "Enable these features too?")), Text.literal(message.strip()),
                Text.literal(Lang.t("Włącz i wczytaj", "Enable and load")), Text.literal(Lang.t("Wczytaj bez nich", "Load without them"))));
    }

    @Override
    public void close() {
        if (!closing) {
            closing = true;
            closeTimeMs = System.currentTimeMillis();
            popup = null;
            bindingModule = null;
        }
    }

    @Override
    public void removed() {
        rememberPage();
        if (duo != null) duo.leave();
        ConfigManager.save();
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ layout persistence

    public static JsonObject saveLayout() {
        JsonObject o = new JsonObject();
        o.addProperty("category", savedCategory.name());
        Module open = savedExpanded.get(savedCategory);
        if (open != null) o.addProperty("effect", open.getName());
        TwoPanels.save(o);
        return o;
    }

    /** Tolerant of old configs (window position, display names, unknown values). */
    public static void loadLayout(JsonObject o) {
        if (o == null) return;
        try {
            TwoPanels.load(o);
            JsonElement e = o.get("category");
            if (e == null || !e.isJsonPrimitive()) return;
            String s = e.getAsString();
            for (Category c : Category.values()) {
                if (c.name().equalsIgnoreCase(s) || UiText.fold(c.displayName()).equals(UiText.fold(s))) {
                    savedCategory = c;
                    Module m = o.has("effect") ? ModuleManager.getByName(o.get("effect").getAsString()) : null;
                    if (m != null && m.getCategory() == c) savedExpanded.put(c, m);
                    return;
                }
            }
        } catch (RuntimeException ignored) {
            // keep the default page
        }
    }
}
