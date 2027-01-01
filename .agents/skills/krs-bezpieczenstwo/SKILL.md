---
name: krs-bezpieczenstwo
description: Stosuj przy zmianie plików, presetów, procesów, prywatności, sieci, API, zależności, instalatorów i aktualizacji KRS Visuals oraz przed wydaniem.
---

# Ochrona gracza i jego plików

Zastosuj `krs-zadanie`, `SECURITY.md` i `PromisesTest`. Określ, skąd pochodzą dane, kto je odczyta, jakie operacje wymagają zgody i co zostanie na dysku po błędzie.

1. Pracuj na sztucznych danych i odizolowanych profilach. Zachowaj zgodę użytkownika, skróty i ustawienia lokalne. Podgląd i zastosowanie presetu mają korzystać z jednej sprawdzonej migawki. Odrzucenie nie uruchamia sieci, mediów ani procesu.
2. Ogranicz rozmiar, głębokość, czas i liczbę elementów przed przetwarzaniem. Sprawdź wymiary grafiki przed dekodowaniem natywnym. Korzystaj z `Bounded`, `SmallResponse` i `Png`. Błędnej konfiguracji nie nadpisuj. Sprawdź brak pliku, poprawną granicę, przekroczenie limitu i przerwanie zapisu.
3. Dla sieci wymagaj HTTPS, konkretnych dozwolonych źródeł, limitów odpowiedzi i świadomego zachowania przy przekierowaniu. Jedyny przewidziany pomiar statystyczny opisuje [polityka prywatności](../../../PRIVACY.md). Zawsze domyślnie wyłączony, bez zgody w presetach. Pomiar lokalny i wysłanie pojedynczej próbki wymagają odrębnych, świadomych decyzji gracza. Utrzymaj blokadę wysyłki do czasu konfiguracji administratora i hostingu. Nie rozszerzaj zakresu danych bez decyzji właściciela, zmiany polityki, testów i nowej zgody gracza.
4. Sprawdź miejsce docelowe, dowiązania, skróty, podpis aktualizacji i wersję przed zamianą. Zablokuj równoległy zapis, zostaw kopię i przetestuj wycofanie w razie awarii. `Swap` działa wyłącznie na JDK. Nie pobieraj kodu przez mosty modułów. Zachowaj spójność Windows i macOS.
5. Sprawdź zmienione uprawnienia, źródła i licencje zależności według `krs-biblioteki`. Nie czytaj kluczy podpisu, kont launchera ani danych użytkowników. Nie wysyłaj prywatnych próbek, kodu czy raportów do usług zewnętrznych. Zgłoszenie podatności kieruj do prywatnego kanału z `SECURITY.md`.
6. Uruchom właściwe testy Java i Python z `AGENTS.md`. Dla API użyj izolowanego testu opisanego w `api/README.md`. Dla instalatora sprawdź świeży profil, zachowanie danych, powtórzenie, uszkodzony pakiet i wycofanie. Rozróżnij test natywny, emulację i elementy niesprawdzone. Nie wyciszaj kontroli dla uzyskania zielonego wyniku.
