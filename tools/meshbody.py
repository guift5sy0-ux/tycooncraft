# v0.43.73 곡면 차체 공용 생성 (단면 규칙은 슈퍼카와 같음) — 차마다 윤곽 함수 + 칠하기 함수만 다름
import sys, os, math
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from meshcar import U0, umap, Mesh, Loft, lathe, disc, boxmesh, curve, lin, smoothstep, item_obj, display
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
          'well': (12, 12, 13), 'mirror': (70, 84, 104), 'chrome': (200, 204, 210), 'red': (200, 20, 24),
          'rimleather': (24, 24, 26), 'alcantara': (44, 44, 48), 'lred': (255, 40, 30), 'lamber': (255, 140, 24), 'lwhite': (255, 250, 238), 'smoke': (40, 10, 12), 'carbon': (30, 30, 34), 'exin': (8, 8, 8)}
    GLOWSW = ('lred', 'lamber', 'lwhite')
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
        """주변 반사 (스튜디오 하늘): 지평선 바로 위가 가장 밝고 천정은 파랑, 지평선 아래는 짙은 땅 — 경계가 또렷해야 광택으로 보임"""
        ny = n[1]
        sky = np.array([246, 249, 255]) * (1 - smoothstep(0.02, 0.75, ny)) + np.array([128, 168, 222]) * smoothstep(0.02, 0.75, ny)
        gnd = np.array([58, 60, 64]) * (1 - smoothstep(-0.1, -0.7, ny)) + np.array([86, 88, 84]) * smoothstep(-0.1, -0.7, ny)
        k = smoothstep(-0.08, 0.02, ny)
        return sky * k + gnd * (1 - k)

    def spec(self, n):
        """소프트박스 하이라이트 (위 · 살짝 앞에서 비추는 넓은 조명) — 둥근 곳에 맺히는 흰 반사"""
        L = np.array([0.0, 0.93, -0.37])
        d = max(0.0, float(np.dot(np.array(n), L)))
        strip = math.exp(-((n[1] - 0.30) / 0.05) ** 2)          # 옆 어깨를 따라 흐르는 가는 반사 줄
        return min(1.0, d ** 600 * 0.8 + d ** 40 * 0.12 + strip * 0.3)

    # 재질 코드 (텍스처 알파): 게임 안 반사 셰이더가 읽음 (tycooncraft:car_paint). 255 무광 · 254 도장 · 253 금속 · 252 반광 · 251 렌즈 · <250 유리
    CODE = {'paint': 254, 'chrome': 253, 'trim': 252, 'lens': 251}
    SWCODE = {'rimleather': 252, 'paint': 254, 'chrome': 253, 'alu': 253, 'metal': 253, 'mirror': 253, 'carbon': 252, 'black': 252, 'smoke': 251, 'leather': 252, 'screen': 251}

    def finish(self, kind, rgb, X, Y, Z, n):
        """재질별 바탕색 + 가림(AO) + 재질 코드 (RGBA). 반사 · 하이라이트는 게임 안 셰이더가 시점에 따라 계산"""
        rgb = np.array(rgb, dtype=float)
        ao = self.ao(X, Y, Z, n)
        if kind == 'paint':
            return (*np.clip(rgb * 0.92 * ao, 0, 255).astype(int), 254)
        if kind == 'glass':
            return (*np.clip(rgb, 0, 255).astype(int), 150)
        if kind == 'chrome':
            return (*np.clip(np.array([206, 210, 216]) * (0.6 + 0.4 * ao), 0, 255).astype(int), 253)
        if kind == 'trim':        # 반광 검정
            return (*np.clip(rgb * ao, 0, 255).astype(int), 252)
        if kind in self.GLOW:
            return (*np.clip(rgb, 0, 255).astype(int), 255)
        if kind == 'lens':        # 등 렌즈 속 (반사경)
            return (*np.clip(rgb, 0, 255).astype(int), 251)
        # matte (고무 · 그릴 속 · 아래)
        return (*np.clip(rgb * ao, 0, 255).astype(int), 255)

    def swatch(self, name):
        names = list(self.SW)
        k = names.index(name)
        return ((3.0 / 1024), 1 - (k + 0.5) / len(names))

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
        us = np.clip(((np.arange(TW_) + 0.5) / TW_ - U0) / (1 - U0), 0, 1) * (nz_ - 1)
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
            r0 = int(TH_ * (k / len(names)))
            r1 = int(TH_ * ((k + 1) / len(names))) - 1
            img[r0:r1 + 1, 0:7] = (*self.SW[nm], self.SWCODE.get(nm, 255))
            if nm in self.GLOWSW:
                glow[r0:r1 + 1, 0:7] = (*self.SW[nm], 255)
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
                    cx = int(umap((i + 0.5) / (nz_ - 1)) * TW_)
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
                    x0 = int(umap(i / (nz_ - 1)) * TW_); x1 = max(x0 + 1, int(umap((i + 1) / (nz_ - 1)) * TW_))
                    y1 = TH_ - int(j / (np_ - 1) * TH_); y0 = max(0, TH_ - int((j + 1) / (np_ - 1) * TH_))
                    if not (kinds[y0:y1, x0:x1] == 3).any():
                        continue
                    q = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]
                    vids = []
                    for a_, b_ in q:
                        p = G[a_, b_] + N[a_, b_] * 0.025
                        nn = N[a_, b_]
                        vids.append((m.add_v((8 + side * p[0], p[1], p[2])), m.add_vt((umap(a_ / (nz_ - 1)), b_ / (np_ - 1))), m.add_vn(norm((side * nn[0], nn[1], nn[2])))))
                    if side > 0:
                        vids = vids[::-1]
                    m.face('g', vids)
        self._G = G
        self.wells(m)
        self.interior(m)
        self.extras(m)
        mats = {'b': (self.NAME + '_bodytex', False), 'g': (self.NAME + '_glowtex', True)}
        m.warp_z(self.zmap, self.zmap_d)                      # v0.43.84 앞 오버행 줄이기 (앞바퀴 아치 앞쪽만)
        m.write(self.NAME + '_body', mats, only={'b'})
        m.write(self.NAME + '_glow', mats, only={'g'})      # 등: 시동이 걸려야 켜짐 (게임 안에서 따로 그림)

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
        cx = 8 - sx
        # 계기판 후드 (문자판 · 바늘은 게임 안에서 움직이게 그림: CarCockpit)
        # 계기판: 운전대 바로 앞에 넓게 (운전대 림 위로 보이게), 높이는 앞유리 아래로 제한
        zf = dz + 2.05
        lim = min(self.surf_top(sx + 1.9, z) for z in (dz + 1.5, dz + 1.8, zf)) - 0.18
        ctop = min(dy + 2.05, lim)
        cbot = dy + 0.85
        boxmesh(m, 'b', (cx - 1.8, dy - 0.05, dz + 1.45), (cx + 1.8, ctop, zf - 0.02), uv=tb)              # 계기판 몸통
        boxmesh(m, 'b', (cx - 1.85, ctop - 0.12, zf - 0.6), (cx + 1.85, ctop + 0.05, zf + 0.32), uv=tb)    # 차양
        self.cluster_box = (cbot, ctop - 0.14, zf)
        boxmesh(m, 'b', (8 - 1.25, dy - 1.5, dz + 1.75), (8 + 1.25, dy - 0.1, dz + 1.85), uv=tb)            # 가운데 화면 테
        boxmesh(m, 'b', (8 - dh + 0.4, dy - 1.72, dz + 1.8), (8 + dh - 0.4, dy - 1.6, dz + 1.9), uv=ta)    # 알루미늄 띠 (화면 아래)
        # 운전대 기둥 (운전대 자체는 따로: NAME_steer.obj, 게임 안에서 조향에 따라 돎)
        wc = self.steer_center()
        for k in range(4):
            t = k / 4
            zc = dz + 1.0 + (wc[2] - 0.35 - dz - 1.0) * t
            yc = wc[1] - 0.15 - (1 - t) * 0.5
            boxmesh(m, 'b', (cx - 0.26, yc - 0.26, zc), (cx + 0.26, yc + 0.26, zc + (wc[2] - 0.35 - dz - 1.0) / 4 + 0.05), uv=tb)
        # 시동 버튼 (운전대 왼쪽 대시): 테두리만 모델, 불빛은 게임 안에서 상태에 따라
        bx, by = cx - self.STEER_R - 0.85, dy - 0.4      # 운전대 왼쪽 (왼손으로 누름)
        self.prism_z(m, bx, by, dz + 1.75, dz + 1.9, 0.36, ta, 20)
        self.prism_z(m, bx, by, dz + 1.75, dz + 1.93, 0.27, tb, 20)
        self.cockpit = dict(steer=wc, button=(bx, by, dz + 1.94), cluster=(cx, (self.cluster_box[0] + self.cluster_box[1]) / 2, self.cluster_box[2] + 0.01), cluster_w=3.3, cluster_h=self.cluster_box[1] - self.cluster_box[0],
                            screen=(8.0, dy - 0.8, dz + 1.86), screen_w=2.3, screen_h=1.25)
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

    STEER_R = 1.55
    STEER_TILT = 24.0      # 윗부분이 운전자 쪽으로 기움 (도)

    def surf_top(self, ax, z):
        """단면 윗면 높이 (가운데로부터 ax 거리에서)"""
        pts = self.section(z)[14:]
        best = None
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            if min(x0, x1) - 1e-6 <= ax <= max(x0, x1) + 1e-6 and abs(x1 - x0) > 1e-6:
                y = y0 + (y1 - y0) * (ax - x0) / (x1 - x0)
                best = y if best is None else max(best, y)
        return best if best is not None else self.top(z)

    FRONT_OVERHANG = None        # 앞바퀴 중심 ~ 차 앞끝 목표 길이 (None = 그대로)

    def _zwarp(self):
        if self.FRONT_OVERHANG is None:
            return None
        A = self.arches[0][2]
        z0 = self.WZF - A - 0.6                                # 이보다 뒤는 그대로 (아치 · 실내 보존)
        S = z0 - self.ZF
        S2 = S - ((self.WZF - self.ZF) - self.FRONT_OVERHANG)
        k = max(0.52, S2 / S)
        return z0, S, k

    def zmap(self, z):
        w = self._zwarp()
        if w is None or z >= w[0]:
            return z
        z0, S, k = w
        u = min(1.0, (z0 - z) / S)
        h = u - (1 - k) * u * u                                # h(0)=0, h'(0)=1 (부드럽게 이어짐), h(1)=k
        extra = max(0.0, (z0 - z) - S) * (2 * k - 1)            # 앞끝보다 더 앞 (범퍼 등) 은 끝 기울기로
        return z0 - S * h - extra

    def zmap_d(self, z):
        w = self._zwarp()
        if w is None or z >= w[0]:
            return 1.0
        z0, S, k = w
        u = min(1.0, (z0 - z) / S)
        return 1 - 2 * (1 - k) * u

    def steer_center(self):
        c = self.cab
        return (8 - c['seat_x'], c['dash_y'] + 0.2, c['dash_z'] + 3.0)

    def rim_xy(self, th):
        """D 모양 림 (아래가 납작): 각도 th → (x, y) (가운데 기준)"""
        R = self.STEER_R
        x, y = R * math.cos(th), R * math.sin(th)
        flat = -0.80 * R
        if y < flat + 0.25:                                   # 아래쪽을 부드럽게 눌러 납작하게
            t = smoothstep(flat + 0.25, flat - 0.35, y)
            y = y * (1 - t) + flat * t
        return x, y

    def build_steer(self):
        """운전대 (가운데 (8,8,8), 축 = z, 운전자 = +z): D 모양 림 (손 잡는 곳 굵고 엄지 받침), 가죽/알칸타라, 12시 표시,
        모양 낸 3스포크 · 둥근 허브 패드 · 엠블럼 · 회전 표시등 자리 · 버튼. 패들은 따로 (변속 때 움직임)"""
        from meshcar import norm
        m = Mesh()
        S = self.swatch
        R = self.STEER_R
        N, K = 120, 14
        rows = []
        for i in range(N + 1):
            th = 2 * math.pi * i / N
            x, y = self.rim_xy(th)
            # 진행 방향 (림 둘레) 과 안팎 방향
            x2, y2 = self.rim_xy(th + 1e-3)
            tx, ty = x2 - x, y2 - y
            tl = math.hypot(tx, ty); tx, ty = tx / tl, ty / tl
            nx, ny = ty, -tx                                   # 바깥쪽
            # 손 잡는 곳 (3시·9시 ±28°) 은 굵게, 안쪽 엄지 받침 볼록
            g = max(math.exp(-((math.atan2(math.sin(th), math.cos(th))) / 0.42) ** 2),
                    math.exp(-((math.atan2(math.sin(th - math.pi), math.cos(th - math.pi))) / 0.42) ** 2))
            aw = 0.20 + 0.05 * g                               # 림 면 안 굵기 (반)
            ad = 0.25 + 0.06 * g                               # 앞뒤 두께 (반)
            thumb = 0.07 * max(math.exp(-((th - 0.30) / 0.12) ** 2), math.exp(-((th - (math.pi - 0.30)) / 0.12) ** 2),
                                math.exp(-((th - (2 * math.pi - 0.30)) / 0.12) ** 2), math.exp(-((th - (math.pi + 0.30)) / 0.12) ** 2))
            top = math.cos(th - math.pi / 2) > math.cos(0.15)
            grip = g > 0.35
            uv = self.swatch_paint if top else (S('rimleather') if grip else S('alcantara'))
            ring_pts = []
            for k in range(K):
                ph = 2 * math.pi * k / K
                c, sn = math.cos(ph), math.sin(ph)
                inner = max(0.0, -c)                           # 안쪽 (가운데 쪽) 으로 엄지 받침
                rr = aw + thumb * inner * (0.5 + 0.5 * max(0.0, sn))
                px, py, pz = x + nx * c * rr, y + ny * c * rr, sn * ad
                en = norm((nx * c / rr, ny * c / rr, sn / ad))
                ring_pts.append(((8 + px, 8 + py, 8 + pz), en, uv))
            rows.append(ring_pts)
        for i in range(N):
            for k in range(K):
                q = [rows[i][k], rows[i + 1][k], rows[i + 1][(k + 1) % K], rows[i][(k + 1) % K]]
                t = m.add_vt(q[0][2] if rows[i][k][2] == rows[i + 1][k][2] else rows[i][k][2])
                m.face('b', [(m.add_v(p_), t, m.add_vn(n_)) for (p_, n_, _) in q])
        # 스포크 (좌우: 허브에서 림 안쪽까지 넓어지는 판 + 알루미늄 띠, 아래: V 자 두 판)
        for sg in (-1, 1):
            rin = abs(self.rim_xy(0)[0]) - 0.16
            poly = [(0.5, -0.36), (rin, -0.26), (rin, 0.12), (0.5, 0.2)]
            self.prism_poly(m, [(8 + sg * x, 8 + y) for x, y in poly], 7.86, 8.12, S('carbon'))
            self.prism_poly(m, [(8 + sg * x, 8 + y) for x, y in [(0.55, 0.06), (rin, 0.02), (rin, 0.09), (0.55, 0.14)]], 8.12, 8.16, S('alu'))
            for j in range(2):                                                   # 버튼 (둥근)
                self.prism_z(m, 8 + sg * (0.78 + j * 0.3), 7.86, 8.12, 8.19, 0.085, S('screen' if j == 0 else 'alu'), 12)
            ybot = self.rim_xy(-math.pi / 2)[1] + 0.16
            self.prism_poly(m, [(8 + sg * 0.12, 8 - 0.45), (8 + sg * 0.42, 8 - 0.4), (8 + sg * 0.3, 8 + ybot), (8 + sg * 0.06, 8 + ybot)], 7.88, 8.08, S('carbon'))
        # 허브: 둥근 패드 (앞이 볼록) + 엠블럼 + 회전 표시등 자리 (위)
        tb = S('carbon')
        rings = [(0.6, 7.78), (0.6, 8.1), (0.56, 8.2), (0.46, 8.27), (0.3, 8.31), (0.0, 8.32)]
        n = 24
        for (r0, z0), (r1, z1) in zip(rings, rings[1:]):
            for k in range(n):
                a0_, a1_ = 2 * math.pi * k / n, 2 * math.pi * (k + 1) / n
                def P(r, z, a):
                    return (8 + r * math.cos(a), 7.95 + r * 0.82 * math.sin(a), z)
                nz = (r0 - r1) / max(1e-6, math.hypot(r0 - r1, z1 - z0))
                nr = (z1 - z0) / max(1e-6, math.hypot(r0 - r1, z1 - z0))
                q = [(P(r0, z0, a0_), a0_), (P(r0, z0, a1_), a1_), (P(r1, z1, a1_), a1_), (P(r1, z1, a0_), a0_)]
                t = m.add_vt(tb)
                m.face('b', [(m.add_v(p_), t, m.add_vn(norm((nr * math.cos(a_), nr * math.sin(a_), nz)))) for p_, a_ in q])
        self.prism_z(m, 8, 7.95, 8.3, 8.36, 0.17, S('alu'), 20)
        boxmesh(m, 'b', (8 - 0.55, 8.48, 7.98), (8 + 0.55, 8.72, 8.26), uv=tb)                 # 회전 표시등 자리 (LED 는 게임 안에서)
        m.write(self.NAME + '_steer', {'b': (self.NAME + '_bodytex', False)})
        # 패들 (왼 · 오른): 경첩이 (8,8,8) 에 오게 따로 저장
        for sg, nm in ((-1, 'l'), (1, 'r')):
            mp = Mesh()
            poly = [(0.0, -0.32), (0.85, -0.3), (1.08, -0.05), (1.0, 0.28), (0.0, 0.32)]
            self.prism_poly(mp, [(8 + sg * x, 8 + y) for x, y in poly], 7.95, 8.05, S('alu'))
            mp.write(self.NAME + '_paddle_' + nm, {'b': (self.NAME + '_bodytex', False)})

    def prism_poly(self, m, pts, z0, z1, uv):
        """볼록 다각형 (x, y) 을 z0..z1 로 밀어낸 판 (옆면 + 앞뒤 뚜껑)"""
        from meshcar import norm
        t = m.add_vt(uv)
        n = len(pts)
        cx = sum(p[0] for p in pts) / n; cy = sum(p[1] for p in pts) / n
        for k in range(n):
            (xa, ya), (xb, yb) = pts[k], pts[(k + 1) % n]
            ex, ey = xb - xa, yb - ya
            nn = norm((ey, -ex, 0))
            if nn[0] * ((xa + xb) / 2 - cx) + nn[1] * ((ya + yb) / 2 - cy) < 0:
                nn = (-nn[0], -nn[1], 0)
            v = m.add_vn(nn)
            m.face('b', [(m.add_v((xa, ya, z0)), t, v), (m.add_v((xb, yb, z0)), t, v), (m.add_v((xb, yb, z1)), t, v), (m.add_v((xa, ya, z1)), t, v)])
        for z, nz in ((z1, 1), (z0, -1)):
            v = m.add_vn((0, 0, nz))
            c = (m.add_v((cx, cy, z)), t, v)
            for k in range(n):
                m.face('b', [c, (m.add_v((pts[k][0], pts[k][1], z)), t, v), (m.add_v((pts[(k + 1) % n][0], pts[(k + 1) % n][1], z)), t, v)])

    def prism_z(self, m, cx, cy, z0, z1, r, uv, n=8):
        """z 축 각기둥 (앞 뚜껑 포함, 앞 = +z)"""
        from meshcar import norm
        t = m.add_vt(uv)
        pts = [(cx + r * math.cos(2 * math.pi * (k + 0.5) / n), cy + r * math.sin(2 * math.pi * (k + 0.5) / n)) for k in range(n)]
        for k in range(n):
            (xa, ya), (xb, yb) = pts[k], pts[(k + 1) % n]
            nn = m.add_vn(norm((xa + xb - 2 * cx, ya + yb - 2 * cy, 0)))
            m.face('b', [(m.add_v((xa, ya, z0)), t, nn), (m.add_v((xb, yb, z0)), t, nn), (m.add_v((xb, yb, z1)), t, nn), (m.add_v((xa, ya, z1)), t, nn)])
        nf = m.add_vn((0, 0, 1))
        c = (m.add_v((cx, cy, z1)), t, nf)
        for k in range(n):
            (xa, ya), (xb, yb) = pts[k], pts[(k + 1) % n]
            m.face('b', [c, (m.add_v((xa, ya, z1)), t, nf), (m.add_v((xb, yb, z1)), t, nf)])

    def ring(self, m, cx, cy, cz, R, r, uv, n=24, k=8, a0=0.0, a1=2 * math.pi):
        """운전대 고리 (축 = z, 살짝 뒤로 기움 없음)"""
        from meshcar import norm
        t = m.add_vt(uv)
        rows = []
        for i in range(n + 1):
            a = a0 + (a1 - a0) * i / n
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

    # ── 형상 부품 도우미 (뒤 · 앞 디테일) ──
    def _tris(self):
        if getattr(self, '_T', None) is None:
            G = self._G
            A = G[:-1, :-1].reshape(-1, 3); B = G[1:, :-1].reshape(-1, 3); C = G[1:, 1:].reshape(-1, 3); D = G[:-1, 1:].reshape(-1, 3)
            self._T = (np.concatenate([A, A]), np.concatenate([B, C]), np.concatenate([C, D]))
        return self._T

    def surf(self, ax, y, back=True):
        """차체 표면의 z (뒤에서 / 앞에서 쏜 광선이 처음 닿는 곳). ax = 가운데로부터 거리"""
        A, B, C = self._tris()
        o = np.array([ax, y, 1e3 if back else -1e3]); d = np.array([0, 0, -1.0 if back else 1.0])
        e1, e2 = B - A, C - A
        h = np.cross(d, e2); a = (e1 * h).sum(1)
        with np.errstate(all='ignore'):
            f = 1 / a; sv = o - A; u = f * (sv * h).sum(1); q = np.cross(sv, e1); v = f * (q * d).sum(1); t = f * (e2 * q).sum(1)
        ok = (np.abs(a) > 1e-12) & (u >= -1e-6) & (v >= -1e-6) & (u + v <= 1 + 1e-6) & (t > 0)
        if not ok.any():
            return None
        tt = t[ok].min()
        return o[2] + d[2] * tt

    def band(self, m, mat, uvf, uvs, ax0, ax1, y0, y1, depth, n=16, mirror=True, back=True, nf=None):
        """표면을 따라 붙는 도톰한 띠 (등 · 범퍼 몰딩 등): 앞면은 표면에서 depth 만큼 떨어져 곡면을 따라감"""
        from meshcar import norm
        sz = 1 if back else -1
        xs = [ax0 + (ax1 - ax0) * k / n for k in range(n + 1)]
        rows = []
        for x in xs:
            za = self.surf(x, y0, back); zb = self.surf(x, y1, back)
            if za is None or zb is None:
                return False
            rows.append((x, za, zb))
        for sg in ((-1, 1) if mirror else (1,)):
            tf, ts = m.add_vt(uvf), m.add_vt(uvs)
            nF = m.add_vn((0, 0, sz)) if nf is None else m.add_vn(nf)
            nT, nB = m.add_vn((0, 1, 0)), m.add_vn((0, -1, 0))
            for k in range(n):
                (xa, za0, za1), (xb, zb0, zb1) = rows[k], rows[k + 1]
                X = lambda x: 8 + sg * x
                fa0, fa1, fb0, fb1 = za0 + sz * depth, za1 + sz * depth, zb0 + sz * depth, zb1 + sz * depth
                quads = [([(X(xa), y0, fa0), (X(xb), y0, fb0), (X(xb), y1, fb1), (X(xa), y1, fa1)], tf, nF),          # 앞
                         ([(X(xa), y1, fa1), (X(xb), y1, fb1), (X(xb), y1, zb1), (X(xa), y1, za1)], ts, nT),           # 위
                         ([(X(xa), y0, za0), (X(xb), y0, zb0), (X(xb), y0, fb0), (X(xa), y0, fa0)], ts, nB)]           # 아래
                for pts, t, nn in quads:
                    q = [(m.add_v(p), t, nn) for p in pts]
                    if (sg * sz) < 0:
                        q = q[::-1]
                    m.face(mat, q)
            for (x, z0_, z1_), dirx in ((rows[0], -1), (rows[-1], 1)):          # 양 끝 막음
                nE = m.add_vn((sg * dirx, 0, 0))
                pts = [(8 + sg * x, y0, z0_), (8 + sg * x, y0, z0_ + sz * depth), (8 + sg * x, y1, z1_ + sz * depth), (8 + sg * x, y1, z1_)]
                q = [(m.add_v(p), ts, nE) for p in pts]
                if (sg * dirx * sz) > 0:
                    q = q[::-1]
                m.face(mat, q)
        return True

    def tube_z(self, m, cx, cy, z0, z1, r, uvo, uvi, n=20, wall=0.12, sx=1.0):
        """z 축 원통 (배기구 등): 바깥 · 안쪽 벽 + 끝 고리. sx = 가로 늘림 (타원)"""
        from meshcar import norm
        to, ti = m.add_vt(uvo), m.add_vt(uvi)
        ring = lambda rr, z, k: (cx + rr * sx * math.cos(2 * math.pi * k / n), cy + rr * math.sin(2 * math.pi * k / n), z)
        for k in range(n):
            a0, a1 = 2 * math.pi * k / n, 2 * math.pi * (k + 1) / n
            n0, n1 = m.add_vn(norm((math.cos(a0), math.sin(a0), 0))), m.add_vn(norm((math.cos(a1), math.sin(a1), 0)))
            m.face('b', [(m.add_v(ring(r, z0, k)), to, n0), (m.add_v(ring(r, z0, k + 1)), to, n1), (m.add_v(ring(r, z1, k + 1)), to, n1), (m.add_v(ring(r, z1, k)), to, n0)][::-1])
            ri = r - wall
            m.face('b', [(m.add_v(ring(ri, z0, k)), ti, n0), (m.add_v(ring(ri, z0, k + 1)), ti, n1), (m.add_v(ring(ri, z1, k + 1)), ti, n1), (m.add_v(ring(ri, z1, k)), ti, n0)])
            ne = m.add_vn((0, 0, 1))
            m.face('b', [(m.add_v(ring(ri, z1, k)), to, ne), (m.add_v(ring(ri, z1, k + 1)), to, ne), (m.add_v(ring(r, z1, k + 1)), to, ne), (m.add_v(ring(r, z1, k)), to, ne)][::-1])
        # 막힌 속 (안쪽 깊숙이 검은 판)
        nb = m.add_vn((0, 0, 1))
        c = (m.add_v((cx, cy, z1 - 0.5)), ti, nb)
        for k in range(n):
            m.face('b', [c, (m.add_v(ring(r - wall, z1 - 0.5, k + 1)), ti, nb), (m.add_v(ring(r - wall, z1 - 0.5, k)), ti, nb)])

    def extrude_x(self, m, uv, prof, x0, x1, smooth=True):
        """(y, z) 단면을 x0 → x1 로 밀어낸 막대 (날개 · 립 등). 단면은 반시계 (오른쪽(+x)에서 볼 때)"""
        from meshcar import norm
        t = m.add_vt(uv)
        k = len(prof)
        nrm = []
        for i in range(k):
            ya, za = prof[i - 1]; yb, zb = prof[(i + 1) % k]
            dy, dz = yb - ya, zb - za
            nrm.append(norm((0, -dz, dy)))
        cen = (sum(p[0] for p in prof) / k, sum(p[1] for p in prof) / k)
        # 법선이 바깥을 보게 (가운데에서 멀어지는 방향)
        flip = sum((p[0] - cen[0]) * n_[1] + (p[1] - cen[1]) * n_[2] for p, n_ in zip(prof, nrm)) < 0
        if flip:
            nrm = [(0, -a[1], -a[2]) for a in nrm]
        for i in range(k):
            j = (i + 1) % k
            (ya, za), (yb, zb) = prof[i], prof[j]
            if smooth:
                na, nb = m.add_vn(nrm[i]), m.add_vn(nrm[j])
            else:
                fn = norm((0, -(zb - za), yb - ya)); fn = (0, -fn[1], -fn[2]) if flip else fn
                na = nb = m.add_vn(fn)
            q = [(m.add_v((x0, ya, za)), t, na), (m.add_v((x0, yb, zb)), t, nb), (m.add_v((x1, yb, zb)), t, nb), (m.add_v((x1, ya, za)), t, na)]
            if not flip:
                q = q[::-1]
            m.face('b', q)
        for x, sgn in ((x0, -1), (x1, 1)):
            ne = m.add_vn((sgn, 0, 0))
            c = (m.add_v((x, cen[0], cen[1])), t, ne)
            for i in range(k):
                j = (i + 1) % k
                tri = [c, (m.add_v((x, prof[i][0], prof[i][1])), t, ne), (m.add_v((x, prof[j][0], prof[j][1])), t, ne)]
                if (sgn > 0) == (not flip):
                    tri = tri[::-1]
                m.face('b', tri)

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
        img = np.zeros((S, S, 4), dtype=np.uint8)
        img[..., 3] = 255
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
                img[y, x, :3] = c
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
                img[y, x, :3] = c
                img[y, x, 3] = 253 if (c == self.rim_color or c == self.rim_face or c == (150, 150, 156) or c == (110, 110, 116)) else 255
        Image.fromarray(img, 'RGBA').save(os.path.join(TEX, self.NAME + '_wheeltex.png'))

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
        m.vt[k0:] = [(0.05, 0.1)] * (len(m.vt) - k0)     # 림 립: 림 테 색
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
        self.build_steer()
        self.wheel_tex()
        self.build_wheel()
        wh = [(8 - self.WH, self.R, self.WZF), (8 + self.WH, self.R, self.WZF), (8 - self.WH, self.R, self.WZR), (8 + self.WH, self.R, self.WZR)]
        k = dict(self.kit)
        k['front_z'] = self.zmap(k['front_z'])          # 앞 오버행 줄인 만큼 범퍼 킷도
        k['hubs'] = [(8 - self.WH - self.TW / 2 - 0.2, self.R, self.WZF, -1), (8 + self.WH + self.TW / 2 + 0.2, self.R, self.WZF, 1),
                     (8 - self.WH - self.TW / 2 - 0.2, self.R, self.WZR, -1), (8 + self.WH + self.TW / 2 + 0.2, self.R, self.WZR, 1)]
        kits(self.NAME, k, zs=4.0)
        item_obj(self.ITEM, self.NAME + '_body', self.NAME + '_wheel', wh, display(self.item_scale))
        ck = self.cockpit
        print('BUTTON %s %s' % (self.NAME, tuple(round(v, 3) for v in ck['button'])))
        print('COCKPIT %s steer=%s R=%.2f tilt=%.1f cluster=%s %.2fx%.3f screen=%s %.2fx%.2f' % (self.NAME, tuple(round(v, 3) for v in ck['steer']), self.STEER_R, self.STEER_TILT,
              tuple(round(v, 3) for v in ck['cluster']), ck['cluster_w'], ck['cluster_h'], tuple(round(v, 3) for v in ck['screen']), ck['screen_w'], ck['screen_h']))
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
