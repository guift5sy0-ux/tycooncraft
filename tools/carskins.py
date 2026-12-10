# v0.43.71 세단 모양 스킨 (고급 조각 모델). 실행: python3 carskins.py [이름...]
#   lux_sport : 프레스티지 → GT 스포츠 쿠페 (속도↑ 체력↓)
#   lux_wedge : 프레스티지 → 쐐기형 전기 픽업 (스테인리스 판, 직선 면)
#   car_wagon : 세단 S → 프리미엄 왜건
#   mini_cross: 미니 → 각진 소형 크로스오버
import sys, os, math, random
sys.path.insert(0, os.path.dirname(__file__))
from carlib import wheel, kits, item_model, jit, mix, shade, rot
from sculpt import Car, ramp, smooth, lerp

BLACK = (18, 18, 20)
GLOSS = (12, 12, 14)
TRIM = (34, 34, 38)
CHROME = (214, 218, 224)
CARPET = (40, 38, 38)


def lit(c, face, Y=None, y0=0, y1=1, k=0.1):
    """금속 도장 느낌: 위는 밝게 · 아래는 어둡게 · 면 방향 반사"""
    f = {'up': 1.10, 'down': 0.62, 'north': 0.97, 'south': 0.95, 'east': 1.0, 'west': 1.0}[face]
    if Y is not None and face in ('east', 'west', 'north', 'south'):
        t = max(0.0, min(1.0, (Y - y0) / max(0.1, y1 - y0)))
        f *= 0.86 + 0.22 * t
    return shade(c, f)


def riser(c, face, X, Y, Z, hw, ytop_side, front=-99, back=99):
    """썰어낸 단면의 계단 면(앞/뒤 방향)을 이웃 면과 같은 밝기로 (MC 면 음영: 위 1.0 · 앞뒤 0.8 · 옆 0.6)"""
    if face not in ('north', 'south') or Z < front or Z > back:
        return c
    if abs(X - 8) > hw - 0.7 and Y < ytop_side:
        return shade(c, 0.75)     # 옆면에 붙은 얇은 조각 → 옆면 밝기
    return shade(c, 1.25)         # 윗면 계단 → 윗면 밝기


def glass(face, X, Y, Z, tint=(26, 32, 40)):
    """유리: 어두운 색 + 대각선 반사띠"""
    s = (Z * 0.55 + Y * 1.0 + X * 0.15)
    band = (s % 9.0)
    c = tint
    if 1.0 < band < 1.6 or 2.2 < band < 2.5:
        c = mix(tint, (150, 166, 186), 0.45)
    elif face == 'up':
        c = mix(tint, (90, 104, 124), 0.25)
    return jit(c, 0.015)


def mesh(X, Y, a=(14, 14, 16), b=(46, 48, 52), n=2.6):
    """벌집 그릴"""
    u, v = X * n, Y * n
    if (int(u + (int(v) % 2) * 0.5) + int(v)) % 2 == 0 and (u % 1) > 0.25 and (v % 1) > 0.25:
        return jit(a, 0.02)
    return jit(b, 0.03)


def save(name, car, wheel_name, R, TW, wstyle, wheels, kitd, item, scale, seed, atlas=2048):
    car.m.build(name + '_body', size=atlas, seed=seed)
    wheel(name + '_wheel', R, TW, wstyle, seed=seed + 1)
    kits(name, kitd, zs=4.0)
    disp = {'gui': {'rotation': [30, 225, 0], 'translation': [0, 1.2, 0], 'scale': [scale] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [scale / 2] * 3},
            'fixed': {'rotation': [0, 90, 0], 'translation': [0, 1, 0], 'scale': [scale * 1.05] * 3},
            'thirdperson_righthand': {'rotation': [70, 45, 0], 'translation': [0, 1, 0], 'scale': [scale / 2] * 3},
            'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 2, 0], 'scale': [scale / 1.6] * 3}}
    item_model(item, name + '_body', name + '_wheel', wheels, disp)
    return wheels


# ═══════════════════════════ GT 스포츠 쿠페 ═══════════════════════════
def lux_sport():
    name = 'lux_sport'
    P = (178, 18, 24)        # 로소 레드 (메탈릭)
    ROOF = (16, 16, 18)      # 검은 지붕 (카본 느낌)
    zF, zR = -14.8, 30.2
    WZF, WZR, R, TW, WX = -5.6, 22.0, 3.45, 3.0, 8.85
    wsb, roof0, roof1, rgl = 2.6, 10.6, 14.4, 21.2     # 유리 밑, 지붕 앞·뒤, 뒷유리 끝

    def W(z):   # 평면 반폭: 코 → 앞펜더 → 허리 잘록 → 뒤 엉덩이 → 꼬리
        return smooth(z, [(zF, 8.2), (-13.0, 9.3), (-8.5, 9.95), (-4.0, 10.05), (3.0, 9.7), (10.0, 9.55),
                          (17.0, 10.1), (21.5, 10.45), (25.5, 10.2), (28.2, 9.45), (29.5, 8.8), (zR, 8.3)])

    def hood(z):
        return smooth(z, [(zF, 6.2), (-14.3, 6.45), (-11.0, 6.95), (-5.0, 7.5), (0.0, 7.95), (wsb, 8.35)])

    def fender(z):   # 앞 펜더 마루 (보닛보다 높음)
        return smooth(z, [(zF, 6.2), (-13.4, 6.8), (-9.0, 7.75), (-5.6, 8.35), (-1.5, 8.35), (wsb, 8.45)])

    def belt(z):     # 옆 어깨선 (뒤로 갈수록 올라가 뒷바퀴 위에서 근육)
        return smooth(z, [(wsb, 8.5), (12.0, 8.85), (18.0, 9.35), (22.0, 9.75), (26.0, 9.9), (zR, 9.6)])

    def top(z):      # 지붕선 (옆에서 본 실루엣)
        return smooth(z, [(wsb, 8.5), (5.0, 9.9), (8.0, 11.6), (roof0, 12.55), (12.4, 12.85), (roof1, 12.65),
                          (17.5, 11.6), (rgl, 10.45), (25.0, 9.95), (28.3, 10.15), (29.3, 10.2), (zR, 9.7)])

    def sill(z):
        return 1.25

    def bottom_front(z):   # 앞 범퍼 아래 (립)
        return 1.0 if z < -12.5 else 1.25

    def dlo(Z, Y):   # 옆 유리 모양 (안쪽 = 유리, 바깥 = 기둥)
        if Z < 3.6 or Z > 19.4:
            return False
        ytop = top(Z) - 0.35
        if Y > ytop:
            return False
        if Y < belt(Z) + 0.15:
            return False
        # A필러: 앞유리 선에서 안으로 0.6
        if Z < roof0 and Y > belt(Z) + (Z - 3.6) * 0.62 + 0.1:
            return False
        # C필러 (쐐기)
        if Z > 15.0 and Y > belt(Z) + (19.4 - Z) * 0.78:
            return False
        return True

    def gW(z, y):   # 유리 반폭 (텀블홈: 위로 갈수록 좁게)
        b, t = belt(z), max(belt(z) + 0.1, top(z))
        k = (y - b) / max(0.1, t - b)
        return W(z) - 1.05 - 1.25 * k

    def section(z):
        w = W(z)
        bands = []
        y0 = bottom_front(z)
        if z > zR - 3.0:
            y0 = 2.6   # 디퓨저 위
        # 문턱 (안으로 살짝)
        bands.append((y0, 2.4, w - 0.45, 'rocker'))
        if z < wsb:
            h, f = hood(z), fender(z)
            mid = min(h, f)
            bands.append((2.4, mid - 0.55, w, 'paint'))
            bands.append((mid - 0.55, mid, w - 0.35, 'paint'))
            if f > h + 0.05:   # 펜더 마루
                bands.append((h, f - 0.3, w - 0.2, 'paint', None, w - 3.0))
                bands.append((f - 0.3, f, w - 0.55, 'paint', None, w - 2.7))
            return bands
        b, t = belt(z), top(z)
        bands.append((2.4, b - 1.2, w, 'paint'))
        bands.append((b - 1.2, b - 0.45, w - 0.12, 'paint'))
        bands.append((b - 0.45, b, w - 0.5, 'paint'))
        if z < rgl:
            # 유리 (두 겹: 텀블홈)
            gm = b + (t - b) * 0.5
            if z < roof0:
                fc = ['north', 'up', 'east', 'west']
            elif z > roof1:
                fc = ['south', 'up', 'east', 'west']
            else:
                fc = None
            top_part = 'glass' if (z < roof0 or z > roof1) else 'roof'
            gl_top = t - (0.45 if top_part == 'roof' else 0)
            bands.append((b, gm, W(z) - 1.1, 'glass', fc))
            bands.append((gm, gl_top, W(z) - 1.75, 'glass', fc))
            if top_part == 'roof':
                bands.append((gl_top, t, W(z) - 1.95, 'roof'))
        else:
            # 뒤 덱 (엔진 덮개 · 덕테일)
            bands.append((b, t, w - 0.9 - (t - b) * 0.4, 'paint'))
        return bands

    def hollow(z):
        if 3.0 < z < 19.0:
            return (2.7, 0.55, 12.0)
        return None

    def paint(part, face, X, Y, Z):
        ax = abs(X - 8)
        if part == 'well':
            if face in ('east', 'west', 'down'):
                return jit((10, 10, 11), 0.03)
            part = 'paint'
        if part == 'rocker':
            return jit(lit(BLACK, face), 0.03)
        if part == 'roof':
            if face == 'down':
                return jit((52, 50, 50), 0.04)   # 알칸타라 천장
            return jit(lit(ROOF, face), 0.02)
        if part == 'glass':
            inner = (face == 'east' and X < 8) or (face == 'west' and X > 8)
            if inner:
                return jit(TRIM, 0.03)
            if face in ('east', 'west'):
                if not dlo(Z, Y):
                    return jit(lit(ROOF, face), 0.02)   # 검은 기둥 (지붕과 이어짐)
                if abs(Z - 12.2) < 0.12 and Y < top(Z) - 0.5:
                    return jit(GLOSS, 0.02)              # 옆유리 나눔선 (프레임리스 문 · 쿼터창)
                return glass(face, X, Y, Z)
            # 앞·뒤 유리: 가장자리 검은 테 (세라믹 프릿)
            g = gW(Z, Y)
            if ax > g - 0.55:
                return jit(lit(ROOF, face), 0.02)
            if face == 'up' and Z > roof1 and Z > rgl - 0.9:
                return jit(GLOSS, 0.02)
            return glass('up', X, Y, Z)
        if part == 'seat':
            if face == 'up' and abs(ax - 3.6) < 0.25:
                return jit((150, 16, 22), 0.03)          # 시트 빨간 스티치
            return jit(shade((26, 26, 28), 1.1 if face == 'up' else 0.85), 0.04)
        if part == 'dash':
            return jit(shade((22, 22, 24), 1.05 if face == 'up' else 0.9), 0.03)
        if part == 'carpet':
            return jit(CARPET, 0.05)
        if part in ('black', 'trim'):
            return jit(lit(BLACK if part == 'black' else TRIM, face), 0.03)
        if part == 'carbon':
            return jit((34, 34, 38) if (int(X * 3) + int(Z * 3)) % 2 else (22, 22, 26), 0.02)
        if part == 'chrome':
            return jit(lit(CHROME, face), 0.02)
        if part == 'exhaust':
            return jit((30, 28, 26) if face == 'south' and ax % 1.7 < 1.2 else lit((150, 150, 156), face), 0.03)
        if part == 'lamp':
            return lamp(face, X, Y, Z)
        if part == 'tail':
            return tail(face, X, Y, Z)
        if part == 'caliper':
            return jit((200, 20, 24), 0.03)
        if part == 'mirror_glass':
            return glass(face, X, Y, Z, (40, 50, 64))
        # ── 차체 ──
        c = P
        # 실내 쪽 (문 안쪽): 가죽 트림
        if (face == 'east' and X < 8 - 6) or (face == 'west' and X > 8 + 6):
            if 3.0 < Z < 19.0 and 2.7 < Y < 9.8 and ax < W(Z) - 0.3:
                return jit((30, 28, 28) if Y < belt(Z) - 1.2 else (120, 14, 20), 0.03)
        if face == 'up' and 2.4 < Y < 2.8 and 3.0 < Z < 19.0 and ax < W(Z) - 0.6:
            return jit(CARPET, 0.05)
        # 앞 얼굴: 큰 아래 흡기구 · 양옆 흡기구 · 번호판 자리
        if face == 'north' and Z < -11.5:
            if 1.3 < Y < 3.7 and ax < 5.2:
                return mesh(X, Y)
            if 1.5 < Y < 4.0 and 6.0 < ax < 8.4:
                return mesh(X, Y, n=3.2)
            if 3.7 <= Y < 4.0 and ax < 5.4:
                return jit(lit(BLACK, face), 0.02)
        if face in ('up', 'north') and Z < -11.0:
            lc = lamp(face, X, Y, Z)
            if lc:
                return lc
        # 뒤: 꼬리등 · 디퓨저 · 번호판
        if face == 'south' and Z > zR - 0.2:
            t_ = tail(face, X, Y, Z)
            if t_:
                return t_
            if 4.0 < Y < 5.3 and ax < 2.6:
                return plate(X, Y, 4.0, 5.3)
        if face in ('east', 'west'):
            # 문 틈
            if abs(Z - 3.4) < 0.1 and 2.4 < Y < belt(Z) - 0.1:
                return jit(shade(P, 0.45), 0.02)
            if abs(Z - 15.2) < 0.1 and 2.4 < Y < belt(Z) - 0.1:
                return jit(shade(P, 0.45), 0.02)
            # 매립 손잡이
            if 13.0 < Z < 14.6 and abs(Y - (belt(Z) - 0.85)) < 0.16:
                return jit(shade(P, 0.55), 0.02)
            # 앞바퀴 뒤 공기 배출구 (검은 날개 3줄)
            if 0.2 < Z < 2.6 and 3.6 < Y < 5.6:
                return jit((10, 10, 12) if int(Y * 3.2) % 2 else (28, 28, 30), 0.02)
            # 뒤 흡기구 (문 뒤 · 엉덩이 앞)
            if 15.8 < Z < 17.4 and 4.4 < Y < 6.6 - (Z - 15.8) * 0.4:
                return jit((10, 10, 12) if int(Z * 3) % 2 else (24, 24, 26), 0.02)
            # 캐릭터 라인 (앞펜더 → 문 → 뒤엉덩이로 올라감)
            cl = smooth(Z, [(zF, 4.6), (-4.0, 6.2), (10.0, 6.0), (20.0, 7.6), (zR, 7.9)])
            if abs(Y - cl) < 0.13:
                return jit(shade(P, 1.28), 0.02)
            if abs(Y - (cl - 0.28)) < 0.12:
                return jit(shade(P, 0.78), 0.02)
            if Y < 3.0:
                return jit(lit(shade(P, 0.72), face), 0.02)
        if face == 'up' and Z < wsb:
            # 보닛 가운데 불룩 선 · 와이퍼 아래 카울
            if abs(ax - 2.4) < 0.1 and Z < 0.5:
                return jit(shade(P, 0.8), 0.02)
            if Z > wsb - 0.9 and ax < W(Z) - 1.3:
                return jit(GLOSS, 0.02)
        base = lit(c, face if face not in ('north', 'south') else 'up', Y, 2.0, 10.5)
        if face in ('north', 'south') and (zF + 1.2 < Z < zR - 0.4):
            base = riser(base, face, X, Y, Z, W(Z), belt(Z) - 0.3 if Z >= wsb else min(hood(Z), fender(Z)) - 0.4)
        elif face in ('north', 'south'):
            base = lit(c, face, Y, 2.0, 10.5)
        return jit(base, 0.018)

    def lamp(face, X, Y, Z):
        """얇은 쐐기 LED 전조등 (앞면): 위 가장자리 주간등 줄 + 바깥 끝 꺾임 + 프로젝터 2개"""
        if face != 'north':
            return None
        ax = abs(X - 8)
        if not (3.9 < ax < 8.4):
            return None
        ylo = 5.0 + (ax - 3.9) * 0.12
        yhi = 6.05 - (ax - 3.9) * 0.02
        if not (ylo < Y < yhi):
            return None
        if Y > yhi - 0.2 or ax > 8.15:
            return jit((255, 250, 238), 0.01)
        for px in (5.3, 6.8):
            if abs(ax - px) < 0.42 and Y < yhi - 0.3:
                return jit((176, 196, 222) if abs(ax - px) < 0.25 else (90, 100, 116), 0.02)
        return jit((30, 32, 38), 0.02)

    def tail(face, X, Y, Z):
        """양쪽 두꺼운 날 모양 꼬리등 + 가운데 가는 연결 줄"""
        ax = abs(X - 8)
        if 3.0 < ax < 8.25 and 7.2 < Y < 9.0:
            if 7.85 < Y < 8.6 or (ax > 7.5 and Y > 7.4):
                return jit((255, 58, 46) if int(ax * 2.5) % 4 else (255, 120, 100), 0.01)
            return jit((60, 8, 12), 0.02)
        if ax <= 3.0 and 8.05 < Y < 8.45:
            return jit((255, 58, 46), 0.01)
        return None

    def plate(X, Y, y0, y1):
        if abs(Y - y0) < 0.12 or abs(Y - y1) < 0.12 or abs(abs(X - 8) - 2.55) < 0.1:
            return jit((40, 40, 44), 0.02)
        if 0.35 < (Y - y0) < 0.95 and int(X * 2.6) % 3:
            return jit((30, 30, 34), 0.02)
        return jit((236, 236, 230), 0.02)

    car = Car(paint)
    xin = WX - TW / 2 - 0.35
    car.arch(WZF, R, R + 0.5, xin)
    car.arch(WZR, R, R + 0.55, xin)
    car.sweep(zF, zR, section, dz=0.5, hollow=hollow)

    # ── 작은 부품 ──
    # 앞 립 스포일러 (카본)
    car.box('carbon', [8 - 8.4, 0.75, zF - 0.35], [8 + 8.4, 1.05, zF + 1.4])
    # 사이드 스커트 (카본)
    car.mirror_box('carbon', [8 - W(10) - 0.15, 1.05, WZF + 4.2], [8 - W(10) + 0.5, 1.55, WZR - 4.4])
    # 디퓨저: 판 + 세로 날개
    car.box('carbon', [8 - 7.4, 0.9, zR - 3.0], [8 + 7.4, 1.25, zR + 0.1])
    for fx in (-4.6, -1.6, 1.6, 4.6):
        car.box('carbon', [8 + fx - 0.12, 1.25, zR - 2.6], [8 + fx + 0.12, 2.5, zR + 0.1])
    car.box('black', [8 - 8.6, 1.2, zR - 0.4], [8 + 8.6, 2.6, zR - 0.05], faces=['south', 'up'])
    # 머플러 4개 (양쪽 2개씩)
    for ex in (-6.4, -4.9, 4.9, 6.4):
        car.box('exhaust', [8 + ex - 0.6, 1.5, zR - 0.6], [8 + ex + 0.6, 2.5, zR + 0.35])
    # 사이드 미러 (작은 날개형)
    car.mirror_box('paint', [8 - W(4.6) - 1.3, 8.9, 4.2], [8 - W(4.6) + 0.2, 9.75, 5.4])
    car.mirror_box('black', [8 - W(4.6) - 0.2, 8.6, 4.6], [8 - W(4.6) + 0.6, 9.0, 5.2])
    car.mirror_box('mirror_glass', [8 - W(4.6) - 1.25, 8.95, 5.4], [8 - W(4.6) + 0.15, 9.7, 5.45], faces=['south'])
    # 와이퍼
    car.box('black', [8 - 6.0, 8.5, 2.1], [8 - 0.6, 8.65, 2.45])
    car.box('black', [8 + 0.6, 8.5, 2.1], [8 + 6.0, 8.65, 2.45])
    # 덕테일 위 작은 립 (카본)
    car.box('carbon', [8 - 8.2, 10.15, 28.4], [8 + 8.2, 10.35, 29.7])
    # 실내: 대시보드 · 운전대 · 센터콘솔 · 버킷시트 2 + 작은 뒷좌석
    car.box('dash', [8 - 8.4, 6.2, 3.1], [8 + 8.4, 8.3, 5.0])
    car.box('trim', [8 - 6.0, 7.5, 4.9], [8 - 2.0, 8.0, 5.1])       # 계기판 덮개
    car.box('black', [8 - 5.6, 6.1, 5.3], [8 - 2.4, 6.45, 5.55])     # 운전대 (아래)
    car.box('black', [8 - 5.6, 8.35, 5.0], [8 - 2.4, 8.7, 5.25])     # 운전대 (위)
    car.box('black', [8 - 5.9, 6.1, 5.15], [8 - 5.55, 8.7, 5.4])
    car.box('black', [8 - 2.45, 6.1, 5.15], [8 - 2.1, 8.7, 5.4])
    car.box('carbon', [8 - 4.15, 6.9, 5.1], [8 - 3.85, 7.3, 6.6])     # 운전대 축
    car.box('dash', [8 - 1.2, 2.7, 5.0], [8 + 1.2, 5.6, 13.0])        # 센터콘솔
    for sx in (-3.6, 3.6):
        car.box('seat', [8 + sx - 2.2, 2.7, 6.0], [8 + sx + 2.2, 4.3, 9.4])     # 방석
        car.box('seat', [8 + sx - 2.4, 3.4, 5.9], [8 + sx - 1.8, 4.7, 9.3])     # 옆 지지대
        car.box('seat', [8 + sx + 1.8, 3.4, 5.9], [8 + sx + 2.4, 4.7, 9.3])
        car.box('seat', [8 + sx - 2.2, 4.0, 9.1], [8 + sx + 2.2, 9.6, 10.1], rot('x', 22.5, [8 + sx, 4.0, 9.6]))  # 등받이
        car.box('seat', [8 + sx - 1.2, 9.6, 9.8], [8 + sx + 1.2, 10.9, 10.6], rot('x', 22.5, [8 + sx, 4.0, 9.6]))  # 머리받이
    car.box('seat', [8 - 6.0, 2.7, 13.0], [8 + 6.0, 4.0, 16.0])
    car.box('seat', [8 - 6.0, 4.0, 15.6], [8 + 6.0, 8.0, 16.8], rot('x', 22.5, [8, 4.0, 16.2]))

    ws = {'rim': (58, 60, 66), 'rim_d': (16, 16, 18), 'machined': (190, 194, 200), 'hub': (30, 30, 34), 'spokes': 5, 'split': True,
          'spoke_w': 0.075, 'lugs': 5, 'rim_r': R * 0.78, 'caliper': (210, 24, 28), 'disc': (120, 120, 124),
          'tire': (26, 26, 28), 'sidewall': (30, 30, 33)}
    wheels = [(8 - WX, R, WZF), (8 + WX, R, WZF), (8 - WX, R, WZR), (8 + WX, R, WZR)]
    kd = {'x0': 8 - W(-8), 'x1': 8 + W(-8), 'front_z': zF, 'bumper_y': 3.2, 'spikes': 6,
          'hubs': [(8 - WX - TW / 2 - 0.2, R, WZF, -1), (8 + WX + TW / 2 + 0.2, R, WZF, 1), (8 - WX - TW / 2 - 0.2, R, WZR, -1), (8 + WX + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(4.0, 9.0, 3.0, 7.6), (9.4, 15.0, 3.0, 7.6)], 'windshield': (3.0, 8.8, 11.6), 'bar_y0': 1.8, 'bar_y1': 6.0}
    return save(name, car, name + '_wheel', R, TW, ws, wheels, kd, 'skin_kit_lux_sport', 0.32, 4390)



# ═══════════════════════════ 공용: 실내 ═══════════════════════════
def interior(car, floor, seat_y, front_z, rear_z, sx, dash_z, dash_y, hw, seat_col='seat', rear_w=None, wheel_side=-1, rows=2):
    """대시보드 · 계기판 · 운전대 · 센터콘솔 · 앞좌석 2 (+ 뒷좌석 벤치)"""
    car.box('dash', [8 - hw, dash_y - 2.0, dash_z], [8 + hw, dash_y, dash_z + 1.9])
    wx = 8 + wheel_side * sx
    car.box('trim', [wx - 2.0, dash_y - 0.5, dash_z + 1.8], [wx + 2.0, dash_y, dash_z + 2.0])
    car.box('black', [wx - 1.6, dash_y - 2.3, dash_z + 2.2], [wx + 1.6, dash_y - 1.95, dash_z + 2.45])
    car.box('black', [wx - 1.6, dash_y + 0.25, dash_z + 1.95], [wx + 1.6, dash_y + 0.6, dash_z + 2.2])
    car.box('black', [wx - 1.95, dash_y - 2.3, dash_z + 2.05], [wx - 1.6, dash_y + 0.6, dash_z + 2.35])
    car.box('black', [wx + 1.6, dash_y - 2.3, dash_z + 2.05], [wx + 1.95, dash_y + 0.6, dash_z + 2.35])
    car.box('trim', [wx - 0.2, dash_y - 1.2, dash_z + 1.9], [wx + 0.2, dash_y - 0.8, dash_z + 2.2])
    car.box('dash', [8 - 1.1, floor, dash_z + 1.5], [8 + 1.1, seat_y + 0.6, front_z + 3.2])
    for x in (-sx, sx):
        car.box(seat_col, [8 + x - 2.1, seat_y - 1.4, front_z], [8 + x + 2.1, seat_y, front_z + 3.2])
        car.box(seat_col, [8 + x - 2.1, seat_y - 0.2, front_z + 3.0], [8 + x + 2.1, seat_y + 5.2, front_z + 3.9], rot('x', 22.5, [8 + x, seat_y, front_z + 3.4]))
        car.box(seat_col, [8 + x - 1.1, seat_y + 5.2, front_z + 3.4], [8 + x + 1.1, seat_y + 6.4, front_z + 4.2], rot('x', 22.5, [8 + x, seat_y, front_z + 3.4]))
    if rows >= 2 and rear_z is not None:
        rw = rear_w or sx + 2.2
        car.box(seat_col, [8 - rw, seat_y - 1.4, rear_z], [8 + rw, seat_y - 0.1, rear_z + 3.0])
        car.box(seat_col, [8 - rw, seat_y - 0.2, rear_z + 2.8], [8 + rw, seat_y + 4.8, rear_z + 3.7], rot('x', 22.5, [8, seat_y, rear_z + 3.2]))
        for x in (-sx, 0, sx):
            car.box(seat_col, [8 + x - 0.9, seat_y + 4.8, rear_z + 3.2], [8 + x + 0.9, seat_y + 5.8, rear_z + 3.9], rot('x', 22.5, [8, seat_y, rear_z + 3.2]))


def plate(X, Y, y0, y1, w=2.6):
    if abs(Y - y0) < 0.12 or abs(Y - y1) < 0.12 or abs(abs(X - 8) - (w - 0.05)) < 0.1:
        return jit((40, 40, 44), 0.02)
    if 0.35 < (Y - y0) < 0.95 and int(X * 2.6) % 3:
        return jit((30, 30, 34), 0.02)
    return jit((236, 236, 230), 0.02)


def common(part, face, X, Y, Z, roof=(16, 16, 18), leather=(26, 26, 28), stitch=None):
    """차체 외 부품 공통 색 (없으면 None)"""
    ax = abs(X - 8)
    if part == 'well':
        if face in ('east', 'west', 'down'):
            return jit((10, 10, 11), 0.03)
        return None
    if part == 'rocker' or part == 'black':
        return jit(lit(BLACK, face), 0.03)
    if part == 'cladding':
        return jit(lit((30, 30, 32), face) if (int(X * 5) + int(Y * 5) + int(Z * 5)) % 4 else lit((38, 38, 40), face), 0.02)
    if part == 'trim':
        return jit(lit(TRIM, face), 0.03)
    if part == 'roof':
        if face == 'down':
            return jit((70, 68, 66), 0.04)
        return jit(lit(roof, face), 0.02)
    if part == 'seat':
        if stitch and face == 'up' and int(Z * 2) % 3 == 0:
            return jit(stitch, 0.03)
        return jit(shade(leather, 1.1 if face == 'up' else 0.85), 0.04)
    if part == 'dash':
        return jit(shade((24, 24, 26), 1.05 if face == 'up' else 0.9), 0.03)
    if part == 'carpet':
        return jit(CARPET, 0.05)
    if part == 'carbon':
        return jit((34, 34, 38) if (int(X * 3) + int(Z * 3)) % 2 else (22, 22, 26), 0.02)
    if part == 'chrome':
        return jit(lit(CHROME, face), 0.02)
    if part == 'alu':
        return jit(lit((150, 154, 160), face), 0.03)
    if part == 'exhaust':
        return jit((30, 28, 26) if face == 'south' else lit((150, 150, 156), face), 0.03)
    if part == 'mirror_glass':
        return glass(face, X, Y, Z, (40, 50, 64))
    if part == 'tire':
        return jit((24, 24, 26), 0.04)
    return None


# ═══════════════════════════ 쐐기형 전기 픽업 ═══════════════════════════
def lux_wedge():
    name = 'lux_wedge'
    S = (164, 168, 172)      # 무도장 스테인리스
    zF, zR = -15.6, 31.4
    WZF, WZR, R, TW, WX = -5.6, 22.0, 4.0, 3.2, 9.0
    zpk, ypk = 8.6, 17.4          # 지붕 꼭짓점
    yn, yt = 10.3, 12.2           # 코 끝 높이 · 꼬리 끝 높이
    zw0, zrg = -2.2, 14.2         # 앞유리 시작 · 뒷유리 끝
    BELT = 11.2

    def W(z):
        return ramp(z, [(zF, 9.9), (zF + 0.6, 10.4), (zR - 0.6, 10.4), (zR, 10.0)])

    def top(z):
        if z <= zpk:
            return yn + (ypk - yn) * (z - zF) / (zpk - zF)
        return ypk - (ypk - yt) * (z - zpk) / (zR - zpk)

    def gW(z, y):    # 유리 면이 안으로 기울어진 직선 단면
        k = (y - BELT) / max(0.1, top(z) - BELT)
        return 9.5 - 2.6 * max(0, min(1, k))

    def dlo(Z, Y):
        if Z < zw0 + 0.9 or Z > 16.4 or Y < BELT + 0.35:
            return False
        if Y > top(Z) - 0.9:
            return False
        if Z > 13.8 and Y > BELT + (16.4 - Z) * 1.6:   # 뒤 쪽 기울어진 C필러
            return False
        return True

    def section(z):
        w, t = W(z), top(z)
        bands = []
        bot = 3.1 if z > zF + 1.2 else 3.6
        bands.append((bot, 4.0, w - 0.25, 'cladding'))
        if z < zw0:   # 앞 (트렁크): 한 덩어리 + 모서리 깎음
            bands.append((4.0, t - 0.45, w, 'paint'))
            bands.append((t - 0.45, t, w - 0.45, 'paint'))
            return bands
        if z <= 16.4:
            bands.append((4.0, BELT, w, 'paint'))
            if z < zrg:
                fc = ['north', 'up', 'east', 'west'] if z <= zpk else ['south', 'up', 'east', 'west']
                g1 = BELT + (t - BELT) * 0.5
                bands.append((BELT, g1, gW(z, BELT), 'glass', fc))
                bands.append((g1, t, gW(z, g1), 'glass', fc))
            else:
                bands.append((BELT, t, gW(z, BELT) - 0.4, 'paint'))
            return bands
        # 짐칸 (볼트 덮개)
        bands.append((4.0, t - 0.35, w, 'paint'))
        bands.append((t - 0.35, t, w - 0.6, 'tonneau'))
        return bands

    def hollow(z):
        if zw0 + 1.0 < z < 16.0:
            return (3.6, 0.6, BELT + 0.2)
        return None

    def arch_dist(Z, Y):
        """휠아치 바깥 테까지 거리 (각진 육각 아치)"""
        best = 99
        for wz in (WZF, WZR):
            A = R + 0.9
            d = abs(Z - wz)
            if d < A + 1.6:
                ya = R + min(A * 0.78, (A - d) * 1.35) if d < A else R
                best = min(best, max(Y - ya, d - A))
        return best

    def paint(part, face, X, Y, Z):
        ax = abs(X - 8)
        c = common(part, face, X, Y, Z, roof=(20, 20, 22))
        if c is not None:
            return c
        if part == 'well':
            part = 'paint'
        if part == 'glass':
            if (face == 'east' and X < 8) or (face == 'west' and X > 8):
                return jit(TRIM, 0.03)
            if face in ('east', 'west'):
                if not dlo(Z, Y):
                    return jit(lit(S, face, Y, 4, 16), 0.02)
                if abs(Z - 8.2) < 0.15:
                    return jit((12, 12, 14), 0.02)   # 문 사이 검은 기둥
                return glass(face, X, Y, Z, (16, 18, 22))
            if ax > gW(Z, Y) - 0.5:
                return jit((12, 12, 14), 0.02)
            return glass('up', X, Y, Z, (16, 18, 22))
        if part == 'tonneau':
            if face == 'up':
                return jit((58, 60, 64) if int(Z * 1.5) % 2 else (44, 46, 50), 0.02)   # 접이식 덮개 마디
            return jit(lit((50, 52, 56), face), 0.02)
        if part == 'seat':
            return jit(shade((210, 206, 196), 1.05 if face == 'up' else 0.85), 0.03)   # 흰 비건 가죽
        if part == 'lightbar':
            return jit((255, 252, 240), 0.01)
        if part == 'redbar':
            return jit((255, 40, 30), 0.01)
        # ── 스테인리스 판 ──
        if (face == 'east' and X < 8 - 6) or (face == 'west' and X > 8 + 6):
            if zw0 < Z < 16.4 and Y < BELT + 0.3:
                return jit((60, 60, 62) if Y < 7 else (200, 196, 188), 0.03)
        if face == 'up' and Y < 4.3 and zw0 < Z < 16.4 and ax < 9.0:
            return jit(CARPET, 0.05)
        # 앞: 코 끝 가로 한 줄 빛 (꼭대기 바로 아래)
        if face == 'north' and Z < zF + 0.6:
            if 9.25 < Y < 9.7 and ax < W(Z) - 0.2:
                return jit((255, 252, 242), 0.01)
            if 3.6 < Y < 5.4 and ax < 6.5:
                return jit(lit((30, 30, 32), face), 0.02)   # 아래 범퍼 (검은 판)
        if face == 'up' and Z < zF + 0.8 and ax < W(Z) - 0.5:
            return jit(shade((255, 252, 242), 0.95), 0.01)   # 빛줄 윗면
        # 뒤: 꼬리 가로 빨간 빛줄 · 번호판
        if face == 'south' and Z > zR - 0.4:
            if 11.0 < Y < 11.5 and ax < W(Z) - 0.2:
                return jit((255, 38, 30), 0.01)
            if 4.4 < Y < 5.7 and ax < 2.6:
                return plate(X, Y, 4.4, 5.7)
            if Y < 4.2:
                return jit(lit((30, 30, 32), face), 0.02)
            if abs(Y - 8.2) < 0.08 and ax < W(Z) - 0.5:
                return jit(shade(S, 0.7), 0.02)    # 뒷문 틈
        if face in ('east', 'west'):
            ad = arch_dist(Z, Y)
            if ad < 1.0:
                return jit(lit((30, 30, 32), face), 0.02)   # 각진 검은 펜더 테
            for gz in (zw0 + 0.6, 8.2, 16.4):
                if abs(Z - gz) < 0.09 and 4.0 < Y < BELT:
                    return jit(shade(S, 0.55), 0.02)
            if abs(Y - 4.9) < 0.09 and zw0 + 0.6 < Z < 16.4:
                return jit(shade(S, 0.55), 0.02)
        # 스테인리스 결 (가로 헤어라인) + 판마다 살짝 다른 톤
        n = (math.sin(Y * 23.0 + Z * 0.7) * 0.5 + math.sin(Z * 3.1 + X * 2.3) * 0.5) * 0.03
        base = lit(S, face if face not in ('north', 'south') else 'up', Y, 3, 17, 0.06)
        if face in ('north', 'south') and zF + 0.7 < Z < zR - 0.7:
            base = riser(base, face, X, Y, Z, W(Z), BELT - 0.3 if Z > zw0 else top(Z) - 0.5)
        elif face in ('north', 'south'):
            base = lit(S, face, Y, 3, 17)
        return jit(shade(base, 1 + n), 0.01)

    car = Car(paint)
    xin = WX - TW / 2 - 0.4
    car.arch(WZF, R, R + 0.9, xin, 'hex')
    car.arch(WZR, R, R + 0.9, xin, 'hex')
    car.sweep(zF, zR, section, dz=0.5, hollow=hollow)
    # 앞 범퍼 아래 · 견인고리 · 뒤 범퍼
    car.box('cladding', [8 - 9.6, 3.0, zF + 0.3], [8 + 9.6, 3.6, zF + 1.4])
    car.mirror_box('alu', [8 - 5.4, 3.3, zF - 0.1], [8 - 4.6, 3.9, zF + 0.4])
    car.box('cladding', [8 - 9.6, 3.0, zR - 1.4], [8 + 9.6, 3.6, zR - 0.3])
    # 각진 카메라형 사이드 미러
    car.mirror_box('paint', [8 - W(0) - 1.1, 10.9, 0.4], [8 - W(0) + 0.2, 11.8, 1.6])
    car.mirror_box('mirror_glass', [8 - W(0) - 1.05, 10.95, 1.6], [8 - W(0) + 0.15, 11.75, 1.65], faces=['south'])
    # 큰 와이퍼 하나 (가로)
    car.box('black', [8 - 7.6, top(zw0 + 0.3) + 0.02, zw0 + 0.1], [8 + 4.0, top(zw0 + 0.3) + 0.22, zw0 + 0.5])
    # 실내
    interior(car, 3.6, 7.0, 3.0, 9.6, 4.2, zw0 + 1.2, 10.6, 9.2)
    car.box('dash', [8 - 1.4, 9.6, zw0 + 3.0], [8 + 1.4, 11.6, zw0 + 3.2])   # 가운데 큰 화면

    ws = {'rim': (128, 132, 138), 'rim_d': (92, 96, 102), 'hub': (40, 40, 44), 'spokes': 6, 'spoke_w': 0.24, 'lugs': 6,
          'rim_r': R * 0.74, 'tread': 'mud', 'letters': True, 'tire': (28, 28, 30), 'sidewall': (34, 34, 36)}
    wheels = [(8 - WX, R, WZF), (8 + WX, R, WZF), (8 - WX, R, WZR), (8 + WX, R, WZR)]
    kd = {'x0': 8 - 10.4, 'x1': 8 + 10.4, 'front_z': zF, 'bumper_y': 4.2, 'spikes': 6,
          'hubs': [(8 - WX - TW / 2 - 0.2, R, WZF, -1), (8 + WX + TW / 2 + 0.2, R, WZF, 1), (8 - WX - TW / 2 - 0.2, R, WZR, -1), (8 + WX + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(-1.2, 7.8, 4.6, 10.6), (8.6, 16.0, 4.6, 10.6)], 'windshield': (0.0, 12.0, 15.6), 'bar_y0': 3.2, 'bar_y1': 9.6}
    return save(name, car, name + '_wheel', R, TW, ws, wheels, kd, 'skin_kit_lux_wedge', 0.3, 4392)


# ═══════════════════════════ 소형 크로스오버 (미니) ═══════════════════════════
def mini_cross():
    name = 'mini_cross'
    P = (196, 190, 176)      # 샌드 베이지 (무광 느낌)
    zF, zR = -7.9, 23.9
    WZF, WZR, R, TW, WX = -1.2, 17.0, 3.2, 2.4, 7.1
    wsb, roof0, roof1, ztg = -0.4, 3.6, 20.6, 21.2   # 앞유리 밑 · 지붕 앞·뒤 · 테일게이트 유리 시작

    def W(z):
        return smooth(z, [(zF, 7.6), (zF + 0.8, 8.3), (zF + 2.5, 8.55), (zR - 2.0, 8.55), (zR - 0.6, 8.35), (zR, 7.9)])

    def hood(z):
        return smooth(z, [(zF, 7.0), (zF + 0.5, 8.0), (zF + 1.4, 8.35), (wsb, 8.95)])

    def belt(z):
        return smooth(z, [(wsb, 9.1), (12.5, 9.35), (14.0, 9.8), (zR, 10.0)])   # 뒷문 뒤에서 한 번 꺾여 올라감

    def top(z):
        return smooth(z, [(wsb, 9.1), (0.6, 10.9), (2.4, 13.9), (roof0, 15.0), (8.0, 15.25), (16.0, 15.2), (roof1, 15.0),
                          (ztg, 14.55), (22.6, 12.4), (23.4, 10.6), (zR, 10.0)])

    def dlo(Z, Y):
        if Z < 0.7 or Z > 21.3 or Y < belt(Z) + 0.25 or Y > top(Z) - 0.55:
            return False
        if Z < roof0 and Y > belt(Z) + (Z - 0.7) * 1.7:
            return False
        if Z > 19.6 and Y > belt(Z) + (21.3 - Z) * 2.2:
            return False
        return True

    def gW(z, y):
        b, t = belt(z), top(z)
        k = (y - b) / max(0.1, t - b)
        return W(z) - 0.75 - 0.75 * k

    def section(z):
        w = W(z)
        bands = [(2.0, 3.8, w + 0.05, 'cladding')]
        if z < wsb:
            h = hood(z)
            bands.append((3.8, h - 0.4, w, 'paint'))
            bands.append((h - 0.4, h, w - 0.3, 'paint'))
            return bands
        b, t = belt(z), top(z)
        bands.append((3.8, b - 0.3, w, 'paint'))
        bands.append((b - 0.3, b, w - 0.2, 'paint'))
        if z < zR - 0.3:
            if z < roof0:
                fc = ['north', 'up', 'east', 'west']
            elif z > roof1:
                fc = ['south', 'up', 'east', 'west']
            else:
                fc = None
            roofy = z >= roof0 and z <= roof1
            gt = t - (0.4 if roofy else 0)
            gm = b + (gt - b) * 0.5
            bands.append((b, gm, gW(z, b), 'glass', fc))
            bands.append((gm, gt, gW(z, gm), 'glass', fc))
            if roofy:
                bands.append((gt, t, gW(z, gt) - 0.15, 'roof'))
        return bands

    def hollow(z):
        if 0.6 < z < 21.0:
            return (2.8, 0.5, 13.5)
        return None

    def lamp(face, X, Y, Z):
        """얇은 가로 주간등 + 양 끝 세로 획 (괄호 모양) + 그 아래 사각 전조등"""
        ax = abs(X - 8)
        if 7.55 < Y < 7.95 and ax < 7.9:
            return jit((255, 252, 240), 0.01)
        if 5.6 < Y < 7.95 and 7.0 < ax < 7.5:
            return jit((255, 252, 240), 0.01)
        if 5.8 < Y < 7.2 and 4.4 < ax < 6.8:
            return jit((130, 150, 176), 0.02) if int(ax * 1.6) % 2 else jit((40, 44, 52), 0.02)
        return None

    def tail(face, X, Y, Z):
        ax = abs(X - 8)
        if 9.0 < Y < 9.35 and ax < 7.6:
            return jit((255, 40, 32), 0.01)                  # 가로 한 줄
        if 6.4 < Y < 9.35 and 7.0 < ax < 7.6:
            return jit((255, 40, 32), 0.01)                  # 양 끝 세로
        if 6.4 < Y < 9.6 and 6.2 < ax < 8.0:
            return jit((40, 10, 12), 0.02)
        return None

    def paint(part, face, X, Y, Z):
        ax = abs(X - 8)
        c = common(part, face, X, Y, Z, roof=(26, 26, 28), leather=(40, 40, 44), stitch=(150, 120, 90))
        if c is not None:
            return c
        if part == 'well':
            part = 'paint'
        if part == 'rails':
            return jit(lit((30, 30, 32), face), 0.02)
        if part == 'glass':
            if (face == 'east' and X < 8) or (face == 'west' and X > 8):
                return jit(TRIM, 0.03)
            if face in ('east', 'west'):
                if not dlo(Z, Y):
                    return jit(lit((22, 22, 24), face), 0.02)      # 검은 기둥 (플로팅 루프)
                if abs(Z - 9.6) < 0.16 or abs(Z - 18.9) < 0.14:
                    return jit((14, 14, 16), 0.02)
                return glass(face, X, Y, Z)
            if ax > gW(Z, Y) - 0.45:
                return jit((22, 22, 24), 0.02)
            return glass('up', X, Y, Z)
        # 실내
        if (face == 'east' and X < 8 - 5) or (face == 'west' and X > 8 + 5):
            if 0.6 < Z < 21.0 and Y < 10.2 and ax < W(Z) - 0.2:
                return jit((44, 44, 46) if Y < 7 else (150, 120, 90), 0.03)
        if face == 'up' and Y < 3.0 and 0.6 < Z < 21 and ax < 8.0:
            return jit(CARPET, 0.05)
        if face in ('north', 'up') and Z < zF + 1.0:
            lc = lamp(face, X, Y, Z)
            if lc:
                return lc
            if face == 'north' and 3.9 < Y < 5.4 and ax < 5.2:     # 큰 그릴 (가로 날개)
                return jit((20, 20, 22) if int(Y * 4) % 2 else (54, 56, 60), 0.02)
            if face == 'north' and abs(Y - 5.55) < 0.12 and ax < 5.3:
                return jit(lit((22, 22, 24), face), 0.02)
        if face == 'south' and Z > zR - 0.4:
            t_ = tail(face, X, Y, Z)
            if t_:
                return t_
            if 4.6 < Y < 5.9 and ax < 2.6:
                return plate(X, Y, 4.6, 5.9)
            if abs(Y - 6.15) < 0.08 and ax < 6.8:
                return jit(shade(P, 0.6), 0.02)
        if face in ('east', 'west'):
            for gz in (0.9, 9.6, 18.9):
                if abs(Z - gz) < 0.09 and 3.8 < Y < belt(Z):
                    return jit(shade(P, 0.5), 0.02)
            for hz in (6.8, 15.6):
                if hz < Z < hz + 1.2 and abs(Y - (belt(Z) - 0.7)) < 0.16:
                    return jit((30, 30, 32), 0.02)
            cl = smooth(Z, [(zF, 6.8), (zR, 7.2)])
            if abs(Y - cl) < 0.12:
                return jit(shade(P, 1.12), 0.02)
            if abs(Y - (cl - 0.25)) < 0.1:
                return jit(shade(P, 0.82), 0.02)
        base = lit(P, face if face not in ('north', 'south') else 'up', Y, 3, 15, 0.08)
        if face in ('north', 'south') and zF + 1.0 < Z < zR - 0.6:
            base = riser(base, face, X, Y, Z, W(Z), belt(Z) - 0.25 if Z > wsb else hood(Z) - 0.3)
        elif face in ('north', 'south'):
            base = lit(P, face, Y, 3, 15)
        return jit(base, 0.02)

    car = Car(paint)
    xin = WX - TW / 2 - 0.3
    car.arch(WZF, R, R + 0.85, xin, 'hex')
    car.arch(WZR, R, R + 0.85, xin, 'hex')
    car.sweep(zF, zR, section, dz=0.5, hollow=hollow)
    # 휠아치 검은 오버펜더 (각진)
    for wz in (WZF, WZR):
        A = R + 0.85
        for (z0, z1, y0, y1) in ((wz - A - 0.35, wz - A + 0.3, 3.8, R + 1.6), (wz + A - 0.3, wz + A + 0.35, 3.8, R + 1.6),
                                 (wz - A * 0.62, wz + A * 0.62, R + A * 0.78 - 0.1, R + A * 0.78 + 0.55),
                                 (wz - A + 0.1, wz - A * 0.55, R + 1.4, R + A * 0.78 + 0.2), (wz + A * 0.55, wz + A - 0.1, R + 1.4, R + A * 0.78 + 0.2)):
            car.mirror_box('cladding', [8 - W(wz) - 0.3, y0, z0], [8 - W(wz) + 0.4, y1, z1])
    # 앞·뒤 은색 스키드 · 루프레일
    car.box('alu', [8 - 5.4, 2.2, zF - 0.15], [8 + 5.4, 3.0, zF + 0.6])
    car.box('alu', [8 - 5.4, 2.4, zR - 0.6], [8 + 5.4, 3.2, zR + 0.15])
    for x in (-5.9, 5.9):
        car.box('rails', [8 + x - 0.35, 15.2, 4.4], [8 + x + 0.35, 15.9, 19.6])
        car.box('rails', [8 + x - 0.35, 14.9, 4.0], [8 + x + 0.35, 15.9, 4.8])
        car.box('rails', [8 + x - 0.35, 14.9, 19.2], [8 + x + 0.35, 15.9, 20.0])
    car.mirror_box('black', [8 - W(1) - 1.0, 10.0, 1.6], [8 - W(1) + 0.3, 11.1, 2.7])
    car.mirror_box('mirror_glass', [8 - W(1) - 0.95, 10.05, 2.7], [8 - W(1) + 0.25, 11.05, 2.75], faces=['south'])
    car.box('black', [8 - 5.5, top(0.9) - 0.1, 0.0], [8 - 0.4, top(0.9) + 0.05, 0.35])
    car.box('black', [8 + 0.4, top(0.9) - 0.1, 0.0], [8 + 5.5, top(0.9) + 0.05, 0.35])
    car.box('black', [8 - 0.4, 13.2, 23.0], [8 + 0.4, 13.4, 23.4])                  # 뒷유리 와이퍼 축
    car.box('paint', [8 - 6.8, 14.4, 20.6], [8 + 6.8, 14.9, 21.9])                   # 테일게이트 스포일러
    interior(car, 2.8, 6.0, 4.8, 11.4, 3.4, 1.0, 9.3, 7.6, rear_w=5.4)

    ws = {'rim': (70, 72, 78), 'rim_d': (24, 24, 26), 'machined': (196, 198, 204), 'hub': (40, 40, 44), 'spokes': 5, 'spoke_w': 0.12,
          'lugs': 5, 'rim_r': R * 0.64, 'tread': 'mud', 'tire': (28, 28, 30)}
    wheels = [(8 - WX, R, WZF), (8 + WX, R, WZF), (8 - WX, R, WZR), (8 + WX, R, WZR)]
    kd = {'x0': 8 - 8.6, 'x1': 8 + 8.6, 'front_z': zF, 'bumper_y': 3.6, 'spikes': 5,
          'hubs': [(8 - WX - TW / 2 - 0.2, R, WZF, -1), (8 + WX + TW / 2 + 0.2, R, WZF, 1), (8 - WX - TW / 2 - 0.2, R, WZR, -1), (8 + WX + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(1.2, 9.4, 4.4, 8.8), (9.8, 18.6, 4.4, 8.8)], 'windshield': (0.4, 9.6, 14.2), 'bar_y0': 2.6, 'bar_y1': 8.4}
    return save(name, car, name + '_wheel', R, TW, ws, wheels, kd, 'skin_kit_mini_cross', 0.38, 4394)


# ═══════════════════════════ 프리미엄 왜건 (세단 S) ═══════════════════════════
def car_wagon():
    name = 'car_wagon'
    P = (44, 58, 84)         # 데님 블루 메탈릭
    zF, zR = -12.4, 29.6
    WZF, WZR, R, TW, WX = -3.75, 19.75, 3.5, 2.6, 7.85
    wsb, roof0, roof1, rgl = 0.6, 7.0, 24.6, 28.7

    def W(z):
        return smooth(z, [(zF, 7.9), (zF + 1.4, 9.0), (zF + 4.5, 9.4), (8.0, 9.35), (WZR, 9.55), (zR - 2.0, 9.4), (zR - 0.4, 9.0), (zR, 8.6)])

    def hood(z):
        return smooth(z, [(zF, 5.2), (zF + 0.5, 6.2), (zF + 2.0, 6.95), (-4.0, 7.75), (wsb, 8.2)])

    def belt(z):
        return smooth(z, [(wsb, 8.3), (20.0, 8.85), (zR, 9.05)])

    def top(z):
        return smooth(z, [(wsb, 8.3), (2.4, 9.6), (5.2, 12.1), (roof0, 13.0), (14.0, 13.35), (22.0, 13.2), (roof1, 12.95),
                          (26.2, 12.5), (rgl, 10.2), (zR, 9.2)])

    def dlo(Z, Y):
        if Z < 2.0 or Z > 26.8 or Y < belt(Z) + 0.3 or Y > top(Z) - 0.55:
            return False
        if Z < roof0 and Y > belt(Z) + (Z - 2.0) * 0.85:
            return False
        if Z > 24.2 and Y > belt(Z) + (26.8 - Z) * 1.4:
            return False
        return True

    def gW(z, y):
        b, t = belt(z), top(z)
        k = (y - b) / max(0.1, t - b)
        return W(z) - 0.9 - 1.2 * k

    def section(z):
        w = W(z)
        bands = [(1.4, 2.4, w - 0.35, 'rocker')]
        if z < wsb:
            h = hood(z)
            bands.append((2.4, h - 0.5, w, 'paint'))
            bands.append((h - 0.5, h, w - 0.4, 'paint'))
            return bands
        b, t = belt(z), top(z)
        bands.append((2.4, b - 0.9, w, 'paint'))
        bands.append((b - 0.9, b - 0.3, w - 0.1, 'paint'))
        bands.append((b - 0.3, b, w - 0.4, 'paint'))
        if z < rgl:
            if z < roof0:
                fc = ['north', 'up', 'east', 'west']
            elif z > roof1:
                fc = ['south', 'up', 'east', 'west']
            else:
                fc = None
            roofy = roof0 <= z <= roof1
            gt = t - (0.4 if roofy else 0)
            gm = b + (gt - b) * 0.5
            bands.append((b, gm, gW(z, b), 'glass', fc))
            bands.append((gm, gt, gW(z, gm), 'glass', fc))
            if roofy:
                bands.append((gt, t, gW(z, gt) - 0.1, 'roof'))
        else:
            bands.append((b, t, w - 0.6, 'paint'))
        return bands

    def hollow(z):
        if 2.0 < z < 27.0:
            return (2.6, 0.55, 12.8)
        return None

    def lamp(face, X, Y, Z):
        """가늘고 긴 LED 전조등: 아래 가로 주간등 + 안쪽 세로 꺾임"""
        ax = abs(X - 8)
        if ax < 4.6 or ax > 8.9:
            return None
        ylo = 5.5 + (ax - 4.6) * 0.05
        if not (ylo < Y < ylo + 1.15):
            return None
        if Y < ylo + 0.28 or ax < 4.95:
            return jit((255, 252, 240), 0.01)
        if int(ax * 1.8) % 3 == 1:
            return jit((150, 170, 196), 0.02)
        return jit((46, 50, 58), 0.02)

    def tail(face, X, Y, Z):
        ax = abs(X - 8)
        # 양 모서리 세로 ㄷ자 LED (테일게이트 옆선 따라)
        if 6.4 < Y < 10.4 and 7.2 < ax < 7.65:
            return jit((255, 40, 32), 0.01)
        if (abs(Y - 10.25) < 0.18 or abs(Y - 6.55) < 0.18) and 5.8 < ax < 7.65:
            return jit((255, 40, 32), 0.01)
        if 6.3 < Y < 10.5 and 5.6 < ax < 8.4:
            return jit((52, 12, 14), 0.02)
        return None

    def paint(part, face, X, Y, Z):
        ax = abs(X - 8)
        c = common(part, face, X, Y, Z, roof=P, leather=(150, 118, 86), stitch=(120, 92, 64))
        if c is not None:
            return c
        if part == 'well':
            part = 'paint'
        if part == 'glass':
            if (face == 'east' and X < 8) or (face == 'west' and X > 8):
                return jit(TRIM, 0.03)
            if face in ('east', 'west'):
                if not dlo(Z, Y):
                    # 창 둘레 크롬 테 · 검은 B/C필러 · 차체색 D필러
                    if dlo(Z, Y - 0.35) or dlo(Z, Y + 0.35) or dlo(Z - 0.4, Y) or dlo(Z + 0.4, Y):
                        return jit(lit(CHROME, face), 0.02)
                    return jit(lit(P, face, Y, 2, 13), 0.02)
                if abs(Z - 13.2) < 0.25 or abs(Z - 23.6) < 0.16:
                    return jit((14, 14, 16), 0.02)
                return glass(face, X, Y, Z)
            if ax > gW(Z, Y) - 0.5:
                return jit((16, 16, 18), 0.02)
            return glass('up', X, Y, Z)
        if (face == 'east' and X < 8 - 5.5) or (face == 'west' and X > 8 + 5.5):
            if 2.0 < Z < 27 and Y < 9.6 and ax < W(Z) - 0.2:
                return jit((34, 32, 30) if Y < 6 else (150, 118, 86), 0.03)
        if face == 'up' and Y < 2.8 and 2.0 < Z < 27 and ax < 8.9:
            return jit(CARPET, 0.05)
        if face in ('north', 'up') and Z < zF + 1.6:
            lc = lamp(face, X, Y, Z)
            if lc:
                return lc
            if face == 'north':
                gw = 4.6 - (5.4 - Y) * 0.35                            # 아래로 좁아지는 넓은 그릴
                if 3.2 < Y < 5.4 and ax < gw:
                    if abs(ax - gw) < 0.18 or abs(Y - 3.3) < 0.12 or abs(Y - 5.3) < 0.12:
                        return jit(CHROME, 0.02)
                    return jit((14, 14, 16) if int(Y * 3.3) % 2 else (64, 66, 72), 0.02)
                if 1.7 < Y < 2.7 and ax < 6.8:
                    return mesh(X, Y, n=3.0)
                if 2.0 < Y < 3.3 and 6.6 < ax < 8.4:
                    return jit((16, 16, 18), 0.02)
                if 2.7 < Y < 3.6 and ax < 2.6:
                    return plate(X, Y, 2.7, 3.6) if False else jit((236, 236, 230), 0.02)
        if face == 'south' and Z > zR - 0.4:
            t_ = tail(face, X, Y, Z)
            if t_:
                return t_
            if 4.8 < Y < 6.1 and ax < 2.6:
                return plate(X, Y, 4.8, 6.1)
            if abs(Y - 6.45) < 0.1 and ax < 5.6:
                return jit(CHROME, 0.02)
            if 1.4 < Y < 3.0 and abs(ax - 5.4) < 1.0:
                return jit((26, 26, 28), 0.02)
        if face in ('east', 'west'):
            for gz in (1.6, 13.4, 24.0):
                if abs(Z - gz) < 0.09 and 2.4 < Y < belt(Z) - 0.1:
                    return jit(shade(P, 0.45), 0.02)
            for hz in (10.4, 21.2):
                if hz < Z < hz + 1.3 and abs(Y - (belt(Z) - 0.75)) < 0.15:
                    return jit(CHROME, 0.02)
            if abs(Y - (belt(Z) - 0.1)) < 0.09 and 1.6 < Z < 27:
                return jit(CHROME, 0.02)
            cl = smooth(Z, [(zF, 5.6), (wsb, 6.6), (zR, 7.2)])
            if abs(Y - cl) < 0.12:
                return jit(shade(P, 1.35), 0.02)
            if abs(Y - (cl - 0.26)) < 0.1:
                return jit(shade(P, 0.75), 0.02)
            if abs(Y - 3.1) < 0.1:
                return jit(CHROME, 0.02)
        base = lit(P, face if face not in ('north', 'south') else 'up', Y, 2, 13.5, 0.1)
        if face in ('north', 'south') and zF + 1.4 < Z < zR - 0.6:
            base = riser(base, face, X, Y, Z, W(Z), belt(Z) - 0.3 if Z > wsb else hood(Z) - 0.4)
        elif face in ('north', 'south'):
            base = lit(P, face, Y, 2, 13.5)
        return jit(base, 0.018)

    car = Car(paint)
    xin = WX - TW / 2 - 0.35
    car.arch(WZF, R, R + 0.55, xin)
    car.arch(WZR, R, R + 0.6, xin)
    car.sweep(zF, zR, section, dz=0.5, hollow=hollow)
    # 루프레일 (은색, 지붕에 붙은 낮은 형)
    for x in (-6.6, 6.6):
        car.box('alu', [8 + x - 0.3, 13.25, 7.6], [8 + x + 0.3, 13.75, 24.2])
    car.box('paint', [8 - 7.0, 12.9, 25.6], [8 + 7.0, 13.3, 27.0])      # 지붕 끝 스포일러
    car.box('black', [8 - 0.3, 11.5, 28.0], [8 + 0.3, 11.7, 28.4])
    car.mirror_box('paint', [8 - W(2.6) - 1.2, 9.0, 2.2], [8 - W(2.6) + 0.2, 10.1, 3.4])
    car.mirror_box('mirror_glass', [8 - W(2.6) - 1.15, 9.05, 3.4], [8 - W(2.6) + 0.15, 10.05, 3.45], faces=['south'])
    car.box('black', [8 - 6.2, 8.35, 0.0], [8 - 0.5, 8.5, 0.35])
    car.box('black', [8 + 0.5, 8.35, 0.0], [8 + 6.2, 8.5, 0.35])
    for ex in (-5.4, 5.4):   # 사다리꼴 머플러 팁 (범퍼 매립)
        car.box('exhaust', [8 + ex - 0.9, 1.6, zR - 0.5], [8 + ex + 0.9, 2.5, zR + 0.1])
    interior(car, 2.6, 5.4, 6.2, 13.8, 3.6, 2.6, 8.8, 8.6, rear_w=6.0)
    car.box('carpet', [8 - 7.6, 2.6, 18.6], [8 + 7.6, 3.0, 27.8])       # 트렁크 바닥

    ws = {'rim': (196, 200, 206), 'rim_d': (40, 42, 48), 'machined': (226, 228, 232), 'hub': (60, 62, 68), 'spokes': 5, 'split': True,
          'spoke_w': 0.085, 'lugs': 5, 'rim_r': R * 0.7, 'disc': (110, 110, 114), 'tire': (26, 26, 28)}
    wheels = [(8 - WX, R, WZF), (8 + WX, R, WZF), (8 - WX, R, WZR), (8 + WX, R, WZR)]
    kd = {'x0': 8 - 9.4, 'x1': 8 + 9.4, 'front_z': zF, 'bumper_y': 3.0, 'spikes': 6,
          'hubs': [(8 - WX - TW / 2 - 0.2, R, WZF, -1), (8 + WX + TW / 2 + 0.2, R, WZF, 1), (8 - WX - TW / 2 - 0.2, R, WZR, -1), (8 + WX + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(2.0, 13.0, 3.0, 7.6), (13.8, 23.6, 3.0, 7.6)], 'windshield': (2.6, 8.8, 12.4), 'bar_y0': 1.8, 'bar_y1': 6.6}
    return save(name, car, name + '_wheel', R, TW, ws, wheels, kd, 'skin_kit_car_wagon', 0.34, 4396)


BUILDERS = {'lux_sport': lambda: __import__('gt3').make(), 'lux_wedge': lambda: __import__('wedge2').make(), 'mini_cross': lambda: __import__('cross2').make(), 'car_wagon': lambda: __import__('wagon2').make()}

if __name__ == '__main__':
    import carpreview
    for n in (sys.argv[1:] or list(BUILDERS)):
        random.seed(n)
        wh = BUILDERS[n]()
        carpreview.preview(n + '_body', n + '_wheel', wh, '/tmp/' + n + '.png', scale=12)
        print(n, wh)
