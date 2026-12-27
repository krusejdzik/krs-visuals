# Bezpieczeństwo

## Zgłaszanie luk

Zgłoś lukę **prywatnie**: [Security → Report a vulnerability](https://github.com/krusejdzik/krs-visuals/security/advisories/new). Nie zakładaj publicznego zgłoszenia. Napisz, której wersji dotyczy i jak ją odtworzyć. Poprawka trafia do najnowszego wydania; starsze wersje nie są naprawiane.

## Skąd pobierać

Z naszego [Discorda](https://dc.krusejd.pl) (kanał `pobierz-moda`) albo z [wydań tego repozytorium](https://github.com/krusejdzik/krs-visuals/releases): to te same pliki, z tą samą sumą SHA-256. Plik z innego miejsca może być podmieniony.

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

Mod nie wysyła na serwer własnych pakietów, nie zmienia ruchu ani ataków i nie steruje postacią. Gdy włączysz „Pomiń paczki”, gra sama odpowiada serwerowi, że paczka tekstur została odrzucona, tak jak po ustawieniu „Wyłączone” przy serwerze. Paczkę wymaganą gra pobiera i wczytuje zwyczajnie, a mod zmienia tylko kolejność tekstur na Twoim ekranie; serwer nigdy nie dostaje nieprawdziwej odpowiedzi.

### Internet

Mod nie ma telemetrii ani reklam. Łączy się tylko z tymi adresami i tylko wtedy, gdy dana funkcja jest włączona („Efekty graczy” i „Aktualizacje” są włączone od początku):

| Adres | Kiedy | Co wysyła |
|---|---|---|
| `krusejdzik.github.io` | start gry, gdy „Aktualizacje” nie są wyłączone | nic, tylko pyta o numer najnowszej wersji |
| `github.com` i jego serwery plików `*.githubusercontent.com` | jest nowsza wersja | nic, pobiera podpis, a potem plik moda |
| `music.youtube.com`, `lrclib.net`, `lyrics-api.boidu.dev` | włączone teksty piosenek | tytuł, wykonawcę i długość piosenki |
| `skinsystem.ely.by`, `api.mojang.com`, `sessionserver.mojang.com` | pobierasz skórkę po nicku | podany nick (Mojang odpowiada jego identyfikatorem) |
| `api.krusejd.pl` | włączone „Efekty graczy” (**domyślnie włączone**), tylko na serwerze | ustawienia efektów, które masz na sobie, podpis Twojego konta oraz skróty z adresu serwera i UUID: Twojego i graczy obok |
| `skinsystem.ely.by` | włączone „Skórki innych z Ely.by” (domyślnie wyłączone) | nicki graczy ze zwykłą skórką |

Pliki skórek są pobierane tylko z serwerów Ely.by i Mojanga. Przyciski odtwarzacza mogą otworzyć w przeglądarce `music.youtube.com` albo `open.spotify.com`. Jak przy każdym połączeniu, usługa widzi Twój adres IP.

### Efekty graczy

Opcja „Efekty graczy” pokazuje innym graczom z KRS Visuals efekty, które masz na sobie, a Tobie ich: skrzydła, czapki, aureole, aury, peleryny, towarzyszy, smugi miecza, kręgi po skoku, pojazdy, emotki i fatality. Jest domyślnie włączona; wyłączysz ją w *Postać → Efekty graczy* i od tej chwili nic nie wychodzi. Możesz też tylko oglądać innych: wyłącz „Pokazuj moje innym”. Serwer gry nie bierze w tym udziału i nic od moda nie dostaje.

- **Co wychodzi:** co 2–30 sekund (a po emotce od razu) mod wysyła ustawienia tych efektów i pyta o graczy, których gra pokazuje w pobliżu. Zamiast nicków, UUID i adresu serwera wysyła ich skrót SHA-256. Smuga za postacią, kolory trafień, ślady stóp, teksty piosenek, skórki i nazwy Twoich własnych obrazków skrzydeł nie są wysyłane.
- **Podpis:** gra ma od Mojanga klucz do podpisywania czatu. Mod podpisuje nim wygląd i wysyła podpis z kluczem publicznym, tym samym, który gra podaje serwerom przy czacie. Klucz prywatny nie opuszcza gry, a mod nie używa hasła ani tokenu sesji.
- **To nie jest pełna anonimowość:** kto zna nick i adres serwera, może policzyć ten sam skrót. Klucz publiczny jest taki sam na każdym serwerze, dopóki Mojang go nie wymieni. Strona widzi też Twój adres IP, jak każda; w bazie zapisuje tylko jego skrót, żeby liczyć zapytania.
- **Jak długo:** wpis znika po wyjściu z serwera albo po wyłączeniu opcji. Gdy gra zostanie przerwana, przestaje działać po minucie.
- **Podszywanie się:** wygląd gracza premium pokazujemy tylko z dobrym podpisem jego konta, który sprawdza gra oglądającego. Nie podrobi go ani inny gracz, ani ktoś, kto przejąłby stronę. Gracze bez premium nie mają takiego klucza, więc ich wygląd ktoś mógłby podmienić.
- **Co najgorszego może przyjść ze strony:** ustawienia efektów w granicach suwaków z panelu. Mod nie przyjmuje stamtąd plików, obrazków, tekstów, adresów ani poleceń.
- Kod strony jest w folderze [`api`](api).

### Aktualizacje

Po starcie gry mod pyta raz o numer najnowszej wersji. Ustawienie *Ekran → Motyw → Aktualizacje* ma trzy możliwości: „Pobieraj w tle”, „Tylko powiadom” i „Wyłączone” (wtedy nie ma żadnego zapytania).

- **Sam pobiera** tylko w folderze wersji z instalatora lub ZIP-a. Pojedynczy plik w `mods` aktualizujesz przyciskiem. W Modrinth App mod tylko powiadamia, bo o pliki dba tam aplikacja.
- **Skąd:** wyłącznie z wydań tego repozytorium.
- **Podpis:** plik musi być podpisany kluczem Ed25519 autora. Klucz nie leży na GitHubie, więc przejęcie samego konta nie wystarczy, żeby wysłać graczom podmieniony plik. Klucz publiczny jest w [`Release.java`](src/main/java/pl/krs/visuals/update/Release.java). Bez dobrego podpisu mod nie wspomina o wydaniu, a plik jest kasowany. Podpis obejmuje plik moda, a nie instalator i paczki: pobierając je ręcznie, ufasz wydaniu na GitHubie.
- **Podmiana** następuje po zamknięciu gry. Robi ją osobny, krótki proces Javy, [`Swap`](src/main/java/pl/krs/visuals/update/Swap.java), bo Windows nie pozwala zmienić pliku działającej gry. Poprzednia wersja zostaje w `config/krsvisuals-aktualizacja/poprzednia.kopia`. Żeby do niej wrócić, wyłącz aktualizacje i skopiuj ją w miejsce pliku moda.
- Starsza wersja nigdy nie zastąpi nowszej. Fabric API i pozostałe mody się nie zmieniają: gdy nowe wydanie potrzebuje innych, mod go nie wgrywa i prosi o uruchomienie nowego instalatora.

### Dołączone mody

Instalator, ZIP i paczka `.mrpack` zawierają też mody innych autorów, w niezmienionej postaci i z sumami kontrolnymi w [`zrodla.json`](scripts/paczka/zrodla.json). Obietnice z tej strony dotyczą KRS Visuals, nie ich:

- **Fabric API**, **Sodium**, **Lithium**, **FerriteCore** i **ImmediatelyFast**,
- **EntityCulling**: tylko w `.mrpack`, jako odnośnik do Modrinth,
- **Simple Voice Chat** (henkelmax): używa mikrofonu i łączy się z czatem głosowym serwera, na którym grasz, ale tylko wtedy, gdy serwer też ma ten mod. Głos idzie na ten serwer. Pojedynczy plik `krs-visuals-X.Y.Z.jar` go nie zawiera.

### Program pomocniczy (Windows i macOS)

Funkcje muzyczne uruchamiają jeden proces. Na Windowsie to `powershell.exe` ze skryptem [`music.ps1`](src/main/resources/assets/krsvisuals/music.ps1), zapisanym jako `config/krsvisuals-muzyka.ps1`. Skrypt:

- odczytuje z Windowsa, co teraz gra, i przekazuje „pauza”, „dalej”, „wstecz”,
- mierzy głośność i wysokość dźwięku komputera; niczego nie nagrywa i nie zapisuje,
- odtwarza pliki z `config/krsvisuals-mp3`.

Proces startuje dopiero, gdy włączysz funkcję muzyczną albo odtwarzacz. Uruchamiany jest z `-ExecutionPolicy Bypass`, bo Windows domyślnie blokuje wszystkie skrypty; ustawienie dotyczy tylko tego procesu i nie zmienia systemu.

Na macOS to `/usr/bin/osascript` ze skryptem [`music.js`](src/main/resources/assets/krsvisuals/music.js), zapisanym jako `config/krsvisuals-muzyka.js`; polecenia od gry czyta z pliku `krsvisuals-muzyka.txt` obok. Odczytuje, co pokazuje panel „Teraz odtwarzane” systemu, przekazuje przyciski i odtwarza Twoje pliki. Nie mierzy dźwięku komputera. Jeśli system nie przyjmie przycisku, skrypt poprosi o to samą aplikację Muzyka albo Spotify, a macOS zapyta Cię wtedy o zgodę.

### Instalator

`KRS-Visuals.exe` powstaje z kodu w [`scripts/paczka/instalator`](scripts/paczka/instalator). Nie łączy się z internetem, nie prosi o uprawnienia administratora i nie czyta plików z kontami. Robi tylko to:

- dodaje folder `.minecraft/versions/KRS Visuals 1.21.11` z plikiem wersji i modami,
- dopisuje jedną pozycję do `launcher_profiles.json` (poprzednia treść zostaje obok w pliku `.krs-kopia`); jeśli launcher jest otwarty, prosi o zgodę na zamknięcie,
- na komputerze z co najmniej 12 GB pamięci ustawia w tej pozycji 4 GB dla gry; argumentów, które już tam są, nie zmienia,
- zakłada folder gry `%appdata%\KRS Visuals`, a gdy się zgodzisz, kopiuje do niego listę serwerów i podstawowe ustawienia,
- zapisuje czcionkę okna w folderze tymczasowym.

`KRS-Visuals-Mac.zip` robi to samo na macOS, w `~/Library/Application Support/minecraft` i `~/Library/Application Support/KRS Visuals`. Program składa się z dwóch skryptów z [`scripts/paczka/mac`](scripts/paczka/mac), które można przeczytać w środku. Nie ma podpisu Apple, dlatego system prosi o osobną zgodę na otwarcie.

„Odinstaluj” w tym samym programie usuwa folder wersji i pozycję z listy. Światy i ustawienia zostają.

### Pliki

Mod zapisuje w folderze `config` gry (pliki `krsvisuals*`), a przy aktualizacji podmienia własny plik `.jar`. Nie czyta tokenów, haseł ani plików kont.

Część tych obietnic pilnuje test [`PromisesTest`](src/test/java/pl/krs/visuals/project/PromisesTest.java): nowy adres, wysyłanie pakietów, dodatkowy proces albo odczyt konta zatrzymują budowę.
