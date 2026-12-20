# v0.43.86 승용차 실내 (모든 곡면 차 공용): 곡면 대시보드 · 계기판 후드 · 송풍구 · 센터 스택 · 콘솔 (기어 · 컵홀더 · 팔걸이)
#   조형 버킷 시트 (옆 지지대 · 가운데 무늬 · 머리받침) · 뒷좌석 · 도어 트림 (팔걸이 · 손잡이 · 스피커) · 바닥 매트 · 룸미러 · 햇빛 가리개
# 좌표는 meshbody 와 같음 (모델 단위, 가운데 x=8, 앞 = -z, 운전석 = -x 쪽)
import math
import numpy as np
from meshcar import norm, boxmesh, smoothstep


# ── 기본 도형 ──────────────────────────────────────────────
def sweep(m, rows, uvf, caps=True, mat='b'):
    """rows[i] = 닫힌 단면 점들 (모두 같은 개수). 이웃 점으로 매끈한 법선 → 단면 둘레 면 + 양 끝 막음.
    uvf(i, k) = 면 (i, k)~(i+1, k+1) 의 견본 uv (또는 None = 그 면 생략)"""
    R = np.array(rows, dtype=float)
    n, K, _ = R.shape
    C = R.mean(axis=1)
    N = np.zeros_like(R)
    for i in range(n):
        a, b = R[max(0, i - 1)], R[min(n - 1, i + 1)]
        di = b - a
        for k in range(K):
            dk = R[i, (k + 1) % K] - R[i, (k - 1) % K]
            N[i, k] = np.cross(di[k], dk)
    l = np.linalg.norm(N, axis=-1, keepdims=True)
    N = N / np.maximum(l, 1e-9)
    if (N * (R - C[:, None, :])).sum() < 0:
        N = -N
    vid = [[m.add_v(tuple(R[i, k])) for k in range(K)] for i in range(n)]
    nid = [[m.add_vn(tuple(N[i, k])) for k in range(K)] for i in range(n)]
    for i in range(n - 1):
        for k in range(K):
            uv = uvf(i, k)
            if uv is None:
                continue
            k2 = (k + 1) % K
            pts = [R[i, k], R[i + 1, k], R[i + 1, k2], R[i, k2]]
            if np.linalg.norm(np.cross(pts[2] - pts[0], pts[3] - pts[1])) < 1e-9:
                continue
            t = m.add_vt(uv)
            m.face(mat, [(vid[i][k], t, nid[i][k]), (vid[i + 1][k], t, nid[i + 1][k]), (vid[i + 1][k2], t, nid[i + 1][k2]), (vid[i][k2], t, nid[i][k2])])
    if caps:
        for i, sgn in ((0, -1), (n - 1, 1)):
            j = 1 if i == 0 else n - 2
            d = (C[i] - C[j]) if n > 1 else np.array([0, 0, 1.0])
            d = d / (np.linalg.norm(d) + 1e-9)
            cn = m.add_vn(tuple(d))
            uv = uvf(min(i, n - 2), 0) or uvf(min(i, n - 2), K // 2)
            if uv is None:
                continue
            t = m.add_vt(uv)
            c = m.add_v(tuple(C[i]))
            for k in range(K):
                m.face(mat, [(c, t, cn), (vid[i][k], t, cn), (vid[i][(k + 1) % K], t, cn)])


def rrect(w, h, r, n=3):
    """가운데 (0,0) 둥근 직사각형 (반시계), 너비 w 높이 h 모서리 r"""
    r = min(r, w / 2 - 1e-3, h / 2 - 1e-3)
    pts = []
    for cx, cy, a0 in ((w / 2 - r, -h / 2 + r, -90), (w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 90), (-w / 2 + r, -h / 2 + r, 180)):
        for k in range(n + 1):
            a = math.radians(a0 + 90 * k / n)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def prism_y(m, cx, cz, y0, y1, r, uv, n=14, top=True):
    """y 축 원기둥 (위 뚜껑)"""
    t = m.add_vt(uv)
    P = [(cx + r * math.cos(2 * math.pi * k / n), cz + r * math.sin(2 * math.pi * k / n)) for k in range(n)]
    for k in range(n):
        (xa, za), (xb, zb) = P[k], P[(k + 1) % n]
        nn = m.add_vn(norm((xa + xb - 2 * cx, 0, za + zb - 2 * cz)))
        m.face('b', [(m.add_v((xa, y0, za)), t, nn), (m.add_v((xb, y0, zb)), t, nn), (m.add_v((xb, y1, zb)), t, nn), (m.add_v((xa, y1, za)), t, nn)])
    if top:
        nu = m.add_vn((0, 1, 0))
        c = (m.add_v((cx, y1, cz)), t, nu)
        for k in range(n):
            m.face('b', [c, (m.add_v((P[k][0], y1, P[k][1])), t, nu), (m.add_v((P[(k + 1) % n][0], y1, P[(k + 1) % n][1])), t, nu)])


def prism_x(m, cy, cz, x0, x1, r, uv, n=16, face=1):
    """x 축 원기둥 (face 쪽 뚜껑: +1 = x1 쪽, -1 = x0 쪽)"""
    t = m.add_vt(uv)
    P = [(cy + r * math.cos(2 * math.pi * k / n), cz + r * math.sin(2 * math.pi * k / n)) for k in range(n)]
    for k in range(n):
        (ya, za), (yb, zb) = P[k], P[(k + 1) % n]
        nn = m.add_vn(norm((0, ya + yb - 2 * cy, za + zb - 2 * cz)))
        m.face('b', [(m.add_v((x0, ya, za)), t, nn), (m.add_v((x0, yb, zb)), t, nn), (m.add_v((x1, yb, zb)), t, nn), (m.add_v((x1, ya, za)), t, nn)])
    xe = x1 if face > 0 else x0
    nf = m.add_vn((face, 0, 0))
    c = (m.add_v((xe, cy, cz)), t, nf)
    for k in range(n):
        m.face('b', [c, (m.add_v((xe, P[k][0], P[k][1])), t, nf), (m.add_v((xe, P[(k + 1) % n][0], P[(k + 1) % n][1])), t, nf)])


def prism_zr(m, cx, cy, z0, z1, r, uv, n=16):
    """z 축 원기둥 (+z 뚜껑) — 운전자 쪽을 보는 둥근 버튼 · 송풍구 · 손잡이"""
    t = m.add_vt(uv)
    P = [(cx + r * math.cos(2 * math.pi * k / n), cy + r * math.sin(2 * math.pi * k / n)) for k in range(n)]
    for k in range(n):
        (xa, ya), (xb, yb) = P[k], P[(k + 1) % n]
        nn = m.add_vn(norm((xa + xb - 2 * cx, ya + yb - 2 * cy, 0)))
        m.face('b', [(m.add_v((xa, ya, z0)), t, nn), (m.add_v((xb, yb, z0)), t, nn), (m.add_v((xb, yb, z1)), t, nn), (m.add_v((xa, ya, z1)), t, nn)])
    nf = m.add_vn((0, 0, 1))
    c = (m.add_v((cx, cy, z1)), t, nf)
    for k in range(n):
        m.face('b', [c, (m.add_v((P[k][0], P[k][1], z1)), t, nf), (m.add_v((P[(k + 1) % n][0], P[(k + 1) % n][1], z1)), t, nf)])


def blob(m, c, rx, ry, rz, uv, n=14, k=8):
    """타원체 (기어 손잡이 등)"""
    rows = []
    for i in range(1, k):
        ph = -math.pi / 2 + math.pi * i / k
        rows.append([(c[0] + rx * math.cos(ph) * math.cos(2 * math.pi * j / n), c[1] + ry * math.sin(ph), c[2] + rz * math.cos(ph) * math.sin(2 * math.pi * j / n)) for j in range(n)])
    sweep(m, rows, lambda i, j: uv)


# ── 실내 ──────────────────────────────────────────────────
class Interior:
    def __init__(self, spec, m):
        self.s, self.m = spec, m
        c = spec.cab
        self.c = c
        self.S = spec.swatch
        self.f, self.sx, self.sz, self.dz, self.dy = c['floor'], c['seat_x'], c['seat_z'], c['dash_z'], c['dash_y']
        self.eye = self.dy + 2.9
        # 대시보드 너비: 양쪽 문 안쪽 벽에 맞춤
        self.dh = min(self.wall(z, y) for z in (self.dz + 0.3, self.dz + 1.0, self.dz + 1.7) for y in (self.dy - 2.4, self.dy - 1.2, self.dy)) - 0.08

    # 차체 안쪽 벽 x (가운데로부터): 단면에서 높이 y 를 지나는 옆면 중 가장 바깥
    def wall(self, z, y):
        pts = self.s.section(z)
        best = None
        for (x0, y0), (x1, y1) in zip(pts[3:], pts[4:]):
            if min(y0, y1) - 1e-6 <= y <= max(y0, y1) + 1e-6 and abs(y1 - y0) > 1e-6:
                x = x0 + (x1 - x0) * (y - y0) / (y1 - y0)
                best = x if best is None else max(best, x)
        return (best if best is not None else self.s.W(z) - 0.4) - 0.16

    def top_lim(self, ax, z):
        return self.s.surf_top(ax, z) - 0.4

    def build(self):
        self.floor()
        self.dash()
        self.cluster()
        self.center_stack()
        self.column()
        self.console()
        for x in (-self.sx, self.sx):
            self.bucket(8 + x)
        if self.c.get('rear_z') is not None:
            self.bench(self.c['rear_z'])
        self.doors()
        self.roof()

    # ── 바닥 ──
    def floor(self):
        f, S = self.f, self.S
        z1 = (self.c['rear_z'] + 3.6) if self.c.get('rear_z') is not None else self.sz + 4.0
        z1 = min(z1, self.c.get('interior_z1', 1e9))
        z0_ = self.dz + 0.4
        w = min(self.wall(z, f - 0.3) for z in np.linspace(z0_, z1, 7)) - 0.05
        yb = max(self.s.yb(z) for z in np.linspace(z0_, z1, 7)) + 0.05
        boxmesh(self.m, 'b', (8 - w, yb, z0_), (8 + w, f - 0.3, z1), uv=S('carpet'))
        # 운전석 발판 매트 · 페달
        cx = 8 - self.sx
        boxmesh(self.m, 'b', (cx - 1.5, f - 0.3, self.dz + 0.9), (cx + 1.5, f - 0.24, self.sz - 0.2), uv=S('black'))
        boxmesh(self.m, 'b', (cx + 0.7, f - 0.25, self.dz + 1.1), (cx + 1.25, f + 0.1, self.dz + 1.5), uv=S('alu'))     # 가속 페달
        boxmesh(self.m, 'b', (cx - 0.5, f - 0.25, self.dz + 1.2), (cx + 0.35, f + 0.35, self.dz + 1.55), uv=S('alu'))    # 브레이크

    # ── 대시보드: x 를 따라 단면을 이은 곡면 (앞유리 아래로 높이 제한) ──
    def dash_profile(self, ax):
        dz, dy = self.dz, self.dy
        P = [(dy - 3.0, dz - 0.4), (dy + 0.1, dz - 1.6), (dy + 0.38, dz - 0.3), (dy + 0.34, dz + 0.75), (dy + 0.12, dz + 1.35),
             (dy - 0.22, dz + 1.62), (dy - 0.62, dz + 1.71), (dy - 1.0, dz + 1.72), (dy - 1.55, dz + 1.68), (dy - 2.05, dz + 1.55),
             (dy - 2.55, dz + 1.2), (dy - 3.0, dz + 0.65)]
        out = []
        s = self.s
        for k, (y, z) in enumerate(P):
            lim = self.top_lim(ax + 0.2, z)
            if k == 1:
                y = lim                                              # 앞 끝은 앞유리 밑까지 올라가 틈이 없게
            elif k == 2:
                y = max(y, lim - 0.9)
            y = min(y, lim)
            a = s.arch(z)                                            # 앞바퀴집 위로 (바퀴집 안으로 뚫고 나오지 않게)
            xin = min(s.WH - s.TW / 2 - 0.45, s.W(z) - 0.8)
            if a is not None and ax > xin - 0.7:
                y = max(y, min(a + 0.3, lim - 0.3 if lim is not None else a + 0.3))
            out.append((y, z))
        return out

    def dash_uv(self, k):
        S = self.S
        if k in (0, 1, 2, 3, 4):
            return S('dashtop')
        if k in (5, 6):
            return S('accent')
        if k in (7, 8):
            return S('dashmid')
        return S('dashlow')

    def dash(self):
        dh = self.dh
        xs = list(np.linspace(-dh, dh, 33))
        rows = []
        for x in xs:
            ax = abs(x)
            prof = self.dash_profile(ax)
            e = smoothstep(dh - 0.6, dh, ax)                            # 문 쪽 끝은 살짝 둥글게
            cy = sum(p[0] for p in prof) / len(prof); cz = sum(p[1] for p in prof) / len(prof)
            prof = [(cy + (y - cy) * (1 - 0.25 * e), cz + (z - cz) * (1 - 0.25 * e)) for y, z in prof]
            rows.append([(8 + x, y, z) for y, z in prof])
        sweep(self.m, rows, lambda i, k: self.dash_uv(k))
        S, m, dz, dy = self.S, self.m, self.dz, self.dy
        # 조수석 앞 수납함 이음선 · 손잡이
        gx0, gx1 = 8 + 1.6, 8 + min(dh - 0.6, 6.2)
        for y in (dy - 1.05, dy - 2.0):
            boxmesh(m, 'b', (gx0, y, dz + 1.6), (gx1, y + 0.05, dz + 1.75 + (0.02 if y > dy - 1.5 else -0.1)), uv=S('black'))
        boxmesh(m, 'b', ((gx0 + gx1) / 2 - 0.5, dy - 1.25, dz + 1.62), ((gx0 + gx1) / 2 + 0.5, dy - 1.15, dz + 1.8), uv=S('alu'))
        # 양 끝 둥근 송풍구 (금속 테 + 검은 속 + 날개)
        for sg in (-1, 1):
            vx, vy = 8 + sg * (dh - 1.0), dy - 0.75
            prism_zr(m, vx, vy, dz + 1.45, dz + 1.82, 0.5, S('alu'), 18)
            prism_zr(m, vx, vy, dz + 1.5, dz + 1.84, 0.4, S('vent'), 18)
            for k in (-1, 0, 1):
                boxmesh(m, 'b', (vx - 0.36, vy + k * 0.16 - 0.025, dz + 1.74), (vx + 0.36, vy + k * 0.16 + 0.025, dz + 1.86), uv=S('dashtop'))

    # ── 계기판: 둥근 후드 + 검은 문자판 (바늘은 게임 안에서) ──
    def cluster(self):
        s, m, S, dz, dy = self.s, self.m, self.S, self.dz, self.dy
        cx = 8 - self.sx
        zf = dz + 2.05
        lim = min(s.surf_top(self.sx + 1.9, z) for z in (dz + 1.4, dz + 1.6, dz + 1.8, zf, zf + 0.4)) - 0.2
        ctop = min(dy + 2.05, lim)
        cbot = dy + 0.85
        boxmesh(m, 'b', (cx - 1.8, dy - 0.05, dz + 1.45), (cx + 1.8, ctop - 0.1, zf - 0.02), uv=S('black'))      # 문자판 바탕
        s.cluster_box = (cbot, ctop - 0.14, zf)
        rows = []
        for t in np.linspace(-1, 1, 15):
            x = cx + t * 1.98
            k = 1 - 0.18 * t * t                                    # 끝으로 갈수록 낮게 (둥근 눈썹)
            yt = dy + (ctop + 0.08 - dy) * k
            ytl = dy + (ctop - 0.08 - dy) * k
            prof = [(dy - 0.1, dz + 1.3), (yt - 0.3, dz + 1.35), (yt, dz + 1.6), (yt + 0.02, zf - 0.15), (ytl, zf + 0.42),
                    (ytl - 0.2, zf + 0.42), (ytl - 0.18, zf - 0.02), (dy - 0.1, zf - 0.02)]
            rows.append([(x, y, z) for y, z in prof])
        sweep(m, rows, lambda i, k: S('dashtop') if k < 5 else S('black'))
        boxmesh(m, 'b', (cx - 1.7, cbot - 0.12, zf - 0.04), (cx + 1.7, cbot - 0.06, zf + 0.04), uv=S('accent'))   # 문자판 아래 금속 테

    # ── 가운데 화면 테 · 송풍구 · 공조 패널 ──
    def center_stack(self):
        m, S, dz, dy = self.m, self.S, self.dz, self.dy
        boxmesh(m, 'b', (8 - 1.3, dy - 1.5, dz + 1.62), (8 + 1.3, dy - 0.1, dz + 1.85), uv=S('piano'))     # 화면 테 (화면은 게임 안에서 dz+1.86)
        boxmesh(m, 'b', (8 - 1.3, dy - 1.56, dz + 1.62), (8 + 1.3, dy - 1.5, dz + 1.87), uv=S('accent'))
        for sg in (-1, 1):                                                                          # 화면 옆 세로 송풍구 2개
            x0, x1 = (8 + sg * 1.45, 8 + sg * 2.25)
            x0, x1 = min(x0, x1), max(x0, x1)
            boxmesh(m, 'b', (x0, dy - 1.25, dz + 1.6), (x1, dy - 0.35, dz + 1.8), uv=S('piano'))
            boxmesh(m, 'b', (x0 + 0.08, dy - 1.17, dz + 1.7), (x1 - 0.08, dy - 0.43, dz + 1.81), uv=S('vent'))
            for k in range(4):
                y = dy - 1.07 + k * 0.2
                boxmesh(m, 'b', (x0 + 0.1, y, dz + 1.76), (x1 - 0.1, y + 0.05, dz + 1.86), uv=S('alu'))
        y0, y1 = dy - 2.35, dy - 1.7                                                                 # 공조 패널: 검은 판 + 다이얼 2 + 버튼 줄
        boxmesh(m, 'b', (8 - 1.35, y0, dz + 1.3), (8 + 1.35, y1, dz + 1.66), uv=S('piano'))
        for sg in (-1, 1):
            prism_zr(m, 8 + sg * 0.95, (y0 + y1) / 2, dz + 1.6, dz + 1.82, 0.24, S('alu'), 16)
            prism_zr(m, 8 + sg * 0.95, (y0 + y1) / 2, dz + 1.8, dz + 1.84, 0.16, S('black'), 16)
        for k in range(4):
            x = 8 - 0.5 + k * 0.33
            boxmesh(m, 'b', (x - 0.12, y0 + 0.18, dz + 1.62), (x + 0.12, y0 + 0.42, dz + 1.72), uv=S('alu' if k % 2 else 'black'))
        boxmesh(m, 'b', (8 - 0.62, y1 - 0.16, dz + 1.62), (8 + 0.62, y1 - 0.1, dz + 1.7), uv=S('screen'))

    # ── 운전대 기둥 (둥근 덮개 · 레버 2개) ──
    def column(self):
        m, S = self.m, self.S
        wc = self.s.steer_center()
        a = np.array([wc[0], self.dy - 0.85, self.dz + 1.5])
        b = np.array([wc[0], wc[1] - 0.12, wc[2] - 0.42])
        rows = []
        for t in np.linspace(0, 1, 6):
            p = a + (b - a) * t
            r = 0.46 - 0.12 * t
            rows.append([(p[0] + r * 1.1 * math.cos(2 * math.pi * k / 14), p[1] + r * 0.85 * math.sin(2 * math.pi * k / 14), p[2]) for k in range(14)])
        sweep(m, rows, lambda i, k: S('dashtop'))
        for sg in (-1, 1):
            boxmesh(m, 'b', (min(b[0] + sg * 0.3, b[0] + sg * 1.15), b[1] - 0.12, b[2] - 0.12), (max(b[0] + sg * 0.3, b[0] + sg * 1.15), b[1] - 0.02, b[2] - 0.02), uv=S('black'))
            boxmesh(m, 'b', (min(b[0] + sg * 1.05, b[0] + sg * 1.2), b[1] - 0.14, b[2] - 0.14), (max(b[0] + sg * 1.05, b[0] + sg * 1.2), b[1] + 0.0, b[2] + 0.0), uv=S('alu'))

    # ── 센터 콘솔 (공조 패널 아래 → 좌석 사이 팔걸이) ──
    def console(self):
        m, S, f, dz, dy, sz = self.m, self.S, self.f, self.dz, self.dy, self.sz
        hw = 0.95
        tops = [(dz + 1.25, dy - 2.3, 1.0), (dz + 1.9, dy - 2.55, 1.0), (dz + 2.9, f + 1.55, 0.95), (sz + 0.4, f + 1.55, 0.9),
                (sz + 0.55, f + 2.3, 0.9), (sz + 2.9, f + 2.35, 0.9), (sz + 3.15, f + 2.1, 0.85), (sz + 3.2, f + 0.8, 0.85)]
        rows = []
        for z, top, k in tops:
            top = max(top, f + 0.6)
            h = top - (f - 0.35)
            pts = rrect(2 * hw * k, h, 0.32, 3)
            rows.append([(8 + x, (f - 0.35) + h / 2 + y, z) for x, y in pts])

        def uv(i, k):
            return S('leather') if i == 4 and 6 <= k <= 14 else (S('dashlow') if i < 2 else S('dashmid'))
        sweep(m, rows, uv)
        # 기어 손잡이 · 덮개 · 컵홀더 2 · 주행 모드 다이얼 · 주차 버튼
        gz = sz - 0.9
        prism_y(m, 8, gz, f + 1.5, f + 1.62, 0.42, S('accent'), 16)
        prism_y(m, 8, gz, f + 1.6, f + 1.72, 0.34, S('black'), 16)
        boxmesh(m, 'b', (8 - 0.07, f + 1.7, gz - 0.07), (8 + 0.07, f + 2.25, gz + 0.07), uv=S('alu'))
        blob(m, (8, f + 2.42, gz + 0.02), 0.24, 0.26, 0.3, S('black'), 14, 8)
        boxmesh(m, 'b', (8 - 0.09, f + 2.6, gz - 0.12), (8 + 0.09, f + 2.69, gz + 0.12), uv=S('accent'))
        for x in (7.55, 8.45):
            prism_y(m, x, sz - 0.05, f + 1.5, f + 1.58, 0.34, S('accent'), 16)
            prism_y(m, x, sz - 0.05, f + 1.55, f + 1.6, 0.27, S('vent'), 16)
        prism_y(m, 8, dz + 3.3, f + 1.5, f + 1.66, 0.26, S('alu'), 16)
        boxmesh(m, 'b', (8 + 0.45, f + 1.5, dz + 3.2), (8 + 0.75, f + 1.6, dz + 3.45), uv=S('black'))

    # ── 버킷 시트 (방석 · 등받이 · 머리받침), x = 시트 가운데 ──
    def bucket(self, x):
        m, S, f, sz = self.m, self.S, self.f, self.sz
        hw = 1.9
        boxmesh(m, 'b', (x - 1.4, f - 0.3, sz + 0.2), (x + 1.4, f + 0.45, sz + 2.8), uv=S('black'))      # 받침 (레일)
        # 방석: z 를 따라 (앞 끝은 둥글게 내려감), 단면 = 옆 지지대가 솟은 모양
        rows = []
        zs = [sz - 0.05, sz + 0.05, sz + 0.25, sz + 0.7, sz + 1.5, sz + 2.3, sz + 2.9, sz + 3.05]
        drop = [0.45, 0.22, 0.08, 0.0, 0.0, 0.02, 0.05, 0.12]
        shr = [0.82, 0.93, 0.98, 1.0, 1.0, 1.0, 0.98, 0.94]
        for z, dd, sh in zip(zs, drop, shr):
            pts = []
            K = 18
            for k in range(K + 1):
                u = -1 + 2 * k / K
                bol = 0.42 * smoothstep(0.55, 0.95, abs(u))
                pts.append((u * hw * sh, f + 1.42 - dd + bol - 0.05 * (1 - u * u)))
            pts.append((hw * sh * 0.98, f + 0.45))
            pts.append((-hw * sh * 0.98, f + 0.45))
            rows.append([(x + px_, py_, z) for px_, py_ in pts])

        def uvc(i, k):
            if k < 18:
                u = -1 + 2 * (k + 0.5) / 18
                if abs(u) < 0.5 and 2 <= i <= 5:
                    return S('insert')
            return S('leather')
        sweep(m, rows, uvc)
        # 등받이: 아래 → 위 (뒤로 기움), 단면 = 앞으로 솟은 옆 지지대 + 허리 받침
        tilt = math.tan(math.radians(13))
        y0, y1 = f + 1.2, f + 5.7
        rows = []
        n = 12
        for i in range(n + 1):
            t = i / n
            y = y0 + (y1 - y0) * t
            zb = sz + 3.55 + (y - y0) * tilt * 0.6
            w = hw * (1.0 - 0.14 * smoothstep(0.55, 1.0, t))
            lum = 0.22 * math.exp(-((t - 0.3) / 0.18) ** 2)
            top = smoothstep(0.86, 1.0, t)
            th = 0.85 * (1 - 0.35 * top)
            pts = []
            K = 18
            for k in range(K + 1):
                u = -1 + 2 * k / K
                bol = 0.5 * smoothstep(0.5, 0.95, abs(u)) * (1 - 0.6 * smoothstep(0.7, 1.0, t))
                pts.append((u * w * (1 - 0.12 * top), zb - th - bol - lum * (1 - u * u)))
            pts.append((w * 0.97, zb + 0.05))
            pts.append((-w * 0.97, zb + 0.05))
            rows.append([(x + px_, y, pz) for px_, pz in pts])

        def uvb(i, k):
            if k < 18:
                u = -1 + 2 * (k + 0.5) / 18
                if abs(u) < 0.45 and 1 <= i <= 9:
                    return S('insert')
            return S('leather')
        sweep(m, rows, uvb)
        # 머리받침 (둥근 덩어리) + 기둥 2
        hy0, hy1 = y1 + 0.45, y1 + 1.55
        hz = sz + 3.55 + (y1 - y0) * tilt * 0.6 - 0.35 + 0.25
        for sg in (-1, 1):
            boxmesh(m, 'b', (x + sg * 0.55 - 0.06, y1 - 0.1, hz - 0.06), (x + sg * 0.55 + 0.06, hy0 + 0.1, hz + 0.06), uv=S('alu'))
        rows = []
        for t in np.linspace(0, 1, 7):
            y = hy0 + (hy1 - hy0) * t
            k = math.sqrt(max(0.05, 1 - (2 * t - 1) ** 4))
            pts = rrect(2.1 * (0.85 + 0.15 * k), 0.75 * (0.6 + 0.4 * k), 0.3, 3)
            rows.append([(x + px_, y, hz + pz) for px_, pz in pts])
        sweep(m, rows, lambda i, k: S('leather'))

    # ── 뒷좌석 (2인 벤치) ──
    def bench(self, rz):
        m, S, f, sx = self.m, self.S, self.f, self.sx
        s = self.s
        xin = min(min(s.WH - s.TW / 2 - 0.45, s.W(z) - 0.8) if s.arch(z) is not None else 99 for z in np.linspace(rz, rz + 3.4, 6))
        hw = min(sx + 2.0, xin - 0.15, min(self.wall(z, f + 1.0) for z in np.linspace(rz, rz + 3.4, 6)) - 0.15)
        rows = []
        K = 24
        for z, dd in ((rz - 0.05, 0.4), (rz + 0.15, 0.1), (rz + 0.6, 0.0), (rz + 2.0, 0.0), (rz + 2.75, 0.05), (rz + 2.9, 0.15)):
            pts = []
            for k in range(K + 1):
                u = -1 + 2 * k / K
                xx = u * hw
                dip = sum(math.exp(-((xx - c) / 1.1) ** 2) for c in (-sx, sx))
                pts.append((xx, f + 1.45 - dd - 0.18 * dip + 0.15 * smoothstep(0.85, 1.0, abs(u))))
            pts.append((hw * 0.98, f + 0.4))
            pts.append((-hw * 0.98, f + 0.4))
            rows.append([(8 + px_, py_, z) for px_, py_ in pts])

        def uvr(i, k):
            if k < K and 1 <= i <= 3 and abs(abs((-1 + 2 * (k + 0.5) / K) * hw) - sx) < 0.85:
                return S('insert')
            return S('leather')
        sweep(m, rows, uvr)
        tilt = math.tan(math.radians(15))
        y0, y1 = f + 1.2, f + 5.0
        rows = []
        for i in range(9):
            t = i / 8
            y = y0 + (y1 - y0) * t
            zb = rz + 3.3 + (y - y0) * tilt * 0.5
            top = smoothstep(0.85, 1.0, t)
            pts = []
            for k in range(K + 1):
                u = -1 + 2 * k / K
                xx = u * hw
                dip = sum(math.exp(-((xx - c) / 1.2) ** 2) for c in (-sx, sx))
                pts.append((xx * (1 - 0.05 * top), zb - 0.75 * (1 - 0.4 * top) + 0.12 * dip - 0.2 * smoothstep(0.85, 1.0, abs(u))))
            pts.append((hw * 0.97, zb + 0.05))
            pts.append((-hw * 0.97, zb + 0.05))
            rows.append([(8 + px_, y, pz) for px_, pz in pts])
        sweep(m, rows, lambda i, k: S('leather'))
        for c in (-sx, sx):                                       # 뒷좌석 머리받침 2
            hz = rz + 3.3 + (y1 - y0) * tilt * 0.5 - 0.2
            rows = []
            for t in np.linspace(0, 1, 6):
                y = y1 + 0.15 + 0.9 * t
                k = math.sqrt(max(0.05, 1 - (2 * t - 1) ** 4))
                pts = rrect(1.9 * (0.85 + 0.15 * k), 0.6 * (0.6 + 0.4 * k), 0.25, 3)
                rows.append([(8 + c + px_, y, hz + pz) for px_, pz in pts])
            sweep(m, rows, lambda i, k: S('leather'))

    # ── 도어 트림: 팔걸이 · 손잡이 · 창문 스위치 · 스피커 · 장식 띠 ──
    def doors(self):
        m, S, f = self.m, self.S, self.f
        doors = [(self.dz + 2.0, self.sz + 3.3)]
        if self.c.get('rear_z') is not None:
            doors.append((self.c['rear_z'] - 0.6, self.c['rear_z'] + 2.9))
        for z0, z1 in doors:
            bt = min(self.s.belt(z) for z in np.linspace(z0, z1, 5))
            ya, yt = max(f + 1.5, bt - 2.6), max(f + 1.9, bt - 2.1)       # 팔걸이 아래 · 위
            for sg in (-1, 1):
                rows = []
                for z in np.linspace(z0 + 0.6, z1 - 0.3, 9):
                    wm = self.wall(z, (ya + yt) / 2)
                    pts = [(self.wall(z, ya - 0.25) - 0.03, ya - 0.25), (wm - 0.55, ya), (wm - 0.62, yt - 0.06), (wm - 0.5, yt), (self.wall(z, yt) - 0.03, yt)]
                    rows.append([(8 + sg * px_, py_, z) for px_, py_ in pts])
                sweep(m, rows, lambda i, k: S('leather') if k in (2, 3) else S('dashmid'))
                # 손잡이 (팔걸이 앞쪽 위 금속)
                zh = z0 + 1.0
                wx = min(self.wall(zz, yy) for zz in (zh, zh + 1.1) for yy in (yt + 0.45, yt + 0.6)) - 0.05
                xa, xb = 8 + sg * wx, 8 + sg * (wx - 0.32)
                boxmesh(m, 'b', (min(xa, xb), yt + 0.45, zh), (max(xa, xb), yt + 0.6, zh + 1.1), uv=S('alu'))
                # 창문 스위치 (팔걸이 앞)
                wx = min(self.wall(zz, yt) for zz in (z0 + 0.7, z0 + 1.5)) - 0.2
                xa, xb = 8 + sg * wx, 8 + sg * (wx - 0.35)
                boxmesh(m, 'b', (min(xa, xb), yt, z0 + 0.7), (max(xa, xb), yt + 0.08, z0 + 1.5), uv=S('piano'))
                # 스피커 (아래 앞쪽, 둥근 망): 원판 전체가 벽 안쪽에 들어가게
                ys = f + 0.75
                rr = 0.55
                wx = min(self.wall(z0 + 1.25 + dz_, ys + dy_) for dz_ in (-rr, 0, rr) for dy_ in (-rr, 0, rr))
                if wx > 1:
                    x_out = 8 + sg * (wx - 0.03)
                    x_in = 8 + sg * (wx - 0.18)
                    prism_x(m, ys, z0 + 1.25, min(x_in, x_out), max(x_in, x_out), rr, S('alu'), 18, face=-sg)
                    x_in2 = 8 + sg * (wx - 0.22)
                    prism_x(m, ys, z0 + 1.25, min(x_in2, x_out), max(x_in2, x_out), rr - 0.1, S('vent'), 18, face=-sg)
                # 실내 손잡이 (문 위쪽 앞)
                wx = min(self.wall(zz, yy) for zz in (z0 + 0.35, z0 + 0.85) for yy in (bt - 1.0, bt - 0.8)) - 0.04
                xa, xb = 8 + sg * wx, 8 + sg * (wx - 0.12)
                boxmesh(m, 'b', (min(xa, xb), bt - 1.0, z0 + 0.35), (max(xa, xb), bt - 0.8, z0 + 0.85), uv=S('accent'))
                # 장식 띠 (창틀 바로 아래)
                rows = []
                for z in np.linspace(z0 + 0.1, z1 - 0.1, 9):
                    wx = min(self.wall(z, bt - 0.55), self.wall(z, bt - 0.4))
                    pts = [(wx - 0.02, bt - 0.55), (wx - 0.12, bt - 0.55), (wx - 0.12, bt - 0.4), (wx - 0.02, bt - 0.4)]
                    rows.append([(8 + sg * px_, py_, z) for px_, py_ in pts])
                sweep(m, rows, lambda i, k: S('accent'))

    # ── 천장: 룸미러 · 햇빛 가리개 · 실내등 ──
    def roof(self):
        s, m, S = self.s, self.m, self.S
        # 지붕이 시작되는 곳 (가운데 윗면이 가장 높은 높이 가까이 올라온 곳). 유리 지붕 차도 같은 기준
        zs = np.arange(self.dz - 1.0, self.sz + 6.0, 0.1)
        tops = [s.surf_top(0.0, z) for z in zs]
        ymax = max(tops)
        zm = next(z for z, y in zip(zs, tops) if y >= ymax - 0.35)
        eye_z = self.sz + 2.1
        zm = min(zm - 0.35, eye_z - 2.2)          # 운전자 눈보다 앞에
        visors = zm < eye_z - 1.0
        yr = s.surf_top(0.0, zm + 0.6) - 0.15
        # 룸미러: 기둥 + 둥근 몸통 + 거울면 (운전자 쪽)
        boxmesh(m, 'b', (8 - 0.12, yr - 0.6, zm + 0.45), (8 + 0.12, yr, zm + 0.65), uv=S('black'))
        rows = []
        for t in np.linspace(0, 1, 7):
            x = 8 - 1.1 + 2.2 * t
            k = math.sqrt(max(0.08, 1 - (2 * t - 1) ** 6))
            pts = rrect(0.2 * k + 0.05, 0.62 * k + 0.05, 0.1, 2)
            rows.append([(x, yr - 0.95 + py_, zm + 0.62 + pz) for pz, py_ in pts])
        sweep(m, rows, lambda i, k: S('black'))
        boxmesh(m, 'b', (8 - 0.92, yr - 1.2, zm + 0.73), (8 + 0.92, yr - 0.7, zm + 0.75), uv=S('mirror'))
        # 햇빛 가리개 2 (천장 색, 접힌 상태): 지붕 평평한 폭 안쪽에만
        for sg in (-1, 1):
            if not visors:
                break
            x0, x1 = 8 + sg * 0.9, 8 + sg * max(1.8, min(4.8, self.dh - 0.8, s.Rh(zm + 1.0) - 0.6))
            ya = min(s.surf_top(abs(xx - 8), zz) for xx in (x0, x1) for zz in (zm + 0.3, zm + 1.0, zm + 1.7)) - 0.2
            boxmesh(m, 'b', (min(x0, x1), ya - 0.22, zm + 0.3), (max(x0, x1), ya, zm + 1.7), uv=S('headliner'))
            boxmesh(m, 'b', (min(x0, x1) + 0.3, ya - 0.24, zm + 0.5), (min(x0, x1) + 0.9, ya - 0.2, zm + 1.5), uv=S('mirror'))
        if not visors:
            return
        # 실내등 · 버튼
        yl = min(s.surf_top(0.0, z) for z in (zm + 1.6, zm + 2.2, zm + 2.9)) - 0.12
        boxmesh(m, 'b', (8 - 0.8, yl - 0.18, zm + 1.6), (8 + 0.8, yl, zm + 2.9), uv=S('dashmid'))
        for sg in (-1, 1):
            boxmesh(m, 'b', (8 + sg * 0.45 - 0.22, yl - 0.21, zm + 2.0), (8 + sg * 0.45 + 0.22, yl - 0.17, zm + 2.6), uv=S('lwhite'))
