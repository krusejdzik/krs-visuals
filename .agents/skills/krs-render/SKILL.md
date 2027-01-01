---
name: krs-render
description: Stosuj przy zmianie renderowania, wody, HUD, shaderów, mixinów, animacji lub wydajności KRS Visuals. Obejmuje dobór prób i interpretację pomiarów FPS.
---

# Obraz i koszt klatki

Wykonaj `krs-zadanie` i sprawdź `docs/kod.md` oraz `docs/wydajnosc.md`. Dla zmian funkcji użyj także `krs-modul`.

- Potwierdź sygnatury w bieżącym Yarn przez `bash scripts/mcapi.sh <klasa> [wzorzec]`. Zachowaj oryginalną kolejność rysowania, bufor głębokości, stan GPU i semantykę gry. Nie zmieniaj symulacji, wejścia gracza, widoczności przeciwników ani pakietów.
- Użyj istniejącego `FrameBudget` i ustawień jakości. Decyzja ręczna jest nadrzędna. Sprawdź automatyczne obniżenie jakości, powrót, limit klatek i VSync. Efekt wyłączony nie powinien alokować tekstur, analizować otoczenia ani odpytywać sieci.
- Sprawdź czas CPU, alokacje i koszt GPU oddzielnie tam, gdzie pomiar jest dostępny. Stosuj `Vtx`, `Voxels` lub `HatModel.carve`, ponownie używaj buforów dopiero po zakończeniu odczytu. Ogranicz pamięć podręczną i inicjalizuj ją leniwie. Nie dodawaj napisów unoszących się nad postaciami. Wbudowane efekty dźwiękowe pobieraj z gry.
- Uruchom audyt mixinów, prawdziwy świat z Sodium i bez niego. Sprawdź wyłączenie, włączenie, przeładowanie zasobów, ponowne wejście, zmianę wymiaru, dzień i noc. Dla postaci obejrzyj oba widoki, ruch, skok, wyposażenie i walkę.
- Dla wody sprawdź brzeg, otwartą taflę, wodospad, zanurzenie, granicę kamery, rośliny, deszcz, bagna i rafę. Sprawdź kolory na styku biomów, głębokość i refrakcję przy krawędzi. Porównaj stan bloków, pływanie i przepływ z grą bazową. Używaj wyłącznie kopii testowego świata.
- Rozróżnij automatyczny budżet klatki, dobrowolny pomiar gracza i kontrolowane testy w świecie testowym. Wnioski o działaniu kodu opieraj na zgodności obliczeń i testach. Pomiarów z obciążonej maszyny lub przedziałów od graczy nie uogólniaj na wszystkie komputery. Przy ograniczeniach obciążenia wybierz krótką próbę funkcjonalną i oznacz niezmierzone zmiany.
- Porównuj te same sceny i ustawienia w grze bazowej, zestawie modów wydajnościowych, poprzednim KRS oraz nowym KRS. Zapisz faktyczny zasięg, symulację, rozdzielczość, sprzęt, wersje, sterownik, liczbę prób i czas rozgrzewki. Zmieniaj kolejność uruchomień. Pokazuj FPS, P95/P99 czasu klatki, rozrzut i regresje. Nie przypisuj całej poprawy KRS ani nie obiecuj wyniku na każdym sprzęcie. Brak pomiaru oznacz wprost.
