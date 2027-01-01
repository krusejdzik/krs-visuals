# Moduły KRS Visuals

[Przewodnik gracza](przewodnik.md) · [Mapa klas i zasobów](kod.md) · [Instrukcja zmiany modułu](../.agents/skills/krs-modul/SKILL.md) · [Testy](../CONTRIBUTING.md)

Gracz wybiera funkcje w panelu. Programista utrzymuje je w **pakietach funkcjonalnych**. Sekcja określa właściciela ustawień i kodu, a kategoria menu odpowiada temu, gdzie gracz szuka funkcji. Przykładowo licznik totemów należy do sekcji walki, ale jako element HUD jest dostępny w kategorii Ekran.

## Jak odczytać zależności

```mermaid
flowchart TD
    Fabric["Fabric • KrsVisuals"] --> Root["ClientModules"]
    Root --> Catalog["ModuleCatalog • kontrola deklaracji"]
    Catalog --> Manager["ModuleManager • cykl życia i rysowanie"]
    Root --> Setup["Bridges • stałe powiązania"]
    Setup --> Stats["MetricsBridge • pomiar na życzenie"]
    Stats --> Metrics["MetricsPack • tylko bieżąca sesja"]
    Water["Żywa woda"] --> Weather["WorldBridge"]
    Weather --> World["Świat"]
    World --> MusicPort["MusicBridge"]
    Effects["Efekty"] --> MusicPort
    MusicPort --> Music["Muzyka"]
    Effects --> ScreenPort["ScreenBridge"]
    ScreenPort --> Screen["Ekran"]
    Water --> Palette["StyleBridge"]
    Music --> Palette
    Palette --> Style["Motyw"]
    Scene["Renderer"] --> WaterPort["WaterBridge"]
    WaterPort --> Water
    WaterPort --> Classic["Classic • woda gry"]
```

Strzałki pokazują wybrane wywołania. `Bridges` wiąże interfejsy ze znanymi implementacjami w kodzie. `WaterBridge` otrzymuje jednego dostawcę na etapie budowy. Żaden plik ustawień nie wskazuje klasy, ścieżki JAR ani adresu pobierania modułu.

## Katalog pełnego wariantu

W [ClientModules](../src/main/java/pl/krs/visuals/assembly/ClientModules.java) znajduje się punkt rejestracji. Każdy pakiet deklaruje identyfikator, wersję API, sekcje, klasy i fabryki. Poniższe nazwy to stabilne klucze pliku ustawień. [Test katalogu](../src/test/java/pl/krs/visuals/project/CatalogDocsTest.java) porównuje listę ze skompilowanymi deklaracjami.

<!-- krs-catalog -->
| Pakiet | Sekcja | Klucze funkcji |
| --- | --- | --- |
| `style` | `preferences` | `Theme` |
| `effects` | `appearance` | `ConeHat`, `Wings`, `Halo`, `Aura`, `Cape`, `CustomSkin`, `SharedEffects`, `Companion` |
| `effects` | `motion` | `JumpCircles`, `Trails`, `Emotes`, `OwnBody`, `Footprints`, `Ride` |
| `effects` | `combat` | `TargetMarker`, `HitEffect`, `HitColor`, `Crystals`, `Totems`, `TotemCount`, `ClearView`, `Shields`, `ShieldColour`, `DefeatEffect`, `Fatality`, `SwordTrail` |
| `effects` | `equipment` | `SwingAnimation`, `EnchantGlint`, `ViewModel`, `HeldArm` |
| `effects` | `cinema` | `LiveEdit` |
| `world` | `terrain` | `GlowMotes`, `BlockOutline`, `PlaceAnimation`, `LivingGrass` |
| `world` | `weather` | `LivingSky`, `Rain`, `Snow`, `Fog`, `Ambience` |
| `world` | `lighting` | `LivingLight`, `GreyWorld`, `Fullbright` |
| `screen` | `controls` | `Crosshair`, `Zoom`, `SlotLock`, `Keystrokes` |
| `screen` | `hud` | `Hotbar`, `InfoPanel`, `Compass`, `ChatPlace`, `ArmorStatus`, `PotionTimers` |
| `screen` | `interface` | `GameMenu`, `Windows`, `LowFire`, `MotionBlur` |
| `screen` | `privacy` | `ServerPacks`, `LiveMode` |
| `music` | `player` | `MusicPanel` |
| `music` | `lyrics` | `SongText` |
| `music` | `rhythm` | `MusicPulse` |
| `water` | `surface` | `LivingWater` |
<!-- /krs-catalog -->

## Reguły współpracy

| Właściciel | Odpowiedzialność | Granica |
| --- | --- | --- |
| [StylePack](../src/main/java/pl/krs/visuals/style/StylePack.java) | Wspólna paleta, ustawienia lokalne i budżet klatki | `StyleBridge` udostępnia modułom odczyt kolorów i jakości. Osobny interfejs `StyleBridge.Client` zbiera pomiar czasu klatek i obsługuje preferencje aktualizacji w kodzie klienta. |
| [EffectsPack](../src/main/java/pl/krs/visuals/effect/EffectsPack.java) | Postać, ruch, walka, przedmioty i kamera | `EffectsBridge` udostępnia stan kamery, renderowanie edycji i kontrolę prywatności. |
| [WorldPack](../src/main/java/pl/krs/visuals/world/WorldPack.java) | Teren, opady, niebo, światło i cienie | `WorldBridge` udostępnia kierunek światła, pogodę i parametry nieba. Uruchamia też Żywe światło. W jakości pełnej renderer oblicza cienie z kształtu pobliskich bloków i pozy widocznych zwierząt. |
| [ScreenPack](../src/main/java/pl/krs/visuals/screen/ScreenPack.java) | HUD, celownik, blokada slotów, układ ekranu, prywatność | `ScreenBridge` obsługuje m.in. zdarzenie trafienia i reset rozmycia po cięciu kamery. |
| [MusicPack](../src/main/java/pl/krs/visuals/music/MusicPack.java) | Odtwarzacz, napisy i rytm | `MusicBridge` udostępnia sygnały i bieżący fragment już dostępnych napisów. Sam odczyt nie rozpoczyna wyszukiwania. |
| [WaterPack](../src/water/java/pl/krs/visuals/water/WaterPack.java) | Powierzchnia, fale, wodospady, kolor biomu, odbicia i obraz pod wodą | `WaterBridge` otrzymuje zdarzenia świata i kontroluje przejście pod wodę. Wariant [Classic](../src/classic/java/pl/krs/visuals/water/WaterPack.java) zachowuje działanie gry. |

### Usługa statystyk

[MetricsPack](../src/main/java/pl/krs/visuals/metrics/MetricsPack.java) pozostaje poza katalogiem 64 funkcji. Ekran otwierają **Ustawienia** lub przycisk w **Motywie**. Nie można go uruchomić przez skrót do efektu, import zestawu ani historię zmian. Interfejs [MetricsBridge](../src/main/java/pl/krs/visuals/bridge/MetricsBridge.java) udostępnia tylko otwarcie informacji, przekazanie czasu klatki, zmianę świata i wyłączenie. Moduły nie mają przez niego dostępu do zgody, wyników ani wysyłki.

| Część | Odpowiedzialność |
| --- | --- |
| `MetricsScreen`, `PrivacyText`, `SharingNotice` | Polityka offline w obu językach, wybór lokalny, podgląd i osobna decyzja o wysłaniu |
| `MetricsSession`, `FrameWindow` | Stan bieżącej sesji, rozgrzewka, przedziały i czyszczenie bez zapisu profilu |
| `Sample`, `MetricsUpload` | Zamknięty format i najwyżej jedna próba HTTPS za zgodą |
| [API statystyk](../api/README.md#statystyki-wydajności) | Walidacja, niezależne liczniki, okres przechowywania i prywatny eksport |

Wariant Classic zgłasza nieaktywną wodę przez `WaterBridge.enabled()`. W obu wariantach domyślnie nie ma pomiaru statystycznego ani zgody. [Polityka prywatności](../PRIVACY.md) opisuje ograniczenia pracy lokalnej.

[ModuleBoundaryTest](../src/test/java/pl/krs/visuals/project/ModuleBoundaryTest.java) uruchamia `jdeps` na skompilowanych klasach. Zakazuje bezpośredniego użycia innego modułu funkcjonalnego oraz odwołań z warstwy wspólnej do tych implementacji. Powiązania w `bridge/Bridges` i `assembly` ograniczają się do klas pakietów. Adaptery gry w `mixin`, podglądy w `preview`, interfejs w `gui` i narzędzia `dev` nadal mogą znać konkretne funkcje. Nie umieszczaj w nich logiki współpracy modułów. Kontrola statyczna nie dowodzi zachowania w czasie działania. Sprawdź również grę.

## Dwa warianty

| Polecenie | Wynik | Zachowanie |
| --- | --- | --- |
| `./gradlew build` | `build/libs/krs-visuals-X.Y.Z.jar` | Pełny katalog. Standardowy kanał aktualizacji zależy od ustawień gracza. |
| `./gradlew build -PkrsWater=false` | `build/classic/libs/krs-visuals-classic-X.Y.Z.jar` | Brak implementacji, shaderów i trzech mixinów wody. Brak podmiany na pełne wydanie przez aktualizator. |

Wybierz **jeden JAR** na profil. Oba mają ten sam identyfikator Fabric. Wyłączenie efektu w grze wystarczy do przywrócenia zwykłej wody. Classic służy do sprawdzania kompilacji bez tego modułu. Przy powrocie do pełnej wersji zapisane lokalnie ustawienia pominiętych funkcji wracają. Takie ustawienia nie trafiają do udostępnianych zestawów.

Na dziś opcjonalna przy budowaniu jest Żywa woda. Inne pakiety mają granice w kodzie wspólnego klienta. Aby kolejny stał się opcjonalny, wyodrębnij jego źródła, adaptery, testy i zasoby. Wpisz jego punkt wejścia w `ModuleBoundaryTest.PROVIDERS`. Dodaj dostawcę o neutralnym zachowaniu i sprawdź start z nim, brak dostępu do danych modułu, powrót ustawień, dystrybucję oraz aktualizacje. Nie dodawaj mechanizmu pobierania wtyczek. Warunki dystrybucji odrębnie regulują [EULA gry](https://www.minecraft.net/en-us/eula) i [zasady korzystania](https://www.minecraft.net/en-us/usage-guidelines).

## Dodawanie i utrzymanie funkcji

1. Wybierz sekcję albo zdefiniuj pakiet przez [ModulePack](../src/main/java/pl/krs/visuals/module/ModulePack.java). Każdy pakiet wymaga osobnej przestrzeni nazw i jawnej deklaracji w `ModuleBoundaryTest.PROVIDERS`. Użyj krótkiego identyfikatora oraz wpisu w rodzaju `entry(430, LivingWater.class, LivingWater::new)`. Nowa funkcja potrzebuje własnej wolnej pozycji. Kolejność jest globalna, aby np. mgła nadal zakrywała kałuże.
2. [ModuleCatalog](../src/main/java/pl/krs/visuals/module/ModuleCatalog.java) sprawdza duplikaty kluczy, sekcji, pakietów, pozycji i wersję kontraktu przed rejestracją. Zmiana klucza wymaga migracji i testów istniejących profili. Numer API pakietów jest niezależny od numeru wydania moda.
3. Zdefiniuj mały interfejs w [bridge](../src/main/java/pl/krs/visuals/bridge), jeżeli trzeba wymienić dane. Opisz zachowanie bez świata, po wyłączeniu i bez dostawcy. Nie przechowuj obiektów świata po jego opuszczeniu. Rozróżnij zmianę wymiaru, przeładowanie zasobów i rozłączenie z serwerem.
4. Uzupełnij polskie i angielskie teksty, układy menu, podgląd, przewodniki oraz testy. Przy zmianie katalogu uruchom `./gradlew test --tests '*CatalogDocsTest'`. W razie różnic wstaw sprawdzoną tabelę z `build/reports/krs/catalog.md` między komentarze `krs-catalog` w tym pliku. Zaktualizuj oba README.
5. Uruchom oba warianty i [kontrole z instrukcji projektu](../AGENTS.md). `verifyJar` sprawdza pliki w zbudowanym artefakcie. Przy zmianie renderowania porównaj ten sam świat, rozdzielczość i zasięg z [metodą pomiarów](wydajnosc.md).
