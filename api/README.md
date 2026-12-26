# API efektów graczy

Mała strona, dzięki której gracze z KRS Visuals widzą nawzajem swoje skrzydła, czapki i fatality. Serwer Minecrafta nie bierze w tym udziału.

## Co jest w bazie

Skrót z adresu serwera i UUID gracza, ustawienia efektów i czas ostatniego potwierdzenia. Nie ma nicków, a adres IP służy tylko do liczenia zapytań i jest zapisywany jako skrót z sekretem. Wpis przestaje działać minutę po wyjściu gracza i jest potem usuwany. Skrót nie daje pełnej anonimowości: kto zna nick i serwer, może go odtworzyć.

## Uruchomienie na DirectAdminie

1. Subdomena `api.krusejd.pl`, włączone SSL (Let's Encrypt) i PHP 8.1 lub nowsze.
2. Nowa baza MySQL z użytkownikiem albo, bez MySQL, folder `.baza` obok `index.php` z plikiem `.htaccess` o treści `Require all denied` (SQLite). Tabele powstają same przy pierwszym zapytaniu.
3. Do folderu subdomeny wgraj `index.php` i `.htaccess`.
4. Skopiuj `config.example.php` jako `config.php` w tym samym folderze i wpisz dane bazy oraz losowy `secret`.
   Ustaw mu uprawnienia 600.
5. Otwórz `https://api.krusejd.pl/`. Powinno być `{"name":"KRS Visuals","v":1}`.

## Zapytania

`POST /v1/sync`: `{"v":1,"me":{"id":[a,b],"key":k,"look":{...}},"ask":[[a,b,wersja],...]}`. `me` można pominąć. Odpowiedź: `next` (za ile sekund pytać znowu), `mine` (`ok` albo `taken`) i `looks` w kolejności pytań: `null` (nikogo takiego), `1` (bez zmian) albo `{"ver":..,"look":{..}}`.

`POST /v1/leave`: `{"v":1,"me":{"id":[a,b],"key":k}}` usuwa własny wpis.

Próby: `python api/sprawdz.py http://127.0.0.1:8080`.
