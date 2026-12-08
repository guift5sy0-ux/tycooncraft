# v0.43.50 총 도색 스프레이 캔 (도색 6종 + 제거제): 원통형 캔(8각 단면 근사) + 색 띠 라벨 + 어깨 + 노즐 + 캡
import sys, os, random, math
sys.path.insert(0, os.path.dirname(__file__))
from voxlib import build, plain, shade

SKINS = {'desert': [(190, 164, 116), (146, 118, 80), (214, 194, 148)], 'woodland': [(88, 102, 62), (58, 46, 34), (124, 128, 82)],
         'arctic': [(214, 220, 226), (160, 170, 180), (118, 126, 138)], 'crimson': [(156, 26, 32), (110, 16, 22), (190, 50, 56)],
         'gold': [(222, 172, 58), (180, 130, 30), (250, 214, 120)], 'carbon': [(46, 47, 52), (24, 25, 28), (70, 72, 78)],
         'remover': [(230, 230, 226), (60, 120, 200), (200, 200, 196)]}


def disp():
    tp = {'rotation': [0, 0, 0], 'translation': [0, 2.5, 0.5], 'scale': [0.5] * 3}
    fp = {'rotation': [0, -15, 8], 'translation': [1, 2.5, 0], 'scale': [0.6] * 3}
    return {'gui': {'rotation': [25, -135, 0], 'translation': [0, 0, 0], 'scale': [1.05] * 3},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1.1] * 3},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5] * 3},
            'head': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.6] * 3},
            'thirdperson_righthand': tp, 'thirdperson_lefthand': tp, 'firstperson_righthand': fp, 'firstperson_lefthand': fp}


def label(cols, skin):
    base, dark, light = cols

    def p(x, y, w, h):
        f = 1 + random.uniform(-0.04, 0.04)
        if y < 1 or y >= h - 1:
            return shade((200, 200, 204), f)          # 금속 테두리
        if skin == 'remover':
            if h * 0.35 < y < h * 0.65:
                return shade((60, 120, 200), f)
            return shade((235, 235, 230), f)
        # 위장 무늬 견본 (작은 얼룩)
        r = random.Random(x * 31 + y * 17 + hash(skin) % 97)
        k = (math.sin(x * 1.3 + y * 0.7) + math.sin(x * 0.5 - y * 1.7)) * 0.5
        c = light if k > 0.45 else dark if k < -0.35 else base
        if skin in ('crimson', 'gold'):
            c = light if (x + y) % 7 == 0 else base
        if skin == 'carbon':
            c = base if ((x // 1) + (y // 1)) % 4 < 2 else dark
        return shade(c, f * (1.12 if x % 6 == 1 else 1))
    return p


def boxes(skin):
    cols = SKINS[skin]
    B = []
    add = lambda n, f, t, c: B.append({'n': n, 'f': f, 't': t, 'c': c})
    metal = plain((196, 198, 204), 0.05, 0.85)
    # 캔 몸통: 가운데 넓은 상자 + 가로·세로로 좁힌 두 상자 = 8각 단면
    add('body', [5.5, 1, 6.5], [10.5, 11, 9.5], {'*': label(cols, skin), 'up': metal, 'down': metal})
    add('body2', [6.5, 1, 5.5], [9.5, 11, 10.5], {'*': label(cols, skin), 'up': metal, 'down': metal})
    add('base', [6.0, 0.4, 6.0], [10.0, 1.0, 10.0], plain((150, 152, 158)))
    add('shoulder', [6.2, 11, 6.2], [9.8, 12, 9.8], metal)
    add('neck', [7.0, 12, 7.0], [9.0, 12.6, 9.0], plain((170, 172, 178)))
    add('cap', [6.6, 12.6, 6.6], [9.4, 14.6, 9.4], plain(cols[0], 0.04, 0.75) if skin != 'remover' else plain((60, 120, 200), 0.04, 0.75))
    add('nozzle', [7.4, 14.6, 7.4], [8.6, 15.4, 8.6], plain((236, 236, 236)))
    add('tip', [7.6, 14.7, 6.8], [8.4, 15.2, 7.4], plain((40, 40, 40)))
    return B


for s in SKINS:
    build('spray_' + s, boxes(s), disp(), size=128, faces_px=4, seed=4350, texdir='item/spray', moddir='item')
