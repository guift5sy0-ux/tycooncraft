# v0.43.64 차량 제작기 블록 모델 다시 그리기: 정비소 작업대
#  아래: 빨간 바퀴 달린 공구 서랍장 (서랍 + 크롬 손잡이 + 옆 손잡이 + 바퀴)
#  위: 체커 철판 상판(앞 노랑·검정 줄) + 고무 매트 + V8 엔진(주황 헤드 커버, 둥근 에어 클리너, 앞 풀리)
#      + 세워 둔 타이어(휠 스포크) + 소켓 공구함 + 자동차 배터리
#  뒤: 구멍 뚫린 공구판(핸들·스패너·드라이버 걸림) + 위 작업등
# 앞 = north (z=0) 가 플레이어 쪽. 면 해상도 2px/칸 (32 해상도)
import sys, os, math, random, json
sys.path.insert(0, os.path.dirname(__file__))
from voxlib import build, shade

FP = 2
RED = (184, 42, 38)
RED_D = (118, 22, 22)
GAP = (58, 14, 16)
CHROME = (222, 226, 232)
CHROME_D = (140, 146, 156)
BLACK = (30, 30, 34)
STEEL = (164, 170, 180)
ALU = (176, 180, 186)
ORANGE = (230, 122, 30)
PANEL = (66, 80, 104)
HOLE = (34, 40, 54)
YEL = (240, 196, 40)


def n(c, a=0.04):
    return shade(c, 1 + random.uniform(-a, a))


def flat(c, edge=0.82, a=0.04):
    def p(x, y, w, h):
        f = 1 + random.uniform(-a, a)
        if y == 0:
            f *= 1.1
        if x == 0 or x == w - 1 or y == h - 1:
            f *= edge
        return shade(c, f)
    return p


# ── 서랍장 ──
def drawers(x, y, w, h):
    # 1px 테두리
    if x == 0 or x == w - 1 or y == 0 or y == h - 1:
        return n(RED_D)
    rows = [(1, 3, True), (5, 7, True), (9, 11, False), (13, h - 2, False)]
    for y0, y1, split in rows:
        if y0 <= y <= y1:
            mid = w // 2
            if split and x in (mid - 1, mid):
                return n(GAP)
            # 서랍 안 좌표
            if split:
                xa, xb = (1, mid - 2) if x < mid else (mid + 1, w - 2)
            else:
                xa, xb = 1, w - 2
            if y == y0 + 1 and xa + 2 <= x <= xb - 2:
                return n(CHROME, 0.03) if x != xa + 2 else n(CHROME_D)
            if y == y0 + 2 and xa + 2 <= x <= xb - 2:
                return n(shade(RED, 0.7))
            f = 1.12 if y == y0 else (0.86 if y == y1 else 1)
            if x == xa or x == xb:
                f *= 0.88
            return n(shade(RED, f))
    return n(GAP)


def side_panel(x, y, w, h):
    if x == 0 or x == w - 1 or y == 0 or y == h - 1:
        return n(RED_D)
    if y in (3, 5, 7) and 4 <= x <= w - 5:
        return n(GAP)
    if y in (4, 6, 8) and 4 <= x <= w - 5:
        return n(shade(RED, 1.15))
    # 작은 노란 표지판
    if h - 6 <= y <= h - 3 and w - 9 <= x <= w - 4:
        return n(YEL) if not (y == h - 5 and w - 8 <= x <= w - 5) else n(BLACK)
    return n(shade(RED, 0.95 if x < 2 else 1))


def wheel_side(x, y, w, h):
    if x == w // 2 and y == h // 2:
        return n(CHROME_D)
    return n(BLACK)


# ── 상판 ──
def checker(x, y, w, h):
    f = 1 + random.uniform(-0.03, 0.03)
    if (x % 4 == 1 and y % 4 == 1) or (x % 4 == 3 and y % 4 == 3):
        f *= 1.22
    if (x % 4 == 2 and y % 4 == 2) or (x % 4 == 0 and y % 4 == 0):
        f *= 0.88
    if x == 0 or y == 0:
        f *= 1.12
    if x == w - 1 or y == h - 1:
        f *= 0.78
    return shade(STEEL, f)


def hazard(x, y, w, h):
    return n(YEL if ((x + y) // 2) % 2 == 0 else BLACK)


def mat(x, y, w, h):
    f = 1.0 + (0.35 if y % 2 == 0 else 0) + random.uniform(-0.05, 0.05)
    if x == 0 or y == 0 or x == w - 1 or y == h - 1:
        f = 0.8
    return shade((40, 42, 46), f)


# ── 엔진 ──
def block_side(x, y, w, h):
    f = 1 + random.uniform(-0.04, 0.04)
    if y == 0:
        f *= 1.15
    if y == h - 1:
        f *= 0.7
    if y in (2, h - 3):
        f *= 0.8   # 주물 리브
    if x % 4 == 2 and 2 < y < h - 3 and y % 2 == 0:
        return shade((120, 124, 130), 1)  # 볼트
    return shade(ALU, f)


def block_front(x, y, w, h):   # 타이밍 커버 (어두운 주물)
    if x == 0 or x == w - 1 or y == h - 1:
        return n((70, 74, 82))
    if (x, y) in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        return n(CHROME)
    return n((96, 100, 108), 0.03)


def valve_top(x, y, w, h):
    f = 1.0
    if y % 3 == 1:
        f = 1.25   # 지느러미
    if x == 0 or x == w - 1:
        f *= 0.8
    if y == 0 or y == h - 1:
        f *= 0.8
    return n(shade(ORANGE, f))


def valve_side(x, y, w, h):
    if y == h - 1:
        return n(shade(ORANGE, 0.6))
    if y == h - 2 and x % 4 == 1:
        return n(CHROME)   # 볼트
    return n(shade(ORANGE, 1.1 if y == 0 else 1))


def pleats(x, y, w, h):
    return n((70, 72, 78) if x % 2 == 0 else BLACK)


def lid(x, y, w, h):
    cx, cy = (w - 1) / 2, (h - 1) / 2
    d = math.hypot(x - cx, y - cy)
    f = 1.2 if (x + y) < (w + h) / 2 - 2 else 1.0
    if d < 1.2:
        return n(CHROME_D)
    return n(shade(CHROME, f * (0.85 if x in (0, w - 1) or y in (0, h - 1) else 1)))


def pulley(x, y, w, h):
    cx, cy = (w - 1) / 2, (h - 1) / 2
    d = math.hypot(x - cx, y - cy)
    r = min(w, h) / 2
    if d < 0.7:
        return n((60, 62, 70))
    if d < r - 0.9:
        return n(CHROME, 0.02)
    return n(BLACK)   # 벨트 홈


def manifold(x, y, w, h):
    return n((84, 82, 80) if x % 3 else (58, 56, 56), 0.05)


# ── 타이어 (같은 중심의 상자 3개로 팔각) ──
TC = (12.5, 14.5, 6.8)   # 중심 x, y, z
TR = 3.5


def tire_face(hz, hy):
    def p(x, y, w, h):
        # 1px 당 0.5칸, 가운데 기준 칸 단위 거리
        dz = (x + 0.5) / FP - hz
        dy = (y + 0.5) / FP - hy
        d = math.hypot(dz, dy)
        ang = math.atan2(dy, dz)
        if d < 0.55:
            return n(CHROME_D, 0.02)          # 가운데 캡
        if d < 1.05:
            # 너트 5개
            a = (ang + math.pi) / (2 * math.pi) * 5
            return n((60, 62, 70) if abs(a - round(a)) > 0.25 else CHROME, 0.02)
        if d < 2.2:
            lit = -dz * 0.5 - dy * 0.5   # 왼위가 밝은 오목한 휠
            return n(shade(CHROME, 0.82 + 0.1 * lit / max(d, 0.1)), 0.02)
        if d < 2.5:
            return n((70, 72, 80), 0.02)     # 림 턱
        return n(shade(BLACK, 1.3 if abs(d - 3.0) < 0.25 else 1), 0.03)
    return p


def tread(x, y, w, h):
    return n(BLACK if (y % 3) else (58, 58, 64))


def tread_v(x, y, w, h):
    return n(BLACK if (x % 3) else (58, 58, 64))


# ── 배터리 · 소켓 ──
def battery_side(x, y, w, h):
    if y == 0:
        return n((60, 62, 68))
    if 2 <= y <= 3:
        return n(YEL)
    return n(shade(BLACK, 1.15))


def tray(x, y, w, h):
    return n(shade(RED, 0.9 if y == h - 1 else 1.05))


def tray_top(x, y, w, h):
    if x == 0 or y == 0 or x == w - 1 or y == h - 1:
        return n(RED)
    return n(BLACK)


# ── 뒤 공구판 ──
def toolboard(x, y, w, h):
    X, Y = x, y
    # 핸들 (가운데 (7.5, 9), 반지름 5)
    cx, cy = 7.0, 9.5
    d = math.hypot(X - cx, Y - cy)
    if 4.0 <= d <= 5.6:
        return n((26, 26, 30) if d > 4.8 else (90, 90, 100))
    if d < 1.3:
        return n(CHROME_D)
    if d < 4.0 and ((abs(Y - cy) < 0.7 and True) or (Y > cy and abs(X - cx) < 0.7)):
        return n((54, 54, 60))
    # 갈고리 (핸들 위)
    if X == 7 and 2 <= Y <= 3:
        return n(CHROME_D)
    # 큰 스패너
    if 15 <= X <= 16 and 5 <= Y <= 18:
        return n(CHROME if X == 15 else shade(CHROME, 0.85))
    if 14 <= X <= 17 and (3 <= Y <= 5 or 18 <= Y <= 20):
        if (Y == 3 and X in (15, 16)) or (Y == 20 and X in (15, 16)):
            return n(PANEL)
        return n(CHROME if X < 16 else shade(CHROME, 0.85))
    # 작은 스패너
    if X == 20 and 6 <= Y <= 15:
        return n(CHROME)
    if 19 <= X <= 21 and (4 <= Y <= 5 or Y == 16):
        return n(CHROME if not (Y == 4 and X == 20) else PANEL)
    # 드라이버 (빨강 손잡이 + 크롬 대)
    if 24 <= X <= 25 and 3 <= Y <= 8:
        return n(RED if X == 24 else shade(RED, 0.8))
    if X == 24 and 9 <= Y <= 16:
        return n(CHROME)
    if X == 25 and 9 <= Y <= 16:
        return n(shade(CHROME, 0.75))
    # 고리 걸이 위치
    if Y == 2 and X in (15, 16, 20, 24, 25):
        return n(CHROME_D)
    # 구멍판
    if x % 3 == 1 and y % 3 == 1:
        return n(HOLE)
    if y == h - 1 or y == h - 2:
        return n(YEL if ((x + y) // 2) % 2 == 0 else BLACK)   # 아래 경고 줄
    return n(shade(PANEL, 1.08 if y < 2 else 1))


def board_back(x, y, w, h):   # 뒤: 테 + X 보강대
    if x == 0 or y == 0 or x == w - 1 or y == h - 1:
        return n((52, 58, 72))
    if abs(x / (w - 1) - y / (h - 1)) < 0.05 or abs(x / (w - 1) - (1 - y / (h - 1))) < 0.05:
        return n((84, 96, 118))
    return n(shade(PANEL, 0.9))


def lamp_down(x, y, w, h):
    if 1 <= y <= h - 2 and 2 <= x <= w - 3:
        return n((255, 244, 200), 0.02)
    return n((50, 54, 62))


B = []


def add(name, f, t, c, r=None):
    B.append({'n': name, 'f': f, 't': t, 'c': c, **({'r': r} if r else {})})


dark = flat((52, 56, 64))
# 바퀴 4개
for x0, z0 in ((1.2, 1.6), (13.3, 1.6), (1.2, 13.4), (13.3, 13.4)):
    add('caster', [x0, 0, z0], [x0 + 1.5, 1.5, z0 + 1], {'east': wheel_side, 'west': wheel_side, '*': flat(BLACK)})
    add('caster_m', [x0 - 0.2, 1.4, z0 - 0.4], [x0 + 1.7, 1.8, z0 + 1.4], flat(CHROME_D))
# 서랍장 몸통
add('cab', [0.5, 1.8, 0.8], [15.5, 10, 15.2], {'north': drawers, 'east': side_panel, 'west': side_panel, 'south': flat(RED), 'up': flat(RED_D), 'down': dark})
# 옆 손잡이 (오른쪽)
add('handle', [15.5, 8.2, 3.5], [16.2, 8.8, 12.5], flat(CHROME))
add('handle_a', [15.5, 7.8, 3.5], [16.2, 8.8, 4.1], flat(CHROME_D))
add('handle_b', [15.5, 7.8, 11.9], [16.2, 8.8, 12.5], flat(CHROME_D))
# 상판
add('top', [0, 10, 0], [16, 11, 16], {'up': checker, 'north': hazard, '*': flat(STEEL)})
add('mat', [1, 11, 2.5], [10, 11.15, 12], {'up': mat, '*': flat((40, 42, 46))})
# 엔진 (크랭크축이 앞뒤, 풀리가 앞)
E0 = 11.15
add('eng', [2.8, E0, 4], [8.2, 14.4, 10.6], {'north': block_front, 'south': block_side, 'east': block_side, 'west': block_side, 'up': flat((120, 124, 130)), 'down': dark})
add('pan', [3.2, E0, 4.4], [7.8, E0 + 0.6, 10.2], flat((70, 74, 82)))
add('vc_l', [2.6, 14.4, 4.4], [4.8, 15.6, 10.2], {'up': valve_top, '*': valve_side})
add('vc_r', [6.2, 14.4, 4.4], [8.4, 15.6, 10.2], {'up': valve_top, '*': valve_side})
add('cap', [3.2, 15.6, 8.6], [4.2, 16.1, 9.6], flat(BLACK))
add('intake', [4.8, 14.4, 4.9], [6.2, 15.8, 9.7], flat((72, 76, 86)))
# 에어 클리너 (둥근: 같은 중심 상자 둘)
cx, cz = 5.5, 7.3
for i, (hx, hz) in enumerate(((1.6, 1.0), (1.0, 1.6))):
    add(f'filt{i}', [cx - hx, 15.8, cz - hz], [cx + hx, 16.6, cz + hz], {'up': lid, 'down': dark, '*': pleats})
    add(f'lid{i}', [cx - hx - 0.1, 16.6, cz - hz - 0.1], [cx + hx + 0.1, 17.0, cz + hz + 0.1], {'up': lid, '*': flat(CHROME)})
add('nut', [cx - 0.25, 17.0, cz - 0.25], [cx + 0.25, 17.5, cz + 0.25], flat(CHROME_D))
# 배기 매니폴드 (양옆)
add('ex_r', [8.2, 12.8, 5], [8.9, 13.6, 9.6], manifold)
add('ex_rp', [8.2, 11.6, 8.8], [8.9, 12.8, 9.6], manifold)
add('ex_l', [2.1, 12.8, 5], [2.8, 13.6, 9.6], manifold)
# 앞 풀리 · 발전기 · 벨트
add('pulley', [4.5, 11.5, 3.3], [6.5, 13.5, 4], {'north': pulley, '*': flat(CHROME_D)})
add('alt', [6.8, 13.2, 3.5], [7.9, 14.3, 4.2], {'north': pulley, '*': flat(ALU)})
add('belt', [5.8, 13.3, 3.6], [7.0, 13.6, 3.7], flat(BLACK))
# 타이어 (세워 둠, 휠이 앞(북)을 봄). 앞뒤 면이 겹치지 않게 상자마다 두께를 조금씩 다르게
cxT, cyT, czT = TC
for i, (hx, hy, hz) in enumerate(((1.5, TR, 1.3), (TR, 1.5, 1.2), (2.5, 2.5, 1.25))):
    face = tire_face(hx, hy)
    add(f'tire{i}', [cxT - hx, cyT - hy, czT - hz], [cxT + hx, cyT + hy, czT + hz],
        {'north': face, 'south': face, 'up': tread, 'down': tread, 'east': tread, 'west': tread})
# 소켓 공구함 (앞 오른쪽)
add('tray', [10.2, 11, 0.6], [15.4, 11.6, 2.7], {'up': tray_top, '*': tray})
for i, hgt in enumerate((0.5, 0.6, 0.7, 0.8, 0.9)):
    x0 = 10.55 + i * 0.95
    add(f'sock{i}', [x0, 11.6, 1.25], [x0 + 0.7, 11.6 + hgt, 1.95], {'up': flat(CHROME_D), '*': flat(CHROME)})
# 배터리 (뒤 오른쪽)
add('batt', [10.6, 11, 10.6], [15, 13.8, 14.2], {'up': flat((60, 62, 68)), '*': battery_side})
add('term_p', [11.1, 13.8, 11.3], [11.8, 14.3, 12], flat((200, 40, 36)))
add('term_n', [13.8, 13.8, 11.3], [14.5, 14.3, 12], flat(CHROME_D))
# 뒤 공구판 + 기둥 + 작업등
add('board', [1, 11, 15], [15, 21.5, 15.8], {'north': toolboard, 'south': board_back, '*': flat(PANEL)})
add('post_l', [0, 11, 14.6], [1, 22, 16], flat((60, 64, 72)))
add('post_r', [15, 11, 14.6], [16, 22, 16], flat((60, 64, 72)))
add('lamp', [0, 21.5, 13.4], [16, 22.6, 16], {'down': lamp_down, '*': flat((60, 64, 72))})

disp = {
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [0.5] * 3},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25] * 3},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, -2, 0], 'scale': [0.5] * 3},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 0], 'scale': [0.24] * 3},
    'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, 0], 'scale': [0.24] * 3},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0.5, 0], 'scale': [0.24] * 3},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0.5, 0], 'scale': [0.24] * 3},
}
build('vehicle_workbench', B, disp, size=256, faces_px=FP, seed=4364, texdir='block/vehicle_workbench', moddir='block')
p = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft', 'models', 'block', 'vehicle_workbench.json')
m = json.load(open(p))
m['ambientocclusion'] = False
json.dump(m, open(p, 'w'), indent=1)
