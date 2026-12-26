package pl.krs.visuals.share;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * The game server two players share, as they both can name it without telling anybody: only hashes of the place and a player's UUID leave
 * the computer. There are two names, because one may have typed a domain and the other a number: the typed address and the one it led to.
 */
public record Room(String address, String number) {
    public record Id(String byAddress, String byNumber) {}

    /** Null when there is nothing to meet at: a world of one's own. */
    static Room of(String typed, SocketAddress led) {
        if (typed == null || typed.isBlank()) return null;
        String a = plain(typed), n = a;
        if (led instanceof InetSocketAddress s) {
            InetAddress ip = s.getAddress();
            if (ip != null) n = ip.getHostAddress() + ":" + s.getPort();
        }
        return new Room(a, n);
    }

    /** "MC.Serwer.pl.:25565" and "mc.serwer.pl" are the same place. */
    static String plain(String typed) {
        String s = typed.strip().toLowerCase(Locale.ROOT);
        if (s.endsWith(":25565")) s = s.substring(0, s.length() - 6);
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public Id id(UUID player) { return new Id(hash("a", address, player), hash("n", number, player)); }

    private static String hash(String kind, String place, UUID player) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("krs-visuals|" + kind + "|" + place + "|" + player).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 16);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
