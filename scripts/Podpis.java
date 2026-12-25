import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;

/**
 * Podpis wydania kluczem autora. Klucz prywatny leży tylko na komputerze autora, nigdy w repozytorium ani na GitHubie.
 *
 * java scripts/Podpis.java klucz                    tworzy klucz (raz) i wypisuje część publiczną
 * java scripts/Podpis.java podpisz 1.2.3 plik.jar   zapisuje plik.jar.sig: SHA-256 i podpis
 */
public class Podpis {
    static final Path KEY = Path.of(System.getProperty("user.home"), ".krs-visuals", "klucz-wydan.txt");

    public static void main(String[] a) throws Exception {
        if (a.length == 1 && a[0].equals("klucz")) {
            if (Files.exists(KEY)) { System.err.println("Klucz już jest: " + KEY); System.exit(1); }
            KeyPair k = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            Files.createDirectories(KEY.getParent());
            Files.writeString(KEY, Base64.getEncoder().encodeToString(k.getPrivate().getEncoded()), StandardOpenOption.CREATE_NEW);
            System.out.println(Base64.getEncoder().encodeToString(k.getPublic().getEncoded()));
        } else if (a.length == 3 && a[0].equals("podpisz")) {
            Path jar = Path.of(a[2]);
            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)));
            Signature s = Signature.getInstance("Ed25519");
            s.initSign(KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(Files.readString(KEY).strip()))));
            s.update(("krs-visuals\n" + a[1] + "\n" + sha + "\n").getBytes("UTF-8")); // tak samo jak Release.words
            Files.writeString(Path.of(jar + ".sig"), sha + "\n" + Base64.getEncoder().encodeToString(s.sign()) + "\n");
            System.out.println("Podpisano " + jar.getFileName() + " " + sha);
        } else {
            System.err.println("klucz | podpisz <wersja> <plik.jar>");
            System.exit(1);
        }
    }
}
