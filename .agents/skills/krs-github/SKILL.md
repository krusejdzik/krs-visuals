---
name: krs-github
description: Stosuj do zmian w dokumentacji, historii wersji, organizacji pracy Git, przeglądów, GitHub Actions, przygotowania wydania i weryfikacji paczki KRS Visuals.
---

# Prowadzenie projektu

Zacznij od `krs-zadanie`, `CONTRIBUTING.md` i `docs/wydawanie.md`. Rozróżnij przygotowanie lokalne, przegląd, publikację i podpis. Zgoda na pobranie zmian nie obejmuje wysłania kodu.

1. Obejrzyj `git status --short --branch`, `git diff`, pliki nowe i historię. Zachowaj cudze zmiany. Przy scalaniu zweryfikuj źródło i bazę, sprawdź konflikty. Nie resetuj pracy użytkownika. Używaj `feature/*` lub `fix/*` od `develop`. Wydania trafiają na `main` przez przegląd. Bez wymuszania zapisu.
2. Uaktualnij krótkie wpisy dla graczy w `CHANGELOG.md` w „Nieopublikowane”, oba języki README i przewodników, mapę modułów i dokumentację prywatności w zakresie zmiany. Oddziel wydanie stabilne, nightly i lokalne próby. Nie obiecuj dat ani uniwersalnego wzrostu FPS. Przy zmianach w statystykach sprawdź obie polityki prywatności, panel zgody, umowę API i instrukcję wdrożenia. Nie publikuj surowych próbek, prywatnej bazy, eksportów liczników ani konfiguracji serwera.
3. Przejrzyj różnice oraz listę plików. Nie dodawaj zapisów, prywatnych ścieżek, zrzutów z nickami, kluczy, tokenów, tekstów utworów ani cudzych materiałów. Uruchom kontrole z `AGENTS.md`. W Actions przypinaj zależności do pełnych identyfikatorów commitów, minimalizuj uprawnienia i przekazuj dane wejściowe przez `env`.
4. Przygotuj opis zgodny z `.github/pull_request_template.md`. Stosuj Conventional Commits. Bez wyraźnego zlecenia zakończ na lokalnych plikach. Nie wysyłaj gałęzi, nie otwieraj zgłoszenia, nie publikuj komentarzy, nie scalaj PR, nie ustawiaj ochrony zdalnej i nie twórz tagu.
5. Gdy publikacja jest zlecona, stosuj dokładną kolejność z `docs/wydawanie.md`. Odśwież numer przez `scripts/wersja.py`, sprawdź notatki i testy, taguj dopiero zatwierdzony commit z `main`. Sprawdź pobrane artefakty, sumy, poświadczenia, instalację i metadane. Podpis aktualizacji wymaga osobnego upoważnienia i pomyślnej weryfikacji. Nigdy nie odczytuj ani nie kopiuj materiału klucza. Awarie naprawiaj nowym numerem wersji.
