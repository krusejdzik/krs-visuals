#!/usr/bin/env python3
"""Podpis autora pod gotowym wydaniem: podpisz.py 1.2.3

Pobiera plik moda z wydania na GitHubie, sprawdza, że zbudował go GitHub z tego repozytorium, podpisuje kluczem z tego
komputera (Podpis.java) i dokłada plik .sig do wydania. Dopóki go nie ma, gry graczy nie widzą nowej wersji.
"""
import pathlib
import re
import subprocess
import sys
import tempfile

REPO = 'krusejdzik/krs-visuals'


def main(args):
    if len(args) != 1 or not re.fullmatch(r'\d+\.\d+\.\d+', args[0]):
        sys.exit(__doc__)
    version, name = args[0], f'krs-visuals-{args[0]}.jar'
    with tempfile.TemporaryDirectory() as d:
        jar = pathlib.Path(d) / name
        run = lambda *c: subprocess.run(c, check=True)
        run('gh', 'release', 'download', f'v{version}', '--repo', REPO, '--pattern', name, '--dir', d)
        run('gh', 'attestation', 'verify', str(jar), '--repo', REPO, '--signer-workflow', f'{REPO}/.github/workflows/release.yml', '--source-ref', f'refs/tags/v{version}')
        run('java', str(pathlib.Path(__file__).with_name('Podpis.java')), 'podpisz', version, str(jar))
        run('gh', 'release', 'upload', f'v{version}', f'{jar}.sig', '--repo', REPO)
    print(f'Wydanie {version} podpisane: gry zaczną się aktualizować')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf8')
    main(sys.argv[1:])
