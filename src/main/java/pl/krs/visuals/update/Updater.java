package pl.krs.visuals.update;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.effect.Theme;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.zip.ZipFile;

/**
 * New versions of the mod. After the game has started, one request asks for the number of the newest version. A newer file is
 * taken only from the releases of this repository, only with the author's signature, and only {@link Swap} puts it in place,
 * after the game has been closed. "Updates" in the Theme turns it all off.
 */
public final class Updater {
    /** NEWS: updated a moment ago. FOUND: can be fetched. PACK: needs a newer Fabric, so the installer. PAGE: another program looks after the files. */
    public enum State { NONE, NEWS, FOUND, FETCHING, READY, PACK, PAGE, FAILED }
    private enum Kind { FOLDER, LOOSE, MODRINTH }

    private static final String LIST = "https://krusejdzik.github.io/krs-visuals/api/latest.json", FILES = "https://github.com/krusejdzik/krs-visuals/releases/download/";
    public static final String PAGE = "https://github.com/krusejdzik/krs-visuals/releases/latest";
    private static final long MOST = 64L << 20;

    private static volatile State state = State.NONE;
    private static volatile String version = "", notes = "";
    private static volatile float part;
    private static Path mine;
    private static boolean told;

    private Updater() {}

    public static State state() { return state; }
    public static String version() { return version; }
    /** The list of changes, without the table of files under it. */
    public static String notes() { return notes; }
    /** How much of the file is here, 0 to 1. */
    public static float part() { return part; }
    /** True once: for the message in the corner when the start screen is not ours. */
    public static boolean tell() {
        if (told || state != State.READY && state != State.FOUND && state != State.PACK && state != State.PAGE) return false;
        return told = true;
    }

    public static void init() {
        FabricLoader loader = FabricLoader.getInstance();
        if (loader.isDevelopmentEnvironment()) return;
        mine = loader.getModContainer(KrsVisuals.MOD_ID).map(ModContainer::getOrigin).filter(o -> o.getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH)
                .flatMap(o -> o.getPaths().stream().findFirst()).filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".jar")).map(Path::toAbsolutePath).orElse(null);
        if (mine == null) return;
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> background(Updater::look));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> leave());
    }

    /** For looking at the windows while working on them. */
    public static void pretend(State s, String v, String text, float p) { state = s; version = v; notes = text; part = p; }

    public static void fetch() { if (state == State.FOUND || state == State.FAILED) background(Updater::take); }

    private static void background(Runnable r) {
        Thread t = new Thread(r, "krs-update");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    // ------------------------------------------------------------------ what is there

    private static Path folder() { return FabricLoader.getInstance().getConfigDir().toAbsolutePath().resolve("krsvisuals-aktualizacja"); }
    private static Path fresh() { return folder().resolve("nowa.jar"); }
    private static Path about() { return folder().resolve("nowa.properties"); }
    private static Path done() { return folder().resolve("zrobione.txt"); }

    /** Who put the file where it is. */
    private static Kind kind(Path jar) {
        for (Path p : jar) {
            String n = p.toString();
            if (n.equals("ModrinthApp") || n.equals("com.modrinth.theseus")) return Kind.MODRINTH;
        }
        Path up = jar.getParent() == null ? null : jar.getParent().getParent();
        return up != null && up.getFileName() != null && Files.isRegularFile(up.resolve(up.getFileName() + ".json")) ? Kind.FOLDER : Kind.LOOSE;
    }

    private static void look() {
        try {
            if (Files.exists(done())) {
                String v = Files.readString(done()).strip();
                Files.delete(done());
                if (v.equals(KrsVisuals.VERSION)) { version = v; state = State.NEWS; }
            }
            if (Theme.updates().equals("Off")) return;
            String kept = kept();
            if (!kept.isEmpty()) { version = kept; state = State.READY; }
            Release r = Release.read(new String(get(LIST, 1 << 20), StandardCharsets.UTF_8));
            if (r == null) return;
            if (r.version().equals(version)) notes = changes(r.notes());
            if (!Release.newer(r.version(), KrsVisuals.VERSION) || r.version().equals(kept)) return;
            // without a signature the release is not finished yet
            byte[] sign = get(file(r.version()) + ".sig", 1 << 10);
            signature = new String(sign, StandardCharsets.US_ASCII);
            Kind kind = kind(mine);
            state = State.NONE;
            version = r.version();
            notes = changes(r.notes());
            state = kind == Kind.MODRINTH ? State.PAGE : fits(r) ? State.FOUND : State.PACK;
            if (state == State.FOUND && kind == Kind.FOLDER && Theme.updates().equals("In the background")) take();
        } catch (Exception e) {
            KrsVisuals.LOGGER.info("KRS update: {}", e.toString());
        }
    }

    private static volatile String signature = "";

    private static String file(String v) { return FILES + "v" + v + "/krs-visuals-" + v + ".jar"; }

    /** The changes without the table "which file to download". */
    static String changes(String notes) { return notes.replace("\r", "").split("\n---\n", 2)[0].strip(); }

    private static boolean fits(Release r) throws Exception {
        FabricLoader l = FabricLoader.getInstance();
        String game = l.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        Version loader = l.getModContainer("fabricloader").orElseThrow().getMetadata().getVersion();
        return r.minecraft().equals(game) && Version.parse(r.loader()).compareTo(loader) <= 0 && r.java() <= Runtime.version().feature();
    }

    /** The version that waits from an earlier game, checked again; whatever does not fit is removed. */
    private static String kept() throws IOException {
        if (!Files.exists(about()) || !Files.exists(fresh())) return "";
        Properties p = new Properties();
        try (var in = Files.newBufferedReader(about())) { p.load(in); }
        String v = p.getProperty("version", ""), s = p.getProperty("signature", "");
        try {
            if (Release.newer(v, KrsVisuals.VERSION) && Release.signed(Release.KEY, v, Swap.sha256(fresh()), s)) { check(fresh(), v); return v; }
        } catch (Exception e) {
            KrsVisuals.LOGGER.info("KRS update: {}", e.toString());
        }
        Files.deleteIfExists(about());
        Files.deleteIfExists(fresh());
        return "";
    }

    // ------------------------------------------------------------------ the new file

    private static synchronized void take() {
        if (state != State.FOUND && state != State.FAILED) return;
        String v = version, sign = signature;
        Path half = folder().resolve("nowa.czesc");
        part = 0;
        state = State.FETCHING;
        try {
            Files.createDirectories(folder());
            try (InputStream in = open(file(v)); OutputStream out = Files.newOutputStream(half)) {
                byte[] b = new byte[1 << 16];
                long sum = 0;
                for (int n; (n = in.read(b)) > 0; ) {
                    if ((sum += n) > MOST) throw new IOException("too large");
                    out.write(b, 0, n);
                    part = size > 0 ? Math.min(1, sum / (float) size) : 0;
                }
            }
            if (!Release.signed(Release.KEY, v, Swap.sha256(half), sign)) throw new IOException("the signature does not fit the file");
            check(half, v);
            Files.deleteIfExists(about());
            Files.move(half, fresh(), StandardCopyOption.REPLACE_EXISTING);
            Properties p = new Properties();
            p.setProperty("version", v);
            p.setProperty("signature", sign.strip());
            try (var out = Files.newBufferedWriter(about())) { p.store(out, null); }
            state = State.READY;
            KrsVisuals.LOGGER.info("KRS update: {} is ready", v);
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS update: {}", e.toString());
            state = State.FAILED;
            try { Files.deleteIfExists(half); } catch (IOException ignored) {}
        }
    }

    /** The file is this mod in this version and everything it needs is here, so the next start will not stop on it. */
    private static void check(Path jar, String v) throws Exception {
        JsonObject m;
        try (ZipFile z = new ZipFile(jar.toFile()); InputStream in = z.getInputStream(z.getEntry("fabric.mod.json"))) {
            m = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        if (!m.get("id").getAsString().equals(KrsVisuals.MOD_ID) || !m.get("version").getAsString().equals(v)) throw new IOException("another mod or version");
        for (var need : m.getAsJsonObject("depends").entrySet()) {
            var mod = FabricLoader.getInstance().getModContainer(need.getKey()).orElseThrow(() -> new IOException("needs " + need.getKey()));
            if (!VersionPredicate.parse(need.getValue().getAsString()).test(mod.getMetadata().getVersion())) throw new IOException("needs " + need.getKey() + " " + need.getValue());
        }
    }

    /** The game is closing: a separate Java waits for its end and changes the file. */
    private static void leave() {
        if (state != State.READY || Theme.updates().equals("Off")) return;
        try {
            String name = "pl/krs/visuals/update/Swap.class";
            Path tool = folder().resolve(name), log = folder().resolve("podmiana.txt");
            Files.createDirectories(tool.getParent());
            // a copy outside our jar: running from the jar would hold the very file that is to be changed
            try (InputStream in = Updater.class.getClassLoader().getResourceAsStream(name)) { Files.copy(in, tool, StandardCopyOption.REPLACE_EXISTING); }
            boolean windows = System.getProperty("os.name").startsWith("Windows");
            Path java = Path.of(System.getProperty("java.home"), "bin", windows ? "javaw.exe" : "java");
            String to = mine.getFileName().toString().replace(KrsVisuals.VERSION, version);
            new ProcessBuilder(List.of(java.toString(), "-Xmx64m", "-cp", folder().toString(), Swap.class.getName(), Long.toString(ProcessHandle.current().pid()),
                    mine.toString(), fresh().toString(), mine.resolveSibling(to).toString(), folder().resolve("poprzednia.kopia").toString(), Swap.sha256(fresh()), done().toString(), version))
                    .directory(folder().toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS update", e);
        }
    }

    // ------------------------------------------------------------------ the network

    private static volatile long size;
    static int LONGEST = 600;

    /** Releases are kept by GitHub on hosts of its own; any other place is refused. */
    static final Predicate<URI> OURS = u -> "https".equals(u.getScheme()) && u.getHost() != null
            && (u.getHost().equals("krusejdzik.github.io") || u.getHost().equals("github.com") || u.getHost().endsWith(".githubusercontent.com"));

    private static byte[] get(String address, int most) throws Exception {
        try (InputStream in = open(address)) {
            byte[] b = in.readNBytes(most + 1);
            if (b.length > most) throw new IOException("too large");
            return b;
        }
    }

    private static InputStream open(String address) throws Exception { return open(URI.create(address), OURS); }

    static InputStream open(URI u, Predicate<URI> allowed) throws Exception {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        for (int i = 0; i < 4; i++) {
            if (!allowed.test(u)) throw new IOException("another address: " + u.getHost());
            var got = http.send(HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(30)).header("User-Agent", "KRS-Visuals").build(), HttpResponse.BodyHandlers.ofInputStream());
            int c = got.statusCode();
            if (c == 200) { size = got.headers().firstValueAsLong("Content-Length").orElse(0); 
                // a connection that has gone silent ends here, and the window can say that the download failed
                InputStream body = got.body();
                CompletableFuture.delayedExecutor(LONGEST, TimeUnit.SECONDS).execute(() -> { try { body.close(); } catch (IOException ignored) {} });
                return body;
            }
            got.body().close();
            if (c / 100 != 3) throw new IOException("answer " + c);
            u = u.resolve(got.headers().firstValue("Location").orElseThrow());
        }
        throw new IOException("sent on too many times");
    }
}
