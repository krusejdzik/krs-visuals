package pl.krs.visuals.update;

import com.google.gson.JsonObject;
import pl.krs.visuals.util.Bounded;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the list of versions says about the newest one, and the check of the author's signature. */
record Release(String version, String minecraft, String loader, int java, String notes) {
    /** Only the author has the other half of this key, and it is not on GitHub: scripts/Podpis.java. */
    static final String KEY = "MCowBQYDK2VwAyEAI/eVAiLYSWrPCDRtHnytP4Ju/i3rMkzKbt/SR3A66JM=";
    private static final Pattern NUMBER = Pattern.compile("(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})(-.+)?");

    /** Null when nothing has been released yet. */
    static Release read(String json) {
        JsonObject all = Bounded.json(json).getAsJsonObject();
        if (!all.get("released").getAsBoolean() || !all.get("release").isJsonObject()) return null;
        JsonObject needs = all.getAsJsonObject("requires"), r = all.getAsJsonObject("release");
        String version = r.get("version").getAsString();
        // the number becomes a part of an address and of a file name
        if (!stable(version)) throw new IllegalArgumentException("not a version: " + version);
        String notes = r.has("notes") && !r.get("notes").isJsonNull() ? r.get("notes").getAsString() : "";
        return new Release(version, needs.get("minecraft").getAsString(), needs.get("loaderVersion").getAsString(), needs.get("java").getAsInt(), notes);
    }

    static boolean stable(String version) {
        Matcher m = NUMBER.matcher(version);
        return m.matches() && m.group(4) == null;
    }

    /** Whether a is a later version than b; 1.1.0-nightly comes before 1.1.0. */
    static boolean newer(String a, String b) {
        Matcher x = NUMBER.matcher(plain(a)), y = NUMBER.matcher(plain(b));
        if (!x.matches() || !y.matches()) return false;
        for (int i = 1; i <= 3; i++) {
            int c = Integer.compare(Integer.parseInt(x.group(i)), Integer.parseInt(y.group(i)));
            if (c != 0) return c > 0;
        }
        return x.group(4) == null && y.group(4) != null;
    }

    private static String plain(String v) { return v.replaceFirst("\\+.*$", ""); }

    /** The words that are signed: another version or another file gives other words. */
    static byte[] words(String version, String sha256) { return ("krs-visuals\n" + version + "\n" + sha256 + "\n").getBytes(StandardCharsets.UTF_8); }

    /** The file .sig has two lines: SHA-256 of the mod and the signature. Gives the SHA-256, or null when the author did not sign it. */
    static String sha(String key, String version, String sig) {
        String[] rows = sig.strip().split("\\R");
        return rows.length == 2 && rows[0].matches("[0-9a-f]{64}") && signed(key, version, rows[0], rows[1]) ? rows[0] : null;
    }

    static boolean signed(String key, String version, String sha256, String signature) {
        try {
            PublicKey k = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(key)));
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(k);
            s.update(words(version, sha256));
            return s.verify(Base64.getDecoder().decode(signature.strip()));
        } catch (Exception e) {
            return false;
        }
    }
}
