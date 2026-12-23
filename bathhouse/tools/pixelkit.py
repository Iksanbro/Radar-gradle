"""A small painting toolkit for the mod's pixel art.

A picture is painted in tones, not in colours: every pixel holds a material (a ramp of nine hand-picked colours, dark
to light, cool shadows and warm lights) and a fractional tone. Light, bevels, shadows and clouds of noise only push the
tone up and down; it is rounded to the ramp at the very end. That gives the soft, clustered shading of hand-made
textures: outlines stay in the colour of the material, and flat areas are never quite flat.

Light comes from the top left. Boxes are inclusive: (x0, y0, x1, y1).
"""
import json
import math
import os
import random

from PIL import Image


def rgb(h, a=255):
    h = h.lstrip('#')
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


def ramp(*keys):
    """Nine tones, evenly spread between the given key colours."""
    keys = [rgb(k) for k in keys]
    out = []
    for i in range(9):
        p = i * (len(keys) - 1) / 8.0
        k = min(int(p), len(keys) - 2)
        out.append(mix(keys[k], keys[k + 1], p - k))
    return out


# ------------------------------------------------------------------------------------------ materials (dark -> light)
STEEL = ramp('#27282c', '#3e4046', '#585b61', '#777a80', '#9da0a5')
INOX = ramp('#45494f', '#676c72', '#8a8f95', '#aeb3b7', '#dadddd')
IRON = ramp('#17151a', '#242227', '#333136', '#47444a', '#68646a')
COPPER = ramp('#56281c', '#82402b', '#ad5a40', '#cc7253', '#eb9d79')
BRASS = ramp('#4f3214', '#815820', '#b38533', '#d9ad4e', '#f6de92')
BRICK = ramp('#4c251d', '#6f3a2d', '#92503e', '#b2634c', '#cf8265')
MORTAR = ramp('#6d5a52', '#8b766c', '#a69186', '#bfac9f', '#d8c9bb')
PLASTER = ramp('#847a6d', '#a59a8b', '#c3b8a8', '#d9d0c1', '#ede7db')
OAK = ramp('#3b2814', '#5c4021', '#7f5c31', '#9d7542', '#bd9559')
SPRUCE = ramp('#2a1b0f', '#432d19', '#5e4226', '#775635', '#947046')
BIRCH = ramp('#6d5b3a', '#8f7b50', '#b09b68', '#c9b781', '#e0d2a2')
LARCH = ramp('#3d2514', '#613c20', '#875a31', '#a87643', '#c99a60')
STONE = ramp('#3d3c40', '#58575b', '#737276', '#8e8d8f', '#adacaa')
BASALT = ramp('#1f1e25', '#302f37', '#43414a', '#57555c', '#706d72')
GRANITE = ramp('#443530', '#604c44', '#7d655a', '#977d70', '#b59b8c')
SOAPSTONE = ramp('#3d4642', '#525d57', '#69766f', '#828f88', '#a2ada6')
VERDIGRIS = ramp('#2f5a4c', '#417a68', '#579682', '#74b09b', '#9accb8')
MARBLE = ramp('#9c958d', '#b9b3aa', '#d0cbc3', '#e2ded8', '#f5f3ef')
VEIN = ramp('#767a83', '#8f939b', '#a7abb1', '#bfc2c6', '#d6d8d9')
ENAMEL = ramp('#7f8a90', '#a3adb1', '#c4cccd', '#dde2e1', '#f5f7f4')
TEAL = ramp('#173b46', '#22586a', '#31788a', '#4b9aa8', '#7cc0c6')
BLUE = ramp('#1a2f55', '#25477c', '#3565a4', '#5087c4', '#86b3e0')
WATER = ramp('#1b3a78', '#2652a0', '#3a6fc4', '#5c92dd', '#a0c6f3')
ICE = ramp('#35608f', '#5184b4', '#77a8d2', '#a3cbe8', '#dff1fb')
GLASS = ramp('#22323a', '#3a515b', '#5b7883', '#93b0b8', '#dcebee')
SOOT = ramp('#08070a', '#100e11', '#1a171b', '#262226', '#373135')
ASH = ramp('#4b4745', '#6a6562', '#8a8480', '#aaa49f', '#cdc8c2')
SAWDUST = ramp('#7b5a31', '#9e7844', '#bf985c', '#d7b579', '#eed9a6')
CHAR = ramp('#120e0d', '#1f1816', '#2e2421', '#43342e', '#5e4a3f')
EMBER = ramp('#4a0f08', '#8f2409', '#d4540f', '#f7932a', '#ffe08a')
LEAF = ramp('#1f3515', '#33541f', '#4c762d', '#6d9a40', '#9cc163')
WOOL = ramp('#6a5236', '#8d7049', '#b0905f', '#ccb081', '#e6d2aa')
RED = ramp('#450d10', '#7d181a', '#b42a26', '#de4b3b', '#f98d74')
GREEN = ramp('#0f3a18', '#1b6428', '#2f963c', '#5cc75c', '#b2f29a')
AMBER = ramp('#53300a', '#8b5210', '#c57f1e', '#f0b03c', '#ffe79a')
CYAN = ramp('#0d3440', '#155d70', '#2494a6', '#50c8d2', '#b4f4f2')
INK = ramp('#1b1a1d', '#2a282b', '#3b393b', '#514e4e', '#6d6967')

FULL = (0, 0, 15, 15)


def _smooth(t):
    return t * t * (3 - 2 * t)


class Paint:
    def __init__(self, ramp_=None, tone=4.0, w=16, h=16):
        self.w, self.h = w, h
        self.mat = [[ramp_] * w for _ in range(h)]
        self.tone = [[float(tone)] * w for _ in range(h)]

    # ------------------------------------------------------------------ pixels
    def _box(self, box):
        x0, y0, x1, y1 = box
        for y in range(max(0, y0), min(self.h - 1, y1) + 1):
            for x in range(max(0, x0), min(self.w - 1, x1) + 1):
                yield x, y

    def put(self, x, y, ramp_, tone):
        """ramp_ None erases."""
        if 0 <= x < self.w and 0 <= y < self.h:
            self.mat[y][x] = ramp_
            self.tone[y][x] = float(tone)
        return self

    def add(self, x, y, d):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.tone[y][x] += d
        return self

    def fill(self, box, ramp_, tone):
        for x, y in self._box(box):
            self.put(x, y, ramp_, tone)
        return self

    def push(self, box, d):
        for x, y in self._box(box):
            self.tone[y][x] += d
        return self

    def hline(self, x0, x1, y, d):
        return self.push((x0, y, x1, y), d)

    def vline(self, x, y0, y1, d):
        return self.push((x, y0, x, y1), d)

    # ------------------------------------------------------------------ light and texture
    def clouds(self, box, amp, sx, sy, seed):
        """Smooth noise in clusters of about sx by sy pixels. Tiles with itself."""
        rnd = random.Random(seed)
        nx, ny = max(1, round(self.w / sx)), max(1, round(self.h / sy))
        grid = [[rnd.uniform(-1, 1) for _ in range(nx)] for _ in range(ny)]
        for x, y in self._box(box):
            fx, fy = (x + 0.5) * nx / self.w, (y + 0.5) * ny / self.h
            ix, iy = int(fx), int(fy)
            tx, ty = _smooth(fx - ix), _smooth(fy - iy)
            a, b = grid[iy % ny][ix % nx], grid[iy % ny][(ix + 1) % nx]
            c, d = grid[(iy + 1) % ny][ix % nx], grid[(iy + 1) % ny][(ix + 1) % nx]
            self.tone[y][x] += amp * ((a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty)
        return self

    def grain(self, box, amp, seed):
        rnd = random.Random(seed)
        for x, y in self._box(box):
            self.tone[y][x] += rnd.uniform(-amp, amp)
        return self

    def light(self, box, amp):
        """Brighter towards the top left, darker towards the bottom right."""
        x0, y0, x1, y1 = box
        span = max(1, (x1 - x0) + (y1 - y0))
        for x, y in self._box(box):
            self.tone[y][x] += amp * (1 - 2.0 * ((x - x0) + (y - y0)) / span)
        return self

    def bevel(self, box, hi, lo, width=1):
        """A raised edge (hi > 0 > lo); swap the two for a sunken one."""
        x0, y0, x1, y1 = box
        for x, y in self._box(box):
            top, left, bottom, right = y - y0, x - x0, y1 - y, x1 - x
            lit, dark = min(top, left), min(bottom, right)
            if lit < width and lit < dark:
                self.tone[y][x] += hi
            elif dark < width and dark < lit:
                self.tone[y][x] += lo
            elif lit < width and lit == dark:
                self.tone[y][x] += (hi + lo) / 2
        return self

    def outline(self, box, d):
        x0, y0, x1, y1 = box
        for x, y in self._box(box):
            if x in (x0, x1) or y in (y0, y1):
                self.tone[y][x] += d
        return self

    def plate(self, box, ramp_, tone, hi=1.5, lo=-1.5, amp=0.6, seed=1, sx=5, sy=1.5):
        """A raised piece of metal or wood: filled, slightly mottled, beveled."""
        self.fill(box, ramp_, tone)
        self.clouds(box, amp, sx, sy, seed)
        self.bevel(box, hi, lo)
        return self

    def rivet(self, x, y, d=2.2):
        self.add(x, y, d)
        self.add(x + 1, y + 1, -1.4)
        self.add(x, y + 1, -0.8)
        self.add(x + 1, y, -0.4)
        return self

    # ------------------------------------------------------------------ sprites and layers
    def sprite(self, rows, legend, x0=0, y0=0):
        """legend: character -> (ramp, tone), or a number that only shifts the tone, or None to erase."""
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch not in legend:
                    continue
                v = legend[ch]
                if v is None:
                    self.put(x0 + x, y0 + y, None, 0)
                elif isinstance(v, tuple):
                    self.put(x0 + x, y0 + y, *v)
                else:
                    self.add(x0 + x, y0 + y, v)
        return self

    def part(self, rows, ramp_, tone=4.8, x0=0, y0=0, edge=0.9, soft=False):
        """A solid object from its outline ('#'): dark rim in its own colour, light from the top left."""
        mask = {(x, y) for y, row in enumerate(rows) for x, c in enumerate(row) if c not in '. '}
        if not mask:
            return self
        lo = min(x + y for x, y in mask)
        span = max(1, max(x + y for x, y in mask) - lo)

        def rim(x, y):
            return any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        for x, y in mask:
            k = (x + y - lo) / span
            if rim(x, y):
                t = edge + (0.9 if k < 0.45 else 0.0) + (1.2 if soft else 0.0)
            else:
                t = tone + 0.9 - 2.0 * k
                if rim(x - 1, y) or rim(x, y - 1):
                    t += 1.5 if k < 0.55 else 0.4
                if rim(x + 1, y) or rim(x, y + 1):
                    t -= 1.3
            self.put(x0 + x, y0 + y, ramp_, t)
        return self

    def over(self, other, x0=0, y0=0):
        """Lays another painting on top."""
        for y in range(other.h):
            for x in range(other.w):
                if other.mat[y][x] is not None:
                    self.put(x0 + x, y0 + y, other.mat[y][x], other.tone[y][x])
        return self

    def copy(self):
        p = Paint(w=self.w, h=self.h)
        p.mat = [r[:] for r in self.mat]
        p.tone = [r[:] for r in self.tone]
        return p

    def crop(self, box):
        x0, y0, x1, y1 = box
        p = Paint(w=x1 - x0 + 1, h=y1 - y0 + 1)
        for y in range(p.h):
            for x in range(p.w):
                p.put(x, y, self.mat[y0 + y][x0 + x], self.tone[y0 + y][x0 + x])
        return p

    def color(self, x, y):
        m = self.mat[y][x]
        return (0, 0, 0, 0) if m is None else m[max(0, min(8, int(math.floor(self.tone[y][x] + 0.5))))]

    def image(self):
        im = Image.new('RGBA', (self.w, self.h), (0, 0, 0, 0))
        for y in range(self.h):
            for x in range(self.w):
                im.putpixel((x, y), self.color(x, y))
        return im


def tint(im, color, amount, box=FULL):
    """Light of another colour falling on a finished picture; amount(x, y) in 0..1."""
    x0, y0, x1, y1 = box
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            p = im.getpixel((x, y))
            k = amount(x, y)
            if p[3] and k > 0:
                q = mix(p, rgb(color), min(1.0, k))
                im.putpixel((x, y), (q[0], q[1], q[2], p[3]))
    return im


# --------------------------------------------------------------------------------------------- reusable surfaces

def bricks(p, box, brick, mortar, seed, h=4, w=8, tone=4.0, joint=4.0, spread=1.1, first=0):
    """Courses of bricks, every one of its own shade, with rounded corners and a shadow in the joint below."""
    x0, y0, x1, y1 = box
    rnd = random.Random(seed)
    p.fill(box, mortar, joint)
    p.clouds(box, 0.7, 3, 2, seed + 1)
    for row, y in enumerate(range(y0, y1 + 1, h)):
        off = (w // 2) if (row + first) % 2 else 0
        shades = [rnd.uniform(-spread, spread) for _ in range(self_count(x0, x1, w))]
        for i, bx in enumerate(range(x0 - off, x1 + 1, w)):
            t = tone + shades[i % len(shades)] if off == 0 else tone + shades[i % max(1, (x1 - x0 + 1) // w)]
            by1 = min(y + h - 2, y1)
            for yy in range(y, by1 + 1):
                for xx in range(max(bx, x0), min(bx + w - 2, x1) + 1):
                    d = 0.8 if yy == y else -0.9 if yy == by1 else 0.0
                    d += 0.4 if xx == bx else -0.6 if xx == bx + w - 2 else 0.0
                    p.put(xx, yy, brick, t + d)
            for xx in range(max(bx, x0), min(bx + w - 2, x1) + 1):
                p.add(xx, by1 + 1, -1.2)
    p.clouds(box, 0.9, 2.5, 1.5, seed + 2)
    return p


def self_count(x0, x1, w):
    return max(1, (x1 - x0 + 1) // w)


def boards(p, box, wood, seed, size=4, tone=4.2, vertical=False, spread=0.8, seam=-2.6, amp=0.9):
    """Boards or staves, each of its own shade, with grain along them and a dark seam between."""
    x0, y0, x1, y1 = box
    rnd = random.Random(seed)
    a0, a1 = (x0, x1) if vertical else (y0, y1)
    for i, a in enumerate(range(a0, a1 + 1, size)):
        b = min(a + size - 1, a1)
        t = tone + rnd.uniform(-spread, spread)
        piece = (a, y0, b, y1) if vertical else (x0, a, x1, b)
        p.fill(piece, wood, t)
        if vertical:
            p.vline(a, y0, y1, 0.9)
            p.vline(b, y0, y1, seam)
            p.vline(b - 1, y0, y1, -0.5)
        else:
            p.hline(x0, x1, a, 0.9)
            p.hline(x0, x1, b, seam)
            p.hline(x0, x1, b - 1, -0.5)
    p.clouds(box, amp, *((1.0, 5.0) if vertical else (5.0, 1.0)), seed + 7)
    p.clouds(box, 0.5, *((2.0, 8.0) if vertical else (8.0, 2.0)), seed + 8)
    return p


def pebbles(p, box, stones, gap, seed, metals=None):
    """Heaped round stones. stones: (x, y, rx, ry, ramp, tone); drawn in order, later ones on top."""
    x0, y0, x1, y1 = box
    p.fill(box, gap, 1.5)
    for (cx, cy, rx, ry, r, t) in stones:
        for y in range(int(cy - ry - 1), int(cy + ry + 2)):
            for x in range(int(cx - rx - 1), int(cx + rx + 2)):
                if not (x0 <= x <= x1 and y0 <= y <= y1):
                    continue
                dx, dy = (x - cx) / (rx + 0.3), (y - cy) / (ry + 0.3)
                q = dx * dx + dy * dy
                if q > 1.0:
                    continue
                shade = -(dx + dy) * 1.5
                edge = -1.6 if q > 0.72 and dx + dy > 0.2 else -0.5 if q > 0.72 else 0.0
                p.put(x, y, r, t + shade + edge)
    p.clouds(box, 0.7, 2, 2, seed)
    return p


def fire_frames(w, h, frames=16, seed=5, density=1.0):
    """A looping fire: noise rising through a heat gradient. -> list of images, transparent where there is no flame."""
    rnd = random.Random(seed)
    nx, ny = max(2, round(w / 2.0)), 4
    grids = [[[rnd.random() for _ in range(nx)] for _ in range(ny)] for _ in range(2)]

    def noise(g, x, y, sx):
        fx, fy = x * nx / w * sx, y % ny
        ix, iy = int(math.floor(fx)), int(fy)
        tx, ty = _smooth(fx - ix), _smooth(fy - iy)
        a, b = g[iy % ny][ix % nx], g[iy % ny][(ix + 1) % nx]
        c, d = g[(iy + 1) % ny][ix % nx], g[(iy + 1) % ny][(ix + 1) % nx]
        return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty
    colors = [None, rgb('#8c2a0a'), rgb('#c9500c'), rgb('#ee7f16'), rgb('#fbb02e'), rgb('#ffdf6e'), rgb('#fff6c4')]
    out = []
    for f in range(frames):
        im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        t = f / frames
        for y in range(h):
            up = (h - 1 - y) / max(1, h - 1)  # 0 at the bottom, 1 at the top
            for x in range(w):
                n = 0.62 * noise(grids[0], x + 0.5, y * 4.0 / (h * 1.1) + t * ny, 1) \
                    + 0.38 * noise(grids[1], x + 0.5, y * 4.0 / (h * 0.7) + t * ny * 2, 1)
                side = min(x, w - 1 - x) / (w / 2.0)
                heat = (1.22 - up * 1.35) * density + (n - 0.5) * 1.5 - (0.22 if side < 0.13 else 0)
                k = 0 if heat < 0.22 else 1 if heat < 0.36 else 2 if heat < 0.52 else 3 if heat < 0.72 else 4 if heat < 0.95 else 5 if heat < 1.25 else 6
                if colors[k]:
                    im.putpixel((x, y), colors[k])
        out.append(im)
    return out


# --------------------------------------------------------------------------------------------- files

class Store:
    """Writes pictures and remembers what has been written."""

    def __init__(self, root):
        self.root = root
        self.names = []

    def save(self, picture, path):
        im = picture.image() if isinstance(picture, Paint) else picture
        full = os.path.join(self.root, path + '.png')
        os.makedirs(os.path.dirname(full), exist_ok=True)
        im.save(full, optimize=True)
        self.names.append(path)

    def animate(self, frames, path, frametime=2, interpolate=False):
        strip = Image.new('RGBA', (frames[0].width, frames[0].height * len(frames)), (0, 0, 0, 0))
        for i, f in enumerate(frames):
            strip.paste(f, (0, i * f.height))
        self.save(strip, path)
        with open(os.path.join(self.root, path + '.png.mcmeta'), 'w') as fh:
            json.dump({'animation': {'frametime': frametime, 'interpolate': interpolate}}, fh)
            fh.write('\n')
