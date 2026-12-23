#!/usr/bin/env python3
"""Writes the block states and models (see modelkit.py for the coordinates).

Run from the mod root:  python3 tools/gen_models.py
"""
import json
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from modelkit import Model  # noqa: E402

NS = 'bathhouse'
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', NS)
FACINGS = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
LOOKS = ('steel', 'cast_iron', 'brick')
INOX, IRON, BRASS, COPPER = (0, 0), (8, 0), (0, 8), (8, 8)  # squares of the fittings texture


def tex(name):
    return f'{NS}:block/{name}'


FITTINGS = tex('fittings')


def write(path, obj):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=1, ensure_ascii=False)
        f.write('\n')


def model(name, m):
    write(f'models/block/{name}.json', m.json() if isinstance(m, Model) else m)


def item(name, block=None):
    write(f'models/item/{name}.json', {'parent': f'{NS}:block/{block or name}'})


def variant(name, y=0, x=0):
    v = {'model': f'{NS}:block/{name}'}
    if x:
        v['x'] = x
    if y % 360:
        v['y'] = y % 360
    return v


def states(name, props, pick):
    """One variant for every combination of the given properties. props: {name: values}; pick(**props) -> variant(s)."""
    combos = [{}]
    for prop, values in props.items():
        combos = [dict(c, **{prop: v}) for c in combos for v in values]
    write(f'blockstates/{name}.json', {'variants': {','.join(f'{k}={v}' for k, v in sorted(c.items())): pick(**c) for c in combos}})


BOOL = ('false', 'true')


def parts(name, *pieces):
    """A block state put together from pieces: (condition, variant or list of variants)."""
    write(f'blockstates/{name}.json', {'multipart': [dict({'when': when} if when else {}, apply=v) for when, v in pieces]})


def flat_item(name, texture=None, handheld=False, **extra):
    write(f'models/item/{name}.json', {'parent': 'minecraft:item/' + ('handheld' if handheld else 'generated'),
                                       'textures': {'layer0': f'{NS}:item/{texture or name}'}, **extra})


def body_of(look, front, plain=False, cutout=True):
    side = tex('stove_brick_side_plain') if look == 'brick' and plain else tex(f'stove_{look}_side')
    m = Model(side, cutout=cutout)
    m.body(front=front, side=side, top=tex(f'stove_{look}_top'))
    return m


# ======================================================================================================== stove

def rock(m, kind, a, b, rot=None, sides=('front', 'left', 'right', 'up', 'down')):
    """A heater stone; kind picks one of the four rocks painted in heater_rock."""
    return m.swatch(a, b, tex('heater_rock'), (kind % 2) * 8, (kind // 2) * 8, sides=sides, rot=rot)


def firebox_inside(m, hole, depth, lit, flames, front_flames, logs=True):
    """Soot and darkness, or a fire with logs in it."""
    m.recess(hole, depth, tex('firebox_inside_on' if lit else 'firebox_inside'), tex('firebox_fire') if lit else tex('firebox_inside'),
             glow=lit, back_uv=flames if lit else None, wall_glow=lit)
    x0, y0, x1, y1 = hole
    if lit:
        if logs:
            m.box((x0 + 0.5, y0, -depth + 0.6), (x1 - 0.5, y0 + 1.6, -depth + 2.2),
                  {s: (tex('firebox_logs'), [0, 0, x1 - x0 - 1, 1.6] if s != 'left' and s != 'right' else [0, 0, 1.6, 1.6]) for s in ('front', 'up', 'left', 'right')}, glow=True)
            m.box((x0 + 1, y0, -depth + 2.4), (x1 - 1.5, y0 + 1.2, -0.6),
                  {'front': (tex('firebox_logs'), [2, 4, x1 - x0 - 0.5, 5.2]), 'up': (tex('firebox_logs'), [2, 4, x1 - x0 - 0.5, 5.4])}, glow=True)
        m.box((x0, y0, -depth / 2), (x0 + front_flames[2] - front_flames[0], y0 + front_flames[3] - front_flames[1], -depth / 2),
              {'front': (tex('firebox_fire'), front_flames)}, glow=True)
    return m


def fireboxes():
    for lit in (False, True):
        on = '_on' if lit else ''
        # steel: a glazed door in a stainless frame
        front = tex(f'steel_firebox_front{on}')
        m = body_of('steel', front)
        hole = (4, 5, 12, 12)
        firebox_inside(m, hole, 4, lit, [0, 1, 8, 8], [0, 8, 8, 14])
        m.ring((2, 3, 14, 14), hole, 0, 1, front)
        m.swatch((12.5, 7, 1), (13.5, 11, 2), FITTINGS, *IRON)  # handle
        m.swatch((1.5, 11, 0), (2, 13, 1.4), FITTINGS, *INOX).swatch((1.5, 4, 0), (2, 6, 1.4), FITTINGS, *INOX)  # hinges
        m.swatch((7, 1, 0), (9, 2, 0.8), FITTINGS, *INOX)  # air slide
        model(f'steel_firebox{on}', m)

        # cast iron: an arched door with a grate and a brass knob
        front = tex(f'cast_iron_firebox_front{on}')
        m = body_of('cast_iron', front)
        hole = (4, 4, 12, 12)
        firebox_inside(m, hole, 4, lit, [0, 0, 8, 8], [0, 8, 8, 14])
        m.pull(2, 2, 14, 4, 0, 1, front).pull(2, 4, 4, 12, 0, 1, front, sides=('front', 'left', 'right'))
        m.pull(12, 4, 14, 12, 0, 1, front, sides=('front', 'left', 'right'))
        m.pull(3, 12, 13, 13, 0, 1, front).pull(4, 13, 12, 14, 0, 1, front, sides=('front', 'left', 'right', 'up'))
        m.pull(4, 11, 6, 12, 0, 1, front, sides=('front', 'right', 'down')).pull(10, 11, 12, 12, 0, 1, front, sides=('front', 'left', 'down'))
        m.pull(4, 10, 5, 11, 0, 1, front, sides=('front', 'right', 'down')).pull(11, 10, 12, 11, 0, 1, front, sides=('front', 'left', 'down'))
        for x in (6, 9):
            m.swatch((x, 4, -0.6), (x + 1, 12, 0.4), FITTINGS, *IRON, sides=('front', 'left', 'right'))
        m.swatch((12.5, 7, 1), (13.5, 9, 2.2), FITTINGS, *BRASS)
        model(f'cast_iron_firebox{on}', m)

        # brick: whitewash, an arch, an iron door with bars
        front = tex(f'brick_firebox_front{on}')
        m = body_of('brick', front)
        hole = (5, 4, 11, 9)
        firebox_inside(m, hole, 4, lit, [8, 0, 14, 5], [8, 8, 14, 13])
        m.ring((3, 2, 13, 11), hole, 0, 1, front)
        m.pull(1, 3, 3, 12, 0, 0.5, front).pull(13, 3, 15, 12, 0, 0.5, front)
        m.pull(2, 12, 14, 13, 0, 0.5, front).pull(4, 13, 12, 14, 0, 0.5, front)
        for x in (6.5, 8.5):
            m.swatch((x, 4, -0.4), (x + 1, 9, 0.6), FITTINGS, *IRON, sides=('front', 'left', 'right'))
        m.swatch((11.5, 6, 1), (12.5, 8, 2), FITTINGS, *INOX)
        m.swatch((2.6, 3, 0.5), (3.2, 5, 1.4), FITTINGS, *IRON).swatch((2.6, 8, 0.5), (3.2, 10, 1.4), FITTINGS, *IRON)
        model(f'brick_firebox{on}', m)

        # electric: coils behind a window and under the grille on top
        front = tex(f'heating_element_front{on}')
        m = Model(tex('heating_element_side'), cutout=True)
        m.body(front=front, side=tex('heating_element_side'), bottom=tex('stove_steel_top'))
        coils = tex(f'heating_coils{on}')
        hole = (3, 10, 13, 13)
        m.recess(hole, 1.5, tex('firebox_inside'), coils, glow=lit, back_uv=[0, 1, 10, 4])
        m.ring((1, 8, 15, 15), hole, 0, 0.6, front)
        m.swatch((11, 3, 0), (14, 6, 1), FITTINGS, *INOX).swatch((12, 4, 1), (13, 6, 1.6), FITTINGS, *IRON)
        # the top: a rim, and the coils a little below it
        m.box((0, 14, -16), (16, 14, 0), {'up': (coils, None)}, glow=lit)
        top = tex('heating_element_top')
        for a, b in (((0, 14, -16), (2, 16, 0)), ((14, 14, -16), (16, 16, 0)), ((2, 14, -2), (14, 16, 0)), ((2, 14, -16), (14, 16, -14))):
            m.box(a, b, {'up': (top, None), 'left': (top, [0, 0, b[2] - a[2], 2]), 'right': (top, [0, 0, b[2] - a[2], 2]),
                         'front': (top, [0, 0, b[0] - a[0], 2]), 'back': (top, [0, 0, b[0] - a[0], 2])})
        model(f'heating_element{on}', m)
    for name in ('steel_firebox', 'cast_iron_firebox', 'brick_firebox', 'heating_element'):
        states(name, {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit, n=name: variant(n + ('_on' if lit == 'true' else ''), FACINGS[facing]))
        item(name)


def ash_pits():
    for look in LOOKS:
        front = tex(f'ash_pit_{look}_front')
        drawer = tex(f'ash_drawer_{look}')
        for full in (False, True):
            side = tex('ash_pit_brick_side') if look == 'brick' else tex(f'stove_{look}_side')
            m = Model(side, cutout=True)
            m.body(front=front, side=side, top=tex(f'stove_{look}_top'))
            hole = (2, 3, 14, 9)
            m.recess(hole, 3, tex('firebox_inside'), tex('firebox_inside'))
            z = 3.5 if full else 0.5
            uv = lambda x0, y0, x1, y1: [x0, 16 - y1, x1, 16 - y0]
            m.box((2.5, 3.2, z - 3.5), (13.5, 8.5, z), {
                'front': (drawer, [2, 7, 14, 13]), 'left': (drawer, [2, 7, 5, 13]), 'right': (drawer, [11, 7, 14, 13]), 'down': (drawer, [2, 9, 14, 12])})
            m.box((2.5, 8.5, z - 3.5), (13.5, 8.5, z), {'up': (tex('ash') if full else drawer, [2, 2, 13, 5.5] if full else [2, 13, 13, 16])})
            m.swatch((6, 5.5, z), (10, 6.5, z + 1), FITTINGS, *BRASS if look == 'cast_iron' else INOX)
            if full:
                m.box((4, 8.5, z - 3), (12, 9.3, z - 0.7), {s: (tex('ash'), [4, 4, 12, 4.8] if s in ('front', 'back') else [4, 4, 6.3, 4.8] if s in ('left', 'right') else [4, 6, 12, 8.3]) for s in ('front', 'left', 'right', 'up')})
            model(f'ash_pit_{look}' + ('_full' if full else ''), m)
    states('ash_pit', {'facing': FACINGS, 'active': BOOL, 'look': LOOKS},
           lambda facing, active, look: variant(f'ash_pit_{look}' + ('_full' if active == 'true' else ''), FACINGS[facing]))
    item('ash_pit', 'ash_pit_steel')


def closed_heaters():
    for look in LOOKS:
        front = tex(f'closed_heater_{look}_front')
        for filled in (False, True):
            m = body_of(look, front, plain=True)
            if look == 'brick':
                hole = (4, 2, 12, 8)
                m.recess(hole, 4, tex('firebox_inside'), tex('firebox_inside'))
                m.pull(2, 2, 4, 8, 0, 0.5, front).pull(12, 2, 14, 8, 0, 0.5, front).pull(3, 8, 13, 9, 0, 0.5, front)
                m.pull(2, 1, 14, 2, 0, 0.8, front)
                m.pull(0, 11, 16, 15, 0, 0.5, front).pull(0, 15, 16, 16, 0, 1, front)  # tiles and cornice
                stones = [(0, (4.2, 2, -3.8), (8, 5, -0.8), None), (2, (8.2, 2, -3.4), (11.8, 4.6, -0.6), None),
                          (1, (5.4, 4.8, -3.6), (9, 7.2, -1), ('z', 22.5, (7, 6, -2))), (3, (8.8, 4.4, -3.8), (11.6, 6.8, -1.4), None)]
            else:
                hole = (3, 3, 13, 12)
                m.recess(hole, 4, tex('firebox_inside'), tex('firebox_inside'))
                m.ring((2, 2, 14, 13), hole, 0, 1, front)
                stones = [(0, (3.2, 3, -3.8), (7, 6.4, -0.6), None), (2, (7.2, 3, -3.6), (10.2, 5.8, -0.4), None), (1, (10.3, 3, -3.8), (12.9, 6.2, -0.8), None),
                          (1, (3.6, 6.2, -3.8), (6.8, 9, -1.2), ('z', 22.5, (5, 7.6, -2))), (3, (6.6, 5.8, -3.8), (10.4, 9.2, -0.9), None),
                          (2, (10, 6, -3.8), (12.8, 8.6, -1.4), ('z', -22.5, (11.4, 7.3, -2))), (0, (4.6, 8.6, -3.8), (8, 10.8, -1.8), None),
                          (1, (8.2, 8.8, -3.8), (11.4, 11, -1.8), ('z', 22.5, (9.8, 9.9, -2)))]
            if filled:
                for kind, a, b, rot in stones:
                    rock(m, kind, a, b, rot)
            model(f'closed_heater_{look}' + ('_filled' if filled else ''), m)
    states('closed_heater', {'facing': FACINGS, 'active': BOOL, 'look': LOOKS},
           lambda facing, active, look: variant(f'closed_heater_{look}' + ('_filled' if active == 'true' else ''), FACINGS[facing]))
    item('closed_heater', 'closed_heater_steel_filled')


def open_heater():
    """A mesh basket: the stones lie open, the flue goes up through the middle."""
    mesh, stones = tex('open_heater_mesh'), tex('heater_stones')
    for filled in (False, True):
        m = Model(stones, cutout=True)
        m.box((0, 0, -16), (16, 1, 0), {s: (tex('boiler_plate'), None if s in ('up', 'down') else [0, 0, 16, 1]) for s in ('front', 'back', 'left', 'right', 'up', 'down')})
        for x, z in ((0, -16), (15, -16), (0, -1), (15, -1)):
            m.swatch((x, 1, z), (x + 1, 13, z + 1), FITTINGS, *IRON, sides=('front', 'back', 'left', 'right'))
        for a, b, d in (((0, 13, -1), (16, 14, 0), 'x'), ((0, 13, -16), (16, 14, -15), 'x'), ((0, 13, -15), (1, 14, -1), 'z'), ((15, 13, -15), (16, 14, -1), 'z')):
            m.swatch(a, b, FITTINGS, *INOX)
        both = lambda uv, s1, s2: {s1: (mesh, uv), s2: (mesh, uv)}
        m.box((1, 1, -0.5), (15, 13, -0.5), both([1, 3, 15, 15], 'front', 'back'))
        m.box((1, 1, -15.5), (15, 13, -15.5), both([1, 3, 15, 15], 'front', 'back'))
        m.box((0.5, 1, -15), (0.5, 13, -1), both([1, 3, 15, 15], 'left', 'right'))
        m.box((15.5, 1, -15), (15.5, 13, -1), both([1, 3, 15, 15], 'left', 'right'))
        if filled:
            m.box((1.5, 1, -14.5), (14.5, 12.5, -1.5), {'front': (stones, [0, 3, 13, 14.5]), 'back': (stones, [3, 1, 16, 12.5]), 'left': (stones, [2, 4, 15, 15.5]),
                                                       'right': (stones, [1, 2, 14, 13.5]), 'up': (stones, [1, 1, 14, 14])})
            for kind, a, b, rot in ((0, (1.6, 11.5, -5.6), (6, 14.6, -1.6), None), (2, (6.4, 11.5, -5), (10.4, 14, -1.7), None), (1, (10.6, 11.5, -6), (14.4, 15, -1.8), None),
                                    (3, (1.7, 11.5, -10.4), (5.6, 15.4, -6), ('y', 22.5, (3.6, 13, -8))), (1, (5.4, 12, -10.6), (10.6, 16, -5.6), None),
                                    (2, (10.6, 11.5, -10.6), (14.4, 14.8, -6.4), ('y', -22.5, (12.5, 13, -8.5))), (1, (1.8, 11.5, -14.4), (6, 14.4, -10.6), None),
                                    (0, (6.2, 11.5, -14.3), (10, 15, -10.6), None), (2, (10.2, 11.5, -14.4), (14.3, 14.6, -10.8), None)):
                rock(m, kind, a, b, rot, sides=('front', 'back', 'left', 'right', 'up'))
        else:
            m.box((5, 1, -11), (11, 16, -5), {s: (tex('stove_cast_iron_side'), [5, 0, 11, 15]) for s in ('front', 'back', 'left', 'right')})
        model('open_heater' + ('_filled' if filled else ''), m)
    states('open_heater', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('open_heater' + ('_filled' if active == 'true' else ''), FACINGS[facing]))
    item('open_heater', 'open_heater_filled')


def barrel(m, y0, y1, texture, grow=0.0):
    """An upright copper or steel barrel, eight-sided as far as pixels allow."""
    for a, b in ((3, 1), (2, 2), (1, 3)):
        m.box((a - grow, y0, -16 + b - grow), (16 - a + grow, y1, -b + grow), {
            'front': (texture, [a, 16 - y1, 16 - a, 16 - y0]), 'back': (texture, [a, 16 - y1, 16 - a, 16 - y0]),
            'left': (texture, [b, 16 - y1, 16 - b, 16 - y0]), 'right': (texture, [b, 16 - y1, 16 - b, 16 - y0])})
    return m


def hoop(m, y0, y1, metal, grow):
    for a, b in ((3, 1), (2, 2), (1, 3)):
        lo, hi = (a - grow, y0, -16 + b - grow), (16 - a + grow, y1, -b + grow)
        w = min(8, hi[0] - lo[0]), min(8, hi[2] - lo[2])
        u, v = metal
        m.box(lo, hi, {'front': (FITTINGS, [u, v, u + 8, v + y1 - y0]), 'back': (FITTINGS, [u, v, u + 8, v + y1 - y0]),
                       'left': (FITTINGS, [u, v, u + 8, v + y1 - y0]), 'right': (FITTINGS, [u, v, u + 8, v + y1 - y0]),
                       'up': (FITTINGS, [u, v, u + w[0], v + w[1]])})
    return m


def boiler():
    plate, fit = tex('boiler_plate'), tex('boiler_fittings')
    for steam in (False, True):
        m = Model(tex('boiler_side'), cutout=True)
        for y0, y1 in ((0, 1), (15, 16)):
            m.box((0, y0, -16), (16, y1, 0), {s: (plate, None if s in ('up', 'down') else [0, 0, 16, 1]) for s in ('front', 'back', 'left', 'right', 'up', 'down')})
        for x, z in ((0, -16), (15, -16), (0, -1), (15, -1)):
            m.swatch((x, 1, z), (x + 1, 15, z + 1), FITTINGS, *IRON, sides=('front', 'back', 'left', 'right'))
        barrel(m, 1, 15, tex('boiler_side'))
        hoop(m, 2.5, 4, BRASS, 0.4)
        hoop(m, 12, 13.5, BRASS, 0.4)
        # pressure gauge
        g = 8 if steam else 0
        m.box((5, 5.5, -1), (11, 11.5, 0.2), {'front': (fit, [g, 0, g + 8, 8])})
        m.swatch((6, 5.5, -1), (10, 6.5, 0.1), FITTINGS, *BRASS, sides=('down',)).swatch((6, 10.5, -1), (10, 11.5, 0.1), FITTINGS, *BRASS, sides=('up',))
        m.swatch((5, 6.5, -1), (6, 10.5, 0.1), FITTINGS, *BRASS, sides=('left',)).swatch((10, 6.5, -1), (11, 10.5, 0.1), FITTINGS, *BRASS, sides=('right',))
        # steam pipe with a red valve
        m.swatch((12, 1, -1.8), (13.6, 15, -0.2), FITTINGS, *COPPER, sides=('front', 'left', 'right'))
        m.swatch((11.7, 7.5, -2), (13.9, 9.5, 0), FITTINGS, *BRASS, sides=('front', 'left', 'right', 'up', 'down'))
        m.swatch((12.5, 8.2, 0), (13.1, 8.8, 0.8), FITTINGS, *IRON)
        m.box((10.8, 6.5, 0.8), (14.8, 10.5, 0.8), {'front': (fit, [0, 8, 7, 15]), 'back': (fit, [0, 8, 7, 15])})
        model('boiler' + ('_on' if steam else ''), m)
    states('boiler', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('boiler' + ('_on' if active == 'true' else ''), FACINGS[facing]))
    item('boiler')


def water_tank():
    side, top = tex('water_tank_side'), tex('water_tank_top')
    for hot in (False, True):
        m = Model(side, cutout=True)
        m.box((1, 0, -15), (15, 13.5, -1), {'front': (side, None), 'back': (side, None), 'left': (side, None), 'right': (side, None), 'down': (top, None)})
        m.box((0.5, 13, -15.5), (15.5, 14.5, -0.5), {'up': (top, None), 'down': (top, None), 'front': (top, [0.5, 0, 15.5, 1.5]), 'back': (top, [0.5, 0, 15.5, 1.5]),
                                                   'left': (top, [0.5, 0, 15.5, 1.5]), 'right': (top, [0.5, 0, 15.5, 1.5])})
        m.box((3, 14.5, -13), (13, 15.5, -3), {'up': (top, None), 'front': (top, [3, 2, 13, 3]), 'back': (top, [3, 2, 13, 3]), 'left': (top, [3, 2, 13, 3]), 'right': (top, [3, 2, 13, 3])})
        m.box((4, 15.5, -12), (12, 16, -4), {'up': (tex('chimney_collar'), None), 'front': (top, [4, 2, 12, 2.5]), 'back': (top, [4, 2, 12, 2.5]), 'left': (top, [4, 2, 12, 2.5]), 'right': (top, [4, 2, 12, 2.5])})
        # sight glass: the column of water is blue while it is cold and red when it is hot
        u, glass = (4 if hot else 0), tex('water_tank_glass')
        m.swatch((10, 2.6, -1), (13, 11.6, -0.8), FITTINGS, *IRON, sides=('front', 'left', 'right', 'up', 'down'))
        m.box((10.5, 3.6, -0.8), (12.5, 10.6, 0), {'front': (glass, [u, 0, u + 2, 7]), 'left': (glass, [u, 0, u + 1, 7]), 'right': (glass, [u + 1, 0, u + 2, 7])})
        for y in (2.9, 10.3):
            m.swatch((10.2, y, -0.8), (12.8, y + 1, 0.3), FITTINGS, *BRASS, sides=('front', 'left', 'right', 'up', 'down'))
        # tap
        m.swatch((4, 4, -1), (6.4, 6.2, 1.6), FITTINGS, *BRASS).swatch((4.4, 2.6, 0.2), (6, 4, 1.4), FITTINGS, *BRASS, sides=('front', 'back', 'left', 'right', 'down'))
        m.swatch((4.8, 6.2, 0), (5.6, 7.2, 0.8), FITTINGS, *IRON)
        m.box((3.4, 7.2, 0), (7, 7.9, 0.8), {s: (tex('boiler_fittings'), [0, 11, 3, 12]) for s in ('front', 'back', 'left', 'right', 'up', 'down')})
        model('water_tank' + ('_hot' if hot else ''), m)
    states('water_tank', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('water_tank' + ('_hot' if active == 'true' else ''), FACINGS[facing]))
    item('water_tank')


def flue(m, y0=0, y1=16):
    side = tex('chimney')
    return m.box((4, y0, -12), (12, y1, -4), {s: (side, [4, 16 - y1, 12, 16 - y0]) for s in ('front', 'back', 'left', 'right')})


def flues():
    top = tex('chimney_top')
    m = flue(Model(tex('chimney')))
    m.box((4, 16, -12), (12, 16, -4), {'up': (top, None)})
    model('chimney', m)

    m = flue(Model(tex('chimney')), 0, 12)  # the last block of a flue: a crown of bricks
    m.box((3, 12, -13), (13, 15, -3), {'front': (top, [3, 0, 13, 3]), 'back': (top, [3, 0, 13, 3]), 'left': (top, [3, 0, 13, 3]), 'right': (top, [3, 0, 13, 3]),
                                       'up': (top, None), 'down': (top, None)})
    m.box((4, 15, -12), (12, 16, -4), {'front': (top, [4, 0, 12, 1]), 'back': (top, [4, 0, 12, 1]), 'left': (top, [4, 0, 12, 1]), 'right': (top, [4, 0, 12, 1]), 'up': (top, None)})
    model('chimney_crown', m)

    collar = tex('chimney_collar')
    model('chimney_collar', {'parent': 'minecraft:block/cube_all', 'textures': {'all': collar}})
    states('chimney', {'built_in': BOOL, 'top': BOOL}, lambda built_in, top: variant('chimney_collar' if built_in == 'true' else 'chimney_crown' if top == 'true' else 'chimney'))
    item('chimney', 'chimney_crown')

    for open_ in (False, True):
        m = flue(Model(tex('chimney')))
        m.box((4, 16, -12), (12, 16, -4), {'up': (top, None)})
        band = tex('damper_band')
        m.box((3.4, 6, -12.6), (12.6, 10, -3.4), {**{s: (band, [3, 6, 13, 10]) for s in ('front', 'back', 'left', 'right')}, 'up': (band, [3, 0, 13, 10]), 'down': (band, [3, 0, 13, 10])})
        z = 2 if open_ else -2.4  # the slide, and the knob it is pulled by
        m.swatch((5, 7.6, -4), (11, 8.4, z), FITTINGS, *INOX)
        m.swatch((7, 7, z), (9, 9, z + 1.2), FITTINGS, *BRASS)
        model('damper' + ('_open' if open_ else ''), m)
    states('damper', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('damper' + ('_open' if active == 'true' else ''), FACINGS[facing]))
    item('damper', 'damper_open')


def fuel_tunnels():
    for look in LOOKS:
        front = tex(f'fuel_tunnel_{look}_front')
        m = body_of(look, front, plain=True)
        m.pull(3, 3, 13, 13, 0, 1, front)
        m.swatch((10.4, 7, 1), (11.6, 10, 2), FITTINGS, *(BRASS if look == 'cast_iron' else INOX))
        m.swatch((2.5, 10, 0), (3.1, 12, 1.5), FITTINGS, *IRON).swatch((2.5, 4, 0), (3.1, 6, 1.5), FITTINGS, *IRON)
        model(f'fuel_tunnel_{look}', m)
    states('fuel_tunnel', {'facing': FACINGS, 'look': LOOKS}, lambda facing, look: variant(f'fuel_tunnel_{look}', FACINGS[facing]))
    item('fuel_tunnel', 'fuel_tunnel_steel')


def cladding():
    for i in range(3):
        model(f'stove_cladding_{i}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex(f'stove_cladding_{i}')}})
    write('blockstates/stove_cladding.json', {'variants': {'': [variant(f'stove_cladding_{i}') for i in range(3)]}})
    item('stove_cladding', 'stove_cladding_0')


# ================================================================================================ room devices

def steam_generator():
    side = tex('steam_generator_side')
    for lit in (False, True):
        front = tex('steam_generator_front' + ('_on' if lit else ''))
        m = Model(side)
        m.body(front=front, side=side, top=tex('steam_generator_top'), bottom=side)
        m.pull(2, 6, 10, 14, 0, 1, front)
        m.pull(12, 5, 14, 8, 0, 0.7, front)
        m.swatch((5.5, 16, -10.5), (10.5, 16.6, -5.5), FITTINGS, *INOX, sides=('front', 'back', 'left', 'right', 'up'))
        m.swatch((6.5, 16.6, -9.5), (9.5, 18, -6.5), FITTINGS, *BRASS, sides=('front', 'back', 'left', 'right', 'up'))
        if lit:  # the pilot lamp glows
            m.box((12, 1, 0.02), (13, 2, 0.02), {'front': (front, None)}, glow=True)
        model('steam_generator' + ('_on' if lit else ''), m)
    states('steam_generator', {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit: variant('steam_generator' + ('_on' if lit == 'true' else ''), FACINGS[facing]))
    item('steam_generator')


def warm_lounger():
    """A marble slab on a tiled body; copper pipes under the slab warm it."""
    top = tex('warm_lounger_top')
    for lit in (False, True):
        side = tex('warm_lounger_side' + ('_on' if lit else ''))
        m = Model(top)
        m.box((0, 13, -16), (16, 16, 0), {'up': (top, None), 'down': (top, None), **{s: (tex('warm_lounger_side'), [0, 0, 16, 3]) for s in ('front', 'back', 'left', 'right')}})
        m.box((0, 0, -15), (16, 13, -1), {'front': (side, [0, 3, 16, 16]), 'back': (side, [0, 3, 16, 16]), 'left': (side, [1, 3, 15, 16]),
                                         'right': (side, [1, 3, 15, 16]), 'down': (top, [0, 1, 16, 15])})
        for z in (-0.9, -16.0 + 0.0):
            m.box((0, 11, z), (16, 12.6, z + 0.9), {'front': (side, [0, 3, 16, 5]), 'back': (side, [0, 3, 16, 5]), 'up': (side, [0, 3, 16, 4]), 'down': (side, [0, 4, 16, 5])},
                  glow=lit)
        model('warm_lounger' + ('_on' if lit else ''), m)
    states('warm_lounger', {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit: variant('warm_lounger' + ('_on' if lit == 'true' else ''), FACINGS[facing]))
    item('warm_lounger')


# the outline of the dial, as boxes of whole pixels: (x0, y0, x1, y1)
DIAL = ((5, 13, 11, 14), (4, 12, 12, 13), (3, 11, 13, 12), (2, 5, 14, 11), (3, 4, 13, 5), (4, 3, 12, 4), (5, 2, 11, 3))


def bath_gauge():
    wood = tex('bath_gauge_wood')
    m = Model(wood)
    for x0, y0, x1, y1 in ((2, 1, 14, 15), (1, 2, 2, 14), (14, 2, 15, 14)):
        m.box((x0, y0, -16), (x1, y1, -15), {s: (wood, None if s in ('front', 'back') else [x0, 0, x1, 1] if s in ('up', 'down') else [0, 16 - y1, 1, 16 - y0])
                                             for s in ('front', 'back', 'left', 'right', 'up', 'down')})
    model('bath_gauge', m)
    for heat in range(8):
        dial = tex(f'bath_gauge_{heat}')
        m = Model(wood)
        for x0, y0, x1, y1 in DIAL:
            m.pull(x0, y0, x1, y1, -15, -14, dial)
        model(f'bath_gauge_dial_{heat}', m)
    for lit in (False, True):
        lamp = tex('bath_gauge_lamp' + ('_on' if lit else ''))
        m = Model(wood)
        m.box((12.5, 1.5, -15), (14, 3, -14), {s: (lamp, [0, 0, 8, 8]) for s in ('front', 'left', 'right', 'up', 'down')}, glow=lit)
        model('bath_gauge_lamp' + ('_on' if lit else ''), m)
    parts('bath_gauge',
          *[({'facing': f}, variant('bath_gauge', y)) for f, y in FACINGS.items()],
          *[({'facing': f, 'heat': str(h)}, variant(f'bath_gauge_dial_{h}', y)) for f, y in FACINGS.items() for h in range(8)],
          *[({'facing': f, 'active': a}, variant('bath_gauge_lamp' + ('_on' if a == 'true' else ''), y)) for f, y in FACINGS.items() for a in BOOL])
    flat_item('bath_gauge')


def smoke_vent():
    """A window in a wooden frame, black with soot inside; the shutter slides on two rails."""
    front, back, side = tex('smoke_vent_front'), tex('smoke_vent_back'), tex('smoke_vent_side')
    soot, shutter = tex('smoke_vent_soot'), tex('smoke_vent_shutter')
    x0, y0, x1, y1 = hole = (2, 4, 9, 12)
    for open_ in (False, True):
        m = Model(side)
        m.box((0, 0, -16), (16, 16, 0), {s: (side, None) for s in ('left', 'right', 'up', 'down')})
        m.front_with_hole(hole, front)
        for a0, b0, a1, b1 in ((0, y1, 16, 16), (0, 0, 16, y0), (0, y0, x0, y1), (x1, y0, 16, y1)):
            m.box((a0, b0, -16), (a1, b1, -16), {'back': (back, None)})
        m.box((x0, y0, -16), (x0, y1, 0), {'right': (soot, [0, 0, 16, 8])}).box((x1, y0, -16), (x1, y1, 0), {'left': (soot, [0, 0, 16, 8])})
        m.box((x0, y0, -16), (x1, y0, 0), {'up': (soot, [0, 0, 7, 16])}).box((x0, y1, -16), (x1, y1, 0), {'down': (soot, [7, 0, 14, 16])})
        m.pull(0, 12, 16, 14, 0, 1.2, front).pull(0, 2, 16, 4, 0, 1.2, front)
        a = 9 if open_ else 1.5
        w = 7 if open_ else 8
        m.box((a, 4, 0.1), (a + w, 12, 0.9), {'front': (shutter, [0, 4, w, 12]), 'back': (shutter, [0, 4, w, 12]), 'left': (shutter, [0, 4, 1, 12]), 'right': (shutter, [w - 1, 4, w, 12])})
        k = a + (2 if open_ else w - 2.5)
        m.swatch((k, 7, 0.9), (k + 1, 9, 2), FITTINGS, *IRON)
        model('smoke_vent' + ('_open' if open_ else ''), m)
    turn = {**{f: (0, y) for f, y in FACINGS.items()}, 'down': (90, 0), 'up': (270, 0)}
    states('smoke_vent', {'facing': turn, 'open': BOOL}, lambda facing, open: variant('smoke_vent' + ('_open' if open == 'true' else ''), turn[facing][1], turn[facing][0]))
    item('smoke_vent')


# ================================================================================================ plunge

def plunge_walls():
    side, top = tex('plunge_wall_wood'), tex('plunge_wall_wood_top')
    around = {'front': lambda a0, y0, a1, y1, d: ((a0, y0, 0), (a1, y1, d)), 'back': lambda a0, y0, a1, y1, d: ((a0, y0, -16 - d), (a1, y1, -16)),
              'left': lambda a0, y0, a1, y1, d: ((-d, y0, -a1), (0, y1, -a0)), 'right': lambda a0, y0, a1, y1, d: ((16, y0, -a1), (16 + d, y1, -a0))}

    def band(m, y0, y1, d, texture):
        """A hoop or a rim: stands out on all four sides."""
        for s, place in around.items():
            a, b = place(0, y0, 16, y1, d)
            m.box(a, b, {s: (texture, [0, 16 - y1, 16, 16 - y0]), 'up': (texture, [0, 16 - y1, 16, 16 - y1 + 1]), 'down': (texture, [0, 15 - y0, 16, 16 - y0])})

    m = Model(side).body(front=side, side=side, top=top)
    band(m, 11, 13, 0.5, side)
    band(m, 2, 4, 0.5, side)
    model('plunge_wall_wood', m)

    side, top = tex('plunge_wall_composite'), tex('plunge_wall_composite_top')
    m = Model(side).body(front=side, side=side, top=top)
    band(m, 13, 16, 0.5, side)
    band(m, 0, 3, 0.5, side)
    model('plunge_wall_composite', m)

    for i in range(4):
        model(f'plunge_wall_tile_{i}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex(f'plunge_wall_tile_{i}')}})
    for name in ('plunge_wall_wood', 'plunge_wall_composite'):
        write(f'blockstates/{name}.json', {'variants': {'': variant(name)}})
        item(name)
    write('blockstates/plunge_wall_tile.json', {'variants': {'': TILES}})
    item('plunge_wall_tile', 'plunge_wall_tile_0')


TILES = [variant(f'plunge_wall_tile_{i}', y) for i in range(4) for y in (0, 180)]


def plunge_bench():
    wood = tex('plunge_bench')
    m = Model(wood)
    for i in range(4):
        z = -16 + 0.5 + i * 4
        m.box((0, 6.5, z), (16, 8, z + 3), {'up': (wood, [0, i * 4, 16, i * 4 + 3]), 'down': (wood, [0, i * 4, 16, i * 4 + 3]), 'front': (wood, [0, i * 4, 16, i * 4 + 1.5]),
                                         'back': (wood, [0, i * 4, 16, i * 4 + 1.5]), 'left': (wood, [0, i * 4, 3, i * 4 + 1.5]), 'right': (wood, [13, i * 4, 16, i * 4 + 1.5])})
    for x in (1, 13):
        m.box((x, 0, -15), (x + 2, 6.5, -1), {'left': (wood, [1, 0, 15, 6.5]), 'right': (wood, [1, 8, 15, 14.5]), 'front': (wood, [x, 0, x + 2, 6.5]), 'back': (wood, [x, 0, x + 2, 6.5]),
                                           'down': (wood, [x, 1, x + 2, 15])})
    m.box((3, 3.5, -8.7), (13, 5, -7.3), {s: (wood, [3, 4, 13, 5.5]) for s in ('front', 'back', 'up', 'down')})
    model('plunge_bench', m)
    write('blockstates/plunge_bench.json', {'variants': {'': variant('plunge_bench')}})
    item('plunge_bench')


def plunge_stove():
    side, top = tex('plunge_stove_side'), tex('plunge_stove_top')
    for lit in (False, True):
        front = tex('plunge_stove_front' + ('_on' if lit else ''))
        m = Model(side, cutout=True).body(front=front, side=side, top=top, bottom=side)
        hole = (4, 5, 12, 11)
        firebox_inside(m, hole, 4, lit, [0, 2, 8, 8], [0, 8, 8, 13])
        m.ring((2, 3, 14, 13), hole, 0, 1, front)
        m.swatch((12.5, 6, 1), (13.5, 10, 2), FITTINGS, *IRON)
        m.swatch((1.5, 10, 0), (2, 12, 1.4), FITTINGS, *INOX).swatch((1.5, 4, 0), (2, 6, 1.4), FITTINGS, *INOX)
        # a short stovepipe with a hat
        m.swatch((5.8, 16, -10.2), (10.2, 21, -5.8), FITTINGS, *IRON, sides=('front', 'back', 'left', 'right'))
        m.swatch((5, 21, -11), (11, 22, -5), FITTINGS, *IRON)
        model('plunge_stove' + ('_on' if lit else ''), m)
    states('plunge_stove', {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit: variant('plunge_stove' + ('_on' if lit == 'true' else ''), FACINGS[facing]))
    item('plunge_stove')


def plunge_chiller():
    side = tex('plunge_chiller_side')
    for on in (False, True):
        front, fan = tex('plunge_chiller_front' + ('_on' if on else '')), tex('plunge_chiller_fan' + ('_on' if on else ''))
        m = Model(side, cutout=True).body(front=front, side=side, top=tex('plunge_chiller_top'), bottom=side)
        hole = (2, 4, 14, 15)
        m.recess(hole, 2, tex('firebox_inside'), None)
        m.box((2, 4, -2), (14, 15, -2), {'front': (fan, None)})
        # the guard: a cross of thin bars
        m.swatch((2.5, 9, 0), (13.5, 10, 0.6), FITTINGS, *INOX, sides=('front', 'up', 'down')).swatch((7.5, 4.5, 0), (8.5, 14.5, 0.6), FITTINGS, *INOX, sides=('front', 'left', 'right'))
        model('plunge_chiller' + ('_on' if on else ''), m)
    states('plunge_chiller', {'facing': FACINGS, 'powered': BOOL}, lambda facing, powered: variant('plunge_chiller' + ('_on' if powered == 'true' else ''), FACINGS[facing]))
    item('plunge_chiller')


def plunge_thermometer():
    """A wall block of the basin's own material with a thermometer on both sides."""
    for heat in range(8):
        t = tex(f'plunge_thermometer_{heat}')
        m = Model(tex('plunge_thermometer_0'))
        for z, s in ((0, 'front'), (-17, 'back')):
            m.box((5, 1, z), (11, 15, z + 1), {s: (t, [5, 1, 11, 15]), 'left': (t, [5, 1, 6, 15]), 'right': (t, [10, 1, 11, 15]), 'up': (t, [5, 1, 11, 2]), 'down': (t, [5, 14, 11, 15])})
        model(f'plunge_thermometer_{heat}', m)
    parts('plunge_thermometer',
          ({'wall': 'wood'}, variant('plunge_wall_wood')), ({'wall': 'composite'}, variant('plunge_wall_composite')), ({'wall': 'tile'}, TILES),
          *[({'facing': f, 'heat': str(h)}, variant(f'plunge_thermometer_{h}', y)) for f, y in FACINGS.items() for h in range(8)])
    m = Model(tex('plunge_wall_wood')).body(front=tex('plunge_wall_wood'), side=tex('plunge_wall_wood'), top=tex('plunge_wall_wood_top'))
    t = tex('plunge_thermometer_4')
    m.box((5, 1, 0), (11, 15, 1), {'front': (t, [5, 1, 11, 15]), 'left': (t, [5, 1, 6, 15]), 'right': (t, [10, 1, 11, 15]), 'up': (t, [5, 1, 11, 2]), 'down': (t, [5, 14, 11, 15])})
    model('plunge_thermometer_item', m)
    item('plunge_thermometer', 'plunge_thermometer_item')


def sawdust():
    for i in range(2):
        t = tex(f'sawdust_{i}')
        model(f'sawdust_{i}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': t}})
        m = Model(t).body(front=t, side=t, top=t, b=(16, 14, 0))
        for (x0, z0, x1, z1), h in ((((2, -13, 8, -8), 1), ((8, -7, 14, -2), 0.7)) if i == 0 else (((9, -14, 14, -9), 0.8), ((3, -7, 9, -3), 1))):
            m.box((x0, 14, z0), (x1, 14 + h, z1), {'up': (t, None), **{s: (t, [x0, 1, x1, 1 + h] if s in ('front', 'back') else [-z1, 1, -z0, 1 + h]) for s in ('front', 'back', 'left', 'right')}})
        model(f'sawdust_{i}_top', m)
    states('sawdust', {'covered': BOOL}, lambda covered: [variant(f'sawdust_{i}' + ('' if covered == 'true' else '_top'), y) for i in range(2) for y in (0, 90, 180, 270)])
    item('sawdust', 'sawdust_0')


# ================================================================================================ items

def items():
    flat_item('ladle', handheld=True, overrides=[{'predicate': {f'{NS}:filled': 0.5}, 'model': f'{NS}:item/ladle_filled'},
                                                 {'predicate': {f'{NS}:filled': 1.0}, 'model': f'{NS}:item/ladle_hot'}])
    for name in ('ladle_filled', 'ladle_hot', 'bath_broom'):
        flat_item(name, handheld=True)
    flat_item('scrub_mitt')


if __name__ == '__main__':
    for d in ('blockstates', 'models'):
        shutil.rmtree(os.path.join(ROOT, d), ignore_errors=True)
    fireboxes()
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
    smoke_vent()
    plunge_walls()
    plunge_bench()
    plunge_stove()
    plunge_chiller()
    plunge_thermometer()
    sawdust()
    items()
    print('models written to', os.path.normpath(ROOT))
