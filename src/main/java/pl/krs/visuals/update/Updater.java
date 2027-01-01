package pl.krs.visuals.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import pl.krs.visuals.KrsVisuals;
import pl.krs.visuals.bridge.Bridges;
import pl.krs.visuals.util.Bounded;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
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
    /** NEWS: updated a moment ago. FOUND: can be fetched. PACK: needs a newer Fabric, so the installer or the pack for the Modrinth App. */
    public enum State { NONE, NEWS, FOUND, FETCHING, READY, PACK, FAILED }
    private enum Kind { FOLDER, LOOSE, MODRINTH }

    private static final String LIST = "https://krusejdzik.github.io/krs-visuals/api/latest.json", FILES = "https://github.com/krusejdzik/krs-visuals/releases/download/";
    public static final String PAGE = "https://github.com/krusejdzik/krs-visuals/releases/latest";
    private static volatile String installed = "";

    private static volatile State state = State.NONE;
    private static volatile String version = "", notes = "";
    private static volatile float part;
    private static Path mine;
    private static boolean told, stuck;
    private static volatile boolean asked;

    private Updater() {}

    public static State state() { return state; }
    public static String version() { return version; }
    /** The list of changes, without the table of files under it. */
    public static String notes() { return notes; }
    /** How much of the file is here, 0 to 1. */
    public static float part() { return part; }
    /** The file could not be changed after the last game. */
    public static boolean stuck() { return stuck; }
    /** Something for the player to do or to know before the next start; the panel shows it. */
    public static boolean waits() { return state != State.NONE && state != State.NEWS; }
    /** The list of versions has been read since the start. */
    public static boolean asked() { return asked; }
    /** The file with everything the new version needs, for the place this one runs from; the page of the release where there is none. */
    public static String pack() { return pack(inModrinth(), System.getProperty("os.name"), version); }
    static String pack(boolean modrinth, String os, String v) {
        if (modrinth) return FILES + "v" + v + "/KRS-Visuals-" + v + ".mrpack";
        return os.startsWith("Windows") ? PAGE + "/download/KRS-Visuals.exe" : os.startsWith("Mac") ? PAGE + "/download/KRS-Visuals-Mac.zip" : PAGE;
    }
    public static boolean inModrinth() { return mine != null && kind(mine) == Kind.MODRINTH; }
    /** True once: for the message in the corner when the start screen is not ours. */
    public static boolean tell() {
        if (told || state != State.READY && state != State.FOUND && state != State.PACK) return false;
        return told = true;
    }

    public static void init() {
        FabricLoader loader = FabricLoader.getInstance();
        if (loader.isDevelopmentEnvironment()) return;
        var mod = loader.getModContainer(KrsVisuals.MOD_ID);
        // Only a standard build can receive a full release from the current update channel.
        var edition = mod.map(m -> m.getMetadata().getCustomValue("krsvisuals:edition")).orElse(null);
        if (edition == null || edition.getType() != CustomValue.CvType.STRING || !"full".equals(edition.getAsString())) return;
        mine = mod.map(ModContainer::getOrigin).filter(o -> o.getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH)
                .flatMap(o -> o.getPaths().stream().findFirst()).filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) && p.toString().endsWith(".jar")).map(p -> p.toAbsolutePath().normalize()).orElse(null);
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
    /** The version that was to be put in place after the last game. */
    private static Path tried() { return folder().resolve("proba.txt"); }
    /** A version that does not go with the mods that are here, and those mods. */
    private static Path unfit() { return folder().resolve("nie-pasuje.txt"); }

    /** The text of a small file, which is then gone; empty when there is none. A damaged one must not stop the updates. */
    private static String once(Path p) {
        try { return Files.exists(p) ? Bounded.text(p, 128).strip() : ""; } catch (IOException e) { return ""; } finally { drop(p); }
    }

    private static void drop(Path p) {
        try { Files.deleteIfExists(p); } catch (IOException e) { KrsVisuals.LOGGER.info("KRS update: {}", e.toString()); }
    }

    /** Who put the file where it is. The Modrinth App notices a changed file by itself, so there one click is enough, like for a loose file. */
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
            if (Files.isSymbolicLink(folder())) throw new IOException("linked update directory");
            String now = once(done()), before = once(tried());
            if (now.equals(KrsVisuals.VERSION)) { version = now; state = State.NEWS; }
            stuck = Release.newer(before, KrsVisuals.VERSION);
            if (stuck) KrsVisuals.LOGGER.warn("KRS update: {} could not be put in place, see podmiana.txt", before);
            if (Bridges.PREFERENCES.updates().equals("Off")) return;
            installed = Swap.sha256(mine);
            // If another instance already replaced the loaded version we must not supersede it.
            metadata(mine, KrsVisuals.VERSION);
            String kept = kept();
            if (!kept.isEmpty()) { version = kept; state = State.READY; }
            Release r = Release.read(new String(get(LIST, 1 << 20), StandardCharsets.UTF_8));
            if (r == null) return;
            asked = true;
            if (r.version().equals(version) || version.isEmpty() && r.version().equals(KrsVisuals.VERSION)) notes = changes(r.notes());
            if (!Release.newer(r.version(), KrsVisuals.VERSION) || !kept.isEmpty() && !Release.newer(r.version(), kept)) return;
            // without a signature the release is not finished yet; without a good one nothing is said about it at all
            String sign = new String(get(file(r.version()) + ".sig", 1 << 10), StandardCharsets.US_ASCII);
            if (Release.sha(Release.KEY, r.version(), sign) == null) throw new IOException("the author did not sign " + r.version());
            signature = sign;
            Kind kind = kind(mine);
            state = State.NONE;
            version = r.version();
            notes = changes(r.notes());
            state = fits(r) && !same(unfit(), unfitting(version)) ? State.FOUND : State.PACK;
            if (state == State.FOUND && kind == Kind.FOLDER && Bridges.PREFERENCES.updates().equals("In the background")) take();
        } catch (Exception e) {
            KrsVisuals.LOGGER.info("KRS update: {}", e.toString());
        }
    }

    /** Shutdown can overlap the background check. Never pair one version with another file's digest. */
    private record Pending(String version, String sha) {}
    private static volatile Pending checked;
    private static volatile String signature = "";

    private static String file(String v) { return FILES + "v" + v + "/krs-visuals-" + v + ".jar"; }

    /** The changes without the table "which file to download". */
    static String changes(String notes) { return notes.replace("\r", "").split("\n---\n", 2)[0].strip().transform(s -> s.length() > 8000 ? s.substring(0, 8000) : s); }

    private static boolean same(Path p, String text) {
        try { return Files.exists(p) && Bounded.text(p, 1 << 20).equals(text); } catch (IOException e) { return false; }
    }

    private static String unfitting(String v) {
        var all = new TreeSet<String>();
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) all.add(m.getMetadata().getId() + " " + m.getMetadata().getVersion().getFriendlyString());
        return v + "\n" + String.join("\n", all);
    }

    private static boolean fits(Release r) throws Exception {
        FabricLoader l = FabricLoader.getInstance();
        String game = l.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        Version loader = l.getModContainer("fabricloader").orElseThrow().getMetadata().getVersion();
        return r.minecraft().equals(game) && Version.parse(r.loader()).compareTo(loader) <= 0 && r.java() <= Runtime.version().feature();
    }

    /** The version that waits from an earlier game, checked again; whatever does not fit is removed. */
    private static String kept() {
        if (!Files.exists(about()) || !Files.exists(fresh())) return "";
        try (var one = Swap.lock(folder()); var held = one.lock()) {
            Properties p = new Properties();
            p.load(new StringReader(Bounded.text(about(), 4096)));
            String v = p.getProperty("version", ""), s = Swap.sha256(fresh());
            if (Release.stable(v) && Release.newer(v, KrsVisuals.VERSION) && s.equals(Release.sha(Release.KEY, v, p.getProperty("signature", "")))) {
                check(fresh(), v);
                checked = new Pending(v, s);
                return v;
            }
            drop(about());
            drop(fresh());
        } catch (Exception e) {
            KrsVisuals.LOGGER.info("KRS update: {}", e.toString());
        }
        return "";
    }

    // ------------------------------------------------------------------ the new file

    private static synchronized void take() {
        if (state != State.FOUND && state != State.FAILED) return;
        String v = version, sign = signature;
        Path half = null;
        part = 0;
        state = State.FETCHING;
        try {
            Files.createDirectories(folder());
            if (!Files.isDirectory(folder(), LinkOption.NOFOLLOW_LINKS)) throw new IOException("unsafe update directory");
            half = Files.createTempFile(folder(), "nowa-", ".czesc");
            try (InputStream in = open(file(v)); OutputStream out = Files.newOutputStream(half, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                byte[] b = new byte[1 << 16];
                long sum = 0;
                for (int n; (n = in.read(b)) > 0; ) {
                    if ((sum += n) > Swap.MOST) throw new IOException("too large");
                    out.write(b, 0, n);
                    part = size > 0 ? Math.min(1, sum / (float) size) : 0;
                }
            }
            String sha = Swap.sha256(half);
            if (!sha.equals(Release.sha(Release.KEY, v, sign))) throw new IOException("the signature does not fit the file");
            check(half, v);

            Properties p = new Properties();
            p.setProperty("version", v);
            p.setProperty("signature", sign.strip());
            StringWriter info = new StringWriter();
            p.store(info, null);
            try (var one = Swap.lock(folder()); var held = one.lock()) {
                Files.move(half, fresh(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                Swap.note(about(), info.toString());
            }
            checked = new Pending(v, sha);
            state = State.READY;
            KrsVisuals.LOGGER.info("KRS update: {} is ready", v);
        } catch (Unfit e) {
            // trying again would change nothing: it waits for other versions of the mods it needs
            KrsVisuals.LOGGER.info("KRS update: {} {}", v, e.getMessage());
            state = State.PACK;
            try { Swap.note(unfit(), unfitting(v)); } catch (IOException ignored) {}
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS update: {}", e.toString());
            state = State.FAILED;
        } finally {
            if (half != null) drop(half);
        }
    }

    private static final class Unfit extends IOException { Unfit(String s) { super(s); } }

    /** Whether a version is one of those named: one text or a list of them, any of which will do. */
    private static boolean fits(JsonElement wanted, Version v) throws Exception {
        if (!wanted.isJsonArray()) return VersionPredicate.parse(wanted.getAsString()).test(v);
        for (JsonElement e : wanted.getAsJsonArray()) if (VersionPredicate.parse(e.getAsString()).test(v)) return true;
        return false;
    }

    static JsonObject metadata(Path jar, String version) throws IOException {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            var entry = z.getEntry("fabric.mod.json");
            if (entry == null || entry.isDirectory()) throw new IOException("missing mod metadata");
            try (var in = z.getInputStream(entry)) {
                JsonObject m = Bounded.json(new String(Bounded.read(in, 256 << 10), StandardCharsets.UTF_8)).getAsJsonObject();
                if (!KrsVisuals.MOD_ID.equals(m.get("id").getAsString()) || !version.equals(m.get("version").getAsString()))
                    throw new IOException("another mod or version");
                return m;
            }
        }
    }

    /** The file is this mod in this version and everything it needs is here. */
    private static void check(Path jar, String v) throws Exception {
        JsonObject m = metadata(jar, v);
        for (var need : m.getAsJsonObject("depends").entrySet()) {
            var mod = FabricLoader.getInstance().getModContainer(need.getKey()).orElseThrow(() -> new Unfit("needs " + need.getKey()));
            if (!fits(need.getValue(), mod.getMetadata().getVersion())) throw new Unfit("needs " + need.getKey() + " " + need.getValue());
        }
        if (m.has("breaks")) for (var bad : m.getAsJsonObject("breaks").entrySet()) {
            var mod = FabricLoader.getInstance().getModContainer(bad.getKey());
            if (mod.isPresent() && fits(bad.getValue(), mod.get().getMetadata().getVersion())) throw new Unfit("does not go with " + bad.getKey() + " " + bad.getValue());
        }
    }

    /** The game is closing. Give a clean helper its instructions through a private pipe, including Unicode paths. */
    private static void leave() {
        if (state != State.READY || Bridges.PREFERENCES.updates().equals("Off")) return;
        Pending ready = checked;
        if (ready == null || !ready.version.equals(version)) return;
        try {
            if (!Files.isDirectory(folder(), LinkOption.NOFOLLOW_LINKS) || !Release.stable(ready.version)
                    || !Release.newer(ready.version, KrsVisuals.VERSION) || !Swap.sha256(mine).equals(installed)
                    || !Swap.sha256(fresh()).equals(ready.sha)) throw new IOException("files changed before restart");
            String to = mine.getFileName().toString().replace(KrsVisuals.VERSION, ready.version);
            Swap.note(tried(), ready.version);
            launch(folder(), ProcessHandle.current().pid(), mine, mine.resolveSibling(to), installed, ready.sha, ready.version);
        } catch (Exception e) {
            KrsVisuals.LOGGER.warn("KRS update", e);
        }
    }

    static Process launch(Path dir, long pid, Path old, Path target, String before, String sha, String version) throws IOException {
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) throw new IOException("unsafe update directory");
        Path worker = Files.createTempDirectory(dir, "swap-");
        try {
            Path tool = worker.resolve(Swap.CLASS);
            Files.createDirectories(tool.getParent());
            // Holding our jar open would prevent its replacement on Windows.
            try (InputStream in = Swap.class.getResourceAsStream("/" + Swap.CLASS)) {
                if (in == null) throw new IOException("missing update helper");
                Files.copy(in, tool);
            }
            boolean windows = System.getProperty("os.name").startsWith("Windows");
            Path java = Path.of(System.getProperty("java.home"), "bin", windows ? "javaw.exe" : "java");
            Process child = new ProcessBuilder(List.of(java.toString(), "-Xmx64m", "-cp", worker.getFileName().toString(), Swap.class.getName()))
                    .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try (var out = new DataOutputStream(child.getOutputStream())) {
                out.writeLong(pid);
                out.writeUTF(old.toString());
                out.writeUTF(target.toString());
                out.writeUTF(before);
                out.writeUTF(sha);
                out.writeUTF(version);
            }
            return child;
        } catch (IOException e) {
            Swap.clean(worker);
            throw e;
        }
    }

    // ------------------------------------------------------------------ the network

    private static volatile long size;
    static int LONGEST = 600;

    /** Releases are kept by GitHub on hosts of its own; any other place is refused. */
    static final Predicate<URI> OURS = u -> "https".equals(u.getScheme()) && u.getHost() != null
            && u.getRawUserInfo() == null && (u.getPort() == -1 || u.getPort() == 443) && u.getRawFragment() == null
            && switch (u.getHost()) {
                case "krusejdzik.github.io", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com" -> true;
                default -> false;
            };

    private static byte[] get(String address, int most) throws Exception {
        try (InputStream in = open(address)) {
            return Bounded.read(in, most);
        }
    }

    private static InputStream open(String address) throws Exception { return open(URI.create(address), OURS); }

    static InputStream open(URI u, Predicate<URI> allowed) throws Exception {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        for (int i = 0; i < 4; i++) {
            if (!allowed.test(u)) throw new IOException("another address: " + u.getHost());
            var got = http.send(HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(30)).header("User-Agent", "KRS-Visuals").build(), HttpResponse.BodyHandlers.ofInputStream());
            int c = got.statusCode();
            if (c == 200) {
                size = got.headers().firstValueAsLong("Content-Length").orElse(0);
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
