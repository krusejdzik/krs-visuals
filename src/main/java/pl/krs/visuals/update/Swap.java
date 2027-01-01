package pl.krs.visuals.update;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

/** Standalone JDK-only helper. Windows releases the running mod's file after the game exits. */
public final class Swap {
    static final int MOST = 64 << 20;
    static final String CLASS = "pl/krs/visuals/update/Swap.class";
    private Swap() {}

    /** Only the parent supplies the paths and the two digests, through an anonymous pipe. */
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("").toAbsolutePath().normalize();
        Path worker = Path.of(System.getProperty("java.class.path"));
        if (!dir.getFileName().toString().equals("krsvisuals-aktualizacja") || !worker.toString().matches("swap-[0-9]+"))
            throw new IOException("unexpected helper directory");
        try (var in = new DataInputStream(System.in)) {
            long pid = in.readLong();
            Path old = Path.of(in.readUTF()), target = Path.of(in.readUTF());
            String before = in.readUTF(), sha = in.readUTF(), version = in.readUTF();
            if (in.read() != -1 || pid <= 0 || !before.matches("[a-f0-9]{64}") || !sha.matches("[a-f0-9]{64}")
                    || !version.matches("[0-9]{1,6}([.][0-9]{1,6}){2}")) throw new IOException("invalid update");
            var game = ProcessHandle.of(pid);
            if (game.isPresent()) game.get().onExit().get(10, TimeUnit.MINUTES);
            try (var one = lock(dir); var held = one.lock()) {
                run(old, dir.resolve("nowa.jar"), target, dir.resolve("poprzednia.kopia"), before, sha, 60);
                note(dir.resolve("zrobione.txt"), version);
                note(dir.resolve("podmiana.txt"), "OK " + version);
            }
        } catch (Exception failure) {
            note(dir.resolve("podmiana.txt"), failure.toString());
            throw failure;
        } finally {
            clean(worker);
        }
    }

    /** Remove only our class and its now empty private directories. */
    static void clean(Path worker) {
        try {
            for (Path p = worker.resolve(CLASS); p != null; p = p.getParent()) {
                Files.deleteIfExists(p);
                if (p.equals(worker)) break;
            }
        } catch (IOException ignored) {}
    }

    static FileChannel lock(Path dir) throws IOException {
        return FileChannel.open(dir.resolve("podmiana.blokada"), StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
    }

    static void note(Path file, String text) throws IOException {
        Path tmp = Files.createTempFile(file.getParent(), "krs-", ".txt");
        try {
            Files.writeString(tmp, text, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** A concurrent installation, changed download or failed atomic move must leave the current mod alone. */
    static void run(Path old, Path fresh, Path target, Path copy, String before, String sha, int tries) throws Exception {
        if (!old.isAbsolute() || !old.normalize().equals(old) || !old.getParent().equals(target.getParent())
                || !old.toString().endsWith(".jar") || !target.toString().endsWith(".jar"))
            throw new IOException("unexpected mod path");
        String current = sha256(old);
        if (current.equals(sha)) return;
        if (!current.equals(before)) throw new IllegalStateException("installed file changed");
        Files.createDirectories(copy.getParent());
        if (!Files.isDirectory(copy.getParent(), LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(copy))
            throw new IOException("unsafe backup path");
        // Random names, no .jar extension. Fabric never sees an incomplete file.
        Path near = Files.createTempFile(old.getParent(), ".krs-", ".nowa");
        try {
            stage(fresh, near, sha);
            Path backup = Files.createTempFile(copy.getParent(), "krs-", ".kopia");
            try {
                stage(old, backup, before);
                Files.move(backup, copy, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(backup);
            }
            for (int i = 1; ; i++) {
                if (!sha256(old).equals(before) || !sha256(near).equals(sha))
                    throw new IllegalStateException("file changed while waiting for the game");
                try {
                    Files.move(near, old, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    break;
                } catch (IOException e) {
                    if (i >= tries) throw e;
                    Thread.sleep(500);
                }
            }
        } finally {
            Files.deleteIfExists(near);
        }
        // A name already in use is left alone. The new mod works under the previous name too.
        if (!target.equals(old)) try { Files.move(old, target); } catch (IOException ignored) {}
        try { if (sha256(fresh).equals(sha)) Files.deleteIfExists(fresh); } catch (IOException ignored) {}
    }

    private static void stage(Path from, Path to, String expected) throws Exception {
        if (!Files.isRegularFile(from, LinkOption.NOFOLLOW_LINKS)) throw new IOException("missing or linked file");
        try (var in = Files.newInputStream(from, LinkOption.NOFOLLOW_LINKS);
             var out = Files.newOutputStream(to, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
            byte[] buf = new byte[65536];
            int sum = 0;
            for (int n; (n = in.read(buf)) > 0; ) {
                if ((sum += n) > MOST) throw new IOException("mod too large");
                out.write(buf, 0, n);
            }
        }
        if (!sha256(to).equals(expected)) throw new IllegalStateException("file does not match the verified version");
        try (var c = FileChannel.open(to, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) { c.force(true); }
    }

    static String sha256(Path p) throws Exception {
        if (!Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) throw new IOException("missing or linked file");
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS)) {
            byte[] b = new byte[65536];
            int sum = 0;
            for (int n; (n = in.read(b)) > 0; ) {
                if ((sum += n) > MOST) throw new IOException("mod too large");
                d.update(b, 0, n);
            }
        }
        return HexFormat.of().formatHex(d.digest());
    }
}
