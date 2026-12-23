"""The clips made after the first set for the website (menu, day skies, snow, tricks) and the trailer in the folders and sizes the website uses, ready to be copied over it. menu_strona.py <takes> <trailer.mp4> <out> [names]"""
import os, subprocess, sys
A, Z, B = sys.argv[1:4]
ONLY = sys.argv[4:]  # names, everything without them; the trailer is always done
CLIPS = {  # name on the site: (take, from, to, second of the poster in the finished clip)
 'menu': ('n-start', 3.0, 15.9, 1.2), 'serwery': ('n-serwery', 2.6, 16.6, 2.7), 'laczenie': ('n-laczenie', 1.1, 6.4, 2.6),
 'swiaty': ('n-swiaty', 1.4, 8.7, 1.0), 'opcje': ('n-opcje', 1.5, 11.6, 1.8),
 'doba': ('doba', 0, 17.5, 6.4), 'snieg': ('snieg', .2, 7.8, 3)}
ROWS = {  # shots of the same length one after another, so the website can name each: (takes, length, second of the poster)
 'dzien': ([f'd{i}' for i in range(1, 9)], 2.5, 8.6), 'triki': ([f'k{i}' for i in range(1, 9)], 2.5, 2.9)}
X = 0.5  # the end fades into the beginning
for d in ('filmy/m', 'v', 'pelna-jakosc'): os.makedirs(f'{B}/{d}', exist_ok=True)
TAGS = ['-bsf:v', 'h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv', '-an', '-movflags', '+faststart']
def run(*a):
    r = subprocess.run(['ffmpeg', '-v', 'error', '-y', *a], capture_output=True, text=True)
    if r.returncode or r.stderr.strip(): sys.exit(f'BLAD {a[-1]} {r.stderr[:600]}')
def film(src, out, w, h, fps, crf, rate):
    run('-i', src, '-vf', f'fps={fps},scale={w}:{h}:flags=lanczos+accurate_rnd:out_color_matrix=bt709:sws_dither=ed,format=yuv420p', '-c:v', 'libx264', '-preset', 'veryslow', '-crf', str(crf), '-maxrate', f'{rate}M', '-bufsize', f'{rate * 2}M',
        '-profile:v', 'high', '-g', str(fps * 4), '-x264-params', 'aq-mode=3:deblock=-1,-1', *TAGS, out)
def still(src, at, out): run('-ss', f'{at:.3f}', '-i', src, '-frames:v', '1', '-vf', 'scale=1280:720:flags=lanczos:out_range=pc:out_color_matrix=bt601,format=yuvj420p', '-q:v', '4', out)
def out(name, mid, at):
    film(mid, f'{B}/pelna-jakosc/{name}.mp4', 1920, 1080, 60, 16, 30)
    film(mid, f'{B}/filmy/{name}.mp4', 1280, 720, 60, 21, 5)
    film(mid, f'{B}/filmy/m/{name}.mp4', 720, 406, 30, 24, 2)
    still(mid, at, f'{B}/filmy/{name}.jpg')
    os.remove(mid)
    print(name, *(f'{os.path.getsize(f"{B}/{d}/{name}.mp4") / 1e6:.2f} MB' for d in ('pelna-jakosc', 'filmy', 'filmy/m')), flush=True)
for name, (take, a, b, at) in CLIPS.items():
    if ONLY and name not in ONLY: continue
    p, q, k = round(a * 60), round(b * 60), round(X * 60)
    mid = f'{B}/{name}.tmp.mkv'
    n = 'setpts=PTS-STARTPTS,settb=1/60,fps=60'
    run('-i', f'{A}/{take}.mkv', '-filter_complex', f'[0:v]split[u][w];[u]trim=start_frame={p}:end_frame={p + k},{n}[head];[w]trim=start_frame={p + k}:end_frame={q},{n}[rest];[rest][head]xfade=duration={X}:offset={(q - p - 2 * k) / 60:.6f}[z]',
        '-map', '[z]', '-r', '60', '-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '4', '-pix_fmt', 'yuv444p10le', *TAGS[:-2], mid)
    out(name, mid, at)
for name, (takes, long, at) in ROWS.items():
    if ONLY and name not in ONLY: continue
    mid = f'{B}/{name}.tmp.mkv'
    run(*(x for t in takes for x in ('-i', f'{A}/{t}.mkv')), '-filter_complex', ''.join(f'[{i}:v]trim=end_frame={round(long * 60)},setpts=PTS-STARTPTS,settb=1/60,fps=60[s{i}];' for i in range(len(takes))) + ''.join(f'[s{i}]' for i in range(len(takes))) + f'concat=n={len(takes)}:v=1[z]',
        '-map', '[z]', '-r', '60', '-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '4', '-pix_fmt', 'yuv444p10le', *TAGS[:-2], mid)
    out(name, mid, at)
film(Z, f'{B}/v/zwiastun.mp4', 1280, 720, 30, 22, 5)
print('zwiastun', f'{os.path.getsize(B + "/v/zwiastun.mp4") / 1e6:.1f} MB')
