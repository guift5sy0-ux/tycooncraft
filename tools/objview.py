# OBJ 미리보기 (간이 래스터라이저: 깊이 버퍼 + 텍스처 + 정점 법선 조명)
import os, math, sys
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')


def load(name, offset=(0, 0, 0), scale=1.0):
    p = os.path.join(ROOT, 'models', 'vehicle', name + '.obj')
    V, T, N, F = [], [], [], []
    mats = {}
    cur = None
    for line in open(p):
        s = line.split()
        if not s:
            continue
        if s[0] == 'mtllib':
            for l2 in open(os.path.join(os.path.dirname(p), s[1])):
                q = l2.split()
                if q and q[0] == 'newmtl':
                    mn = q[1]
                if q and q[0] == 'map_Kd':
                    tex = q[1].split(':')[1]
                    mats[mn] = np.asarray(Image.open(os.path.join(ROOT, 'textures', tex + '.png')).convert('RGB'), dtype=float)
        elif s[0] == 'v':
            V.append([float(x) * 16 * scale for x in s[1:4]])
        elif s[0] == 'vt':
            T.append([float(x) for x in s[1:3]])
        elif s[0] == 'vn':
            N.append([float(x) for x in s[1:4]])
        elif s[0] == 'usemtl':
            cur = s[1]
        elif s[0] == 'f':
            idx = [[int(k) - 1 for k in x.split('/')] for x in s[1:]]
            F.append((cur, idx))
    V = np.array(V) + np.array(offset)
    return V, np.array(T), np.array(N), F, mats


def render(parts, yaw, pitch, size=900, scale=16, bg=(150, 168, 190)):
    img = np.zeros((size, size, 3)) + np.array(bg)
    zb = np.full((size, size), -1e9)
    ya, pa = math.radians(yaw), math.radians(pitch)
    cy, sy, cp, sp = math.cos(ya), math.sin(ya), math.cos(pa), math.sin(pa)
    light = np.array([0.35, 0.85, -0.4]); light /= np.linalg.norm(light)
    for (V, T, N, F, mats) in parts:
        X = V[:, 0] - 8; Y = V[:, 1] - 6; Z = V[:, 2] - 8
        x1 = X * cy - Z * sy; z1 = X * sy + Z * cy
        y2 = Y * cp - z1 * sp; z2 = Y * sp + z1 * cp
        px = size / 2 + x1 * scale; py = size / 2 - y2 * scale
        for mat, idx in F:
            tex = mats.get(mat)
            vs = [k[0] for k in idx]
            tris = [(vs[0], vs[i], vs[i + 1], idx[0], idx[i], idx[i + 1]) for i in range(1, len(vs) - 1)]
            for a, b, c, ia, ib, ic in tris:
                ax, ay, bx, by, cx_, cy_ = px[a], py[a], px[b], py[b], px[c], py[c]
                area = (bx - ax) * (cy_ - ay) - (cx_ - ax) * (by - ay)
                if area >= 0:      # 뒷면 컬링 (화면에서 시계방향 = 뒤)
                    continue
                x0, x1_ = int(max(0, min(ax, bx, cx_))), int(min(size - 1, max(ax, bx, cx_)) + 1)
                y0, y1_ = int(max(0, min(ay, by, cy_))), int(min(size - 1, max(ay, by, cy_)) + 1)
                if x0 >= x1_ or y0 >= y1_:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1_) + 0.5, np.arange(y0, y1_) + 0.5)
                w0 = ((bx - gx) * (cy_ - gy) - (cx_ - gx) * (by - gy)) / area
                w1 = ((cx_ - gx) * (ay - gy) - (ax - gx) * (cy_ - gy)) / area
                w2 = 1 - w0 - w1
                inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
                if not inside.any():
                    continue
                d = w0 * z2[a] + w1 * z2[b] + w2 * z2[c]
                sub = zb[y0:y1_, x0:x1_]
                ok = inside & (d > sub)
                if not ok.any():
                    continue
                n = w0[..., None] * N[ia[2]] + w1[..., None] * N[ib[2]] + w2[..., None] * N[ic[2]]
                n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
                sh = 0.45 + 0.6 * np.clip(n @ light, 0, 1)
                if tex is not None:
                    u = w0 * T[ia[1]][0] + w1 * T[ib[1]][0] + w2 * T[ic[1]][0]
                    v = w0 * T[ia[1]][1] + w1 * T[ib[1]][1] + w2 * T[ic[1]][1]
                    th, tw = tex.shape[:2]
                    col = tex[np.clip(((1 - v) * th).astype(int), 0, th - 1), np.clip((u * tw).astype(int), 0, tw - 1)]
                else:
                    col = np.full(sh.shape + (3,), 200.0)
                sub[ok] = d[ok]
                img[y0:y1_, x0:x1_][ok] = np.clip(col[ok] * sh[ok][:, None], 0, 255)
    return Image.fromarray(img.astype(np.uint8))


def car(body, wheel, wheels, out, views=((205, 18), (155, 18), (270, 2), (30, 20)), scale=15):
    parts = [load(body)]
    for (x, y, z) in wheels:
        W = load(wheel)
        V = W[0] - np.array([8, 8, 8]) + np.array([x, y, z])
        parts.append((V,) + W[1:])
    ims = [render(parts, y, p, scale=scale) for y, p in views]
    big = Image.new('RGB', (1800, 1800))
    for i, im in enumerate(ims):
        big.paste(im, ((i % 2) * 900, (i // 2) * 900))
    big.save(out)
