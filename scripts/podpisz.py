#!/usr/bin/env python3
"""Podpis autora pod gotowym wydaniem: podpisz.py 1.2.3

Pobiera plik moda z wydania na GitHubie, sprawdza, że zbudował go GitHub z tego repozytorium, podpisuje kluczem z tego
komputera (Podpis.java) i dokłada plik .sig do wydania. Dopóki go nie ma, gry graczy nie widzą nowej wersji.
"""
import os
import pathlib
import re
import subprocess
import sys
import tempfile

REPO = 'krusejdzik/krs-visuals'


def java():
    """Java 17 lub nowsza: JAVA_HOME, ta z ustawień Gradle albo z PATH."""
    places = [os.environ.get('JAVA_HOME')]
    gradle = pathlib.Path.home() / '.gradle' / 'gradle.properties'
    if gradle.exists():
        found = re.search(r'^org\.gradle\.java\.home\s*=\s*(.+)$', gradle.read_text('utf8'), re.M)
        places.append(found and re.sub(r'\\(.)', r'\1', found[1].strip()))
    for tool in [str(pathlib.Path(p) / 'bin' / 'java') for p in places if p] + ['java']:
        try:
            says = subprocess.run([tool, '-version'], capture_output=True, text=True).stderr
        except OSError:
            continue
        number = re.search(r'version "(\d+)', says)
        if number and int(number[1]) >= 17:
            return tool
    sys.exit('Potrzebna Java 17 lub nowsza: ustaw JAVA_HOME')


def main(args):
    if len(args) != 1 or not re.fullmatch(r'\d+\.\d+\.\d+', args[0]):
        sys.exit(__doc__)
    version, name = args[0], f'krs-visuals-{args[0]}.jar'
    tool = java()
    commit = subprocess.run(['git', 'rev-parse', '--verify', f'v{version}^{{commit}}'], cwd=pathlib.Path(__file__).parent, capture_output=True, text=True).stdout.strip()
    if not commit:
        sys.exit(f'Nie ma tu tagu v{version}. Pobierz go (git fetch --tags) i sprawdź, czy to Twój commit')
    print(f'Podpisuję wydanie {version} z commita {commit}')
    with tempfile.TemporaryDirectory() as d:
        jar = pathlib.Path(d) / name
        run = lambda *c: subprocess.run(c, check=True)
        run('gh', 'release', 'download', f'v{version}', '--repo', REPO, '--pattern', name, '--dir', d)
        run('gh', 'attestation', 'verify', str(jar), '--repo', REPO, '--signer-workflow', f'{REPO}/.github/workflows/release.yml', '--source-ref', f'refs/tags/v{version}', '--source-digest', commit)
        run(tool, str(pathlib.Path(__file__).with_name('Podpis.java')), 'podpisz', version, str(jar))
        run('gh', 'release', 'upload', f'v{version}', f'{jar}.sig', '--repo', REPO)
    print(f'Wydanie {version} podpisane: gry zaczną się aktualizować')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    main(sys.argv[1:])
