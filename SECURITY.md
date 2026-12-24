# Bezpieczeństwo

## Zgłaszanie luk

Zgłoś lukę **prywatnie**: [Security → Report a vulnerability](https://github.com/krusejdzik/krs-visuals/security/advisories/new). Nie zakładaj publicznego zgłoszenia. Napisz, której wersji dotyczy i jak ją odtworzyć. Poprawka trafia do najnowszego wydania; starsze wersje nie są naprawiane.

## Skąd pobierać

Tylko z [wydań tego repozytorium](https://github.com/krusejdzik/krs-visuals/releases) i z [krusejd.pl](https://krusejd.pl), która odsyła do tych samych plików. Plik z innego miejsca może być podmieniony.

Każde wydanie buduje GitHub Actions z kodu, który tu widzisz. Możesz to sprawdzić:

```sh
# suma pliku ma być taka sama jak w SHA256SUMS.txt przy wydaniu
sha256sum krs-visuals-1.0.0.jar                          # Linux, macOS
Get-FileHash krs-visuals-1.0.0.jar                       # Windows PowerShell

# podpisane poświadczenie: z którego commita i gdzie powstał plik
gh attestation verify krs-visuals-1.0.0.jar --repo krusejdzik/krs-visuals
```

## Co mod robi poza rysowaniem

### Serwer gry

Mod nie wysyła na serwer własnych pakietów, nie zmienia ruchu ani ataków i nie steruje postacią.

### Internet

Mod nie ma telemetrii, reklam ani automatycznych aktualizacji. Łączy się tylko z tymi adresami i tylko wtedy, gdy używasz danej funkcji:

| Adres | Kiedy | Co wysyła |
|---|---|---|
| `music.youtube.com`, `lrclib.net`, `lyrics-api.boidu.dev` | włączone teksty piosenek | tytuł, wykonawcę i długość piosenki |
| `skinsystem.ely.by`, `api.mojang.com`, `sessionserver.mojang.com` | pobierasz skórkę po nicku | podany nick (Mojang odpowiada jego identyfikatorem) |
| `skinsystem.ely.by` | włączone „Skórki innych z Ely.by” (domyślnie wyłączone) | nicki graczy ze zwykłą skórką |

Pliki skórek są pobierane tylko z serwerów Ely.by i Mojanga. Przyciski odtwarzacza mogą otworzyć w przeglądarce `music.youtube.com` albo `open.spotify.com`. Jak przy każdym połączeniu, usługa widzi Twój adres IP.

### Program pomocniczy (tylko Windows)

Funkcje muzyczne uruchamiają jeden proces: `powershell.exe` ze skryptem [`music.ps1`](src/main/resources/assets/krsvisuals/music.ps1), zapisanym jako `config/krsvisuals-muzyka.ps1`. Skrypt:

- odczytuje z Windowsa, co teraz gra, i przekazuje „pauza”, „dalej”, „wstecz”,
- mierzy głośność i wysokość dźwięku komputera; niczego nie nagrywa i nie zapisuje,
- odtwarza pliki z `config/krsvisuals-mp3`.

Proces startuje dopiero, gdy włączysz funkcję muzyczną albo odtwarzacz. Uruchamiany jest z `-ExecutionPolicy Bypass`, bo Windows domyślnie blokuje wszystkie skrypty; ustawienie dotyczy tylko tego procesu i nie zmienia systemu.

### Instalator

`KRS-Visuals.exe` powstaje z kodu w [`scripts/paczka/instalator`](scripts/paczka/instalator). Nie łączy się z internetem, nie prosi o uprawnienia administratora i nie czyta plików z kontami. Robi tylko to:

- dodaje folder `.minecraft/versions/KRS Visuals 1.21.11` z plikiem wersji i modami,
- dopisuje jedną pozycję do `launcher_profiles.json` (poprzednia treść zostaje obok w pliku `.krs-kopia`); jeśli launcher jest otwarty, prosi o zgodę na zamknięcie,
- zakłada folder gry `%appdata%\KRS Visuals`, a gdy się zgodzisz, kopiuje do niego listę serwerów i podstawowe ustawienia,
- zapisuje czcionkę okna w folderze tymczasowym.

„Odinstaluj” w tym samym programie usuwa folder wersji i pozycję z listy. Światy i ustawienia zostają.

### Pliki

Mod zapisuje tylko w folderze `config` gry (pliki `krsvisuals*`). Nie czyta tokenów, haseł ani plików kont.

Część tych obietnic pilnuje test [`PromisesTest`](src/test/java/pl/krs/visuals/project/PromisesTest.java): nowy adres, wysyłanie pakietów, drugi proces albo odczyt konta zatrzymują budowę.
