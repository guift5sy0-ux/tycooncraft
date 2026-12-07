# v0.43.48 의료품·전기톱 3D 모델: 상자(요소)마다 면별 무늬를 아틀라스에 그려 넣고 모델 JSON 을 만든다.
# 무늬 = 바탕색 + 픽셀 노이즈 + 모서리 음영 (+ 십자·라벨·거즈 짜임·체인 같은 전용 무늬)
import json, os, math, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')
TEX = os.path.join(ROOT, 'textures', 'item', 'med')
MOD = os.path.join(ROOT, 'models', 'item')
os.makedirs(TEX, exist_ok=True)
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


def build(name, boxes, display, size=128, faces_px=2, seed=None, tex=None):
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
    at.img.save(os.path.join(TEX, (tex or name) + '.png'))
    model = {'credit': 'TycoonCraft medmodels', 'texture_size': [size, size],
             'textures': {'0': 'tycooncraft:item/med/' + (tex or name), 'particle': 'tycooncraft:item/med/' + (tex or name)},
             'gui_light': 'side', 'elements': els, 'display': display}
    json.dump(model, open(os.path.join(MOD, name + '.json'), 'w'), indent=1)
    print(name, len(els), 'elements')


def disp(gui_rot=(25, -135, 0), gui_s=1.0, gui_t=(0, 0, 0), tp_t=(0, 3, 1), tp_r=(0, 0, 0), tp_s=0.6, fp_t=(1, 3, -1), fp_r=(0, -10, 0), fp_s=0.7, ground_s=0.5):
    tp = {'rotation': list(tp_r), 'translation': list(tp_t), 'scale': [tp_s] * 3}
    fp = {'rotation': list(fp_r), 'translation': list(fp_t), 'scale': [fp_s] * 3}
    return {'gui': {'rotation': list(gui_rot), 'translation': list(gui_t), 'scale': [gui_s] * 3},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [gui_s * 1.1] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [ground_s] * 3},
            'head': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.6] * 3},
            'thirdperson_righthand': tp, 'thirdperson_lefthand': tp, 'firstperson_righthand': fp, 'firstperson_lefthand': fp}


# ───────── 붕대: 탄력 붕대 롤 (마크식 상자형 롤) + 옆면 나선 + 앞으로 늘어진 끝 + 고정 클립 ─────────
GAUZE = (236, 232, 218)


def gauze(x, y, w, h):   # 짜임: 가로 줄 + 미세 노이즈
    f = 1 + random.uniform(-0.035, 0.035)
    if y % 2 == 0:
        f *= 0.95
    return shade(GAUZE, f)


def roll_end(x, y, w, h):   # 옆면: 감긴 나선 + 가운데 심지 구멍
    cx, cy = (w - 1) / 2, (h - 1) / 2
    dx, dy = x - cx, y - cy
    r = max(abs(dx), abs(dy)) / (w / 2)   # 상자형 롤이라 네모난 나이테
    if r < 0.28:
        return (70, 58, 44, 255)
    if r < 0.42:
        return shade((196, 168, 128), 0.95 + random.uniform(-0.04, 0.04))
    ring = int(r * 10 + (math.atan2(dy, dx) / math.pi) * 0.5) % 2   # 나선처럼 살짝 어긋난 줄
    return shade(GAUZE, (0.84 if ring else 0.98) + random.uniform(-0.03, 0.03))


B = [
    {'n': 'roll', 'f': [4.5, 5, 5.5], 't': [11.5, 10, 10.5], 'c': {'*': gauze, 'east': roll_end, 'west': roll_end}},
    {'n': 'tail', 'f': [5.0, 9.9, 10.4], 't': [11.0, 10.25, 12.6], 'c': {'*': gauze}},       # 위에서 앞으로 풀려 나옴
    {'n': 'tail_down', 'f': [5.0, 6.8, 12.3], 't': [11.0, 10.25, 12.65], 'c': {'*': gauze}},  # 앞으로 늘어짐
    {'n': 'clip_a', 'f': [6.2, 9.6, 12.6], 't': [7.4, 10.4, 12.9], 'c': plain((190, 192, 198))},
    {'n': 'clip_b', 'f': [8.6, 9.6, 12.6], 't': [9.8, 10.4, 12.9], 'c': plain((190, 192, 198))},
]
build('bandage', B, disp(gui_rot=(25, -40, 0), gui_s=1.25, tp_t=(0, 1, -0.5), tp_r=(90, 0, 0), tp_s=0.5, fp_t=(0, 3.5, 0), fp_r=(0, -25, 0), fp_s=0.6), faces_px=3)

# ───────── 구급상자: 빨간 케이스 + 흰 십자 + 손잡이 + 걸쇠 + 뚜껑 이음선 ─────────
RED, RED_D = (196, 28, 32), (150, 18, 22)


def case(cross):
    def p(x, y, w, h):
        f = 1 + random.uniform(-0.05, 0.05)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            return shade(RED_D, f * 0.85)
        if y == round(h * 0.32):
            return shade(RED_D, 0.8)   # 뚜껑 이음선
        if cross:
            cx, cy = w / 2 - 0.5, h * 0.62
            a, b = max(1, w * 0.09), max(1, w * 0.26)
            if (abs(x - cx) <= a and abs(y - cy) <= b) or (abs(y - cy) <= a and abs(x - cx) <= b):
                return shade((248, 248, 248), f)
        return shade(RED, f)
    return p


GRAY = (70, 72, 78)
B = [
    {'n': 'body', 'f': [2.5, 3, 5.5], 't': [13.5, 11, 10.5], 'c': {'north': case(True), 'south': case(True), '*': case(False), 'up': plain(RED), 'down': plain(RED_D)}},
    {'n': 'bumper_l', 'f': [2.1, 2.6, 5.1], 't': [3.1, 11.4, 10.9], 'c': plain((40, 40, 44))},
    {'n': 'bumper_r', 'f': [12.9, 2.6, 5.1], 't': [13.9, 11.4, 10.9], 'c': plain((40, 40, 44))},
    {'n': 'handle_l', 'f': [5.5, 11, 7.4], 't': [6.4, 12.8, 8.6], 'c': plain(GRAY)},
    {'n': 'handle_r', 'f': [9.6, 11, 7.4], 't': [10.5, 12.8, 8.6], 'c': plain(GRAY)},
    {'n': 'handle_t', 'f': [5.5, 12.8, 7.4], 't': [10.5, 13.7, 8.6], 'c': plain((30, 30, 34))},
    {'n': 'latch_l', 'f': [4.2, 7.6, 5.0], 't': [5.6, 9.2, 5.6], 'c': plain((205, 205, 210))},
    {'n': 'latch_r', 'f': [10.4, 7.6, 5.0], 't': [11.8, 9.2, 5.6], 'c': plain((205, 205, 210))},
]
build('medkit', B, disp(gui_rot=(20, -150, 0), gui_s=1.05, tp_t=(0, 0, -3.6), tp_r=(90, 90, 0), tp_s=0.6, fp_t=(0, 2.2, -0.5), fp_r=(0, -70, 0), fp_s=0.62), faces_px=3)

# ───────── 진통제: 호박색 약병(팔각) + 흰 뚜껑(홈) + 라벨 ─────────
AMBER = (196, 110, 24)


def bottle(x, y, w, h):
    f = 1 + random.uniform(-0.05, 0.05)
    if 0.3 * h <= y <= 0.78 * h:   # 라벨
        if y in (round(0.42 * h), round(0.6 * h)) and 1 <= x < w - 1:
            return shade((40, 100, 190), f)
        if y == round(0.5 * h) and 2 <= x < w - 2:
            return shade((60, 60, 60), f)
        return shade((246, 244, 236), f)
    lit = 1.15 if x < w * 0.3 else 1.0
    return shade(AMBER, f * lit)


def cap(x, y, w, h):
    return shade((245, 245, 245), (0.82 if x % 2 else 1.0) + random.uniform(-0.03, 0.03))


B = []
for k, (w, d) in enumerate([(4.6, 2.8), (2.8, 4.6)]):
    B.append({'n': 'bottle%d' % k, 'f': [8 - w / 2, 3, 8 - d / 2], 't': [8 + w / 2, 10.5, 8 + d / 2], 'c': {'*': bottle, 'up': plain(AMBER), 'down': plain(shade(AMBER, 0.8))}})
B.append({'n': 'bottle45', 'f': [8 - 2.05, 3.02, 8 - 2.05], 't': [8 + 2.05, 10.48, 8 + 2.05], 'c': {'*': bottle, 'up': plain(AMBER), 'down': plain(AMBER)}, 'r': {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}})
B.append({'n': 'neck', 'f': [6.4, 10.5, 6.4], 't': [9.6, 11.2, 9.6], 'c': plain(shade(AMBER, 0.85))})
B.append({'n': 'cap', 'f': [6.0, 11.2, 6.0], 't': [10.0, 13.0, 10.0], 'c': {'*': cap, 'up': plain((250, 250, 250))}})
build('painkiller', B, disp(gui_s=1.3, tp_t=(0, 1, -0.5), tp_r=(90, 0, 0), tp_s=0.5, fp_t=(0, 4, 0), fp_s=0.6), faces_px=3)

# ───────── 부목: 접힌 SAM 부목(주황 폼) 두 판 + 검은 벨크로 띠 2개 + 버클 ─────────
ORANGE = (230, 118, 30)


def foam(x, y, w, h):
    f = 1 + random.uniform(-0.06, 0.06)
    if (x + y) % 5 == 0:
        f *= 0.92
    if x == 0 or x == w - 1:
        f *= 0.8
    return shade(ORANGE, f)


def strap(x, y, w, h):
    f = 1 + random.uniform(-0.08, 0.08)
    return shade((34, 34, 38), f * (0.85 if y % 2 else 1))


B = [
    {'n': 'board_a', 'f': [5.2, 1, 6.4], 't': [7.4, 15, 9.6], 'c': {'*': foam, 'up': plain(shade(ORANGE, 0.9)), 'down': plain(shade(ORANGE, 0.9))}},
    {'n': 'board_b', 'f': [8.6, 1, 6.4], 't': [10.8, 15, 9.6], 'c': {'*': foam, 'up': plain(shade(ORANGE, 0.9)), 'down': plain(shade(ORANGE, 0.9))}},
    {'n': 'core_a', 'f': [7.4, 1.4, 7.0], 't': [8.0, 14.6, 9.0], 'c': plain((160, 160, 168))},   # 안쪽 알루미늄
    {'n': 'core_b', 'f': [8.0, 1.4, 7.0], 't': [8.6, 14.6, 9.0], 'c': plain((160, 160, 168))},
    {'n': 'strap1', 'f': [4.8, 4, 6.0], 't': [11.2, 5.4, 10.0], 'c': {'*': strap}},
    {'n': 'strap2', 'f': [4.8, 10.6, 6.0], 't': [11.2, 12.0, 10.0], 'c': {'*': strap}},
    {'n': 'buckle1', 'f': [10.9, 3.8, 7.4], 't': [11.6, 5.6, 8.6], 'c': plain((150, 150, 156))},
    {'n': 'buckle2', 'f': [10.9, 10.4, 7.4], 't': [11.6, 12.2, 8.6], 'c': plain((150, 150, 156))},
]
SPLINT_B = B
build('splint', B, disp(gui_rot=(20, -135, -35), gui_s=1.0, tp_t=(0, 1, 0), tp_r=(90, 0, 0), tp_s=0.6, fp_t=(0, 3.5, 0), fp_r=(0, -10, 15), fp_s=0.6), faces_px=3)

# ───────── 전기톱 (2행정 체인톱): 주황 엔진 덮개·검은 감싸는 손잡이·체인 브레이크·시동 하우징·머플러·클러치 덮개·
#           뒤 손잡이(방아쇠·잠금쇠)·안내판(리벳)·노즈 스프로킷·톱날 체인(날 무늬)·스파이크 범퍼 ─────────
SAW = (236, 118, 18)
SAW_D = (196, 92, 12)
BLK = (32, 32, 35)
BLK2 = (48, 48, 52)
STEEL = (176, 178, 184)


def housing(edge=0.8, base=SAW):
    def p(x, y, w, h):
        f = 1 + random.uniform(-0.045, 0.045)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= edge
        elif x == 1 or y == 1:
            f *= 1.08   # 위·왼쪽 모서리 하이라이트 (둥근 플라스틱 느낌)
        return shade(base, f)
    return p


def stripe(x, y, w, h):   # 엔진 덮개 옆면: 검은 띠 + 주황
    if 0.55 * h <= y <= 0.72 * h:
        return shade(BLK, 1 + random.uniform(-0.05, 0.05))
    return housing()(x, y, w, h)


def cover_top(x, y, w, h):   # 덮개 윗면: 냉각 홈
    if 0.2 * w < x < 0.8 * w and 0.25 * h < y < 0.85 * h and x % 3 == 0:
        return shade(SAW_D, 0.75)
    return housing()(x, y, w, h)


def louver(x, y, w, h):   # 시동 하우징: 공기 흡입 루버
    f = 1 + random.uniform(-0.05, 0.05)
    if 0.15 * w < x < 0.85 * w and 0.2 * h < y < 0.8 * h and y % 2 == 0:
        return shade((18, 18, 20), 1)
    if x == 0 or y == 0 or x == w - 1 or y == h - 1:
        f *= 0.75
    return shade(BLK2, f)


def muffler(x, y, w, h):   # 머플러: 구멍 뚫린 철판
    f = 1 + random.uniform(-0.06, 0.06)
    if x % 3 == 1 and y % 3 == 1:
        return shade((25, 25, 25), 1)
    return shade((120, 118, 114), f * (0.8 if x == 0 or y == 0 or x == w - 1 or y == h - 1 else 1))


def grip(x, y, w, h):   # 고무 손잡이: 가로 홈
    return shade(BLK, (0.78 if y % 3 == 0 else 1.0) + random.uniform(-0.04, 0.04))


def bar(x, y, w, h):   # 안내판: 강철, 가운데 홈, 리벳
    f = 1 + random.uniform(-0.035, 0.035)
    if y == 0 or y == h - 1:
        return shade((70, 70, 74), f)
    if x % 9 == 4 and y == h // 2:
        return shade((230, 230, 235), 1)   # 리벳
    if y == h // 2 - 1 or y == h // 2 + 1:
        f *= 0.9
    return shade(STEEL, f * (1.12 if y == 1 else 1))


def chain_painter(off):
    def p(x, y, w, h):   # 체인: 연결 고리(어두움) + 날(밝은 은색) 이 번갈아, off 만큼 밀림 (돌아가는 프레임)
        k = (x + off) % 3
        if k == 0:
            return shade((215, 218, 225), 1.0)   # 날 끝
        if k == 1:
            return shade((140, 142, 150), 1.0)
        return shade((40, 40, 44), 1.0 + (0.15 if y == 0 else 0))
    return p


def chain_v(off):
    def p(x, y, w, h):
        k = (y + off) % 3
        return shade((215, 218, 225), 1.0) if k == 0 else shade((140, 142, 150), 1.0) if k == 1 else shade((40, 40, 44), 1.0)
    return p


def decal(x, y, w, h):   # 덮개 앞쪽 경고 스티커
    if 1 <= x < w - 1 and 1 <= y < h - 1:
        return shade((250, 210, 40), 1) if (x + y) % 4 < 2 else shade(BLK, 1)
    return housing()(x, y, w, h)


def chainsaw_boxes(off):
    ch = chain_painter(off)
    cv = chain_v(off)
    return [
        # 엔진·덮개
        {'n': 'crank', 'f': [5.2, 3.4, 3.2], 't': [10.8, 9.2, 11.2], 'c': {'*': housing(), 'east': stripe, 'west': stripe, 'down': plain(SAW_D)}},
        {'n': 'cover', 'f': [5.6, 9.2, 4.0], 't': [10.4, 10.9, 10.6], 'c': {'*': housing(0.75, SAW_D), 'up': cover_top}},
        {'n': 'cover_round', 'f': [6.0, 10.9, 4.6], 't': [10.0, 11.4, 10.0], 'c': housing(0.8, SAW_D)},
        {'n': 'filter_knob', 'f': [7.4, 11.4, 8.2], 't': [8.6, 12.0, 9.4], 'c': plain(BLK)},
        {'n': 'decal', 'f': [5.15, 6.0, 3.6], 't': [5.2, 8.4, 6.0], 'c': {'west': decal}},
        # 왼쪽: 시동 하우징 + 손잡이(T자)
        {'n': 'starter', 'f': [4.3, 4.0, 4.0], 't': [5.2, 9.0, 10.4], 'c': {'*': louver}},
        {'n': 'pull_rope', 'f': [3.9, 7.9, 7.0], 't': [4.3, 8.3, 7.4], 'c': plain((220, 220, 200))},
        {'n': 'pull_grip', 'f': [3.2, 7.6, 6.0], 't': [3.9, 8.6, 8.4], 'c': grip},
        # 오른쪽: 머플러 + 클러치 덮개 + 범퍼 스파이크
        {'n': 'muffler', 'f': [10.8, 4.0, 4.0], 't': [11.6, 7.6, 7.0], 'c': muffler},
        {'n': 'clutch', 'f': [8.45, 3.4, -0.6], 't': [11.2, 8.6, 3.2], 'c': {'*': housing(0.75, BLK2)}},
        {'n': 'spike1', 'f': [10.9, 3.6, -1.2], 't': [11.3, 4.6, -0.6], 'c': plain(STEEL)},
        {'n': 'spike2', 'f': [10.9, 5.0, -1.2], 't': [11.3, 6.0, -0.6], 'c': plain(STEEL)},
        {'n': 'oil_cap', 'f': [10.0, 9.2, 0.0], 't': [10.8, 9.8, 1.0], 'c': plain(BLK)},
        {'n': 'fuel_cap', 'f': [6.0, 3.0, 9.6], 't': [7.0, 3.4, 10.6], 'c': plain(BLK)},
        # 뒤 손잡이 (방아쇠·잠금쇠)
        {'n': 'rear_grip', 'f': [7.15, 3.8, 11.2], 't': [8.85, 5.6, 16.0], 'c': grip},
        {'n': 'rear_top', 'f': [7.15, 7.6, 11.2], 't': [8.85, 9.2, 15.4], 'c': housing(0.75, BLK2)},
        {'n': 'rear_post', 'f': [7.15, 3.8, 15.4], 't': [8.85, 9.2, 16.6], 'c': housing(0.75, BLK2)},
        {'n': 'trigger', 'f': [7.6, 3.0, 11.6], 't': [8.4, 3.8, 12.8], 'c': plain(SAW)},
        {'n': 'lockout', 'f': [7.6, 9.2, 12.4], 't': [8.4, 9.6, 13.6], 'c': plain(SAW)},
        # 앞 감싸는 손잡이: 위로 넘어 왼쪽 아래로
        {'n': 'top_front', 'f': [7.3, 10.6, 2.2], 't': [8.7, 14.2, 3.4], 'c': grip},
        {'n': 'top_bar', 'f': [3.6, 13.0, 2.2], 't': [8.7, 14.2, 3.4], 'c': grip},
        {'n': 'wrap_left', 'f': [3.6, 4.2, 2.2], 't': [4.4, 14.2, 3.4], 'c': grip},
        # 체인 브레이크 (앞 손보호대)
        {'n': 'brake', 'f': [4.4, 9.8, 1.2], 't': [10.6, 15.0, 1.8], 'c': housing(0.7, BLK2)},
        # 안내판 + 노즈
        {'n': 'bar', 'f': [7.6, 4.3, -10.5], 't': [8.4, 7.3, 0.0], 'c': {'*': bar, 'up': plain(STEEL), 'down': plain(STEEL)}},
        {'n': 'nose', 'f': [7.6, 4.6, -11.3], 't': [8.4, 7.0, -10.5], 'c': plain((150, 152, 158))},
        # 체인 (프레임마다 무늬가 밀림 → 돌아가는 것처럼)
        {'n': 'chain_top', 'f': [7.45, 7.3, -11.3], 't': [8.55, 7.8, 0.2], 'c': {'*': ch, 'east': ch, 'west': ch}},
        {'n': 'chain_bot', 'f': [7.45, 3.8, -11.3], 't': [8.55, 4.3, 0.2], 'c': {'*': ch}},
        {'n': 'chain_nose', 'f': [7.45, 3.8, -11.8], 't': [8.55, 7.8, -11.3], 'c': {'*': cv}},
    ]


CS_DISP = disp(gui_rot=(20, 55, 0), gui_s=0.62, gui_t=(1, 0, 0), tp_t=(0, 2.5, -1.5), tp_r=(90, 0, 0), tp_s=0.78, fp_t=(-2, 2, -2), fp_r=(0, 8, 0), fp_s=0.9, ground_s=0.4)
for i in range(3):   # 0 = 멈춤, 1·2 = 돌아가는 프레임 (같은 무늬 시드라 체인만 다름)
    build('chainsaw' if i == 0 else 'chainsaw_run%d' % i, chainsaw_boxes(i), CS_DISP, size=256, faces_px=3, seed=7700)

# 부목을 대는 중(3인칭): 손에서 아래로 정강이를 따라 눕힘
build('splint_using', SPLINT_B, disp(gui_rot=(20, -135, -35), gui_s=1.0, tp_t=(0, 1, -4), tp_r=(-90, 0, 0), tp_s=0.6, fp_t=(0, 3.5, 0), fp_r=(0, -10, 15), fp_s=0.6), faces_px=3)

# ── 모델 사이 연결: 부목 대는 중 / 전기톱 체인 돌아가는 프레임 ──
def _patch(name, fn):
    p = os.path.join(MOD, name + '.json')
    d = json.load(open(p))
    fn(d)
    json.dump(d, open(p, 'w'), indent=1)


_patch('splint', lambda d: d.update(overrides=[{'predicate': {'tycooncraft:using': 1}, 'model': 'tycooncraft:item/splint_using'}]))
_patch('splint_using', lambda d: d.update(textures={'0': 'tycooncraft:item/med/splint', 'particle': 'tycooncraft:item/med/splint'}))
if os.path.exists(os.path.join(TEX, 'splint_using.png')):
    os.remove(os.path.join(TEX, 'splint_using.png'))
_patch('chainsaw', lambda d: d.update(overrides=[{'predicate': {'tycooncraft:chain': 0.5}, 'model': 'tycooncraft:item/chainsaw_run1'},
                                                 {'predicate': {'tycooncraft:chain': 1}, 'model': 'tycooncraft:item/chainsaw_run2'}]))
