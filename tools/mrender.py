# 블록/아이템 모델 JSON 미리보기 (게임 없이): 텍셀 단위 사각형을 깊이순으로 그림. 마크식 면 밝기.
import json, math, sys, os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets')
LIGHT = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.6, 'west': 0.6}


def tex_path(ref):
    ns, p = ref.split(':') if ':' in ref else ('minecraft', ref)
    return os.path.join(ROOT, ns, 'textures', p + '.png')


def face_corners(f, t, face):
    """(왼위, 오른위, 왼아래) 꼭짓점: u 는 왼→오른, v 는 위→아래"""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        'north': ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)),
        'south': ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
        'east': ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)),
        'west': ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
        'up': ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)),
        'down': ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0)),
    }[face]


def rot(p, r):
    if not r:
        return p
    a = math.radians(r['angle'])
    o = r['origin']
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if r['axis'] == 'x':
        y, z = y * c - z * s, y * s + z * c
    elif r['axis'] == 'y':
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def render(model, yaw=225, pitch=30, scale=20, size=640, bg=(120, 140, 170, 255)):
    m = json.load(open(model)) if isinstance(model, str) else model
    texs = {k: Image.open(tex_path(v)).convert('RGBA') for k, v in m['textures'].items() if not v.startswith('#')}
    tw, th = m.get('texture_size', [16, 16])
    ya, pa = math.radians(yaw), math.radians(pitch)

    def proj(p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        # 마크 GUI 처럼: y축으로 yaw, x축으로 pitch
        x, z = x * math.cos(ya) - z * math.sin(ya), x * math.sin(ya) + z * math.cos(ya)
        y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
        return (size / 2 + x * scale, size * 0.58 - y * scale, z)

    quads = []
    for e in m['elements']:
        for face, fd in e['faces'].items():
            img = texs[fd['texture'].lstrip('#')]
            W, H = img.size
            u0, v0, u1, v1 = fd['uv']
            px0, py0, px1, py1 = u0 / 16 * W, v0 / 16 * H, u1 / 16 * W, v1 / 16 * H
            nu = max(1, round(abs(px1 - px0)))
            nv = max(1, round(abs(py1 - py0)))
            A, Bc, C = [rot(c, e.get('rotation')) for c in face_corners(e['from'], e['to'], face)]
            du = [(Bc[i] - A[i]) / nu for i in range(3)]
            dv = [(C[i] - A[i]) / nv for i in range(3)]
            for i in range(nu):
                for j in range(nv):
                    tx = int(min(px0, px1) + (i if px1 >= px0 else nu - 1 - i))
                    ty = int(min(py0, py1) + (j if py1 >= py0 else nv - 1 - j))
                    col = img.getpixel((min(W - 1, tx), min(H - 1, ty)))
                    if col[3] < 10:
                        continue
                    p = [tuple(A[k] + du[k] * a + dv[k] * b for k in range(3)) for a, b in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))]
                    pp = [proj(q) for q in p]
                    l = LIGHT[face]
                    quads.append((sum(q[2] for q in pp) / 4, [(q[0], q[1]) for q in pp], tuple(int(c * l) for c in col[:3])))
    im = Image.new('RGBA', (size, size), bg)
    d = ImageDraw.Draw(im)
    for z, pts, c in sorted(quads, key=lambda q: q[0]):
        d.polygon(pts, fill=c, outline=c)
    return im


if __name__ == '__main__':
    src, out = sys.argv[1], sys.argv[2]
    views = [(225, 30), (135, 30), (315, 25), (45, 20)]
    ims = [render(src, y, p) for y, p in views]
    big = Image.new('RGBA', (1280, 1280))
    for i, im in enumerate(ims):
        big.paste(im, ((i % 2) * 640, (i // 2) * 640))
    big.save(out)
