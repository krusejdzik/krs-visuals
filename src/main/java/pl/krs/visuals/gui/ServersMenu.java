package pl.krs.visuals.gui;

import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.WorldIcon;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.LanServerInfo;
import net.minecraft.client.network.LanServerQueryManager;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.gui.Gfx.Icon;
import pl.krs.visuals.gui.Gfx.Weight;
import pl.krs.visuals.screen.GameMenu;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Png;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The list of servers. Asking servers and joining is left to the game's own code. */
public class ServersMenu extends CardsMenu<ServerInfo> {
    private static final ExecutorService ASK = Executors.newFixedThreadPool(10, r -> { Thread t = new Thread(r, "krs-servers"); t.setDaemon(true); return t; });
    private static final String[] ORDERS = {"own", "players", "ping"};
    /** The names of the orders in both languages; ORDERS holds the config keys. */
    private static final String[][] ORDER_NAMES = {{"Moja kolejność", "My order"}, {"Gracze", "Players"}, {"Ping", "Ping"}};

    private static String orderName(int i) { return Lang.t(ORDER_NAMES[i][0], ORDER_NAMES[i][1]); }

    private static final class Face { byte[] from; WorldIcon icon; int color; }

    private final ServerList list;
    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final Map<ServerInfo, Face> faces = new IdentityHashMap<>();
    private final List<ServerInfo> near = new ArrayList<>();
    private LanServerQueryManager.LanServerEntryList lan;
    private LanServerQueryManager.LanServerDetector detector;
    private ServerInfo deleting;
    private long deleteAt;
    private final String lastPlayed;
    private float people, sortAt = Float.NaN, full, count;
    private float[] picture;

    public ServersMenu(Screen parent) {
        super(parent, Lang.t("Serwery", "Servers"));
        var old = GameMenu.last();
        lastPlayed = old != null && old.kind().equals("server") ? old.id() : null;
        list = new ServerList(MinecraftClient.getInstance());
        list.loadFile();
        if (list.size() > 0) chosen = list.get(0);
    }

    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    @Override
    public void onDisplayed() {
        lan = new LanServerQueryManager.LanServerEntryList();
        try {
            detector = new LanServerQueryManager.LanServerDetector(lan);
            detector.start();
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS servers: {}", e.toString());
        }
    }

    @Override
    public void removed() {
        if (detector != null) detector.interrupt();
        detector = null;
        pinger.cancel();
        faces.values().forEach(f -> { if (f.icon != null) f.icon.close(); });
        faces.clear();
        // an answer that was on its way will not come any more
        for (int i = 0; i < list.size(); i++) if (list.get(i).getStatus() == ServerInfo.Status.PINGING) list.get(i).setStatus(ServerInfo.Status.INITIAL);
    }

    @Override
    public void tick() {
        pinger.tick();
        var found = lan == null ? null : lan.getEntriesIfUpdated();
        if (found == null) return;
        near.clear();
        for (LanServerInfo l : found) near.add(new ServerInfo(l.getMotd(), l.getAddressPort(), ServerInfo.ServerType.LAN));
    }

    // ------------------------------------------------------------------ asking

    private void ask(ServerInfo s) {
        s.setStatus(ServerInfo.Status.PINGING);
        s.label = Text.empty();
        s.playerCountLabel = Text.empty();
        ASK.submit(() -> {
            try {
                pinger.add(s, () -> mc().execute(list::saveFile), () -> s.setStatus(s.protocolVersion == SharedConstants.getGameVersion().protocolVersion() ? ServerInfo.Status.SUCCESSFUL : ServerInfo.Status.INCOMPATIBLE),
                        NetworkingBackend.remote(mc().options.shouldUseNativeTransport()));
            } catch (UnknownHostException e) {
                s.setStatus(ServerInfo.Status.UNREACHABLE);
                s.label = Text.literal(Lang.t("Nie ma serwera pod tym adresem", "No server at this address"));
            } catch (Exception e) {
                s.setStatus(ServerInfo.Status.UNREACHABLE);
                s.label = Text.literal(Lang.t("Serwer nie odpowiada", "The server is not responding"));
            }
        });
    }

    private void refresh() {
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setStatus(ServerInfo.Status.INITIAL);
            Life l = life(list.get(i));
            l.count = l.bars = 0;
        }
        again();
    }

    private Face face(ServerInfo s) {
        Face f = faces.computeIfAbsent(s, k -> new Face());
        byte[] now = s.getFavicon();
        if (f.icon == null) f.icon = WorldIcon.forServer(mc().getTextureManager(), s.address);
        if (!Arrays.equals(now, f.from)) {
            f.from = now;
            f.color = 0;
            if (now == null) f.icon.destroy();
            else try { NativeImage m = Png.icon(now); f.color = main(m); f.icon.load(m); } catch (Throwable e) { f.icon.destroy(); }
        }
        return f;
    }

    /** Null as long as the server has not sent any. */
    private Identifier icon(ServerInfo s) { Face f = face(s); return f.from == null ? null : f.icon.getTextureId(); }

    @Override
    protected int color(ServerInfo s) {
        int c = face(s).color;
        return c == 0 ? Ui.accent() : c;
    }

    private static boolean dead(ServerInfo s) { return s.getStatus() == ServerInfo.Status.UNREACHABLE; }
    private static boolean answered(ServerInfo s) { return s.getStatus() == ServerInfo.Status.SUCCESSFUL || s.getStatus() == ServerInfo.Status.INCOMPATIBLE; }
    private static long online(ServerInfo s) { return s.players == null || !answered(s) ? 0 : s.players.online(); }
    /** Some servers send a made-up limit, smaller than the number of players. */
    private static boolean limited(ServerInfo s) { return s.players != null && s.players.max() > 1 && s.players.max() > s.players.online(); }
    /** And some put the number of players in the place of the version, which the game then takes for another version. */
    private static boolean secret(ServerInfo s) { return s.getStatus() == ServerInfo.Status.INCOMPATIBLE && !s.version.getString().replaceAll("§.", "").matches(".*\\d+\\.\\d+.*"); }

    // ------------------------------------------------------------------ doing

    private void join(ServerInfo s) {
        if (s == null) return;
        if (picture != null) JoinShow.from(picture[0], picture[1], picture[2], color(s));
        ConnectScreen.connect(this, mc(), ServerAddress.parse(s.address), s, false, null);
    }

    @Override protected void open(ServerInfo s) { join(s); }

    private boolean address() { return typed.contains(".") && ServerAddress.isValid(typed.strip()); }

    private void joinTyped() {
        if (!address()) return;
        String a = typed.strip();
        ServerInfo s = list.get(a);
        if (s == null) {
            s = new ServerInfo(a, a, ServerInfo.ServerType.OTHER);
            list.add(s, true);
            list.saveFile();
        }
        join(s);
    }

    @Override protected void enter() { joinTyped(); }

    private void add() {
        ServerInfo s = new ServerInfo("", typed.strip(), ServerInfo.ServerType.OTHER);
        mc().setScreen(new AddServerScreen(this, Text.translatable("manageServer.add.title"), ok -> {
            if (ok) {
                ServerInfo old = list.tryUnhide(s.address);
                if (old != null) { old.copyWithSettingsFrom(s); chosen = old; } else { list.add(s, false); chosen = s; }
                list.saveFile();
                typed = "";
                toEnd();
            }
            mc().setScreen(this);
        }, s));
    }

    private void edit(ServerInfo s) {
        ServerInfo copy = new ServerInfo(s.name, s.address, ServerInfo.ServerType.OTHER);
        copy.copyWithSettingsFrom(s);
        mc().setScreen(new AddServerScreen(this, Text.translatable("manageServer.edit.title"), ok -> {
            if (ok) {
                s.copyWithSettingsFrom(copy);
                list.saveFile();
                s.setStatus(ServerInfo.Status.INITIAL);
            }
            mc().setScreen(this);
        }, copy));
    }

    private void delete(ServerInfo s) {
        if (deleting != s || System.nanoTime() - deleteAt > 4e9) { deleting = s; deleteAt = System.nanoTime(); return; }
        int i = shown().indexOf(s);
        list.remove(s);
        list.saveFile();
        deleting = null;
        List<ServerInfo> l = shown();
        chosen = l.isEmpty() ? null : l.get(Math.clamp(i, 0, l.size() - 1));
    }

    private int index(ServerInfo s) {
        for (int i = 0; i < list.size(); i++) if (list.get(i) == s) return i;
        return -1;
    }

    // the order can be changed by hand only where it is the player's own and the whole list is shown
    @Override protected boolean movable(ServerInfo s) { return GameMenu.order().equals("own") && typed.isBlank() && !s.isLocal(); }
    @Override protected void swapped(int from, int to) { list.swapEntries(from, to); }
    @Override protected void dropped() { list.saveFile(); }

    private void move(int by) {
        int i = index(chosen), to = i + by;
        if (i < 0 || to < 0 || to >= list.size()) return;
        list.swapEntries(i, to);
        list.saveFile();
        see(to);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected List<ServerInfo> shown() {
        List<ServerInfo> l = new ArrayList<>();
        String q = UiText.fold(typed.strip());
        for (int i = 0; i < list.size(); i++) if (q.isEmpty() || UiText.fold(list.get(i).name + " " + list.get(i).address).contains(q)) l.add(list.get(i));
        // answers come from other threads, so each value is read once
        String how = GameMenu.order();
        if (!how.equals("own")) {
            Map<ServerInfo, Long> by = new IdentityHashMap<>();
            for (ServerInfo s : l) by.put(s, !answered(s) ? Long.MAX_VALUE : how.equals("ping") ? s.ping : -online(s));
            l.sort(Comparator.comparingLong(by::get));
        }
        l.addAll(near);
        return l;
    }

    @Override protected String hint() { return Lang.t("Szukaj albo wpisz adres", "Search or type an address"); }

    @Override
    protected String[] nothing() {
        return list.size() == 0 ? new String[]{Lang.t("Nie masz jeszcze żadnego serwera", "You have no servers yet"), Lang.t("Kliknij „Dodaj” albo wpisz adres u góry", "Click “Add” or type an address above")} : new String[]{Lang.t("Nic nie pasuje", "Nothing matches"), Lang.t("Pełny adres, np. serwer.pl, otworzysz od razu", "Type a full address, like server.pl, to join at once")};
    }

    @Override
    protected String summary(List<ServerInfo> all) {
        long now = 0;
        for (ServerInfo s : all) now += online(s);
        people = roll(people, now, dt);
        return all.isEmpty() ? Lang.t("Dodaj pierwszy serwer", "Add your first server") : many(all.size(), Lang.t("serwer", "server"), Lang.t("serwery", "servers"), Lang.t("serwerów", "servers")) + (people < 1 ? "" : "  ·  " + many(Math.round(people), Lang.t("gracz", "player"), Lang.t("graczy", "players"), Lang.t("graczy", "players")) + Lang.t(" w grze", " online"));
    }

    @Override
    protected float buttons(float right) {
        right = button(Icon.PLUS, Lang.t("Dodaj", "Add"), right, y + 7, false, this::add) - 6;
        right = button(Icon.REFRESH, Lang.t("Odśwież", "Refresh"), right, y + 7, false, this::refresh) - 6;
        if (address()) return button(Icon.PLAY, Lang.t("Wejdź", "Join"), right, y + 7, true, this::joinTyped) - 6;
        // how the list is sorted; the light slides to what has been picked
        float[] cell = new float[ORDERS.length];
        float all = 6;
        for (int i = 0; i < cell.length; i++) all += cell[i] = g.textWidth(orderName(i), Weight.MEDIUM, 0.95f) + 16;
        float at = right - all, px = at + 3;
        if (at < x + 290) return right;
        g.rrect(at, y + 7, all, 22, 8, Ui.FIELD_DEEP);
        for (int i = 0; i < cell.length; px += cell[i++]) if (GameMenu.order().equals(ORDERS[i])) {
            sortAt = Float.isNaN(sortAt) ? px - at : Ui.approach(sortAt, px - at, 16, dt);
            sortWide = sortWide == 0 ? cell[i] : Ui.approach(sortWide, cell[i], 16, dt);
            g.rrect(at + sortAt, y + 9, sortWide, 18, 6.5f, Ui.mix(Ui.RAISED, Ui.accent(), 0.45f));
        }
        px = at + 3;
        for (int i = 0; i < cell.length; px += cell[i++]) {
            String pick = ORDERS[i];
            g.textMid(orderName(i), px + 8, y + 18, Weight.MEDIUM, 0.95f, GameMenu.order().equals(pick) || over(px, y + 7, cell[i], 22) ? Ui.TEXT : Ui.TEXT2);
            hit(px, y + 7, cell[i], 22, b -> GameMenu.order(pick));
        }
        return at - 6;
    }

    private float sortWide;

    @Override
    protected void card(ServerInfo s, Life l, float cx, float cy, float cw, float ch, boolean start) {
        if (s.getStatus() == ServerInfo.Status.INITIAL && !s.isLocal()) ask(s);
        float pic = ch - 12, tx = cx + pic + 18, signal = 66;
        int own = color(s);
        boolean dead = dead(s), waits = s.getStatus() == ServerInfo.Status.PINGING;
        // while the server is being asked, a light runs over its card
        if (waits) {
            float run = (float) ((System.nanoTime() / 1e9 * 0.9 + cy * 0.004) % 1.6);
            g.pushClip(cx + 4, cy, cw - 8, ch);
            g.glow(cx - 60 + (cw + 120) * run, cy + ch / 2, 90, 60, 0x24FFFFFF);
            g.popClip();
        }
        boolean recent = lastPlayed != null && lastPlayed.equals(s.address);
        float room = cw - pic - signal - 28;
        String title = g.fit(title(s), Weight.SEMIBOLD, 1.15f, room - (recent ? 56 : 0));
        g.textMid(title, tx, cy + 11.5f, Weight.SEMIBOLD, 1.15f, dead ? Ui.TEXT2 : Ui.WHITE);
        String late = Lang.t("ostatnio", "recent");
        if (recent) {
            float rx = tx + g.textWidth(title, Weight.SEMIBOLD, 1.15f) + 8, rw = g.textWidth(late, Weight.MEDIUM, 0.8f) + 10;
            g.rrect(rx, cy + 6, rw, 11, 5.5f, Ui.fade(own, 0.32f));
            g.textMid(late, rx + 5, cy + 11.6f, Weight.MEDIUM, 0.8f, Ui.WHITE);
        }
        // the address beside the name, as long as there is room for it
        float ax = tx + g.textWidth(title, Weight.SEMIBOLD, 1.15f) + (recent ? g.textWidth(late, Weight.MEDIUM, 0.8f) + 26 : 8), aw = tx + room - ax;
        if (aw > 44 && !s.isLocal() && !mc().options.hideServerAddress && !s.address.equalsIgnoreCase(title(s))) g.textMid(g.fit(s.address, Weight.MEDIUM, 0.9f, aw), ax, cy + 12, Weight.MEDIUM, 0.9f, Ui.mix(Ui.TEXT3, SOFT, l.glow));
        picture(icon(s), cx + 9, cy + 6, pic, dead ? 0.45f : 1, start);
        if (s.isLocal()) { g.textMid(Lang.t("W Twojej sieci", "On your network"), tx, cy + 28, Weight.MEDIUM, 0.95f, Ui.TEXT2); return; }
        if (dead) g.textMid(Lang.t("Nie odpowiada", "Not responding"), tx, cy + 28, Weight.MEDIUM, 0.95f, 0xFFD98B80);
        else if (waits) g.textMid(Lang.t("Sprawdzam…", "Checking…"), tx, cy + 28, Weight.MEDIUM, 0.95f, Ui.TEXT3);
        else if (s.label != null) motd(s.label, tx, cy + 21, room, 0.9f);
        int strong = !answered(s) ? 0 : s.ping < 80 ? 5 : s.ping < 150 ? 4 : s.ping < 300 ? 3 : s.ping < 600 ? 2 : 1;
        l.bars = Ui.approach(l.bars, strong, 5, dt);
        bars(l.bars, strong, cx + cw - 12, cy + 13, waits);
        l.count = roll(l.count, online(s), dt);
        if (answered(s) && s.players != null) {
            g.textRight(number(Math.round(l.count)), cx + cw - 12, cy + 29, Weight.SEMIBOLD, 1.1f, Ui.WHITE);
            g.textRight(limited(s) ? Lang.t("z ", "of ") + number(s.players.max()) : Lang.t("graczy", "players"), cx + cw - 12, cy + 40, Weight.MEDIUM, 0.8f, Ui.TEXT3);
        }
    }

    private static String title(ServerInfo s) { return s.name.isBlank() ? s.address : s.name.replaceAll("§.", ""); }

    private void motd(Text label, float tx, float ty, float width, float size) {
        int a = Math.round(g.alpha() * 255);
        if (a < 8) return;
        List<OrderedText> lines = textRenderer.wrapLines(label, (int) (width / size));
        var m = g.ctx.getMatrices();
        m.pushMatrix();
        m.translate(tx * g.F, ty * g.F);
        m.scale(size * g.F, size * g.F);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.ctx.drawText(textRenderer, lines.get(i), 0, i * 11, a << 24 | 0xB6B8C2, false);
        m.popMatrix();
    }

    /** Both lines uncut and in the middle: servers push their text there with spaces, which in a narrow place would only break it. */
    private void whole(Text label, float tx, float ty, float width, float size) {
        int a = Math.round(g.alpha() * 255);
        if (a < 8) return;
        List<OrderedText> lines = textRenderer.wrapLines(label, 2000);
        var m = g.ctx.getMatrices();
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            float[] gap = {0, 0, 0}; // spaces before the text, after it, whether it has begun
            lines.get(i).accept((at, style, c) -> {
                int side = gap[2] == 0 ? 0 : 1;
                if (c == ' ') gap[side] += style.isBold() ? 5 : 4; else { gap[1] = 0; gap[2] = 1; }
                return true;
            });
            float wide = textRenderer.getWidth(lines.get(i)) - gap[0] - gap[1];
            if (wide < 1) continue;
            float k = Math.min(size, width / wide);
            m.pushMatrix();
            m.translate((tx + (width - wide * k) / 2) * g.F, (ty + i * 11 * size + (size - k) * 4) * g.F);
            m.scale(k * g.F, k * g.F);
            m.translate(-gap[0], 0);
            g.ctx.drawText(textRenderer, lines.get(i), 0, 0, a << 24 | 0xB6B8C2, false);
            m.popMatrix();
        }
    }

    /** Without the name of the program that runs the server: "Velocity 1.7.2-26.4" as "1.7.2-26.4". */
    private static String version(ServerInfo s) {
        String v = s.version.getString().replaceAll("§.", "").strip();
        var m = java.util.regex.Pattern.compile("\\d+\\.[\\dx].*").matcher(v);
        return m.find() ? m.group() : v;
    }

    /** They fill one after another when the answer comes. */
    private void bars(float now, int full, float right, float cy, boolean waits) {
        for (int i = 0; i < 5; i++) {
            float bh = 3 + i * 1.7f, k = Math.clamp(now - i + 0.05f, 0, 1), bx = right - 17 + i * 3.6f;
            double wave = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1.3e8 - i * 0.9);
            g.rrect(bx, cy + 5 - bh, 2.4f, bh, 1, waits ? Ui.mix(Ui.FIELD, Ui.accent(), (float) wave) : 0xFF33353E);
            if (!waits && k > 0.05f) g.rrect(bx, cy + 5 - bh * k, 2.4f, bh * k, 1, full >= 4 ? GOOD : full == 3 ? SO_SO : BAD);
        }
    }

    @Override
    protected void details(ServerInfo s, float dx, float dy, float dw, float dh, int hue) {
        float pad = 14, tx = dx + pad, tw = dw - pad * 2, pic = Math.min(58, tw * 0.3f), cy = dy + pad, bottom = dy + dh - pad, was = g.alpha();
        picture = new float[]{tx, cy, pic};
        head(icon(s), title(s), mc().options.hideServerAddress ? Lang.t("Adres ukryty", "Address hidden") : s.address, tx, cy, pic, tw, hue);
        boolean other = s.getStatus() == ServerInfo.Status.INCOMPATIBLE, known = answered(s), dead = dead(s), low = dh < 235;
        cy += pic + 14;
        if (known && s.players != null) {
            float part = (tw - 12) / 3;
            boolean secret = secret(s);
            count = change < 0.1f ? online(s) * 0.4f : roll(count, online(s), dt);
            tile(1, tx, cy, part, number(Math.round(count)), Lang.t("graczy", "players"), Ui.WHITE);
            tile(2, tx + part + 6, cy, part, String.valueOf(s.ping), Lang.t("ms ping", "ms ping"), s.ping < 150 ? GOOD : s.ping < 300 ? SO_SO : BAD);
            tile(3, tx + (part + 6) * 2, cy, part, secret ? "—" : version(s), secret ? Lang.t("bez wersji", "no version") : other ? Lang.t("inna wersja", "other version") : Lang.t("wersja", "version"), other && !secret ? SO_SO : Ui.WHITE);
            cy += 41;
            full = change < 0.1f ? 0 : Ui.approach(full, limited(s) ? Math.min(1, s.players.online() / (float) s.players.max()) : 1, 5, dt);
            g.rrect(tx, cy, tw, 4, 2, 0x66000000);
            if (full > 0.002f) {
                float at = Math.max(4, tw * full);
                g.rrect(tx, cy, at, 4, 2, Ui.mix(hue, Ui.WHITE, 0.12f));
                g.glow(tx + at - 2, cy + 2, 14, 9, Ui.fade(Ui.mix(hue, Ui.WHITE, 0.5f), 0.55f));
            }
            cy += 12;
        } else {
            g.rrect(tx, cy, tw, 34, 8, 0x66000000);
            g.textMid(g.fit(s.isLocal() ? Lang.t("Gra w Twojej sieci", "In your network") : dead ? s.label == null ? Lang.t("Serwer nie odpowiada", "The server is not responding") : s.label.getString() : Lang.t("Sprawdzam serwer…", "Checking the server…"), Weight.MEDIUM, 1, tw - 20), tx + 10, cy + 17, Weight.MEDIUM, 1, dead ? 0xFFE5907F : Ui.TEXT2);
            cy += 46;
        }
        if (known && !low && s.label != null && !s.label.getString().isBlank() && cy + 34 < bottom - 74) {
            float k = part(4), down = (1 - k) * 12;
            g.setAlpha(was * k);
            g.rrect(tx, cy + down, tw, 32, 8, 0x66000000);
            whole(s.label, tx + 9, cy + 6 + down, tw - 18, 0.95f);
            cy += 40;
        }
        var sample = s.playerListSummary;
        if (known && sample != null && !sample.isEmpty() && cy + 26 < bottom - 74) {
            g.setAlpha(was * part(5));
            // many servers write a notice where the names of players belong
            boolean names = sample.stream().allMatch(t -> t.getString().strip().matches("\\.?\\w{2,20}|.*…|\\.\\.\\..*|.* \\d+ .*"));
            g.textMid(names ? Lang.t("Teraz w grze", "Now in game") : Lang.t("Od serwera", "From the server"), tx, cy + 5, Weight.MEDIUM, 0.9f, Ui.TEXT3);
            cy += 13;
            float px = tx;
            int n = 0;
            for (var t : sample) {
                String who = g.fit(t.getString().replaceAll("§.", "").strip(), Weight.MEDIUM, 0.88f, tw - 12);
                if (who.isEmpty()) continue;
                float pw = g.textWidth(who, Weight.MEDIUM, 0.88f) + 12;
                if (px + pw > tx + tw) { px = tx; cy += 17; }
                if (cy + 14 > bottom - 74) break;
                g.setAlpha(was * part(5 + n++ / 2));
                g.rrect(px, cy, pw, 14, 7, 0xFF24262F);
                g.textMid(who, px + 6, cy + 7, Weight.MEDIUM, 0.88f, 0xFFD0D2DB);
                px += pw + 4;
            }
        }
        g.setAlpha(was);
        main(Lang.t("Dołącz", "Join"), tx, bottom - 36, tw, () -> join(s));
        if (s.isLocal()) return;
        float row = bottom - 64;
        boolean sure = deleting == s && System.nanoTime() - deleteAt < 4e9;
        float left = button(Icon.TRASH, sure ? Lang.t("Na pewno?", "Sure?") : Lang.t("Usuń", "Delete"), tx + tw, row, false, () -> delete(s));
        left = button(Icon.EDIT, Lang.t("Edytuj", "Edit"), left - 6, row, false, () -> edit(s));
        if (left < tx + 50 || !movable(s)) return;
        for (int d = -1; d <= 1; d += 2) {
            float bx = tx + (d < 0 ? 0 : 25);
            int by = d;
            g.rrect(bx, row, 22, 22, 7, over(bx, row, 22, 22) ? Ui.FIELD_HOVER : Ui.FIELD);
            g.icon(d < 0 ? Icon.CHEVRON_UP : Icon.CHEVRON_DOWN, bx + 11, row + 11, 11, Ui.TEXT);
            hit(bx, row, 22, 22, b -> move(by));
        }
    }

    @Override
    public boolean keyPressed(KeyInput in) {
        if (!typing && in.key() == GLFW.GLFW_KEY_F5) { refresh(); return true; }
        if (!typing && in.key() == GLFW.GLFW_KEY_DELETE && chosen != null && !chosen.isLocal()) { delete(chosen); return true; }
        return super.keyPressed(in);
    }
}
