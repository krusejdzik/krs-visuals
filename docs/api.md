# API wersji dla strony

Po każdym wydaniu i każdym nightly GitHub Actions publikuje na GitHub Pages trzy pliki JSON. Nie potrzeba klucza, można je czytać z przeglądarki (CORS jest otwarty), nie mają limitu zapytań API GitHuba.

| Adres | Co zawiera |
|---|---|
| `https://krusejdzik.github.io/krs-visuals/api/latest.json` | najnowsze wydanie |
| `https://krusejdzik.github.io/krs-visuals/api/versions.json` | wszystkie wydania, od najnowszego |
| `https://krusejdzik.github.io/krs-visuals/api/nightly.json` | wersja testowa |

```json
{
  "schema": 1,
  "released": true,
  "requires": { "minecraft": "1.21.11", "loader": "fabric", "loaderVersion": "0.17.3", "java": 21 },
  "release": {
    "version": "1.0.0",
    "tag": "v1.0.0",
    "date": "2026-12-24T12:00:00Z",
    "page": "https://github.com/krusejdzik/krs-visuals/releases/tag/v1.0.0",
    "file": "krs-visuals-1.0.0.jar",
    "download": "https://github.com/krusejdzik/krs-visuals/releases/download/v1.0.0/krs-visuals-1.0.0.jar",
    "size": 5000000,
    "sha256": "…",
    "packs": {
      "installer": "https://github.com/krusejdzik/krs-visuals/releases/download/v1.0.0/KRS-Visuals.exe",
      "mac": "https://github.com/krusejdzik/krs-visuals/releases/download/v1.0.0/KRS-Visuals-Mac.zip",
      "modrinth": "https://github.com/krusejdzik/krs-visuals/releases/download/v1.0.0/KRS-Visuals-1.0.0.mrpack",
      "folder": "https://github.com/krusejdzik/krs-visuals/releases/download/v1.0.0/KRS-Visuals-1.0.0-wersja.zip"
    },
    "notes": "opis zmian w Markdownie"
  }
}
```

- Przed pierwszym wydaniem `released` to `false`, a `release` to `null`.
- `sha256` może być `null`, tak samo każdy adres w `packs` (instalator, instalator dla Maca, Modrinth, folder do `versions`).
- Dopóki zmiany tylko dodają pola, `schema` zostaje `1`.
- GitHub trzyma kopię plików do 10 minut, więc nowa wersja może pojawić się z takim opóźnieniem.
- `notes` to tekst: przed wstawieniem do strony przepuść go przez bezpieczny renderer Markdownu, nie przez `innerHTML`.

## Przycisk pobierania

```html
<a id="pobierz" href="https://github.com/krusejdzik/krs-visuals/releases">Pobierz KRS Visuals</a>
<script type="module">
  const a = document.getElementById('pobierz');
  try {
    const r = await fetch('https://krusejdzik.github.io/krs-visuals/api/latest.json');
    const { release } = await r.json();
    if (release) {
      a.href = release.packs?.installer ?? release.download;
      a.textContent = `Pobierz ${release.version}`;
    } else {
      a.textContent = 'Już niebawem';
    }
  } catch {
    // bez odpowiedzi zostaje odnośnik do listy wydań
  }
</script>
```
