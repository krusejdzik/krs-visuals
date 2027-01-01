# KRS Visuals • instrukcja pracy

Projekt to kliencki mod wizualny do Minecraft Java 1.21.11 na Fabric. Wersje zależności określa `gradle.properties`. Kod i komentarze pisz po angielsku. Teksty dla gracza utrzymuj w językach polskim i angielskim (USA).

## Zanim odpowiesz lub zmienisz pliki

Dla **każdego polecenia** odczytaj [krs-zadanie](.agents/skills/krs-zadanie/SKILL.md) i wykonaj dwa lokalne przebiegi tego samego agenta. W pierwszym ustal cel, zakres, wcześniejsze decyzje i kryteria odbioru. W drugim ponownie porównaj plan z poleceniem i sprawdź ryzyka, zgodność i testy. Istotne niejasności wyjaśnij z użytkownikiem przed wykonaniem zależnego kroku. Nie pytaj ponownie o już przekazane decyzje. Nie wysyłaj poleceń ani kodu do innych usług na potrzeby drugiego przebiegu.

Zastosuj wszystkie pasujące instrukcje. Gdy narzędzie nie rozpoznaje skilli, otwórz pliki bezpośrednio. Dla małych pytań technicznych wybierz tylko właściwe fragmenty dokumentacji.

| Zakres | Obowiązująca procedura | Dalsze źródła |
| --- | --- | --- |
| Funkcja, opcja, pakiet, sekcja lub most | [krs-modul](.agents/skills/krs-modul/SKILL.md) | [Granice i katalog](docs/moduly.md), [mapa kodu](docs/kod.md) |
| Wygląd, fizyka gry, mixin, shader, wydajność | [krs-render](.agents/skills/krs-render/SKILL.md) | [Metoda pomiarów](docs/wydajnosc.md) |
| Pliki, sieć, prywatność, zależności, instalacja, aktualizacja | [krs-bezpieczenstwo](.agents/skills/krs-bezpieczenstwo/SKILL.md) | [Zobowiązania](SECURITY.md), [prywatność](PRIVACY.md), [API](api/README.md) |
| Git, dokumentacja, CI, wydania | [krs-github](.agents/skills/krs-github/SKILL.md) | [Współpraca](CONTRIBUTING.md), [wydawanie](docs/wydawanie.md) |
| Mody w paczce, biblioteki, wtyczki i akcje | [krs-biblioteki](.agents/skills/krs-biblioteki/SKILL.md) | [Dołączone mody](SECURITY.md#dołączone-mody) |
| Łączenie gotowych gałęzi z `develop` i `main`, także cudzych | [krs-wdrozenie](.agents/skills/krs-wdrozenie/SKILL.md) | [Gałęzie i wydania](docs/wydawanie.md) |

## Zasady produkcyjne

- Sprawdź `git status --short --branch` i bieżące różnice. Zachowuj pracę użytkownika. Przygotowanie lokalne nie daje upoważnienia do publikacji, podpisu, zmiany repozytorium zdalnego ani przekazywania plików poza projekt.
- Wykonaj najmniejszą kompletną zmianę. Usuń martwy kod w jej zakresie, zbędne importy, logi diagnostyczne i tymczasowe obejścia. Nowe zależności wymagają uzasadnienia. Błąd ma prowadzić do bezpiecznego stanu i czytelnego komunikatu bez danych prywatnych. Dodaj test odtwarzający problem.
- Właściciel funkcji odpowiada za jej dane, ustawienia, cykl życia i testy. Używaj typowanych mostów pomiędzy modułami. Rejestruj przez `ModulePack` i `ClientModules`. Zachowaj klucze konfiguracji, kolejność rysowania, ręczne wybory gracza i działanie po wyłączeniu.
- Statystyki wydajności są odrębną usługą `MetricsBridge`. Pomiar lokalny i wysłanie jednej próbki wymagają oddzielnych działań gracza. Nie przenoś tych decyzji w ustawieniach ani presetach. Próby wykonuj na danych syntetycznych. Nie aktywuj usługi w wydaniu bez osobnej decyzji i sprawdzenia informacji dla gracza oraz hostingu.
- Wyłącznie wygląd po stronie gracza. Bez pakietów do serwera gry, automatyzacji rozgrywki, zmian symulacji czy ujawniania ukrytych informacji. Dotychczasowe wyjątki ustawień kamery i jasności opisuje [mapa kodu](docs/kod.md). W kodzie wydania nie ma `dev/`, narzędzi do testowania ani filmowania.
- Zasady instalatorów i silnika z [mapy kodu](docs/kod.md) obowiązują w ich zakresie. Przed zmianami potwierdź sygnatury gry przez `bash scripts/mcapi.sh <klasa> [wzorzec]`. Polecenia powłoki uruchamiaj z katalogu projektu. Unikaj równoległych procesów modyfikujących ten sam katalog budowy.
- Używaj jedynie kopii światów testowych. `KRSTest` służy do prób automatycznych, `KRS Pokaz` do scen, `KRS Water` do prób wody, `KRS Film` do filmów. Nie uruchamiaj scenariuszy na prywatnych zapisach. Zachowaj minimalne uprawnienia. Nie zaglądaj do kluczy ani danych logowania.
- Każda zmiana widoczna dla gracza trafia do „Nieopublikowane” w [historii zmian](CHANGELOG.md). Opisz nowe moduły w katalogu i w przewodnikach PL/EN. Przy zmianach bezpieczeństwa najpierw sprawdź `SECURITY.md` i `PromisesTest`. Nie osłabiaj testów dla uzyskania zielonej kompilacji.

## Sprawdzenie wyniku

Dobierz testy do zakresu. Przy zmianie aplikacji sprawdź oba warianty. Polecenia wymagają JDK 21 lub zgodnego JDK używanego w CI. Testy skryptów korzystają też z Pythona 3 i Node.js.

```sh
./gradlew build
./gradlew build -PkrsWater=false
python3 -m unittest discover -s scripts -p 'test_*.py'
JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient
```

Przy zmianach API wykonaj `python3 api/test_local.py --limit` z PHP i PDO SQLite. Przy zmianach graficznych uruchom grę i oceń obraz, płynność oraz wyłączenie efektu. Sprawdź różnice i nowe pliki. Oddziel wynik zmierzony od założeń, podaj niesprawdzone środowiska i ewentualne ograniczenia.
