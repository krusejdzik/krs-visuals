package pl.krs.visuals.effect;

import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.mixin.SkinRemapInvoker;
import pl.krs.visuals.util.Bounded;
import pl.krs.visuals.util.Lang;
import pl.krs.visuals.util.Png;
import pl.krs.visuals.util.SmallResponse;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Skins from config/krsvisuals-skiny, and those that players put under their nick on Ely.by. Pictures only; nothing is sent to the game server. */
public final class Skins {
    public record Skin(String name, Identifier id, boolean slim) {}
    private record Found(byte[] png, Boolean slim) {}

    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("krsvisuals-skiny");
    private static final int MOST_ASKED = 200, MOST_BYTES = 200_000;
    private static final Set<String> HOSTS = Set.of("ely.by", "textures.minecraft.net");
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "krs-skins"); t.setDaemon(true); return t; });

    private static volatile List<Skin> list = List.of();
    private static volatile Map<String, Skin> byName = Map.of();
    private static final Map<String, Skin> online = new ConcurrentHashMap<>();
    private static final Set<String> asked = ConcurrentHashMap.newKeySet();
    private static String seen = "";
    private static int count;
    private static volatile String notice = "";
    private static volatile long noticeAt = System.nanoTime() - 60_000_000_000L;
    private static HttpClient http;

    private Skins() {}

    public static List<Skin> list() { return list; }
    static Skin named(String name) { return byName.get(name.toLowerCase(Locale.ROOT)); }
    public static String notice() { return System.nanoTime() - noticeAt < 6_000_000_000L ? notice : ""; }
    private static void say(String s) { notice = s; noticeAt = System.nanoTime(); }

    // ------------------------------------------------------------------ the folder

    private static boolean png(Path p) { return p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png") && Files.isRegularFile(p, java.nio.file.LinkOption.NOFOLLOW_LINKS); }
    private static String stem(Path p) { String n = p.getFileName().toString(); return n.substring(0, n.length() - 4); }

    public static void refresh() { WORK.execute(Skins::scan); }

    private static void scan() {
        try {
            Files.createDirectories(DIR);
            List<Path> files;
            try (Stream<Path> all = Files.list(DIR)) { files = all.filter(Skins::png).sorted().limit(300).toList(); }
            StringBuilder key = new StringBuilder("*");
            for (Path f : files) key.append(f).append(Files.size(f)).append(Files.getLastModifiedTime(f).toMillis()).append('\n');
            if (key.toString().equals(seen)) return;
            List<Skin> out = new ArrayList<>();
            Map<String, Skin> names = new HashMap<>();
            for (Path f : files) {
                if (Files.size(f) > MOST_BYTES) continue;
                try {
                    Skin s = load(stem(f), Bounded.read(f, MOST_BYTES), null);
                    out.add(s);
                    names.put(s.name.toLowerCase(Locale.ROOT), s);
                } catch (IOException | RuntimeException e) {
                    KrsVisuals.LOGGER.warn("KRS skin {}: {}", f.getFileName(), e.toString());
                }
            }
            List<Skin> old = list;
            list = List.copyOf(out);
            byName = names;
            seen = key.toString();
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.execute(() -> old.forEach(s -> mc.getTextureManager().destroyTexture(s.id)));
        } catch (IOException | RuntimeException e) {
            KrsVisuals.LOGGER.warn("KRS skins: {}", e.toString());
        }
    }

    /** slim is null when nobody says which arms the skin has; then the empty columns beside a thin arm tell. */
    private static Skin load(String name, byte[] png, Boolean slim) throws IOException {
        NativeImage raw = Png.skin(png);
        boolean thin = slim != null ? slim : raw.getHeight() == 64 && raw.getWidth() == 64 && (raw.getColorArgb(54, 24) >>> 24) == 0 && (raw.getColorArgb(55, 30) >>> 24) == 0;
        NativeImage img = SkinRemapInvoker.krs$remap(raw, name);
        Identifier id = Identifier.of(KrsVisuals.MOD_ID, "skin/" + count++);
        MinecraftClient mc = MinecraftClient.getInstance();
        // used only once the texture is there
        mc.submit(() -> mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "krs skin", img))).join();
        return new Skin(name, id, thin);
    }

    /** Copies pictures into the folder; done gets the name of the first one. */
    public static void add(List<Path> from, Consumer<String> done) {
        WORK.execute(() -> {
            String first = null;
            int bad = 0;
            for (Path f : from) {
                try {
                    if (!png(f) || Files.size(f) > MOST_BYTES) { bad++; continue; }
                    byte[] data = Bounded.read(f, MOST_BYTES);
                    check(data);
                    Files.createDirectories(DIR);
                    Path to = DIR.resolve(f.getFileName().toString());
                    String n = stem(f);
                    for (int i = 2; Files.exists(to) && Files.mismatch(f, to) >= 0; i++) to = DIR.resolve(n + " (" + i + ").png");
                    if (!Files.exists(to)) Files.write(to, data, java.nio.file.StandardOpenOption.CREATE_NEW);
                    if (first == null) first = stem(to);
                } catch (IOException | RuntimeException e) {
                    bad++;
                }
            }
            scan();
            say(first == null ? Lang.t("Skórka musi być plikiem PNG 64×64", "Skin must be a 64×64 PNG file") : bad > 0 ? Lang.t("Dodano, pominięto: ", "Added, skipped: ") + bad : Lang.t("Dodano skórkę", "Skin added"));
            String name = first;
            if (name != null) MinecraftClient.getInstance().execute(() -> done.accept(name));
        });
    }

    private static void check(byte[] png) throws IOException {
        try (NativeImage i = Png.skin(png)) {
            if (i.getWidth() != 64 || i.getHeight() != 64 && i.getHeight() != 32) throw new IOException("size");
        }
    }

    // ------------------------------------------------------------------ the network, only when the player wants it

    private static boolean nick(String s) { return s.matches("[A-Za-z0-9_]{2,16}"); }

    /** The skin somebody has under this nick on Ely.by, or null until (and unless) there is one. Every nick is asked about once. */
    static Skin online(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        Skin s = online.get(key);
        if (s == null && nick(name) && asked.size() < MOST_ASKED && asked.add(key)) WORK.execute(() -> {
            try {
                Found f = ely(name);
                if (f != null) online.put(key, load(name, f.png, f.slim));
            } catch (Exception e) {
                KrsVisuals.LOGGER.info("KRS skins: nothing for a player, {}", e.toString());
            }
        });
        return s;
    }

    /** Puts the skin used under this nick into the folder: first Ely.by, then the official one. */
    public static void fetch(String name, Consumer<String> done) {
        if (!nick(name)) { say(Lang.t("To nie jest poprawny nick", "That is not a valid username")); return; }
        say(Lang.t("Szukam skórki…", "Looking for skin…"));
        WORK.execute(() -> {
            try {
                Found f = ely(name);
                if (f == null) f = official(name);
                if (f == null) { say(Lang.t("Nie ma skórki dla: ", "No skin for: ") + name); return; }
                check(f.png);
                String file = name + " (pobrana)";
                Files.createDirectories(DIR);
                Bounded.write(DIR.resolve(file + ".png"), f.png);
                scan();
                say(Lang.t("Pobrano skórkę: ", "Downloaded skin: ") + name);
                MinecraftClient.getInstance().execute(() -> done.accept(file));
            } catch (Exception e) {
                KrsVisuals.LOGGER.warn("KRS skins: {}", e.toString());
                say(Lang.t("Nie udało się pobrać skórki", "Could not download the skin"));
            }
        });
    }

    private static JsonObject json(byte[] b) { return Bounded.json(new String(b, StandardCharsets.UTF_8)).getAsJsonObject(); }

    private static Found ely(String name) throws Exception {
        byte[] b = get("https://skinsystem.ely.by/textures/" + name);
        return b == null ? null : picture(json(b));
    }

    private static Found official(String name) throws Exception {
        byte[] b = get("https://api.mojang.com/users/profiles/minecraft/" + name);
        if (b == null) return null;
        String id = json(b).get("id").getAsString();
        if (!id.matches("[0-9a-f]{32}") || (b = get("https://sessionserver.mojang.com/session/minecraft/profile/" + id)) == null) return null;
        for (var p : json(b).getAsJsonArray("properties")) {
            JsonObject o = p.getAsJsonObject();
            if (o.get("name").getAsString().equals("textures")) return picture(json(Base64.getDecoder().decode(o.get("value").getAsString())).getAsJsonObject("textures"));
        }
        return null;
    }

    private static Found picture(JsonObject textures) throws Exception {
        if (!textures.has("SKIN")) return null;
        JsonObject skin = textures.getAsJsonObject("SKIN");
        URI at = URI.create(skin.get("url").getAsString());
        if (at.getHost() == null || !HOSTS.contains(at.getHost()) || at.getRawUserInfo() != null
                || !("http".equals(at.getScheme()) || "https".equals(at.getScheme())) || at.getRawPath().isEmpty()) return null;
        byte[] png = get("https://" + at.getHost() + at.getRawPath());
        boolean slim = skin.has("metadata") && skin.get("metadata").isJsonObject() && skin.getAsJsonObject("metadata").has("model") && skin.getAsJsonObject("metadata").get("model").getAsString().equals("slim");
        return png == null ? null : new Found(png, slim ? Boolean.TRUE : null);
    }

    private static byte[] get(String url) throws IOException, InterruptedException {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).header("User-Agent", "Mozilla/5.0").build();
        var answer = SmallResponse.get(http, request, MOST_BYTES);
        return answer.statusCode() == 200 && answer.body().length > 0 ? answer.body() : null;
    }
}
