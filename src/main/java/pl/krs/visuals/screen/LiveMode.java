package pl.krs.visuals.screen;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import pl.krs.visuals.gui.LiveNameScreen;
import pl.krs.visuals.gui.SettingsScreen;
import pl.krs.visuals.module.Category;
import pl.krs.visuals.module.Module;
import pl.krs.visuals.setting.ActionSetting;
import pl.krs.visuals.setting.BoolSetting;
import pl.krs.visuals.setting.TextSetting;
import pl.krs.visuals.util.Cover;
import pl.krs.visuals.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * For streams and recordings: keeps the player's own coordinates, nick and passwords off this screen. It only takes things away from the picture;
 * what is typed goes to the server unchanged, and the others still see the real nick.
 */
public class LiveMode extends Module {
    public static final String USUAL = "NickProtect";
    public static final int LONGEST = 24;
    /** The first words of commands that take a password, as the common login plugins have them. */
    private static final Set<String> SECRET = Set.of("login", "l", "log", "zaloguj", "logowanie", "register", "reg", "rejestracja", "zarejestruj", "unregister", "wyrejestruj",
            "changepassword", "changepass", "changepw", "cp", "zmienhaslo", "zmianahasla", "haslo", "hasło", "password", "passwd", "pass", "authme", "2fa", "totp", "pin", "premium", "email", "recovery", "logout");

    private final BoolSetting place = add(new BoolSetting("Hide my coordinates", true));
    private final BoolSetting nick = add(new BoolSetting("Hide my nick", true));
    private final TextSetting name = add(new TextSetting("Nick shown instead", USUAL, LONGEST));
    private final ActionSetting choose = add(new ActionSetting("Instead of my nick", "Change", () -> mc.setScreen(new LiveNameScreen(new SettingsScreen()))) {
        @Override public String getLabel() { return shownName(); }
    }.when(nick::isOn));
    private final BoolSetting passwords = add(new BoolSetting("Hide passwords", true));

    /** Set while it is on; asked for every text of every picture. */
    private static LiveMode on;
    private Cover cover;
    private String covered = "";
    private boolean known;

    public LiveMode() { super("LiveMode", "For streams and recordings: hides your coordinates, nick and passwords on your screen. Other players still see your real nick.", Category.SCREEN); }

    public String shownName() { return name.get().isBlank() ? USUAL : name.get(); }
    public void showName(String s) { name.set(s.strip()); }

    @Override protected void onEnable() { on = this; fresh(); }
    @Override protected void onDisable() { forgetEcho(); on = null; again(); }
    @Override public void onTick() {
        fresh();
        if (sent != null && (!guards() || System.nanoTime() - sentAt > ECHO)) forgetEcho();
    }

    /** After a change of the nick or of what stands for it. */
    private void fresh() {
        String now = nick.isOn() ? mc.getSession().getUsername() + "\n" + shownName() : "";
        if (known && now.equals(covered)) return;
        known = true;
        covered = now;
        cover = now.isEmpty() ? null : new Cover(mc.getSession().getUsername(), shownName());
        again();
    }

    /** The chat keeps its lines already broken, so they have to be broken anew. */
    private static void again() { if (mc.inGameHud != null) mc.inGameHud.getChatHud().reset(); }

    @Override
    public String getNote() {
        return isEnabled() ? Lang.t("Włączony. Ukrywa rzeczy tylko na Twoim ekranie. Inni gracze nadal widzą Twój prawdziwy nick.", "On. It hides things only on your screen. Other players still see your real nick.") : null;
    }

    // ------------------------------------------------------------------ the nick, in every text the game draws

    private static Cover cover() { LiveMode m = on; return m == null ? null : m.cover; }
    public static boolean masksNick() { return cover() != null; }
    public static String text(String s) { Cover c = cover(); return c == null ? s : c.text(s); }
    public static OrderedText text(OrderedText t) { Cover c = cover(); return c == null ? t : c.text(t); }

    /** A message before it is broken into lines, so that a longer name does not run out of the chat. */
    public static StringVisitable text(StringVisitable t) {
        Cover c = cover();
        if (c == null) return t;
        String all = t.getString();
        if (all.equals(c.text(all)) || !c.text(on.shownName()).equals(on.shownName())) return t;
        List<Object[]> parts = new ArrayList<>();
        OrderedText shown = c.text((OrderedText) v -> {
            int[] i = {0};
            t.visit((Style s, String part) -> {
                part.codePoints().forEach(p -> v.accept(i[0]++, s, p));
                return Optional.empty();
            }, Style.EMPTY);
            return true;
        });
        shown.accept((i, s, p) -> {
            if (parts.isEmpty() || !s.equals(parts.getLast()[0])) parts.add(new Object[]{s, new StringBuilder()});
            ((StringBuilder) parts.getLast()[1]).appendCodePoint(p);
            return true;
        });
        MutableText out = Text.empty();
        for (Object[] p : parts) out.append(Text.literal(p[1].toString()).setStyle((Style) p[0]));
        return out;
    }

    // ------------------------------------------------------------------ the coordinates

    public static boolean hidesPlace() { LiveMode m = on; return m != null && m.place.isOn(); }

    // ------------------------------------------------------------------ passwords

    /** Whether this is a command with a password, as far as it has been typed. */
    static boolean secret(String typed) {
        String s = typed.stripLeading();
        if (!s.startsWith("/")) return false;
        int end = firstSpace(s);
        if (end >= s.length()) return false;
        String word = s.substring(1, end).toLowerCase(Locale.ROOT);
        return SECRET.contains(word.substring(word.indexOf(':') + 1));
    }

    private static int firstSpace(String whole) {
        int i = Math.max(0, whole.indexOf('/'));
        while (i < whole.length() && !Character.isWhitespace(whole.charAt(i))) i++;
        return i;
    }

    /** The visible piece of the text field, which begins at the letter first of the whole, with dots for the password. */
    static String dots(String whole, String piece, int first) {
        int from = firstSpace(whole) + 1;
        StringBuilder b = new StringBuilder(piece.length());
        for (int i = 0; i < piece.length(); i++) b.append(first + i < from || piece.charAt(i) == ' ' ? piece.charAt(i) : '•');
        return b.toString();
    }

    private static boolean guards() { LiveMode m = on; return m != null && m.passwords.isOn(); }

    /** What the chat field shows instead; null when it may show what is typed. */
    public static OrderedText typed(String whole, String piece, int first) {
        return guards() && mc.currentScreen instanceof ChatScreen && secret(whole) ? OrderedText.styledForwardsVisitedString(dots(whole, piece, first), Style.EMPTY) : null;
    }
    /** The hints above the field repeat what is typed. */
    public static boolean hidesHints(String whole) { return guards() && secret(whole); }

    private static final long ECHO = 10_000_000_000L;
    private static long sentAt = Long.MIN_VALUE / 2;
    private static char[] sent;

    public static void forgetEcho() {
        if (sent != null) java.util.Arrays.fill(sent, (char) 0);
        sent = null;
    }

    public static void sent(String message) {
        if (!guards() || !secret(message)) return;
        forgetEcho();
        sentAt = System.nanoTime();
        int from = firstSpace(message) + 1;
        sent = new char[message.length() - from];
        message.getChars(from, message.length(), sent, 0);
    }

    /** A server without such a command repeats it in red, also when only its end fits. */
    public static Text heard(Text t) {
        if (sent == null) return t;
        if (!guards() || System.nanoTime() - sentAt > ECHO) { forgetEcho(); return t; }
        return repeats(t.getString(), sent) ? Text.literal("•••••").setStyle(t.getStyle()) : t;
    }

    /** Match a server echo without making additional immutable copies of the arguments. */
    static boolean repeats(String said, char[] arguments) {
        if (said.contains("<--[")) return true;
        for (int start = 0; start < arguments.length; ) {
            int end = start;
            while (end < arguments.length && !Character.isWhitespace(arguments[end])) end++;
            int size = end - start;
            if (size > 2) {
                for (int at = 0; at + size <= said.length(); at++) {
                    int i = 0;
                    while (i < size && said.charAt(at + i) == arguments[start + i]) i++;
                    if (i == size) return true;
                }
            }
            start = end + 1;
        }
        return false;
    }
}
