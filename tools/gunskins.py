"""v0.43.50 총 도색 텍스처: textures/item/gun/*.png → textures/item/gun_skin/<총>_<도색>.png

원래 텍스처의 명암(무늬·모서리·틈)은 그대로 두고 색만 바꿈. 렌즈·발광부처럼 채도가 높은 작은 부분은 유지.
"""
import colorsys
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft', 'textures', 'item')
SRC = os.path.join(ROOT, 'gun')
DST = os.path.join(ROOT, 'gun_skin')


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def value_noise(seed, scale):
    rnd = random.Random(seed)
    grid = {}

    def g(ix, iy):
        k = (ix, iy)
        if k not in grid:
            grid[k] = rnd.random()
        return grid[k]

    def n(x, y):
        fx, fy = x / scale, y / scale
        ix, iy = math.floor(fx), math.floor(fy)
        tx, ty = fx - ix, fy - iy
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        a = g(ix, iy) + (g(ix + 1, iy) - g(ix, iy)) * tx
        b = g(ix, iy + 1) + (g(ix + 1, iy + 1) - g(ix, iy + 1)) * tx
        return a + (b - a) * ty
    return n


def camo(colors, seed, scale):
    """여러 겹 노이즈 문턱으로 얼룩 위장 (색 순서 = 바탕 → 위 얼룩)"""
    layers = [value_noise(seed + i * 101, scale * (1 - 0.12 * i)) for i in range(len(colors) - 1)]
    detail = value_noise(seed + 999, scale * 0.35)

    def f(x, y):
        c = colors[0]
        for i, ln in enumerate(layers):
            v = ln(x, y) * 0.8 + detail(x, y) * 0.2
            if v > 0.56 + 0.03 * i:
                c = colors[i + 1]
        return c
    return f


def solid(c):
    return lambda x, y: c


def carbon(x, y):   # 2x2 능직 카본: 대각선으로 엇갈린 결
    t = ((x // 2) + (y // 2)) % 4
    return (46, 47, 52) if t < 2 else (24, 25, 28)


SKINS = {
    'desert': (camo([(190, 164, 116), (146, 118, 80), (214, 194, 148)], 11, 13), 1.0, 0.0),
    'woodland': (camo([(88, 102, 62), (58, 46, 34), (124, 128, 82), (32, 32, 28)], 23, 12), 1.0, 0.0),
    'arctic': (camo([(214, 220, 226), (160, 170, 180), (118, 126, 138)], 37, 14), 1.0, 0.0),
    'crimson': (solid((156, 26, 32)), 1.05, 0.12),
    'gold': (solid((222, 172, 58)), 1.25, 0.35),
    'carbon': (carbon, 0.9, 0.18),
}


def keep(r, g, b):
    h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
    if s > 0.45 and v > 0.35 and not (0.03 < h < 0.14):   # 렌즈·조준점·발광부 (나무 갈색은 칠함)
        return True
    return False


def paint(src, skin, out):
    im = Image.open(src).convert('RGBA')
    w, h = im.size
    px = im.load()
    lum = sorted(0.299 * px[x, y][0] + 0.587 * px[x, y][1] + 0.114 * px[x, y][2]
                 for y in range(h) for x in range(w) if px[x, y][3] > 0)
    med = max(lum[len(lum) // 2], 8.0) if lum else 50.0
    pat, contrast, sheen = SKINS[skin]
    o = Image.new('RGBA', (w, h))
    op = o.load()
    sc = w / 256.0
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if keep(r, g, b):
                op[x, y] = (r, g, b, a)
                continue
            L = 0.299 * r + 0.587 * g + 0.114 * b
            s = (L / med) ** contrast
            s = max(0.32, min(1.7, 0.25 + 0.75 * s))
            c = pat(x / sc, y / sc)
            c = tuple(v * s for v in c)
            if sheen and s > 1.15:   # 밝은 모서리 = 광택
                c = lerp(c, (255, 250, 235), min(1, (s - 1.15) * sheen * 3))
            op[x, y] = tuple(max(0, min(255, int(v))) for v in c) + (a,)
    o.save(out)


if __name__ == '__main__':
    os.makedirs(DST, exist_ok=True)
    n = 0
    for f in sorted(os.listdir(SRC)):
        if not f.endswith('.png') or f.endswith('_silenced.png') and False:
            continue
        base = f[:-4]
        for skin in SKINS:
            paint(os.path.join(SRC, f), skin, os.path.join(DST, f'{base}_{skin}.png'))
            n += 1
    print('wrote', n)
