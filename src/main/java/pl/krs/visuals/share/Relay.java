package pl.krs.visuals.share;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.SmallResponse;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Tells our own page what the player wears and asks what the players around wear. It never touches the connection with the game server.
 * One small request every several seconds, only while the effect that uses it is on and the player is on a server.
 * What the page says is not simply believed: the look of a Mojang account counts only with its owner's signature ({@link Proof}).
 */
public final class Relay {
    private static final String HOME = "https://api.krusejd.pl";
    private static final int MOST_ASKED = 80, MOST_BYTES = 900_000;
    /** New for every start of the game; it proves that the entry on the page is ours to change. */
    private static final String KEY = key();

    private static HttpClient http;
    private static Room room;
    private static UUID me;
    private static String told = "", wanted = "", toldEmote = "";
    private static java.util.concurrent.CompletableFuture<java.util.Optional<net.minecraft.network.encryption.PlayerKeyPair>> keys;
    private static JsonArray proof;
    private static String proven;
    private static long provenAt, keysAt;
    /** Looks with a bad signature, so that they are not checked again and again. */
    private static final Set<String> FALSE = new HashSet<>();
    private static long wantedAt, sentAt, nextAt, sampleAt;
    private static boolean busy, shown;
    private static int failures;
    /** Players the page was asked about, with the version of what it said ("" when it knows nobody like that). */
    private static final Map<UUID, String> KNOWN = new HashMap<>();
    /** Answers to a question from another server come too late. */
    private static int visit, sentBefore = -1;

    private Relay() {}

    public enum State { ALONE, WAITING, ON, UNSIGNED, FAILING }

    public static State state() { return room == null ? State.ALONE : failures > 0 ? State.FAILING : sentAt == 0 || busy && KNOWN.isEmpty() ? State.WAITING : shown && Proof.needed(me) && proof == null ? State.UNSIGNED : State.ON; }

    private static String key() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /** Only the tests on one computer may use another page. */
    private static String home() {
        String other = System.getProperty("krs.api");
        return other != null && FabricLoader.getInstance().isDevelopmentEnvironment() ? other : HOME;
    }

    /**
     * Called every tick while the effect is on.
     * @param describe   what to show the others, null to stay unseen
     * @param listen gets the look of a player, null when they show nothing (any more)
     */
    public static void tick(java.util.function.Supplier<JsonObject> describe, BiConsumer<UUID, JsonObject> listen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) return;
        long t = System.currentTimeMillis();
        // Keep polling deadlines, but do not rebuild all cosmetic settings twenty times a second.
        if (t < sampleAt && t < nextAt) return;
        sampleAt = t + 200;
        Room now = here(mc);
        if (now == null) { if (room != null) stop(); return; }
        if (!now.equals(room) || !mc.player.getUuid().equals(me)) {
            stop();
            room = now;
            me = mc.player.getUuid();
            nextAt = System.currentTimeMillis() + 1500; // whoever is around has to appear first
        }
        if (busy) return;
        // In single player, during backoff and immediately after a send no look can be sent.
        if (t < nextAt && (failures != 0 || sentAt == 0 || t - sentAt <= 1000)) return;
        JsonObject look = describe == null ? null : describe.get();
        String text = look == null ? "" : look.toString();
        if (!text.equals(wanted)) { wanted = text; wantedAt = t; }
        boolean changed = !wanted.equals(told) && t - wantedAt > 1200, someoneNew = false;
        // an emote is over before a usual question comes round
        String emote = look != null && look.has("emote") ? look.get("emote").toString() : "";
        boolean urgent = !emote.equals(toldEmote);
        if (!urgent && t < nextAt && t - sentAt <= 3000) return;
        List<UUID> around = around(mc);
        for (UUID u : around) if (!KNOWN.containsKey(u)) { someoneNew = true; break; }
        if (t < nextAt && !(failures == 0 && sentAt > 0 && (urgent && t - sentAt > 1000 || t - sentAt > 3000 && (changed || someoneNew)))) return;
        Set<UUID> near = new HashSet<>(around);
        KNOWN.keySet().removeIf(u -> { if (near.contains(u)) return false; listen.accept(u, null); return true; });
        toldEmote = emote;
        send(mc, look, around, listen);
    }

    /** The signature under what we wear; null while there is none, then only players without a Mojang account can see it. */
    private static JsonArray proof(MinecraftClient mc, String text) {
        if (!Proof.needed(me)) return null;
        long t = System.currentTimeMillis();
        if (proof != null && text.equals(proven) && t - provenAt < Proof.FRESH.toMillis()) return proof;
        // the game keeps the keys and renews them itself
        if (keys == null || keys.isDone() && t - keysAt > 60_000) { keys = mc.getProfileKeys().fetchKeyPair(); keysAt = t; }
        try {
            var pair = keys.isDone() ? keys.getNow(java.util.Optional.empty()).orElse(null) : null;
            if (pair == null) return proof = null;
            JsonArray made = Proof.make(pair, room.id(me), text, java.time.Instant.now());
            Room.Id id = room.id(me);
            if (!Proof.holds(mc.getApiServices().serviceSignatureVerifier(), me, id.byAddress(), id.byNumber(), text, made, java.time.Instant.now())) {
                if (FALSE.add("own")) KrsVisuals.LOGGER.warn("KRS shared effects: the key of this account is not valid, others will not see the effects");
                return proof = null;
            }
            proven = text;
            provenAt = t;
            return proof = made;
        } catch (RuntimeException e) {
            KrsVisuals.LOGGER.warn("KRS shared effects: no signature ({})", e.toString());
            return proof = null;
        }
    }

    /** Takes the first of the looks offered for this player that is really theirs; null when none is. */
    private static JsonObject choose(MinecraftClient mc, UUID u, JsonArray offers) {
        // Two room IDs, at most four offers per ID. Match the size limits of api/index.php.
        if (offers.size() > 8) return null;
        Room.Id id = room.id(u);
        for (JsonElement e : offers) try {
            JsonObject o = e.getAsJsonObject();
            String ver = o.get("ver").getAsString(), text = o.get("text").getAsString();
            if (ver.length() != 12 || !hex(ver) || text.length() > 6000) continue;
            if (Proof.needed(u)) {
                String a = o.getAsJsonArray("id").get(0).getAsString(), b = o.getAsJsonArray("id").get(1).getAsString();
                if (a.length() != 32 || b.length() != 32 || !hex(a) || !hex(b)) continue;
                if (!a.equals(id.byAddress()) && !b.equals(id.byNumber()) || FALSE.contains(u + ver) || !o.get("proof").isJsonArray()) continue;
                if (!Proof.holds(mc.getApiServices().serviceSignatureVerifier(), u, a, b, text, o.getAsJsonArray("proof"), java.time.Instant.now())) {
                    if (FALSE.size() < 2000) FALSE.add(u + ver);
                    continue;
                }
            }
            JsonObject look = Bounded.json(text).getAsJsonObject();
            KNOWN.put(u, ver);
            return look;
        } catch (RuntimeException ex) { /* nonsense: the next one */ }
        return null;
    }

    private static boolean hex(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    private static Room here(MinecraftClient mc) {
        String test = System.getProperty("krs.api.room");
        if (test != null && FabricLoader.getInstance().isDevelopmentEnvironment()) return Room.of(test, null);
        var entry = mc.getCurrentServerEntry();
        return entry == null || mc.isInSingleplayer() ? null : Room.of(entry.address, mc.getNetworkHandler().getConnection().getAddress());
    }

    /** The nearest players; figures made by the server (their UUID is of the second kind) wear nothing. */
    private static List<UUID> around(MinecraftClient mc) {
        List<AbstractClientPlayerEntity> all = new ArrayList<>();
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) if (p != mc.player && p.getUuid().version() != 2) all.add(p);
        if (all.size() > MOST_ASKED) all.sort(Comparator.comparingDouble(p -> p.squaredDistanceTo(mc.player)));
        return all.stream().limit(MOST_ASKED).map(AbstractClientPlayerEntity::getUuid).toList();
    }

    private static void send(MinecraftClient mc, JsonObject look, List<UUID> around, BiConsumer<UUID, JsonObject> listen) {
        JsonObject q = new JsonObject();
        q.addProperty("v", 2);
        if (look != null) {
            JsonObject mine = own();
            mine.addProperty("text", wanted);
            JsonArray signed = proof(mc, wanted);
            if (signed != null) mine.add("proof", signed);
            q.add("me", mine);
        } else if (shown) leave();
        JsonArray ask = new JsonArray();
        for (UUID u : around) {
            Room.Id id = room.id(u);
            JsonArray one = new JsonArray();
            one.add(id.byAddress());
            one.add(id.byNumber());
            one.add(KNOWN.getOrDefault(u, ""));
            ask.add(one);
        }
        q.add("ask", ask);
        String sending = wanted;
        int from = visit;
        busy = true;
        sentAt = System.currentTimeMillis();
        shown = look != null;
        post("/v2/sync", q).whenComplete((r, error) -> mc.execute(() -> {
            if (from != visit) return;
            busy = false;
            try {
                if (error != null) throw new IOException(error.getMessage());
                JsonArray looks = r.getAsJsonArray("looks");
                if (looks.size() != around.size()) throw new IOException("answer of another size");
                for (int i = 0; i < looks.size(); i++) {
                    JsonElement e = looks.get(i);
                    UUID u = around.get(i);
                    JsonObject worn = e.isJsonArray() ? choose(mc, u, e.getAsJsonArray()) : null;
                    if (worn != null) listen.accept(u, worn);
                    else if (e.isJsonNull() || e.isJsonArray()) { if (!"".equals(KNOWN.put(u, ""))) listen.accept(u, null); }
                    else KNOWN.putIfAbsent(u, ""); // a number: nothing has changed, or the answer was full
                }
                if (sentBefore != visit) {
                    sentBefore = visit;
                    long worn = KNOWN.values().stream().filter(v -> !v.isEmpty()).count();
                    KrsVisuals.LOGGER.info("KRS shared effects: connected, {} players around, {} with effects, own {}", around.size(), worn, !shown ? "hidden" : Proof.needed(me) && proof == null ? "without a signature" : "shown");
                }
                told = sending;
                failures = 0;
                nextAt = System.currentTimeMillis() + 1000L * Math.max(2, Math.min(120, r.has("next") ? r.get("next").getAsInt() : 10));
            } catch (Exception e) {
                failures = Math.min(6, failures + 1);
                nextAt = System.currentTimeMillis() + Math.min(300_000, 7_500L << failures);
                if (failures == 1) KrsVisuals.LOGGER.warn("KRS shared effects: {}", e.toString());
            }
        }));
    }

    private static JsonObject own() {
        Room.Id id = room.id(me);
        JsonObject o = new JsonObject();
        JsonArray ids = new JsonArray();
        ids.add(id.byAddress());
        ids.add(id.byNumber());
        o.add("id", ids);
        o.addProperty("key", KEY);
        return o;
    }

    private static void leave() {
        JsonObject q = new JsonObject();
        q.addProperty("v", 2);
        q.add("me", own());
        post("/v2/leave", q); // without it the entry goes by itself after a minute
        shown = false;
    }

    /** Off the server, or the effect was switched off: the entry on the page is removed and all is forgotten. */
    public static void stop() {
        if (room != null && shown) leave();
        room = null;
        me = null;
        told = wanted = toldEmote = "";
        proof = null;
        proven = null;
        keys = null;
        keysAt = provenAt = 0;
        FALSE.clear();
        sentAt = sampleAt = nextAt = wantedAt = 0;
        failures = 0;
        busy = false;
        visit++;
        KNOWN.clear();
    }

    private static java.util.concurrent.CompletableFuture<JsonObject> post(String path, JsonObject body) {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
        HttpRequest r = HttpRequest.newBuilder(URI.create(home() + path)).timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json").header("User-Agent", "krs-visuals/" + KrsVisuals.VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return SmallResponse.async(http, r, MOST_BYTES).thenApply(a -> {
            if (a.statusCode() != 200) throw new java.io.UncheckedIOException(new IOException("answer " + a.statusCode()));
            return Bounded.json(new String(a.body(), StandardCharsets.UTF_8)).getAsJsonObject();
        });
    }
}
