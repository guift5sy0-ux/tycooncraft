# v0.43.72 웨지 EV 픽업 (프레스티지 스킨) — 직선 면만으로: 코→꼭짓점 22.5° 한 장 · 뒤 22.5° 돛 · 평평한 볼트 덮개
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
from lowpoly import LP, column
from carskins import plate

T22 = math.tan(math.radians(22.5))
ST = (168, 172, 176)       # 무도장 스테인리스
ST_D = (128, 132, 136)
BLK = (22, 22, 24)
GLS = (14, 16, 20)

WZF, WZR, R, WH, TW = -5.6, 22.0, 3.7, 7.85, 2.9
XIN = 5.9
A = 4.5
S_, C_ = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
HB = 9.4
ZF, ZR = -15.4, 30.8
YS = 3.2                   # 차체 아래 (최저지상고 큼)
NOSE = 9.2                 # 코 끝 높이
BELT = 11.4
PEAK = 16.6
ZPK = ZF + (PEAK - NOSE) / T22          # 꼭짓점 z
ZG0 = ZF + (BELT - NOSE) / T22          # 앞유리 시작 z
TON = 12.0                               # 짐칸 덮개 높이
ZS1 = ZPK + (PEAK - TON) / T22           # 뒤 돛 끝 z
GH = 9.0
RH = GH - (PEAK - BELT) * T22


def paint(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'steel':
        if face in ('east', 'west') and ax > HB - 0.1:
            for gz in (ZG0 + 1.0, 7.8, ZS1 + 0.4):
                if abs(Z - gz) < 0.08 and YS + 1.4 < Y < BELT - 0.1:
                    return ST_D
            if abs(Y - (YS + 1.35)) < 0.06 and ZG0 + 1.0 < Z < ZS1 + 0.4:
                return ST_D
        if face == 'north' and Z < ZF + 0.05:
            if NOSE - 0.55 < Y < NOSE - 0.15:
                return (255, 252, 244)                      # 가로 한 줄 빛
            if Y < YS + 1.4:
                return BLK
        if face == 'south' and Z > ZR - 0.05:
            if TON - 0.75 < Y < TON - 0.35:
                return (255, 40, 30)
            if 5.0 < Y < 6.3 and ax < 2.6:
                return plate(X, Y, 5.0, 6.3)
            if abs(Y - 7.0) < 0.06:
                return ST_D
            if Y < YS + 1.4:
                return BLK
        # 헤어라인 결 (아주 약하게)
        if face in ('east', 'west', 'north', 'south') and int(Y * 9) % 7 == 0:
            return (162, 166, 170)
        return ST
    if part == 'glass':
        k = int(X * 0.3 + Z * 0.5 + Y * 0.8) % 9
        return (40, 46, 56) if k == 0 else GLS
    if part == 'ridge':
        return BLK
    if part == 'tonneau':
        if face == 'up':
            return (52, 54, 58) if int(Z * 1.2) % 2 else (42, 44, 48)
        return (46, 48, 52)
    return {'black': BLK, 'clad': (30, 30, 32), 'well': (8, 8, 9), 'mirror_glass': (60, 70, 86), 'drl': (255, 252, 244), 'redbar': (255, 40, 30)}.get(part, (255, 0, 255))


def build():
    m = LP(paint)
    YA = R + C_
    # 속
    m.cbox('well', XIN, YS, ZF + 1.4, YA, ZR - 1.4)
    # 옆 벽 + 팔각 아치
    def wall(z0, z1):
        if z1 - z0 > 0.01:
            m.pair('steel', XIN, HB, YS, z0, YA, z1)
    wall(ZF, WZF - C_)
    wall(WZF + C_, WZR - C_)
    wall(WZR + C_, ZR)
    for wz in (WZF, WZR):
        for sg in (-1, 1):
            m.side_plane('steel', 8 - HB, 8 - XIN, (wz + sg * C_, R + S_), (wz + sg * S_, R + C_), t=1.3, below=False, mirror=True)
    m.cbox('steel', XIN, YS, ZF, YA, ZF + 1.4)
    m.cbox('steel', XIN, YS, ZR - 1.4, YA, ZR)
    # 위: 코→앞유리 밑 (22.5° 한 면, 전폭) · 실내 바닥 · 짐칸
    column(m, 'steel', 0, HB, [(ZF, NOSE), (ZG0, BELT)], YA - 0.1, center=True, t=1.2)
    column(m, 'steel', 0, HB, [(ZG0, BELT), (ZS1 + 0.4, BELT)], YA - 0.1, center=True)
    column(m, 'steel', 0, HB, [(ZS1 + 0.4, TON), (ZR, TON)], YA - 0.1, center=True)
    m.cbox('drl', HB - 0.15, NOSE - 0.62, ZF - 0.08, NOSE - 0.22, ZF + 0.3)     # 앞 가로 빛줄
    m.cbox('redbar', HB - 0.15, TON - 0.78, ZR - 0.3, TON - 0.38, ZR + 0.08)      # 뒤 가로 빛줄
    # 짐칸 덮개 (가운데 검은 마디) + 양옆 스테인리스 레일
    m.cbox('tonneau', HB - 0.8, TON, ZS1 + 0.5, TON + 0.12, ZR - 0.5)
    # 유리 집: 앞유리 (꼭짓점까지 22.5°) · 뒤 돛 22.5° · 옆유리 (텀블홈 22.5° 띠)
    m.side_plane('glass', 8 - 7.4, 8 + 7.4, (ZG0, BELT), (ZPK, PEAK), t=0.5)
    m.side_plane('glass', 8 - RH, 8 + RH, (ZPK, PEAK), (ZS1, TON), t=0.5)
    m.box('ridge', 8 - RH - 0.05, PEAK - 0.35, ZPK - 0.6, 8 + RH + 0.05, PEAK + 0.05, ZPK + 0.6)
    n = 5
    for k in range(n):
        y0 = BELT + (PEAK - BELT) * k / n
        y1 = BELT + (PEAK - BELT) * (k + 1) / n
        zs = ZG0 + (y1 - BELT) / T22 - 0.3
        ze = ZPK + (PEAK - y1) / T22 + 0.3
        if ze - zs < 0.3:
            continue
        h0 = GH - (y0 - BELT) * T22
        m.cross_plane('glass', (h0, y0), (h0 - (y1 - y0) * T22, y1), zs, ze, t=0.45)
    # 스테인리스 A필러 · 돛 옆판 (텀블홈 바깥 가장자리)
    m.side_plane('steel', 8 - 8.3, 8 - 7.2, (ZG0 - 0.1, BELT), (ZPK - 0.1, PEAK), t=0.4, below=False, mirror=True)
    m.side_plane('steel', 8 - HB, 8 - RH + 0.2, (ZPK + 0.6, PEAK - 0.25), (ZPK + 0.6 + (PEAK - 0.25 - TON) / T22, TON), t=0.5, below=False, mirror=True)
    # 아치 검은 플레어 (팔각 테) + 아래 클래딩
    for wz in (WZF, WZR):
        for h0, h1 in ((HB - 0.1, HB + 0.35),):
            m.pair('clad', h0, h1, R + C_ - 0.05, wz - S_ - 0.2, R + C_ + 0.7, wz + S_ + 0.2)
            m.pair('clad', h0, h1, YS, wz - C_ - 0.7, R + S_ + 0.5, wz - C_)
            m.pair('clad', h0, h1, YS, wz + C_, R + S_ + 0.5, wz + C_ + 0.7)
            for sg in (-1, 1):
                m.side_plane('clad', 8 - h1, 8 - h0, (wz + sg * (C_ + 0.25), R + S_ + 0.25), (wz + sg * (S_ + 0.25), R + C_ + 0.25), t=0.7, below=False, mirror=True)
    m.pair('clad', HB - 0.1, HB + 0.25, YS, WZF + C_ + 0.7, YS + 1.3, WZR - C_ - 0.7)
    m.cbox('clad', 7.6, YS - 0.4, ZF - 0.3, YS + 1.2, ZF + 1.2)
    m.cbox('clad', 7.6, YS - 0.4, ZR - 1.2, YS + 1.2, ZR + 0.3)
    # 미러 (A필러 아래 작은 각진 거울)
    m.pair('steel', HB - 0.2, HB + 1.0, BELT + 0.2, ZG0 + 2.4, BELT + 1.0, ZG0 + 3.4)
    m.pair('mirror_glass', HB - 0.15, HB + 0.95, BELT + 0.25, ZG0 + 3.4, BELT + 0.95, ZG0 + 3.45)
    return m


def make():
    from carskins import save
    m = build()
    ws = {'rim': (96, 100, 106), 'rim_d': (72, 76, 82), 'hub': (36, 36, 40), 'spokes': 6, 'spoke_w': 0.24, 'lugs': 6,
          'rim_r': R * 0.72, 'tread': 'mud', 'letters': True, 'tire': (28, 28, 30), 'sidewall': (34, 34, 36)}
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    kd = {'x0': 8 - HB, 'x1': 8 + HB, 'front_z': ZF, 'bumper_y': 5.0, 'spikes': 6,
          'hubs': [(8 - WH - TW / 2 - 0.2, R, WZF, -1), (8 + WH + TW / 2 + 0.2, R, WZF, 1), (8 - WH - TW / 2 - 0.2, R, WZR, -1), (8 + WH + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(ZG0 + 1.2, 7.6, 5.0, 10.8), (8.0, ZS1, 5.0, 10.8)], 'windshield': (ZG0 + 0.6, BELT + 0.4, 15.0), 'bar_y0': 4.2, 'bar_y1': 8.8}
    return save('lux_wedge', m, 'lux_wedge_wheel', R, TW, ws, wh, kd, 'skin_kit_lux_wedge', 0.28, 4392)


if __name__ == '__main__':
    make()
