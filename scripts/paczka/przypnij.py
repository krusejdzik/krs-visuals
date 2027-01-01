#!/usr/bin/env python3
"""Zapisuje w zrodla.json, z czego składa się paczka: Fabric i dołączone mody, każdy plik z sumą kontrolną.

przypnij.py [loader=WERSJA] [<mod>=WERSJA ...]   mody jak na Modrinth, np. sodium=mc1.21.11-0.8.15-fabric; pominięte zostają bez zmian
"""
import hashlib
import io
import json
import pathlib
import re
import sys
import tempfile
import urllib.parse
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import paczka  # noqa: E402
from wersja import properties  # noqa: E402


class NoRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError('Nieoczekiwane przekierowanie źródła')


def get(url, host, limit=8 << 20):
    target = urllib.parse.urlsplit(url)
    if target.scheme != 'https' or target.netloc != host or target.fragment:
        raise ValueError('Niedozwolone źródło pliku')
    request = urllib.request.Request(url, headers={'User-Agent': 'krusejdzik/krs-visuals (dependency pinning)'})
    with urllib.request.build_opener(NoRedirects).open(request, timeout=60) as response:
        data = response.read(limit + 1)
    if len(data) > limit:
        raise ValueError('Odpowiedź przekracza dozwolony rozmiar')
    return data


def verified(entry, host, limit):
    """Check Mojang metadata and client archives before opening them."""
    data = get(entry['url'], host, limit)
    if len(data) != entry.get('size', len(data)) or hashlib.sha1(data).hexdigest() != entry['sha1']:
        raise ValueError('Rozmiar lub suma pliku gry nie zgadza się z manifestem')
    return data


def data_version(game):
    """Read the data version for options.txt without unpacking the game."""
    base = 'piston-meta.mojang.com'
    versions = json.loads(get(f'https://{base}/mc/game/version_manifest_v2.json', base))['versions']
    version = next(v for v in versions if v['id'] == game)
    client = json.loads(verified(version, base, 8 << 20))['downloads']['client']
    with zipfile.ZipFile(io.BytesIO(verified(client, 'piston-data.mojang.com', 128 << 20))) as z:
        if z.namelist().count('version.json') != 1 or z.getinfo('version.json').file_size > 256 << 10:
            raise ValueError('Nieprawidłowy opis wersji gry')
        return json.loads(z.read('version.json'))['world_version']


def save_sources(path, data):
    paczka.validate_sources(data)
    if path.is_symlink():
        raise ValueError('Plik źródeł nie może być dowiązaniem')
    with tempfile.TemporaryDirectory(dir=path.parent) as tmp:
        staged = pathlib.Path(tmp) / 'zrodla.json'
        staged.write_bytes((json.dumps(data, ensure_ascii=False, indent=2) + '\n').encode('utf-8'))
        staged.replace(path)


def fabric(game, loader):
    profile = json.loads(get(f'https://meta.fabricmc.net/v2/versions/loader/{game}/{loader}/profile/json', 'meta.fabricmc.net'))
    if len(profile['libraries']) > 64:
        raise ValueError('Za dużo bibliotek w profilu Fabric')
    libraries = []
    for lib in profile['libraries']:
        path = paczka.maven(lib['name'])
        if lib['url'] != 'https://maven.fabricmc.net/':
            raise ValueError('Nieznane repozytorium bibliotek')
        data = get(lib['url'] + path, 'maven.fabricmc.net', 64 << 20)
        sha1 = hashlib.sha1(data).hexdigest()
        if lib.get('sha1', sha1) != sha1:
            sys.exit(f'BŁĄD: zła suma {lib["name"]}')
        libraries.append({'name': lib['name'], 'url': lib['url'], 'path': path, 'sha1': sha1, 'size': len(data)})
    return {'mainClass': profile['mainClass'], 'arguments': profile['arguments'], 'libraries': libraries}


def main(chosen):
    old = paczka.read_manifest()
    existing = {m['project']: m for m in old['mods']}
    wanted = {'loader': old['loader'], **{k: v['version'] for k, v in existing.items()}, **chosen}
    missing = {slug for _, slug, _, _ in paczka.MODS} - wanted.keys()
    unknown = wanted.keys() - {slug for _, slug, _, _ in paczka.MODS} - {'loader'}
    if missing or unknown:
        sys.exit(f'BŁĄD: brak wersji {sorted(missing)}, nieznane {sorted(unknown)}')
    loader = wanted['loader']
    game = properties()['minecraft_version']
    if not re.fullmatch(r'[0-9]+[.][0-9]+[.][0-9]+', loader) or not re.fullmatch(r'[0-9]+(?:[.][0-9]+){1,3}', game):
        raise ValueError('Nieprawidłowy numer wersji')
    same_game = game == old['minecraft']
    if same_game and loader == old['loader']:
        profile = {key: old[key] for key in ('mainClass', 'arguments', 'libraries')}
    else:
        profile = fabric(game, loader)
    mods = []
    for file, slug, optional, link in paczka.MODS:
        number = wanted[slug]
        if same_game and slug in existing and number == existing[slug]['version']:
            mods.append(existing[slug])
            continue
        # some projects give the same number to the files of every loader and game
        query = urllib.parse.urlencode({'game_versions': json.dumps([game]), 'loaders': '["fabric"]'})
        version = next((v for v in json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version?{query}', 'api.modrinth.com')) if v['version_number'] == number), None)
        if version is None:
            sys.exit(f'BŁĄD: {slug} {number} nie jest do Minecrafta {game} z Fabric')
        f = next(f for f in version['files'] if f['primary'])
        mods.append({'file': file, 'project': slug, 'version': number, 'name': f['filename'], 'url': f['url'],
                     'sha1': f['hashes']['sha1'], 'sha512': f['hashes']['sha512'], 'size': f['size'], 'optional': optional, 'linkOnly': link})
    out = {'minecraft': game, 'dataVersion': old['dataVersion'] if same_game else data_version(game),
           'loader': loader, **profile, 'mods': mods}
    save_sources(HERE / 'zrodla.json', out)
    print('Zapisane:', wanted)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    if len(sys.argv) < 2 or not all('=' in a for a in sys.argv[1:]):
        sys.exit(__doc__)
    main(dict(a.split('=', 1) for a in sys.argv[1:]))
