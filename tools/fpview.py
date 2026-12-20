# 운전석 1인칭 미리보기 (원근 투영 간이 래스터라이저) — 게임 없이 실내 확인용
# 사용: python3 tools/fpview.py NAME eye_x,y,z [yaw pitch] [out.png] [steer_x,y,z]
import sys, os, math
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from objview import load


def render(parts, eye, yaw=0.0, pitch=-12.0, W=640, H=360, fov=70.0, bg=(150, 180, 220)):
    img = np.zeros((H, W, 3)) + np.array(bg)
    zb = np.full((H, W), 1e9)
    ya, pa = math.radians(yaw), math.radians(pitch)
    f = (H / 2) / math.tan(math.radians(fov) / 2)
    light = np.array([0.3, 0.85, -0.45]); light /= np.linalg.norm(light)
    for (V, T, N, F, mats) in parts:
        P = V - np.array(eye)
        x1 = P[:, 0] * math.cos(ya) + P[:, 2] * math.sin(ya)
        z1 = -P[:, 0] * math.sin(ya) + P[:, 2] * math.cos(ya)
        y2 = P[:, 1] * math.cos(pa) + z1 * math.sin(pa)
        z2 = -P[:, 1] * math.sin(pa) + z1 * math.cos(pa)
        depth = -z2
        ok_v = depth > 0.05
        px = W / 2 + x1 / np.maximum(depth, 1e-3) * f
        py = H / 2 - y2 / np.maximum(depth, 1e-3) * f
        for mat, idx in F:
            tex = mats.get(mat)
            vs = [k[0] for k in idx]
            for i in range(1, len(vs) - 1):
                a, b, c = vs[0], vs[i], vs[i + 1]
                ia, ib, ic = idx[0], idx[i], idx[i + 1]
                if not (ok_v[a] and ok_v[b] and ok_v[c]):
                    continue
                ax, ay, bx, by, cx_, cy_ = px[a], py[a], px[b], py[b], px[c], py[c]
                area = (bx - ax) * (cy_ - ay) - (cx_ - ax) * (by - ay)
                if area >= 0:
                    continue
                x0, x1_ = int(max(0, min(ax, bx, cx_))), int(min(W - 1, max(ax, bx, cx_)) + 1)
                y0, y1_ = int(max(0, min(ay, by, cy_))), int(min(H - 1, max(ay, by, cy_)) + 1)
                if x0 >= x1_ or y0 >= y1_:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1_) + 0.5, np.arange(y0, y1_) + 0.5)
                w0 = ((bx - gx) * (cy_ - gy) - (cx_ - gx) * (by - gy)) / area
                w1 = ((cx_ - gx) * (ay - gy) - (ax - gx) * (cy_ - gy)) / area
                w2 = 1 - w0 - w1
                inside = (w0 >= -1e-6) & (w1 >= -1e-6) & (w2 >= -1e-6)
                if not inside.any():
                    continue
                d = 1 / (w0 / depth[a] + w1 / depth[b] + w2 / depth[c])
                sub = zb[y0:y1_, x0:x1_]
                ok = inside & (d < sub)
                if not ok.any():
                    continue
                n = w0[..., None] * N[ia[2]] + w1[..., None] * N[ib[2]] + w2[..., None] * N[ic[2]]
                n /= np.linalg.norm(n, axis=-1, keepdims=True) + 1e-9
                sh = 0.5 + 0.55 * np.clip(n @ light, 0, 1)
                u = w0 * T[ia[1]][0] + w1 * T[ib[1]][0] + w2 * T[ic[1]][0]
                v = w0 * T[ia[1]][1] + w1 * T[ib[1]][1] + w2 * T[ic[1]][1]
                th, tw = tex.shape[:2]
                col = tex[np.clip(((1 - v) * th).astype(int), 0, th - 1), np.clip((u * tw).astype(int), 0, tw - 1)]
                sub[ok] = d[ok]
                img[y0:y1_, x0:x1_][ok] = np.clip(col[ok][:, :3] * sh[ok][:, None], 0, 255)
    return Image.fromarray(img.astype(np.uint8))


if __name__ == '__main__':
    name = sys.argv[1]
    eye = [float(v) for v in sys.argv[2].split(',')]
    yaw = float(sys.argv[3]) if len(sys.argv) > 3 else 0.0
    pitch = float(sys.argv[4]) if len(sys.argv) > 4 else -12.0
    out = sys.argv[5] if len(sys.argv) > 5 else '/tmp/fp_%s.png' % name
    parts = [load(name if name.endswith('_inside') else name + '_body')]
    render(parts, eye, yaw, pitch).save(out)
    print(out)
