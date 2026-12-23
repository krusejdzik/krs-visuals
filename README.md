<div align="center">

<img src="assets/icon.svg" width="96" height="96" alt="">

# KRS Visuals

**Skrzydła, pojazdy, żywe niebo i efekty walki w Minecrafcie. Widzisz je tylko Ty.**

[![Wydanie](https://img.shields.io/github/v/release/krusejdzik/krs-visuals?label=wydanie&color=8b5cf6)](https://github.com/krusejdzik/krs-visuals/releases/latest)
[![CI](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/ci.yml)
[![CodeQL](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml/badge.svg?branch=main)](https://github.com/krusejdzik/krs-visuals/actions/workflows/codeql.yml)
[![Licencja](https://img.shields.io/github/license/krusejdzik/krs-visuals?label=licencja)](LICENSE)

[Pobierz](https://github.com/krusejdzik/krs-visuals/releases) · [Strona](https://krusejd.pl) · [Przewodnik](docs/przewodnik.md) · [Lista zmian](CHANGELOG.md) · [Discord](https://dc.krusejd.pl)

<img src="docs/img/start.jpg" alt="Ekran startowy: postać na wyspie pod zorzą">

</div>

Mod do **Minecrafta 1.21.11** na **Fabric**. Czysto kosmetyczny: nie walczy, nie rusza postacią i nie wysyła na serwer własnych pakietów. Cały kod jest tutaj, a pliki do pobrania buduje z niego GitHub, nie prywatny komputer.

## Co potrafi

| | |
|---|---|
| **Postać** | skrzydła, czapki, aureole, aury, peleryny, szesnaście towarzyszy, trzynaście smug, ślady stóp, własna skórka |
| **Pojazdy** | dwanaście, od hulajnogi po samochód: wyjeżdżają z garażu spod ziemi i mają triki na spacji |
| **Walka** | efekty trafień, znacznik celu, smuga miecza i dwadzieścia cztery sceny fatality po śmierci gracza |
| **Świat** | osiem nieb nocy i osiem dnia, deszcz z kałużami, śnieg, mgła, szary świat, animacje stawiania bloków |
| **Muzyka** | odtwarzacz MP3, tekst piosenki 3D w rytmie, taniec z kamerą do muzyki |
| **Ekran i menu** | celowniki z edytorem, kompas, stan zbroi, nowy ekran startowy, lista serwerów i opcje |

<img src="docs/img/skrzydla.jpg" alt="Trzy z wielu par skrzydeł">

| | |
|---|---|
| <img src="docs/img/niebo-noc.jpg" alt="Niebo z czarną dziurą"> | <img src="docs/img/niebo-dzien.jpg" alt="Niebo w dzień z tęczą"> |
| <img src="docs/img/garaz.jpg" alt="Samochód wyjeżdża z garażu"> | <img src="docs/img/triki.jpg" alt="Trik samochodem"> |
| <img src="docs/img/snieg.jpg" alt="Śnieg na ziemi i drzewach"> | <img src="docs/img/deszcz.jpg" alt="Deszcz i kałuże"> |
| <img src="docs/img/szary-swiat.jpg" alt="Szary świat z kolorem wokół gracza"> | <img src="docs/img/panel.jpg" alt="Panel ustawień z podglądem na postaci"> |

<img src="docs/img/fatality.jpg" alt="Trzy sceny fatality">

## Instalacja

1. Zainstaluj [Fabric Loader](https://fabricmc.net/use/installer/) 0.17.3 lub nowszy dla Minecrafta 1.21.11.
2. Pobierz [Fabric API](https://modrinth.com/mod/fabric-api) dla 1.21.11.
3. Pobierz `krs-visuals-X.Y.Z.jar` z [ostatniego wydania](https://github.com/krusejdzik/krs-visuals/releases/latest).
4. Wrzuć oba pliki do folderu `mods` i uruchom grę.

W grze naciśnij **prawy Shift**. Resztę opisuje [przewodnik](docs/przewodnik.md).

Mod działa z Sodium. Funkcje muzyczne wymagają Windowsa.

Nowości przed wydaniem są w wersji [nightly](https://github.com/krusejdzik/krs-visuals/releases/tag/nightly). Powstaje automatycznie i może mieć błędy.

## Dlaczego możesz mu zaufać

- **Kod jest otwarty.** Każde wydanie powstaje z oznaczonego commita na serwerach GitHuba i ma podpisane poświadczenie pochodzenia.
- **Plik sprawdzisz sam.** Przy wydaniu jest suma SHA-256, a `gh attestation verify krs-visuals-X.Y.Z.jar --repo krusejdzik/krs-visuals` potwierdza, że nikt go nie podmienił.
- **Nie ma telemetrii, reklam ani automatycznych aktualizacji.** Mod nie czyta haseł, tokenów ani plików kont.
- **Z internetem łączy się tylko dla dwóch rzeczy**, które sam włączasz: tekstów piosenek i pobierania skórek. [Pełna lista adresów](SECURITY.md#internet).
- **Obietnic pilnuje test.** Nowy adres w kodzie albo wysyłanie pakietów zatrzymuje budowę.

Pobieraj tylko stąd albo z [krusejd.pl](https://krusejd.pl).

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

## In English

KRS Visuals is a purely cosmetic, client-side Fabric mod for Minecraft 1.21.11: wings, vehicles, animated skies, combat effects, weather and music visuals. The interface is in Polish. It sends no packets of its own to game servers, has no telemetry, and every release is built from this repository by GitHub Actions with a signed provenance attestation. Report vulnerabilities [privately](https://github.com/krusejdzik/krs-visuals/security/advisories/new).

## Licencja

[Apache 2.0](LICENSE). Czcionka Poppins: SIL OFL 1.1 ([NOTICE](NOTICE)).

To nie jest oficjalny produkt Minecraft. Nie został zatwierdzony przez Mojang ani Microsoft i nie jest z nimi powiązany.
