# v0.43.71 고급 차체 조각기: 차를 앞뒤로 얇게(0.5단위 = 1/16블록) 썰어서
#   측면 윤곽(높이) · 평면 윤곽(폭) · 단면(텀블홈)을 그대로 따라가게 쌓는다.
#   - 둥근(또는 각진) 휠아치를 단면에서 깎아냄 + 안쪽은 어두운 휠하우스
#   - 실내 구간은 속을 비워서(문·창 두께만) 1인칭에서 밖이 보이고, 문 안쪽·바닥·천장이 칠해짐
#   - 가려지는 면은 빼서 텍스처를 아낌
# 좌표: 모델 단위 (8단위 = 1블록 ≈ 실제 0.1m), 중심 x=8, 바닥 y=0, 앞 = -Z
import math
from carlib import Model, rot

E = 0.02


def frange(a, b, d):
    n = max(1, int(round((b - a) / d)))
    return [a + (b - a) * i / n for i in range(n + 1)]


def lerp(a, b, t):
    return a + (b - a) * t


def ramp(z, pts):
    """구간 선형 보간: pts = [(z, v), ...] (z 오름차순)"""
    if z <= pts[0][0]:
        return pts[0][1]
    for (za, va), (zb, vb) in zip(pts, pts[1:]):
        if z <= zb:
            t = (z - za) / (zb - za) if zb > za else 0
            return va + (vb - va) * t
    return pts[-1][1]


def smooth(z, pts):
    """구간 코사인 보간 (부드러운 곡선)"""
    if z <= pts[0][0]:
        return pts[0][1]
    for (za, va), (zb, vb) in zip(pts, pts[1:]):
        if z <= zb:
            t = (z - za) / (zb - za) if zb > za else 0
            t = (1 - math.cos(t * math.pi)) / 2
            return va + (vb - va) * t
    return pts[-1][1]


class Band:
    __slots__ = ('x0', 'x1', 'y0', 'y1', 'part', 'faces')

    def __init__(self, x0, x1, y0, y1, part, faces=None):
        self.x0, self.x1, self.y0, self.y1, self.part, self.faces = x0, x1, y0, y1, part, faces


class Car:
    def __init__(self, paint):
        self.m = Model(paint)
        self.arches = []   # (wz, wy, A, xin, kind)

    def arch(self, wz, wy, A, xin, kind='round'):
        """xin: 중심에서 이 거리 바깥만 깎음 (바퀴 안쪽 면). kind: round · hex(각진 육각) · square(각진 사각)"""
        self.arches.append((wz, wy, A, xin, kind))

    def arch_top(self, zc):
        for (wz, wy, A, xin, kind) in self.arches:
            d = abs(zc - wz)
            if d < A:
                if kind == 'round':
                    ya = wy + math.sqrt(A * A - d * d)
                elif kind == 'hex':
                    ya = wy + min(A * 0.78, (A - d) * 1.35)
                else:
                    ya = wy + A * 0.85
                return ya, xin
        return None

    def sweep(self, z0, z1, section, dz=0.5, hollow=None):
        """section(zc) → [(y0, y1, hw, part[, faces]) ...] 아래에서 위로.
        hollow(zc) → (floor_y, wall, top_y) 또는 None: floor_y~top_y 사이 띠는 양옆 벽(두께 wall)만 남김."""
        zs = frange(z0, z1, dz)
        slices = []
        for za, zb in zip(zs, zs[1:]):
            zc = (za + zb) / 2
            out = []
            at = self.arch_top(zc)
            hol = hollow(zc) if hollow else None
            for b in section(zc):
                y0, y1, hw, part = b[0], b[1], b[2], b[3]
                faces = b[4] if len(b) > 4 else None
                hin = b[5] if len(b) > 5 else None   # 있으면 양옆 두 조각 (hin~hw): 펜더 마루 등
                if y1 - y0 < 0.01 or hw <= 0:
                    continue
                if hin is not None:
                    if hw - hin < 0.05:
                        continue
                    pieces = [Band(8 - hw, 8 - hin, y0, y1, part, faces), Band(8 + hin, 8 + hw, y0, y1, part, faces)]
                else:
                    pieces = [Band(8 - hw, 8 + hw, y0, y1, part, faces)]
                # 실내: 속 비우기
                if hol:
                    fy, wall, ty = hol
                    np_ = []
                    for p in pieces:
                        if p.y1 <= fy + E or p.y0 >= ty - E or p.x1 - p.x0 <= 2 * wall + 0.2 or (p.part == 'glass' and p.faces):
                            np_.append(p)
                            continue
                        if p.y0 < fy:
                            np_.append(Band(p.x0, p.x1, p.y0, fy, p.part if p.part != 'glass' else 'paint', p.faces))
                        ya, yb = max(p.y0, fy), min(p.y1, ty)
                        lf = rf = p.faces
                        if p.part == 'glass':   # 옆유리: 바깥면만 (안에서 보면 투명)
                            lf, rf = ['west', 'up', 'north', 'south'], ['east', 'up', 'north', 'south']
                        np_.append(Band(p.x0, p.x0 + wall, ya, yb, p.part, lf))
                        np_.append(Band(p.x1 - wall, p.x1, ya, yb, p.part, rf))
                        if p.y1 > ty:
                            np_.append(Band(p.x0, p.x1, ty, p.y1, p.part, p.faces))
                    pieces = np_
                # 휠아치 깎기
                if at:
                    ya, xin = at
                    np_ = []
                    for p in pieces:
                        if p.y0 >= ya - E:
                            np_.append(p)
                            continue
                        for (a, c) in ((p.x0, min(p.x1, 8 - xin)), (max(p.x0, 8 + xin), p.x1)):
                            if c - a > E and p.y1 > ya:
                                np_.append(Band(a, c, max(p.y0, ya), p.y1, p.part, p.faces))
                        a, c = max(p.x0, 8 - xin), min(p.x1, 8 + xin)
                        if c - a > E:
                            if p.y0 < ya:
                                np_.append(Band(a, c, p.y0, min(p.y1, ya), 'well' if p.part != 'glass' else p.part, p.faces))
                            if p.y1 > ya:
                                np_.append(Band(a, c, ya, p.y1, p.part, p.faces))
                    pieces = np_
                out.extend(pieces)
            slices.append((za, zb, out))
        self._emit(slices)

    @staticmethod
    def _covers(c, b, yz=True):
        return c.x0 <= b.x0 + E and c.x1 >= b.x1 - E and c.y0 <= b.y0 + E and c.y1 >= b.y1 - E

    def _emit(self, slices):
        for i, (za, zb, bands) in enumerate(slices):
            prev = slices[i - 1][2] if i > 0 else []
            nxt = slices[i + 1][2] if i + 1 < len(slices) else []
            for b in bands:
                faces = []
                if not any(self._covers(c, b) for c in prev if c.part != 'glass' or b.part == 'glass'):
                    faces.append('north')
                if not any(self._covers(c, b) for c in nxt if c.part != 'glass' or b.part == 'glass'):
                    faces.append('south')
                if not any(abs(c.y0 - b.y1) < E and c.x0 <= b.x0 + E and c.x1 >= b.x1 - E for c in bands if c is not b):
                    faces.append('up')
                if not any(abs(c.y1 - b.y0) < E and c.x0 <= b.x0 + E and c.x1 >= b.x1 - E for c in bands if c is not b):
                    faces.append('down')
                if not any(abs(c.x1 - b.x0) < E and c.y0 <= b.y0 + E and c.y1 >= b.y1 - E for c in bands if c is not b):
                    faces.append('west')
                if not any(abs(c.x0 - b.x1) < E and c.y0 <= b.y0 + E and c.y1 >= b.y1 - E for c in bands if c is not b):
                    faces.append('east')
                if b.faces is not None:
                    faces = [f for f in faces if f in b.faces]
                if faces:
                    self.m.add(b.part, [b.x0, b.y0, za], [b.x1, b.y1, zb], faces=faces, edges=False)

    def box(self, part, f, t, r=None, faces=None):
        self.m.add(part, f, t, r, faces)

    def mirror_box(self, part, f, t, r=None, faces=None):
        """x=8 기준 좌우 한 쌍"""
        self.m.add(part, f, t, r, faces)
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
