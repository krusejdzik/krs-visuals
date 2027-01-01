---
name: krs-wdrozenie
description: Stosuj, gdy gotowe gałęzie KRS Visuals mają trafić na develop lub main, także cudze i zależne od siebie, oraz gdy ktoś inny już je połączył i trzeba się odnaleźć w zmianach.
---

# Od gotowej gałęzi do develop i main

Zastosuj `krs-zadanie` i `krs-github`. Ten skill łączy gałęzie. Numer, tag i podpis opisuje `docs/wydawanie.md`.

## Zakres zgody

- Łączenie zaczyna się dopiero po wyraźnym zleceniu. Pytanie o czas, stan lub możliwość sprawdzenia nim nie jest.
- Właściciel zatwierdza obraz w grze przed łączeniem. Zgoda dotyczy obejrzanego commita. Gdy na gałęzi przybyło coś później, pokaż mu to ponownie.
- `develop` trafia do publicznej wersji nightly najbliższej nocy. `main` służy tylko wydaniom i sam niczego graczom nie wysyła. Gdy zlecenie mówi o `main`, a nie o wydaniu, powiedz o tym i ustal, czy chodzi o wydanie.
- Wdraża jedna osoba naraz. Jeśli robi to ktoś inny, tylko czytaj i czekaj na znak właściciela.

## 1. Rozpoznanie, bez zmian

1. `git fetch --all --prune`, potem `git branch -r --sort=-committerdate`, `git log --format='%h %an %ad %s' origin/develop..origin/GAŁĄŹ` i `git diff --stat origin/develop...origin/GAŁĄŹ`. Porównaj też z ostatnim commitem, który widział właściciel.
2. Wypisz zmiany spoza tytułu gałęzi: sieć, prywatność, API, instalatory, zależności, CI, usunięte testy. Przy nich użyj `krs-bezpieczenstwo`, a przy modach i bibliotekach `krs-biblioteki`.
3. Ustal zależności: `git merge-base --is-ancestor origin/A origin/B` oznacza, że B zawiera A, więc A idzie pierwsza. Konflikty pokaże `git merge-tree --write-tree origin/A origin/B` bez dotykania plików.
4. Sprawdź otwarte pull requesty i wynik „CI gotowe” dla ostatniego commita. Brak wyniku to nie zielony wynik.

Podaj kolejność, ryzyka i czas. Czas licz z ostatnich uruchomień CI (`gh run list`), osobno łączenie, próbę właściciela i ewentualne wydanie.

## 2. Próba u właściciela

1. Zbuduj ostatnią gałąź z kolejki w osobnym katalogu, oba warianty z `AGENTS.md`. Nie przełączaj gałęzi w jego katalogu roboczym.
2. Uruchom zbudowany JAR w osobnym folderze gry, z kopią świata testowego i bez plików kont. Wersje Fabric Loadera i modów weź z `scripts/paczka/zrodla.json`, bo takie mają gracze. `loader_version` z `gradle.properties` bywa starszy i paczka z nim nie wstaje.
3. Potwierdź w logu wejście do świata i brak błędów moda. Powiedz, co obejrzeć i gdzie to włączyć. Nie zamykaj innych otwartych gier. FPS mierz po akceptacji obrazu.

## Lista zmian

- Wpis w `CHANGELOG.md`, dział „Nieopublikowane”, powstaje na gałęzi z funkcją, w tym samym pull requeście co kod. Nie dopisuje się go dopiero na `main`.
- Przed łączeniem porównaj wpisy z różnicą. Każda zmiana widoczna dla gracza ma wpis, a wpis nie obiecuje niczego, czego nie ma w kodzie. Brakujący dopisz na tej samej gałęzi. Zmian niewidocznych dla gracza nie opisuj.
- Gdy dwie gałęzie dopisały coś w tym samym miejscu, zachowaj oba wpisy.
- Numer i datę nadaje dopiero `scripts/wersja.py podnies` na gałęzi `release/*`. Z tego działu powstaje opis wydania dla graczy.

## 3. Łączenie z develop

Dla każdej gałęzi po kolei, następną dopiero po połączeniu poprzedniej:

1. Pull request z bazą `develop` i opisem z `.github/pull_request_template.md`. Sprawdź, czy lista plików jest taka jak w rozpoznaniu.
2. Poczekaj na „CI gotowe”, w tym na kontrolę bibliotek. Błąd napraw na tej samej gałęzi. Ponów zadanie tylko przy awarii GitHuba. Nie wyłączaj ani nie osłabiaj testu.
3. Połącz commit, który przeszedł testy: `gh pr merge NUMER --merge --match-head-commit PEŁNY_SHA`. Gdy na gałęzi opiera się następna, używaj merge commit. Squash zgubiłby wspólną historię i następna gałąź pokazałaby te same zmiany drugi raz.
4. Po połączeniu GitHub usuwa gałąź. Sprawdź, czy następna ma już w różnicach tylko swoje pliki, i zobacz wynik CI na `develop`.

## 4. Przejście na main

- **Wydanie:** gałąź `release/X.Y.Z` według `docs/wydawanie.md`. Numer podaje właściciel. To zwykła droga.
- **Samo `main`, tylko na wyraźne życzenie:** pull request z `develop` do `main`, zielone „CI gotowe”, merge commit. Bez tagu i podpisu. Powiedz, że gracze nic jeszcze nie dostali.

Bez zapisu wprost na `main` i `develop`, bez `--force` i bez omijania zasad gałęzi.

## 5. Gdy połączył ktoś inny

`git fetch --all --prune`, potem `git log --first-parent` dla `develop` i `main` od ostatniego znanego commita. Sprawdź, czy weszło wszystko i nic ponadto, oraz wynik CI. Lokalne gałęzie przesuwaj przez `git merge --ff-only`. Jeśli się nie da, pokaż różnicę właścicielowi i niczego nie resetuj.

## 6. Koniec i cofanie

Podaj, co jest na `develop` i `main`, numery pull requestów, wyniki testów, rzeczy niesprawdzone i to, czy gracze już coś dostali. Złe połączenie cofa nowy pull request z `git revert -m 1 SHA`. Wydanego błędu nie cofaj, lecz popraw go nowym numerem.
