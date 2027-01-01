#!/usr/bin/env python3
"""Sprawdza, czy mody i biblioteki dołączane do paczki są nadal bezpieczne. Tylko biblioteka standardowa.

sprawdz_biblioteki.py    0 = w porządku, 1 = znaleziony problem, 2 = nie udało się sprawdzić

Modrinth: plik o tej sumie nadal istnieje, należy do tego projektu i nie został wycofany.
Maven: suma biblioteki zgadza się z ogłoszoną przez Fabric, a dla innych autorów także z Maven Central.
Wnętrze plików: spodziewany mod, bez programów i skryptów, także w bibliotekach włożonych do środka.
OSV.dev: brak znanych podatności. Wysyłane są tylko nazwy i wersje publicznych bibliotek.
"""
import datetime
import http.client
import io
import json
import pathlib
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import paczka  # noqa: E402
from przypnij import NoRedirects  # noqa: E402

HOSTS = {'api.modrinth.com', 'api.osv.dev', 'maven.fabricmc.net', 'repo1.maven.org'}
# the mod that has to be inside each file
IDS = {'fabric-api': 'fabric-api', 'sodium': 'sodium', 'lithium': 'lithium', 'ferrite-core': 'ferritecore',
       'immediatelyfast': 'immediatelyfast', 'entityculling': 'entityculling', 'simple-voice-chat': 'voicechat'}
# sound codecs of the voice chat; no other mod has a reason to bring native code
NATIVE = {'simple-voice-chat': re.compile(r'natives/[a-z0-9-]+/(?:lib)?(?:lame|opus|rnnoise|speex)4j[.](?:dll|so|dylib)')}
PROGRAM = re.compile(r'[.](?:exe|dll|so|dylib|jnilib|bat|cmd|com|scr|msi|lnk|ps1|vbs|sh|command)$', re.I)
FRESH = 7  # days; most hijacked releases are noticed and removed within this time
# accepted findings: identifier -> (reason, last day it is valid); an expired one counts as a problem again
EXCEPTIONS = {}


class Unknown(Exception):
    """The check could not be made, which is not the same as a good result."""


def ask(url, body=None, missing=False):
    """One HTTPS request to a known host. None when the file does not exist and may be missing."""
    target = urllib.parse.urlsplit(url)
    if target.scheme != 'https' or target.netloc not in HOSTS:
        raise ValueError('Niedozwolony adres')
    headers = {'User-Agent': 'dependency-check/1.0', 'Content-Type': 'application/json'}
    request = urllib.request.Request(url, None if body is None else json.dumps(body).encode(), headers)
    for wait in (2, 8, None):
        try:
            with urllib.request.build_opener(NoRedirects).open(request, timeout=60) as response:
                data = response.read((8 << 20) + 1)
            if len(data) > 8 << 20:
                raise Unknown(f'{target.netloc}: za duża odpowiedź')
            return data
        except urllib.error.HTTPError as e:
            if e.code == 404 and missing:
                return None
            reason = f'HTTP {e.code}'
        except (OSError, http.client.HTTPException) as e:
            reason = type(e).__name__
        if wait is None:
            raise Unknown(f'{target.netloc}: {reason}')
        time.sleep(wait)


def modrinth(s, today):
    """Problems and remarks about the pinned mods, as Modrinth sees them today."""
    found, remarks = [], []
    base = 'https://api.modrinth.com/v2/'
    known = json.loads(ask(base + 'version_files', {'hashes': [m['sha512'] for m in s['mods']], 'algorithm': 'sha512'}))
    ids = json.dumps([m['url'].split('/')[4] for m in s['mods']])
    projects = {p['id']: p for p in json.loads(ask(base + 'projects?ids=' + urllib.parse.quote(ids)))}
    for m in s['mods']:
        name = f'{m["project"]} {m["version"]}'
        project, version = m['url'].split('/')[4], known.get(m['sha512'])
        if version is None:
            found.append(f'{name}: Modrinth nie zna już tego pliku, mógł zostać wycofany')
            continue
        page = projects.get(project)
        if page is None or page['slug'] != m['project']:
            found.append(f'{name}: adres pliku nie należy do projektu o tej nazwie')
        elif page['status'] not in ('approved', 'archived'):
            found.append(f'{name}: projekt ma na Modrinth stan „{page["status"]}”')
        if (version['project_id'], version['id'], version['version_number']) != (project, m['url'].split('/')[6], m['version']):
            found.append(f'{name}: plik o tej sumie to inna wersja lub inny projekt')
        if version['status'] not in ('listed', 'archived'):
            found.append(f'{name}: wersja ma na Modrinth stan „{version["status"]}”')
        if s['minecraft'] not in version['game_versions'] or 'fabric' not in version['loaders']:
            found.append(f'{name}: plik nie jest do Minecrafta {s["minecraft"]} z Fabric')
        age = (today - datetime.date.fromisoformat(version['date_published'][:10])).days
        if age < FRESH:
            remarks.append(f'{name}: wydany {age} dni temu, lepiej poczekać {FRESH} dni')
    return found, remarks


def maven(s):
    found = []
    for lib in s['libraries']:
        places = ['https://maven.fabricmc.net/']
        if not lib['name'].startswith('net.fabricmc:'):
            places.append('https://repo1.maven.org/maven2/')  # a second, independent source
        for place in places:
            published = ask(place + urllib.parse.quote(lib['path']) + '.sha1', missing=True)
            if published is None:
                found.append(f'{lib["name"]}: nie ma jej już w {urllib.parse.urlsplit(place).netloc}')
            elif published.decode('ascii', 'replace').split()[:1] != [lib['sha1']]:
                found.append(f'{lib["name"]}: inna suma niż w {urllib.parse.urlsplit(place).netloc}')
    return found


def inside(data, project, mod_id):
    """Problems inside one mod and the Maven libraries that were put into it."""
    found, libraries, left = [], set(), [256 << 20]

    def read(archive, info):
        left[0] -= info.file_size
        if left[0] < 0:
            raise ValueError('za duża zawartość')
        return archive.read(info)

    def look(data, where, depth):
        if depth > 3:
            raise ValueError('zbyt wiele archiwów jedno w drugim')
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            entries = archive.infolist()
            if len(entries) > 20000 or len({e.filename for e in entries}) != len(entries):
                raise ValueError('nieprawidłowa lista plików')
            for e in entries:
                if PROGRAM.search(e.filename) and not (depth == 0 and project in NATIVE and NATIVE[project].fullmatch(e.filename)):
                    found.append(f'{where}: niespodziewany program lub skrypt {e.filename}')
                elif e.filename.endswith('/pom.properties'):
                    pom = dict(line.strip().split('=', 1) for line in read(archive, e).decode('utf8', 'replace').splitlines()
                               if '=' in line and not line.startswith('#'))
                    if {'groupId', 'artifactId', 'version'} <= pom.keys():
                        libraries.add((f'{pom["groupId"]}:{pom["artifactId"]}', pom['version']))
                elif e.filename.lower().endswith('.jar'):
                    look(read(archive, e), f'{where} > {e.filename.rsplit("/", 1)[-1]}', depth + 1)
            if depth == 0 and json.loads(read(archive, archive.getinfo('fabric.mod.json')), strict=False).get('id') != mod_id:
                found.append(f'{where}: w środku jest inny mod')

    try:
        look(data, project, 0)
    except (ValueError, KeyError, zipfile.BadZipFile, RuntimeError, NotImplementedError) as e:
        found.append(f'{project}: pliku nie da się bezpiecznie przejrzeć ({e})')
    return found, libraries


def vulnerabilities(libraries, today):
    names = sorted(libraries)
    queries = [{'package': {'ecosystem': 'Maven', 'name': name}, 'version': version} for name, version in names]
    results = json.loads(ask('https://api.osv.dev/v1/querybatch', {'queries': queries}))['results']
    if len(results) != len(names):
        raise Unknown('api.osv.dev: niepełna odpowiedź')
    found, remarks = [], []
    for (name, version), result in zip(names, results):
        for v in result.get('vulns', []):
            reason, until = EXCEPTIONS.get(v['id'], ('', ''))
            if until and today <= datetime.date.fromisoformat(until):
                remarks.append(f'{name} {version}: {v["id"]} dopuszczone do {until}: {reason}')
            else:
                found.append(f'{name} {version}: znana podatność https://osv.dev/vulnerability/{v["id"]}')
    return found, remarks


def check(s, today):
    libraries = {tuple(lib['name'].rsplit(':', 1)) for lib in s['libraries']}
    found, remarks = modrinth(s, today)
    found += maven(s)
    for m in s['mods']:  # linked ones too: the launcher downloads them for the player
        problems, more = inside(paczka.fetched(m), m['project'], IDS[m['project']])
        found += problems
        libraries |= more
    problems, notes = vulnerabilities(libraries, today)
    return found + problems, remarks + notes, len(libraries)


def main():
    s = paczka.sources()
    try:
        found, remarks, libraries = check(s, datetime.datetime.now(datetime.timezone.utc).date())
    except (Unknown, OSError) as e:
        print(f'NIE SPRAWDZONO: {e}. To nie znaczy, że paczka jest bezpieczna.')
        return 2
    for line in remarks:
        print('UWAGA:', line)
    for line in found:
        print('PROBLEM:', line)
    if not found:
        print(f'W porządku: {len(s["mods"])} modów i {libraries} bibliotek, bez wycofanych plików i znanych podatności.')
    return 1 if found else 0


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    sys.exit(main())
