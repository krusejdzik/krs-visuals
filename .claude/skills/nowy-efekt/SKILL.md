---
name: nowy-efekt
description: Dodanie nowego efektu albo dużej opcji do KRS Visuals krok po kroku, z rejestracją, tekstami, podglądem i sprawdzeniem. Użyj, gdy powstaje nowy moduł w effect/ lub hud/.
---

# Nowy efekt

Najpierw przeczytaj w `AGENTS.md` opis najbliższego istniejącego efektu i dział Rules. Efekt tylko rysuje: bez pakietów, sterowania i pokazywania rzeczy ukrytych.

1. Sprawdź prawdziwe sygnatury gry: `bash scripts/mcapi.sh <klasa> [wzorzec]`.
2. Klasa w `effect/` dziedziczy po `Module` (element ekranu: po `HudWidget`), ustawienia przez `add(...)` w polach. Nazwy angielskie, krótkie i trwałe: to klucze konfiguracji.
3. Jedna linia w `effect/Effects.java`. Kolejność ma znaczenie, gdy efekty się nakładają.
4. Polskie nazwy, opisy i tryby w `util/Pl.java`, angielskie w `util/En.java` (gdy sam klucz nie wystarcza). Inne napisy: `Lang.t("po polsku", "in English")`.
5. Wpisy `SCENES` i `PARTS` w `preview/Preview.java`, scena w `dev/Showcase.java`.
6. Mixin dopisz do `krsvisuals.mixins.json`.
7. Rysowanie co klatkę nie tworzy obiektów na każdy wierzchołek (`render/Vtx`). Modele przez `HatModel.carve` albo `Voxels`. Bez pływających napisów. Dźwięki z gry, nie wyliczane.
8. Pojazd zajmuje miejsce: efekty wokół postaci pytają `Ride` o `BOX`.
9. Czysta logika (parsowanie, kody, liczenie) dostaje test w `src/test`.
10. `./gradlew build`, audyt mixinów i obejrzenie efektu jako zwykły gracz: bieg, skok, walka, widok z oczu i z zewnątrz, dzień i noc. Zmierz fps przed i po.
11. Wpis w `CHANGELOG.md`, `docs/przewodnik.md` i opis klasy w `AGENTS.md`. Potem skill `wersje`.
