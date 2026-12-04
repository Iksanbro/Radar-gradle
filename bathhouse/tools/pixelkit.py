"""A small pixel-art toolkit for the mod's textures.

Style rules (vanilla-like, in the spirit of well-made content mods):
  * light comes from the top-left: highlights on top/left edges, shadows on bottom/right;
  * every material has a hand-picked, hue-shifted ramp of six tones (index 0 darkest … 5 brightest);
  * shapes are drawn deliberately (outlines, bevels, sprites); texture inside flat areas is sparse and low-contrast.
"""
import math
import random

from PIL import Image


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def ramp(*colors):
    return [hexc(c) for c in colors]


# ---------------------------------------------------------------- materials (dark -> light)
IRON = ramp('#23262e', '#3a3f49', '#575e69', '#7b838d', '#a3abb3', '#d2d8dc')
STEEL = ramp('#2e333b', '#4a515b', '#69717b', '#8d959e', '#b4bbc2', '#e0e4e7')
DARK_IRON = ramp('#100f14', '#1b1a21', '#27262e', '#35343d', '#474651', '#5f5e6a')
COPPER = ramp('#4d2219', '#76351f', '#9e4b2b', '#c3663a', '#df8a55', '#f3b57f')
BRICK = ramp('#3f1913', '#62261b', '#843426', '#a04532', '#bb5c42', '#d47d5c')
MORTAR = ramp('#5d5650', '#7d756d', '#9d948a', '#bdb3a7', '#d6cdc1', '#ece5da')
PLASTER = ramp('#6b645c', '#948b80', '#b8afa3', '#d2cbbf', '#e6e1d7', '#f6f3ed')
OAK = ramp('#3e2b18', '#5c4022', '#7c5830', '#9c723f', '#ba8d52', '#d6ad6d')
SPRUCE = ramp('#2a1d12', '#3f2b1a', '#573c24', '#71502f', '#8b663c', '#a57e4d')
BIRCH = ramp('#6b5a3c', '#8f7c55', '#b4a273', '#cfc08f', '#e3d7aa', '#f2ebcb')
STONE = ramp('#34343b', '#4b4b53', '#64646b', '#7e7e83', '#9a9a9c', '#b9b8b6')
BASALT = ramp('#141318', '#211f27', '#302e37', '#423f4a', '#57545f', '#716e79')
PEBBLE = ramp('#2e2a2a', '#463f3d', '#615753', '#7d716a', '#998b81', '#b9aca0')
SOAPSTONE = ramp('#26322c', '#384a40', '#4d6356', '#647c6d', '#7f9686', '#9db2a2')
MARBLE = ramp('#8a8682', '#aaa6a0', '#c6c2bb', '#dcd9d3', '#ebe9e4', '#f8f7f3')
VEIN = ramp('#5d6570', '#77808b', '#939ba4', '#aab1b8', '#c0c5ca', '#d3d7da')
TILE_BLUE = ramp('#123047', '#1b4a6c', '#266590', '#3a84b2', '#64a7d0', '#a3cde6')
TILE_WHITE = ramp('#7f8b91', '#a2adb2', '#c3ccd0', '#dce3e6', '#eef2f4', '#fbfdfd')
GROUT = ramp('#4d5357', '#666d72', '#80878c', '#9aa1a5', '#b3b9bc', '#cdd2d4')
FIRE = ramp('#5c0c05', '#a3220a', '#d8490d', '#f27f18', '#fdbb3f', '#ffe995')
EMBER = hexc('#fff6d0')
ASH = ramp('#3d3a38', '#575350', '#75706b', '#948e87', '#b3ada5', '#d1ccc5')
SAWDUST = ramp('#6c4a26', '#8d653a', '#ae8450', '#cba468', '#e2c286', '#f3dfae')
ENAMEL = ramp('#5f6a73', '#8994a0', '#b2bcc5', '#d2d9de', '#e8edf0', '#f9fbfc')
ICE = ramp('#16324a', '#22506f', '#327297', '#5097be', '#84c0dd', '#c8e8f6')
POLYMER = ramp('#16181c', '#212429', '#2d3137', '#3b4047', '#4c525a', '#626972')
WATER = ramp('#14305e', '#1d4688', '#2a5fae', '#3c7bd0', '#5f9be2', '#9cc7f2')
HOT_WATER = ramp('#5a1d0c', '#8c2f12', '#bb4a1d', '#dc6b2e', '#ef9455', '#f8c28f')
LEAF = ramp('#1f3714', '#2f501d', '#416c27', '#578a33', '#72a744', '#97c45e')
WOOL = ramp('#4f3f2c', '#6f5a40', '#917a59', '#b19a75', '#cdb893', '#e5d6b7')
GLASS = ramp('#2a3a44', '#3f5763', '#5b7884', '#86a3ad', '#bfd5dc', '#eef6f8')
RED = ramp('#3d0b0b', '#6e1414', '#a11d1d', '#cf2f2a', '#ec5a4c', '#ff9b8a')
GREEN = ramp('#0c3315', '#13521f', '#1c7a2d', '#2fa544', '#5ccc6a', '#a3ef9f')
AMBER = ramp('#4a2a06', '#7a470a', '#a96610', '#d28a1d', '#f0b43c', '#ffe08a')


class Tex:
    def __init__(self, size=16, h=None):
        self.w = size
        self.h = h or size
        self.img = Image.new('RGBA', (self.w, self.h), (0, 0, 0, 0))

    # ---- primitives
    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h and c is not None:
            self.img.putpixel((x, y), c)

    def get(self, x, y):
        return self.img.getpixel((x, y))

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def hline(self, x0, x1, y, c):
        self.rect(x0, y, x1, y, c)

    def vline(self, x, y0, y1, c):
        self.rect(x, y0, x, y1, c)

    def frame(self, x0, y0, x1, y1, c):
        self.hline(x0, x1, y0, c)
        self.hline(x0, x1, y1, c)
        self.vline(x0, y0, y1, c)
        self.vline(x1, y0, y1, c)

    def bevel(self, x0, y0, x1, y1, light, dark):
        """Top and left edges light, bottom and right edges dark."""
        self.hline(x0, x1, y0, light)
        self.vline(x0, y0, y1, light)
        self.hline(x0, x1, y1, dark)
        self.vline(x1, y0, y1, dark)

    def panel(self, x0, y0, x1, y1, r, base=2, outline=True, sunken=False):
        """A beveled panel: dark outline, fill r[base], raised (or sunken) inner bevel."""
        if outline:
            self.frame(x0, y0, x1, y1, r[0])
            x0, y0, x1, y1 = x0 + 1, y0 + 1, x1 - 1, y1 - 1
        self.rect(x0, y0, x1, y1, r[base])
        hi, lo = r[min(5, base + 2)], r[max(0, base - 1)]
        if sunken:
            hi, lo = lo, hi
        if x1 > x0 and y1 > y0:
            self.bevel(x0, y0, x1, y1, hi, lo)
            self.px(x1, y0, r[base])
            self.px(x0, y1, r[base])

    def sprite(self, rows, legend, x0=0, y0=0):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in legend and legend[ch] is not None:
                    self.px(x0 + x, y0 + y, legend[ch])

    def speckle(self, x0, y0, x1, y1, colors, count, seed, avoid=None):
        rnd = random.Random(seed)
        for _ in range(count):
            x, y = rnd.randint(x0, x1), rnd.randint(y0, y1)
            if avoid and self.get(x, y)[:3] in avoid:
                continue
            self.px(x, y, rnd.choice(colors))

    def rivet(self, x, y, r):
        self.px(x, y, r[5])
        self.px(x + 1, y, r[3])
        self.px(x, y + 1, r[3])
        self.px(x + 1, y + 1, r[1])

    def copy(self):
        t = Tex(self.w, self.h)
        t.img = self.img.copy()
        return t

    def paste(self, other, x0=0, y0=0):
        self.img.alpha_composite(other.img, (x0, y0))

    def save(self, root, path):
        import os
        full = os.path.join(root, path + '.png')
        os.makedirs(os.path.dirname(full), exist_ok=True)
        self.img.save(full)


def blend(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(4))


# ---------------------------------------------------------------- reusable materials

def brushed(t, r, x0, y0, x1, y1, seed, base=2):
    """Polished metal sheet: flat tone, two soft diagonal sheens, a few specks."""
    t.rect(x0, y0, x1, y1, r[base])
    span = (x1 - x0) + (y1 - y0)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            k = (x - x0) + (y1 - y)  # diagonal from bottom-left to top-right
            if span * 0.55 <= k <= span * 0.55 + 2 or span * 0.55 + 4 == k:
                t.px(x, y, r[base + 1])
    rnd = random.Random(seed)
    for _ in range(max(2, (x1 - x0) // 4)):
        t.px(rnd.randint(x0, x1), rnd.randint(y0, y1), r[base - 1])


def bricks(t, r, mortar, x0=0, y0=0, x1=15, y1=15, h=4, w=8, seed=0, row_offset=None):
    """Vanilla-style bricks: light mortar, every brick lit on top, shaded at the bottom right."""
    rnd = random.Random(seed)
    t.rect(x0, y0, x1, y1, mortar[3])
    row = 0
    y = y0
    while y <= y1:
        off = (row_offset if row_offset is not None else w // 2) if row % 2 else 0
        bx = x0 - off
        while bx <= x1:
            ex = bx + w - 2
            ey = min(y + h - 2, y1)
            tone = rnd.choice((2, 2, 3, 3, 4))
            for yy in range(y, ey + 1):
                for xx in range(max(bx, x0), min(ex, x1) + 1):
                    t.px(xx, yy, r[tone])
            t.hline(max(bx, x0), min(ex, x1), y, r[min(5, tone + 1)])
            t.hline(max(bx, x0), min(ex, x1), ey, r[tone - 1])
            if bx + w - 2 <= x1:
                t.vline(min(ex, x1), y, ey, r[tone - 1])
            if rnd.random() < 0.6:
                sx = rnd.randint(max(bx, x0), min(ex, x1))
                sy = rnd.randint(y, ey)
                t.px(sx, sy, r[tone - 1])
            # mortar shadow under the brick
            t.hline(max(bx, x0), min(ex + 1, x1), min(ey + 1, y1), mortar[2])
            bx += w
        y += h
        row += 1


def staves(t, r, x0=0, x1=15, y0=0, y1=15, width=4, seed=0):
    """Vertical wooden staves (barrel style): lit left edge, dark seam, sparse grain."""
    rnd = random.Random(seed)
    x = x0
    while x <= x1:
        ex = min(x + width - 1, x1)
        tone = rnd.choice((2, 3, 3))
        t.rect(x, y0, ex - 1, y1, r[tone])
        t.vline(x, y0, y1, r[tone + 1])
        t.vline(ex, y0, y1, r[0])
        for _ in range(3):
            gx = rnd.randint(x + 1, max(x + 1, ex - 1))
            gy = rnd.randint(y0, y1 - 3)
            t.vline(gx, gy, gy + rnd.randint(1, 3), r[tone - 1])
        x += width


def planks(t, r, y0=0, y1=15, x0=0, x1=15, height=4, seed=0):
    """Horizontal boards with grain and nail heads."""
    rnd = random.Random(seed)
    y = y0
    while y <= y1:
        ey = min(y + height - 1, y1)
        tone = rnd.choice((2, 3, 3))
        t.rect(x0, y, x1, ey - 1, r[tone])
        t.hline(x0, x1, y, r[tone + 1])
        t.hline(x0, x1, ey, r[0])
        for _ in range(3):
            gy = rnd.randint(y + 1, max(y + 1, ey - 1))
            gx = rnd.randint(x0, x1 - 4)
            t.hline(gx, gx + rnd.randint(2, 5), gy, r[tone - 1])
        y += height


def pebble(t, cx, cy, rx, ry, r, light=True):
    """A rounded stone: outlined, lit from the top-left, with a specular spot."""
    pts = set()
    for y in range(int(cy - ry - 1), int(cy + ry + 2)):
        for x in range(int(cx - rx - 1), int(cx + rx + 2)):
            if ((x - cx) / (rx + 0.35)) ** 2 + ((y - cy) / (ry + 0.35)) ** 2 <= 1.0:
                pts.add((x, y))
    for (x, y) in pts:
        if any((x + dx, y + dy) not in pts for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            t.px(x, y, r[0])
            continue
        d = ((x - cx) + (y - cy)) / (rx + ry)
        tone = 4 if d < -0.35 else 3 if d < 0.15 else 2
        t.px(x, y, r[tone])
    if light:
        t.px(int(round(cx - rx * 0.4)), int(round(cy - ry * 0.4)), r[5])


def stone_heap(t, palettes, seed, x0=0, y0=0, x1=15, y1=15, dark=None):
    """A heap of pebbles filling a region (heater stones seen from above or through a grate)."""
    if dark is not None:
        t.rect(x0, y0, x1, y1, dark)
    layout = [(2.5, 2.5, 2.4, 2.0), (8.0, 2.0, 2.6, 1.8), (13.3, 3.0, 2.2, 2.4), (5.0, 6.8, 2.7, 2.1),
              (11.0, 7.2, 2.5, 2.2), (1.6, 9.5, 1.8, 2.3), (7.5, 11.2, 2.5, 2.2), (13.6, 11.5, 2.1, 2.3),
              (3.6, 14.0, 2.4, 1.8), (10.2, 15.0, 2.4, 1.6), (15.6, 6.8, 1.2, 1.8)]
    rnd = random.Random(seed)
    for (cx, cy, rx, ry) in layout:
        r = rnd.choice(palettes)
        pebble(t, x0 + cx * (x1 - x0) / 15.0, y0 + cy * (y1 - y0) / 15.0, rx, ry, r)


FIRE_FRAMES = [
    ["..a..b..", ".aba.cb.", "abcbacba", "bcdcbdcb", "cdedcede", "deeedeee"],
    [".a...ab.", "abab.bca", "bcbaacbb", "cdcbbdcc", "deddcedd", "eeeedeee"],
    ["...a..a.", "..aba.ba", "aabcbacb", "bbcdcbdc", "ccdedcde", "deeeeeed"],
    ["a...b...", "ba.aca.a", "cbabdbab", "dcbcecbc", "edcdedcd", "eedeeede"],
]


def fire(t, x0, y0, w, h, frame=0, dark=None):
    """Flames in a firebox window: hot white-yellow at the bottom, red tips on top."""
    legend = {'.': dark, 'a': FIRE[1], 'b': FIRE[2], 'c': FIRE[3], 'd': FIRE[4], 'e': FIRE[5]}
    rows = FIRE_FRAMES[frame % len(FIRE_FRAMES)]
    for y in range(h):
        src = rows[min(len(rows) - 1, int(y * len(rows) / h + (len(rows) - h if h < len(rows) else 0)))] if h != len(rows) else rows[y]
        for x in range(w):
            ch = src[x % len(src)]
            t.px(x0 + x, y0 + y, legend[ch])
    # glowing coals at the very bottom
    for x in range(w):
        if (x + frame) % 3 == 0:
            t.px(x0 + x, y0 + h - 1, EMBER)


def ring(t, cx, cy, radius, c, step=6):
    for a in range(0, 360, step):
        t.px(int(round(cx + radius * math.cos(math.radians(a)))), int(round(cy + radius * math.sin(math.radians(a)))), c)


def disc(t, cx, cy, radius, c):
    for y in range(int(cy - radius - 1), int(cy + radius + 2)):
        for x in range(int(cx - radius - 1), int(cx + radius + 2)):
            if (x - cx) ** 2 + (y - cy) ** 2 <= radius * radius:
                t.px(x, y, c)
