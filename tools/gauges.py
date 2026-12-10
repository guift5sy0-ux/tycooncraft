# v0.43.76 계기판 문자판 텍스처: 속도계 (0~120 km/h) · 회전계 (0~8 x1000 rpm, 6.5부터 빨강) + 바늘용 흰 칸
import os, math
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tycooncraft', 'textures', 'vehicle', 'gauges.png')
SS = 4
D = 256
A0, SWEEP = 225.0, 270.0           # 시작각 (왼쪽 아래) → 시계 방향 270도
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'


def ang(t):
    a = math.radians(A0 - SWEEP * t)
    return math.cos(a), -math.sin(a)


def dial(labels, minor, red_from=None, unit=''):
    S = D * SS
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    g = ImageDraw.Draw(im)
    c = S / 2
    R = S * 0.48
    g.ellipse((c - R, c - R, c + R, c + R), fill=(10, 10, 12, 255))
    g.ellipse((c - R, c - R, c + R, c + R), outline=(150, 154, 162, 255), width=int(5 * SS))
    if red_from is not None:
        for k in range(200):
            t = red_from + (1 - red_from) * k / 199
            x, y = ang(t)
            g.ellipse((c + x * R * 0.86 - 6 * SS, c + y * R * 0.86 - 6 * SS, c + x * R * 0.86 + 6 * SS, c + y * R * 0.86 + 6 * SS), fill=(220, 30, 26, 255))
    n = len(labels) - 1
    for k in range(n * minor + 1):
        t = k / (n * minor)
        x, y = ang(t)
        major = k % minor == 0
        r0 = R * (0.78 if major else 0.84)
        col = (230, 40, 30, 255) if (red_from is not None and t >= red_from - 1e-6) else (236, 238, 240, 255)
        g.line((c + x * r0, c + y * r0, c + x * R * 0.93, c + y * R * 0.93), fill=col, width=int((4.5 if major else 2.2) * SS))
    f = ImageFont.truetype(FONT, int(26 * SS))
    for k, lab in enumerate(labels):
        t = k / n
        x, y = ang(t)
        r1 = R * 0.6
        w = g.textlength(lab, font=f)
        col = (230, 40, 30, 255) if (red_from is not None and t >= red_from - 1e-6) else (236, 238, 240, 255)
        g.text((c + x * r1 - w / 2, c + y * r1 - 15 * SS), lab, font=f, fill=col)
    fu = ImageFont.truetype(FONT, int(15 * SS))
    w = g.textlength(unit, font=fu)
    g.text((c - w / 2, c + R * 0.66 - 10 * SS), unit, font=fu, fill=(170, 174, 182, 255))
    return im.resize((D, D), Image.LANCZOS)


img = Image.new('RGBA', (512, 272), (0, 0, 0, 0))
img.paste(dial([str(v) for v in range(0, 121, 20)], 4, unit='km/h'), (0, 0))
img.paste(dial([str(v) for v in range(0, 9)], 2, red_from=6.5 / 8, unit='x1000 rpm'), (256, 0))
ImageDraw.Draw(img).rectangle((0, 258, 511, 271), fill=(255, 255, 255, 255))     # 바늘 · 화면 바탕용 흰 칸
img.save(OUT)
print('gauges', img.size)
