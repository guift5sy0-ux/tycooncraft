# v0.43.73 미드십 슈퍼카 (프레스티지 스킨, 오리지널 디자인) — 곡면 로프트 OBJ
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshcar import Mesh, Loft, lathe, disc, boxmesh, curve, lin, smoothstep
from PIL import Image

NAME = 'lux_sport'
P = np.array([236, 108, 16])          # 메탈릭 오렌지
CARB = np.array([26, 26, 30])
WZF, WZR, R, WH, TW = -5.6, 22.0, 3.5, 8.75, 3.0
ZF, ZR = -16.0, 32.0
YB = 1.25


def W(z):
    return curve(z, [(ZF, 8.9), (-15.0, 9.3), (-13.0, 9.6), (-5.6, 10.05), (2.0, 9.6), (8.0, 9.25), (15.0, 9.9), (22.0, 10.45), (28.0, 10.2), (31.0, 9.7), (ZR, 9.3)])


def top(z):     # 가운데 윗선 (보닛 → 앞유리 → 지붕 → 엔진 덮개 → 덕테일)
    return curve(z, [(ZF, 3.3), (-15.0, 3.75), (-10.0, 5.2), (-4.0, 6.2), (-1.2, 6.95), (8.6, 11.0), (11.0, 11.25), (13.2, 11.05), (20.0, 9.95), (28.2, 9.0), (30.9, 9.3), (ZR, 9.2)])


def belt(z):    # 바깥 어깨 높이 (앞 펜더 마루 → 문 → 뒤 엉덩이)
    return curve(z, [(ZF, 3.4), (-14.6, 4.6), (-10.0, 6.9), (-5.6, 8.1), (-1.6, 7.8), (1.0, 7.3), (4.0, 7.05), (10.0, 7.3), (16.0, 8.7), (22.0, 9.45), (28.0, 9.25), (31.0, 9.1), (ZR, 9.0)])


def Rh(z):      # 윗면(가운데) 반폭: 보닛 넓게 · 캐노피 좁게 · 엔진 덮개 넓게
    return curve(z, [(ZF, 3.0), (-13.0, 6.6), (-3.0, 7.0), (-1.2, 7.1), (8.6, 5.5), (13.2, 5.6), (17.0, 7.0), (24.0, 7.6), (ZR, 5.5)])


def crown(z):
    return curve(z, [(ZF, 0.05), (-12, 0.35), (-1.2, 0.3), (8.6, 0.45), (13.2, 0.45), (20, 0.35), (ZR, 0.1)])


def arch(z):
    for wz, A in ((WZF, R + 0.38), (WZR, R + 0.42)):
        d = abs(z - wz)
        if d < A:
            return R + math.sqrt(A * A - d * d)
    return None


def yb(z):
    return lin(z, [(ZF, 1.1), (-13.0, 1.0), (29.0, 1.2), (ZR, 2.4)])


def intake(z, y):
    """뒷바퀴 앞 옆구리 흡기구 (안으로 파임)"""
    a = smoothstep(10.6, 12.6, z) * (1 - smoothstep(16.6, 18.2, z))
    b = smoothstep(3.4, 4.4, y) * (1 - smoothstep(6.6, 7.6, y))
    return 1.7 * a * b


def section(z):
    w, bt, tp = W(z), belt(z), top(z)
    y0 = yb(z)
    ya = arch(z)
    xin = min(WH - TW / 2 - 0.45, w - 0.8)
    yA = max(y0, ya) if ya else y0
    pts = [(0.0, y0), (xin, y0), (xin, yA), (w - 0.7, yA), (w - 0.18, yA + 0.45)]
    lo, hi = y0 + 0.9, bt - 0.75
    for k in range(7):
        y = lo + (hi - lo) * k / 6
        y = max(y, yA + 0.85 + 0.03 * k) if ya else y
        y = min(y, bt - 0.4)
        t = (y - lo) / max(0.1, hi - lo)
        x = w - 0.12 - (0.9 * (1 - t) ** 2.2 if t < 0.5 else 0.25 * (2 * t - 1) ** 2) - intake(z, y)
        pts.append((x, y))
    pts.append((w - 0.3, bt - 0.25))
    pts.append((w - 0.8, bt))
    # 위 옆 (어깨 → 윗면 가장자리): 캐노피 구간에선 옆유리 (텀블홈)
    rh = min(Rh(z), w - 1.0)
    ys = tp - crown(z)
    for k in range(1, 6):
        t = k / 6
        x = (w - 0.8) + (rh - (w - 0.8)) * t
        y = bt + (ys - bt) * (1 - (1 - t) ** 1.6) if ys > bt else bt + (ys - bt) * t ** 0.7
        pts.append((x, y))
    pts.append((rh, ys))
    for k in range(1, 5):
        t = k / 4
        pts.append((rh * (1 - t), ys + crown(z) * math.sin(t * math.pi / 2)))
    # 앞·뒤 끝: 단면을 가운데로 접어 곡면 얼굴을 만듦 (평평한 마개 대신)
    f = max(1 - smoothstep(ZF, ZF + 0.55, z), smoothstep(ZR - 1.5, ZR, z))
    if f > 0:
        yc = (y0 + tp) / 2 if z > 0 else y0 + (tp - y0) * 0.35
        k = 0.985 * f
        pts = [(x * (1 - k), yc + (y - yc) * (1 - k)) for (x, y) in pts]
    return pts


def zsamples():
    zs = []
    z = ZF
    while z < ZR - 1e-6:
        zs.append(z)
        step = 0.08 if z < ZF + 0.7 else 0.12 if (z < ZF + 1.3 or z > ZR - 1.7) else (0.25 if (z < ZF + 3 or z > ZR - 3) else 0.5)
        z += step
    zs.append(ZR)
    return zs


# ───────── 칠하기 ─────────
def color(X, Y, Z, n):
    ax = abs(X - 8)
    w, bt, tp = W(Z), belt(Z), top(Z)
    rh = min(Rh(Z), w - 1.0)
    nx, ny, nz = n
    # 아래 · 문턱 · 립 (카본)
    if Y < yb(Z) + 0.15 or (Y < 2.5 and ax > w - 1.2 and -9 < Z < 18):
        return CARB
    # 유리 (앞유리 · 옆유리) — 어깨 위, 캐노피 구간
    if -1.1 < Z < 18.8 and Y > bt + 0.12:
        side = ax > rh + 0.15
        if side:
            # 옆유리 모양: 위는 지붕선 아래, 뒤 끝은 비스듬히
            if 1.6 < Z < 14.6 - (Y - bt) * 0.55 and Y < tp - crown(Z) - 0.25:
                return np.array([18, 22, 30]) if (int(Z * 0.7 + Y) % 6) else np.array([46, 56, 72])
            return CARB                                   # 검은 기둥
        if Z < 8.4:                                       # 앞유리
            if ax > rh - 0.45:
                return CARB
            return np.array([18, 22, 30]) if (int(X * 0.4 + Z * 0.6) % 7) else np.array([52, 62, 80])
        if Z > 13.6:                                      # 엔진룸 유리 + 루버
            if ax < 4.6 and Z < 22.5:
                return np.array([20, 20, 24]) if int(Z * 1.6) % 2 else np.array([44, 44, 50])
        return CARB if Z < 13.6 else P                   # 지붕: 카본
    # 엔진 덮개 루버 (캐노피 뒤 ~ 꼬리 앞)
    if 18.8 <= Z < 25.0 and ny > 0.6 and ax < 4.4:
        return np.array([20, 20, 24]) if int(Z * 1.6) % 2 else P * 0.75
    # 옆 흡기구 (파인 곳)
    if intake(Z, Y) > 0.4:
        if int(Y * 2.6) % 2 == 0:
            return np.array([10, 10, 12])
        return np.array([34, 34, 38])
    # 앞 얼굴: 낮은 쐐기 코 · 가는 전조등 (코 윗면 바깥쪽) · 아래 흡기구
    if Z < ZF + 1.8 and 3.8 < ax < w - 0.4 and ny > 0.3:       # 코 윗면 앞 가장자리: 가는 LED 띠
        zl = ZF + 0.75 + (ax - 3.8) * 0.16
        if zl - 0.5 < Z < zl + 0.12:
            if Z > zl - 0.1:
                return np.array([255, 250, 238])
            return np.array([24, 28, 36]) if int(ax * 2.2) % 4 else np.array([150, 172, 206])
    if Z < ZF + 0.6 and nz < -0.3:
        if Y < 2.9:
            if ax < 3.2 or 4.0 < ax < 8.2:
                return np.array([12, 12, 14]) if int(Y * 4) % 2 else np.array([34, 34, 38])
    # 뒤 얼굴: 가로 두 줄 꼬리등 · 디퓨저 · 머플러 · 번호판
    if Z > ZR - 1.7 and nz > 0.35:
        if 2.0 < ax < 8.9 and 7.35 < Y < 8.35:
            return np.array([255, 52, 40]) if (Y > 7.85 or ax > 8.3) else np.array([110, 14, 18])
        if ax < 2.0 and 7.8 < Y < 8.1:
            return np.array([255, 52, 40])
        if Y < 3.9:
            if ax < 1.6 and 2.4 < Y < 3.6:
                return np.array([170, 170, 176]) if abs(ax - 0.8) > 0.35 else np.array([20, 18, 16])
            return CARB
        if 4.4 < Y < 5.6 and ax < 2.4:
            return np.array([236, 236, 230]) if abs(Y - 5.0) > 0.25 or int(X * 3) % 2 else np.array([30, 30, 34])
    # 문 틈 · 손잡이 홈
    if ax > w - 1.0 and 2.4 < Y < bt - 0.1:
        if abs(Z - 1.9) < 0.07 or abs(Z - 12.4) < 0.07:
            return P * 0.45
    # 차체: 메탈릭 (위는 살짝 밝게)
    lit = 0.92 + 0.12 * max(0.0, ny)
    return np.clip(P * lit, 0, 255)


def tex_wheel():
    """바퀴 텍스처: 왼쪽 반 = 타이어 (트레드), 오른쪽 반 = 휠 (극좌표 Y 스포크)"""
    S = 512
    img = np.zeros((S, S, 3), dtype=np.uint8)
    for y in range(S):
        for x in range(S // 2):
            u, v = x / (S // 2), y / S
            c = (24, 24, 26)
            if 0.3 < v < 0.7:   # 트레드
                if (int(u * 120) % 3 == 0) or abs(v - 0.5) < 0.012 or abs(v - 0.38) < 0.008 or abs(v - 0.62) < 0.008:
                    c = (14, 14, 15)
                else:
                    c = (30, 30, 32)
            img[y, x] = c
    cx, cy, rr = 0.75 * S, 0.5 * S, 0.5 * S * 0.5
    for y in range(S):
        for x in range(S // 2, S):
            dx, dy = (x - cx) / rr, (y - cy) / rr
            d = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            c = (16, 16, 18)
            if d > 0.97:
                c = (60, 62, 68)
            elif d < 0.17:
                c = (40, 40, 44) if d > 0.1 else (236, 108, 16)
            else:
                k = (a / (2 * math.pi) * 5) % 1
                w = 0.06 * (1.2 - 0.5 * d)
                if abs(k - 0.5 + 0.09) < w or abs(k - 0.5 - 0.09) < w or (d < 0.45 and abs(k - 0.5) < w * 1.6):
                    c = (70, 72, 78) if d < 0.85 else (190, 194, 200)
                elif 0.45 < d < 0.82 and math.pi * 0.15 < (a % (2 * math.pi)) < math.pi * 0.55:
                    c = (230, 110, 20)       # 캘리퍼
                elif d > 0.4:
                    c = (110, 110, 116) if (int(d * 30) + int(a * 20)) % 5 else (40, 40, 44)   # 구멍 뚫린 디스크
            img[y, x] = c
    Image.fromarray(img).save(os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft', 'textures', 'item', 'vehicle', NAME + '_wheeltex.png'))


def wheel():
    m = Mesh()
    hw = TW / 2
    rim = R * 0.74
    # 타이어 (UV 왼쪽 반)
    prof = [(-hw + 0.05, rim), (-hw, rim + 0.25), (-hw, R - 0.45), (-hw + 0.15, R - 0.15), (-hw + 0.45, R), (hw - 0.45, R), (hw - 0.15, R - 0.15), (hw, R - 0.45), (hw, rim + 0.25), (hw - 0.05, rim)]
    lathe(m, 'w', [(x, r) for x, r in prof], n=40, uvv=(0.0, 1.0))
    for t in m.vt:
        pass
    m.vt = [(u * 0.5, v) for (u, v) in m.vt]
    # 림 테 · 휠 면 (양쪽, 오목하게)
    k0 = len(m.vt)
    lathe(m, 'w', [(hw - 0.05, rim), (hw - 0.3, rim - 0.12), (hw - 0.8, rim - 0.12)], n=40, uvv=(0.97, 0.99))
    lathe(m, 'w', [(-hw + 0.8, rim - 0.12), (-hw + 0.3, rim - 0.12), (-hw + 0.05, rim)], n=40, uvv=(0.97, 0.99))
    m.vt[k0:] = [(0.75, 0.5 + 0.25 * 0.99)] * (len(m.vt) - k0)
    k1 = len(m.vt)
    lathe(m, 'w', [(hw - 0.05, rim), (-hw + 0.05, rim)], n=40)      # 림 안쪽 통 (바퀴 속이 비쳐 보이지 않게)
    lathe(m, 'w', [(-hw + 0.05, rim), (hw - 0.05, rim)], n=40)
    m.vt[k1:] = [(0.05, 0.1)] * (len(m.vt) - k1)
    k = len(m.vt)
    disc(m, 'w', hw - 0.75, rim - 0.1, n=40, facing=1, uvc=(0.75, 0.5), uvr=0.25 * 0.97)
    disc(m, 'w', -hw + 0.75, rim - 0.1, n=40, facing=-1, uvc=(0.75, 0.5), uvr=0.25 * 0.97)
    # 림 테 UV → 휠 텍스처 바깥 링
    m.write(NAME + '_wheel', {'w': (NAME + '_wheeltex', False)})


def body():
    zs = zsamples()
    grid = []
    for z in zs:
        grid.append([(h, y, z) for (h, y) in section(z)])
    L = Loft(grid)
    m = Mesh()
    L.emit(m, 'b', cap_front=False, cap_back=False)
    from meshcar import boxmesh
    for sg in (-1, 1):   # 사이드 미러 (문 앞쪽, 몸색 + 아래 검정)
        x0 = 8 + sg * (W(1.6) - 0.9)
        x1 = 8 + sg * (W(1.6) + 1.1)
        boxmesh(m, 'b', (min(x0, x1), belt(1.6) + 0.5, 1.0), (max(x0, x1), belt(1.6) + 1.2, 2.1), uv=(0.30, 0.55))
        x2 = 8 + sg * (W(1.6) - 0.5)
        boxmesh(m, 'b', (min(x0, x2), belt(1.6), 1.4), (max(x0, x2), belt(1.6) + 0.55, 1.8), uv=(0.30, 0.02))
    m.write(NAME + '_body', {'b': (NAME + '_bodytex', False)})
    L.paint_texture(NAME + '_bodytex', 1024, 512, color)
    return L


def make():
    from meshcar import item_obj, display
    from carlib import kits
    body()
    tex_wheel()
    wheel()
    wh = [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)]
    kits(NAME, {'x0': 8 - 9.4, 'x1': 8 + 9.4, 'front_z': ZF + 1.0, 'bumper_y': 3.0, 'spikes': 6,
                'hubs': [(8 - WH - TW / 2 - 0.2, R, WZF, -1), (8 + WH + TW / 2 + 0.2, R, WZF, 1), (8 - WH - TW / 2 - 0.2, R, WZR, -1), (8 + WH + TW / 2 + 0.2, R, WZR, 1)],
                'panels': [(2.4, 12.0, 2.6, 6.8), (12.6, 17.0, 2.6, 6.8)], 'windshield': (1.0, 7.6, 10.4), 'bar_y0': 1.8, 'bar_y1': 4.6}, zs=4.0)
    item_obj('skin_kit_lux_sport', NAME + '_body', NAME + '_wheel', wh, display(0.28))
    return wh


if __name__ == '__main__':
    make()
    import objview
    objview.car(NAME + '_body', NAME + '_wheel', [(8 - WH, R, WZF), (8 + WH, R, WZF), (8 - WH, R, WZR), (8 + WH, R, WZR)], '/tmp/sc.png', scale=14)
