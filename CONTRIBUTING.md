# Jak pomóc w rozwoju KRS Visuals

[Przewodnik gracza](docs/przewodnik.md) · [English guide](docs/guide.md) · [Plan prac](docs/plan.md) · [Kodeks postępowania](CODE_OF_CONDUCT.md)

## Zgłoszenie bez zmiany kodu

- [Błąd lub awaria](https://github.com/krusejdzik/krs-visuals/issues/new?template=blad.yml) wymaga krótkich kroków odtworzenia i wersji.
- Przy [spadku płynności](https://github.com/krusejdzik/krs-visuals/issues/new?template=wydajnosc.yml) podaj to samo miejsce, zasięg, rozdzielczość i ustawienia obu porównań. Przydadzą się czasy klatek.
- W [pomyśle na funkcję](https://github.com/krusejdzik/krs-visuals/issues/new?template=pomysl.yml) opisz zachowanie po włączeniu, wyłączeniu i oczekiwany wygląd.
- Problemy bezpieczeństwa zgłaszaj [prywatnie](SECURITY.md). W publicznych zgłoszeniach nie umieszczaj całych logów, danych kont, serwerów, prywatnych światów ani plików konfiguracyjnych.

## Środowisko

Użyj JDK 21 lub zgodnego nowszego JDK (CI używa 25), Pythona 3 oraz Node.js do testów skryptów. Gradle Wrapper pobierze przypiętą wersję Gradle. Dokładne wersje Minecrafta, mapowań i Fabric podaje [gradle.properties](gradle.properties). Na Windowsie użyj `gradlew.bat`.

```sh
git clone https://github.com/krusejdzik/krs-visuals.git
cd krs-visuals
git switch develop
./gradlew build
./gradlew runClient
```

Przy pracy nad zmianą z osobnej gałęzi przełącz się na tę gałąź. Używaj czystego profilu gry i kopii testowych światów. Nie kopiuj plików kont do katalogu `run`.

## Projekt zmiany

1. Jedna logiczna zmiana na gałęzi `feature/nazwa` lub `fix/nazwa` od aktualnego `develop`. Sprawdź najbliższy istniejący przykład w [mapie kodu](docs/kod.md) i wskaż właściciela zmiany w [katalogu modułów](docs/moduly.md). Agentów obowiązują [AGENTS.md](AGENTS.md) i odpowiednie skille projektu.
2. KRS zmienia wygląd po stronie klienta. Zachowaj symulację, sterowanie, widoczność świata i reguły serwera. Nie dodawaj pakietów do serwera gry ani informacji o przeciwnikach, których gra nie pokazuje.
3. Korzystaj z istniejących kontraktów, a komunikację między modułami prowadź przez [mosty](src/main/java/pl/krs/visuals/bridge). Nazwy klas funkcji i klucze ustawień są częścią zapisu użytkownika. Dodaj test odtwarzający usterkę lub opisujący nowe zachowanie.
4. Nazwy i komentarze w kodzie pisz po angielsku. Teksty dla gracza utrzymuj po polsku i po angielsku (USA). Własne lub prawidłowo licencjonowane zasoby opatrz wymaganym uznaniem autorstwa. Nowe połączenia sieciowe najpierw uzgodnij z opiekunem i opisz w `SECURITY.md`.
5. Ogranicz zmiany do zadania. Usuń martwy kod, nadmiarowe zależności i debugowanie. Nie ukrywaj błędów. Utrzymuj logiczną kolejność commitów w stylu [Conventional Commits](https://www.conventionalcommits.org/pl/v1.0.0/).

## Weryfikacja

| Zakres | Polecenie lub próba |
| --- | --- |
| Pełny klient i narzędzia filmowe | `./gradlew build` |
| Wariant bez modułu wody | `./gradlew build -PkrsWater=false` |
| Skrypty, katalog projektu, wersjonowanie i instalatory | `python3 -m unittest discover -s scripts -p 'test_*.py'` |
| Zmiana mixinów | `JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient`, oczekiwany wpis `KRS AUDIT OK` |
| Zmiana renderowania | Obejrzyj grę z Sodium i bez niego. Sprawdź wyłączenie efektu, przeładowanie zasobów, zmianę wymiaru i [pomiary](docs/wydajnosc.md). |
| API efektów | `python3 api/test_local.py --limit` z PHP i PDO SQLite, [instrukcja](api/README.md) |
| Mody i biblioteki w paczce | `python3 scripts/paczka/sprawdz_biblioteki.py` (wymaga internetu) |
| Dystrybucja | Oba instalatory na docelowych systemach, zachowanie danych i odzyskanie poprzedniej wersji. [Lista wydawnicza](docs/wydawanie.md) |

Katalogi `build/libs` i `build/classic/libs` są oddzielne. Do standardowej paczki trafia pełny JAR. Własne testy automatyczne i nagrania z `dev` pozostają poza plikiem dystrybucyjnym.

## Przegląd i wydanie

Dodaj opis zmian widocznych dla gracza w [Nieopublikowanych](CHANGELOG.md#nieopublikowane). Uzupełnij oba przewodniki, zrzuty bez danych prywatnych i informacje o zgodności. Przejrzyj `git status`, `git diff --check` oraz zakres nowych plików.

Dla zmian przeznaczonych do włączenia do projektu użyj [szablonu pull requestu](.github/pull_request_template.md) z bazą `develop`. Wymagany wynik to „CI gotowe”. Przygotowanie wydania i podpis są oddzielnymi czynnościami opiekuna opisanymi w [wydawaniu](docs/wydawanie.md). Wysyłając zmianę, zgadzasz się na licencję [Apache 2.0](LICENSE).
