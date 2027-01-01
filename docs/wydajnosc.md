# Wydajność KRS Visuals

[Ustawianie jakości](przewodnik.md#płynność-gry) · [Metoda i wcześniejsze testy](pomiary-bazowe.md) · [Zgłoś spadek FPS](https://github.com/krusejdzik/krs-visuals/issues/new?template=wydajnosc.yml)

Pomiar lokalnej kompilacji dla Minecraft Java 1.21.11 po połączeniu z `feature/zywa-woda` (`c42cecc`). Wyniki dotyczą jednej maszyny i opisanej wersji roboczej. Sprzęt, zasięg, miejsce w grze i inne aplikacje mają duży wpływ na wynik.

> Pomiar powstał na mocno obciążonym Macu przed dodaniem modułu statystyk i ostatnimi zmianami obliczeń kamery oraz wody. Nowsza kompilacja ma inną sumę kontrolną. Nie zmierzono dla niej FPS. [Dobrowolne statystyki](../PRIVACY.md) służą do oceny rozkładu płynności gry w różnych warunkach.

## Co zyskujesz, co kosztuje

| Sceny w 720p | Czysta gra | Same mody | KRS z GitHuba | Po integracji | Do gry | Do modów | Do KRS z GitHuba |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Start | 323,4 | 484,1 | 394,9 | **603,2** | +86,5% | +24,6% | +52,8% |
| Efekty | 325,7 | 532,7 | 348,5 | **558,1** | +71,3% | +4,8% | +60,1% |

**Start** obejmuje cztery widoki z domyślnymi efektami klienta. **Efekty** obejmują cztery widoki z dodatkowymi efektami świata. Podajemy FPS. Ostatnie trzy kolumny porównują badaną paczkę z każdą bazą w tej samej grupie.

[Cel pomiaru](pomiary-bazowe.md#fps) zakłada spadek o najwyżej 5% względem samych modów wydajnościowych przy ustawieniach startowych. Zmiana wyniosła **+24,6%**, więc wynik mieści się w założonej granicy. Limit dotyczy podsumowania czterech scen. W poszczególnych miejscach koszt może być inny. Licząc każdy z trzech bloków osobno, paczka miała wyższy FPS od czystej gry w **3/3** bloków startowych i **3/3** bloków z efektami. Różnice względem KRS z GitHuba warto porównać z rozrzutem wyników poniżej.

- W porównaniu z czystą grą uwzględniamy także działanie Sodium, Lithium, FerriteCore i ImmediatelyFast. Wariant „Same mody” ma te cztery mody oraz Fabric z Fabric API. Obie wersje KRS zawierają dodatkowo klienta KRS i Simple Voice Chat z wyłączoną obsługą głosową w testowanym świecie. Nie używano EntityCulling w tych seriach.
- „KRS z GitHuba” ma kod `c42cecc` z jedną poprawką nazwy funkcji shadera nieba potrzebną na macOS. Wersja „Po integracji” korzysta z tych samych modów zewnętrznych. Przy włączonych efektach zmiana czasu CPU na klatkę wyniosła **−19,7%**, a objętości alokacji **−13,8%** względem wersji z GitHuba.
- Na rzece z włączoną Żywą wodą zmiana FPS wyniosła **+22,1%**, a pod powierzchnią **+123,4%** względem KRS z GitHuba. W obrębie badanej paczki różnica między sceną rzeki z efektem i bez niego wyniosła **−0,2%**. To dwa oddzielne odcinki trasy. Wahania obciążenia mogą przeważyć nad różnicami kodu.

## Sceny

| Sceny w 720p | Czysta gra | Same mody | KRS z GitHuba | Po integracji | Do gry | Do modów | Do KRS z GitHuba |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Rzeka | 463,8 | 462,6 | 326,3 | **480,1** | +3,5% | +3,8% | +47,1% |
| Las | 219,8 | 508,7 | 421,3 | **402,9** | +83,3% | −20,8% | −4,4% |
| Obrót kamery | 424,4 | 561,3 | 398,1 | **794,4** | +87,2% | +41,5% | +99,5% |
| Zwierzęta i skrzynie | 252,9 | 415,9 | 444,1 | **861,7** | +240,8% | +107,2% | +94,0% |
| Rzeka z Żywą wodą | 347,3 | 628,5 | 392,4 | **478,9** | +37,9% | −23,8% | +22,1% |
| Żywa trawa i niebo | 319,2 | 583,8 | 378,5 | **443,8** | +39,1% | −24,0% | +17,3% |
| Deszcz, mgła i Żywa woda | 335,3 | 456,7 | 307,9 | **633,2** | +88,8% | +38,7% | +105,7% |
| Pod wodą | 302,8 | 480,7 | 322,6 | **720,7** | +138,0% | +49,9% | +123,4% |

Obie bazy bez KRS renderują te same miejsca i pogodę z grafiką gry. Pozycje, ziarno świata i parametry ruchu kamery podaje [opis trasy](pomiary-bazowe.md#przebieg).

## Czas klatki i przycięcia

| Grupa i wariant | p50 ms | p95 ms | p99 ms | CPU ms/kl. | KiB/kl. | Maks. ms | > 33,33 ms na 10 tys. |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Start · Czysta gra | 2,44 | 7,13 | 8,72 | 2,108 | 211,0 | 19,53 | 0,00 |
| Start · Same mody | 1,06 | 5,98 | 7,89 | 0,990 | 115,5 | 28,34 | 0,00 |
| Start · KRS z GitHuba | 1,33 | 6,19 | 7,75 | 1,179 | 120,3 | 20,65 | 0,00 |
| Start · Po integracji | 1,00 | 4,41 | 6,86 | 0,963 | 90,2 | 20,57 | 0,00 |
| Efekty · Czysta gra | 2,20 | 7,01 | 8,67 | 2,047 | 200,0 | 17,64 | 0,00 |
| Efekty · Same mody | 1,01 | 5,79 | 6,74 | 0,942 | 91,4 | 21,76 | 0,00 |
| Efekty · KRS z GitHuba | 1,66 | 6,33 | 7,53 | 1,455 | 89,2 | 17,72 | 0,00 |
| Efekty · Po integracji | 1,20 | 4,84 | 8,64 | 1,168 | 76,9 | 55,07 | 1,06 |

Czas p99 to próg, którego nie przekracza 99% klatek danej próby. Niższy czas jest lepszy. CPU i KiB oznaczają średni czas pracy i wielkość obiektów Javy przydzielonych przez wątek renderujący na jedną klatkę. Dla każdej sceny bierzemy medianę z trzech prób, następnie średnią geometryczną z czterech scen o jednakowej wadze. Dwie ostatnie kolumny liczymy ze wszystkich klatek danej grupy. Maksimum może wskazywać pojedyncze przycięcie.

## Powtarzalność

| Grupa i wariant | FPS w kolejnych uruchomieniach |
| --- | ---: |
| Start · Czysta gra | 307 · 235 · 415 |
| Start · Same mody | 769 · 434 · 480 |
| Start · KRS z GitHuba | 315 · 419 · 460 |
| Start · Po integracji | 530 · 513 · 1 029 |
| Efekty · Czysta gra | 339 · 278 · 395 |
| Efekty · Same mody | 751 · 554 · 524 |
| Efekty · KRS z GitHuba | 389 · 382 · 324 |
| Efekty · Po integracji | 361 · 503 · 695 |

Powyżej każda liczba to średnia geometryczna FPS z czterech scen w jednym uruchomieniu. Środkowa z tych liczb może różnić się od średniej geometrycznej median scen w pierwszej tabeli. Zakres median obciążenia GPU z siedmiu odczytów przed startem każdego procesu wynosił **84–100%**. To odczyt całego urządzenia przed grą. Brak oddzielnego pomiaru czasu GPU samego moda.

| Ustawienia startowe | Czysta gra | Mody | KRS z GitHuba | KRS lokalnie |
| --- | ---: | ---: | ---: | ---: |
| Pierwsza integracja | 493,4 | 1 047,9 | 1 095,5 | 1 096,0 |
| Po zmianach w renderowaniu | 442,3 | 967,8 | 828,3 | 1 009,3 |
| Po ujednoliceniu ustawień | 323,4 | 484,1 | 394,9 | 603,2 |

Tabela zbiera tylko **sceny z wyłączoną wodą**. W drugiej serii dodano most Motywu, ograniczono liczbę przeliczeń cieni na wodzie i pominięto wyszukiwanie gotowych fragmentów terenu. Wahania FPS w tej samej wersji czystej gry pokazują, dlaczego porównujemy wyłącznie warianty wewnątrz serii.

W pierwszych dwóch seriach historyczny plik konfiguracji przechowywał „Światło na dnie” jako liczbę. KRS z GitHuba odczytało to ustawienie jako wyłączone, lokalna KRS zachowała wartość domyślną, czyli włączone. Wykluczyliśmy te porównania efektów z oceny wydajności. **Wyniki głównego porównania w 720p pochodzą z trzeciej serii**, po jawnym ustawieniu 12 opcji wody, w tym włączeniu światła na dnie i kolorów biomów. W obu wersjach ustawiliśmy siłę odbić na 0,8 zamiast domyślnych 0,9, a przejrzystość i załamanie światła na 0,7. Po każdej próbie porównaliśmy zapis 62 funkcji. Jedyną różnicą jest nowa globalna opcja jakości. W lokalnej wersji pozostała w trybie automatycznym.

## Warunki i odtworzenie

- Mac Studio, Apple M5 Ultra, 96 GiB, macOS 27.3.1, OpenGL 4.1 Metal 91.7. Temurin 21, G1, sterta do 2 GiB, `-XX:ActiveProcessorCount=2`. Ta opcja ogranicza liczbę procesorów zgłaszaną przez JVM. Komputer nadal korzysta ze swojego GPU.
- Bufor 1280 × 720, zasięg widoku i symulacji po 8 chunków, wyłączony VSync, bez ogranicznika FPS. Osobna kopia świata na każde uruchomienie. Widok w ukrytym oknie gry. Automatyczna jakość pozostała w trybie pełnym w mierzonych scenach.
- 12 uruchomień w każdej serii. Po trzy na wariant, ze zmianą kolejności. Rozgrzewka co najmniej 9,2 s dla pierwszej sceny i 3,7 s dla kolejnych. Po 4,4 s pomiaru każdej sceny. Wszystkie próby zaczęły się po zgłoszeniu gotowości terenu. W końcowej serii zarejestrowano **206 510 klatek** w 96 próbach, a w dwóch seriach diagnostycznych **666 773** w 192 próbach. Pokazujemy wszystkie próby w zadanej rozdzielczości, łącznie z najwolniejszymi. Ostatnie uruchomienie samych modów w archiwalnej drugiej serii powtórzono w całości, ponieważ system zmienił bufor na 1280 × 582. Liczymy powtórkę w 1280 × 720.
- FPS to liczba pełnych klatek podzielona przez sumę ich czasów. Percentyle liczymy metodą najbliższej rangi. Wyniki porównuj tylko przy tych samych ustawieniach i na tej samej trasie. [Jak powtórzyć test na innym sprzęcie](pomiary-bazowe.md#sprawdzenie-na-innym-sprzęcie).
- Wcześniejsze wyniki sprzed połączenia z `c42cecc` obejmują też inne rozdzielczości oraz Ubuntu z renderowaniem programowym. Są dostępne w [oddzielnym raporcie](pomiary-bazowe.md). Nie wchodzą do tabel na tej stronie.

## Koszt samej Żywej wody

Osobny pomiar na tym samym Macu. W każdym miejscu trzy razy wyłączyliśmy i włączyliśmy efekt w tym samym procesie. Gra rysowała widok w 2304 × 1296, z Sodium, bez czatu głosowego, z limitem sterty 4 GiB i bez ograniczania liczby procesorów dla Javy. Użyliśmy automatycznej jakości i odbić 0,8. Między przełączeniem a pomiarem odczekaliśmy 50 kroków gry. Liczyliśmy klatki z wyrenderowanym światem przez następne 44 kroki. W tym teście nie używaliśmy licznika całkowitych czasów klatek z pomiaru 720p.

| Widok | Bez efektu · FPS | Żywa woda · FPS | Zmiana FPS | Dodatkowe ms/kl. |
| --- | ---: | ---: | ---: | ---: |
| Rzeka | 693 | 370 | −46,6% | 1,26 |
| Pod taflą rzeki | 842 | 452 | −46,3% | 1,02 |
| Bagno | 307 | 221 | −28,0% | 1,27 |
| Pod taflą bagna | 639 | 410 | −35,8% | 0,87 |
| Namorzyny | 574 | 445 | −22,5% | 0,51 |
| Ciepły ocean | 682 | 368 | −46,0% | 1,25 |

Podajemy medianę trzech pomiarów zaokrąglonych do całych FPS. Ostatnia kolumna to różnica między `1000 / FPS` z efektem i bez niego. Wynik obejmuje cały obraz. Koszt zależy od widocznej powierzchni wody, ruchu i obciążenia komputera. Porównuj wyłącznie wyniki w tym samym wierszu. Na słabszej karcie można wybrać jakość lekką w [ustawieniach wody](przewodnik.md#żywa-woda).

## Kontrola działania gry

- Ten sam basen z przepływającą wodą sprawdzono w pięciu konfiguracjach. Czysta gra, cztery mody wydajnościowe i trzy warianty lokalnej KRS (z samym Fabric API, z paczką i z dodatkowym EntityCulling) dały te same stany bloków oraz ruch przedmiotu i łodzi. Porównano 25 zapisów po 12 441 pozycji do 320. kroku gry.
- Gracz ze zmienionym wyglądem wody i bez niego przebył identyczną trasę w 84 krokach. Zgadzały się położenie, prędkość, sprint, pływanie, kontakt z wodą oraz zanurzenie kamery. Zapas powietrza odczytany na końcu 113 kolejnych kroków lokalnego serwera był taki sam w obu próbach, od 300 do 231. Odczyty klienta w 13 z 84 kroków różniły się o maksymalnie 8 jednostek w trakcie równoległych prób. W powtórce bez innych testów gry były dwie różnice o jedną jednostkę po stronie klienta. Powtórnie zgadzały się wszystkie kroki serwera i ruch gracza.
- W oddzielnej próbie na tej samej maszynie pełna paczka Modrinth działała też w maszynie wirtualnej Ubuntu 24.04 ARM64 z 4 wirtualnymi CPU i 4 GiB RAM. Sterownik Mesa llvmpipe renderował na trzech wątkach CPU, bez akceleracji GPU. JVM widziała dwa procesory i miała 1792 MiB sterty. W rozdzielczości 960 × 540 przy rzeczywistym zasięgu 16 chunków i symulacji 12 chunków uzyskaliśmy **7,66–10,68 FPS** w sześciu scenach, za każdym razem w trybie lekkim. Ten wynik potwierdza uruchomienie i pokazuje ograniczenie płynności. Nie służy do przewidywania wyniku na laptopie z układem graficznym.

## Tożsamość wersji

Wszystkie trzy pliki KRS mają roboczy numer 1.0.5. Druga i trzecia seria używają tego samego lokalnego pliku JAR. Sumy SHA-256 dotyczą konkretnych kompilacji diagnostycznych. Stabilne pliki dla graczy udostępnia [kanał wydań](https://github.com/krusejdzik/krs-visuals/releases).

| Plik pomiarowy | SHA-256 |
| --- | --- |
| Baza z GitHuba z poprawką zgodności | `73244137d512f5310c14e7b39da148bc5545828f774ef452daaf06a0c813543a` |
| Pierwsza integracja | `40b14a53347dadec313c9a41f6a697091cd97c7f463730385b2dc895830cc56b` |
| Końcowa kompilacja | `7ea02d16eedbc7fb1d7f65161ecca122193225efe8d0577f8f3b28ad800c7137` |
