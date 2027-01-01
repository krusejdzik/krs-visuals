---
name: krs-zadanie
description: Stosuj do każdego polecenia, pytania, doprecyzowania i poprawki w KRS Visuals. Wykonaj dwa przebiegi tego samego agenta i wyjaśnij istotne niejasności przed zmianą.
---

# Zrozumienie i weryfikacja

Odczytaj `AGENTS.md`, instrukcje dla dotkniętych katalogów oraz skille związane z zadaniem. Dwa przebiegi wykonuje ten sam agent w bieżącym kontekście. Nie wysyłaj polecenia do innego modelu, nie zapisuj go w repozytorium i nie przekazuj kodu, plików ani logów do zewnętrznego analizatora. Nie twórz automatyzacji do ponawiania wiadomości.

## Przebieg 1. Intencja i zakres

- Ustal oczekiwany rezultat dla gracza lub programisty, wcześniejsze ustalenia, warunki odbioru i uprawnienia. Odróżnij pytanie o stan prac od polecenia zmiany.
- Ustal zakres w repozytorium. Sprawdź bieżący stan, właściciela funkcji, istniejącą konfigurację i testy. W przypadku pytania bez zmian wystarczy odczyt potrzebnych źródeł.
- Wypisz sobie istotne niewiadome. Najpierw szukaj odpowiedzi w projekcie. Gdy możliwe interpretacje zmieniają zachowanie, zgodność, dane, koszty, bezpieczeństwo lub publikację, zadaj użytkownikowi krótkie pytanie z opcjami i skutkami. Pracuj dalej jedynie nad niezależną częścią. Cisza nie oznacza zgody.

## Przebieg 2. Kontrola względem oryginału

- Przeczytaj polecenie ponownie. Sprawdź, czy proponowane rozwiązanie spełni *każdy* warunek i czy czegoś nie dopisano do zakresu. Przy korekcie zachowaj wcześniejsze, zgodne ustalenia.
- Sprawdź kontrakty między modułami, stary zapis, tryb wyłączony, błąd wejścia, koszt klatki i możliwość powrotu do poprzedniego zachowania. Dobierz test potwierdzający efekt i test regresji. Przy pytaniu sprawdź źródło odpowiedzi oraz aktualność danych.
- Jeśli wyszła kolejna istotna niewiadoma, zapytaj przed zależną czynnością. Odwracalne szczegóły techniczne zgodne z projektem rozstrzygnij sam.

Po wykonaniu odnieś wynik do warunków odbioru. Podaj istotne decyzje, faktyczne testy, dowody i ograniczenia. Nie ujawniaj prywatnego rozumowania. Nie wymuszaj rytuału raportowania przy krótkiej odpowiedzi. Publikacja, wysłanie kodu i zmiana ustawień zdalnych wymagają wyraźnego zlecenia.
