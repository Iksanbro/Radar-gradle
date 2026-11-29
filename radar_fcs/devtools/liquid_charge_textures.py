#!/usr/bin/env python3
"""Текстуры жидкостного ракетного заряда (16x16): бок с окошком-уровнемером (5 уровней топлива) и торец.

Заряд - ракетный (аналог фюзеляжа ракеты CBC Enchanced Shells): та же модель порохового заряда CBC по ссылке (parent
createbigcannons:block/powder_charge: столбик 10x16x10, бок - текстура "0" (u 3..13), торцы - "1" (u 3..13, v 3..13)),
текстуры свои, рисуются здесь своими пикселями в духе фюзеляжа ES: стальной цилиндр (блик по центру, тень к краям),
тёмные пояса с заклёпками сверху и снизу, посередине - жёлтая полоса топлива, которую разрывает стеклянное окошко
с топливом (янтарное, снизу вверх); на торце - тёмное кольцо, стальной диск и заливная крышка на болтах.
Выход: textures/block/liquid_rocket_charge_<0..4>.png, liquid_rocket_charge_top.png.
Запуск: python3 devtools/liquid_charge_textures.py [--preview файл.png] (предпросмотр - рядом с фюзеляжем ES и
пороховым зарядом CBC из кэша Gradle, только локально).
"""
import glob
import os
import sys
import zipfile
from io import BytesIO
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'radar_fcs', 'textures', 'block')


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


# оружейная сталь (свои значения, в тон стальным носам и фюзеляжу ES): блик, светлая, основная, тень, край, пояс, шов
HI, LIGHT, BASE, SHADE, EDGE, BAND, SEAM = (150, 156, 166), (124, 130, 140), (104, 110, 120), (82, 87, 97), (58, 62, 70), (40, 43, 50), (26, 28, 33)
GLASS, GLASS_HI = (50, 54, 62), (84, 90, 100)
FUEL_HI, FUEL, FUEL_LO = (255, 200, 96), (232, 146, 40), (172, 92, 24)
STRIPE, STRIPE_LO = (236, 196, 52), (186, 146, 30)


def grain(x, y):
    return (((x * 37 + y * 101 + x * y * 13) % 19) - 9) / 9


def px(img, x, y, c):
    img.putpixel((x, y), tuple(c) + (255,))


def cylinder(x):
    """Тон стального цилиндра по столбцу (видны столбцы 3..12): блик в середине, тень к краям."""
    d = abs(x - 7.5) / 4.5
    if d < 0.35:
        return lerp(HI, LIGHT, d / 0.35)
    if d < 0.75:
        return lerp(LIGHT, BASE, (d - 0.35) / 0.4)
    return lerp(BASE, EDGE, (d - 0.75) / 0.35)


def body(img):
    """Стальной цилиндр, тёмные пояса с заклёпками сверху и снизу, светлые кромки торцов, жёлтая полоса топлива."""
    for y in range(16):
        for x in range(16):
            c = cylinder(x)
            g = grain(x, y) * 0.05
            px(img, x, y, lerp(c, (255, 255, 255), g) if g > 0 else lerp(c, (0, 0, 0), -g))
    for y in (1, 2, 13, 14):                                         # тёмные пояса
        for x in range(16):
            px(img, x, y, lerp(BAND, cylinder(x), 0.18))
    for x in range(16):                                              # кромки торцов
        px(img, x, 0, lerp(cylinder(x), SEAM, 0.35))
        px(img, x, 15, lerp(cylinder(x), SEAM, 0.45))
    for x in range(4, 13, 3):                                        # заклёпки под и над поясами
        for y in (3, 12):
            px(img, x, y, lerp(cylinder(x), (210, 214, 220), 0.45))
            px(img, x, y + (1 if y == 3 else -1), lerp(cylinder(x), SEAM, 0.35))
    for x in range(16):                                              # полоса топлива
        px(img, x, 7, lerp(STRIPE, cylinder(x), 0.15))
        px(img, x, 8, lerp(STRIPE_LO, cylinder(x), 0.2))


def gauge(img, level):
    """Окошко-уровнемер (x 7..8, y 5..10) в тёмной рамке: топливо снизу вверх - level из 4."""
    x0, x1, y0, y1 = 7, 8, 5, 10
    for y in range(y0 - 1, y1 + 2):                                  # рамка окошка
        for x in (x0 - 1, x1 + 1):
            px(img, x, y, BAND)
    for x in range(x0 - 1, x1 + 2):
        px(img, x, y0 - 1, BAND)
        px(img, x, y1 + 1, BAND)
    rows = y1 - y0 + 1                                               # 6 строк
    filled = round(rows * level / 4)
    for y in range(y0, y1 + 1):
        from_bottom = y1 - y
        for x in range(x0, x1 + 1):
            if from_bottom < filled:
                c = FUEL_HI if from_bottom == filled - 1 else lerp(FUEL_LO, FUEL, from_bottom / max(1, filled - 1))
            else:
                c = GLASS_HI if x == x0 else GLASS
            px(img, x, y, c)


def side(level):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    body(img)
    gauge(img, level)
    return img


def top():
    """Торец: тёмное кольцо по краю, светлый стальной диск, по центру - заливная крышка на четырёх болтах."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            r = max(abs(x - 7.5), abs(y - 7.5))                      # видна часть 3..12 (r до 4.5)
            c = lerp(HI, LIGHT, (r - 0.5) / 3.0)
            g = grain(x, y) * 0.05
            c = lerp(c, (255, 255, 255), g) if g > 0 else lerp(c, (0, 0, 0), -g)
            if r >= 4.0:
                c = lerp(BAND, SEAM, 0.3)                            # тёмное кольцо
            elif r >= 3.0:
                c = lerp(c, BASE, 0.6)                               # фаска у кольца
            px(img, x, y, c)
    for y in (7, 8):                                                 # крышка горловины
        for x in (7, 8):
            px(img, x, y, (58, 62, 70) if (x, y) != (7, 7) else (92, 96, 106))
    for (x, y) in ((6, 6), (9, 6), (6, 9), (9, 9)):                  # болты крышки
        px(img, x, y, lerp(BASE, SEAM, 0.45))
    return img


# ------------------------------------------------------------------ предпросмотр

def cbc_jar():
    found = sorted(glob.glob(os.path.expanduser(
        '~/.gradle/caches/modules-2/files-2.1/maven.modrinth/create-big-cannons/*/*/create-big-cannons-*.jar')))
    return found[-1] if found else None


def column_iso(side_tex, top_tex, scale=10):
    """Столбик 10x16x10 (как в модели заряда) в изометрии: верх, южная и восточная грани с затенением граней игры."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import rocket_nose_textures as r
    size = 40 * scale
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    c30, s30, cx, cy = 0.8660254, 0.5, size / 2, size * 0.7

    def scr(x, y, z):
        return (cx + (x - z) * c30 * scale, cy + ((x + z) * s30 - y) * scale - 8 * scale)

    x0, y0, z0, x1, y1, z1 = 3, 0, 3, 13, 16, 13
    o = scr(x0, y1, z1)
    r.warp(img, side_tex, (3, 0, 13, 16), o, r.sub(scr(x1, y1, z1), o), r.sub(scr(x0, y0, z1), o), 0.8)
    o = scr(x1, y1, z1)
    r.warp(img, side_tex, (3, 0, 13, 16), o, r.sub(scr(x1, y1, z0), o), r.sub(scr(x1, y0, z1), o), 0.6)
    o = scr(x0, y1, z0)
    r.warp(img, top_tex, (3, 3, 13, 13), o, r.sub(scr(x1, y1, z0), o), r.sub(scr(x0, y1, z1), o), 1.0)
    return img.crop(img.getbbox())


def es_jar():
    found = sorted(glob.glob(os.path.expanduser(
        '~/.gradle/caches/modules-2/files-2.1/maven.modrinth/cbc-enchanced-shells-create-big-cannons/*/*/*.jar')))
    return found[-1] if found else None


def preview(path):
    views = []
    jar = es_jar()
    if jar:
        z = zipfile.ZipFile(jar)
        base = 'assets/cbc_enhanced_shells/textures/block/'
        s = Image.open(BytesIO(z.read(base + 'rocket_fuselage_side.png'))).convert('RGBA')
        t = Image.open(BytesIO(z.read(base + 'rocket_fuselage_end.png'))).convert('RGBA')
        views.append(column_iso(s, t))
    jar = cbc_jar()
    if jar:
        z = zipfile.ZipFile(jar)
        base = 'assets/createbigcannons/textures/block/'
        s = Image.open(BytesIO(z.read(base + 'powder_charge.png'))).convert('RGBA')
        t = Image.open(BytesIO(z.read(base + 'powder_charge_top.png'))).convert('RGBA')
        views.append(column_iso(s, t))
    for lvl in range(5):
        views.append(column_iso(side(lvl), top()))
    sheet = Image.new('RGBA', (sum(v.width for v in views) + 20 * (len(views) + 1), max(v.height for v in views) + 40), (60, 66, 76, 255))
    x = 20
    for v in views:
        sheet.alpha_composite(v, (x, sheet.height - v.height - 20))
        x += v.width + 20
    sheet.save(path)
    print(path)


def main():
    for lvl in range(5):
        p = os.path.join(OUT, 'liquid_rocket_charge_%d.png' % lvl)
        side(lvl).save(p, optimize=True)
        print(p)
    p = os.path.join(OUT, 'liquid_rocket_charge_top.png')
    top().save(p, optimize=True)
    print(p)
    if '--preview' in sys.argv:
        preview(sys.argv[sys.argv.index('--preview') + 1])


if __name__ == '__main__':
    main()
