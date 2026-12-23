"""Checks finished clips: decoding, 60 fps, frames that stand still, the seam of the loop, names used by the website."""
import subprocess, sys, os, re
import numpy as np
O, SITE = sys.argv[1], sys.argv[2]
def frames(f):
    p = subprocess.run(['ffmpeg', '-v', 'error', '-i', f, '-vf', 'scale=480:-2:flags=area,format=gray', '-f', 'rawvideo', '-'], capture_output=True)
    return p.stdout, p.stderr.decode()
bad = 0
for d in ('v', 'telefon', 'pelna-jakosc'):
    for n in sorted(os.listdir(f'{O}/{d}')):
        if not n.endswith('.mp4'): continue
        f = f'{O}/{d}/{n}'
        t = subprocess.run(['ffmpeg', '-i', f], capture_output=True, text=True).stderr
        w, h = map(int, re.search(r', (\d{3,5})x(\d{3,5})', t).groups())
        raw, err = frames(f)
        hh = round(h * 480 / w / 2) * 2
        a = np.frombuffer(raw, np.uint8); k = a.size // (480 * hh) if a.size % (480 * hh) == 0 else 0
        if not k:
            for hh in (hh - 2, hh + 2):
                if a.size % (480 * hh) == 0: k = a.size // (480 * hh); break
        a = a.reshape(k, hh, 480).astype(np.int16)
        step = np.abs(np.diff(a, axis=0)).mean((1, 2)); seam = np.abs(a[0] - a[-1]).mean()
        still = int((step < 0.002).sum())
        ok = not err and '60 fps' in t and 'bt709/bt709/bt709' in t.replace('bt709,', 'bt709/bt709/bt709,') and seam <= max(1.0, np.percentile(step, 99) * 1.6)
        if d == 'v' or not ok: print(f'{"ok " if ok else "ZLE"} {d}/{n} {w}x{h} {k} kl. ruch {np.median(step):.2f} max {step.max():.2f} laczenie {seam:.2f} stojace {still} {err[:80]}')
        bad += not ok
site = {x for x in os.listdir(SITE) if x.endswith(('.mp4', '.jpg'))}; mine = set(os.listdir(f'{O}/v'))
print('brak wzgledem strony:', sorted(site - mine), '| dodatkowe:', sorted(mine - site), '| zle:', bad)
