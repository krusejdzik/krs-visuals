package pl.krs.visuals.share;

import com.google.gson.JsonArray;
import net.minecraft.network.encryption.PlayerKeyPair;
import net.minecraft.network.encryption.PlayerPublicKey;
import net.minecraft.network.encryption.SignatureVerifier;
import net.minecraft.network.encryption.Signer;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Shows that a look comes from the owner of the account. Mojang gives every account a pair of keys for signing chat; the game has them already.
 * The look is signed with it, and the game of the one who watches checks both signatures itself. So neither another player nor somebody
 * who took over our page can dress a premium account. The private key never leaves the game, and no session or password is used.
 */
final class Proof {
    /** A signature is made anew after this time, and is worth nothing after twice as long. */
    static final Duration FRESH = Duration.ofHours(12);

    private Proof() {}

    /** Accounts of Mojang have numbers of the fourth kind; players without one get theirs from the nick, and there is nothing to check. */
    static boolean needed(UUID player) { return player.version() == 4; }

    /** The place is a part of it, so a look cannot be carried to another server. */
    private static byte[] words(String a, String b, long at, String look) {
        return ("krs-visuals look 2|" + a + "|" + b + "|" + at + "|" + look).getBytes(StandardCharsets.UTF_8);
    }

    static JsonArray make(PlayerKeyPair pair, Room.Id id, String look, Instant now) {
        PlayerPublicKey.PublicKeyData key = pair.publicKey().data();
        long at = now.getEpochSecond();
        byte[] signed = Signer.create(pair.privateKey(), "SHA256withRSA").sign(words(id.byAddress(), id.byNumber(), at, look));
        Base64.Encoder b = Base64.getEncoder();
        JsonArray out = new JsonArray();
        out.add(key.expiresAt().toEpochMilli());
        out.add(b.encodeToString(key.key().getEncoded()));
        out.add(b.encodeToString(key.keySignature()));
        out.add(at);
        out.add(b.encodeToString(signed));
        return out;
    }

    /** True when this player signed this look for this place not long ago. */
    static boolean holds(SignatureVerifier mojang, UUID player, String a, String b, String look, JsonArray proof, Instant now) {
        try {
            if (mojang == null || proof == null || proof.size() != 5) return false;
            for (int i = 0; i < 5; i++) {
                if (!proof.get(i).isJsonPrimitive()) return false;
                var field = proof.get(i).getAsJsonPrimitive();
                if (i == 0 || i == 3) {
                    if (!field.isNumber() || field.getAsString().length() > 20) return false;
                } else if (!field.isString() || field.getAsString().length() > 1000) return false;
            }
            Base64.Decoder d = Base64.getDecoder();
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(d.decode(proof.get(1).getAsString())));
            var data = new PlayerPublicKey.PublicKeyData(Instant.ofEpochMilli(proof.get(0).getAsLong()), key, d.decode(proof.get(2).getAsString()));
            if (data.expiresAt().plus(PlayerPublicKey.EXPIRATION_GRACE_PERIOD).isBefore(now)) return false;
            long at = proof.get(3).getAsLong();
            if (Math.abs(now.getEpochSecond() - at) > FRESH.toSeconds() * 2) return false;
            return PlayerPublicKey.verifyAndDecode(mojang, player, data).createSignatureInstance().validate(words(a, b, at, look), d.decode(proof.get(4).getAsString()));
        } catch (Exception e) { return false; }
    }
}
