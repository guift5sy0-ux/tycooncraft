# v0.43.72 프리미엄 왜건 (세단 S 스킨) — 긴 지붕 · 22.5° 앞유리 · 세운 D필러 · 크롬 창틀 · 세로 꼬리등
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
from lowpoly import LP, column
from carskins import plate

T22 = math.tan(math.radians(22.5))
P = (40, 54, 80)           # 데님 블루
P_D = (24, 32, 50)
BLK = (16, 16, 18)
CHR = (206, 210, 216)
GLS = (16, 20, 26)

WZF, WZR, R, WH, TW = -3.75, 19.75, 3.3, 7.1, 2.6
XIN = 5.5
A = 3.75
S_, C_ = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
HB = 8.6
ZF, ZR = -10.8, 28.7
YS = 1.6
NOSE0, HOOD0, HOOD1 = 6.5, 7.1, 8.2
BELT, BELT_R = 8.8, 9.3
ROOF = 13.6
ZC = 0.6
ZW1 = ZC + (ROOF - 0.2 - BELT) / T22
ZR1 = 25.9
TG = 9.6
ZG = ZR1 + (ROOF - 0.2 - TG) * T22
ZT = 28.0
GH = 7.9


def paint(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'paint':
        if face in ('east', 'west') and ax > HB - 0.1:
            for gz in (ZC + 1.2, 12.0, 21.6):
                if abs(Z - gz) < 0.07 and YS + 1.2 < Y < BELT - 0.1:
                    return P_D
            for hz in (8.6, 18.4):
                if hz < Z < hz + 1.3 and abs(Y - (BELT - 0.8)) < 0.12:
                    return CHR
            if abs(Y - 6.4) < 0.08:
                return (70, 88, 120)                 # 옆 캐릭터 라인
            if abs(Y - (YS + 1.25)) < 0.06:
                return CHR                           # 문 아래 크롬 줄
        if face == 'north' and Z < ZF + 0.05:
            if 6.1 < Y < 6.9 and 4.4 < ax < 8.0:        # 가는 LED 전조등
                if Y < 6.3 or ax < 4.7:
                    return (255, 252, 240)
                return (150, 170, 200) if int(ax * 1.5) % 2 else (38, 42, 50)
            gw = 4.2 - (6.0 - Y) * 0.35
            if 3.4 < Y < 6.0 and ax < gw:               # 넓은 그릴 + 크롬 테
                if abs(Y - 3.5) < 0.1 or abs(Y - 5.9) < 0.1 or abs(ax - gw) < 0.14:
                    return CHR
                return (14, 14, 16) if int(Y * 3.4) % 2 else (56, 58, 64)
            if 2.0 < Y < 3.1 and ax < 6.6:
                return (18, 18, 20) if (int(X * 3) + int(Y * 3)) % 2 else (34, 34, 38)
        if face == 'south' and Z > ZT - 0.05:
            if 5.2 < Y < 6.5 and ax < 2.6:
                return plate(X, Y, 5.2, 6.5)
            if abs(Y - 6.9) < 0.08 and ax < 5.0:
                return CHR
        return P
    if part == 'tail':
        if face in ('south', 'east', 'west'):
            if Y > TG - 0.55 or Y < 7.3 or ax > 8.1 or ax < 7.3:
                return (255, 44, 34)
            return (80, 12, 14)
        return (120, 16, 18)
    if part == 'glass':
        k = int(X * 0.3 + Z * 0.5 + Y * 0.9) % 8
        return (42, 50, 62) if k == 0 else GLS
    return {'black': BLK, 'chrome': CHR, 'well': (8, 8, 9), 'rocker': (28, 28, 30), 'alu': (170, 174, 180),
            'mirror_glass': (60, 70, 86), 'pillar': (18, 18, 20), 'exhaust': (150, 150, 156)}.get(part, (255, 0, 255))


def build():
    m = LP(paint)
    YA = R + C_
    m.cbox('well', XIN, YS, ZF + 1.2, YA, ZT - 1.2)
    def wall(z0, z1):
        if z1 - z0 > 0.01:
            m.pair('paint', XIN, HB, YS, z0, YA, z1)
    wall(ZF + 1.0, WZF - C_)
    wall(WZF + C_, WZR - C_)
    wall(WZR + C_, ZT - 0.8)
    for wz in (WZF, WZR):
        for sg in (-1, 1):
            m.side_plane('paint', 8 - HB, 8 - XIN, (wz + sg * C_, R + S_), (wz + sg * S_, R + C_), t=1.2, below=False, mirror=True)
    # 앞 범퍼 (모서리 45°)
    m.cbox('paint', HB - 1.0, YS + 0.3, ZF, NOSE0, ZF + 1.4)
    m.plan_plane('paint', (HB - 1.0, ZF), (HB, ZF + 1.0), YS + 0.3, NOSE0, t=0.6)
    m.pair('paint', HB - 1.0, HB, YS + 0.3, ZF + 1.0, YA, ZF + 1.4)
    # 코 → 보닛: 45° 짧게, 22.5° 로 보닛 → 카울
    z1 = ZF + (HOOD0 - NOSE0)
    zh = z1 + (HOOD1 - HOOD0) / T22
    column(m, 'paint', 0, HB, [(ZF, NOSE0), (z1, HOOD0), (zh, HOOD1), (ZC - 0.6, HOOD1), (ZC - 0.6 + (BELT - HOOD1) / T22, BELT)],
           YA - 0.1, center=True, t=0.9)
    m.cross_plane('paint', (HB, HOOD1 - 0.45), (HB - 0.45, HOOD1), zh, ZC, t=0.4)
    # 벨트 (뒤로 살짝 오름) · 뒤 덩어리
    zb = ZC - 0.6 + (BELT - HOOD1) / T22
    column(m, 'paint', 0, HB, [(zb, BELT), (14.0, BELT), (14.0 + (BELT_R - BELT) / T22, BELT_R), (ZG, BELT_R)], YA - 0.1, center=True, cham=0.4)
    column(m, 'paint', 0, HB, [(ZG, TG), (ZT, TG)], YA - 0.1, center=True, cham=0.4)
    m.plan_plane('paint', (HB, ZT - 0.8), (HB - 0.8, ZT), YS + 0.3, TG, t=0.6)
    m.cbox('paint', HB - 0.8, YS + 0.3, ZT - 0.9, YA, ZT)
    # 뒤 범퍼 (꼬리보다 살짝 나옴)
    m.cbox('paint', HB - 0.6, YS + 0.3, ZT - 0.2, 5.0, ZR)
    m.cbox('rocker', HB - 1.2, YS, ZR - 0.6, YS + 1.2, ZR + 0.05)
    # ── 유리 집 ──
    rh = GH - (ROOF - BELT) * T22
    m.side_plane('glass', 8 - 7.3, 8 + 7.3, (ZC, BELT), (ZW1, ROOF - 0.2), t=0.45)
    m.cbox('paint', rh + 0.15, ROOF - 0.5, ZW1 - 0.3, ROOF, ZR1 + 0.2)
    m.side_plane('glass', 8 - rh, 8 + rh, (ZR1, ROOF - 0.2), (ZG, TG), t=0.45)
    n = 4
    for k in range(n):
        y0 = BELT + (ROOF - 0.5 - BELT) * k / n
        y1 = BELT + (ROOF - 0.5 - BELT) * (k + 1) / n
        zs = ZC + (y1 - BELT) / T22 - 0.25
        ze = ZR1 + (ROOF - 0.2 - y1) * T22 + 0.3
        h0 = GH - (y0 - BELT) * T22
        m.cross_plane('glass', (h0, y0), (h0 - (y1 - y0) * T22, y1), zs, ze, t=0.4)
    # 기둥 (검정 B·C · 차체색 D) + 크롬 창틀
    for (z0, z1) in ((11.8, 12.6), (21.6, 22.3)):
        for k in range(n):
            y0 = BELT + (ROOF - 0.5 - BELT) * k / n
            y1 = BELT + (ROOF - 0.5 - BELT) * (k + 1) / n
            h0 = GH - (y0 - BELT) * T22 + 0.06
            m.cross_plane('pillar', (h0, y0), (h0 - (y1 - y0) * T22, y1), z0, z1, t=0.1)
    m.side_plane('pillar', 8 - GH - 0.1, 8 - GH + 1.1, (ZC + 0.1, BELT), (ZW1 + 0.1, ROOF - 0.2), t=0.35, below=False, mirror=True)
    m.side_plane('paint', 8 - rh - 0.2, 8 - rh + 1.8, (ZR1 - 0.4, ROOF - 0.2), (ZG - 0.4, TG), t=0.4, below=False, mirror=True)
    m.pair('chrome', GH - 0.05, GH + 0.15, BELT - 0.05, ZC + 1.4, BELT + 0.12, ZG - 0.8)     # 벨트 크롬
    # 꼬리등: D필러 양옆 세로 + 아래 꺾임
    m.pair('tail', HB - 1.6, HB + 0.02, 6.9, ZT - 0.6, TG - 0.05, ZT + 0.05)
    m.box('tail', 8 - HB + 1.6, TG - 0.5, ZT - 0.2, 8 + HB - 1.6, TG - 0.25, ZT + 0.04)
    # 루프레일 (낮은 알루미늄)
    for x in (-5.2, 5.2):
        m.box('alu', 8 + x - 0.3, ROOF, ZW1 + 1.0, 8 + x + 0.3, ROOF + 0.45, ZR1 - 0.8)
    # 문턱 · 머플러 · 미러
    m.pair('rocker', HB - 0.3, HB + 0.05, YS, WZF + C_ + 0.3, YS + 1.1, WZR - C_ - 0.3)
    for ex in (-5.4, 5.4):
        m.box('exhaust', 8 + ex - 1.0, YS + 0.4, ZR - 0.3, 8 + ex + 1.0, YS + 1.1, ZR + 0.1)
    m.pair('paint', HB - 0.3, HB + 1.0, BELT + 0.3, ZC + 1.8, BELT + 1.3, ZC + 3.0)
    m.pair('mirror_glass', HB - 0.25, HB + 0.95, BELT + 0.35, ZC + 3.0, BELT + 1.25, ZC + 3.05)
    return m


def make():
    from carskins import save
    m = build()
    ws = {'rim': (196, 200, 206), 'rim_d': (40, 42, 48), 'machined': (226, 228, 232), 'hub': (60, 62, 68), 'spokes': 5, 'split': True,
          'spoke_w': 0.085, 'lugs': 5, 'rim_r': R * 0.7, 'disc': (110, 110, 114), 'tire': (26, 26, 28)}
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    kd = {'x0': 8 - HB, 'x1': 8 + HB, 'front_z': ZF, 'bumper_y': 3.4, 'spikes': 6,
          'hubs': [(8 - WH - TW / 2 - 0.2, R, WZF, -1), (8 + WH + TW / 2 + 0.2, R, WZF, 1), (8 - WH - TW / 2 - 0.2, R, WZR, -1), (8 + WH + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(2.0, 11.8, 3.2, 8.2), (12.2, 21.4, 3.2, 8.2)], 'windshield': (ZC + 1.0, BELT + 0.3, 12.6), 'bar_y0': 2.0, 'bar_y1': 6.6}
    return save('car_wagon', m, 'car_wagon_wheel', R, TW, ws, wh, kd, 'skin_kit_car_wagon', 0.32, 4396)


if __name__ == '__main__':
    make()
