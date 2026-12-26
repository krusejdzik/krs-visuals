import unittest

import wersja

LOG = '''# Lista zmian

## [Nieopublikowane]

### Dodane
- Śnieg

## [1.0.0] - 2026-01-01

- Początek

[Nieopublikowane]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.0...develop
[1.0.0]: https://github.com/krusejdzik/krs-visuals/releases/tag/v1.0.0
'''


def release(tag, jar, prerelease=False, draft=False):
    return {'tag_name': tag, 'draft': draft, 'prerelease': prerelease, 'published_at': '2026-01-01T00:00:00Z', 'html_url': 'https://x/' + tag, 'body': 'opis',
            'assets': [{'name': jar.replace('.jar', '-sources.jar'), 'size': 1, 'browser_download_url': 'https://x/s'},
                       {'name': jar, 'size': 7, 'browser_download_url': 'https://x/' + jar, 'digest': 'sha256:ab'},
                       {'name': 'KRS-Visuals.exe', 'size': 9, 'browser_download_url': 'https://x/exe'}]}


class Wersja(unittest.TestCase):
    P = {'minecraft_version': '1.21.11', 'loader_version': '0.17.3'}

    def test_numer(self):
        self.assertEqual(wersja.parts('1.12.3'), (1, 12, 3))
        for bad in ('1.2', 'v1.2.3', '1.2.3-beta', '01.2.3', ''):
            with self.assertRaises(wersja.Wrong):
                wersja.parts(bad)

    def test_podniesienie(self):
        p, log = wersja.raised('a=b\nmod_version=1.0.0\n', LOG, '1.1.0', '2026-02-02')
        self.assertEqual(p, 'a=b\nmod_version=1.1.0\n')
        self.assertEqual(wersja.section(log, '1.1.0'), '### Dodane\n- Śnieg')
        self.assertEqual(wersja.section(log, 'Nieopublikowane'), '')
        self.assertEqual(wersja.section(log, '1.0.0'), '- Początek')
        self.assertIn('[1.1.0]: https://github.com/krusejdzik/krs-visuals/compare/v1.0.0...v1.1.0', log)

    def test_pierwsze_wydanie_ma_numer_z_pliku(self):
        first = LOG.split('## [1.0.0]')[0] + '[Nieopublikowane]: x\n'
        _, log = wersja.raised('mod_version=1.0.0\n', first, '1.0.0', '2026-02-02')
        self.assertIn('[1.0.0]: https://github.com/krusejdzik/krs-visuals/releases/tag/v1.0.0', log)

    def test_nie_mozna_sie_cofnac_ani_wydac_pustej(self):
        for bad in ('1.0.0', '0.9.9'):
            with self.assertRaises(wersja.Wrong):
                wersja.raised('mod_version=1.0.0\n', LOG, bad, 'x')
        _, log = wersja.raised('mod_version=1.0.0\n', LOG, '1.1.0', 'x')
        with self.assertRaises(wersja.Wrong):
            wersja.raised('mod_version=1.1.0\n', log, '1.2.0', 'x')

    def test_nightly(self):
        self.assertEqual(wersja.nightly('1.0.0', False, '20260101', 'abcdef123'), '1.0.0-nightly.20260101+abcdef1')
        self.assertEqual(wersja.nightly('1.0.0', True, '20260101', 'abcdef123'), '1.0.1-nightly.20260101+abcdef1')

    def test_api(self):
        a = wersja.api([[release('v1.2.0', 'krs-visuals-1.2.0.jar'), release('nightly', 'krs-visuals-1.10.1-nightly.1+a.jar', True)],
                        [release('v1.10.0', 'krs-visuals-1.10.0.jar'), release('v2.0.0', 'krs-visuals-2.0.0.jar', draft=True)]], self.P)
        self.assertEqual(a['latest.json']['release']['version'], '1.10.0')
        self.assertEqual(a['latest.json']['release']['sha256'], 'ab')
        self.assertEqual(a['latest.json']['release']['packs'], {'installer': 'https://x/exe', 'mac': None, 'modrinth': None, 'folder': None})
        self.assertEqual([v['version'] for v in a['versions.json']['versions']], ['1.10.0', '1.2.0'])
        self.assertEqual(a['nightly.json']['release']['version'], '1.10.1-nightly.1+a')
        self.assertIn('1.10.0', wersja.page(a))

    def test_api_bez_wydan(self):
        a = wersja.api([[]], self.P)
        self.assertFalse(a['latest.json']['released'])
        self.assertIsNone(a['latest.json']['release'])
        self.assertIn('przed nami', wersja.page(a))


if __name__ == '__main__':
    unittest.main()
