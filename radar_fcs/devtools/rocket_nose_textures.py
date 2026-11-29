#!/usr/bin/env python3
"""Текстуры носов ракет - «обшивка» (skin) 16x32 под геометрию носа CBC Enchanced Shells.

Модели наших носов берут геометрию носа ES по ссылке (parent cbc_enhanced_shells:block/nose_cone_base - ступенчатый
конус из 7 ступеней, модель грузится из установленного ES, к нам не копируется) и подставляют свою обшивку. Обшивка
рисуется здесь целиком своими пикселями, в стиле носов ES: сталь с поперечными полосами по ступеням.
Раскладка обшивки (строки пикселей; ступени - снизу вверх):
  0..1   вершина (7-я ступень)        1..3   6-я       3..6   5-я       6..9   4-я (кромка и цветная полоса)
  9..13  3-я                          13..17 2-я       17..22 1-я (основание, заклёпки)
  24..25 верх ступеней (кольца) и дно
Тепловая головка - тёмный стеклянный купол с красно-янтарным свечением и оранжевая полоса; программируемый нос -
графитовый обтекатель, синяя полоса и голубые огни. Сталь, швы, заклёпки - в духе носов ES (свои пиксели).
Запуск: python3 devtools/rocket_nose_textures.py [--preview файл.png] (предпросмотр: вид сбоку наших носов и, если
ES есть в кэше Gradle, его носов рядом - для сравнения, только локально).
"""
import glob
import json
import os
import sys
import zipfile
from io import BytesIO
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'radar_fcs', 'textures', 'block')
W, H = 16, 32


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# оружейная сталь, синевато-серая (свои значения): блик, светлая, основная, тень, шов
HI, LIGHT, MID, SHADE, SEAM = (138, 144, 158), (120, 126, 140), (102, 108, 122), (80, 86, 100), (34, 36, 44)


def grain(x, y):
    """Лёгкая зернистость металла (детерминированная), -1..1."""
    return (((x * 73 + y * 151 + x * y * 7) % 17) - 8) / 8


def px(img, x, y, c):
    img.putpixel((x, y), tuple(c) + (255,))


def steel_rows(img, y0, y1, top, bottom, amount=0.09):
    for y in range(y0, y1):
        base = lerp(top, bottom, (y - y0) / max(1, y1 - y0 - 1))
        for x in range(W):
            g = grain(x, y) * amount
            px(img, x, y, lerp(base, (255, 255, 255), g) if g > 0 else lerp(base, (0, 0, 0), -g))


def line(img, y, col):
    for x in range(W):
        px(img, x, y, col)


def body(img, band, band_lo):
    """Общее: кромка под вершиной, тонкая цветная полоса, сталь ступеней с тёмными швами, ряд заклёпок у основания,
    кольца (верх ступеней)."""
    line(img, 6, lerp(HI, (255, 255, 255), 0.2))     # светлая кромка под вершиной
    line(img, 7, band)                               # цветная полоса - 2 строки
    line(img, 8, band_lo)
    steel_rows(img, 9, 13, HI, LIGHT)                # 3-я ступень
    line(img, 13, SEAM)                              # шов
    steel_rows(img, 14, 18, LIGHT, MID)              # 2-я ступень
    line(img, 18, SEAM)                              # шов
    steel_rows(img, 19, 23, MID, SHADE)              # основание
    for x in range(1, W, 3):                         # заклёпки
        px(img, x, 20, lerp(SHADE, SEAM, 0.75))
        px(img, x, 19, lerp(MID, HI, 0.4))
    steel_rows(img, 24, 26, LIGHT, MID, 0.03)        # верх ступеней (кольца) и дно


def heat_seeker():
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    body(img, (226, 118, 34), (168, 76, 22))
    # купол головки (вершина, 6-я и 5-я ступени): тёмное стекло с красно-янтарным свечением снизу и бликом сверху
    for y in range(0, 6):
        for x in range(W):
            c = lerp((40, 20, 24), (118, 36, 22), y / 5)
            c = lerp(c, (180, 70, 30), max(0.0, 0.35 - abs(x - 7.5) / 20) * (y / 5))
            px(img, x, y, c)
    px(img, 6, 3, (196, 132, 108))                    # блик на стекле
    px(img, 7, 2, (120, 70, 66))
    return img


def network_nose():
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    body(img, (58, 128, 214), (34, 82, 160))
    # обтекатель (вершина, 6-я и 5-я ступени): графит, светлее к кромке, голубой датчик на вершине
    for y in range(0, 6):
        for x in range(W):
            g = grain(x, y) * 0.04
            c = lerp((34, 37, 46), (62, 67, 80), y / 5)
            px(img, x, y, lerp(c, (255, 255, 255), g) if g > 0 else lerp(c, (0, 0, 0), -g))
    for x in (7, 8):
        px(img, x, 0, (110, 214, 245))
    for x in (2, 7, 12):                              # огни на 2-й ступени
        px(img, x, 15, (92, 210, 250))
        px(img, x, 16, (40, 108, 150))
    return img


# ------------------------------------------------------------------ предпросмотр

def es_jar():
    found = sorted(glob.glob(os.path.expanduser(
        '~/.gradle/caches/modules-2/files-2.1/maven.modrinth/cbc-enchanced-shells-create-big-cannons/*/*/*.jar')))
    return found[-1] if found else None


def side_view(model, skin, scale=12):
    """Вид сбоку (грань north) модели из ступеней: каждая ступень - её прямоугольник обшивки."""
    els = model['elements']
    top = max(e['to'][1] for e in els)
    im = Image.new('RGBA', (int(16 * scale), int(top * scale) + 4), (0, 0, 0, 0))
    for e in els:
        f = e['faces']['north']
        u0, v0, u1, v1 = f['uv']
        sx0, sy0 = u0 * skin.width / 16, v0 * skin.height / 16
        sx1, sy1 = u1 * skin.width / 16, v1 * skin.height / 16
        w = int(round((e['to'][0] - e['from'][0]) * scale))
        h = int(round((e['to'][1] - e['from'][1]) * scale))
        part = skin.transform((max(1, w), max(1, h)), Image.EXTENT, (sx0, sy0, sx1, sy1), Image.NEAREST)
        x = int(round(e['from'][0] * scale))
        y = int(round((top - e['to'][1]) * scale)) + 2
        im.alpha_composite(part, (x, y))
    return im


def preview(path):
    jar = es_jar()
    if jar is None:
        print('ES jar not found in the Gradle cache - no preview')
        return
    z = zipfile.ZipFile(jar)
    base = 'assets/cbc_enhanced_shells/'
    model = json.loads(z.read(base + 'models/block/nose_cone_base.json'))
    skins = [Image.open(BytesIO(z.read(base + 'textures/block/' + n + '.png'))).convert('RGBA')
             for n in ('nose_cone_steel', 'guided_nose_cone')]
    skins += [heat_seeker(), network_nose()]
    views = [side_view(model, s) for s in skins]
    sheet = Image.new('RGBA', (sum(v.width for v in views) + 20 * (len(views) + 1), max(v.height for v in views) + 40),
                      (60, 66, 76, 255))
    x = 20
    for v in views:
        sheet.alpha_composite(v, (x, 20))
        x += v.width + 20
    sheet.save(path)
    print(path)


def main():
    for name, img in (('heat_seeker_nose', heat_seeker()), ('network_nose', network_nose())):
        p = os.path.join(OUT, name + '.png')
        img.save(p, optimize=True)
        print(p)
    if '--preview' in sys.argv:
        preview(sys.argv[sys.argv.index('--preview') + 1])


if __name__ == '__main__':
    main()
