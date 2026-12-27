#!/usr/bin/env python3
"""Składa z pliku moda gotowe paczki dla graczy. Tylko biblioteka standardowa.

paczka.py wersja <krs-visuals.jar> <folder>     ZIP z folderem do .minecraft/versions (zwykły launcher)
paczka.py modrinth <krs-visuals.jar> <folder>   paczka .mrpack (Modrinth App, Prism Launcher)
paczka.py mac <krs-visuals.jar> <folder>        KRS-Visuals-Mac.zip z instalatorem dla macOS
paczka.py instalator <krs-visuals.jar> <folder> KRS-Visuals.exe, który sam dodaje wersję do launchera (tylko na Windowsie)

Nie ma w nich plików Minecrafta: grę i Fabric pobiera launcher gracza.
"""
import base64
import hashlib
import json
import pathlib
import plistlib
import re
import struct
import subprocess
import sys
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CACHE = ROOT / 'build' / 'paczka'
DAY = (2026, 1, 1, 0, 0, 0)  # the same file from the same sources


def sources():
    return json.loads((HERE / 'zrodla.json').read_text(encoding='utf8'))


def bundled(s):
    """Mods that may lie in our files; the rest is only linked in the .mrpack."""
    return [m for m in s['mods'] if not m['linkOnly']]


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
    rows = '\n'.join(f'  mods/{m["file"]} – {m["project"]} {m["version"]}, https://modrinth.com/mod/{m["project"]}' for m in bundled(s))
    return f'''KRS Visuals – wersja do zwykłego launchera Minecrafta

INSTALACJA
1. Windows: naciśnij Windows + R, wpisz %appdata%\\.minecraft\\versions i kliknij OK.
   Mac: w Finderze naciśnij Cmd + Shift + G i wpisz ~/Library/Application Support/minecraft/versions.
2. Przeciągnij tam cały folder „{title(s)}”. Nie zmieniaj jego nazwy.
3. Zamknij launcher i otwórz go od nowa. Wejdź w Instalacje > Nowa instalacja.
4. W polu Wersja wybierz „{title(s)}”. W polu Katalog gry wskaż nowy, pusty folder, na przykład „KRS Visuals”:
   światy z nowszej wersji Minecrafta mogłyby się w tej popsuć. Kliknij Utwórz.
5. Wybierz tę pozycję obok przycisku Graj. Pierwsze uruchomienie trwa dłużej, bo launcher pobiera grę.

W grze prawy Shift otwiera menu KRS Visuals.

NOWA WERSJA: podmień ten folder na nowy. Światy i ustawienia zostają, bo są w katalogu gry.
WŁASNE MODY: wrzuć je do folderu mods w tym folderze, nie do .minecraft\\mods.
MODY NA PŁYNNOŚĆ: sodium, lithium, ferritecore i immediatelyfast. Każdy z tych plików możesz usunąć z folderu mods.
JESZCZE PŁYNNIEJ przy wielu mobach i skrzyniach: pobierz z https://modrinth.com/mod/entityculling wersję dla Fabric {s["minecraft"]}
  i wrzuć do folderu mods. Autor nie pozwala dołączać jej do paczki.
PAMIĘĆ: gdy komputer ma co najmniej 12 GB, możesz dać grze 4 GB: Instalacje > KRS Visuals > Więcej opcji > Argumenty JVM, zmień -Xmx2G na -Xmx4G.
CZAT GŁOSOWY: klawisz V. Działa, gdy serwer też ma Simple Voice Chat. Bez niego: usuń plik mods\\voicechat.jar.

W ŚRODKU
  mods/krs-visuals.jar – https://github.com/krusejdzik/krs-visuals (Apache-2.0)
{rows}
Fabric API: licencja Apache-2.0.
Sodium: autorzy CaffeineMC, licencja PolyForm Shield 1.0.0, https://polyformproject.org/licenses/shield/1.0.0
Lithium: autorzy CaffeineMC, licencja LGPL-3.0, kod: https://github.com/CaffeineMC/lithium
FerriteCore: autor malte0811, licencja MIT, kod: https://github.com/malte0811/FerriteCore
ImmediatelyFast: autor RaphiMC, licencja LGPL-3.0, kod: https://github.com/RaphiMC/ImmediatelyFast
Treść licencji: LICENSES-MODS.txt
Simple Voice Chat: autor Max Henkel (henkelmax), wszystkie prawa zastrzeżone; autor pozwala dołączać go do paczek:
  https://modrepo.de/minecraft/voicechat/faq
Plików Minecrafta tu nie ma: grę pobiera launcher z serwerów Mojanga.

TO NIE JEST OFICJALNY PRODUKT MINECRAFT. NIE JEST ZATWIERDZONY PRZEZ MOJANG ANI MICROSOFT ANI Z NIMI POWIĄZANY.
'''


def readme_en(s):
    rows = '\n'.join(f'  mods/{m["file"]} – {m["project"]} {m["version"]}, https://modrinth.com/mod/{m["project"]}' for m in bundled(s))
    return f'''KRS Visuals – a version for the regular Minecraft Launcher

INSTALLATION
1. Windows: press Windows + R, type %appdata%\\.minecraft\\versions and click OK.
   Mac: in Finder press Cmd + Shift + G and type ~/Library/Application Support/minecraft/versions.
2. Drag the whole “{title(s)}” folder there. Do not rename it.
3. Close the launcher and open it again. Go to Installations > New installation.
4. In Version pick “{title(s)}”. In Game directory choose a new, empty folder, for example “KRS Visuals”:
   worlds from a newer Minecraft could break in this version. Click Create.
5. Pick it next to the Play button. The first start takes longer, because the launcher downloads the game.

In the game, Right Shift opens the KRS Visuals menu. The language can be changed there.

NEW VERSION: replace this folder with the new one. Worlds and settings stay, because they are in the game directory.
YOUR OWN MODS: put them in the mods folder inside this folder, not in .minecraft\\mods.
PERFORMANCE MODS: sodium, lithium, ferritecore and immediatelyfast. You can delete any of these files from the mods folder.
EVEN SMOOTHER with many mobs and chests: download the Fabric {s["minecraft"]} version from https://modrinth.com/mod/entityculling
  and put it in the mods folder. Its author does not allow including it here.
MEMORY: with at least 12 GB in your computer you can give the game 4 GB: Installations > KRS Visuals > More options > JVM arguments, change -Xmx2G to -Xmx4G.
VOICE CHAT: the V key. It works when the server has Simple Voice Chat too. To leave it out, delete mods\\voicechat.jar.

INSIDE
  mods/krs-visuals.jar – https://github.com/krusejdzik/krs-visuals (Apache-2.0)
{rows}
Fabric API: Apache-2.0 license.
Sodium: by CaffeineMC, PolyForm Shield 1.0.0 license, https://polyformproject.org/licenses/shield/1.0.0
Lithium: by CaffeineMC, LGPL-3.0 license, source: https://github.com/CaffeineMC/lithium
FerriteCore: by malte0811, MIT license, source: https://github.com/malte0811/FerriteCore
ImmediatelyFast: by RaphiMC, LGPL-3.0 license, source: https://github.com/RaphiMC/ImmediatelyFast
License texts: LICENSES-MODS.txt
Simple Voice Chat: by Max Henkel (henkelmax), all rights reserved; the author allows it in modpacks:
  https://modrepo.de/minecraft/voicechat/faq
No Minecraft files are included: the launcher downloads the game from Mojang.

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
'''


def write(path, files, run=()):
    """run: names of files that are programs, which macOS has to know."""
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as z:
        for name, data in files.items():
            info = zipfile.ZipInfo(name, DAY)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.create_system = 3  # Unix, or macOS ignores the rights
            info.external_attr = (0o100755 if name in run else 0o100644) << 16
            z.writestr(info, data.encode('utf8') if isinstance(data, str) else data)


def version_files(jar, s):
    top = title(s)
    files = {
        f'{top}/{top}.json': json.dumps(version_json(s), ensure_ascii=False, indent=2) + '\n',
        f'{top}/CZYTAJ.txt': '\ufeff' + readme(s).replace('\n', '\r\n'),
        f'{top}/README.txt': '\ufeff' + readme_en(s).replace('\n', '\r\n'),
        f'{top}/LICENSE.txt': (ROOT / 'LICENSE').read_text(encoding='utf8'),
        f'{top}/LICENSES-MODS.txt': (HERE / 'licencje-modow.txt').read_text(encoding='utf8'),
        f'{top}/mods/krs-visuals.jar': pathlib.Path(jar).read_bytes(),
    }
    for mod in bundled(s):
        files[f'{top}/mods/{mod["file"]}'] = fetched(mod)
    return files


def modrinth_files(jar, s, version):
    """Other mods are only links: the launcher takes them from Modrinth."""
    index = {
        'formatVersion': 1,
        'game': 'minecraft',
        'versionId': version,
        'name': 'KRS Visuals',
        'summary': 'Kosmetyczny mod: skrzydła, pojazdy, żywe niebo, efekty walki i taniec w rytm muzyki.',
        'files': [{
            'path': f'mods/{m["name"]}',
            'hashes': {'sha1': m['sha1'], 'sha512': m['sha512']},
            'env': {'client': 'required', 'server': 'unsupported'},
            'downloads': [m['url']],
            'fileSize': m['size'],
        } for m in s['mods']],
        'dependencies': {'minecraft': s['minecraft'], 'fabric-loader': s['loader']},
    }
    return {
        'modrinth.index.json': json.dumps(index, ensure_ascii=False, indent=2) + '\n',
        f'overrides/mods/krs-visuals-{version}.jar': pathlib.Path(jar).read_bytes(),
        'overrides/icon.png': (ROOT / 'src/main/resources/assets/krsvisuals/icon.png').read_bytes(),
    }


def icns():
    """The icon as macOS wants it: a few letters, the size and the same PNG."""
    from_png = (HERE / 'instalator' / 'ikona.png').read_bytes()
    side = struct.unpack('>I', from_png[16:20])[0]
    kind = {128: b'ic07', 256: b'ic08', 512: b'ic09'}[side]
    return b'icns' + struct.pack('>I', 16 + len(from_png)) + kind + struct.pack('>I', 8 + len(from_png)) + from_png


def mac_files(jar, s, version):
    """An application made of two scripts, run by macOS itself; see mac/. Nothing in it has to be compiled."""
    app = 'KRS Visuals.app/Contents'
    number = re.match(r'\d+\.\d+\.\d+', version)[0]
    icon = base64.b64encode((HERE / 'instalator' / 'ikona.png').read_bytes()).decode()
    meta = {'wersja': title(s), 'mod': version, 'dane': s['dataVersion'], 'ikona': f'data:image/png;base64,{icon}'}
    files = {
        f'{app}/Info.plist': plistlib.dumps({
            'CFBundleName': 'KRS Visuals', 'CFBundleDisplayName': 'KRS Visuals', 'CFBundleIdentifier': 'pl.krusejd.krsvisuals.instalator', 'CFBundleExecutable': 'uruchom',
            'CFBundleIconFile': 'ikona', 'CFBundlePackageType': 'APPL', 'CFBundleShortVersionString': number, 'CFBundleVersion': number, 'LSMinimumSystemVersion': '11.0',
            'NSHighResolutionCapable': True}),
        f'{app}/MacOS/uruchom': (HERE / 'mac' / 'uruchom.sh').read_bytes(),
        f'{app}/Resources/instalator.js': (HERE / 'mac' / 'instalator.js').read_bytes(),
        f'{app}/Resources/ikona.icns': icns(),
        f'{app}/Resources/wersja.json': json.dumps(meta, ensure_ascii=False),
        'CZYTAJ - README.txt': (HERE / 'mac' / 'CZYTAJ.txt').read_bytes(),
    }
    for name, data in version_files(jar, s).items():
        files[f'{app}/Resources/wersja/{name}'] = data
    return files


def installer(jar, s, version, out):
    """The same folder inside a program with one window; see instalator/."""
    CACHE.mkdir(parents=True, exist_ok=True)
    pack, meta, info = CACHE / 'instalator.zip', CACHE / 'wersja.txt', CACHE / 'Info.cs'
    write(pack, version_files(jar, s))
    meta.write_text(f'wersja={title(s)}\nmod={version}\ndane={s["dataVersion"]}\n', encoding='utf8')
    number = re.match(r'\d+\.\d+\.\d+', version)[0]
    info.write_text('using System.Reflection;\n'
                    '[assembly: AssemblyTitle("KRS Visuals - instalator")]\n[assembly: AssemblyProduct("KRS Visuals")]\n'
                    '[assembly: AssemblyCompany("krusejd")]\n[assembly: AssemblyCopyright("Apache-2.0")]\n'
                    f'[assembly: AssemblyVersion("{number}.0")]\n[assembly: AssemblyInformationalVersion("{version}")]\n', encoding='utf8')
    subprocess.run(['powershell', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', str(HERE / 'instalator' / 'zbuduj.ps1'),
                    '-Zip', str(pack), '-Meta', str(meta), '-Info', str(info), '-Out', str(out.resolve())], check=True)


def mod_version(jar):
    with zipfile.ZipFile(jar) as z:
        return json.loads(z.read('fabric.mod.json'))['version']


def main(args):
    if len(args) != 3 or args[0] not in ('wersja', 'modrinth', 'instalator', 'mac'):
        sys.exit(__doc__)
    jar, out, s = args[1], pathlib.Path(args[2]), sources()
    out.mkdir(parents=True, exist_ok=True)
    version = mod_version(jar)
    if args[0] == 'instalator':
        f = out / 'KRS-Visuals.exe'
        installer(jar, s, version, f)
        print(f, f.stat().st_size)
        return
    if args[0] == 'mac':
        f = out / 'KRS-Visuals-Mac.zip'
        write(f, mac_files(jar, s, version), run=('KRS Visuals.app/Contents/MacOS/uruchom',))
        print(f, f.stat().st_size)
        return
    if args[0] == 'wersja':
        f, files = out / f'KRS-Visuals-{version}-wersja.zip', version_files(jar, s)
    else:
        f, files = out / f'KRS-Visuals-{version}.mrpack', modrinth_files(jar, s, version)
    write(f, files)
    print(f, f.stat().st_size)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    main(sys.argv[1:])
