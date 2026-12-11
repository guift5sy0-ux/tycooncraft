# v0.43.73 곡면 차량 메쉬 생성기 (NeoForge OBJ 로더용)
#   - 차체: 앞→뒤로 단면(왼쪽 절반 곡선)을 이어 붙인 로프트 → 오른쪽은 거울. 정점 법선은 이웃 면 평균 → 부드러운 음영
#   - 텍스처: 로프트를 펼친 UV(가로 = 앞뒤, 세로 = 단면 둘레)에 월드 좌표 함수로 칠함 → 등·그릴·유리·문틈이 픽셀 단위로 또렷
#   - 바퀴: 회전체(타이어 단면을 축으로 돌림) + 휠 면(바큇살을 극좌표로 칠함)
# 좌표: 모델 단위 (8 = 1블록), 중심 x=8, 앞 = -Z. OBJ 에는 /16 해서 씀 (JSON 모델과 같은 공간)
import os, math, json
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')


U0 = 8 / 1024      # 텍스처 왼쪽 8칸은 견본색 자리 (차체 펼침은 그 오른쪽부터)


def umap(u):
    return U0 + u * (1 - U0)


class Mesh:
    def __init__(self):
        self.v, self.vt, self.vn = [], [], []
        self.groups = {}     # 재질 → [면(정점 인덱스 튜플 (v,vt,vn) 목록)]

    def add_v(self, p):
        self.v.append(p)
        return len(self.v)

    def add_vt(self, uv):
        # 텍스처 가장자리(정확히 0/1)를 찍으면 반대쪽 끝 텍셀이 샘플링되는 문제 → 끝 텍셀 중심으로 당김
        e = 0.0012
        self.vt.append((min(max(uv[0], e), 1 - e), min(max(uv[1], e), 1 - e)))
        return len(self.vt)

    def add_vn(self, n):
        self.vn.append(n)
        return len(self.vn)

    def warp_z(self, f, fp):
        """정점 z 를 f(z) 로 옮기고 법선은 기울기 fp(z) 에 맞게 고침 (앞 오버행 줄이기 등)"""
        old_v = list(self.v)
        self.v = [(x, y, f(z)) for (x, y, z) in old_v]
        cache = {}
        for mat, faces in self.groups.items():
            for i, fc in enumerate(faces):
                new = []
                for (vi, ti, ni) in fc:
                    d = round(fp(old_v[vi - 1][2]), 3)
                    if d == 1.0:
                        new.append((vi, ti, ni))
                        continue
                    key = (ni, d)
                    if key not in cache:
                        nx, ny, nz = self.vn[ni - 1]
                        nz = nz / max(d, 1e-3)
                        l = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                        self.vn.append((nx / l, ny / l, nz / l))
                        cache[key] = len(self.vn)
                    new.append((vi, ti, cache[key]))
                faces[i] = new

    def face(self, mat, idx):
        # 감김 방향 자동 맞춤: 면의 기하 법선(Newell)이 정점 법선 평균과 반대면 뒤집음 (뒷면 컬링 때문에 구멍처럼 보이는 것 방지)
        P = [self.v[i[0] - 1] for i in idx]
        nx = ny = nz = 0.0
        for a in range(len(P)):
            x0, y0, z0 = P[a]; x1, y1, z1 = P[(a + 1) % len(P)]
            nx += (y0 - y1) * (z0 + z1); ny += (z0 - z1) * (x0 + x1); nz += (x0 - x1) * (y0 + y1)
        vn = [sum(self.vn[i[2] - 1][k] for i in idx) for k in range(3)]
        g = math.sqrt(nx * nx + ny * ny + nz * nz)
        h = math.sqrt(sum(c * c for c in vn))
        if g > 1e-12 and h > 1e-9:
            d = (nx * vn[0] + ny * vn[1] + nz * vn[2]) / (g * h)
            if d < -0.2:
                idx = list(idx)[::-1]
        self.groups.setdefault(mat, []).append(idx)

    def write(self, name, mats, subdir='vehicle', only=None):
        """mats: 재질 → (텍스처 이름, 발광 여부). only = 이 재질 면만 (쓰는 정점만 골라 번호를 다시 매김)"""
        d = os.path.join(ROOT, 'models', subdir)
        groups = {k: v for k, v in self.groups.items() if only is None or k in only}
        mats = {k: v for k, v in mats.items() if k in groups}
        with open(os.path.join(d, name + '.mtl'), 'w') as f:
            for m, (tex, glow) in mats.items():
                f.write('newmtl %s\nKd 1 1 1\n' % m)
                if glow:
                    f.write('Ka 1 1 1\n')
                f.write('map_Kd tycooncraft:item/vehicle/%s\n\n' % tex)
        used = [set(), set(), set()]
        for faces in groups.values():
            for fc in faces:
                for x in fc:
                    for k in range(3):
                        used[k].add(x[k])
        remap = [{o: i + 1 for i, o in enumerate(sorted(u))} for u in used]
        with open(os.path.join(d, name + '.obj'), 'w') as f:
            f.write('mtllib %s.mtl\n' % name)
            for o in sorted(used[0]):
                p = self.v[o - 1]
                f.write('v %.5f %.5f %.5f\n' % (p[0] / 16, p[1] / 16, p[2] / 16))
            for o in sorted(used[1]):
                t = self.vt[o - 1]
                f.write('vt %.5f %.5f\n' % (t[0], t[1]))
            for o in sorted(used[2]):
                f.write('vn %.4f %.4f %.4f\n' % tuple(self.vn[o - 1]))
            for m, faces in groups.items():
                f.write('usemtl %s\ns 1\n' % m)
                for fc in faces:
                    f.write('f ' + ' '.join('%d/%d/%d' % (remap[0][x[0]], remap[1][x[1]], remap[2][x[2]]) for x in fc) + '\n')
        json.dump({'loader': 'neoforge:obj', 'model': 'tycooncraft:models/%s/%s.obj' % (subdir, name), 'flip_v': True,
                   'automatic_culling': False, 'emissive_ambient': True,
                   'textures': {'particle': 'tycooncraft:item/vehicle/%s' % list(mats.values())[0][0]}},
                  open(os.path.join(d, name + '.json'), 'w'), indent=1)
        nf = sum(len(x) for x in groups.values())
        print(name, len(used[0]), 'verts', nf, 'faces')


def norm(a):
    l = math.sqrt(a[0] ** 2 + a[1] ** 2 + a[2] ** 2)
    return (a[0] / l, a[1] / l, a[2] / l) if l > 1e-9 else (0.0, 1.0, 0.0)


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


# ───────────────────────── 로프트 (차체) ─────────────────────────
class Loft:
    """grid[i][j] = (h, y, z) : i = 앞뒤 단면, j = 단면 위 점 (j=0 아래 가운데 … 끝 = 위 가운데). 왼쪽 x = 8 - h"""

    def __init__(self, grid):
        self.g = np.array(grid, dtype=float)     # (nz, np, 3)

    def world(self, i, j, side=-1):
        h, y, z = self.g[i, j]
        return (8 + side * h, y, z)

    def paint_texture(self, name, W, H, fn, sx=1, sy=1):
        """펼친 UV 텍스처를 칠함: (u, v) 텍셀 → 격자 보간 → 월드 (X, Y, Z) + 법선 → fn → 색"""
        nz, npt, _ = self.g.shape
        img = np.zeros((H, W, 4), dtype=np.uint8)
        # 각 텍셀의 격자 좌표
        us = np.clip(((np.arange(W) + 0.5) / W - U0) / (1 - U0), 0, 1) * (nz - 1)
        vs = (np.arange(H) + 0.5) / H * (npt - 1)
        i0 = np.clip(us.astype(int), 0, nz - 2)
        j0 = np.clip(vs.astype(int), 0, npt - 2)
        fu = us - i0
        fv = vs - j0
        G = self.g
        N = self.normals()
        for yy in range(H):
            j = j0[yy]
            b = fv[yy]
            p00 = G[i0, j]
            p10 = G[i0 + 1, j]
            p01 = G[i0, j + 1]
            p11 = G[i0 + 1, j + 1]
            a = fu[:, None]
            P = (p00 * (1 - a) + p10 * a) * (1 - b) + (p01 * (1 - a) + p11 * a) * b
            n00, n10, n01, n11 = N[i0, j], N[i0 + 1, j], N[i0, j + 1], N[i0 + 1, j + 1]
            NN = (n00 * (1 - a) + n10 * a) * (1 - b) + (n01 * (1 - a) + n11 * a) * b
            for xx in range(W):
                h, y, z = P[xx]
                c = fn(8 - h, y, z, (-NN[xx][0], NN[xx][1], NN[xx][2]))
                img[H - 1 - yy, xx] = (c[0], c[1], c[2], c[3] if len(c) > 3 else 255)
        self.img = img
        Image.fromarray(img, 'RGBA').save(os.path.join(ROOT, 'textures', 'item', 'vehicle', name + '.png'))

    def normals(self):
        """격자 정점 법선: 둘레 사각형 면 법선(넓이 가중)의 합 → 매끈한 음영 (왼쪽 (h,y,z) 기준, 바깥 = +h)"""
        G = self.g
        nz, npt, _ = G.shape
        N = np.zeros_like(G)
        for i in range(nz - 1):
            d1 = G[i + 1, 1:] - G[i, :-1]
            d2 = G[i, 1:] - G[i + 1, :-1]
            fn = np.cross(d2, d1)          # 단면 위쪽 × 앞뒤 = 바깥
            N[i, :-1] += fn
            N[i + 1, :-1] += fn
            N[i, 1:] += fn
            N[i + 1, 1:] += fn
        l = np.linalg.norm(N, axis=-1, keepdims=True)
        N = np.where(l > 1e-9, N / np.maximum(l, 1e-9), np.array([0.0, 1.0, 0.0]))
        return N

    def emit(self, mesh, mat, cap_front=True, cap_back=True, flat=False):
        G = self.g
        nz, npt, _ = G.shape
        N = self.normals()
        for side in (-1, 1):
            vid = np.zeros((nz, npt), dtype=int)
            tid = np.zeros((nz, npt), dtype=int)
            nid = np.zeros((nz, npt), dtype=int)
            for i in range(nz):
                for j in range(npt):
                    h, y, z = G[i, j]
                    vid[i, j] = mesh.add_v((8 + side * h, y, z))
                    tid[i, j] = mesh.add_vt((umap(i / (nz - 1)), j / (npt - 1)))
                    nh, ny_, nz_ = N[i, j]
                    nid[i, j] = mesh.add_vn(norm((side * nh, ny_, nz_)))
            for i in range(nz - 1):
                for j in range(npt - 1):
                    q = [(i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)]
                    pts = [G[a, b] for a, b in q]
                    # 퇴화 면 건너뜀
                    if np.linalg.norm(np.cross(pts[2] - pts[0], pts[3] - pts[1])) < 1e-6:
                        continue
                    if side > 0:
                        q = q[::-1]
                    if flat:   # 각진 차: 면마다 법선 하나 (날카로운 모서리)
                        d1 = pts[2] - pts[0]
                        d2 = pts[3] - pts[1]
                        fn = np.cross(d2, d1)
                        fn = fn / (np.linalg.norm(fn) + 1e-12)
                        fi = mesh.add_vn(norm((side * fn[0], fn[1], fn[2])))
                        mesh.face(mat, [(vid[a, b], tid[a, b], fi) for a, b in q])
                    else:
                        mesh.face(mat, [(vid[a, b], tid[a, b], nid[a, b]) for a, b in q])
            # 앞·뒤 막음 (단면 다각형 → 가운데 점 부채꼴)
            for i, cap in ((0, cap_front), (nz - 1, cap_back)):
                if not cap:
                    continue
                cy = float(np.mean(G[i, :, 1]))
                zc = float(np.mean(G[i, :, 2]))
                c = mesh.add_v((8, cy, zc))
                ct = mesh.add_vt((umap(i / (nz - 1)), 0.5))
                cn = mesh.add_vn((0, 0, -1) if i == 0 else (0, 0, 1))
                for j in range(npt - 1):
                    a, b = (j, j + 1)
                    tri = [(c, ct, cn), (vid[i, a], tid[i, a], cn), (vid[i, b], tid[i, b], cn)]
                    front = (i == 0)
                    if (front and side < 0) or (not front and side > 0):
                        tri = tri[::-1]
                    mesh.face(mat, tri)


# ───────────────────────── 회전체 (바퀴) ─────────────────────────
def lathe(mesh, mat, profile, n=36, cx=8, cy=8, cz=8, uvv=(0, 1), a0=0.0, a1=2 * math.pi):
    """profile = [(x, r), ...] (x = 축 방향, r = 반지름). 축은 X. UV u = 각도, v = 단면 매개"""
    m = len(profile)
    rows = []
    for k in range(n + 1):
        a = a0 + (a1 - a0) * k / n
        ca, sa = math.cos(a), math.sin(a)
        row = []
        for j, (x, r) in enumerate(profile):
            p = (cx + x, cy + r * sa, cz + r * ca)
            # 법선: 단면 기울기로
            x0, r0 = profile[max(j - 1, 0)]
            x1, r1 = profile[min(j + 1, m - 1)]
            dx, dr = x1 - x0, r1 - r0
            nr, nx = dx, -dr          # (x, r) 평면에서 바깥 법선
            l = math.hypot(nr, nx) or 1
            nn = (nx / l, nr / l * sa, nr / l * ca)
            row.append((mesh.add_v(p), mesh.add_vt((k / n, uvv[0] + (uvv[1] - uvv[0]) * j / (m - 1))), mesh.add_vn(norm(nn))))
        rows.append(row)
    for k in range(n):
        for j in range(m - 1):
            q = [rows[k][j], rows[k + 1][j], rows[k + 1][j + 1], rows[k][j + 1]]
            mesh.face(mat, q)


def disc(mesh, mat, x, r, n=36, cx=8, cy=8, cz=8, facing=1, uvc=(0.5, 0.5), uvr=0.5):
    """축 위치 x 에 반지름 r 원판 (facing=+1 → +x 를 봄). UV 는 원판 좌표 그대로 (휠 무늬)"""
    c = (mesh.add_v((cx + x, cy, cz)), mesh.add_vt(uvc), mesh.add_vn((facing, 0, 0)))
    pts = []
    for k in range(n + 1):
        a = 2 * math.pi * k / n
        p = (cx + x, cy + r * math.sin(a), cz + r * math.cos(a))
        uv = (uvc[0] + uvr * math.cos(a), uvc[1] + uvr * math.sin(a))
        pts.append((mesh.add_v(p), mesh.add_vt(uv), c[2]))
    for k in range(n):
        tri = [c, pts[k], pts[k + 1]]
        if facing < 0:
            tri = tri[::-1]
        mesh.face(mat, tri)


def boxmesh(mesh, mat, f, t, uv=(0.5, 0.5)):
    """작은 상자 (단색: UV 한 점)"""
    x0, y0, z0 = f
    x1, y1, z1 = t
    P = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    vi = [mesh.add_v(p) for p in P]
    ti = mesh.add_vt(uv)
    for idx, n in (((0, 3, 2, 1), (0, 0, -1)), ((4, 5, 6, 7), (0, 0, 1)), ((0, 4, 7, 3), (-1, 0, 0)),
                   ((1, 2, 6, 5), (1, 0, 0)), ((3, 7, 6, 2), (0, 1, 0)), ((0, 1, 5, 4), (0, -1, 0))):
        ni = mesh.add_vn(n)
        mesh.face(mat, [(vi[k], ti, ni) for k in idx])


def smoothstep(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def curve(z, pts):
    """단조 3차 에르미트 보간 (PCHIP): 점마다 평평해지지 않고 넘치지도 않는 매끈한 곡선"""
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    n = len(pts)
    if z <= xs[0]:
        return ys[0]
    if z >= xs[-1]:
        return ys[-1]
    d = [(ys[k + 1] - ys[k]) / (xs[k + 1] - xs[k]) for k in range(n - 1)]
    m = [0.0] * n
    m[0], m[-1] = d[0], d[-1]
    for k in range(1, n - 1):
        if d[k - 1] * d[k] <= 0:
            m[k] = 0.0
        else:
            w1 = 2 * (xs[k + 1] - xs[k]) + (xs[k] - xs[k - 1])
            w2 = (xs[k + 1] - xs[k]) + 2 * (xs[k] - xs[k - 1])
            m[k] = (w1 + w2) / (w1 / d[k - 1] + w2 / d[k])
    for k in range(n - 1):
        if z <= xs[k + 1]:
            h = xs[k + 1] - xs[k]
            t = (z - xs[k]) / h
            h00 = 2 * t ** 3 - 3 * t ** 2 + 1
            h10 = t ** 3 - 2 * t ** 2 + t
            h01 = -2 * t ** 3 + 3 * t ** 2
            h11 = t ** 3 - t ** 2
            return h00 * ys[k] + h10 * h * m[k] + h01 * ys[k + 1] + h11 * h * m[k + 1]
    return ys[-1]


def lin(z, pts):
    if z <= pts[0][0]:
        return pts[0][1]
    for (za, va), (zb, vb) in zip(pts, pts[1:]):
        if z <= zb:
            t = (z - za) / (zb - za) if zb > za else 0
            return va + (vb - va) * t
    return pts[-1][1]


def item_obj(item, body, wheel, wheels, display):
    """아이템(인벤토리·손) 모델: 차체 OBJ + 바퀴 OBJ 4개를 한 OBJ 로 합침 (재질·텍스처 유지)"""
    d = os.path.join(ROOT, 'models', 'vehicle')

    def read(n):
        V, T, N, F, mtl = [], [], [], [], None
        cur = None
        for line in open(os.path.join(d, n + '.obj')):
            s = line.split()
            if not s:
                continue
            if s[0] == 'mtllib':
                mtl = s[1]
            elif s[0] == 'v':
                V.append([float(x) * 16 for x in s[1:4]])
            elif s[0] == 'vt':
                T.append(s[1:3])
            elif s[0] == 'vn':
                N.append(s[1:4])
            elif s[0] == 'usemtl':
                cur = s[1]
            elif s[0] == 'f':
                F.append((cur, [[int(k) for k in x.split('/')] for x in s[1:]]))
        return V, T, N, F, mtl
    out_v, out_t, out_n, out_f = [], [], [], []
    mats = {}

    def add(V, T, N, F, mtl, off, prefix):
        bv, bt, bn = len(out_v), len(out_t), len(out_n)
        for p in V:
            out_v.append((p[0] + off[0], p[1] + off[1], p[2] + off[2]))
        out_t.extend(T)
        out_n.extend(N)
        for m, idx in F:
            out_f.append((prefix + m, [[a + bv, b + bt, c + bn] for a, b, c in idx]))
        for line in open(os.path.join(d, mtl)):
            s = line.split()
            if s and s[0] == 'newmtl':
                cm = prefix + s[1]
            if s and s[0] == 'map_Kd':
                mats[cm] = s[1]
    add(*read(body), (0, 0, 0), 'b_')
    W = read(wheel)
    for (x, y, z) in wheels:
        add(*W, (x - 8, y - 8, z - 8), 'w_')
    with open(os.path.join(d, item + '_item.mtl'), 'w') as f:
        for m, t in mats.items():
            f.write('newmtl %s\nKd 1 1 1\nmap_Kd %s\n\n' % (m, t))
    with open(os.path.join(d, item + '_item.obj'), 'w') as f:
        f.write('mtllib %s_item.mtl\n' % item)
        for p in out_v:
            f.write('v %.5f %.5f %.5f\n' % (p[0] / 16, p[1] / 16, p[2] / 16))
        for t in out_t:
            f.write('vt %s %s\n' % tuple(t))
        for n in out_n:
            f.write('vn %s %s %s\n' % tuple(n))
        last = None
        for m, idx in out_f:
            if m != last:
                f.write('usemtl %s\ns 1\n' % m)
                last = m
            f.write('f ' + ' '.join('%d/%d/%d' % tuple(x) for x in idx) + '\n')
    json.dump({'loader': 'neoforge:obj', 'model': 'tycooncraft:models/vehicle/%s_item.obj' % item, 'flip_v': True,
               'automatic_culling': False, 'emissive_ambient': True, 'gui_light': 'front',
               'textures': {'particle': list(mats.values())[0]}, 'display': display},
              open(os.path.join(ROOT, 'models', 'item', item + '.json'), 'w'), indent=1)
    print('item', item, len(out_v), 'verts')


def display(scale, y=1.2):
    return {'gui': {'rotation': [30, 225, 0], 'translation': [0, y, 0], 'scale': [scale] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [scale / 2] * 3},
            'fixed': {'rotation': [0, 90, 0], 'translation': [0, 1, 0], 'scale': [scale * 1.05] * 3},
            'thirdperson_righthand': {'rotation': [70, 45, 0], 'translation': [0, 1, 0], 'scale': [scale / 2] * 3},
            'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 2, 0], 'scale': [scale / 1.6] * 3}}
