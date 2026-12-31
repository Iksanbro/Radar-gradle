#!/usr/bin/env python3
"""Writes the stages of the teaching scenes, assets/bathhouse/ponder/*.nbt: structures in the game's own format.

x goes east, y up, z south. The viewer looks from the north-west, so stoves open to the north or west and gauges hang on
the south or east wall. What the scenes say about a stage is checked in the game by PonderTests.
"""
import gzip
import io
import os
import struct

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'bathhouse', 'ponder')
DATA_VERSION = 3955  # 1.21.1

BYTE, INT, DOUBLE, STRING, LIST, COMPOUND, INTS = 1, 3, 6, 8, 9, 10, 11


# ---------------------------------------------------------------------------------------------------- the file format

def payload(value):
    """(tag id, bytes) of a value: int, float, str, list, dict; a tuple is an array of ints."""
    if isinstance(value, tuple):
        return INTS, struct.pack('>i%di' % len(value), len(value), *value)
    if isinstance(value, bool):
        return BYTE, struct.pack('>b', value)
    if isinstance(value, int):
        return INT, struct.pack('>i', value)
    if isinstance(value, float):
        return DOUBLE, struct.pack('>d', value)
    if isinstance(value, str):
        data = value.encode('utf-8')
        return STRING, struct.pack('>H', len(data)) + data
    if isinstance(value, list):
        parts = [payload(v) for v in value]
        kinds = {kind for kind, _ in parts}
        assert len(kinds) <= 1, 'a list holds one kind of thing: %r' % value
        return LIST, struct.pack('>bi', kinds.pop() if kinds else 0, len(parts)) + b''.join(data for _, data in parts)
    assert isinstance(value, dict), value
    out = io.BytesIO()
    for key, v in value.items():
        kind, data = payload(v)
        name = key.encode('utf-8')
        out.write(struct.pack('>bH', kind, len(name)) + name + data)
    out.write(b'\0')
    return COMPOUND, out.getvalue()


class Stage:
    def __init__(self, name, x, y, z):
        self.name = name
        self.size = (x, y, z)
        self.blocks = {}

    def put(self, x, y, z, block, nbt=None):
        """block: 'chimney[down=true]' of this mod, or 'minecraft:stone'."""
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (self.name, x, y, z)
        self.blocks[(x, y, z)] = (block if ':' in block.split('[')[0] else 'bathhouse:' + block, nbt)
        return self

    def fill(self, a, b, block):
        for x in range(a[0], b[0] + 1):
            for y in range(a[1], b[1] + 1):
                for z in range(a[2], b[2] + 1):
                    self.put(x, y, z, block)
        return self

    def column(self, x, y, z, *blocks):
        for i, block in enumerate(blocks):
            self.put(x, y + i, z, block)
        return self

    def plate(self, light='minecraft:white_concrete', dark='minecraft:light_gray_concrete'):
        for x in range(self.size[0]):
            for z in range(self.size[2]):
                self.put(x, 0, z, light if (x + z) % 2 == 0 else dark)
        return self

    def save(self):
        palette, blocks = [], []
        for (x, y, z), (block, nbt) in sorted(self.blocks.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            name, _, state = block.partition('[')
            entry = {'Name': name}
            if state:
                entry['Properties'] = dict(sorted(p.split('=') for p in state.rstrip(']').split(',')))
            if entry not in palette:
                palette.append(entry)
            cell = {'state': palette.index(entry), 'pos': [x, y, z]}
            if nbt:
                cell['nbt'] = nbt
            blocks.append(cell)
        _, data = payload({'DataVersion': DATA_VERSION, 'size': list(self.size), 'palette': palette, 'blocks': blocks, 'entities': []})
        os.makedirs(ROOT, exist_ok=True)
        with open(os.path.join(ROOT, self.name + '.nbt'), 'wb') as f, gzip.GzipFile(filename='', mode='wb', fileobj=f, mtime=0) as z:
            z.write(struct.pack('>bH', COMPOUND, 0) + data)


# ---------------------------------------------------------------------------------------------------- the stages

PLANKS = 'minecraft:spruce_planks'
PLINTH = 'minecraft:stone_bricks'
WOOL = 'minecraft:white_wool'
LEVER = 'minecraft:lever[face=%s,facing=%s,powered=false]'
UP = 'down=true,top=false'  # a piece of flue with others above and below


def gauge(stage, x, y, z, facing, temperature, humidity):
    stage.put(x, y, z, 'bath_gauge[facing=%s]' % facing, {'Reading': (temperature, humidity, 0, 0)})


def shell(stage, wall, floor, height):
    """A closed room with 3x3 blocks of floor in the middle of a 7x7 stage. The scenes leave out the walls in front, and
    what lies around the house."""
    stage.fill((1, 1, 1), (5, height + 1, 5), wall)
    for x in range(2, 5):
        for z in range(2, 5):
            stage.put(x, 0, z, floor)
            for y in range(1, height + 1):
                del stage.blocks[(x, y, z)]


def door(stage, x, z, wood='spruce', facing='south', hinge='left'):
    for y, half in ((1, 'lower'), (2, 'upper')):
        stage.put(x, y, z, 'minecraft:%s_door[facing=%s,half=%s,hinge=%s,open=false]' % (wood, facing, half, hinge))


def stove():
    """A massive stove, from the ash pit to the end of the chimney."""
    s = Stage('stove', 5, 7, 5).plate()
    return s.column(2, 1, 2, 'ash_pit[facing=north,look=brick]', 'brick_firebox[facing=north]', 'closed_heater[facing=north,look=brick]',
                    'chimney[%s]' % UP, 'chimney[%s]' % UP, 'chimney[down=true]')


def stove_parts():
    """Everything a stove can have: cladding, damper, tank, fuel tunnel."""
    s = Stage('stove_parts', 5, 7, 5).plate()
    s.column(2, 1, 2, 'ash_pit[facing=north]', 'steel_firebox[facing=north]', 'closed_heater[facing=north,active=true]',
             'damper[facing=north,active=true]', 'water_tank[facing=north]', 'chimney[down=true]')
    for x, z in ((1, 2), (3, 2), (2, 3)):
        s.column(x, 1, z, PLINTH, 'stove_cladding', 'stove_cladding')
    s.fill((0, 1, 1), (4, 3, 1), PLANKS)
    return s.put(2, 2, 1, 'fuel_tunnel[facing=north]')


def electric():
    s = Stage('electric', 5, 4, 5).plate()
    s.column(2, 1, 2, 'heating_element[facing=north]', 'open_heater[facing=north,active=true]')
    return s.put(1, 1, 2, LEVER % ('floor', 'north'))


def flue():
    """A flue with two bends."""
    s = Stage('flue', 5, 7, 5).plate()
    s.column(3, 1, 2, 'ash_pit[facing=north,look=cast_iron]', 'cast_iron_firebox[facing=north]',
             'closed_heater[facing=north,look=cast_iron,active=true]', 'chimney[top=true,down=true,west=true]')
    s.put(2, 4, 2, 'chimney[top=true,east=true,west=true]')
    return s.column(1, 4, 2, 'chimney[top=false,east=true]', 'chimney[%s]' % UP, 'chimney[down=true]')


def outer_heater():
    """The fire is on one side of a wall, the stones are on the other."""
    s = Stage('outer_heater', 7, 6, 7).plate()
    for x in range(0, 3):
        for z in range(1, 6):
            s.put(x, 0, z, PLANKS)
    s.fill((3, 1, 1), (3, 3, 5), PLANKS)  # the scene shows it from z = 3 on
    s.fill((0, 1, 5), (2, 3, 5), PLANKS)
    s.column(5, 1, 3, 'ash_pit[facing=north]', 'steel_firebox[facing=north]')
    for x in (4, 3, 2):
        s.put(x, 2, 3, 'stove_pipe[%s,east=true,west=true]' % ('top=false,built_in=true' if x == 3 else 'top=true'))
    s.column(1, 1, 3, 'minecraft:bricks', 'open_heater[facing=north,active=true,piped=true]', 'stove_pipe[%s]' % UP, 'stove_pipe[%s]' % UP, 'stove_pipe[down=true]')
    gauge(s, 0, 2, 4, 'north', 24, 40)
    return s


def room():
    """A small steam lodge."""
    s = Stage('room', 7, 6, 7).plate()
    shell(s, PLANKS, PLANKS, 3)
    door(s, 3, 1)
    s.column(4, 1, 4, 'ash_pit[facing=north,look=brick]', 'brick_firebox[facing=north]', 'closed_heater[facing=north,look=brick,active=true]',
             'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    s.fill((2, 1, 2), (2, 1, 4), 'minecraft:spruce_slab[type=bottom]')
    gauge(s, 2, 2, 4, 'north', 18, 45)
    return s


def two_baths():
    """A room with an inner and an outer heater, one above the other over the same fire."""
    s = Stage('two_baths', 7, 7, 7).plate()
    shell(s, PLANKS, PLANKS, 4)
    door(s, 3, 1)
    s.column(4, 1, 4, 'ash_pit[facing=north,look=brick]', 'brick_firebox[facing=north]', 'closed_heater[facing=north,look=brick,active=true]',
             'open_heater[facing=north,look=brick,active=true,piped=true]', 'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    s.put(2, 4, 5, 'smoke_vent[facing=north]')
    gauge(s, 2, 2, 4, 'north', 38, 14)
    return s


def insulation():
    """A house for an ember room of 7x7 blocks, with wool all round it. It is seen from outside; before its walls in the west
    and in the north there is space for one more layer."""
    s = Stage('insulation', 12, 8, 12).plate()
    s.fill((2, 1, 2), (10, 4, 10), PLANKS)
    for x in range(3, 10):
        for z in range(3, 10):
            s.put(x, 0, z, PLANKS)
            for y in range(1, 4):
                del s.blocks[(x, y, z)]
    s.fill((1, 1, 2), (1, 4, 10), WOOL).fill((11, 1, 2), (11, 4, 10), WOOL)
    s.fill((2, 1, 1), (10, 4, 1), WOOL).fill((2, 1, 11), (10, 4, 11), WOOL)
    s.fill((2, 5, 2), (10, 5, 10), WOOL)
    door(s, 4, 2)
    for y in (1, 2):
        del s.blocks[(4, y, 1)]
    s.column(9, 1, 9, 'ash_pit[facing=north]', 'steel_firebox[facing=north]', 'open_heater[facing=north,active=true,piped=true]',
             'chimney[built_in=true,%s]' % UP, 'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    gauge(s, 6, 2, 9, 'north', 20, 45)
    return s


def smoke():
    """A higher one, whose chimney can lose its lower or its upper part."""
    s = Stage('smoke', 7, 7, 7).plate()
    shell(s, PLANKS, PLANKS, 4)
    door(s, 3, 1)
    s.column(4, 1, 4, 'ash_pit[facing=north]', 'steel_firebox[facing=north]', 'closed_heater[facing=north,active=true]',
             'chimney[%s]' % UP, 'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    s.put(2, 3, 5, 'smoke_vent[facing=north]')
    gauge(s, 2, 2, 4, 'north', 70, 50)
    return s


def gray():
    """A stove without a flue, and over it one that starts at the ceiling."""
    s = Stage('gray', 7, 7, 7).plate()
    shell(s, PLANKS, PLANKS, 4)
    door(s, 3, 1)
    s.column(4, 1, 4, 'ash_pit[facing=north,look=brick]', 'brick_firebox[facing=north]', 'closed_heater[facing=north,look=brick,active=true]')
    s.column(4, 5, 4, 'chimney[built_in=true,down=false,top=false]', 'chimney[down=true]')
    s.put(2, 4, 5, 'smoke_vent[facing=north]')
    gauge(s, 2, 2, 4, 'north', 24, 40)
    return s


def black():
    """No flue at all; the door is in a wall that one sees, flush with it and of a lighter wood."""
    s = Stage('black', 7, 7, 7).plate()
    shell(s, PLANKS, PLANKS, 4)
    door(s, 5, 2, 'birch', 'east', 'right')
    s.column(4, 1, 4, 'ash_pit[facing=north,look=cast_iron]', 'cast_iron_firebox[facing=north]', 'closed_heater[facing=north,look=cast_iron,active=true]')
    s.put(2, 4, 5, 'smoke_vent[facing=north]')
    gauge(s, 2, 2, 4, 'north', 24, 40)
    return s


def board():
    """A steam lodge with a board beside its stove."""
    s = Stage('board', 7, 6, 7).plate()
    shell(s, PLANKS, PLANKS, 3)
    door(s, 3, 1)
    s.column(4, 1, 4, 'ash_pit[facing=north,look=brick]', 'brick_firebox[facing=north]', 'closed_heater[facing=north,look=brick,active=true]',
             'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    s.put(3, 2, 4, 'bath_board[facing=north,half=left]')
    s.put(2, 2, 4, 'bath_board[facing=north,half=right]')
    gauge(s, 4, 2, 2, 'west', 71, 34)
    return s


def steam():
    """A stove and all the vessels."""
    s = Stage('steam', 5, 6, 5).plate()
    s.fill((0, 1, 4), (4, 3, 4), PLANKS)
    s.column(1, 1, 3, 'ash_pit[facing=north]', 'steel_firebox[facing=north]', 'closed_heater[facing=north,active=true]',
             'chimney[%s]' % UP, 'chimney[down=true]')
    s.put(3, 1, 3, 'water_barrel[axis=x]')
    s.put(3, 1, 1, 'copper_basin[axis=x]')
    s.put(1, 1, 1, 'wooden_basin[axis=x]')
    gauge(s, 3, 2, 3, 'north', 72, 18)
    return s


def broom():
    s = Stage('broom', 5, 3, 5).plate()
    s.put(3, 1, 2, 'wooden_basin[axis=x,water=8]')
    return s.put(1, 1, 2, 'copper_basin[axis=x,water=8,hot=true]')


def mist():
    """A mist hall with both sources of steam."""
    s = Stage('mist', 7, 6, 7).plate('minecraft:light_gray_concrete', 'minecraft:white_concrete')
    shell(s, 'minecraft:quartz_bricks', 'minecraft:smooth_quartz', 3)
    for x in range(1, 6):
        for z in range(1, 6):
            if x in (1, 5) or z in (1, 5):
                s.put(x, 2, z, 'minecraft:dark_prismarine')
    door(s, 2, 1)
    s.put(4, 1, 4, 'steam_generator[facing=north]')
    s.put(3, 1, 4, LEVER % ('floor', 'north'))
    s.put(2, 1, 4, 'warm_lounger[facing=north]')
    s.column(4, 1, 2, 'ash_pit[facing=west]', 'steel_firebox[facing=west]', 'boiler[facing=west]', 'chimney[built_in=true,%s]' % UP, 'chimney[down=true]')
    gauge(s, 3, 2, 4, 'north', 18, 45)
    return s


def basin(stage, wall):
    """A basin with 2x2x2 blocks of room for water."""
    stage.fill((1, 1, 1), (4, 3, 4), wall)
    stage.fill((2, 2, 2), (3, 3, 3), 'minecraft:water[level=0]')


def plunge_cold():
    s = Stage('plunge_cold', 6, 5, 6).plate()
    basin(s, 'plunge_wall_wood')
    s.put(1, 3, 2, 'plunge_thermometer[facing=east,wall=wood,heat=2]')
    s.put(1, 2, 3, 'plunge_chiller[facing=west]')
    return s.put(0, 2, 2, LEVER % ('wall', 'west'))


def plunge_hot():
    s = Stage('plunge_hot', 6, 5, 6).plate()
    basin(s, 'plunge_wall_composite')
    s.put(1, 3, 2, 'plunge_thermometer[facing=east,wall=composite,heat=2]')
    s.put(3, 3, 1, 'plunge_stove[facing=north]')
    for x in (2, 3):
        s.put(x, 2, 3, 'plunge_bench[waterlogged=true]')
    return s


STAGES = (stove, stove_parts, electric, flue, outer_heater, room, two_baths, insulation, board, smoke, gray, black, steam, broom, mist, plunge_cold,
          plunge_hot)

if __name__ == '__main__':
    for make in STAGES:
        make().save()
    print(len(STAGES), 'stages written to', os.path.normpath(ROOT))
