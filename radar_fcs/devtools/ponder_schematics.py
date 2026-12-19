#!/usr/bin/env python3
"""Схемы сцен Ponder (обучающих сцен, как в Create): src/main/resources/assets/radar_fcs/ponder/<сцена>.nbt.

Формат - структура Minecraft (gzip NBT): size, palette (Name + Properties - только нужные свойства, остальные по
умолчанию), blocks (pos, state). Основание - шахматка из снега и белого бетона, как у Create. Блок-энтити создаются
самим миром Ponder при установке блока.

Запуск: python3 devtools/ponder_schematics.py
"""
import gzip
import os
import struct
import sys

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'radar_fcs', 'ponder')
DATA_VERSION = 3955  # 1.21.1


# ---------------------------------------------------------------- NBT
def _s(v):
    b = v.encode('utf-8')
    return struct.pack('>H', len(b)) + b


def _payload(t, v):
    if t == 3:
        return struct.pack('>i', v)
    if t == 8:
        return _s(v)
    if t == 9:
        et, items = v
        out = struct.pack('>bi', et, len(items))
        for it in items:
            out += _payload(et, it)
        return out
    if t == 10:
        out = b''
        for k, (tt, vv) in v.items():
            out += struct.pack('>b', tt) + _s(k) + _payload(tt, vv)
        return out + b'\x00'
    raise ValueError(t)


def Int(v): return (3, v)
def Str(v): return (8, v)
def Comp(d): return (10, d)
def IntList(vs): return (9, (3, list(vs)))
def CompList(ds): return (9, (10, list(ds)))


# ---------------------------------------------------------------- схема
class Schematic:
    def __init__(self, size_x, size_y, size_z):
        self.size = (size_x, size_y, size_z)
        self.blocks = {}

    def plate(self):
        for x in range(self.size[0]):
            for z in range(self.size[2]):
                self.set(x, 0, z, 'minecraft:snow_block' if (x + z) % 2 == 0 else 'minecraft:white_concrete')
        return self

    def set(self, x, y, z, name, **props):
        assert 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2], (name, x, y, z)
        self.blocks[(x, y, z)] = (name, tuple(sorted((k, str(v).lower()) for k, v in props.items())))
        return self

    def save(self, name):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            st = self.blocks[pos]
            if st not in index:
                index[st] = len(palette)
                entry = {'Name': Str(st[0])}
                if st[1]:
                    entry['Properties'] = Comp({k: Str(v) for k, v in st[1]})
                palette.append(entry)
            blocks.append({'pos': IntList(pos), 'state': Int(index[st])})
        root = {
            'DataVersion': Int(DATA_VERSION),
            'size': IntList(self.size),
            'palette': CompList(palette),
            'blocks': CompList(blocks),
            'entities': CompList([]),
        }
        data = struct.pack('>b', 10) + _s('') + _payload(10, root)
        os.makedirs(OUT, exist_ok=True)
        path = os.path.join(OUT, name + '.nbt')
        with open(path, 'wb') as raw, gzip.GzipFile(fileobj=raw, mode='wb', mtime=0) as f:
            f.write(data)
        print(f'{path}: {len(self.blocks)} blocks, {len(palette)} states')


# ---------------------------------------------------------------- блоки
FCS = 'radar_fcs:'


def autocannon(s, pivot, dir_, barrels):
    """Чугунная автопушка: казённик за осью, пружина на оси, стволы вперёд (ось - pivot, ствол вдоль +X или +Z)."""
    dx, dz = {'east': (1, 0), 'south': (0, 1)}[dir_]
    x, y, z = pivot
    s.set(x - dx, y, z - dz, 'createbigcannons:cast_iron_autocannon_breech', facing=dir_)
    s.set(x, y, z, 'createbigcannons:cast_iron_autocannon_recoil_spring', facing=dir_)
    for i in range(1, barrels + 1):
        s.set(x + dx * i, y, z + dz * i, 'createbigcannons:cast_iron_autocannon_barrel', facing=dir_)


def mount(s, x, y, z, facing='east'):
    s.set(x, y, z, 'createbigcannons:cannon_mount', facing=facing, vertical_direction='down')


def link(s, x, y, z, facing, gun=False):
    s.set(x, y, z, FCS + ('gun_link' if gun else 'radar_link'), facing=facing)


def motor(s, x, y, z, facing):
    s.set(x, y, z, 'create:creative_motor', facing=facing)


def battery():
    s = Schematic(7, 5, 7).plate()
    mount(s, 2, 2, 3)
    motor(s, 2, 0, 3, 'up')
    s.set(2, 1, 3, FCS + 'yaw_controller', facing='up')
    s.set(2, 2, 4, FCS + 'pitch_controller', facing='north')
    motor(s, 2, 2, 5, 'north')
    autocannon(s, (2, 4, 3), 'east', 3)
    link(s, 1, 2, 3, 'west')
    s.set(5, 1, 1, FCS + 'fire_control_computer', facing='north')
    link(s, 5, 2, 1, 'up')
    s.set(5, 1, 5, 'create_radar:plane_radar', facing='west')
    link(s, 5, 2, 5, 'up')
    s.save('battery')


def aim_controllers():
    s = Schematic(5, 5, 5).plate()
    mount(s, 2, 2, 2)
    motor(s, 2, 0, 2, 'up')
    s.set(2, 1, 2, FCS + 'yaw_controller', facing='up')
    s.set(2, 2, 3, FCS + 'pitch_controller', facing='north')
    motor(s, 2, 2, 4, 'north')
    autocannon(s, (2, 4, 2), 'east', 2)
    s.save('aim_controllers')


def network():
    s = Schematic(7, 3, 7).plate()
    s.set(1, 1, 1, FCS + 'fire_control_computer', facing='north')
    link(s, 1, 2, 1, 'up')
    s.set(2, 2, 1, 'minecraft:redstone_block')
    mount(s, 5, 1, 1, 'south')
    link(s, 4, 1, 1, 'west')
    s.set(5, 1, 5, 'create_radar:plane_radar', facing='west')
    link(s, 5, 2, 5, 'up')
    s.set(1, 1, 5, FCS + 'memory_block', facing='north')
    link(s, 1, 2, 5, 'up')
    s.save('network')


def radar_monitor():
    s = Schematic(5, 4, 5).plate()
    for x in range(1, 4):
        for y in range(1, 3):
            s.set(x, y, 2, FCS + 'radar_monitor', facing='north')
    link(s, 2, 1, 3, 'south')
    s.save('radar_monitor')


def transponder():
    s = Schematic(7, 3, 7).plate()
    for x in range(2, 5):
        for z in range(2, 5):
            s.set(x, 1, z, 'minecraft:spruce_planks')
    s.set(3, 2, 3, FCS + 'iff_transponder')
    s.save('transponder')


def camera():
    s = Schematic(7, 5, 7).plate()
    for y in range(1, 4):
        s.set(1, y, 4, 'minecraft:stone_bricks')
    s.set(2, 3, 4, FCS + 'camera', facing='east')
    s.set(4, 1, 1, FCS + 'camera_monitor', facing='north')
    link(s, 4, 2, 1, 'up')
    s.save('camera')


def computer():
    s = Schematic(5, 3, 5).plate()
    s.set(2, 1, 2, FCS + 'fire_control_computer', facing='north')
    link(s, 2, 2, 2, 'up')
    s.save('computer')


def swivel_turret():
    """Своё орудие на подшипниках орудия (с Create Aeronautics): курс - подшипник выходом вверх, наклон - подшипник
    выходом на север на его поворотной части; приводы вплотную к кольцам (выходная шестерня привода в зацеплении с
    кольцом, вал питания насквозь), ствол из блоков и прицел."""
    s = Schematic(7, 7, 7).plate()
    motor(s, 2, 0, 3, 'up')
    s.set(2, 1, 3, 'create:shaft', axis='y')
    s.set(2, 2, 3, FCS + 'gun_drive', facing='up', pitch='false')
    link(s, 1, 2, 3, 'west', gun=True)
    link(s, 2, 2, 2, 'north')
    s.set(3, 2, 3, FCS + 'gun_bearing', facing='up', assembled='false', powered='false')
    for x, z in ((3, 3), (2, 3), (2, 4), (3, 4)):
        s.set(x, 3, z, 'create:andesite_casing')
    s.set(3, 4, 3, 'create:andesite_casing')
    s.set(3, 4, 2, FCS + 'gun_bearing', facing='north', assembled='false', powered='false')
    s.set(2, 4, 2, FCS + 'gun_drive', facing='north', pitch='true')
    motor(s, 2, 4, 3, 'north')
    link(s, 2, 5, 2, 'up', gun=True)
    s.set(3, 4, 1, 'create:andesite_casing')
    for x in (4, 5, 6):
        s.set(x, 4, 1, 'createbigcannons:cast_iron_autocannon_barrel', facing='east')
    s.set(4, 5, 1, FCS + 'sight', facing='east')
    link(s, 4, 6, 1, 'up', gun=True)
    s.save('swivel_turret')


def gun_bearing():
    """Подшипник орудия выходом вверх: шестерня сбоку от мотора, вал снизу насквозь, площадка с рукой, рычаг на боку."""
    s = Schematic(7, 5, 7).plate()
    motor(s, 2, 0, 3, 'up')
    s.set(2, 1, 3, 'create:cogwheel', axis='y')
    s.set(3, 1, 3, FCS + 'gun_bearing', facing='up', assembled='false', powered='false')
    motor(s, 3, 0, 3, 'up')
    s.set(3, 2, 3, 'create:shaft', axis='y')
    for x, z in ((2, 3), (4, 3), (3, 2), (3, 4)):
        s.set(x, 2, z, 'create:andesite_casing')
    for x in (3, 4, 5):
        s.set(x, 3, 3, 'minecraft:stone')
    s.set(3, 1, 2, 'minecraft:lever', face='wall', facing='north', powered='false')
    s.save('gun_bearing')


def docking():
    """Станция: стыковочный контроллер (порт) с двумя портами Simulated вверх, передатчик, рычаг; над ней корабль с
    двумя портами вниз и контроллером-штекером."""
    s = Schematic(7, 7, 7).plate()
    s.set(1, 1, 3, FCS + 'docking_controller', facing='east', plug='false')
    link(s, 1, 2, 3, 'up')
    s.set(0, 1, 3, 'minecraft:lever', face='wall', facing='west', powered='false')
    for z in (2, 4):
        s.set(3, 1, z, 'simulated:docking_connector', facing='up', extended='false', powered='false')
    for x in range(2, 6):
        for z in range(1, 6):
            s.set(x, 5, z, 'create:andesite_casing')
    for z in (2, 4):
        s.set(3, 4, z, 'simulated:docking_connector', facing='down', extended='false', powered='false')
    s.set(5, 6, 3, FCS + 'docking_controller', facing='west', plug='true')
    link(s, 4, 6, 3, 'up')
    s.save('docking')


def orbit_beacon():
    """Маяк орбиты с передатчиком; рядом - кораблик (площадка), который облетает маяк."""
    s = Schematic(7, 4, 7).plate()
    s.set(3, 1, 3, FCS + 'orbit_beacon', facing='north')
    link(s, 3, 2, 3, 'up')
    for x in (5, 6):
        for z in (2, 3, 4):
            s.set(x, 3, z, 'create:andesite_casing')
    s.save('orbit_beacon')


def designator():
    """Монитор радара (стена 2x1), плоский радар - для лазерного целеуказателя (цель - варден, его ставит сцена)."""
    s = Schematic(7, 4, 7).plate()
    s.set(1, 1, 1, FCS + 'radar_monitor', facing='south')
    s.set(2, 1, 1, FCS + 'radar_monitor', facing='south')
    link(s, 1, 2, 1, 'up')
    s.set(5, 1, 1, 'create_radar:plane_radar', facing='west')
    link(s, 5, 2, 1, 'up')
    s.save('designator')


def gun_drive(block='gun_drive', name='gun_drive'):
    """Привод с выходом валом: вход сзади, выход спереди. Без Aeronautics - сам привод, с ним - вторая вариация."""
    s = Schematic(7, 5, 6).plate()
    mount(s, 3, 2, 2)
    motor(s, 3, 0, 2, 'up')
    s.set(3, 1, 2, FCS + block, facing='up', pitch='false')
    s.set(3, 2, 3, FCS + block, facing='north', pitch='true')
    motor(s, 3, 2, 4, 'north')
    autocannon(s, (3, 4, 2), 'east', 3)
    link(s, 2, 2, 2, 'west', gun=True)
    link(s, 2, 1, 2, 'west', gun=True)
    link(s, 4, 2, 3, 'east', gun=True)
    s.save(name)


def gun_drive_inline():
    gun_drive('gun_drive_inline', 'gun_drive_inline')


def gun_drive_cog():
    """Привод орудия с Create Aeronautics: вал питания насквозь, выход - шестерня. Шестерни на валах станка (курс снизу,
    наклон сбоку), приводы рядом с ними с запада (их видно с камеры Ponder), моторы - за приводами."""
    s = Schematic(7, 5, 6).plate()
    mount(s, 3, 2, 2)
    s.set(3, 1, 2, 'create:cogwheel', axis='y')
    motor(s, 2, 0, 2, 'up')
    s.set(2, 1, 2, FCS + 'gun_drive', facing='up', pitch='false')
    s.set(3, 2, 3, 'create:cogwheel', axis='z')
    s.set(2, 2, 3, FCS + 'gun_drive', facing='north', pitch='true')
    motor(s, 2, 2, 4, 'north')
    autocannon(s, (3, 4, 2), 'east', 3)
    link(s, 3, 2, 1, 'north', gun=True)
    link(s, 1, 1, 2, 'west', gun=True)
    link(s, 1, 2, 3, 'west', gun=True)
    s.save('gun_drive_cog')


def flight_bridge():
    """Мост автопилота на палубе корабля Create: Flight Control: индикатор направления (нос на север), компьютер
    управления полётом, радарный линк; радарный монитор той же сети на земле."""
    s = Schematic(7, 5, 7).plate()
    for x in range(1, 6):
        for z in range(1, 4):
            s.set(x, 1, z, 'create:andesite_casing')
    s.set(3, 2, 2, FCS + 'flight_bridge', facing='north')
    link(s, 3, 3, 2, 'up')
    s.set(1, 2, 2, 'create_flight_control:forward_indicator', facing='south')
    s.set(5, 2, 2, 'create_flight_control:flight_control_computer', facing='north', top='up')
    s.set(2, 2, 3, 'create_flight_control:velocity_coupler', top='up')
    s.set(4, 2, 3, 'create_flight_control:angular_velocity_coupler', top='up')
    s.set(3, 1, 5, FCS + 'radar_monitor', facing='north')
    link(s, 3, 2, 5, 'up')
    s.save('flight_bridge')


def rocket_noses():
    """Две ракеты CBC Enchanced Shells на стартовых площадках (площадка, 2 фюзеляжа, ядро, нос): с тепловой головкой
    и с программируемым носом; вычислитель с передатчиком радарной сети рядом."""
    s = Schematic(7, 7, 7).plate()
    for x, nose in ((2, 'heat_seeker_nose'), (4, 'network_nose')):
        s.set(x, 1, 3, 'cbc_enhanced_shells:rocket_base', facing='up')
        s.set(x, 2, 3, 'cbc_enhanced_shells:rocket_fuselage', axis='y', damp='false')
        s.set(x, 3, 3, 'cbc_enhanced_shells:rocket_fuselage', axis='y', damp='false')
        s.set(x, 4, 3, 'createbigcannons:solid_shot', facing='up', waterlogged='false')
        s.set(x, 5, 3, FCS + nose, facing='up')
    s.set(5, 1, 5, FCS + 'fire_control_computer', facing='north')
    link(s, 5, 2, 5, 'up')
    s.save('rocket_noses')


if __name__ == '__main__':
    for f in (battery, computer, aim_controllers, network, radar_monitor, transponder, camera, swivel_turret, gun_drive, gun_drive_inline, gun_drive_cog,
              flight_bridge, gun_bearing, docking, orbit_beacon, designator, rocket_noses):
        f()
    sys.exit(0)
