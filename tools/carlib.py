# v0.43.68 승용차 모델 공용: 월드 좌표로 칠하는 상자 → 여러 상자에 걸친 문 틈·몸통 선·창이 이어짐
# 좌표: 모델 단위 (렌더러 K=2 → 8단위 = 1블록), 중심 x=8, 바닥 y=0, 앞 = -Z
import sys, os, json, math, random
sys.path.insert(0, os.path.dirname(__file__))
from voxlib import build, shade, ROOT

FP = 4  # 1단위당 픽셀


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def jit(c, n=0.025):
    return shade(c, 1 + random.uniform(-n, n))


def world_painter(fn, part, face, f, t, fp, edges=True):
    """상자 면의 픽셀 (x,y) → 월드 좌표 → fn(part, face, X, Y, Z)"""
    x0, y0, z0 = f
    x1, y1, z1 = t

    def p(x, y, w, h):
        u = (x + 0.5) / w
        v = (y + 0.5) / h
        if face == 'north':
            X, Y, Z = x1 - (x1 - x0) * u, y1 - (y1 - y0) * v, z0
        elif face == 'south':
            X, Y, Z = x0 + (x1 - x0) * u, y1 - (y1 - y0) * v, z1
        elif face == 'east':
            X, Y, Z = x1, y1 - (y1 - y0) * v, z1 - (z1 - z0) * u
        elif face == 'west':
            X, Y, Z = x0, y1 - (y1 - y0) * v, z0 + (z1 - z0) * u
        elif face == 'up':
            X, Y, Z = x0 + (x1 - x0) * u, y1, z0 + (z1 - z0) * v
        else:
            X, Y, Z = x0 + (x1 - x0) * u, y0, z1 - (z1 - z0) * v
        # 상자 모서리 1px 음영 (입체감)
        edge = x == 0 or y == 0 or x == w - 1 or y == h - 1
        c = fn(part, face, X, Y, Z)
        if c is None:
            return (0, 0, 0, 0)
        if len(c) == 3:
            c = c + (255,)
        if edges and edge and part not in ('glass', 'light', 'tire', 'none'):
            c = shade(c, 0.9) if face != 'up' else shade(c, 1.04)
        return c
    return p


class Model:
    def __init__(self, fn):
        self.fn = fn
        self.boxes = []

    def add(self, part, f, t, rot=None, faces=None, fn=None, edges=True):
        """faces: 그릴 면만 (None = 전부)"""
        b = {'n': part + str(len(self.boxes)), 'f': [round(v, 4) for v in f], 't': [round(v, 4) for v in t], 'part': part}
        if rot:
            b['r'] = rot
        b['faces'] = faces
        b['edges'] = edges
        b['fn'] = fn or self.fn
        self.boxes.append(b)
        return b

    def build(self, name, size=1024, fp=FP, seed=1, display=None, texdir='item/vehicle', moddir='vehicle'):
        out = []
        for b in self.boxes:
            c = {}
            for face in ('north', 'south', 'east', 'west', 'up', 'down'):
                if b['faces'] is not None and face not in b['faces']:
                    continue
                c[face] = world_painter(b['fn'], b['part'], face, b['f'], b['t'], fp, b.get('edges', True))
            nb = {'n': b['n'], 'f': b['f'], 't': b['t'], 'c': c}
            if 'r' in b:
                nb['r'] = b['r']
            out.append(nb)
        build(name, out, display, size=size, faces_px=fp, seed=seed, texdir=texdir, moddir=moddir)
        return out


def rot(axis, angle, origin):
    return {'angle': angle, 'axis': axis, 'origin': [round(v, 4) for v in origin]}


# ───────── 바퀴 (중심 8,8,8 · 축 X) ─────────
def wheel(name, R, W, style, seed=1, size=256, fp=8):
    """style: dict(rim, rim_d, hub, spokes, lugs, tire, tread, sidewall, rim_r)"""
    cx = 8.0
    rim_r = style.get('rim_r', R * 0.62)

    def side(part, face, X, Y, Z):
        dz, dy = Z - 8, Y - 8
        d = math.hypot(dz, dy)
        a = math.atan2(dy, dz)
        if d > R + 0.05:
            return None
        if d < 0.35 * rim_r:
            if d < 0.16 * rim_r:
                return jit(style['hub'], 0.01)
            n = style.get('lugs', 5)
            la = (a / (2 * math.pi) * n) % 1
            if abs(d - 0.27 * rim_r) < 0.06 * rim_r + 0.05 and (la < 0.12 or la > 0.88):
                return jit((40, 40, 44), 0.01)
            return jit(style['rim'], 0.015)
        if d < rim_r:
            n = style.get('spokes', 5)
            if n == 0:   # 철제 휠 + 휠캡
                ring = abs(d - rim_r * 0.72) < 0.12
                return jit(shade(style['rim'], 0.8 if ring else 1.0), 0.02)
            sa = (a / (2 * math.pi) * n) % 1
            width = style.get('spoke_w', 0.16) * (1.25 - 0.5 * d / rim_r)
            if style.get('split'):   # 겹 스포크: 스포크 하나가 두 줄로 갈라짐
                off = width * 1.05
                on = abs(sa - off) < width * 0.55 or abs(sa - (1 - off)) < width * 0.55 or d < rim_r * 0.55 and (sa < width or sa > 1 - width)
            else:
                on = sa < width or sa > 1 - width
            if on:
                lit = 1.08 if dy > 0 else 0.92
                c = style['rim']
                if style.get('machined') and d > rim_r * 0.55:   # 절삭 면
                    c = style['machined']
                return jit(shade(c, lit), 0.015)
            # 스포크 사이: 브레이크 캘리퍼 · 디스크
            cal = style.get('caliper')
            if cal and math.pi * 0.55 < (a % (2 * math.pi)) < math.pi * 0.95 and d > rim_r * 0.5:
                return jit(cal, 0.03)
            if style.get('disc') and d > rim_r * 0.42:
                if (int(d * 6) + int(a * 14)) % 7 == 0:
                    return jit((30, 30, 32), 0.02)
                return jit(style['disc'], 0.04)
            return jit(style['rim_d'], 0.02)
        if d < rim_r + 0.28:
            return jit(shade(style['rim'], 0.85), 0.02)   # 림 턱
        sw = style.get('sidewall', (40, 40, 44))
        if style.get('letters') and abs(d - (rim_r + R) / 2) < 0.12 and int(a * 9) % 2:
            return jit((170, 170, 170), 0.02)
        return jit(sw if d < R - 0.35 else shade(sw, 0.85), 0.03)

    def tread(part, face, X, Y, Z):
        # 둘레 면: 홈 무늬
        k = style.get('tread', 'road')
        c = style.get('tire', (30, 30, 33))
        along = Y + Z
        if k == 'mud':
            blk = (int(along * 1.6) + (1 if X > 8 else 0)) % 2
            if abs(X - 8) < W * 0.12 or (blk and abs(X - 8) > W * 0.38):
                return jit(shade(c, 0.6), 0.03)
            return jit(shade(c, 1.15), 0.04)
        if abs(X - 8) < W * 0.1 or abs(abs(X - 8) - W * 0.3) < W * 0.05:
            return jit(shade(c, 0.65), 0.03)
        return jit(c if int(along * 2.5) % 2 else shade(c, 1.1), 0.03)

    m = Model(None)
    hw = W / 2
    # 같은 중심의 상자 3개로 팔각
    for i, (hz, hy, sh) in enumerate(((R * 0.42, R, 0.0), (R, R * 0.42, 0.04), (R * 0.71, R * 0.71, 0.02))):
        m.add('tire', [cx - hw + sh, 8 - hy, 8 - hz], [cx + hw - sh, 8 + hy, 8 + hz],
              fn=lambda part, face, X, Y, Z: side(part, face, X, Y, Z) if face in ('east', 'west') else tread(part, face, X, Y, Z))
    # 휠 디스크: 바깥으로 살짝 (오목함)
    return m.build(name, size=size, fp=fp, seed=seed)


# ───────── 보호구 (vehmodels.kits 와 같은 무늬) ─────────
SPIKE = (190, 192, 198)


def kpaint(base, edge=0.8, noise=0.035):
    def p(x, y, w, h):
        f = 1 + random.uniform(-noise, noise)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= edge
        return shade(base, f)
    return p


def kplain(c):
    return kpaint(c, 0.85, 0.02)


def riveted(base):
    def p(x, y, w, h):
        f = 1 + random.uniform(-0.05, 0.05)
        if (x % 5 == 1 and y in (1, h - 2)) or (y % 5 == 1 and x in (1, w - 2)):
            return shade((200, 200, 205), 1)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= 0.72
        if (x * 7 + y * 3) % 23 == 0:
            f *= 0.82
        return shade(base, f)
    return p


def slits(x, y, w, h):
    if y % 4 == 2 and 1 <= x < w - 1:
        return shade((12, 12, 14), 1)
    return riveted((104, 106, 112))(x, y, w, h)


def kits(prefix, d, zs=0.0):
    def sh(B):
        for b in B:
            b['f'] = [b['f'][0], b['f'][1], b['f'][2] + zs]
            b['t'] = [b['t'][0], b['t'][1], b['t'][2] + zs]
        return B
    B = []
    for nm, x0, x1, y, length, n, s in (('front', d['x0'] + 1, d['x1'] - 1, d['bumper_y'], 2.2, d['spikes'], 0.7),
                                        ('front_hi', d['x0'] + 2, d['x1'] - 2, d['bumper_y'] + 2.2, 1.6, d['spikes'] - 1, 0.55)):
        z = d['front_z']
        for i in range(n):
            cx = x0 + (x1 - x0) * (i + 0.5) / n
            B.append({'n': nm, 'f': [cx - s, y - s, z - length], 't': [cx + s, y + s, z], 'c': kpaint(SPIKE, 0.7)})
            B.append({'n': nm + '_tip', 'f': [cx - s * 0.45, y - s * 0.45, z - length - 0.9], 't': [cx + s * 0.45, y + s * 0.45, z - length], 'c': kplain((230, 232, 238))})
    for (x, y, z, side) in d['hubs']:
        x0, x1 = (x, x + 1.8) if side > 0 else (x - 1.8, x)
        B.append({'n': 'hub', 'f': [x0, y - 0.55, z - 0.55], 't': [x1, y + 0.55, z + 0.55], 'c': kpaint(SPIKE, 0.7)})
        tx0, tx1 = (x1, x1 + 0.9) if side > 0 else (x0 - 0.9, x0)
        B.append({'n': 'hub_tip', 'f': [tx0, y - 0.25, z - 0.25], 't': [tx1, y + 0.25, z + 0.25], 'c': kplain((230, 232, 238))})
    build(prefix + '_kit_spikes', sh(B), None, size=128, faces_px=3, seed=11)
    B = []
    for side, x0, x1 in (('l', d['x0'] - 0.5, d['x0'] - 0.05), ('r', d['x1'] + 0.05, d['x1'] + 0.5)):
        for (z0, z1, y0, y1) in d['panels']:
            B.append({'n': 'plate_' + side, 'f': [x0, y0, z0], 't': [x1, y1, z1], 'c': riveted((112, 114, 120))})
    wz, wy0, wy1 = d['windshield']
    B.append({'n': 'shield', 'f': [d['x0'] + 0.6, wy0, wz - 0.5], 't': [d['x1'] - 0.6, wy1, wz - 0.05], 'c': {'north': slits, '*': riveted((104, 106, 112))}})
    build(prefix + '_kit_plates', sh(B), None, size=256, faces_px=3, seed=12)
    B = []
    fz = d['front_z'] - 1.6
    xa, xb = d['x0'] + 0.5, d['x1'] - 0.5
    yb, yt = d['bar_y0'], d['bar_y1']
    tube = kpaint((30, 30, 34), 0.75, 0.05)
    for x in (xa, (xa * 2 + xb) / 3, (xa + xb * 2) / 3, xb - 1):
        B.append({'n': 'post', 'f': [x, yb, fz], 't': [x + 1, yt, fz + 1], 'c': tube})
    B.append({'n': 'rail_lo', 'f': [xa, yb + 1, fz - 0.2], 't': [xb, yb + 2.2, fz + 1.2], 'c': tube})
    B.append({'n': 'rail_hi', 'f': [xa + 1.5, yt - 1.2, fz - 0.2], 't': [xb - 1.5, yt, fz + 1.2], 'c': tube})
    B.append({'n': 'brace_l', 'f': [xa, yb, fz + 1], 't': [xa + 1, yb + 1, d['front_z']], 'c': tube})
    B.append({'n': 'brace_r', 'f': [xb - 1, yb, fz + 1], 't': [xb, yb + 1, d['front_z']], 'c': tube})
    build(prefix + '_kit_bullbar', sh(B), None, size=128, faces_px=3, seed=13)


def item_model(name, body, wheel_model, wheels, display):
    """아이템(손·인벤토리): 차체 + 바퀴를 합친 모델 (텍스처 둘)"""
    B = os.path.join(ROOT, 'models', 'vehicle')
    bm = json.load(open(os.path.join(B, body + '.json')))
    wm = json.load(open(os.path.join(B, wheel_model + '.json')))
    els = []
    for e in bm['elements']:
        e = json.loads(json.dumps(e))
        els.append(e)
    for (wx, wy, wz) in wheels:
        for e in wm['elements']:
            e = json.loads(json.dumps(e))
            e['from'] = [e['from'][0] - 8 + wx, e['from'][1] - 8 + wy, e['from'][2] - 8 + wz]
            e['to'] = [e['to'][0] - 8 + wx, e['to'][1] - 8 + wy, e['to'][2] - 8 + wz]
            for fc in e['faces'].values():
                fc['texture'] = '#1'
            els.append(e)
    m = {'credit': 'TycoonCraft carlib', 'texture_size': bm['texture_size'], 'textures': {'0': bm['textures']['0'], '1': wm['textures']['0'], 'particle': bm['textures']['0']},
         'gui_light': 'side', 'elements': els, 'display': display}
    json.dump(m, open(os.path.join(ROOT, 'models', 'item', name + '.json'), 'w'), indent=1)
    print('item', name, len(els))
