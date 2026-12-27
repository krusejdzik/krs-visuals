#!/usr/bin/env python3
"""Numer wersji, lista zmian i API dla strony. Tylko biblioteka standardowa.

wersja.py podnies 1.2.3          ustawia wersję i zamienia dział "Nieopublikowane" w wydanie
wersja.py sprawdz [v1.2.3]       czy wersja, lista zmian i tag się zgadzają
wersja.py notatki 1.2.3          opis zmian jednego wydania ("nieopublikowane" = to, co czeka); --stopka dodaje instrukcję
wersja.py nightly 20261224 <sha> numer wersji testowej
wersja.py api releases.json DIR  pliki JSON dla strony z odpowiedzi API GitHuba
"""
import datetime
import html
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
REPO = 'https://github.com/krusejdzik/krs-visuals'
NUMBER = re.compile(r'(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)')
WAITING = 'Nieopublikowane'


class Wrong(Exception):
    pass


def parts(version):
    m = NUMBER.fullmatch(version)
    if not m:
        raise Wrong(f'"{version}" to nie jest numer w postaci 1.2.3')
    return tuple(map(int, m.groups()))


def properties(root=ROOT):
    rows = (root / 'gradle.properties').read_text(encoding='utf8').splitlines()
    return dict(r.split('=', 1) for r in rows if '=' in r and not r.startswith('#'))


def section(text, name):
    """The part of the changelog under one heading, without the heading."""
    m = re.search(rf'^## \[{re.escape(name)}\][^\n]*\n(.*?)(?=^## \[|^\[[^\]]+\]: |\Z)', text, re.S | re.M)
    if not m:
        raise Wrong(f'W CHANGELOG.md nie ma działu [{name}]')
    return m.group(1).strip()


def raised(properties_text, changelog, version, day):
    """Both files after raising the version."""
    now = re.search(r'^mod_version=(.*)$', properties_text, re.M).group(1).strip()
    released = re.search(rf'^## \[{re.escape(now)}\]', changelog, re.M)
    if parts(version) < parts(now) or parts(version) == parts(now) and released:
        raise Wrong(f'{version} nie jest nowsza niż {now}')
    if not section(changelog, WAITING):
        raise Wrong(f'Dział [{WAITING}] jest pusty: najpierw opisz zmiany')
    properties_text = re.sub(r'^mod_version=.*$', f'mod_version={version}', properties_text, flags=re.M)
    changelog = changelog.replace(f'## [{WAITING}]\n', f'## [{WAITING}]\n\n## [{version}] - {day}\n', 1)
    first = f'{REPO}/releases/tag/v{version}'
    link = f'{REPO}/compare/v{now}...v{version}' if released else first
    changelog = re.sub(rf'^\[{WAITING}\]: .*$', lambda _: f'[{WAITING}]: {REPO}/compare/v{version}...develop\n[{version}]: {link}', changelog, flags=re.M)
    return properties_text, changelog


def check(tag='', root=ROOT):
    version = properties(root)['mod_version']
    parts(version)
    if tag and tag != f'v{version}':
        raise Wrong(f'Tag {tag} nie zgadza się z wersją {version} w gradle.properties')
    if not section((root / 'CHANGELOG.md').read_text(encoding='utf8'), version):
        raise Wrong(f'Dział [{version}] w CHANGELOG.md jest pusty')
    return version


def nightly(version, released, day, sha):
    """Newer than the last release and older than the next one."""
    a, b, c = parts(version)
    if released:
        c += 1
    return f'{a}.{b}.{c}-nightly.{day}+{sha[:7]}'


def footer(version, p):
    return f'''
---

Pliki, instrukcja i pomoc są na [Discordzie](https://dc.krusejd.pl), na kanale `pobierz-moda`. To te same pliki co poniżej.

**Który plik pobrać?**

| Grasz przez | Pobierz | Co dalej |
|---|---|---|
| zwykły launcher Minecrafta (Windows) | `KRS-Visuals.exe` | uruchom i kliknij „Zainstaluj” |
| zwykły launcher Minecrafta (Mac) | `KRS-Visuals-Mac.zip` | rozpakuj i otwórz „KRS Visuals”; gdy system zablokuje, przeczytaj plik obok |
| zwykły launcher, bez instalatora | `KRS-Visuals-{version}-wersja.zip` | rozpakuj do `.minecraft/versions`, dalej według `CZYTAJ.txt` |
| Modrinth App lub Prism Launcher | `KRS-Visuals-{version}.mrpack` | otwórz plik |
| własny zestaw modów | `krs-visuals-{version}.jar` | wrzuć do `mods`; potrzebujesz Minecrafta {p['minecraft_version']}, Fabric Loadera {p['loader_version']} lub nowszego i [Fabric API](https://modrinth.com/mod/fabric-api) |

**Sprawdzenie pliku:** suma SHA-256 jest w `SHA256SUMS.txt`. Że plik powstał z tego kodu na serwerach GitHuba, potwierdzi:

```
gh attestation verify krs-visuals-{version}.jar --repo krusejdzik/krs-visuals
```'''


def entry(release):
    """What the website needs to know about one release."""
    jar = next((a for a in release['assets'] if a['name'].endswith('.jar') and not a['name'].endswith('-sources.jar')), None)
    if not jar:
        return None
    digest = jar.get('digest') or ''
    packs = {kind: next((a['browser_download_url'] for a in release['assets'] if a['name'].endswith(end)), None)
             for kind, end in (('installer', '.exe'), ('mac', '-Mac.zip'), ('modrinth', '.mrpack'), ('folder', '-wersja.zip'))}
    name = re.fullmatch(r'krs-visuals-(.+)\.jar', jar['name'])
    return {
        'version': name.group(1) if name else release['tag_name'].removeprefix('v'),
        'tag': release['tag_name'],
        'date': release['published_at'],
        'page': release['html_url'],
        'file': jar['name'],
        'download': jar['browser_download_url'],
        'size': jar['size'],
        'sha256': digest.removeprefix('sha256:') if digest.startswith('sha256:') else None,
        'packs': packs,
        'notes': release.get('body') or '',
    }


def api(releases, p):
    """Every file of the API: name -> content."""
    pages = releases if releases and isinstance(releases[0], list) else [releases]
    shown = [r for page in pages for r in page if not r['draft']]
    stable = [e for r in shown if not r['prerelease'] and NUMBER.fullmatch(r['tag_name'].removeprefix('v')) and (e := entry(r))]
    stable.sort(key=lambda e: parts(e['version']), reverse=True)
    test = next((e for r in shown if r['tag_name'] == 'nightly' and (e := entry(r))), None)
    needs = {'minecraft': p['minecraft_version'], 'loader': 'fabric', 'loaderVersion': p['loader_version'], 'java': 21}
    return {
        'latest.json': {'schema': 1, 'released': bool(stable), 'requires': needs, 'release': stable[0] if stable else None},
        'nightly.json': {'schema': 1, 'released': bool(test), 'requires': needs, 'release': test},
        'versions.json': {'schema': 1, 'versions': stable},
    }


def page(files):
    now = files['latest.json']['release']
    what = f'Najnowsza wersja: <a href="{html.escape(now["page"])}">{html.escape(now["version"])}</a>' if now else 'Pierwsze wydanie jeszcze przed nami.'
    links = ''.join(f'<li><a href="api/{n}">api/{n}</a></li>' for n in files)
    return f'''<!doctype html><html lang="pl"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>KRS Visuals: API wersji</title>
<style>body{{font:18px/1.6 system-ui;max-width:40em;margin:10vh auto;padding:0 1em;background:#0d0c14;color:#e8e6f2}}a{{color:#a78bfa}}</style>
<h1>KRS Visuals</h1><p>{what}</p><ul>{links}</ul><p><a href="{REPO}">Kod źródłowy</a></p></html>
'''


def main(args):
    what, rest = (args[0] if args else ''), args[1:]
    log = ROOT / 'CHANGELOG.md'
    if what == 'podnies' and len(rest) == 1:
        f = ROOT / 'gradle.properties'
        a, b = raised(f.read_text(encoding='utf8'), log.read_text(encoding='utf8'), rest[0], datetime.date.today().isoformat())
        f.write_text(a, encoding='utf8', newline='\n')
        log.write_text(b, encoding='utf8', newline='\n')
        print(f'Wersja {rest[0]} ustawiona')
    elif what == 'sprawdz' and len(rest) < 2:
        print('Zgadza się:', check(*rest))
    elif what == 'notatki' and rest:
        name = WAITING if rest[0].lower() == WAITING.lower() else rest[0]
        print(section(log.read_text(encoding='utf8'), name) or 'Bez opisanych zmian.')
        if '--stopka' in rest:
            print(footer(name, properties()))
    elif what == 'nightly' and len(rest) == 2:
        version = properties()['mod_version']
        released = re.search(rf'^## \[{re.escape(version)}\]', log.read_text(encoding='utf8'), re.M)
        print(nightly(version, released, *rest))
    elif what == 'api' and len(rest) == 2:
        files = api(json.loads(pathlib.Path(rest[0]).read_text(encoding='utf8')), properties())
        out = pathlib.Path(rest[1]) / 'api'
        out.mkdir(parents=True, exist_ok=True)
        for name, content in files.items():
            (out / name).write_text(json.dumps(content, ensure_ascii=False, indent=2) + '\n', encoding='utf8')
        (out.parent / 'index.html').write_text(page(files), encoding='utf8')
        (out.parent / '.nojekyll').touch()
    else:
        sys.exit(__doc__)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    try:
        main(sys.argv[1:])
    except Wrong as e:
        sys.exit(f'BŁĄD: {e}')
