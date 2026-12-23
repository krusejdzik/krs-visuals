"""The trailer: shots of whole seconds, so every cut falls on the beat of music at 120 BPM. zwiastun.py <in> <out>"""
import subprocess, sys
from PIL import Image
A, B = sys.argv[1], sys.argv[2]
import os
T = os.environ['PROJECT'] + '/src/main/resources/assets/krsvisuals/textures/gui/logo_'
logo = Image.open(T + 'base_400.png').convert('RGBA'); arms = Image.open(T + 'arms_400.png').convert('RGBA')
v = Image.new('RGBA', arms.size, (139, 92, 246, 0)); v.putalpha(arms.getchannel('A')); logo.alpha_composite(v)
logo.resize((936, 300), Image.LANCZOS).save(f'{B}/logo-tmp.png')
SHOTS = [('n3', 1, 2), ('t-bieg', .8, 2), ('garaz', 1.5, 2), ('garaz', 4.3, 2), ('drift', 2, 2), ('moto', 1.6, 2), ('k2', 0, 1), ('k8', 0, 1), ('t-lot', .8, 2),
         ('t-w1', 1.4, 1), ('t-w3', .4, 1), ('t-w4', 1.4, 1), ('t-w6', .4, 1), ('t-edit2', 1, 4), ('t-f0', 1.4, 3), ('t-smok', 1.2, 3), ('szary', 1, 2), ('deszcz', 2, 2), ('snieg', 1, 2),
         ('d3', 1, 1), ('d4', 1, 1), ('d7', 1, 1), ('doba', 5, 3), ('n-start', .1, 3), ('panel', 1.2, 2), ('n-serwery', 5.3, 2), ('n-serwery', 10.5, 2), ('n-laczenie', 1.45, 2), ('n-swiaty', 5.1, 3), ('n4', .5, 4)]
if len(sys.argv) > 3: print(sum(s[2] for s in SHOTS)); sys.exit()
ins, g = [], ''
for i, (n, s, d) in enumerate(SHOTS):
    ins += ['-i', f'{A}/{n}.mkv']
    f = round(s * 60)
    g += f'[{i}:v]trim=start_frame={f}:end_frame={f + round(d * 60)},setpts=PTS-STARTPTS,settb=1/60,fps=60,format=yuv444p10le[v{i}];'
k = len(SHOTS); end = sum(s[2] for s in SHOTS)
g += ''.join(f'[v{i}]' for i in range(k)) + f'concat=n={k}:v=1[c];[{k}:v]format=yuva444p,scale=out_color_matrix=bt709,fade=in:st={end - 3.4}:d=0.7:alpha=1[l];'
g += f'[c][l]overlay=x=(W-w)/2:y=(H-h)/2+40:format=yuv444p10:shortest=1,fade=in:st=0:d=0.5,fade=out:st={end - .6}:d=0.6,format=yuv420p[o]'
r = subprocess.run(['ffmpeg', '-v', 'error', '-y', *ins, '-loop', '1', '-r', '60', '-i', f'{B}/logo-tmp.png', '-filter_complex', g, '-map', '[o]', '-t', str(end), '-c:v', 'libx264', '-preset', 'slower', '-crf', '16', '-profile:v', 'high',
    '-x264-params', 'aq-mode=3:deblock=-1,-1', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv', '-an', '-movflags', '+faststart', f'{B}/zwiastun.mp4'], capture_output=True, text=True)
print(r.stderr[:1500] or f'zwiastun {end} s')
