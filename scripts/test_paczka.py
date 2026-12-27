import json
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent / 'paczka'))
import paczka  # noqa: E402
import wersja  # noqa: E402


class PackTest(unittest.TestCase):
    s = paczka.sources()

    def test_same_game_as_the_mod(self):
        self.assertEqual(self.s['minecraft'], wersja.properties()['minecraft_version'])

    def test_version_starts_fabric_with_its_own_mods(self):
        v = paczka.version_json(self.s)
        self.assertEqual(v['inheritsFrom'], self.s['minecraft'])
        self.assertIn('-Dfabric.modsFolder=${library_directory}/../versions/${version_name}/mods', v['arguments']['jvm'])
        self.assertTrue(any(x['name'] == f'net.fabricmc:fabric-loader:{self.s["loader"]}' for x in v['libraries']))

    def test_everything_is_pinned_and_from_known_places(self):
        for x in self.s['libraries']:
            self.assertEqual(x['url'], 'https://maven.fabricmc.net/')
            self.assertRegex(x['sha1'], '^[0-9a-f]{40}$')
        for x in self.s['mods']:
            self.assertTrue(x['url'].startswith('https://cdn.modrinth.com/'))
            self.assertRegex(x['sha512'], '^[0-9a-f]{128}$')

    def test_no_files_of_the_game(self):
        self.assertNotIn('mojang', json.dumps(paczka.version_json(self.s)).lower())
        self.assertIn('NIE JEST OFICJALNY', paczka.readme(self.s))


if __name__ == '__main__':
    unittest.main()
