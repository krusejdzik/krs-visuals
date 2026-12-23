"""Draws the mod's icon: the K of the wordmark, its arms leaving a trail of light. Usage: icon.py <file.png> [size]"""
import sys
from PIL import Image, ImageChops, ImageDraw
from logo import K_ARMS, K_STEM, SLANT

SS = 4
VIOLET, CYAN, DARK, DARK2 = (139, 92, 246), (34, 211, 238), (13, 13, 18), (28, 26, 40)

def mask(polys, n, dx, scale, x0, y0):
    im = Image.new("L", (n, n))
    d = ImageDraw.Draw(im)
    for p in polys: d.polygon([(x0 + (x + dx + (100 - y) * SLANT) * scale, y0 + y * scale) for x, y in p], fill=255)
    return im

def ramp(n, a, b):
    """From a (left) to b (right)."""
    im = Image.new("RGB", (n, 1))
    for x in range(n):
        t = min(1, max(0, (x / n - 0.30) / 0.55))
        im.putpixel((x, 0), tuple(round(p + (q - p) * t) for p, q in zip(a, b)))
    return im.resize((n, n))

def icon(size):
    n = size * SS
    back = Image.linear_gradient("L").resize((n, n))
    im = Image.composite(Image.new("RGB", (n, n), DARK), Image.new("RGB", (n, n), DARK2), back)
    colour = ramp(n, VIOLET, CYAN)
    k = n * 0.0053
    x0, y0 = (n - 143 * k) / 2, (n - 100 * k) / 2
    step, gap = 12.5, 2.6
    # every copy shows only the strip the one in front leaves free, with the same thin gap between them
    for i, a in ((3, 0.16), (2, 0.34), (1, 0.62)):
        strip = ImageChops.subtract(mask(K_ARMS, n, i * step, k, x0, y0), mask(K_ARMS, n, (i - 1) * step + gap, k, x0, y0))
        im.paste(colour, mask=strip.point(lambda v, a=a: v * a))
    im.paste(colour, mask=mask(K_ARMS, n, 0, k, x0, y0))
    im.paste((255, 255, 255), mask=mask(K_STEM, n, 0, k, x0, y0))
    corner = Image.new("L", (n, n))
    ImageDraw.Draw(corner).rounded_rectangle((0, 0, n - 1, n - 1), n * 0.2, fill=255)
    im = im.convert("RGBA")
    im.putalpha(corner)
    return im.resize((size, size), Image.LANCZOS)

icon(int(sys.argv[2]) if len(sys.argv) > 2 else 512).save(sys.argv[1], optimize=True)
