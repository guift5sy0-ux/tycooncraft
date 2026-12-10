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
        if ya:
            # 아치 위로 옆면 점이 겹쳐 접히지 않게: 휀더는 아치보다 최소 1.0 위로 솟음 (단면이 항상 위로만 올라감)
            bt = max(bt, yA + 1.45)
            hi = bt - 0.75
        for k in range(7):
            y = lo + (hi - lo) * k / 6
            if ya:
                ylo = yA + 0.6
                y = max(y, ylo + (bt - 0.4 - ylo) * k / 7)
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
        if ya:      # 바퀴집 지붕이 보닛 위로 뚫고 나오지 않게: 바퀴집 안쪽 끝까지 휀더 능선 유지 후 보닛으로 내려감
            for k in range(14, len(pts)):
                x, y = pts[k]
                sm = smoothstep(xin - 1.8, xin - 0.1, x)
                pts[k] = (x, max(y, (yA + 0.6) * sm + y * (1 - sm)))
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

    # ── 재질 · 그림자 ─────────────────────────────────────────
    SW = {'interior': (74, 70, 68), 'leather': (112, 50, 34), 'dash': (44, 44, 48), 'screen': (60, 120, 170), 'alu': (175, 178, 184), 'black': (16, 16, 18), 'metal': (150, 152, 158),
          'well': (12, 12, 13), 'mirror': (70, 84, 104), 'chrome': (200, 204, 210), 'red': (200, 20, 24)}
    GLOW = ('lamp', 'drl', 'tail', 'tailbar')

    def ao(self, X, Y, Z, n):
        """주변광 가림: 휠아치 둘레 · 차 아래 · 문턱 아래쪽"""
        a = 1.0
        side = abs(X - 8) > self.WH - self.TW / 2 - 0.3 and abs(n[0]) > 0.35
        for wz, R, A in (self.arches if side else []):
            d = math.hypot(Z - wz, Y - R) - A
            if 0 <= d < 0.8 and Y > R - 1.5:
                a *= 0.8 + 0.2 * (d / 0.8)
        if n[1] < 0:
            a *= 1 - 0.38 * smoothstep(0.1, 0.85, -n[1])      # 아래를 볼수록 부드럽게 어두워짐
        yb = self.yb(Z)
        if Y < yb + 1.2:
            a *= 0.85 + 0.15 * max(0.0, (Y - yb) / 1.2)
        return a

    def env(self, n):
        """주변 반사: 아래(땅 쪽) 어두운 회청 → 위(하늘) 밝은 하늘색, 매끈한 그라데이션"""
        k = smoothstep(-0.25, 0.55, n[1])
        return np.array([92, 98, 110]) * (1 - k) + np.array([222, 232, 246]) * k

    def finish(self, kind, rgb, X, Y, Z, n):
        """재질별 최종 색 (RGBA)"""
        rgb = np.array(rgb, dtype=float)
        ao = self.ao(X, Y, Z, n)
        if kind == 'paint':
            e = self.env(n)
            f = 0.10 + 0.12 * (1 - abs(n[1]))          # 옆면일수록 반사 조금 더 (프레넬 흉내)
            f *= 0.5 + 0.5 * smoothstep(-0.4, 0.1, n[1])
            c = rgb * (1 - f) + e * f
            h = math.exp(-((n[1] - 0.55) / 0.07) ** 2) * 0.10     # 어깨 하이라이트 (부드러운 띠)
            c = c * (1 - h) + np.array([255, 255, 255]) * h
            c = c * ao
            return (*np.clip(c, 0, 255).astype(int), 255)
        if kind == 'glass':
            e = self.env(n)
            c = rgb * 0.7 + e * (0.22 if n[1] < 0.3 else 0.32)
            return (*np.clip(c, 0, 255).astype(int), 150)
        if kind == 'chrome':
            e = self.env(n)
            return (*np.clip(e * 0.85 + 20, 0, 255).astype(int), 255)
        if kind == 'trim':        # 반광 검정
            e = self.env(n)
            c = rgb * 0.85 + e * 0.12
            return (*np.clip(c * ao, 0, 255).astype(int), 255)
        if kind in self.GLOW:
            return (*np.clip(rgb, 0, 255).astype(int), 255)
        if kind == 'lens':        # 등 렌즈 속 (반사경)
            e = self.env(n)
            return (*np.clip(rgb * 0.7 + e * 0.3, 0, 255).astype(int), 255)
        # matte (고무 · 그릴 속 · 아래)
        return (*np.clip(rgb * ao, 0, 255).astype(int), 255)

    def swatch(self, name):
        names = list(self.SW)
        k = names.index(name)
        return ((0.5 / 1024), 1 - (k + 0.5) / len(names) * 0.08)

    # ── 차체 ─────────────────────────────────────────────────
    def build_body(self):
        from meshcar import norm, lathe
        self.SW = dict(Spec.SW, paint=tuple(int(v) for v in self.P))
        self.swatch_paint = self.swatch('paint')
        grid = [[(h, y, z) for (h, y) in self.section(z)] for z in self.zsamples()]
        L = Loft(grid)
        G = L.g
        nz_, np_, _ = G.shape
        N = L.normals()
        TW_, TH_ = 1024, 512
        img = np.zeros((TH_, TW_, 4), dtype=np.uint8)
        glow = np.zeros((TH_, TW_, 4), dtype=np.uint8)
        kinds = np.zeros((TH_, TW_), dtype=np.uint8)
        KC = {'paint': 1, 'glass': 2}
        us = (np.arange(TW_) + 0.5) / TW_ * (nz_ - 1)
        vs = (np.arange(TH_) + 0.5) / TH_ * (np_ - 1)
        i0 = np.clip(us.astype(int), 0, nz_ - 2)
        j0 = np.clip(vs.astype(int), 0, np_ - 2)
        fu, fv = us - i0, vs - j0
        for yy in range(TH_):
            j, b = j0[yy], fv[yy]
            a = fu[:, None]
            P = (G[i0, j] * (1 - a) + G[i0 + 1, j] * a) * (1 - b) + (G[i0, j + 1] * (1 - a) + G[i0 + 1, j + 1] * a) * b
            NN = (N[i0, j] * (1 - a) + N[i0 + 1, j] * a) * (1 - b) + (N[i0, j + 1] * (1 - a) + N[i0 + 1, j + 1] * a) * b
            for xx in range(TW_):
                h, y, z = P[xx]
                nrm = (-NN[xx][0], NN[xx][1], NN[xx][2])
                kind, rgb = self.color(8 - h, y, z, nrm)
                c = self.finish(kind, rgb, 8 - h, y, z, nrm)
                img[TH_ - 1 - yy, xx] = c
                kinds[TH_ - 1 - yy, xx] = KC.get(kind, 3 if kind in self.GLOW else 0)
                if kind in self.GLOW:
                    glow[TH_ - 1 - yy, xx] = c
        # 견본색 (코끝 안 보이는 곳): 실내·검정 등 작은 부품용
        names = list(self.SW)
        for k, nm in enumerate(names):
            r0 = int(TH_ * (k / len(names)) * 0.08)
            r1 = int(TH_ * ((k + 1) / len(names)) * 0.08)
            img[r0:r1 + 1, 0:2] = (*self.SW[nm], 255)
        Image.fromarray(img, 'RGBA').save(os.path.join(TEX, self.NAME + '_bodytex.png'))
        Image.fromarray(glow, 'RGBA').save(os.path.join(TEX, self.NAME + '_glowtex.png'))
        m = Mesh()
        L.emit(m, 'b', cap_front=False, cap_back=False, flat=self.flat)
        # 안쪽 면 (불투명 칸만, 뒤집어서): 문 안쪽 · 천장 · 바닥이 생김 → 유리 너머·1인칭에서 속이 비어 보이지 않음
        iu = self.swatch('interior')
        ti = m.add_vt(iu)
        for side in (-1, 1):
            for i in range(nz_ - 1):
                for j in range(np_ - 1):
                    cx = int((i + 0.5) / (nz_ - 1) * TW_)
                    cy = TH_ - 1 - int((j + 0.5) / (np_ - 1) * TH_)
                    if kinds[min(cy, TH_ - 1), min(cx, TW_ - 1)] == 2:
                        continue
                    q = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]
                    pts = [G[a_, b_] - N[a_, b_] * 0.14 for a_, b_ in q]
                    if np.linalg.norm(np.cross(pts[2] - pts[0], pts[3] - pts[1])) < 1e-6:
                        continue
                    vids = []
                    for (a_, b_), p in zip(q, pts):
                        nn = -N[a_, b_]
                        vids.append((m.add_v((8 + side * p[0], p[1], p[2])), ti, m.add_vn(norm((side * nn[0], nn[1], nn[2])))))
                    if side < 0:
                        vids = vids[::-1]
                    m.face('b', vids)
        # 빛나는 등 (같은 자리에 살짝 띄운 면, 발광 재질 · 등 아닌 칸은 투명)
        for side in (-1, 1):
            for i in range(nz_ - 1):
                for j in range(np_ - 1):
                    x0 = int(i / (nz_ - 1) * TW_); x1 = max(x0 + 1, int((i + 1) / (nz_ - 1) * TW_))
                    y1 = TH_ - int(j / (np_ - 1) * TH_); y0 = max(0, TH_ - int((j + 1) / (np_ - 1) * TH_))
                    if not (kinds[y0:y1, x0:x1] == 3).any():
                        continue
                    q = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]
                    vids = []
                    for a_, b_ in q:
                        p = G[a_, b_] + N[a_, b_] * 0.025
                        nn = N[a_, b_]
                        vids.append((m.add_v((8 + side * p[0], p[1], p[2])), m.add_vt((a_ / (nz_ - 1), b_ / (np_ - 1))), m.add_vn(norm((side * nn[0], nn[1], nn[2])))))
                    if side > 0:
                        vids = vids[::-1]
                    m.face('g', vids)
        self.wells(m)
        self.interior(m)
        self.extras(m)
        m.write(self.NAME + '_body', {'b': (self.NAME + '_bodytex', False), 'g': (self.NAME + '_glowtex', True)})

    def wells(self, m):
        """휠하우스: 아치 안쪽 반원통 (안을 봄, 높이는 보닛 아래로 제한) + 가운데 쪽 벽"""
        from meshcar import norm
        t = self.swatch('well')
        tv = m.add_vt(t)
        n = 24
        for wz, R, A in self.arches:
            xin = min(self.WH - self.TW / 2 - 0.45, self.W(wz) - 0.8)
            r = A + 0.05
            pts = []
            for k in range(n + 1):
                a = -0.25 + (math.pi + 0.5) * k / n
                zz = wz + r * math.cos(a)
                cap = min(self.top(zz), self.belt(zz)) - 0.2
                pts.append((min(R + r * math.sin(a), cap), zz, a))
            for sg in (-1, 1):
                x0, x1 = 8 + sg * xin, 8 + sg * (self.W(wz) - 0.3)
                for k in range(n):
                    (ya, za, aa), (yb2, zb, ab) = pts[k], pts[k + 1]
                    na = m.add_vn(norm((0, -math.sin(aa), -math.cos(aa))))
                    nb = m.add_vn(norm((0, -math.sin(ab), -math.cos(ab))))
                    q = [(m.add_v((x0, ya, za)), tv, na), (m.add_v((x1, ya, za)), tv, na), (m.add_v((x1, yb2, zb)), tv, nb), (m.add_v((x0, yb2, zb)), tv, nb)]
                    if sg > 0:
                        q = q[::-1]
                    m.face('b', q)
                # 가운데 쪽 벽
                c = m.add_v((x0, R, wz))
                nv = m.add_vn((-sg, 0, 0))
                for k in range(n):
                    (ya, za, _), (yb2, zb, _) = pts[k], pts[k + 1]
                    tri = [(c, tv, nv), (m.add_v((x0, ya, za)), tv, nv), (m.add_v((x0, yb2, zb)), tv, nv)]
                    if sg > 0:
                        tri = tri[::-1]
                    m.face('b', tri)

    def interior(self, m):
        """기본 실내: 대시보드 · 운전대 · 센터콘솔 · 앞좌석 2 · 뒷좌석 (spec.cab = dict(floor, seat_x, seat_z, rear_z, dash_z, dash_y, dash_h))"""
        c = getattr(self, 'cab', None)
        if not c:
            return
        td, tl, tb, tm = self.swatch('dash'), self.swatch('leather'), self.swatch('black'), self.swatch('metal')
        f, sx, sz, dz, dy, dh = c['floor'], c['seat_x'], c['seat_z'], c['dash_z'], c['dash_y'], c['dash_h']
        boxmesh(m, 'b', (8 - dh, dy - 1.6, dz), (8 + dh, dy, dz + 1.8), uv=td)                       # 대시보드
        boxmesh(m, 'b', (8 - dh + 0.4, dy - 0.25, dz - 0.4), (8 + dh - 0.4, dy + 0.05, dz + 1.0), uv=td)
        boxmesh(m, 'b', (8 - 1.0, f, dz + 1.2), (8 + 1.0, f + 1.9, sz + 2.8), uv=td)                 # 센터콘솔
        ts, ta = self.swatch('screen'), self.swatch('alu')
        boxmesh(m, 'b', (8 - sx - 1.2, dy - 0.1, dz + 0.4), (8 - sx + 1.2, dy + 0.75, dz + 1.3), uv=tb)        # 계기판 후드
        boxmesh(m, 'b', (8 - sx - 1.0, dy - 0.05, dz + 1.3), (8 - sx + 1.0, dy + 0.6, dz + 1.34), uv=ts)       # 계기판 화면
        boxmesh(m, 'b', (8 - 1.1, dy - 1.4, dz + 1.8), (8 + 1.1, dy - 0.2, dz + 1.86), uv=ts)                  # 가운데 화면
        boxmesh(m, 'b', (8 - dh + 0.4, dy - 0.75, dz + 1.8), (8 + dh - 0.4, dy - 0.6, dz + 1.9), uv=ta)        # 알루미늄 띠
        self.ring(m, 8 - sx, dy + 0.05, dz + 2.3, 1.15, 0.17, tb)                                     # 운전대
        boxmesh(m, 'b', (8 - sx - 0.15, dy - 0.15, dz + 1.6), (8 - sx + 0.15, dy + 0.15, dz + 2.3), uv=tm)
        for x in (-sx, sx):                                                                             # 앞좌석 (버킷)
            boxmesh(m, 'b', (8 + x - 1.9, f + 0.4, sz), (8 + x + 1.9, f + 1.5, sz + 3.0), uv=tl)
            boxmesh(m, 'b', (8 + x - 2.1, f + 1.2, sz + 0.2), (8 + x - 1.6, f + 2.1, sz + 2.8), uv=tl)
            boxmesh(m, 'b', (8 + x + 1.6, f + 1.2, sz + 0.2), (8 + x + 2.1, f + 2.1, sz + 2.8), uv=tl)
            boxmesh(m, 'b', (8 + x - 1.9, f + 1.3, sz + 2.8), (8 + x + 1.9, f + 5.6, sz + 3.6), uv=tl)
            boxmesh(m, 'b', (8 + x - 1.0, f + 5.6, sz + 2.9), (8 + x + 1.0, f + 6.6, sz + 3.5), uv=tl)
        if c.get('rear_z') is not None:
            rz = c['rear_z']
            boxmesh(m, 'b', (8 - sx - 2.0, f + 0.4, rz), (8 + sx + 2.0, f + 1.5, rz + 2.8), uv=tl)
            boxmesh(m, 'b', (8 - sx - 2.0, f + 1.3, rz + 2.6), (8 + sx + 2.0, f + 5.0, rz + 3.4), uv=tl)

    def ring(self, m, cx, cy, cz, R, r, uv, n=24, k=8):
        """운전대 고리 (축 = z, 살짝 뒤로 기움 없음)"""
        from meshcar import norm
        t = m.add_vt(uv)
        rows = []
        for i in range(n + 1):
            a = 2 * math.pi * i / n
            row = []
            for j in range(k + 1):
                b = 2 * math.pi * j / k
                nx, ny, nzv = math.cos(a) * math.cos(b), math.sin(a) * math.cos(b), math.sin(b)
                p = (cx + (R + r * math.cos(b)) * math.cos(a), cy + (R + r * math.cos(b)) * math.sin(a), cz + r * math.sin(b))
                row.append((m.add_v(p), t, m.add_vn(norm((nx, ny, nzv)))))
            rows.append(row)
        for i in range(n):
            for j in range(k):
                m.face('b', [rows[i][j], rows[i][j + 1], rows[i + 1][j + 1], rows[i + 1][j]])

    def pod(self, m, x_base, x_tip, y, z, ry=0.5, rz=0.75, sg=1):
        """사이드 미러: 받침대 + 둥근 머리 (차체색) + 뒤쪽 거울"""
        from meshcar import norm
        tp = self.swatch_paint
        tb = self.swatch('black')
        tm = self.swatch('mirror')
        # 받침대
        boxmesh(m, 'b', (min(x_base, x_base + sg * 0.7), y - 0.55, z - 0.15), (max(x_base, x_base + sg * 0.7), y - 0.1, z + 0.25), uv=tb)
        # 머리: x 축을 따라 둥근 단면 (타원)
        n = 16
        xs = [x_base + sg * d for d in (0.4, 0.55, 0.9, 1.25, 1.5, 1.6)]
        sc = [0.55, 0.85, 1.0, 0.95, 0.7, 0.3]
        rows = []
        for xv, k in zip(xs, sc):
            row = []
            for a in range(n + 1):
                t = 2 * math.pi * a / n
                p = (xv, y + 0.2 + ry * k * math.sin(t), z + rz * k * math.cos(t))
                row.append((m.add_v(p), m.add_vt(tp if math.cos(t) < 0.3 else tm), m.add_vn(norm((sg * 0.3, math.sin(t), math.cos(t))))))
            rows.append(row)
        for r in range(len(rows) - 1):
            for a in range(n):
                q = [rows[r][a], rows[r + 1][a], rows[r + 1][a + 1], rows[r][a + 1]]
                if sg > 0:
                    q = q[::-1]
                m.face('b', q)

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
