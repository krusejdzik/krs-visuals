#!/usr/bin/env python3
"""Próby instalatora na sztucznym folderze gry (tylko Windows): sprawdz_instalator.py <KRS-Visuals.exe>"""
import json
import pathlib
import subprocess
import sys
import tempfile
import unittest

from paczka import bundled, sources, title

EXE = ''
ID = title(sources())
PROFILES = {
    'profiles': {'abc': {'created': '1970-01-02T00:00:00.000Z', 'icon': 'Grass', 'lastUsed': '2026-12-24T15:24:28.048Z', 'lastVersionId': 'latest-release', 'name': 'Łódź <&> \'x\'', 'type': 'latest-release'}},
    'settings': {'crashAssistance': True, 'keepLauncherOpen': False, 'soundOn': None, 'x': 1.5},
    'version': 6,
}
ALL = sorted(['krs-visuals.jar'] + [m['file'] for m in bundled(sources())])


class InstallerTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory(prefix='krs ąę ')
        self.addCleanup(self.dir.cleanup)
        top = pathlib.Path(self.dir.name).resolve()  # full names instead of RUNNER~1
        self.mc, self.game = top / '.minecraft', top / 'KRS Visuals'
        self.mc.mkdir()
        self.list = self.mc / 'launcher_profiles.json'
        self.list.write_text(json.dumps(PROFILES, ensure_ascii=False), encoding='utf8')
        (self.mc / 'servers.dat').write_bytes(b'serwery')
        (self.mc / 'options.txt').write_text('version:9999\nfov:0.5\nkey_key.sneak:42\nresourcePacks:["vanilla"]\nkey_key.jump:key.keyboard.space\nlang:pl_pl\n', encoding='utf8')
        self.folder = self.mc / 'versions' / ID
        self.mods = self.folder / 'mods'

    def run_it(self, *more):
        log = pathlib.Path(self.dir.name, 'log.txt')
        log.unlink(missing_ok=True)
        code = subprocess.run([EXE, '--cicho', '--minecraft', str(self.mc), '--gra', str(self.game), '--log', str(log), *more], timeout=60).returncode
        return code, log.read_text(encoding='utf8') if log.exists() else ''

    def read(self):
        return json.loads(self.list.read_text(encoding='utf8'))

    def names(self):
        return sorted(f.name for f in self.mods.iterdir())

    def test_install(self):
        self.assertEqual(self.run_it(), (0, ''))
        self.assertEqual(json.loads((self.folder / f'{ID}.json').read_text(encoding='utf8'))['id'], ID)
        self.assertEqual(self.names(), ALL)
        now = self.read()
        ours = now['profiles'].pop('krs-visuals')
        self.assertEqual(now, PROFILES)
        self.assertEqual((ours['name'], ours['type'], ours['lastVersionId'], ours['gameDir']), ('KRS Visuals', 'custom', ID, str(self.game)))
        self.assertTrue(ours['icon'].startswith('data:image/png;base64,'))
        self.assertEqual((self.game / 'servers.dat').read_bytes(), b'serwery')
        self.assertEqual((self.game / 'options.txt').read_text().split(), [f'version:{sources()["dataVersion"]}', 'fov:0.5', 'key_key.jump:key.keyboard.space', 'lang:pl_pl'])
        self.assertEqual([p.name for p in (self.mc / 'versions').iterdir()], [ID])

    def test_choices(self):
        self.assertEqual(self.run_it('--bez-przyspieszenia', '--bez-czatu', '--bez-kopii')[0], 0)
        self.assertEqual(self.names(), ['fabric-api.jar', 'krs-visuals.jar'])
        self.assertEqual(list(self.game.iterdir()), [])

    def test_memory(self):
        """More only on a computer that has it to spare, and only until the player decides."""
        def given(computer):
            self.assertEqual(self.run_it('--komputer', computer), (0, ''))
            return self.read()['profiles']['krs-visuals'].get('javaArgs', '').split(' ')[0]
        for computer, java in (('3.9', ''), ('7.8', ''), ('11.7', '-Xmx4G'), ('3.9', '-Xmx4G')):
            self.assertEqual(given(computer), java)

    def test_language(self):
        file = self.game / 'config' / 'krsvisuals-jezyk.txt'
        self.run_it()
        self.assertFalse(file.exists())  # the mod decides by the computer
        for one in ('en', 'pl'):
            self.assertEqual(self.run_it('--jezyk', one), (0, ''))
            self.assertEqual(file.read_text(), one)
        self.list.unlink()
        self.assertIn('Minecraft Launcher not found', self.run_it('--jezyk', 'en')[1])

    def test_update_keeps_what_belongs_to_the_player(self):
        self.run_it()
        (self.mods / 'moj-mod.jar').write_bytes(b'moj')
        (self.mods / 'krs-visuals.jar').write_bytes(b'stary')
        (self.game / 'options.txt').write_text('fov:1.0\n')
        changed = self.read()
        changed['profiles']['krs-visuals']['javaArgs'] = '-Xmx6G'
        self.list.write_text(json.dumps(changed), encoding='utf8')
        self.assertEqual(self.run_it()[0], 0)
        self.assertEqual((self.mods / 'moj-mod.jar').read_bytes(), b'moj')
        self.assertGreater((self.mods / 'krs-visuals.jar').stat().st_size, 1000)
        self.assertEqual((self.game / 'options.txt').read_text(), 'fov:1.0\n')
        self.assertEqual(self.read()['profiles']['krs-visuals']['javaArgs'], '-Xmx6G')

    def test_uninstall(self):
        self.run_it()
        (self.mods / 'moj-mod.jar').write_bytes(b'moj')
        self.assertEqual(self.run_it('--odinstaluj'), (0, ''))
        self.assertFalse(self.folder.exists())
        self.assertEqual(self.read(), PROFILES)
        self.assertTrue((self.game / 'options.txt').exists())
        self.assertEqual((self.game / 'twoje-mody' / 'moj-mod.jar').read_bytes(), b'moj')

    def test_no_launcher(self):
        self.list.unlink()
        code, text = self.run_it()
        self.assertEqual(code, 1)
        self.assertIn('Nie widzę launchera', text)
        self.assertFalse(self.folder.exists())

    def test_broken_list_is_left_alone(self):
        self.list.write_text('{"profiles": {', encoding='utf8')
        code, text = self.run_it()
        self.assertEqual(code, 1)
        self.assertIn('uszkodzona', text)
        self.assertEqual(self.list.read_text(encoding='utf8'), '{"profiles": {')

    def test_all_launcher_lists_checked_before_changes(self):
        self.assertEqual(self.run_it()[0], 0)
        own = self.mods / 'moj.jar'
        own.write_text('mod')
        (self.mods / 'krs-visuals.jar').write_text('stary')
        before = self.list.read_bytes()
        other = self.mc / 'launcher_profiles_microsoft_store.json'
        for bad in ('{"profiles": [1]}', '{"profiles": {"krs-visuals": 7}}', '{"profiles": {'):
            other.write_text(bad)
            for args in ([], ['--odinstaluj']):
                self.assertEqual(self.run_it(*args)[0], 1)
                self.assertEqual(other.read_text(), bad)
                self.assertEqual(self.list.read_bytes(), before)
                self.assertEqual(own.read_text(), 'mod')
                self.assertEqual((self.mods / 'krs-visuals.jar').read_text(), 'stary')

    def test_recover_and_preserve_every_backup(self):
        self.assertEqual(self.run_it()[0], 0)
        (self.mods / 'moj.jar').write_text('new')
        (self.mods / 'catalog').mkdir()
        (self.mods / 'catalog' / 'a').write_text('inside')
        (self.folder / 'note.txt').write_text('note')
        self.folder.rename(self.folder.with_name(ID + '.stary'))
        self.assertEqual(self.run_it()[0], 0)
        self.assertEqual((self.mods / 'moj.jar').read_text(), 'new')
        copies = self.game / 'twoje-mody'
        copies.mkdir()
        (copies / 'moj.jar').write_text('old')
        self.assertEqual(self.run_it('--odinstaluj')[0], 0)
        self.assertEqual((copies / 'moj.jar').read_text(), 'old')
        self.assertEqual((copies / 'moj (2).jar').read_text(), 'new')
        self.assertEqual((copies / 'catalog' / 'a').read_text(), 'inside')
        self.assertEqual((self.game / 'twoje-pliki' / 'note.txt').read_text(), 'note')

    def test_unknown_folder_is_left_in_place(self):
        self.folder.mkdir(parents=True)
        (self.folder / 'keep').write_text('x')
        for args in ([], ['--odinstaluj']):
            self.assertEqual(self.run_it(*args)[0], 1)
            self.assertEqual((self.folder / 'keep').read_text(), 'x')
            self.assertEqual(self.read(), PROFILES)

    def test_reserved_backup_and_interrupted_settings_preserve_profiles(self):
        old = self.list.read_bytes()
        occupied = self.mc / 'launcher_profiles.json.krs-kopia'
        occupied.mkdir()
        self.assertNotEqual(self.run_it()[0], 0)
        self.assertFalse(self.game.exists())
        self.assertFalse(self.mods.exists())
        self.assertTrue(occupied.is_dir())
        occupied.rmdir()
        language = self.game / 'config' / 'krsvisuals-jezyk.txt'
        language.mkdir(parents=True)
        self.assertNotEqual(self.run_it('--jezyk', 'en')[0], 0)
        self.assertEqual(self.list.read_bytes(), old)
        self.assertFalse(self.mods.exists())
        self.assertTrue(language.is_dir())

    def test_invalid_memory_is_refused_before_changes(self):
        for value in ('-1', 'Infinity', 'NaN', '1,5'):
            self.assertEqual(self.run_it('--komputer', value)[0], 1)
            self.assertEqual(self.read(), PROFILES)
            self.assertFalse(self.mods.exists())

    @unittest.skipUnless(sys.platform == 'win32', 'Requires a Windows session mutex')
    def test_second_installer_is_refused(self):
        import ctypes
        from ctypes import wintypes
        kernel = ctypes.WinDLL('kernel32', use_last_error=True)
        kernel.CreateMutexW.argtypes = [ctypes.c_void_p, wintypes.BOOL, wintypes.LPCWSTR]
        kernel.CreateMutexW.restype = wintypes.HANDLE
        kernel.CloseHandle.argtypes = [wintypes.HANDLE]
        handle = kernel.CreateMutexW(None, False, 'KRS-Visuals-instalator')
        self.assertTrue(handle)
        try:
            self.assertEqual(self.run_it()[0], 1)
            self.assertEqual(self.read(), PROFILES)
            self.assertFalse(self.mods.exists())
        finally:
            kernel.CloseHandle(handle)

    def test_running_game(self):
        self.run_it()
        with open(self.mods / 'krs-visuals.jar', 'rb'):
            code, text = self.run_it()
        self.assertEqual(code, 1)
        self.assertIn('Zamknij Minecrafta', text)
        self.assertEqual(self.names(), ALL)
        self.assertEqual(self.run_it()[0], 0)


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    EXE = str(pathlib.Path(sys.argv.pop(1)).resolve())
    unittest.main()
