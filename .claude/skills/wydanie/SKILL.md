---
name: wydanie
description: Wydanie nowej wersji KRS Visuals (X.Y.Z) na GitHubie, także hotfix i sprawdzenie nightly oraz API dla strony. Użyj, gdy autor prosi o wydanie, release, nową wersję albo pilną poprawkę wydanej.
---

# Wydanie

Wydanie jest publiczne i nieodwracalne: tagu `v*` nie da się przesunąć. Rób je tylko na prośbę autora. Pełny opis z komendami: `docs/wydawanie.md`; przeczytaj go i trzymaj się go.

1. **Numer.** Przejrzyj „Nieopublikowane” w `CHANGELOG.md` i `git log v<ostatnia>..develop`. Same poprawki: Z. Nowości: Y. Zepsute stare ustawienia albo nowa wersja gry: X. Powiedz autorowi, jaki numer i dlaczego.
2. **Lista zmian** ma być pełna i zrozumiała dla gracza; staje się opisem wydania.
3. **Przygotowanie**: gałąź `release/X.Y.Z`, `python scripts/wersja.py podnies X.Y.Z`, `./gradlew build`, przejrzenie efektów w grze. Pull request do `main`.
4. **Tag** po połączeniu i zielonym CI na `main`: `python scripts/wersja.py sprawdz vX.Y.Z`, potem tag z opisem i `git push origin vX.Y.Z`.
5. **Dopilnuj**: `gh run list --workflow release.yml`, `gh run watch <id> --exit-status`.
6. **Sprawdź to, co dostanie gracz**:
   - `gh release download vX.Y.Z -D <pusty folder>` i `sha256sum -c SHA256SUMS.txt`,
   - `gh attestation verify krs-visuals-X.Y.Z.jar --repo krusejdzik/krs-visuals`,
   - `KRS-Visuals.exe`, `.mrpack` i ZIP z tego wydania: instalacja i start gry z launchera,
   - `https://krusejdzik.github.io/krs-visuals/api/latest.json` pokazuje nowy numer (do 10 minut).
7. **Podpis**: `python scripts/podpisz.py X.Y.Z`, dopiero gdy punkt 6 się udał, bo od tej chwili gry graczy same pobierają tę wersję i nie da się tego cofnąć. Klucza (`~/.krs-visuals/`) nie czytaj, nie wypisuj i nie kopiuj. Potem uruchom poprzednie wydanie z folderu wersji i sprawdź, że się zaktualizowało.
8. **Przenieś `main` na `develop`** pull requestem łączonym zwykłym merge.
9. Podaj autorowi link do wydania i to, co sprawdziłeś.

**Hotfix**: `hotfix/X.Y.Z` od `main`, wpis w liście zmian, dalej tak samo od punktu 3.

**Awaria**: nie usuwaj tagu, nie podmieniaj plików w wydaniu, nie wyłączaj testów. Popraw przyczynę i wydaj kolejny numer Z.
