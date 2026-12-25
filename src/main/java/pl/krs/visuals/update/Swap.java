package pl.krs.visuals.update;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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

    /** pid of the game, the old file, the new file, where it goes, the copy of the old one, SHA-256 of the new one, a note for the next start and its text */
    public static void main(String[] a) throws Exception {
        var game = ProcessHandle.of(Long.parseLong(a[0]));
        if (game.isPresent()) game.get().onExit().get(10, TimeUnit.MINUTES);
        run(Path.of(a[1]), Path.of(a[2]), Path.of(a[3]), Path.of(a[4]), a[5], 60);
        Files.writeString(Path.of(a[6]), a[7]);
        System.out.println("OK " + a[7]);
    }

    /** Tries this many times, half a second apart: the file may be held a moment longer, or by a second game. */
    static void run(Path old, Path fresh, Path target, Path copy, String sha, int tries) throws Exception {
        if (!Files.isRegularFile(old)) throw new IllegalStateException("no old file");
        Path near = target.resolveSibling(target.getFileName() + ".nowa"); // not a .jar, so the loader never takes a half of it
        try {
            Files.copy(fresh, near, StandardCopyOption.REPLACE_EXISTING);
            if (!sha256(near).equals(sha)) throw new IllegalStateException("another file than the one that was checked");
            Files.createDirectories(copy.getParent());
            Files.copy(old, copy, StandardCopyOption.REPLACE_EXISTING);
            for (int i = 1; ; i++) {
                try {
                    // under the same name there is no moment without the mod
                    if (target.equals(old)) Files.move(near, target, StandardCopyOption.REPLACE_EXISTING);
                    else Files.delete(old);
                    break;
                } catch (java.io.IOException e) {
                    if (i >= tries) throw e;
                    Thread.sleep(500);
                }
            }
            if (!target.equals(old)) try {
                Files.move(near, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException e) {
                Files.copy(copy, old, StandardCopyOption.REPLACE_EXISTING);
                throw e;
            }
        } finally {
            Files.deleteIfExists(near);
        }
        Files.deleteIfExists(fresh);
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
