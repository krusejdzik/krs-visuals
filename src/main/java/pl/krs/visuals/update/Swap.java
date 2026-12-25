package pl.krs.visuals.update;

import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

/**
 * Puts the new file of the mod in place of the old one. Windows does not let go of the old file while the game runs, so this one
 * class is started as a program of its own when the game closes. It uses nothing outside Java, knows only the paths it is given,
 * and gives the old file back when anything fails.
 */
public final class Swap {
    private Swap() {}

    /** A file in this folder with, row by row: pid of the game, the old file, the new file, where it goes, the copy of the old one, SHA-256 of the new one, a note for the next start and its text */
    public static void main(String[] args) throws Exception {
        Path task = Path.of(args[0]);
        String[] a = Files.readAllLines(task).toArray(String[]::new);
        Files.deleteIfExists(task);
        var game = ProcessHandle.of(Long.parseLong(a[0]));
        if (game.isPresent()) game.get().onExit().get(10, TimeUnit.MINUTES);
        // after two games closed together the changes go one after another
        try (var one = FileChannel.open(Path.of("podmiana.blokada"), StandardOpenOption.CREATE, StandardOpenOption.WRITE); var held = one.lock()) {
            run(Path.of(a[1]), Path.of(a[2]), Path.of(a[3]), Path.of(a[4]), a[5], 60);
        }
        Files.writeString(Path.of(a[6]), a[7]);
        System.out.println("OK " + a[7]);
    }

    /** Tries this many times, half a second apart: the file may be held a moment longer, or by a second game. */
    static void run(Path old, Path fresh, Path target, Path copy, String sha, int tries) throws Exception {
        if (!Files.isRegularFile(old)) throw new IllegalStateException("no old file");
        if (sha256(old).equals(sha)) return;
        Path near = old.resolveSibling(old.getFileName() + ".nowa"); // not a .jar, so the loader never takes a half of it
        try {
            Files.copy(fresh, near, StandardCopyOption.REPLACE_EXISTING);
            if (!sha256(near).equals(sha)) throw new IllegalStateException("another file than the one that was checked");
            Files.createDirectories(copy.getParent());
            Files.copy(old, copy, StandardCopyOption.REPLACE_EXISTING);
            written(near);
            written(copy);
            for (int i = 1; ; i++) {
                try {
                    // REPLACE_EXISTING would delete the old file first; this way there is always one of the two
                    Files.move(near, old, StandardCopyOption.ATOMIC_MOVE);
                    break;
                } catch (java.io.IOException e) {
                    if (i >= tries) throw e;
                    Thread.sleep(500);
                }
            }
        } finally {
            if (!Files.exists(old) && Files.exists(copy)) Files.copy(copy, old);
            try { Files.deleteIfExists(near); } catch (java.io.IOException ignored) {}
        }
        // only the number in the name; the new version works under the old name too
        if (!target.equals(old)) try { Files.move(old, target); } catch (java.io.IOException e) { System.out.println("the name stays: " + e); }
        try { Files.deleteIfExists(fresh); } catch (java.io.IOException ignored) {}
    }

    /** Waits until the file is really on the disk, in case the computer is switched off right after. */
    private static void written(Path p) throws java.io.IOException {
        try (var c = FileChannel.open(p, StandardOpenOption.WRITE)) { c.force(true); }
    }

    static String sha256(Path p) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] b = new byte[1 << 16];
            for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
        }
        return HexFormat.of().formatHex(d.digest());
    }
}
