# 차 미리보기: 차체 + 바퀴 4개 합쳐서 4방향
import sys, os, json
sys.path.insert(0, os.path.dirname(__file__))
import mrender
from PIL import Image
V = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/tycooncraft/models/vehicle/')


def combo(body, wheel, wheels):
    b = json.load(open(V + body + '.json'))
    w = json.load(open(V + wheel + '.json'))
    m = {'textures': {'0': b['textures']['0'], '1': w['textures']['0']}, 'elements': list(b['elements'])}
    for (x, y, z) in wheels:
        for e in w['elements']:
            e = json.loads(json.dumps(e))
            e['from'] = [e['from'][0] - 8 + x, e['from'][1] - 8 + y, e['from'][2] - 8 + z]
            e['to'] = [e['to'][0] - 8 + x, e['to'][1] - 8 + y, e['to'][2] - 8 + z]
            for f in e['faces'].values(): f['texture'] = '#1'
            m['elements'].append(e)
    return m


def preview(body, wheel, wheels, out, scale=15, views=((205, 22), (150, 18), (270, 4), (25, 22))):
    m = combo(body, wheel, wheels)
    ims = [mrender.render(m, y, p, scale=scale, size=560, bg=(150, 168, 190, 255)) for y, p in views]
    big = Image.new('RGBA', (1120, 1120))
    for i, im in enumerate(ims):
        big.paste(im, ((i % 2) * 560, (i // 2) * 560))
    big.save(out)
