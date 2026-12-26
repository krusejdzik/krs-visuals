package pl.krs.visuals.share;

import com.google.gson.JsonArray;
import com.google.gson.JsonPrimitive;
import net.minecraft.network.encryption.PlayerKeyPair;
import net.minecraft.network.encryption.PlayerPublicKey;
import net.minecraft.network.encryption.SignatureVerifier;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Nobody can dress a Mojang account but its owner: not another player, not somebody who took over our page. */
class ProofTest {
    private static final UUID ME = UUID.fromString("0a1b2c3d-1111-4222-8333-444455556666"), OTHER = UUID.fromString("0a1b2c3d-1111-4222-8333-444455557777");
    private static final Instant NOW = Instant.ofEpochSecond(1_800_000_000L);
    private static final Room.Id ID = new Room.Id("aa", "bb");
    private static final String LOOK = "{\"hat\":{\"Hat\":\"Witch\"}}";

    private static KeyPair rsa(int bits) throws Exception { KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(bits); return g.generateKeyPair(); }

    /** What Mojang does for an account: signs its number, the end of the key and the key. */
    private static PlayerKeyPair account(KeyPair mojang, UUID who, Instant ends) throws Exception {
        KeyPair own = rsa(2048);
        byte[] k = own.getPublic().getEncoded();
        Signature s = Signature.getInstance("SHA1withRSA");
        s.initSign(mojang.getPrivate());
        s.update(ByteBuffer.allocate(24 + k.length).putLong(who.getMostSignificantBits()).putLong(who.getLeastSignificantBits()).putLong(ends.toEpochMilli()).put(k).array());
        return new PlayerKeyPair(own.getPrivate(), new PlayerPublicKey(new PlayerPublicKey.PublicKeyData(ends, own.getPublic(), s.sign())), ends);
    }

    @Test
    void onlyTheOwnerCanSign() throws Exception {
        KeyPair mojang = rsa(2048);
        SignatureVerifier v = SignatureVerifier.create(mojang.getPublic(), "SHA1withRSA");
        PlayerKeyPair mine = account(mojang, ME, NOW.plus(Duration.ofHours(40)));
        JsonArray p = Proof.make(mine, ID, LOOK, NOW);
        assertTrue(Proof.holds(v, ME, "aa", "bb", LOOK, p, NOW.plusSeconds(60)));
        assertFalse(Proof.holds(v, OTHER, "aa", "bb", LOOK, p, NOW), "somebody else's account");
        assertFalse(Proof.holds(v, ME, "aa", "cc", LOOK, p, NOW), "another server");
        assertFalse(Proof.holds(v, ME, "aa", "bb", LOOK.replace("Witch", "Top hat"), p, NOW), "a changed look");
        assertFalse(Proof.holds(v, ME, "aa", "bb", LOOK, p, NOW.plus(Duration.ofHours(25))), "an old look");
        assertFalse(Proof.holds(SignatureVerifier.create(rsa(2048).getPublic(), "SHA1withRSA"), ME, "aa", "bb", LOOK, p, NOW), "a key Mojang did not give");
        assertFalse(Proof.holds(null, ME, "aa", "bb", LOOK, p, NOW), "Mojang's key is not known");
        for (int i = 0; i < 5; i++) {
            JsonArray broken = p.deepCopy();
            broken.set(i, i == 0 || i == 3 ? new JsonPrimitive(p.get(i).getAsLong() + 1) : new JsonPrimitive("QUJD"));
            assertFalse(Proof.holds(v, ME, "aa", "bb", LOOK, broken, NOW), "part " + i);
        }
        assertFalse(Proof.holds(v, ME, "aa", "bb", LOOK, new JsonArray(), NOW));
        JsonArray over = Proof.make(account(mojang, ME, NOW.minus(Duration.ofHours(30))), ID, LOOK, NOW);
        assertFalse(Proof.holds(v, ME, "aa", "bb", LOOK, over, NOW), "a key that ended");
    }

    @Test
    void onlyMojangAccountsHaveKeys() {
        assertTrue(Proof.needed(ME));
        assertFalse(Proof.needed(UUID.nameUUIDFromBytes("OfflinePlayer:Kasia".getBytes())));
    }
}
