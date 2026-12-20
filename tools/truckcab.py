# v0.43.86 타이쿤 카고(화물차) 1인칭 운전석 실내를 곡면 메쉬로 다시 만듦 (승용차와 같은 tools/interior.py 부품)
#   예전 truck_cab_inside (상자 JSON, tools/vehmodels.py) 와 같은 자리: 바닥 4.4~5.0 · 천장 16.4 · 앞유리 z -14.4 (22.5° 기움) · 뒷벽 z 0.8 · 문 안쪽 x -0.8 / 16.8
import sys, os, math, glob
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from PIL import Image
from meshbody import Spec, TEX
from meshcar import Mesh, boxmesh, norm, ROOT
from interior import Interior, sweep


class TruckCab(Spec):
    NAME = 'truck_cab'
    P = np.array([30, 58, 116])
    arches = []
    WH, TW = 7.0, 2.0
    cab = dict(floor=6.2, seat_x=3.5, seat_z=-6.0, rear_z=None, dash_z=-12.4, dash_y=10.8, dash_h=8.6)
    THEME = {'leather': (58, 60, 66), 'insert': (40, 62, 110), 'dashmid': (84, 86, 92), 'accent': (190, 194, 200), 'headliner': (150, 150, 146), 'dashlow': (44, 44, 48),
             'doorlow': (40, 42, 46), 'carpet': (34, 34, 36)}

    def W(self, z):
        return 9.0

    def top(self, z):          # 천장 (안쪽): 앞유리 경사 → 평평
        if z < -14.4:
            return 11.0
        if z < -12.1:
            return 11.0 + (z + 14.4) / 2.3 * 5.4
        return 16.4

    def belt(self, z):
        return 11.0

    def Rh(self, z):
        return 8.6

    def crown(self, z):
        return 0.0

    def yb(self, z):
        return 4.4

    def arch(self, z):
        return None

    def surf_top(self, ax, z):
        return self.top(z)

    def section(self, z):
        return [(0, 4.4), (8.0, 4.4), (8.0, 4.4), (8.8, 4.4), (8.8, 4.6), (8.8, 16.0), (8.6, 16.4), (0, 16.4)]


class TruckInterior(Interior):
    def wall(self, z, y):
        return 8.8 - 0.02


def beam(m, p0, p1, w, h, uv):
    """p0 → p1 사각 막대 (너비 w 는 x 방향)"""
    p0, p1 = np.array(p0, float), np.array(p1, float)
    d = p1 - p0
    d /= np.linalg.norm(d)
    a = np.array([1.0, 0, 0])
    b = np.cross(d, a)
    rows = []
    for p in (p0, p1):
        rows.append([tuple(p + a * sx * w / 2 + b * sy * h / 2) for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1))])
    sweep(m, rows, lambda i, k: uv)


def main():
    s = TruckCab()
    s.SW = dict(Spec.SW, paint=tuple(int(v) for v in s.P))
    s.SW.update(s.THEME)
    s.swatch_paint = s.swatch('paint')
    S = s.swatch
    # 견본 텍스처 (왼쪽 칸 · 차체 텍스처와 같은 배치)
    TW_, TH_ = 1024, 512
    full = np.zeros((TH_, TW_, 4), dtype=np.uint8)
    names = list(s.SW)
    for k, nm in enumerate(names):
        r0 = int(TH_ * (k / len(names)))
        r1 = int(TH_ * ((k + 1) / len(names))) - 1
        full[r0:r1 + 1, 0:16] = (*s.SW[nm], 255)
    Image.fromarray(full, 'RGBA').save(os.path.join(TEX, 'truck_cab_tex.png'))
    m = Mesh()
    # ── 껍데기: 바닥 · 천장 · 문 · 기둥 · 뒷벽 · 앞유리 틀 ──
    boxmesh(m, 'b', (-1.2, 4.4, -14.2), (17.2, 5.0, 1.2), uv=S('carpet'))
    boxmesh(m, 'b', (-1.2, 16.4, -12.0), (17.2, 17.0, 1.2), uv=S('headliner'))
    for x0, x1 in ((-1.5, -0.8), (16.8, 17.5)):
        boxmesh(m, 'b', (x0, 5.0, -13.6), (x1, 8.6, 0.8), uv=S('doorlow'))
        boxmesh(m, 'b', (x0, 8.6, -13.6), (x1, 10.4, 0.8), uv=S('dashmid'))
        boxmesh(m, 'b', (x0, 10.4, -13.6), (x1, 11.0, 0.8), uv=S('black'))
        boxmesh(m, 'b', (x0, 15.8, -12.0), (x1, 16.4, 0.8), uv=S('headliner'))
        boxmesh(m, 'b', (x0, 11.0, -1.0), (x1, 15.8, 0.8), uv=S('headliner'))
    boxmesh(m, 'b', (-1.2, 5.0, 0.8), (17.2, 11.2, 1.4), uv=S('doorlow'))
    boxmesh(m, 'b', (-1.2, 11.2, 0.8), (3.0, 16.4, 1.4), uv=S('headliner'))
    boxmesh(m, 'b', (13.0, 11.2, 0.8), (17.2, 16.4, 1.4), uv=S('headliner'))
    boxmesh(m, 'b', (3.0, 14.8, 0.8), (13.0, 16.4, 1.4), uv=S('headliner'))
    boxmesh(m, 'b', (3.0, 11.2, 0.8), (13.0, 11.6, 1.4), uv=S('headliner'))
    boxmesh(m, 'b', (3.0, 11.6, 0.75), (13.0, 14.8, 0.8), uv=S('mirror'))
    for x in (-0.7, 16.7, 8.0):
        beam(m, (x, 10.8, -14.45), (x, 16.5, -12.05), 1.2 if x != 8.0 else 0.6, 0.7, S('headliner'))
    boxmesh(m, 'b', (-1.2, 16.0, -12.6), (17.2, 16.6, -11.8), uv=S('headliner'))
    # ── 실내 부품 (승용차 공용) ──
    TruckInterior(s, m).build()
    # ── 운전대 (멈춘 모양으로 붙임): 승용차 운전대 메쉬를 만들어 기울여 옮김 ──
    import objview
    s.NAME = '_tmp_truckcab'
    s.build_steer()
    tmp_tex = os.path.join(TEX, '_tmp_truckcab_bodytex.png')
    Image.fromarray(full, 'RGBA').save(tmp_tex)
    V, T, N, F, mats = objview.load('_tmp_truckcab_steer')
    os.remove(tmp_tex)
    for f in glob.glob(os.path.join(ROOT, 'models', 'vehicle', '_tmp_truckcab_*')):
        os.remove(f)
    a = math.radians(s.STEER_TILT)
    ca, sa = math.cos(a), math.sin(a)
    c = s.steer_center()

    def tr(p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        return (x + c[0], y * ca - z * sa + c[1], y * sa + z * ca + c[2])

    def tn(n):
        return norm((n[0], n[1] * ca - n[2] * sa, n[1] * sa + n[2] * ca))
    for mat, idx in F:
        vids = [(m.add_v(tr(V[i])), m.add_vt(tuple(T[t])), m.add_vn(tn(N[n]))) for i, t, n in idx]
        m.face('b', vids)
    m.write('truck_cab_inside', {'b': ('truck_cab_tex', False)})
    old = os.path.join(TEX, 'truck_cab_inside.png')
    if os.path.exists(old):
        os.remove(old)


if __name__ == '__main__':
    main()
