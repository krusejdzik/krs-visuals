---
name: wersje
description: Praca z gitem w KRS Visuals - gałęzie, commity, lista zmian i pull requesty. Użyj przed zapisaniem zmian, zrobieniem gałęzi, commita, pushem albo pull requestem.
---

# Zmiana od gałęzi do develop

1. `git status` i `git diff`: czy są tylko zmiany do tego zadania. Cudzych nie cofaj.
2. Gałąź od świeżego develop: `git switch develop && git pull && git switch -c feature/nazwa` (poprawka: `fix/nazwa`). Zmiany już zrobione na develop przechodzą na nową gałąź same.
3. Dopisz `CHANGELOG.md`, dział „Nieopublikowane” (Dodane, Zmienione, Naprawione, Usunięte): po polsku, językiem gracza. Pomiń rzeczy niewidoczne dla gracza.
4. `./gradlew build`, przy zmianie mixinów także `JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient` (ma wypisać `KRS AUDIT OK`).
5. Obejrzyj, co trafi do repozytorium: `git diff --cached --stat`. Wszystko jest publiczne: żadnych kluczy, prywatnych ścieżek, e-maili, plików z `run/`, cudzych grafik.
6. Commit w stylu Conventional Commits: `feat:`, `fix:`, `perf:`, `docs:`, `test:`, `ci:`, `build:`, `refactor:`, `chore:`.
7. `git push -u origin <gałąź>`, potem `gh pr create --base develop --fill`. Sprawdź `gh pr checks`.
8. Po zielonym „CI gotowe”: `gh pr merge --squash --delete-branch`, o ile autor na to pozwolił.

Nie zapisuj wprost na `main`. Nie używaj `--force` na `main` i `develop`. Nie omijaj zasad gałęzi. Wydanie to osobny skill: `wydanie`.
