package pl.krs.visuals.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.config.History;
import pl.krs.visuals.config.Presets;
import pl.krs.visuals.config.ReadySets;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.gui.SettingsScreen.Cell;
import pl.krs.visuals.hud.HudWidget;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.module.ModuleManager;
import pl.krs.visuals.preview.Preview;
import pl.krs.visuals.screen.SlotLock;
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
import pl.krs.visuals.util.KeyNames;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Pl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The usual arrangement of the panel: all effects in groups on the left, the figure or the player's own game in the middle, the settings
 * of the chosen effect on the right. The most important settings come first, the rest waits behind one row; everything can be undone.
 * Settings themselves are drawn by {@link SettingsScreen}. In a window too narrow for two panels the list and the settings take turns.
 */
final class TwoPanels {
    private static final float ROW = 20f, HEAD = 22f, EDGE = 8f, R = 11f, PAD = 10f;
    private static final int A_OPEN = SettingsScreen.A_EXPAND, A_ON = SettingsScreen.A_TOGGLE, A_HOVER = SettingsScreen.A_HOVER, A_MOVE = SettingsScreen.A_NAV;
    private static final int GLASS = 0xCF17181C, EDGE_LIGHT = 0x30FFFFFF, EDGE_DARK = 0x14FFFFFF;

    // where the player left the panel, kept in the config
    private static String last = "Wings";
    private static final Set<String> open = new HashSet<>(Set.of("figure"));
    private static boolean only, hidden;

    /** Every test starts with the whole list, whatever the one before it left. */
    static void wholeList() { only = hidden = false; }


    private static final class Area { float x, y, w, h, scroll, target, max; }
    private record Item(float h, Draw draw) {}
    @FunctionalInterface private interface Draw { void at(float x, float y, float w); }

    private final SettingsScreen s;
    private Gfx g;
    private final Area list = new Area(), body = new Area();
    /** The effect whose settings were drawn last; when another one comes, the list goes to it. */
    private Module shown;
    private boolean more, details, seek;
    private String auto;
    /** While only the effects that are on are listed, one that has just been switched off stays until the list is opened again. */
    private final Set<Module> kept = new HashSet<>();
    private final List<Module> rows = new ArrayList<>();
    private float rowY;
    private float sideW, bodyW, sideX, bodyX, top, high;
    private boolean narrow;
    /** The setting that lights up for a moment, and the one that has to be scrolled into view. */
    private Setting<?> flash, wanted;
    private long flashAt;
    private final Map<Setting<?>, float[]> places = new IdentityHashMap<>();
    private String said;
    private long saidAt;
    private int confirm;
    private String label;
    private Perspective before;

    TwoPanels(SettingsScreen s) {
        this.s = s;
        keep();
    }

    static Module last() {
        Module m = ModuleManager.getByName(last);
        return m != null ? m : ModuleManager.getModules().getFirst();
    }

    // ------------------------------------------------------------------ kept in the config

    static void save(JsonObject o) {
        o.addProperty("panel", 2);
        o.addProperty("chosen", last);
        o.addProperty("only", only);
        o.addProperty("hidden", hidden);
        JsonArray a = new JsonArray();
        open.stream().sorted().forEach(a::add);
        o.add("open", a);
    }

    static void load(JsonObject o) {
        if (!o.has("panel")) { // from before the two panels
            Theme.newLayout();
            return;
        }
        if (o.has("chosen")) last = o.get("chosen").getAsString();
        only = o.has("only") && o.get("only").getAsBoolean();
        hidden = o.has("hidden") && o.get("hidden").getAsBoolean();
        if (o.has("open")) {
            open.clear();
            for (JsonElement e : o.getAsJsonArray("open")) open.add(e.getAsString());
        }
    }

    // ------------------------------------------------------------------ frame

    boolean hasMiddle() { return s.width >= 420; }
    /** The free place between the panels. */
    float left() { return Math.max(0f, sideX + sideW) + EDGE; }
    float right() { return bodyX - EDGE; }
    /** Height at which the hints under the figure are written. */
    float low() { return s.height - 24f; }

    void draw(float a) {
        g = s.g;
        if (s.expanded == null) s.expanded = last();
        Module m = s.expanded;
        if (m != shown) {
            shown = m;
            last = m.getName();
            // a group opened only to show this effect closes again when the player goes elsewhere
            String key = PanelPlan.of(last).key();
            if (!key.equals(auto)) {
                if (auto != null) open.remove(auto);
                auto = open.add(key) ? key : null;
            }
            more = false;
            body.scroll = body.target = 0f;
            seek = true;
        }
        if (flash != null && System.currentTimeMillis() - flashAt > 1600) flash = null;
        if (wanted != null) {
            List<Setting<?>> all = visible(m);
            if (!all.contains(wanted)) wanted = null;
            else if (!colour(wanted) && !main(m, all).contains(wanted)) more = true;
        }
        camera(m);

        narrow = !hasMiddle();
        float w = s.width, away = (1f - a) * 26f;
        top = EDGE;
        high = s.height - 2 * EDGE;
        if (narrow) {
            high -= 38f;
            sideW = bodyW = w - 2 * EDGE;
            sideX = bodyX = EDGE;
            if (details) drawBody(m); else drawList();
        } else {
            sideW = (float) Math.floor(Math.clamp(w * 0.24f, 130f, 190f));
            bodyW = (float) Math.floor(Math.clamp(w * 0.29f, 168f, 250f));
            sideX = EDGE - away - (sideW + EDGE + 2f) * s.anim("side", A_MOVE, hidden ? 1f : 0f, 16f);
            bodyX = w - EDGE - bodyW + away;
            if (sideX + sideW > 0.5f) drawList();
            drawBody(m);
        }
        bar();
    }

    /** What lies over the figure: a short note about what has just happened, and the window with the sets. */
    void drawOver() {
        if (said != null && !s.modal) {
            float t = (System.currentTimeMillis() - saidAt) / 1000f, a = Math.min(Ui.clamp01(t / 0.15f), Ui.clamp01((2.6f - t) / 0.4f));
            if (t > 2.6f) said = null;
            else {
                float x = narrow ? 0f : left(), w = narrow ? s.width : right() - x, base = g.alpha();
                String text = g.fit(said, Weight.MEDIUM, 0.9f, Math.max(60f, w - 20f));
                float tw = g.textWidth(text, Weight.MEDIUM, 0.9f), cx = x + w / 2f, cy = narrow ? s.height - 56f : 56f;
                g.setAlpha(base * a);
                g.rrect(cx - tw / 2f - 9f, cy - 9f, tw + 18f, 18f, 9f, 0xD8202127);
                g.textMid(text, cx - tw / 2f, cy, Weight.MEDIUM, 0.9f, Ui.TEXT);
                g.setAlpha(base);
            }
        }
        if (s.modal) sheet();
    }

    private void glass(float x, float y, float w, float h, float r) {
        if (Theme.guiBlur()) {
            g.glass(x, y, w, h, r);
            g.rrect(x, y, w, h, r, GLASS);
        } else g.rrect(x, y, w, h, r, Ui.WIN);
        g.outline(x, y, w, h, r, g.hair(), EDGE_LIGHT, EDGE_DARK);
        s.hit(x, y, w, h, (mx, my, b) -> { }); // the figure behind it does not turn
    }

    private void say(String text) {
        said = text;
        saidAt = System.currentTimeMillis();
    }

    /** In the player's own game the effects worn on the body are seen from behind; the view comes back when the panel closes. */
    private void camera(Module m) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        boolean behind = !Theme.preview() && !s.closing && !PanelPlan.FROM_THE_EYES.contains(m.getName());
        if (!behind) leave();
        else if (before == null && mc.options.getPerspective().isFirstPerson()) {
            before = Perspective.FIRST_PERSON;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
    }

    void leave() {
        if (before != null) MinecraftClient.getInstance().options.setPerspective(before);
        before = null;
    }

    // ------------------------------------------------------------------ choosing, undoing

    private void select(Module m) {
        s.expanded = m;
        details = true;
        s.popup = null;
        s.hexOff();
        seek = true;
    }

    /** Goes to one setting and lights it up. */
    private void show(Module m, Setting<?> set) {
        select(m);
        flash = wanted = set;
        flashAt = System.currentTimeMillis();
    }

    private void toggle(Module m) {
        if (!(m instanceof Theme)) m.toggle();
    }

    /** After every click and key: what it has changed can be undone. */
    void settle() {
        History.settle(label);
        label = null;
    }

    private static String name(History.Step st) {
        if (st.label() != null) return st.label();
        History.Change c = first(st);
        Module m = ModuleManager.getByName(c.module());
        if (m == null) return "";
        return c.setting() ? Pl.t(c.name()) : c.name().equals("key") ? UiText.KEYBIND : m.getTitle();
    }

    /** The change that is worth showing: the setting itself rather than the "Use theme" it has switched off. */
    private static History.Change first(History.Step st) {
        for (History.Change c : st.changes()) if (c.setting() && !c.name().equals("Use theme")) return c;
        return st.changes().getFirst();
    }

    private void undo(boolean back) {
        s.popup = null;
        History.Step st = back ? History.undo() : History.redo();
        if (st == null) return;
        say((back ? Lang.t("Cofnięto: ", "Undone: ") : Lang.t("Ponowiono: ", "Redone: ")) + name(st));
        long modules = st.changes().stream().map(History.Change::module).distinct().count();
        History.Change c = first(st);
        Module m = ModuleManager.getByName(c.module());
        if (modules > 1 || m == null) {
            keep();
            return;
        }
        Setting<?> set = null;
        for (Setting<?> x : m.getSettings()) if (c.setting() && x.getName().equals(c.name())) set = x;
        show(m, set);
    }

    // ------------------------------------------------------------------ bar in the middle

    private void bar() {
        float free = narrow ? s.width - 2 * EDGE : right() - left(), b = free < 114f ? 20f : 24f, gap = free < 114f ? 1f : 2f, word = g.textWidth(UiText.PRESETS, Weight.MEDIUM, 0.95f) + 30f;
        // two ways of watching the effects; an effect of the whole world is always seen in the game
        boolean world = MinecraftClient.getInstance().world != null, island = Preview.fits(s.expanded), own = world && (!Theme.preview() || !island);
        String[] names = {Lang.t("Wyspa", "Island"), Lang.t("Moja gra", "My game")};
        float w1 = g.textWidth(names[0], Weight.MEDIUM, 0.95f) + 18f, w2 = g.textWidth(names[1], Weight.MEDIUM, 0.95f) + 18f;
        boolean list = !narrow && hidden, words = word + 3 * (b + gap) + 8f <= free, both = !narrow && word + 2 * (b + gap) + 8f + 6f + w1 + w2 + 6f <= free - (list ? 80f : 0f);
        float sets = words ? word : b, w = 2 * (b + gap) + sets + (both || narrow ? 0 : b + gap) + 8f, all = w + (both ? 6f + w1 + w2 + 6f : 0f);
        float x = narrow ? EDGE : Math.round(left() + (free - all) / 2f), y = narrow ? s.height - EDGE - 32f : top;
        if (list) {
            glass(EDGE, top, b + 8f, 32f, 10f);
            icon("list", Icon.SIDEBAR, Lang.t("Pokaż listę", "Show the list"), true, EDGE + 4f, top + 16f - b / 2f, b, () -> hidden = false);
            x = Math.max(x, EDGE + b + 14f);
        }
        glass(x, y, w, 32f, 10f);
        float vx = x + w + 6f;
        x += 4f;
        y += 16f - b / 2f;
        History.Step u = History.undoable(), r = History.redoable();
        icon("undo", Icon.UNDO, Lang.t("Cofnij", "Undo") + (u == null ? "" : ": " + name(u)), u != null, x, y, b, () -> undo(true));
        x += b + gap;
        icon("redo", Icon.REDO, Lang.t("Ponów", "Redo") + (r == null ? "" : ": " + name(r)), r != null, x, y, b, () -> undo(false));
        x += b + gap;
        if (!words) icon("sets", Icon.LAYERS, UiText.PRESETS, true, x, y, b, this::openSets);
        else {
            boolean hv = s.hov(x, y, sets, b);
            if (hv) g.rrect(x, y, sets, b, 7f, 0x1EFFFFFF);
            g.icon(Icon.LAYERS, x + 12f, y + b / 2f, 12f, hv ? Ui.TEXT : Ui.TEXT2);
            g.textMid(UiText.PRESETS, x + 22f, y + b / 2f, Weight.MEDIUM, 0.95f, Ui.TEXT);
            s.hit(x, y, sets, b, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) openSets(); });
        }
        x += sets + gap;
        if (narrow) return;
        String no = !world ? Lang.t("Dostępne po wejściu do świata", "Available once you are in a world") : Lang.t("Ten efekt widać tylko w Twojej grze", "This effect shows only in your game");
        if (!both) {
            icon("view", Icon.EYE, !world || !island ? no : own ? Lang.t("Pokaż na wyspie", "Show on the island") : Lang.t("Pokaż w mojej grze", "Show in my game"), world && island, x, y, b, Theme::togglePreview);
            return;
        }
        float at = s.anim("view", A_MOVE, own ? 1f : 0f, 18f), sx = vx + 3f;
        glass(vx, top, w1 + w2 + 6f, 32f, 10f);
        g.rrect(sx + w1 * at, top + 4f, Ui.lerp(w1, w2, at), 24f, 7f, 0x38FFFFFF);
        for (int i = 0; i < 2; i++) {
            float bx = i == 0 ? sx : sx + w1, bw = i == 0 ? w1 : w2;
            boolean can = i == 0 ? island : world, sel = (i == 1) == own, hv = s.hov(bx, top, bw, 32f);
            g.textMid(names[i], bx + 9f, top + 16f, Weight.MEDIUM, 0.95f, !can ? Ui.fade(Ui.TEXT3, 0.7f) : sel || hv ? Ui.TEXT : Ui.TEXT2);
            if (hv && !can) tip(no, bx + bw / 2f, top + 16f);
            s.hit(bx, top, bw, 32f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT && can && !sel) Theme.togglePreview(); });
        }
    }

    private void tip(String text, float x, float y) {
        s.tip = text;
        s.tipX = x;
        s.tipY = y;
    }

    private void icon(Object key, Icon icon, String name, boolean can, float x, float y, float b, Runnable action) {
        boolean hv = s.hov(x, y, b, b);
        float k = s.anim(key, A_HOVER, hv && can ? 1f : 0f, 20f);
        if (k > 0.01f) g.rrect(x, y, b, b, 7f, Ui.fade(0x1EFFFFFF, k));
        g.icon(icon, x + b / 2f, y + b / 2f, 13f, can ? Ui.mix(Ui.TEXT2, Ui.TEXT, k) : Ui.fade(Ui.TEXT3, 0.55f));
        if (hv) tip(name, x + b / 2f, y + b / 2f);
        s.hit(x, y, b, b, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT && can) action.run(); });
    }

    // ------------------------------------------------------------------ list of effects

    private void keep() {
        kept.clear();
        for (Module m : ModuleManager.getModules()) if (m.isEnabled() && !(m instanceof Theme)) kept.add(m);
    }

    private static List<Module> modules(PanelPlan.Group group) {
        List<Module> out = new ArrayList<>();
        for (String n : group.effects()) {
            Module m = ModuleManager.getByName(n);
            if (m != null) out.add(m);
        }
        if (group == PanelPlan.GROUPS.getLast()) for (Module m : ModuleManager.getModules()) if (PanelPlan.of(m.getName()) == group && !group.effects().contains(m.getName())) out.add(m);
        return out;
    }

    private void drawList() {
        float x = sideX, w = sideW, in = 7f, b = narrow ? 0f : 24f;
        glass(x, top, w, high, R);
        s.drawSearch(x + in, top + in, w - 2 * in - (narrow ? 0f : b + 4f), 24f);
        if (!narrow) icon("hide", Icon.SIDEBAR, Lang.t("Schowaj listę", "Hide the list"), true, x + w - in - b, top + in, b, () -> hidden = true);
        float y = top + in + 24f + 6f;
        boolean searching = !s.query.isBlank();
        if (!searching) {
            if (Updater.waits()) {
                update(x + in, y, w - 2 * in);
                y += 30f + 6f;
            }
            segments(x + in, y, w - 2 * in);
            y += 22f + 5f;
        }
        area(list, x + 1f, y, w - 2f, top + high - 5f - y);
        rows.clear();
        g.pushClip(list.x, list.y, list.w, list.h);
        float from = list.y - list.scroll, end = searching ? results(x + in, from, w - 2 * in) : groups(x + in, from, w - 2 * in);
        g.popClip();
        finish(list, end - from);
    }

    /** A new version waits: the same words as on the card of the start screen, which not everybody has on. */
    private void update(float x, float y, float w) {
        float k = s.anim("update", A_HOVER, s.hov(x, y, w, 30f) ? 1f : 0f, 18f);
        g.rrect(x, y, w, 30f, 8f, Ui.fade(Ui.accent(), 0.28f + 0.16f * k));
        g.icon(Icon.REFRESH, x + 14f, y + 15f, 12f, Ui.TEXT);
        g.textMid(g.fit(UpdateScreen.title(), Weight.SEMIBOLD, 0.95f, w - 34f), x + 27f, y + 10f, Weight.SEMIBOLD, 0.95f, Ui.TEXT);
        g.textMid(g.fit(UpdateScreen.says(), Weight.MEDIUM, 0.8f, w - 34f), x + 27f, y + 21f, Weight.MEDIUM, 0.8f, Ui.TEXT2);
        s.hit(x, y, w, 30f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) SettingsScreen.openUpdate(); });
    }

    private void segments(float x, float y, float w) {
        g.rrect(x, y, w, 22f, 7f, 0x40000000);
        float half = w / 2f, at = s.anim("only", A_MOVE, only ? 1f : 0f, 18f);
        g.rrect(x + 2f + (half - 2f) * at, y + 2f, half - 2f, 18f, 5.5f, 0x38FFFFFF);
        String[] names = {Lang.t("Wszystkie", "All"), Lang.t("Włączone", "On")};
        for (int i = 0; i < 2; i++) {
            float bx = x + i * half;
            boolean value = i == 1, sel = value == only;
            String n = g.fit(names[i], Weight.MEDIUM, 0.92f, half - 6f);
            g.textMid(n, bx + (half - g.textWidth(n, Weight.MEDIUM, 0.92f)) / 2f, y + 11f, Weight.MEDIUM, 0.92f, sel || s.hov(bx, y, half, 22f) ? Ui.TEXT : Ui.TEXT2);
            s.hit(bx, y, half, 22f, (hx, hy, bt) -> {
                if (bt != SettingsScreen.LEFT) return;
                only = value;
                keep();
                list.target = 0f;
            });
        }
    }

    private float groups(float x, float y, float w) {
        if (s.searchFocused) y = suggestions(x, y, w);
        boolean any = false;
        for (PanelPlan.Group group : PanelPlan.GROUPS) {
            List<Module> all = modules(group), mods = all;
            int on = 0;
            for (Module m : all) if (m.isEnabled() && !(m instanceof Theme)) on++;
            if (only) {
                mods = new ArrayList<>();
                for (Module m : all) if (!(m instanceof Theme) && (m.isEnabled() || kept.contains(m))) mods.add(m);
                if (mods.isEmpty()) continue;
            }
            any = true;
            float e = s.anim(group.key(), A_OPEN, only || open.contains(group.key()) ? 1f : 0f, 16f), cy = y + HEAD / 2f;
            if (!only) {
                if (s.hov(x, y, w, HEAD)) g.rrect(x, y + 1f, w, HEAD - 2f, 6f, 0x12FFFFFF);
                g.icon(Icon.CHEVRON_RIGHT, x + 7f, cy, 9f, Ui.fade(Ui.TEXT3, 1f - e));
                g.icon(Icon.CHEVRON_DOWN, x + 7f, cy, 9f, Ui.fade(Ui.TEXT3, e));
            }
            g.icon(group.icon(), x + (only ? 9f : 21f), cy, 12f, Ui.TEXT2);
            float tx = x + (only ? 20f : 32f);
            String count = on == 0 ? "" : on + Lang.t(" wł.", " on");
            g.textRight(count, x + w - 5f, cy, Weight.MEDIUM, 0.82f, Ui.TEXT3);
            g.textMid(g.fit(group.title(), Weight.SEMIBOLD, 1f, x + w - 10f - g.textWidth(count, Weight.MEDIUM, 0.82f) - tx), tx, cy, Weight.SEMIBOLD, 1f, Ui.TEXT);
            s.hit(x, y, w, HEAD, (hx, hy, bt) -> {
                if (bt != SettingsScreen.LEFT || only) return;
                if (group.key().equals(auto)) auto = null;
                if (!open.remove(group.key())) open.add(group.key());
            });
            y += HEAD;
            if (e > 0.002f) {
                List<Runnable> extra = only ? List.of() : actions(group, x, w);
                float full = (mods.size() + extra.size()) * ROW + 4f, seen = full * Ui.easeInOut(e);
                g.pushClip(list.x, y, list.w, seen);
                rowY = y - (full - seen) * 0.35f;
                for (Module m : mods) {
                    row(m, x, rowY, w, e > 0.97f);
                    rowY += ROW;
                }
                for (Runnable r : extra) r.run();
                g.popClip();
                y += seen;
            }
        }
        return any ? y : nothing(Lang.t("Nic nie jest włączone.", "Nothing is on."), x, y, w);
    }

    /** Pages that belong to a group but are not effects. */
    private List<Runnable> actions(PanelPlan.Group group, float x, float w) {
        return switch (group.key()) {
            case "music" -> List.of(() -> action(UiText.PLAYER, null, x, w, SettingsScreen::openPlayer));
            case "screen" -> List.of(() -> action(UiText.LAYOUT, null, x, w, SettingsScreen::openLayoutEditor));
            case "settings" -> List.of(() -> action(Lang.t("Statystyki FPS", "FPS statistics"), null, x, w, Bridges.METRICS::open),
                    () -> action(Lang.t("Aktualizacje", "Updates"), null, x, w, SettingsScreen::openUpdate),
                    () -> action(Lang.t("Język", "Language"), Lang.t("Polski", "English"), x, w, () -> Lang.choose(!Lang.polish())));
            default -> List.of();
        };
    }

    private void action(String name, String value, float x, float w, Runnable run) {
        float y = rowY, cy = y + ROW / 2f, right = x + w - 6f, tx = x + (w < 140f ? 20f : 32f);
        rowY += ROW;
        if (y + ROW < list.y || y > list.y + list.h) return;
        boolean hv = s.hov(x, y, w, ROW);
        if (hv) g.rrect(x, y, w, ROW, 6f, 0x16FFFFFF);
        if (value == null) g.icon(Icon.CHEVRON_RIGHT, right - 6f, cy, 9f, Ui.TEXT3);
        else g.textRight(value, right, cy, Weight.MEDIUM, 0.88f, Ui.TEXT2);
        g.textMid(g.fit(name, Weight.MEDIUM, 0.96f, right - 6f - (value == null ? 8f : g.textWidth(value, Weight.MEDIUM, 0.88f)) - tx), tx, cy, Weight.MEDIUM, 0.96f, hv ? Ui.TEXT : Ui.TEXT2);
        s.hit(x, y, w, ROW, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) run.run(); });
    }

    private void row(Module m, float x, float y, float w, boolean still) {
        rows.add(m);
        boolean sel = m == s.expanded && !narrow, always = m instanceof Theme;
        if (seek && still && m == s.expanded) {
            seek = false;
            float at = y - list.y + list.scroll;
            if (at < list.target + 4f) list.target = Math.max(0f, at - 26f);
            else if (at + ROW > list.target + list.h - 4f) list.target = at + ROW - list.h + 10f;
        }
        float pick = s.anim(m, A_MOVE, sel ? 1f : 0f, 20f), cy = y + ROW / 2f, tx = x + (only || w < 140f ? 20f : 32f);
        if (y + ROW < list.y || y > list.y + list.h) return;
        boolean hv = s.hov(x, y, w, ROW);
        if (pick > 0.01f) g.rrect(x, y, w, ROW, 6f, Ui.fade(s.accent, pick));
        else if (hv) g.rrect(x, y, w, ROW, 6f, 0x16FFFFFF);
        int ink = Ui.onAccent(s.accent);
        String name = g.fit(m.getTitle(), Weight.MEDIUM, 0.96f, x + w - (always ? 6f : 21f) - tx);
        if (hv && !name.equals(m.getTitle())) tip(m.getTitle(), x + w / 2f, Math.max(70f, y + 2f));
        g.textMid(name, tx, cy, Weight.MEDIUM, 0.96f, Ui.mix(hv || m.isEnabled() ? Ui.TEXT : Ui.TEXT2, ink, pick));
        s.hit(x, y, w, ROW, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) select(m); });
        if (!always) check(m, x + w - 12f, cy, pick, ink);
    }

    /** The round mark that switches an effect without opening it. */
    private void check(Module m, float cx, float cy, float pick, int ink) {
        boolean hv = s.hov(cx - 10f, cy - 10f, 20f, 20f);
        float on = s.anim(m, A_ON, m.isEnabled() ? 1f : 0f, 18f);
        if (on < 0.99f) {
            g.disc(cx, cy, 5.6f, Ui.mix(hv ? Ui.TEXT2 : Ui.TEXT3, ink, pick));
            g.disc(cx, cy, 4.7f, Ui.mix(0xFF24252B, s.accent, pick));
        }
        if (on > 0.01f) {
            g.disc(cx, cy, 6.2f * on, Ui.mix(s.accent, ink, pick));
            g.icon(Icon.CHECK, cx, cy, 8f, Ui.fade(Ui.mix(ink, s.accent, pick), on));
        }
        s.hit(cx - 10f, cy - 10f, 20f, 20f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) toggle(m); });
    }

    // ------------------------------------------------------------------ search

    private float suggestions(float x, float y, float w) {
        g.textMid(Lang.t("Podpowiedzi", "Suggestions"), x + 4f, y + 8f, Weight.MEDIUM, 0.82f, Ui.TEXT3);
        y += 17f;
        float cx = x;
        for (String word : new String[]{Lang.t("skrzydła", "wings"), Lang.t("miecz", "sword"), Lang.t("kolor", "color"), Lang.t("głośność", "volume")}) {
            float tw = g.textWidth(word, Weight.MEDIUM, 0.9f) + 14f;
            if (cx + tw > x + w && cx > x) {
                cx = x;
                y += 21f;
            }
            g.rrect(cx, y, tw, 18f, 9f, s.hov(cx, y, tw, 18f) ? 0x38FFFFFF : 0x20FFFFFF);
            g.textMid(word, cx + 7f, y + 9f, Weight.MEDIUM, 0.9f, Ui.TEXT);
            s.hit(cx, y, tw, 18f, (hx, hy, bt) -> {
                if (bt != SettingsScreen.LEFT) return;
                s.query = word;
                s.searchFocused = true;
                list.target = 0f;
            });
            cx += tw + 4f;
        }
        return y + 25f;
    }

    private record Found(Module m, Setting<?> set) {}

    private List<Found> found(boolean settings) {
        String q = UiText.fold(s.query.trim());
        List<Found> out = new ArrayList<>();
        for (PanelPlan.Group group : PanelPlan.GROUPS) for (Module m : modules(group)) {
            if (!settings) {
                if (UiText.fold(m.getTitle()).contains(q)) out.add(new Found(m, null));
            } else for (Setting<?> x : visible(m)) if (!x.getName().equals("Use theme") && UiText.fold(Pl.t(x.getName())).contains(q)) out.add(new Found(m, x));
        }
        return out;
    }

    private float results(float x, float y, float w) {
        List<Found> effects = found(false), settings = found(true);
        if (effects.isEmpty() && settings.isEmpty()) return nothing(UiText.NO_RESULTS + ". " + Lang.t("Spróbuj krótszego słowa.", "Try a shorter word."), x, y, w);
        for (int part = 0; part < 2; part++) {
            List<Found> all = part == 0 ? effects : settings;
            if (all.isEmpty()) continue;
            g.textMid(part == 0 ? Lang.t("Efekty", "Effects") : Lang.t("Ustawienia", "Settings"), x + 4f, y + 9f, Weight.MEDIUM, 0.82f, Ui.TEXT3);
            y += 18f;
            for (Found f : all) {
                float h = 27f;
                if (y + h > list.y - 2f && y < list.y + list.h) result(f, x, y, w, h);
                if (f.set == null) rows.add(f.m);
                y += h + 1f;
            }
            y += 4f;
        }
        return y;
    }

    private void result(Found f, float x, float y, float w, float h) {
        boolean sel = f.set == null && f.m == s.expanded && !narrow;
        if (sel) g.rrect(x, y, w, h, 6f, s.accent);
        else if (s.hov(x, y, w, h)) g.rrect(x, y, w, h, 6f, 0x16FFFFFF);
        int ink = Ui.onAccent(s.accent);
        String title = f.set == null ? f.m.getTitle() : Pl.t(f.set.getName()), where = f.set == null ? PanelPlan.of(f.m.getName()).title() : f.m.getTitle();
        boolean mark = f.set == null && !(f.m instanceof Theme);
        float room = w - 12f - (mark ? 18f : 0f), tx = x + 6f, ty = y + 9f;
        title = g.fit(title, Weight.MEDIUM, 0.96f, room);
        // the letters that were typed stand out
        String q = s.query.trim();
        int at = UiText.fold(title).indexOf(UiText.fold(q)), end = Math.min(title.length(), at + q.length());
        if (at < 0 || sel) g.textMid(title, tx, ty, Weight.MEDIUM, 0.96f, sel ? ink : Ui.TEXT);
        else {
            float a = g.textWidth(title.substring(0, at), Weight.MEDIUM, 0.96f), b = g.textWidth(title.substring(0, end), Weight.MEDIUM, 0.96f);
            if (at > 0) g.textMid(title.substring(0, at), tx, ty, Weight.MEDIUM, 0.96f, Ui.TEXT);
            g.textMid(title.substring(at, end), tx + a, ty, Weight.MEDIUM, 0.96f, Ui.mix(s.accent, Ui.WHITE, 0.55f));
            if (end < title.length()) g.textMid(title.substring(end), tx + b, ty, Weight.MEDIUM, 0.96f, Ui.TEXT);
        }
        g.textMid(g.fit(where, Weight.MEDIUM, 0.82f, room), tx, y + 19.5f, Weight.MEDIUM, 0.82f, sel ? Ui.fade(ink, 0.8f) : Ui.TEXT3);
        s.hit(x, y, w, h, (hx, hy, bt) -> {
            if (bt != SettingsScreen.LEFT) return;
            if (f.set == null) select(f.m); else show(f.m, f.set);
        });
        if (mark) check(f.m, x + w - 12f, y + h / 2f, sel ? 1f : 0f, ink);
    }

    private float nothing(String text, float x, float y, float w) {
        y += 6f;
        for (String line : g.wrap(text, Weight.MEDIUM, 0.9f, w - 10f, 3)) {
            g.textMid(line, x + 5f, y + 6f, Weight.MEDIUM, 0.9f, Ui.TEXT2);
            y += 12f;
        }
        return y;
    }

    // ------------------------------------------------------------------ settings of the chosen effect

    private List<Setting<?>> visible(Module m) {
        List<Setting<?>> out = new ArrayList<>();
        BoolSetting theme = null;
        for (Setting<?> x : m.getSettings()) if (x instanceof BoolSetting b && b.getName().equals("Use theme")) theme = b;
        for (Setting<?> x : m.getSettings()) {
            if (x instanceof PosSetting || x instanceof TextSetting || !x.isShown()) continue;
            if (x instanceof ColorSetting c && theme != null && !c.getName().equals("Target colour")) s.themeOf.put(c, theme);
            out.add(x);
        }
        return out;
    }

    private static boolean colour(Setting<?> x) { return x.getName().equals("Use theme") || x instanceof ColorSetting && Set.of("Colour", "Primary", "Secondary").contains(x.getName()); }

    /** The settings shown at once: all when there are few, otherwise the chosen ones, or the kinds and the first numbers. */
    private static List<Setting<?>> main(Module m, List<Setting<?>> all) {
        List<Setting<?>> rest = new ArrayList<>(), out = new ArrayList<>();
        for (Setting<?> x : all) if (!colour(x)) rest.add(x);
        if (rest.size() <= 5 || m instanceof SlotLock) return rest;
        List<String> named = PanelPlan.FIRST.get(m.getName());
        if (named != null) {
            for (Setting<?> x : rest) if (named.contains(x.getName())) out.add(x);
            return out;
        }
        int modes = 0, numbers = 0;
        for (Setting<?> x : rest) if (x instanceof ModeSetting && modes++ < 3) out.add(x);
        for (Setting<?> x : rest) if (x instanceof NumberSetting && numbers++ < (modes > 2 ? 1 : 2)) out.add(x);
        if (out.isEmpty()) return rest.subList(0, 4);
        out.sort(Comparator.comparingInt(all::indexOf));
        return out;
    }

    private static boolean changed(Module m) {
        for (Setting<?> x : m.getSettings()) if (!(x instanceof PosSetting) && !(x instanceof TextSetting) && !(x instanceof ActionSetting) && !x.isDefault()) return true;
        return false;
    }

    private void drawBody(Module m) {
        float x = bodyX, w = bodyW, in = 9f, cy = top + 19f, tx = x + in + 3f, right = x + w - in - 3f;
        glass(x, top, w, high, R);
        if (narrow) {
            icon("back", Icon.CHEVRON_LEFT, Lang.t("Wróć do listy", "Back to the list"), true, x + 5f, cy - 12f, 24f, () -> details = false);
            tx = x + 31f;
        }
        if (!(m instanceof Theme)) {
            float sw = 34f, sh = 19f, sx = right - sw;
            s.drawSwitch(sx, cy - sh / 2f, sw, sh, s.anim(m, SettingsScreen.A_GRADIENT, m.isEnabled() ? 1f : 0f, 16f), s.hov(sx - 5f, cy - 14f, sw + 10f, 28f));
            s.hit(sx - 5f, cy - 14f, sw + 10f, 28f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) toggle(m); });
            right -= sw + 8f;
        }
        String title = m.getTitle();
        float size = Math.clamp(1.25f * (right - tx) / Math.max(1f, g.textWidth(title, Weight.SEMIBOLD, 1.25f)), 0.95f, 1.25f);
        g.textMid(g.fit(title, Weight.SEMIBOLD, size, right - tx), tx, cy, Weight.SEMIBOLD, size, Ui.TEXT);

        area(body, x + 1f, top + 36f, w - 2f, high - 36f - 4f);
        s.viewX = body.x; s.viewY = body.y; s.viewW = body.w; s.viewH = body.h;
        places.clear();
        List<Item> items = items(m, w - 2 * in);
        float total = 0f;
        for (Item i : items) total += i.h;
        follow(total);
        g.pushClip(body.x, body.y, body.w, body.h);
        float y = body.y - body.scroll;
        for (Item i : items) {
            if (y + i.h > body.y - 4f && y < body.y + body.h + 4f) i.draw.at(x + in, y, w - 2 * in);
            y += i.h;
        }
        g.popClip();
        finish(body, total);
    }

    private List<Item> items(Module m, float w) {
        List<Item> out = new ArrayList<>();
        List<Setting<?>> all = visible(m), main = main(m, all), colours = new ArrayList<>(), rest = new ArrayList<>();
        for (Setting<?> x : all) if (colour(x)) colours.add(x); else if (!main.contains(x)) rest.add(x);

        List<String> about = g.wrap(m.getDescription(), Weight.MEDIUM, 0.88f, w - 6f, 6);
        float line = g.lineHeight(0.88f) + 3f;
        out.add(new Item(about.size() * line + 7f, (x, y, ww) -> {
            for (int i = 0; i < about.size(); i++) g.text(about.get(i), x + 3f, y + i * line, Weight.MEDIUM, 0.88f, Ui.TEXT2);
        }));
        String note = m.getNote();
        if (note != null) {
            List<String> lines = g.wrap(note, Weight.MEDIUM, 0.88f, w - 20f, 6);
            float h = lines.size() * line + 12f;
            out.add(new Item(h + 8f, (x, y, ww) -> {
                g.rrect(x, y, ww, h, 8f, Ui.fade(s.accent, 0.18f));
                for (int i = 0; i < lines.size(); i++) g.text(lines.get(i), x + PAD, y + 7f + i * line, Weight.MEDIUM, 0.88f, Ui.TEXT);
            }));
        }
        box(out, main, w);
        if (!colours.isEmpty()) {
            out.add(new Item(17f, (x, y, ww) -> g.textMid(Lang.t("Kolor", "Color"), x + 3f, y + 8f, Weight.MEDIUM, 0.85f, Ui.TEXT2)));
            box(out, colours, w);
        }
        if (!rest.isEmpty()) {
            out.add(new Item(28f, (x, y, ww) -> {
                float e = s.anim("more", A_OPEN, more ? 1f : 0f, 16f), cy = y + 12f;
                if (s.hov(x, y, ww, 24f)) g.rrect(x, y, ww, 24f, 8f, 0x16FFFFFF);
                g.icon(Icon.CHEVRON_RIGHT, x + 9f, cy, 10f, Ui.fade(Ui.TEXT2, 1f - e));
                g.icon(Icon.CHEVRON_DOWN, x + 9f, cy, 10f, Ui.fade(Ui.TEXT2, e));
                g.textRight(String.valueOf(rest.size()), x + ww - 8f, cy, Weight.MEDIUM, 0.9f, Ui.TEXT3);
                g.textMid(g.fit(Lang.t("Ustawienia zaawansowane", "Advanced settings"), Weight.SEMIBOLD, 0.96f, ww - 40f), x + 20f, cy, Weight.SEMIBOLD, 0.96f, Ui.TEXT);
                s.hit(x, y, ww, 24f, (hx, hy, bt) -> {
                    if (bt != SettingsScreen.LEFT) return;
                    more = !more;
                    s.popup = null;
                });
            }));
            if (more) box(out, rest, w);
        }
        if (m instanceof HudWidget) wide(out, Lang.t("Zmień miejsce na ekranie", "Change its place on the screen"), SettingsScreen::openLayoutEditor);
        if (PanelPlan.of(m.getName()).key().equals("music")) wide(out, Lang.t("Otwórz odtwarzacz", "Open the music player"), SettingsScreen::openPlayer);
        if (!(m instanceof Theme)) keyRow(out, m);
        if (changed(m)) wide(out, UiText.RESET, () -> {
            label = UiText.RESET + ", " + m.getTitle();
            s.resetModule(m);
        });
        return out;
    }

    /** Rows of settings on one plate, with thin lines between them. */
    private void box(List<Item> out, List<Setting<?>> settings, float w) {
        if (settings.isEmpty()) return;
        List<Cell> cells = new ArrayList<>();
        float h = 5f, from = 0f;
        for (Item i : out) from += i.h;
        for (Setting<?> x : settings) {
            Cell c = new Cell();
            c.s = x;
            c.w = w - 2 * PAD;
            c.y = h;
            c.h = s.cellHeight(c, c.w);
            places.put(x, new float[]{from + h, c.h});
            h += c.h + 5f;
            cells.add(c);
        }
        float full = h;
        out.add(new Item(full + 8f, (x, y, ww) -> {
            g.rrect(x, y, ww, full, 9f, Ui.CARD);
            for (int i = 0; i < cells.size(); i++) {
                Cell c = cells.get(i);
                float cy = y + c.y;
                if (cy + c.h < body.y - 4f || cy > body.y + body.h + 4f) continue;
                if (c.s == flash) {
                    float t = (System.currentTimeMillis() - flashAt) / 1600f;
                    g.rrect(x + 3f, cy - 2f, ww - 6f, c.h + 4f, 7f, Ui.fade(s.accent, 0.45f * (1f - Ui.easeInOut(t))));
                }
                if (i > 0) g.hline(x + PAD, cy - 2.5f, ww - 2 * PAD, Ui.SEP);
                s.drawCell(c, x + PAD, cy);
            }
        }));
    }

    private void wide(List<Item> out, String text, Runnable action) {
        out.add(new Item(31f, (x, y, w) -> {
            g.rrect(x, y, w, 25f, 8f, s.hov(x, y, w, 25f) ? 0x34FFFFFF : 0x20FFFFFF);
            String t = g.fit(text, Weight.MEDIUM, 0.95f, w - 16f);
            g.textMid(t, x + (w - g.textWidth(t, Weight.MEDIUM, 0.95f)) / 2f, y + 12.5f, Weight.MEDIUM, 0.95f, Ui.TEXT);
            s.hit(x, y, w, 25f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) action.run(); });
        }));
    }

    private void keyRow(List<Item> out, Module m) {
        boolean binding = s.bindingModule == m;
        String key = binding ? UiText.PRESS_KEY : KeyNames.name(m.getKey());
        out.add(new Item(42f, (x, y, w) -> {
            g.rrect(x, y, w, 34f, 9f, Ui.CARD);
            float kw = Math.max(48f, g.textWidth(key, Weight.MEDIUM, 0.95f) + 20f), kx = x + w - 6f - kw, cy = y + 17f, end = kx;
            g.rrectBorder(kx, y + 5f, kw, 24f, 7f, s.hov(kx, y + 5f, kw, 24f) ? Ui.FIELD_HOVER : Ui.FIELD, binding ? s.accent : Ui.BORDER, binding ? 1.5f : g.hair());
            g.textMid(key, kx + (kw - g.textWidth(key, Weight.MEDIUM, 0.95f)) / 2f, cy, Weight.MEDIUM, 0.95f, Ui.TEXT);
            s.hit(kx, y + 5f, kw, 24f, (hx, hy, bt) -> {
                if (bt == SettingsScreen.LEFT) s.bindingModule = m;
                else if (bt == SettingsScreen.RIGHT) m.setKey(-1);
            });
            if (m.getKey() >= 0 && !binding) {
                end = kx - 22f;
                float bx = end;
                g.icon(Icon.CLOSE, bx + 10f, cy, 10f, s.hov(bx, y + 7f, 20f, 20f) ? Ui.TEXT : Ui.TEXT3);
                s.hit(bx, y + 7f, 20f, 20f, (hx, hy, bt) -> { if (bt == SettingsScreen.LEFT) m.setKey(-1); });
            }
            g.textMid(g.fit(UiText.KEYBIND, Weight.MEDIUM, 1f, end - x - PAD - 6f), x + PAD, cy, Weight.MEDIUM, 1f, Ui.TEXT);
        }));
    }

    // ------------------------------------------------------------------ scrolling

    private static void area(Area a, float x, float y, float w, float h) {
        a.x = x;
        a.y = y;
        a.w = w;
        a.h = h;
    }

    private void finish(Area a, float total) {
        a.max = Math.max(0f, total - a.h);
        a.target = Math.clamp(a.target, 0f, a.max);
        a.scroll = Math.clamp(Ui.approach(a.scroll, a.target, 20f, s.dt), 0f, a.max);
        if (a.max < 0.5f) return;
        float thumb = Math.max(18f, a.h * a.h / total);
        g.rrect(a.x + a.w - 3.5f, a.y + (a.h - thumb) * (a.scroll / a.max), 2.5f, thumb, 1.25f, 0x40FFFFFF);
    }

    /** Moves the settings so that the one just found, or a colour picker just opened, is seen whole. */
    private void follow(float total) {
        body.max = Math.max(0f, total - body.h);
        Setting<?> to = wanted != null ? wanted : s.revealColor;
        float[] p = to == null ? null : places.get(to);
        if (p == null) {
            s.revealColor = null;
            wanted = null;
            return;
        }
        float h = p[1];
        if (wanted != null) wanted = null;
        else if (h >= 31f + s.pickerHeight(s.revealColor)) s.revealColor = null;
        if (p[0] + h + 8f > body.target + body.h) body.target = p[0] + h + 8f - body.h;
        if (p[0] - 6f < body.target) body.target = Math.max(0f, p[0] - 6f);
    }

    /** True when one of the panels has been scrolled. */
    boolean wheel(double x, double y, double by) {
        for (Area a : List.of(body, list)) {
            if (narrow ? (a == body) != details : a == list && hidden) continue;
            if (x < a.x || x >= a.x + a.w || y < top || y >= top + high) continue;
            s.popup = null;
            s.revealColor = null;
            a.target = Math.clamp(a.target - (float) by * 34f, 0f, a.max);
            return true;
        }
        return false;
    }

    float scrolled() { return body.target; }

    // ------------------------------------------------------------------ keys

    /** True when the key has been used here. */
    boolean key(KeyInput input) {
        int k = input.key();
        if (s.modal) {
            if (k == GLFW.GLFW_KEY_ESCAPE) s.modal = false;
            return k != GLFW.GLFW_KEY_RIGHT_SHIFT;
        }
        if (input.hasCtrl() && (k == GLFW.GLFW_KEY_Z || k == GLFW.GLFW_KEY_Y)) {
            undo(k == GLFW.GLFW_KEY_Z && !input.hasShift());
            return true;
        }
        boolean enter = k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER;
        if (s.searchFocused) {
            if (enter && !s.query.isBlank()) {
                List<Found> f = found(false);
                if (f.isEmpty()) f = found(true);
                if (!f.isEmpty()) {
                    if (f.getFirst().set == null) select(f.getFirst().m);
                    else show(f.getFirst().m, f.getFirst().set);
                }
            }
            if (k != GLFW.GLFW_KEY_DOWN) {
                list.target = 0f;
                return false;
            }
            s.searchFocused = false;
        }
        if (s.popup != null) return false;
        if (narrow && details && k == GLFW.GLFW_KEY_ESCAPE) {
            details = false;
            return true;
        }
        if (k == GLFW.GLFW_KEY_F && input.hasCtrl()) hidden = details = false;
        if (k == GLFW.GLFW_KEY_UP || k == GLFW.GLFW_KEY_DOWN) {
            if (rows.isEmpty() || hidden || narrow) return true;
            int at = rows.indexOf(s.expanded);
            select(rows.get(at < 0 ? 0 : Math.clamp(at + (k == GLFW.GLFW_KEY_DOWN ? 1 : -1), 0, rows.size() - 1)));
            return true;
        }
        if (enter && !narrow) {
            toggle(s.expanded);
            settle();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ sets

    void openSets() {
        s.modal = true;
        s.popup = null;
        confirm = 0;
    }

    private void sheet() {
        s.inside = true;
        try {
            g.rect(0, 0, s.width, s.height, 0x66000000);
            boolean earlier = Presets.exists(Presets.BEFORE), low = s.height < 270, tiny = s.height < 250;
            float w = Math.min(s.width - 16f, 344f), in = 12f, card = 44f, row = tiny ? 20f : low ? 23f : 27f;
            float h = 34f + 15f + card + 22f + Presets.SLOTS * row + (earlier ? row + 6f : 0f) + (low ? 5f : 10f);
            float x = Math.round((s.width - w) / 2f), y = Math.max(4f, Math.round((s.height - h) / 2f));
            g.rrectBorder(x, y, w, h, 12f, Ui.WIN, Ui.BORDER_STRONG, g.hair());
            s.addHit(x, y, w, h, true, (hx, hy, bt) -> { });
            g.textMid(UiText.PRESETS, x + in, y + 18f, Weight.SEMIBOLD, 1.2f, Ui.TEXT);
            icon("closeSets", Icon.CLOSE, UiText.CLOSE, true, x + w - 32f, y + 6f, 24f, () -> s.modal = false);
            s.tip = null;
            float cy = y + 34f, iw = w - 2 * in, cw = (iw - 12f) / 3f;
            g.textMid(g.fit(Lang.t("Gotowe: włączają i wyłączają efekty, Twoje ustawienia zostają", "Ready: they switch effects on and off, your settings stay"), Weight.MEDIUM, 0.85f, iw), x + in, cy + 4f, Weight.MEDIUM, 0.85f, Ui.TEXT2);
            cy += 15f;
            for (ReadySets set : ReadySets.values()) {
                float cx = x + in + set.ordinal() * (cw + 6f);
                boolean on = set.active();
                g.rrectBorder(cx, cy, cw, card, 9f, s.hov(cx, cy, cw, card) ? Ui.CARD_HOVER : Ui.CARD, on ? s.accent : Ui.BORDER, on ? 1.5f : g.hair());
                g.textMid(g.fit(set.title(), Weight.SEMIBOLD, 1f, cw - 26f), cx + 8f, cy + 11f, Weight.SEMIBOLD, 1f, Ui.TEXT);
                if (on) g.icon(Icon.CHECK, cx + cw - 12f, cy + 11f, 10f, Ui.TEXT);
                List<String> hint = g.wrap(set.hint(), Weight.MEDIUM, 0.8f, cw - 14f, 2);
                for (int i = 0; i < hint.size(); i++) g.textMid(hint.get(i), cx + 8f, cy + 23f + i * 10f, Weight.MEDIUM, 0.8f, Ui.TEXT2);
                s.hit(cx, cy, cw, card, (hx, hy, bt) -> {
                    if (bt != SettingsScreen.LEFT) return;
                    label = Lang.t("Zestaw ", "Preset ") + set.title();
                    set.apply();
                    say(Lang.t("Włączono: ", "On: ") + set.title());
                    s.modal = false;
                    only = true;
                    keep();
                    list.target = 0f;
                });
            }
            cy += card + 6f;
            g.textMid(Lang.t("Twoje: wszystkie ustawienia naraz", "Yours: every setting at once"), x + in, cy + 7f, Weight.MEDIUM, 0.85f, Ui.TEXT2);
            cy += 16f;
            for (int i = 1; i <= Presets.SLOTS; i++) {
                slot(i, UiText.PRESET + " " + i, x + in, cy, iw, row);
                cy += row;
            }
            if (earlier) {
                g.hline(x + in, cy + 3f, iw, Ui.SEP);
                slot(Presets.BEFORE, Lang.t("Sprzed zestawu", "Before the preset"), x + in, cy + 6f, iw, row);
            }
        } finally {
            s.inside = false;
        }
    }

    private void slot(int i, String name, float x, float y, float w, float h) {
        boolean used = Presets.exists(i);
        float bh = h - 4f, right = x + w, cy = y + h / 2f;
        if (i != Presets.BEFORE) right = s.button(confirm == i ? UiText.OVERWRITE : UiText.SAVE, right, y + 2f, bh, confirm == i, () -> {
            if (Presets.exists(i) && confirm != i) {
                confirm = i;
                return;
            }
            Presets.save(i);
            confirm = 0;
        }) - 5f;
        if (used) right = s.button(i == Presets.BEFORE ? Lang.t("Przywróć", "Restore") : UiText.LOAD, right, y + 2f, bh, false, () -> {
            label = name;
            s.modal = false;
            s.loadPreset(i, ok -> {
                say(ok ? UiText.LOADED + ": " + name : UiText.FAILED);
                keep();
            });
        }) - 5f;
        g.textMid(name, x, cy, Weight.MEDIUM, 0.95f, Ui.TEXT);
        float nx = x + g.textWidth(name, Weight.MEDIUM, 0.95f) + 8f;
        g.textMid(g.fit(used ? Presets.info(i) : UiText.FREE_SLOT, Weight.MEDIUM, 0.8f, right - nx), nx, cy, Weight.MEDIUM, 0.8f, Ui.TEXT3);
    }
}
