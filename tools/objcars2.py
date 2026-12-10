# v0.43.74 곡면 세단 스킨 4종 — 재질(광택 도장 · 반투명 유리 · 크롬 · 렌즈 · 발광 등) + 실내 + 휠하우스 + 미러
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshbody import Spec, boxmesh
from meshcar import curve, lin, smoothstep

BLK = (16, 16, 18)
CARB = (24, 24, 28)
CLAD = (38, 38, 40)
GL = (12, 16, 22)
WHITE = (255, 250, 238)
RED = (255, 46, 36)


def slats(Y, n=4):
    return ('matte', (10, 10, 12)) if int(Y * n) % 2 else ('matte', (40, 40, 44))


def plate(X, Y, y0):
    if abs(Y - (y0 + 0.6)) < 0.25 and int(X * 3) % 2 == 0 and abs(X - 8) < 2.0:
        return ('matte', (30, 30, 34))
    return ('matte', (236, 236, 230))


# ═══════════════ 미드십 슈퍼카 (프레스티지, 오리지널) ═══════════════
class Super(Spec):
    NAME, ITEM = 'lux_sport', 'skin_kit_lux_sport'
    P = np.array([226, 100, 14])
    WZF, WZR, R, WH, TW = -5.6, 22.0, 3.5, 8.75, 3.0
    ZF, ZR = -16.0, 32.0
    arches = [(-5.6, 3.5, 3.88), (22.0, 3.5, 3.92)]
    tuck, bulge, upper_power = 0.9, 0.25, 1.6
    fold_front, fold_back, nose_center = 0.55, 1.5, 0.35
    item_scale = 0.27
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (60, 62, 68), (186, 190, 196), (230, 110, 20), 5, True, 0.06, False, 0.74
    cab = dict(floor=1.6, seat_x=3.6, seat_z=5.0, rear_z=None, dash_z=0.6, dash_y=6.2, dash_h=7.2)
    kit = {'x0': 8 - 9.4, 'x1': 8 + 9.4, 'front_z': -15.0, 'bumper_y': 3.0, 'spikes': 6, 'panels': [(2.4, 12.0, 2.6, 6.8), (12.6, 17.0, 2.6, 6.8)],
           'windshield': (1.0, 7.6, 10.4), 'bar_y0': 1.8, 'bar_y1': 4.6}

    def W(self, z):
        return curve(z, [(self.ZF, 8.9), (-15.0, 9.3), (-13.0, 9.6), (-5.6, 10.05), (2.0, 9.6), (8.0, 9.25), (15.0, 9.9), (22.0, 10.45), (28.0, 10.2), (31.0, 9.7), (self.ZR, 9.3)])

    def top(self, z):
        return curve(z, [(self.ZF, 3.3), (-15.0, 3.75), (-10.0, 5.2), (-4.0, 6.2), (-1.2, 6.95), (8.6, 11.0), (11.0, 11.25), (13.2, 11.05), (20.0, 9.95), (28.2, 9.0), (30.9, 9.3), (self.ZR, 9.2)])

    def belt(self, z):
        return curve(z, [(self.ZF, 3.4), (-14.6, 4.6), (-10.0, 6.9), (-5.6, 8.1), (-1.6, 7.8), (1.0, 7.3), (4.0, 7.05), (10.0, 7.3), (16.0, 8.7), (22.0, 9.45), (28.0, 9.25), (31.0, 9.1), (self.ZR, 9.0)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 3.0), (-13.0, 6.6), (-3.0, 7.0), (-1.2, 7.1), (8.6, 5.5), (13.2, 5.6), (17.0, 7.0), (24.0, 7.6), (self.ZR, 5.5)])

    def crown(self, z):
        return curve(z, [(self.ZF, 0.05), (-12, 0.35), (-1.2, 0.3), (8.6, 0.45), (13.2, 0.45), (20, 0.35), (self.ZR, 0.1)])

    def yb(self, z):
        return lin(z, [(self.ZF, 1.1), (-13.0, 1.0), (29.0, 1.2), (self.ZR, 2.4)])

    def intake(self, z, y):
        a = smoothstep(10.6, 12.6, z) * (1 - smoothstep(16.6, 18.2, z))
        b = smoothstep(3.4, 4.4, y) * (1 - smoothstep(6.6, 7.6, y))
        return 1.7 * a * b

    def color(self, X, Y, Z, n):
        ax = abs(X - 8)
        w, bt, tp = self.W(Z), self.belt(Z), self.top(Z)
        rh = min(self.Rh(Z), w - 1.0)
        nx, ny, nz = n
        if Y < self.yb(Z) + 0.15:
            return ('matte', CARB)
        if Y < 2.5 and ax > w - 1.2 and -9 < Z < 18:
            return ('trim', CARB)
        if Z < self.ZF + 1.8 and 3.8 < ax < w - 0.4 and ny > 0.3:            # 코 윗면 LED 띠
            zl = self.ZF + 0.75 + (ax - 3.8) * 0.16
            if zl - 0.5 < Z < zl + 0.12:
                if Z > zl - 0.1:
                    return ('drl', WHITE)
                return ('lens', (24, 28, 36)) if int(ax * 2.2) % 4 else ('lens', (170, 190, 220))
        if Z < self.ZF + 0.6 and nz < -0.3 and Y < 2.9 and (ax < 3.2 or 4.0 < ax < 8.2):
            return slats(Y)
        if Z > self.ZR - 1.7 and nz > 0.35:                                   # 뒤 얼굴
            if 2.0 < ax < 8.9 and 7.35 < Y < 8.35:
                return ('tail', RED) if (Y > 7.85 or ax > 8.3) else ('lens', (90, 10, 14))
            if ax < 2.0 and 7.8 < Y < 8.1:
                return ('tailbar', RED)
            if Y < 3.9:
                if ax < 1.6 and 2.4 < Y < 3.6:
                    return ('chrome', (0, 0, 0)) if abs(ax - 0.8) > 0.35 else ('matte', (20, 18, 16))
                return ('matte', CARB)
            if 4.4 < Y < 5.6 and ax < 2.4:
                return plate(X, Y, 4.4)
        if -1.1 < Z < 18.8 and Y > max(bt, 7.0) + 0.12:                      # 유리 집
            if ax > rh + 0.15:
                if 1.6 < Z < 14.6 - (Y - bt) * 0.55 and Y < tp - self.crown(Z) - 0.25:
                    return ('glass', GL)
                return ('trim', BLK)
            if Z < 8.4:
                return ('trim', BLK) if ax > rh - 0.45 else ('glass', GL)
            if Z > 13.6:
                if ax < 4.6 and Z < 22.5:
                    return slats(Z, 1.6)
            return ('trim', CARB) if Z < 13.6 else ('paint', self.P)
        if 18.8 <= Z < 25.0 and ny > 0.6 and ax < 4.4:                       # 엔진 덮개 루버
            return slats(Z, 1.6) if int(Z * 1.6) % 2 else ('paint', self.P * 0.8)
        if self.intake(Z, Y) > 0.4:
            return slats(Y, 2.6)
        if ax > w - 1.0 and 2.4 < Y < bt - 0.1 and (abs(Z - 1.9) < 0.06 or abs(Z - 12.4) < 0.06):
            return ('matte', self.P * 0.3)
        return ('paint', self.P)

    def extras(self, m):
        for sg in (-1, 1):
            self.pod(m, 8 + sg * (self.W(1.4) - 0.5), None, self.belt(1.4) + 0.75, 1.5, ry=0.42, rz=0.65, sg=sg)


# ═══════════════ 소형 크로스오버 (미니) ═══════════════
class Cross(Spec):
    NAME, ITEM = 'mini_cross', 'skin_kit_mini_cross'
    P = np.array([176, 164, 136])
    WZF, WZR, R, WH, TW = -2.2, 18.0, 3.3, 6.75, 2.5
    ZF, ZR = -9.6, 26.4
    arches = [(-2.2, 3.3, 3.85), (18.0, 3.3, 3.85)]
    tuck, bulge, upper_power = 0.45, 0.12, 3.0
    fold_front, fold_back, nose_center = 0.9, 1.0, 0.45
    item_scale = 0.34
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (54, 56, 62), (196, 198, 204), None, 5, False, 0.07, True, 0.66
    cab = dict(floor=2.4, seat_x=3.4, seat_z=4.6, rear_z=11.4, dash_z=-0.2, dash_y=9.0, dash_h=7.4)
    kit = {'x0': 8 - 8.3, 'x1': 8 + 8.3, 'front_z': -8.8, 'bumper_y': 3.8, 'spikes': 5, 'panels': [(0.6, 9.2, 4.6, 8.8), (9.8, 17.8, 4.6, 8.8)],
           'windshield': (0.2, 9.6, 14.0), 'bar_y0': 2.8, 'bar_y1': 8.2}

    def W(self, z):
        return curve(z, [(self.ZF, 7.6), (-8.6, 8.1), (-6.0, 8.3), (22.0, 8.3), (25.2, 8.05), (self.ZR, 7.7)])

    def top(self, z):
        return curve(z, [(self.ZF, 7.6), (-8.8, 8.35), (-2.0, 8.95), (-1.3, 9.2), (4.0, 14.55), (6.0, 14.75), (21.4, 14.6), (23.2, 14.1), (25.2, 11.6), (self.ZR, 10.8)])

    def belt(self, z):
        return curve(z, [(self.ZF, 7.2), (-8.6, 8.15), (-1.3, 9.05), (13.4, 9.25), (15.4, 9.85), (25.6, 10.0), (self.ZR, 9.6)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 5.4), (-2.0, 6.5), (-1.0, 6.7), (4.5, 6.55), (21.0, 6.55), (self.ZR, 6.0)])

    def crown(self, z):
        return curve(z, [(self.ZF, 0.15), (-2, 0.25), (5, 0.3), (self.ZR, 0.15)])

    def yb(self, z):
        return lin(z, [(self.ZF, 2.8), (-8.4, 2.05), (25.0, 2.05), (self.ZR, 2.9)])

    def color(self, X, Y, Z, n):
        ax = abs(X - 8)
        w, bt, tp = self.W(Z), self.belt(Z), self.top(Z)
        rh = min(self.Rh(Z), w - 1.0)
        nx, ny, nz = n
        if Y < self.yb(Z) + 0.12:
            return ('matte', BLK)
        if Z < self.ZF + 1.0 and nz < -0.3:
            if 7.75 < Y < 8.05 and ax < 7.9:
                return ('drl', WHITE)
            if 5.9 < Y < 8.05 and 7.15 < ax < 7.55:
                return ('drl', WHITE)
            if 6.1 < Y < 7.4 and 5.3 < ax < 7.0:
                return ('lens', (170, 190, 220)) if int(ax * 1.6) % 2 else ('lens', (36, 40, 50))
            if 4.3 < Y < 7.45 and ax < 5.1:
                if abs(ax - 5.0) < 0.1 or abs(Y - 7.35) < 0.1:
                    return ('chrome', (0, 0, 0))
                return slats(Y, 3.3)
            if Y < 4.2:
                return ('chrome', (0, 0, 0)) if (ax < 4.4 and Y < 3.4) else ('trim', CLAD)
        if Z > self.ZR - 1.1 and nz > 0.3:
            if 10.55 < Y < 10.85 and ax < 7.6:
                return ('tailbar', RED)
            if 8.1 < Y < 10.85 and 6.9 < ax < 7.45:
                return ('tail', RED)
            if 8.0 < Y < 11.0 and 6.2 < ax < 7.7:
                return ('lens', (60, 10, 12))
            if 6.4 < Y < 7.7 and ax < 2.6:
                return plate(X, Y, 6.4)
            if Y < 5.0:
                return ('chrome', (0, 0, 0)) if (ax < 4.4 and Y < 3.6) else ('trim', CLAD)
        if -1.6 < Z < 25.6 and Y > bt + 0.12:
            if ax > rh + 0.12:
                if 0.2 < Z < 23.4 and Y < tp - self.crown(Z) - 0.3:
                    if abs(Z - 9.4) < 0.35 or abs(Z - 18.2) < 0.3:
                        return ('trim', BLK)
                    return ('glass', GL)
                return ('trim', BLK)
            if Z < 4.2 or Z > 23.0:
                return ('trim', BLK) if ax > rh - 0.4 else ('glass', GL)
            return ('paint', self.P)
        if Y < 4.3:
            return ('trim', CLAD)
        for wz, R, A in self.arches:
            d = math.hypot(Z - wz, Y - R)
            if A - 0.05 < d < A + 0.75 and Y > R - 0.3:
                return ('trim', CLAD)
        if ax > w - 0.9:
            for gz in (0.8, 9.6, 18.4):
                if abs(Z - gz) < 0.06 and 4.3 < Y < bt - 0.1:
                    return ('matte', self.P * 0.4)
            for hz in (6.2, 15.0):
                if hz < Z < hz + 1.2 and abs(Y - (bt - 0.7)) < 0.12:
                    return ('trim', BLK)
        return ('paint', self.P)

    def extras(self, m):
        tb = self.swatch('black')
        for x in (-5.8, 5.8):
            boxmesh(m, 'b', (8 + x - 0.3, 14.7, 5.0), (8 + x + 0.3, 15.3, 20.6), uv=tb)
            for zz in (5.0, 20.0):
                boxmesh(m, 'b', (8 + x - 0.3, 14.45, zz), (8 + x + 0.3, 15.3, zz + 0.6), uv=tb)
        for sg in (-1, 1):
            self.pod(m, 8 + sg * (self.W(0.8) - 0.5), None, self.belt(0.8) + 0.8, 0.9, ry=0.55, rz=0.75, sg=sg)


# ═══════════════ 투어링 왜건 (세단 S) ═══════════════
class Wagon(Spec):
    NAME, ITEM = 'car_wagon', 'skin_kit_car_wagon'
    P = np.array([36, 52, 84])
    WZF, WZR, R, WH, TW = -3.75, 19.75, 3.35, 7.2, 2.6
    ZF, ZR = -11.0, 28.8
    arches = [(-3.75, 3.35, 3.8), (19.75, 3.35, 3.85)]
    tuck, bulge, upper_power = 0.8, 0.2, 1.8
    fold_front, fold_back, nose_center = 0.7, 1.2, 0.4
    item_scale = 0.3
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (190, 194, 200), (222, 224, 228), (40, 40, 44), 5, True, 0.06, False, 0.72
    cab = dict(floor=1.9, seat_x=3.6, seat_z=6.2, rear_z=13.4, dash_z=1.6, dash_y=8.6, dash_h=8.0)
    kit = {'x0': 8 - 8.7, 'x1': 8 + 8.7, 'front_z': -10.4, 'bumper_y': 3.2, 'spikes': 6, 'panels': [(1.8, 12.4, 3.0, 7.8), (13.0, 23.4, 3.0, 7.8)],
           'windshield': (1.0, 8.8, 12.6), 'bar_y0': 2.0, 'bar_y1': 6.2}

    def W(self, z):
        return curve(z, [(self.ZF, 7.7), (-10.0, 8.45), (-6.0, 8.75), (20.0, 8.85), (27.0, 8.6), (self.ZR, 8.1)])

    def top(self, z):
        return curve(z, [(self.ZF, 5.6), (-10.3, 6.9), (-4.0, 7.9), (0.4, 8.45), (11.0, 13.3), (18.0, 13.5), (25.0, 13.15), (26.6, 12.5), (28.0, 9.9), (self.ZR, 9.5)])

    def belt(self, z):
        return curve(z, [(self.ZF, 5.8), (-10.0, 7.05), (0.4, 8.4), (20.0, 8.9), (27.8, 9.2), (self.ZR, 8.9)])

    def Rh(self, z):
        return curve(z, [(self.ZF, 5.2), (-2.0, 6.7), (0.4, 6.9), (11.0, 6.3), (25.0, 6.3), (self.ZR, 6.0)])

    def crown(self, z):
        return curve(z, [(self.ZF, 0.15), (-4, 0.3), (12, 0.35), (self.ZR, 0.2)])

    def yb(self, z):
        return lin(z, [(self.ZF, 2.2), (-10.0, 1.55), (27.5, 1.55), (self.ZR, 2.4)])

    def color(self, X, Y, Z, n):
        ax = abs(X - 8)
        w, bt, tp = self.W(Z), self.belt(Z), self.top(Z)
        rh = min(self.Rh(Z), w - 1.0)
        nx, ny, nz = n
        if Y < self.yb(Z) + 0.12:
            return ('matte', BLK)
        if Z < self.ZF + 0.9 and nz < -0.3:
            if 6.0 < Y < 6.85 and 4.6 < ax < 8.1:
                if Y < 6.22 or ax < 4.9:
                    return ('drl', WHITE)
                return ('lens', (170, 190, 220)) if int(ax * 1.5) % 2 else ('lens', (36, 40, 50))
            gw = 4.3 - (5.9 - Y) * 0.3
            if 3.2 < Y < 5.9 and ax < gw:
                if abs(ax - gw) < 0.14 or abs(Y - 3.3) < 0.1 or abs(Y - 5.8) < 0.1:
                    return ('chrome', (0, 0, 0))
                return slats(Y, 3.4)
            if 2.0 < Y < 3.0 and ax < 6.6:
                return slats(Y, 5)
        if Z > 26.4 and ax > w - 1.9 and 7.0 < Y < 12.4 and nz > -0.2:
            return ('tail', RED) if (ax > w - 0.6 or Y > 12.0 or Y < 7.3) else ('lens', (80, 12, 14))
        if Z > self.ZR - 1.2 and nz > 0.3:
            if 5.2 < Y < 6.5 and ax < 2.6:
                return plate(X, Y, 5.2)
            if abs(Y - 6.9) < 0.07 and ax < 5.0:
                return ('chrome', (0, 0, 0))
            if Y < 3.0:
                return ('chrome', (0, 0, 0)) if 1.8 < Y < 2.6 and 4.4 < ax < 6.4 else ('trim', BLK)
        if -0.4 < Z < 28.2 and Y > bt + 0.1:
            if ax > rh + 0.1:
                if 1.4 < Z < 26.4 and Y < tp - self.crown(Z) - 0.3:
                    if abs(Z - 12.6) < 0.35 or abs(Z - 23.8) < 0.25:
                        return ('trim', BLK)
                    if Y > tp - self.crown(Z) - 0.5 or Y < bt + 0.3:
                        return ('chrome', (0, 0, 0))
                    return ('glass', GL)
                return ('paint', self.P)
            if Z < 11.0 or Z > 26.2:
                return ('trim', BLK) if ax > rh - 0.45 else ('glass', GL)
            return ('paint', self.P)
        if ax > w - 0.9:
            for gz in (1.4, 12.8, 23.6):
                if abs(Z - gz) < 0.06 and 2.4 < Y < bt - 0.1:
                    return ('matte', self.P * 0.4)
            for hz in (9.6, 20.6):
                if hz < Z < hz + 1.3 and abs(Y - (bt - 0.8)) < 0.12:
                    return ('chrome', (0, 0, 0))
            if abs(Y - 2.9) < 0.06:
                return ('chrome', (0, 0, 0))
        return ('paint', self.P)

    def extras(self, m):
        tc = self.swatch('chrome')
        for x in (-5.4, 5.4):
            boxmesh(m, 'b', (8 + x - 0.25, 13.35, 12.0), (8 + x + 0.25, 13.85, 24.4), uv=tc)
        for sg in (-1, 1):
            self.pod(m, 8 + sg * (self.W(2.4) - 0.5), None, self.belt(2.4) + 0.8, 2.4, ry=0.5, rz=0.75, sg=sg)


# ═══════════════ 각진 EV 픽업 (프레스티지, 오리지널) ═══════════════
class Pick(Spec):
    NAME, ITEM = 'lux_wedge', 'skin_kit_lux_wedge'
    P = np.array([150, 156, 164])
    WZF, WZR, R, WH, TW = -5.6, 22.0, 3.8, 8.0, 3.0
    ZF, ZR = -15.0, 31.0
    arches = [(-5.6, 3.8, 4.45), (22.0, 3.8, 4.45)]
    tuck, bulge, upper_power = 0.35, 0.04, 1.0
    fold_front, fold_back, nose_center = 0.12, 0.15, 0.5
    item_scale = 0.27
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (86, 90, 96), (120, 124, 130), None, 6, False, 0.09, True, 0.68
    cab = dict(floor=3.8, seat_x=3.8, seat_z=3.2, rear_z=8.8, dash_z=-1.0, dash_y=10.4, dash_h=8.4)
    kit = {'x0': 8 - 9.6, 'x1': 8 + 9.6, 'front_z': -14.6, 'bumper_y': 5.0, 'spikes': 6, 'panels': [(-0.8, 6.2, 5.0, 10.2), (6.6, 12.6, 5.0, 10.2)],
           'windshield': (0.0, 11.2, 15.4), 'bar_y0': 4.0, 'bar_y1': 9.0}

    def W(self, z):
        return lin(z, [(self.ZF, 8.8), (-14.2, 9.7), (self.ZR - 0.8, 9.8), (self.ZR, 9.3)])

    def top(self, z):
        return lin(z, [(self.ZF, 9.0), (-14.4, 9.9), (-4.0, 10.7), (-1.6, 10.95), (6.0, 16.1), (12.4, 15.9), (13.2, 15.4), (13.7, 12.3), (14.2, 12.15), (self.ZR - 0.6, 12.0), (self.ZR, 11.6)])

    def belt(self, z):
        return lin(z, [(self.ZF, 8.6), (-14.2, 9.7), (-1.6, 10.6), (13.6, 11.05), (self.ZR, 11.4)])

    def Rh(self, z):
        return lin(z, [(self.ZF, 7.2), (-1.6, 7.9), (0.0, 7.6), (6.0, 6.9), (12.6, 6.9), (13.6, 8.8), (self.ZR, 8.6)])

    def crown(self, z):
        return 0.12

    def yb(self, z):
        return lin(z, [(self.ZF, 4.3), (-14.0, 3.4), (30.0, 3.4), (self.ZR, 4.2)])

    def color(self, X, Y, Z, n):
        ax = abs(X - 8)
        w, bt, tp = self.W(Z), self.belt(Z), self.top(Z)
        rh = min(self.Rh(Z), w - 1.0)
        nx, ny, nz = n
        if Y < self.yb(Z) + 0.15:
            return ('matte', BLK)
        if Z < self.ZF + 0.6 and nz < -0.3:
            if abs(Y - (self.top(self.ZF) - 0.45)) < 0.2 and ax < w - 0.3:
                return ('drl', WHITE)
            if Y < 5.6:
                if 4.4 < Y < 5.0 and abs(ax - 5.0) < 0.45:
                    return ('tail', (255, 130, 30))
                return ('trim', CLAD)
        if Z > self.ZR - 0.6 and nz > 0.3:
            if abs(Y - 11.0) < 0.18 and ax < w - 0.3:
                return ('tailbar', RED)
            if 8.6 < Y < 11.1 and w - 1.0 < ax < w - 0.55:
                return ('tail', RED)
            if 6.4 < Y < 7.7 and ax < 2.6:
                return plate(X, Y, 6.4)
            if Y < 5.6:
                return ('trim', CLAD)
        if -1.8 < Z < 13.7 and Y > bt + 0.1:
            if ax > rh + 0.1:
                if -0.6 < Z < 12.6 and Y < tp - 0.5 - (Z - 11.6) * 1.5 * (Z > 11.6):
                    if abs(Z - 6.2) < 0.3:
                        return ('trim', BLK)
                    return ('glass', GL)
                return ('paint', self.P * 0.95)
            if Z < 6.0:
                return ('trim', BLK) if ax > rh - 0.45 else ('glass', GL)
            if Z > 12.4:
                return ('glass', GL) if ax < rh - 0.6 else ('paint', self.P)
            return ('glass', (8, 10, 14))
        if Z >= 13.7 and ny > 0.8 and ax < rh - 0.2:
            return ('trim', (46, 48, 52)) if int(Z * 1.3) % 2 else ('trim', (36, 38, 42))
        for wz, R, A in self.arches:
            d = math.hypot(Z - wz, Y - R)
            if A - 0.05 < d < A + 0.9 and Y > R - 0.8:
                return ('trim', CLAD)
        if Y < 5.0:
            return ('trim', CLAD)
        if ax > w - 0.5:
            for gz in (-1.0, 6.4, 13.6):
                if abs(Z - gz) < 0.06 and 5.0 < Y < bt - 0.1:
                    return ('matte', self.P * 0.45)
        return ('paint', self.P)

    def extras(self, m):
        for sg in (-1, 1):
            self.pod(m, 8 + sg * (self.W(0.4) - 0.5), None, self.belt(0.4) + 0.8, 0.4, ry=0.5, rz=0.7, sg=sg)


CARS = {'lux_sport': Super, 'mini_cross': Cross, 'car_wagon': Wagon, 'lux_wedge': Pick}

if __name__ == '__main__':
    for n in (sys.argv[1:] or list(CARS)):
        c = CARS[n]()
        print(n, c.make())
