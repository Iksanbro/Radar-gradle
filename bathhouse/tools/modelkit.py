"""Builds block models the way one looks at them.

Coordinates are those of a viewer standing in front of the block: X runs right, Y up, Z towards the viewer. The front
plane of the block is Z = 0, the body lies behind it (Z = -16 .. 0), and whatever sticks out has Z > 0. A front picture
is therefore simply a drawing of the block, and pieces of it can be pulled out of the plane or pushed into it.
The front of the finished model faces north, as blockstate rotations expect.
"""
SIDES = {'front': 'north', 'back': 'south', 'left': 'east', 'right': 'west', 'up': 'up', 'down': 'down'}
ALL = ('front', 'back', 'left', 'right', 'up', 'down')
GLOW = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}


def num(v):
    v = round(v, 3)
    return int(v) if v == int(v) else v


class Model:
    def __init__(self, particle, cutout=False, ao=True):
        self.textures = {'particle': particle}
        self.elements = []
        self.cutout = cutout
        self.ao = ao

    def ref(self, texture):
        for k, v in self.textures.items():
            if v == texture and k != 'particle':
                return '#' + k
        key = texture.split('/')[-1]
        self.textures[key] = texture
        return '#' + key

    # -------------------------------------------------------------------------------- the basic piece
    def box(self, a, b, faces, rot=None, glow=False, shade=True):
        """faces: side -> (texture, uv or None[, rotation]). Which neighbour hides a face is worked out here.
        glow: True for fire and lamps, or the least light of the part, as {'block_light': 7}."""
        if not faces:
            return self  # the game refuses a whole model for a single part without sides
        (x0, y0, z0), (x1, y1, z1) = a, b
        el = {'from': [num(16 - x1), num(y0), num(-z1)], 'to': [num(16 - x0), num(y1), num(-z0)]}
        if rot:
            axis, angle, (ox, oy, oz) = rot  # as seen by the viewer; the model looks north, so x and z are mirrored
            el['rotation'] = {'angle': num(angle if axis == 'y' else -angle), 'axis': axis, 'origin': [num(16 - ox), num(oy), num(-oz)]}
        if isinstance(glow, dict):
            el['neoforge_data'] = dict(glow)
        elif glow:
            el['neoforge_data'] = dict(GLOW)
            shade = False
        if not shade:
            el['shade'] = False
        el['faces'] = {}
        # The game extends the soft shadows of the block (brightness 0.2 to 1) linearly to what sticks out of it. A top side
        # can get brighter than 1 there, which overflows and paints its edge black: it is made darker by just that much.
        dx, dz = max(0, -x0, x1 - 16) / 16, max(0, z1, -16 - z0) / 16
        dim = int(255 / ((1 + dx) * (1 + dz) + dx * dz - 0.2 * (dx * (1 + dz) + dz * (1 + dx))))
        beyond = {'front': z0 >= 0, 'back': z1 <= -16, 'left': x1 <= 0, 'right': x0 >= 16, 'up': y0 >= 16, 'down': y1 <= 0}
        outside = next((side for side in ALL if beyond[side]), None)
        for side, f in faces.items():
            texture, uv = f[0], f[1]
            face = {'texture': self.ref(texture), 'uv': [num(v) for v in (uv or self.auto_uv(side, a, b))]}
            if side == 'up' and not glow and dim < 255:
                face['neoforge_data'] = {'color': 'FF' + f'{dim:02X}' * 3}
            if len(f) > 2 and f[2]:
                face['rotation'] = f[2]
            plane = {'front': z1 >= 0, 'back': z0 <= -16, 'left': x0 <= 0, 'right': x1 >= 16, 'up': y1 >= 16, 'down': y0 <= 0}
            if outside:  # a part in front of the block is hidden, as a whole, by a solid block standing there
                face['cullface'] = SIDES[outside]
            elif not rot and plane[side]:
                face['cullface'] = SIDES[side]
            el['faces'][SIDES[side]] = face
        self.elements.append(el)
        return self

    @staticmethod
    def auto_uv(side, a, b):
        """The part of a 16x16 picture that lies under the face."""
        (x0, y0, z0), (x1, y1, z1) = a, b
        return {
            'front': [x0, 16 - y1, x1, 16 - y0], 'back': [16 - x1, 16 - y1, 16 - x0, 16 - y0],
            'right': [-z1, 16 - y1, -z0, 16 - y0], 'left': [16 + z0, 16 - y1, 16 + z1, 16 - y0],
            'up': [16 - x1, -z1, 16 - x0, -z0], 'down': [16 - x1, 16 + z0, 16 - x0, 16 + z1],
        }[side]

    # -------------------------------------------------------------------------------- shorthands
    def body(self, front=None, side=None, top=None, bottom=None, back=None, a=(0, 0, -16), b=(16, 16, 0)):
        """A plain box, by default the whole block; sides without a picture are left out."""
        faces = {}
        for name, t in (('front', front), ('left', side), ('right', side), ('back', back or side), ('up', top), ('down', bottom or top)):
            if t:
                faces[name] = (t, None)
        return self.box(a, b, faces)

    def swatch(self, a, b, texture, u=0, v=0, sides=ALL, **kw):
        """A small part covered with a piece of material: every face takes its own size (up to 8) from (u, v) on."""
        dx, dy, dz = (min(8, b[i] - a[i]) for i in range(3))
        size = {'front': (dx, dy), 'back': (dx, dy), 'left': (dz, dy), 'right': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}
        return self.box(a, b, {s: (texture, [u, v, u + size[s][0], v + size[s][1]]) for s in sides}, **kw)

    def pull(self, x0, y0, x1, y1, z0, z1, texture, sides=('front', 'left', 'right', 'up', 'down'), **kw):
        """Pulls a piece of the front picture out of the plane; its edges take the colour of the picture's edge."""
        d = min(z1 - z0, x1 - x0, y1 - y0)
        uv = {
            'front': [x0, 16 - y1, x1, 16 - y0],
            'left': [x0, 16 - y1, x0 + d, 16 - y0], 'right': [x1 - d, 16 - y1, x1, 16 - y0],
            'up': [x1, 16 - y1, x0, 16 - y1 + d], 'down': [x1, 16 - y0 - d, x0, 16 - y0],
        }
        return self.box((x0, y0, z0), (x1, y1, z1), {s: (texture, uv[s]) for s in sides}, **kw)

    def ring(self, outer, hole, z0, z1, texture, **kw):
        """A frame pulled out around a hole. Boxes are (x0, y0, x1, y1)."""
        X0, Y0, X1, Y1 = outer
        x0, y0, x1, y1 = hole
        self.pull(X0, y1, X1, Y1, z0, z1, texture, **kw)
        self.pull(X0, Y0, X1, y0, z0, z1, texture, **kw)
        self.pull(X0, y0, x0, y1, z0, z1, texture, sides=('front', 'left', 'right'), **kw)
        self.pull(x1, y0, X1, y1, z0, z1, texture, sides=('front', 'left', 'right'), **kw)
        return self

    def front_with_hole(self, hole, texture, z=0, area=(0, 0, 16, 16)):
        """The front plane, open in one place."""
        X0, Y0, X1, Y1 = area
        x0, y0, x1, y1 = hole
        for (a0, b0, a1, b1) in ((X0, y1, X1, Y1), (X0, Y0, X1, y0), (X0, y0, x0, y1), (x1, y0, X1, y1)):
            if a1 > a0 and b1 > b0:
                self.box((a0, b0, z), (a1, b1, z), {'front': (texture, None)})
        return self

    def recess(self, hole, depth, walls, back, z=0, glow=False, back_uv=None, wall_glow=False):
        """The inside of a hole: four walls and a back. A hole painted in a picture is drawn a hair larger than it is, so the
        inside is a little larger as well; otherwise the sky shines through along the edge."""
        x0, y0, x1, y1 = hole
        zb = z - depth
        d = depth
        X0, Y0, X1, Y1 = x0 - 0.1, y0 - 0.1, x1 + 0.1, y1 + 0.1
        self.box((X0, Y0, zb), (X0, Y1, z), {'right': (walls, [x0, 16 - y1, x0 + d, 16 - y0])}, glow=wall_glow)
        self.box((X1, Y0, zb), (X1, Y1, z), {'left': (walls, [x1 - d, 16 - y1, x1, 16 - y0])}, glow=wall_glow)
        self.box((X0, Y0, zb), (X1, Y0, z), {'up': (walls, [x0, 16 - y0 - d, x1, 16 - y0])}, glow=wall_glow)
        self.box((X0, Y1, zb), (X1, Y1, z), {'down': (walls, [x0, 16 - y1, x1, 16 - y1 + d])}, glow=wall_glow)
        if back:
            self.box((X0, Y0, zb), (X1, Y1, zb), {'front': (back, back_uv or [x0, 16 - y1, x1, 16 - y0])}, glow=glow)
        for el in self.elements[-5:]:  # seen only through the front
            for f in el['faces'].values():
                f['cullface'] = 'north'
        return self

    def json(self, display=None):
        out = {'parent': 'minecraft:block/block'}
        if self.cutout:
            out['render_type'] = 'minecraft:cutout'
        if not self.ao:
            out['ambientocclusion'] = False
        out['textures'] = self.textures
        out['elements'] = self.elements
        if display:
            out['display'] = display
        return out
