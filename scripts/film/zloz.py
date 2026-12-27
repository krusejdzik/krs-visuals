"""Puts the takes together: grids, seamless loops, files for the web, posters. zloz.py <in> <out> [names]"""
import subprocess, sys, os, re
A, B = sys.argv[1], sys.argv[2]
only = sys.argv[3:]
os.makedirs(B, exist_ok=True)
for d in ('v', 'telefon', 'pelna-jakosc'): os.makedirs(f'{B}/{d}', exist_ok=True)
def cells(k, names): return [f'xx-{k}-' + n.lower().replace(' ', '-') for n in names]
SETS = {  # name: (columns, cells)
 'czapki': (8, cells('czapki', ['Royal crown','Witch','Propeller','TNT','Saturn','Neon cat','Fire','Hologram'])),
 'aureole': (8, cells('aureole', ['Golden halo','Blaze rods','Amethyst','Enchanted books','Ender eyes','Flower wreath','Rain cloud','Block planets'])),
 'peleryny': (4, cells('peleryny', ['Creeper','Lava','Portal','Underwater'])),
 'aury': (4, cells('aury', ['Cherry petals','Ore orbit','Souls','Music notes','Hearts','Redstone','Bubbles','Snowstorm'])),
 'smugi': (3, cells('smugi', ['Blossom','Rainbow','Crystals','Fire','Lightning','Comet'])),
 'cele': (3, cells('cele', ['Magic circle','Orbits','Lightning cage','Flame ring','Diamond','Crown'])),
 'uderz': (4, cells('uderz', ['Sweep','Chop','Spin','Flip','Whirlwind','Hammer','Meteor','Katana'])),
 'miecz': (3, cells('miecz', ['Fire','Petals','Frost'])),
 'slady': (3, cells('slady', ['sand','snow_block','mud'])),
 'stawianie': (3, cells('stawianie', ['From pixels','Assemble','Vortex','Unfold','Jelly wave','From light'])),
 'osiem': (4, cells('osiem', ['Quad','Drift trike','BMX','Skateboard','Electric wheel','Hoverboard','Light bike','Electric scooter'])),
 'lot': (3, cells('lot', ['1','2','3'])),
 'trafienia': (8, cells('trafienia', ['Slash','Hexagons','Hearts','Emeralds','Fireworks','Coin fountain','Soul','Pixels'])),
 'pop': (2, cells('pop', ['1','2'])),
}
pets = sorted(f[:-4] for f in os.listdir(A) if f.startswith('xx-towarzysze-') and f.endswith('.mkv'))
SETS['towarzysze'] = (len(pets), pets)
POSTER = {'garaz': 4.4, 'f0': 1.9, 'f1': 1.7, 'f2': 2.9, 'f3': 1.7, 'smok': 1.7, 'ogien': 2.6, 'menu': 1, 'panel': 4.6, 'panel-en': 4.6, 'zestawy': 2.5, 'zestawy-en': 2.5, 'moja-gra': 4, 'moja-gra-en': 4, 'gracze': 3, 'zeskok-drift-coupe': 1.75, 'zeskok-motorcycle': 1.7, 'aktualizacja': 1.4, 'aktualizacja-en': 1.4, 'laczenie': 2, 'edit': 4, 'moto': 2.8}
X = 0.5
CUT = {'laczenie': 324}  # frames used; later the server that never answers is given up
def run(*a):
    r = subprocess.run(['ffmpeg', '-v', 'error', '-y', *a], capture_output=True, text=True)
    if r.returncode or r.stderr.strip(): print('BLAD', a[-1], r.stderr[:600]); sys.exit(1)
def info(f):
    t = subprocess.run(['ffmpeg', '-i', f, '-map', '0:v', '-c', 'copy', '-f', 'null', '-'], capture_output=True, text=True).stderr
    w, h = re.search(r', (\d{3,5})x(\d{3,5})', t).groups()
    return int(re.findall(r'frame=\s*(\d+)', t)[-1]), int(w), int(h)
TAGS = ['-bsf:v','h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-color_range','tv','-an','-movflags','+faststart']
def make(name, files, cols):
    src = [f'{A}/{f}.mkv' for f in files]
    n, w, h = info(src[0]); n = min(n, CUT.get(name, n)); d = n / 60; loop = d - X
    ins = [x for f in src for x in ('-i', f)]
    k = len(src); g = ''
    if k > 1:
        g = ''.join(f'[{i}:v]' for i in range(k)) + f'xstack=inputs={k}:layout=' + '|'.join(f'{i % cols * w}_{i // cols * h}' for i in range(k)) + '[a];'
        w, h = w * cols, h * -(-k // cols)
    s = 'a' if k > 1 else '0:v'
    # the end fades into the beginning, so the loop has no cut
    g += f'[{s}]split[p][q];[p]trim=start_frame=0:end_frame={round(X * 60)},setpts=PTS-STARTPTS[head];[q]trim=start_frame={round(X * 60)}:end_frame={n},setpts=PTS-STARTPTS[rest];[rest][head]xfade=transition=fade:duration={X}:offset={loop - X:.6f}[z]'
    mid = f'{B}/{name}.tmp.mkv'
    run(*ins, '-filter_complex', g, '-map', '[z]', '-r', '60', '-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '4', '-pix_fmt', 'yuv444p10le', *TAGS[:-2], mid)
    dith = 'scale=out_color_matrix=bt709:sws_dither=ed:flags=lanczos+accurate_rnd,format=yuv420p'
    run('-i', mid, '-vf', dith, '-c:v', 'libx264', '-preset', 'slower', '-crf', '15', '-profile:v', 'high', '-x264-params', 'aq-mode=3:deblock=-1,-1', *TAGS, f'{B}/pelna-jakosc/{name}.mp4')
    rate = 10 if w * h > 1.6e6 else 8
    run('-i', mid, '-vf', dith, '-c:v', 'libx264', '-preset', 'veryslow', '-crf', '22', '-maxrate', f'{rate}M', '-bufsize', f'{rate * 2}M', '-profile:v', 'high', '-g', '240', '-x264-params', 'aq-mode=3:deblock=-1,-1', *TAGS, f'{B}/v/{name}.mp4')
    small = 0.5 if w > 2000 else 1280 / w if w > 1280 else 1
    run('-i', mid, '-vf', f'scale=trunc(iw*{small}/2)*2:-2:flags=lanczos:out_color_matrix=bt709:sws_dither=ed,format=yuv420p', '-c:v', 'libx264', '-preset', 'veryslow', '-crf', '23', '-maxrate', '5M', '-bufsize', '10M', '-profile:v', 'high', '-g', '120', '-x264-params', 'aq-mode=3', *TAGS, f'{B}/telefon/{name}.mp4')
    at = max(0, POSTER.get(name, d * 0.45) - X)
    run('-ss', f'{at:.3f}', '-i', mid, '-frames:v', '1', '-vf', 'scale=out_range=pc:out_color_matrix=bt601,format=yuvj420p', '-q:v', '4', f'{B}/v/{name}.jpg')
    os.remove(mid)
    m = [os.path.getsize(f'{B}/{q}/{name}.mp4') / 1e6 for q in ('pelna-jakosc', 'v', 'telefon')]
    print(f'{name}: {w}x{h} {info(f"{B}/v/{name}.mp4")[0]} kl. | pelna {m[0]:.1f} MB, strona {m[1]:.1f} MB, telefon {m[2]:.1f} MB', flush=True)
singles = [f[:-4] for f in sorted(os.listdir(A)) if f.endswith('.mkv') and not f.startswith(('xx-', 't-'))]
for n, (c, f) in SETS.items():
    if not only or n in only: make(n, f, c)
for n in singles:
    if not only or n in only: make(n, [n], 1)
print('GOTOWE')
