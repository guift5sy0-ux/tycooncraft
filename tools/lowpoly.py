# v0.43.72 깔끔한 로우폴리 차체 도구: 속 상자(core) + 정확히 22.5°/45° 기운 얇은 판(skin)으로 면을 덮는다.
#   MC 모델은 한 축으로 ±22.5/±45 만 돌릴 수 있어서, 모든 경사면을 그 각도로 설계한다.
#   좌표: 모델 단위 (8 = 1블록), 중심 x=8, 앞 = -Z. h = 중심에서의 반폭 (x = 8 - h 가 왼쪽).
import math
from carlib import Model, rot

OK_ANG = (-45.0, -22.5, 0.0, 22.5, 45.0)


def _snap(a, what):
    for k in OK_ANG:
        if abs(a - k) < 0.6:
            return k
    raise ValueError('%s: %.2f° 는 MC 에서 못 돌림 (±22.5/±45 만)' % (what, a))


class LP:
    def __init__(self, paint, edges=False):
        self.m = Model(paint)
        add = self.m.add
        self.m.add = lambda part, f, t, rot=None, faces=None, fn=None: add(part, f, t, rot, faces, fn, edges)

    # ── 기본 상자 (좌우 대칭 한 쌍 또는 가운데 하나) ──
    def box(self, part, x0, y0, z0, x1, y1, z1, r=None, faces=None):
        self.m.add(part, [x0, y0, z0], [x1, y1, z1], r, faces)

    def cbox(self, part, h, y0, z0, y1, z1, faces=None):
        """가운데 대칭 상자: 반폭 h"""
        self.m.add(part, [8 - h, y0, z0], [8 + h, y1, z1], None, faces)

    def pair(self, part, h0, h1, y0, z0, y1, z1, faces=None):
        """좌우 한 쌍: 반폭 h0~h1 사이"""
        self.m.add(part, [8 - h1, y0, z0], [8 - h0, y1, z1], None, faces)
        self.m.add(part, [8 + h0, y0, z0], [8 + h1, y1, z1], None, faces)

    def _mirror(self, part, f, t, r, faces):
        f2, t2 = [16 - t[0], f[1], f[2]], [16 - f[0], t[1], t[2]]
        r2 = None
        if r:
            r2 = dict(r)
            r2['origin'] = [16 - r['origin'][0], r['origin'][1], r['origin'][2]]
            if r['axis'] in ('y', 'z'):
                r2['angle'] = -r['angle']
        fc = None
        if faces:
            sw = {'east': 'west', 'west': 'east'}
            fc = [sw.get(x, x) for x in faces]
        self.m.add(part, f2, t2, r2, fc)

    # ── 옆에서 본 경사면 (X축 회전): 선 A(z,y)→B(z,y), 폭 x0~x1, 두께 t (선 아래쪽) ──
    def side_plane(self, part, x0, x1, A, B, t=0.35, below=True, mirror=False, faces=None, ext=0.0):
        (za, ya), (zb, yb) = A, B
        if zb < za:
            (za, ya), (zb, yb) = (zb, yb), (za, ya)
        dz, dy = zb - za, yb - ya
        L = math.hypot(dz, dy) + ext
        phi = math.degrees(math.atan2(dy, dz))
        if abs(phi) <= 45.6:
            ang = _snap(-phi, 'side_plane')
            if below:
                f, tt = [x0, ya - t, za - ext / 2], [x1, ya, za + L - ext / 2]
            else:
                f, tt = [x0, ya, za - ext / 2], [x1, ya + t, za + L - ext / 2]
        else:   # 가파름: 세운 판을 돌림
            if dy < 0:
                (za, ya), (zb, yb) = (zb, yb), (za, ya)
                dz, dy = zb - za, yb - ya
            psi = math.degrees(math.atan2(dz, dy))
            ang = _snap(psi, 'side_plane(steep)')
            if below:   # 선의 앞(-z) 쪽이 속
                f, tt = [x0, ya - ext / 2, za], [x1, ya + L - ext / 2, za + t]
            else:
                f, tt = [x0, ya - ext / 2, za - t], [x1, ya + L - ext / 2, za]
        r = rot('x', ang, [8, ya, za]) if ang else None
        self.m.add(part, f, tt, r, faces)
        if mirror:
            self._mirror(part, f, tt, r, faces)

    # ── 앞에서 본 경사면 (Z축 회전): 선 A(h,y)→B(h,y) (반폭 기준), 길이 z0~z1, 두께 t (안쪽) · 좌우 한 쌍 ──
    def cross_plane(self, part, A, B, z0, z1, t=0.35, faces=None):
        (ha, ya), (hb, yb) = A, B
        # 왼쪽(x<8) 기준: x = 8 - h
        xa, xb = 8 - ha, 8 - hb
        if xb < xa:
            (xa, ya), (xb, yb) = (xb, yb), (xa, ya)
        dx, dy = xb - xa, yb - ya
        L = math.hypot(dx, dy)
        phi = math.degrees(math.atan2(dy, dx))
        if abs(phi) <= 45.6:
            ang = _snap(phi, 'cross_plane')
            f, tt = [xa, ya - t, z0], [xa + L, ya, z1]
        else:
            if dy < 0:
                (xa, ya), (xb, yb) = (xb, yb), (xa, ya)
                dx, dy = xb - xa, yb - ya
            psi = math.degrees(math.atan2(dx, dy))
            ang = _snap(-psi, 'cross_plane(steep)')
            f, tt = [xa, ya, z0], [xa + t, ya + L, z1]   # 바깥(-x)이 겉
        r = rot('z', ang, [xa, ya, z0]) if ang else None
        self.m.add(part, f, tt, r, faces)
        self._mirror(part, f, tt, r, faces)

    # ── 위에서 본 경사면 (Y축 회전): 선 A(h,z)→B(h,z), 높이 y0~y1, 두께 t (안쪽) · 좌우 한 쌍 ──
    def plan_plane(self, part, A, B, y0, y1, t=0.35, faces=None):
        (ha, za), (hb, zb) = A, B
        xa, xb = 8 - ha, 8 - hb
        if zb < za:
            (xa, za), (xb, zb) = (xb, zb), (xa, za)
        dx, dz = xb - xa, zb - za
        L = math.hypot(dx, dz)
        phi = math.degrees(math.atan2(dx, dz))
        ang = _snap(phi, 'plan_plane')
        f, tt = [xa, y0, za], [xa + t, y1, za + L]
        r = rot('y', ang, [xa, y0, za]) if ang else None
        self.m.add(part, f, tt, r, faces)
        self._mirror(part, f, tt, r, faces)

    # ── 팔각 휠아치 둘레 (바깥 판 h0~h1): 바퀴 중심 (wz, wy), 반경 A ──
    def arch_ring(self, part, wz, wy, A, h0, h1, t=0.5):
        s, c = A * math.sin(math.radians(22.5)), A * math.cos(math.radians(22.5))
        x0, x1 = 8 - h1, 8 - h0
        for xa, xb in ((x0, x1), (16 - x1, 16 - x0)):
            self.m.add(part, [xa, wy + c, wz - s], [xb, wy + c + t, wz + s], None, None)                      # 위
            for sg in (-1, 1):
                # 45° 모서리: (wz±s, wy+c) → (wz±c, wy+s)
                za, ya = wz + sg * s, wy + c
                L = math.hypot(c - s, c - s)
                if sg < 0:
                    self.m.add(part, [xa, ya, za - L], [xb, ya + t, za], rot('x', -45, [8, ya, za]), None)
                else:
                    self.m.add(part, [xa, ya, za], [xb, ya + t, za + L], rot('x', 45, [8, ya, za]), None)


# ── 기둥(column): 반폭 띠 h0~h1 (center=True 면 가운데 0~h1) 위를 옆 윤곽 profile 로 덮음 ──
#   profile = [(z, y), ...] 각 구간은 평평(0°) 또는 22.5°/45° 경사.
#   평평 구간: 상자 (윗모서리 바깥 cham 만큼 45° 깎기) · 경사 구간: 기운 판 + 판 속에 숨는 계단 채움
def column(lp, part, h0, h1, profile, ybot, center=False, cham=0.0, cham_in=0.0, t=1.0, dz=0.5):
    def boxes(y0, y1, z0, z1, hh0, hh1):
        if y1 - y0 < 0.01 or z1 - z0 < 0.01:
            return
        if center:
            lp.cbox(part, hh1, y0, z0, y1, z1)
        else:
            lp.pair(part, hh0, hh1, y0, z0, y1, z1)
    for (za, ya), (zb, yb) in zip(profile, profile[1:]):
        if zb - za < 0.01:
            continue
        if abs(yb - ya) < 0.01:      # 평평
            top = ya
            hh1 = h1 - cham
            hh0 = h0 + (cham_in if not center else 0)
            if cham > 0 or (cham_in > 0 and not center):
                boxes(ybot, top - max(cham, cham_in), za, zb, h0, h1)
                boxes(top - max(cham, cham_in), top, za, zb, hh0, hh1)
                if cham > 0:
                    lp.cross_plane(part, (h1, top - cham), (h1 - cham, top), za, zb, t=min(0.5, cham))
                if cham_in > 0 and not center:
                    lp.cross_plane(part, (h0, top - cham_in), (h0 + cham_in, top), za, zb, t=min(0.5, cham_in))
            else:
                boxes(ybot, top, za, zb, h0, h1)
            continue
        # 경사: 판 + 계단
        ang = math.atan2(abs(yb - ya), zb - za)
        tv = t / math.cos(ang) if ang < math.radians(46) else t / math.sin(ang)
        x0, x1 = (8 - h1, 8 + h1) if center else (8 - h1, 8 - h0)
        lp.side_plane(part, x0, x1, (za, ya), (zb, yb), t=t, mirror=not center)
        n = max(1, int(math.ceil((zb - za) / dz)))
        for i in range(n):
            z0 = za + (zb - za) * i / n
            z1 = za + (zb - za) * (i + 1) / n
            y_lo = min(ya + (yb - ya) * i / n, ya + (yb - ya) * (i + 1) / n)
            top = y_lo - tv * 0.45
            boxes(ybot, top, z0, z1, h0, h1)
