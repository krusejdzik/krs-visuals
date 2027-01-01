---
name: krs-modul
description: Stosuj przy dodawaniu, wydzielaniu, naprawie lub usuwaniu funkcji, pakietu, sekcji, ustawienia, mostu lub wariantu kompilacji KRS Visuals. Obejmuje także muzykę, HUD i wodę.
---

# Budowa modułu

Wykonaj procedurę `krs-zadanie`. Przeczytaj `docs/moduly.md`, mapę `docs/kod.md` dla danego obszaru i istniejące testy. Pracuj z korzenia repozytorium.

1. Wskaż jednego właściciela danych i zasobów. Małą funkcję dodaj do właściwej sekcji. Dla niezależnego modułu utwórz własną przestrzeń nazw, deklarację `ModulePack` z wersją API i nazwanymi sekcjami. Rejestruj pakiet tylko w `assembly/ClientModules`. Wpisz jego jedyny punkt wejścia w `ModuleBoundaryTest.PROVIDERS`. Definicje katalogu nie uruchamiają gry ani nie wykonują operacji wejścia i wyjścia. Usług wymagających zgody nie rejestruj jako przełączalnych efektów. Użyj wzorca `MetricsPack` z typowanym mostem i osobnym cyklem życia, poza konfiguracją, presetami, historią i skrótami.
2. Klasa funkcji dziedziczy po `Module` lub `HudWidget`. Ustawienia dodaj przez `add(...)`. Nazwa klasy i klucze to trwały format zapisu. Sprawdź stare pliki oraz presety. Nowy wpis `entry` otrzymuje wolną globalną pozycję rysowania. Nie zmieniaj kolejności innych funkcji. Uaktualnij test katalogu.
3. Dostęp do innego modułu umieść w małym, typowanym interfejsie w `bridge/`. Przekazuj wyłącznie wymagane dane. Ustal zachowanie w stanie wyłączonym, bez świata i bez dostawcy. Wiąż implementacje w `Bridges`. Do odczytu palety i jakości używaj `Bridges.STYLE`. Sterowanie aktualizacjami i pomiar klatek przez `Bridges.PREFERENCES` należą do warstwy wspólnej. Nie obchodź granic przez globalny rejestr, refleksję, nazwę klasy w JSON ani nową zależność w klasie narzędziowej. Dla wariantu opcjonalnego izoluj też mixiny, zasoby i testy. Użyj `water` i `classic` jako przykładów.
4. Sprzątaj powiązania ze światem w `leaveWorld()` wraz z wywołaniem metody rodzica. Uwalniaj zasoby również po wyłączeniu, przeładowaniu i zmianie świata. Nie zachowuj referencji do gracza w statycznych pamięciach podręcznych. Odczyt stanu odtwarzacza nie może sam uruchamiać sieci, procesu ani nasłuchu.
5. Uzupełnij `util/Pl`, `util/En` lub `Lang.t`, wszystkie układy menu, sterowanie, dostępność oraz podgląd `SCENES` i `PARTS` w `preview/Preview`, jeśli funkcja ma obraz. Zachowaj klawisze Voice Chat. Efektom dodaj scenę w `dev/Showcase` i sprawdź kolizję wizualną z `Ride.BOX`.
6. Dodaj testy logiki, wariantów i przejść między stanami. Uruchom oba buildy z `AGENTS.md`. Sprawdź `ModuleBoundaryTest` oraz zawartość obu JAR-ów. Dla renderowania użyj `krs-render`, dla danych `krs-bezpieczenstwo`.
7. Uzupełnij katalog, zmianę w przewodnikach i opis dla graczy zgodnie z `krs-github`. Wskaż, czy funkcję można wyłączyć w konfiguracji, czy całkowicie pominąć przy budowaniu.
