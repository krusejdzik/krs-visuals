# Wydawanie wersji

## Gałęzie

| Gałąź | Do czego |
|---|---|
| `main` | tylko to, co wydane albo zaraz wydawane; stąd powstają wydania |
| `develop` | bieżąca praca; stąd co noc powstaje wersja testowa |
| `feature/nazwa`, `fix/nazwa` | jedna zmiana; z `develop`, przez pull request do `develop` |
| `release/X.Y.Z` | przygotowanie wydania; z `develop` do `main` |
| `hotfix/X.Y.Z` | pilna poprawka wydanej wersji; z `main` do `main`, potem też do `develop` |

## Numer wersji

`X.Y.Z` według [SemVer](https://semver.org/lang/pl/):

- **Z**: same poprawki (`1.2.3` → `1.2.4`),
- **Y**: nowe efekty i opcje, stare ustawienia dalej działają (`1.2.3` → `1.3.0`),
- **X**: zmiana, po której stare ustawienia przepadają albo mod wymaga innej wersji gry (`1.2.3` → `2.0.0`).

Jedyne miejsce z numerem to `mod_version` w `gradle.properties`. Zmienia go skrypt, nie ręka.

## Kontrola przed wydaniem

Przygotowanie wersji roboczej kończy się lokalnie. Sprawdź najpierw [instrukcje projektu](../AGENTS.md), kategorię zmian w [historii](../CHANGELOG.md) oraz [katalog modułów](moduly.md). Numer zostaw bez zmian, dopóki właściciel projektu nie zleci wydania. Nie dołączaj światów testowych, kont, konfiguracji, danych administratora ani dzienników z komputera.

```sh
python3 scripts/wersja.py sprawdz
python3 -m unittest discover -s scripts -p 'test_*.py'
./gradlew build
./gradlew build -PkrsWater=false
JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient
JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient -PkrsWater=false
python3 api/test_local.py --limit
python3 scripts/paczka/sprawdz_biblioteki.py   # wymaga internetu
```

- **Pełny klient** trafia do `build/libs`. Wybierz JAR bez `-sources`. Tylko ten wariant zasila instalator, Modrinth i standardowe aktualizacje.
- **Classic** powstaje w `build/classic/libs` i pomija kod, mixiny oraz shadery Żywej wody. Sprawdź grę w tym wariancie po zmianach wspólnego kodu. Nie instaluj obu wersji naraz.
- **Zmiana grafiki** wymaga próby w grze na tych samych ustawieniach przed i po zmianie. Sprawdź co najmniej włączenie i wyłączenie efektu, przejście między wymiarami, ponowne wczytanie zasobów i widoczność w trybie lekkim. Podaj sprzęt, zasięg, wersje, długość prób, FPS, czas p99 i ograniczenia [pomiaru](wydajnosc.md).
- **Zależności** kontroluj w [wykazie źródeł](../scripts/paczka/zrodla.json) i [regułach paczki](../scripts/paczka/paczka.py). Porównaj domeny, wersje, licencje, rozmiary i sumy przed i po przypięciu. Kontrola bibliotek musi się udać; co zrobić z jej wynikiem, opisuje [krs-biblioteki](../.agents/skills/krs-biblioteki/SKILL.md). Wersje używane do kompilacji deweloperskiej są osobno w `gradle.properties`.
- **Testy instalacji** wykonuj na jednorazowych profilach. Zachowaj istniejące mody i wybór użytkownika, sprawdź wycofanie zmian po nieudanym zapisie i odrzucenie uszkodzonej paczki. Okna Windows i macOS wymagają sprawdzenia na swoich platformach. Zmiany API testuj na prywatnej bazie według [instrukcji administratora](../api/README.md).

- **Statystyki FPS** sprawdź z wyłączonymi statystykami i przy pomiarze lokalnym. Zestaw, skrót lub aktualizacja nie mogą włączyć pomiaru ani udzielić zgody. Zachowaj domyślną blokadę wysyłki w kliencie i w konfiguracji API. Ewentualna aktywacja wymaga odrębnej decyzji, weryfikacji [warunków wdrożenia](../api/README.md#przed-udostępnieniem-usługi) i aktualnych informacji dla gracza w [PL](../PRIVACY.md) i [EN](../PRIVACY.en.md). Nie łącz wyników różnych kompilacji pod tym samym numerem.

Poniższe czynności wymagają zlecenia wydania. Podpis aktualizacji jest osobnym krokiem po weryfikacji opublikowanych plików.

## Wydanie krok po kroku

```sh
git switch develop && git pull
git switch -c release/1.1.0
python scripts/wersja.py podnies 1.1.0     # numer + dział w CHANGELOG.md
./gradlew build
git add -- gradle.properties CHANGELOG.md
git diff --cached --check
git commit -m "chore(release): 1.1.0"
git push -u origin release/1.1.0
gh pr create --base main --title "Wydanie 1.1.0" --fill
```

Gdy „CI gotowe” jest zielone, połącz pull request zwykłym *merge commit* (nie squash), a potem:

```sh
git switch main && git pull
python scripts/wersja.py sprawdz v1.1.0
git tag -a v1.1.0 -m "KRS Visuals 1.1.0"
git push origin v1.1.0
```

Tag uruchamia [Wydanie](../.github/workflows/release.yml):

1. sprawdza, czy tag leży na `main` i zgadza się z numerem oraz listą zmian,
2. buduje od zera, puszcza testy i start z grą,
3. liczy sumy SHA-256 i podpisuje poświadczenie pochodzenia,
4. tworzy wydanie z opisem z `CHANGELOG.md`,
5. odświeża [API dla strony](api.md).

Potem sprawdź pliki tego wydania (instalator, `.mrpack`, ZIP) i dopiero wtedy je podpisz:

```sh
python scripts/podpisz.py 1.1.0
```

Skrypt sprawdza poświadczenie GitHuba, podpisuje plik moda i dokłada `krs-visuals-1.1.0.jar.sig`. Klient z włączonymi aktualizacjami może pobrać i zweryfikować nową wersję po opublikowaniu podpisu.

Klucz leży w `~/.krs-visuals/klucz-wydan.txt` tylko na komputerze autora. Trzymaj jego kopię poza komputerem, na przykład na pendrivie, i nigdy nie dodawaj go do repozytorium ani do sekretów GitHuba. Bez klucza nie da się wysłać aktualizacji do zainstalowanych gier: gracze musieliby raz pobrać mod ręcznie.

Na koniec przenieś wydanie na `develop`:

```sh
git switch -c chore/po-1.1.0 origin/develop && git merge origin/main
git push -u origin chore/po-1.1.0 && gh pr create --base develop --fill
```

## Instalator i paczki

Budowa sama składa z pliku moda `KRS-Visuals.exe`, `KRS-Visuals-Mac.zip`, folder do `.minecraft/versions` i paczkę `.mrpack`. Wersje Fabric Loadera i dołączonych modów są przypięte z sumami kontrolnymi w `scripts/paczka/zrodla.json`. Nowsze ustawia `przypnij.py`; mody, których nie podasz, zostają bez zmian:

```sh
python scripts/paczka/przypnij.py loader=0.20.1 sodium=mc1.21.11-0.8.15-fabric
```

`linkOnly` w `zrodla.json` znaczy, że autor moda nie pozwala umieszczać pliku poza Modrinth (EntityCulling). Taki mod trafia do `.mrpack` jako odnośnik, nigdy do ZIP-a ani instalatora. Nowy mod wymaga sprawdzenia licencji i dopisania jej w `paczka.py` i `licencje-modow.txt`.

Po takiej zmianie zainstaluj paczkę i wejdź do gry z prawdziwego launchera. Próbę na sucho robi `python scripts/paczka/sprawdz_instalator.py KRS-Visuals.exe` (Windows). Instalator dla Maca to dwa skrypty (`scripts/paczka/mac`), więc składa się na każdym systemie; jego logikę i odczyt muzyki na macOS sprawdza w Node.js `scripts/test_mac.py`. Okna i prawdziwy odtwarzacz trzeba obejrzeć na Macu. Samo okno na Windowsie można obejrzeć na sztucznym folderze: `KRS-Visuals.exe --minecraft FOLDER --gra FOLDER`.

Film w oknie instalatora (`scripts/paczka/instalator/film.mp4`) składa `film.py` z nagrań do strony. Kolejność ujęć musi zgadzać się z tabelą `Scenes` w `Ruch.cs`.

## Gdy coś pójdzie nie tak

- **Budowa się nie powiodła**: wydanie nie powstało. Tagów `v*` nie da się przesunąć ani usunąć, więc popraw kod i wydaj kolejny numer `Z`. Awarię samego GitHuba załatwia „Re-run failed jobs”.
- **Podpisana wersja ma błąd**: gracze już ją dostali i starsza jej nie zastąpi. Wydaj i podpisz poprawkę `Z`.
- **Wydana wersja ma poważny błąd**: `hotfix/X.Y.Z` od `main`, nowy numer. Nie podmieniaj pliku w starym wydaniu: suma i poświadczenie przestałyby się zgadzać.

## Nightly

[Nightly](../.github/workflows/nightly.yml) buduje `develop` codziennie około 3:17 (w lecie 4:17), jeśli są nowe commity. Można go też uruchomić ręcznie: Actions → Nightly → Run workflow. Wynik leży zawsze pod [tagiem `nightly`](https://github.com/krusejdzik/krs-visuals/releases/tag/nightly) i zastępuje poprzedni.

Numer, np. `1.1.1-nightly.20270115+ab12cd3`, jest wyższy od ostatniego wydania i niższy od następnego.
