# v0.43.86 검문대 (금속 탐지 문) 3칸 너비 × 3칸 높이: 블록 모델 9칸 × (평소/경보) · 아이템 모델 · 블록 상태 · 텍스처
# 좌표: 북쪽을 볼 때 (지나가는 방향 = -z), col 0 = 서쪽 기둥, 1 = 가운데 통로, 2 = 동쪽 기둥 / row 0 = 바닥 칸
import os, json
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft')
TEX = os.path.join(ROOT, 'textures', 'block')
MOD = os.path.join(ROOT, 'models', 'block')


def px(img, x, y, c):
    img.putpixel((x, y), tuple(c) + (255,) if len(c) == 3 else tuple(c))


def tex_frame():          # 짙은 회색 금속 (기둥 다리 · 틀)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            v = 58 + ((x * 7 + y * 13) % 5) - (6 if y in (0, 15) else 0) + (5 if y == 1 else 0)
            px(im, x, y, (v, v + 1, v + 4))
    return im


def tex_panel():          # 밝은 회백색 패널 (판 이음선 · 나사)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            v = 206 + ((x * 3 + y * 5) % 4)
            if y in (0, 15) or x in (0, 15):
                v -= 34
            elif y == 1 or x == 1:
                v += 10
            if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
                v = 150
            px(im, x, y, (v - 6, v - 3, v))
    return im


def tex_inner(alarm):     # 기둥 안쪽 면: 패널 + 세로 탐지 띠 (작은 LED 줄)
    im = tex_panel()
    on = (255, 46, 36) if alarm else (60, 220, 110)
    off = (90, 14, 12) if alarm else (20, 64, 34)
    for y in range(16):
        for x in range(5, 11):
            px(im, x, y, (34, 36, 40))
        for x in range(6, 10):
            px(im, x, y, (24, 25, 28))
        if y % 3 != 2:
            for x in (7, 8):
                px(im, x, y, on if (alarm or y % 6 < 3) else off)
    return im


def tex_display(alarm):   # 머리 전광판: 검은 화면 + 신호 막대
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            px(im, x, y, (14, 16, 20) if 0 < x < 15 and 0 < y < 15 else (70, 72, 78))
    c = (255, 50, 40) if alarm else (70, 230, 120)
    for i, h in enumerate((3, 5, 8, 11, 8, 5, 3) if alarm else (2, 3, 4, 5, 4, 3, 2)):
        x = 2 + i * 2
        for y in range(13 - h, 13):
            px(im, x, y, c)
            px(im, x + 1, y, tuple(int(v * 0.7) for v in c))
    return im


def tex_led(alarm):       # 위 경광등
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            base = (255, 60, 40) if alarm else (80, 240, 130)
            k = max(0.45, 1.1 - d / 12)
            px(im, x, y, tuple(min(255, int(v * k)) for v in base))
    return im


def tex_mat():            # 바닥 고무 매트 (노란 경계)
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            if y < 2 or y > 13:
                c = (230, 190, 30) if ((x + y) // 2) % 2 else (24, 24, 26)
            else:
                c = (30, 30, 33) if (x + y) % 4 else (40, 40, 44)
            px(im, x, y, c)
    return im


def tex_grill():          # 머리 옆 스피커 망
    im = tex_panel()
    for y in range(4, 12):
        for x in range(3, 13):
            px(im, x, y, (40, 42, 46) if (x + y) % 2 else (90, 92, 98))
    return im


ALL = ['north', 'south', 'east', 'west', 'up', 'down']


def el(f, t, tex, faces=None, full=()):
    """full: 텍스처 전체를 붙일 텍스처 이름들 (전광판 · 경광등)"""
    fc = {}
    for d in ALL:
        tx = (faces or {}).get(d, tex)
        fc[d] = {'texture': tx}
        if tx in full:
            fc[d]['uv'] = [0, 0, 16, 16]
    return {'from': list(f), 'to': list(t), 'faces': fc}


def mirror(e):
    """col0 → col2 (x 를 16 - x, 동서 면 바꿈)"""
    f, t = e['from'], e['to']
    fc = dict(e['faces'])
    fc['east'], fc['west'] = e['faces']['west'], e['faces']['east']
    return {'from': [16 - t[0], f[1], f[2]], 'to': [16 - f[0], t[1], t[2]], 'faces': fc}


def cell(col, row):
    """북쪽을 볼 때 한 칸의 요소들"""
    E = []
    if col == 1:
        if row == 0:
            E.append(el((0, 0, 0), (16, 0.5, 16), '#mat'))
        if row == 2:
            E.append(el((0, 5, 1), (16, 16, 15), '#panel', {'down': '#frame'}))
            E.append(el((3, 7.5, 0.4), (13, 14.5, 1), '#frame', {'north': '#display'}, full=('#display',)))     # 앞 전광판
            E.append(el((3, 7.5, 15), (13, 14.5, 15.6), '#frame', {'south': '#display'}, full=('#display',)))   # 뒤 전광판
            E.append(el((6, 16, 6), (10, 18, 10), '#led', full=('#led',)))                                      # 경광등
            E.append(el((0, 4.5, 3), (16, 5, 13), '#led', {'north': '#frame', 'south': '#frame', 'east': '#frame', 'west': '#frame', 'up': '#frame'}, full=('#led',)))  # 통로 위 조명
        return E
    # col 0 (서쪽 기둥, 안쪽 = 동쪽 x=16)
    inner = {'east': '#inner'}
    if row == 0:
        E.append(el((5, 0, 0), (16, 1.5, 16), '#frame'))                                    # 받침 발
        E.append(el((9, 1.5, 2), (16, 16, 14), '#panel', inner))
        E.append(el((8.4, 3, 5), (9, 7, 11), '#frame'))                                     # 바깥쪽 덮개 판
    elif row == 1:
        E.append(el((9, 0, 2), (16, 16, 14), '#panel', inner))
    else:
        E.append(el((9, 0, 2), (16, 5, 14), '#panel', inner))
        E.append(el((9, 5, 1), (16, 16, 15), '#panel', {'north': '#grill', 'south': '#grill', 'down': '#frame'}))
    if col == 2:
        E = [mirror(e) for e in E]
    return E


def textures(alarm):
    s = '_alarm' if alarm else ''
    return {'particle': 'tycooncraft:block/checkpoint_panel', 'frame': 'tycooncraft:block/checkpoint_frame', 'panel': 'tycooncraft:block/checkpoint_panel',
            'inner': 'tycooncraft:block/checkpoint_inner' + s, 'display': 'tycooncraft:block/checkpoint_display' + s, 'led': 'tycooncraft:block/checkpoint_led' + s,
            'mat': 'tycooncraft:block/checkpoint_mat', 'grill': 'tycooncraft:block/checkpoint_grill'}


def main():
    for nm, im in (('frame', tex_frame()), ('panel', tex_panel()), ('inner', tex_inner(False)), ('inner_alarm', tex_inner(True)),
                   ('display', tex_display(False)), ('display_alarm', tex_display(True)), ('led', tex_led(False)), ('led_alarm', tex_led(True)),
                   ('mat', tex_mat()), ('grill', tex_grill())):
        im.save(os.path.join(TEX, 'checkpoint_' + nm + '.png'))
    for old in ('checkpoint_led_idle.png',):
        p = os.path.join(TEX, old)
        if os.path.exists(p):
            os.remove(p)
    for old in ('checkpoint_lower', 'checkpoint_lower_alarm', 'checkpoint_upper', 'checkpoint_upper_alarm'):
        p = os.path.join(MOD, old + '.json')
        if os.path.exists(p):
            os.remove(p)
    variants = {}
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    for col in range(3):
        for row in range(3):
            for alarm in (False, True):
                name = 'checkpoint_%d_%d%s' % (col, row, '_alarm' if alarm else '')
                E = cell(col, row)
                json.dump({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': textures(alarm), 'elements': E},
                          open(os.path.join(MOD, name + '.json'), 'w'), indent=1)
                for f, r in rot.items():
                    v = {'model': 'tycooncraft:block/' + name}
                    if r:
                        v['y'] = r
                    variants['alarm=%s,col=%d,facing=%s,row=%d' % (str(alarm).lower(), col, f, row)] = v
    json.dump({'variants': variants}, open(os.path.join(ROOT, 'blockstates', 'checkpoint.json'), 'w'), indent=1)
    # 아이템: 9칸 전체를 1/3 로 줄여서
    E = []
    for col in range(3):
        for row in range(3):
            for e in cell(col, row):
                f = [(e['from'][0] + col * 16) / 3, (e['from'][1] + row * 16) / 3, e['from'][2] / 3 + 16 / 3]
                t = [(e['to'][0] + col * 16) / 3, (e['to'][1] + row * 16) / 3, e['to'][2] / 3 + 16 / 3]
                E.append({'from': [round(v, 4) for v in f], 'to': [round(v, 4) for v in t], 'faces': e['faces']})
    disp = {'gui': {'rotation': [20, 200, 0], 'translation': [0, 0, 0], 'scale': [0.95, 0.95, 0.95]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
            'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
            'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
            'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]}}
    json.dump({'parent': 'minecraft:block/block', 'textures': textures(False), 'elements': E, 'display': disp},
              open(os.path.join(ROOT, 'models', 'item', 'checkpoint.json'), 'w'), indent=1)
    print('ok', len(variants), 'variants')


if __name__ == '__main__':
    main()
