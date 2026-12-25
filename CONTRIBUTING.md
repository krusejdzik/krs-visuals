# Jak pomóc

Błędy i pomysły zgłaszaj w [Issues](https://github.com/krusejdzik/krs-visuals/issues). Luki w bezpieczeństwie tylko [prywatnie](SECURITY.md).

## Zasady moda

- **Tylko wygląd.** Zmiana nie może dawać przewagi, wysyłać czegokolwiek na serwer, sterować postacią ani pokazywać tego, co gra ukrywa (gracze za ścianą, niewidzialni, życie przeciwnika).
- Teksty dla gracza są po polsku i po angielsku (`Lang.t`). Nazwy w kodzie i komentarze po angielsku. Nazwa efektu i ustawienia to klucz w pliku konfiguracji: nie zmieniaj jej po wydaniu.
- Grafiki, modele i dźwięki muszą być Twoje albo na wolnej licencji.
- Nowe połączenie z internetem wymaga wpisu w `SECURITY.md` i osobnej rozmowy.

## Praca z kodem

Potrzebujesz JDK 21 lub nowszego (CI używa 25). Gradle pobierze się sam.

```sh
git clone https://github.com/krusejdzik/krs-visuals.git
cd krs-visuals && git switch develop
./gradlew build                                   # mod i testy
./gradlew runClient                               # gra z modem
python scripts/wersja.py sprawdz                  # numer i lista zmian, przed wydaniem
JAVA_TOOL_OPTIONS=-Dkrs.audit=true ./gradlew runClient   # sprawdza podpięcia do gry i kończy
```

1. Zrób gałąź od `develop`: `feature/nazwa` albo `fix/nazwa`.
2. Dopisz zmianę w `CHANGELOG.md` w dziale „Nieopublikowane”.
3. Otwórz pull request do `develop`. Musi przejść „CI gotowe”.

Commity w stylu [Conventional Commits](https://www.conventionalcommits.org/pl/v1.0.0/): `feat: nowe skrzydła`, `fix: ...`, `docs: ...`, `ci: ...`.

Układ kodu opisuje [AGENTS.md](AGENTS.md), wydania [docs/wydawanie.md](docs/wydawanie.md). Wysyłając zmianę, zgadzasz się na licencję [Apache 2.0](LICENSE).
