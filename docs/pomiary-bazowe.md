# Pomiary przed integracją Żywej wody

[Powrót do wyników po integracji](wydajnosc.md)

Ta seria dotyczy wcześniejszego etapu optymalizacji, sprzed pobrania dwóch zmian z gałęzi `feature/zywa-woda`. Określenia „po zmianach” i „obecna wersja” na tej stronie odnoszą się do stanu z tamtego pomiaru.

Minecraft Java 1.21.11, lokalna wersja rozwojowa oparta na `80e4670`. Wyniki dotyczą jednego Maca. Liczby wskazują koszt renderowania w opisanych scenach. Nie przewidują liczby klatek na innym komputerze ani na serwerze wieloosobowym.

## Co porównano

| Wariant | Zawartość |
|---|---|
| Czysta gra | Oryginalny klient Minecraft bez Fabric. Osobny kod testowy uruchamia grę, ustawia widok w jednorazowym świecie i odczytuje licznik klatek. |
| Mody wydajnościowe | Fabric Loader 0.20.1, Fabric API 0.141.7, Sodium 0.8.15, Lithium 0.21.4, FerriteCore 8.2.0, ImmediatelyFast 1.14.4 |
| KRS przed zmianami | Jak wyżej, z Simple Voice Chat 2.6.28 i poprzednią roboczą KRS z Żywą wodą. W tej wersji też poprawiono konflikt nazwy funkcji w shaderze dziennego nieba na macOS, żeby obie wersje rysowały niebo. |
| KRS po zmianach | Zestaw modów z instalatora, w tym Simple Voice Chat i aktualny kod KRS. |

Porównanie z czystą grą obejmuje korzyści z dołączonych wcześniej modów wydajnościowych. Różnica pomiędzy paczką a samymi modami obejmuje także obecność modułu głosowego. Zmiany w KRS najłatwiej ocenić między dwiema ostatnimi wersjami. EntityCulling dostępny w paczce Modrinth nie wchodzi do tego porównania.

## Wyniki z macOS

Przetestowany plik JAR ma sumę SHA-256 `0112289af379cd48fc54404bc9aae9e269d55084c4cb00f5d6b403dbe76b037e`. W 12 uruchomieniach gry wykonano 96 prób, po osiem scen w każdym. Dla 720p przypadają dwie próby na każdy wariant i scenę, dla 1296p jedna. Zarejestrowano 186 296 pełnych czasów klatek. Wersja robocza ma ten sam numer 1.0.5 co wersja bazowa.

### FPS

| Profil i sceny | Czysta gra | Same mody | KRS przed | KRS po | Do czystej gry | Do modów | Do KRS przed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 720p · Start | 370,4 | 589,2 | 580,0 | **897,3** | +142,2% | +52,3% | +54,7% |
| 720p · Efekty | 396,3 | 912,0 | 555,1 | **649,8** | +63,9% | −28,8% | +17,1% |
| 1296p · Start | 245,1 | 722,5 | 676,6 | **798,3** | +225,8% | +10,5% | +18,0% |
| 1296p · Efekty | 297,7 | 826,1 | 530,6 | **616,5** | +107,1% | −25,4% | +16,2% |

Celem dla ustawień startowych było utrzymanie narzutu całej paczki w granicach 5% FPS wobec samych modów wydajnościowych. To robocza granica dla średniej geometrycznej czterech scen, bez gwarancji dla każdego widoku i sprzętu.

- **720p** (dwa uruchomienia każdego wariantu). Startowe efekty dały wynik +142,2% wobec czystej gry, +52,3% wobec samych modów (w granicach celu) oraz +54,7% wobec poprzedniej KRS. Z dodatkowymi efektami różnica wobec samych modów wyniosła −28,8%, a wobec poprzedniej KRS +17,1%.
- **1296p** (po jednym uruchomieniu, wynik orientacyjny). Startowe efekty dały wynik +225,8% wobec czystej gry, +10,5% wobec samych modów (w granicach celu) oraz +18,0% wobec poprzedniej KRS. Z dodatkowymi efektami różnica wobec samych modów wyniosła −25,4%, a wobec poprzedniej KRS +16,2%.

Wzrostu względem czystego Minecrafta nie można przypisać w całości zmianom w KRS. Liczby pokazują zachowanie całego zestawu. Pojedyncze uruchomienia i wahania obciążenia GPU ograniczają dokładność różnic pomiędzy wersjami.

W 720p w dwóch oddzielnych uruchomieniach KRS w grupie startowej średnie geometryczne wynosiły 672,2 i 1104,6 FPS. Dla czystej gry wynosiły 286,9 i 453,8 FPS. Przy takim rozrzucie nie należy reklamować procentowej poprawy z tej serii jako przewidywalnego wyniku na innych komputerach. Stabilniejszy był spadek liczby bajtów przydzielonych na klatkę w wątku renderującym. W pierwszej parze z poprzednią KRS wynosił 22,7%, a w drugiej 24,6%.

### Czas klatki p99 w milisekundach

| Profil i sceny | Czysta gra | Same mody | KRS przed | KRS po |
| --- | ---: | ---: | ---: | ---: |
| 720p · Start | 8,06 | 7,42 | 7,11 | 4,45 |
| 720p · Efekty | 7,20 | 4,21 | 7,77 | 6,11 |
| 1296p · Start | 9,97 | 6,84 | 7,54 | 6,21 |
| 1296p · Efekty | 9,57 | 5,53 | 8,77 | 7,39 |

### Powtarzalność różnic FPS

Każdy blok obejmuje po jednym uruchomieniu wszystkich czterech wariantów. Dla każdego z nich wyliczono średnią geometryczną FPS w czterech scenach. Podajemy liczbę bloków, w których obecna paczka osiągnęła wyższy wynik od danego wariantu, oraz najmniejszą i największą różnicę w pojedynczym bloku. W 1296p podajemy jedyną zmierzoną różnicę. Różne obciążenie komputera między uruchomieniami może zmienić te różnice.

| Profil i sceny | Do czystej gry | Do samych modów | Do KRS przed |
| --- | ---: | ---: | ---: |
| 720p · Start | 2/2 · +134,3% do +143,4% | 2/2 · +23,1% do +76,0% | 2/2 · +28,4% do +80,6% |
| 720p · Efekty | 2/2 · +27,6% do +86,8% | 0/2 · −34,4% do −26,1% | 2/2 · +14,3% do +18,1% |
| 1296p · Start | +225,8% | +10,5% | +18,0% |
| 1296p · Efekty | +107,1% | −25,4% | +16,2% |

### Praca wątku renderującego na klatkę

Liczniki wbudowane w JVM mierzą czas CPU oraz liczbę bajtów przydzielonych w wątku renderującym w trakcie całej próby. Tutaj obie wartości są podzielone przez liczbę klatek. Alokacje obejmują krótkotrwałe obiekty Javy. Nie odpowiadają łącznemu zajęciu RAM ani pamięci GPU. Czas CPU pomija pracę innych wątków i część czasu oczekiwania na kartę graficzną.

| Profil i sceny | CPU przed (ms) | CPU po (ms) | Zmiana | Alokacje przed (KiB) | Alokacje po (KiB) | Zmiana |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 720p · Start | 1,055 | 0,845 | −19,9% | 117,3 | 89,6 | −23,6% |
| 720p · Efekty | 1,261 | 1,140 | −9,6% | 96,5 | 91,8 | −4,8% |
| 1296p · Start | 1,055 | 1,017 | −3,5% | 133,8 | 99,6 | −25,5% |
| 1296p · Efekty | 1,245 | 1,135 | −8,9% | 110,4 | 92,6 | −16,1% |

### Długie klatki przy ustawieniach startowych

Łączne liczby klatek z czterech powtórzeń każdej z czterech scen. Progi dotyczą odpowiednio 60, 30 i 20 FPS. Najdłuższa klatka to rzeczywiste maksimum z tej grupy.

| Profil i wariant | Klatki ogółem | Powyżej 16,67 ms | Powyżej 33,33 ms | Powyżej 50 ms | Najdłuższa (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| 720p · Czysta gra | 9 438 | 3 | 0 | 0 | 20,97 |
| 720p · Mody | 15 010 | 8 | 0 | 0 | 24,48 |
| 720p · KRS przed | 14 758 | 9 | 0 | 0 | 24,02 |
| 720p · KRS po | 22 912 | 3 | 0 | 0 | 18,80 |
| 1296p · Czysta gra | 3 123 | 1 | 0 | 0 | 16,82 |
| 1296p · Mody | 9 222 | 2 | 0 | 0 | 19,67 |
| 1296p · KRS przed | 8 753 | 7 | 0 | 0 | 28,88 |
| 1296p · KRS po | 10 158 | 1 | 0 | 0 | 28,62 |

### Szczegółowe wyniki

W każdej kolumnie wariantu podano FPS i p99 w milisekundach. Ostatnia kolumna zawiera czas najdłuższej klatki w obecnej paczce.

#### 720p

| Scena | Czysta gra | Mody | KRS przed | KRS po | KRS po · maks. (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1. Rzeka | 414,1 / 9,13 | 553,8 / 7,83 | 560,8 / 6,93 | 1 117,2 / 3,74 | 15,16 |
| 2. Las | 309,9 / 8,35 | 533,7 / 9,12 | 502,8 / 9,50 | 870,8 / 4,78 | 18,80 |
| 3. Obrót kamery | 399,2 / 7,38 | 687,6 / 6,92 | 658,0 / 6,38 | 861,1 / 4,07 | 15,80 |
| 4. Żywa woda | 451,1 / 6,82 | 926,7 / 3,98 | 580,0 / 6,42 | 696,7 / 5,41 | 11,99 |
| 5. Trawa i niebo | 333,0 / 7,69 | 955,5 / 3,90 | 599,9 / 7,22 | 666,9 / 6,30 | 9,60 |
| 6. Deszcz i mgła | 393,9 / 7,27 | 874,0 / 3,94 | 497,0 / 7,02 | 549,2 / 6,96 | 9,33 |
| 7. Pod wodą | 417,0 / 7,05 | 894,0 / 5,11 | 549,1 / 11,20 | 698,5 / 5,87 | 13,22 |
| 8. Zwierzęta i skrzynie | 367,5 / 7,50 | 593,0 / 6,12 | 609,8 / 6,08 | 773,9 / 5,39 | 18,75 |

#### 1296p

| Scena | Czysta gra | Mody | KRS przed | KRS po | KRS po · maks. (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1. Rzeka | 253,9 / 9,31 | 696,8 / 6,52 | 776,2 / 6,34 | 881,8 / 5,76 | 9,66 |
| 2. Las | 271,0 / 9,88 | 784,0 / 6,19 | 481,1 / 11,70 | 901,3 / 5,98 | 12,69 |
| 3. Obrót kamery | 264,5 / 9,75 | 835,2 / 6,47 | 837,3 / 6,30 | 717,5 / 6,36 | 14,37 |
| 4. Żywa woda | 293,6 / 10,07 | 1 032,9 / 2,98 | 646,2 / 6,99 | 682,2 / 6,97 | 8,74 |
| 5. Trawa i niebo | 291,6 / 9,98 | 865,2 / 5,77 | 443,0 / 13,72 | 715,5 / 6,96 | 9,13 |
| 6. Deszcz i mgła | 290,3 / 9,40 | 801,1 / 6,39 | 435,6 / 8,72 | 458,8 / 8,58 | 10,90 |
| 7. Pod wodą | 316,0 / 8,89 | 650,6 / 8,53 | 635,6 / 7,07 | 645,0 / 7,18 | 9,20 |
| 8. Zwierzęta i skrzynie | 198,2 / 11,00 | 597,3 / 8,38 | 670,2 / 6,92 | 712,2 / 6,78 | 28,62 |

FPS pojedynczej próby to liczba klatek podzielona przez sumę ich czasów w sekundach. Czas p99 to wartość, której nie przekracza 99% klatek w próbie, wyznaczona po posortowaniu czasów i zaokrągleniu numeru pozycji w górę. Niższe p99 oznacza krótsze oczekiwanie na najwolniejsze klatki z wyjątkiem ostatniego procenta.

Jeśli scena ma kilka prób, bierzemy medianę z osobnych uruchomień. W podsumowaniu każdego zestawu stosujemy średnią geometryczną z czterech takich median, by rzeka z wysokim FPS nie przeważyła nad trudniejszym widokiem ze zwierzętami. Podsumowanie p99 jest analogicznym wskaźnikiem z czterech scen. Pełne wyniki zawierają także maksima i liczbę długich klatek.

## Warunki na macOS

Mac Studio, Apple M5 Ultra, 96 GiB pamięci, macOS 27.3.1, OpenGL 4.1 Metal, Java Temurin 21, G1 GC. Test renderuje świat w ukrytym oknie gry. Synchronizacja pionowa jest wyłączona, limit klatek ustawiono na wartość oznaczającą brak ograniczenia. Monitor nie wyświetla wszystkich obliczonych klatek. Mierzymy odcinki czasu z wewnętrznego rejestru gry, bez czasu ładowania świata i wykonywania zrzutów.

| Bufor obrazu | Renderowanie | Symulacja | Maksymalna sterta Javy | Procesory widoczne dla JVM |
|---|---:|---:|---:|---:|
| 1280 × 720 | 8 chunków | 8 chunków | 2 GiB | 2 |
| 2304 × 1296 | 16 chunków | 12 chunków | 4 GiB | 30 |

`-XX:ActiveProcessorCount=2` zmienia liczbę procesorów zgłaszaną przez JVM oraz rozmiary części pul wątków. System nadal przydziela czas fizycznych rdzeni. Oba profile korzystają z tego samego GPU. Wartości dla wolniejszej karty, Windowsa, Linuksa i innych sterowników wymagają osobnych pomiarów.

Te same ustawienia gry w każdej próbie, w tym cienie obiektów, wygładzanie oświetlenia, wszystkie cząsteczki, odległość obiektów 100%, mieszanie biomów 5 × 5 i cztery poziomy mipmap. Domyślne optymalizacje renderera Sodium pozostają aktywne w wariantach z modami. W KRS włączone są Motyw, menu gry i współdzielenie efektów, które pozostaje bezczynne w grze jednoosobowej. Na czas pomiarów wyłączono sprawdzanie aktualizacji i lokalną obsługę głosu. Jakość efektów jest automatyczna.

## Przebieg

Każde uruchomienie dostaje czystą kopię tego samego świata testowego. Świat jest kreatywny, z ziarnem `90210`, na pokojowym poziomie trudności. Ustawiono dzień na 3300, wyłączono upływ czasu, zmianę pogody i naturalne pojawianie się mobów. Wszystkie miejsca leżą w zwykłym świecie. Pogoda jest bezchmurna z wyjątkiem sceny 6. Współrzędne w tabeli to cele dla poleceń teleportacji. W CSV jest także rzeczywiste położenie kamery po rozgrzewce.

| Nr | Miejsce i widok | Dodatkowe efekty KRS |
|---:|---|---|
| 1 | Rzeka `-134.5 63.5 -111.5 -130 18` | — |
| 2 | Las `-169.5 80.5 -124.5 15 18` | — |
| 3 | Jak 1, obrót w poziomie o 40° w obie strony, sinus z prędkością kątową 1,5 rad/s | — |
| 4 | Jak 1 | Żywa woda |
| 5 | Jak 2 | Żywa trawa i Żywe niebo |
| 6 | Jak 1, deszcz | Żywa woda, Deszcz i kałuże, Mgła |
| 7 | Nurkowanie `-110 58.8 -125 -150 -8` | Żywa woda |
| 8 | Platforma `-127.5 184 -109.5 180 19` z 96 nieruchomymi zwierzętami bez AI i 96 skrzyniami | — |

Sceny 1, 2, 3 i 8 mierzą paczkę z początkowym zestawem efektów. Sceny 4–7 pokazują koszt dodatkowej grafiki. Dwa warianty bez KRS renderują te same miejsca i pogodę z podstawowym wyglądem. Platforma powstaje na końcu, aby jej cień nie wpływał na wcześniejsze widoki.

Warianty z pierwszej tabeli oznaczono kolejno literami A, B, C i D. Na macOS profil 720p uruchomiono w kolejności A–B–D–C, C–D–B–A, a profil 1296p w kolejności B–C–A–D. Dla 720p mediana dwóch prób jest ich średnią. Dla 1296p raportujemy pojedyncze obserwacje. Krótkie serie służą ocenie kierunku zmian. Kilkuprocentowe różnice mogą wynikać z wahań między uruchomieniami.

Każdy pomiar trwa około 3,15 s. Rozgrzewka trwa co najmniej 2,25 s plus 4,75 s przy pierwszej scenie. Klient czeka do 2,4 s dłużej, jeśli nadal przygotowuje teren. Rejestr odczytujemy co około 22 ms. Sprawdzamy położenie kamery, liczbę klatek, sumę czasów wobec zegara monotonicznego i identyczność badanego JAR-a.

W próbach wstępnych oraz na Linuksie fabryczny profil graficzny przy starcie przywracał zasięg 16 chunków i symulację 12. Zweryfikowano to w dziennikach zintegrowanego serwera każdego uruchomienia. Pomiary końcowe na Macu używają ustawień niestandardowych z tym samym poziomem detali. Dodatkowo sam klient sprawdza efektywny zasięg przed pierwszą sceną. W tabelach i danych źródłowych uwzględniono faktyczne ustawienia.

Iloraz sumy czasów klatek i czasu zmierzonego zegarem monotonicznym wyniósł od 1,0000 do 1,0000. Dodatkowo odczytano systemowe obciążenie całego GPU siedem razy w trakcie trzech sekund przed każdym startem. Zakres median dla 720p wynosił 90–100%, a dla 1296p 90–91%. Te odczyty opisują warunki przed startem. Nie mierzą obciążenia innych procesów podczas samej próby. Zachowano wszystkie 12 uruchomień. Przed rozpoczęciem pomiaru klient zgłosił gotowość renderowania terenu w 96 próbach na 96. Na końcu gotowość zgłosił w 96 próbach.

Wcześniejsza seria robocza na 720p z zasięgiem 16 i symulacją 12 chunków obejmowała 128 prób i 659 777 klatek. W grupie startowej uzyskano 234,2 FPS w czystej grze, 710,4 FPS przy samych modach wydajnościowych i 680,1 FPS w ówczesnej paczce. Wyniki tej serii dotyczą starszej kompilacji, sprzed ostatnich zmian modeli i interfejsu. Liczymy je oddzielnie.

## Gra bez sprzętowego przyspieszenia grafiki

Na tym samym Macu uruchomiliśmy oddzielny system Ubuntu 24.04.5 ARM64 w maszynie wirtualnej. Do gry nie podłączono interfejsu sieciowego ani urządzeń audio. Maszyna dostała cztery procesory wirtualne oraz 4 GiB pamięci na cały system. Java OpenJDK 21 widziała dwa procesory i miała do 1792 MiB sterty. Użyliśmy 960 × 540 pikseli, renderowania na 16 i symulacji na 12 chunków, Xvfb i Mesa 25.2.8 z trzema wątkami llvmpipe. Bufor obrazu rysował procesor. Taki test pozwala zobaczyć zachowanie klienta przy dużym obciążeniu. Nie odtwarza typowego komputera z Linuksem i kartą graficzną.

W tej serii odtworzono te same osiem scen co na macOS, z czterema pełnymi blokami prób. Rozgrzewka trwała 6,2 s, w pierwszej scenie 13,7 s. Pomiar trwał 9,4 s. W 16 osobnych uruchomieniach powstało 128 prób i 13 504 klatek. Iloraz sumy czasów klatek i odcinka pomiaru według zegara wynosił 1,0000 z dokładnością do czterech miejsc po przecinku. Każda z 32 prób obecnej wersji KRS zakończyła się z aktywnym trybem lekkim.

### FPS przy rysowaniu na procesorze

| Scena | Czysta gra | Same mody | KRS przed | KRS po | Do czystej gry | Do modów | Do KRS przed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Start | 9,88 | 10,51 | 10,39 | **10,34** | +4,8% | −1,6% | −0,4% |
| Efekty | 9,00 | 13,41 | 10,98 | **11,68** | +29,8% | −12,9% | +6,4% |
| Rzeka | 9,57 | 11,36 | 11,11 | **11,22** | +17,3% | −1,2% | +1,0% |
| Las | 11,67 | 9,43 | 9,18 | **9,20** | −21,1% | −2,3% | +0,3% |
| Obrót kamery | 9,13 | 10,96 | 10,85 | **10,68** | +16,9% | −2,5% | −1,6% |
| Żywa woda | 8,72 | 11,54 | 9,25 | **9,75** | +11,9% | −15,5% | +5,4% |
| Trawa i niebo | 9,39 | 9,63 | 8,20 | **8,25** | −12,1% | −14,3% | +0,6% |
| Deszcz i mgła | 8,21 | 10,48 | 10,55 | **11,85** | +44,2% | +13,0% | +12,3% |
| Pod wodą | 9,76 | 27,79 | 18,16 | **19,53** | +100,1% | −29,7% | +7,5% |
| Zwierzęta i skrzynie | 9,33 | 10,40 | 10,54 | **10,38** | +11,3% | −0,2% | −1,5% |

Na tym komputerze w scenach startowych paczka uzyskała 4,8% więcej FPS niż czysta gra i 1,6% mniej niż same mody wydajnościowe. Zmiana wobec poprzedniej KRS wyniosła −0,4%. Z dodatkowymi efektami paczka była o 6,4% szybsza od poprzedniej wersji i o 12,9% wolniejsza od samych modów wyświetlających podstawową grafikę. Wszystkie te wyniki dotyczą obliczania grafiki na procesorze. Bez odpowiedniego GPU uzyskane tu prędkości są za niskie do płynnej gry.

#### Wpływ ładowania lasu

W pierwszym ujęciu lasu KRS miała o 21,1% mniej FPS niż czysta gra. Sprawdziliśmy ponownie ten widok, zapisując gotowość renderera oraz liczbę jego sekcji. Dodaliśmy próbę z identycznym zestawem modów po usunięciu samego Sodium. Każdy wariant miał 6,4 s rozgrzewki przed każdym z kolejnych ujęć, następnie 9 s pomiaru. Poniżej pierwsza i ostatnia wizyta w lesie przy wyłączonych dodatkowych efektach.

| Wariant | Pierwsza wizyta (FPS) | Sekcje na początku i końcu | Ostatnia wizyta (FPS) | Sekcje na początku i końcu |
|---|---:|---|---:|---|
| Czysta gra | 11,58 | 167 → 379 | 8,35 | 849 → 849 |
| Paczka bez Sodium | 12,14 | 160 → 389 | 8,29 | 849 → 849 |
| Paczka z Sodium | 9,83 | 1007 → 1029 | 9,75 | 1029 → 1029 |

W dwóch pierwszych wariantach renderer nadal budował teren podczas pierwszego pomiaru. Po trzech kolejnych rozgrzewkach i dwóch dodatkowych pomiarach z tej samej pozycji wszystkie warianty zgłaszały gotowość na obu końcach ostatniej próby. W tym pojedynczym powtórzeniu pełna paczka miała wyższy FPS. Liczniki sekcji mają różne znaczenie u poszczególnych rendererów. Porównujemy zmiany w czasie w ramach jednej wersji. Z tego względu nie należy rozciągać wyniku pierwszego ujęcia na całą rozgrywkę.

### Czas klatki p99 w milisekundach

| Sceny | Czysta gra | Same mody | KRS przed | KRS po |
| --- | ---: | ---: | ---: | ---: |
| Start | 116,72 | 116,92 | 115,19 | 112,99 |
| Efekty | 121,81 | 82,49 | 98,55 | 94,38 |
| Rzeka | 115,67 | 97,11 | 97,40 | 96,78 |
| Las | 99,88 | 138,04 | 129,04 | 120,73 |
| Obrót kamery | 128,30 | 132,19 | 131,53 | 132,06 |
| Żywa woda | 128,70 | 98,46 | 120,85 | 114,41 |
| Trawa i niebo | 119,28 | 112,04 | 131,04 | 137,92 |
| Deszcz i mgła | 131,41 | 103,30 | 99,85 | 89,73 |
| Pod wodą | 109,13 | 40,63 | 59,64 | 56,04 |
| Zwierzęta i skrzynie | 125,20 | 105,45 | 106,51 | 105,64 |

#### Oddzielny test pakietu Modrinth

Odczytaliśmy plik MRPACK i sprawdziliśmy rozmiary oraz sumy siedmiu zależności z lokalnej kopii. Ten wariant ma dodatkowo EntityCulling. Pierwsze uruchomienie w tym samym systemie bez dostępu do sieci ukończyło sześć scen z automatycznie włączoną lekką jakością. Wyniki wyniosły od 8,11 do 18,83 FPS. To oddzielna próba zgodności, poza głównym porównaniem.

## Osobne próby diagnostyczne

Poniższe eksperymenty wykonano oddzielnie od głównych serii. Sprawdzenia modeli, menu, przełączania świata i przepływu wody wykonywano na wersji tuż przed końcową kalibracją automatyki. Zmiany po tych próbach dotyczyły wyłącznie mierzenia czasu przy ograniczeniu FPS. Przy porównywaniu małych zmian liczy się rozrzut, dlatego nie przypisujemy im gwarantowanego wzrostu FPS.

### Renderowanie modeli

Na platformie z 96 zwierzętami i 96 skrzyniami sprawdziliśmy dwa ustawienia kamery. W widoku z przodu wykonaliśmy po sześć pomiarów, a w widoku z boku po trzy. Uruchomienia trzech wariantów były przeplatane. Profil 720p z rejestratorem JFR. Na początku pomiarów potwierdziliśmy liczbę obiektów na platformie i brak leżących na niej przedmiotów.

Tutaj „przed” oznacza kompilację rozwojową tuż sprzed zmian w tworzeniu warstw przedmiotów, przechowywaniu macierzy i iteracji po częściach modeli. „Po” oznacza wersję tuż przed kalibracją powrotu do pełnej jakości przy ograniczeniu klatek. W tych próbach limit był wyłączony. Jednostką alokacji są KiB na klatkę w wątku renderującym.

| Scena | Alokacje przed | Alokacje po | Zmiana | FPS przed | FPS po | CPU przed (ms) | CPU po (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|
| Z przodu | 334,7 | 156,0 | −53,4% | 639,8 | 629,9 | 1,229 | 1,260 |
| Z boku | 355,2 | 175,0 | −50,7% | 636,6 | 589,8 | 1,353 | 1,304 |

W tych próbach spadła ilość danych do późniejszego usunięcia przez JVM. FPS obu widoków był niższy, a czas CPU zmienił się w różne strony. Na trzech ujęciach porównaliśmy pięć pozostałych uruchomień KRS z jednym ujęciem odniesienia na widok. Wszystkie 9 216 000 pikseli w dolnych dwóch trzecich obrazu, w tym modele, zgadzały się dokładnie. Poza tym obszarem poruszały się chmury.

Wpływ każdej z trzech zmian sprawdziliśmy też w prywatnej kompilacji, przełączając je bez ponownego ładowania świata. Po ośmiu próbach rozgrzewających wykonaliśmy osiem bloków po osiem prób na tej samej platformie. Każda kombinacja wystąpiła raz na każdej pozycji. Każda para różnych kombinacji wystąpiła w danej kolejności obok siebie dokładnie raz wewnątrz bloków. Rozgrzewka po każdym przełączeniu trwała 2,05 s, pomiar 3,25 s.

W tabeli podajemy medianę względnych zmian z par w obrębie jednego bloku. Dla każdej pojedynczej zmiany porównujemy wyłączenie i włączenie jej przy identycznym ustawieniu dwóch pozostałych. Ostatni wiersz porównuje wszystkie trzy wyłączone ze wszystkimi włączonymi.

| Zmiana | Pary | Alokacje | Czas CPU | FPS | Czas p99 |
|---|---:|---:|---:|---:|---:|
| Tworzenie warstw przedmiotów przy pierwszym użyciu | 32 | −42,72% | −2,29% | +0,53% | +0,58% |
| Ponowne użycie macierzy | 32 | −10,42% | −0,39% | +0,72% | +0,18% |
| Wspólna pusta kolekcja przy rysowaniu modelu | 32 | −8,39% | −0,49% | +0,56% | +0,79% |
| Łącznie | 8 | −54,36% | −3,19% | +1,75% | +2,09% |

Każda zmiana ograniczyła alokacje w 32 parach na 32. Łącznie czas CPU spadł we wszystkich ośmiu parach, FPS wzrósł w sześciu, a p99 poprawiło się tylko w dwóch. Obie próby z modelami konsekwentnie wykazały oszczędność przydziałów pamięci. Wynik FPS zależał od sposobu porównania.

### Interfejs i pamięć świata

- W siedmiu widokach panelu po dwie próby na widok i wersję. Po zmianach rysowania prostokątów i pamięci szerokości etykiet wątek renderujący tworzył na klatkę od 5,6% do 13,8% mniej danych. Mediana zmian wyniosła −10,9%. To porównanie dwóch pośrednich wersji panelu.
- W dwóch próbach podglądu 24 celowników alokacje na klatkę spadły z 206 do 118 KiB przy prostym rysowaniu i z 298 do 126 KiB z łukami gotowości broni. Na ekranie właściwej gry z pojedynczym celownikiem w kształcie krzyża różnica była mała, a przy okręgu z krzyżem było to 101 i 77 KiB. Pełny widok porównano też z tym samym rysunkiem wewnątrz ramek. Dawniej różniło się 37 pikseli z 31 104, po zmianie wszystkie się zgadzały.
- Cztery zmiany wymiaru i przeładowanie zasobów. Po próbie odśmiecenia pamięci w czystej grze oraz z samymi modami wydajnościowymi pozostało odwołanie do jednego z czterech wcześniejszych światów. Z KRS w trzech konfiguracjach nie pozostało żadne. Sprawdzono słabe referencje do obiektów świata. Ta próba nie określa, ile bajtów JVM oddała systemowi.
- W każdym z pięciu uruchomień, w siedmiu momentach, sprawdzono 917 grup receptur i dziewięć polskich zapytań. Wyniki w obrębie uruchomienia były identyczne. Między uruchomieniami różniły się wyłącznie losowane przykłady zdobień zbroi.
- Przy 980 żądaniach przebudowy sekcji terenu na próbę mediana czasu CPU wątku budowania Sodium wyniosła 515,9 ms w wersji kontrolnej, 501,1 ms z modami wydajnościowymi i 498,5 ms w dwóch pośrednich wersjach KRS. Po sześć prób na wariant. Liczba żądań nie przesądza, ile siatek naprawdę przebudował Sodium. Wyniki mieszczą się w zakresie wahań.

### Tryb lekki i słabszy profil

- Po dodaniu do każdej klatki 25 ms opóźnienia w kodzie testowym tryb automatyczny przeszedł na lekki i wrócił do pełnej jakości po ustaniu obciążenia. Tryby wybrane ręcznie utrzymały ustawienia. W osobnej próbie menu przy limicie 30 FPS rozdzielczość samego tła przy symulowanym spowolnieniu spadła z 904 do 720 pikseli wysokości. Po wejściu do świata gra zwolniła bufor menu.

Przy ustawionym limicie 60 FPS zmierzyliśmy na tym Macu zwykle od 55 do 57 FPS. Wątek rysowania mógł przy tym spędzać większość czasu w ograniczniku gry. Poprzedni próg automatyki przy takim obciążeniu mógł nie przywrócić szczegółów. Obecna wersja mierzy czas oryginalnego ogranicznika i uwzględnia opóźnienie jego wybudzenia. Pomija spowolnienie po utracie aktywności okna. Nie zmienia wybranego limitu ani czasu oczekiwania gry.

W kolejnym teście dodawaliśmy 25 ms opóźnienia do rysowania świata. Po ustaniu presji wykonaliśmy trzy odcinki po 8,8 s. W tabeli podajemy FPS w ostatnich 4,4 s każdego etapu i stan efektów pod koniec ostatniego odcinka. Podczas spowolnienia wszystkie uruchomienia weszły w tryb lekki.

| Wersja | Limit | Przed spowolnieniem | W trakcie | Po 26 s | Jakość po 26 s |
|---|---:|---:|---:|---:|---|
| Przed kalibracją | 60 | 55,2 | 31,6 | 57,0 | Lekka |
| Po kalibracji | 60 | 57,1 | 30,5 | 57,3 | Pełna |
| Po kalibracji | 90 | 84,8 | 30,7 | 84,7 | Pełna |
| Po kalibracji | 120 | 113,2 | 30,1 | 114,5 | Pełna |

Dodatkowa próba przy 60 FPS potwierdziła właściwy limit we wszystkich 1004 odczytach. Średni czas wewnątrz ogranicznika na obserwację wynosił około 10,23 ms przed spowolnieniem, poniżej 0,001 ms w trakcie i około 12,83 ms po usunięciu opóźnienia.

Sześć wstępnych uruchomień na 720p z jednym procesorem widocznym dla Javy, stertą 1280 MiB i limitem 60 FPS obejmowało po trzy uruchomienia wersji kontrolnej i wersji tuż przed kalibracją limitu. Faktyczny zasięg wynosił 16 chunków, symulacja 12. W 24 próbach na wersję mediany wynosiły odpowiednio 57,01 i 57,00 FPS, a mediany p99 odpowiednio 25,23 i 24,38 ms. Zaobserwowano odpowiednio jedną i dwie klatki powyżej 33,33 ms. Tak mała różnica nie pozwala obiecać rzadszych przycięć.

### Mechanika

W oddzielnych kopiach tego samego świata ustawiono zamknięty zbiornik, pochyły kanał, źródło wody i zalany półblok. Do zbiornika trafiły łódź i przedmiot. Po 120 krokach usunięto oba źródła z części przepływowej. Po 320 krokach zakończono test.

Porównanie objęło czystą grę, same mody wydajnościowe, paczkę z instalatora, KRS z samym Fabric API i zestaw Modrinth z EntityCulling. We wszystkich pięciu uruchomieniach 25 zapisów po 12 441 pól było zgodnych. Sprawdzono nazwy bloków i płynów z rejestru, ich właściwości, poziomy wody, ruch łodzi i przedmiotu wraz z prędkościami i stanem zanurzenia. Liczba pól z wodą rosła z 610 do 721, po usunięciu źródeł pozostało 608. Bazowa symulacja przebiegała na zintegrowanym serwerze Minecrafta.

W oddzielnym teście gotowego moda z Sodium po sprincie, uderzeniu, skoku i wejściu do wody pozycja, prędkość, zapas powietrza, płynięcie i zanurzenie kamery były zgodne w każdym z 84 obserwowanych kroków przy wyłączonej i włączonej Żywej wodzie.

## Sprawdzenie na innym sprzęcie

- Porównaj tę samą wersję Minecrafta i kopie jednego świata, ten sam widok, pogodę, porę, odległość renderowania, skalę interfejsu i rozdzielczość. Nie porównuj pierwszego generowania terenu z już załadowanym światem.
- Mierz oddzielnie czystą grę, mody wydajnościowe i całą paczkę. Przeplataj próby. Przed każdą rozgrzej klienta. Porównuj także czasy długich klatek i zgłoś wyniki, które odbiegają od pozostałych.
- Po teście bez ograniczenia FPS sprawdź swój zwykły limit oraz synchronizację pionową. Wybór **Prawy Shift → Ustawienia → Motyw → Jakość efektów** pozwala przełączyć jakość bez zmiany ustawień świata.
