# v0.43.72 GT 스포츠 쿠페 v3 — 실제 GT 비율 (길이/높이 3.6 · 길이/폭 2.4 · 축거/길이 0.6 · 앞유리 67.5°)
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
from lowpoly import LP
from carlib import mix
from carskins import plate

T22 = math.tan(math.radians(22.5))
P = (172, 18, 24)
P_D = (112, 10, 14)
BLK = (14, 14, 16)
GLS = (20, 24, 30)

WZF, WZR, R, WH, TW = -5.6, 22.0, 3.45, 8.0, 2.9
XIN = 6.25
A = 3.9
S_, C_ = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
HB, HHIP = 9.6, 9.85
ZF, ZR = -14.4, 30.6
YS = 1.6
NOSE0, NOSE1 = 5.2, 6.0        # 앞면 위 · 45° 모서리 위
HOOD, FEND, BELT = 8.2, 8.7, 9.0
DECK, LIP = 9.6, 10.3
ROOF = 12.6
WS0 = 3.0
WS1 = WS0 + (ROOF - BELT) / T22          # 앞유리 위 (22.5°)
RF1 = 16.0
FB1 = RF1 + (ROOF - DECK) / T22          # 패스트백 끝
GH = 8.2                                 # 벨트 위 유리 반폭
RH = GH - (ROOF - BELT) * T22            # 지붕 반폭


def paint(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'paint':
        if face in ('east', 'west') and ax > HB - 0.1:
            for gz in (3.6, 15.0):
                if abs(Z - gz) < 0.07 and YS + 0.9 < Y < BELT - 0.15:
                    return P_D
            if 12.9 < Z < 14.3 and abs(Y - (BELT - 0.75)) < 0.12:
                return P_D
            if -0.2 < Z < 1.8 and 3.6 < Y < 6.0:
                return BLK if int(Y * 2.6) % 2 else (40, 40, 44)
        if face == 'north' and Z < ZF + 0.05:
            if 2.3 < Y < 4.4 and ax < 5.6 - (4.4 - Y) * 0.4:
                if abs(Y - 4.3) < 0.1 or abs(ax - (5.6 - (4.4 - Y) * 0.4)) < 0.12:
                    return (60, 60, 64)
                return (14, 14, 16) if int(Y * 4.2) % 2 else (30, 30, 34)
            if 2.6 < Y < 4.1 and 6.2 < ax < 7.8:
                return (14, 14, 16) if int(Y * 4.2) % 2 else (30, 30, 34)
        if face == 'south' and Z > ZR - 0.05 and 4.2 < Y < 5.5 and ax < 2.6:
            return plate(X, Y, 4.2, 5.5)
        return P
    return {'black': BLK, 'rocker': (24, 24, 26), 'well': (8, 8, 9), 'roof': BLK, 'trim': (34, 34, 38),
            'mirror_glass': (60, 70, 86), 'tailbar': (255, 58, 46), 'drl': (255, 250, 238)}.get(part) or special(part, face, X, Y, Z)


def special(part, face, X, Y, Z):
    ax = abs(X - 8)
    if part == 'glass':
        k = int(X * 0.4 + Z * 0.7 + Y) % 8 if face in ('up', 'north', 'south') else int(Z * 0.6 + Y * 1.3) % 7
        return (54, 62, 76) if k == 0 else GLS
    if part == 'lamp':
        if face not in ('up', 'north'):
            return (40, 42, 48)
        if Y > NOSE0 + 0.62 or ax > 8.4:
            return (255, 250, 238)
        for px in (5.3, 6.7):
            if abs(ax - px) < 0.3:
                return (150, 172, 204)
        return (24, 26, 32)
    if part == 'tail':
        if face != 'south':
            return (120, 12, 16)
        if 8.75 < Y < 9.2 or ax > 7.9:
            return (255, 60, 48)
        if 8.4 < Y < 8.75 and int(ax * 2) % 2:
            return (200, 24, 30)
        return (70, 8, 12)
    if part == 'carbon':
        return (30, 30, 34) if (int(X * 3) + int(Z * 3)) % 2 else (20, 20, 24)
    if part == 'exhaust':
        return (24, 22, 20) if face == 'south' else (160, 160, 166)
    if part in ('seat', 'dash'):
        return (30, 30, 32)
    if part == 'bulge':
        return P
    return (255, 0, 255)


def build():
    from lowpoly import column
    m = LP(paint)
    YA = R + C_          # 휠아치 꼭대기
    # ── 속 ──
    m.cbox('well', XIN, YS, ZF + 2.0, NOSE0 - 0.2, WZF - C_)
    m.cbox('well', XIN, YS, WZF - C_, YA, ZR - 2.0)
    # ── 옆 벽 (반폭 XIN~HB, 문턱~아치 꼭대기) + 팔각 아치 ──
    def wall(z0, z1, h1=HB):
        if z1 - z0 > 0.01:
            m.pair('paint', XIN, h1, YS, z0, YA, z1)
    wall(-12.0, WZF - C_)
    wall(WZF + C_, 14.0)
    m.pair('paint', XIN, HB, YS, 14.0, YA, WZR - C_)
    m.plan_plane('paint', (HB, 14.0), (HHIP, 14.0 + (HHIP - HB) / T22), YS, BELT, t=0.6)
    wall(WZR + C_, 28.4, HHIP)
    for wz, h1 in ((WZF, HB), (WZR, HHIP)):
        for sg in (-1, 1):
            m.side_plane('paint', 8 - h1, 8 - XIN, (wz + sg * C_, R + S_), (wz + sg * S_, R + C_), t=1.2, below=False, mirror=True)
    # ── 앞 범퍼 덩어리 (모서리 45°) ──
    m.cbox('paint', HB - 0.8, YS + 0.3, ZF, NOSE0, -12.0)
    m.plan_plane('paint', (HB - 0.8, ZF), (HB, ZF + 0.8), YS + 0.3, NOSE0, t=0.6)
    m.pair('paint', HB - 0.8, HB, YS + 0.3, ZF + 0.8, NOSE0, -12.0)
    # ── 가운데 (보닛 → 실내 바닥 → 덱 → 덕테일) ──
    zh = ZF + 0.8 + (HOOD - NOSE1) / T22
    zd2 = 14.0 + (DECK - BELT) / T22
    zl = 27.4 + (LIP - DECK) / T22
    zc = WS0 - 0.2 - (BELT - HOOD) / T22
    column(m, 'paint', 0, 6.0, [(ZF, NOSE0), (ZF + 0.8, NOSE1), (zh, HOOD), (zc, HOOD), (WS0 - 0.2, BELT)], NOSE0 - 0.2, center=True, t=1.0)
    column(m, 'paint', 0, HB, [(WS0 - 0.2, BELT), (14.0, BELT), (zd2, DECK), (27.4, DECK), (zl, LIP), (28.4, LIP)], YA - 0.1, center=True, t=1.0)
    # ── 앞 펜더 (바깥 띠 6.0~HB) ──
    zfe = ZF + 0.8 + (FEND - NOSE1) / T22
    za_ = WZF - C_
    ya_ = NOSE1 + (za_ - ZF - 0.8) * T22
    column(m, 'paint', 6.0, HB, [(ZF, NOSE0), (ZF + 0.8, NOSE1), (za_, ya_)], NOSE0 - 0.2, t=1.0)
    column(m, 'paint', 6.0, HB, [(za_, ya_), (zfe, FEND), (WS0 - 0.6, FEND)], YA - 0.05, cham=0.5, cham_in=0.45, t=1.0)
    # ── 꼬리 (모서리 45°, 덕테일은 가운데 기둥이 덮음) ──
    m.plan_plane('paint', (HHIP, 28.4), (HHIP - (ZR - 28.4), ZR), YS + 0.5, DECK, t=1.6)
    m.cbox('paint', HHIP - (ZR - 28.4), YS + 0.5, 28.2, DECK, ZR)
    column(m, 'paint', 0, HHIP - (ZR - 28.4), [(28.4, LIP), (ZR, LIP)], DECK - 0.2, center=True)
    # 뒷 엉덩이 어깨 둥글림
    m.cross_plane('paint', (HHIP, DECK - 0.55), (HHIP - 0.55, DECK), zd2, 28.4, t=0.45)
    m.cross_plane('paint', (HB, BELT - 0.5), (HB - 0.5, BELT), WS0, 14.0, t=0.45)
    # ── 보닛 파워 벌지 ──
    zb0 = -6.6
    m.side_plane('paint', 8 - 2.4, 8 + 2.4, (zb0, HOOD), (zb0 + 0.3 / T22, HOOD + 0.3), t=0.3)
    m.cbox('paint', 2.4, HOOD, zb0 + 0.3 / T22 - 0.05, HOOD + 0.3, zc + 0.6)
    # ── 유리 집 ──
    m.side_plane('glass', 8 - 7.6, 8 + 7.6, (WS0, BELT), (WS1, ROOF), t=0.45)
    m.cbox('roof', RH + 0.05, ROOF - 0.45, WS1 - 0.25, ROOF, RF1 + 0.25)
    m.side_plane('glass', 8 - RH, 8 + RH, (RF1, ROOF), (FB1, DECK), t=0.45)
    m.cbox('black', RH - 0.3, BELT, WS1 - 0.5, ROOF - 0.45, RF1 + 0.5)
    n = 4
    for k in range(n):
        y0 = BELT + (ROOF - BELT) * k / n
        y1 = BELT + (ROOF - BELT) * (k + 1) / n
        zs = WS0 + (y1 - BELT) / T22 - 0.25
        ze = RF1 + (ROOF - y1) / T22 + 0.25
        h0 = GH - (y0 - BELT) * T22
        m.cross_plane('glass', (h0, y0), (h0 - (y1 - y0) * T22, y1), zs, ze, t=0.4)
    m.side_plane('roof', 8 - 8.0, 8 - 6.9, (WS0 - 0.1, BELT), (WS1 - 0.1, ROOF), t=0.4, below=False, mirror=True)
    m.side_plane('roof', 8 - RH - 0.6, 8 - RH + 0.6, (RF1, ROOF), (FB1, DECK), t=0.4, below=False, mirror=True)
    # ── 등 · 디테일 ──
    m.side_plane('lamp', 8 - 8.6, 8 - 4.0, (ZF - 0.03, NOSE0 + 0.03), (ZF + 0.69, NOSE0 + 0.75), t=0.08, below=False, mirror=True)
    m.cbox('black', 7.4, YS + 0.05, ZF - 0.5, YS + 0.35, ZF + 1.6)
    m.pair('tail', 3.2, HHIP - (ZR - 28.4) - 0.05, 8.3, ZR - 0.25, 9.5, ZR + 0.08)
    m.box('tailbar', 8 - 3.2, 8.8, ZR - 0.2, 8 + 3.2, 9.1, ZR + 0.05)
    m.cbox('carbon', 6.6, YS, ZR - 3.0, YS + 0.45, ZR + 0.1)
    for fx in (-3.6, -1.2, 1.2, 3.6):
        m.box('carbon', 8 + fx - 0.12, YS + 0.45, ZR - 2.6, 8 + fx + 0.12, YS + 1.5, ZR + 0.1)
    for ex in (-5.6, -4.3, 4.3, 5.6):
        m.box('exhaust', 8 + ex - 0.5, YS + 0.6, ZR - 0.5, 8 + ex + 0.5, YS + 1.5, ZR + 0.3)
    m.pair('rocker', HB - 0.3, HB + 0.1, YS - 0.2, WZF + C_ + 0.2, YS + 0.7, WZR - C_ - 0.2)
    m.pair('paint', HB - 0.3, HB + 1.1, BELT + 0.45, WS0 + 1.4, BELT + 1.2, WS0 + 2.6)
    m.pair('black', HB - 0.5, HB, BELT, WS0 + 1.8, BELT + 0.5, WS0 + 2.3)
    m.pair('mirror_glass', HB - 0.25, HB + 1.05, BELT + 0.5, WS0 + 2.6, BELT + 1.15, WS0 + 2.65)
    return m


def make():
    from carskins import save
    m = build()
    ws = {'rim': (58, 60, 66), 'rim_d': (16, 16, 18), 'machined': (190, 194, 200), 'hub': (30, 30, 34), 'spokes': 5, 'split': True,
          'spoke_w': 0.075, 'lugs': 5, 'rim_r': R * 0.78, 'caliper': (210, 24, 28), 'disc': (120, 120, 124), 'tire': (26, 26, 28), 'sidewall': (30, 30, 33)}
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    kd = {'x0': 8 - HB, 'x1': 8 + HB, 'front_z': ZF, 'bumper_y': 3.4, 'spikes': 6,
          'hubs': [(8 - WH - TW / 2 - 0.2, R, WZF, -1), (8 + WH + TW / 2 + 0.2, R, WZF, 1), (8 - WH - TW / 2 - 0.2, R, WZR, -1), (8 + WH + TW / 2 + 0.2, R, WZR, 1)],
          'panels': [(4.0, 14.6, 3.0, 8.4), (15.4, 18.0, 3.0, 8.4)], 'windshield': (WS0 + 0.5, 9.4, 11.6), 'bar_y0': 2.0, 'bar_y1': 6.0}
    return save('lux_sport', m, 'lux_sport_wheel', R, TW, ws, wh, kd, 'skin_kit_lux_sport', 0.3, 4390)


if __name__ == '__main__':
    import carpreview, mrender
    from carlib import wheel
    from PIL import Image
    m = build()
    m.m.build('lux_sport_body', size=1024, seed=5)
    ws = {'rim': (58, 60, 66), 'rim_d': (16, 16, 18), 'machined': (190, 194, 200), 'hub': (30, 30, 34), 'spokes': 5, 'split': True,
          'spoke_w': 0.075, 'lugs': 5, 'rim_r': R * 0.78, 'caliper': (210, 24, 28), 'disc': (120, 120, 124), 'tire': (26, 26, 28), 'sidewall': (30, 30, 33)}
    wheel('lux_sport_wheel', R, TW, ws, seed=6)
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    mm = carpreview.combo('lux_sport_body', 'lux_sport_wheel', wh)
    ims = [mrender.render(mm, 270, 2, scale=19, size=1000, bg=(150, 168, 190, 255)).crop((0, 250, 1000, 750)),
           mrender.render(mm, 215, 18, scale=17, size=1000, bg=(150, 168, 190, 255)).crop((0, 200, 1000, 700)),
           mrender.render(mm, 35, 18, scale=17, size=1000, bg=(150, 168, 190, 255)).crop((0, 200, 1000, 700)),
           mrender.render(mm, 180, 8, scale=19, size=1000, bg=(150, 168, 190, 255)).crop((0, 250, 1000, 750))]
    o = Image.new('RGBA', (2000, 1000))
    for i, im in enumerate(ims):
        o.paste(im, ((i % 2) * 1000, (i // 2) * 500))
    o.save('/tmp/gt3.png')
