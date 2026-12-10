# v0.43.73 곡면(OBJ) 세단 스킨: 크로스오버 · 투어링 왜건 · 각진 EV 픽업 (모두 오리지널 디자인)
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshbody import Spec, glass, mesh_grille, plate, boxmesh
from meshcar import curve, lin, smoothstep

BLK = np.array([20, 20, 22])
CLAD = np.array([36, 36, 38])
CHR = np.array([210, 214, 220])


# ═════════════════════ 소형 크로스오버 (미니) ═════════════════════
class Cross(Spec):
    NAME, ITEM = 'mini_cross', 'skin_kit_mini_cross'
    P = np.array([188, 176, 148])
    WZF, WZR, R, WH, TW = -2.2, 18.0, 3.3, 6.75, 2.5
    ZF, ZR = -9.6, 26.4
    arches = [(-2.2, 3.3, 3.85), (18.0, 3.3, 3.85)]
    tuck, bulge, upper_power = 0.45, 0.12, 3.0
    fold_front, fold_back, nose_center = 0.9, 1.0, 0.45
    item_scale = 0.34
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (54, 56, 62), (196, 198, 204), None, 5, False, 0.07, True, 0.66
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
            return BLK
        # 앞 얼굴
        if Z < self.ZF + 1.0 and nz < -0.3:
            if 7.75 < Y < 8.05 and ax < 7.9:
                return np.array([255, 252, 240])                   # 가로 주간등
            if 5.9 < Y < 8.05 and 7.15 < ax < 7.55:
                return np.array([255, 252, 240])                   # 양끝 세로 (괄호)
            if 6.1 < Y < 7.4 and 5.3 < ax < 7.0:
                return np.array([160, 182, 212]) if int(ax * 1.6) % 2 else np.array([40, 44, 52])
            if 4.3 < Y < 7.45 and ax < 5.1:
                if abs(ax - 5.0) < 0.1 or abs(Y - 7.35) < 0.1:
                    return np.array([72, 72, 76])
                return np.array([16, 16, 18]) if int(Y * 3.3) % 2 else np.array([46, 48, 52])
            if Y < 4.2:
                return np.array([176, 178, 182]) if (ax < 4.4 and Y < 3.4) else CLAD
        # 뒤 얼굴
        if Z > self.ZR - 1.1 and nz > 0.3:
            if 10.55 < Y < 10.85 and ax < 7.6:
                return np.array([255, 40, 32])
            if 8.1 < Y < 10.85 and 6.9 < ax < 7.45:
                return np.array([255, 40, 32])
            if 8.0 < Y < 11.0 and 6.2 < ax < 7.7:
                return np.array([48, 10, 12])
            if 6.4 < Y < 7.7 and ax < 2.6:
                return plate(X, Y, 6.4)
            if Y < 5.0:
                return np.array([176, 178, 182]) if (ax < 4.4 and Y < 3.6) else CLAD
        # 유리 집
        if -1.6 < Z < 25.6 and Y > bt + 0.12:
            if ax > rh + 0.12:     # 옆
                if 0.2 < Z < 23.4 and Y < tp - self.crown(Z) - 0.3:
                    if abs(Z - 9.4) < 0.35 or abs(Z - 18.2) < 0.3:
                        return BLK
                    return glass(X, Y, Z)
                return BLK
            if Z < 4.2:
                return BLK if ax > rh - 0.4 else glass(X, Y, Z)
            if Z > 23.0:
                return BLK if ax > rh - 0.4 else glass(X, Y, Z)
            return self.P * (0.97 + 0.05 * ny)                  # 지붕
        # 클래딩: 아래 띠 + 휠아치 테
        if Y < 4.3:
            return CLAD
        for wz, R, A in self.arches:
            d = math.hypot(Z - wz, Y - R)
            if A - 0.05 < d < A + 0.75 and Y > R - 0.3:
                return CLAD
        # 문 틈 · 손잡이 · 캐릭터 라인
        if ax > w - 0.9:
            for gz in (0.8, 9.6, 18.4):
                if abs(Z - gz) < 0.06 and 4.3 < Y < bt - 0.1:
                    return self.P * 0.55
            for hz in (6.2, 15.0):
                if hz < Z < hz + 1.2 and abs(Y - (bt - 0.7)) < 0.12:
                    return BLK
            if abs(Y - 7.3) < 0.06 and -7 < Z < 24:
                return self.P * 1.12
        return self.P * (0.94 + 0.08 * max(0.0, ny))

    def extras(self, m):
        for x in (-5.8, 5.8):     # 루프레일
            boxmesh(m, 'b', (8 + x - 0.3, 14.7, 5.0), (8 + x + 0.3, 15.3, 20.6), uv=(0.5, 0.005))
            for zz in (5.0, 20.0):
                boxmesh(m, 'b', (8 + x - 0.3, 14.5, zz), (8 + x + 0.3, 15.3, zz + 0.6), uv=(0.5, 0.005))
        for sg in (-1, 1):        # 미러
            x0, x1 = 8 + sg * (self.W(0.6) - 0.9), 8 + sg * (self.W(0.6) + 0.9)
            boxmesh(m, 'b', (min(x0, x1), self.belt(0.6) + 0.3, 0.2), (max(x0, x1), self.belt(0.6) + 1.3, 1.3), uv=(0.5, 0.005))


# ═════════════════════ 투어링 왜건 (세단 S) ═════════════════════
class Wagon(Spec):
    NAME, ITEM = 'car_wagon', 'skin_kit_car_wagon'
    P = np.array([40, 56, 86])
    WZF, WZR, R, WH, TW = -3.75, 19.75, 3.35, 7.2, 2.6
    ZF, ZR = -11.0, 28.8
    arches = [(-3.75, 3.35, 3.8), (19.75, 3.35, 3.85)]
    tuck, bulge, upper_power = 0.8, 0.2, 1.8
    fold_front, fold_back, nose_center = 0.7, 1.2, 0.4
    item_scale = 0.3
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (190, 194, 200), (222, 224, 228), (40, 40, 44), 5, True, 0.06, False, 0.72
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
            return BLK
        if Z < self.ZF + 0.9 and nz < -0.3:      # 앞
            if 6.0 < Y < 6.85 and 4.6 < ax < 8.1:
                if Y < 6.22 or ax < 4.9:
                    return np.array([255, 252, 240])
                return np.array([160, 180, 210]) if int(ax * 1.5) % 2 else np.array([38, 42, 50])
            gw = 4.3 - (5.9 - Y) * 0.3
            if 3.2 < Y < 5.9 and ax < gw:
                if abs(ax - gw) < 0.14 or abs(Y - 3.3) < 0.1 or abs(Y - 5.8) < 0.1:
                    return CHR
                return np.array([14, 14, 16]) if int(Y * 3.4) % 2 else np.array([56, 58, 64])
            if 2.0 < Y < 3.0 and ax < 6.6:
                return mesh_grille(X, Y, 3)
        # 꼬리등: D필러 양옆 세로 + 테일게이트 가로
        if Z > 26.4 and ax > w - 1.9 and 7.0 < Y < 12.4 and nz > -0.2:
            return np.array([255, 44, 34]) if (ax > w - 0.6 or Y > 12.0 or Y < 7.3) else np.array([90, 12, 14])
        if Z > self.ZR - 1.2 and nz > 0.3:       # 뒤
            if 5.2 < Y < 6.5 and ax < 2.6:
                return plate(X, Y, 5.2)
            if abs(Y - 6.9) < 0.07 and ax < 5.0:
                return CHR
            if Y < 3.0:
                return np.array([150, 150, 156]) if 1.8 < Y < 2.6 and 4.4 < ax < 6.4 else BLK
        if -0.4 < Z < 28.2 and Y > bt + 0.1:      # 유리 집
            if ax > rh + 0.1:
                inner = 1.4 < Z < 26.4 and Y < tp - self.crown(Z) - 0.3
                if inner:
                    if abs(Z - 12.6) < 0.35:
                        return BLK
                    if abs(Z - 23.8) < 0.25:
                        return BLK
                    edge = (Y > tp - self.crown(Z) - 0.5) or (Y < bt + 0.3)
                    return CHR if edge else glass(X, Y, Z)
                return self.P * 0.95
            if Z < 11.0:
                return BLK if ax > rh - 0.45 else glass(X, Y, Z)
            if Z > 26.2:
                return BLK if ax > rh - 0.45 else glass(X, Y, Z)
            return self.P * (0.97 + 0.05 * ny)
        if ax > w - 0.9:
            for gz in (1.4, 12.8, 23.6):
                if abs(Z - gz) < 0.06 and 2.4 < Y < bt - 0.1:
                    return self.P * 0.5
            for hz in (9.6, 20.6):
                if hz < Z < hz + 1.3 and abs(Y - (bt - 0.8)) < 0.12:
                    return CHR
            if abs(Y - 6.3) < 0.07:
                return self.P * 1.35
            if abs(Y - 2.9) < 0.06:
                return CHR
        return self.P * (0.94 + 0.08 * max(0.0, ny))

    def extras(self, m):
        for x in (-5.4, 5.4):
            boxmesh(m, 'b', (8 + x - 0.25, 13.35, 12.0), (8 + x + 0.25, 13.85, 24.4), uv=(0.5, 0.995))
        for sg in (-1, 1):
            x0, x1 = 8 + sg * (self.W(2.2) - 0.9), 8 + sg * (self.W(2.2) + 1.0)
            boxmesh(m, 'b', (min(x0, x1), self.belt(2.2) + 0.3, 1.6), (max(x0, x1), self.belt(2.2) + 1.25, 2.8), uv=(0.5, 0.4))


# ═════════════════════ 각진 EV 픽업 (프레스티지) ═════════════════════
class Pick(Spec):
    NAME, ITEM = 'lux_wedge', 'skin_kit_lux_wedge'
    P = np.array([176, 180, 186])
    WZF, WZR, R, WH, TW = -5.6, 22.0, 3.8, 8.0, 3.0
    ZF, ZR = -15.0, 31.0
    arches = [(-5.6, 3.8, 4.45), (22.0, 3.8, 4.45)]
    tuck, bulge, upper_power = 0.35, 0.04, 1.0
    fold_front, fold_back, nose_center = 0.12, 0.15, 0.5
    flat = False
    item_scale = 0.27
    rim_color, rim_face, caliper, spokes, split, spoke_w, tread_mud, rim_ratio = (86, 90, 96), (120, 124, 130), None, 6, False, 0.09, True, 0.68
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
            return BLK
        if Z < self.ZF + 0.6 and nz < -0.3:      # 앞: 전폭 빛줄 + 아래 검은 범퍼 + 견인고리
            if abs(Y - (self.top(self.ZF) - 0.45)) < 0.18 and ax < w - 0.3:
                return np.array([255, 252, 244])
            if Y < 5.6:
                if 4.4 < Y < 5.0 and abs(ax - 5.0) < 0.45:
                    return np.array([210, 90, 30])
                return CLAD
        if Z > self.ZR - 0.6 and nz > 0.3:       # 뒤: 전폭 빨간 줄 + 양끝 세로 + 번호판
            if abs(Y - 11.0) < 0.16 and ax < w - 0.3:
                return np.array([255, 40, 30])
            if 8.6 < Y < 11.1 and w - 1.0 < ax < w - 0.55:
                return np.array([255, 40, 30])
            if 6.4 < Y < 7.7 and ax < 2.6:
                return plate(X, Y, 6.4)
            if Y < 5.6:
                return CLAD
        if -1.8 < Z < 13.7 and Y > bt + 0.1:     # 캡 유리
            if ax > rh + 0.1:
                if -0.6 < Z < 12.6 and Y < tp - 0.5 - (Z - 11.6) * 1.5 * (Z > 11.6):
                    if abs(Z - 6.2) < 0.3:
                        return BLK
                    return glass(X, Y, Z)
                return self.P * 0.92
            if Z < 6.0:
                return BLK if ax > rh - 0.45 else glass(X, Y, Z)
            if Z > 12.4:
                return glass(X, Y, Z) if ax < rh - 0.6 else self.P
            return np.array([24, 26, 30])                       # 유리 지붕
        if Z >= 13.7 and ny > 0.8 and ax < rh - 0.2:             # 짐칸 덮개 (마디)
            return np.array([46, 48, 52]) if int(Z * 1.3) % 2 else np.array([36, 38, 42])
        for wz, R, A in self.arches:                              # 각진 검은 플레어
            d = math.hypot(Z - wz, Y - R)
            if A - 0.05 < d < A + 0.9 and Y > R - 0.8:
                return CLAD
        if Y < 5.0:
            return CLAD
        if ax > w - 0.5:
            for gz in (-1.0, 6.4, 13.6):
                if abs(Z - gz) < 0.06 and 5.0 < Y < bt - 0.1:
                    return self.P * 0.6
        return self.P

    def extras(self, m):
        for sg in (-1, 1):
            x0, x1 = 8 + sg * (self.W(0.6) - 0.9), 8 + sg * (self.W(0.6) + 0.9)
            boxmesh(m, 'b', (min(x0, x1), self.belt(0.6) + 0.2, 0.2), (max(x0, x1), self.belt(0.6) + 1.0, 1.2), uv=(0.6, 0.45))


CARS = {'mini_cross': Cross, 'car_wagon': Wagon, 'lux_wedge': Pick}

if __name__ == '__main__':
    for n in (sys.argv[1:] or list(CARS)):
        c = CARS[n]()
        print(n, c.make())
        c.preview('/tmp/%s_obj.png' % n)
