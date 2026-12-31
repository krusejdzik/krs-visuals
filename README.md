<div align="center">

<img src="assets/icon.svg" width="96" height="96" alt="">

# KRS Visuals

**Skrzydła, pojazdy, żywe niebo i efekty walki w Minecrafcie. Serwer gry nic o nich nie wie.**

[![Wydanie](https://img.shields.io/github/v/release/krusejdzik/krs-visuals?label=wydanie&color=8b5cf6)](https://github.com/krusejdzik/krs-visuals/releases/latest)
[![CI](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml)
[![CodeQL](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml)
[![Licencja](https://img.shields.io/github/license/krusejdzik/krs-visuals?label=licencja)](LICENSE)

**Polski** · [English](README.en.md)

[Pobierz na Discordzie](https://dc.krusejd.pl) · [Strona](https://krusejd.pl) · [Przewodnik](docs/przewodnik.md) · [Lista zmian](CHANGELOG.md)

<img src="docs/img/start.jpg" alt="Ekran startowy: postać na wyspie pod zorzą">

</div>

Mod do **Minecrafta 1.21.11** na **Fabric**. Czysto kosmetyczny: nie walczy, nie rusza postacią i nie wysyła na serwer własnych pakietów. Cały kod jest tutaj, a pliki do pobrania buduje z niego GitHub, nie prywatny komputer.

## Co potrafi

Panel ma **61 efektów** w czterech działach. Poniżej są wszystkie, z nazwami takimi jak w grze.

<details>
<summary><strong>Postać — 15 efektów</strong></summary>

| Efekt | Co robi |
|---|---|
| **Fala przy skoku** | Rysuje jeden albo dwa świetlne kręgi przy skoku i lądowaniu, z opcjonalną ścianą energii i promieniem od 0,5 do 4 bloków. |
| **Smuga** | Zostawia za Tobą jedną z 13 smug: świetlne linie, iskry, ogień, błyskawice, kryształy, chmury i inne. |
| **Czapki** | Daje 14 modeli z klocków i 10 czapek laserowych. |
| **Skrzydła** | Ma 22 wbudowane pary modelowe i 10 laserowych, 2 animacje machania oraz miejsce na własne skrzydła z plików PNG. |
| **Aureola** | Pokazuje nad głową jedną z 10 laserowych aureol albo jeden z 8 modeli z klocków. |
| **Aura** | Otacza postać jedną z 10 laserowych aur albo jednym z 8 modeli, między innymi płatkami, rudami, nutami i duszami. |
| **Peleryna** | Zastępuje pelerynę jednym z 13 animowanych wzorów, z własnymi kolorami albo kolorami motywu. |
| **Własna skórka** | Wczytuje skórki PNG 64×64 i 64×32, ma 3 sposoby doboru ramion oraz obsługuje skórki znajomych z folderu i z Ely.by. |
| **Emotki** | Otwiera koło z 32 emotkami w czterech kategoriach po osiem i z własną stroną ośmiu ulubionych. |
| **Ciało z widoku z oczu** | Pokazuje tułów, nogi i zbroję także w łodzi i na koniu, z regulowanym odsunięciem od oczu od 0,15 do 0,50 bloku. |
| **Połysk zaklęć** | Zmienia kolor i siłę połysku oraz daje 3 wzory: z gry, jedwab i gwiazdki. |
| **Towarzysz** | Przydziela Ci jednego z 16 stworków ze sztuczkami i snem; w widoku z oczu może przybyć na zawołanie, gdy stoisz albo być zawsze. |
| **Ślady stóp** | Zostawia naturalne albo świecące ślady na 5 rodzajach podłoża: piasku, ziemi, trawie, glinie i śniegu. |
| **Pojazd** | Ma 12 pojazdów do wyboru oraz skuter wodny, lotnię i plecak odrzutowy, 6 malowań i od 3 do 13 trików zależnie od modelu. |
| **Efekty graczy** | Gracze z KRS Visuals widzą nawzajem swoje skrzydła, czapki, aureole, aury, peleryny, towarzyszy, pojazdy, emotki i fatality. Włączone od początku, wyłączysz jednym przełącznikiem; serwer gry nic nie dostaje ([co jest wysyłane](SECURITY.md#efekty-graczy)). |

</details>

<details>
<summary><strong>Trafienia — 11 efektów</strong></summary>

| Efekt | Co robi |
|---|---|
| **Znacznik celu** | Oznacza istotę, którą trafiasz lub na którą patrzysz, jednym z 13 laserowych znaczników albo jednym z 5 modeli nad nią. |
| **Efekt trafienia** | Pokazuje w miejscu ciosu jeden z 9 laserowych efektów albo jeden z 6 modeli, z mocniejszym wariantem dla trafień krytycznych. |
| **Kolor trafienia** | Zmienia kolor błysku trafionej istoty i oferuje 5 przebiegów: stały, gasnący, biały błysk, pulsujący i tęczowy. |
| **Efekt pokonania** | Po Twoim pokonaniu gracza odtwarza jeden z 7 laserowych efektów albo jeden z 4 modeli, na przykład rozpad na piksele, duszka lub nagrobek. |
| **Fatality** | Ma 24 krótkie sceny w miejscu ciała pokonanego gracza, losowane albo wybrane, dla pokonań własnych lub wszystkich w promieniu 64 bloków. |
| **Smuga miecza** | Ciągnie za ostrzem jedną z 8 smug i działa z samą bronią albo także z narzędziami, w pierwszej i trzeciej osobie. |
| **Kryształy** | Daje kryształom end nowy wygląd: 9 laserowych i 10 z klocków, z wielkością, obrotem, bujaniem, małymi kryształami wokół i światłem na ziemi. Wybuch ma 11 własnych wersji; zmienia się tylko obraz. |
| **Totemy** | Pokazuje totem z Twoją skórką albo ze skórką dowolnego gracza po wpisaniu nicku, 8 modeli z klocków i 6 ze światła. Po użyciu lecą własne cząsteczki i gra jeden z 8 efektów, między innymi dusza, złota skorupa, krąg totemów i feniks; widać je też na innych graczach. |
| **Licznik totemów** | Pokazuje obok paska ekwipunku, ile masz totemów, a po zużyciu ostatniego wyraźne ostrzeżenie na ekranie. |
| **Tarcze** | Osiem modeli z klocków, między innymi królewska, smocza i z magmy, oraz sześć ze światła; laserowe rozbłyskują po podniesieniu i mniej zasłaniają widok. |
| **Kolor tarczy** | Twoja tarcza robi się czerwona, gdy topór ją zablokuje, a gdy znów działa, błyska na zielono; kolory do wyboru, działa też na tarczy z banerem. |
| **Czysty widok** | Mniej dymu i pyłu z wybuchów, mniejszy totem lecący przez ekran (albo na dole, w rogu lub ukryty), niżej trzymana tarcza i bez bąbelków Twoich mikstur. |

</details>

<details>
<summary><strong>Świat — 14 efektów</strong></summary>

| Efekt | Co robi |
|---|---|
| **Świecące drobinki** | Dodaje od 10 do 300 drobinek w 4 rodzajach: blask, świetliki, śnieg albo płatki. |
| **Obrys bloku** | Zastępuje obrys bloku, na który patrzysz, jednym z 3 wariantów: świecącą linią, wypełnieniem albo obydwoma, z płynnym przejściem między blokami. |
| **Stawianie bloków** | Animuje model postawionego bloku na 14 sposobów, między innymi przez przenikanie, składanie, skanowanie i falę. |
| **Żywe niebo** | Ma 8 animowanych nieb nocy i 8 dnia z płynnym przejściem, a „Zwykłe” pozwala zostawić dzienne niebo z gry. |
| **Żywa trawa** | Porusza trawą, kwiatami i zbożem na wietrze, w każdą pogodę inaczej, i dodaje źdźbła na blokach trawy. |
| **Żywa woda** | Fale, odbicia nieba i drzew, widoczne dno, promienie światła i bąbelki pod wodą, kręgi w deszczu i rozpryski. |
| **Deszcz i kałuże** | Rysuje realistyczne krople, kałuże z odbiciami i kręgami oraz oferuje 3 tryby jakości: automatyczną, pełną i lekką. |
| **Śnieg** | Dodaje pojedyncze płatki na wietrze i białą warstwę rosnącą około 40 sekund na ziemi, schodach oraz liściach, a potem topniejącą przez około 90 sekund. |
| **Mgła** | Koloruje i zagęszcza mgłę gry oraz dodaje opar przy ziemi o wysokości od 1 do 8 bloków, bez zmniejszania mgły z gry. |
| **Szary świat** | Odbiera światu kolor poza regulowanym obszarem od 2 do 48 bloków wokół Ciebie, z miękką lub świecącą krawędzią. |
| **Pełna jasność** | Płynnie podnosi jasność ponad suwak gry, z ustawieniem gamma od 1 do 16. |
| **Tekst piosenki 3D** | Rysuje słowa z klocków w 2 trybach ruchu, z 6 wariantami położenia i 5 stylami liter, z sylabami oraz literowanymi słowami w rytmie. |
| **Pora dnia i pogoda** | Ustawia tylko u Ciebie porę dnia w zakresie od 0 do 24000 i opcjonalnie bezchmurną pogodę. |
| **Rytm muzyki** | Ma 5 niezależnych przełączników pulsowania nieba, aury z aureolą, skrzydeł, towarzysza i kręgów na ziemi z basem. |
| **Edit na żywo** | Łączy 6 stylów tańca z kamerą, światłem i obrazem sterowanymi muzyką, z najwyżej 2 błyskami na sekundę i powrotem do gry po Twoim ruchu. |

</details>

<details>
<summary><strong>Ekran — 20 efektów</strong></summary>

| Efekt | Co robi |
|---|---|
| **Motyw** | Łączy 3 style kolorów panelu i efektów z 4 układami panelu, wyborem strony, rozmywaniem tła i podglądem na postaci. |
| **Animacja uderzenia** | Zastępuje zamach dłoni jedną z 16 animacji, z osobnym ruchem dla przedmiotu i pustej ręki. |
| **Menu gry** | Zastępuje 4 ekrany: startowy, serwerów, światów i opcji; dodaje 8 nieb do menu, przejścia oraz animację dołączania. |
| **Celownik** | Ma 14 kształtów, 24 gotowe wzory, siatkę 15×15, 24 miejsca na własne i kody do przekazywania celowników. |
| **Przybliżenie** | Przytrzymuje powiększenie od 1,5× do 10×, pozwala zwiększyć je kółkiem aż do 50× i opcjonalnie spowalnia mysz. |
| **Pasek ekwipunku** | Rysuje 9 pól w jednym z 5 wyglądów, z płynnym zaznaczeniem, numerami pól i większym wybranym przedmiotem. |
| **Okna ekwipunku** | Plecak, skrzynie, piece, kowadło, handel i reszta okien z przedmiotami w 9 wyglądach albo tak samo jak pasek, z płynnym podświetleniem, wysuwaniem i opcjonalnym rozmyciem świata. |
| **Podgląd klawiszy** | Pokazuje 7 wciśniętych klawiszy: WASD, spację oraz oba przyciski myszy, w jednym z 4 rogów ekranu. |
| **Panel informacji** | Ma 5 włączanych wierszy: FPS, ping, godzinę, współrzędne i prędkość ruchu. |
| **Teraz gra** | Pokazuje okładkę, tytuł, wykonawcę i postęp piosenki, którą gra Twój komputer, oraz 3 przyciski: wstecz, pauzę i dalej. |
| **Kompas** | Pokazuje 4 kierunki świata na przesuwającym się pasku z podziałką co 15° i opcjonalnym odczytem stopni. |
| **Stan zbroi** | Pokazuje 4 części zbroi i przedmiot w dłoni, ich wytrzymałość oraz krótkie nazwy zaklęć, pionowo albo poziomo. |
| **Efekty mikstur** | Wyświetla aktywne efekty i pozostały czas, z czerwonym ostrzeżeniem poniżej 10 sekund. |
| **Niższy ogień** | Obniża płomienie na ekranie do wybranej wysokości od 20 do 100 procent, nie usuwając ich całkiem. |
| **Rozmycie w ruchu** | Rozmywa obraz według ruchu kamery z regulowaną siłą od 0,1 do 1, niezależnie od liczby klatek. |
| **Pozycja dłoni** | Daje 7 suwaków: przesunięcie i obrót w trzech osiach oraz skalę dłoni z widoku z oczu. |
| **Widoczna ręka** | W widoku z oczu pokazuje rękę, która trzyma miecz, totem i inne przedmioty i rusza się z każdą animacją uderzenia. |
| **Miejsce czatu** | Przesuwa i skaluje czat w dowolne miejsce ekranu; linki i podpowiedzi dalej działają. |
| **Pomiń paczki** | Odmawia paczek tekstur serwera bez pytania. Wymagana paczka się wczyta, ale na wierzchu zostaną Twoje tekstury. |
| **Tryb live** | Na transmisje: ukrywa Twoje współrzędne, zamienia Twój nick na inny tekst i zakrywa hasła wpisywane na czacie. Tylko na Twoim ekranie. |

</details>

### Poza listą efektów

| Element | Co oferuje |
|---|---|
| **Panel i podgląd** | Lista z lewej, ustawienia z prawej, a pośrodku postać, która na żywo pokazuje otwarty efekt i każdą zmianę ustawienia. |
| **Zestawy i układ ekranu** | Trzy gotowe zestawy efektów, cztery własne, cofanie każdej zmiany oraz edytor, w którym przeciągasz i skalujesz elementy ekranu. |
| **Odtwarzacz** | Odtwarza własne pliki MP3, M4A, AAC, FLAC, WAV i WMA, czyta ich tagi i okładki, a także steruje muzyką z YouTube Music lub Spotify bez logowania. |
| **Edytor celownika** | Łączy gotowe wzory, własne zapisy i rysowanie na siatce; „Kopiuj kod” i „Wklej kod” przenoszą wygląd między graczami. |
| **Własne pliki** | Okno skórek przyjmuje pliki przeciągnięte myszą i pobiera skórkę po nicku, a skrzydła z `config/krsvisuals-skrzydla/` trafiają na koniec listy modeli. |
| **Menu i dołączanie** | Ekran startowy z Twoją postacią, karty serwerów i światów, wszystkie opcje gry oraz lot podczas dołączania zakończony otwarciem świata w kole, bez wydłużania łączenia. |

<img src="docs/img/skrzydla.jpg" alt="Trzy z wielu par skrzydeł">

| | |
|---|---|
| <img src="docs/img/kolo.jpg" alt="Koło emotek"> | <img src="docs/img/emotki.jpg" alt="Osiemnaście z trzydziestu dwóch emotek"> |
| <img src="docs/img/niebo-noc.jpg" alt="Niebo z czarną dziurą"> | <img src="docs/img/niebo-dzien.jpg" alt="Niebo w dzień z tęczą"> |
| <img src="docs/img/garaz.jpg" alt="Samochód wyjeżdża z garażu"> | <img src="docs/img/triki.jpg" alt="Trik samochodem"> |
| <img src="docs/img/snieg.jpg" alt="Śnieg na ziemi i drzewach"> | <img src="docs/img/deszcz.jpg" alt="Deszcz i kałuże"> |
| <img src="docs/img/szary-swiat.jpg" alt="Szary świat z kolorem wokół gracza"> | <img src="docs/img/panel.jpg" alt="Panel ustawień z podglądem na postaci"> |
| <img src="docs/img/pasek.jpg" alt="Pięć wyglądów paska ekwipunku"> | <img src="docs/img/cialo.jpg" alt="Ciało z widoku z oczu na koniu i w łodzi"> |

<img src="docs/img/edit.jpg" alt="Edit na żywo: taniec postaci, kamera i światła do muzyki">

<img src="docs/img/fatality.jpg" alt="Trzy sceny fatality">

<details>
<summary><strong>Więcej zdjęć</strong></summary>

<img src="docs/img/czapki.jpg" alt="Czapki z klocków i ze światła">

<img src="docs/img/aureole.jpg" alt="Aureole">

<img src="docs/img/towarzysze.jpg" alt="Towarzysze">

<img src="docs/img/slady.jpg" alt="Ślady na piasku, śniegu i ziemi">

<img src="docs/img/lot.jpg" alt="Skuter wodny, lotnia i plecak odrzutowy">

<img src="docs/img/miecz.jpg" alt="Smugi miecza">

<img src="docs/img/trafienia.jpg" alt="Efekty trafień">

| | |
|---|---|
| <img src="docs/img/aury.jpg" alt="Osiem aur"> | <img src="docs/img/peleryny.jpg" alt="Cztery peleryny"> |
| <img src="docs/img/smugi.jpg" alt="Smugi za biegnącą postacią"> | <img src="docs/img/pojazdy.jpg" alt="Osiem pojazdów"> |
| <img src="docs/img/cele.jpg" alt="Znaczniki celu"> | <img src="docs/img/stawianie.jpg" alt="Animacje stawiania bloków"> |
| <img src="docs/img/mgla.jpg" alt="Mgła przy ziemi"> | <img src="docs/img/tekst.jpg" alt="Tekst piosenki z klocków na niebie"> |
| <img src="docs/img/odtwarzacz.jpg" alt="Odtwarzacz muzyki"> | <img src="docs/img/celowniki.jpg" alt="Wybór celownika"> |
| <img src="docs/img/serwery.jpg" alt="Lista serwerów"> | <img src="docs/img/laczenie.jpg" alt="Animacja dołączania do serwera"> |

</details>

## Domyślne klawisze

| Klawisz | Działanie |
|---|---|
| **Prawy Shift** | Otwiera i zamyka panel KRS Visuals. |
| **K** | Otwiera odtwarzacz muzyki. |
| **B** | Woła towarzysza albo go odsyła. |
| **J** | Wsiada na pojazd albo zsiada. |
| **U** | Otwiera koło emotek; przytrzymaj, wskaż i puść. |
| **C** | Przytrzymuje przybliżenie, gdy ten efekt jest włączony. |
| **Ctrl+F** | Przechodzi do wyszukiwania w panelu. |
| **Esc** | Zamyka panel albo edytor układu ekranu. |

Skróty globalne zmienisz w *Opcje → Sterowanie*, a klawisz przybliżenia w ustawieniach tego efektu.

## Języki

Panel, efekty i menu moda działają po polsku i po angielsku. Język wybierasz w instalatorze albo przyciskiem z globusem w panelu; zmiana działa od razu. Bez wyboru mod używa polskiego na polskim komputerze, a angielskiego na innym.

## Instalacja

Potrzebujesz kupionego Minecrafta Java. Pliki pobierzesz na [Discordzie](https://dc.krusejd.pl), z kanału `pobierz-moda` (widać go po zaakceptowaniu regulaminu).

| Grasz przez | Pobierz | Co dalej |
|---|---|---|
| **zwykły launcher** (Windows) | `KRS-Visuals.exe` | Kliknij „Zainstaluj”. „KRS Visuals” pojawi się na liście obok przycisku Graj. |
| **zwykły launcher** (Mac) | `KRS-Visuals-Mac.zip` | Rozpakuj i otwórz „KRS Visuals”. Mac zablokuje program bez płatnego podpisu Apple: *Ustawienia systemowe → Prywatność i ochrona → Otwórz mimo to*. |
| zwykły launcher, bez instalatora | `KRS-Visuals-X.Y.Z-wersja.zip` | Rozpakuj do `.minecraft/versions`, dalej według `CZYTAJ.txt`. |
| **Modrinth App**, Prism Launcher | `KRS-Visuals-X.Y.Z.mrpack` | Otwórz plik. |
| własny zestaw modów | `krs-visuals-X.Y.Z.jar` | Wrzuć do `mods` razem z [Fabric API](https://modrinth.com/mod/fabric-api). Potrzebny [Fabric Loader](https://fabricmc.net/use/installer/) 0.17.3 lub nowszy dla 1.21.11. |

Cztery pierwsze mają w środku Fabric API, mody na płynność ([Sodium](https://modrinth.com/mod/sodium), [Lithium](https://modrinth.com/mod/lithium), [FerriteCore](https://modrinth.com/mod/ferrite-core), [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast)) i czat głosowy [Simple Voice Chat](https://modrinth.com/mod/simple-voice-chat) (autor: henkelmax), a Fabric i samą grę pobiera launcher. Instalator nie ma płatnego podpisu, więc Windows może pokazać „Nieznany wydawca”: *Więcej informacji → Uruchom mimo to*. [Co dokładnie robi](SECURITY.md#instalator).

W grze naciśnij **prawy Shift**. Resztę opisuje [przewodnik](docs/przewodnik.md).

### Aktualizacje

Po starcie gry mod sprawdza, czy jest nowsza wersja, i pokazuje to na ekranie startowym razem z listą zmian. Przy instalacji z `KRS-Visuals.exe` albo ZIP-a pobiera ją w tle i wgrywa po zamknięciu gry. W Modrinth App i przy pojedynczym pliku w `mods` klikasz „Zaktualizuj”, a reszta dzieje się sama. Ustawienia zostają. Zmienisz to w *Ekran → Motyw → Aktualizacje*.

**Czat głosowy** działa na serwerach, które mają Simple Voice Chat, i w świecie otwartym dla sieci LAN. Naciśnij **V**, żeby wybrać mikrofon. W instalatorze możesz go wyłączyć, a z gotowego folderu usunąć plik `mods/voicechat.jar`.

**Pamięć:** gdy komputer ma co najmniej 12 GB, instalator daje grze 4 GB. Zmienisz to w launcherze: *Instalacje → KRS Visuals → Więcej opcji → Argumenty JVM*.

**Jeszcze płynniej** przy wielu mobach i skrzyniach: [EntityCulling](https://modrinth.com/mod/entityculling). Paczka `.mrpack` pobiera go z Modrinth, a do wersji z instalatora i ZIP-a dorzuć go do folderu `mods`, bo autor nie pozwala dołączać pliku.

Mod działa z Sodium. Funkcje muzyczne działają na Windowsie i macOS, a taniec i efekty w rytm basu tylko na Windowsie. Gdy coś nie działa, [zgłoś to](https://github.com/krusejdzik/krs-visuals/issues).

Nowości przed wydaniem są w wersji [nightly](https://github.com/krusejdzik/krs-visuals/releases/tag/nightly). Powstaje automatycznie i może mieć błędy.

## Dlaczego możesz mu zaufać

- **Kod jest otwarty.** Każde wydanie powstaje z oznaczonego commita na serwerach GitHuba i ma podpisane poświadczenie pochodzenia.
- **Plik sprawdzisz sam.** Przy [wydaniu](https://github.com/krusejdzik/krs-visuals/releases/latest) jest suma SHA-256 (plik z Discorda ma mieć tę samą), a `gh attestation verify krs-visuals-X.Y.Z.jar --repo krusejdzik/krs-visuals` potwierdza, że nikt go nie podmienił.
- **Nie ma telemetrii ani reklam.** Mod nie czyta haseł, tokenów ani plików kont.
- **Aktualizacje są podpisane.** Mod wgra nową wersję tylko wtedy, gdy ma podpis kluczem autora, którego nie ma na GitHubie. [Jak to działa](SECURITY.md#aktualizacje).
- **Z internetem łączy się tylko w czterech sprawach**: nowej wersji moda, tekstów piosenek, skórek i efektów graczy, dzięki którym inni gracze z modem widzą, co masz na sobie. Każdą możesz wyłączyć. [Pełna lista adresów](SECURITY.md#internet).
- **Obietnic pilnuje test.** Nowy adres w kodzie albo wysyłanie pakietów zatrzymuje budowę.

Pobieraj tylko z naszego [Discorda](https://dc.krusejd.pl) albo z tego repozytorium.

### Czy dostanę bana?

Mod nie daje przewagi w walce, a serwer nie dostaje od niego żadnych własnych pakietów. O tym, co wolno, decyduje jednak regulamin serwera, więc go sprawdź. Najczęściej pytać trzeba o dwie funkcje, domyślnie wyłączone: **Pełną jasność** i **Przybliżenie**.

## Budowanie

Potrzebujesz JDK 21 lub nowszego.

```sh
git clone https://github.com/krusejdzik/krs-visuals.git
cd krs-visuals
./gradlew build
```

Plik moda: `build/libs/krs-visuals-X.Y.Z.jar`. Jak pracować z kodem: [CONTRIBUTING.md](CONTRIBUTING.md). Jak powstają wydania: [docs/wydawanie.md](docs/wydawanie.md). Dane o wersjach dla stron: [docs/api.md](docs/api.md).

## Licencja

[Apache 2.0](LICENSE). Czcionka Poppins: SIL OFL 1.1 ([NOTICE](NOTICE)).

To nie jest oficjalny produkt Minecraft. Nie został zatwierdzony przez Mojang ani Microsoft i nie jest z nimi powiązany.
