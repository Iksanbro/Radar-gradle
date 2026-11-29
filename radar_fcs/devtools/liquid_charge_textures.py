#!/usr/bin/env python3
"""Текстуры жидкостного ракетного заряда (16x16): бок с окошком-уровнемером (5 уровней топлива) и крышка.

Модель заряда - модель порохового заряда CBC по ссылке (parent createbigcannons:block/powder_charge: столбик 10x16x10,
бок - текстура "0" (u 3..13), торцы - "1" (u 3..13, v 3..13)); текстуры свои, рисуются здесь своими пикселями в той же
светлой тёплой гамме, что у порохового заряда: светлый металлический бак с тёмными ободами сверху и снизу, швами и
заклёпками, по центру - стеклянное окошко с топливом (янтарное, снизу вверх), на торце - заливная горловина с крышкой.
Выход: textures/block/liquid_rocket_charge_<0..4>.png, liquid_rocket_charge_top.png.
Запуск: python3 devtools/liquid_charge_textures.py [--preview файл.png] (предпросмотр - рядом с пороховым зарядом CBC
из кэша Gradle, только локально).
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


# светлый тёплый металл (свои значения, в тон пороховому заряду CBC): блик, светлый, основной, тень, обод, шов
HI, LIGHT, BASE, SHADE, RIM, SEAM = (242, 238, 228), (228, 222, 208), (212, 204, 188), (190, 180, 162), (168, 156, 136), (132, 122, 104)
GLASS, GLASS_HI = (72, 68, 68), (108, 104, 104)
FUEL_HI, FUEL, FUEL_LO = (255, 196, 92), (232, 142, 40), (176, 92, 24)


def grain(x, y):
    return (((x * 37 + y * 101 + x * y * 13) % 19) - 9) / 9


def px(img, x, y, c):
    img.putpixel((x, y), tuple(c) + (255,))


def body(img):
    """Бак: вертикальный блик по центру, тень к краям (бок столбика), тёмные ободы, швы, заклёпки."""
    for y in range(16):
        for x in range(16):
            edge = abs(x - 7.5) / 5.0                                # 3..12 - бок столбика
            c = lerp(HI, SHADE, edge * 0.55)
            g = grain(x, y) * 0.05
            c = lerp(c, (255, 255, 255), g) if g > 0 else lerp(c, (0, 0, 0), -g)
            px(img, x, y, c)
    for y in (0, 1, 14, 15):                                         # ободы сверху и снизу
        for x in range(16):
            px(img, x, y, lerp(RIM, SEAM, 0.35 if y in (0, 15) else 0.0))
    for x in range(16):
        px(img, x, 2, lerp(LIGHT, HI, 0.3))                          # кромка под ободом
        px(img, x, 13, lerp(SHADE, RIM, 0.5))
    for x in (4, 11):                                                # заклёпки на ободах
        px(img, x, 1, lerp(HI, RIM, 0.2))
        px(img, x, 14, lerp(HI, RIM, 0.2))


def gauge(img, level):
    """Окошко-уровнемер (x 7..8, y 3..12): стекло, топливо снизу вверх - level из 4."""
    x0, x1, y0, y1 = 7, 8, 3, 12
    for y in range(y0 - 1, y1 + 2):                                  # рамка окошка
        for x in (x0 - 1, x1 + 1):
            px(img, x, y, RIM)
    for x in range(x0 - 1, x1 + 2):
        px(img, x, y0 - 1, RIM)
        px(img, x, y1 + 1, RIM)
    rows = y1 - y0 + 1                                               # 10 строк
    filled = round(rows * level / 4)
    for y in range(y0, y1 + 1):
        from_bottom = y1 - y
        for x in range(x0, x1 + 1):
            if from_bottom < filled:
                t = from_bottom / max(1, filled - 1)
                c = lerp(FUEL_LO, FUEL, t)
                if from_bottom == filled - 1:
                    c = FUEL_HI                                      # поверхность топлива
            else:
                c = GLASS_HI if x == x0 else GLASS
            px(img, x, y, c)


def side(level):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    body(img)
    gauge(img, level)
    return img


def top():
    """Торец: металлическая крышка (кольца к краю темнее), по центру - заливная горловина с крышкой на болтах."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))                      # квадратные кольца (видна часть 3..12)
            c = lerp(HI, SHADE, (d - 1) / 4)
            g = grain(x, y) * 0.05
            c = lerp(c, (255, 255, 255), g) if g > 0 else lerp(c, (0, 0, 0), -g)
            px(img, x, y, c)
    for i in range(3, 13):                                           # обод крышки
        for (x, y) in ((i, 3), (i, 12), (3, i), (12, i)):
            px(img, x, y, RIM)
    for y in range(6, 10):                                           # горловина и крышка
        for x in range(6, 10):
            px(img, x, y, lerp((84, 78, 70), (60, 56, 52), (x + y - 12) / 6))
    for (x, y) in ((6, 6), (9, 6), (6, 9), (9, 9)):
        px(img, x, y, lerp(RIM, HI, 0.3))                            # болты
    px(img, 7, 7, (120, 112, 100))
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


def preview(path):
    views = []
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
