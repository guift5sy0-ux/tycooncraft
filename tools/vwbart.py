# v0.43.63 차량 제작기: 블록 모델(복셀) + 차량 전용 부품 9종 아이콘(16x16, 기존 부품처럼 진한 외곽선 + 위 밝음/아래 어두움)
import sys, os, math, random
sys.path.insert(0, os.path.dirname(__file__))
from PIL import Image
from voxlib import build, plain, shade

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')
OUT = (22, 20, 24, 255)


# ── 16x16 아이콘 붓 ─────────────────────────────────────────
class Icon:
    def __init__(self):
        self.px = {}

    def put(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.px[(x, y)] = c if len(c) == 4 else c + (255,)

    def rect(self, x0, y0, x1, y1, c, light=1.18, dark=0.72, top=True):
        """채운 사각형 (포함 범위), 위·왼 밝게 아래·오른 어둡게"""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                f = 1.0
                if top and (y == y0 or x == x0): f = light
                if y == y1 or x == x1: f = dark
                self.put(x, y, shade(c, f))

    def line(self, x0, y0, x1, y1, c):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            self.put(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)

    def disk(self, cx, cy, r, c, inner=None, ri=0.0):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d <= r:
                    f = 1.15 if (x + 0.5 - cx) + (y + 0.5 - cy) < -r * 0.5 else 0.78 if (x + 0.5 - cx) + (y + 0.5 - cy) > r * 0.6 else 1.0
                    col = inner if (inner and d <= ri) else c
                    self.put(x, y, shade(col, f))

    def outline(self):
        """불투명 픽셀 둘레에 진한 외곽선"""
        add = {}
        for (x, y) in list(self.px):
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if q not in self.px and 0 <= q[0] < 16 and 0 <= q[1] < 16:
                    add[q] = OUT
        self.px.update(add)

    def save(self, name):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for (x, y), c in self.px.items():
            im.putpixel((x, y), c)
        im.save(os.path.join(ROOT, 'textures', 'item', name + '.png'))
        return im


STEEL = (150, 158, 170)
DSTEEL = (92, 98, 110)
GUN = (64, 68, 78)
RUBBER = (38, 38, 42)
GOLD = (222, 176, 64)
BLUE = (56, 110, 190)
GREEN = (60, 150, 80)
RED = (190, 56, 50)
GLASS = (150, 200, 225)
ORANGE = (230, 130, 40)
icons = {}

# 1 차체 프레임: 위에서 본 사다리꼴 철골 (긴 레일 2줄 + 가로대 3개 + 사이가 뚫림)
i = Icon()
i.rect(1, 2, 14, 3, STEEL)
i.rect(1, 12, 14, 13, STEEL)
for x in (1, 7, 13):
    i.rect(x, 4, x + 1, 11, DSTEEL, top=False)
for (x, y) in ((4, 5), (5, 6), (10, 5), (11, 6), (4, 10), (5, 9), (10, 10), (11, 9)):
    i.put(x, y, DSTEEL)
for x in (1, 14):
    i.put(x, 2, (230, 236, 242)); i.put(x, 12, (230, 236, 242))
i.outline(); icons['chassis_frame'] = i.save('chassis_frame')

# 2 서스펜션: 코일 스프링 + 위·아래 마운트 + 쇼바 봉
i = Icon()
i.rect(4, 1, 11, 2, DSTEEL)
i.rect(4, 13, 11, 14, DSTEEL)
i.rect(7, 2, 8, 13, (200, 205, 212), top=False)
for k, y in enumerate(range(3, 13, 2)):
    i.line(4, y, 11, y + 1, (210, 60, 50) if k % 2 == 0 else (240, 90, 70))
    i.put(4, y + 1, (150, 40, 34)); i.put(11, y, (150, 40, 34))
i.outline(); icons['suspension'] = i.save('suspension')

# 3 변속기: 주물 상자 + 큰 기어 두 개 + 축
i = Icon()
i.rect(1, 5, 14, 13, GUN)
for y in range(7, 12, 2):
    i.line(2, y, 13, y, shade(GUN, 0.85))
i.disk(5.5, 6.5, 3.6, STEEL, inner=DSTEEL, ri=1.3)
i.disk(10.5, 6.5, 2.8, (190, 196, 204), inner=DSTEEL, ri=1.0)
for a in range(8):
    ang = a * math.pi / 4
    i.put(round(5.5 + math.cos(ang) * 4.2 - 0.5), round(6.5 + math.sin(ang) * 4.2 - 0.5), STEEL)
i.rect(14, 8, 15, 10, DSTEEL)
i.outline(); icons['transmission'] = i.save('transmission')

# 4 전자 제어장치(ECU): 알루미늄 상자 + 녹색 기판 창 + 커넥터 핀
i = Icon()
i.rect(1, 3, 14, 12, (170, 176, 186))
i.rect(3, 5, 10, 10, GREEN)
i.rect(5, 6, 7, 8, (30, 34, 38), top=False)
i.put(9, 6, GOLD); i.put(9, 8, GOLD); i.put(4, 9, GOLD)
i.rect(11, 5, 13, 10, (60, 64, 72), top=False)
for y in range(5, 11, 2):
    i.put(12, y, GOLD)
for x in range(3, 13, 2):
    i.put(x, 13, GOLD)
i.put(12, 4, (90, 230, 120))
i.outline(); icons['ecu'] = i.save('ecu')

# 5 대형 엔진: V형 블록 + 빨간 헤드 커버 2개 + 흡기 + 풀리
i = Icon()
i.rect(2, 6, 13, 13, GUN)
i.rect(1, 3, 6, 6, RED)
i.rect(9, 3, 14, 6, RED)
i.rect(6, 1, 9, 4, (190, 196, 204))
for x in (2, 4, 10, 12):
    i.put(x, 4, (240, 120, 110))
for y in range(8, 13, 2):
    i.line(3, y, 12, y, shade(GUN, 0.8))
i.disk(3.5, 11.5, 2.2, STEEL, inner=DSTEEL, ri=0.8)
i.outline(); icons['heavy_engine'] = i.save('heavy_engine')

# 6 방탄 유리: 두꺼운 다층 유리판 + 강철 테 + 반사광
i = Icon()
i.rect(1, 2, 14, 13, DSTEEL)
i.rect(3, 4, 12, 11, GLASS, light=1.1, dark=0.85)
for k in range(3):
    i.line(4 + k * 3, 10, 7 + k * 3, 5, (230, 246, 255) if k == 0 else (200, 230, 245))
i.put(2, 3, (200, 206, 214)); i.put(13, 3, (200, 206, 214)); i.put(2, 12, (60, 64, 72)); i.put(13, 12, (60, 64, 72))
i.outline(); icons['armored_glass'] = i.save('armored_glass')

# 7 궤도: 긴 고리 + 궤도판 줄 + 안쪽 바퀴 3개
i = Icon()
for x in range(1, 15):
    for y in (3, 12):
        i.put(x, y, shade(RUBBER, 1.3 if x % 2 else 0.9))
for y in range(4, 12):
    i.put(1, y, shade(RUBBER, 1.2)); i.put(14, y, shade(RUBBER, 0.8))
i.rect(2, 4, 13, 11, (60, 62, 70), top=False)
for cx in (4.5, 8, 11.5):
    i.disk(cx, 8, 2.3, (120, 126, 136), inner=(70, 74, 82), ri=0.9)
i.outline(); icons['tank_track'] = i.save('tank_track')

# 8 로터: 가운데 허브 + 대각선 날개 4개
i = Icon()
for ang in (0.35, 0.35 + math.pi / 2, 0.35 + math.pi, 0.35 + 3 * math.pi / 2):
    for t in range(2, 8):
        x = 7.5 + math.cos(ang) * t; y = 7.5 + math.sin(ang) * t
        i.put(round(x), round(y), (80, 86, 96))
        i.put(round(x + math.cos(ang + math.pi / 2)), round(y + math.sin(ang + math.pi / 2)), (130, 136, 148))
    tx, ty = 7.5 + math.cos(ang) * 7, 7.5 + math.sin(ang) * 7
    i.put(round(tx), round(ty), (240, 200, 60))
i.disk(8, 8, 2.4, STEEL, inner=(50, 52, 58), ri=0.9)
i.outline(); icons['rotor'] = i.save('rotor')

# 9 제트 엔진: 원통 몸통 + 앞 흡입구 팬 + 뒤 노즐 불꽃
i = Icon()
i.rect(3, 4, 11, 11, (120, 126, 138))
for x in range(4, 11, 2):
    i.line(x, 5, x, 10, (150, 156, 168))
i.disk(3.5, 7.5, 3.8, DSTEEL, inner=(40, 44, 52), ri=2.6)
for a in range(6):
    ang = a * math.pi / 3
    i.line(3, 7, round(3 + math.cos(ang) * 2), round(7 + math.sin(ang) * 2), (170, 176, 186))
i.rect(12, 5, 13, 10, (70, 72, 80))
for y in range(6, 10):
    i.put(14, y, ORANGE)
i.put(15, 7, (255, 220, 90)); i.put(15, 8, (255, 220, 90))
i.outline(); icons['jet_engine'] = i.save('jet_engine')

# 미리보기
big = Image.new('RGBA', (len(icons) * 130, 128), (198, 198, 198, 255))
for k, im in enumerate(icons.values()):
    z = im.resize((128, 128), 0)
    big.paste(z, (k * 130, 0), z)
big.save('/tmp/vwb_icons.png')


# ── 차량 제작기 블록 (복셀): 파란 강철 작업대 + 줄무늬 철판 상판 + 위 엔진 블록 + 옆 타이어 + 뒤 노란 크레인 ─────
BLUE_P = (52, 96, 168)
YEL = (236, 190, 40)


def tread(x, y, w, h):   # 줄무늬 철판 (체커 플레이트)
    f = 1 + random.uniform(-0.04, 0.04)
    if (x + y) % 4 == 0 and x % 2 == 0:
        f *= 1.25
    if x == 0 or y == 0:
        f *= 1.15
    if x == w - 1 or y == h - 1:
        f *= 0.75
    return shade((150, 156, 166), f)


def hazard(x, y, w, h):
    return shade(YEL if ((x + y) // 3) % 2 == 0 else (30, 30, 34), 1 + random.uniform(-0.04, 0.04))


def tire_side(x, y, w, h):
    cx, cy = (w - 1) / 2, (h - 1) / 2
    d = math.hypot(x - cx, y - cy) / (min(w, h) / 2)
    if d < 0.38:
        return shade((170, 176, 186), 1.1 if x < cx else 0.85)
    if d < 0.5:
        return shade((60, 62, 68), 1)
    return shade((32, 32, 36), 1.0 + (0.12 if (int(math.atan2(y - cy, x - cx) * 6) % 2) else 0))


def toolbox(x, y, w, h):
    if y in (h // 3, 2 * h // 3):
        return shade((120, 30, 28), 1)
    if y == h // 3 + 1 and w // 3 < x < 2 * w // 3:
        return shade((210, 210, 214), 1)
    return shade(RED, (1.15 if y == 0 else 0.8 if y == h - 1 else 1) * (1 + random.uniform(-0.04, 0.04)))


def engine_side(x, y, w, h):
    if y < h * 0.35:
        return shade(RED, 1.1 if y == 0 else 1)
    if (x % 3 == 0) and y > h * 0.45:
        return shade(GUN, 0.75)
    return shade(GUN, 1 + random.uniform(-0.05, 0.05))


B = []
add = lambda n, f, t, c, r=None: B.append({'n': n, 'f': f, 't': t, 'c': c, **({'r': r} if r else {})})
blue = plain(BLUE_P, 0.05, 0.75)
steel = plain((150, 156, 166), 0.05, 0.8)
dark = plain((54, 58, 66), 0.05, 0.8)
# 다리 4개 + 아래 선반 + 가로대
for x0, z0 in ((1, 1), (13, 1), (1, 13), (13, 13)):
    add('leg', [x0, 0, z0], [x0 + 2, 9, z0 + 2], blue)
    add('foot', [x0 - 0.5, 0, z0 - 0.5], [x0 + 2.5, 0.8, z0 + 2.5], dark)
add('shelf', [1.5, 2.5, 1.5], [14.5, 3.2, 14.5], {'up': tread, '*': steel})
add('rail_f', [1, 7.6, 1], [15, 8.6, 2], blue)
add('rail_b', [1, 7.6, 14], [15, 8.6, 15], blue)
add('apron', [0.5, 8.6, 0.5], [15.5, 9.4, 15.5], {'north': hazard, 'south': hazard, 'east': hazard, 'west': hazard, '*': dark})
add('top', [0, 9.4, 0], [16, 10.4, 16], {'up': tread, '*': steel})
# 상판 위: 엔진 블록 + 공구함
add('eng', [3, 10.4, 6], [9, 14.4, 11], {'north': engine_side, 'south': engine_side, 'east': engine_side, 'west': engine_side, 'up': plain(RED, 0.05, 0.8), 'down': dark})
add('eng_in', [5, 14.4, 7.5], [7, 15.6, 9.5], steel)
add('pulley', [2.2, 11, 7.5], [3, 13, 9.5], plain((170, 176, 186)))
add('tbox', [10.5, 10.4, 2], [14.5, 12.8, 5], {'*': toolbox})
add('wrench', [10, 10.4, 7.5], [15, 10.8, 8.3], plain((200, 205, 212)))
add('wrench_h', [14, 10.4, 7], [15.2, 10.8, 8.8], plain((200, 205, 212)))
# 선반 위 타이어 (세워 둔)
add('tire', [10, 3.2, 8], [12.2, 8.6, 13.4], {'east': tire_side, 'west': tire_side, '*': plain((32, 32, 36), 0.06, 0.85)})
add('jerry', [3, 3.2, 3], [6.5, 6.8, 5], plain((60, 110, 60)))
# 뒤쪽 노란 크레인 (기둥 + 팔 + 사슬 + 갈고리)
add('mast', [1, 10.4, 13], [2.6, 22, 14.6], plain(YEL, 0.05, 0.78))
add('boom', [1, 21, 13], [11, 22.4, 14.6], plain(YEL, 0.05, 0.78))
add('brace', [2, 16, 13.4], [7.5, 17, 14.2], plain((200, 160, 30)), {'angle': 45, 'axis': 'z', 'origin': [2, 16, 13.8]})
add('chain', [9.6, 15.5, 13.5], [10.4, 21, 14.1], plain((90, 94, 102), 0.1, 0.7))
add('hook', [9.2, 14.6, 13.3], [10.8, 15.6, 14.3], dark)

disp = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -1.5, 0], 'scale': [0.5] * 3},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25] * 3},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, -2, 0], 'scale': [0.5] * 3},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 0], 'scale': [0.3] * 3},
    'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 0], 'scale': [0.3] * 3},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.35] * 3},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.35] * 3},
}
build('vehicle_workbench', B, disp, size=512, faces_px=4, seed=4363, texdir='block/vehicle_workbench', moddir='block')
print('done', len(B))
