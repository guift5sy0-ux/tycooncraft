# v0.43.72 소형 크로스오버 (미니 스킨) — 각진 박스형: 세운 앞면 · 평평한 지붕 · 세운 테일게이트 · 각진 아치 + 검은 클래딩
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
from lowpoly import LP, column
from carskins import plate

T22 = math.tan(math.radians(22.5))
P = (184, 174, 148)        # 샌드 베이지
P_D = (130, 122, 102)
BLK = (20, 20, 22)
CLAD = (34, 34, 36)
GLS = (18, 22, 28)

WZF, WZR, R, WH, TW = -2.2, 18.0, 3.2, 6.7, 2.4
XIN = 5.2
A = 3.85
S_, C_ = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
HB = 8.0
ZF, ZR = -9.2, 26.2
YS = 2.1
HOOD0, HOOD1 = 8.3, 8.9
BELT = 9.2
ROOF = 14.5
ZC = -1.4                         # 카울
ZW1 = ZC + (ROOF - 0.2 - BELT)    # 앞유리 위 (45°)
ZR1 = 23.6                        # 지붕 뒤
ZG = ZR1 + (ROOF - 0.2 - 11.5) * T22    # 뒷유리 아래 (수직에서 22.5°)
GH = HB - 0.55


def paint(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'paint':
        if face in ('east', 'west') and ax > HB - 0.1:
            for gz in (ZC + 1.6, 8.6, 17.0):
                if abs(Z - gz) < 0.07 and 4.4 < Y < BELT - 0.1:
                    return P_D
            for hz in (5.4, 13.6):
                if hz < Z < hz + 1.3 and abs(Y - (BELT - 0.75)) < 0.13:
                    return BLK
            if abs(Y - 7.2) < 0.07:
                return (206, 196, 170)              # 옆 가로 캐릭터 라인 (빛 받는 쪽)
        if face == 'north' and Z < ZF + 0.05:
            # 가로 주간등 한 줄 + 양끝 세로 (괄호) · 그 아래 큰 그릴
            if 7.55 < Y < 7.85 and ax < 7.8:
                return (255, 252, 240)
            if 5.9 < Y < 7.85 and 7.2 < ax < 7.6:
                return (255, 252, 240)
            if 6.0 < Y < 7.3 and 5.4 < ax < 7.0:
                return (150, 170, 200) if int(ax * 1.6) % 2 else (40, 44, 52)
            if 4.2 < Y < 7.3 and ax < 5.2:
                if abs(Y - 7.2) < 0.08 or abs(ax - 5.15) < 0.1:
                    return (70, 70, 74)
                return (18, 18, 20) if int(Y * 3.2) % 2 else (46, 48, 52)
        if face == 'south' and Z > ZR - 0.05:
            if 10.5 < Y < 10.8 and ax < 7.6:
                return (255, 40, 32)
            if 8.0 < Y < 10.8 and 7.0 < ax < 7.6:
                return (255, 40, 32)
            if 8.0 < Y < 10.9 and 6.2 < ax < 7.7:
                return (44, 10, 12)
            if 6.3 < Y < 7.6 and ax < 2.6:
                return plate(X, Y, 6.3, 7.6)
        return P
    if part == 'glass':
        k = int(X * 0.3 + Z * 0.5 + Y * 0.9) % 8
        return (44, 50, 62) if k == 0 else GLS
    return {'black': BLK, 'clad': CLAD, 'well': (8, 8, 9), 'rail': (28, 28, 30), 'alu': (176, 178, 182),
            'mirror_glass': (60, 70, 86), 'pillar': (22, 22, 24)}.get(part, (255, 0, 255))


def build():
    m = LP(paint)
    YA = R + C_
    m.cbox('well', XIN, YS, ZF + 1.2, YA, ZR - 1.2)
    def wall(z0, z1):
        if z1 - z0 > 0.01:
            m.pair('paint', XIN, HB, YS, z0, YA, z1)
    wall(ZF + 0.6, WZF - C_)
    wall(WZF + C_, WZR - C_)
    wall(WZR + C_, ZR - 0.6)
    for wz in (WZF, WZR):
        for sg in (-1, 1):
            m.side_plane('paint', 8 - HB, 8 - XIN, (wz + sg * C_, R + S_), (wz + sg * S_, R + C_), t=1.2, below=False, mirror=True)
    # 앞·뒤 덩어리 (모서리 45° 작은 깎기)
    for z0, z1 in ((ZF, ZF + 1.2), (ZR - 1.2, ZR)):
        m.cbox('paint', HB - 0.6, YS + 0.6, z0, YA, z1)
    m.plan_plane('paint', (HB - 0.6, ZF), (HB, ZF + 0.6), YS + 0.6, HOOD0, t=0.5)
    m.plan_plane('paint', (HB, ZR - 0.6), (HB - 0.6, ZR), YS + 0.6, 11.5, t=0.5)
    # 보닛: 앞 22.5° 로 살짝 → 거의 평평 (HOOD0→HOOD1)
    zh = ZF + 0.6 + (HOOD1 - HOOD0) / T22
    column(m, 'paint', 0, HB - 0.6, [(ZF, HOOD0), (ZF + 0.6, HOOD0), (zh, HOOD1), (ZC, HOOD1)], YA - 0.1, center=True, t=0.8)
    m.pair('paint', HB - 0.6, HB, YA - 0.1, ZF + 0.6, HOOD0, ZC)
    m.cross_plane('paint', (HB, HOOD0 - 0.4), (HB - 0.4, HOOD0), ZF + 0.6, ZC, t=0.4)
    # 카울 → 벨트 · 실내 바닥 · 뒤 (벨트 위 테일게이트 높이 11.5)
    column(m, 'paint', 0, HB, [(ZC, BELT), (ZR1 - 6.0, BELT)], YA - 0.1, center=True, cham=0.4)
    column(m, 'paint', 0, HB, [(ZR1 - 6.0, BELT), (ZR1 - 6.0 + 0.6 / T22, BELT + 0.6), (ZR - 0.6, BELT + 0.6)], YA - 0.1, center=True)
    m.cbox('paint', HB - 0.6, BELT + 0.6, ZG - 0.2, 11.5, ZR)
    m.pair('paint', HB - 0.6, HB, BELT + 0.6, ZG - 0.2, 11.5, ZR - 0.6)
    # ── 유리 집: 앞유리 45° · 옆 (세운 유리 + 지붕 모서리 45°) · 뒷유리 (수직에서 22.5°) ──
    m.side_plane('glass', 8 - 6.85, 8 + 6.85, (ZC, BELT), (ZW1, ROOF - 0.2), t=0.45)
    for k in range(4):
        y0 = BELT + (ROOF - 0.6 - BELT) * k / 4
        y1 = BELT + (ROOF - 0.6 - BELT) * (k + 1) / 4
        zs = ZC + (y1 - BELT) - 0.2
        ze = ZR1 + (ROOF - 0.2 - y1) * T22 + 0.2
        m.pair('glass', GH - 0.4, GH, y0, zs, y1, ze)
    m.cbox('paint', GH - 0.55, ROOF - 0.6, ZW1 - 0.3, ROOF, ZR1 + 0.2)
    m.cross_plane('paint', (GH, ROOF - 0.6), (GH - 0.55, ROOF - 0.05), ZW1 - 0.3, ZR1 + 0.2, t=0.4)
    m.side_plane('glass', 8 - 6.85, 8 + 6.85, (ZR1, ROOF - 0.2), (ZG, 11.5), t=0.45)
    # 검은 기둥 (A·B·C·D): 유리 위에 얇게
    for (z0, z1) in ((8.2, 9.0), (16.6, 17.4)):
        m.pair('pillar', GH - 0.05, GH + 0.05, BELT, z0, ROOF - 0.6, z1)
    m.side_plane('pillar', 8 - GH - 0.06, 8 - GH + 1.0, (ZC + 0.2, BELT), (ZW1 - 0.4, ROOF - 0.8), t=0.3, below=False, mirror=True)
    m.side_plane('pillar', 8 - GH - 0.06, 8 - GH + 1.4, (ZR1 - 0.05, ROOF - 0.8), (ZR1 - 0.05 + (ROOF - 0.8 - 11.5) * T22, 11.5), t=0.3, below=False, mirror=True)
    # 테일게이트 스포일러 · 루프레일
    m.cbox('paint', 6.6, ROOF - 0.15, ZR1 - 0.6, ROOF + 0.25, ZR1 + 1.1)
    for x in (-5.6, 5.6):
        m.box('rail', 8 + x - 0.35, ROOF, 4.6, 8 + x + 0.35, ROOF + 0.6, ZR1 - 1.0)
        for zz in (4.6, ZR1 - 1.6):
            m.box('rail', 8 + x - 0.35, ROOF - 0.05, zz, 8 + x + 0.35, ROOF + 0.6, zz + 0.6)
    # ── 클래딩: 각진 휠아치 플레어 · 아래 띠 · 범퍼 아래 · 은색 스키드 ──
    for wz in (WZF, WZR):
        h0, h1 = HB - 0.1, HB + 0.4
        m.pair('clad', h0, h1, YA - 0.05, wz - S_ - 0.3, YA + 0.75, wz + S_ + 0.3)
        m.pair('clad', h0, h1, YS, wz - C_ - 0.8, R + S_ + 0.6, wz - C_)
        m.pair('clad', h0, h1, YS, wz + C_, R + S_ + 0.6, wz + C_ + 0.8)
        for sg in (-1, 1):
            m.side_plane('clad', 8 - h1, 8 - h0, (wz + sg * (C_ + 0.3), R + S_ + 0.3), (wz + sg * (S_ + 0.3), R + C_ + 0.3), t=0.8, below=False, mirror=True)
    m.pair('clad', HB - 0.1, HB + 0.3, YS, WZF + C_ + 0.8, YS + 1.5, WZR - C_ - 0.8)
    m.cbox('clad', HB - 0.3, YS, ZF - 0.2, YS + 2.0, ZF + 1.0)
    m.cbox('clad', HB - 0.3, YS, ZR - 1.0, YS + 2.6, ZR + 0.2)
    m.cbox('alu', 4.6, YS - 0.1, ZF - 0.3, YS + 0.6, ZF + 0.6)
    m.cbox('alu', 4.6, YS - 0.1, ZR - 0.6, YS + 0.6, ZR + 0.3)
    # 미러
    m.pair('black', HB - 0.3, HB + 0.9, BELT + 0.3, ZC + 1.2, BELT + 1.3, ZC + 2.3)
    m.pair('mirror_glass', HB - 0.25, HB + 0.85, BELT + 0.35, ZC + 2.3, BELT + 1.25, ZC + 2.35)
    return m


def make():
    from carskins import save
    m = build()
    ws = {'rim': (60, 62, 68), 'rim_d': (22, 22, 24), 'machined': (196, 198, 204), 'hub': (40, 40, 44), 'spokes': 5, 'spoke_w': 0.12,
          'lugs': 5, 'rim_r': R * 0.66, 'tread': 'mud', 'tire': (28, 28, 30)}
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    kd = {'x0': 8 - HB, 'x1': 8 + HB, 'front_z': ZF, 'bumper_y': 3.6, 'spikes': 5,
          'hubs': [(8 - WH - TW / 2 - 0.2, R, WZF, -1), (8 + WH + TW / 2 + 0.2, R, WZF, 1), (8 - WH - TW / 2 - 0.2, R, WZR, -1), (8 + WH + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(0.4, 8.4, 4.4, 8.8), (8.8, 16.8, 4.4, 8.8)], 'windshield': (ZC + 0.4, BELT + 0.3, 13.8), 'bar_y0': 2.6, 'bar_y1': 8.2}
    return save('mini_cross', m, 'mini_cross_wheel', R, TW, ws, wh, kd, 'skin_kit_mini_cross', 0.36, 4394)


if __name__ == '__main__':
    make()
