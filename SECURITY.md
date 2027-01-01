# Bezpieczeństwo

## Zgłaszanie luk

Zgłoś problem przez [prywatny formularz bezpieczeństwa](https://github.com/krusejdzik/krs-visuals/security/advisories/new). Podaj wersję, platformę i kroki potrzebne do odtworzenia. Pomiń klucze, tokeny, prywatne adresy serwerów i dane konta. Nie umieszczaj szczegółów w publicznym zgłoszeniu. Poprawki trafiają do najnowszego wydania.

## Skąd pobierać

Pobierz plik z [wydań tego repozytorium](https://github.com/krusejdzik/krs-visuals/releases) lub z kanału `pobierz-moda` na [Discordzie projektu](https://dc.krusejd.pl). Sprawdź jego sumę względem `SHA256SUMS.txt` z odpowiedniego wydania na GitHubie. Jeżeli sumy się różnią, nie uruchamiaj pliku. Robocza kompilacja z tą samą nazwą może zawierać inny kod.

W poniższych poleceniach zastąp przykładową nazwę pliku nazwą pobranego artefaktu. Wybierz polecenie dla swojego systemu.

| System | Odczyt sumy SHA-256 |
| --- | --- |
| Windows w PowerShell | `Get-FileHash -Algorithm SHA256 .\krs-visuals-1.0.5.jar` |
| macOS | `shasum -a 256 krs-visuals-1.0.5.jar` |
| Linux | `sha256sum krs-visuals-1.0.5.jar` |

Jeśli masz GitHub CLI, możesz też sprawdzić, z którego commita i procesu GitHub Actions pochodzi plik wydania. Poświadczenie budowy i podpis sprawdzany przez aktualizator służą do oddzielnych kontroli.

```sh
gh attestation verify krs-visuals-1.0.5.jar --repo krusejdzik/krs-visuals
```

## Co mod robi poza rysowaniem

### Serwer gry

Mod nie wysyła na serwer własnych pakietów, nie zmienia ruchu ani ataków i nie steruje postacią. Gdy włączysz „Pomiń paczki”, gra sama odpowiada serwerowi, że paczka tekstur została odrzucona, tak jak po ustawieniu „Wyłączone” przy serwerze. Paczkę wymaganą gra pobiera i wczytuje zwyczajnie, a mod zmienia tylko kolejność tekstur na Twoim ekranie; serwer nigdy nie dostaje nieprawdziwej odpowiedzi.

Opcjonalna **Blokada slotów** zatrzymuje lokalnie próby wyjęcia i wyrzucenia przedmiotów z wybranych miejsc na pasku. Nie przenosi przedmiotów, nie przywraca ich po zmianie i nie wysyła własnych pakietów. Numery slotów i stan ochrony zostają w lokalnych ustawieniach poza zestawami graficznymi.

### Internet

Mod nie zawiera reklam. Pomiar statystyczny jest domyślnie wyłączony. Poniżej opisano połączenia poszczególnych funkcji. „Efekty graczy” i „Aktualizacje” są włączone od początku.

| Adres | Kiedy | Co wysyła |
|---|---|---|
| `krusejdzik.github.io` | start gry, gdy „Aktualizacje” nie są wyłączone | nic, tylko pyta o numer najnowszej wersji |
| `github.com`, `release-assets.githubusercontent.com` i `objects.githubusercontent.com` | jest nowsza wersja | nic, pobiera podpis, a potem plik moda |
| `music.youtube.com`, `lrclib.net`, `lyrics-api.boidu.dev` | włączone teksty piosenek | tytuł, wykonawcę i długość piosenki |
| `skinsystem.ely.by`, `api.mojang.com`, `sessionserver.mojang.com` | pobierasz skórkę po nicku | podany nick (Mojang odpowiada jego identyfikatorem) |
| `api.krusejd.pl` | włączone „Efekty graczy” (**domyślnie włączone**), tylko na serwerze | ustawienia efektów, które masz na sobie, podpis Twojego konta oraz skróty z adresu serwera i UUID: Twojego i graczy obok |
| `skinsystem.ely.by` | włączone „Skórki innych z Ely.by” (domyślnie wyłączone) | nicki graczy ze zwykłą skórką |

Pliki skórek są pobierane tylko z serwerów Ely.by i Mojanga. Przyciski odtwarzacza mogą otworzyć w przeglądarce `music.youtube.com` albo `open.spotify.com`. Jak przy każdym połączeniu, usługa widzi Twój adres IP.

### Dobrowolne statystyki wydajności

[Polityka prywatności](PRIVACY.md) obejmuje osobny pomiar. Bez działania gracza licznik statystyczny nie odczytuje parametrów sprzętu ani klatek. Po rozpoczęciu przechowuje próbkę w pamięci. Wyłączenie zatrzymuje pomiar, usuwa wynik i przerywa ewentualną trwającą wysyłkę. Nie usuwa kopii ze schowka ani danych już odebranych przez odbiorcę. Zestawy, konfiguracja gry i aktualizator nie włączają statystyk.

W tej kompilacji publiczna wysyłka jest zablokowana. W skonfigurowanym wydaniu `https://api.krusejd.pl/v1/performance` dostanie dopiero za osobną zgodą gracza jedną próbkę z przedziałami FPS i p99 czasu klatki, stanem limitu, wersją wydania i jedną losowo wybraną kategorią. Bez danych konta, nazwy urządzenia, precyzyjnego modelu sprzętu, czasu sesji, identyfikatora instalacji, adresu serwera ani danych świata. Zewnętrzny serwer widzi IP połączenia. Aplikacja nie zapisuje IP ani jego skrótu w statystykach. Przed uruchomieniem trzeba osobno zweryfikować logi infrastruktury oraz informacje dla graczy. [Instrukcja API](api/README.md).

### Efekty graczy

Opcja „Efekty graczy” pokazuje innym graczom z KRS Visuals efekty, które masz na sobie, a Tobie ich: skrzydła, czapki, aureole, aury, peleryny, towarzyszy, smugi miecza, kręgi po skoku, pojazdy, emotki i fatality. Jest domyślnie włączona; wyłączysz ją w *Postać → Efekty graczy*. Po wyłączeniu mod próbuje jeszcze usunąć swój wpis i kończy synchronizację. Możesz też tylko oglądać innych: wyłącz „Pokazuj moje innym”. Serwer gry nie bierze w tym udziału i nic od moda nie dostaje.

- **Co wychodzi:** co 2–30 sekund (po emotce może zapytać wcześniej) mod wysyła ustawienia tych efektów i pyta o graczy, których gra pokazuje w pobliżu. Zamiast nicków, UUID i adresu serwera wysyła ich skrót SHA-256. Smuga za postacią, kolory trafień, ślady stóp, teksty piosenek, skórki i nazwy Twoich własnych obrazków skrzydeł nie są wysyłane.
- **Podpis:** gra ma od Mojanga klucz do podpisywania czatu. Mod podpisuje nim wygląd i wysyła podpis z kluczem publicznym, tym samym, który gra podaje serwerom przy czacie. Klucz prywatny nie opuszcza gry, a mod nie używa hasła ani tokenu sesji.
- **To nie jest pełna anonimowość:** kto zna nick i adres serwera, może policzyć ten sam skrót. Klucz publiczny jest taki sam na każdym serwerze, dopóki Mojang go nie wymieni. Strona widzi też Twój adres IP, jak każda; w bazie zapisuje tylko jego skrót, żeby liczyć zapytania.
- **Jak długo:** wpis znika po wyjściu z serwera albo po wyłączeniu opcji. Gdy gra zostanie przerwana, przestaje działać po minucie.
- **Podszywanie się:** wygląd gracza premium pokazujemy tylko z dobrym podpisem jego konta, który sprawdza gra oglądającego. Nie podrobi go ani inny gracz, ani ktoś, kto przejąłby stronę. Gracze bez premium nie mają takiego klucza, więc ich wygląd ktoś mógłby podmienić.
- **Co najgorszego może przyjść ze strony:** ustawienia efektów w granicach suwaków z panelu. Mod nie przyjmuje stamtąd plików, obrazków, tekstów, adresów ani poleceń.
- Po rozłączeniu klient zwalnia dane poprzedniej sesji. Akceptuje najwyżej 900 000 bajtów w jednej odpowiedzi, sprawdza liczbę odpowiedzi i długość identyfikatorów oraz ogranicza głębokość dokumentu JSON.
- Kod strony jest w folderze [`api`](api). [Instrukcja administratora](api/README.md) opisuje wymagania dla TLS, konfiguracji i testów lokalnych.

### Aktualizacje

Wariant Classic i środowisko deweloperskie nie uruchamiają aktualizatora. Pełny klient odczytuje oznaczenie wariantu z własnych metadanych Fabric. Brak lub nieznana wartość również wyłącza aktualizator. Warianty nie ładują modułów na podstawie ścieżek z ustawień.

Po starcie gry mod pyta raz o numer najnowszej wersji. Ustawienie *Ekran → Motyw → Aktualizacje* ma trzy możliwości: „Pobieraj w tle”, „Tylko powiadom” i „Wyłączone” (wtedy nie ma żadnego zapytania).

- **Sam pobiera** tylko w folderze wersji z instalatora lub ZIP-a. Pojedynczy plik w `mods` i moda w Modrinth App aktualizujesz przyciskiem: bez kliknięcia nic się nie pobiera.
- **Skąd:** wyłącznie z wydań tego repozytorium.
- **Podpis:** plik musi być podpisany kluczem Ed25519 autora. Klucz nie leży na GitHubie, więc przejęcie samego konta nie wystarczy, żeby wysłać graczom podmieniony plik. Klucz publiczny jest w [`Release.java`](src/main/java/pl/krs/visuals/update/Release.java). Bez dobrego podpisu mod nie wspomina o wydaniu, a plik jest kasowany. Podpis obejmuje plik moda, a nie instalator i paczki: pobierając je ręcznie, ufasz wydaniu na GitHubie.
- **Podmiana** następuje po zamknięciu gry. Robi ją osobny, krótki proces Javy, [`Swap`](src/main/java/pl/krs/visuals/update/Swap.java), bo Windows nie pozwala zmienić pliku działającej gry. Poprzednia wersja zostaje w `config/krsvisuals-aktualizacja/poprzednia.kopia`. Żeby do niej wrócić, wyłącz aktualizacje i skopiuj ją w miejsce pliku moda.
- Starsza wersja nigdy nie zastąpi nowszej. Fabric API i pozostałe mody się nie zmieniają: gdy nowe wydanie potrzebuje innych, mod go nie wgrywa i prosi o uruchomienie nowego instalatora.

Przy zamykaniu gry klient ponownie porównuje sumy SHA-256 zainstalowanego i pobranego pliku. Pomocnik Javy otrzymuje nazwy i sumy przez standardowe wejście. Przed podmianą ponawia weryfikację pod blokadą. Jeśli pliki się zmieniły, przerywa operację. Podczas pobierania obowiązują limit 64 MiB i lista dozwolonych serwerów HTTPS, także po przekierowaniu. Podpis aktualizacji nie chroni przed innym programem, który ma już prawo zapisu do folderu gry lub może wykonywać kod w procesie Minecrafta.

### Dołączone mody

Instalator i ZIP zawierają też mody innych autorów. Skrypt pakujący sprawdza rozmiar, SHA-512 i SHA-1 pobranych modów zgodnie z [`zrodla.json`](scripts/paczka/zrodla.json), również dla plików z lokalnej pamięci podręcznej. W `.mrpack` launcher pobiera zależności wskazane w indeksie. Każdy z tych modów ma własne zasady przetwarzania danych.

Przed złożeniem każdej paczki i raz w tygodniu [kontrola bibliotek](scripts/paczka/sprawdz_biblioteki.py) sprawdza, czy Modrinth nie wycofał dołączonych modów, czy sumy bibliotek Fabric zgadzają się z repozytorium, czy w plikach nie ma niespodziewanych programów i czy baza [OSV](https://osv.dev) nie zna podatności tych bibliotek. Problem zatrzymuje wydanie. Kontrola działa na GitHubie, nie w grze. Nie wykrywa złośliwego kodu, którego nikt jeszcze nie zgłosił.

- **Fabric API**, **Sodium**, **Lithium**, **FerriteCore** i **ImmediatelyFast**,
- **EntityCulling**: tylko w `.mrpack`, jako odnośnik do Modrinth,
- **Simple Voice Chat** (henkelmax) używa mikrofonu i łączy się z obsługującym go serwerem. Sam JAR KRS nie zawiera czatu.

Przy pierwszym uruchomieniu wersji z paczki z zainstalowanym czatem, gdy brakuje `config/voicechat/voicechat-client.properties`, KRS tworzy ten plik z opcją `run_local_server=false`. Wyłącza to lokalny serwer głosowy w grze jednoosobowej i w świecie otwartym na LAN. Istniejące ustawienia zostają zachowane. Dostęp do rozmów na zdalnym serwerze i konfiguracja mikrofonu pozostają w gestii Simple Voice Chat. [Opis opcji u autora czatu](https://modrepo.de/minecraft/voicechat/wiki/client_config).

### Program pomocniczy (Windows i macOS)

Funkcje muzyczne uruchamiają jeden proces. Na Windowsie to `powershell.exe` ze skryptem [`music.ps1`](src/main/resources/assets/krsvisuals/music.ps1), w osobnym, losowo nazwanym katalogu `config/krsvisuals-muzyka-*`. Skrypt wykonuje następujące czynności.

- odczytuje z Windowsa, co teraz gra, i przekazuje „pauza”, „dalej”, „wstecz”,
- mierzy głośność i wysokość dźwięku komputera; niczego nie nagrywa i nie zapisuje,
- odtwarza pliki z `config/krsvisuals-mp3`.

Proces startuje dopiero, gdy włączysz funkcję muzyczną albo odtwarzacz. Uruchamiany jest z `-ExecutionPolicy Bypass`, bo Windows domyślnie blokuje wszystkie skrypty; ustawienie dotyczy tylko tego procesu i nie zmienia systemu.

Na macOS to `/usr/bin/osascript` ze skryptem [`music.js`](src/main/resources/assets/krsvisuals/music.js), w takim samym katalogu tymczasowym. Polecenia od gry czyta z pliku `commands.txt` obok. Po zakończeniu procesu klient próbuje usunąć jego pliki. Odczytuje, co pokazuje panel „Teraz odtwarzane” systemu, przekazuje przyciski i odtwarza Twoje pliki. Nie mierzy dźwięku komputera. Jeśli system nie przyjmie przycisku, skrypt poprosi o to samą aplikację Muzyka albo Spotify, a macOS zapyta Cię wtedy o zgodę.

### Instalator

`KRS-Visuals.exe` powstaje z kodu w [`scripts/paczka/instalator`](scripts/paczka/instalator). Nie łączy się z internetem, nie prosi o uprawnienia administratora i nie czyta plików z kontami. Robi tylko to:

- dodaje folder `.minecraft/versions/KRS Visuals 1.21.11` z plikiem wersji i modami,
- dopisuje jedną pozycję do `launcher_profiles.json` (poprzednia treść zostaje obok w pliku `.krs-kopia`); jeśli launcher jest otwarty, prosi o zgodę na zamknięcie,
- na komputerze z co najmniej 12 GB pamięci ustawia w tej pozycji 4 GB dla gry; argumentów, które już tam są, nie zmienia,
- zakłada folder gry `%appdata%\KRS Visuals`, a gdy się zgodzisz, kopiuje do niego listę serwerów i podstawowe ustawienia,
- zapisuje czcionki i film z interfejsu w osobnym katalogu tymczasowym, a po zamknięciu okna próbuje usunąć tylko własne pliki.

`KRS-Visuals-Mac.zip` robi to samo na macOS, w `~/Library/Application Support/minecraft` i `~/Library/Application Support/KRS Visuals`. Program składa się z dwóch skryptów z [`scripts/paczka/mac`](scripts/paczka/mac), które można przeczytać w środku. Nie ma podpisu Apple, dlatego system prosi o osobną zgodę na otwarcie.

„Odinstaluj” w tym samym programie usuwa folder wersji i pozycję z listy. Światy i ustawienia zostają.

Instalator Windows sprawdza sumę SHA-256 wbudowanego archiwum. Instalator macOS sprawdza sumę każdego kopiowanego pliku wersji. Niezgodność przerywa instalację przed podmianą wersji. Te sumy wykrywają uszkodzenie danych. Pochodzenie całego instalatora sprawdzaj osobno według instrukcji na początku dokumentu.

Instalatory chronią również przed jednoczesnym zapisem przez dwie kopie programu. Na Windowsie blokada obejmuje sesję użytkownika. Na macOS obowiązuje dla danego folderu Minecrafta podczas instalacji lub usuwania. Oba instalatory sprawdzają listy profili przed podmianą wersji. Tworzą nowy katalog obok poprzedniego, zachowują dodatkowe pliki gracza i sprawdzają, czy launcher nie zmienił listy w trakcie instalacji. W razie błędu zapisu próbują przywrócić wersję i zmienione listy. Po odinstalowaniu własnych modów szukaj w `twoje-mody`, a dodatkowych plików w `twoje-pliki` w katalogu gry. Nazwy zajęte przez poprzednie kopie dostają kolejny numer. Nagła utrata zasilania nadal może przerwać operację pomiędzy zapisami.

### Pliki

Mod zapisuje głównie pliki `krsvisuals*` w folderze `config`. Wyjątki opisane powyżej to utworzenie początkowej konfiguracji czatu w paczce oraz podmiana własnego pliku `.jar` podczas aktualizacji. Mod nie pobiera tokenów ani plików kont launchera.

Zestawy efektów zachowują ustawienia prywatności, paczek serwerowych, jakości i aktualizacji. Przed włączeniem funkcji muzyki lub skórek z aktywnym pobieraniem z Ely.by gracz może wczytać zestaw z pominięciem tych funkcji. Decyzja dotyczy zawartości odczytanej przed wyświetleniem pytania. Skróty do tych modułów nie przechodzą z plikiem zestawu.

Przy błędzie odczytu głównych ustawień klient wyłącza synchronizację wyglądu i aktualizacje. W istniejącym pliku brakujące lub uszkodzone pole zgody na udostępnianie, wysyłanie własnego wyglądu lub aktualizacje oznacza wyłączenie danej funkcji. Przy pierwszym uruchomieniu bez pliku obowiązują ustawienia początkowe opisane wyżej. Gdy możliwe jest zachowanie oryginału, nieprawidłowy plik trafia przy pierwszym zapisie do kopii `krsvisuals-*.broken`. Plików nieczytelnych i większych niż 2 MiB klient nie nadpisuje.

Przy włączonym maskowaniu haseł tryb transmisji tymczasowo porównuje argumenty rozpoznanej komendy z odpowiedzią serwera, żeby ukryć powtórzenie na czacie. Czyści własny bufor po 10 sekundach podczas gry, po wyłączeniu ochrony lub po rozłączeniu. Maskowanie dotyczy obrazu na ekranie. Treść wpisanego polecenia wciąż trafia do serwera gry i może być dostępna w historii czatu lub w innych modach.

Część tych obietnic pilnuje test [`PromisesTest`](src/test/java/pl/krs/visuals/project/PromisesTest.java): nowy adres, wysyłanie pakietów, dodatkowy proces albo odczyt konta zatrzymują budowę.
