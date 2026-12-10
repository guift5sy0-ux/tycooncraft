# v0.43.72 GT 스포츠 쿠페 (프레스티지 스킨) — 깔끔한 로우폴리
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
from lowpoly import LP
from carlib import rot, shade, mix
from carskins import save, plate, interior

P = (176, 20, 26)      # 로소 레드
P_D = (120, 12, 16)
BLK = (16, 16, 18)
GLS = (22, 26, 32)
TRIM = (34, 34, 38)

WZF, WZR, R, WH, TW = -5.6, 22.0, 3.45, 8.55, 2.9
HB, XIN = 10.15, 6.85
A = 3.95
S_, C_ = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
ZF, ZR = -14.4, 28.45
YS = 1.35          # 문턱 아래
BELT = 8.4
HOOD, FEND = 7.5, 8.0
ROOF = 12.2
DECK, HAUNCH, LIP = 9.3, 9.5, 10.0
WS0, WS1 = 2.6, 6.4         # 앞유리 밑·위 z
RF1 = 12.8                  # 지붕 뒤 끝
FB1 = RF1 + (ROOF - DECK) / math.tan(math.radians(22.5))   # 패스트백 끝 z


def paint(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'paint':
        if face in ('east', 'west') and ax > HB - 0.05:
            if abs(Z - 2.9) < 0.07 and YS + 1.0 < Y < BELT - 0.1:
                return P_D
            if abs(Z - 14.6) < 0.07 and YS + 1.0 < Y < BELT - 0.1:
                return P_D
            if 12.4 < Z < 13.9 and abs(Y - (BELT - 0.7)) < 0.12:
                return P_D
            if 0.0 < Z < 2.2 and 3.4 < Y < 5.6:
                return BLK if int(Y * 2.8) % 2 else (40, 40, 44)
        if face == 'north' and Z < ZF + 0.05:
            if 2.0 < Y < 4.3 and ax < 5.0:
                return BLK if (int(X * 2.4) + int(Y * 2.4)) % 2 else (36, 36, 40)
            if 2.3 < Y < 4.3 and 6.2 < ax < 8.2:
                return BLK if int(Y * 3) % 2 else (36, 36, 40)
        if face == 'south' and Z > ZR - 0.05:
            if 4.0 < Y < 5.3 and ax < 2.6:
                return plate(X, Y, 4.0, 5.3)
        return P
    if part == 'paint_side':      # 문 아래 어두운 띠 (사이드 스커트 위)
        return mix(P, P_D, 0.5)
    if part == 'black':
        return BLK
    if part == 'rocker':
        return (24, 24, 26)
    if part == 'well':
        return (8, 8, 9)
    if part == 'glass':
        if face == 'up' or face == 'north' or face == 'south':
            return GLS if (int(X * 0.5 + Z * 0.8) % 7) else (52, 60, 72)
        return GLS if (int(Z * 0.6 + Y * 1.2) % 6) else (52, 60, 72)
    if part == 'roof':
        return (14, 14, 16)
    if part == 'lamp':
        if face != 'north':
            return (40, 42, 48)
        if Y > 5.85 or ax > 8.0:
            return (255, 250, 238)
        for px in (5.0, 6.6):
            if abs(ax - px) < 0.4:
                return (176, 196, 222)
        return (30, 32, 38)
    if part == 'tail':
        if face != 'south':
            return (110, 10, 14)
        if 8.0 < Y < 8.55 or ax > 7.9:
            return (255, 58, 46)
        return (70, 8, 12)
    if part == 'tailbar':
        return (255, 58, 46)
    if part == 'carbon':
        return (30, 30, 34) if (int(X * 3) + int(Z * 3)) % 2 else (20, 20, 24)
    if part == 'exhaust':
        return (24, 22, 20) if face == 'south' else (160, 160, 166)
    if part == 'mirror_glass':
        return (60, 70, 86)
    if part == 'seat':
        return (28, 28, 30) if face != 'up' else (36, 36, 40)
    if part == 'dash':
        return (24, 24, 26)
    if part == 'trim':
        return TRIM
    if part == 'plate':
        return plate(X, Y, 4.0, 5.3)
    return (255, 0, 255)


def build():
    m = LP(paint)
    t22 = math.tan(math.radians(22.5))
    # ── 1. 속(아래 몸통): 가운데 어두운 덩어리 (휠하우스 안쪽 벽) ──
    m.cbox('well', XIN, YS, ZF + 1.2, 7.1, ZR - 1.2)
    # ── 2. 옆 몸통 (반폭 XIN~HB), 휠아치 팔각 구멍 ──
    def side_seg(z0, z1, ytop, part='paint'):
        if z1 - z0 > 0.01:
            m.pair(part, XIN, HB, YS, z0, ytop, z1)
    for (za, zb, top) in ((ZF + 2.4, WZF - C_, None), (WZF + C_, WZR - C_, None), (WZR + C_, ZR - 2.4, None)):
        pass
    # 앞 범퍼 뒤 ~ 앞바퀴 앞
    side_seg(-11.85, WZF - C_, FEND)
    # 앞바퀴 위
    m.pair('paint', XIN, HB, R + C_, WZF - S_, FEND, WZF + S_)
    for sg in (-1, 1):
        m.pair('paint', XIN, HB, R + C_, WZF + sg * (S_ if sg > 0 else C_), FEND, WZF + (C_ if sg > 0 else -S_))
    # 문 (앞바퀴 뒤 ~ 뒷바퀴 앞): 높이 BELT, 앞쪽은 FEND 에서 22.5° 로 BELT 까지
    side_seg(WZF + C_, WZR - C_, BELT)
    # 뒷바퀴 위
    for (z0, z1) in ((WZR - C_, WZR + C_),):
        m.pair('paint', XIN, HB, R + C_, z0, HAUNCH, z1)
    side_seg(WZR + C_, 26.2, HAUNCH)
    # 아치 45° 모서리 (팔각): 판 두께로 삼각형 채움
    for wz in (WZF, WZR):
        for sg in (-1, 1):
            a = (wz + sg * C_, R + S_)
            b = (wz + sg * S_, R + C_)
            m.side_plane('paint', 8 - HB, 8 - XIN, a, b, t=1.2, below=False, mirror=True)
    # 바퀴 사이 아래 문턱 높이 채움 (아치 옆 세로 벽 아래 = 몸통)
    # ── 3. 앞: 범퍼 · 코 · 보닛 · 펜더 ──
    m.cbox('paint', 7.6, YS + 0.3, ZF, 5.0, -11.85)                     # 범퍼 가운데
    m.plan_plane('paint', (7.6, ZF), (HB, -11.85), YS + 0.3, 5.0, t=1.6)  # 범퍼 모서리 45°
    m.pair('paint', 7.6, HB, YS + 0.3, -11.85, 5.0, -11.0)
    # 코 윗면: 45° (5.0→5.8) 후 22.5° 로 보닛·펜더까지
    m.side_plane('paint', 8 - HB + 0.4, 8 + HB - 0.4, (ZF, 5.0), (ZF + 0.8, 5.8), t=0.8)
    zh = ZF + 0.8 + (HOOD - 5.8) / t22
    m.side_plane('paint', 8 - 6.4, 8 + 6.4, (ZF + 0.8, 5.8), (zh, HOOD), t=1.6)
    zfe = ZF + 0.8 + (FEND - 5.8) / t22
    m.side_plane('paint', 8 - HB, 8 - 6.4, (ZF + 0.8, 5.8), (zfe, FEND), t=1.6, mirror=True)
    m.cbox('paint', 6.4, 5.0, ZF + 0.8, 5.8, zh)                            # 코 속 채움
    m.pair('paint', 6.4, HB, 5.0, ZF + 0.8, 5.8, zfe)
    m.cbox('paint', 6.4, 7.1, zh - 0.2, HOOD, WS0)                           # 보닛
    m.cbox('paint', 6.4, 5.8, ZF + 0.9, 7.1, zh)
    m.pair('paint', 6.4, HB, 5.8, ZF + 0.9, FEND, zfe)
    m.pair('paint', 6.4, HB, FEND - 0.01, zfe - 0.1, FEND, WS0)
    m.pair('paint', 6.4, HB, 7.1, -11.0, FEND, zfe)
    # 펜더 어깨 둥글림 (앞에서 본 45°)
    m.cross_plane('paint', (HB, FEND - 0.55), (HB - 0.55, FEND), zfe, WS0 + 1.2, t=0.5)
    # 보닛-펜더 사이 골 (45°)
    m.cross_plane('paint', (6.4, HOOD), (6.9, FEND), zh, WS0, t=0.4)
    # ── 4. 문 위 어깨(벨트) · 카울 ──
    m.cbox('paint', HB, BELT - 0.4, WS0, BELT, 14.0)                        # 벨트 높이 판 (가운데는 실내 바닥 덮개)
    m.cbox('black', 7.4, BELT - 0.2, WS0 - 0.4, BELT + 0.15, WS0 + 0.3)    # 카울 검은 띠
    # 펜더(8.0) → 벨트(8.4) 이음 22.5°
    m.side_plane('paint', 8 - HB, 8 - 8.2, (WS0 - 0.4, FEND), (WS0 - 0.4 + 0.4 / t22, BELT), t=0.4, mirror=True)
    # 문 어깨 둥글림
    m.cross_plane('paint', (HB, BELT - 0.5), (HB - 0.5, BELT), WS0, 14.2, t=0.45)
    # 뒷 엉덩이: 벨트 8.4 → 9.5 (22.5°) 후 꼬리까지
    zh2 = 14.0 + (HAUNCH - BELT) / t22
    m.side_plane('paint', 8 - HB, 8 + HB, (14.0, BELT), (zh2, HAUNCH), t=1.2)
    m.cbox('paint', HB, BELT - 0.4, 14.0, HAUNCH, 26.2)
    m.cross_plane('paint', (HB, HAUNCH - 0.55), (HB - 0.55, HAUNCH), zh2, 26.2, t=0.5)
    # ── 5. 뒤: 덕테일 · 꼬리 ──
    m.cbox('paint', HB, YS + 0.3, 26.2, HAUNCH, 26.8)
    m.plan_plane('paint', (HB, 26.2), (HB - 2.25, ZR), YS + 0.6, HAUNCH, t=1.6)   # 꼬리 모서리 45°
    m.cbox('paint', HB - 2.25, YS + 0.6, 26.8, HAUNCH, ZR)
    m.side_plane('paint', 8 - HB + 0.6, 8 + HB - 0.6, (25.0, HAUNCH), (25.0 + (LIP - HAUNCH) / t22, LIP), t=0.6, below=True)
    m.cbox('paint', HB - 2.3, HAUNCH - 0.1, 25.0 + (LIP - HAUNCH) / t22, LIP, ZR)
    # ── 6. 유리 집 (검정) ──
    gh = 8.1                                     # 벨트 위 유리 시작 반폭
    rh = gh - (ROOF - BELT) * t22                # 지붕 반폭 (텀블홈 22.5°)
    m.side_plane('glass', 8 - 7.2, 8 + 7.2, (WS0, BELT), (WS1, ROOF), t=0.45)          # 앞유리 45°
    m.cbox('roof', rh + 0.1, ROOF - 0.45, WS1 - 0.2, ROOF, RF1 + 0.2)                     # 검은 지붕
    m.side_plane('glass', 8 - rh, 8 + rh, (RF1, ROOF), (FB1, DECK), t=0.45, below=True)    # 패스트백 유리 22.5°
    m.cbox('black', rh - 0.2, BELT, WS1, ROOF - 0.45, RF1)                                 # 실내 천장 아래 채움 (밖에선 안 보임)
    # 옆유리 띠 4줄 (텀블홈 22.5° · 앞뒤 끝은 앞유리/패스트백 선)
    n = 4
    for k in range(n):
        y0 = BELT + (ROOF - BELT) * k / n
        y1 = BELT + (ROOF - BELT) * (k + 1) / n
        zs = WS0 + (y1 - BELT) + 0.2
        ze = RF1 + (ROOF - y1) / t22 - 0.1
        h0 = gh - (y0 - BELT) * t22
        m.cross_plane('glass', (h0, y0), (h0 - (y1 - y0) * t22, y1), zs, ze, t=0.45)
    # A필러 (검정, 앞유리 가장자리 45°)
    m.side_plane('roof', 8 - 7.7, 8 - 6.6, (WS0 - 0.1, BELT), (WS1 - 0.1, ROOF), t=0.5, below=False, mirror=True)
    # C필러 (패스트백 옆 검정 쐐기)
    m.side_plane('roof', 8 - rh - 0.4, 8 - rh + 0.9, (RF1, ROOF), (FB1, DECK), t=0.5, below=False, mirror=True)
    # 패스트백 아래 덱 채움
    m.cbox('paint', HB - 0.6, BELT, 14.0, DECK, 26.2)
    # ── 7. 등 · 그릴 · 디테일 ──
    for sg in (-1, 1):
        x0 = 8 + sg * 3.6
        x1 = 8 + sg * 8.3
        m.box('lamp', min(x0, x1), 4.95, ZF - 0.06, max(x0, x1), 6.05, ZF + 0.6)
    m.cbox('black', 7.3, YS, ZF - 0.5, YS + 0.35, ZF + 1.4)                 # 앞 립
    m.box('tail', 8 - 8.2, 7.4, ZR - 0.3, 8 - 3.2, 8.9, ZR + 0.06)
    m.box('tail', 8 + 3.2, 7.4, ZR - 0.3, 8 + 8.2, 8.9, ZR + 0.06)
    m.box('tailbar', 8 - 3.2, 8.05, ZR - 0.2, 8 + 3.2, 8.45, ZR + 0.04)
    m.cbox('carbon', 7.6, YS, ZR - 2.8, YS + 0.5, ZR + 0.15)                # 디퓨저
    for fx in (-4.0, -1.4, 1.4, 4.0):
        m.box('carbon', 8 + fx - 0.12, YS + 0.5, ZR - 2.4, 8 + fx + 0.12, YS + 1.5, ZR + 0.15)
    for ex in (-6.6, -5.2, 5.2, 6.6):
        m.box('exhaust', 8 + ex - 0.55, YS + 0.6, ZR - 0.5, 8 + ex + 0.55, YS + 1.6, ZR + 0.3)
    m.pair('rocker', HB - 0.35, HB + 0.1, YS, WZF + C_ + 0.2, YS + 0.9, WZR - C_ - 0.2)   # 사이드 스커트
    # 미러
    m.pair('paint', HB - 0.2, HB + 1.2, BELT + 0.5, WS0 + 1.6, BELT + 1.35, WS0 + 2.8)
    m.pair('black', HB - 0.4, HB + 0.1, BELT, WS0 + 2.0, BELT + 0.5, WS0 + 2.5)
    m.pair('mirror_glass', HB - 0.15, HB + 1.15, BELT + 0.55, WS0 + 2.8, BELT + 1.3, WS0 + 2.85)
    # 실내
    interior(m.m and m, 2.6, 4.4, 5.6, 12.4, 3.6, WS0 + 0.6, 8.0, 7.6, rear_w=5.0) if False else None
    return m


if __name__ == '__main__':
    import carpreview, json
    from carlib import wheel, kits, item_model
    m = build()
    m.m.build('lux_sport_body', size=1024, seed=5)
    ws = {'rim': (58, 60, 66), 'rim_d': (16, 16, 18), 'machined': (190, 194, 200), 'hub': (30, 30, 34), 'spokes': 5, 'split': True,
          'spoke_w': 0.075, 'lugs': 5, 'rim_r': R * 0.78, 'caliper': (210, 24, 28), 'disc': (120, 120, 124), 'tire': (26, 26, 28), 'sidewall': (30, 30, 33)}
    wheel('lux_sport_wheel', R, TW, ws, seed=6)
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    carpreview.preview('lux_sport_body', 'lux_sport_wheel', wh, '/tmp/gt2.png', scale=12)
