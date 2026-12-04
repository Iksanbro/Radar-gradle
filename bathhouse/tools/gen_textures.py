#!/usr/bin/env python3
"""Draws all of the mod's textures as deliberate pixel art (see pixelkit.py for the style rules).

Run from the mod root:  python3 tools/gen_textures.py      (needs Pillow)
"""
import json
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixelkit import *  # noqa: E402,F401,F403

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'bathhouse', 'textures')
FRAMES = 4


def save(t, path):
    t.save(ROOT, path)


def save_animated(make, path, frametime=3):
    """make(frame) -> Tex; writes a vertical strip plus .mcmeta."""
    strip = Tex(16, 16 * FRAMES)
    for f in range(FRAMES):
        strip.paste(make(f), 0, 16 * f)
    save(strip, path)
    with open(os.path.join(ROOT, path + '.png.mcmeta'), 'w') as fh:
        json.dump({'animation': {'frametime': frametime, 'interpolate': False}}, fh)


# =====================================================================================================  metal bodies

def metal_side(r, seed, bands=(4, 11), rivets=True):
    t = Tex()
    brushed(t, r, 1, 1, 14, 14, seed)
    t.frame(0, 0, 15, 15, r[0])
    t.bevel(1, 1, 14, 14, r[4], r[1])
    for y in bands:
        t.hline(2, 13, y, r[1])
        t.hline(2, 13, y + 1, r[4])
    if rivets:
        for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
            t.rivet(x, y, r)
    return t


def hotplate_top(r, seed):
    t = Tex()
    brushed(t, r, 1, 1, 14, 14, seed, base=2)
    t.frame(0, 0, 15, 15, r[0])
    t.bevel(1, 1, 14, 14, r[3], r[1])
    disc(t, 7.5, 7.5, 5.4, r[1])
    disc(t, 7.5, 7.5, 4.6, r[2])
    ring(t, 7.5, 7.5, 5.0, r[0], 4)
    disc(t, 7.5, 7.5, 2.2, r[1])
    ring(t, 7.5, 7.5, 3.6, r[3], 5)
    t.px(5, 5, r[4]); t.px(6, 4, r[4]); t.px(4, 6, r[4])
    t.px(7, 7, r[3]); t.px(8, 8, r[0])
    return t


def door(t, x0, y0, x1, y1, frame_r, lit, frame=0, slots=True, handle=True):
    """A firebox door with a grated window; lit doors glow."""
    t.panel(x0, y0, x1, y1, frame_r, base=2)
    wx0, wy0, wx1, wy1 = x0 + 2, y0 + 2, x1 - 2, y1 - 2
    if lit:
        fire(t, wx0, wy0, wx1 - wx0 + 1, wy1 - wy0 + 1, frame, dark=FIRE[0])
    else:
        t.rect(wx0, wy0, wx1, wy1, DARK_IRON[0])
        t.hline(wx0, wx1, wy1, DARK_IRON[2])
        t.px(wx0 + 1, wy1, ASH[2]); t.px(wx1 - 1, wy1, ASH[1])
    if slots:
        for x in range(wx0 + 1, wx1, 2):
            t.vline(x, wy0, wy1, frame_r[1] if not lit else frame_r[2])
            t.px(x, wy0, frame_r[3])
    if handle:
        t.px(x1, (y0 + y1) // 2, frame_r[5])
        t.px(x1 + 1, (y0 + y1) // 2, frame_r[3])
        t.px(x1 + 1, (y0 + y1) // 2 + 1, frame_r[1])
    if lit:  # warm light spilling on the frame
        for x in range(x0, x1 + 1):
            c = t.get(x, y1)
            t.px(x, y1, blend(c, FIRE[3], 0.35))


# =====================================================================================================  fireboxes

def steel_firebox():
    save(metal_side(STEEL, 201), 'block/steel_firebox_side')
    save(hotplate_top(STEEL, 202), 'block/steel_firebox_top')

    def front(lit, f=0):
        t = metal_side(STEEL, 203, bands=(), rivets=True)
        t.panel(5, 2, 10, 4, AMBER, base=3)  # brass maker's plate
        t.hline(6, 9, 3, AMBER[1])
        door(t, 3, 6, 12, 14, IRON, lit, f)
        return t
    save(front(False), 'block/steel_firebox_front')
    save_animated(lambda f: front(True, f), 'block/steel_firebox_front_on')


def cast_iron_firebox():
    r = DARK_IRON

    def body(seed):
        t = Tex()
        t.rect(0, 0, 15, 15, r[2])
        t.frame(0, 0, 15, 15, r[0])
        t.bevel(1, 1, 14, 14, r[4], r[1])
        for y in (3, 7, 11):  # cast ribs
            t.hline(2, 13, y, r[4])
            t.hline(2, 13, y + 1, r[1])
        t.speckle(2, 2, 13, 13, [r[3], r[1]], 14, seed)
        return t
    side = body(211)
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        t2 = side
        t2.px(x, y, r[5]); t2.px(x + 1, y + 1, r[0])
    save(side, 'block/cast_iron_firebox_side')
    top = hotplate_top(r, 212)
    t = top
    for (x, y) in ((1, 1), (13, 1), (1, 13), (13, 13)):
        t.px(x, y, r[4])
    save(top, 'block/cast_iron_firebox_top')

    def front(lit, f=0):
        t = Tex()
        t.rect(0, 0, 15, 15, r[2])
        t.frame(0, 0, 15, 15, r[0])
        t.bevel(1, 1, 14, 14, r[4], r[1])
        # ornamental arched door
        arch = [
            "....######....",
            "..##oooooo##..",
            ".#oo......oo#.",
            ".#o........o#.",
            "#o..........o#",
            "#o..........o#",
            "#o..........o#",
            "#o..........o#",
            "#o..........o#",
            "#o..........o#",
            "#oooooooooooo#",
            "##############",
        ]
        t.sprite(arch, {'#': r[0], 'o': r[4]}, 1, 3)
        inside = [(x, y) for y, row in enumerate(arch) for x, ch in enumerate(row) if ch == '.' and 2 <= y <= 9
                  and 0 < x < len(row) - 1 and row[:x].count('#') + row[:x].count('o') > 0 and '#' in row[x:]]
        win = Tex()
        if lit:
            fire(win, 0, 0, 16, 16, f, dark=FIRE[0])
        for (x, y) in inside:
            t.px(1 + x, 3 + y, win.get(x + 1, y + 6) if lit else (DARK_IRON[0] if y < 8 else DARK_IRON[1]))
        for x in (5, 8, 11):  # grill bars
            for y in range(6, 13):
                if t.get(x, y)[:3] != r[0][:3] and t.get(x, y)[:3] != r[4][:3]:
                    t.px(x, y, r[3] if not lit else r[4])
        t.px(13, 9, AMBER[4]); t.px(13, 10, AMBER[2])  # brass latch
        if lit:
            for x in range(2, 14):
                t.px(x, 14, blend(t.get(x, 14), FIRE[3], 0.3))
        return t
    save(front(False), 'block/cast_iron_firebox_front')
    save_animated(lambda f: front(True, f), 'block/cast_iron_firebox_front_on')


def whitewash(seed):
    t = Tex()
    bricks(t, PLASTER, ramp('#5d5650', '#7d756d', '#958d83', '#aaa196', '#d6cdc1', '#ece5da'), seed=seed)
    return t


def brick_firebox():
    side = whitewash(221)
    for x in range(16):  # sooty plinth
        side.px(x, 15, BRICK[1])
        side.px(x, 14, blend(side.get(x, 14), BRICK[2], 0.5))
    side.hline(0, 15, 0, PLASTER[5])
    save(side, 'block/brick_firebox_side')
    save(whitewash(222), 'block/brick_firebox_top')

    def front(lit, f=0):
        t = whitewash(223)
        t.hline(0, 15, 0, PLASTER[5])
        # brick arch over the door
        for x in range(2, 14):
            t.px(x, 4, BRICK[3] if x % 2 else BRICK[4])
            t.px(x, 5, BRICK[2])
        t.px(2, 5, BRICK[1]); t.px(13, 5, BRICK[1])
        door(t, 3, 6, 12, 14, IRON, lit, f)
        for x in range(16):
            t.px(x, 15, BRICK[1])
        return t
    save(front(False), 'block/brick_firebox_front')
    save_animated(lambda f: front(True, f), 'block/brick_firebox_front_on')


def heating_element():
    r = STEEL
    side = Tex()
    brushed(side, r, 1, 1, 14, 14, 231, base=3)
    side.frame(0, 0, 15, 15, r[0])
    side.bevel(1, 1, 14, 14, r[5], r[2])
    for y in range(3, 13, 2):  # perforated grille
        for x in range(3, 13, 2):
            side.px(x, y, r[0])
            side.px(x + 1, y + 1, r[4])
    save(side, 'block/heating_element_side')
    top = Tex()
    top.panel(0, 0, 15, 15, r, base=1)
    top.rect(2, 2, 13, 13, POLYMER[0])
    coil = [".oooooooooo.", "o..........o", ".oooooooooo.", "o..........o", ".oooooooooo.", "o..........o",
            ".oooooooooo.", "o..........o", ".oooooooooo."]
    top.sprite(coil, {'o': COPPER[2]}, 2, 3)
    for y in (3, 5, 7, 9, 11):
        top.hline(4, 11, y, COPPER[3])
    save(top, 'block/heating_element_top')

    def front(on):
        t = side.copy()
        t.rect(2, 2, 13, 13, r[3])
        t.panel(3, 3, 12, 8, POLYMER, base=1, sunken=True)
        seg = AMBER[5] if on else POLYMER[3]
        dim = AMBER[2] if on else POLYMER[2]
        digits = ["###.###", "#.#.#..", "###.###", "..#...#", "###.###"]  # "95"
        t.sprite(digits, {'#': seg, '.': dim if on else None}, 4, 4)
        disc(t, 10.0, 11.0, 1.6, r[1])
        t.px(9, 10, r[5]); t.px(10, 10, r[4]); t.px(10, 11, RED[3])
        t.px(4, 11, RED[4] if on else RED[1]); t.px(4, 12, RED[2] if on else RED[0])
        t.px(6, 11, GREEN[4] if on else GREEN[1]); t.px(6, 12, GREEN[2] if on else GREEN[0])
        return t
    save(front(False), 'block/heating_element_front')
    save(front(True), 'block/heating_element_front_on')


# =====================================================================================================  stove parts

def ash_pit():
    r = IRON
    side = metal_side(r, 241, bands=(7,))
    save(side, 'block/ash_pit_side')
    top = Tex()
    top.rect(0, 0, 15, 15, DARK_IRON[0])
    for x in range(1, 15, 3):
        top.rect(x, 1, x + 1, 14, DARK_IRON[3])
        top.vline(x, 1, 14, DARK_IRON[4])
    top.frame(0, 0, 15, 15, r[0])
    save(top, 'block/ash_pit_top')
    for full in (False, True):
        t = metal_side(r, 242, bands=())
        for x in range(4, 12, 2):  # draught vents
            t.rect(x, 3, x, 5, r[0])
            t.px(x + 1, 5, r[4])
        t.panel(2, 8, 13, 14, r, base=2)  # drawer
        t.rect(3, 9, 12, 10, DARK_IRON[0] if not full else ASH[2])
        if full:
            t.sprite([".oo.oo..ooo.", "oooooooooooo"], {'o': ASH[4]}, 3, 9)
            t.px(5, 9, ASH[5]); t.px(10, 9, ASH[5])
        t.hline(6, 9, 12, r[5])
        t.hline(6, 9, 13, r[1])
        save(t, 'block/ash_pit_front' + ('_full' if full else ''))


def closed_heater():
    r = STEEL
    side = metal_side(r, 251, bands=(7,))
    save(side, 'block/closed_heater_side')
    top = hotplate_top(r, 252)
    disc(top, 7.5, 7.5, 2.6, BASALT[0])
    ring(top, 7.5, 7.5, 2.9, r[4], 6)
    save(top, 'block/closed_heater_top')
    for filled in (False, True):
        t = metal_side(r, 253, bands=())
        t.panel(2, 3, 13, 13, r, base=1)
        t.rect(3, 4, 12, 12, DARK_IRON[0])
        if filled:
            inner = Tex()
            inner.rect(0, 0, 15, 15, BASALT[0])
            for (cx, cy, rx, ry, pal) in ((5.0, 6.2, 2.4, 2.0, PEBBLE), (9.8, 5.8, 2.3, 2.0, STONE), (7.4, 9.6, 2.6, 2.0, PEBBLE),
                                          (3.6, 10.4, 1.7, 1.6, STONE), (11.5, 10.0, 1.6, 1.7, PEBBLE)):
                pebble(inner, cx, cy, rx, ry, pal)
            for y in range(4, 13):
                for x in range(3, 13):
                    c = inner.get(x, y)
                    t.px(x, y, blend(c, FIRE[3], 0.08 * max(0, y - 8)) if c[3] else BASALT[0])
        else:
            t.hline(3, 12, 12, DARK_IRON[2])
            t.px(5, 12, ASH[2]); t.px(9, 12, ASH[1])
        t.hline(3, 12, 4, r[0])  # lintel shadow
        save(t, 'block/closed_heater_front' + ('_filled' if filled else ''))


def open_heater():
    for filled in (False, True):
        base = Tex()
        if filled:
            stone_heap(base, [PEBBLE, BASALT, PEBBLE, STONE], 261, dark=BASALT[0])
        else:
            base.rect(0, 0, 15, 15, POLYMER[0])
            for x in (2, 7, 12):  # back of the basket
                base.vline(x, 0, 15, IRON[1])
        side = base.copy()
        for x in (0, 5, 10, 15):
            side.vline(x, 0, 15, IRON[3])
            if x + 1 < 16:
                side.vline(x + 1, 0, 15, IRON[1] if filled else POLYMER[0])
            side.vline(x, 0, 15, IRON[3])
        for y in (0, 8, 15):
            side.hline(0, 15, y, IRON[4])
            if y + 1 < 16:
                side.hline(0, 15, y + 1, IRON[1])
        for x in (0, 5, 10, 15):
            for y in (0, 8, 15):
                side.px(x, y, IRON[5])
        save(side, 'block/open_heater_side' + ('' if filled else '_empty'))
        top = base.copy()
        if not filled:
            for x in range(0, 16, 3):
                top.vline(x, 0, 15, IRON[2])
        top.frame(0, 0, 15, 15, IRON[3])
        save(top, 'block/open_heater_top' + ('' if filled else '_empty'))


def cylinder(t, r, x0=0, x1=15, y0=0, y1=15):
    """Vertical cylinder shading: highlight left of centre, falling off to the right."""
    tones = [1, 2, 3, 4, 5, 4, 3, 3, 3, 3, 2, 2, 2, 1, 1, 0]
    n = x1 - x0 + 1
    for i in range(n):
        tone = tones[int(i * len(tones) / n)]
        t.vline(x0 + i, y0, y1, r[tone])


def boiler():
    r = COPPER

    def body():
        t = Tex()
        cylinder(t, r)
        for y in (1, 13):
            t.hline(0, 15, y, r[1])
            t.hline(0, 15, y + 1, r[4] if y == 1 else r[2])
            for x in range(1, 16, 4):
                t.px(x, y, r[5]); t.px(x, y + 1, r[2])
        return t
    side = body()
    t = side
    t.vline(9, 3, 12, r[2])  # seam
    for y in range(4, 12, 3):
        t.px(9, y, r[4])
    save(side, 'block/boiler_side')
    top = Tex()
    disc(top, 7.5, 7.5, 7.6, r[2])
    top.rect(0, 0, 15, 15, r[1])
    disc(top, 7.5, 7.5, 7.2, r[2])
    disc(top, 7.0, 7.0, 5.0, r[3])
    disc(top, 6.0, 6.0, 2.0, r[4])
    disc(top, 7.5, 7.5, 1.6, DARK_IRON[1])
    ring(top, 7.5, 7.5, 2.2, r[5], 8)
    save(top, 'block/boiler_top')
    f = body()
    # pressure gauge
    disc(f, 6.5, 6.5, 3.6, AMBER[1])
    disc(f, 6.5, 6.5, 3.0, AMBER[3])
    disc(f, 6.5, 6.5, 2.3, TILE_WHITE[5])
    f.px(5, 4, AMBER[5]); f.px(4, 5, AMBER[5])
    f.px(6, 6, DARK_IRON[1]); f.px(7, 5, RED[3]); f.px(8, 4, RED[3])
    for (x, y) in ((4, 7), (5, 4), (8, 7)):
        f.px(x, y, IRON[2])
    # valve wheel
    f.vline(11, 12, 13, IRON[1])
    f.sprite([".rrr.", "r.s.r", "rsss.", "r.s.r", ".rrr."], {'r': RED[3], 's': IRON[3]}, 9, 8)
    f.px(10, 8, RED[5]); f.px(9, 9, RED[4]); f.px(13, 11, RED[1]); f.px(12, 12, RED[1])
    save(f, 'block/boiler_front')


def water_tank():
    r = STEEL

    def body():
        t = Tex()
        cylinder(t, r)
        for y in (1, 14):
            t.hline(0, 15, y, r[1])
        t.hline(0, 15, 2, r[5])
        return t
    save(body(), 'block/water_tank_side')
    top = Tex()
    top.rect(0, 0, 15, 15, r[2])
    disc(top, 7.5, 7.5, 7.3, r[3])
    ring(top, 7.5, 7.5, 6.6, r[1], 4)
    disc(top, 7.5, 7.5, 3.0, r[4])
    ring(top, 7.5, 7.5, 3.2, r[1], 6)
    top.rect(6, 7, 9, 8, r[1]); top.hline(6, 9, 7, r[5])  # lid handle
    save(top, 'block/water_tank_top')
    f = body()
    f.panel(2, 3, 5, 13, r, base=1)  # sight glass
    f.rect(3, 4, 4, 12, GLASS[1])
    f.rect(3, 8, 4, 12, WATER[3])
    f.hline(3, 4, 8, WATER[5])
    f.px(3, 4, GLASS[4])
    # tap
    f.rect(8, 9, 11, 10, r[1])
    f.hline(8, 11, 9, r[4])
    f.rect(10, 11, 11, 12, r[2])
    f.px(10, 13, WATER[4])
    f.rect(8, 7, 11, 7, RED[3]); f.px(8, 7, RED[5]); f.vline(9, 8, 8, r[1])
    save(f, 'block/water_tank_front')


def chimney_and_damper():
    def pillar(seed):
        t = Tex()
        bricks(t, BRICK, MORTAR, x0=0, x1=15, h=4, w=4, seed=seed, row_offset=2)
        # soot creeping up the mortar near the bottom
        for x in range(4, 12):
            for y in range(13, 16):
                t.px(x, y, blend(t.get(x, y), BASALT[1], 0.25))
        return t
    save(pillar(281), 'block/chimney')
    top = pillar(282)
    top.rect(4, 4, 11, 11, BRICK[2])
    top.frame(4, 4, 11, 11, BRICK[4])
    top.hline(5, 10, 11, BRICK[1]); top.vline(11, 5, 11, BRICK[1])
    top.rect(6, 6, 9, 9, BASALT[0])
    top.hline(6, 9, 6, BASALT[2]); top.vline(6, 6, 9, BASALT[2])
    top.px(8, 8, hexc('#050407'))
    save(top, 'block/chimney_top')
    for open_ in (False, True):
        t = pillar(283)
        t.panel(4, 6, 11, 9, IRON, base=2)
        if open_:
            t.rect(5, 7, 10, 8, DARK_IRON[0])
            t.px(10, 7, IRON[5]); t.px(10, 8, IRON[3])
        else:
            t.hline(5, 10, 7, IRON[5]); t.hline(5, 10, 8, IRON[1])
            t.px(10, 7, RED[4]); t.px(10, 8, RED[2])
        save(t, 'block/damper' + ('_open' if open_ else ''))


def fuel_tunnel():
    r = DARK_IRON
    side = Tex()
    side.rect(0, 0, 15, 15, r[2])
    side.frame(0, 0, 15, 15, r[0])
    side.bevel(1, 1, 14, 14, r[4], r[1])
    for x in (4, 11):
        side.vline(x, 1, 14, r[1]); side.vline(x + 1, 1, 14, r[4])
    side.speckle(2, 2, 13, 13, [r[3]], 10, 301)
    for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
        side.rivet(x, y, IRON)
    save(side, 'block/fuel_tunnel_side')
    f = side.copy()
    door(f, 3, 3, 12, 12, DARK_IRON, False)
    save(f, 'block/fuel_tunnel_front')


def cladding():
    t = Tex()
    r = SOAPSTONE
    t.rect(0, 0, 15, 15, r[0])
    tiles = [(0, 0, 7, 7), (8, 0, 15, 7), (-4, 8, 3, 15), (4, 8, 11, 15), (12, 8, 19, 15)]
    for i, (x0, y0, x1, y1) in enumerate(tiles):
        tone = 2 + (i % 2)
        for y in range(y0, y1 + 1):
            for x in range(max(0, x0), min(15, x1) + 1):
                t.px(x, y, r[tone])
        t.hline(max(0, x0), min(15, x1 - 1), y0, r[tone + 2] if tone + 2 <= 5 else r[5])
        if x0 >= 0:
            t.vline(x0, y0, y1 - 1, r[tone + 1])
        t.hline(max(0, x0), min(15, x1), y1, r[0])
        if x1 <= 15:
            t.vline(x1, y0, y1, r[0])
            t.vline(x1 - 1, y0 + 1, y1 - 1, r[tone - 1])
    t.speckle(1, 1, 14, 14, [r[4], r[1]], 16, 311)
    for (x, y) in ((2, 3), (3, 4), (10, 11), (11, 12), (12, 12)):  # talc veins
        t.px(x, y, r[5])
    save(t, 'block/stove_cladding')


# =====================================================================================================  appliances

def steam_generator():
    r = ENAMEL
    side = Tex()
    side.rect(0, 0, 15, 15, r[4])
    side.frame(0, 0, 15, 15, r[1])
    side.bevel(1, 1, 14, 14, r[5], r[2])
    side.hline(1, 14, 11, TILE_BLUE[3]); side.hline(1, 14, 12, TILE_BLUE[2])
    cylinder(side, STEEL, 11, 13, 1, 14)  # pipe
    side.hline(11, 13, 4, STEEL[1]); side.hline(11, 13, 9, STEEL[1])
    side.speckle(2, 2, 9, 9, [r[3]], 6, 401)
    save(side, 'block/steam_generator_side')
    top = Tex()
    top.rect(0, 0, 15, 15, STEEL[3])
    top.frame(0, 0, 15, 15, STEEL[0])
    for y in range(2, 14, 2):
        top.hline(2, 5, y, STEEL[1]); top.hline(10, 13, y, STEEL[1])
    disc(top, 7.5, 7.5, 2.6, STEEL[1])
    disc(top, 7.5, 7.5, 1.7, DARK_IRON[0])
    top.px(6, 6, STEEL[5])
    save(top, 'block/steam_generator_top')

    def front(on):
        t = side.copy()
        disc(t, 5.5, 5.5, 3.7, STEEL[1])
        disc(t, 5.5, 5.5, 3.0, TILE_WHITE[5])
        ring(t, 5.5, 5.5, 3.4, STEEL[3], 8)
        for (x, y) in ((3, 6), (3, 4), (5, 3), (7, 3), (8, 5)):
            t.px(x, y, STEEL[2])
        t.px(5, 5, DARK_IRON[1])
        if on:
            t.px(6, 4, RED[3]); t.px(7, 3, RED[3])
        else:
            t.px(4, 6, RED[3]); t.px(3, 7, RED[3])
        t.panel(2, 13, 9, 15, STEEL, base=2)
        t.px(13, 2, GREEN[5] if on else GREEN[1]); t.px(13, 3, GREEN[3] if on else GREEN[0])
        t.px(13, 6, AMBER[4] if on else AMBER[1])
        return t
    save(front(False), 'block/steam_generator_front')
    save(front(True), 'block/steam_generator_front_on')


def marble(seed):
    t = Tex()
    t.rect(0, 0, 15, 15, MARBLE[3])
    t.speckle(0, 0, 15, 15, [MARBLE[4], MARBLE[2]], 26, seed)
    vein = [(0, 3), (1, 3), (2, 4), (3, 4), (4, 5), (5, 5), (6, 6), (7, 6), (8, 6), (9, 7), (10, 8), (11, 8), (12, 9),
            (13, 9), (14, 10), (15, 10)]
    for (x, y) in vein:
        t.px(x, y, VEIN[2])
        t.px(x, y + 1, MARBLE[2])
        t.px(x, y - 1, MARBLE[4])
    for (x, y) in ((9, 8), (9, 9), (8, 10), (8, 11), (7, 12), (6, 13)):
        t.px(x, y, VEIN[3])
    for (x, y) in ((2, 12), (3, 12), (4, 13)):
        t.px(x, y, VEIN[4])
    return t


def warm_lounger():
    top = marble(501)
    top.frame(0, 0, 15, 15, MARBLE[1])
    top.bevel(1, 1, 14, 14, MARBLE[5], MARBLE[2])
    save(top, 'block/warm_lounger_top')

    def side_tex(seed):
        t = marble(seed)
        t.frame(0, 0, 15, 15, MARBLE[1])
        t.hline(1, 14, 1, MARBLE[5])
        t.hline(0, 15, 10, COPPER[4]); t.hline(0, 15, 11, COPPER[2])
        for x in range(1, 16, 3):
            t.px(x, 13, MARBLE[1])
        return t
    save(side_tex(502), 'block/warm_lounger_side')
    for on in (False, True):
        t = side_tex(503)
        t.panel(6, 4, 9, 7, STEEL, base=2)
        t.px(7, 5, AMBER[5] if on else AMBER[0]); t.px(8, 5, AMBER[3] if on else AMBER[0])
        if on:
            for x in range(16):
                t.px(x, 10, AMBER[4])
        save(t, 'block/warm_lounger_front' + ('_on' if on else ''))


def gauge():
    wood = Tex()
    planks(wood, OAK, seed=511)
    save(wood, 'block/bath_gauge_side')
    for active in (False, True):
        t = Tex()
        cx = cy = 7.5
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, y - cy)
                if d <= 5.3:
                    tone = 4 if (x - cx) + (y - cy) < -2 else 2 if (x - cx) + (y - cy) > 2 else 3
                    t.px(x, y, OAK[tone])
                if 4.7 < d <= 5.3:
                    t.px(x, y, OAK[1] if (x - cx) + (y - cy) > 0 else OAK[3])
                if d <= 3.9:
                    t.px(x, y, TILE_WHITE[5] if (x - cx) + (y - cy) < 0 else TILE_WHITE[4])
        for (x, y, c) in ((5, 6, TILE_BLUE[3]), (5, 5, TILE_BLUE[4]), (6, 4, AMBER[4]), (8, 4, FIRE[3]), (9, 4, RED[3]), (10, 5, RED[3])):
            t.px(x, y, c)
        if active:
            t.px(8, 6, RED[2]); t.px(9, 5, RED[3])
        else:
            t.px(7, 6, RED[2]); t.px(6, 5, RED[3])
        t.px(7, 7, DARK_IRON[1]); t.px(8, 7, DARK_IRON[2])
        t.px(7, 10, GREEN[5] if active else STONE[2]); t.px(8, 10, GREEN[3] if active else STONE[1])
        save(t, 'block/bath_gauge_front' + ('_active' if active else ''))


def smoke_vent():
    for open_ in (False, True):
        t = Tex()
        planks(t, SPRUCE, seed=521)
        t.panel(0, 0, 15, 15, SPRUCE, base=3)
        t.rect(2, 2, 13, 13, SPRUCE[1])
        if open_:
            t.rect(3, 4, 10, 11, BASALT[0])
            t.hline(3, 10, 4, BASALT[2]); t.vline(3, 4, 11, BASALT[2])
            for x in range(3, 11):  # soot above the opening
                t.px(x, 3, blend(t.get(x, 3), BASALT[0], 0.6))
            t.rect(11, 3, 13, 12, OAK[3]); t.vline(11, 3, 12, OAK[4]); t.vline(13, 3, 12, OAK[1])
            t.px(12, 7, IRON[4])
        else:
            t.rect(3, 3, 12, 12, OAK[3])
            for x in (5, 8, 11):
                t.vline(x, 3, 12, OAK[1])
            t.hline(3, 12, 3, OAK[5])
            t.px(10, 7, IRON[4]); t.px(10, 8, IRON[1])
        save(t, 'block/smoke_vent' + ('_open' if open_ else ''))


# =====================================================================================================  plunge parts

def plunge_wood_wall():
    t = Tex()
    staves(t, OAK, seed=601)
    for y in (2, 12):
        t.hline(0, 15, y, IRON[4])
        t.hline(0, 15, y + 1, IRON[1])
        for x in range(1, 16, 4):
            t.px(x, y, IRON[5])
            t.px(x, y + 1, IRON[2])
    return t


def plunge_parts():
    wall = plunge_wood_wall()
    save(wall, 'block/plunge_wall_wood')
    top = Tex()  # end grain of the staves: seamless, no per-block frame
    top.rect(0, 0, 15, 15, OAK[3])
    for x in range(0, 16, 4):
        top.vline(x + 3, 0, 15, OAK[1])
        top.vline(x, 0, 15, OAK[4])
    for (x, y) in ((1, 3), (2, 4), (5, 9), (6, 10), (9, 2), (10, 3), (13, 12), (14, 13), (2, 13), (10, 7)):
        top.px(x, y, OAK[2])
    save(top, 'block/plunge_wall_wood_top')

    comp = Tex()
    planks(comp, OAK, y0=2, y1=13, height=3, seed=611)
    for y in (0, 1, 14, 15):
        comp.hline(0, 15, y, POLYMER[2] if y in (1, 14) else POLYMER[0])
    comp.hline(0, 15, 1, POLYMER[4])
    save(comp, 'block/plunge_wall_composite')
    ctop = Tex()  # polymer rim: seamless
    ctop.rect(0, 0, 15, 15, POLYMER[2])
    ctop.speckle(0, 0, 15, 15, [POLYMER[3], POLYMER[1]], 18, 612)
    save(ctop, 'block/plunge_wall_composite_top')

    tile = Tex()
    tile.rect(0, 0, 15, 15, GROUT[2])
    pattern = ["BWWB", "WBBW", "WBBW", "BWWB"]
    for ty in range(4):
        for tx in range(4):
            r = TILE_BLUE if pattern[ty][tx] == 'B' else TILE_WHITE
            x0, y0 = tx * 4, ty * 4
            tile.rect(x0, y0, x0 + 2, y0 + 2, r[3])
            tile.px(x0, y0, r[5]); tile.px(x0 + 1, y0, r[4]); tile.px(x0, y0 + 1, r[4])
            tile.px(x0 + 2, y0 + 2, r[2])
            tile.hline(x0, x0 + 3, y0 + 3, GROUT[1]); tile.vline(x0 + 3, y0, y0 + 3, GROUT[1])
    save(tile, 'block/plunge_wall_tile')

    bench = Tex()
    planks(bench, BIRCH, seed=621)
    for (x, y) in ((2, 1), (13, 1), (2, 5), (13, 5), (2, 9), (13, 9), (2, 13), (13, 13)):
        bench.px(x, y, IRON[2])
    save(bench, 'block/plunge_bench')

    st = metal_side(STEEL, 631, bands=(), rivets=False)
    st.vline(5, 1, 14, STEEL[3]); st.vline(10, 1, 14, STEEL[2])
    save(st, 'block/plunge_stove_side')
    top = hotplate_top(STEEL, 632)
    disc(top, 7.5, 7.5, 2.4, DARK_IRON[0])
    save(top, 'block/plunge_stove_top')

    def stove_front(lit, f=0):
        t = metal_side(STEEL, 633, bands=(), rivets=False)
        door(t, 4, 5, 11, 13, STEEL, lit, f, slots=False)
        if not lit:  # glass window reflection
            t.px(6, 7, GLASS[4]); t.px(7, 7, GLASS[3])
        return t
    save(stove_front(False), 'block/plunge_stove_front')
    save_animated(lambda f: stove_front(True, f), 'block/plunge_stove_front_on')

    ch = Tex()
    ch.rect(0, 0, 15, 15, ICE[3])
    ch.frame(0, 0, 15, 15, ICE[0])
    for y in range(2, 14, 3):  # fins
        ch.hline(1, 14, y, ICE[5]); ch.hline(1, 14, y + 1, ICE[2])
    ch.speckle(1, 1, 14, 14, [hexc('#f2fbff')], 10, 641)
    save(ch, 'block/plunge_chiller_side')
    ctop = Tex()
    ctop.rect(0, 0, 15, 15, STEEL[3])
    ctop.frame(0, 0, 15, 15, STEEL[0])
    for x in range(2, 14, 2):
        ctop.vline(x, 2, 13, STEEL[1])
    save(ctop, 'block/plunge_chiller_top')
    for on in (False, True):
        t = Tex()
        t.panel(0, 0, 15, 15, STEEL, base=3)
        t.panel(2, 2, 13, 9, POLYMER, base=1, sunken=True)
        for y in (3, 5, 7):  # louvres
            t.hline(3, 12, y, STEEL[4])
            t.hline(3, 12, y + 1, POLYMER[0])
        flake = [".#.#.", "..#..", "#####", "..#..", ".#.#."]
        t.sprite(flake, {'#': ICE[5] if on else ICE[2]}, 3, 10)
        t.panel(9, 11, 13, 13, POLYMER, base=1)
        t.px(10, 12, hexc('#45d4ff') if on else POLYMER[3]); t.px(11, 12, ICE[5] if on else POLYMER[2])
        save(t, 'block/plunge_chiller_front' + ('_on' if on else ''))

    for active in (False, True):
        t = plunge_wood_wall()
        t.panel(5, 1, 10, 14, TILE_WHITE, base=4)
        t.rect(7, 2, 8, 11, GLASS[4])
        level = 5 if active else 8
        t.rect(7, level, 8, 11, RED[3])
        t.vline(7, level, 11, RED[4])
        disc(t, 7.5, 12.0, 1.3, RED[3])
        t.px(7, 12, RED[5])
        for y in range(3, 11, 2):
            t.px(9, y, STONE[2])
        save(t, 'block/plunge_thermometer_front' + ('_active' if active else ''))

    saw = Tex()
    saw.rect(0, 0, 15, 15, SAWDUST[2])
    saw.speckle(0, 0, 15, 15, [SAWDUST[3], SAWDUST[1]], 40, 651)
    curls = [(1, 1), (8, 0), (12, 4), (4, 5), (10, 9), (1, 10), (6, 12), (13, 13)]
    for i, (x, y) in enumerate(curls):  # wood shavings
        saw.sprite(["oo.", "o.o", ".s."], {'o': SAWDUST[5 - i % 2], 's': SAWDUST[0]}, x, y)
    for (x, y) in ((5, 2), (14, 8), (3, 14)):
        saw.px(x, y, LEAF[3]); saw.px(x + 1, y, LEAF[2])
    save(saw, 'block/sawdust')


# =====================================================================================================  items

def items():
    ladle_rows = [
        "................",
        "..............o.",
        ".............olo",
        "............olwo",
        "...........olwo.",
        "..........olwo..",
        ".........olwo...",
        "........olwo....",
        "..ooooooolwo....",
        ".olllllllwdo....",
        "olbiiiiiiibdo...",
        "olbiiiiiiibdo...",
        ".olwwwwwwwdo....",
        "..oldddddoo.....",
        "...ooooooo......",
        "................",
    ]
    for kind, inner in (('ladle', OAK), ('ladle_filled', WATER), ('ladle_hot', HOT_WATER)):
        t = Tex()
        legend = {'o': OAK[0], 'l': OAK[5], 'w': OAK[3], 'd': OAK[1], 'b': OAK[2],
                  'i': inner[1] if kind == 'ladle' else inner[3]}
        t.sprite(ladle_rows, legend)
        if kind != 'ladle':
            t.hline(3, 9, 10, inner[5])
            t.px(4, 11, inner[4])
        if kind == 'ladle_hot':
            for (x, y) in ((4, 7), (5, 6), (4, 5), (7, 6), (8, 5), (7, 4)):
                t.px(x, y, hexc('#e9eef2', 200))
        save(t, 'item/' + kind)

    broom = [
        ".........gGg....",
        "......gGgLGgG...",
        ".....gLGgGLgGg..",
        "....gGLgGgLGgLg.",
        "...gLgGgLGgGgG..",
        "...gGLgGgLgGg...",
        "....gGgLGgGg....",
        ".....gGgGgg.....",
        ".....tTtgg......",
        "....tTtt........",
        "...wbw..........",
        "..wbw...........",
        ".wbw............",
        "wbw.............",
        "ww..............",
        "................",
    ]
    t = Tex()
    t.sprite(broom, {'g': LEAF[2], 'G': LEAF[4], 'L': LEAF[5], 't': hexc('#d9c9a0'), 'T': hexc('#a8936a'),
                     'w': BIRCH[4], 'b': BIRCH[1]})
    save(t, 'item/bath_broom')

    mitt = [
        "................",
        ".....oooooo.....",
        "....oWwWwWwo....",
        "...oWwWwWwWwo...",
        "...owWwWwWwWo...",
        ".oooWwWwWwWwo...",
        "oWwoWwWwWwWwo...",
        "owWowWwWwWwWo...",
        "oWwWwWwWwWwWo...",
        ".owWwWwWwWwWo...",
        "..oWwWwWwWwo....",
        "...oWwWwWwWo....",
        "...occcccccco...",
        "...oCCCCCCCCo...",
        "...oooooooooo...",
        "................",
    ]
    t = Tex()
    t.sprite(mitt, {'o': WOOL[0], 'W': WOOL[4], 'w': WOOL[3], 'c': OAK[4], 'C': OAK[2]})
    t.px(5, 3, WOOL[5]); t.px(6, 2, WOOL[5])
    save(t, 'item/scrub_mitt')


# =====================================================================================================  effect icons

ICONS = {
    'purity': '#4fb3d9', 'satiety': '#d9a35a', 'cleansing': '#5fb9a5', 'fortitude': '#c9452f', 'prowess': '#c9cdd2',
    'steadfastness': '#8c6b4a', 'lightness': '#f08a24', 'quick_hands': '#f0c060', 'knack': '#9aa3ab',
    'tempering': '#6fb7e8', 'hardiness': '#4c8fc0', 'frostproof': '#bfe6ff', 'bliss': '#d47aa6',
    'suppleness': '#e3a6c6', 'featherlight': '#f4d3e3',
}
SHAPES = {
    'purity': ["........#.........", ".......###........", ".......###........", "......#####.......",
               "......#####.......", ".....#######......", "....#########.....", "....#########.....",
               "...###########....", "...###########....", "...###########....", "...###########....",
               "...###########....", "....#########.....", ".....#######......", "......#####.......",
               "..................", ".................."],
    'satiety': ["..................", "..................", "..................", "..................",
                ".....########.....", "...####o###o###...", "..##o###o###o###..", ".##o##o###o###o##.",
                ".################.", ".################.", ".################.", "..##############..",
                "...############...", "..................", "..................", "..................",
                "..................", ".................."],
    'cleansing': ["..................", "...........####...", ".........#######..", "........########..",
                  ".......#######o#..", "......######o###..", ".....######o####..", "....######o####...",
                  "...######o####....", "...#####o####.....", "...####o####......", "...###o####.......",
                  "...#########......", "..##.######.......", ".##...............", "##................",
                  "..................", ".................."],
    'fortitude': ["..................", "..................", "...####....####...", "..######..######..",
                  ".########.#######.", ".################.", ".################.", ".################.",
                  ".################.", "..##############..", "...############...", "....##########....",
                  ".....########.....", "......######......", ".......####.......", "........##........",
                  "..................", ".................."],
    'prowess': ["...............##.", "..............#o#.", ".............#o#..", "............#o#...",
                "...........#o#....", "..........#o#.....", ".........#o#......", "........#o#.......",
                ".......#o#........", "..##..###.........", "...######.........", "....###...........",
                "...#####..........", "..##.###..........", ".##...............", "##................",
                "..................", ".................."],
    'steadfastness': ["..................", "..##############..", "..##############..", "..#######o######..",
                      "..######ooo#####..", "..#####o###o####..", "..######ooo#####..", "..#######o######..",
                      "..##############..", "...############...", "...############...", "....##########....",
                      ".....########.....", "......######......", ".......####.......", "........##........",
                      "..................", ".................."],
    'lightness': ["........#.........", "........##........", ".......###........", ".......####.......",
                  "......#####.#.....", "......######......", ".....#######......", "....#########.....",
                  "....####o####.....", "...####ooo####....", "...###ooooo###....", "...###ooooo###....",
                  "...####ooo####....", "....#########.....", ".....#######......", "......#####.......",
                  "..................", ".................."],
    'quick_hands': ["..................", ".....#..#..#......", ".....#..#..#..#...", ".....#..#..#..#...",
                    ".....#..#..#..#...", ".....##########...", ".....##########...", "..#..##########...",
                    "..##.##########...", "...############...", "....##########....", ".....########.....",
                    ".....#######......", ".....#######......", "..................", "..................",
                    "..................", ".................."],
    'knack': ["..................", "....##########....", "...############...", "..##...####...##..",
              "..#.....##.....#..", ".........#........", "........##........", "........##........",
              ".......##.........", ".......##.........", "......##..........", "......##..........",
              ".....##...........", ".....##...........", "....##............", "....#.............",
              "..................", ".................."],
    'tempering': ["..................", "..####......####..", "..#####....#####..", "..######..######..",
                  "...############...", "...############...", "...############...", "...############...",
                  "...############...", "...############...", "...############...", "...############...",
                  "...############...", "....##########....", "..................", "..................",
                  "..................", ".................."],
    'hardiness': ["..................", "........##........", ".......####.......", "......######......",
                  ".....########.....", "....##########....", "...############...", "..##############..",
                  "...############...", "....##########....", ".....########.....", "......######......",
                  ".......####.......", "........##........", "..................", "..................",
                  "..................", ".................."],
    'frostproof': ["........#.........", ".....#..#..#......", "......#.#.#.......", ".......###........",
                   "..#.....#.....#...", "...#....#....#....", "....#...#...#.....", ".....#.###.#......",
                   "##################", ".....#.###.#......", "....#...#...#.....", "...#....#....#....",
                   "..#.....#.....#...", ".......###........", "......#.#.#.......", ".....#..#..#......",
                   "........#.........", ".................."],
    'bliss': ["....#...#...#.....", "...#...#...#......", "....#...#...#.....", ".....#...#...#....",
              "....#...#...#.....", "...#...#...#......", "..................", "..................",
              "..##############..", ".################.", "##################", "##################",
              ".################.", "..##############..", "...############...", "..................",
              "..................", ".................."],
    'suppleness': ["...............#..", "..............##..", ".............###..", "............####..",
                   "...........#####..", "..........######..", ".........#######..", "........#######...",
                   ".......#######....", "......#######.....", ".....#######......", "....######........",
                   "...#####..........", "..###.............", ".#................", "#.................",
                   "..................", ".................."],
    'featherlight': ["..................", "..................", "......####........", "....########......",
                     "...##########.##..", "..##############..", ".################.", ".################.",
                     "..##############..", "..................", "......#....#......", ".....#....#.......",
                     "......#....#......", ".....#....#.......", "..................", "..................",
                     "..................", ".................."],
}
PENALTIES = {
    'clogged_pores': ('purity', '#6e7f86'), 'stuffiness': ('satiety', '#8c8f6a'), 'toxins': ('cleansing', '#5e7a3a'),
    'frailty': ('fortitude', '#7a5a52'), 'limpness': ('prowess', '#7d7a74'), 'unsteadiness': ('steadfastness', '#5c4e3e'),
    'heaviness': ('lightness', '#7a6a55'), 'clumsiness': ('quick_hands', '#8a7a55'), 'fumbling': ('knack', '#6f6458'),
}


def shade_icon(shape, base):
    """Fills a silhouette with a lit ramp: outline, top-left rim light, bottom-right shade, a specular dot."""
    b = hexc(base)
    dark = blend(b, hexc('#1a1020'), 0.62)
    shadow = blend(b, hexc('#2a1840'), 0.3)
    light = blend(b, hexc('#fff6e0'), 0.45)
    spec = blend(b, hexc('#ffffff'), 0.8)
    pts = {(x, y) for y, row in enumerate(shape) for x, ch in enumerate(row) if ch in '#o'}
    details = {(x, y) for y, row in enumerate(shape) for x, ch in enumerate(row) if ch == 'o'}
    t = Tex(18)
    for (x, y) in pts:
        edge = any((x + dx, y + dy) not in pts for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if edge:
            t.px(x, y, dark)
        elif (x - 1, y) not in pts or (x, y - 1) not in pts or (x - 1, y - 1) not in pts:
            t.px(x, y, light)
        elif (x + 1, y) not in pts or (x, y + 1) not in pts or (x + 1, y + 1) not in pts:
            t.px(x, y, shadow)
        else:
            t.px(x, y, b)
    inner = sorted((p for p in pts if t.get(*p)[:3] == light[:3]), key=lambda p: p[0] + p[1])
    if inner and not details:
        t.px(inner[0][0] + 1, inner[0][1] + 1, spec)
    for (x, y) in details:
        t.px(x, y, spec)
    return t


def effect_icons():
    for name, color in ICONS.items():
        save(shade_icon(SHAPES[name], color), 'mob_effect/' + name)
    arrow = {(12 + x, 11 + y) for y, row in enumerate(["..#..", "..#..", "..#..", "#####", ".###.", "..#.."])
             for x, ch in enumerate(row) if ch == '#'}
    for name, (base, color) in PENALTIES.items():
        t = shade_icon(SHAPES[base], color)
        for (x, y) in arrow:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                n = (x + dx, y + dy)
                if n not in arrow and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                    t.px(n[0], n[1], hexc('#3a0808'))
        for (x, y) in arrow:
            t.px(x, y, RED[4] if y < 15 else RED[3])
        save(t, 'mob_effect/' + name)


if __name__ == '__main__':
    shutil.rmtree(ROOT, ignore_errors=True)
    steel_firebox()
    cast_iron_firebox()
    brick_firebox()
    heating_element()
    ash_pit()
    closed_heater()
    open_heater()
    boiler()
    water_tank()
    chimney_and_damper()
    fuel_tunnel()
    cladding()
    steam_generator()
    warm_lounger()
    gauge()
    smoke_vent()
    plunge_parts()
    items()
    effect_icons()
    print('textures written to', os.path.normpath(ROOT))
