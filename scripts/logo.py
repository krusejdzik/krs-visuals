"""Draws the KRS wordmark: letters cut from flat shapes with one slant. Two layers, so the game can colour the arms of the K."""
import json, sys
from pathlib import Path
from PIL import Image, ImageDraw

SLANT, SS = 0.16, 8  # lean to the right, supersampling
K_STEM = [[(0, 0), (23, 0), (23, 100), (0, 100)]]
K_ARMS = [[(30, 50), (62, 0), (91, 0), (59, 50), (91, 100), (62, 100)]]
R = [[(0, 0), (68, 0), (84, 16), (84, 48), (70, 62), (23, 62), (23, 42), (61, 42), (61, 20), (23, 20), (23, 100), (0, 100)], [(33, 68), (61, 68), (86, 100), (58, 100)]]
S = [[(16, 0), (88, 0), (75, 20), (23, 20), (23, 40), (68, 40), (84, 56), (84, 84), (68, 100), (-4, 100), (9, 80), (61, 80), (61, 60), (16, 60), (0, 44), (0, 16)]]
PLACE = [(0, K_STEM, 0), (0, K_ARMS, 1), (102, R, 0), (201, S, 0)]
W, H = 312, 100

def layer(which, h):
    k = h / H * SS
    im = Image.new("L", (round(W * k), round(H * k)))
    d = ImageDraw.Draw(im)
    for x0, polys, l in PLACE:
        if l != which: continue
        for p in polys: d.polygon([((x0 + x + (100 - y) * SLANT) * k, y * k) for x, y in p], fill=255)
    m = im.resize((round(W * h / H), h), Image.LANCZOS)
    out = Image.new("RGBA", m.size, (255, 255, 255, 0))
    out.putalpha(m)
    return out

if __name__ == "__main__":
    folder = Path(sys.argv[1])
    for h in (100, 200, 400):
        for l, name in enumerate(("base", "arms")):
            layer(l, h).save(folder / f"logo_{name}_{h}.png", optimize=True)
            (folder / f"logo_{name}_{h}.png.mcmeta").write_text(json.dumps({"texture": {"blur": True, "clamp": True}}))
