# API KRS Visuals

[Statystyki wydajności](#statystyki-wydajności) · [Testy](#sprawdzenie-przed-wdrożeniem) · [Polityka prywatności](../PRIVACY.md)

## Efekty graczy

Mała strona, dzięki której gracze z KRS Visuals widzą nawzajem efekty, które mają na sobie. Serwer Minecrafta nie bierze w tym udziału.

### Co jest w bazie efektów

Skrót z adresu serwera i UUID gracza, ustawienia efektów, podpis konta (z kluczem publicznym) i czas ostatniego potwierdzenia. Nie ma nicków, a adres IP służy tylko do liczenia zapytań i jest zapisywany jako skrót z sekretem. Wpis przestaje działać minutę po wyjściu gracza i jest potem usuwany. Skrót nie daje pełnej anonimowości: kto zna nick i serwer, może go odtworzyć.

## Uruchomienie na DirectAdminie

1. Subdomena `api.krusejd.pl`, włączone SSL (Let's Encrypt) i PHP 8.1 lub nowsze. Serwer sprawdza szyfrowanie połączenia w zmiennej Apache `HTTPS`. Jeśli TLS kończy się na odwrotnym proxy, skonfiguruj je z administratorem hostingu przed wdrożeniem. Serwer powinien rozpoznawać wyłącznie żądania z tego zaufanego proxy. Sam nagłówek `X-Forwarded-Proto` przesłany przez klienta nie wystarcza.
2. Nowa baza MySQL z użytkownikiem albo, bez MySQL, folder `.baza` obok `index.php` z plikiem `.htaccess` o treści `Require all denied` (SQLite). Tabele powstają same przy pierwszym zapytaniu.
3. W folderze subdomeny potrzebne są `index.php`, `storage.php`, `metrics.php` i `.htaccess`. Nie umieszczaj tam narzędzi konsolowych, testów ani kopii bazy.
4. Skopiuj `config.example.php` jako `config.php` w tym samym folderze i wpisz dane bazy oraz losowy `secret` mający co najmniej 32 bajty. Sprawdź również długość sekretu przed aktualizacją. Krótszy lub przykładowy sekret zatrzyma synchronizację.
   Ustaw mu uprawnienia 600.
5. Otwórz `https://api.krusejd.pl/`. Powinno być `{"name":"KRS Visuals","v":2}`.

## Zapytania

`POST /v2/sync`: `{"v":2,"me":{"id":[a,b],"key":k,"text":"{...}","proof":[...]},"ask":[[a,b,wersja],...]}`. `text` to wygląd zapisany jako tekst, bo podpis obejmuje dokładnie te znaki; `proof` może być `null` (gracz bez premium). `me` można pominąć. Odpowiedź: `next` (za ile sekund pytać znowu), `mine` i `looks` w kolejności pytań: `null` (nikogo takiego), `1` (bez zmian) albo lista do czterech wpisów z `ver`, `text` i `proof`. Grający sam wybiera ten, którego podpis się zgadza.

`POST /v2/leave`: `{"v":2,"me":{"id":[a,b],"key":k}}` usuwa własny wpis.

## Ochrona

- Przyjmowane są tylko znane efekty i proste wartości: liczby, przełączniki, krótkie nazwy i kolory. Cała reszta jest odrzucana.
- Zapytania do bazy mają osobno przekazywane wartości, a strona nie pokazuje treści błędów.
- Limity: rozmiar zapytania i odpowiedzi, liczba zapytań na minutę i wpisów z jednego adresu, liczba wpisów na gracza i w całej bazie.
- Strona niczego nie poświadcza. Podpis konta sprawdza gra oglądającego, więc przejęcie strony nie pozwala ubrać cudzego konta premium.
- `config.php` i `.baza` są zamknięte w `.htaccess`. Limity nie zastąpią ochrony hostingu przed dużym atakiem z wielu adresów; wtedy efekty innych znikają, a gra działa dalej.

## Sprawdzenie przed wdrożeniem

W katalogu projektu uruchom `python3 api/test_local.py --limit`. Potrzebne są PHP CLI 8.1 lub nowsze z rozszerzeniem PDO SQLite i Python 3. Skrypt tworzy katalog tymczasowy, sprawdza odrzucanie przykładowego sekretu, uruchamia kopię API na `127.0.0.1` z pustą bazą i usuwa ją po próbie. Własną ścieżkę do PHP można podać przez `--php`. Ten test nie obejmuje reguł Apache ani konfiguracji hostingu.

Dla już uruchomionej lokalnej instancji dostępny jest też `python3 api/sprawdz.py http://127.0.0.1:8080`. Testy zapisują sztuczne wpisy. Korzystaj z osobnej bazy do prób.

## Statystyki wydajności

Moduł działa niezależnie od synchronizacji efektów. Domyślna konfiguracja nie dopuszcza przyjmowania próbek przez sieć. Otwieranie klienta, sprawdzanie aktualizacji ani import ustawień nie uruchamiają pomiaru. Próbki to obserwacje z różnych warunków gry. Nie da się na ich podstawie policzyć użytkowników ani wykazać przewagi nad czystą grą. Użyj [kontrolowanych porównań](../docs/wydajnosc.md) do oceny zmian kodu.

### Lokalna analiza bez serwera

Wymagane są PHP CLI 8.1+ i PDO SQLite. Pracuj w prywatnym katalogu poza stroną WWW. Przykład używa wersji 1.0.5 i przyjmuje również 1.0.5-classic. Uruchom z korzenia projektu.

```sh
umask 077
mkdir -p run/Statystyki
cd run/Statystyki
php ../../api/metrics_cli.php init --local 1.0.5
php ../../api/metrics_cli.php import --local 1.0.5
php ../../api/metrics_cli.php report --local 1.0.5
php ../../api/metrics_cli.php purge --local 1.0.5
```

Podczas `import` wklej osobno w kolejnych liniach próbki przekazane dobrowolnie do tej analizy. Zakończ wejście przez Ctrl+D, a na Windowsie przez Ctrl+Z i Enter. Polecenie nie pobiera schowka ani nie zapisuje pliku wejściowego. Nie wklejaj próbek wprost do poleceń powłoki ani do publicznych zgłoszeń. Nie gromadź adresów zwrotnych i nadawców obok statystyk. Import jest transakcyjny, do 1000 próbek na raz. Błąd odrzuca całą partię. Powtórzenie importu zwiększy liczniki ponownie.

Tryb `--local` korzysta wyłącznie z `performance.sqlite` w bieżącym katalogu. Nie ładuje `config.php`. Próbki trafiają do miesiąca ich przyjęcia. Dla każdej komórki z co najmniej 20 próbkami `report` wypisuje jeden wiersz CSV na standardowe wyjście. Pusty raport ma tylko nagłówek. Eksport kontroluj jak inne dane prywatne. Nie publikuj kolejnych zbliżonych zestawień, z których można odtworzyć pojedynczą zmianę. Usuń przeterminowane kopie i pliki ręcznego eksportu.

Aby porównać wersje, otwórz lokalnie [wykresy statystyk](../scripts/statystyki.html) i wybierz **Otwórz CSV**. Arkusz tworzy np. `php ../../api/metrics_cli.php report --local 1.0.5 > raport.csv` w opisanym prywatnym katalogu. Widok nie łączy się z siecią. Odrzuca wiersze z liczebnością poniżej progu, nieprawidłowymi polami lub powtórzonym kluczem. Wybierz miesiąc, wersję, ewentualną wersję porównawczą, ograniczenie, grupę i miarę. Usunięcie podglądu nie usuwa pliku na dysku.

### Format i interpretacja

Klient zna jedną drogę `POST https://api.krusejd.pl/v1/performance`. Wymaga HTTPS, `Content-Type: application/json` i długości do 128 bajtów. Przyjmowana jest wyłącznie kanoniczna postać z dokładną kolejnością pól, bez spacji i powtórzeń. Poniżej przykład syntetyczny.

```json
{"v":1,"release":"1.0.5","limited":0,"group":"threads","tier":1,"fps":4,"p99":2}
```

| Pole | Dopuszczalne wartości |
| --- | --- |
| `v`, `release` | Protokół 1 i numer dozwolonej kompilacji na liście operatora, maksymalnie 32 numery |
| `limited` | 0 bez ograniczeń w ustawieniach, 1 przy limicie klatek lub VSync |
| `group`, `tier` | `threads` od 0 do 2 oznacza 1–4, 5–8, 9+ procesorów logicznych widocznych dla Javy |
| | `pixels` od 0 do 2 oznacza do 1 MP, powyżej 1 do 2,1 MP, powyżej 2,1 MP |
| | `view` od 0 do 2 oznacza ustawiony zasięg do 8, 9–16, 17+ chunków |
| | `water` ma 0 dla nieaktywnej i 1 dla aktywnej Żywej wody |
| `fps`, `p99` | Indeksy od 0 do 6 odpowiadają dolnym granicom w [polityce](../PRIVACY.md#co-zawiera-jedna-próbka). W CSV `90..120` oznacza od 90 włącznie do 120 wyłącznie. |

Zapis zwiększa w jednej transakcji dwa osobne liczniki. Porównuj rozkłady tej samej metryki w jednakowych grupach i przy zgodnym stanie ograniczenia klatek. W przykładzie próbka zasila osobno zakres FPS 90–poniżej 120 i p99 od 12 do poniżej 17 ms. Zsumowanie obu metryk policzy próbkę dwa razy. Brak wiersza w eksporcie oznacza od 0 do 19 próbek, więc nie wyliczaj z niego dokładnych średnich, percentyli ani liczby badanych komputerów.

Sukces zwraca pustą odpowiedź 204. Klient nie podejmuje ponownej próby. Dane o dodatkowych polach, niewłaściwych typach, z parametrami w URL, cookies lub nagłówkiem autoryzacji są odrzucane. Odrębny licznik ogranicza całą usługę do 120 przyjęć na minutę. Nie korzysta z IP, skrótów, kont ani tabel efektów. Nie ma publicznego odczytu. Otwarty formularz może otrzymać fikcyjne lub powtórzone dane. Nie wykorzystuj wyników do rozliczeń ani oceny pojedynczego gracza.

### Przed udostępnieniem usługi

1. Zachowaj blokadę do osobnego zatwierdzenia wdrożenia. Sprawdź podstawę prawną, administratora i kontakt, odbiorców, lokalizacje i transfery, zasady dla nieletnich, sposób wykazania zgody, prawa gracza i retencję. Uzupełnij informacje w obu językach w [SharingNotice](../src/main/java/pl/krs/visuals/metrics/SharingNotice.java) i w politykach. Klient wymaga odbiorcy i pełnej treści przed osobną zgodą 18+. Nie zbiera daty urodzenia. Samo oświadczenie może nie wystarczyć w konkretnym wdrożeniu.
2. Zweryfikuj HTTPS. Wyłącz zapisy IP, treści i metadanych żądań tej trasy w serwerze, CDN, proxy, monitoringu, diagnostyce, dziennikach SQL i kopiach. Ogranicz ciało żądania także na serwerze HTTP. Jeżeli hosting nie spełnia warunków, zostaw usługę wyłączoną. Nie łącz statystyk z danymi efektów. `logs_reviewed` to deklaracja operatora, nie zmienia konfiguracji infrastruktury.
3. Konsolę i kopię plików `storage.php`, `metrics.php` oraz prywatny `config.php` przechowuj poza katalogiem publicznym. Przed aktywacją uruchom `php metrics_cli.php init` z tej prywatnej kopii. Polecenia bez `--local` korzystają ze wskazanej tam bazy. Obsługiwane zapytania przygotowano dla SQLite 3.24+ i MySQL z InnoDB. Ogranicz prawa użytkownika usługi. Kontrola eksportu i zakładanie tabel należą do operatora.
4. `krs_performance` przechowuje bieżący i dwa poprzednie miesiące UTC. Starsze wiersze znikają przy zapisie i eksporcie. Uruchamiaj `php metrics_cli.php purge` codziennie, także gdy ruch ustał. Sprawdź usuwanie przeterminowanych kopii zapasowych i wygasłych danych licznika `krs_performance_rate`. Po zamknięciu usługi usuń pozostałe liczniki i kopie zgodnie z polityką.
5. Testuj na wydzielonej bazie, z oddzielnym numerem kompilacji. Dopiero po wszystkich kontrolach w zatwierdzonej wersji można uzupełnić `performance.releases` i ustawić `enabled` oraz `logs_reviewed` na wartości logiczne `true`. Żadna odpowiedź serwera nie uruchamia klienta. Wyłączenie `enabled` zatrzymuje przyjmowanie raportów bez wpływu na efekty graczy.

`python3 api/test_local.py --limit` sprawdza zamkniętą konfigurację, protokół, brak zapisu identyfikatorów, błędy transakcji, retencję i eksport na sztucznych danych. Tymczasowy router symuluje zmienną HTTPS. Oddzielnie sprawdź reguły i rzeczywiste szyfrowanie na docelowym serwerze.
