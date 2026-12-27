# API efektów graczy

Mała strona, dzięki której gracze z KRS Visuals widzą nawzajem efekty, które mają na sobie. Serwer Minecrafta nie bierze w tym udziału.

## Co jest w bazie

Skrót z adresu serwera i UUID gracza, ustawienia efektów, podpis konta (z kluczem publicznym) i czas ostatniego potwierdzenia. Nie ma nicków, a adres IP służy tylko do liczenia zapytań i jest zapisywany jako skrót z sekretem. Wpis przestaje działać minutę po wyjściu gracza i jest potem usuwany. Skrót nie daje pełnej anonimowości: kto zna nick i serwer, może go odtworzyć.

## Uruchomienie na DirectAdminie

1. Subdomena `api.krusejd.pl`, włączone SSL (Let's Encrypt) i PHP 8.1 lub nowsze.
2. Nowa baza MySQL z użytkownikiem albo, bez MySQL, folder `.baza` obok `index.php` z plikiem `.htaccess` o treści `Require all denied` (SQLite). Tabele powstają same przy pierwszym zapytaniu.
3. Do folderu subdomeny wgraj `index.php` i `.htaccess`.
4. Skopiuj `config.example.php` jako `config.php` w tym samym folderze i wpisz dane bazy oraz losowy `secret`.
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

Próby: `python api/sprawdz.py http://127.0.0.1:8080` (z `--limit` na końcu także limit zapytań).
