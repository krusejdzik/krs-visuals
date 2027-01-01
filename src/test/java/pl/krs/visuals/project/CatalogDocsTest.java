package pl.krs.visuals.project;

import org.junit.jupiter.api.Test;
import pl.krs.visuals.assembly.ClientModules;
import pl.krs.visuals.bridge.Bridges;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CatalogDocsTest {
    @Test void documentedSectionsMatchTheCompiledCatalog() throws IOException {
        var catalog = ClientModules.catalog();
        boolean full = Bridges.WATER.pack().isPresent();
        var rows = new StringBuilder("| Pakiet | Sekcja | Klucze funkcji |\n| --- | --- | --- |\n");
        for (var pack : catalog.packs()) {
            for (var section : pack.sections()) {
                var keys = section.entries().stream().map(entry -> "`" + entry.key() + "`").collect(Collectors.joining(", "));
                rows.append("| `").append(pack.id()).append("` | `").append(section.id()).append("` | ").append(keys).append(" |\n");
            }
        }
        var doc = Files.readString(Path.of("docs/moduly.md")).replace("\r\n", "\n");
        var expected = doc.split("<!-- krs-catalog -->\\n", 2)[1].split("<!-- /krs-catalog -->", 2)[0];
        if (!full) expected = expected.lines().filter(line -> !line.startsWith("| `water` |"))
                .collect(Collectors.joining("\n", "", "\n"));
        assertEquals(expected, rows.toString(), () -> {
            Path report = Path.of(System.getProperty("krs.catalogReport"));
            try {
                Files.createDirectories(report.getParent());
                Files.writeString(report, rows);
            } catch (IOException error) {
                return "Cannot save catalog comparison: " + error;
            }
            return "Check docs/moduly.md against " + report;
        });
    }
}
