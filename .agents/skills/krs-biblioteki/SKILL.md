---
name: krs-biblioteki
description: Stosuj przy dodawaniu, aktualizacji i usuwaniu moda z paczki, biblioteki, wtyczki Gradle lub akcji GitHub w KRS Visuals, przed wydaniem oraz gdy kontrola bibliotek zgłosi problem.
---

# Bezpieczne biblioteki

Zastosuj `krs-zadanie` i `krs-bezpieczenstwo`. Gracz ufa całej paczce, także cudzym modom. Do paczki trafia tylko plik o znanej sumie, ze znanego źródła i po kontroli.

## Dodanie lub aktualizacja

1. Najpierw sprawdź, czy zależność jest potrzebna. Mały kod własny jest lepszy niż nowa biblioteka.
2. Potwierdź dokładną nazwę i właściciela na oficjalnej stronie projektu. Podobna nazwa to częsty sposób podszywania się. Mody tylko z Modrinth, biblioteki gry tylko z `maven.fabricmc.net`. Plików z Discorda, skracaczy linków i kopii na innych stronach nie używaj.
3. Przeczytaj licencję i zgodę na dołączanie do paczek. Zakaz oznacza `linkOnly`. Dopisz autora i licencję w `paczka.py` oraz `licencje-modow.txt`.
4. Przeczytaj listę zmian nowej wersji. Świeże wydanie odczekaj 7 dni, chyba że usuwa podatność. Przejęte konto autora zwykle wychodzi na jaw w tym czasie.
5. Przypnij wersję przez `scripts/paczka/przypnij.py`. Sum w `zrodla.json` nie wpisuj ręcznie. Dla nowego moda dopisz identyfikator w `IDS` w `sprawdz_biblioteki.py`. Akcje GitHuba przypinaj do pełnego identyfikatora commita.
6. Uruchom `python3 scripts/paczka/sprawdz_biblioteki.py` i testy skryptów z `AGENTS.md`, potem zainstaluj paczkę i wejdź do gry. Jedna zależność to jedna zmiana, żeby dało się ją cofnąć.

## Co sprawdza kontrola

- Modrinth nadal zna plik o tej sumie, a projekt i wersja nie są wycofane.
- Sumy bibliotek zgadzają się z repozytorium Fabric, a dla innych autorów także z Maven Central.
- W plikach jest spodziewany mod i nie ma programów ani skryptów, także w archiwach włożonych do środka.
- OSV.dev nie zna podatności tych bibliotek. Wysyłane są tylko ich publiczne nazwy i wersje.

Kontrola działa przy każdym pull requeście, w nightly, przed wydaniem i co tydzień na `main`. Biblioteki samego Minecrafta pobiera launcher, więc są poza nią. Nie zastępuje antywirusa: nieznanego jeszcze złośliwego kodu ani biblioteki bez opisu Maven może nie rozpoznać. Nie pisz graczom, że paczka jest „w 100% bezpieczna”.

## Gdy pojawi się problem

1. Kod 2, „nie sprawdzono”, to awaria połączenia. Powtórz. Nie traktuj jej jak dobrego wyniku i nie wydawaj bez udanej kontroli.
2. Kod 1 wstrzymuje łączenie i wydanie. Ustal, którego pliku dotyczy, czy jest w ostatnim wydaniu i czy podatny kod jest w ogóle używany. Nie pobieraj ani nie uruchamiaj podejrzanego pliku.
3. Od razu powiedz właścicielowi: co znaleziono, kogo dotyczy i co proponujesz. Zwykle jest to bezpieczna wersja albo usunięcie moda.
4. Gdy plik jest już u graczy, przygotuj poprawkę z nowym numerem według `docs/wydawanie.md`. Wydanie i komunikat do graczy wymagają zgody właściciela. Plików w starym wydaniu nie podmieniaj.
5. Wyjątek w `EXCEPTIONS` tylko po decyzji właściciela, z powodem i datą końca. Nie dodawaj go, żeby uzyskać zielony wynik.
