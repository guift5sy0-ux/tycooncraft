# v0.43.86 기본 승용차 5종을 곡면(OBJ) 메쉬로 다시 만듦 — 스킨과 같은 품질 (반사 셰이더 재질 · 실내 · 휠하우스 · 등 발광)
#   미니(해치백) · 세단 S · 프레스티지(고급 세단) · SUV · 픽업. 바퀴 · 좌석 위치는 예전 차와 같음 (물리 · 탑승 그대로)
# 실행: python3 tools/objcars3.py [mini car lux suv pickup]
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshbody import Spec, boxmesh
from meshcar import curve, lin, smoothstep
from interior import sweep, prism_zr

BLK = (16, 16, 18)
CLAD = (36, 36, 38)
GL = (12, 16, 22)
WHITE = (255, 250, 238)
RED = (255, 46, 36)


def slats(Y, n=4, a=(10, 10, 12), b=(42, 42, 46)):
    return ('matte', a) if int(Y * n) % 2 else ('matte', b)


def plate(ax, Y, y0):
    if abs(Y - (y0 + 0.6)) < 0.25 and int(ax * 3) % 2 == 0 and ax < 1.9:
        return ('matte', (30, 30, 34))
    return ('matte', (236, 236, 230))


def cab_from_seat(seat_x, seat_y, zf_blk, zr_blk, dash_h, rear=True):
    """예전 좌석 (블록 단위: x, 높이, 앞 z, 뒤 z) → 실내 치수 (모델 단위). 눈 = 좌석 높이×8 + 8.16"""
    f = seat_y * 8 + 0.56
    eye = seat_y * 8 + 8.16
    sz = 8 + zf_blk * 8 - 1.9
    return dict(floor=f, seat_x=seat_x * 8, seat_z=sz, rear_z=(8 + zr_blk * 8 - 1.9) if rear else None, dash_z=sz - 4.4, dash_y=eye - 2.9, dash_h=dash_h)


class Base(Spec):
    FRONT_OVERHANG = None
    # 유리집 (가운데 선 기준 z): 앞유리 · 뒷유리 · 옆창 [(z0, z1, 뒤끝 기울기)] · 유리집 끝
    ws0 = ws1 = 0.0
    rw = None
    win = []
    gh1 = 0.0
    seams, handles = [], []
    chrome_window = False
    chrome_belt = False
    pillar_black = True
    roof_color = None
    sunroof = None
    clad = None            # 이 높이 아래 검은 몰딩
    arch_trim = 0.0
    FZ, RZ = 1.2, 1.2      # 앞 · 뒤 얼굴로 칠할 깊이

    def color(self, X, Y, Z, n):
        ax = abs(X - 8)
        w, bt, tp = self.W(Z), self.belt(Z), self.top(Z)
        rh = min(self.Rh(Z), w - 1.0)
        nx, ny, nz = n
        if Y < self.yb(Z) + 0.12:
            return ('matte', BLK)
        if Z < self.ZF + self.FZ and nz < -0.25:
            r = self.front(ax, Y, Z, n, w)
            if r:
                return r
        if Z > self.ZR - self.RZ and nz > 0.25:
            r = self.rear(ax, Y, Z, n, w)
            if r:
                return r
        if Y > bt + 0.1 and self.ws0 - 0.6 < Z < self.gh1:
            r = self.glasshouse(ax, Y, Z, n, w, bt, tp, rh)
            if r:
                return r
        r = self.lower(ax, Y, Z, n, w, bt)
        if r:
            return r
        return ('paint', self.P)

    def glasshouse(self, ax, Y, Z, n, w, bt, tp, rh):
        yr = tp - self.crown(Z) - 0.3
        if ax > rh + 0.1:
            for z0, z1, sl in self.win:
                zz1 = z1 - sl * (Y - bt)
                if z0 < Z < zz1 and Y < yr:
                    if self.chrome_window and (Y > yr - 0.16 or Z < z0 + 0.12 or Z > zz1 - 0.12):
                        return ('chrome', (0, 0, 0))
                    return ('glass', GL)
            return ('trim', BLK) if self.pillar_black else ('paint', self.P)
        if self.ws0 < Z < self.ws1:
            return ('trim', BLK) if (ax > rh - 0.45 or Z < self.ws0 + 0.2) else ('glass', GL)
        if self.rw and self.rw[0] < Z < self.rw[1]:
            return ('trim', BLK) if (ax > rh - 0.5 or Z > self.rw[1] - 0.2) else ('glass', GL)
        if self.sunroof and self.sunroof[0] < Z < self.sunroof[1] and ax < self.sunroof[2]:
            if ax > self.sunroof[2] - 0.2 or Z < self.sunroof[0] + 0.2 or Z > self.sunroof[1] - 0.2:
                return ('trim', BLK)
            return ('glass', (8, 10, 14))
        return ('paint', self.roof_color or self.P)

    def lower(self, ax, Y, Z, n, w, bt):
        if self.clad is not None and Y < self.clad(Z):
            return ('trim', CLAD)
        if self.arch_trim:
            for wz, R, A in self.arches:
                d = math.hypot(Z - wz, Y - R)
                if A - 0.05 < d < A + self.arch_trim and Y > R - 0.5:
                    return ('trim', CLAD)
        if ax > w - 0.9:
            for gz in self.seams:
                if abs(Z - gz) < 0.06 and self.yb(Z) + 1.2 < Y < bt - 0.08:
                    return ('matte', self.P * 0.38)
            for hz in self.handles:
                if hz < Z < hz + 1.25 and abs(Y - (bt - 0.75)) < 0.13:
                    return ('chrome', (0, 0, 0)) if self.chrome_window else ('trim', BLK)
            if self.chrome_belt and abs(Y - (bt - 0.02)) < 0.07 and self.ws0 < Z < self.gh1:
                return ('chrome', (0, 0, 0))
        return None

    def front(self, ax, Y, Z, n, w):
        return None

    def rear(self, ax, Y, Z, n, w):
        return None

    def mirrors(self, m, z):
        for sg in (-1, 1):
            self.pod(m, 8 + sg * (self.W(z) - 0.5), None, self.belt(z) + 0.8, z, ry=0.5, rz=0.75, sg=sg)


# ═══════════════ 타이쿤 미니: 둥근 눈 해치백 · 민트 + 흰 지붕 ═══════════════
class Mini(Base):
    NAME, ITEM = 'mini', 'car_mini'
    P = np.array([118, 206, 186])
    WZF, WZR, R, WH, TW = -0.6, 16.4, 2.9, 6.65, 2.0
    ZF, ZR = -5.0, 20.6
    arches = [(-0.6, 2.9, 3.35), (16.4, 2.9, 3.35)]
    tuck, bulge, upper_power = 0.55, 0.16, 2.2
    fold_front, fold_back, nose_center = 0.9, 0.8, 0.42
    item_scale = 0.36
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (190, 194, 200), (214, 216, 220), None, 8, False, 0.05, False, 0.64
    cab = cab_from_seat(0.41, 0.2, 0.0, 0.72, 6.0)
    ws0, ws1 = -0.2, 6.9
    rw = (16.7, 19.6)
    win = [(0.5, 9.35, 0.0), (9.85, 15.6, 0.0), (15.9, 18.0, 0.9)]
    gh1 = 19.9
    seams, handles = [1.6, 9.6, 15.7], [7.4, 13.4]
    roof_color = (236, 238, 234)
    arch_trim = 0.35
    THEME = {'leather': (150, 152, 150), 'insert': (96, 180, 160), 'dashmid': (196, 198, 194), 'accent': (120, 210, 190), 'headliner': (196, 194, 188)}
    kit = {'x0': 8 - 7.9, 'x1': 8 + 7.9, 'front_z': -4.4, 'bumper_y': 3.0, 'spikes': 5, 'panels': [(1.9, 9.3, 7.4, 11.2), (9.9, 15.6, 7.4, 11.2)],
           'windshield': (0.1, 6.8, 12.0), 'bar_y0': 1.8, 'bar_y1': 5.6}

    def W(self, z):
        return curve(z, [(self.ZF, 6.5), (-4.0, 7.2), (-2.0, 7.55), (16.0, 7.6), (19.0, 7.35), (self.ZR, 6.9)])

    def top(self, z):
        return curve(z, [(self.ZF, 4.9), (-4.2, 5.9), (-2.4, 6.45), (-0.3, 6.8), (3.0, 9.4), (5.4, 11.55), (7.2, 12.3), (15.0, 12.35), (16.8, 12.05), (19.0, 10.0), (19.9, 8.6), (self.ZR, 8.0)])

    def belt(self, z):
        return curve(z, [(self.ZF, 4.7), (-4.0, 5.8), (-0.3, 6.65), (15.0, 7.2), (19.0, 7.5), (self.ZR, 7.1)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 4.4), (-0.3, 5.9), (6.6, 5.5), (15.4, 5.6), (self.ZR, 5.0)])

    def crown(self, z):
        return 0.22

    def yb(self, z):
        return lin(z, [(self.ZF, 2.3), (-3.8, 1.45), (19.4, 1.45), (self.ZR, 2.3)])

    def front(self, ax, Y, Z, n, w):
        d = math.hypot(ax - 5.05, Y - 5.35)                     # 둥근 전조등
        if d < 1.05:
            if d > 0.88:
                return ('chrome', (0, 0, 0))
            if d > 0.62:
                return ('drl', WHITE)
            return ('lens', (180, 196, 220)) if d > 0.3 else ('lens', (40, 44, 54))
        if 4.2 < Y < 5.4 and ax < 3.0:                            # 작은 웃는 그릴
            if abs(Y - 5.32) < 0.08 or abs(ax - 2.95) < 0.08:
                return ('chrome', (0, 0, 0))
            return slats(Y, 4)
        if abs(ax - 3.8) < 0.35 and 3.35 < Y < 3.75:
            return ('drl', (255, 160, 40))                       # 깜빡이
        if Y < 4.05:
            if ax < 1.9 and 2.4 < Y < 3.5:
                return plate(ax, Y, 2.4)
            if Y < 2.6:
                return slats(Y, 3)
            return ('trim', CLAD)
        return None

    def rear(self, ax, Y, Z, n, w):
        if w - 1.35 < ax < w - 0.25 and 6.0 < Y < 8.4:            # 세로 꼬리등
            if Y > 7.85 or ax > w - 0.5:
                return ('tail', RED)
            return ('lens', (110, 14, 16)) if Y > 6.5 else ('lens', (230, 230, 228))
        if Y < 4.3:
            if ax < 2.6 and 1.9 < Y < 2.4:
                return ('matte', (20, 20, 22))
            return ('trim', CLAD)
        if ax < 1.9 and 4.6 < Y < 5.8:
            return plate(ax, Y, 4.6)
        if ax < 0.5 and 6.4 < Y < 6.9:
            return ('chrome', (0, 0, 0))
        return None

    def extras(self, m):
        S = self.swatch
        self.mirrors(m, 0.9)
        prof = [(12.2, 17.0), (12.4, 17.25), (12.42, 18.2), (12.08, 18.95), (11.92, 18.8), (11.88, 17.9)]     # 지붕 끝 작은 날개 (흰색)
        self.extrude_x(m, S('lwhite'), prof, 8 - 5.6, 8 + 5.6)
        boxmesh(m, 'b', (8 + 3.6, 12.3, 15.2), (8 + 3.75, 13.9, 15.35), uv=S('black'))           # 안테나
        z1 = self.surf(4.6, 2.3) + 0.2
        self.tube_z(m, 8 + 4.6, 2.3, z1 - 1.2, z1, 0.32, S('chrome'), S('exin'), n=16, wall=0.07)
        z = self.surf(0.0, 3.0, back=False) - 0.2
        boxmesh(m, 'b', (8 - 0.2, 2.7, z), (8 + 0.2, 3.0, z + 0.4), uv=S('black'))


# ═══════════════ 타이쿤 S: 반듯한 4도어 세단 · 은청색 ═══════════════
class Sedan(Base):
    NAME, ITEM = 'car', 'car'
    P = np.array([72, 100, 134])
    WZF, WZR, R, WH, TW = -3.75, 19.75, 3.5, 7.75, 2.4
    ZF, ZR = -9.5, 26.4
    arches = [(-3.75, 3.5, 3.95), (19.75, 3.5, 3.95)]
    tuck, bulge, upper_power = 0.75, 0.2, 1.9
    fold_front, fold_back, nose_center = 0.7, 1.0, 0.4
    item_scale = 0.31
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (170, 174, 182), (212, 214, 220), (40, 40, 44), 5, True, 0.06, False, 0.7
    cab = cab_from_seat(0.4375, 0.4375, 0.15625, 0.84375, 7.6)
    ws0, ws1 = -0.2, 7.2
    rw = (16.6, 21.0)
    win = [(0.6, 11.6, 0.0), (12.2, 17.4, 0.0), (17.6, 19.4, 1.1)]
    gh1 = 21.2
    seams, handles = [1.9, 12.0, 21.0], [9.6, 19.0]
    chrome_window = True
    THEME = {'leather': (186, 166, 136), 'insert': (160, 140, 112), 'dashmid': (148, 134, 112), 'accent': (186, 190, 196), 'headliner': (196, 190, 178), 'dashlow': (58, 56, 54)}
    kit = {'x0': 8 - 9.1, 'x1': 8 + 9.1, 'front_z': -8.9, 'bumper_y': 3.2, 'spikes': 6, 'panels': [(2.4, 11.6, 9.0, 12.8), (12.2, 17.4, 9.0, 12.8)],
           'windshield': (0.1, 8.4, 13.4), 'bar_y0': 2.0, 'bar_y1': 6.4}

    def W(self, z):
        return curve(z, [(self.ZF, 7.8), (-8.4, 8.55), (-6.0, 8.85), (22.0, 8.9), (25.4, 8.6), (self.ZR, 8.1)])

    def top(self, z):
        return curve(z, [(self.ZF, 5.7), (-8.7, 6.9), (-4.0, 7.85), (-0.3, 8.4), (3.4, 11.4), (6.6, 13.25), (9.0, 13.6), (15.0, 13.5), (17.0, 13.05), (21.2, 9.95), (24.8, 9.75), (25.9, 9.3), (self.ZR, 8.7)])

    def belt(self, z):
        return curve(z, [(self.ZF, 5.8), (-8.4, 7.0), (-0.3, 8.35), (20.0, 8.95), (25.0, 9.2), (self.ZR, 8.8)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 5.2), (-0.3, 6.9), (7.0, 6.4), (15.0, 6.3), (21.0, 6.8), (self.ZR, 6.2)])

    def crown(self, z):
        return curve(z, [(self.ZF, 0.15), (-2, 0.3), (12, 0.35), (self.ZR, 0.2)])

    def yb(self, z):
        return lin(z, [(self.ZF, 2.4), (-8.2, 1.6), (25.0, 1.6), (self.ZR, 2.4)])

    def front(self, ax, Y, Z, n, w):
        if 5.4 < Y < 6.7 and 4.4 < ax < w - 0.3:                  # 가로로 긴 전조등 (위 LED 선 + 렌즈)
            if Y > 6.5 or ax < 4.6:
                return ('drl', WHITE)
            k = (ax - 4.6) % 1.7
            return ('lens', (176, 194, 220)) if (0.25 < k < 1.35 and Y > 5.65) else ('lens', (36, 40, 50))
        if 3.5 < Y < 6.3 and ax < 4.0:                            # 크롬 테 그릴
            if abs(ax - 3.92) < 0.1 or abs(Y - 6.22) < 0.09 or abs(Y - 3.58) < 0.09:
                return ('chrome', (0, 0, 0))
            if ax < 0.6 and 4.6 < Y < 5.4:
                return ('chrome', (0, 0, 0))
            return slats(Y, 3.6)
        if Y < 3.3:
            if ax < 1.9 and 2.15 < Y < 3.25:
                return plate(ax, Y, 2.15)
            if abs(ax - 5.6) < 0.7 and 2.2 < Y < 2.8:
                return ('lens', (200, 210, 220))                  # 안개등
            return slats(Y, 4) if ax < 5.0 else ('trim', BLK)
        return None

    def rear(self, ax, Y, Z, n, w):
        if 7.2 < Y < 8.7 and 2.4 < ax < w - 0.25:                 # ㄷ 자 꼬리등
            if Y > 8.5 or ax > w - 0.5 or (Y < 7.4 and ax > w - 2.0):
                return ('tail', RED)
            return ('lens', (96, 12, 14)) if ax > 4.4 else ('lens', (60, 10, 12))
        if abs(Y - 8.0) < 0.06 and ax < 2.4:
            return ('chrome', (0, 0, 0))
        if 5.2 < Y < 6.4 and ax < 1.9:
            return plate(ax, Y, 5.2)
        if Y < 3.4:
            return ('trim', BLK)
        return None

    def extras(self, m):
        S = self.swatch
        self.mirrors(m, 2.9)
        prof = [(9.72, 24.0), (9.98, 24.6), (9.98, 25.6), (9.7, 25.9), (9.62, 25.2)]                     # 트렁크 끝 립
        self.extrude_x(m, self.swatch_paint, prof, 8 - 6.4, 8 + 6.4)
        for sg in (-1, 1):
            z1 = self.surf(5.0, 2.6) + 0.25
            self.tube_z(m, 8 + sg * 5.0, 2.6, z1 - 1.3, z1, 0.34, S('chrome'), S('exin'), n=18, wall=0.08, sx=1.4)
        boxmesh(m, 'b', (8 + 4.2, 13.3, 17.6), (8 + 4.35, 14.5, 17.75), uv=S('black'))               # 안테나


# ═══════════════ 타이쿤 프레스티지: 길고 낮은 고급 세단 · 남색 + 크롬 ═══════════════
class Lux(Base):
    NAME, ITEM = 'lux', 'car_lux'
    P = np.array([40, 46, 66])
    WZF, WZR, R, WH, TW = -5.6, 22.0, 3.5, 8.85, 2.6
    ZF, ZR = -12.0, 29.0
    arches = [(-5.6, 3.5, 4.0), (22.0, 3.5, 4.0)]
    tuck, bulge, upper_power = 0.85, 0.22, 1.7
    fold_front, fold_back, nose_center = 0.75, 1.3, 0.42
    item_scale = 0.27
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (226, 230, 236), (240, 242, 246), (30, 30, 34), 10, False, 0.045, False, 0.74
    cab = cab_from_seat(0.45, 0.275, -0.14, 0.64, 8.8)
    ws0, ws1 = -2.4, 5.2
    rw = (13.4, 21.4)
    win = [(-1.6, 10.8, 0.0), (11.4, 17.0, 0.0), (17.2, 20.0, 1.7)]
    gh1 = 21.6
    seams, handles = [-1.9, 11.1, 21.6], [8.4, 14.8]
    chrome_window = True
    chrome_belt = True
    sunroof = (8.0, 12.4, 3.6)
    THEME = {'leather': (214, 198, 170), 'insert': (196, 178, 146), 'dashmid': (100, 62, 38), 'accent': (204, 186, 132), 'headliner': (206, 200, 188),
             'dashtop': (40, 36, 34), 'dashlow': (64, 58, 52), 'carpet': (52, 46, 40)}
    kit = {'x0': 8 - 10.5, 'x1': 8 + 10.5, 'front_z': -11.4, 'bumper_y': 3.0, 'spikes': 6, 'panels': [(0.6, 10.6, 8.4, 11.8), (11.6, 17.0, 8.4, 11.8)],
           'windshield': (-2.2, 7.7, 12.4), 'bar_y0': 1.8, 'bar_y1': 6.0}

    def W(self, z):
        return curve(z, [(self.ZF, 9.2), (-11.0, 9.9), (-8.0, 10.15), (22.0, 10.25), (27.0, 10.0), (self.ZR, 9.4)])

    def top(self, z):
        return curve(z, [(self.ZF, 5.6), (-11.2, 6.9), (-6.0, 7.85), (-2.6, 8.0), (1.0, 10.1), (4.8, 11.75), (7.6, 12.3), (12.8, 12.25), (15.0, 11.8), (21.6, 8.95), (26.6, 8.85), (28.2, 8.5), (self.ZR, 7.9)])

    def belt(self, z):
        return curve(z, [(self.ZF, 5.5), (-11.0, 6.8), (-2.6, 7.85), (20.0, 8.05), (27.0, 8.45), (self.ZR, 8.0)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 4.6), (-2.6, 7.6), (5.0, 7.1), (13.0, 6.9), (21.0, 7.5), (self.ZR, 6.8)])

    def crown(self, z):
        return curve(z, [(self.ZF, 0.15), (-4, 0.32), (12, 0.4), (self.ZR, 0.22)])

    def yb(self, z):
        return lin(z, [(self.ZF, 2.0), (-10.6, 1.5), (27.4, 1.5), (self.ZR, 2.2)])

    def front(self, ax, Y, Z, n, w):
        gw = 4.6 - (6.3 - Y) * 0.35
        if 3.9 < Y < 6.3 and ax < gw:                             # 넓은 사다리꼴 그릴 (가로 크롬 띠)
            if abs(ax - gw) < 0.13 or abs(Y - 6.2) < 0.1 or abs(Y - 4.0) < 0.1:
                return ('chrome', (0, 0, 0))
            return ('chrome', (0, 0, 0)) if (Y * 2.6) % 1 < 0.22 else ('matte', (8, 8, 10))
        if 5.6 < Y < 6.6 and 4.8 < ax < w - 0.35:                 # 가는 LED 눈썹 + 렌즈 2개
            if Y > 6.4 - (ax - 4.8) * 0.06:
                return ('drl', WHITE)
            k = (ax - 4.8) % 1.9
            return ('lens', (186, 200, 226)) if 0.3 < k < 1.5 else ('lens', (30, 34, 44))
        if Y < 4.1:
            if ax < 1.9 and 2.4 < Y < 3.5:
                return plate(ax, Y, 2.4)
            if abs(ax - 6.4) < 0.9 and 2.4 < Y < 3.0:
                return ('chrome', (0, 0, 0)) if abs(Y - 2.7) > 0.18 else ('drl', WHITE)
            if 1.8 < Y < 2.3 and ax < 6.0:
                return ('chrome', (0, 0, 0))
            return slats(Y, 5) if ax < 5.0 and Y < 3.9 else None
        return None

    def rear(self, ax, Y, Z, n, w):
        if abs(Y - 7.35) < 0.12 and ax < w - 0.3:                 # 전폭 LED 띠
            return ('tailbar', RED)
        if 6.6 < Y < 7.6 and w - 2.6 < ax < w - 0.3:
            return ('lens', (90, 12, 14))
        if abs(Y - 5.9) < 0.07 and ax < 4.8:
            return ('chrome', (0, 0, 0))
        if 4.4 < Y < 5.6 and ax < 1.9:
            return plate(ax, Y, 4.4)
        if Y < 3.1:
            return ('trim', BLK)
        return None

    def extras(self, m):
        S = self.swatch
        self.mirrors(m, 1.4)
        for sg in (-1, 1):                                                                             # 각진 크롬 배기구 2쌍
            for dx in (4.4, 5.6):
                z1 = self.surf(dx, 2.5) + 0.2
                boxmesh(m, 'b', (8 + sg * dx - 0.42, 2.2, z1 - 1.2), (8 + sg * dx + 0.42, 2.75, z1), uv=S('chrome'))
                boxmesh(m, 'b', (8 + sg * dx - 0.32, 2.28, z1 - 1.1), (8 + sg * dx + 0.32, 2.66, z1 + 0.02), uv=S('exin'))
        y = self.surf_top(0.0, 15.6) - 0.05                                                            # 샤크핀 안테나 (지붕 가운데)
        prof = [(y, 15.2), (y + 0.55, 15.9), (y + 0.6, 16.2), (y, 16.6)]
        self.extrude_x(m, S('black'), prof, 8 - 0.18, 8 + 0.18)


# ═══════════════ 타이쿤 X: 각진 SUV · 짙은 녹색 + 검은 몰딩 · 스페어 타이어 ═══════════════
class Suv(Base):
    NAME, ITEM = 'suv', 'suv'
    P = np.array([52, 92, 68])
    WZF, WZR, R, WH, TW = -4.0, 20.2, 3.9, 8.75, 2.8
    ZF, ZR = -10.6, 26.0
    arches = [(-4.0, 3.9, 4.5), (20.2, 3.9, 4.5)]
    tuck, bulge, upper_power = 0.35, 0.06, 1.2
    fold_front, fold_back, nose_center = 0.35, 0.35, 0.45
    item_scale = 0.27
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (60, 62, 68), (150, 154, 160), None, 6, False, 0.1, True, 0.6
    cab = cab_from_seat(0.45, 0.5, -0.19, 0.69, 8.6)
    ws0, ws1 = -0.2, 4.6
    rw = None
    win = [(0.5, 8.8, 0.0), (9.4, 16.4, 0.0), (16.9, 24.3, 0.2)]
    gh1 = 26.2
    seams, handles = [0.2, 9.1, 16.6], [6.8, 14.2]
    pillar_black = True
    arch_trim = 0.9
    THEME = {'leather': (40, 40, 42), 'insert': (74, 76, 80), 'dashmid': (92, 74, 56), 'accent': (204, 116, 44), 'headliner': (120, 120, 118)}
    kit = {'x0': 8 - 10.4, 'x1': 8 + 10.4, 'front_z': -10.0, 'bumper_y': 4.6, 'spikes': 6, 'panels': [(0.6, 8.8, 10.4, 14.4), (9.4, 16.4, 10.4, 14.4)],
           'windshield': (0.1, 10.0, 15.2), 'bar_y0': 3.6, 'bar_y1': 8.6}

    def clad(self, z):
        return 4.4

    def W(self, z):
        return lin(z, [(self.ZF, 9.2), (-10.0, 9.95), (self.ZR - 0.8, 10.05), (self.ZR, 9.5)])

    def top(self, z):
        return lin(z, [(self.ZF, 7.8), (-10.2, 8.7), (-6.0, 9.4), (-0.4, 9.95), (2.0, 12.9), (4.6, 15.0), (24.2, 15.05), (25.4, 14.6), (self.ZR, 14.0)])

    def belt(self, z):
        return lin(z, [(self.ZF, 7.6), (-10.0, 8.6), (-0.4, 9.75), (24.0, 10.2), (self.ZR, 10.0)])

    def Rh(self, z):
        return lin(z, [(self.ZF, 6.8), (-0.4, 8.1), (4.6, 7.7), (24.0, 7.7), (self.ZR, 7.4)])

    def crown(self, z):
        return 0.2

    def yb(self, z):
        return lin(z, [(self.ZF, 3.6), (-9.6, 2.7), (25.0, 2.7), (self.ZR, 3.6)])

    def glasshouse(self, ax, Y, Z, n, w, bt, tp, rh):
        if Z > 24.6 and ax < rh - 0.1 and Y < tp - 0.6 and n[2] > 0.3:          # 뒷문 유리 (세운 면)
            if Y < bt + 0.4 or ax > rh - 0.7 or Y > tp - 0.9:
                return ('trim', BLK)
            return ('glass', GL)
        return super().glasshouse(ax, Y, Z, n, w, bt, tp, rh)

    def front(self, ax, Y, Z, n, w):
        if 7.2 < Y < 8.7 and 5.2 < ax < w - 0.4:                  # 각진 전조등 (아래 LED 선 + 둥근 렌즈 2)
            if Y < 7.38 or ax < 5.38:
                return ('drl', WHITE)
            for cx in (6.2, 7.9):
                d = math.hypot(ax - cx, Y - 8.0)
                if d < 0.6:
                    return ('lens', (186, 200, 226)) if d < 0.45 else ('chrome', (0, 0, 0))
            return ('lens', (30, 34, 44))
        if 5.0 < Y < 8.7 and ax < 4.9:                            # 큰 가로 막대 그릴
            if abs(ax - 4.8) < 0.12 or abs(Y - 8.6) < 0.12 or abs(Y - 5.1) < 0.12:
                return ('chrome', (0, 0, 0))
            if int(Y * 1.6) % 2 == 0 and abs((Y * 1.6) % 1 - 0.5) < 0.22:
                return ('chrome', (0, 0, 0))
            return ('matte', (10, 10, 12))
        if Y < 5.0:
            if ax < 1.9 and 3.7 < Y < 4.8:
                return plate(ax, Y, 3.7)
            if abs(ax - 6.6) < 0.75 and 4.0 < Y < 4.6:
                return ('lens', (220, 224, 226))
            return ('trim', CLAD)
        return None

    def rear(self, ax, Y, Z, n, w):
        if w - 0.95 < ax < w - 0.2 and 9.2 < Y < 13.4:            # 세로 꼬리등 (뒤 기둥)
            return ('tail', RED) if (Y > 13.1 or Y < 9.5 or ax > w - 0.4) else ('lens', (96, 12, 14))
        if 5.8 < Y < 7.0 and ax < 1.9:
            return plate(ax, Y, 5.8)
        if Y < 4.8:
            return ('trim', CLAD)
        return None

    def extras(self, m):
        S = self.swatch
        self.mirrors(m, 1.2)
        for sg in (-1, 1):                                                                             # 루프레일 (기둥 받침)
            x = 8 + sg * 6.6
            yr = min(self.surf_top(6.6, zz) for zz in (4.6, 14.0, 24.0))
            boxmesh(m, 'b', (x - 0.26, yr + 0.35, 4.4), (x + 0.26, yr + 0.62, 24.0), uv=S('black'))
            for zz in (4.4, 14.0, 23.4):
                boxmesh(m, 'b', (x - 0.3, yr - 0.15, zz), (x + 0.3, yr + 0.62, zz + 0.6), uv=S('black'))
            boxmesh(m, 'b', (min(x, x + sg * 1.6), 2.9, 2.0), (max(x, x + sg * 1.6), 3.3, 15.0), uv=S('black'))   # 옆 발판
            boxmesh(m, 'b', (min(x, x + sg * 1.6), 3.3, 2.0), (max(x, x + sg * 1.6), 3.36, 15.0), uv=S('alu'))
        z = self.surf(0, 3.0, back=False)                                                            # 하부 보호판
        boxmesh(m, 'b', (8 - 4.6, 2.4, z - 0.15), (8 + 4.6, 3.2, z + 2.6), uv=S('alu'))
        # 뒷문 스페어 타이어 (z 축 고리) + 덮개 휠
        zt = self.surf(0, 10.5) + 0.05
        cx, cy, Rr = 8.0, 10.4, 3.0
        rows = []
        for i in range(37):
            a = 2 * math.pi * i / 36
            sec = [(Rr - 0.95, 0.0), (Rr - 0.6, -0.12), (Rr - 0.05, 0.0), (Rr, 0.4), (Rr, 1.2), (Rr - 0.05, 1.6), (Rr - 0.6, 1.72), (Rr - 0.95, 1.6)]
            rows.append([(cx + r * math.cos(a), cy + r * math.sin(a), zt + d) for r, d in sec])
        sweep(m, rows, lambda i, k: S('rimleather'), caps=False)
        prism_zr(m, cx, cy, zt + 0.1, zt + 1.55, Rr - 0.9, S('paint'), 28)
        prism_zr(m, cx, cy, zt + 1.5, zt + 1.62, 0.9, S('black'), 24)
        boxmesh(m, 'b', (cx - 0.5, cy - 0.12, zt - 0.2), (cx + 0.5, cy + 0.12, zt + 0.2), uv=S('black'))


# ═══════════════ 타이쿤 P: 더블캡 픽업 · 빨강 + 크롬 · 짐칸 · 롤바 ═══════════════
class Pickup(Base):
    NAME, ITEM = 'pickup', 'pickup'
    P = np.array([176, 30, 34])
    WZF, WZR, R, WH, TW = -5.6, 23.2, 3.9, 8.75, 2.8
    ZF, ZR = -12.4, 29.8
    CAB_END = 12.0
    BED_Y = 8.3
    ZDENSE = [(11.6, 12.8, 0.08), (29.0, 29.8, 0.05)]
    arches = [(-5.6, 3.9, 4.5), (23.2, 3.9, 4.5)]
    tuck, bulge, upper_power = 0.3, 0.05, 1.1
    fold_front, fold_back, nose_center = 0.3, 0.2, 0.45
    item_scale = 0.25
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (196, 198, 204), (220, 222, 226), None, 6, False, 0.11, True, 0.6
    cab = dict(cab_from_seat(0.45, 0.5, -0.49, 0.21, 8.6), interior_z1=11.6)
    ws0, ws1 = -2.6, 2.4
    win = [(-1.9, 6.6, 0.0), (7.2, 11.2, 0.0)]
    gh1 = 12.4
    seams, handles = [-2.2, 6.9, 11.85], [4.4, 10.0]
    arch_trim = 0.6
    THEME = {'leather': (56, 58, 62), 'insert': (140, 30, 32), 'dashmid': (76, 78, 82), 'accent': (186, 190, 196), 'headliner': (130, 130, 128)}
    kit = {'x0': 8 - 10.4, 'x1': 8 + 10.4, 'front_z': -11.8, 'bumper_y': 4.6, 'spikes': 6, 'panels': [(-1.8, 6.6, 11.4, 14.8), (7.2, 11.2, 11.4, 14.8)],
           'windshield': (-2.3, 10.8, 15.6), 'bar_y0': 3.6, 'bar_y1': 9.0}

    def W(self, z):
        return lin(z, [(self.ZF, 9.2), (-11.8, 9.95), (self.ZR - 0.5, 10.05), (self.ZR, 9.6)])

    def bed(self, z):
        return smoothstep(self.CAB_END - 0.05, self.CAB_END + 0.35, z)

    def top(self, z):
        cab = lin(z, [(self.ZF, 8.4), (-11.8, 9.6), (-7.0, 10.45), (-2.9, 10.95), (0.0, 13.6), (2.4, 15.35), (11.2, 15.4), (11.9, 15.1), (self.ZR, 15.1)])
        return cab * (1 - self.bed(z)) + self.BED_Y * self.bed(z)

    def belt(self, z):
        return lin(z, [(self.ZF, 8.2), (-11.8, 9.6), (-2.9, 10.85), (12.0, 11.25), (self.ZR, 11.45)])

    def Rh(self, z):
        cab = lin(z, [(self.ZF, 7.0), (-2.9, 8.4), (2.4, 7.8), (11.2, 7.8), (self.ZR, 7.8)])
        return cab * (1 - self.bed(z)) + 30.0 * self.bed(z)

    def crown(self, z):
        return 0.25 * (1 - self.bed(z))

    def yb(self, z):
        return lin(z, [(self.ZF, 3.8), (-11.4, 2.8), (29.0, 2.8), (self.ZR, 3.8)])

    def glasshouse(self, ax, Y, Z, n, w, bt, tp, rh):
        if self.CAB_END - 0.6 < Z < self.CAB_END + 0.3 and n[2] > 0.5 and ax < 5.6 and bt + 0.5 < Y < 14.6:   # 운전석 뒤 유리
            return ('trim', BLK) if (ax > 5.3 or Y < bt + 0.8 or Y > 14.3) else ('glass', GL)
        return super().glasshouse(ax, Y, Z, n, w, bt, tp, rh)

    def lower(self, ax, Y, Z, n, w, bt):
        if Z > self.CAB_END + 0.25:                               # 짐칸 바닥 · 안쪽 벽 (고무 깔개 골)
            if n[1] > 0.6 and ax < w - 1.05 and Y < self.BED_Y + 0.3:
                return ('trim', (30, 30, 32)) if int(ax * 1.2) % 2 else ('trim', (44, 44, 47))
            if ax < w - 0.85 and Y < bt - 0.3:
                return ('trim', (34, 34, 36))
            if Y > bt - 0.32 and n[1] > 0.3:
                return ('trim', BLK)                              # 짐칸 난간 덮개
        return super().lower(ax, Y, Z, n, w, bt)

    def front(self, ax, Y, Z, n, w):
        if 7.6 < Y < 9.6 and 5.6 < ax < w - 0.3:                  # 각진 전조등 + C 자 LED
            if Y > 9.4 or Y < 7.8 or ax < 5.8:
                return ('drl', WHITE)
            d = math.hypot(ax - 7.1, Y - 8.7)
            if d < 0.62:
                return ('lens', (186, 200, 226)) if d < 0.48 else ('chrome', (0, 0, 0))
            return ('lens', (30, 34, 44))
        if 5.2 < Y < 9.7 and ax < 5.3:                            # 큰 크롬 그릴 (가로 두 칸 · 굵은 띠)
            if abs(ax - 5.18) < 0.14 or abs(Y - 9.58) < 0.14 or abs(Y - 5.32) < 0.14 or abs(Y - 7.45) < 0.2:
                return ('chrome', (0, 0, 0))
            if abs(ax - 2.6) < 0.08:
                return ('chrome', (0, 0, 0))
            return slats(Y, 3.2, (8, 8, 10), (30, 30, 34))
        if Y < 5.2:
            if ax < 1.9 and 3.6 < Y < 4.7:
                return plate(ax, Y, 3.6)
            return ('chrome', (0, 0, 0)) if Y > 3.6 else ('trim', BLK)
        return None

    def rear(self, ax, Y, Z, n, w):
        if w - 1.0 < ax < w - 0.2 and 7.2 < Y < 11.0:             # 세로 꼬리등
            return ('tail', RED) if (Y > 10.7 or Y < 7.5 or ax > w - 0.45) else ('lens', (96, 12, 14))
        if Y < 5.4:
            return ('chrome', (0, 0, 0)) if Y > 3.9 else ('trim', BLK)
        return ('paint', self.P)

    def extras(self, m):
        S = self.swatch
        self.mirrors(m, -1.4)
        w = self.W(self.ZR - 0.4) - 0.95
        bt = self.belt(self.ZR - 0.4)
        # 뒷문 (테일게이트): 차체색 판 + 손잡이 + 엠블럼 띠 + 번호판
        zt0, zt1 = self.ZR - 0.75, self.ZR + 0.2
        boxmesh(m, 'b', (8 - w, self.BED_Y - 1.2, zt0), (8 + w, bt - 0.15, zt1), uv=self.swatch_paint)
        boxmesh(m, 'b', (8 - w + 0.05, bt - 0.2, zt0), (8 + w - 0.05, bt - 0.05, zt1), uv=S('black'))
        boxmesh(m, 'b', (8 - 0.8, bt - 1.0, zt1 - 0.05), (8 + 0.8, bt - 0.7, zt1 + 0.05), uv=S('black'))
        boxmesh(m, 'b', (8 - 3.0, 8.9, zt1 - 0.05), (8 + 3.0, 9.05, zt1 + 0.03), uv=S('chrome'))
        boxmesh(m, 'b', (8 - 1.9, 6.0, self.ZR - 0.06), (8 + 1.9, 7.2, self.ZR + 0.05), uv=S('lwhite'))
        boxmesh(m, 'b', (8 - 1.5, 6.5, self.ZR + 0.05), (8 + 1.5, 6.7, self.ZR + 0.07), uv=S('black'))
        boxmesh(m, 'b', (8 - 2.6, 5.0, self.ZR - 0.2), (8 + 2.6, 5.35, self.ZR + 0.6), uv=S('alu'))       # 뒤 범퍼 발판
        # 롤바 + 라이트바 (운전석 뒤 짐칸)
        zr = self.CAB_END + 0.7
        for sg in (-1, 1):
            x = 8 + sg * (w - 0.3)
            boxmesh(m, 'b', (x - 0.3, self.belt(zr) - 0.1, zr), (x + 0.3, 16.0, zr + 0.6), uv=S('black'))
        boxmesh(m, 'b', (8 - w, 15.8, zr - 0.05), (8 + w, 16.4, zr + 0.65), uv=S('black'))
        for k in range(4):
            x = 8 - 4.2 + k * 2.8
            boxmesh(m, 'b', (x - 0.75, 16.4, zr - 0.15), (x + 0.75, 17.2, zr + 0.55), uv=S('black'))
            boxmesh(m, 'b', (x - 0.6, 16.5, zr - 0.18), (x + 0.6, 17.1, zr - 0.12), uv=S('lwhite'))
        for sg in (-1, 1):                                                                             # 옆 발판 · 견인고리
            x = 8 + sg * 9.0
            boxmesh(m, 'b', (min(x, x + sg * 1.7), 3.2, -1.8), (max(x, x + sg * 1.7), 3.6, 11.4), uv=S('black'))
            boxmesh(m, 'b', (min(x, x + sg * 1.7), 3.6, -1.8), (max(x, x + sg * 1.7), 3.66, 11.4), uv=S('alu'))
            z = self.surf(3.8, 3.4, back=False) - 0.3
            boxmesh(m, 'b', (8 + sg * 3.8 - 0.25, 3.2, z), (8 + sg * 3.8 + 0.25, 3.6, z + 0.5), uv=S('red'))


CARS = {'mini': Mini, 'car': Sedan, 'lux': Lux, 'suv': Suv, 'pickup': Pickup}

if __name__ == '__main__':
    for nm in (sys.argv[1:] or list(CARS)):
        c = CARS[nm]()
        print(nm, c.make())
