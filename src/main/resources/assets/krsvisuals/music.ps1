# KRS Visuals: tells the game what the Windows media panel shows (title, artist, time, cover) and presses its buttons when the player asks.
# It also plays the files of the player that is built into the mod.
# Ends together with the game. One line per reading: STATE, seconds, length, title, artist (texts in base64).
param([int]$game)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing
# the part that has to be quick: commands from the game, and how loud the bass, the treble and the whole music are right now.
# The sound is measured in memory and thrown away at once; only a few numbers leave this process. The game's own sounds are left out.
Add-Type -TypeDefinition @'
using System; using System.Collections.Concurrent; using System.Globalization; using System.IO; using System.Runtime.InteropServices; using System.Threading;
[ComImport, Guid("94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)] public interface IAgile {}
[ComImport, Guid("72A22D78-CDE4-431D-B8CC-843A71199B6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
public interface IActivation { void GetActivateResult([MarshalAs(UnmanagedType.Error)] out int hr, [MarshalAs(UnmanagedType.IUnknown)] out object it); }
[ComImport, Guid("41D949AB-9862-444A-80F6-C261334DA5EB"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
public interface IActivated { void ActivateCompleted(IActivation op); }
[ComImport, Guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
public interface IClient {
  void Initialize(int share, uint flags, long buffer, long period, IntPtr format, IntPtr session); void GetBufferSize(out uint n); void GetStreamLatency(out long n);
  void GetCurrentPadding(out uint n); void IsFormatSupported(int share, IntPtr f, IntPtr closest); void GetMixFormat(out IntPtr f); void GetDevicePeriod(out long a, out long b);
  void Start(); void Stop(); void Reset(); void SetEventHandle(IntPtr h); void GetService([MarshalAs(UnmanagedType.LPStruct)] Guid id, [MarshalAs(UnmanagedType.IUnknown)] out object it); }
[ComImport, Guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
public interface ICapture { void GetBuffer(out IntPtr data, out uint frames, out uint flags, out ulong a, out ulong b); void ReleaseBuffer(uint frames); void GetNextPacketSize(out uint n); }
public class Done : IActivated, IAgile { public ManualResetEvent Ready = new ManualResetEvent(false); public void ActivateCompleted(IActivation op) { Ready.Set(); } }
// Hears the tune: 49 narrow filters, one for each semitone from C3 to C7. A note begins when a few of them grow and the rest do not (a drum makes them all grow).
public class Ear {
  const int N = 49, SLOW = 11025; double[] re = new double[N], im = new double[N], co = new double[N], si = new double[N], g = new double[N], m = new double[N], l = new double[N], l1 = new double[N], l2 = new double[N], flux = new double[N], chroma = new double[12];
  static readonly double[] Major = { 6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88 }, Minor = { 6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17 };
  double p1, p2, sum, top = 0.002, topFlux = 0.15; int part, kept = -1; public double Note, Pitch, Clear, Sad;
  public Ear() { for (int k = 0; k < N; k++) { double f = 440 * Math.Pow(2, (48 + k - 69) / 12.0), tau = Math.Max(0.012, 17 / (Math.PI * f)), r = Math.Exp(-1 / (tau * SLOW)), w = 2 * Math.PI * f / SLOW; co[k] = r * Math.Cos(w); si[k] = r * Math.Sin(w); g[k] = 1 - r; } }
  public void Hear(double v) {
    p1 += (v - p1) * 0.35; p2 += (p1 - p2) * 0.35; sum += p2; if (++part < 4) return;
    double x = sum / 4; sum = 0; part = 0;
    for (int k = 0; k < N; k++) { double a = re[k] * co[k] - im[k] * si[k] + x * g[k]; im[k] = re[k] * si[k] + im[k] * co[k]; re[k] = a; }
  }
  // once in 20 ms
  public void Think() {
    double most = 0, all = 0, best = 0; int at = 0;
    for (int k = 0; k < N; k++) { m[k] = Math.Sqrt(re[k] * re[k] + im[k] * im[k]); most = Math.Max(most, m[k]); all += m[k]; }
    top = Math.Max(Math.Max(most, 0.0008), top * 0.9985);
    for (int k = 0; k < N; k++) { double now = Math.Log(1 + 30 * m[k] / top); flux[k] = Math.Max(0, now - Math.Max(l1[k], l2[k])) ; l2[k] = l1[k]; l1[k] = l[k]; l[k] = now; chroma[k % 12] = chroma[k % 12] * 0.9992 + (m[k] / top) * (m[k] / top); }
    for (int k = 0; k < N; k++) {
      double s = m[k] + (k + 12 < N ? 0.5 * m[k + 12] : 0) + (k + 19 < N ? 0.3 * m[k + 19] : 0); s *= 0.75 + 0.5 * k / N; if (kept >= 0) s *= 1 - 0.3 * Math.Min(1, Math.Abs(k - kept) / 14.0);
      if (s > best) { best = s; at = k; } }
    Clear = all > 0 && most > top * 0.05 ? Math.Min(1, Math.Max(0, (most * N / all - 1.5) / 7)) : 0; if (Clear > 0.05) kept = at; Pitch = Math.Max(0, kept);
    var f = (double[])flux.Clone(); Array.Sort(f); double few = (f[N - 1] + f[N - 2] + f[N - 3]) / 3, rest = f[N / 2];
    double n = Math.Max(0, few - 2.2 * rest) * (most > top * 0.05 ? 1 : 0); topFlux = Math.Max(Math.Max(n, 0.15), topFlux * 0.9975); Note = n / topFlux;
    double hi = -9, lo = -9; for (int k = 0; k < 12; k++) { hi = Math.Max(hi, Alike(Major, k)); lo = Math.Max(lo, Alike(Minor, k)); } Sad = Math.Max(-1, Math.Min(1, (lo - hi) * 5));
  }
  double Alike(double[] key, int from) {
    double a = 0, b = 0, ab = 0, aa = 0, bb = 0; for (int i = 0; i < 12; i++) { a += key[i] / 12; b += chroma[i] / 12; }
    for (int i = 0; i < 12; i++) { double x = key[i] - a, y = chroma[(i + from) % 12] - b; ab += x * y; aa += x * x; bb += y * y; } return bb <= 0 ? 0 : ab / Math.Sqrt(aa * bb);
  }
}
public static class Krs {
  [DllImport("Mmdevapi.dll", ExactSpelling = true, PreserveSig = false)]
  static extern void ActivateAudioInterfaceAsync([MarshalAs(UnmanagedType.LPWStr)] string path, [MarshalAs(UnmanagedType.LPStruct)] Guid id, IntPtr how, IActivated done, out IActivation op);
  static BlockingCollection<string> todo = new BlockingCollection<string>(); static volatile bool listen; static int game;
  // the files are played by this very process, which Windows counts as a part of the game: then it is this process that is measured, and the volume is taken out
  public static volatile bool Own; public static volatile float Volume = 1;
  public static void Begin(int pid) {
    game = pid;
    var t = new Thread(() => { try { var r = new StreamReader(Console.OpenStandardInput()); string l; while ((l = r.ReadLine()) != null) {
      if (l == "RHYTHM 1") { if (!listen) { listen = true; var m = new Thread(Measure); m.IsBackground = true; m.SetApartmentState(ApartmentState.MTA); m.Start(); } }
      else if (l == "RHYTHM 0") listen = false; else todo.Add(l); } } catch {} });
    t.IsBackground = true; t.Start();
  }
  public static string Next(int ms) { string s; return todo.TryTake(out s, ms) ? s : null; }
  static void Measure() {
    while (listen) try { bool own = Own;
      IntPtr who = Marshal.AllocHGlobal(12), how = Marshal.AllocHGlobal(24), f = Marshal.AllocHGlobal(18);
      Marshal.WriteInt32(who, 0, 1); Marshal.WriteInt32(who, 4, own ? System.Diagnostics.Process.GetCurrentProcess().Id : game); Marshal.WriteInt32(who, 8, own ? 0 : 1); // only this process, or everything but the game
      for (int i = 0; i < 24; i += 4) Marshal.WriteInt32(how, i, 0);
      Marshal.WriteInt16(how, 0, 65); Marshal.WriteInt32(how, 8, 12); Marshal.WriteIntPtr(how, 16, who);
      var done = new Done(); IActivation op; ActivateAudioInterfaceAsync("VAD\\Process_Loopback", typeof(IClient).GUID, how, done, out op);
      if (!done.Ready.WaitOne(4000)) throw new Exception("no answer");
      int hr; object o; op.GetActivateResult(out hr, out o); Marshal.ThrowExceptionForHR(hr);
      var c = (IClient)o; const int rate = 44100;
      Marshal.WriteInt16(f, 0, 1); Marshal.WriteInt16(f, 2, 2); Marshal.WriteInt32(f, 4, rate); Marshal.WriteInt32(f, 8, rate * 4); Marshal.WriteInt16(f, 12, 4); Marshal.WriteInt16(f, 14, 16); Marshal.WriteInt16(f, 16, 0);
      var tick = new AutoResetEvent(false);
      c.Initialize(0, 0x20000 | 0x40000, 200000, 0, f, IntPtr.Zero); c.SetEventHandle(tick.SafeWaitHandle.DangerousGetHandle());
      object s; c.GetService(typeof(ICapture).GUID, out s); var cap = (ICapture)s; c.Start();
      double k = 1 - Math.Exp(-2 * Math.PI * 130 / rate), k2 = 1 - Math.Exp(-2 * Math.PI * 2500 / rate), a = 0, b = 0, h = 0, bass = 0, all = 0, high = 0, topBass = 0.02, topAll = 0.05, topHigh = 0.01; int n = 0; var buf = new short[0]; var ear = new Ear();
      while (listen && own == Own) {
        if (!tick.WaitOne(200)) { Say(0, 0, 0, 0, 0, 0, 0); continue; }
        uint size; for (cap.GetNextPacketSize(out size); size > 0; cap.GetNextPacketSize(out size)) {
          IntPtr data; uint frames, flags; ulong x, y; cap.GetBuffer(out data, out frames, out flags, out x, out y);
          int len = (int)frames * 2; if (buf.Length < len) buf = new short[len];
          if ((flags & 2) != 0) Array.Clear(buf, 0, len); else Marshal.Copy(data, buf, 0, len);
          cap.ReleaseBuffer(frames);
          for (int i = 0; i < len; i += 2) {
            double v = (buf[i] + buf[i + 1]) / 65536.0; if (own) v /= Math.Max(0.02, Volume); a += (v - a) * k; b += (a - b) * k; h += (v - h) * k2; bass += b * b; all += v * v; high += (v - h) * (v - h); ear.Hear(v);
            if (++n < 882) continue;
            bass = Math.Sqrt(bass / n); all = Math.Sqrt(all / n); high = Math.Sqrt(high / n);
            topBass = Math.Max(Math.Max(bass, 0.015), topBass * 0.998); topAll = Math.Max(Math.Max(all, 0.04), topAll * 0.998); topHigh = Math.Max(Math.Max(high, 0.004), topHigh * 0.998);
            ear.Think(); Say(bass / topBass, all / topAll, high / topHigh, ear.Note, ear.Pitch, ear.Clear, ear.Sad); bass = all = high = 0; n = 0;
          }
        }
      }
      c.Stop();
    } catch (Exception e) { listen = false; Console.Out.WriteLine("QUIET\t" + e.Message.Replace('\n', ' ').Replace('\r', ' ').Replace('\t', ' ')); Console.Out.Flush(); }
  }
  static void Say(params double[] v) { Console.Out.WriteLine("BEAT\t" + string.Join("\t", Array.ConvertAll(v, x => x.ToString("F3", CultureInfo.InvariantCulture)))); Console.Out.Flush(); }
}
'@
[Krs]::Begin($game)
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
# called by reflection: PowerShell does not recognise the type of the stream by itself
$asStream = ([System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsStreamForRead' -and $_.GetParameters().Count -eq 1 })[0]
function Wait-Op($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); if ($t.Wait(4000)) { $t.Result } }
function ConvertTo-B64([string]$s) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($s)) }
$managerType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$playerType = [Windows.Media.Playback.MediaPlayer, Windows.Media, ContentType = WindowsRuntime]
$sourceType = [Windows.Media.Core.MediaSource, Windows.Media, ContentType = WindowsRuntime]
$fileType = [Windows.Storage.StorageFile, Windows.Storage, ContentType = WindowsRuntime]
$manager = Wait-Op ($managerType::RequestAsync()) $managerType
$inv = [Globalization.CultureInfo]::InvariantCulture
$mine = $null; $mineTitle = ''; $mineArtist = ''; $mineTold = $true; $mineFrom = 0
$covered = ''; $tried = ''; $tries = 0; $command = $null
# the player may choose where the music comes from: youtube (anything but the Spotify program) or spotify (its program, or its page in a browser)
$prefer = 'any'; $carryOn = $false; $jump = $null
function Test-Source($s) {
    $id = "$($s.SourceAppUserModelId)"
    if ($prefer -eq 'spotify') { return $id -match 'spotify' }
    if ($prefer -eq 'youtube') { return $id -notmatch 'spotify' }
    $true
}
function Test-Playing($s) { "$($s.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing' }
while (Get-Process -Id $game -ErrorAction SilentlyContinue) {
    try {
        if ($command -match '^(OPEN|SEEK|VOLUME|STOP|SOURCE)\b') {
            $part = $command -split ' '; $command = $null
            switch ($part[0]) {
                'OPEN' {
                    # two songs at once would be noise: the other player is paused when the first own song starts
                    if ($null -eq $mine) { try { foreach ($s in $manager.GetSessions()) { if ("$($s.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing') { [void](Wait-Op ($s.TryPauseAsync()) ([bool])) } } } catch { } }
                    if ($null -eq $mine) { $mine = New-Object $playerType.FullName; $mine.CommandManager.IsEnabled = $false; $mine.Volume = [Krs]::Volume }
                    $words = $part[1..3] | ForEach-Object { if ($_ -eq '-') { '' } else { [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($_)) } }
                    $mineTitle = ConvertTo-B64 $words[1]; $mineArtist = ConvertTo-B64 $words[2]; $mineFrom = [double]::Parse($part[4], $inv); $mineTold = $false; $mineAt = Get-Date
                    # by the path itself: an address would stumble over '#' and '%' in names
                    try {
                        $file = Wait-Op ($fileType::GetFileFromPathAsync($words[0])) $fileType
                        $mine.Source = $sourceType::CreateFromStorageFile($file); $mine.Play(); [Krs]::Own = $true
                    } catch { $mine.Source = $null; $mineAt = [datetime]::MinValue } # reported as BAD below
                }
                'SEEK' { if ($mine) { $mine.PlaybackSession.Position = [TimeSpan]::FromSeconds([double]::Parse($part[1], $inv)) } else { $jump = [double]::Parse($part[1], $inv) } }
                'VOLUME' { $part1 = [int]$part[1] / 100; [Krs]::Volume = $part1 * $part1; if ($mine) { $mine.Volume = [Krs]::Volume } }
                'STOP' { if ($mine) { $mine.Pause(); $mine.Dispose(); $mine = $null }; [Krs]::Own = $false; $covered = ''; $tried = '' }
                'SOURCE' { $prefer = $part[1]; $carryOn = $part[2] -eq '1' }
            }
        }
        if ($mine) {
            $now = $mine.PlaybackSession; $state = "$($now.PlaybackState)"; $len = $now.NaturalDuration.TotalSeconds; $pos = $now.Position.TotalSeconds
            if ($command -eq 'TOGGLE') { if ($state -eq 'Paused') { $mine.Play(); $state = 'Playing' } else { $mine.Pause(); $state = 'Paused' } }
            $command = $null
            if ($mineFrom -gt 0 -and $len -gt 0) { $now.Position = [TimeSpan]::FromSeconds($mineFrom); $pos = $mineFrom; $mineFrom = 0 }
            if (-not $mineTold -and $len -gt 0 -and $state -eq 'Paused' -and $pos -ge $len - 0.25) { $mineTold = $true; [Console]::Out.WriteLine('ENDED') }
            elseif (-not $mineTold -and $len -le 0 -and ((Get-Date) - $mineAt).TotalSeconds -gt 4) { $mineTold = $true; [Console]::Out.WriteLine('BAD') }
            elseif ($len -gt 0) {
                $word = 'PLAYING'; if ($state -eq 'Paused') { $word = 'PAUSED' }
                [Console]::Out.WriteLine([string]::Join("`t", @($word, $pos.ToString('F3', $inv), $len.ToString('F3', $inv), $mineTitle, $mineArtist, 'OWN')))
            }
            [Console]::Out.Flush()
            $command = [Krs]::Next(150)
            continue
        }
        $session = $null
        $all = @($manager.GetSessions())
        if ($carryOn) {
            # moved to another source: the music goes on there, and stops where it was
            $carryOn = $false
            $fits = @($all | Where-Object { Test-Source $_ })
            if ($fits.Count -gt 0) {
                foreach ($s in $all) { if (-not (Test-Source $s) -and (Test-Playing $s)) { [void](Wait-Op ($s.TryPauseAsync()) ([bool])) } }
                if (@($fits | Where-Object { Test-Playing $_ }).Count -eq 0) { [void](Wait-Op ($fits[0].TryPlayAsync()) ([bool])) }
            }
        }
        foreach ($s in $all) { if ((Test-Source $s) -and (Test-Playing $s)) { $session = $s; break } }
        if ($null -eq $session) { foreach ($s in $all) { if (Test-Playing $s) { $session = $s; break } } }
        if ($null -eq $session) { foreach ($s in $all) { if (Test-Source $s) { $session = $s; break } } }
        if ($null -eq $session) { $session = $manager.GetCurrentSession() }
        if ($null -eq $session) { [Console]::Out.WriteLine('NONE') }
        else {
            switch ($command) {
                'TOGGLE' { [void](Wait-Op ($session.TryTogglePlayPauseAsync()) ([bool])) }
                'NEXT' { [void](Wait-Op ($session.TrySkipNextAsync()) ([bool])) }
                'BACK' { [void](Wait-Op ($session.TrySkipPreviousAsync()) ([bool])) }
            }
            if ($null -ne $jump) { [void](Wait-Op ($session.TryChangePlaybackPositionAsync([long]($jump * 10000000))) ([bool])); $jump = $null }
            $info = $session.GetPlaybackInfo(); $line = $session.GetTimelineProperties()
            $p = Wait-Op ($session.TryGetMediaPropertiesAsync()) $propsType
            $playing = "$($info.PlaybackStatus)" -eq 'Playing'
            $pos = $line.Position.TotalSeconds; $len = ($line.EndTime - $line.StartTime).TotalSeconds
            # players report the time now and then; the rest is counted from that moment
            $age = ([DateTimeOffset]::Now - $line.LastUpdatedTime).TotalSeconds
            if ($playing -and $len -gt 0 -and $age -gt 0 -and $age -lt 36000) { $rate = 1; if ($info.PlaybackRate) { $rate = $info.PlaybackRate }; $pos += $age * $rate }
            $state = 'PAUSED'; if ($playing) { $state = 'PLAYING' }
            [Console]::Out.WriteLine([string]::Join("`t", @($state, $pos.ToString('F3', $inv), $len.ToString('F3', $inv), (ConvertTo-B64 $p.Title), (ConvertTo-B64 $p.Artist), (ConvertTo-B64 $session.SourceAppUserModelId))))
            $key = "$($p.Title)|$($p.Artist)"
            if ($key -ne $tried) { $tried = $key; $tries = 0 } # a song without a cover must not use up the tries of the next one
            if ($key -ne $covered -and $tries -lt 8) {
                $tries++
                if ($null -ne $p.Thumbnail) {
                    $in = Wait-Op ($p.Thumbnail.OpenReadAsync()) $streamType
                    $net = $asStream.Invoke($null, @($in))
                    $img = [Drawing.Image]::FromStream($net); $side = [Math]::Min($img.Width, $img.Height)
                    $small = New-Object Drawing.Bitmap 96, 96; $g = [Drawing.Graphics]::FromImage($small); $g.InterpolationMode = 'HighQualityBicubic'
                    $g.DrawImage($img, (New-Object Drawing.Rectangle 0, 0, 96, 96), (New-Object Drawing.Rectangle (($img.Width - $side) / 2), (($img.Height - $side) / 2), $side, $side), 'Pixel')
                    $out = New-Object IO.MemoryStream; $small.Save($out, [Drawing.Imaging.ImageFormat]::Png)
                    [Console]::Out.WriteLine("COVER`t" + [Convert]::ToBase64String($out.ToArray()))
                    $g.Dispose(); $small.Dispose(); $img.Dispose(); $net.Dispose()
                    $covered = $key
                }
            }
        }
    }
    catch { [Console]::Out.WriteLine('ERROR') }
    [Console]::Out.Flush()
    $command = [Krs]::Next(400)
}
