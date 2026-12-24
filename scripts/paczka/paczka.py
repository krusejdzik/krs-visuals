#!/usr/bin/env python3
"""Składa z pliku moda gotowe paczki dla graczy. Tylko biblioteka standardowa.

paczka.py wersja <krs-visuals.jar> <folder>   ZIP z folderem do .minecraft/versions (zwykły launcher)

Nie ma w nich plików Minecrafta: grę i Fabric pobiera launcher gracza.
"""
import hashlib
import json
import pathlib
import sys
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CACHE = ROOT / 'build' / 'paczka'
DAY = (2026, 1, 1, 0, 0, 0)  # the same file from the same sources


def sources():
    return json.loads((HERE / 'zrodla.json').read_text(encoding='utf8'))


def title(s):
    return f'KRS Visuals {s["minecraft"]}'


def fetched(mod):
    """A pinned mod; a file with another checksum is never used."""
    CACHE.mkdir(parents=True, exist_ok=True)
    f = CACHE / mod['name']
    if not f.exists():
        with urllib.request.urlopen(mod['url'], timeout=120) as r:
            f.write_bytes(r.read())
    data = f.read_bytes()
    if hashlib.sha512(data).hexdigest() != mod['sha512']:
        f.unlink()
        raise SystemExit(f'BŁĄD: zła suma pliku {mod["name"]}')
    return data


def version_json(s):
    """What the launcher reads: Minecraft with Fabric and the mods from this folder only."""
    # the player's own .minecraft/mods is left out: it may hold mods for another version of the game
    mods = '-Dfabric.modsFolder=${library_directory}/../versions/${version_name}/mods'
    return {
        'id': title(s),
        'inheritsFrom': s['minecraft'],
        'type': 'release',
        'time': '2026-12-24T00:00:00+00:00',
        'releaseTime': '2026-12-24T00:00:00+00:00',
        'mainClass': s['mainClass'],
        'arguments': {'game': s['arguments']['game'], 'jvm': s['arguments']['jvm'] + [mods]},
        'libraries': [{
            'name': lib['name'],
            'downloads': {'artifact': {'path': lib['path'], 'url': lib['url'] + lib['path'], 'sha1': lib['sha1'], 'size': lib['size']}},
        } for lib in s['libraries']],
    }


def readme(s):
    rows = '\n'.join(f'  mods/{m["file"]} – {m["project"]} {m["version"]}, https://modrinth.com/mod/{m["project"]}' for m in s['mods'])
    return f'''KRS Visuals – wersja do zwykłego launchera Minecrafta

INSTALACJA
1. Naciśnij Windows + R, wpisz %appdata%\\.minecraft\\versions i kliknij OK.
2. Przeciągnij tam cały folder „{title(s)}”. Nie zmieniaj jego nazwy.
3. Zamknij launcher i otwórz go od nowa. Wejdź w Instalacje > Nowa instalacja.
4. W polu Wersja wybierz „{title(s)}” i kliknij Utwórz.
5. Wybierz tę pozycję obok przycisku Graj. Pierwsze uruchomienie trwa dłużej, bo launcher pobiera grę.

W grze prawy Shift otwiera menu KRS Visuals.

NOWA WERSJA: podmień ten folder na nowy. Ustawienia zostają, bo są w .minecraft\\config.
WŁASNE MODY: wrzuć je do folderu mods w tym folderze, nie do .minecraft\\mods.
BEZ SODIUM: usuń plik mods\\sodium.jar.

W ŚRODKU
  mods/krs-visuals.jar – https://github.com/krusejdzik/krs-visuals (Apache-2.0)
{rows}
Fabric API: licencja Apache-2.0.
Sodium: autorzy CaffeineMC, licencja PolyForm Shield 1.0.0, https://polyformproject.org/licenses/shield/1.0.0
Plików Minecrafta tu nie ma: grę pobiera launcher z serwerów Mojanga.

TO NIE JEST OFICJALNY PRODUKT MINECRAFT. NIE JEST ZATWIERDZONY PRZEZ MOJANG ANI MICROSOFT ANI Z NIMI POWIĄZANY.
'''


def write(path, files):
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as z:
        for name, data in files.items():
            info = zipfile.ZipInfo(name, DAY)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, data.encode('utf8') if isinstance(data, str) else data)


def version_files(jar, s):
    top = title(s)
    files = {
        f'{top}/{top}.json': json.dumps(version_json(s), ensure_ascii=False, indent=2) + '\n',
        f'{top}/CZYTAJ.txt': '\ufeff' + readme(s).replace('\n', '\r\n'),
        f'{top}/LICENSE.txt': (ROOT / 'LICENSE').read_text(encoding='utf8'),
        f'{top}/mods/krs-visuals.jar': pathlib.Path(jar).read_bytes(),
    }
    for mod in s['mods']:
        files[f'{top}/mods/{mod["file"]}'] = fetched(mod)
    return files


def mod_version(jar):
    with zipfile.ZipFile(jar) as z:
        return json.loads(z.read('fabric.mod.json'))['version']


def main(args):
    if len(args) != 3 or args[0] != 'wersja':
        sys.exit(__doc__)
    jar, out = args[1], pathlib.Path(args[2])
    out.mkdir(parents=True, exist_ok=True)
    f = out / f'KRS-Visuals-{mod_version(jar)}-wersja.zip'
    write(f, version_files(jar, sources()))
    print(f, f.stat().st_size)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    main(sys.argv[1:])
