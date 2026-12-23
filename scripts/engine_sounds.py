"""Makes the engine sounds of the vehicles (assets/krsvisuals/sounds/ride). Everything is computed here, no recordings. Every loop closes without a click."""
import json, os
import numpy as np
import soundfile as sf

RATE, HERE = 44100, os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'krsvisuals')
rng = np.random.default_rng(5)


def noise(sec, shape):
    """Noise made from whole waves, so its end meets its beginning."""
    n = int(RATE * sec); f = np.fft.rfftfreq(n, 1 / RATE)
    s = np.fft.irfft(shape(f) * np.exp(1j * rng.uniform(0, 6.283, len(f))), n)
    return s / np.abs(s).max()


band = lambda lo, hi, k=2: lambda f: 1 / (1 + (lo / np.maximum(f, 1)) ** (2 * k)) / (1 + (f / hi) ** (2 * k))


def engine(sec, turns, fire, body, rough, seed):
    """turns = crankshaft turns in the loop, fire = strokes per two turns; each stroke a little different, as real ones are."""
    r = np.random.default_rng(seed); n = int(RATE * sec); t = np.arange(n) / n; x = np.zeros(n)
    strokes = turns * fire // 2; each = 1 + rough * r.standard_normal(fire); late = 0.05 * rough * r.standard_normal(fire)
    phase = t * strokes
    for i in range(strokes):
        d = (phase - i - late[i % fire]) % strokes
        x += each[i % fire] * np.exp(-d * 5.5) * np.sin(2 * np.pi * d * 1.5) * (d < 3)
    f = np.fft.rfftfreq(n, 1 / RATE); s = np.fft.rfft(x) * band(45, body)(f)
    for peak, wide, gain in ((180, 60, 1.2), (420, 120, 0.8), (900, 260, 0.35)): s *= 1 + gain * np.exp(-((f - peak) / wide) ** 2)
    x = np.fft.irfft(s, n); x /= np.abs(x).max()
    x = np.tanh(x * 1.8) + 0.10 * noise(sec, band(700, 3500)) * (0.5 + 0.5 * np.abs(x))
    return x


def tones(sec, parts):
    n = int(RATE * sec); t = np.arange(n) / RATE
    return sum(a * np.sin(2 * np.pi * round(f * sec) / sec * t + p) for p, (f, a) in enumerate(parts))


def save(name, x, level=0.7):
    x = x - x.mean(); x = x / np.abs(x).max() * level
    p = os.path.join(OUT, 'sounds', 'ride', name + '.ogg')
    with sf.SoundFile(p, 'w', RATE, 1, format='OGG', subtype='VORBIS') as f:
        for i in range(0, len(x), 4096): f.write(x[i:i + 4096])
    print(name, os.path.getsize(p) // 1024, 'KB')


save('motor', engine(2, 60, 4, 1500, 0.10, 1))
save('six', engine(2, 48, 6, 1900, 0.07, 2))
save('single', engine(2, 40, 2, 1300, 0.14, 3))
save('electric', tones(2, [(230, .5), (460, .28), (920, .14), (1380, .10), (2760, .05), (233, .4)]) + 0.15 * noise(2, band(300, 2500)))
save('light', tones(2, [(110, .6), (165, .35), (220, .4), (331, .2), (441, .16), (111.5, .5)]) + 0.08 * noise(2, band(900, 4000)))
wheels = noise(3, band(160, 1700, 1)); clack = np.zeros(len(wheels))
for i in range(9):
    at = int(len(wheels) * i / 9 + rng.integers(0, 3000)); m = np.arange(900); clack[at:at + 900] += (np.exp(-m / 130) * np.sin(m * 0.12))[:max(0, len(clack) - at)]
save('wheels', wheels * 0.8 + clack * 0.5)
save('snow', noise(3, band(900, 5200, 1)) * (0.8 + 0.2 * tones(3, [(1.0, 1)])))
save('wind', noise(4, band(220, 1100, 1)) * (0.75 + 0.25 * tones(4, [(0.5, 1), (0.25, .6)])))
save('thrust', noise(2, band(70, 900, 1)) + 0.25 * tones(2, [(62, 1), (93, .6)]))
save('water', engine(2, 44, 4, 900, 0.12, 4) * 0.7 + 0.6 * noise(2, band(300, 2600, 1)))
n = int(RATE * 1.5); wob = tones(1.5, [(6, 1), (10, .7)]); t = np.arange(n) / RATE
squeal = np.sin(2 * np.pi * 860 * t + 1.6 * wob) + 0.6 * np.sin(2 * np.pi * 1290 * t + 2.2 * wob)
save('skid', squeal * 0.5 + 0.9 * noise(1.5, band(700, 2600, 2)))
n = int(RATE * 1.6); t = np.arange(n) / RATE; door = np.zeros(n)
for i in range(22):
    at = int(n * 0.85 * i / 22); m = np.arange(min(2600, n - at)); door[at:at + len(m)] += np.exp(-m / 420) * (np.sin(m * 0.045) + 0.5 * np.sin(m * 0.131) + 0.3 * rng.standard_normal(len(m)))
save('door', door * np.minimum(1, (1.6 - t) * 5) + 0.25 * np.sin(2 * np.pi * 95 * t) * np.minimum(1, t * 9) * np.minimum(1, (1.6 - t) * 5))
save('rumble', noise(1.6, band(35, 260, 1)) * np.minimum(1, t * 7) * np.minimum(1, (1.6 - t) * 2.5))

names = sorted(f[:-4] for f in os.listdir(os.path.join(OUT, 'sounds', 'ride')) if f.endswith('.ogg'))
with open(os.path.join(OUT, 'sounds.json'), 'w') as f: json.dump({f'ride.{n}': {'sounds': [{'name': f'krsvisuals:ride/{n}'}]} for n in names}, f, indent=2)
