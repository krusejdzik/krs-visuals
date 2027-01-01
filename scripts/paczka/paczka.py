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
import tempfile
import urllib.parse
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
CACHE = ROOT / 'build' / 'paczka'
DAY = (2026, 1, 1, 0, 0, 0)  # the same file from the same sources


# file in the pack, project on Modrinth, may the player leave it out, only a link in the .mrpack (the author forbids putting the file elsewhere)
MODS = (('fabric-api.jar', 'fabric-api', False, False), ('sodium.jar', 'sodium', True, False), ('lithium.jar', 'lithium', True, False),
        ('ferritecore.jar', 'ferrite-core', True, False), ('immediatelyfast.jar', 'immediatelyfast', True, False),
        ('entityculling.jar', 'entityculling', True, True), ('voicechat.jar', 'simple-voice-chat', True, False))


def maven(name):
    """Accept only the plain group, artifact and version coordinates used by the launcher."""
    parts = name.split(':')
    if len(parts) != 3 or not all(re.fullmatch(r'[A-Za-z0-9_][A-Za-z0-9_+.-]*', part) for part in parts):
        raise ValueError('Nieprawidłowa nazwa biblioteki')
    group, artifact, version = parts
    path = f'{group.replace(".", "/")}/{artifact}/{version}/{artifact}-{version}.jar'
    if not safe_path(path):
        raise ValueError('Nieprawidłowa ścieżka biblioteki')
    return path


def read_manifest():
    path = HERE / 'zrodla.json'
    if path.is_symlink() or path.stat().st_size > 1 << 20:
        raise ValueError('Nieprawidłowa lista źródeł')
    return json.loads(path.read_text(encoding='utf8'))


def sources():
    return validate_sources(read_manifest())


def validate_sources(s):
    if not re.fullmatch(r'[0-9]+[.][0-9]+[.][0-9]+', s['loader']) or type(s['dataVersion']) is not int or not 0 < s['dataVersion'] < 2**31:
        raise ValueError('Nieprawidłowy numer Fabric lub wersji danych')
    declared = [(m['file'], m['project'], m['optional'], m['linkOnly']) for m in s['mods']]
    if len(declared) != len(MODS) or set(declared) != set(MODS):
        raise ValueError('Lista modów lub zasady ich dystrybucji nie zgadzają się z projektem')
    for _, _, optional, link in declared:
        if type(optional) is not bool or type(link) is not bool:
            raise ValueError('Nieprawidłowe flagi paczki')
    if not re.fullmatch(r'[0-9]{1,4}(?:[.][0-9]{1,4}){1,3}', s['minecraft']):
        raise ValueError('Nieprawidłowa wersja gry')
    if s['mainClass'] != 'net.fabricmc.loader.impl.launch.knot.KnotClient' or s['arguments']['game']:
        raise ValueError('Nieznany sposób uruchomienia gry')
    valid = {'-XX:+UnlockDiagnosticVMOptions', '-XX:-UseBASE64Intrinsics', '-DFabricMcEmu= net.minecraft.client.main.Main '}
    if any(a not in valid for a in s['arguments']['jvm']):
        raise ValueError('Nieznany argument JVM')
    for m in s['mods']:
        validate_mod(m)
    for k in ('name', 'file'):
        names = [m[k].casefold() for m in s['mods']]
        if len(set(names)) != len(names) or 'krs-visuals.jar' in names:
            raise ValueError('Powtórzona nazwa moda')
    names = {lib['name'] for lib in s['libraries']}
    if (len(names) != len(s['libraries']) or not 1 <= len(names) <= 64
            or 'net.fabricmc:fabric-loader:' + s['loader'] not in names
            or 'net.fabricmc:intermediary:' + s['minecraft'] not in names):
        raise ValueError('Niekompletna lub niezgodna lista bibliotek Fabric')
    for lib in s['libraries']:
        if (lib['url'] != 'https://maven.fabricmc.net/' or maven(lib['name']) != lib['path']
                or not re.fullmatch(r'[A-Za-z0-9_./+-]+[.]jar', lib['path'])
                or not re.fullmatch('[a-f0-9]{40}', lib['sha1']) or type(lib['size']) is not int or not 0 < lib['size'] <= 64 << 20):
            raise ValueError('Nieprawidłowa biblioteka Fabric')
    return s


def safe_path(name):
    if re.search(r'[\\:*?"<>|\x00-\x1f]', name):
        return False
    for part in name.split('/'):
        if not part or part.endswith((' ', '.')) or re.fullmatch(r'(?i:con|prn|aux|nul|com[1-9]|lpt[1-9])', part.split('.')[0]):
            return False
    return True


def validate_mod(mod):
    for k in ('name', 'file'):
        if not safe_path(mod[k]) or not re.fullmatch(r'[a-zA-Z0-9_][a-zA-Z0-9._+ -]*[.]jar', mod[k]):
            raise ValueError('Nieprawidłowa nazwa moda')
    cdn = re.fullmatch(r'https://cdn[.]modrinth[.]com/data/[A-Za-z0-9]+/versions/[A-Za-z0-9]+/([^/?#]+)', mod['url'])
    if (not cdn or urllib.parse.unquote(cdn[1]) != mod['name'] or type(mod['size']) is not int or not 0 < mod['size'] <= 64 << 20
            or not re.fullmatch('[a-f0-9]{128}', mod['sha512']) or not re.fullmatch('[a-f0-9]{40}', mod['sha1'])):
        raise ValueError('Nieprawidłowe źródło moda')


class ModrinthOnly(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not newurl.startswith('https://cdn.modrinth.com/'):
            raise ValueError('Przekierowanie poza Modrinth')
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def bundled(s):
    """Mods that may lie in our files; the rest is only linked in the .mrpack."""
    return [m for m in s['mods'] if not m['linkOnly']]


def title(s):
    return f'KRS Visuals {s["minecraft"]}'


def fetched(mod):
    """A pinned mod; a file with another checksum is never used."""
    validate_mod(mod)
    CACHE.mkdir(parents=True, exist_ok=True)
    f = CACHE / mod['name']
    if f.is_symlink():
        raise ValueError('Dowiązanie w pamięci podręcznej paczki')
    cached = f.is_file()
    source = f.open('rb') if cached else urllib.request.build_opener(ModrinthOnly()).open(mod['url'], timeout=120)
    with source as r:
        data = r.read(mod['size'] + 1)
    if (len(data) != mod['size'] or hashlib.sha512(data).hexdigest() != mod['sha512']
            or hashlib.sha1(data).hexdigest() != mod['sha1']):
        if cached:
            f.unlink()
        raise SystemExit(f'BŁĄD: zła suma lub rozmiar pliku {mod["name"]}')
    if not cached:
        with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
            fresh = pathlib.Path(tmp) / 'mod'
            fresh.write_bytes(data)
            fresh.replace(f)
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
        'arguments': {'game': s['arguments']['game'], 'jvm': s['arguments']['jvm'] + [mods, '-Dkrs.pack=true']},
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
Wybierz Ustawienia → Motyw → Jakość efektów. „Automatyczna” reaguje na dłuższe spadki FPS.
„Lekka” oszczędza pracę przy efektach. „Pełna” zachowuje wszystkie szczegóły.

NOWA WERSJA: podmień ten folder na nowy. Światy i ustawienia zostają, bo są w katalogu gry.
WŁASNE MODY: wrzuć je do folderu mods w tym folderze, nie do .minecraft\\mods.
MODY NA PŁYNNOŚĆ: sodium, lithium, ferritecore i immediatelyfast. Każdy z tych plików możesz usunąć z folderu mods.
JESZCZE PŁYNNIEJ przy wielu mobach i skrzyniach: pobierz z https://modrinth.com/mod/entityculling wersję dla Fabric {s["minecraft"]}
  i wrzuć do folderu mods. Autor nie pozwala dołączać jej do paczki.
PAMIĘĆ: gdy komputer ma co najmniej 12 GB, możesz dać grze 4 GB: Instalacje > KRS Visuals > Więcej opcji > Argumenty JVM, zmień -Xmx2G na -Xmx4G.
Na nowym profilu rozmowy w świecie jednoosobowym i LAN są domyślnie wyłączone.
Aby je włączyć, zamknij grę i ustaw run_local_server=true w config/voicechat/voicechat-client.properties.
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
Open Settings → Theme → Performance. Automatic responds to sustained FPS drops.
Choose Light to reduce the cost of effects or Full to keep all details.

NEW VERSION: replace this folder with the new one. Worlds and settings stay, because they are in the game directory.
YOUR OWN MODS: put them in the mods folder inside this folder, not in .minecraft\\mods.
PERFORMANCE MODS: sodium, lithium, ferritecore and immediatelyfast. You can delete any of these files from the mods folder.
EVEN SMOOTHER with many mobs and chests: download the Fabric {s["minecraft"]} version from https://modrinth.com/mod/entityculling
  and put it in the mods folder. Its author does not allow including it here.
MEMORY: with at least 12 GB in your computer you can give the game 4 GB: Installations > KRS Visuals > More options > JVM arguments, change -Xmx2G to -Xmx4G.
A fresh profile starts with local voice chat off in single-player and LAN worlds.
To enable it, close the game and set run_local_server=true in config/voicechat/voicechat-client.properties.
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
    if not all(safe_path(name) for name in files) or len({n.casefold() for n in files}) != len(files):
        raise ValueError('Nieprawidłowa lub powtórzona ścieżka w paczce')
    with tempfile.TemporaryDirectory(dir=pathlib.Path(path).parent) as tmp:
        fresh = pathlib.Path(tmp) / 'pack'
        write_archive(fresh, files, run)
        fresh.replace(path)


def write_archive(path, files, run):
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
        'overrides/config/krsvisuals-pack': 'KRS Visuals\n',
        'overrides/icon.png': (ROOT / 'src/main/resources/assets/krsvisuals/icon.png').read_bytes(),
    }


def icns():
    """The icon as macOS wants it: a few letters, the size and the same PNG."""
    from_png = (HERE / 'instalator' / 'ikona.png').read_bytes()
    side = struct.unpack('>I', from_png[16:20])[0]
    kind = {128: b'ic07', 256: b'ic08', 512: b'ic09'}[side]
    return b'icns' + struct.pack('>I', 16 + len(from_png)) + kind + struct.pack('>I', 8 + len(from_png)) + from_png


def checksum(data):
    return base64.b64encode(hashlib.sha256(data).digest()).decode('ascii')


def mac_files(jar, s, version):
    """An application made of two scripts, run by macOS itself; see mac/. Nothing in it has to be compiled."""
    app = 'KRS Visuals.app/Contents'
    number = re.match(r'\d+\.\d+\.\d+', version)[0]
    icon = base64.b64encode((HERE / 'instalator' / 'ikona.png').read_bytes()).decode()
    meta = {'wersja': title(s), 'mod': version, 'dane': s['dataVersion'], 'ikona': f'data:image/png;base64,{icon}'}
    payload = version_files(jar, s)
    names = {path.split('/', 1)[1]: (value.encode('utf8') if isinstance(value, str) else value)
             for path, value in payload.items()}
    meta['sha256'] = {name: checksum(value) for name, value in names.items()}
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
    for name, data in payload.items():
        files[f'{app}/Resources/wersja/{name}'] = data
    return files


def installer_inputs(jar, s, version, folder):
    pack, meta, info = folder / 'instalator.zip', folder / 'wersja.txt', folder / 'Info.cs'
    write(pack, version_files(jar, s))
    meta.write_text(f'wersja={title(s)}\nmod={version}\ndane={s["dataVersion"]}\nsha256={checksum(pack.read_bytes())}\n', encoding='utf8')
    number = re.match(r'\d+\.\d+\.\d+', version)[0]
    info.write_text('using System.Reflection;\n'
                    '[assembly: AssemblyTitle("KRS Visuals - instalator")]\n[assembly: AssemblyProduct("KRS Visuals")]\n'
                    '[assembly: AssemblyCompany("krusejd")]\n[assembly: AssemblyCopyright("Apache-2.0")]\n'
                    f'[assembly: AssemblyVersion("{number}.0")]\n[assembly: AssemblyInformationalVersion("{version}")]\n', encoding='utf8')
    return pack, meta, info


def installer(jar, s, version, out):
    """Publish the new executable only after a successful compilation."""
    with tempfile.TemporaryDirectory(dir=out.parent) as tmp:
        folder = pathlib.Path(tmp).resolve()
        pack, meta, info = installer_inputs(jar, s, version, folder)
        fresh = folder / 'KRS-Visuals.exe'
        subprocess.run(['powershell', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', str(HERE / 'instalator' / 'zbuduj.ps1'),
                        '-Zip', str(pack), '-Meta', str(meta), '-Info', str(info), '-Out', str(fresh)], check=True)
        fresh.replace(out)


def mod_version(jar):
    path = pathlib.Path(jar)
    if path.is_symlink() or not path.is_file() or path.stat().st_size > 64 << 20:
        raise ValueError('Nieprawidłowy rozmiar lub rodzaj pliku moda')
    with zipfile.ZipFile(path) as z:
        if z.namelist().count('fabric.mod.json') != 1:
            raise ValueError('Paczka wymaga jednego opisu moda')
        entry = z.getinfo('fabric.mod.json')
        if entry.file_size > 256 << 10:
            raise ValueError('Za duży opis moda')
        data = json.loads(z.read(entry))
        custom = data.get('custom', {})
        if not isinstance(custom, dict) or custom.get('krsvisuals:edition', 'full') != 'full':
            raise ValueError('Standardowa paczka wymaga pełnej edycji KRS Visuals')
        if data.get('id') != 'krsvisuals' or not re.fullmatch(r'[0-9]+[.][0-9]+[.][0-9]+(?:[-+][A-Za-z0-9.+-]+)?', data['version']):
            raise ValueError('Nieprawidłowy plik KRS Visuals')
        return data['version']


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
