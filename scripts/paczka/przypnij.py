#!/usr/bin/env python3
"""Zapisuje w zrodla.json, z czego składa się paczka: Fabric i dołączone mody, każdy plik z sumą kontrolną.

przypnij.py <wersja Fabric Loadera> <wersja Fabric API> <wersja Sodium> <wersja Simple Voice Chat>
"""
import hashlib
import io
import json
import pathlib
import sys
import urllib.request
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from wersja import properties  # noqa: E402


def get(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return r.read()


def maven(name):
    """Path of a library in a Maven repository."""
    group, artifact, version = name.split(':')
    return f'{group.replace(".", "/")}/{artifact}/{version}/{artifact}-{version}.jar'


def data_version(game):
    """The number the game writes in options.txt; without it the installer's copy of the settings would be refused."""
    versions = json.loads(get('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))['versions']
    client = json.loads(get(next(v['url'] for v in versions if v['id'] == game)))['downloads']['client']['url']
    with zipfile.ZipFile(io.BytesIO(get(client))) as z:
        return json.loads(z.read('version.json'))['world_version']


def main(loader, api, sodium, voice):
    game = properties()['minecraft_version']
    profile = json.loads(get(f'https://meta.fabricmc.net/v2/versions/loader/{game}/{loader}/profile/json'))
    libraries = []
    for lib in profile['libraries']:
        path = maven(lib['name'])
        data = get(lib['url'] + path)
        sha1 = hashlib.sha1(data).hexdigest()
        if lib.get('sha1', sha1) != sha1:
            sys.exit(f'BŁĄD: zła suma {lib["name"]}')
        libraries.append({'name': lib['name'], 'url': lib['url'], 'path': path, 'sha1': sha1, 'size': len(data)})
    mods = []
    for file, slug, number, optional in (('fabric-api.jar', 'fabric-api', api, False), ('sodium.jar', 'sodium', sodium, True),
                                        ('voicechat.jar', 'simple-voice-chat', voice, True)):
        version = json.loads(get(f'https://api.modrinth.com/v2/project/{slug}/version/{number.replace("+", "%2B")}'))
        if game not in version['game_versions'] or 'fabric' not in version['loaders']:
            sys.exit(f'BŁĄD: {slug} {number} nie jest do Minecrafta {game} z Fabric')
        f = next(f for f in version['files'] if f['primary'])
        mods.append({'file': file, 'project': slug, 'version': number, 'name': f['filename'], 'url': f['url'],
                     'sha1': f['hashes']['sha1'], 'sha512': f['hashes']['sha512'], 'size': f['size'], 'optional': optional})
    out = {'minecraft': game, 'dataVersion': data_version(game), 'loader': loader, 'mainClass': profile['mainClass'], 'arguments': profile['arguments'], 'libraries': libraries, 'mods': mods}
    (HERE / 'zrodla.json').write_text(json.dumps(out, ensure_ascii=False, indent=2) + '\n', encoding='utf8', newline='\n')
    print('Zapisane:', loader, api, sodium, voice)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    if len(sys.argv) != 5:
        sys.exit(__doc__)
    main(*sys.argv[1:])
