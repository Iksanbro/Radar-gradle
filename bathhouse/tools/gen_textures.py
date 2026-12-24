#!/usr/bin/env python3
"""Paints all of the mod's textures (see pixelkit.py for how).

Run from the mod root:  python3 tools/gen_textures.py      (needs Pillow)
"""
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixelkit import *  # noqa: E402,F401,F403

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'bathhouse', 'textures')
out = Store(ROOT)

# Stoves come in three looks, and all parts of one stove share the look of its firebox.
LOOKS = ('steel', 'cast_iron', 'brick')


# ================================================================================================ stove: materials

def steel(seed, tone=4.0):
    p = Paint(STEEL, tone)
    return p.clouds(FULL, 1.1, 8, 1.6, seed).clouds(FULL, 0.6, 4, 4, seed + 1).light(FULL, 0.7)


def iron(seed, tone=4.2):
    p = Paint(IRON, tone)
    return p.clouds(FULL, 0.9, 2.5, 2.5, seed).grain(FULL, 0.35, seed + 1).light(FULL, 0.6)


def plaster(seed, tone=5.6):
    p = Paint(PLASTER, tone)
    return p.clouds(FULL, 1.2, 4, 2.5, seed).clouds(FULL, 0.8, 2, 2, seed + 1).light(FULL, 0.5)


def show_bricks(p, rows, seed, first=1):
    """Lets the masonry show where the plaster has come off ('#')."""
    b = bricks(Paint(BRICK), FULL, BRICK, MORTAR, seed, first=first)
    pts = {(x, y) for y, r in enumerate(rows) for x, c in enumerate(r) if c == '#'}
    for x, y in pts:
        p.put(x, y, b.mat[y][x], b.tone[y][x])
        if (x, y - 1) not in pts:
            p.add(x, y, -1.6)
        if (x - 1, y) not in pts:
            p.add(x, y, -0.9)
    for x, y in pts:
        if (x, y + 1) not in pts:
            p.add(x, y + 1, 1.0)
        if (x + 1, y) not in pts:
            p.add(x + 1, y, 0.6)
    return p


def body(look, seed):
    """The plain skin of a stove block, already lit at the edges."""
    if look == 'steel':
        return steel(seed).bevel(FULL, 1.6, -1.8)
    if look == 'cast_iron':
        return iron(seed).bevel(FULL, 1.7, -1.8)
    p = plaster(seed)
    p.hline(0, 15, 0, 0.8).hline(0, 15, 15, -1.6)
    return p.vline(0, 0, 15, 0.4).vline(15, 0, 15, -0.8)


def bolts(p, spots, d=1.8):
    for x, y in spots:
        p.add(x, y, d).add(x, y + 1, -1.3)
    return p


CORNERS = ((3, 3), (12, 3), (3, 12), (12, 12))


def stove_sides():
    p = body('steel', 11).bevel((2, 2, 13, 13), -1.5, 1.2)
    for x in (4, 7, 10):  # convection slots
        p.vline(x, 5, 10, -3.0).vline(x + 1, 5, 10, 1.0)
    out.save(bolts(p, CORNERS), 'block/stove_steel_side')

    p = body('cast_iron', 21).bevel((2, 2, 13, 13), -1.4, 1.0)
    rosette = ["................", "................", "................", ".......++.......", "......+xx-......",
               ".....+x..x-.....", "....+x.++.x-....", "...+x.+xx-.x-...", "...+x.+xx-.x-...", "....+x.--.x-....",
               ".....+x..x-.....", "......+xx-......", ".......--.......", "................", "................", "................"]
    out.save(p.sprite(rosette, {'+': 2.0, 'x': 0.8, '-': -1.6, '.': -0.25}), 'block/stove_cast_iron_side')

    gone = ["................"] * 9 + ["..........####..", "........########", ".......#########", ".......#########",
                                    "......##########", "........########", "................"]
    out.save(show_bricks(body('brick', 31), gone, 34), 'block/stove_brick_side')
    out.save(body('brick', 37), 'block/stove_brick_side_plain')

    # tops: a hot plate with rings, a cast slab, a plastered ledge
    for look in LOOKS:
        p = body(look, 41)
        if look == 'brick':
            p.push((3, 3, 12, 12), -0.6).bevel((3, 3, 12, 12), -0.9, 0.7)
        else:
            for r, d in ((5.6, -1.7), (4.8, 0.9), (2.9, -1.5), (2.1, 0.8)):
                for y in range(16):
                    for x in range(16):
                        if abs(math.hypot(x - 7.5, y - 7.5) - r) < 0.5:
                            p.add(x, y, d + (0.6 if x + y < 14 else -0.4))
        out.save(p, f'block/stove_{look}_top')


# ================================================================================================ stove: fireboxes

def door_frame(p, box, hole, ramp_, tone, seed, hi=1.6, lo=-1.8):
    """A raised door frame around a hole; what is behind the hole is modelled."""
    p.plate(box, ramp_, tone, hi, lo, seed=seed)
    x0, y0, x1, y1 = hole
    p.bevel((x0 - 1, y0 - 1, x1 + 1, y1 + 1), -1.4, 1.0)
    p.fill(hole, None, 0)
    # a shadow the frame throws on what is behind it
    bx0, by0, bx1, by1 = box
    return p.hline(bx0 + 1, bx1 + 1, by1 + 1, -1.3).vline(bx1 + 1, by0 + 1, by1, -1.1)


def lit_front(p, hole, strength=0.34):
    """The same front with firelight around the opening."""
    x0, y0, x1, y1 = hole

    def amount(x, y):
        dx, dy = max(x0 - x, 0, x - x1), max(y0 - y, 0, y - y1)
        d = math.hypot(dx, dy) - (0.4 if y > y1 else 0)
        return strength if d <= 1.1 else strength * 0.55 if d <= 2.3 else strength * 0.22 if d <= 3.3 else 0
    return tint(p.image(), '#ffae55', amount)


def fireboxes():
    # ---- steel: a big glazed door, an air slide below it
    hole = (4, 4, 11, 10)
    p = body('steel', 51)
    door_frame(p, (2, 2, 13, 12), hole, INOX, 3.6, 52)
    p.sprite(["h", "h"], {'h': (IRON, 5)}, 1, 4).sprite(["h", "h"], {'h': (IRON, 5)}, 1, 9)
    p.fill((5, 14, 10, 14), IRON, 1).fill((7, 14, 8, 14), INOX, 6)
    out.save(p, 'block/steel_firebox_front')
    out.save(lit_front(p, hole), 'block/steel_firebox_front_on')

    # ---- cast iron: an arched door with a grate, ornaments in the corners
    p = body('cast_iron', 61)
    arch = ["....oooooooo....", "...oooooooooo...", "..oooo....oooo..", "..ooo......ooo..", "..oo........oo..", "..oo........oo..",
            "..oo........oo..", "..oo........oo..", "..oo........oo..", "..oo........oo..", "..oooooooooooo..", "..oooooooooooo.."]
    pts = {(x, y + 2) for y, r in enumerate(arch) for x, c in enumerate(r) if c == 'o'}
    for x, y in pts:
        p.put(x, y, IRON, 5.0)
    p.clouds((1, 1, 14, 14), 0.6, 3, 2, 62)
    for x, y in pts:
        if (x, y - 1) not in pts or (x - 1, y) not in pts:
            p.add(x, y, 1.7)
        if (x, y + 1) not in pts or (x + 1, y) not in pts:
            p.add(x, y, -1.6)
    for y in range(4, 12):
        for x in range(4, 12):
            if (x, y) not in pts:
                p.put(x, y, None, 0)
    out.save(p, 'block/cast_iron_firebox_front')
    out.save(lit_front(p, (4, 5, 11, 11)), 'block/cast_iron_firebox_front_on')

    # ---- brick: whitewash, an arch of red bricks, an iron door
    hole = (5, 7, 10, 11)
    p = body('brick', 71)
    ring = ["....qwwqqwwq....", "..qwwqqwwqqwwq..", ".wwqq......qqww.", ".qq..........qq.", ".ww..........ww.", ".qq..........qq.",
            ".ww..........ww.", ".qq..........qq.", ".ww..........ww.", ".qq..........qq.", ".ww..........ww."]
    p.sprite(ring, {'q': (BRICK, 4.6), 'w': (BRICK, 3.2)}, 0, 2)
    p.clouds((1, 2, 14, 12), 0.9, 2, 2, 72)
    for y, r in enumerate(ring):
        for x, c in enumerate(r):
            if c != '.' and (y + 1 >= len(ring) or ring[y + 1][x] == '.') and y < 4:
                p.add(x, y + 2, -1.3)
    door_frame(p, (3, 5, 12, 13), hole, IRON, 4.8, 73)
    p.hline(0, 15, 14, -0.6)
    out.save(p, 'block/brick_firebox_front')
    out.save(lit_front(p, hole), 'block/brick_firebox_front_on')

    # ---- what is behind the doors
    p = Paint(SOOT, 3.2).clouds(FULL, 1.2, 3, 3, 81).grain(FULL, 0.4, 82)
    for y in range(16):
        p.hline(0, 15, y, 0.08 * y - 0.6)
    out.save(p, 'block/firebox_inside')
    lining = bricks(Paint(CHAR), FULL, CHAR, SOOT, 83, tone=4.6, joint=3)
    out.save(tint(lining.image(), '#ff7a1c', lambda x, y: 0.10 + 0.028 * y), 'block/firebox_inside_on')
    # One sheet of flames, for doors of different sizes: 8x8 at (0, 0), 6x5 at (8, 0), 8x6 at (0, 8), 6x5 at (8, 8).
    # The first two have a glowing background, the others are see-through and stand in front of them.
    parts = [((0, 0), fire_frames(8, 8, 16, seed=7, density=0.95), True), ((8, 0), fire_frames(6, 5, 16, seed=9, density=0.95), True),
             ((0, 8), fire_frames(8, 6, 16, seed=15, density=0.72), False), ((8, 8), fire_frames(6, 5, 16, seed=21, density=0.72), False)]
    frames = []
    for i in range(16):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        for (x0, y0), fs, glow in parts:
            f = fs[i]
            if glow:
                bg = Image.new('RGBA', f.size)
                for y in range(f.height):
                    for x in range(f.width):
                        bg.putpixel((x, y), mix(rgb('#200b07'), rgb('#7a2408'), y / (f.height - 1)))
                bg.alpha_composite(f)
                f = bg
            im.paste(f, (x0, y0))
        frames.append(im)
    out.animate(frames, 'block/firebox_fire')
    # logs: dark bark above, embers below, in bands of two rows
    p = Paint(CHAR, 4.5).clouds(FULL, 1.6, 4, 1, 85)
    im = p.image()
    rnd = random.Random(86)
    for y in range(16):
        for x in range(16):
            k = rnd.random()
            if y % 2 and k < 0.62:
                im.putpixel((x, y), rgb('#ffb347') if k < 0.16 else rgb('#f0701a') if k < 0.38 else rgb('#b8320a'))
            elif not y % 2 and k < 0.12:
                im.putpixel((x, y), rgb('#d4540f'))
    out.save(im, 'block/firebox_logs')


def heating_element():
    p = body('steel', 91).bevel((2, 2, 13, 13), -1.5, 1.2)
    for y in (4, 6, 8, 10):  # louvres
        p.hline(4, 11, y, -2.6).hline(4, 11, y + 1, 1.0)
    out.save(p, 'block/heating_element_side')

    p = body('steel', 92)
    p.fill((2, 2, 13, 13), SOOT, 2).bevel((1, 1, 14, 14), -1.2, 0.9)
    out.save(p, 'block/heating_element_top')

    # front: a window onto the coils above, a control panel below
    p = body('steel', 93)
    p.plate((1, 1, 14, 7), INOX, 3.4, 1.6, -1.8, seed=94)
    p.fill((3, 3, 12, 5), None, 0).bevel((2, 2, 13, 6), -1.4, 1.0)
    p.fill((1, 9, 9, 14), INK, 2).bevel((1, 9, 9, 14), -1.0, 0.8)
    for on in (False, True):
        q = p.copy()
        q.sprite(["###.###", "#.#.#.#", "###.#.#", "..#.###"], {'#': (AMBER, 6.6 if on else 0.6)}, 2, 10)
        q.put(11, 14, GREEN if on else INK, 6 if on else 5).put(13, 14, INK if on else RED, 5)
        q.hline(11, 13, 13, -1.4)
        out.save(lit_front(q, (3, 3, 12, 5)) if on else q, 'block/heating_element_front' + ('_on' if on else ''))

    for on in (False, True):
        r = EMBER if on else IRON
        p = Paint(SOOT, 2.4).clouds(FULL, 0.8, 4, 4, 95)
        for y in range(1, 16, 4):  # a folded heating rod
            p.fill((0, y, 15, y + 1), r, 6.2 if on else 5.2)
            p.hline(0, 15, y, 1.3).hline(0, 15, y + 1, -0.8)
        p.clouds(FULL, 1.0 if on else 0.5, 5, 9, 96)
        out.save(p, 'block/heating_coils' + ('_on' if on else ''))


# ================================================================================================ stove: other parts

STONE_LAYOUT = [(2, 2, 3, 2.4, GRANITE, 4.6), (8, 1.5, 3, 2.2, STONE, 4.4), (13.5, 2.6, 2.6, 2.6, BASALT, 5.6),
                (5, 6, 3, 2.4, BASALT, 5.4), (11, 6.6, 3, 2.4, GRANITE, 4.4), (1, 9, 2.4, 2.6, STONE, 4.2),
                (7, 11, 3, 2.4, GRANITE, 4.8), (13.6, 11, 2.6, 2.6, STONE, 4.4), (3, 14, 2.8, 2.2, BASALT, 5.4),
                (10, 15, 3, 2.0, STONE, 4.2)]


def rocks():
    out.save(pebbles(Paint(BASALT), FULL, STONE_LAYOUT, SOOT, 101), 'block/heater_stones')
    # four kinds of rough rock, 8x8 each, for the stones modelled in full
    p = Paint(BASALT)
    for i, (r, t) in enumerate(((GRANITE, 4.6), (BASALT, 5.2), (STONE, 4.6), (GRANITE, 3.6))):
        x0, y0 = (i % 2) * 8, (i // 2) * 8
        box = (x0, y0, x0 + 7, y0 + 7)
        p.fill(box, r, t)
        p.clouds(box, 1.3, 2.3, 2.3, 102 + i).light(box, 1.3).bevel(box, 0.7, -1.0)
        p.add(x0, y0, -1.0).add(x0 + 7, y0, -0.8).add(x0, y0 + 7, -0.8).add(x0 + 7, y0 + 7, -0.8)
    out.save(p, 'block/heater_rock')


def fittings():
    """Plain metal for knobs, handles, hinges, bars and pipes: a square of 8x8 for every metal."""
    p = Paint(INOX, 5.4)
    for i, (r, t) in enumerate(((INOX, 5.2), (IRON, 5.6), (BRASS, 5.0), (COPPER, 4.8))):
        x0, y0 = (i % 2) * 8, (i // 2) * 8
        box = (x0, y0, x0 + 7, y0 + 7)
        p.fill(box, r, t).clouds(box, 0.8, 3, 3, 131 + i)
        p.hline(x0, x0 + 7, y0, 1.2).hline(x0, x0 + 7, y0 + 7, -1.4)
        p.vline(x0, y0, y0 + 7, 1.0).vline(x0 + 7, y0, y0 + 7, -1.2)
        for x in range(x0 + 2, x0 + 7):
            p.vline(x, y0, y0 + 7, -0.15 * (x - x0 - 1))
    out.save(p, 'block/fittings')


def ash_pits():
    for look in LOOKS:
        p = body(look, 111)
        if look == 'brick':
            bricks(p, (0, 9, 15, 15), BRICK, MORTAR, 112)
            p.hline(0, 15, 8, -1.4)
        # the slot the drawer sits in
        p.fill((2, 7, 13, 12), None, 0)
        p.bevel((1, 6, 14, 13), -1.4, 1.0)
        for x in (4, 6, 8, 10):  # draught holes
            p.vline(x, 2, 4, -3.4).vline(x + 1, 2, 4, 0.9)
        out.save(p, f'block/ash_pit_{look}_front')
        if look == 'brick':
            s = body(look, 113)
            bricks(s, (0, 9, 15, 15), BRICK, MORTAR, 114)
            out.save(s.hline(0, 15, 8, -1.4), 'block/ash_pit_brick_side')
    # the drawer, drawn over the whole front (only its own part is used)
    for look, r, t in (('steel', INOX, 3.6), ('cast_iron', IRON, 5.0), ('brick', IRON, 5.0)):
        p = Paint(r, t).clouds(FULL, 0.7, 6, 1.5, 115)
        p.bevel((2, 7, 13, 12), 1.7, -1.9)
        p.bevel((4, 9, 11, 10), -1.2, 0.9)
        out.save(p, f'block/ash_drawer_{look}')
    p = Paint(ASH, 5.2).clouds(FULL, 1.6, 3, 2.5, 116).grain(FULL, 0.7, 117)
    rnd = random.Random(118)
    for _ in range(9):
        p.put(rnd.randrange(16), rnd.randrange(16), CHAR, rnd.choice((3, 5)))
    im = p.image()
    for x, y in ((4, 5), (10, 9), (12, 3), (6, 12)):
        im.putpixel((x, y), rgb('#d9601a'))
    out.save(im, 'block/ash')


def closed_heaters():
    for look in LOOKS:
        p = body(look, 121)
        if look == 'brick':
            # a frieze of painted tiles under the cornice, an arch around the niche
            p.fill((0, 1, 15, 5), TILE_WHITE, 6.4).clouds((0, 1, 15, 5), 0.8, 4, 2, 123)
            for x in range(0, 16, 4):
                p.sprite(["bbbb", ".b..", "bob.", ".b..", "BBBB"], {'b': (BLUE, 4.6), 'o': (BLUE, 7.4), 'B': (BLUE, 3.0)}, x, 1)
            p.hline(0, 15, 6, -1.6)
            ring = ["...wqqwwwwqqw...", "..qq........qq..", "..ww........ww..", "..qq........qq..", "..ww........ww..", "..qq........qq..",
                    "..ww........ww..", "..qwwqqwwqqwwq.."]
            p.sprite(ring, {'q': (BRICK, 4.8), 'w': (BRICK, 3.4)}, 0, 7)
            hole = (4, 8, 11, 13)
        else:
            r, t = (INOX, 3.6) if look == 'steel' else (IRON, 5.0)
            hole = (3, 4, 12, 12)
            p.plate((2, 3, 13, 13), r, t, 1.6, -1.8, seed=122)
            p.bevel((2, 3, 13, 13), 0, 0)
            p.hline(3, 14, 14, -1.3).vline(14, 4, 13, -1.1)
        p.fill(hole, None, 0)
        out.save(p, f'block/closed_heater_{look}_front')


def open_heater():
    p = Paint()
    for y in range(16):
        for x in range(16):
            if x % 4 == 0 or y % 4 == 3:
                p.put(x, y, STEEL, 6.4 if x % 4 == 0 and y % 4 == 3 else 5.4 if y % 4 == 3 else 4.6)
    out.save(p.clouds(FULL, 1.0, 5, 5, 141).light(FULL, 0.6), 'block/open_heater_mesh')


def pressure_gauge(rim):
    """A dial of 8x8; the needle is a part of the model."""
    p = Paint(w=8, h=8)
    p.sprite([".rrrrrr.", "rwwwwwwr", "rwwwwwwr", "rwwwwwwr", "rwwwwwwr", "rwwwwwwr", "rwwwwwwr", ".rrrrrr."],
             {'r': (rim, 4.6), 'w': (TILE_WHITE, 6.8)})
    p.push((1, 1, 6, 1), -1.3).push((1, 2, 1, 6), -0.8)
    for x, y in ((1, 0), (2, 0), (3, 0), (0, 1), (0, 2), (0, 3)):
        p.add(x, y, 1.9)
    for x, y in ((4, 7), (5, 7), (6, 7), (7, 4), (7, 5), (7, 6)):
        p.add(x, y, -1.8)
    for x, y, r, t in ((1, 4, GREEN, 4), (1, 3, GREEN, 5), (2, 2, GREEN, 5), (3, 1, AMBER, 5), (4, 1, AMBER, 5), (5, 2, RED, 4.6), (6, 3, RED, 4.4), (6, 4, RED, 4)):
        p.put(x, y, r, t)
    return p


def boiler():
    p = Paint(COPPER, 4.4).clouds(FULL, 1.1, 5, 5, 151).light(FULL, 1.0)
    for x, d in enumerate((-0.4, 0.4, 0.9, 1.3, 1.0, 0.6, 0.2, 0.0, 0.0, -0.2, -0.3, -0.5, -0.7, -0.9, -1.2, -1.5)):
        p.vline(x, 0, 15, d)
    p.vline(8, 0, 15, -1.5).vline(9, 0, 15, 0.8)  # a seam with rivets
    for y in range(2, 16, 3):
        p.add(10, y, 1.9).add(10, y + 1, -1.4)
    p.hline(0, 15, 0, 0.9).hline(0, 15, 15, -1.4)
    # verdigris in the seam
    for x, y, d in ((8, 5, 3.4), (8, 6, 2.8), (8, 13, 3.0), (3, 14, 3.4), (4, 14, 4.2)):
        p.put(x, y, VERDIGRIS, d)
    out.save(p, 'block/boiler_side')

    p = Paint(IRON, 5.4).clouds(FULL, 0.8, 4, 2, 152).bevel(FULL, 1.5, -1.6).bevel((2, 2, 13, 13), -1.2, 0.9)
    p.push((3, 3, 12, 12), -0.6)
    out.save(bolts(p, ((1, 1), (13, 1), (1, 13), (13, 13)), 1.6), 'block/boiler_plate')

    # 8x8 at (0, 0): pressure gauge. 5x5 at (0, 8): valve wheel. 8x4 at (8, 8): red paint
    p = Paint()
    p.over(pressure_gauge(BRASS))
    p.sprite([".rrr.", "r.r.r", "rrhrr", "r.r.r", ".rrr."], {'r': (RED, 4.4), 'h': (BRASS, 6)}, 0, 8)
    p.light((0, 8, 4, 12), 1.8)
    p.fill((8, 8, 15, 11), RED, 4.6).bevel((8, 8, 15, 11), 1.2, -1.4)
    out.save(p, 'block/boiler_fittings')


def water_tank():
    p = Paint(INOX, 4.6).clouds(FULL, 1.0, 1.4, 8, 161).clouds(FULL, 0.7, 4, 4, 162)
    for x, d in enumerate((-0.8, 0.2, 0.9, 1.4, 1.2, 0.7, 0.3, 0.1, 0.0, 0.0, -0.2, -0.3, -0.5, -0.8, -1.1, -1.6)):
        p.vline(x, 0, 15, d)
    p.hline(0, 15, 2, 0.8).hline(0, 15, 3, -1.4).hline(0, 15, 13, 0.8).hline(0, 15, 14, -1.4)
    out.save(p, 'block/water_tank_side')
    p = Paint(INOX, 4.8).clouds(FULL, 0.8, 5, 2, 163).bevel(FULL, 1.4, -1.6).bevel((2, 2, 13, 13), -1.3, 1.1)
    out.save(p, 'block/water_tank_top')
    # 2x7 sight glasses: cold at (0, 0), hot at (4, 0)
    p = Paint()
    for x0, water in ((0, BLUE), (4, RED)):
        p.fill((x0, 0, x0, 1), TILE_WHITE, 6.8).fill((x0 + 1, 0, x0 + 1, 1), TILE_WHITE, 5.0)
        p.fill((x0, 2, x0, 6), water, 5.8).fill((x0 + 1, 2, x0 + 1, 6), water, 4.0)
        p.hline(x0, x0 + 1, 2, 1.4)
    out.save(p, 'block/water_tank_glass')


def flues():
    # every side of the flue is eight pixels wide: a long and a short brick in each course, joints broken
    p = bricks(Paint(BRICK), FULL, BRICK, MORTAR, 171, h=4, w=8, first=1)
    rnd = random.Random(170)
    for course in range(4):
        y = course * 4
        seam = 9 if course % 2 else 6
        p.fill((4, y, 11, y + 3), MORTAR, 4.0)
        for x0, x1 in ((4, seam - 1), (seam + 1, 11)):
            t = 4.2 + rnd.uniform(-1.1, 1.1)
            p.fill((x0, y, x1, y + 2), BRICK, t).hline(x0, x1, y, 0.9).hline(x0, x1, y + 2, -0.9)
            p.hline(x0, x1, y + 3, -1.3)
    p.clouds(FULL, 0.8, 2.5, 1.5, 172).vline(4, 0, 15, 0.7).vline(11, 0, 15, -0.9)
    out.save(p, 'block/chimney')

    p = bricks(Paint(BRICK), FULL, BRICK, MORTAR, 172, h=4, w=8)
    p.fill((3, 3, 12, 12), BRICK, 4.4).clouds((3, 3, 12, 12), 1.0, 3, 3, 173).bevel((3, 3, 12, 12), 1.4, -1.6)
    p.fill((5, 5, 10, 10), SOOT, 2.6).bevel((5, 5, 10, 10), -1.6, 1.4)
    p.push((6, 6, 9, 9), -1.4)
    out.save(p, 'block/chimney_top')

    # the plate that closes the hole where a flue goes through a ceiling
    p = body('steel', 174).bevel((2, 2, 13, 13), -1.2, 1.0)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 3.2:  # a steel pipe with its clamp covers the hole, and just not the rim
                p.put(x, y, SOOT, 2.2 + (0.9 if x + y > 16 else -0.8))
            elif d < 4.4:
                p.put(x, y, INOX, 3.6 + (1.3 if x + y < 14 else -1.5 if x + y > 16 else 0))
    out.save(bolts(p, ((2, 2), (12, 2), (2, 12), (12, 12)), 2.0), 'block/chimney_collar')

    p = Paint(IRON, 5.2).clouds(FULL, 0.8, 5, 2, 175).bevel(FULL, 1.5, -1.7)
    p.fill((4, 7, 11, 8), SOOT, 2).bevel((3, 6, 12, 9), -0.8, 0.8)
    out.save(p, 'block/damper_band')

    # a flue lying on its side: two courses of bricks along it (rows 4 to 11)
    p = bricks(Paint(BRICK), FULL, BRICK, MORTAR, 176, h=4, w=8, first=1)
    p.hline(0, 15, 4, 0.6).hline(0, 15, 11, -0.8)
    out.save(p, 'block/chimney_run')

    # stove pipe: rolled sheet steel, the pipe runs up the middle six columns; its light side is the left one
    p = Paint(INOX, 4.0).clouds(FULL, 0.7, 1.6, 6, 177).clouds(FULL, 0.4, 3, 2, 178)
    for x, d in zip(range(4, 12), (-1.8, -0.6, 1.2, 2.2, 0.8, -0.6, -1.6, -2.4)):
        p.vline(x, 0, 15, d)
    p.vline(9, 0, 15, -0.7)  # the seam
    out.save(p, 'block/stove_pipe')

    # its fittings: clamps (row 0 lit, row 1 in the shade, rows 3 to 12 seen from the end), the open mouth, the knee
    p = Paint(INOX, 4.0)
    for x, d in zip(range(4, 12), (-0.8, 0.6, 2.0, 2.8, 1.6, 0.4, -0.6, -1.4)):
        p.put(x, 0, INOX, 5.0 + d).put(x, 1, INOX, 2.6 + d * 0.8)
    p.fill((3, 3, 12, 12), INOX, 4.6).bevel((3, 3, 12, 12), 1.4, -1.8)
    p.fill((5, 5, 10, 10), SOOT, 2.4).bevel((5, 5, 10, 10), -1.4, 1.2).push((6, 6, 9, 9), -1.2)
    out.save(p, 'block/stove_pipe_end')
    p = Paint(INOX, 4.2).clouds(FULL, 0.45, 5, 2, 179).light((4, 4, 11, 11), 1.1).bevel((4, 4, 11, 11), 1.5, -1.7)
    out.save(p, 'block/stove_pipe_knee')
    p = Paint(INOX, 4.4).clouds(FULL, 0.8, 4, 3, 180).light(FULL, 0.8)  # the rain cap
    p.bevel((3, 3, 12, 12), 1.5, -1.7).bevel((5, 5, 10, 10), 1.2, -1.3).hline(3, 12, 1, 1.2).hline(3, 12, 2, -1.4)
    out.save(p, 'block/stove_pipe_cap')


def fuel_tunnels():
    for look in LOOKS:
        p = body(look, 181)
        if look == 'brick':
            ring = ["..qwwqqwwqqwwq..", "..wq........qw..", "..qw........wq..", "..wq........qw..", "..qw........wq..", "..wq........qw..",
                    "..qw........wq..", "..wq........qw..", "..qw........wq..", "..wq........qw..", "..qwwqqwwqqwwq.."]
            p.sprite(ring, {'q': (BRICK, 4.7), 'w': (BRICK, 3.3)}, 0, 2)
        r, t = (INOX, 3.8) if look == 'steel' else (IRON, 5.0)
        p.plate((3, 3, 12, 12), r, t, 1.6, -1.8, seed=182).bevel((5, 5, 10, 10), -1.3, 1.1)
        p.hline(6, 9, 7, -2.6).hline(6, 9, 8, 0.9)
        out.save(p, f'block/fuel_tunnel_{look}_front')


def cladding():
    for i, layout in enumerate((
            ((0, 0, 9, 7), (10, 0, 15, 7), (0, 8, 5, 15), (6, 8, 15, 15)),
            ((0, 0, 5, 7), (6, 0, 15, 7), (0, 8, 9, 15), (10, 8, 15, 15)),
            ((0, 0, 7, 7), (8, 0, 15, 7), (0, 8, 11, 15), (12, 8, 15, 15)))):
        p = Paint(SOAPSTONE, 4.4)
        rnd = random.Random(190 + i)
        for box in layout:
            p.push(box, rnd.uniform(-0.7, 0.7)).bevel(box, 1.2, -1.9).light(box, 0.5)
        p.clouds(FULL, 1.2, 3, 2, 193 + i).clouds(FULL, 0.7, 1.5, 1.5, 197 + i)
        # pale veins of talc
        x, y = rnd.randrange(3, 9), 1 + 8 * (i % 2)
        for step in range(8):
            p.add(x, y, 1.7)
            x, y = x + rnd.choice((0, 1, 1)), y + rnd.choice((0, 1, 1))
        out.save(p, f'block/stove_cladding_{i}')


# ================================================================================================ room devices

def steam_generator():
    def shell(seed):
        p = Paint(ENAMEL, 5.6).clouds(FULL, 0.9, 5, 4, seed).light(FULL, 0.7).bevel(FULL, 1.4, -2.2)
        p.fill((0, 12, 15, 13), TEAL, 4.4).clouds((0, 12, 15, 13), 0.7, 5, 2, seed + 1).hline(0, 15, 12, 0.8).hline(0, 15, 14, -1.2)
        p.add(0, 12, 0.8).add(15, 12, -1.6).add(15, 13, -1.6)
        for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)):  # rounded corners
            p.add(x, y, -1.8)
        return p
    p = shell(201)
    for y in (3, 5, 7):
        p.hline(3, 12, y, -2.8).hline(3, 12, y + 1, 1.0)
    out.save(p, 'block/steam_generator_side')
    p = Paint(ENAMEL, 5.6).clouds(FULL, 0.8, 5, 4, 203).bevel(FULL, 1.4, -2.2)
    for y in range(3, 13, 2):
        p.hline(3, 12, y, -3.0).hline(3, 12, y + 1, 0.9)
    out.save(p, 'block/steam_generator_top')
    for on in (False, True):
        p = shell(205)
        p.push((2, 2, 11, 11), -0.6)
        p.over(pressure_gauge(INOX), 2, 2)
        p.hline(3, 10, 10, -1.6).vline(10, 3, 9, -1.4)
        # a switch and two lamps
        p.fill((12, 8, 13, 10), INK, 3).put(12, 8 if on else 10, INOX, 7).put(13, 8 if on else 10, INOX, 5)
        p.put(12, 14, GREEN if on else INK, 7 if on else 4).put(13, 14, RED, 2.5 if on else 5.5)
        out.save(p, 'block/steam_generator_front' + ('_on' if on else ''))


def marble(seed, tone=5.0):
    p = Paint(MARBLE, tone).clouds(FULL, 1.3, 5, 4, seed).clouds(FULL, 0.8, 2.5, 2.5, seed + 1)
    rnd = random.Random(seed + 2)
    for start, length, d in ((rnd.randrange(16), 20, -2.0), (rnd.randrange(16), 14, -1.4), (rnd.randrange(16), 9, -1.1)):
        x, y = start, rnd.randrange(16)
        for _ in range(length):  # a vein wanders down to the right and fades into the stone
            p.add(x % 16, y % 16, d)
            p.add((x + 1) % 16, y % 16, d * 0.4)
            step = rnd.random()
            x, y = x + (1 if step < 0.8 else 0), y + (1 if step > 0.45 else 0)
    return p


WALNUT = ramp('#21140c', '#392417', '#543824', '#6f4e33', '#8d6947')
EMBER = ramp('#74260d', '#b0451a', '#e07129', '#f7a04c', '#ffd792')


def warm_lounger():
    out.save(marble(211, 5.4), 'block/warm_lounger_top')
    for on in (False, True):
        p = marble(212, 4.8)
        p.hline(0, 15, 0, 1.4).hline(0, 15, 2, -1.8)  # the slab
        p.fill((0, 3, 15, 4), COPPER, 4.6).hline(0, 15, 3, 1.2).hline(0, 15, 4, -1.2).clouds((0, 3, 15, 4), 0.7, 5, 2, 213)
        # painted tiles along the body
        for x in range(0, 16, 8):
            box = (x, 6, x + 7, 13)
            p.fill(box, TILE_WHITE, 5.4).clouds(box, 0.8, 3, 3, 214)
            p.sprite(["tttttttt", "t..bb..t", "t.b..b.t", "tb.tt.bt", "tb.tt.bt", "t.b..b.t", "t..bb..t", "tttttttt"],
                     {'b': (BLUE, 4.2), 't': (TEAL, 4.4)}, x, 6)
            p.bevel(box, 0.7, -0.9)
        p.hline(0, 15, 5, -1.4).hline(0, 15, 14, -1.0).hline(0, 15, 15, -1.4)
        if on:  # hot water runs through the pipe
            p.fill((0, 3, 15, 4), EMBER, 5.0).hline(0, 15, 3, 0.9).hline(0, 15, 4, -1.0).clouds((0, 3, 15, 4), 1.5, 4, 2, 216)
        for x in (3, 11):  # clips that hold it
            p.put(x, 3, STEEL, 6).put(x, 4, STEEL, 3)
        im = p.image()
        if on:
            tint(im, '#ff8a2a', lambda x, y: {2: 0.22, 5: 0.26, 6: 0.1}.get(y, 0))
        out.save(im, 'block/warm_lounger_side' + ('_on' if on else ''))


def bath_gauge():
    """A board with two dials and two plates for the numbers. GaugeRenderer adds what is on them: scales, needles, numbers."""
    board = (0, 1, 15, 13)
    p = Paint(WALNUT, 4.4)
    boards(p, FULL, WALNUT, 221, size=5, tone=4.6, seam=-2.0)
    p.bevel(board, 1.5, -1.7)
    for x, y in ((0, 1), (15, 1), (0, 13), (15, 13)):
        p.add(x, y, -1.2)
    out.save(p, 'block/bath_gauge_wood')

    p = Paint()
    for x0 in (0, 8):  # the dials lie deep in their rings: shaded on the side the light comes from
        p.fill((x0, 0, x0 + 6, 6), TILE_WHITE, 6.7).hline(x0, x0 + 6, 0, -1.3).hline(x0, x0 + 6, 1, -0.8).vline(x0, 0, 6, -1.3).vline(x0 + 1, 0, 6, -0.5)
    for x0 in (0, 8):  # the plates
        p.fill((x0, 8, x0 + 6, 10), TILE_WHITE, 6.6).hline(x0, x0 + 6, 8, -0.8).hline(x0, x0 + 6, 10, 0.6)
    p.fill((0, 12, 15, 15), BRASS, 5.0).clouds((0, 12, 15, 15), 0.7, 3, 2, 223).hline(0, 15, 12, 1.4).hline(0, 15, 15, -1.6)
    out.save(p, 'block/bath_gauge_face')

    p = Paint()  # what GaugeRenderer paints in the world, for the item: aqua, gold, red, blue, dark
    for i, (r, t) in enumerate(((CYAN, 5.6), (AMBER, 5.8), (RED, 4.8), (BLUE, 4.4), (INK, 3.4))):
        p.fill((3 * i, 0, 3 * i + 2, 15), r, t)
    out.save(p, 'block/bath_gauge_marks')


def gauge_lamp():
    for on in (False, True):
        p = Paint(GREEN if on else INK, 6.4 if on else 4.4, 8, 8).bevel((0, 0, 7, 7), 1.0, -1.2, 2)
        q = Paint()
        out.save(q.over(p), 'block/bath_gauge_lamp' + ('_on' if on else ''))


SLATE = ramp('#14191b', '#1f2629', '#2b3437', '#3a4649', '#525f61')
FELT = ramp('#3a1513', '#5a221d', '#7c332a', '#9b4a3b', '#bb6a54')


def bath_board():
    """A slate in a wooden frame with a ledge for the chalk, two blocks wide. BoardRenderer writes on it."""
    p = Paint(SLATE, 4.1, 32, 16)
    whole, ledge = (0, 0, 31, 15), (0, 14, 31, 15)
    p.clouds(whole, 0.7, 7, 3, 241).clouds(whole, 0.5, 11, 1.3, 242)
    for x0, x1, y in ((4, 11, 4), (6, 9, 5), (17, 25, 8), (19, 28, 9), (9, 13, 11)):  # wiped, not washed
        p.hline(x0, x1, y, 0.45)
    p.hline(1, 30, 1, -1.5).vline(1, 1, 13, -1.0).hline(2, 30, 2, -0.4)  # the frame throws a shadow
    p.fill((0, 0, 31, 0), OAK, 5.6).clouds((0, 0, 31, 0), 0.9, 5, 1, 243)
    for x, d in ((0, 0.7), (31, -0.9)):
        p.fill((x, 0, x, 15), OAK, 5.2).clouds((x, 0, x, 15), 0.9, 1, 4, 244 + x).vline(x, 0, 15, d)
    p.fill(ledge, OAK, 5.4).clouds(ledge, 0.9, 6, 1, 246).hline(0, 31, 14, 0.9).hline(0, 31, 15, -1.3)
    for x, y in ((0, 0), (31, 0), (0, 14), (31, 14)):  # the corners are joined
        p.add(x, y, -1.6)
    out.save(p.crop((0, 0, 15, 15)), 'block/bath_board_left')
    out.save(p.crop((16, 0, 31, 15)), 'block/bath_board_right')

    p = Paint(OAK, 4.6)  # sides and back
    boards(p, FULL, OAK, 247, size=4, tone=4.6)
    out.save(p, 'block/bath_board_wood')
    p = Paint()  # what lies on the ledge: chalk, and a felt to wipe with
    p.fill((0, 0, 7, 7), IVORY, 7.0).clouds((0, 0, 7, 7), 0.8, 2, 2, 248)
    p.fill((8, 0, 15, 7), AMBER, 6.6).clouds((8, 0, 15, 7), 0.8, 2, 2, 249)
    p.fill((0, 8, 7, 15), FELT, 4.6).clouds((0, 8, 7, 15), 1.0, 2, 2, 250)
    boards(p, (8, 8, 15, 15), BIRCH, 251, size=4, tone=5.0)
    out.save(p, 'block/bath_board_chalk')


def smoke_vent():
    p = Paint(SPRUCE)
    boards(p, FULL, SPRUCE, 231, size=4, tone=4.6)
    p.vline(0, 0, 15, 0.8).vline(15, 0, 15, -1.0)
    out.save(p, 'block/smoke_vent_side')
    # the front: boards with a hole on the left, blackened around it, and two rails for the shutter
    for front in (True, False):
        q = p.copy()
        x0, x1 = (2, 8) if front else (7, 13)
        for y in range(16):
            for x in range(16):
                d = math.hypot(max(x0 - x, 0, x - x1), max(4 - y, 0, y - 11))
                if 0 < d < 3.4:
                    q.put(x, y, SPRUCE, q.tone[y][x] - (3.4 - d) * 0.75 - (0.6 if y < 4 else 0))
        q.fill((x0, 4, x1, 11), None, 0)
        for y in (2, 12):
            if front:
                q.plate((0, y, 15, y + 1), SPRUCE, 5.4, 1.1, -1.7, seed=232 + y)
        out.save(q, 'block/smoke_vent_' + ('front' if front else 'back'))
    p = Paint(CHAR, 3.6).clouds(FULL, 1.3, 4, 2, 235)
    out.save(p, 'block/smoke_vent_soot')
    p = Paint(OAK)
    boards(p, FULL, OAK, 236, size=4, tone=4.8, vertical=True)
    out.save(p, 'block/smoke_vent_shutter')


# ================================================================================================ plunge

def hooped(seed):
    """Staves of larch behind two steel hoops."""
    p = Paint(LARCH)
    boards(p, FULL, LARCH, seed, size=4, tone=4.5, vertical=True, seam=-2.8)
    p.hline(0, 15, 0, 0.6)
    for y in (3, 12):
        p.plate((0, y, 15, y + 1), STEEL, 4.6, 0, 0, seed=seed + y).hline(0, 15, y, 1.3).hline(0, 15, y + 1, -0.9).hline(0, 15, y + 2, -1.6)
        for x in (1, 9):
            p.add(x, y, 1.6).add(x, y + 1, -1.0)
    return p


def plunge_walls():
    out.save(hooped(301), 'block/plunge_wall_wood')
    p = Paint(LARCH)
    boards(p, FULL, LARCH, 301, size=4, tone=5.0, vertical=True, seam=-2.4, amp=0.5)
    for y in (3, 4, 10, 11):  # yearly rings of the end grain
        p.hline(0, 15, y, -0.7)
    out.save(p.grain(FULL, 0.5, 302), 'block/plunge_wall_wood_top')

    # composite: pale boards on a dark polymer shell that shows at the rim, at the foot and between the boards
    p = Paint(INK, 2.6)
    for i, y in enumerate((3, 6, 9)):
        box = (0, y, 15, y + 3 if i == 2 else y + 2)
        p.fill(box, THERMO, 4.2 + (0.5, -0.4, 0.2)[i]).clouds(box, 0.9, 5, 1.2, 311 + i)
        p.hline(0, 15, y, 1.1).hline(0, 15, box[3], -1.5)
        for x in (3, 11):
            p.add(x, y + 1, -1.8).add(x + 1, y + 1, 0.6)
    for box in ((0, 0, 15, 2), (0, 13, 15, 15)):
        p.plate(box, INK, 5.0, 0, 0, seed=315).hline(0, 15, box[1], 1.5).hline(0, 15, box[3], -1.6)
    out.save(p, 'block/plunge_wall_composite')
    p = Paint(INK, 5.0).clouds(FULL, 1.0, 4, 4, 313).bevel(FULL, 0, 0)
    p.fill((4, 0, 11, 15), INK, 4.0).clouds((4, 0, 11, 15), 0.7, 3, 3, 314)
    out.save(p, 'block/plunge_wall_composite_top')

    # mosaic: small glossy tiles, every one of its own shade, in a dark grout
    for i in range(4):
        rnd = random.Random(320 + i)
        p = Paint(POOL, 1.4).clouds(FULL, 0.5, 4, 4, 324 + i)
        for ty in range(4):
            for tx in range(4):
                box = (tx * 4, ty * 4, tx * 4 + 2, ty * 4 + 2)
                k = rnd.random()
                if k < 0.12:
                    p.fill(box, TILE_WHITE, 5.4)
                else:
                    p.fill(box, POOL if k < 0.72 else TEAL if k < 0.9 else CYAN, 4.4 + rnd.uniform(-1.3, 1.5))
                p.hline(box[0], box[2], box[1], 1.0).hline(box[0], box[2], box[3], -1.0).add(box[0], box[1], 0.8).add(box[2], box[3], -0.6)
        out.save(p, f'block/plunge_wall_tile_{i}')

    p = Paint(BIRCH)
    boards(p, FULL, BIRCH, 331, size=4, tone=4.6, seam=-2.4)
    out.save(p, 'block/plunge_bench')


def plunge_machines():
    hole = (4, 5, 11, 10)
    p = steel(341, 4.4).bevel(FULL, 1.6, -1.8).bevel((2, 2, 13, 13), -1.2, 1.0)
    for y in (4, 7, 10):  # stamped ribs
        p.hline(3, 12, y, 1.1).hline(3, 12, y + 1, -1.5)
    out.save(p, 'block/plunge_stove_side')
    p = steel(342, 4.4).bevel(FULL, 1.6, -1.8)
    for r, d in ((4.9, -1.8), (4.0, 1.2)):
        for y in range(16):
            for x in range(16):
                if abs(math.hypot(x - 7.5, y - 7.5) - r) < 0.55:
                    p.add(x, y, d + (0.6 if x + y < 14 else -0.5))
    for y in range(16):
        for x in range(16):
            if math.hypot(x - 7.5, y - 7.5) < 3.1:
                p.put(x, y, SOOT, 2.4 + (0.8 if x + y > 16 else -0.6))
    out.save(p, 'block/plunge_stove_top')
    p = steel(343, 4.4).bevel(FULL, 1.6, -1.8)
    door_frame(p, (2, 3, 13, 12), hole, INOX, 4.2, 344)
    p.fill((4, 14, 11, 14), IRON, 1)
    out.save(p, 'block/plunge_stove_front')
    out.save(lit_front(p, hole), 'block/plunge_stove_front_on')

    # chiller: a round guard in the front, frost creeping up from below; the fan turns behind it
    for on in (False, True):
        p = Paint(ENAMEL, 5.0).clouds(FULL, 0.9, 6, 3, 351).light(FULL, 0.8).bevel(FULL, 1.5, -2.2)
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 6.5)
                if d < 4.7:
                    p.put(x, y, None, 0)
                elif d < 5.8:
                    p.put(x, y, STEEL, 4.6 + (1.7 if x + y < 12 else -1.6 if x + y > 16 else 0))
        rnd = random.Random(352)
        for x in range(1, 15):
            h = 1 + (rnd.random() < 0.6) + (rnd.random() < 0.3) if on else 1
            for y in range(15 - h, 15):
                if p.mat[y][x] is not None:
                    p.put(x, y, ICE, (5.4 if on else 3.4) + rnd.uniform(-0.9, 1.4))
        p.put(13, 1, CYAN if on else INK, 7 if on else 4).put(12, 1, ENAMEL, 2.4)
        out.save(p, 'block/plunge_chiller_front' + ('_on' if on else ''))
    out.save(Paint(ENAMEL, 5.0).clouds(FULL, 0.9, 6, 3, 355).light(FULL, 0.8).bevel(FULL, 1.5, -2.2).bevel((3, 3, 12, 12), -1.2, 1.0), 'block/plunge_chiller_side')

    def fan(angle, on):
        p = Paint(SOOT, 3.0)
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 6.5
                d = math.hypot(dx, dy)
                a = (math.degrees(math.atan2(dy, dx)) - angle) % 120
                if d < 5.6 and a < 66:
                    p.put(x, y, ICE if on else STEEL, (3.0 if on else 3.6) + (2.0 if a < 20 else 0.6 if a < 42 else -0.8))
                if d < 1.6:
                    p.put(x, y, INOX, 6 if x + y < 14 else 4)
        return p.image()
    out.save(fan(20, False), 'block/plunge_chiller_fan')
    out.animate([fan(20 + i * 30, True) for i in range(4)], 'block/plunge_chiller_fan_on', frametime=1)

    p = Paint(ENAMEL, 5.0).clouds(FULL, 0.8, 5, 4, 353).bevel(FULL, 1.5, -2.2)
    for x in range(3, 13, 2):
        p.vline(x, 3, 12, -2.8).vline(x + 1, 3, 12, 0.9)
    out.save(p, 'block/plunge_chiller_top')


def plunge_thermometer():
    p = Paint(OAK)
    boards(p, FULL, OAK, 361, size=6, tone=5.0, vertical=True, seam=-1.4)
    out.save(p, 'block/plunge_thermometer_board')
    for heat in range(8):
        # 4x12 at (6, 2): white enamel, a glass tube, marks on the right
        p = Paint()
        p.fill((5, 1, 10, 14), TILE_WHITE, 6.4).bevel((5, 1, 10, 14), 0.8, -1.8)
        p.fill((7, 2, 8, 10), GLASS, 5.6).vline(7, 2, 10, 1.6)
        top = 9 - heat
        r, t = (BLUE, 4.6) if heat < 2 else (RED, 4.4)
        p.fill((7, top, 8, 10), r, t).vline(7, top, 10, 1.4)
        p.sprite(["bbbb", "bbbb", ".bb."], {'b': (r, t)}, 6, 11)
        p.add(6, 11, 1.2).add(7, 11, 3.2).add(6, 12, 0.8).add(9, 12, -1.6).add(8, 13, -1.6).add(7, 13, -0.8)
        for y in (2, 4, 6, 8):
            p.put(9, y, INK, 5)
        out.save(p, f'block/plunge_thermometer_{heat}')


def sawdust():
    for i in range(2):
        p = Paint(SAWDUST, 4.4).clouds(FULL, 1.3, 3, 3, 371 + i).grain(FULL, 0.4, 373 + i)
        rnd = random.Random(375 + i)
        for _ in range(9):  # curls of shavings
            x, y = rnd.randrange(16), rnd.randrange(16)
            flip = rnd.random() < 0.5
            for dx, dy, d in ((0, 0, 1.2), (1, 0, 2.0), (2, 1, 1.4), (2, 2, 0.4), (1, 2, -1.5), (0, 1, -0.8)):
                p.add((x + (2 - dx if flip else dx)) % 16, (y + dy) % 16, d)
        for _ in range(3):
            x, y = rnd.randrange(15), rnd.randrange(16)
            p.add(x, y, -2.6).add(x + 1, y, -1.6)
        out.save(p, f'block/sawdust_{i}')


# ================================================================================================ effect icons

DROP = """
..................
........##........
.......####.......
.......####.......
......######......
.....########.....
.....########.....
....##########....
...############...
...############...
...############...
...############...
...############...
....##########....
.....########.....
......######......""".split()
LOAF = """
..................
..........#####...
........########..
......###########.
.....############.
....#############.
...#############..
..##############..
..#############...
.#############....
.############.....
.###########......
.##########.......
.########.........
..######..........""".split()
CLOUD = """
..................
.......#####......
.....########.....
....##########....
...############...
.###############..
.################.
.################.
..##############..
...###########....""".split()
MINT = """
..................
............#####.
.........########.
.......##########.
......###########.
.....############.
....#############.
....############..
...#############..
...############...
...###########....
...##########.....
...########.......
..######..........
..###.............
.###..............
.##...............""".split()
HEART = """
..................
...####....####...
..######..######..
.################.
.################.
.################.
.################.
.################.
..##############..
...############...
....##########....
.....########.....
......######......
.......####.......
........##........""".split()
def axe_head(edge=2.6, back=13.4, wide=5.6, neck=1.9, lift=0.4):
    """The blade looks to the upper left, square to a handle that runs up to the right."""
    rows = []
    for y in range(18):
        row = ''
        for x in range(18):
            u, v = (x + y) / math.sqrt(2), (x - y) / math.sqrt(2) - lift
            w = neck + (wide - neck) * max(0.0, 1 - (u - edge) / 6.2) ** 1.4
            row += '#' if edge + 0.055 * v * v <= u <= back and abs(v) <= w else '.'
        rows.append(row)
    return rows


AXE_HEAD = axe_head()
ANCHOR = """
.......####.......
......##..##......
......##..##......
.......####.......
...############...
...############...
.......####.......
.......####.......
.......####.......
.##....####....##.
.###...####...###.
.####..####..####.
..####.####.####..
...############...
....##########....
......######......""".split()
WEIGHT = """
..................
......######......
.....########.....
....###....###....
....##......##....
....##......##....
....###....###....
...############...
..##############..
.################.
.################.
.################.
.################.
.################.
..##############..
...############...
....##########....""".split()
BOOT = """
..................
....#######.......
....#######.......
....#######.......
....#######.......
....#######.......
....########......
....##########....
....############..
....#############.
....#############.
....#############.
....#############.
..................""".split()
WING = """
....###...
..######..
.########.
#########.
..#######.
.########.
...######.
...######.
.....####.""".split()
GLOVE = """
..................
.......###........
....######.###....
....##########....
....#############.
....#############.
....#############.
....#############.
.##.#############.
.################.
.################.
..###############.
...#############..
....############..
.....#########....
.....#########....
.....#########....""".split()
PICK_HEAD = """
...#######........
..###########.....
...############...
......##########..
..........#######.
...........######.
............#####.
............#####.
.............####.
.............####.
.............####.
..............###.
..............##..""".split()
SHIELD = """
..................
..##############..
..##############..
..##############..
..##############..
..##############..
..##############..
..##############..
..##############..
..##############..
...############...
...############...
....##########....
.....########.....
......######......
........##........""".split()
CHESTPLATE = """
..................
..####......####..
.######....######.
.################.
.################.
.################.
.####.######.####.
..##.########.##..
.....########.....
....##########....
....##########....
....##########....
....##########....
....##########....
....##########....
.....########.....""".split()
TUB = """
.################.
.################.
.################.
..##############..
..##############..
..##############..
..##############..
...############...""".split()
FEATHER = """
..................
.............###..
...........######.
..........#######.
........#########.
.......#########..
......##########..
.....##########...
....##########....
....##########....
...##########.....
...#########......
..#########.......
..#######.........
.######...........
.###..............""".split()


def icon():
    return Paint(w=18, h=18)


def star(p, x, y, r, big=True):
    p.sprite(["..h..", "..H..", "hHHHh", "..H..", "..h.."] if big else [".h.", "hHh", ".h."], {'h': (r, 6.2), 'H': (r, 8)}, x, y)
    return p


def handle(p, x0, y0, n, wood, tone=4.6):
    """A stick going up to the right from (x0, y0)."""
    for i in range(n):
        x, y = x0 + i, y0 - i
        p.put(x, y - 1, wood, tone + 1.2).put(x + 1, y - 1, wood, tone - 0.8 if i < n - 1 else 1)
        p.put(x - 1, y, wood, 1.4).put(x, y, wood, tone - 1.6).put(x + 1, y, wood, 0.9)
    return p.put(x0, y0 + 1, wood, 0.8).put(x0 - 1, y0 + 1, wood, 1.0)


def save_icon(p, name):
    out.save(p, 'mob_effect/' + name)


MUD = ramp('#2c241c', '#4f4233', '#7a6751', '#a08b6e', '#c8b594')
KHAKI = ramp('#38351f', '#605b36', '#8f8852', '#b7af73', '#dcd6a0')
SKY = ramp('#17406b', '#22699b', '#3a9bcb', '#6dcbe8', '#cdf5fb')
MINTY = ramp('#0f4438', '#1b6e55', '#2f9f78', '#63cd9f', '#c4f5dc')
WILTED = ramp('#2b2612', '#4a431d', '#6f662c', '#968c46', '#c2b873')
BLOOD = ramp('#4d0a12', '#8a1220', '#c9232f', '#ee4b47', '#ffa394')
ASHEN = ramp('#33191f', '#5a323a', '#86505a', '#ad757a', '#d3a5a3')
GOLD = ramp('#5e3407', '#a0620d', '#dd9a1c', '#f9cd3f', '#fff3a6')
RUST = ramp('#331b12', '#5d3322', '#8d5236', '#b5764f', '#d9a47b')
SNOW = ramp('#3d6184', '#6d95b8', '#a5c9e2', '#d8eef8', '#ffffff')
CRUST = ramp('#4c260c', '#7d4415', '#b36b24', '#d99643', '#f6cb84')
LEATHER = ramp('#3b1d10', '#66351d', '#96532f', '#bf7646', '#e3a372')
DUSTY = ramp('#302a27', '#564c46', '#7f736a', '#a4978c', '#c9beb2')
SKIN = ramp('#5a2a2a', '#934c48', '#cb7d72', '#eeaa9b', '#ffdccf')
IVORY = ramp('#5d5a6b', '#8e8c9d', '#bfbfcd', '#e6e8ef', '#ffffff')


def effect_icons():
    # ---- mist hall: a clean drop, a fresh loaf, a mint leaf — and what bad steam makes of them
    p = icon().part(DROP, SKY, 4.6)
    p.sprite(["w", "w", "w", ".", "w"], {'w': (SKY, 8)}, 5, 8)
    save_icon(star(star(p, 12, 1, SNOW), 1, 3, SNOW, False), 'purity')
    p = icon().part(DROP, MUD, 4.4)
    # a crust of dirt creeps over it
    crust = ["........#.........", "..................", "..........##......", ".........##.......", "..................", "....##......##....", "....###......#....",
             ".....##....##.....", "...........###....", "...##.......##....", "...####...........", "....###...#.......", "........####......"]
    p.sprite(crust, {'#': (MUD, 1.6)}, 0, 3)
    for y, r in enumerate(crust):
        for x, c in enumerate(r):
            if c == '#' and (y == 0 or crust[y - 1][x] != '#') and p.mat[y + 2][x]:
                p.add(x, y + 3, 1.0)
    save_icon(p.sprite(["w", "w"], {'w': (MUD, 7)}, 6, 6), 'clogged_pores')

    p = icon().part(LOAF, CRUST, 4.6)
    for x, y in ((4, 9), (7, 6), (10, 3)):  # cuts in the crust
        p.sprite(["l...", "dl..", ".dl.", "..dl"], {'l': (CRUST, 7.6), 'd': (CRUST, 2.2)}, x, y)
    save_icon(p, 'satiety')
    p = icon().part(CLOUD, KHAKI, 5.0, 0, 0)
    wave = [".#.", "#..", ".#.", "..#", ".#.", "#.."]
    for x, y in ((2, 11), (7, 11), (12, 11)):
        p.sprite(wave, {'#': (KHAKI, 5.4)}, x + 1, y).sprite(wave, {'#': (KHAKI, 2.0)}, x + 2, y)
    save_icon(p, 'stuffiness')

    vein = [(2, 14), (3, 13), (4, 12), (5, 11), (6, 10), (7, 9), (8, 8), (9, 7), (10, 6), (11, 5), (12, 4), (13, 3), (14, 2)]
    twigs = [(6, 8), (6, 7), (9, 5), (9, 4), (8, 11), (9, 11), (11, 8), (12, 8), (12, 6), (13, 6)]
    p = icon().part(MINT, MINTY, 4.4)
    for x, y in vein:
        p.put(x, y, MINTY, 7.4).add(x + 1, y + 1, -0.8)
    for x, y in twigs:
        p.add(x, y, 1.7)
    p.part(["###", "###", "###"], SKY, 6.6, 12, 11, edge=2.4).put(13, 12, SKY, 8)
    save_icon(p, 'cleansing')
    p = icon().part(MINT, WILTED, 4.2)
    for x, y in vein:
        p.put(x, y, WILTED, 1.4)
    for bx, by in ((6, 6), (10, 9)):  # holes eaten into the leaf
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            p.put(bx + dx, by + dy, None, 0)
        for dx, dy in ((-1, 0), (-1, 1), (2, 0), (2, 1), (0, -1), (1, -1), (0, 2), (1, 2)):
            if p.mat[by + dy][bx + dx]:
                p.put(bx + dx, by + dy, WILTED, 0.8)
    for x, y, n in ((12, 11, 4), (15, 8, 3)):  # poison drips
        p.part(["##"] * n, LEAF, 6.4, x, y, edge=3.4)
    save_icon(p, 'toxins')

    # ---- steam lodge: a hooped heart, an axe, an anchor
    p = icon().part(HEART, BLOOD, 4.8)
    p.sprite(["ww", "w."], {'w': (BLOOD, 8)}, 4, 3)
    p.fill((1, 7, 16, 9), None, 0)
    p.part(["################", "################", ".##############."], BRASS, 5.2, 1, 7, edge=2.6)
    p.put(8, 8, BRASS, 8).put(9, 8, BRASS, 7)
    save_icon(p, 'fortitude')
    p = icon().part(HEART, ASHEN, 4.6)
    p.sprite(["....#.", "...##.", "..##..", ".###..", "..###.", "...##.", "..##..", ".##...", "..#..."], {'#': None}, 6, 2)
    for x, y in ((9, 2), (8, 3), (7, 4), (6, 5), (7, 6), (8, 7), (7, 8), (6, 9), (7, 10)):
        if p.mat[y][x]:
            p.put(x, y, ASHEN, 0.6)
    save_icon(p.sprite(["w"], {'w': (ASHEN, 7)}, 4, 3), 'frailty')

    p = icon()
    handle(p, 2, 15, 12, OAK, 5.0)
    p.part(AXE_HEAD, INOX, 5.0, 1, 0, edge=0.8)
    for y in range(18):  # the ground edge shines
        for x in range(18):
            if p.mat[y][x] is INOX and 2.6 <= (x - 1 + y) / math.sqrt(2) - 0.055 * ((x - 1 - y) / math.sqrt(2) - 0.4) ** 2 < 4.1:
                p.put(x, y, INOX, 8 if x + y < 9 else 6.6)
    save_icon(star(p, 13, 11, GOLD, False), 'prowess')
    p = icon()
    handle(p, 2, 15, 4, RUST, 4.4)
    p.part(AXE_HEAD, DUSTY, 4.0, 1, 0, edge=0.7)
    for x, y in ((2, 5), (5, 2), (5, 3), (3, 8), (9, 0)):  # chips in the edge
        p.put(x, y, None, 0)
    p.sprite(["r.r", ".rr", "r.."], {'r': (RUST, 5)}, 6, 5).sprite(["r"], {'r': (RUST, 5.4)}, 9, 8)
    p.part(["###", ".##"], RUST, 4.6, 9, 10, edge=2.2)  # the rest of the handle dangles from the eye
    for x, y in ((7, 13), (12, 14), (9, 15)):
        p.put(x, y, RUST, 5)
    save_icon(p, 'limpness')

    p = icon().part(ANCHOR, INOX, 4.6, edge=0.4)
    p.vline(8, 4, 13, 1.2)
    save_icon(p, 'steadfastness')
    p = icon()
    broken = [r if y != 8 else ".................." for y, r in enumerate(ANCHOR)]
    broken[7] = "........##........"
    broken[9] = ".##.....###....##."
    p.part(broken[:9], RUST, 4.6, 1, 0).part(broken[9:], RUST, 4.4, 0, 10)
    save_icon(p, 'unsteadiness')

    # ---- ember room: a winged boot against a dead weight, hands, picks
    p = icon().part(BOOT, LEATHER, 5.0, 0, 3)
    p.hline(5, 9, 6, -1.4).hline(5, 15, 14, -1.0)
    p.part(WING, IVORY, 6.0, 0, 0, edge=2.6)
    for x, y in ((4, 3), (3, 3), (5, 5), (4, 5), (6, 7), (5, 7)):
        p.add(x, y, -1.6)
    save_icon(p, 'lightness')
    p = icon().part(WEIGHT, STEEL, 4.6)
    p.sprite(["ww", "w."], {'w': (STEEL, 8)}, 4, 10)
    save_icon(p.sprite([".#..###", "##..#..", ".#..###", ".#..#.#", ".#..###"], {'#': (DUSTY, 7)}, 5, 10), 'heaviness')

    def glove(r, tone, y0=0):
        g = icon().part(GLOVE, r, tone, 0, y0)
        for x in (7, 10, 13):
            g.vline(x, y0 + 3, y0 + 8, -2.4)
        return g.hline(5, 13, y0 + 14, -1.8)
    p = glove(LEATHER, 5.2)
    p.fill((5, 14, 13, 16), None, 0).part(["#########", "#########", "#########"], BRASS, 5.4, 5, 14, edge=2.2)
    for y, x0, n in ((3, 0, 3), (6, 0, 3), (12, 0, 2), (15, 0, 4)):  # it is moving
        for i in range(n):
            p.put(x0 + i, y, SNOW, 7 - i)
    save_icon(p, 'quick_hands')
    p = glove(DUSTY, 4.6)
    for y in range(9, 14):  # a bandage around the palm
        for x in range(18):
            if p.mat[y][x]:
                rim = not p.mat[y][x - 1] or x == 17 or not p.mat[y][x + 1]
                p.put(x, y, IVORY, 2.4 if rim else (7.2, 5.6, 6.8, 5.4, 6.2)[y - 9] - 0.12 * x)
    p.sprite([".r.", "rrr", ".r."], {'r': (RED, 5.4)}, 8, 10)
    p.sprite(["w.", "ww", ".w"], {'w': (IVORY, 6)}, 15, 12)  # its loose end
    save_icon(p, 'clumsiness')

    p = icon()
    handle(p, 2, 15, 11, OAK, 5.0)
    p.part(PICK_HEAD, GOLD, 4.8, 0, 0, edge=0.8)
    save_icon(star(p, 1, 5, GOLD, False), 'knack')
    p = icon()
    handle(p, 2, 15, 6, RUST, 4.4)
    p.part(PICK_HEAD, DUSTY, 4.4, 0, 0, edge=0.7)
    for x, y in ((8, 1), (8, 2), (9, 2), (9, 3), (8, 0), (7, 1)):
        p.put(x, y, None, 0)
    for x, y in ((8, 7), (10, 9), (11, 7), (13, 14)):
        p.put(x, y, DUSTY, 5)
    save_icon(p, 'fumbling')

    # ---- cold plunge: frosted armour, a shield of ice, a snowflake
    p = icon().part(CHESTPLATE, INOX, 4.6, edge=0.2)
    p.vline(8, 7, 14, -1.0).vline(9, 7, 14, 0.8).hline(5, 12, 11, -1.2)
    for x, y, t in ((2, 2, 7), (3, 1, 8), (4, 2, 6), (13, 1, 8), (14, 2, 7), (15, 3, 6), (5, 9, 7), (6, 10, 8), (11, 13, 7), (12, 12, 6), (5, 13, 6)):
        p.put(x, y, SNOW, t)
    save_icon(star(p, 12, 7, SNOW, False), 'tempering')
    p = icon().part(SHIELD, SKY, 5.0)
    for i in range(6):  # facets
        p.add(4 + i, 9 - i, 2.2).add(5 + i, 9 - i, 1.0).add(8 + i, 12 - i, 1.6)
    p.vline(9, 2, 12, 0.7).hline(3, 14, 6, -0.8)
    save_icon(p.sprite(["ww", "w."], {'w': (SKY, 8)}, 4, 3), 'hardiness')
    flake = set()
    for d in range(9):
        flake |= {(d, 0), (0, d)}
    for d in range(7):
        flake.add((d, d))
    flake |= {(1, 6), (2, 7), (6, 1), (7, 2), (1, 3), (3, 1), (5, 3), (6, 3), (3, 5), (3, 6)}
    flake = {(8 + sx * x, 8 + sy * y) for x, y in flake for sx in (1, -1) for sy in (1, -1)}
    p = icon()
    for x, y in flake:
        for dx, dy in ((1, 0), (0, 1), (-1, 0), (0, -1)):  # a thin rim makes it read on any background
            if (x + dx, y + dy) not in flake:
                p.put(x + dx, y + dy, SNOW, 0.6)
    for x, y in flake:
        d = max(abs(x - 8), abs(y - 8))
        p.put(x, y, SNOW, 8 if d < 2 else 7.0 - 0.14 * (x + y - 16) - 0.12 * d)
    save_icon(p, 'frostproof')

    # ---- hot plunge: a steaming tub, a cat's paw, a feather
    p = icon().part(TUB, OAK, 5.4, 0, 9)
    for x in (5, 9, 13):
        p.vline(x, 12, 15, -1.8)
    p.fill((2, 10, 15, 11), WATER, 5.6).hline(2, 15, 10, 1.6).put(5, 11, WATER, 8).put(6, 11, WATER, 8).put(11, 11, WATER, 7.6)
    p.fill((2, 13, 15, 13), STEEL, 5).put(3, 13, STEEL, 8)
    curl = ["..#", ".#.", "#..", "#..", ".#.", "..#", "..#", ".#."]
    for x, y in ((3, 1), (8, 0), (13, 1)):
        p.sprite(curl, {'#': (IVORY, 7.4)}, x, y).sprite(curl, {'#': (IVORY, 3.2)}, x + 1, y)
    save_icon(p, 'bliss')
    p = icon()
    p.part(["...####...", ".########.", "##########", "##########", "##########", "##########", ".###..###."], SKIN, 5.6, 4, 10, edge=1.4)
    p.put(7, 12, SKIN, 8).put(8, 12, SKIN, 7.4).put(6, 13, SKIN, 7.4)
    for x, y in ((0, 6), (4, 1), (10, 1), (14, 6)):
        p.part([".##.", "####", "####", "####", ".##."], SKIN, 6.0, x, y, edge=1.6).put(x + 1, y + 1, SKIN, 8)
    save_icon(p, 'suppleness')
    p = icon().part(FEATHER, IVORY, 5.8)
    for i in range(14):  # the quill
        p.put(2 + i, 15 - i, IVORY, 2.4).add(3 + i, 15 - i, -0.8)
    for x, y in ((6, 8), (5, 9), (9, 5), (10, 10), (11, 9), (12, 6)):  # notches in the vane
        p.add(x, y, -1.8)
    p.put(1, 16, IVORY, 1.6).put(0, 17, IVORY, 1.0)
    save_icon(p, 'featherlight')


# ================================================================================================ items

def vessels():
    """Water barrel and basins: staves outside, wet wood inside, hammered copper; hoops; the leaves of a broom."""
    # staves run over the whole width of 16, the barrel shows the middle 14 and the basin as well
    p = Paint(OAK)
    boards(p, FULL, OAK, 411, size=3, tone=4.6, vertical=True, spread=0.9, seam=-2.4)
    p.hline(0, 15, 0, 1.0).hline(0, 15, 15, -1.2).push((0, 12, 15, 15), -0.5)
    out.save(p, 'block/water_barrel_side')
    p = Paint(BIRCH)
    boards(p, FULL, BIRCH, 412, size=3, tone=4.6, vertical=True, spread=0.8, seam=-2.2)
    p.hline(0, 15, 15, -1.3).hline(0, 15, 14, -0.5)
    out.save(p, 'block/wooden_basin_side')
    for name, wood, seed, t in (('water_barrel_inside', OAK, 413, 2.6), ('wooden_basin_inside', BIRCH, 414, 3.0)):
        p = Paint(wood)
        boards(p, FULL, wood, seed, size=3, tone=t, vertical=True, spread=0.5, seam=-1.2, amp=0.5)
        for y in range(16):  # darker towards the bottom
            p.hline(0, 15, y, 0.9 - 0.12 * y)
        out.save(p, 'block/' + name)
    for name, wood, seed in (('water_barrel_rim', OAK, 415), ('wooden_basin_rim', BIRCH, 416)):
        p = Paint(wood, 6.0).clouds(FULL, 0.9, 2, 2, seed)
        rnd = random.Random(seed)
        for x in range(0, 16, 3):  # joints of the staves, seen from above
            p.vline(x + 2, 0, 2, -1.7).vline(x + 2, 13, 15, -1.7)
            p.hline(0, 2, x + 2, -1.7).hline(13, 15, x + 2, -1.7)
        for _ in range(14):
            p.add(rnd.randrange(16), rnd.randrange(16), -0.8)
        p.light(FULL, 0.5)
        out.save(p, 'block/' + name)

    # hoops, two rows each: iron with rivets, brass; below them the flat of the hoop
    p = Paint(IRON, 5.0)
    for y, metal, t in ((0, IRON, 6.0), (4, BRASS, 5.0), (8, COPPER, 5.0)):
        p.fill((0, y, 15, y + 3), metal, t).clouds((0, y, 15, y + 3), 0.6, 4, 2, 417 + y)
        p.hline(0, 15, y, 1.0).hline(0, 15, y + 1, -0.9)
        for x in (3, 12):
            p.add(x, y, 1.6).add(x + 1, y + 1, -1.0)
    out.save(p, 'block/vessel_hoops')

    # hammered copper: round dents, each with a light and a dark side
    for name, t, seed in (('copper_basin_side', 4.6, 421), ('copper_basin_inside', 5.0, 422)):
        p = Paint(COPPER, t).clouds(FULL, 0.8, 5, 4, seed)
        for row in range(4):
            for col in range(4):
                x, y = col * 4 + (2 if row % 2 else 0), row * 4
                for dx, dy, d in ((1, 0, -0.7), (2, 0, -0.7), (0, 1, -0.7), (0, 2, -0.3), (1, 1, -0.2), (2, 2, 0.9), (1, 2, 0.6), (2, 1, 0.5), (3, 2, 0.5)):
                    p.add((x + dx) % 16, y + dy, d)
        if name.endswith('side'):
            p.light(FULL, 0.5)
        else:
            p.light(FULL, -0.6)
        out.save(p, 'block/' + name)

    # the stick of a broom (left half) and the red cord around it (right half)
    p = Paint(OAK, 5.4).clouds(FULL, 0.7, 1.5, 6, 425)
    p.vline(0, 0, 15, 1.4).vline(2, 0, 15, -1.0)
    p.fill((8, 0, 15, 15), RED, 4.6)
    for y in range(16):
        p.hline(8, 15, y, 1.2 if y % 2 == 0 else -1.0)
    out.save(p, 'block/broom_stick')

    # a bunch of birch leaves, seen from the side: tied at the top, wide and ragged below
    p = Paint()
    bunch = """
......####......
.....######.....
....########....
...##########...
..############..
.##############.
.##############.
################
.##############.
################
.#############..
..############..
.####.#####.##..
..##..####...#..
...#...##.......
.......#........""".split()
    p.part(bunch, LEAF, 4.0, 0, 0, edge=1.4)
    rnd = random.Random(431)
    for _ in range(34):
        x, y = rnd.randrange(1, 14), rnd.randrange(1, 13)
        if p.mat[y][x] is LEAF and p.mat[y + 1][x + 1] is LEAF:
            p.add(x, y, 1.9).add(x + 1, y, 0.9).add(x + 1, y + 1, -1.7).add(x, y + 1, -0.8)
    for x, y in ((6, 6), (9, 8), (4, 9), (11, 5), (7, 11)):  # holes between the leaves
        p.put(x, y, LEAF, 0.6)
    out.save(p, 'block/broom_leaves')


def puffs():
    """Smoke and steam for the air of a room: lumpy clouds that fade towards their edge, white; the game gives them their colour."""
    for name, seed in (('smoke', 500), ('steam', 520)):
        for i in range(4):
            rnd = random.Random(seed + i)
            im = Image.new('RGBA', (16, 16), (255, 255, 255, 0))
            lumps = [(7.5 + rnd.uniform(-2.4, 2.4), 7.5 + rnd.uniform(-2.4, 2.4), rnd.uniform(3.4, 5.4)) for _ in range(6)]
            for y in range(16):
                for x in range(16):
                    depth = max(r - math.hypot(x - cx, y - cy) for cx, cy, r in lumps)
                    depth = min(depth, 7.9 - math.hypot(x - 7.5, y - 7.5))
                    if depth <= 0:
                        continue
                    a = next(a for least, a in ((4.2, 255), (3.4, 215), (2.6, 170), (1.8, 125), (1.0, 80), (0, 38)) if depth > least or not least)
                    top = max(r - math.hypot(x - cx + 1, y - cy + 1) for cx, cy, r in lumps)
                    v = 255 if depth - top > 0.35 else 222 if depth - top < -0.35 else 240  # light from the top left
                    im.putpixel((x, y), (v, v, v, a))
            out.save(im, f'particle/{name}_{i}')


# Letters of the font bathhouse:pictograms, in the order of the enum Pictogram: '#' takes the colour of the text, '+' a darker shade of it.
PICTOGRAMS = '''
...##...  ...#....  ...##...  ###.####  ....#...  ........  ..#..#..  ...++...
..#..#..  ...##...  ..####..  ###.####  ...##...  ...##...  .....#..  ....++..
..#..#..  ..###...  .######.  ........  ..###.#.  ..####..  ..#.....  ...++...
..#+.#..  ..####..  .#######  ####.###  .####.##  ..###+..  ...##...  .######.
..#+.#..  .######.  ########  ####.###  .#######  .##+###.  ..####..  ..####..
.#.++.#.  .#+####.  +######+  ........  ###++###  ###+####  .#####+.  ..####+.
.#++++#.  .##++##.  .+++++..  ##.#####  ##+..+##  ####+##+  #####+++  ..####+.
..####..  ..####..  ........  ##.#####  .##..##.  .++..++.  ........  ..####+.

######..  ########  ..####..  ...##...  .##.##..  ......##  ..####..  ...##...
#+++##..  #++##++#  .#....#.  ..####..  #######.  .....##.  .#####..  ...##...
#+++###.  #++##++#  #..#...#  ..####..  .#####..  ....##..  .#####.#  ########
#+++###.  ########  #..#...#  ...##...  #######.  .####...  .#######  .######.
#++#.##.  #++##++#  #..###.#  .######.  .#####..  ######..  .######.  ..####..
#+++###.  #++##++#  #......#  ########  ..###...  #####+..  .#####..  .######.
#+++###.  ########  .#....#.  #######+  ...+....  .###+...  ..####..  .##..##.
######..  ........  ..####..  ........  ...+....  ........  .+++++..  .#....#.

........  ........  ........  .######.  ..##....  ........  ...#....  ...##...
......##  ##...##.  ...#....  ########  .####...  ........  .#.#.#..  ..####..
.....##.  .##.##..  ...##...  #..##..#  ##++##..  ########  ..###...  .######.
#...##..  ..###...  ######..  #..##..#  .####...  ++++++++  #######.  ########
##.##...  ..###...  #######.  ########  ..##....  .#....#.  ..###...  .#++++#.
.###....  .##.##..  ######..  .##..##.  ...+.+..  .#++++#.  .#.#.#..  .#+##+#.
..#.....  ##...##.  ...##...  .######.  ...++...  .#....#.  ...#....  .#+##+#.
........  ........  ...#....  .#.##.#.  ...+....  .#....#.  ........  .######.

....##..  .######.  ........  #######.
...##...  ##++++##  ........  .+...+..
..##....  #+####+#  ........  ..+++...
.#####..  #+#++#+#  .##.....  ...+....
...##...  #+#++#+#  ####....  ...#....
..##....  #+####+#  ####....  ..+#+...
.##.....  ##++++##  .##.....  .+###+..
.#......  .######.  ........  #######.
'''


def pictograms():
    """Small pictures between the words: on the labels of the clues and on the bath board."""
    rows = [block.splitlines() for block in PICTOGRAMS.strip('\n').split('\n\n')]
    im = Image.new('RGBA', (64, 8 * len(rows)), (255, 255, 255, 0))
    for i, row in enumerate(rows):
        assert len(row) == 8, (i, len(row))
        for y, line in enumerate(row):
            for j, glyph in enumerate(line.split('  ')):
                assert len(glyph) == 8, (i, j, y, glyph)
                for x, c in enumerate(glyph):
                    if c != '.':
                        v = 255 if c == '#' else 168
                        im.putpixel((8 * j + x, 8 * i + y), (v, v, v, 255))
    out.save(im, 'font/pictograms')


def items():
    # ---- ladle: a wooden scoop on a long handle; cold water, hot water
    scoop = """
................
................
................
................
................
................
................
.##########.....
.##########.....
.##########.....
.##########.....
.##########.....
..########......
..########......
...######.......""".split()
    for name, water in (('ladle', None), ('ladle_filled', WATER), ('ladle_hot', AMBER)):
        p = Paint()
        for i in range(7):  # the handle
            x, y = 9 + i, 8 - i
            p.put(x, y, OAK, 5.6).put(x, y - 1, OAK, 7.0 if i < 6 else 3).put(x + 1, y, OAK, 2.0)
        p.part(scoop, OAK, 5.0, edge=1.0)
        for x in (4, 7):
            p.vline(x, 10, 13, -1.5)
        p.hline(2, 9, 11, 0).sprite(["ssssssss"], {'s': (STEEL, 5.4)}, 2, 11).put(2, 11, STEEL, 7.6).put(9, 11, STEEL, 3)
        p.fill((2, 8, 9, 9), OAK, 1.6).hline(2, 9, 9, 0.8)
        if water:
            r = WATER if name == 'ladle_filled' else SKY
            p.fill((2, 8, 9, 9), r, 5.2).hline(2, 9, 8, 1.2)
            p.put(4, 8, r, 8).put(5, 8, r, 7.6).put(8, 9, r, 7)
        if name == 'ladle_hot':
            curl = [".#", "#.", "#.", ".#", ".#", "#."]
            for x, y in ((2, 1), (6, 2)):
                p.sprite(curl, {'#': (IVORY, 7.6)}, x, y).sprite(curl, {'#': (IVORY, 4.4)}, x + 1, y)
        out.save(p, 'item/' + name)
    # what one sees in it when it is in the hand: cold water above, hot below
    p = Paint(WATER, 5.0)
    for y, r, t in ((0, WATER, 5.2), (8, SKY, 6.0)):
        p.fill((0, y, 15, y + 7), r, t).clouds((0, y, 15, y + 7), 1.2, 3, 2, 611 + y)
        for x, dy, n in ((1, 2, 3), (4, 5, 2), (5, 1, 1), (2, 6, 1)):
            p.hline(x, x + n - 1, y + dy, 1.8)
    out.save(p, 'item/ladle_water')

    # ---- the bath board: a slate with three lines of chalk on it
    p = Paint()
    p.plate((0, 2, 15, 13), OAK, 5.2, 1.3, -1.6, seed=621)
    p.fill((1, 3, 14, 11), SLATE, 4.0).clouds((1, 3, 14, 11), 0.7, 5, 2, 622).hline(1, 14, 3, -1.4).vline(1, 3, 11, -0.9)
    p.hline(0, 15, 12, 1.0).hline(0, 15, 13, -0.6)
    for y, words, tone in ((5, ((4, 11),), 7.4), (7, ((3, 6), (10, 12)), 6.4), (9, ((3, 5), (7, 8), (11, 12)), 6.0)):
        for x0, x1 in words:
            for x in range(x0, x1 + 1):
                p.put(x, y, IVORY, tone)
    p.put(10, 7, AMBER, 6.6).put(11, 7, AMBER, 6.6).put(12, 7, AMBER, 6.2).put(11, 9, GREEN, 6.4).put(12, 9, GREEN, 6.0)
    p.put(3, 11, IVORY, 7.6).put(4, 11, IVORY, 7.0).put(3, 12, OAK, 3.4).put(4, 12, OAK, 3.4)
    p.put(11, 11, FELT, 5.4).put(12, 11, FELT, 4.8).put(11, 12, OAK, 3.4).put(12, 12, OAK, 3.4)
    out.save(p, 'item/bath_board')

    # ---- broom: a bundle of birch twigs, leaves pointing up
    p = Paint()
    handle(p, 2, 14, 6, OAK, 4.8)
    bundle = """
.........####...
.......#######..
......#########.
.....##########.
.....##########.
....###########.
....###########.
....##########..
....#########...
.....#######....
......####......""".split()
    p.part(bundle, LEAF, 4.2, 0, 0, edge=1.0)
    rnd = random.Random(401)
    for _ in range(13):  # single leaves
        x, y = rnd.randrange(5, 13), rnd.randrange(1, 9)
        if p.mat[y][x] is LEAF and p.mat[y + 1][x + 1] is LEAF:
            p.add(x, y, 2.0).add(x + 1, y, 1.0).add(x + 1, y + 1, -1.6).add(x, y + 1, -0.8)
    for x, y in ((8, 0), (13, 0), (15, 3), (15, 6), (3, 4), (12, 9), (3, 7)):  # and some that stick out
        p.put(x, y, LEAF, 3.0)
    p.sprite(["r..", "Rr.", ".Rr"], {'r': (RED, 6), 'R': (RED, 4)}, 5, 8)
    dry = p.copy()
    for x, y in ((6, 3), (10, 1), (13, 4), (8, 6), (11, 7)):  # drops of water on a soaked one
        p.put(x, y, WATER, 7.4).put(x, y + 1, WATER, 4.6)
    out.save(p, 'item/bath_broom_soaked')
    for y in range(16):
        for x in range(16):
            if dry.mat[y][x] is LEAF:
                dry.put(x, y, DRY_LEAF, dry.tone[y][x])
    for x, y in ((8, 0), (15, 6), (12, 9)):  # some have fallen off
        dry.put(x, y, None, 0)
    out.save(dry, 'item/bath_broom')

    # ---- mitt: coarse weave, a bright cuff
    p = Paint()
    mitt = """
.....######.....
....########....
...##########...
...##########...
...##########...
...##########...
.#.##########...
####.########...
#############...
#############...
.############...
..###########...
...##########...""".split()
    mitt[7] = "#############..."
    mitt[6] = ".############..."
    p.part(mitt, WOOL, 5.2, 0, 0, edge=1.4)
    for y in range(13):  # the weave
        for x in range(13):
            if p.mat[y][x] is WOOL and p.tone[y][x] > 2.4 and (x + y) % 2 == 0:
                p.add(x, y, -0.9)
    for x, y in ((3, 6), (3, 7), (4, 5)):
        p.add(x, y, -1.4)
    p.part(["##########", "##########", "##########"], RED, 4.8, 3, 12, edge=1.8)
    p.hline(4, 11, 13, 1.0)
    for x in (5, 8, 11):
        p.put(x, 13, TILE_WHITE, 7)
    out.save(p, 'item/scrub_mitt')

    # ---- hand thermometer: a glass tube on a board, as they hang in every bath; the column shows the last reading
    board = """
................
.....######.....
.....#oOOd#.....
.....#OGgD#.....
.....#OGgk#.....
.....#OGgD#.....
.....#OGgk#.....
.....#OGgD#.....
.....#OGgk#.....
.....#OGgD#.....
.....#OGgk#.....
.....#brrb#.....
.....#Rhrs#.....
.....#rrrs#.....
.....#drsd#.....
......####......""".split()
    for i, (red, t) in enumerate(((WATER, 5.2), (WATER, 5.6), (RED, 4.8), (RED, 5.2), (EMBER, 6.2))):
        legend = {'#': (OAK, 1.4), 'o': (OAK, 7.6), 'O': (OAK, 6.4), 'D': (OAK, 4.6), 'd': (OAK, 3.6), 'k': (INK, 3.0), 'G': (GLASS, 8.4), 'g': (GLASS, 7.0),
                  'b': (OAK, 4.4), 'r': (red, t), 'R': (red, t + 1.0), 'h': (red, t + 2.6), 's': (red, t - 1.8)}
        p = Paint().sprite(board, legend)
        for y in range(11 - 2 * i - 1, 11):  # the column
            p.put(7, y, red, t + 0.8).put(8, y, red, t - 0.8)
        out.save(p, f'item/hand_thermometer_{i}')


DRY_LEAF = ramp('#3a3516', '#57501f', '#7a6f2e', '#9c8f45', '#c4b76c')
THERMO = ramp('#4a2e1d', '#6b4329', '#8c5b38', '#a9744a', '#c69263')  # heat-treated ash
POOL = ramp('#1f5068', '#2b6d86', '#3c8ca3', '#5caabb', '#9dcfd4')  # glazed mosaic
TILE_WHITE = ramp('#8c9396', '#aeb5b6', '#cdd2d1', '#e3e6e3', '#f8f8f4')


if __name__ == '__main__':
    for d in ('block', 'item', 'mob_effect', 'particle', 'font'):
        shutil.rmtree(os.path.join(ROOT, d), ignore_errors=True)
    stove_sides()
    fireboxes()
    heating_element()
    rocks()
    fittings()
    ash_pits()
    closed_heaters()
    open_heater()
    boiler()
    water_tank()
    flues()
    fuel_tunnels()
    cladding()
    steam_generator()
    warm_lounger()
    bath_gauge()
    gauge_lamp()
    bath_board()
    smoke_vent()
    plunge_walls()
    plunge_machines()
    plunge_thermometer()
    sawdust()
    vessels()
    puffs()
    pictograms()
    items()
    effect_icons()
    print(len(out.names), 'textures written to', os.path.normpath(ROOT))
