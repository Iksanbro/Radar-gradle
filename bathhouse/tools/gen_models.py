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


def item(name, block=None, front=False, lift=0):
    """front: the hand shows the front of the block, as with a furnace. lift: for something flat, that is held higher."""
    out = {'parent': f'{NS}:block/{block or name}'}
    if front or lift:
        right = {'rotation': [0, 135 if front else 45, 0], 'translation': [0, lift, 0], 'scale': [0.4] * 3}
        out['display'] = {'firstperson_righthand': right, 'firstperson_lefthand': {**right, 'rotation': [0, 135 if front else 225, 0]}}
    write(f'models/item/{name}.json', out)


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


def pointer(m, cx, cy, degrees, r0, r1, half, z0, z1, material):
    """Something small that points outwards from the centre of a dial, so many degrees clockwise from the top (a multiple of 22.5)."""
    side = round(degrees / 90)
    turn = 90 * side - degrees
    x0, y0, x1, y1 = ((-half, r0, half, r1), (r0, -half, r1, half), (-half, -r1, half, -r0), (-r1, -half, -r0, half))[side % 4]
    return m.swatch((cx + x0, cy + y0, z0), (cx + x1, cy + y1, z1), tex('bath_gauge_marks'), *material, sides=('front', 'left', 'right', 'up', 'down'),
                    rot=('z', turn, (cx, cy, z0)) if turn else None)


def needle(m, cx, cy, degrees, length, z):
    """The black needle of a pressure gauge with its hub."""
    pointer(m, cx, cy, degrees, -0.8, length, 0.3, z, z + 0.2, (12, 0))
    return m.swatch((cx - 0.5, cy - 0.5, z), (cx + 0.5, cy + 0.5, z + 0.4), FITTINGS, *IRON, sides=('front', 'left', 'right', 'up', 'down'))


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
        m.recess(hole, 2, tex('firebox_inside'), tex('firebox_inside'))
        m.box((3.6, 10.5, -1.6), (12.4, 12.5, -0.4), {'front': (coils, [1, 1, 9.8, 3]), 'up': (coils, [1, 1, 9.8, 2.2]), 'down': (coils, [1, 2, 9.8, 3.2]),
                                                      'left': (coils, [1, 1, 2.2, 3]), 'right': (coils, [1, 1, 2.2, 3])}, glow=lit)
        m.ring((1, 8, 15, 15), hole, 0, 0.6, front)
        m.swatch((11, 3, 0), (14, 6, 1), FITTINGS, *INOX).swatch((12, 4, 1), (13, 6, 1.6), FITTINGS, *IRON)
        # the top: a rim, and the coils a little below it
        m.box((0, 14, -16), (16, 14, 0), {'up': (coils, None)}, glow=lit)
        top = tex('heating_element_top')
        for a, b, inner in (((0, 14, -16), (2, 16, 0), 'right'), ((14, 14, -16), (16, 16, 0), 'left'), ((2, 14, -2), (14, 16, 0), 'back'), ((2, 14, -16), (14, 16, -14), 'front')):
            m.box(a, b, {'up': (top, None), inner: (top, [2, 0, 14, 2] if inner in ('front', 'back') else [0, 0, 16, 2])})
        model(f'heating_element{on}', m)
    for name in ('steel_firebox', 'cast_iron_firebox', 'brick_firebox', 'heating_element'):
        states(name, {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit, n=name: variant(n + ('_on' if lit == 'true' else ''), FACINGS[facing]))
        item(name, front=True)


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
    item('ash_pit', 'ash_pit_steel', front=True)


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
    item('closed_heater', 'closed_heater_steel_filled', front=True)


def open_heater():
    """A mesh basket: the stones lie open, the flue goes up through the middle."""
    mesh, stones = tex('open_heater_mesh'), tex('heater_stones')
    for filled, piped in ((False, False), (True, False), (False, True), (True, True)):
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
                                    (0, (6.2, 11.5, -14.3), (9.8, 15, -10.6), None), (2, (10.2, 11.5, -14.4), (14.3, 14.6, -10.8), None)):
                if not (piped and a == (5.4, 12, -10.6)):  # the stone in the middle makes way for the pipe
                    rock(m, kind, a, b, rot, sides=('front', 'back', 'left', 'right', 'up'))
        if piped:
            pipe_piece(m, 'y', 12 if filled else 1, 16)
            clamp_ring(m, 'y', 15, 16, True)
        elif not filled:
            m.box((5, 1, -11), (11, 16, -5), {**{s: (tex('stove_cast_iron_side'), [5, 0, 11, 15]) for s in ('front', 'back', 'left', 'right')}, 'up': (MOUTH, [5, 5, 11, 11])})
        model('open_heater' + ('_piped' if piped else '') + ('_filled' if filled else ''), m)
    states('open_heater', {'facing': FACINGS, 'active': BOOL, 'piped': BOOL}, lambda facing, active, piped: variant(
        'open_heater' + ('_piped' if piped == 'true' else '') + ('_filled' if active == 'true' else ''), FACINGS[facing]))
    item('open_heater', 'open_heater_filled')


def barrel(m, y0, y1, texture, grow=0.0):
    """An upright copper or steel barrel, eight-sided as far as pixels allow."""
    for a, b in ((3, 1), (2, 2), (1, 3)):
        m.box((a - grow, y0, -16 + b - grow), (16 - a + grow, y1, -b + grow), {
            'front': (texture, [a, 16 - y1, 16 - a, 16 - y0]), 'back': (texture, [a, 16 - y1, 16 - a, 16 - y0]),
            'left': (texture, [b, 16 - y1, 16 - b, 16 - y0]), 'right': (texture, [b, 16 - y1, 16 - b, 16 - y0])})
    return m


def boiler():
    plate, fit = tex('boiler_plate'), tex('boiler_fittings')
    for steam in (False, True):
        m = Model(tex('boiler_side'), cutout=True)
        for y0, y1 in ((0, 1), (15, 16)):
            m.box((0, y0, -16), (16, y1, 0), {s: (plate, None if s in ('up', 'down') else [0, 0, 16, 1]) for s in ('front', 'back', 'left', 'right', 'up', 'down')})
        for x, z in ((0, -16), (15, -16), (0, -1), (15, -1)):
            for y in (1, 8):
                m.swatch((x, y, z), (x + 1, y + 7, z + 1), FITTINGS, *IRON, sides=('front', 'back', 'left', 'right'))
        barrel(m, 1, 15, tex('boiler_side'))
        band(m, 2.5, 4, 7.4, BRASS_HOOP, 6.9)
        band(m, 12, 13.5, 7.4, BRASS_HOOP, 6.9)
        # pressure gauge
        x = 3.4
        m.box((x, 5.5, -1), (x + 6, 11.5, 0.2), {'front': (fit, [0, 0, 8, 8])})
        needle(m, x + 3, 8.1, 22.5 if steam else -112.5, 2, 0.2)
        m.swatch((x + 1, 5.5, -1), (x + 5, 6.5, 0.1), FITTINGS, *BRASS, sides=('down',)).swatch((x + 1, 10.5, -1), (x + 5, 11.5, 0.1), FITTINGS, *BRASS, sides=('up',))
        m.swatch((x, 6.5, -1), (x + 1, 10.5, 0.1), FITTINGS, *BRASS, sides=('left',)).swatch((x + 5, 6.5, -1), (x + 6, 10.5, 0.1), FITTINGS, *BRASS, sides=('right',))
        # steam pipe with a red valve
        for y in (1, 8):
            m.swatch((12, y, -1.8), (13.6, y + 7, -0.2), FITTINGS, *COPPER, sides=('front', 'left', 'right'))
        m.swatch((11.7, 7.5, -2), (13.9, 9.5, 0), FITTINGS, *BRASS, sides=('front', 'left', 'right', 'up', 'down'))
        m.swatch((12.5, 8.2, 0), (13.1, 8.8, 1.1), FITTINGS, *IRON)
        m.box((10.3, 6, 0.8), (15.3, 11, 0.8), {'front': (fit, [0, 8, 5, 13]), 'back': (fit, [0, 8, 5, 13])})
        model('boiler' + ('_on' if steam else ''), m)
    states('boiler', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('boiler' + ('_on' if active == 'true' else ''), FACINGS[facing]))
    item('boiler', front=True)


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
        m.box((3.4, 7.2, 0), (7, 7.9, 0.8), {s: (tex('boiler_fittings'), [9, 9, 9.8 if s in ('left', 'right') else 12.6, 9.7]) for s in ('front', 'back', 'left', 'right', 'up', 'down')})
        model('water_tank' + ('_hot' if hot else ''), m)
    states('water_tank', {'facing': FACINGS, 'active': BOOL}, lambda facing, active: variant('water_tank' + ('_hot' if active == 'true' else ''), FACINGS[facing]))
    item('water_tank', front=True)


# Flues. Every state is one model: the arms go where the block is joined to something, or out into the open.
UP, DOWN = 'U', 'D'
COMPASS = 'NESW'


def brick_flue(joints, arms):
    side, run, top = tex('chimney'), tex('chimney_run'), tex('chimney_top')
    m = Model(side)
    lying = [d for d in arms if d in COMPASS]
    if not lying:
        crown = UP not in joints
        y1 = 12 if crown else 16
        m.box((4, 0, -12), (12, y1, -4), {**{s: (side, [4, 16 - y1, 12, 16]) for s in ('front', 'back', 'left', 'right')}, 'down': (top, None)})
        if crown:
            m.box((3, 12, -13), (13, 15, -3), {'front': (top, [3, 0, 13, 3]), 'back': (top, [3, 0, 13, 3]), 'left': (top, [3, 0, 13, 3]), 'right': (top, [3, 0, 13, 3]),
                                               'up': (top, None), 'down': (top, None)})
            m.box((4, 15, -12), (12, 16, -4), {'front': (top, [4, 0, 12, 1]), 'back': (top, [4, 0, 12, 1]), 'left': (top, [4, 0, 12, 1]), 'right': (top, [4, 0, 12, 1]), 'up': (top, None)})
        else:
            m.box((4, 16, -12), (12, 16, -4), {'up': (top, None)})
        return m
    # the middle, without the sides the arms start from
    lengthwise = 'N' in arms or 'S' in arms
    faces = {}
    for face, d in (('front', 'N'), ('back', 'S'), ('left', 'E'), ('right', 'W')):
        if d not in arms:
            faces[face] = (run if UP not in arms and DOWN not in arms else side, None)
    for face, d in (('up', UP), ('down', DOWN)):
        if d not in arms:
            faces[face] = (run, [4, 4, 12, 12], 90 if lengthwise else 0)
    m.box((4, 4, -12), (12, 12, -4), faces)
    if UP in arms:
        m.box((4, 12, -12), (12, 16, -4), {**{s: (side, [4, 0, 12, 4]) for s in ('front', 'back', 'left', 'right')}, 'up': (top, None)})
    if DOWN in arms:
        m.box((4, 0, -12), (12, 4, -4), {**{s: (side, [4, 12, 12, 16]) for s in ('front', 'back', 'left', 'right')}, 'down': (top, None)})
    for d in lying:
        mouth = d not in joints
        near = 4 if mouth else 0  # where the wall of the pipe ends, counted from the side of the block
        if near < 4:
            brick_arm(m, d, near, 4, 4, run, None)
        if mouth:
            brick_arm(m, d, 1, 4, 5, None, top, inner=True)
            brick_arm(m, d, 0, 1, 4, None, top)
        else:
            arm_box(m, d, 0, 0, 4, 4, {'end': (top, [4, 4, 12, 12])})
    return m


def arm_box(m, d, near, far, rx, ry, faces):
    """A box lying along a horizontal direction d, from near to far counted from that side of the block; rx and ry are half
    its width and height. faces: 'end' (outwards), 'inner', 'up', 'down' and the two flanks 'flank'."""
    if d in 'NS':
        z0, z1 = (-far, -near) if d == 'N' else (-16 + near, -16 + far)
        a, b = (8 - rx, 8 - ry, z0), (8 + rx, 8 + ry, z1)
        names = {'end': 'front' if d == 'N' else 'back', 'inner': 'back' if d == 'N' else 'front'}
        flanks = ('left', 'right')
    else:
        x0, x1 = (near, far) if d == 'E' else (16 - far, 16 - near)
        a, b = (x0, 8 - ry, -8 - rx), (x1, 8 + ry, -8 + rx)
        names = {'end': 'left' if d == 'E' else 'right', 'inner': 'right' if d == 'E' else 'left'}
        flanks = ('front', 'back')
    out = {}
    for key, f in faces.items():
        if key == 'flank':
            for side in flanks:
                out[side] = f(side, a, b) if callable(f) else f
        elif key in ('up', 'down'):
            out[key] = f(key, a, b) if callable(f) else f
        else:
            out[names[key]] = f
    m.box(a, b, out)
    return m


def brick_arm(m, d, near, far, r, texture, plain, inner=False):
    """Bricks that lie along the arm; or, for the ring around its mouth, a plain strip of the crown."""
    if texture:
        def flat(side, a, b):  # the courses follow the arm
            if d in 'EW':
                return (texture, None)
            z0, z1 = -b[2], -a[2]
            return (texture, [z0, 4, z1, 12] if side == 'up' else [16 - z1, 4, 16 - z0, 12], 90)
        return arm_box(m, d, near, far, r, r, {'flank': (texture, None), 'up': flat, 'down': flat})
    w = far - near
    strip = lambda side, a, b: (plain, [8 - r, 0, 8 + r, w], 0 if side in ('up', 'down') and d in 'NS' else 90)
    faces = {'flank': strip, 'up': strip, 'down': strip, 'end': (plain, [8 - r, 8 - r, 8 + r, 8 + r])}
    if inner:
        faces['inner'] = (plain, [8 - r, 8 - r, 8 + r, 8 + r])
    return arm_box(m, d, near, far, r, r, faces)


PIPE = 3


MOUTH, SHEET = tex('stove_pipe_end'), FITTINGS  # what the end of a pipe looks like: open, or a plain ring of steel


def pipe_piece(m, axis, lo, hi, texture=None, r=PIPE, row=None, ends=(None, None), notch=1):
    """A length of pipe along an axis ('y', 'z' or 'x' as the viewer sees them), round as far as pixels allow.
    row: take the sides from that row of the fittings (clamps); ends: pictures for the lower and the upper end."""
    pipe, fit = tex('stove_pipe'), tex('stove_pipe_end')
    texture = texture or pipe
    for rx, ry in ((r, r - notch), (r - notch, r)):
        if axis == 'y':
            a, b = (8 - rx, lo, -8 - ry), (8 + rx, hi, -8 + ry)
            half = {'front': rx, 'back': rx, 'left': ry, 'right': ry}
            lower, upper = 'down', 'up'
        elif axis == 'z':
            a, b = (8 - rx, 8 - ry, lo), (8 + rx, 8 + ry, hi)
            half = {'up': rx, 'down': rx, 'left': ry, 'right': ry}
            lower, upper = 'back', 'front'
        else:
            a, b = (lo, 8 - ry, -8 - rx), (hi, 8 + ry, -8 + rx)
            half = {'up': rx, 'down': rx, 'front': ry, 'back': ry}
            lower, upper = 'left', 'right'
        faces = {}
        for side, h in half.items():
            if row is not None:
                uv = [8 - h, row, 8 + h, row + 1]
                faces[side] = (fit, uv, 0 if axis == 'y' or (axis == 'z' and side in ('up', 'down')) else 90)
            elif axis == 'y':
                faces[side] = (texture, [8 - h, 16 - hi, 8 + h, 16 - lo])
            elif axis == 'z':
                z0, z1 = -hi, -lo  # as the block counts them
                faces[side] = {'up': (texture, [8 - h, z0, 8 + h, z1]), 'down': (texture, [8 - h, 16 - z1, 8 + h, 16 - z0]),
                               'left': (texture, [8 - h, z0, 8 + h, z1], 90), 'right': (texture, [8 - h, 16 - z1, 8 + h, 16 - z0], 90)}[side]
            else:
                x0, x1 = 16 - hi, 16 - lo
                faces[side] = {'up': (texture, [8 - h, x0, 8 + h, x1], 90), 'down': (texture, [8 - h, x0, 8 + h, x1], 90),
                               'front': (texture, [8 - h, x0, 8 + h, x1], 90), 'back': (texture, [8 - h, 16 - x1, 8 + h, 16 - x0], 90)}[side]
        for side, picture in ((lower, ends[0]), (upper, ends[1])):
            if picture == SHEET:
                faces[side] = (picture, [4 - rx, 4 - ry, 4 + rx, 4 + ry])
            elif picture:
                faces[side] = (picture, [8 - rx, 8 - ry, 8 + rx, 8 + ry])
        m.box(a, b, faces)
    return m


def clamp_ring(m, axis, lo, hi, lit, r=PIPE + 0.5):
    """A clamp around the pipe. Where it closes the block, the pipe ends there: the hole shows."""
    edges = {'y': (0, 16), 'z': (-16, 0), 'x': (0, 16)}[axis]
    return pipe_piece(m, axis, lo, hi, r=r, row=0 if lit else 1, ends=(MOUTH if lo == edges[0] else SHEET, MOUTH if hi == edges[1] else SHEET))


def steel_flue(joints, arms):
    knee, cap = tex('stove_pipe_knee'), tex('stove_pipe_cap')
    m = Model(tex('stove_pipe'))
    lying = [d for d in arms if d in COMPASS]
    if not lying:
        capped = UP not in joints
        top = 11 if capped else 16
        pipe_piece(m, 'y', 0, top, ends=(None, MOUTH if capped else None))
        clamp_ring(m, 'y', 0, 1, False)
        if not capped:
            clamp_ring(m, 'y', 15, 16, True)
        else:
            for x, z in ((5.2, -10.8), (10, -10.8), (5.2, -6), (10, -6)):
                m.swatch((x, 11, z), (x + 0.8, 13.5, z + 0.8), FITTINGS, *IRON, sides=('front', 'back', 'left', 'right'))
            m.box((3, 13, -13), (13, 14, -3), {**{s: (cap, [3, 1, 13, 2]) for s in ('front', 'back', 'left', 'right')}, 'up': (cap, [3, 3, 13, 13]), 'down': (cap, [3, 3, 13, 13])})
            m.box((5, 14, -11), (11, 15, -5), {**{s: (cap, [5, 1, 11, 2]) for s in ('front', 'back', 'left', 'right')}, 'up': (cap, [5, 5, 11, 11])})
        return m
    straight = set(arms) in ({'N', 'S'}, {'E', 'W'})
    if straight:
        axis = 'z' if 'N' in arms else 'x'
        lo, hi = (-16, 0) if axis == 'z' else (0, 16)
        pipe_piece(m, axis, lo, hi)
        clamp_ring(m, axis, lo, lo + 1, True)
        clamp_ring(m, axis, hi - 1, hi, True)
        return m
    k = PIPE + 0.4
    m.box((8 - k, 8 - k, -8 - k), (8 + k, 8 + k, -8 + k), {f: (knee, [4, 4, 12, 12]) for f in ('front', 'back', 'left', 'right', 'up', 'down')})
    for d in arms:
        axis, lo, hi, out = {'U': ('y', 11, 16, 1), 'D': ('y', 0, 5, 0), 'N': ('z', -5, 0, 1), 'S': ('z', -16, -11, 0), 'E': ('x', 0, 5, 0), 'W': ('x', 11, 16, 1)}[d]
        pipe_piece(m, axis, lo, hi)
        clamp_ring(m, axis, *((hi - 1, hi) if out else (lo, lo + 1)), d != 'D')
    return m


def flue_states(name, build, collar):
    """All ways a flue block can be joined; those that only differ by a turn share a model."""
    written = {}

    def pick(built_in, top, down, north, east, south, west):
        if built_in == 'true':
            return variant(collar)
        joints = (UP if top == 'false' else '') + (DOWN if down == 'true' else '')
        around = ''.join(c for c, v in zip(COMPASS, (north, east, south, west)) if v == 'true')
        # turn it until it is written the shortest way
        turns = [(''.join(c for c in COMPASS if COMPASS[(COMPASS.index(c) + k) % 4] in around), k) for k in range(4)]
        around, k = min(turns, key=lambda t: ([COMPASS.index(c) for c in t[0]], t[1]))
        joints += around
        arms = joints or UP + DOWN
        if len(joints) == 1:
            arms += {'U': 'D', 'D': 'U', 'N': 'S', 'S': 'N', 'E': 'W', 'W': 'E'}[joints]
        key = name + '_' + (joints.lower() or 'alone')
        if key not in written:
            written[key] = build(joints, arms)
            model(key, written[key])
        return variant(key, k * 90)
    states(name, {'built_in': BOOL, 'top': BOOL, 'down': BOOL, 'north': BOOL, 'east': BOOL, 'south': BOOL, 'west': BOOL}, pick)


def flues():
    top = tex('chimney_top')
    model('chimney_collar', {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex('chimney_collar')}})
    flue_states('chimney', brick_flue, 'chimney_collar')
    item('chimney', 'chimney_alone')
    flue_states('stove_pipe', steel_flue, 'chimney_collar')
    item('stove_pipe', 'stove_pipe_ud')

    for open_ in (False, True):
        m = Model(tex('chimney'))
        m.box((4, 0, -12), (12, 16, -4), {**{s: (tex('chimney'), [4, 0, 12, 16]) for s in ('front', 'back', 'left', 'right')}, 'up': (top, None), 'down': (top, None)})
        band = tex('damper_band')
        m.box((3.4, 6, -12.6), (12.6, 10, -3.4), {**{s: (band, [3, 6, 13, 10]) for s in ('front', 'back', 'left', 'right')}, 'up': (band, [3, 0, 13, 10]), 'down': (band, [3, 0, 13, 10])})
        z = 2 if open_ else -2.4  # the slide, and the knob it is pulled by
        m.swatch((5, 7.6, -4), (11, 8.4, z), FITTINGS, *INOX)
        m.swatch((7, 7, z), (9, 9, z + 1.2), FITTINGS, *BRASS)
        model('damper' + ('_open' if open_ else ''), m)

        m = Model(tex('stove_pipe'))  # in a steel pipe: a flap, and a lever that lies the way the flap does
        pipe_piece(m, 'y', 0, 16)
        clamp_ring(m, 'y', 0, 1, False)
        clamp_ring(m, 'y', 15, 16, True)
        clamp_ring(m, 'y', 6, 7, False, r=PIPE + 0.6)
        clamp_ring(m, 'y', 9, 10, True, r=PIPE + 0.6)
        m.swatch((7, 7, -5), (9, 9, -3), FITTINGS, *IRON)
        if open_:
            m.swatch((7.2, 4.5, -3), (8.8, 11.5, -2.2), FITTINGS, *BRASS)
        else:
            m.swatch((4.5, 7.2, -3), (11.5, 8.8, -2.2), FITTINGS, *BRASS)
        model('damper_steel' + ('_open' if open_ else ''), m)
    states('damper', {'facing': FACINGS, 'active': BOOL, 'piped': BOOL}, lambda facing, active, piped: variant(
        'damper' + ('_steel' if piped == 'true' else '') + ('_open' if active == 'true' else ''), FACINGS[facing]))
    item('damper', 'damper_open', front=True)


def fuel_tunnels():
    for look in LOOKS:
        front = tex(f'fuel_tunnel_{look}_front')
        m = body_of(look, front, plain=True)
        m.pull(3, 3, 13, 13, 0, 1, front)
        m.swatch((10.4, 7, 1), (11.6, 10, 2), FITTINGS, *(BRASS if look == 'cast_iron' else INOX))
        m.swatch((2.5, 10, 0), (3.1, 12, 1.5), FITTINGS, *IRON).swatch((2.5, 4, 0), (3.1, 6, 1.5), FITTINGS, *IRON)
        model(f'fuel_tunnel_{look}', m)
    states('fuel_tunnel', {'facing': FACINGS, 'look': LOOKS}, lambda facing, look: variant(f'fuel_tunnel_{look}', FACINGS[facing]))
    item('fuel_tunnel', 'fuel_tunnel_steel', front=True)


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
        needle(m, 6, 9.5, 22.5 if lit else -112.5, 2.6, 1)
        m.pull(12, 5, 14, 8, 0, 0.7, front)
        # the safety valve; lower than the bottom of a basin that somebody may put on top
        m.swatch((5.5, 16, -10.5), (10.5, 16.4, -5.5), FITTINGS, *INOX, sides=('front', 'back', 'left', 'right', 'up'))
        m.swatch((6.5, 16.4, -9.5), (9.5, 16.9, -6.5), FITTINGS, *BRASS, sides=('front', 'back', 'left', 'right', 'up'))
        if lit:  # the pilot lamp glows
            m.box((12, 1, 0.02), (13, 2, 0.02), {'front': (front, None)}, glow=True)
        model('steam_generator' + ('_on' if lit else ''), m)
    states('steam_generator', {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit: variant('steam_generator' + ('_on' if lit == 'true' else ''), FACINGS[facing]))
    item('steam_generator', front=True)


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
            m.box((0, 11, z), (16, 12.6, z + 0.9), {'front': (side, [0, 3, 16, 5]), 'back': (side, [0, 3, 16, 5]), 'up': (side, [0, 3, 16, 4]), 'down': (side, [0, 4, 16, 5]),
                                                   'left': (side, [0, 3, 1, 5]), 'right': (side, [15, 3, 16, 5])}, glow=lit)
        model('warm_lounger' + ('_on' if lit else ''), m)
    states('warm_lounger', {'facing': FACINGS, 'lit': BOOL}, lambda facing, lit: variant('warm_lounger' + ('_on' if lit == 'true' else ''), FACINGS[facing]))
    item('warm_lounger', front=True)


# the outline of the dial, as boxes of whole pixels: (x0, y0, x1, y1)
DIAL = ((5, 13, 11, 14), (4, 12, 12, 13), (3, 11, 13, 12), (2, 5, 14, 11), (3, 4, 13, 5), (4, 3, 12, 4), (5, 2, 11, 3))


GAUGE_DIALS = ((4.25, 10.5), (11.75, 10.5))  # centres; GaugeRenderer draws the needles there and the numbers on the plates


def gauge_board():
    """The board with everything that never moves."""
    wood, face = tex('bath_gauge_wood'), tex('bath_gauge_face')
    m = Model(wood)
    m.box((0, 2, -16), (16, 15, -15), {'front': (wood, None), 'back': (wood, None), 'left': (wood, [15, 1, 16, 14]), 'right': (wood, [0, 1, 1, 14]),
                                       'up': (wood, [0, 1, 16, 2]), 'down': (wood, [0, 13, 16, 14])})
    glow = {'block_light': 7}  # the faces shimmer a little, so that one can read them in a dark bath
    for i, (cx, cy) in enumerate(GAUGE_DIALS):
        u = 8 * i
        for x0, y0, x1, y1 in ((-2.7, -2.2, 2.7, 2.2), (-2.2, 2.2, 2.2, 2.7), (-2.2, -2.7, 2.2, -2.2)):  # the face, without the corners that would stick out of the ring
            m.box((cx + x0, cy + y0, -14.7), (cx + x1, cy + y1, -14.7), {'front': (face, [u + 3.5 + x0, 3.5 - y1, u + 3.5 + x1, 3.5 - y0])}, glow=glow)
        for angle in (0, 45):  # an eight-sided brass ring
            for side in range(4):
                ring_piece(m, cx, cy, side, angle, face)
        m.box((cx - 3.3, 2.7, -15), (cx + 3.3, 5.7, -14.7), {'front': (face, [u, 8, u + 6.6, 11]), 'up': (face, [u, 12, u + 6.6, 12.3]), 'down': (face, [u, 15, u + 6.6, 15.3]),
                                                             'left': (face, [0, 12, 0.3, 15]), 'right': (face, [0, 12, 0.3, 15])}, glow=glow)
    for x, y in ((8, 7.4),):  # a nail
        m.swatch((x - 0.5, y - 0.5, -15), (x + 0.5, y + 0.5, -14.6), face, 4, 12, sides=('front', 'left', 'right', 'up', 'down'))
    return m


def on_dial(m, dial, degrees, r0, r1, half, z0, z1, material):
    """Something small on one of the gauge's two dials."""
    return pointer(m, *GAUGE_DIALS[dial], degrees, r0, r1, half, z0, z1, material)


def gauge_item():
    """As it hangs on the wall of a good steam lodge. In the world GaugeRenderer draws the scales and the needles."""
    m = gauge_board()
    marks = tex('bath_gauge_marks')
    aqua, gold, red, blue, dark = ((3 * i, 0) for i in range(5))
    for dial, zones in enumerate((((-45, aqua), (0, gold), (22.5, gold), (45, red), (67.5, red), (90, red)),
                                  ((-112.5, red), (-22.5, gold), (0, gold), (22.5, gold), (45, gold), (112.5, aqua)))):
        for degrees, color in zones:
            on_dial(m, dial, degrees, 1.75, 2.5, 0.5, -14.7, -14.65, color)
        on_dial(m, dial, (22.5, 0)[dial], -0.9, 2.2, 0.25, -14.6, -14.35, (red, blue)[dial])
        cx, cy = GAUGE_DIALS[dial]
        m.swatch((cx - 0.45, cy - 0.45, -14.7), (cx + 0.45, cy + 0.45, -14.15), marks, *dark, sides=('front', 'left', 'right', 'up', 'down'))
        for x0, x1 in ((-2.2, -0.7), (-0.2, 1.3), (1.8, 2.4)):  # something is written on the plates
            m.swatch((cx + x0, 3.4, -14.7), (cx + x1, 5, -14.65), marks, *(red, blue)[dial], sides=('front',))
    m.swatch((7.2, 13, -15), (8.8, 14.6, -14.2), tex('bath_gauge_lamp_on'), 1, 1, sides=('front', 'left', 'right', 'up', 'down'))
    hand = {'rotation': [0, 172, -4], 'translation': [-1.6, 3.6, 4.4], 'scale': [0.5] * 3}
    held = {'rotation': [68, 180, 0], 'translation': [0, 3.4, 5], 'scale': [0.5] * 3}
    write('models/item/bath_gauge.json', {'gui_light': 'front', **m.json(display={
        'gui': {'rotation': [0, 180, 0], 'translation': [0, -0.5, 0]}, 'fixed': {'translation': [0, -0.5, -7.5]},
        'ground': {'translation': [0, 2, -3.75], 'scale': [0.5] * 3}, 'head': {'translation': [0, 6, -14.5]},
        'firstperson_righthand': hand, 'firstperson_lefthand': hand, 'thirdperson_righthand': held, 'thirdperson_lefthand': held})})


def bath_gauge():
    wood = tex('bath_gauge_wood')
    model('bath_gauge', gauge_board())
    for lit in (False, True):
        lamp = tex('bath_gauge_lamp' + ('_on' if lit else ''))
        m = Model(wood)
        m.box((7.2, 13, -15), (8.8, 14.6, -14.2), {s: (lamp, [0, 0, 8, 8]) for s in ('front', 'left', 'right', 'up', 'down')}, glow=lit)
        model('bath_gauge_lamp' + ('_on' if lit else ''), m)
    parts('bath_gauge',
          *[({'facing': f}, variant('bath_gauge', y)) for f, y in FACINGS.items()],
          *[({'facing': f, 'active': a}, variant('bath_gauge_lamp' + ('_on' if a == 'true' else ''), y)) for f, y in FACINGS.items() for a in BOOL])
    gauge_item()
    flat_item('hand_thermometer', 'hand_thermometer_1', handheld=True,
              overrides=[{'predicate': {f'{NS}:reading': n / 10}, 'model': f'{NS}:item/hand_thermometer_{i}'} for i, n in enumerate((0, 1, 2, 3, 4))])
    for i in range(5):
        hand_thermometer(i)


def bath_board():
    """A slate in a wooden frame, one model for either half, with chalk on the ledge of one and a felt on the other's."""
    wood, things = tex('bath_board_wood'), tex('bath_board_chalk')
    for half in ('left', 'right'):
        left = half == 'left'
        front = tex('bath_board_' + half)
        m = Model(wood)
        m.box((0, 0, -16), (16, 16, -15.2), {'front': (front, None), 'back': (wood, None), 'up': (wood, [0, 0, 16, 1]), 'down': (wood, [0, 1, 16, 2]),
                                              ('left' if left else 'right'): (wood, [0, 0, 1, 16])})
        end = 'left' if left else 'right'
        m.pull(0, 15, 16, 16, -15.2, -14.6, front, sides=('front', 'up', 'down', end))
        x = 0 if left else 15
        m.pull(x, 2, x + 1, 15, -15.2, -14.6, front, sides=('front', 'left', 'right'))
        m.pull(0, 0, 16, 2, -15.2, -13.4, front, sides=('front', 'up', 'down', end))
        if left:
            m.swatch((4.5, 2, -14.9), (7.5, 2.8, -14.1), things, 0, 0, sides=('front', 'left', 'right', 'up'))
            m.swatch((8.7, 2, -14.7), (10.7, 2.7, -14.0), things, 8, 0, sides=('front', 'left', 'right', 'up'))
        else:
            m.swatch((7, 2, -15.1), (11, 2.6, -13.8), things, 0, 8, sides=('front', 'left', 'right', 'up'))
            m.swatch((7.4, 2.6, -14.9), (10.6, 3.2, -14.0), things, 8, 8, sides=('front', 'left', 'right', 'up'))
        model('bath_board_' + half, m)
    states('bath_board', {'facing': FACINGS, 'half': ('left', 'right')}, lambda facing, half: variant('bath_board_' + half, FACINGS[facing]))
    flat_item('bath_board')


def hand_thermometer(i):
    """A picture in the inventory, a solid thing in the hand: the same picture, with the glass standing out of the board."""
    t = f'{NS}:item/hand_thermometer_{i}'
    m = Model(t)
    edge = [5, 2, 6, 14]
    m.box((5, 2, -8.8), (11, 15, -7.4), {'front': (t, [5, 1, 11, 14]), 'back': (t, [6, 3, 7, 11]), 'left': (t, edge), 'right': (t, edge),
                                         'up': (t, [5, 1, 11, 2]), 'down': (t, [6, 15, 10, 16])})
    m.box((6, 1, -8.8), (10, 2, -7.4), {'front': (t, [6, 15, 10, 16]), 'back': (t, [6, 15, 10, 16]), 'left': (t, [6, 15, 7, 16]), 'right': (t, [6, 15, 7, 16]), 'down': (t, [6, 15, 10, 16])})
    m.box((7, 5, -7.4), (9, 13, -6.6), {'front': (t, [7, 3, 9, 11]), 'left': (t, [7, 3, 8, 11]), 'right': (t, [8, 3, 9, 11]), 'up': (t, [7, 3, 9, 4])})
    m.box((6, 2, -7.4), (10, 5, -6.3), {'front': (t, [6, 11, 10, 14]), 'left': (t, [6, 12, 7, 14]), 'right': (t, [9, 12, 10, 14]), 'up': (t, [6, 12, 9, 13]), 'down': (t, [6, 13, 9, 14])})
    first = {'rotation': [0, 172, -4], 'translation': [-0.6, 4.4, 0.8], 'scale': [0.45] * 3}
    third = {'rotation': [68, 180, 0], 'translation': [0, 3.6, 1.6], 'scale': [0.62] * 3}
    solid = m.json(display={'firstperson_righthand': first, 'firstperson_lefthand': first, 'thirdperson_righthand': third, 'thirdperson_lefthand': third})
    flat_or_solid(f'hand_thermometer_{i}', t, solid)


def ring_piece(m, cx, cy, side, angle, texture):
    """One of the eight sides of a dial's ring: 3 long, 0.9 wide."""
    r, w, l = 3.5, 0.9, 1.45
    x0, y0, x1, y1 = ((cx - l, cy + r - w, cx + l, cy + r), (cx + r - w, cy - l, cx + r, cy + l), (cx - l, cy - r, cx + l, cy - r + w), (cx - r, cy - l, cx - r + w, cy + l))[side]
    m.swatch((x0, y0, -15), (x1, y1, -14.16 if angle else -14.1), texture, 3 * side, 12.5, sides=('front', 'left', 'right') if side % 2 else ('front', 'up', 'down'), rot=('z', angle, (cx, cy, -15)) if angle else None)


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
    item('smoke_vent', front=True)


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
                                           'down': (wood, [x, 1, x + 2, 15]), 'up': (wood, [x, 1, x + 2, 15])})
    m.box((3, 3.5, -8.7), (13, 5, -7.3), {s: (wood, [3, 4, 13, 5.5]) for s in ('front', 'back', 'up', 'down')})
    model('plunge_bench', m)
    write('blockstates/plunge_bench.json', {'variants': {'': variant('plunge_bench')}})
    item('plunge_bench', lift=2.5)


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
    item('plunge_stove', front=True)


def plunge_chiller():
    side = tex('plunge_chiller_side')
    for on in (False, True):
        front, fan = tex('plunge_chiller_front' + ('_on' if on else '')), tex('plunge_chiller_fan' + ('_on' if on else ''))
        m = Model(side, cutout=True).body(front=front, side=side, top=tex('plunge_chiller_top'), bottom=side)
        hole = (2, 4, 14, 15)
        m.recess(hole, 2, tex('firebox_inside'), None)
        m.box((2, 4, -2), (14, 15, -2), {'front': (fan, None)})
        # the guard: a cross of thin bars
        m.swatch((2.5, 9, 0), (13.5, 10, 0.6), FITTINGS, *INOX, sides=('front', 'up', 'down')).swatch((7.5, 4.5, 0), (8.5, 14.5, 0.5), FITTINGS, *INOX, sides=('front', 'left', 'right'))
        model('plunge_chiller' + ('_on' if on else ''), m)
    states('plunge_chiller', {'facing': FACINGS, 'powered': BOOL}, lambda facing, powered: variant('plunge_chiller' + ('_on' if powered == 'true' else ''), FACINGS[facing]))
    item('plunge_chiller', front=True)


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
    item('plunge_thermometer', 'plunge_thermometer_item', front=True)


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


# ================================================================================================ water vessels
IRON_HOOP, BRASS_HOOP, COPPER_HOOP = 0, 4, 8  # rows of the hoop texture


def octagon(m, y0, y1, r, texture, cut=2, v=None):
    """The outer skin of a round vessel, r = half its width, eight-sided, and nothing that would run through its inside.
    v: take the sides from this row on."""
    c, e = r - cut, r - cut / 2
    top, bottom = (16 - y1, 16 - y0) if v is None else (v, v + y1 - y0)
    for lo, hi, d in ((-c, c, r), (-e, -c, e), (c, e, e), (-r, -e, c), (e, r, c)):  # five steps on each side: from, to, how far out
        m.box((8 + lo, y0, -8 + d), (8 + hi, y1, -8 + d), {'front': (texture, [8 + lo, top, 8 + hi, bottom])})
        m.box((8 + lo, y0, -8 - d), (8 + hi, y1, -8 - d), {'back': (texture, [8 - hi, top, 8 - lo, bottom])})
        m.box((8 - d, y0, -8 + lo), (8 - d, y1, -8 + hi), {'left': (texture, [8 + lo, top, 8 + hi, bottom])})
        m.box((8 + d, y0, -8 + lo), (8 + d, y1, -8 + hi), {'right': (texture, [8 - hi, top, 8 - lo, bottom])})
    return m


def annulus(m, y, r, hole, side, texture, cut=2, v=None):
    """A flat ring at height y, from the eight-sided outside to a square hole; side: 'up' or 'down'."""
    h, c = hole, r - cut
    strips = [((-c, -r), (c, -h)), ((-c, h), (c, r)), ((-r, -min(h, c)), (-h, min(h, c))), ((h, -min(h, c)), (r, min(h, c)))]
    if h < r - cut / 2:
        for sx in (-1, 1):
            for sz in (-1, 1):
                e = r - cut / 2
                strips.append((tuple(sorted((sx * c, sx * e))), tuple(sorted((sz * h, sz * e)))))
        strips[-4:] = [((a[0], b[0]), (a[1], b[1])) for a, b in strips[-4:]]
    for (x0, z0), (x1, z1) in strips:
        if x1 - x0 > 0.01 and z1 - z0 > 0.01:
            a, b = (8 + x0, y, -8 + z0), (8 + x1, y, -8 + z1)
            long = max(x1 - x0, z1 - z0)
            uv = None if v is None else ([0, v, long, v + 1] if x1 - x0 >= z1 - z0 else [0, v, z1 - z0, v + 1])
            turn = 0 if v is None or x1 - x0 >= z1 - z0 else 90
            m.box(a, b, {side: (texture, uv, turn)})
    return m


def disc(m, y, r, side, texture, cut=2):
    """The eight-sided bottom of a round vessel."""
    c, e = r - cut, r - cut / 2
    for x0, x1, z in ((-c, c, r), (-e, -c, e), (c, e, e), (-r, -e, c), (e, r, c)):
        m.box((8 + x0, y, -8 - z), (8 + x1, y, -8 + z), {side: (texture, None)})
    return m


def hollow(m, y0, y1, h, walls, floor=None):
    """The inside: four walls that look inwards, and the bottom."""
    lo, hi = 8 - h, 8 + h
    uv = [lo, 16 - y1, hi, 16 - y0]
    m.box((lo, y0, -8 + h), (hi, y1, -8 + h), {'back': (walls, uv)})
    m.box((lo, y0, -8 - h), (hi, y1, -8 - h), {'front': (walls, uv)})
    m.box((lo, y0, -8 - h), (lo, y1, -8 + h), {'right': (walls, uv)})
    m.box((hi, y0, -8 - h), (hi, y1, -8 + h), {'left': (walls, uv)})
    if floor:
        m.box((lo, y0, -8 - h), (hi, y0, -8 + h), {'up': (floor, None)})
    return m


def band(m, y0, y1, r, v, inner, cut=2):
    """A hoop around the vessel, with its upper and lower edge."""
    hoops = tex('vessel_hoops')
    octagon(m, y0, y1, r, hoops, cut, v)
    annulus(m, y1, r, inner, 'up', hoops, cut, v + 2)
    annulus(m, y0, r, inner, 'down', hoops, cut, v + 3)
    return m


def water(name, y, h):
    """A sheet of water, coloured by the biome; one can look down into it."""
    lo, hi = 8 - h, 8 + h
    model(name, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
                 'textures': {'water': 'minecraft:block/water_still', 'particle': 'minecraft:block/water_still'},
                 'elements': [{'from': [lo, round(y, 2), lo], 'to': [hi, round(y, 2), hi],
                               'faces': {'up': {'texture': '#water', 'uv': [lo, lo, hi, hi], 'tintindex': 0}}}]})


def standing_broom(name, at, y):
    """A broom in a barrel: the leaves in the water, the handle leaning against the rim."""
    leaves, stick = tex('broom_leaves'), tex('broom_stick')
    m = Model(leaves, cutout=True, ao=False)
    turn = ('z', 22.5, (8, 8, -8))
    x = 8 + at
    for z in (-10.5, -8, -5.5):
        w = 5 if z == -8 else 4
        m.box((x - w, y, z), (x + w, y + 8, z), {f: (leaves, [8 - w * 1.4, 0, 8 + w * 1.4, 14]) for f in ('front', 'back')}, rot=turn)
    for off in (-2.5, 0, 2.5):
        m.box((x + off, y, -12), (x + off, y + 8, -4), {f: (leaves, [2, 0, 14, 14]) for f in ('left', 'right')}, rot=turn)
    m.swatch((x - 1.5, y + 7, -9.5), (x + 1.5, y + 9, -6.5), stick, 8, 0, rot=turn)
    m.swatch((x - 0.8, y + 9, -8.8), (x + 0.8, y + 17, -7.2), stick, 0, 0, rot=turn)
    model(name, m)


def lying_broom(name, x, y):
    """A broom in a basin: the leaves lie in the water, the handle rests on the rim."""
    leaves, stick = tex('broom_leaves'), tex('broom_stick')
    m = Model(leaves, cutout=True, ao=False)
    turn = ('z', 22.5, (x, y, -8))
    for off in (-1.2, 0, 1.2):  # the bunch from above and below
        w = 4.5 if off == 0 else 3.8
        m.box((x - 5, y + off, -8 - w), (x + 4, y + off, -8 + w), {'up': (leaves, [1, 0, 15, 14], 90), 'down': (leaves, [1, 0, 15, 14], 90)}, rot=turn)
    for off in (-2, 0, 2):  # and from the side
        m.box((x - 4.5, y - 2, -8 + off), (x + 4, y + 2, -8 + off), {'front': (leaves, [3, 0, 13, 14], 90), 'back': (leaves, [3, 0, 13, 14], 270)}, rot=turn)
    m.swatch((x + 3, y - 1.4, -9.4), (x + 5, y + 1.4, -6.6), stick, 8, 0, rot=turn)
    m.box((x + 5, y - 0.8, -8.8), (x + 13, y + 0.8, -7.2), {**{f: (stick, [0, 0, 1.6, 8], 90) for f in ('front', 'back', 'up', 'down')}, 'left': (stick, [0, 0, 1.6, 1.6]), 'right': (stick, [0, 0, 1.6, 1.6])}, rot=turn)
    model(name, m)


def vessels():
    # ---- the barrel: narrower at both ends, two hoops
    side, inside, rim = tex('water_barrel_side'), tex('water_barrel_inside'), tex('water_barrel_rim')
    m = Model(side)
    octagon(m, 0, 3, 6.5, side)
    octagon(m, 3, 13, 7, side)
    octagon(m, 13, 16, 6.5, side)
    disc(m, 0, 6.5, 'down', rim)
    annulus(m, 16, 6.5, 5, 'up', rim)
    hollow(m, 2, 16, 5, inside, inside)
    band(m, 2.5, 4.5, 7.3, IRON_HOOP, 6.4)
    band(m, 11.5, 13.5, 7.3, IRON_HOOP, 6.4)
    model('water_barrel', m)
    # ---- the wooden basin: a low tub with two long staves for handles
    side, inside, rim = tex('wooden_basin_side'), tex('wooden_basin_inside'), tex('wooden_basin_rim')
    m = Model(side)
    octagon(m, 0, 7, 7, side)
    disc(m, 0, 7, 'down', rim)
    annulus(m, 7, 7, 5.5, 'up', rim)
    hollow(m, 1, 7, 5.5, inside, inside)
    band(m, 1.5, 3.5, 7.3, IRON_HOOP, 6.9)
    for x0, x1 in ((1, 2.5), (13.5, 15)):  # a stave that goes on above the rim, with a hole to grip
        for a, b in (((x0, 7, -11), (x1, 10, -9.5)), ((x0, 7, -6.5), (x1, 10, -5)), ((x0, 10, -11), (x1, 11.5, -5))):
            m.swatch(a, b, rim, 4, 4)
    model('wooden_basin', m)
    # ---- the copper basin: hammered, flaring out, with two rings
    side, inside = tex('copper_basin_side'), tex('copper_basin_inside')
    m = Model(side)
    octagon(m, 0, 1, 5, side)
    octagon(m, 1, 3, 6, side)
    octagon(m, 3, 5.2, 7, side)
    disc(m, 0, 5, 'down', side)
    disc(m, 1, 6, 'down', side)
    annulus(m, 3, 7, 5, 'down', side)
    band(m, 5.2, 6.2, 7.5, COPPER_HOOP, 6)
    hollow(m, 1, 3, 5, inside, inside)
    hollow(m, 3, 6.2, 6, inside)
    annulus(m, 3, 6, 5, 'up', inside, cut=0.01)
    for x0, x1 in ((-0.4, 0.4), (15.6, 16.4)):
        m.swatch((x0, 1.6, -10.2), (x1, 2.4, -5.8), FITTINGS, *BRASS)
        m.swatch((x0, 2.4, -10.2), (x1, 5, -9.4), FITTINGS, *BRASS).swatch((x0, 2.4, -6.6), (x1, 5, -5.8), FITTINGS, *BRASS)
    model('copper_basin', m)

    for level in range(1, 9):
        water(f'water_barrel_water_{level}', 2 + level * 1.6, 5)
        water(f'wooden_basin_water_{level}', 1 + level * 0.6, 5.5)
        y = 1 + level * 0.55
        water(f'copper_basin_water_{level}', y, 5 if y < 3 else 6)
    standing_broom('water_barrel_broom', 1, 5)
    lying_broom('wooden_basin_broom', 6.6, 4.8)
    lying_broom('copper_basin_broom', 6.6, 4.6)
    for name in ('water_barrel', 'wooden_basin', 'copper_basin'):
        turns = (('x', 0), ('z', 90))
        parts(name, *[({'axis': a}, variant(name, y)) for a, y in turns], *[({'broom': 'true', 'axis': a}, variant(name + '_broom', y)) for a, y in turns],
              *[({'water': str(level)}, variant(f'{name}_water_{level}')) for level in range(1, 9)])
        item(name, lift={'water_barrel': 0, 'wooden_basin': 2, 'copper_basin': 3.5}[name])


# ================================================================================================ items

def flat_or_solid(name, picture, solid):
    """A picture in the inventory, on the floor and in a frame; a solid thing in the hand."""
    flat = {'parent': 'minecraft:item/generated', 'textures': {'layer0': picture}}
    write(f'models/item/{name}.json', {'loader': 'neoforge:separate_transforms', 'gui_light': 'front', 'base': solid,
                                       'perspectives': {view: flat for view in ('gui', 'ground', 'fixed', 'head')}})


def ladle(name, picture, water):
    """A little wooden bucket on a long handle, held by the handle. water: None or the row of its picture."""
    side, inside, rim, stick = tex('water_barrel_side'), tex('water_barrel_inside'), tex('water_barrel_rim'), tex('broom_stick')
    m = Model(side, cutout=True)
    octagon(m, 5, 10, 3.5, side, cut=1)
    disc(m, 5, 3.5, 'down', rim, cut=1)
    annulus(m, 10, 3.5, 2.7, 'up', rim, cut=1)
    hollow(m, 5.8, 10, 2.7, inside, inside)
    band(m, 6.4, 7.6, 3.8, IRON_HOOP, 3.4, cut=1)
    along = [0, 0, 1.6, 11]
    m.box((7.2, 8.2, -22), (8.8, 9.8, -11), {'left': (stick, along, 90), 'right': (stick, along, 90), 'up': (stick, along), 'down': (stick, along), 'back': (stick, [0, 0, 1.6, 1.6])},
          rot=('x', -22.5, (8, 9, -11)))
    if water is not None:
        m.box((5.3, 9, -10.7), (10.7, 9, -5.3), {'up': (f'{NS}:item/ladle_water', [1, water + 1, 6.4, water + 6.4])})
    if water:  # it steams
        curls = f'{NS}:item/ladle_hot'
        for turned in (False, True):
            a, b = ((4.5, 9.5, -8), (11.5, 15.5, -8)) if not turned else ((8, 9.5, -11.5), (8, 15.5, -4.5))
            m.box(a, b, {s: (curls, [2, 1, 9, 7]) for s in (('left', 'right') if turned else ('front', 'back'))}, shade=False)
    first = {'rotation': [0, 38, 0], 'translation': [-3.5, 3.4, -3], 'scale': [0.62] * 3}
    third = {'rotation': [84, 0, 0], 'translation': [0, 9, 1.5], 'scale': [0.7] * 3}
    flat_or_solid(name, picture, m.json(display={'firstperson_righthand': first, 'firstperson_lefthand': first, 'thirdperson_righthand': third, 'thirdperson_lefthand': third}))


def items():
    flat_item('ladle', handheld=True, overrides=[{'predicate': {f'{NS}:filled': n}, 'model': f'{NS}:item/{m}'} for n, m in ((0, 'ladle_empty'), (0.5, 'ladle_filled'), (1, 'ladle_hot'))])
    for name, picture, water in (('ladle_empty', 'ladle', None), ('ladle_filled', 'ladle_filled', 0), ('ladle_hot', 'ladle_hot', 8)):
        ladle(name, f'{NS}:item/{picture}', water)
    flat_item('bath_broom', handheld=True, overrides=[{'predicate': {f'{NS}:soaked': 1.0}, 'model': f'{NS}:item/bath_broom_soaked'}])
    flat_item('bath_broom_soaked', handheld=True)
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
    bath_board()
    smoke_vent()
    plunge_walls()
    plunge_bench()
    plunge_stove()
    plunge_chiller()
    plunge_thermometer()
    sawdust()
    vessels()
    for name, look in (('smoke', 'smoke'), ('steam', 'steam'), ('wisp', 'steam')):
        write(f'particles/{name}.json', {'textures': [f'{NS}:{look}_{i}' for i in range(4)]})
    items()
    print('models written to', os.path.normpath(ROOT))
