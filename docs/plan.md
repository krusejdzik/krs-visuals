# Kierunek rozwoju

[Wydania](https://github.com/krusejdzik/krs-visuals/releases) · [Historia zmian](../CHANGELOG.md) · [Moduły](moduly.md) · [Jak zgłosić problem](../CONTRIBUTING.md)

## Co jest dostępne

| Kanał | Skąd pochodzi | Kiedy wybrać |
| --- | --- | --- |
| [Wydanie stabilne](https://github.com/krusejdzik/krs-visuals/releases/latest) | Otagowany commit z `main` i opublikowane pliki z sumami | Do codziennej gry |
| [Nightly](https://github.com/krusejdzik/krs-visuals/releases/tag/nightly) | Testowa wersja `develop` po zmianach | Na oddzielnym profilu, do zgłaszania regresji |
| Kod roboczy | Bieżąca gałąź i [Nieopublikowane](../CHANGELOG.md#nieopublikowane) | Do lokalnych prób przed włączeniem zmian do `develop` |

Numer w `gradle.properties` określa wersję budowy. Sam numer w nazwie lokalnego JAR-u nie potwierdza publikacji. Pochodzenie wydanych plików sprawdzisz za pomocą [sum i poświadczeń](../SECURITY.md#skąd-pobierać).

## Co sprawdzamy przed kolejnym wydaniem

| Obszar | Kryterium gotowości | Gdzie zajrzeć |
| --- | --- | --- |
| Żywa woda | Zgodny przepływ, zanurzenie i zachowanie łodzi. Stabilny obraz przy brzegu, na bagnach i przy rafie, także z Sodium. | [Przewodnik](przewodnik.md#żywa-woda) |
| Wydajność | Oddzielne wyniki dla gry, modów wydajnościowych i KRS. Czas klatki i przycięcia przy tych samych ustawieniach. | [Wyniki i ograniczenia](wydajnosc.md) |
| Moduły | Pełny wariant i Classic budują się i odczytują ustawienia po zmianie wariantu. Współpraca przez jawne interfejsy. | [Kontrakty](moduly.md) |
| Instalacja | Test świeżego profilu, aktualizacji, odrzucenia uszkodzonej paczki i odzyskania poprzedniej wersji na docelowych systemach. | [Wydawanie](wydawanie.md) |

## Dalsze prace do oceny

- Rozszerzyć porównania o słabsze fizyczne karty zintegrowane oraz różne sterowniki. Zbierać zanonimizowane wyniki poprzez [formularz wydajności](https://github.com/krusejdzik/krs-visuals/issues/new?template=wydajnosc.yml).
- Przy następnym opcjonalnym module wydzielić jego adaptery panelu i podglądu. Porównać aktywny moduł, funkcję wyłączoną i klienta zbudowanego bez jej kodu.
- Przy zmianie wersji Minecrafta ponownie sprawdzić mixiny, dostęp do warstw przedmiotów, wyszukiwarkę receptur i zgodność paczek.

Kolejność zależy od wyników testów i zgłoszeń. Daty oraz zakres kolejnego wydania ustala opiekun projektu.
