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
    this.folder = `${minecraft}/versions/${meta.wersja}`
  }
  get installed() { return this.disk.exists(`${this.folder}/${this.meta.wersja}.json`) }
  get lists() { return ['launcher_profiles.json', 'launcher_profiles_microsoft_store.json'].map(f => `${this.minecraft}/${f}`).filter(f => this.disk.exists(f)) }
  /** Pierwsza instalacja: jest skąd skopiować ustawienia i jeszcze ich nie mamy. */
  get canCopy() { return !this.disk.exists(this.game) && (this.disk.exists(`${this.minecraft}/options.txt`) || this.disk.exists(`${this.minecraft}/servers.dat`)) }
  has(mod) { return this.disk.exists(`${this.folder}/mods/${mod}`) }
  /** Język wybrany wcześniej w grze albo tutaj; null, gdy nikt nie wybierał. */
  get chosen() { const f = `${this.game}/config/krsvisuals-jezyk.txt`; return this.disk.exists(f) ? !/^\s*en/i.test(this.disk.read(f)) : null }
  own() { const d = `${this.folder}/mods`; return this.disk.exists(d) ? this.disk.list(d).filter(f => !OURS.includes(f.toLowerCase()) && !f.startsWith('.')) : [] }

  install() {
    const d = this.disk, fresh = this.folder + '.nowy', old = this.folder + '.stary'
    if (!this.lists.length) throw new Problem(T('Nie widzę launchera Minecrafta. Zainstaluj go z minecraft.net, włącz raz, zaloguj się i spróbuj ponownie.', 'Minecraft Launcher not found. Install it from minecraft.net, open it once, sign in and try again.'))
    const lists = this.lists.map(f => [f, this.parsed(f)]) // uszkodzona lista zatrzymuje pracę, zanim cokolwiek się zmieni
    d.remove(fresh)
    // przerwana kiedyś zamiana: poprzednia wersja wraca na miejsce
    if (d.exists(old) && !d.exists(this.folder)) d.move(old, this.folder)
    d.remove(old)
    d.folder(`${this.minecraft}/versions`)
    d.copy(this.pack, fresh)
    if (!this.speed) for (const m of SPEED) d.remove(`${fresh}/mods/${m}`)
    if (!this.voice) d.remove(`${fresh}/mods/${VOICE}`)
    if (d.exists(this.folder)) {
      for (const m of this.own()) d.copy(`${this.folder}/mods/${m}`, `${fresh}/mods/${m}`)
      d.move(this.folder, old)
    }
    try { d.move(fresh, this.folder) } catch (e) {
      if (d.exists(old) && !d.exists(this.folder)) d.move(old, this.folder)
      throw e
    }
    d.remove(old)
    const copy = this.copy && this.canCopy
    d.folder(this.game)
    if (copy) this.settings()
    if (this.language) { d.folder(`${this.game}/config`); d.write(`${this.game}/config/krsvisuals-jezyk.txt`, this.language) }
    for (const [f, root] of lists) this.save(f, root, p => this.entry(p))
  }

  settings() {
    const d = this.disk, options = `${this.minecraft}/options.txt`, servers = `${this.minecraft}/servers.dat`
    if (d.exists(servers)) d.copy(servers, `${this.game}/servers.dat`)
    if (!d.exists(options)) return
    // bez numeru wersji gra uznaje plik za bardzo stary i odrzuca cały; klawisze zapisane liczbami są sprzed 1.13
    const rows = d.read(options).split(/\r?\n/).filter(r => SAFE.some(s => r.startsWith(s)) && (!r.startsWith('key_') || r.includes(':key.')))
    d.write(`${this.game}/options.txt`, [`version:${this.meta.dane}`].concat(rows).join('\n') + '\n')
  }

  entry(profiles) {
    const now = new Date().toISOString(), p = profiles[ENTRY] || { created: now }
    Object.assign(p, { name: 'KRS Visuals', type: 'custom', lastUsed: now, lastVersionId: this.meta.wersja, gameDir: this.game, icon: this.meta.ikona })
    // raz i tylko na komputerze, który ma z czego dać; argumenty, które już są, należą do gracza
    if (this.memory >= 11 && !String(p.javaArgs || '').trim()) p.javaArgs = JAVA
    profiles[ENTRY] = p
  }

  uninstall() {
    const d = this.disk, lists = this.lists.map(f => [f, this.parsed(f)])
    for (const [f, root] of lists) this.save(f, root, p => { delete p[ENTRY] })
    const own = this.own()
    if (own.length) d.folder(`${this.game}/twoje-mody`)
    for (const m of own) { d.remove(`${this.game}/twoje-mody/${m}`); d.copy(`${this.folder}/mods/${m}`, `${this.game}/twoje-mody/${m}`) }
    d.remove(this.folder)
  }

  parsed(file) {
    let root = null
    try { root = JSON.parse(this.disk.read(file)) } catch (e) {}
    if (!root || typeof root !== 'object' || Array.isArray(root)) throw new Problem(T(`Lista launchera (${file.split('/').pop()}) jest uszkodzona. Włącz launcher, zamknij go i spróbuj ponownie.`, `The launcher's list (${file.split('/').pop()}) is damaged. Open the launcher, close it and try again.`))
    return root
  }
  /** Poprzednia treść zostaje obok; nowa jest zapisywana w całości albo wcale. */
  save(file, root, change) {
    if (!root.profiles || typeof root.profiles !== 'object') root.profiles = {}
    change(root.profiles)
    this.disk.remove(file + '.krs-kopia')
    this.disk.copy(file, file + '.krs-kopia')
    this.disk.write(file, JSON.stringify(root, null, 2))
  }
}

// ------------------------------------------------------------------ tylko macOS

function macDisk() {
  const fm = $.NSFileManager.defaultManager, sure = (ok, what) => { if (!ok) throw new Error(what) }
  return {
    exists: f => fm.fileExistsAtPath(f),
    read: f => { const s = $.NSString.stringWithContentsOfFileEncodingError(f, $.NSUTF8StringEncoding, null); sure(!s.isNil(), f); return ObjC.unwrap(s) },
    write: (f, s) => sure($(s).writeToFileAtomicallyEncodingError(f, true, $.NSUTF8StringEncoding, null), f),
    list: f => ObjC.deepUnwrap(fm.contentsOfDirectoryAtPathError(f, null)) || [],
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
