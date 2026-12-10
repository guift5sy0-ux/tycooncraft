# v0.43.73 곡면 차체 공용 생성 (단면 규칙은 슈퍼카와 같음) — 차마다 윤곽 함수 + 칠하기 함수만 다름
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshcar import Mesh, Loft, lathe, disc, boxmesh, curve, lin, smoothstep, item_obj, display
from PIL import Image

TEX = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft', 'textures', 'item', 'vehicle')


class Spec:
    """W top belt Rh crown yb: z → 값.  arches: [(wz, R, A)].  WH/TW: 바퀴."""
    tuck = 0.9            # 아래로 갈수록 안으로 들어감
    bulge = 0.25          # 옆구리 볼록
    fold_front = 0.6      # 앞 끝 접는 길이
    fold_back = 1.4
    nose_center = 0.35    # 앞 얼굴 가운데 높이 비율 (아래→위)
    flat = False
    upper_power = 1.6     # 어깨→지붕 곡선 모양

    def intake(self, z, y):
        return 0.0

    def arch(self, z):
        for wz, R, A in self.arches:
            d = abs(z - wz)
            if d < A:
                return R + math.sqrt(A * A - d * d)
        return None

    def section(self, z):
        w, bt, tp = self.W(z), self.belt(z), self.top(z)
        y0 = self.yb(z)
        ya = self.arch(z)
        xin = min(self.WH - self.TW / 2 - 0.45, w - 0.8)
        yA = max(y0, ya) if ya else y0
        pts = [(0.0, y0), (xin, y0), (xin, yA), (w - 0.7, yA), (w - 0.18, yA + 0.45)]
        lo, hi = y0 + 0.9, bt - 0.75
        for k in range(7):
            y = lo + (hi - lo) * k / 6
            y = max(y, yA + 0.85 + 0.03 * k) if ya else y
            y = min(y, bt - 0.4)
            t = (y - lo) / max(0.1, hi - lo)
            x = w - 0.12 - (self.tuck * (1 - t) ** 2.2 if t < 0.5 else self.bulge * (2 * t - 1) ** 2) - self.intake(z, y)
            pts.append((x, y))
        pts.append((w - 0.3, bt - 0.25))
        pts.append((w - 0.8, bt))
        rh = min(self.Rh(z), w - 1.0)
        cr = self.crown(z)
        ys = tp - cr
        for k in range(1, 6):
            t = k / 6
            x = (w - 0.8) + (rh - (w - 0.8)) * t
            y = bt + (ys - bt) * (1 - (1 - t) ** self.upper_power) if ys > bt else bt + (ys - bt) * t ** 0.7
            pts.append((x, y))
        pts.append((rh, ys))
        for k in range(1, 5):
            t = k / 4
            pts.append((rh * (1 - t), ys + cr * math.sin(t * math.pi / 2)))
        f = max(1 - smoothstep(self.ZF, self.ZF + self.fold_front, z), smoothstep(self.ZR - self.fold_back, self.ZR, z))
        if f > 0:
            yc = y0 + (tp - y0) * (self.nose_center if z < (self.ZF + self.ZR) / 2 else 0.5)
            k = 0.985 * f
            pts = [(x * (1 - k), yc + (y - yc) * (1 - k)) for (x, y) in pts]
        return pts

    def zsamples(self):
        zs, z = [], self.ZF
        while z < self.ZR - 1e-6:
            zs.append(z)
            if z < self.ZF + self.fold_front + 0.2:
                step = 0.08 if self.fold_front > 0.3 else 0.03
            elif z > self.ZR - self.fold_back - 0.2:
                step = 0.12 if self.fold_back > 0.3 else 0.04
            elif z < self.ZF + 3 or z > self.ZR - 3:
                step = 0.25
            else:
                step = 0.5
            z += step
        zs.append(self.ZR)
        return zs

    def extras(self, m):
        pass

    def build_body(self):
        grid = [[(h, y, z) for (h, y) in self.section(z)] for z in self.zsamples()]
        L = Loft(grid)
        m = Mesh()
        L.emit(m, 'b', cap_front=False, cap_back=False, flat=self.flat)
        self.extras(m)
        m.write(self.NAME + '_body', {'b': (self.NAME + '_bodytex', False)})
        L.paint_texture(self.NAME + '_bodytex', 1024, 512, lambda X, Y, Z, n: np.clip(self.color(X, Y, Z, n), 0, 255).astype(np.uint8))

    # ── 바퀴 ──
    rim_color = (70, 72, 78)
    rim_face = (190, 194, 200)
    caliper = (200, 30, 30)
    spokes = 5
    spoke_w = 0.06
    split = True
    tread_mud = False
    rim_ratio = 0.72

    def wheel_tex(self):
        S = 512
        img = np.zeros((S, S, 3), dtype=np.uint8)
        for y in range(S):
            v = y / S
            for x in range(S // 2):
                u = x / (S // 2)
                c = (24, 24, 26)
                if 0.3 < v < 0.7:
                    if self.tread_mud:
                        blk = (int(u * 60) + (1 if v > 0.5 else 0)) % 2
                        c = (16, 16, 17) if (abs(v - 0.5) < 0.03 or (blk and abs(v - 0.5) > 0.12)) else (34, 34, 36)
                    elif (int(u * 120) % 3 == 0) or abs(v - 0.5) < 0.012 or abs(v - 0.38) < 0.008 or abs(v - 0.62) < 0.008:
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
                    c = self.rim_face
                elif d < 0.17:
                    c = (40, 40, 44) if d > 0.1 else (150, 150, 156)
                else:
                    k = (a / (2 * math.pi) * self.spokes) % 1
                    w = self.spoke_w * (1.2 - 0.5 * d)
                    if self.split:
                        on = abs(k - 0.5 + 0.09) < w or abs(k - 0.5 - 0.09) < w or (d < 0.45 and abs(k - 0.5) < w * 1.6)
                    else:
                        on = abs(k - 0.5) < w * 1.8
                    if on:
                        c = self.rim_color if d < 0.85 else self.rim_face
                    elif self.caliper and 0.45 < d < 0.82 and math.pi * 0.15 < (a % (2 * math.pi)) < math.pi * 0.55:
                        c = self.caliper
                    elif d > 0.4:
                        c = (110, 110, 116) if (int(d * 30) + int(a * 20)) % 5 else (40, 40, 44)
                img[y, x] = c
        Image.fromarray(img).save(os.path.join(TEX, self.NAME + '_wheeltex.png'))

    def build_wheel(self):
        R, TW = self.R, self.TW
        m = Mesh()
        hw = TW / 2
        rim = R * self.rim_ratio
        prof = [(-hw + 0.05, rim), (-hw, rim + 0.25), (-hw, R - 0.45), (-hw + 0.15, R - 0.15), (-hw + 0.45, R), (hw - 0.45, R),
                (hw - 0.15, R - 0.15), (hw, R - 0.45), (hw, rim + 0.25), (hw - 0.05, rim)]
        lathe(m, 'w', prof, n=40, uvv=(0.0, 1.0))
        m.vt = [(u * 0.5, v) for (u, v) in m.vt]
        k0 = len(m.vt)
        lathe(m, 'w', [(hw - 0.05, rim), (hw - 0.3, rim - 0.12), (hw - 0.8, rim - 0.12)], n=40, uvv=(0.97, 0.99))
        lathe(m, 'w', [(-hw + 0.8, rim - 0.12), (-hw + 0.3, rim - 0.12), (-hw + 0.05, rim)], n=40, uvv=(0.97, 0.99))
        m.vt[k0:] = [(0.75, 0.5 + 0.25 * 0.99)] * (len(m.vt) - k0)
        k1 = len(m.vt)
        lathe(m, 'w', [(hw - 0.05, rim), (-hw + 0.05, rim)], n=40)      # 림 안쪽 통 (바퀴 속이 비쳐 보이지 않게)
        lathe(m, 'w', [(-hw + 0.05, rim), (hw - 0.05, rim)], n=40)
        m.vt[k1:] = [(0.05, 0.1)] * (len(m.vt) - k1)     # 림 테: 휠 바깥 링 색 한 점
        disc(m, 'w', hw - 0.75, rim - 0.1, n=40, facing=1, uvc=(0.75, 0.5), uvr=0.25 * 0.97)
        disc(m, 'w', -hw + 0.75, rim - 0.1, n=40, facing=-1, uvc=(0.75, 0.5), uvr=0.25 * 0.97)
        m.write(self.NAME + '_wheel', {'w': (self.NAME + '_wheeltex', False)})

    def make(self):
        from carlib import kits
        self.build_body()
        self.wheel_tex()
        self.build_wheel()
        wh = [(8 - self.WH, self.R, self.WZF), (8 + self.WH, self.R, self.WZF), (8 - self.WH, self.R, self.WZR), (8 + self.WH, self.R, self.WZR)]
        k = dict(self.kit)
        k['hubs'] = [(8 - self.WH - self.TW / 2 - 0.2, self.R, self.WZF, -1), (8 + self.WH + self.TW / 2 + 0.2, self.R, self.WZF, 1),
                     (8 - self.WH - self.TW / 2 - 0.2, self.R, self.WZR, -1), (8 + self.WH + self.TW / 2 + 0.2, self.R, self.WZR, 1)]
        kits(self.NAME, k, zs=4.0)
        item_obj(self.ITEM, self.NAME + '_body', self.NAME + '_wheel', wh, display(self.item_scale))
        return wh

    def preview(self, out, scale=24):
        import objview
        wh = [(8 - self.WH, self.R, self.WZF), (8 + self.WH, self.R, self.WZF), (8 - self.WH, self.R, self.WZR), (8 + self.WH, self.R, self.WZR)]
        objview.car(self.NAME + '_body', self.NAME + '_wheel', wh, out, views=((215, 14), (150, 12), (270, 1), (25, 10)), scale=scale)


def glass(X, Y, Z):
    return np.array([18, 22, 30]) if (int(X * 0.4 + Z * 0.6 + Y * 0.3) % 7) else np.array([52, 62, 80])


def mesh_grille(X, Y, n=2.6):
    return np.array([12, 12, 14]) if (int(X * n) + int(Y * n)) % 2 else np.array([32, 32, 36])


def plate(X, Y, y0):
    ax = abs(X - 8)
    if abs(Y - (y0 + 0.6)) < 0.25 and int(X * 3) % 2 == 0 and ax < 2.0:
        return np.array([30, 30, 34])
    return np.array([236, 236, 230])
