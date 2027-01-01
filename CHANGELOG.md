# Lista zmian

Układ: [Keep a Changelog](https://keepachangelog.com/pl/1.1.0/). Numery wersji: [SemVer](https://semver.org/lang/pl/).

## [Nieopublikowane]

## [1.0.6] - 2027-01-01

### Dodane
- **Żywa woda:** morza, jeziora i rzeki mają fale, odbijają niebo, drzewa i to, co stoi obok, a przez wodę widać dno. Pod wodą są promienie światła, światło na dnie i bąbelki. Przy wchodzeniu do wody lecą krople, a fale rozchodzą się od każdego, kto pływa lub skacze. Woda załamuje światło i w każdym biomie jest inna: brązowa i mętna na bagnach, przejrzysta w ciepłym oceanie. Wielkość fal, przezroczystość i odbicia ustawisz suwakami, a każdy efekt można wyłączyć.
- **Żywe światło:** słońce ociepla bloki, a drzewa, budowle, zwierzęta i gracze rzucają cienie. Cień zwierzęcia oddaje ułożenie głowy i nóg, a między poprzeczkami płotu prześwituje światło. Efekt jest domyślnie wyłączony: **prawy Shift → Świat → Żywe światło**. Cienie są w jakości „Pełna”.
- **Blokada slotów** chroni wybrane miejsca 1–9 na pasku przed wyrzuceniem i przeniesieniem przedmiotów, także w otwartym ekwipunku i skrzyni. Złota kłódka oznacza chroniony slot. Włączysz ją przez **prawy Shift → Ekran → Blokada slotów**.
- **Jakość efektów** w Motywie: „Automatyczna” reaguje na dłuższe spadki płynności, a „Lekka” i „Pełna” zostają na stałe. Jakość ustawiona przy samym efekcie ma pierwszeństwo.
- **Statystyki FPS** w ustawieniach: możesz zmierzyć minutę gry, obejrzeć wynik, skopiować go lub usunąć. Pomiar jest domyślnie wyłączony, a wynik zostaje na Twoim komputerze. W tej wersji mod nigdzie go nie wysyła. Politykę prywatności przeczytasz w grze, także bez internetu.

### Poprawione
- **Wodospady** płyną w dół bez przerw, także po skosie, a tam, gdzie wpadają do rzeki, jest piana i krople.
- **Żywe niebo** jest widoczne także w deszczu i w burzy: prześwituje między chmurami. Niebo dzienne działa też na macOS.
- **Kałuże** są mniejsze, jest ich dużo mniej, a woda w nich jest przejrzysta zamiast ciemnych plam. Piasek i ziemia wsiąkają wodę szybciej niż kamień. Odbicia nie znikają przy zbliżeniu ani wtedy, gdy odbijana rzecz jest poza ekranem.
- **Jakość „Automatyczna” w deszczu** nie zmienia się już przez chwilowe przycięcie gry ani przez ustawiony limit klatek.
- **Mniej pracy dla komputera:** wyłączone efekty pomijają zbędną pracę, efekty obrazu współdzielą obliczenia, a nieużywane duże obrazy są zwalniane z pamięci. Tło menu trzyma się Twojego limitu FPS, także poniżej 60.
- Gesty w tańcu lepiej trafiają w słowa piosenki.

### Bezpieczeństwo
- **Aktualizacja** jeszcze raz sprawdza oba pliki tuż przed podmianą i zostawia stary, gdy coś się nie zgadza.
- **Instalator** sprawdza sumy plików i listę wersji launchera, zanim coś zmieni, i zachowuje Twoje własne mody.
- **Mody i biblioteki w paczkach** są sprawdzane przed każdym wydaniem i co tydzień: czy autor ich nie wycofał i czy nie mają znanych luk.
- **Zestawy ustawień** nie zmieniają Twoich ustawień prywatności, jakości i aktualizacji. Uszkodzony plik ustawień nie jest nadpisywany.
- **Czat głosowy:** na nowym profilu z paczki lokalny serwer rozmów jest wyłączony, także w światach otwartych dla LAN. Jak go włączyć, opisuje przewodnik.
- Odpowiedzi z internetu i wczytywane pliki mają ograniczony rozmiar.

### Zmienione
- **Classic** to drugi wariant moda, bez Żywej wody. Buduje się go z kodu i nie przechodzi sam na pełne wydanie.

## [1.0.5] - 2026-12-30

### Dodane
Pierwsza wersja z tymi nowościami dla wszystkich graczy (pełny opis przy 1.0.4):
- **Kryształy, totemy i tarcze** w nowych wyglądach, z klocków i ze światła. Totem może mieć skórkę dowolnego gracza, wystarczy wpisać nick.
- **Licznik totemów, kolor zablokowanej tarczy i czysty widok** do walki na kryształy.
- **Żywa trawa:** trawa i kwiaty ruszają się na wietrze, w każdą pogodę inaczej.

### Poprawione
- **Żywe niebo** nie przebija przez dach, a ziemia spod ściętego drzewa moknie i bieleje stopniowo.
- **Podgląd kryształów w panelu:** kryształ stoi na obsydianie. Wcześniej, gdy postać zdążyła przebiec kawałek, wisiał obok w powietrzu.
- Podgląd obrysu i stawiania bloków trzyma się jednego miejsca także zaraz po biegu.

## [1.0.4] - 2026-12-30

### Dodane
- **Żywa trawa** (dział Świat): trawa, kwiaty i zboże kołyszą się na wietrze, a z bloków trawy wyrastają źdźbła. W pogodny dzień to lekki powiew z podmuchami, w deszczu krople uderzają w rośliny i ciążą im, w burzy wiatr je kładzie, a pod śniegiem uginają się i bieleją. Trawa ustępuje też pod nogami. Działa bez shaderów, z Sodium i bez niego. Domyślnie wyłączona.
- **Kryształy** (dział Walka): kryształy end z nowym wyglądem. Dziewięć laserowych (między innymi tesserakt, pryzmat, czarna dziura, kula plazmowa) i dziesięć z klocków (królewski, oko endera, magma, serce, czaszka, planeta i inne). Do wyboru wielkość, obrót, bujanie, małe kryształy wokół i światło na ziemi. Wybuch ma jedenaście własnych wersji zamiast dymu z gry. Zmienia się tylko obraz: miejsce, trafianie i siła wybuchu zostają bez zmian.
- **Totemy** (dział Walka): totem z Twoją skórką albo ze skórką dowolnego gracza, wystarczy wpisać nick. Do tego osiem modeli z klocków (złoty i obsydianowy bożek, anioł, król czaszek i inne) oraz sześć ze światła. Po użyciu totemu lecą własne cząsteczki i gra jeden z ośmiu efektów, między innymi dusza, złota skorupa, krąg totemów i feniks. Widać je też na innych graczach.
- **Licznik totemów** (dział Walka): ile totemów masz przy sobie, obok paska ekwipunku. Gdy zużyjesz ostatni, na ekranie pojawia się wyraźne ostrzeżenie.
- **Tarcze** (dział Walka): osiem modeli z klocków (królewska, wikinga, smocza, obsydianowa, lodowa, z magmy, z czaszką, złote słońce) i sześć ze światła (neonowa, plaster miodu, dysk energii, runiczna, ze skrzydłami, pryzmat). Laserowe rozbłyskują, gdy je podniesiesz, i mniej zasłaniają widok. Działa razem z kolorem zablokowanej tarczy. Zaklęta tarcza i zaklęty totem mają połysk zaklęć, także w Twoim kolorze.
- **Kolor tarczy** (dział Walka): Twoja tarcza robi się czerwona, gdy topór ją zablokuje, a gdy znów działa, błyska na zielono. Kolory do wyboru. Działa też na tarczach z banerem.
- **Czysty widok** (dział Walka): mniej dymu i pyłu z wybuchów, mniejszy totem lecący przez ekran (albo na dole, w rogu lub ukryty), niżej trzymana tarcza i bez bąbelków Twoich mikstur przed oczami.

### Zmienione
- **Ziemia spod ściętego drzewa moknie i bieleje stopniowo:** przy żywym deszczu i śniegu nie ma już ostrej granicy między suchym a mokrym miejscem.

### Poprawione
- **Widoczna ręka:** ręka z tarczą podnosi ją od razu, zamiast najpierw schować się pod ekranem.
- **Żywe niebo nie przebija przez dach:** u części graczy niebo malowało się na suficie i ścianach domu. Teraz zasłania je wszystko, co stoi w świecie.

## [1.0.3] - 2026-12-29

### Dodane
- **Aktualizacja także w panelu moda:** gdy czeka nowa wersja, panel pokazuje ją na górze listy (w innych układach jako podświetloną ikonę). Działa też wtedy, gdy masz wyłączone nasze menu gry.

### Zmienione
- **Aktualizacja w Modrinth App jednym kliknięciem:** przycisk „Zaktualizuj” sam pobiera nową wersję, a po zamknięciu gry podmienia plik. Wcześniej otwierał stronę GitHuba.
- Gdy nowa wersja potrzebuje nowszego Fabrica, przycisk „Pobierz” od razu pobiera instalator albo paczkę do Modrinth.

## [1.0.2] - 2026-12-28

### Poprawione
- **Podgląd klawiszy:** A i S świeciły na odwrót. Teraz podświetla się ten klawisz, który naprawdę trzymasz.

## [1.0.1] - 2026-12-27

### Poprawione
- **Opcje gry nie cofają się:** głośność i inne ustawienia zmienione w działach opcji (np. Dźwięk) zostają po wyjściu. Wcześniej pierwszy ekran opcji potrafił przywrócić stare wartości.
- Zmiana suwakiem zrobiona tuż przed przejściem do innego działu opcji już się nie gubi.

## [1.0.0] - 2026-12-27

Pierwsze publiczne wydanie.

### Dodane
- **Postać:** skrzydła, czapki, aureole, aury, peleryny, towarzysze, smugi, ślady stóp, własna skórka i dwanaście pojazdów z trikami. Skrzydła, czapkę, aureolę i aurę widać też na postaci w ekwipunku.
- **Koło emotek (klawisz U):** trzydzieści dwie emotki, od machania po salto i siad. Postać zgina w nich łokcie i kolana. Osiem ulubionych masz na pierwszej stronie.
- **Efekty graczy:** gracze z KRS Visuals widzą nawzajem swoje skrzydła, czapki, aureole, aury, peleryny, towarzyszy, smugi miecza, pojazdy, emotki i fatality, z własnymi kolorami i ustawieniami. Kto ma konto premium, tego wyglądu nikt nie podrobi. Opcja działa od razu po instalacji, a serwer gry nic nie dostaje. Panel pokazuje, czy jest połączenie i ilu graczy z modem jest obok.
- **Walka:** efekty trafienia i pokonania, znacznik celu, smuga miecza i dwadzieścia cztery sceny fatality po śmierci gracza. Gdy zaczyna się bójka, gracze zeskakują z pojazdów, więc widać, gdzie kto naprawdę stoi.
- **Widok z oczu:** widać rękę, która trzyma miecz, totem i inne przedmioty i rusza się razem z uderzeniem, a po spojrzeniu w dół także tułów, nogi i zbroję.
- **Świat:** osiem nieb nocy i osiem dnia z płynnym przejściem, deszcz z kałużami, śnieg, mgła, szary świat i animacje stawiania bloków.
- **Muzyka (klawisz K):** odtwarzacz własnych plików, karta piosenki, tekst 3D w rytmie i Edit na żywo. Taniec i efekty w rytm basu działają tylko na Windowsie.
- **Ekran:** celowniki, kompas, stan zbroi, mikstury, klawisze, przybliżenie, animacje uderzenia, własny kolor połysku zaklęć i miejsce czatu do wyboru.
- **Ekwipunek:** pasek w pięciu wyglądach, a plecak, skrzynie, piece, kowadło, handel i inne okna z przedmiotami w dziewięciu.
- **Menu gry:** nowy ekran startowy, lista serwerów, światy i opcje, z żywym niebem w tle.
- **Panel ustawień (prawy Shift):** z lewej lista efektów w pięciu grupach, z prawej ustawienia, a pośrodku Twoja postać albo Twoja gra. Szukanie znajduje też pojedyncze ustawienia, a każdą zmianę cofniesz (Ctrl+Z). Inne układy wybierzesz w *Ekran → Motyw → Układ panelu*.
- **Gotowe zestawy:** Spokojny, Do walki i Filmowy włączają pasujące do siebie efekty jednym kliknięciem. Mod zapamiętuje, co było wcześniej, i pozwala to przywrócić.
- **Tryb live:** na transmisje i nagrania. Ukrywa współrzędne w F3 i w panelu informacji, zamienia Twój nick na „NickProtect” (albo własny tekst) na czacie, liście graczy, tablicy wyników i w menu oraz zakrywa kropkami hasło wpisywane w `/login`, `/register` i podobnych komendach. Zmienia tylko to, co widać na Twoim ekranie.
- **Pomiń paczki:** gra nie pobiera tekstur serwera i nie pyta o nie. Gdy serwer ich wymaga, paczka się wczyta, ale na wierzchu zostaną Twoje tekstury.
- **Instalacja bez grzebania w plikach:** instalator dla Windowsa i Maca dodaje KRS Visuals do listy wersji w zwykłym launcherze, a paczka `.mrpack` robi to samo w Modrinth App. Jest też gotowy folder do `.minecraft/versions`.
- **W zestawie:** Fabric API, mody na płynność (Sodium, Lithium, FerriteCore, ImmediatelyFast, a w `.mrpack` także EntityCulling) i czat głosowy Simple Voice Chat (autor: henkelmax). Na komputerze z co najmniej 12 GB pamięci instalator od razu daje grze 4 GB.
- **Polski i angielski:** język wybierasz w instalatorze albo w panelu (przycisk z globusem), zmiana działa od razu.
- **Aktualizacje:** mod sam sprawdza, czy jest nowsza wersja, pobiera ją w tle i wgrywa po zamknięciu gry. Plik musi mieć podpis autora. W *Ekran → Motyw → Aktualizacje* możesz zostawić samo powiadomienie albo wszystko wyłączyć.

[Nieopublikowane]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.6...develop
[1.0.6]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.5...v1.0.6
[1.0.5]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.4...v1.0.5
[1.0.4]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.3...v1.0.4
[1.0.3]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.2...v1.0.3
[1.0.2]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/krusejdzik/krs-visuals/releases/tag/v1.0.0
