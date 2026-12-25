#!/usr/bin/env python3
"""Film w oknie instalatora: film.py <folder z nagraniami> [film.mp4]. Pętla bez szwu: ostatnie ujęcie przechodzi w pierwsze.

Kolejność i długość ujęć (SHOT) musi zgadzać się z tabelą Scenes w Program.cs.
"""
import pathlib
import subprocess
import sys

SHOT, FADE = 3.8, 0.6  # sekundy; każde ujęcie zajmuje SHOT, przenikanie jest w środku
# nagranie, początek, szerokość wycinka przy wysokości 1080, lewy brzeg wycinka (ujemny: ciemny pas pod tekstem)
SHOTS = [
    ('w4', 0.0, 1234, -90),
    ('n3', 0.6, 1234, 270),
    ('drift', 0.8, 1234, 200),
    ('ogien', 0.3, 1234, -40),
    ('edit', 3.3, 1234, 250),
    ('deszcz', 0.8, 1234, 60),
]
SIZE = (960, 840)


def main(folder, out):
    args, parts, long = [], [], SHOT + FADE
    shots = SHOTS + SHOTS[:1]
    for i, (name, start, wide, left) in enumerate(shots):
        args += ['-ss', str(start), '-t', str(long), '-i', str(pathlib.Path(folder, f'{name}.mp4'))]
        parts.append(f'[{i}:v]setpts=PTS-STARTPTS,fps=60,scale=-2:1080,pad=iw+400:1080:200:0:color=0x0B0A13,'
                     f'crop={wide}:1080:{left + 200}:0,scale={SIZE[0]}:{SIZE[1]}:flags=lanczos,setsar=1,format=yuv420p,settb=1/60[c{i}]')
    last = 'c0'
    for i in range(1, len(shots)):
        parts.append(f'[{last}][c{i}]xfade=transition=fade:duration={FADE}:offset={SHOT * i:.3f}[x{i}]')
        last = f'x{i}'
    # od środka pierwszego ujęcia do tego samego miejsca w jego powtórce
    parts.append(f'[{last}]trim={FADE}:{SHOT * len(SHOTS) + FADE},setpts=PTS-STARTPTS[v]')
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', *args, '-filter_complex', ';'.join(parts), '-map', '[v]', '-an', '-c:v', 'libx264',
                    '-preset', 'veryslow', '-crf', '25', '-profile:v', 'high', '-pix_fmt', 'yuv420p', '-g', '120', '-map_metadata', '-1',
                    '-movflags', '+faststart', str(out)], check=True)


if __name__ == '__main__':
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else pathlib.Path(__file__).with_name('film.mp4'))
