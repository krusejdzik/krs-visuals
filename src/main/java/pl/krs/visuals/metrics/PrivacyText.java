package pl.krs.visuals.metrics;

import pl.krs.visuals.util.Bounded;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The policy comes with this build, outside the game's replaceable assets. No browser or remote content. */
final class PrivacyText {
    private static final Pattern LINK = Pattern.compile("\\[([^]\\n]+)]\\([^()\\n]+\\)");

    private PrivacyText() {}

    static String read(boolean polish) throws IOException {
        try (var in = PrivacyText.class.getResourceAsStream(polish ? "PRIVACY.md" : "PRIVACY.en.md")) {
            if (in == null) throw new IOException("Missing privacy notice");
            var document = new String(Bounded.read(in, 32 * 1024), StandardCharsets.UTF_8);
            return document.lines()
                    .filter(line -> !line.startsWith("[") && !line.startsWith("| ---"))
                    .map(PrivacyText::paragraph)
                    .collect(Collectors.joining("\n")).replace("\n\n\n", "\n\n").strip();
        }
    }

    /** Format only the headings, links and two-column table used by the bundled policies. */
    private static String paragraph(String line) {
        if (line.startsWith("| ") && line.endsWith(" |")) {
            line = line.substring(2, line.length() - 2).replace(" | ", " — ");
        }
        return LINK.matcher(line).replaceAll("$1")
                .replace("**", "").replace("`", "").replace("## ", "").replace("# ", "");
    }
}
