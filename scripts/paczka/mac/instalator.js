// Instalator KRS Visuals dla macOS. Te same kroki co w Instalacja.cs: pliki wersji, pozycja na liście launchera, odinstalowanie.
// Nie łączy się z internetem i nie dotyka plików z kontami. Górna część nie używa niczego z macOS, więc sprawdza ją test_mac.py.

const ENTRY = 'krs-visuals', SODIUM = 'sodium.jar', VOICE = 'voicechat.jar', SPEED = [SODIUM, 'lithium.jar', 'ferritecore.jar', 'immediatelyfast.jar']
const OURS = ['krs-visuals.jar', 'fabric-api.jar', VOICE].concat(SPEED) // inne pliki w folderze mods należą do gracza
// ustawienia, które znaczą to samo w każdej wersji gry
const SAFE = ['lang:', 'fov:', 'mouseSensitivity:', 'guiScale:', 'renderDistance:', 'maxFps:', 'enableVsync:', 'fullscreen:', 'gamma:',
  'autoJump:', 'toggleCrouch:', 'toggleSprint:', 'invertYMouse:', 'mainHand:', 'narrator:', 'onboardAccessibility:', 'tutorialStep:', 'soundCategory_', 'key_key.']
// to samo daje launcher, tylko z większą pamięcią; argumenty profilu zastępują jego własne w całości
const JAVA = '-Xmx4G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M'

let polish = true
const T = (pl, en) => polish ? pl : en
/** Komunikat dla gracza, nie błąd programu. */
class Problem extends Error {}

/** disk: pliki; pack: folder z wersją do skopiowania; meta: wersja, mod, dane; memory: GB pamięci komputera. */
class Work {
  constructor(disk, pack, meta, minecraft, game, memory) {
    Object.assign(this, { disk, pack, meta, minecraft, game, memory })
    this.speed = this.voice = this.copy = true
    this.language = null
    if (!/^KRS Visuals [0-9]{1,4}([.][0-9]{1,4}){1,3}$/.test(meta.wersja)) throw new Problem(T('Nieprawidłowa wersja gry.', 'Invalid game version.'))
    this.folder = `${minecraft}/versions/${meta.wersja}`
  }
  get installed() { return this.disk.exists(`${this.folder}/${this.meta.wersja}.json`) }
  get lists() { return ['launcher_profiles.json', 'launcher_profiles_microsoft_store.json'].map(f => `${this.minecraft}/${f}`).filter(f => this.disk.exists(f)) }
  /** Pierwsza instalacja: jest skąd skopiować ustawienia i jeszcze ich nie mamy. */
  get canCopy() { return !this.disk.exists(this.game) && (this.disk.exists(`${this.minecraft}/options.txt`) || this.disk.exists(`${this.minecraft}/servers.dat`)) }
  has(mod) { return this.disk.exists(`${this.folder}/mods/${mod}`) }
  /** Język wybrany wcześniej w grze albo tutaj; null, gdy nikt nie wybierał. */
  get chosen() { const f = `${this.game}/config/krsvisuals-jezyk.txt`; return this.disk.exists(f) ? !/^\s*en/i.test(this.disk.read(f)) : null }
  guard(...files) {
    for (const f of files) if (this.disk.link(f)) throw new Problem(T('Nie można zmienić dowiązania. Sprawdź foldery gry.', 'Cannot modify a link. Check the game folders.'))
  }
  documents() { return [this.meta.wersja + '.json', 'LICENSE.txt', 'LICENSES-MODS.txt', 'README.txt', 'CZYTAJ.txt'] }

  recover() {
    const d = this.disk, old = this.folder + '.stary'
    this.guard(this.minecraft + '/versions', this.game, this.folder, old)
    if (d.exists(old) && !d.exists(this.folder) && d.exists(old + '/' + this.meta.wersja + '.json')) d.move(old, this.folder)
    if (d.exists(this.folder) && !this.installed) throw new Problem(T('Nieznany folder wersji. Pliki zachowano bez zmian.', 'Unrecognized version folder. Files were left in place.'))
    return d.exists(old) ? old + '-' + d.token() : old
  }

  keep(from, to, ours) {
    const d = this.disk
    this.guard(from, to)
    if (!d.exists(from)) return
    for (const name of d.list(from)) {
      if (ours.includes(name)) continue
      this.guard(from + '/' + name)
      d.folder(to)
      let path = to + '/' + name
      const dot = name.lastIndexOf('.'), base = dot > 0 ? name.slice(0, dot) : name, ext = name.slice(base.length)
      for (let i = 2; d.exists(path) || d.link(path); i++) path = to + '/' + base + ' (' + i + ')' + ext
      d.copy(from + '/' + name, path)
    }
  }

  unpack(fresh) {
    const d = this.disk
    this.guard(this.pack, this.pack + '/mods')
    if (d.exists(fresh) || d.link(fresh)) throw new Problem(T('Folder roboczy jest zajęty.', 'Working folder already exists.'))
    d.folder(fresh + '/mods')
    const stage = name => {
      const source = this.pack + '/' + name, dest = fresh + '/' + name
      this.guard(source)
      const corrupt = () => new Problem(T('Pliki instalatora są uszkodzone. Pobierz go ponownie.', 'Damaged installer files. Download the installer again.'))
      const expected = this.meta.sha256 && this.meta.sha256[name]
      if (!expected || !d.exists(source) || !d.regular(source, 64 << 20)) throw corrupt()
      d.copy(source, dest)
      if (d.checksum(dest) !== expected) throw corrupt()
    }
    for (const file of this.documents()) stage(file)
    for (const file of OURS) {
      if ((!this.speed && SPEED.includes(file)) || (!this.voice && file === VOICE)) continue
      stage('mods/' + file)
    }
  }

  noLauncher() { return new Problem(T('Nie widzę launchera Minecrafta. Zainstaluj go z minecraft.net, włącz raz, zaloguj się i spróbuj ponownie.', 'Minecraft Launcher not found. Install it from minecraft.net, open it once, sign in and try again.')) }

  install() {
    if (!this.disk.exists(this.minecraft)) throw this.noLauncher()
    return this.disk.exclusive(this.minecraft, () => this.place())
  }

  place() {
    const d = this.disk, lists = this.lists
    if (!lists.length) throw this.noLauncher()
    const plans = lists.map(f => this.prepare(f, p => this.entry(p)))
    const old = this.recover(), fresh = this.folder + '.nowy-' + d.token(), copy = this.copy && this.canCopy
    const first = !d.exists(this.game), target = first ? this.game + '.nowa-' + d.token() : this.game
    let backed = false, placed = false
    this.guard(this.game + '/config', this.game + '/config/krsvisuals-jezyk.txt', this.minecraft + '/servers.dat', this.minecraft + '/options.txt')
    if (d.exists(fresh) || d.link(fresh) || (first && (d.exists(target) || d.link(target)))) {
      throw new Problem(T('Folder roboczy jest zajęty.', 'Working folder already exists.'))
    }
    try {
      this.unpack(fresh)
      if (d.exists(this.folder)) {
        this.keep(this.folder + '/mods', fresh + '/mods', OURS)
        this.keep(this.folder, fresh, this.documents().concat(['mods']))
        d.move(this.folder, old)
        backed = true
      }
      d.move(fresh, this.folder)
      placed = true
      if (first) d.folder(target)
      if (copy) this.settings(target)
      this.commit(plans, () => {
        if (this.language) {
          this.guard(target + '/config', target + '/config/krsvisuals-jezyk.txt')
          d.folder(target + '/config')
          d.write(target + '/config/krsvisuals-jezyk.txt', this.language)
        }
        if (first) d.move(target, this.game)
      })
    } catch (e) {
      if (placed) d.move(this.folder, fresh)
      if (backed) d.move(old, this.folder)
      throw e
    } finally { d.remove(fresh); if (first) d.remove(target) }
    if (backed) d.remove(old)
  }

  settings(target) {
    const d = this.disk, options = `${this.minecraft}/options.txt`, servers = `${this.minecraft}/servers.dat`
    if (d.exists(servers)) d.copy(servers, `${target}/servers.dat`)
    if (!d.exists(options)) return
    // bez numeru wersji gra uznaje plik za bardzo stary i odrzuca cały; klawisze zapisane liczbami są sprzed 1.13
    const rows = d.read(options).split(/\r?\n/).filter(r => SAFE.some(s => r.startsWith(s)) && (!r.startsWith('key_') || r.includes(':key.')))
    d.write(`${target}/options.txt`, [`version:${this.meta.dane}`].concat(rows).join('\n') + '\n')
  }

  entry(profiles) {
    const now = new Date().toISOString(), p = profiles[ENTRY] || { created: now }
    Object.assign(p, { name: 'KRS Visuals', type: 'custom', lastUsed: now, lastVersionId: this.meta.wersja, gameDir: this.game, icon: this.meta.ikona })
    // raz i tylko na komputerze, który ma z czego dać; argumenty, które już są, należą do gracza
    if (this.memory >= 11 && !String(p.javaArgs || '').trim()) p.javaArgs = JAVA
    profiles[ENTRY] = p
  }

  uninstall() {
    return this.disk.exclusive(this.minecraft, () => this.takeOut())
  }

  takeOut() {
    const d = this.disk, plans = this.lists.map(f => this.prepare(f, p => { delete p[ENTRY] }))
    const old = this.recover(), moved = d.exists(this.folder)
    this.keep(this.folder + '/mods', this.game + '/twoje-mody', OURS)
    this.keep(this.folder, this.game + '/twoje-pliki', this.documents().concat(['mods']))
    if (moved) d.move(this.folder, old)
    try { this.commit(plans) } catch (e) {
      if (moved) d.move(old, this.folder)
      throw e
    }
    if (moved) d.remove(old)
  }

  prepare(file, change) {
    this.guard(file, file + '.krs-kopia')
    if (this.disk.exists(file + '.krs-kopia') && !this.disk.regular(file + '.krs-kopia')) throw new Problem(T('Miejsce na kopię listy jest zajęte.', 'Profile backup path is occupied.'))
    const before = this.disk.read(file), object = o => !!o && typeof o === 'object' && !Array.isArray(o)
    let root = null
    try { root = JSON.parse(before) } catch (e) {}
    if (!object(root) || ('profiles' in root && (!object(root.profiles) || (ENTRY in root.profiles && !object(root.profiles[ENTRY]))))) {
      throw new Problem(T(`Lista launchera (${file.split('/').pop()}) jest uszkodzona. Włącz launcher, zamknij go i spróbuj ponownie.`, `The launcher's list (${file.split('/').pop()}) is damaged. Open the launcher, close it and try again.`))
    }
    if (!root.profiles) root.profiles = {}
    change(root.profiles)
    return { file, before, after: JSON.stringify(root, null, 2) }
  }

  commit(plans, finish = () => {}) {
    const d = this.disk, saved = []
    try {
      for (const plan of plans) {
        const { file, before, after } = plan
        if (d.read(file) !== before) throw new Problem(T('Launcher zmienił listę. Zamknij go i spróbuj ponownie.', 'The profile list changed. Close the launcher and try again.'))
        d.write(file + '.krs-kopia', before)
        d.write(file, after)
        saved.push(plan)
      }
      finish()
    } catch (e) {
      for (const plan of saved.reverse()) if (d.read(plan.file) === plan.after) d.write(plan.file, plan.before)
      throw e
    }
  }
}

// ------------------------------------------------------------------ tylko macOS

function macDisk() {
  const fm = $.NSFileManager.defaultManager, sure = (ok, what) => { if (!ok) throw new Error(what) }
  ObjC.bindFunction('CC_SHA256', ['void *', ['void *', 'unsigned int', 'void *']])
  ObjC.bindFunction('open', ['int', ['char *', 'int']])
  ObjC.bindFunction('flock', ['int', ['int', 'int']])
  ObjC.bindFunction('close', ['int', ['int']])
  return {
    // All copies use the same directory descriptor lock. Closing it (even on exit) releases it.
    exclusive: (folder, work) => {
      const O_DIRECTORY = 0x100000, LOCK_EX = 2, LOCK_NB = 4
      const fd = $.open(folder, O_DIRECTORY)
      if (fd < 0) throw new Problem(T('Nie można otworzyć folderu Minecrafta.', 'Could not open the Minecraft folder.'))
      try {
        if ($.flock(fd, LOCK_EX | LOCK_NB) !== 0) {
          throw new Problem(T('Nie można zablokować folderu gry. Sprawdź, czy inny instalator już nie działa.', 'Cannot lock the game folder. Check for another installer.'))
        }
        return work()
      } finally { $.close(fd) }
    },
    checksum: file => {
      const a = fm.attributesOfItemAtPathError(file, null)
      if (a.isNil() || ObjC.unwrap(a.objectForKey($.NSFileType)) !== 'NSFileTypeRegular' || Number(ObjC.unwrap(a.objectForKey($.NSFileSize))) > (64 << 20)) return null
      const data = $.NSData.dataWithContentsOfFileOptionsError(file, $.NSDataReadingMappedIfSafe, null)
      if (data.isNil() || !data.length || data.length > (64 << 20)) return null
      const hash = $.NSMutableData.dataWithLength(32)
      $.CC_SHA256(data.bytes, data.length, hash.mutableBytes)
      return ObjC.unwrap(hash.base64EncodedStringWithOptions(0))
    },
    token: () => ObjC.unwrap($.NSUUID.UUID.UUIDString),
    exists: f => fm.fileExistsAtPath(f),
    regular: (f, max = 16 << 20) => {
      const a = fm.attributesOfItemAtPathError(f, null)
      return !a.isNil() && ObjC.unwrap(a.objectForKey($.NSFileType)) === 'NSFileTypeRegular' && Number(ObjC.unwrap(a.objectForKey($.NSFileSize))) <= max
    },
    link: f => {
      const a = fm.attributesOfItemAtPathError(f, null)
      return !a.isNil() && ObjC.unwrap(a.objectForKey($.NSFileType)) === 'NSFileTypeSymbolicLink'
    },
    read: f => {
      const a = fm.attributesOfItemAtPathError(f, null)
      sure(!a.isNil() && ObjC.unwrap(a.objectForKey($.NSFileType)) === 'NSFileTypeRegular' && Number(ObjC.unwrap(a.objectForKey($.NSFileSize))) <= (16 << 20), f)
      const s = $.NSString.stringWithContentsOfFileEncodingError(f, $.NSUTF8StringEncoding, null)
      sure(!s.isNil(), f)
      return ObjC.unwrap(s)
    },
    write: (f, s) => sure($(s).writeToFileAtomicallyEncodingError(f, true, $.NSUTF8StringEncoding, null), f),
    list: f => {
      const names = fm.contentsOfDirectoryAtPathError(f, null)
      sure(!names.isNil(), f)
      return ObjC.deepUnwrap(names)
    },
    copy: (a, b) => sure(fm.copyItemAtPathToPathError(a, b, null), b),
    move: (a, b) => sure(fm.moveItemAtPathToPathError(a, b, null), b),
    remove: f => { if (fm.fileExistsAtPath(f)) sure(fm.removeItemAtPathError(f, null), f) },
    folder: f => sure(fm.createDirectoryAtPathWithIntermediateDirectoriesAttributesError(f, true, $.NSDictionary.alloc.init, null), f),
  }
}

function run(argv) {
  ObjC.import('Foundation')
  ObjC.import('AppKit')
  const here = argv[0], disk = macDisk(), app = Application.currentApplication(), launcher = 'com.mojang.minecraftlauncher'
  app.includeStandardAdditions = true
  const meta = JSON.parse(disk.read(`${here}/wersja.json`)), support = ObjC.unwrap($.NSHomeDirectory()) + '/Library/Application Support'
  const work = new Work(disk, `${here}/wersja/${meta.wersja}`, meta, `${support}/minecraft`, `${support}/KRS Visuals`, Number(ObjC.unwrap($.NSProcessInfo.processInfo.physicalMemory)) / 1073741824)
  polish = work.chosen === null ? /^pl/i.test(ObjC.unwrap($.NSLocale.preferredLanguages.objectAtIndex(0))) : work.chosen

  /** Przycisk, który kliknął gracz; Escape znaczy ten, który zamyka. */
  const ask = (words, buttons, close) => {
    $.NSApplication.sharedApplication.activateIgnoringOtherApps(true)
    try { return app.displayDialog(words, { withTitle: 'KRS Visuals', buttons, defaultButton: buttons.length, cancelButton: close, withIcon: Path(`${here}/ikona.icns`) }).buttonReturned } catch (e) {
      if (e.errorNumber === -128) return close
      throw e
    }
  }
  const open = () => { const a = $.NSRunningApplication.runningApplicationsWithBundleIdentifier(launcher); return a.count > 0 ? a : null }
  /** Otwarty launcher nadpisałby swoją listę przy zamykaniu. */
  const closed = () => {
    for (let again = false; ; again = true) {
      const a = open()
      if (!a) return true
      const yes = again ? T('Spróbuj ponownie', 'Try again') : T('Zamknij go i kontynuuj', 'Close it and continue'), back = T('Wróć', 'Back')
      if (ask(again ? T('Launcher nadal działa. Zamknij go sam (Cmd + Q) i spróbuj ponownie.', 'The launcher is still running. Close it yourself (Cmd + Q) and try again.')
        : T('Launcher Minecrafta jest otwarty. Trzeba go zamknąć, żeby zobaczył zmianę.', 'The Minecraft Launcher is open. It has to be closed to notice the change.'), [back, yes], back) === back) return false
      for (let i = 0; i < a.count; i++) a.objectAtIndex(i).terminate
      for (let i = 0; i < 50 && open(); i++) delay(0.2)
    }
  }

  for (;;) try {
    const there = work.installed, quit = T('Zamknij', 'Close'), other = T('English', 'Polski'), off = T('Odinstaluj', 'Uninstall'), go = there ? T('Zaktualizuj', 'Update') : T('Zainstaluj', 'Install')
    const answer = ask((there ? T(`KRS Visuals już tu jest.\n\nZainstaluję wersję ${meta.mod}. Twoje światy, ustawienia i dołożone mody zostają.`, `KRS Visuals is already here.\n\nThis will install version ${meta.mod}. Your worlds, settings and added mods stay.`)
      : T(`„${meta.wersja}” pojawi się w launcherze Minecrafta, na liście obok Graj. Twoje inne wersje zostają bez zmian.`, `“${meta.wersja}” will appear in the Minecraft Launcher, in the list next to Play. Your other versions stay as they are.`))
      + '\n\n' + T('Nieoficjalny projekt, niezwiązany z Mojang ani Microsoft.', 'Unofficial project, not affiliated with Mojang or Microsoft.'),
      [quit, there ? off : other, go], quit) // kto już ma KRS Visuals, język zmienia w grze
    if (answer === other) { polish = !polish; continue }
    if (answer === off) {
      const back = T('Wróć', 'Back')
      if (ask(T('Odinstalować KRS Visuals?\n\nZniknie z listy w launcherze. Światy i ustawienia zostaną w folderze „KRS Visuals”.', 'Uninstall KRS Visuals?\n\nIt will disappear from the launcher. Your worlds and settings will stay in the “KRS Visuals” folder.'), [back, off], back) === back || !closed()) continue
      work.uninstall()
      ask(T('Odinstalowane. Twoje inne wersje Minecrafta działają jak wcześniej.', 'Uninstalled. Your other Minecraft versions work as before.'), [quit], quit)
      return
    }
    if (answer !== go) return
    const speed = T('Mody na płynność (Sodium, Lithium, FerriteCore, ImmediatelyFast)', 'Performance mods (Sodium, Lithium, FerriteCore, ImmediatelyFast)'), voice = T('Czat głosowy (Simple Voice Chat, autor: henkelmax)', 'Voice chat (Simple Voice Chat by henkelmax)'), copy = T('Skopiuj serwery i ustawienia ze zwykłego Minecrafta', 'Copy servers and settings from your regular Minecraft')
    const all = [speed, voice].concat(work.canCopy ? [copy] : [])
    const picked = app.chooseFromList(all, { withTitle: 'KRS Visuals', withPrompt: T('Co dodać? Z klawiszem Cmd zaznaczysz albo odznaczysz jedną rzecz.', 'What to add? Hold Cmd to select or clear one item.'),
      defaultItems: all.filter(x => !there || x === speed && work.has(SODIUM) || x === voice && work.has(VOICE)), okButtonName: go, cancelButtonName: T('Wróć', 'Back'), multipleSelectionsAllowed: true, emptySelectionAllowed: true })
    if (picked === false || !closed()) continue
    work.speed = picked.includes(speed)
    work.voice = picked.includes(voice)
    work.copy = picked.includes(copy)
    work.language = T('pl', 'en')
    work.install()
    if (ask(T('Gotowe!\n\nW launcherze wybierz „KRS Visuals” obok przycisku Graj. Launcher zapyta o zmodyfikowaną wersję, bo tak robi przy każdym modzie: kliknij Graj.\n\nW grze prawy Shift otwiera menu efektów.',
      'All done!\n\nIn the launcher, pick “KRS Visuals” next to the Play button. The launcher will warn you about a modified version, as it does with every mod: click Play.\n\nIn the game, Right Shift opens the effects menu.'), [quit, T('Otwórz launcher', 'Open the launcher')], quit) !== quit)
      app.doShellScript(`/usr/bin/open -b ${launcher}`)
    return
  } catch (e) {
    if (e.errorNumber === -128) return
    const quit = T('Zamknij', 'Close')
    if (ask(T('Nie udało się.\n\n', 'That did not work.\n\n') + (e instanceof Problem ? e.message : T('Błąd: ', 'Error: ') + e.message), [quit, T('Spróbuj ponownie', 'Try again')], quit) === quit) return
  }
}

if (typeof module !== 'undefined') module.exports = { Work, Problem, speak: pl => { polish = pl } }
