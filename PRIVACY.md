# Polityka prywatności KRS Visuals

[English](PRIVACY.en.md) · [Ustawienia gry](docs/przewodnik.md) · [Połączenia z internetem](SECURITY.md)

Wersja robocza z 1 stycznia 2027 r. Dotyczy lokalnej wersji KRS Visuals dla Minecraft Java 1.21.11. **Statystyki FPS są wyłączone. W tej kompilacji nie można wysłać ich do usługi KRS.** Możesz sprawdzić wynik u siebie. Gra działa tak samo bez udziału w pomiarze.

## Jak decydujesz o pomiarze

1. Naciśnij **prawy Shift → Ustawienia → Statystyki FPS**. W pozostałych układach panelu wybierz **Ekran → Motyw → Statystyki FPS**. Otwarcie strony tylko pokazuje informację. Przycisk **Polityka prywatności** wyświetla ten dokument z pliku moda bez łączenia się z siecią.
2. **Zmierz lokalnie** uruchamia pojedynczy pomiar do oceny płynności gry. Powróć do gry. Klient pomija pierwsze 5 sekund i mierzy 60 sekund aktywnej rozgrywki, co najmniej 100 klatek. Menu, pauza, ładowanie i utrata fokusu przerywają zliczanie. Po powrocie klient pomija kolejne 5 sekund. Zmiana świata, obserwowanego przedziału albo stanu ograniczenia FPS rozpoczyna próbkę od nowa.
3. Na tej samej stronie zobaczysz wynik. **Kopiuj próbkę** umieszcza tylko opisane niżej wartości w schowku systemu. Inne programy, historia schowka lub jego synchronizacja mogą mieć do nich dostęp. Samodzielnie wybierasz, gdzie je wkleić. Nie dołączaj logów, zdjęć pulpitu ani danych konta.
4. **Wyłącz i usuń** natychmiast zatrzymuje licznik i usuwa wynik z modułu. Zamknięcie gry również kończy pomiar. Nie zapisujemy wyniku ani zgody w ustawieniach, skrótach, zestawach efektów lub kolejce wysyłek. Przycisk nie usuwa wcześniejszej kopii ze schowka ani danych przekazanych innym osobom.

Automatyczna jakość efektów używa własnego, krótkiego pomiaru czasu klatki do sterowania grafiką. Działa lokalnie, niezależnie od statystyk. Nie przekazuje modułowi statystyk historii ani ustawień sprzętu.

## Co zawiera jedna próbka

W trakcie pomiaru licznik używa czasu między kolejnymi klatkami świata. Dodaje czasy do sumy i zlicza je w przedziałach. Nie zapisuje przebiegu klatek. P99 opisuje czas, w którym zmieściło się 99% klatek. Wynik obejmuje czekanie na limit FPS lub synchronizację pionową.

| Pole | Wartość |
| --- | --- |
| Wersja | Numer formatu i numer wydania KRS, w tym ewentualne oznaczenie Classic |
| Średnia liczba FPS | Przedział o dolnej granicy 0, 30, 45, 60, 90, 120 albo 180 |
| P99 w ms | Przedział o dolnej granicy 0, 8, 12, 17, 25, 34 albo 50 |
| Ograniczenie FPS | Włączony limit w opcjach gry lub VSync, albo oba wyłączone |
| Jedna losowo dobrana cecha | Liczba procesorów logicznych dostępnych dla Javy (1–4, 5–8, 9+), liczba pikseli obrazu (do 1 MP, do 2,1 MP, więcej), ustawiony zasięg (do 8, 9–16, 17+ chunków) albo aktywność Żywej wody (tak lub nie) |

Panel pokazuje zakresy dla wartości zaokrąglonych w dół do liczb całkowitych. Każdy przedział FPS i p99 kończy się przed następną wymienioną granicą. Ostatni jest otwarty w górę. Losujemy **jedną** cechę, aby nie budować profilu sprzętu. Odczytujemy ją tylko podczas zamówionego pomiaru. Próbka nie zawiera IP, UUID, nicku, identyfikatora instalacji, adresu serwera gry, położenia, danych świata, czatu, nazw plików, listy modów, muzyki, dokładnej daty ani modelu komputera.

## Zanim powstanie usługa współdzielenia

W tej wersji nie podano jeszcze administratora ani publicznego kontaktu dla usługi statystyk. Z tego powodu wysyłka jest zablokowana zarówno w kliencie, jak i w domyślnej konfiguracji API. Nie przesyłaj wyników do publicznych zgłoszeń. Opis poniżej wyjaśnia przygotowany mechanizm i warunki jego uruchomienia.

- **Cel i wybór.** W skonfigurowanym wydaniu pełnoletni gracz może po obejrzeniu próbki i informacji o odbiorcy osobno wyrazić zgodę na przesłanie tej jednej próbki do `api.krusejd.pl`. Celem jest porównanie płynności na różnych komputerach i dobranie kosztu efektów. Podanie danych nie jest wymagane do zawarcia umowy ani do gry. Nie służy reklamie, profilowaniu ani podejmowaniu decyzji o graczu. Wybór 18+ to ograniczenie tej funkcji. Nie zbieramy wieku ani daty urodzenia.
- **Podstawa.** Dla opcjonalnego odczytu informacji na urządzeniu przewidujemy wcześniejszy wybór w ustawieniach. Dla ewentualnych danych osobowych przetwarzanych przy przekazaniu raportu przewidziana jest zgoda z art. 6 ust. 1 lit. a RODO. Odmowa lub cofnięcie zgody nie wpływa na grę. Możesz w każdej chwili wrócić i wybrać **Wyłącz i usuń**. Przerwiemy oczekujące żądanie, o ile nie zostało już odebrane. Nie ponawiamy go automatycznie. Cofnięcie nie wpływa na zgodność z prawem wcześniejszego przetwarzania.
- **Połączenie.** HTTPS szyfruje treść. Serwer i dostawcy infrastruktury widzą IP połączenia. W aplikacji nie zapisujemy tego adresu ani jego skrótu do statystyk. Przed włączeniem usługi trzeba ustalić administratora, kontakt, ewentualnego inspektora ochrony danych, odbiorców i miejsce przetwarzania, zasady transferów, podstawy i okresy przechowywania w infrastrukturze. Trzeba wyłączyć zapisywanie żądań i IP tej usługi w logach, także na serwerach pośredniczących, i zweryfikować kopie zapasowe. Informacje muszą być dostępne przed wyrażeniem zgody.
- **Baza.** API zwiększa osobne miesięczne liczniki przedziałów FPS i p99. Nie tworzy rekordu pojedynczego raportu i nie łączy wyników z kontami lub efektami graczy. Osobny licznik ruchu dla całej usługi zawiera jeden numer minuty i liczbę przyjętych próbek. Jest zastępowany w następnej aktywnej minucie i zerowany przy czyszczeniu po wygaśnięciu. Okres przechowywania statystyk obejmuje bieżący i dwa poprzednie miesiące kalendarzowe UTC. Czyszczenie następuje przy zapisie i eksporcie oraz wymaga regularnego uruchamiania także przy braku ruchu. W prywatnym eksporcie widoczne są wyłącznie komórki z co najmniej 20 próbkami. Liczba próbek nie oznacza liczby różnych graczy. Ten próg sam w sobie nie gwarantuje anonimowości.
- **Prawa.** W zakresie, w jakim przetwarzane są dane osobowe, można zwrócić się do administratora o dostęp, sprostowanie, usunięcie, ograniczenie przetwarzania i w stosownych przypadkach przeniesienie danych lub wnieść sprzeciw. Można też wnieść skargę do organu nadzorczego, w Polsce do [Prezesa UODO](https://uodo.gov.pl/). Nie gromadzimy dodatkowych identyfikatorów w celu wyszukania wkładu jednej osoby w liczniku zbiorczym. Takiego wkładu nie można indywidualnie wyodrębnić po zsumowaniu.

## Pozostałe funkcje klienta

Decyzja o statystykach nie steruje innymi połączeniami. Ustawienia wizualne, język i zestawy są lokalne. Instalator może na życzenie skopiować ustawienia i listę serwerów do profilu KRS. Mod nie pobiera tokenów ani plików kont launchera.

- **Efekty graczy** są domyślnie włączone na serwerach. Wymieniają wygląd, podpisy i skróty z identyfikatorów oraz adresu serwera. To dane pseudonimowe. Wpis wyglądu wygasa po minucie od ostatniego potwierdzenia. Wyłączenie kończy synchronizację i zleca usunięcie wpisu.
- **Aktualizacje** w pełnej edycji mogą przy uruchomieniu sprawdzić numer wydania i pobrać podpisane pliki. Wybierz **Motyw → Aktualizacje → Wyłączone**, aby zrezygnować.
- **Skórki i teksty piosenek** mogą wysłać odpowiednim usługom nazwę gracza lub informacje o utworze. Funkcje muzyczne mogą odczytać bieżące multimedia w systemie. Dane te nie wchodzą do statystyk. Minecraft, launcher oraz dołączone mody, w tym Simple Voice Chat, mają własne połączenia i zasady.

[Pełna lista adresów i przełączników](SECURITY.md) · [Zasady API](api/README.md)

Kontekst prawny opisują [RODO, w szczególności motywy 26 i 30 oraz art. 5–8, 11 i 13](https://eur-lex.europa.eu/eli/reg/2016/679/oj?locale=PL), [art. 399 Prawa komunikacji elektronicznej](https://api.sejm.gov.pl/eli/acts/DU/2024/1221/text.html) i [wytyczne EROD 2/2023](https://www.edpb.europa.eu/documents/guideline/guidelines-22023-on-technical-scope-of-art-53-of-eprivacy-directive_en).
