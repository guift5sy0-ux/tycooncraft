# v0.43.49 화물차(캡오버 탑차) 모델 + 차량 보호구(스파이크·장갑판·불바) 덧씌우는 모델 (세단·화물차)
# 좌표: 모델 단위 (렌더러가 K=2 로 키움 → 8단위 = 1블록), 앞 = -Z
import sys, os, random, math
sys.path.insert(0, os.path.dirname(__file__))
from voxlib import build, plain, shade

random.seed(4349)
PAINT = (38, 76, 150)        # 캡: 짙은 파랑
PAINT_D = (26, 52, 104)
ALU = (196, 200, 206)        # 탑차 알루미늄
BLK = (34, 34, 38)
GLASS = (58, 78, 96)
STEEL = (150, 152, 158)


def paint(base, edge=0.8, noise=0.035):
    def p(x, y, w, h):
        f = 1 + random.uniform(-noise, noise)
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= edge
        elif y == 1:
            f *= 1.06
        return shade(base, f)
    return p


def cab_front(x, y, w, h):   # 앞면: 위 앞유리 / 아래 그릴 + 전조등 + 와이퍼 (y 0 = 위)
    f = 1 + random.uniform(-0.03, 0.03)
    if x == 0 or x == w - 1 or y == 0:
        return shade(PAINT_D, f)
    if y < h * 0.46:   # 앞유리
        if x <= 1 or x >= w - 2 or y <= 1:
            return shade(BLK, f)
        hl = 1.35 if (x - y) % 11 in (0, 1) and x < w * 0.6 else 1.0   # 빛 반사
        if y == int(h * 0.42) and (w * 0.2 < x < w * 0.45 or w * 0.55 < x < w * 0.8):
            return shade(BLK, 1)   # 와이퍼
        return shade(GLASS, f * hl)
    if y < h * 0.5:
        return shade(PAINT_D, f)
    gy = y - h * 0.5
    if h * 0.62 < y < h * 0.86 and w * 0.28 < x < w * 0.72:   # 그릴
        return shade((24, 24, 26), 1.0) if int(gy) % 2 else shade((90, 92, 98), f)
    if h * 0.64 < y < h * 0.8 and (2 <= x < w * 0.2 or w * 0.8 <= x < w - 2):   # 전조등
        return shade((250, 246, 220), 1.0) if (x + y) % 3 else shade((210, 210, 200), 1.0)
    if y > h * 0.9:
        return shade(PAINT_D, f * 0.9)
    return shade(PAINT, f)


def cab_side(x, y, w, h):   # 옆면: 문 + 창 + 손잡이 + 계단 (x 0 = 앞쪽(north) 이 east 면에선 반대일 수 있어 대칭으로)
    f = 1 + random.uniform(-0.03, 0.03)
    if y == 0 or x == 0 or x == w - 1:
        return shade(PAINT_D, f)
    win = h * 0.1 < y < h * 0.45 and w * 0.12 < x < w * 0.88
    if win:
        return shade(GLASS, f * (1.3 if (x + y) % 9 in (0, 1) else 1))
    if x in (int(w * 0.1), int(w * 0.9)) and y < h * 0.9:
        return shade(PAINT_D, 0.85)   # 문 틈
    if int(h * 0.52) <= y <= int(h * 0.55) and w * 0.62 < x < w * 0.8:
        return shade((30, 30, 32), 1)   # 손잡이
    if y > h * 0.88:
        return shade((44, 44, 48), f)   # 계단
    return shade(PAINT, f)


def ribbed(base):   # 탑차 옆면: 세로 리브 + 아래 주황 띠 + 위 테두리
    def p(x, y, w, h):
        f = 1 + random.uniform(-0.025, 0.025)
        if y <= 1 or y >= h - 2:
            return shade((150, 152, 158), f)
        if h * 0.78 < y < h * 0.86:
            return shade((236, 118, 18), f)   # 띠
        if x % 6 == 0:
            return shade(base, f * 0.82)
        if x % 6 == 1:
            return shade(base, f * 1.08)
        return shade(base, f)
    return p


def rear_doors(x, y, w, h):   # 뒤: 양문 + 잠금 막대 + 손잡이 + 후미등
    f = 1 + random.uniform(-0.025, 0.025)
    if y <= 1 or x <= 1 or x >= w - 2 or y >= h - 2:
        return shade((140, 142, 148), f)
    if x in (w // 2 - 1, w // 2):
        return shade((90, 92, 98), 1)   # 가운데 틈
    if x in (int(w * 0.3), int(w * 0.7)) and y > 3:
        return shade((120, 122, 128), 1.0 if y % 4 else 0.8)   # 잠금 막대
    if h * 0.5 < y < h * 0.56 and (w * 0.33 < x < w * 0.42 or w * 0.58 < x < w * 0.67):
        return shade(BLK, 1)
    if y > h * 0.86 and (x < w * 0.12 or x > w * 0.88):
        return shade((200, 30, 30), 1.0)   # 후미등
    return shade(ALU, f)


def tread(x, y, w, h):
    return shade((40, 40, 44), 1.0 if (x + y) % 2 else 0.85)


def truck_boxes():
    B = []
    add = lambda n, f, t, c: B.append({'n': n, 'f': f, 't': t, 'c': c})
    # 차대·범퍼
    add('frame', [1, 2.2, -14.5], [15, 4.4, 31], plain((44, 44, 48)))
    add('bumper', [-1.2, 2.0, -15.8], [17.2, 5.0, -14.4], {'*': paint((60, 62, 68)), 'north': paint((70, 72, 78))})
    add('plate', [5.5, 2.6, -16.0], [10.5, 4.4, -15.8], {'north': lambda x, y, w, h: shade((245, 245, 240), 1) if 0 < y < h - 1 and 0 < x < w - 1 and (x % 3) else shade((30, 30, 30), 1)})
    # 캡 (캡오버)
    add('cab', [-1.5, 4.4, -14.4], [17.5, 17.0, 1.5], {'north': cab_front, 'east': cab_side, 'west': cab_side, 'south': paint(PAINT_D), 'up': paint(PAINT), 'down': plain(BLK)})
    add('roof', [-1.0, 17.0, -13.6], [17.0, 18.0, 0.8], paint(PAINT, 0.85))
    add('visor', [-1.2, 15.6, -15.0], [17.2, 16.2, -14.4], paint(PAINT_D))
    for sx, mx in ((-1.5, -3.0), (17.5, 19.0)):   # 사이드 미러 + 팔
        x0, x1 = (mx, sx) if mx < sx else (sx, mx)
        add('mirror_arm', [x0, 12.4, -12.6], [x1, 12.9, -12.1], plain(BLK))
        mx0, mx1 = (mx - 0.4, mx + 0.6) if mx < sx else (mx - 0.6, mx + 0.4)
        add('mirror', [mx0, 10.4, -12.9], [mx1, 13.8, -11.9], {'*': plain(BLK), 'south': plain((120, 140, 160))})
    # 탑 (화물칸)
    add('box', [-2.0, 4.6, 2.0], [18.0, 21.0, 31.5], {'east': ribbed(ALU), 'west': ribbed(ALU), 'south': rear_doors, 'north': ribbed((180, 184, 190)), 'up': paint((210, 214, 220), 0.9), 'down': plain((70, 70, 74))})
    add('box_cap', [-2.2, 20.6, 1.8], [18.2, 21.4, 31.7], plain((150, 152, 158)))
    # 연료 탱크·배기관·흙받이·발판
    add('tank', [-1.6, 2.6, -3.0], [1.0, 5.2, 1.0], {'*': paint((196, 198, 204), 0.75)})
    add('exhaust', [17.6, 4.4, 0.4], [18.6, 19.5, 1.4], plain((70, 70, 74)))
    add('exhaust_tip', [17.4, 19.5, 0.2], [18.8, 20.2, 1.6], plain((40, 40, 40)))
    for z0 in (-12.5, 17.0):
        L = 6.5 if z0 < 0 else 12.0
        add('guard', [-2.1, 7.2, z0], [-1.4, 7.8, z0 + L], plain(BLK))
        add('guard', [17.4, 7.2, z0], [18.1, 7.8, z0 + L], plain(BLK))
    add('step', [-2.0, 3.0, -8.0], [-1.2, 3.6, -4.0], {'*': tread})
    add('step', [17.2, 3.0, -8.0], [18.0, 3.6, -4.0], {'*': tread})
    add('rear_bumper', [-1.0, 2.8, 31.5], [17.0, 4.2, 32.0], plain((60, 62, 68)))
    return B


build('truck_body', truck_boxes(), None, size=512, faces_px=3, seed=4349)


# v0.43.50 화물차 캡 실내 (1인칭 탑승 중에만 그림): 바깥 상자는 안쪽 면이 없어 운전석에서 밖이 그대로 보였음
# 운전자 눈 ≈ 모델 (4.5, 13.7, -5.5) · 조수석 x 11.5 · 앞유리 z -14.4 · 캡 x -1.5~17.5, y 4.4~17
DASH = (40, 41, 45)


def gauges(x, y, w, h):   # 계기판 (운전석 쪽): 원형 계기 2개 + 경고등 줄
    f = 1 + random.uniform(-0.03, 0.03)
    for cx in (w * 0.18, w * 0.34):
        d = math.hypot(x - cx, (y - h * 0.4) * 1.0)
        if d < h * 0.3:
            if d > h * 0.24:
                return shade((150, 152, 158), f)
            if abs((x - cx) * 0.6 - (y - h * 0.4)) < 0.7 and y < h * 0.4:
                return shade((230, 60, 40), 1)   # 바늘
            return shade((14, 14, 16), f)
    if h * 0.78 < y < h * 0.9 and w * 0.1 < x < w * 0.42 and x % 3 == 0:
        return shade(((80, 200, 90), (230, 180, 40), (220, 60, 50))[x // 3 % 3], 1)
    if y < 1:
        return shade((70, 72, 78), f)
    return shade(DASH, f * (0.92 if y % 3 == 0 else 1))


def seat_fabric(x, y, w, h):
    f = 1 + random.uniform(-0.05, 0.05)
    if x % 4 == 0:
        f *= 0.82   # 누빔 줄
    return shade((52, 54, 60), f)


def cab_inside_boxes():
    B = []
    add = lambda n, f, t, c, r=None: B.append({'n': n, 'f': f, 't': t, 'c': c, **({'r': r} if r else {})})
    trim = plain((64, 66, 72), 0.04, 0.85)
    door = plain((30, 58, 116), 0.03, 0.9)
    add('floor', [-1.2, 4.4, -14.2], [17.2, 5.0, 1.2], {'*': tread})
    add('headliner', [-1.2, 16.4, -14.2], [17.2, 17.0, 1.2], plain((150, 150, 146), 0.04, 0.9))
    # 대시보드 (윗면은 평평, 운전자 쪽 면에 계기판)
    add('dash', [-1.2, 5.0, -14.2], [17.2, 10.6, -11.6], {'south': gauges, 'up': plain(DASH, 0.03, 0.85), '*': plain(DASH)})
    add('dash_lip', [-1.2, 10.6, -14.2], [17.2, 11.2, -12.6], plain((28, 28, 32)))
    add('vent', [9.6, 9.0, -11.7], [12.4, 10.0, -11.5], {'*': lambda x, y, w, h: shade((18, 18, 20), 1) if y % 2 else shade((90, 92, 98), 1)})
    add('radio', [7.0, 7.0, -11.7], [9.6, 8.6, -11.5], {'*': lambda x, y, w, h: shade((90, 200, 120), 1) if (1 <= y <= 2 and 1 < x < w - 2) else shade((22, 22, 24), 1)})
    # 앞유리 틀: A필러·위 테두리·아래 턱 (유리는 비워 둠)
    add('pillar_l', [-1.4, 11.0, -14.4], [0.0, 16.6, -13.0], trim, {'angle': -22.5, 'axis': 'x', 'origin': [0, 11, -14]})
    add('pillar_r', [16.0, 11.0, -14.4], [17.4, 16.6, -13.0], trim, {'angle': -22.5, 'axis': 'x', 'origin': [16, 11, -14]})
    add('pillar_c', [7.6, 11.0, -14.4], [8.4, 16.4, -14.0], trim)   # 가운데 분할 (2분할 앞유리)
    add('header', [-1.2, 16.0, -14.4], [17.2, 16.6, -13.2], trim)
    add('visor_l', [0.4, 15.9, -13.2], [6.6, 16.3, -11.2], plain((120, 118, 110)))
    add('mirror_in', [7.0, 14.0, -13.2], [9.0, 15.0, -12.8], {'south': plain((150, 170, 190)), '*': plain((30, 30, 32))})
    # 문 안쪽 (창 아래만 막고 창틀은 테두리만)
    for x0, x1 in ((-1.5, -0.8), (16.8, 17.5)):
        add('door_lo', [x0, 5.0, -13.6], [x1, 10.4, 0.8], door)
        add('door_rail', [x0, 10.4, -13.6], [x1, 11.0, 0.8], trim)
        add('door_top', [x0, 15.8, -13.6], [x1, 16.4, 0.8], trim)
        add('b_pillar', [x0, 11.0, -1.0], [x1, 15.8, 0.8], trim)
    add('handle_l', [-0.8, 8.6, -6.0], [-0.4, 9.0, -4.0], plain((150, 152, 158)))
    add('handle_r', [16.4, 8.6, -6.0], [16.8, 9.0, -4.0], plain((150, 152, 158)))
    add('back_wall', [-1.2, 5.0, 0.8], [17.2, 16.4, 1.4], plain((58, 60, 66), 0.04, 0.9))
    add('back_win', [3.0, 11.6, 0.7], [13.0, 14.8, 0.8], {'north': plain((40, 54, 66), 0.03, 0.7)})
    # 운전대: 기둥 + 기울인 4각 테
    # 운전대: 눈(13.7)보다 한참 아래·앞, 버스처럼 눕힌 테 (위만 시야 아래쪽에 걸림)
    rot = {'angle': -45, 'axis': 'x', 'origin': [4.5, 9.6, -10.8]}
    add('column', [4.1, 7.6, -12.6], [4.9, 8.4, -10.4], plain((24, 24, 26)), {'angle': -22.5, 'axis': 'x', 'origin': [4.5, 8.0, -11.0]})
    add('wheel_t', [2.7, 11.0, -11.1], [6.3, 11.5, -10.6], plain((22, 22, 24)), rot)
    add('wheel_b', [2.7, 7.7, -11.1], [6.3, 8.2, -10.6], plain((22, 22, 24)), rot)
    add('wheel_l', [2.7, 8.2, -11.1], [3.2, 11.0, -10.6], plain((22, 22, 24)), rot)
    add('wheel_r', [5.8, 8.2, -11.1], [6.3, 11.0, -10.6], plain((22, 22, 24)), rot)
    add('hub', [4.0, 9.1, -11.1], [5.0, 10.1, -10.8], plain((90, 92, 98)), rot)
    add('spoke', [3.2, 9.4, -11.0], [5.8, 9.8, -10.8], plain((30, 30, 32)), rot)
    # 기어봉·좌석
    add('console', [6.8, 5.0, -11.6], [9.2, 7.4, -5.0], plain(DASH))
    add('shifter', [7.8, 7.4, -9.6], [8.2, 8.8, -9.2], plain((26, 26, 28)))
    add('knob', [7.6, 8.8, -9.8], [8.4, 9.4, -9.0], plain((14, 14, 16)))
    for cx in (4.5, 11.5):
        add('cushion', [cx - 2.8, 5.0, -6.0], [cx + 2.8, 7.6, -0.6], {'*': seat_fabric})
        add('backrest', [cx - 2.8, 7.6, -1.6], [cx + 2.8, 14.4, -0.2], {'*': seat_fabric}, {'angle': 22.5, 'axis': 'x', 'origin': [cx, 7.6, -0.9]})
        add('headrest', [cx - 1.6, 14.4, -0.8], [cx + 1.6, 16.0, 0.4], {'*': seat_fabric})
    return B


build('truck_cab_inside', cab_inside_boxes(), None, size=512, faces_px=4, seed=4350)

# ───────── 보호구 (덧씌우는 모델) ─────────
SPIKE = (190, 192, 198)


def spike_row(B, name, x0, x1, y, z, length, n, size=0.7, axis='z'):
    """앞쪽(−z)이나 옆(±x)으로 튀어나온 쇠가시 n개"""
    for i in range(n):
        cx = x0 + (x1 - x0) * (i + 0.5) / n
        s = size
        if axis == 'z':
            B.append({'n': name, 'f': [cx - s, y - s, z - length], 't': [cx + s, y + s, z], 'c': paint(SPIKE, 0.7)})
            B.append({'n': name + '_tip', 'f': [cx - s * 0.45, y - s * 0.45, z - length - 0.9], 't': [cx + s * 0.45, y + s * 0.45, z - length], 'c': plain((230, 232, 238))})


def hub_spikes(B, wheels, out_len=1.8):
    for (x, y, z, side) in wheels:   # side = -1(왼쪽) / +1(오른쪽): 바퀴 바깥으로
        x0, x1 = (x, x + out_len) if side > 0 else (x - out_len, x)
        B.append({'n': 'hub', 'f': [x0, y - 0.55, z - 0.55], 't': [x1, y + 0.55, z + 0.55], 'c': paint(SPIKE, 0.7)})
        tx0, tx1 = (x1, x1 + 0.9) if side > 0 else (x0 - 0.9, x0)
        B.append({'n': 'hub_tip', 'f': [tx0, y - 0.25, z - 0.25], 't': [tx1, y + 0.25, z + 0.25], 'c': plain((230, 232, 238))})


def riveted(base):
    def p(x, y, w, h):
        f = 1 + random.uniform(-0.05, 0.05)
        if (x % 5 == 1 and y in (1, h - 2)) or (y % 5 == 1 and x in (1, w - 2)):
            return shade((200, 200, 205), 1)   # 리벳
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            f *= 0.72
        if (x * 7 + y * 3) % 23 == 0:
            f *= 0.82   # 긁힘
        return shade(base, f)
    return p


def slits(x, y, w, h):   # 앞유리 철판: 시야용 가로 틈
    if y % 4 == 2 and 1 <= x < w - 1:
        return shade((12, 12, 14), 1)
    return riveted((104, 106, 112))(x, y, w, h)


def tube(base=(30, 30, 34)):
    return paint(base, 0.75, 0.05)


def kits(prefix, d, zs=0.0):
    """zs: 모델 범위(−16~32)를 넘지 않게 z 를 밀어 둠 → 렌더러가 −zs/8 블록 되돌림"""
    def sh(B):
        for b in B:
            b['f'] = [b['f'][0], b['f'][1], b['f'][2] + zs]
            b['t'] = [b['t'][0], b['t'][1], b['t'][2] + zs]
        return B
    # 스파이크: 앞범퍼 가시 줄 + 바퀴 허브 가시
    B = []
    spike_row(B, 'front', d['x0'] + 1, d['x1'] - 1, d['bumper_y'], d['front_z'], 2.2, d['spikes'])
    spike_row(B, 'front_hi', d['x0'] + 2, d['x1'] - 2, d['bumper_y'] + 2.2, d['front_z'], 1.6, d['spikes'] - 1, 0.55)
    hub_spikes(B, d['hubs'])
    build(prefix + '_kit_spikes', sh(B), None, size=128, faces_px=3, seed=11)
    # 장갑판: 옆 창·문을 덮는 철판 + 앞유리 틈 철판
    B = []
    for side, x0, x1 in (('l', d['x0'] - 0.5, d['x0'] - 0.05), ('r', d['x1'] + 0.05, d['x1'] + 0.5)):
        for (z0, z1, y0, y1) in d['panels']:
            B.append({'n': 'plate_' + side, 'f': [x0, y0, z0], 't': [x1, y1, z1], 'c': riveted((112, 114, 120))})
    wz, wy0, wy1 = d['windshield']
    B.append({'n': 'shield', 'f': [d['x0'] + 0.6, wy0, wz - 0.5], 't': [d['x1'] - 0.6, wy1, wz - 0.05], 'c': {'north': slits, '*': riveted((104, 106, 112))}})
    build(prefix + '_kit_plates', sh(B), None, size=256, faces_px=3, seed=12)
    # 불바: 앞 범퍼 밖 관형 가드 (세로 기둥 + 가로 관 2단)
    B = []
    fz = d['front_z'] - 1.6
    xa, xb = d['x0'] + 0.5, d['x1'] - 0.5
    yb, yt = d['bar_y0'], d['bar_y1']
    for x in (xa, (xa * 2 + xb) / 3, (xa + xb * 2) / 3, xb - 1):
        B.append({'n': 'post', 'f': [x, yb, fz], 't': [x + 1, yt, fz + 1], 'c': tube()})
    B.append({'n': 'rail_lo', 'f': [xa, yb + 1, fz - 0.2], 't': [xb, yb + 2.2, fz + 1.2], 'c': tube()})
    B.append({'n': 'rail_hi', 'f': [xa + 1.5, yt - 1.2, fz - 0.2], 't': [xb - 1.5, yt, fz + 1.2], 'c': tube()})
    B.append({'n': 'brace_l', 'f': [xa, yb, fz + 1], 't': [xa + 1, yb + 1, d['front_z']], 'c': tube()})
    B.append({'n': 'brace_r', 'f': [xb - 1, yb, fz + 1], 't': [xb, yb + 1, d['front_z']], 'c': tube()})
    build(prefix + '_kit_bullbar', sh(B), None, size=128, faces_px=3, seed=13)


# 세단 (car_body: x −2.1~18.1, 앞 z −11.7, 바퀴 중심 y 3.5 / x 0.25·15.75 / z −3.75·19.75)
kits('car', {'x0': -2.1, 'x1': 18.1, 'front_z': -11.7, 'bumper_y': 4.2, 'spikes': 6,
             'hubs': [(-1.6, 3.5, -3.75, -1), (17.6, 3.5, -3.75, 1), (-1.6, 3.5, 19.75, -1), (17.6, 3.5, 19.75, 1)],
             'panels': [(-3.0, 8.5, 6.0, 10.8), (9.5, 19.0, 6.0, 10.8)], 'windshield': (-4.0, 7.5, 11.0), 'bar_y0': 2.0, 'bar_y1': 8.5})
# 화물차 (truck_body: x −1.5~17.5 캡, 앞 z −14.4(범퍼 −15.8), 바퀴 중심 y 4 / z −9·20·25.5)
kits('truck', {'x0': -1.5, 'x1': 17.5, 'front_z': -15.8, 'bumper_y': 3.6, 'spikes': 7,
               'hubs': [(-1.9, 4.0, -9.0, -1), (17.9, 4.0, -9.0, 1), (-2.3, 4.0, 20.0, -1), (18.3, 4.0, 20.0, 1), (-2.3, 4.0, 25.4, -1), (18.3, 4.0, 25.4, 1)],
               'panels': [(-12.0, -2.0, 9.0, 15.5)], 'windshield': (-14.4, 11.0, 16.2), 'bar_y0': 2.0, 'bar_y1': 11.0}, zs=6.0)
