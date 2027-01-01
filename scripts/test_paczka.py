import json
import pathlib
import sys
import unittest
from unittest.mock import patch
import hashlib
import tempfile
import zipfile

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
        self.assertIn('-Dkrs.pack=true', v['arguments']['jvm'])
        self.assertIn('-Dfabric.modsFolder=${library_directory}/../versions/${version_name}/mods', v['arguments']['jvm'])
        self.assertTrue(any(x['name'] == f'net.fabricmc:fabric-loader:{self.s["loader"]}' for x in v['libraries']))

    def test_everything_is_pinned_and_from_known_places(self):
        for x in self.s['libraries']:
            self.assertEqual(x['url'], 'https://maven.fabricmc.net/')
            self.assertRegex(x['sha1'], '^[0-9a-f]{40}$')
        for x in self.s['mods']:
            self.assertTrue(x['url'].startswith('https://cdn.modrinth.com/'))
            self.assertRegex(x['sha512'], '^[0-9a-f]{128}$')

    def test_no_redistribution_of_link_only_mods(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(paczka, 'fetched', return_value=b'fixture') as fetched:
            jar = pathlib.Path(tmp) / 'krs.jar'
            jar.write_bytes(b'local')
            files = paczka.version_files(jar, self.s)
            mr = paczka.modrinth_files(jar, self.s, '1.0.5')
            self.assertIn('overrides/config/krsvisuals-pack', mr)
            self.assertEqual(len([k for k in mr if k.endswith('.jar')]), 1)
            index = json.loads(mr['modrinth.index.json'])
            self.assertEqual(len(index['files']), len(self.s['mods']))
            self.assertFalse(any(c.args[0]['linkOnly'] for c in fetched.call_args_list))
            for mod in self.s['mods']:
                self.assertEqual(any(n.endswith('/mods/' + mod['file']) for n in files), not mod['linkOnly'])

    def test_mod_cache_checks_length_and_both_hashes_offline(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(paczka, 'CACHE', pathlib.Path(tmp)), patch('urllib.request.build_opener', side_effect=AssertionError):
            data = b'KRS test'
            mod = dict(self.s['mods'][0], size=len(data), sha512=hashlib.sha512(data).hexdigest(),
                       sha1=hashlib.sha1(data).hexdigest())
            f = pathlib.Path(tmp) / mod['name']
            f.write_bytes(data)
            self.assertEqual(paczka.fetched(mod), data)
            for changed in ({'size': 1}, {'sha1': '0' * 40}, {'sha512': '0' * 128}):
                f.write_bytes(data)
                with self.assertRaises(SystemExit):
                    paczka.fetched(dict(mod, **changed))
                self.assertFalse(f.exists())

    def test_staged_files_match_installer_metadata(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(paczka, 'fetched', return_value=b'pinned'):
            jar = pathlib.Path(tmp) / 'krs.jar'
            jar.write_bytes(b'local')
            archive, meta, _ = paczka.installer_inputs(jar, self.s, '1.2.3', pathlib.Path(tmp))
            self.assertIn('sha256=' + paczka.checksum(archive.read_bytes()), meta.read_text(encoding='utf8').splitlines())
            files = paczka.mac_files(jar, self.s, '1.2.3')
            base = 'KRS Visuals.app/Contents/Resources/'
            manifest = json.loads(files[base + 'wersja.json'])['sha256']
            top = paczka.title(self.s) + '/'
            with zipfile.ZipFile(archive) as zipped:
                self.assertEqual(set(zipped.namelist()), {top + name for name in manifest})
                for name, checksum in manifest.items():
                    data = files[base + 'wersja/' + top + name]
                    raw = data.encode('utf8') if isinstance(data, str) else data
                    self.assertEqual(raw, zipped.read(top + name))
                    self.assertEqual(paczka.checksum(raw), checksum)

    def test_installer_is_published_only_after_compilation(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(paczka, 'version_files', return_value={'fixture.jar': b'data'}):
            root = pathlib.Path(tmp)
            out = root / 'KRS-Visuals.exe'
            out.write_bytes(b'old')
            def compiler(args, check):
                def arg(key):
                    return pathlib.Path(args[args.index(key) + 1])
                self.assertTrue(check)
                self.assertEqual(arg('-Out').parent.parent, root.resolve())
                self.assertNotEqual(arg('-Out').parent, root.resolve())
                self.assertIn('mod=1.2.3', arg('-Meta').read_text(encoding='utf8'))
                self.assertIn('AssemblyVersion("1.2.3.0")', arg('-Info').read_text(encoding='utf8'))
                with zipfile.ZipFile(arg('-Zip')) as pack:
                    self.assertEqual(pack.read('fixture.jar'), b'data')
                arg('-Out').write_bytes(b'new')
                if fail:
                    raise OSError('compiler')
            with patch.object(paczka.subprocess, 'run', side_effect=compiler):
                fail = True
                with self.assertRaises(OSError):
                    paczka.installer(None, self.s, '1.2.3', out)
                self.assertEqual(out.read_bytes(), b'old')
                self.assertEqual(list(root.iterdir()), [out])
                fail = False
                paczka.installer(None, self.s, '1.2.3', out)
                self.assertEqual(out.read_bytes(), b'new')
                self.assertEqual(list(root.iterdir()), [out])

    def test_names_and_source_are_confined(self):
        for changed in ({'name': '../outside.jar'}, {'file': 'NUL.jar'}, {'file': r'path\mod.jar'},
                        {'url': 'https://example.org/mod.jar'}, {'url': self.s['mods'][0]['url'] + '?extra'}):
            with self.assertRaises(ValueError):
                paczka.validate_mod(dict(self.s['mods'][0], **changed))
        with tempfile.TemporaryDirectory() as tmp:
            out = pathlib.Path(tmp) / 'pack.zip'
            out.write_bytes(b'before')
            for files in ({'../outside': b'bad'}, {'mods/a.jar': b'a', 'MODS/A.JAR': b'b'}, {'a./file': b''}):
                with self.assertRaises(ValueError):
                    paczka.write(out, files)
                self.assertEqual(out.read_bytes(), b'before')
            with self.assertRaises(IOError), patch.object(paczka, 'write_archive', side_effect=IOError):
                paczka.write(out, {'good.jar': b''})
            self.assertEqual(out.read_bytes(), b'before')

    def test_local_jar_metadata(self):
        with tempfile.TemporaryDirectory() as tmp:
            jar = pathlib.Path(tmp) / 'test.jar'
            for mod, version, ok in (('krsvisuals', '1.2.3', True), ('other', '1.2.3', False),
                                     ('krsvisuals', '../1', False), ('krsvisuals', '1' * 300000, False)):
                with zipfile.ZipFile(jar, 'w') as archive:
                    archive.writestr('fabric.mod.json', json.dumps({'id': mod, 'version': version}))
                if ok:
                    self.assertEqual(paczka.mod_version(jar), version)
                else:
                    with self.assertRaises(ValueError):
                        paczka.mod_version(jar)

    def test_no_files_of_the_game(self):
        self.assertNotIn('mojang', json.dumps(paczka.version_json(self.s)).lower())
        self.assertIn('NIE JEST OFICJALNY', paczka.readme(self.s))


if __name__ == '__main__':
    unittest.main()
