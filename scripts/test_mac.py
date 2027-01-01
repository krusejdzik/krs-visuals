"""macOS bez Maca: logika instalatora i pomocnika muzyki w Node.js, na sztucznym folderze i udawanym systemie."""
import hashlib
import json
import pathlib
import shutil
import subprocess
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
ID = 'KRS Visuals 1.21.11'
PROFILES = {'profiles': {'abc': {'name': "Łódź <&> 'x'", 'type': 'latest-release'}}, 'settings': {'soundOn': None, 'x': 1.5}, 'version': 6}

INSTALL = r'''
const fs = require('fs'), { Work, speak } = require(process.argv[2]), o = JSON.parse(process.argv[3])
const disk = { checksum: f => require('crypto').createHash('sha256').update(fs.readFileSync(f)).digest('base64'),
  exclusive: (f, work) => { if (o.busy) throw new Error('busy'); return work() }, token: () => require('crypto').randomUUID(), link: f => fs.lstatSync(f, {throwIfNoEntry:false})?.isSymbolicLink(),
  exists: f => fs.existsSync(f), regular: f => fs.lstatSync(f).isFile(), read: f => fs.readFileSync(f, 'utf8'), write: (f, s) => {
    if (o.fail && f.endsWith(o.fail)) throw new Error('test write')
    fs.writeFileSync(f, s)
  }, list: f => fs.readdirSync(f),
  copy: (a, b) => fs.cpSync(a, b, { recursive: true, errorOnExist: true, force: false }), move: (a, b) => { if (fs.existsSync(b)) throw new Error(b); fs.renameSync(a, b) },
  remove: f => fs.rmSync(f, { recursive: true, force: true }), folder: f => fs.mkdirSync(f, { recursive: true }) }
const w = new Work(disk, o.pack, { wersja: o.id, mod: '1.0.0', dane: 4671, ikona: 'data:x', sha256: o.checksums }, o.mc, o.game, o.memory)
Object.assign(w, o.with || {}); speak(o.polish !== false)
try { o.off ? w.uninstall() : w.install(); console.log('ok') } catch (e) { console.log(e.message) }
'''

# tyle z macOS, ile potrzebuje music.js
MUSIC = r'''
const fs = require('fs'), out = [], tasks = JSON.parse(process.argv[3])
const wrap = v => v === undefined || v === null ? { isNil: () => true } : { isNil: () => false, v, length: v.length }
let song = tasks.song, sent = [], direct = [], turns = 0, file = ''
const data = b => ({ base64EncodedStringWithOptions: () => wrap(b.toString('base64')), b })
global.ObjC = { import() {}, unwrap: x => x && x.isNil && x.isNil() ? undefined : x && 'v' in Object(x) ? x.v : x }
const item = () => song && ({ isNil: () => false, nowPlayingInfo: { isNil: () => false, valueForKey: k => { const v = song[k.replace('kMRMediaRemoteNowPlayingInfo', '')]; return wrap(k.endsWith('Timestamp') && v !== undefined ? new Date(Date.now() - v * 1000) : v) } } })
const Remote = { isNil: () => false, get localNowPlayingItem() { return item() || wrap() }, localNowPlayingPlayerPath: { client: { bundleIdentifier: wrap(tasks.app) } } }
const player = { isNil: () => false, duration: 100, currentTime: 0, isPlaying: false, get play() { this.isPlaying = true }, get pause() { this.isPlaying = false }, get stop() { this.isPlaying = false } }
global.$ = Object.assign(s => ({ dataUsingEncoding: () => data(Buffer.from(String(s))) }), {
  NSFileHandle: { fileHandleWithStandardOutput: { writeData: d => out.push(d.b.toString().trimEnd()) } },
  NSData: { alloc: { initWithBase64EncodedStringOptions: s => Buffer.from(s, 'base64') } },
  NSString: { alloc: { initWithDataEncoding: b => wrap(b.toString()) }, stringWithContentsOfFileEncodingError: () => wrap(file) },
  NSBundle: { bundleWithPath: () => ({ load: true }) },
  NSClassFromString: n => tasks.old ? wrap() : n === 'MRNowPlayingRequest' ? Remote : { isNil: () => false, localRouteController: { sendCommandOptionsCompletion: c => { sent.push(c); if (!tasks.deaf && c === 2) song.PlaybackRate = 1 - song.PlaybackRate } } },
  NSDictionary: { alloc: { init: {} } }, NSURL: { fileURLWithPath: p => p },
  AVAudioPlayer: { alloc: { initWithContentsOfURLError: p => p.includes('zly') ? wrap() : player } },
  NSRunningApplication: { runningApplicationWithProcessIdentifier: () => wrap(turns < tasks.turns ? 1 : undefined) },
})
global.Application = id => ({ running: () => id === tasks.app, playpause: () => direct.push('playpause'), nextTrack: () => direct.push('next'), playerState: () => 'playing', playerPosition: () => 7,
  currentTrack: { name: () => 'Stary', artist: () => 'System', duration: () => 90000 } })
const real = Date.now; let clock = real(); Date.now = () => clock
global.delay = s => { clock += s * 1000; turns++; for (const [at, line] of tasks.orders || []) if (at === turns) file += line + '\n'; if (tasks.end === turns) player.isPlaying = false }
;(0, eval)(fs.readFileSync(process.argv[2], 'utf8') + '\nglobalThis.go = run')
go(['x', '1'])
console.log(JSON.stringify({ out, sent, direct }))
'''


def b64(s):
    import base64
    return base64.b64encode(s.encode() if isinstance(s, str) else s).decode()


@unittest.skipUnless(shutil.which('node'), 'brak Node.js')
class MacTest(unittest.TestCase):
    def setUp(self):
        d = tempfile.TemporaryDirectory(prefix='krs ąę ')
        self.addCleanup(d.cleanup)
        self.top = pathlib.Path(d.name)

    def node(self, code, *args):
        f = self.top / 'proba.js'
        f.write_text(code, encoding='utf8')
        r = subprocess.run(['node', str(f), *map(str, args)], capture_output=True, text=True, encoding='utf8', timeout=60)
        self.assertEqual(r.returncode, 0, r.stderr)
        return r.stdout.strip()

    # ---- instalator

    def game(self):
        self.mc, self.home, pack = self.top / 'minecraft', self.top / 'KRS Visuals', self.top / 'pack'
        (pack / 'mods').mkdir(parents=True)
        self.mc.mkdir()
        (pack / f'{ID}.json').write_text('{}')
        for f in ('CZYTAJ.txt', 'README.txt', 'LICENSE.txt', 'LICENSES-MODS.txt'):
            (pack / f).write_bytes(b'test')
        for m in ('krs-visuals', 'fabric-api', 'sodium', 'lithium', 'ferritecore', 'immediatelyfast', 'voicechat'):
            (pack / 'mods' / f'{m}.jar').write_text('nowy')
        self.checksums = {f.relative_to(pack).as_posix(): b64(hashlib.sha256(f.read_bytes()).digest()) for f in pack.rglob('*') if f.is_file()}
        self.list = self.mc / 'launcher_profiles.json'
        self.list.write_text(json.dumps(PROFILES, ensure_ascii=False), encoding='utf8')
        (self.mc / 'servers.dat').write_bytes(b'serwery')
        (self.mc / 'options.txt').write_text('version:9999\nfov:0.5\nkey_key.sneak:42\nresourcePacks:[]\nkey_key.jump:key.keyboard.space\n')
        self.mods = self.mc / 'versions' / ID / 'mods'

    def install(self, **more):
        o = {'pack': (self.top / 'pack').as_posix(), 'id': ID, 'mc': self.mc.as_posix(), 'game': self.home.as_posix(), 'memory': 16, 'checksums': self.checksums, **more}
        return self.node(INSTALL, HERE / 'paczka' / 'mac' / 'instalator.js', json.dumps(o))

    def read(self):
        return json.loads(self.list.read_text(encoding='utf8'))

    def test_corrupted_payload_is_not_installed(self):
        self.game()
        self.assertEqual(self.install(), 'ok')
        before = self.list.read_bytes()
        (self.mods / 'krs-visuals.jar').write_text('kept')
        for name in ('mods/krs-visuals.jar', f'{ID}.json', 'mods/fabric-api.jar'):
            src = self.top / 'pack' / name
            good = src.read_bytes()
            src.write_bytes(b'changed')
            self.assertIn('Damaged', self.install(polish=False))
            self.assertEqual(self.list.read_bytes(), before)
            self.assertEqual((self.mods / 'krs-visuals.jar').read_text(), 'kept')
            self.assertFalse(any(self.mods.parent.parent.glob('*.nowy-*')))
            src.write_bytes(good)
        self.assertEqual(self.install(), 'ok')

    def test_busy_installer_preserves_profile(self):
        self.game()
        self.assertEqual(self.install(busy=True), 'busy')
        self.assertEqual(self.read(), PROFILES)
        self.assertFalse(self.mods.exists())
        self.assertEqual(self.install(), 'ok')
        before = self.list.read_bytes()
        self.assertEqual(self.install(busy=True, off=True), 'busy')
        self.assertEqual(self.list.read_bytes(), before)
        self.assertTrue((self.mods / 'krs-visuals.jar').is_file())

    def test_install(self):
        self.game()
        self.assertEqual(self.install(**{'with': {'language': 'en'}}), 'ok')
        now = self.read()
        ours = now['profiles'].pop('krs-visuals')
        self.assertEqual(now, PROFILES)
        self.assertEqual((ours['name'], ours['type'], ours['lastVersionId'], ours['gameDir']), ('KRS Visuals', 'custom', ID, self.home.as_posix()))
        self.assertTrue(ours['javaArgs'].startswith('-Xmx4G '))
        self.assertEqual((self.home / 'options.txt').read_text().split(), ['version:4671', 'fov:0.5', 'key_key.jump:key.keyboard.space'])
        self.assertEqual((self.home / 'servers.dat').read_bytes(), b'serwery')
        self.assertEqual((self.home / 'config' / 'krsvisuals-jezyk.txt').read_text(), 'en')
        self.assertEqual([p.name for p in (self.mc / 'versions').iterdir()], [ID])
        self.assertEqual(json.loads((self.mc / 'launcher_profiles.json.krs-kopia').read_text(encoding='utf8')), PROFILES)

    def test_choices_and_little_memory(self):
        self.game()
        self.assertEqual(self.install(memory=8, **{'with': {'speed': False, 'voice': False, 'copy': False}}), 'ok')
        self.assertEqual(sorted(p.name for p in self.mods.iterdir()), ['fabric-api.jar', 'krs-visuals.jar'])
        self.assertEqual(list(self.home.iterdir()), [])
        self.assertNotIn('javaArgs', self.read()['profiles']['krs-visuals'])

    def test_update_and_uninstall_keep_what_belongs_to_the_player(self):
        self.game()
        self.install()
        (self.mods / 'moj-mod.jar').write_text('moj')
        (self.mods / 'krs-visuals.jar').write_text('stary')
        (self.home / 'options.txt').write_text('fov:1.0\n')
        changed = self.read()
        changed['profiles']['krs-visuals']['javaArgs'] = '-Xmx6G'
        self.list.write_text(json.dumps(changed), encoding='utf8')
        self.assertEqual(self.install(), 'ok')
        self.assertEqual(((self.mods / 'moj-mod.jar').read_text(), (self.mods / 'krs-visuals.jar').read_text()), ('moj', 'nowy'))
        self.assertEqual((self.home / 'options.txt').read_text(), 'fov:1.0\n')
        self.assertEqual(self.read()['profiles']['krs-visuals']['javaArgs'], '-Xmx6G')
        self.assertEqual(self.install(off=True), 'ok')
        self.assertEqual(self.read(), PROFILES)
        self.assertFalse(self.mods.parent.exists())
        self.assertEqual((self.home / 'twoje-mody' / 'moj-mod.jar').read_text(), 'moj')

    def test_problems_change_nothing(self):
        self.game()
        self.list.write_text('{"profiles": {')
        self.assertIn('uszkodzona', self.install())
        self.assertEqual(self.list.read_text(), '{"profiles": {')
        self.assertFalse(self.mods.exists())
        self.list.unlink()
        self.assertIn('Minecraft Launcher not found', self.install(polish=False))

    def test_rollback_settings_after_interrupted_install(self):
        self.game()
        backup = self.mc / 'launcher_profiles.json.krs-kopia'
        backup.mkdir()
        (backup / 'player').write_text('kept')
        self.assertNotEqual(self.install(), 'ok')
        self.assertFalse(self.home.exists())
        self.assertEqual((backup / 'player').read_text(), 'kept')
        shutil.rmtree(backup)
        other = self.mc / 'launcher_profiles_microsoft_store.json'
        other.write_text(json.dumps(PROFILES))
        self.assertIn('test write', self.install(fail=other.name))
        self.assertFalse(self.home.exists())
        self.assertFalse(self.mods.exists())
        self.assertEqual(self.read(), PROFILES)
        self.assertIn('test write', self.install(fail='krsvisuals-jezyk.txt', **{'with': {'language': 'en'}}))
        self.assertEqual(self.read(), PROFILES)
        self.assertFalse(self.home.exists())
        self.assertEqual(self.install(**{'with': {'language': 'pl'}}), 'ok')
        self.assertIn('test write', self.install(fail=other.name, **{'with': {'language': 'en'}}))
        self.assertEqual((self.home / 'config' / 'krsvisuals-jezyk.txt').read_text(), 'pl')

    def test_bad_second_list_and_interrupted_profile_commit_restore_old_version(self):
        self.game()
        self.assertEqual(self.install(), 'ok')
        (self.mods / 'krs-visuals.jar').write_text('stary')
        before = self.list.read_bytes()
        other = self.mc / 'launcher_profiles_microsoft_store.json'
        for bad in ('{"profiles": [1]}', '{"profiles": {"krs-visuals": 7}}', '{"profiles": {'):
            other.write_text(bad)
            for off in (False, True):
                self.assertIn('uszkodzona', self.install(off=off))
                self.assertEqual(other.read_text(), bad)
                self.assertEqual(self.list.read_bytes(), before)
                self.assertEqual((self.mods / 'krs-visuals.jar').read_text(), 'stary')
        other.write_text(json.dumps(PROFILES))
        for off in (False, True):
            self.assertIn('test write', self.install(off=off, fail=other.name))
            self.assertEqual(json.loads(other.read_text()), PROFILES)
            self.assertEqual(self.list.read_bytes(), before)
            self.assertEqual((self.mods / 'krs-visuals.jar').read_text(), 'stary')

    def test_recover_and_preserve_every_backup(self):
        self.game()
        (self.top / 'pack' / 'mods' / 'extra.jar').write_text('not bundled')
        self.assertEqual(self.install(), 'ok')
        self.assertFalse((self.mods / 'extra.jar').exists())
        (self.mods / 'moj.jar').write_text('new')
        (self.mods / '.hidden').write_text('hidden')
        (self.mods.parent / 'note.txt').write_text('note')
        self.mods.parent.rename(self.mods.parent.with_name(ID + '.stary'))
        self.assertEqual(self.install(), 'ok')
        self.assertEqual((self.mods / 'moj.jar').read_text(), 'new')
        copies = self.home / 'twoje-mody'
        copies.mkdir()
        (copies / 'moj.jar').write_text('old')
        self.assertEqual(self.install(off=True), 'ok')
        self.assertEqual((copies / 'moj.jar').read_text(), 'old')
        self.assertEqual((copies / 'moj (2).jar').read_text(), 'new')
        self.assertEqual((copies / '.hidden').read_text(), 'hidden')
        self.assertEqual((self.home / 'twoje-pliki' / 'note.txt').read_text(), 'note')

    def test_unknown_folder_and_profile_links_are_left_in_place(self):
        self.game()
        self.mods.parent.mkdir(parents=True)
        (self.mods.parent / 'keep').write_text('x')
        for off in (False, True):
            self.assertIn('Nieznany folder', self.install(off=off))
            self.assertEqual((self.mods.parent / 'keep').read_text(), 'x')
            self.assertEqual(self.read(), PROFILES)
        target = self.top / 'protected'
        self.list.rename(target)
        try:
            self.list.symlink_to(target)
        except OSError:
            self.skipTest('no symlinks')
        self.assertIn('dowiązania', self.install())
        self.assertTrue(self.list.is_symlink())
        self.assertEqual(self.read(), PROFILES)

    # ---- muzyka

    def music(self, **tasks):
        return json.loads(self.node(MUSIC, HERE.parent / 'src/main/resources/assets/krsvisuals/music.js', json.dumps({'turns': 25, **tasks})))

    SONG = {'Title': 'Żółw', 'Artist': 'Zespół', 'PlaybackRate': 1, 'Duration': 200, 'ElapsedTime': 10, 'Timestamp': 5}

    def test_what_plays_now(self):
        first = self.music(song=self.SONG, app='com.spotify.client')['out'][0].split('\t')
        self.assertEqual(first, ['PLAYING', '15.000', '200.000', b64('Żółw'), b64('Zespół'), b64('com.spotify.client')])
        self.assertEqual(set(self.music()['out']), {'NONE'})
        self.assertTrue(self.music(old=True, app='com.spotify.client')['out'][0].startswith(f'PLAYING\t7.000\t90.000\t{b64("Stary")}'))

    def test_buttons(self):
        r = self.music(song=self.SONG, app='com.google.Chrome', orders=[[4, 'TOGGLE']])
        self.assertEqual((r['sent'], r['direct'], r['out'][-1].split('\t')[0]), ([2], [], 'PAUSED'))
        # a system that ignores the button: the program itself is asked, once
        r = self.music(song=self.SONG, app='com.spotify.client', deaf=True, orders=[[4, 'TOGGLE']], turns=40)
        self.assertEqual((r['sent'], r['direct']), ([2], ['playpause']))

    def test_own_files(self):
        r = self.music(song=self.SONG, app='com.apple.Music', orders=[[3, f'OPEN {b64("/muzyka/ą.mp3")} {b64("Moja")} - 12.5'], [9, 'TOGGLE'], [13, 'TOGGLE']], end=18)['out']
        own = [x for x in r if x.endswith('OWN')]
        self.assertEqual(own[0], f'PLAYING\t12.500\t100.000\t{b64("Moja")}\t\tOWN')
        self.assertIn('PAUSED', {x.split('\t')[0] for x in own})
        self.assertEqual(r.count('ENDED'), 1)
        self.assertIn('BAD', self.music(orders=[[3, f'OPEN {b64("/zly.mp3")} - - 0']])['out'])


if __name__ == '__main__':
    unittest.main()
