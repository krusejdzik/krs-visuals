// KRS Visuals, macOS: tells the game what the system shows as playing (Music, Spotify, a browser) and presses its buttons when the player asks.
// It also plays the files of the player that is built into the mod. Run by the system's own osascript; ends together with the game.
// One line per reading, as in music.ps1: STATE, seconds, length, title, artist, program (texts in base64). Commands come in a file, one per line.
ObjC.import('Foundation')
ObjC.import('AppKit')
ObjC.import('AVFoundation')

const INFO = 'kMRMediaRemoteNowPlayingInfo', APPS = { 'com.apple.Music': 'Music', 'com.spotify.client': 'Spotify' }
let Remote = null, Control = null, mine = null, words = ['', ''], startAt = 0, paused = false, volume = 1, wish = null, covered = ''

const text = s => ObjC.unwrap($(String(s || '')).dataUsingEncoding($.NSUTF8StringEncoding).base64EncodedStringWithOptions(0))
const plain = s => s === '-' ? '' : ObjC.unwrap($.NSString.alloc.initWithDataEncoding($.NSData.alloc.initWithBase64EncodedStringOptions(s, 0), $.NSUTF8StringEncoding))
const say = (...what) => $.NSFileHandle.fileHandleWithStandardOutput.writeData($(what.join('\t') + '\n').dataUsingEncoding($.NSUTF8StringEncoding))
const reading = (on, at, long, title, artist, from) => say(on ? 'PLAYING' : 'PAUSED', Math.max(0, at).toFixed(3), Math.max(0, long).toFixed(3), title, artist, from)

/** What the system shows on its own "Now Playing" panel. Since macOS 15.4 only its own programs may ask, and osascript is one. */
function system() {
  const item = Remote.localNowPlayingItem
  if (!item || item.isNil()) return null
  const info = item.nowPlayingInfo
  if (!info || info.isNil()) return null
  const get = k => { const v = info.valueForKey(INFO + k); return !v || v.isNil() ? undefined : ObjC.unwrap(v) }
  const title = get('Title')
  if (!title) return null
  let app = ''
  try { app = ObjC.unwrap(Remote.localNowPlayingPlayerPath.client.bundleIdentifier) || '' } catch (e) {}
  let rate = get('PlaybackRate')
  if (rate === undefined) try { rate = Remote.localIsPlaying ? 1 : 0 } catch (e) { rate = 1 }
  let long = Number(get('Duration')) || 0, at = get('ElapsedTime')
  const when = get('Timestamp')
  if (at === undefined) { try { at = Number(item.metadata.calculatedPlaybackPosition) || 0 } catch (e) { at = 0 } }
  // players report the time now and then; the rest is counted from that moment
  else if (rate > 0 && when instanceof Date) { const age = (Date.now() - when.getTime()) / 1000; if (age > 0 && age < 36000) at += age * rate }
  if (long > 0) at = Math.min(at, long)
  return { title, artist: get('Artist') || '', on: rate > 0, at, long, app }
}

/** An older system without that panel: the two programs are asked themselves, and only when they are open. */
function asked() {
  let best = null
  for (const id in APPS) try {
    const a = Application(id)
    if (!a.running()) continue
    const state = a.playerState(), t = a.currentTrack
    if (state === 'stopped') continue
    const now = { title: t.name(), artist: t.artist(), on: state === 'playing', at: a.playerPosition(), long: t.duration() / (id === 'com.apple.Music' ? 1 : 1000), app: id }
    if (now.on) return now
    best = best || now
  } catch (e) {}
  return best
}

const playing = () => Remote ? system() : asked()

/** The buttons of the panel. Some versions of the system ignore them; then the program itself is asked, if it is one that can be. */
function press(button, now) {
  if (!now) return
  if (Control) try {
    Control.localRouteController.sendCommandOptionsCompletion({ TOGGLE: 2, NEXT: 4, BACK: 5 }[button], $.NSDictionary.alloc.init, null)
    wish = { button, title: now.title, on: now.on, at: now.at, since: Date.now(), app: now.app }
    return
  } catch (e) {}
  direct(button, now.app)
}
function direct(button, app) {
  if (!APPS[app]) return
  const a = Application(app)
  if (button === 'TOGGLE') a.playpause()
  else if (button === 'NEXT') a.nextTrack()
  else a.previousTrack()
}
function check(now) {
  if (!wish || Date.now() - wish.since < 900) return
  const w = wish, due = w.at + (w.on ? (Date.now() - w.since) / 1000 : 0)
  wish = null
  if (now && now.title === w.title && now.on === w.on && Math.abs(now.at - due) < 1.5) direct(w.button, w.app)
}

function open(path, title, artist, from) {
  // two songs at once would be noise: the other player is paused when the first own song starts
  if (!mine) try { const now = playing(); if (now && now.on) { press('TOGGLE', now); wish = null } } catch (e) {}
  if (mine) mine.stop
  words = [title, artist]
  startAt = from
  paused = false
  const p = $.AVAudioPlayer.alloc.initWithContentsOfURLError($.NSURL.fileURLWithPath(plain(path)), null)
  if (!p || p.isNil() || !(p.duration > 0)) { mine = null; say('BAD'); return }
  mine = p
  mine.volume = volume
  if (startAt > 0) mine.currentTime = startAt
  mine.play
}

function command(line) {
  const c = line.split(' ')
  switch (c[0]) {
    case 'OPEN': open(c[1], text(plain(c[2])), text(plain(c[3])), Number(c[4]) || 0); break
    case 'VOLUME': volume = Math.pow(Number(c[1]) / 100, 2); if (mine) mine.volume = volume; break
    case 'STOP': if (mine) mine.stop; mine = null; covered = ''; break
    case 'SEEK':
      if (mine) mine.currentTime = Number(c[1])
      else { const now = playing(); if (now && APPS[now.app]) Application(now.app).playerPosition = Number(c[1]) }
      break
    case 'TOGGLE':
      if (mine) { paused = !paused; if (paused) mine.pause; else mine.play; break }
    case 'NEXT': case 'BACK': if (!mine) press(c[0], playing()); break
    case 'RHYTHM': if (c[1] === '1') say('QUIET', 'macOS lets no program hear the others without a permission of its own'); break
  }
}

/** A small square picture; the system often gives none. */
function cover(now) {
  const key = now.title + '|' + now.artist
  if (key === covered || !Remote) return
  const data = Remote.localNowPlayingItem.nowPlayingInfo.valueForKey(INFO + 'ArtworkData')
  if (!data || data.isNil() || !(data.length > 0)) return
  covered = key
  const from = $.NSImage.alloc.initWithData(data), size = from.size, side = Math.min(size.width, size.height)
  const to = $.NSBitmapImageRep.alloc.initWithBitmapDataPlanesPixelsWidePixelsHighBitsPerSampleSamplesPerPixelHasAlphaIsPlanarColorSpaceNameBytesPerRowBitsPerPixel(null, 96, 96, 8, 4, true, false, $.NSDeviceRGBColorSpace, 0, 0)
  $.NSGraphicsContext.saveGraphicsState
  $.NSGraphicsContext.setCurrentContext($.NSGraphicsContext.graphicsContextWithBitmapImageRep(to))
  from.drawInRectFromRectOperationFraction($.NSMakeRect(0, 0, 96, 96), $.NSMakeRect((size.width - side) / 2, (size.height - side) / 2, side, side), $.NSCompositingOperationCopy, 1)
  $.NSGraphicsContext.restoreGraphicsState
  say('COVER', ObjC.unwrap(to.representationUsingTypeProperties($.NSBitmapImageFileTypePNG, $.NSDictionary.alloc.init).base64EncodedStringWithOptions(0)))
}

function look() {
  if (mine) {
    const on = mine.isPlaying, long = mine.duration
    if (!on && !paused) { mine = null; say('ENDED'); return }
    reading(on, mine.currentTime, long, words[0], words[1], 'OWN')
    return
  }
  const now = playing()
  check(now)
  if (!now) { say('NONE'); return }
  reading(now.on, now.at, now.long, text(now.title), text(now.artist), text(now.app))
  try { cover(now) } catch (e) { covered = now.title + '|' + now.artist }
}

function run(argv) {
  const file = argv[0], game = Number(argv[1])
  try {
    if ($.NSBundle.bundleWithPath('/System/Library/PrivateFrameworks/MediaRemote.framework').load) {
      const r = $.NSClassFromString('MRNowPlayingRequest'), c = $.NSClassFromString('MRNowPlayingController')
      if (r && !r.isNil()) Remote = r
      if (c && !c.isNil()) Control = c
    }
  } catch (e) {}
  let done = 0, wait = 0, seen = false
  for (let turn = 0; ; turn++) {
    if (turn % 20 === 0) { // writing to a game that is gone ends this program as well
      const g = $.NSRunningApplication.runningApplicationWithProcessIdentifier(game), there = !!g && !g.isNil()
      if (seen && !there) return
      seen = there
    }
    try {
      const all = ObjC.unwrap($.NSString.stringWithContentsOfFileEncodingError(file, $.NSUTF8StringEncoding, null)) || ''
      const lines = all.split('\n')
      // the last piece is empty, or a line that is still being written
      while (done < lines.length - 1) { wait = 0; const l = lines[done++]; try { command(l) } catch (e) { say('ERROR') } }
      if (--wait <= 0) { look(); wait = mine ? 1 : 3 }
    } catch (e) { say('ERROR'); wait = 3 }
    delay(0.15)
  }
}
