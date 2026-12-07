# 복셀 모델 공용 (v0.43.49): 상자마다 면별 무늬를 아틀라스에 그려 모델 JSON 을 만듦: 상자(요소)마다 면별 무늬를 아틀라스에 그려 넣고 모델 JSON 을 만든다.
# 무늬 = 바탕색 + 픽셀 노이즈 + 모서리 음영 (+ 십자·라벨·거즈 짜임·체인 같은 전용 무늬)
import json, os, math, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')
random.seed(4348)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c[:3]) + ((c[3],) if len(c) > 3 else (255,))


class Atlas:
    def __init__(self, size=128):
        self.size = size
        self.img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
        self.x = self.y = 0
        self.row = 0
        self.cache = {}

    def alloc(self, w, h):
        if self.x + w > self.size:
            self.x, self.y = 0, self.y + self.row
            self.row = 0
        if self.y + h > self.size:
            raise RuntimeError('atlas full')
        at = (self.x, self.y)
        self.x += w
        self.row = max(self.row, h)
        return at

    def patch(self, key, w, h, painter):
        k = (key, w, h)
        if k in self.cache:
            return self.cache[k]
        x0, y0 = self.alloc(w, h)
        for yy in range(h):
            for xx in range(w):
                self.img.putpixel((x0 + xx, y0 + yy), painter(xx, yy, w, h))
        self.cache[k] = (x0, y0, w, h)
        return self.cache[k]


def plain(col, noise=0.06, edge=0.78):
    def p(x, y, w, h):
        f = 1 + random.uniform(-noise, noise)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= edge
        return shade(col, f)
    return p


def build(name, boxes, display, size=128, faces_px=2, seed=None, tex=None, texdir='item/vehicle', moddir='vehicle'):
    """boxes: dict(name, f(from), t(to), c(색 또는 면별 painter dict), r(회전 선택))"""
    if seed is not None:
        random.seed(seed)
    at = Atlas(size)
    els = []
    for b in boxes:
        f, t = b['f'], b['t']
        dims = [t[i] - f[i] for i in range(3)]
        faces = {}
        for face, (a, bdim) in {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}.items():
            w = max(1, round(dims[a] * faces_px))
            h = max(1, round(dims[bdim] * faces_px))
            spec = b['c']
            painter = spec.get(face, spec.get('*')) if isinstance(spec, dict) else spec
            if painter is None:
                continue
            if isinstance(painter, tuple):
                painter = plain(painter)
            key = (b['n'], face) if callable(painter) else painter
            px = at.patch((b['n'], face, id(painter)), w, h, painter)
            u0, v0 = px[0] * 16 / size, px[1] * 16 / size
            u1, v1 = (px[0] + px[2]) * 16 / size, (px[1] + px[3]) * 16 / size
            faces[face] = {'uv': [round(u0, 4), round(v0, 4), round(u1, 4), round(v1, 4)], 'texture': '#0'}
        el = {'from': f, 'to': t, 'faces': faces, 'name': b['n']}
        if 'r' in b:
            el['rotation'] = b['r']
        els.append(el)
    TEX = os.path.join(ROOT, 'textures', *texdir.split('/'))
    MOD = os.path.join(ROOT, 'models', moddir)
    os.makedirs(TEX, exist_ok=True)
    at.img.save(os.path.join(TEX, (tex or name) + '.png'))
    model = {'credit': 'TycoonCraft medmodels', 'texture_size': [size, size],
             'textures': {'0': 'tycooncraft:' + texdir + '/' + (tex or name), 'particle': 'tycooncraft:' + texdir + '/' + (tex or name)},
             'gui_light': 'side', 'elements': els, 'display': display}
    if display is None:
        del model['display']
    json.dump(model, open(os.path.join(MOD, name + '.json'), 'w'), indent=1)
    print(name, len(els), 'elements')


