# v0.43.68 새 승용차 4종 모델: 저가형 세단(미니), 고가형 세단(프레스티지), SUV, 픽업트럭
# 실행: python3 tools/carmodels.py [mini lux suv pickup]   (기존 세단 '타이쿤 S'는 그대로 중간 등급)
# 스킨(모양) 업데이트 대비: SPECS 에 모양 하나 = 사양 하나. 같은 차종의 다른 모양은 사양만 새로 쓰면 됨.
import sys, os, math, random
sys.path.insert(0, os.path.dirname(__file__))
from carlib import Model, rot, wheel, kits, item_model, jit, mix, shade

GLASS = (52, 70, 86)
BLACK = (30, 31, 34)
TRIM = (46, 47, 52)
CHROME = (206, 210, 218)
UNDER = (26, 26, 28)
LAMP = (246, 242, 222)
AMBER = (240, 150, 40)
TAIL = (190, 30, 34)
PLATE = (232, 232, 226)


def glass_col(X, Y, Z, top, bottom, k=0.0, tint=GLASS):
    t = (Y - bottom) / max(0.1, top - bottom)
    c = mix(tint, shade(tint, 0.78), max(0, min(1, t)))
    s = (Z * 0.9 + Y * 1.1 + X * 0.35 + k) % 7.5
    if s < 0.45 or 1.1 < s < 1.35:
        c = mix(c, (170, 196, 214), 0.55)
    return jit(c, 0.015)


def plate(X, Y, x0, x1, y0, y1):
    if Y > y1 - 0.25 or Y < y0 + 0.25 or X < x0 + 0.25 or X > x1 - 0.25:
        return jit((40, 40, 44), 0.02)
    if abs(Y - (y0 + y1) / 2) < 0.2 and int((X - x0) * 3) % 4 != 3 and x0 + 0.8 < X < x1 - 0.8:
        return jit((36, 40, 60), 0.02)
    return jit(PLATE, 0.01)


KIT_SHIFT = 4.0


def make(S):
    """S: 사양 dict. 반환: 바퀴 위치 [(x,y,z)...] (모델 단위)"""
    random.seed(S['seed'])
    P = S['paint']
    P_D = shade(P, 0.72)
    x0, x1 = S['x0'], S['x1']
    W = x1 - x0
    zf, zr = S['zf'], S['zr']
    R, TW = S['R'], S['TW']
    wzf, wzr = S['wz']
    yc, yb, yr = S['yc'], S['yb'], S['yr']
    ws0, roof_f, roof_r = S['ws0'], S['roof_f'], S['roof_r']
    style = S['style']
    bumper = S.get('bumper', 'black')
    cab_r = S.get('cab_r', roof_r + 0.8)
    seams = S.get('seams', [ws0 + 0.6, (roof_f + roof_r) / 2, roof_r - 0.6])
    tint = S.get('tint', GLASS)

    def fn(part, face, X, Y, Z):
        if part == 'under':
            return jit(UNDER, 0.03)
        if part == 'black':
            return jit(BLACK, 0.03)
        if part == 'trim':
            return jit(TRIM, 0.03)
        if part == 'chrome':
            return jit(shade(CHROME, 1.05 if face == 'up' else 0.95 if face in ('east', 'west') else 1), 0.02)
        if part == 'glass':
            return glass_col(X, Y, Z, yr, yb, 2 if face == 'north' else 0, tint)
        if part == 'interior':
            return jit((34, 34, 38), 0.04)
        if part == 'seat':
            sc = S.get('seat', (58, 60, 66))
            return jit(sc if face == 'up' else shade(sc, 0.78), 0.05)
        if part == 'mirror':
            return jit(P if face != 'north' else BLACK, 0.02)
        if part == 'bed':
            return jit((40, 40, 44) if int(X * 1.5) % 2 else (28, 28, 32), 0.04)
        if part == 'lamp':
            return S['lamp'](X, Y, Z, P, P_D)
        if part == 'tail':
            return S['tail'](X, Y, Z)
        if part == 'grille':
            return S['grille'](X, Y, Z)
        if part == 'fog':
            return jit((250, 248, 230) if (int(X * 3) + int(Y * 3)) % 3 else (200, 200, 190), 0.02)
        if part == 'plate_f':
            return plate(X, Y, 8 - 2.6, 8 + 2.6, S['plate_fy'], S['plate_fy'] + 1.3)
        if part == 'plate_r':
            return plate(X, Y, 8 - 2.6, 8 + 2.6, S['plate_ry'], S['plate_ry'] + 1.3)
        if part == 'spare':
            d = math.hypot(X - 8, Y - S['spare_y'])
            if d < 0.9:
                return jit(CHROME, 0.02)
            if d < 2.0:
                return jit(P, 0.02)
            return jit((32, 32, 36), 0.04)
        if part == 'roof_glass':
            return glass_col(X, Y, Z, yr, yb, 1, (30, 40, 52))
        # ── 차체 도장 ──
        if part == 'paint' and face == 'up' and S.get('stripe') and abs(abs(X - 8) - S['stripe'][0]) < S['stripe'][1]:
            return jit(S['stripe'][2], 0.02)   # 레이싱 줄무늬
        c = mix(shade(P, 0.9), shade(P, 1.1), max(0, min(1, (Y - yc) / (yr - yc))))
        if face in ('east', 'west'):
            for zs in seams:
                if abs(Z - zs) < 0.13 and yc + 0.6 < Y < yb + 0.1:
                    return jit(P_D, 0.02)
            cl = S.get('crease', yb - 1.6)
            if abs(Y - cl) < 0.13:
                return jit(shade(P, 1.18), 0.02)
            if abs(Y - (cl - 0.25)) < 0.12:
                return jit(shade(P, 0.84), 0.02)
            for zh in S.get('handles', []):
                if yb - 1.1 < Y < yb - 0.7 and zh < Z < zh + 1.2:
                    return jit(CHROME if S.get('chrome_handles') else TRIM, 0.02)
            if S.get('chrome_belt') and abs(Y - (yb - 0.15)) < 0.13 and roof_f - 1 < Z < roof_r + 1:
                return jit(CHROME, 0.02)
            if S.get('cladding') and Y < yc + 2.0:
                return jit(TRIM, 0.03)
            if Y < yc + 0.8:
                return jit(shade(P, 0.78), 0.02)
        if face == 'north':
            if S.get('emblem') and abs(Y - S['emblem']) < 0.45 and abs(X - 8) < 0.55:
                return jit(CHROME, 0.02)
        if face == 'south':
            if S.get('trunk_seam') and abs(Y - S['trunk_seam']) < 0.12 and x0 + 2 < X < x1 - 2:
                return jit(P_D, 0.02)
            if S.get('emblem_r') and abs(Y - S['emblem_r']) < 0.35 and abs(X - 8) < 0.6:
                return jit(CHROME, 0.02)
            if S.get('rear_chrome') and abs(Y - S['rear_chrome']) < 0.18 and x0 + 2.5 < X < x1 - 2.5:
                return jit(CHROME, 0.02)
        if face == 'up' and Z < ws0:
            if abs(X - x0 - 1.6) < 0.12 or abs(X - x1 + 1.6) < 0.12:
                return jit(P_D, 0.02)
            if S.get('hood_lines') and (abs(X - 5.6) < 0.12 or abs(X - 10.4) < 0.12):
                return jit(shade(P, 0.86), 0.02)
        return jit(c, 0.02)

    m = Model(fn)
    A = R + 0.7
    ya = 2 * R + 0.5
    m.add('under', [x0 + 1, 0.8, zf + 1.2], [x1 - 1, yc + 0.3, zr - 1.2])
    for wz in (wzf, wzr):
        m.add('under', [x0 + TW + 0.6, yc, wz - A], [x1 - TW - 0.6, ya, wz + A])
    fz_body = zf + S.get('front_inset', 1.0)
    rz_body = zr - S.get('rear_inset', 1.0)
    m.add('paint', [x0, yc, fz_body], [x1, yb, wzf - A])
    m.add('paint', [x0, yc, wzf + A], [x1, yb, wzr - A])
    m.add('paint', [x0, yc, wzr + A], [x1, yb, rz_body])
    for wz in (wzf, wzr):
        m.add('paint', [x0, ya, wz - A], [x1, yb, wz + A])
        m.add('paint', [x0, ya - 0.9, wz - A], [x1, ya, wz - A + 0.9])
        m.add('paint', [x0, ya - 0.9, wz + A - 0.9], [x1, ya, wz + A])
        if S.get('arch_trim'):
            t = S['arch_trim']
            for xs in (x0 - t, x1):
                m.add('trim', [xs, ya - 0.3, wz - A + 0.6], [xs + t, ya + 0.3, wz + A - 0.6])
                m.add('trim', [xs, ya - 1.1, wz - A - 0.1], [xs + t, ya - 0.3, wz - A + 0.7])
                m.add('trim', [xs, ya - 1.1, wz + A - 0.7], [xs + t, ya - 0.3, wz + A + 0.1])
    # 앞 얼굴
    fy0, fy1 = S['face_y']
    m.add('paint', [x0 + 0.1, fy0, zf + 0.4], [x1 - 0.1, fy1, fz_body + 0.01])
    m.add('paint', [x0 + 0.1, fy1, zf + 0.9], [x1 - 0.1, yb, fz_body + 0.01])
    m.add('paint', [x0 + 0.1, yb - 0.6, fz_body], [x1 - 0.1, yb, ws0 + 0.5])
    for (lx0, lx1) in ((x0 + 0.5, x0 + S['lamp_w']), (x1 - S['lamp_w'], x1 - 0.5)):
        m.add('lamp', [lx0, S['lamp_y'][0], zf + 0.25], [lx1, S['lamp_y'][1], zf + 0.5], faces=['north', 'up'])
    gx = S['grille_x']
    m.add('grille', [8 - gx, S['grille_y'][0], zf + 0.2], [8 + gx, S['grille_y'][1], zf + 0.45], faces=['north'])
    if S.get('grille_frame'):
        m.add('chrome', [8 - gx - 0.3, S['grille_y'][0] - 0.3, zf + 0.25], [8 + gx + 0.3, S['grille_y'][1] + 0.3, zf + 0.4])
    bumper_part = {'black': 'black', 'paint': 'paint', 'chrome': 'chrome'}[bumper]
    by = S.get('bumper_y', 3.8)
    m.add(bumper_part, [x0 + 0.2, yc - 0.2, zf], [x1 - 0.2, by, zf + 1.4])
    m.add(bumper_part, [x0 + 0.2, yc - 0.2, zr - 1.4], [x1 - 0.2, by + 0.2, zr])
    if bumper != 'black':
        m.add('black', [x0 + 2, yc - 0.3, zf - 0.1], [x1 - 2, yc + 0.9, zf + 0.5])
    m.add('plate_f', [8 - 2.6, S['plate_fy'], zf - 0.15], [8 + 2.6, S['plate_fy'] + 1.3, zf + 0.1], faces=['north'])
    if S.get('fog'):
        for fx in (x0 + 1.6, x1 - 3.0):
            m.add('fog', [fx, yc + 0.7, zf - 0.12], [fx + 1.4, yc + 1.5, zf + 0.1], faces=['north'])
    if S.get('skid'):
        m.add('chrome', [x0 + 3, yc - 0.5, zf - 0.3], [x1 - 3, yc + 0.4, zf + 1.5])
    # 뒤 얼굴 + 후미등
    rtop = S.get('rear_top', yb + 0.6)
    rear_z0 = S['rear_z0']
    if style != 'pickup':
        m.add('paint', [x0 + 0.1, 4.0, rear_z0], [x1 - 0.1, rtop, rz_body + 0.01])
        m.add('paint', [x0 + 0.1, by + 0.2, rz_body], [x1 - 0.1, rtop, zr - 0.6])
    else:
        m.add('paint', [x0 + 0.1, by + 0.2, rz_body], [x1 - 0.1, yb - 0.6, zr - 0.6])
    ty0, ty1 = S['tail_y']
    tw = S.get('tail_w', 2.4)
    m.add('tail', [x0 + 0.3, ty0, zr - 0.75], [x0 + tw, ty1, zr - 0.45], faces=['south', 'west', 'up'])
    m.add('tail', [x1 - tw, ty0, zr - 0.75], [x1 - 0.3, ty1, zr - 0.45], faces=['south', 'east', 'up'])
    if S.get('tail_bar'):
        m.add('tail', [x0 + tw, ty1 - 0.7, zr - 0.7], [x1 - tw, ty1 - 0.2, zr - 0.5], faces=['south'])
    m.add('plate_r', [8 - 2.6, S['plate_ry'], zr - 0.7], [8 + 2.6, S['plate_ry'] + 1.3, zr - 0.45], faces=['south'])
    for ex in S.get('exhaust', [x0 + 3]):
        m.add('chrome' if S.get('chrome_exhaust') else 'trim', [ex, yc + 0.2, zr - 1.2], [ex + 1.0, yc + 1.0, zr + 0.3])
    # 실내
    sy = S['seat_y']   # 방석 윗면 (플레이어가 앉는 높이)
    m.add('interior', [x0 + 1.0, sy - 1.6, ws0 + 1], [x1 - 1.0, sy - 1.1, S.get('interior_z1', roof_r)])          # 바닥
    m.add('interior', [x0 + 1.0, yb - 1.6, ws0 + 0.6], [x1 - 1.0, yb + 0.3, ws0 + 2.6])                          # 대시보드
    m.add('trim', [x0 + 2.6, yb - 0.4, ws0 + 2.6], [x0 + 5.6, yb + 0.6, ws0 + 2.9])                             # 운전대
    for z in S['seats_z']:
        for (sx0, sx1) in ((x0 + 2.2, 7.2), (8.8, x1 - 2.2)):
            m.add('seat', [sx0, sy - 1.1, z], [sx1, sy, z + 2.6])
            m.add('seat', [sx0, sy - 1.1, z + 2.2], [sx1, sy + 3.6, z + 2.8])
    # 옆 유리 + 기둥
    h = yr - yb
    ang = S.get('ws_angle', 45)
    run = h * math.tan(math.radians(ang))
    pp = S.get('pillar_part', 'paint')
    for xs, xe in ((x0 + 0.6, x0 + 0.95), (x1 - 0.95, x1 - 0.6)):
        m.add('glass', [xs, yb, roof_f], [xe, yr - 0.4, roof_r])
        for i in range(3):
            ya0 = yb + h * i / 3
            m.add('glass', [xs, ya0, ws0 + run * (i + 1) / 3], [xe, ya0 + h / 3, roof_f])
        for pz in S['pillars']:
            m.add(pp, [xs - 0.05, yb, pz[0]], [xe + 0.05, yr - 0.3, pz[1]])
        if S.get('chrome_window'):
            m.add('chrome', [xs - 0.1, yr - 0.65, roof_f], [xe + 0.1, yr - 0.35, roof_r])
            m.add('chrome', [xs - 0.1, yb - 0.1, roof_f - 2], [xe + 0.1, yb + 0.15, roof_r])
    # 지붕
    m.add(S.get('roof_part', 'paint'), [x0 + 0.5, yr - 0.4, roof_f - 0.2], [x1 - 0.5, yr, roof_r + 0.4])
    if S.get('sunroof'):
        m.add('roof_glass', [x0 + 3, yr - 0.05, roof_f + 1.0], [x1 - 3, yr + 0.05, roof_r - 1.2], faces=['up'])
    if S.get('roof_rails'):
        for rx in (x0 + 1.0, x1 - 1.8):
            m.add('black', [rx, yr, roof_f + 0.8], [rx + 0.8, yr + 0.9, roof_r - 0.3])
            for rz in (roof_f + 0.5, roof_r - 1.3):
                m.add('black', [rx, yr, rz], [rx + 0.8, yr + 1.2, rz + 1.0])
    if S.get('antenna'):
        m.add('trim', [7.7, yr, roof_r - 1.4], [8.3, yr + 0.7, roof_r - 0.2])
    # 앞유리 · A기둥
    L = h / math.cos(math.radians(ang)) - 0.15
    if ang == 45:
        rr = rot('x', -45, [8, yb, ws0])
        m.add('glass', [x0 + 0.9, yb, ws0], [x1 - 0.9, yb + 0.3, ws0 + L], rot=rr)
        m.add(pp, [x0 + 0.4, yb, ws0 - 0.1], [x0 + 1.0, yb + 0.35, ws0 + L], rot=rr)
        m.add(pp, [x1 - 1.0, yb, ws0 - 0.1], [x1 - 0.4, yb + 0.35, ws0 + L], rot=rr)
    else:
        rr = rot('x', 22.5, [8, yb, ws0])
        m.add('glass', [x0 + 0.9, yb, ws0], [x1 - 0.9, yb + L, ws0 + 0.3], rot=rr)
        m.add(pp, [x0 + 0.4, yb, ws0 - 0.1], [x0 + 1.0, yb + L, ws0 + 0.35], rot=rr)
        m.add(pp, [x1 - 1.0, yb, ws0 - 0.1], [x1 - 0.4, yb + L, ws0 + 0.35], rot=rr)
    m.add('trim', [x0 + 3, yb + 0.3, ws0 + 0.9], [7.6, yb + 0.5, ws0 + 1.1])
    m.add('trim', [8.6, yb + 0.3, ws0 + 0.9], [x1 - 3.2, yb + 0.5, ws0 + 1.1])
    # 뒤 유리
    rw = S['rear_window']
    if rw == 'hatch':
        y0h, zb = rtop, rear_z0 + 0.1
        Lh = (yr - 0.4 - y0h) / math.cos(math.radians(22.5))
        rr = rot('x', -22.5, [8, y0h, zb])
        m.add('glass', [x0 + 1.0, y0h, zb - 0.3], [x1 - 1.0, y0h + Lh, zb], rot=rr)
        m.add(pp, [x0 + 0.5, y0h, zb - 0.35], [x0 + 1.05, y0h + Lh, zb + 0.05], rot=rr)
        m.add(pp, [x1 - 1.05, y0h, zb - 0.35], [x1 - 0.5, y0h + Lh, zb + 0.05], rot=rr)
    elif rw == 'fastback':
        Lr = h / math.cos(math.radians(45)) - 0.15
        z_end = roof_r + h   # 유리 아래 끝 = 트렁크 시작
        rr = rot('x', 45, [8, yb, z_end])
        m.add('glass', [x0 + 1.0, yb, z_end - Lr], [x1 - 1.0, yb + 0.3, z_end], rot=rr)
        m.add(pp, [x0 + 0.4, yb, z_end - Lr], [x0 + 1.1, yb + 0.35, z_end + 0.1], rot=rr)
        m.add(pp, [x1 - 1.1, yb, z_end - Lr], [x1 - 0.4, yb + 0.35, z_end + 0.1], rot=rr)
        for xs, xe in ((x0 + 0.6, x0 + 0.95), (x1 - 0.95, x1 - 0.6)):
            for i in range(3):
                ya0 = yb + h * i / 3
                m.add('paint', [xs, ya0, roof_r], [xe, ya0 + h / 3, z_end - h * (i + 1) / 3 + 0.01])
    elif rw == 'upright':
        m.add('paint', [x0 + 0.5, yb, roof_r], [x1 - 0.5, yr - 0.4, roof_r + 0.4])
        m.add('glass', [x0 + 1.4, yb + 0.6, roof_r + 0.4], [x1 - 1.4, yr - 0.8, roof_r + 0.5], faces=['south'])
    if S.get('spoiler'):
        m.add('black' if S.get('spoiler_black', True) else 'paint', [x0 + 2, S['spoiler_y'], S['spoiler']], [x1 - 2, S['spoiler_y'] + 0.45, S['spoiler'] + 1.3])
    if style == 'sedan':   # 트렁크 덮개
        m.add('paint', [x0 + 0.1, yb - 0.6, roof_r + h - 0.2], [x1 - 0.1, S['deck_y'], rz_body + 0.01])
    if style == 'suv':     # 뒤 해치 (세운 문)
        m.add('paint', [x0 + 0.1, rtop, roof_r + 0.4], [x1 - 0.1, yr - 0.4, rz_body + 0.01])
        m.add('glass', [x0 + 1.4, rtop + 0.4, rz_body], [x1 - 1.4, yr - 0.9, rz_body + 0.12], faces=['south'])
    if style == 'pickup':
        bz0 = cab_r
        m.add('paint', [x0 + 0.5, yb, roof_r + 0.4], [x1 - 0.5, yr - 0.4, cab_r])
        wall_y = S['bed_y']
        for xs, xe in ((x0, x0 + 0.6), (x1 - 0.6, x1)):
            m.add('paint', [xs, yb - 0.6, bz0], [xe, wall_y, zr - 0.6])
            m.add('black', [xs - 0.05, wall_y, bz0], [xe + 0.05, wall_y + 0.3, zr - 0.6])
        m.add('paint', [x0 + 0.6, yb - 0.6, bz0], [x1 - 0.6, wall_y, bz0 + 0.5])
        m.add('paint', [x0 + 0.6, yb - 0.6, zr - 1.2], [x1 - 0.6, wall_y, zr - 0.6])
        m.add('bed', [x0 + 0.6, yb, bz0 + 0.5], [x1 - 0.6, yb + 0.2, zr - 1.2], faces=['up'])
        for xs in (x0 + 0.6, x1 - 1.0):   # 바퀴집 돌출 (짐칸 안)
            m.add('bed', [xs, yb + 0.2, S['wz'][1] - 3.2], [xs + 0.4, yb + 1.4, S['wz'][1] + 3.2])
        if S.get('roll_bar'):
            m.add('black', [x0 + 0.7, wall_y, bz0 + 0.6], [x0 + 1.4, yr + 0.2, bz0 + 1.3])
            m.add('black', [x1 - 1.4, wall_y, bz0 + 0.6], [x1 - 0.7, yr + 0.2, bz0 + 1.3])
            m.add('black', [x0 + 0.7, yr - 0.5, bz0 + 0.6], [x1 - 0.7, yr + 0.2, bz0 + 1.3])
            for lx in (x0 + 2.5, 6.2, 9.0, x1 - 3.5):
                m.add('fog', [lx, yr - 0.4, bz0 + 0.45], [lx + 1.0, yr + 0.1, bz0 + 0.6], faces=['north'])
    if S.get('spare_y'):
        sy = S['spare_y']
        for (hx, hy) in ((2.0, 1.1), (1.1, 2.0), (1.6, 1.6)):
            m.add('spare', [8 - hx, sy - hy, zr], [8 + hx, sy + hy, zr + 1.2])
    if S.get('step'):
        for xs, xe in ((x0 - 1.0, x0 + 0.2), (x1 - 0.2, x1 + 1.0)):
            m.add('black', [xs, yc - 0.1, wzf + A + 0.3], [xe, yc + 0.4, wzr - A - 0.3])
    my = yb + 0.5
    for xs, xe in ((x0 - 1.2, x0 + 0.6), (x1 - 0.6, x1 + 1.2)):
        m.add('mirror', [xs, my, ws0 + 1.4], [xe, my + 1.2, ws0 + 2.4])
    for e in S.get('extras', []):   # 스킨별 추가 부품 (part, from, to[, rot])
        m.add(e[0], e[1], e[2], rot(*e[3]) if len(e) > 3 else None)
    m.build(S['name'] + '_body', size=S.get('atlas', 1024), seed=S['seed'])
    wheel(S['name'] + '_wheel', R, TW, S['wheel'], seed=S['seed'] + 1)
    wx = x0 + TW / 2 + 0.35
    wheels = [(wx, R, wzf), (16 - wx, R, wzf), (wx, R, wzr), (16 - wx, R, wzr)]
    kits(S['name'], {'x0': x0, 'x1': x1, 'front_z': zf, 'bumper_y': by - 1.0, 'spikes': 6 if W > 17 else 5,
                     'hubs': [(x0 - 0.2, R, wzf, -1), (x1 + 0.2, R, wzf, 1), (x0 - 0.2, R, wzr, -1), (x1 + 0.2, R, wzr, 1)],
                     'panels': [(ws0 + 0.7, (roof_f + roof_r) / 2 - 0.2, yb - 2.4, yb + 2.4), ((roof_f + roof_r) / 2 + 0.4, roof_r - 0.2, yb - 2.4, yb + 2.4)],
                     'windshield': (ws0 + 0.3, yb + 0.6, yr - 1.5), 'bar_y0': yc + 0.2, 'bar_y1': S['face_y'][1] + 0.4}, zs=KIT_SHIFT)   # 렌더러가 KIT_SHIFT 만큼 앞으로 되돌림 (모델 -16 한계)
    sc = S.get('item_scale', 0.4)
    disp = {'gui': {'rotation': [30, 225, 0], 'translation': [0, S.get('item_y', 1.2), 0], 'scale': [sc] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [sc / 2] * 3},
            'fixed': {'rotation': [0, 90, 0], 'translation': [0, 1, 0], 'scale': [sc * 1.05] * 3},
            'thirdperson_righthand': {'rotation': [70, 45, 0], 'translation': [0, 1, 0], 'scale': [sc / 2] * 3},
            'thirdperson_lefthand': {'rotation': [70, 45, 0], 'translation': [0, 1, 0], 'scale': [sc / 2] * 3},
            'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [sc * 0.55] * 3},
            'firstperson_lefthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [sc * 0.55] * 3}}
    item_model(S['item'], S['name'] + '_body', S['name'] + '_wheel', wheels, disp)
    return wheels


# ───────── 전조등·후미등·그릴 무늬 ─────────
def round_lamp(cy):
    def f(X, Y, Z, P, P_D):
        cx = 2.7 if X < 8 else 13.3
        d = math.hypot(X - cx, (Y - cy) * 1.1)
        if d < 0.6:
            return jit((255, 252, 236), 0.01)
        if d < 1.15:
            return jit(LAMP, 0.02)
        if d < 1.45:
            return jit(CHROME, 0.02)
        if X < 1.2 or X > 14.8:
            return jit(AMBER, 0.02)
        return jit(P_D, 0.02)
    return f


def strip_lamp(X, Y, Z, P, P_D):   # 가는 LED 눈썹 + 프로젝터 (lamp_y 높이 기준은 상자 안)
    top = Y % 1000
    if f_strip['y1'] - 0.45 < Y:
        return jit((250, 252, 255), 0.01)
    if int(X * 2) % 3 == 0:
        return jit((210, 220, 236), 0.02)
    if X < 0.4 or X > 15.6 or X < -0.5:
        return jit(AMBER, 0.02)
    return jit((58, 62, 70), 0.03)


f_strip = {'y1': 0}


def lamp_led(y1):
    def f(X, Y, Z, P, P_D):
        if Y > y1 - 0.45:
            return jit((250, 252, 255), 0.01)          # LED 눈썹
        u = (X + 2.5) % 10.5   # 바깥쪽에서 안쪽으로
        for cx in (2.3, 4.3):  # 프로젝터 두 개
            if abs((X if X < 8 else 16 - X) + 2.5 - cx) < 0.55 and abs(Y - (y1 - 1.0)) < 0.4:
                return jit((236, 242, 252), 0.01)
        if (X < 8 and X < -1.8) or (X > 8 and X > 17.8):
            return jit(AMBER, 0.02)
        return jit((44, 48, 58), 0.03)
    return f


def square_lamp(y0, y1):
    def f(X, Y, Z, P, P_D):
        if Y < y0 + 0.5:
            return jit(AMBER, 0.02)
        if abs((X % 8) - 4) < 0.25:
            return jit((60, 62, 68), 0.02)
        return jit((250, 248, 232) if (int(X * 2) + int(Y * 2)) % 2 else (226, 226, 214), 0.02)
    return f


def tail_tall(top):
    def f(X, Y, Z):
        if Y > top - 0.8:
            return jit((228, 228, 228), 0.02)
        if top - 1.6 < Y <= top - 0.8:
            return jit(AMBER, 0.02)
        return jit(TAIL if int(Y * 3) % 2 else shade(TAIL, 1.2), 0.02)
    return f


def tail_sport(X, Y, Z):
    return jit((255, 64, 52) if int(X * 2) % 3 else (255, 190, 170), 0.02)


def tail_led(X, Y, Z):
    return jit((232, 40, 44) if int(Y * 4) % 2 else (150, 20, 26), 0.02)


def grille_small(X, Y, Z):
    return jit((26, 26, 28) if int(Y * 4) % 2 else (70, 72, 76), 0.02)


def grille_lux(X, Y, Z):
    return jit(CHROME if int(X * 2) % 2 == 0 else (20, 20, 22), 0.02)


def grille_suv(X, Y, Z):
    return jit((24, 24, 26) if int(Y * 1.4) % 2 == 0 else (150, 154, 160), 0.02)


def grille_truck(cy):
    def f(X, Y, Z):
        if abs(Y - cy) < 0.35:
            return jit(CHROME, 0.02)
        if int(X * 1.2) % 3 == 0 or int(Y * 1.2) % 3 == 0:
            return jit((80, 82, 88), 0.02)
        return jit((22, 22, 24), 0.02)
    return f


# ═════════════════════ 사양 ═════════════════════
SPECS = {
    # 저가형 세단 "타이쿤 미니": 짧은 해치백 경차 · 민트 · 검은 플라스틱 범퍼 · 동그란 전조등 · 철제 휠
    'mini': dict(name='mini', item='car_mini', seed=4368, style='hatch', paint=(118, 206, 186),
                 x0=0.0, x1=16.0, zf=-5.5, zr=21.0, R=2.9, TW=2.0, wz=(-0.6, 16.4), yc=1.4, yb=7.4, yr=12.6,
                 ws0=2.0, roof_f=7.2, roof_r=16.2, rear_z0=18.5, rear_window='hatch', seams=[2.6, 9.4, 15.2], handles=[7.0, 13.0],
                 pillars=[(9.25, 9.85), (16.0, 16.8)], seat_y=4.8, seats_z=[6.6, 12.4], face_y=(4.0, 6.6),
                 lamp=round_lamp(5.6), lamp_w=4.6, lamp_y=(4.3, 6.9), grille=grille_small, grille_x=3.0, grille_y=(4.2, 5.0),
                 bumper='black', bumper_y=4.0, plate_fy=2.1, plate_ry=5.6, tail=tail_tall(7.9), tail_y=(4.6, 7.9), tail_w=2.4,
                 emblem=5.4, emblem_r=7.3, spoiler=16.2, spoiler_y=12.15, antenna=True, arch_trim=0.35, crease=6.2,
                 wheel={'rim': (176, 180, 188), 'rim_d': (120, 124, 132), 'hub': (90, 94, 100), 'spokes': 0, 'lugs': 4, 'rim_r': 2.9 * 0.6},
                 item_scale=0.42, pv=17),
    # 고가형 세단 "타이쿤 프레스티지": 길고 낮은 세단 · 검정 + 크롬 · LED 눈썹 전조등 · 큰 크롬 그릴 · 선루프 · 듀얼 머플러 · 10스포크 크롬 휠
    'lux': dict(name='lux', item='car_lux', seed=4370, style='sedan', paint=(46, 52, 70), tint=(40, 46, 56), chrome_belt=True,
                x0=-2.5, x1=18.5, zf=-14.0, zr=29.5, R=3.5, TW=2.6, wz=(-5.6, 22.0), yc=1.6, yb=8.6, yr=13.6,
                ws0=1.0, roof_f=6.2, roof_r=15.0, rear_z0=20.0, rear_top=8.6, rear_window='fastback', deck_y=9.0,
                seams=[1.6, 10.9, 17.2], handles=[8.4, 14.6], chrome_handles=True, chrome_window=True,
                pillars=[(10.6, 11.2)], seat_y=5.4, seats_z=[5.6, 11.8], seat=(150, 108, 70), face_y=(4.2, 7.9),
                lamp=lamp_led(7.8), lamp_w=5.4, lamp_y=(6.4, 7.8), grille=grille_lux, grille_x=3.2, grille_y=(4.4, 7.7), grille_frame=True,
                bumper='paint', bumper_y=4.2, plate_fy=2.2, plate_ry=4.3, tail=tail_led, tail_y=(6.9, 8.1), tail_w=4.2, tail_bar=True,
                rear_chrome=6.2, emblem=8.25, emblem_r=7.6, trunk_seam=8.4, sunroof=True, antenna=True, hood_lines=True, fog=True,
                exhaust=[-0.5, 15.5], chrome_exhaust=True, crease=7.1,
                wheel={'rim': (222, 226, 232), 'rim_d': (60, 64, 72), 'hub': (40, 42, 48), 'spokes': 10, 'spoke_w': 0.09, 'lugs': 5, 'rim_r': 3.5 * 0.7},
                item_scale=0.34, pv=13),
    # SUV "타이쿤 X": 높은 차체 · 짙은 녹색 + 검은 몰딩 · 루프랙 · 뒤 스페어 타이어 · 하부 보호판 · 오프로드 타이어
    'suv': dict(name='suv', item='suv', seed=4372, style='suv', paint=(54, 94, 70),
                x0=-2.5, x1=18.5, zf=-11.5, zr=27.0, R=3.9, TW=2.8, wz=(-4.0, 20.2), yc=2.4, yb=10.4, yr=16.4,
                ws0=0.6, ws_angle=22.5, roof_f=3.2, roof_r=24.4, rear_z0=24.8, rear_top=10.6, rear_window='none',
                seams=[1.2, 9.3, 16.4], handles=[6.8, 13.8], pillar_part='black',
                pillars=[(9.0, 9.7), (15.8, 16.5), (23.4, 24.4)], seat_y=7.2, seats_z=[5.2, 12.2, 18.6], face_y=(5.0, 9.6),
                lamp=square_lamp(8.0, 9.6), lamp_w=4.6, lamp_y=(8.0, 9.6), grille=grille_suv, grille_x=4.0, grille_y=(5.6, 9.2), grille_frame=True,
                bumper='black', bumper_y=5.0, plate_fy=3.0, plate_ry=6.2, tail=tail_tall(13.6), tail_y=(9.0, 13.6), tail_w=1.6,
                emblem=9.8, cladding=True, arch_trim=0.5, roof_rails=True, spare_y=11.6, skid=True, fog=True, step=True, crease=9.0,
                wheel={'rim': (58, 60, 66), 'rim_d': (24, 24, 26), 'hub': (150, 154, 160), 'spokes': 6, 'spoke_w': 0.13, 'lugs': 6, 'rim_r': 3.9 * 0.56,
                       'tread': 'mud', 'letters': True},
                item_scale=0.34, pv=13),
    # 픽업 "타이쿤 P": 빨간 더블캡 · 크롬 범퍼·큰 그릴 · 짐칸 · 롤바+라이트바 · 옆 발판
    'pickup': dict(name='pickup', item='pickup', seed=4374, style='pickup', paint=(176, 34, 38),
                   x0=-2.5, x1=18.5, zf=-13.5, zr=30.0, R=3.9, TW=2.8, wz=(-5.6, 23.2), yc=2.4, yb=10.4, yr=16.6,
                   ws0=-1.2, ws_angle=22.5, roof_f=1.5, roof_r=12.4, cab_r=13.0, rear_z0=13.0, bed_y=13.0, rear_window='upright',
                   seams=[-0.6, 7.1, 12.6], handles=[4.8, 10.6], pillar_part='black', interior_z1=12.4,
                   pillars=[(6.8, 7.4)], seat_y=7.2, seats_z=[2.8, 8.4], face_y=(5.0, 9.8),
                   lamp=square_lamp(7.8, 9.8), lamp_w=4.2, lamp_y=(7.8, 9.8), grille=grille_truck(7.8), grille_x=4.6, grille_y=(5.4, 9.8), grille_frame=True,
                   bumper='chrome', bumper_y=5.0, plate_fy=3.0, plate_ry=3.0, tail=tail_tall(12.4), tail_y=(7.4, 12.4), tail_w=1.4,
                   emblem=10.2, roll_bar=True, fog=True, step=True, crease=8.8, arch_trim=0.4,
                   wheel={'rim': (196, 198, 204), 'rim_d': (84, 86, 92), 'hub': (60, 62, 68), 'spokes': 6, 'spoke_w': 0.12, 'lugs': 6, 'rim_r': 3.9 * 0.6,
                          'tread': 'mud'},
                   item_scale=0.32, pv=12),
}

# ═════════════ v0.43.71 세단 모양 스킨 (성능은 차종 그대로, 스포츠카만 예외) ═════════════
SPECS.update({
    # 미니 → 크로스오버: 높아진 차체 · 검은 몰딩 · 루프레일 · 가는 LED 전조등 · 큰 그릴
    'mini_cross': dict(SPECS['mini'], name='mini_cross', item='skin_kit_mini_cross', seed=4380, style='suv', paint=(58, 82, 112),
                       x0=-0.6, x1=16.6, zf=-6.8, zr=22.2, R=3.2, TW=2.2, yc=1.9, yb=8.8, yr=13.8,
                       ws0=1.0, ws_angle=45, roof_f=6.0, roof_r=18.4, rear_z0=19.2, rear_top=9.2, rear_window='hatch',
                       seams=[1.8, 9.2, 15.6], handles=[6.6, 13.2], pillar_part='black', pillars=[(9.0, 9.6), (15.6, 16.2)],
                       seat_y=5.8, face_y=(4.6, 8.4), lamp=lamp_led(8.4), lamp_w=4.6, lamp_y=(7.4, 8.4),
                       grille=grille_suv, grille_x=3.4, grille_y=(4.8, 7.2), grille_frame=True, bumper='black', bumper_y=4.4,
                       plate_fy=2.6, plate_ry=5.8, tail=tail_led, tail_y=(8.6, 9.6), tail_w=3.2, tail_bar=True, emblem=8.0, emblem_r=8.2,
                       cladding=True, arch_trim=0.45, roof_rails=True, spoiler=18.4, spoiler_y=13.75, skid=True, crease=7.6, antenna=False,
                       wheel={'rim': (70, 72, 78), 'rim_d': (30, 30, 34), 'hub': (170, 174, 180), 'spokes': 5, 'spoke_w': 0.16, 'lugs': 5, 'rim_r': 3.2 * 0.62},
                       item_scale=0.4, pv=16),
    # 세단 S → 왜건: 지붕이 뒤까지 길게 · 세운 뒷유리 · 루프레일 · 은색
    'car_wagon': dict(SPECS['lux'], name='car_wagon', item='skin_kit_car_wagon', seed=4382, style='suv', paint=(150, 156, 164),
                      chrome_belt=False, x0=-1.2, x1=17.2, zf=-11.5, zr=27.0, R=3.5, TW=2.4, wz=(-3.75, 19.75), yc=1.6, yb=8.4, yr=13.4,
                      ws0=1.4, roof_f=6.6, roof_r=24.6, rear_z0=25.0, rear_top=8.8, rear_window='none', seams=[2.0, 10.2, 17.4],
                      handles=[7.6, 14.8], chrome_handles=False, chrome_window=True, pillars=[(10.0, 10.6), (17.2, 17.8), (23.6, 24.6)],
                      seat_y=5.4, seats_z=[5.8, 12.6], seat=(60, 62, 70), lamp=square_lamp(6.6, 7.8), lamp_w=4.8, lamp_y=(6.6, 7.8),
                      grille=grille_small, grille_x=3.6, grille_y=(4.6, 6.4), grille_frame=False, bumper='paint', tail=tail_tall(12.8),
                      tail_y=(8.0, 12.8), tail_w=1.6, tail_bar=False, rear_chrome=6.0, roof_rails=True, sunroof=False, hood_lines=False,
                      fog=False, exhaust=[0.4], chrome_exhaust=False, crease=6.8, trunk_seam=8.4,
                      wheel={'rim': (190, 194, 200), 'rim_d': (96, 100, 108), 'hub': (70, 72, 78), 'spokes': 6, 'spoke_w': 0.12, 'lugs': 5, 'rim_r': 3.5 * 0.62},
                      item_scale=0.36, pv=14),
    # 프레스티지 → 스포츠카: 낮고 넓게 · 긴 보닛 · 패스트백 · 리어 윙 · 빨강 (속도↑ 체력↓)
    'lux_sport': dict(SPECS['lux'], name='lux_sport', item='skin_kit_lux_sport', seed=4384, paint=(196, 28, 30), tint=(30, 30, 34),
                      chrome_belt=False, x0=-3.0, x1=19.0, zf=-14.5, zr=26.4, R=3.3, TW=3.0, wz=(-5.6, 20.2), yc=1.2, yb=7.6, yr=11.0,
                      ws0=3.4, roof_f=7.2, roof_r=14.6, rear_z0=17.4, rear_top=8.2, rear_window='fastback', deck_y=8.2,
                      seams=[4.0, 13.4], handles=[11.0], chrome_handles=False, chrome_window=False, pillars=[], seat_y=5.0,
                      seats_z=[7.6, 11.4], seat=(30, 30, 34), face_y=(3.0, 6.6), lamp=lamp_led(6.3), lamp_w=4.4, lamp_y=(5.6, 6.3),
                      grille=grille_small, grille_x=4.6, grille_y=(2.0, 4.0), grille_frame=False, bumper='black', bumper_y=2.6,
                      plate_fy=1.4, plate_ry=3.0, tail=tail_sport, tail_y=(6.6, 7.6), tail_w=5.0, tail_bar=True, rear_chrome=5.4,
                      spoiler=None, roof_part='black', stripe=(1.1, 0.38, (236, 236, 232)),
                      extras=[('black', [-2.4, 0.6, -14.3], [18.4, 1.2, -12.4]),                                   # 앞 립
                              ('black', [-3.25, 1.0, -1.4], [-2.9, 1.9, 16.0]), ('black', [18.9, 1.0, -1.4], [19.25, 1.9, 16.0]),   # 사이드 스커트
                              ('black', [0.0, 0.6, 24.2], [16.0, 1.6, 25.9]),                                     # 디퓨저
                              ('black', [-2.9, 6.2, 25.6], [18.9, 8.0, 25.85]),                                 # 후미등 바탕
                              ('black', [2.4, 8.2, 23.4], [3.0, 10.2, 24.2]), ('black', [13.0, 8.2, 23.4], [13.6, 10.2, 24.2]),   # 윙 기둥
                              ('black', [-2.2, 10.2, 22.6], [18.2, 10.6, 25.0]),                                  # 리어 윙
                              ('black', [-2.4, 9.4, 22.6], [-2.1, 10.9, 25.0]), ('black', [18.1, 9.4, 22.6], [18.4, 10.9, 25.0]),
                              ('black', [6.4, 7.6, -6.4], [9.6, 8.0, -3.2]),                                      # 보닛 흡기구
                              ('black', [-3.05, 3.0, 13.6], [-2.8, 5.2, 16.2]), ('black', [18.8, 3.0, 13.6], [19.05, 5.2, 16.2])],   # 옆 흡기구 sunroof=False, antenna=False, hood_lines=False, fog=False,
                      exhaust=[3.0, 5.0, 11.0, 13.0], chrome_exhaust=True, crease=6.0, trunk_seam=7.8, emblem=5.0, emblem_r=7.0,
                      wheel={'rim': (40, 40, 44), 'rim_d': (16, 16, 18), 'hub': (200, 40, 40), 'spokes': 10, 'spoke_w': 0.08, 'lugs': 5, 'rim_r': 3.3 * 0.74},
                      item_scale=0.34, pv=13),
})


if __name__ == '__main__':
    import carpreview
    for w in (sys.argv[1:] or list(SPECS)):
        wh = make(SPECS[w])
        carpreview.preview(w + '_body', w + '_wheel', wh, '/tmp/' + w + '.png', scale=SPECS[w].get('pv', 16))
        print(w, wh)
