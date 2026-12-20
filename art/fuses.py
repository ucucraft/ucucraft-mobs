"""How each creeper burns down its fuse.

Only the part that would really burst gives way: the keg of a Powder Monkey, the cap of a Puffball, the crystals of
a Shard Creeper. Many also change colour. A `flash` is a second skin kept just inside the first. It jumps out and
back like the white blink of a vanilla creeper, faster towards the end, and some of them glow.
`flare=` in the roster sets how much light the burning fuse throws on the cave around it.
"""
import math
import zlib

import numpy as np

from core import Box
from paint import rgb

LEGS = (('rf', 1), ('rb', 1), ('lf', -1), ('lb', -1))
CORE = dict(body=(0, 12, 0), hi_head=(0, 22, 0), root=(0, 0, 0))
SOLID = ('head', 'torso')
FUSES = {}


def fuse(*names):
    def add(fn):
        for n in names:
            FUSES[n] = fn
        return fn
    return add


def late(t, power=1.8):
    return t ** power


def shiver(t, speed=60, size=1.):
    return size * t * math.sin(t * speed)


def blink(t):
    """Quicker and quicker, then it stays on."""
    return t > .9 or t > .16 and (8 * t * t) % 1 < .5


def ramp(stops):
    """Straight lines between (time, value) stops."""
    xs = [a for a, _ in stops]
    return lambda t: float(np.interp(t, xs, [v for _, v in stops]))


class Fuse:
    def __init__(self, m):
        self.m, self.tracks, self.count = m, {}, 0

    # -------------------------------------------------------------- pieces
    def split(self, names, pivot='core', bone=None):
        """Give the named cubes bones of their own. A loose piece that already has one keeps it."""
        m, found = self.m, {}
        for c in m.cubes:
            if c.name in names and (bone is None or c.bone == bone):
                found.setdefault(c.bone, []).append(c)
        out = []
        for owner, cubes in found.items():
            if owner not in ('body', 'hi_head', 'root') and len(cubes) == sum(c.bone == owner for c in m.cubes):
                out.append(owner)
                continue
            low = [min(c.at[i] for c in cubes) for i in range(3)]
            high = [max(c.at[i] + c.size[i] for c in cubes) for i in range(3)]
            at = pivot if isinstance(pivot, tuple) else CORE.get(owner, low) if pivot == 'core' else ((low[0] + high[0]) / 2, low[1] if pivot == 'base' else high[1] if pivot == 'top' else (low[1] + high[1]) / 2, (low[2] + high[2]) / 2)
            name = f'fuse{self.count}'
            self.count += 1
            m.bone(name, at, owner)
            for c in cubes:
                c.bone = name
            out.append(name)
        return out

    def set(self, bones, channel, fn):
        for b in [bones] if isinstance(bones, str) else bones:
            if b in self.m.bones:
                self.tracks[b, channel] = fn

    def grow(self, names, to, pivot='core', power=1.8, shake=.05, bone=None, start=0.):
        """The named pieces swell to the given share of their size."""
        x, y, z = to if isinstance(to, tuple) else (to,) * 3
        bones = self.split(names, pivot, bone)
        for i, b in enumerate(bones):
            def scale(t, p=i * 1.7):
                f = max(0, (t - start) / (1 - start))
                s = f ** power
                j = shake * f * math.sin(t * 58 + p)
                return 1 + (x - 1) * s + j, 1 + (y - 1) * s - j, 1 + (z - 1) * s + j
            self.set(b, 'scale', scale)
        return bones

    def beat(self, names, to, beats=4, pivot='mid'):
        """Pumps like a heart, harder each time."""
        bones = self.split(names, pivot)
        def scale(t):
            thump = max(0, math.sin(math.tau * beats * t ** 1.4)) ** 2
            s = 1 + (to - 1) * (.35 * late(t) + .65 * thump * (.35 + .65 * t))
            return s, s, s
        self.set(bones, 'scale', scale)
        return bones

    def puff(self, wide=1.05, tall=1.02, shake=1.):
        """The body itself. Below one it draws in."""
        self.set('body', 'scale', lambda t: (1 + (wide - 1) * late(t) + .022 * shake * shiver(t), 1 + (tall - 1) * late(t) - .018 * shake * shiver(t), 1 + (wide - 1) * late(t) + .022 * shake * shiver(t)))

    def turn(self, bones, fn):
        self.set(bones, 'rotation', fn)

    def move(self, bones, fn):
        self.set(bones, 'position', fn)

    def spin(self, bones, turns, axis='y'):
        """Whole turns that start slowly."""
        self.set(bones, 'rotation', lambda t: tuple(360 * turns * t ** 2 * (axis == k) for k in 'xyz'))

    def flash(self, color, level=0, names=SOLID, strength=.72, steady=False):
        """Blink in another colour."""
        m, c = self.m, rgb(color)
        for cube in [q for q in m.cubes if q.name in names and not any(q.rot) and min(q.size) > 1.5]:
            skin = Box(*cube.size)
            for a, b in ((skin.side, cube.box.side), (skin.top, cube.box.top), (skin.bottom, cube.box.bottom)):
                a[:] = b
                a[..., :3] = np.clip(b[..., :3] * (1 - strength) + c * strength, 0, 255).astype(np.uint8)
            name = f'flash{self.count}'
            self.count += 1
            x, y, z = (a + s / 2 for a, s in zip(cube.at, cube.size))
            m.bone(name, (x, y, z), cube.bone)
            inner = [s - .7 for s in cube.size]
            m.cube(name, tuple(a + .35 for a in cube.at), tuple(inner), skin, name='flash', glow=level)
            shown = tuple((s + 2 * cube.inflate + .26) / i for s, i in zip(cube.size, inner))
            self.set(name, 'scale', (lambda t, shown=shown: shown if (t > .45 if steady else blink(t)) else (1, 1, 1)))

    # -------------------------------------------------------------- clip
    def draw(self):
        m = self.m
        k = 1 if zlib.crc32(m.name.encode()) % 2 else -1
        base = {('body', 'scale'): lambda t: (1 + .02 * shiver(t),) * 3, ('body', 'rotation'): lambda t: (0, 0, 2.4 * k * shiver(t, 75)),
                ('hi_head', 'rotation'): lambda t: (3 * late(t), 2 * shiver(t, 66), 0),
                **{('leg_' + n, 'rotation'): (lambda t, s=s: (0, 0, 7 * t * s)) for n, s in LEGS}}
        m.anim('swell', 1.5, {**base, **self.tracks})
        m.anims['swell'].update(step=.05, loop=False)


def prepare(m):
    f = Fuse(m)
    FUSES.get(m.name.removeprefix('sea_'), vanilla)(f)
    return f


def vanilla(f):
    """The fuse every player knows, white blink included."""
    f.puff(1.17, 1.09)
    f.flash('#ffffff', 0, (*SOLID, 'foot'), .6)


# ================================================================ pirates and powder
@fuse('powder_monkey')
def _(f):
    # Only the keg gives way. Its hoops slide apart, and the spark eats the rope from the top.
    keg = f.grow(('keg', 'lashing', 'bung'), (1.42, 1.2, 1.42), (0, 11.5, 0), shake=.035)
    f.flash('#ff6a2a', 12, ('keg',), .6)
    f.m.bones['fuse']['parent'] = keg[0]
    f.set('fuse', 'scale', lambda t: (1, 1 - .9 * t, 1))
    f.turn('fuse', lambda t: (0, 0, 6 * math.sin(t * 40)))
    f.puff(1, 1, .3)
    f.turn('hi_head', lambda t: (-16 * min(1, t * 4) + 3 * shiver(t, 70), 22 * math.sin(t * 26) * (1 - .4 * t), 0))  # It looks for a way out.


@fuse('blasting_creeper')
def _(f):
    f.grow(('stick',), (1.22, 1.3, 1.5), (0, 11.5, 0))
    f.grow(('fuse',), (1, .1, 1), 'base', power=1, shake=0)
    f.grow(('spark', 'clock'), 1.5, 'mid')
    f.flash('#ff5a2a', 11, ('stick',), .65)


@fuse('bellows_creeper')
def _(f):
    # It pumps itself up, each breath deeper than the last.
    bag = f.split(('pleat',), 'base')
    def pump(t):
        w = math.sin(math.tau * 3.5 * t ** 1.2)
        return 1 + .4 * late(t) - .08 * w, 1 + .1 * t + .2 * w * (1 - .5 * t), 1 + .5 * late(t) - .08 * w
    f.set(bag, 'scale', pump)
    f.move('hi_head', lambda t: (0, 12 * (.1 * t + .2 * math.sin(math.tau * 3.5 * t ** 1.2) * (1 - .5 * t)), 0))
    f.spin(f.split(('handle',), 'mid'), 3, 'x')
    f.grow(('nozzle',), 1.5, 'mid')


# ================================================================ plants and mushrooms
@fuse('puffball_creeper')
def _(f):
    f.grow(('cap',), (1.35, 1.75, 1.35), (0, 24.5, 0))
    f.grow(('puffball',), 1.7, 'mid')
    f.puff(.92, .94)


@fuse('thistle_creeper')
def _(f):
    f.grow(('spike',), (1.5, 1.06, 1.7))
    f.grow(('flower',), 1.8, (0, 25.6, 0))
    f.flash('#c77ae6', 0, strength=.45)


@fuse('bloom_creeper')
def _(f):
    # The spring flowers open wide and the blossom swells.
    f.grow(('flower',), 1.8, (0, 26, 0))
    f.grow(('blossom',), (1.2, 1.15, 1.45), 'mid')
    f.flash('#f08aa4', 0, strength=.42)


@fuse('melon_creeper', 'gourd_creeper')
def _(f):
    # Ripe to bursting: the rind swells, the stalk shakes loose.
    f.puff(1.14, 1.06)
    f.grow(('stalk', 'leaf', 'vine'), (1.4, 1.6, 1.4), (0, 26.4, 0))
    f.flash('#ffd27a' if f.m.name.endswith('gourd_creeper') else '#ff7a6a', 0, strength=.45)


@fuse('tinsel_creeper')
def _(f):
    # The fairy lights chase round the garland, quicker and quicker, twinkling, until every one is lit.
    m = f.m
    bulbs = [c for c in m.cubes if c.name == 'bulb']
    for i, cube in enumerate(bulbs):
        mid = tuple(a + s / 2 for a, s in zip(cube.at, cube.size))
        bulb = m.bone(f'fuse{f.count}', mid, cube.bone)
        cube.bone = bulb
        # A brighter twin kept inside the bulb, like a flash skin. Lit, it bursts out past the glass.
        halo = m.bone(f'fuse{f.count}_lit', mid, bulb)
        f.count += 1
        inner = tuple(s / 2 for s in cube.size)
        lit = Box(*inner)
        color = np.clip(cube.box.side[0, 0, :3] * .65 + 255 * .35, 0, 255).astype(np.uint8)
        for face in (lit.side, lit.top, lit.bottom):
            face[..., :3], face[..., 3] = color, 255
        m.cube(halo, tuple(c - s / 2 for c, s in zip(mid, inner)), inner, lit, name='flash', glow=15)

        def on(t, k=i / len(bulbs)):
            # A chase that runs quicker and quicker, its gaps closing, then every bulb stays on.
            return t > .88 or (2 * t + 5 * t * t + k) % 1 < .3 + .35 * t

        def scale(t, k=i, on=on):
            if not on(t):
                return 1, 1, 1
            s = 2.7 + .8 * late(t) + .35 * math.sin(t * 90 + k * 2.3)  # The twinkle.
            return s, s, s
        f.set(halo, 'scale', scale)
        f.set(bulb, 'scale', lambda t: (1 + .35 * late(t),) * 3)
        f.turn(bulb, lambda t, k=i: (0, 0, 9 * math.sin(t * 34 + k * 1.9) * (1 - .5 * t)))  # The garland sways.
    f.puff(1.08, 1.02)
    f.flash('#e6b53c', 12, strength=.55)


@fuse('firefly_creeper')
def _(f):
    # The swarm comes home and lights it from inside.
    for i in range(5):
        at = f.m.bones[f'fly{i}']['pivot']
        home = (0, 22, -5.5)
        f.move(f'fly{i}', lambda t, at=at, i=i: tuple((h - a) * late(t, 1.4) + 5 * (1 - t) * math.sin(math.tau * (2.2 * t + i / 5 + q)) for a, h, q in zip(at, home, (0, .3, .25))))
        f.set(f'fly{i}', 'scale', lambda t: (1 + 1.6 * t,) * 3)
    f.flash('#ffe86b', 14, strength=.6)


@fuse('orchid_creeper')
def _(f):
    f.grow(('frond',), (1.35, 1.2, 1.35), (0, 26.6, 0), bone='hi_head')
    f.grow(('core',), (1.9, 2.1, 1.9), (0, 25.6, 0))
    f.flash('#f78fd0', 0, ('head',), .45)


@fuse('sporebloom_creeper')
def _(f):
    f.grow(('petal', 'heart'), (1.4, 1.25, 1.4), (0, 25.5, 0))
    for i in range(3):
        f.set(f'stamen{i}', 'scale', lambda t, i=i: (1 + .7 * late(t), 1 + .9 * late(t) + .06 * shiver(t, 50 + i), 1 + .7 * late(t)))
    f.puff(1.1, .95)
    f.flash('#ffb0e0', 8, strength=.4)


@fuse('pitch_creeper')
def _(f):
    # Pine pitch burns from the trunk out.
    f.grow(('bough',), (1.22, 1.06, 1.22), (0, 26, 0), shake=.1)
    f.grow(('pitch',), (1.14, 1.0, 1.2))
    f.flash('#ff8a2a', 13, strength=.62)


@fuse('sapwell_creeper')
def _(f):
    f.grow(('crown',), (1.1, 1.6, 1.1), (0, 25, 0))
    f.turn('pail', lambda t: (34 * t * math.sin(t * 34), 0, 22 * t * math.sin(t * 27)))
    f.grow(('spile',), 1.5, (0, 11, -2))
    f.puff(1.16, 1.02)
    f.flash('#ffb52e', 10, ('torso',), .6)


@fuse('hushwood_creeper')
def _(f):
    f.beat(('heart',), 2.6)
    f.flash('#ff9a3a', 12, ('torso',), .5)
    f.puff(1, .96, .5)
    f.turn('hi_head', lambda t: (16 * late(t), 0, 4 * shiver(t, 40)))


@fuse('thornheart_creeper')
def _(f):
    f.grow(('spike',), (1.6, 1.08, 1.9))
    f.grow(('rose', 'sepal'), 1.6, (0, 25.6, 0), bone='hi_head')
    f.grow(('rose', 'sepal'), 1.5, 'mid', bone='body')
    f.grow(('beam', 'tine', 'burr'), (1.25, 1.35, 1.25), (0, 25, 0))
    f.flash('#c0263a', 0, strength=.4)


@fuse('drought_creeper')
def _(f):
    # It dries out and shrinks until the clay splits.
    f.puff(.84, .93, 1.3)
    f.grow(('grass',), (1.3, 1.5, 1.3), 'core')
    f.set('dust', 'scale', lambda t: (1 + .5 * t, 1 + .6 * t, 1 + .5 * t))
    f.flash('#ffe0a0', 0, strength=.55)


# ================================================================ water and weather
@fuse('squall_creeper')
def _(f):
    f.grow(('cloud',), (1.4, 1.5, 1.4), (0, 25.6, 0))
    f.spin('gale', 5)
    f.set('gale', 'scale', lambda t: (1 + .5 * t, 1 + .6 * t, 1 + .5 * t))
    bolts = f.split(('bolt',))
    f.set(bolts, 'scale', lambda t: (1.35, 1.3, 1.35) if blink(t) else (.5, .5, .5))
    f.flash('#dffbff', 15, strength=.75)


@fuse('hailstone_creeper')
def _(f):
    f.grow(('hailstone',), (1.45, 1.1, 1.5))
    f.grow(('stone',), (1.3, 1.25, 1.3), (0, 25.8, 0), shake=.1)
    f.puff(.95, .98, 1.5)


@fuse('undertow_creeper')
def _(f):
    # The tide draws back first. Then the wave stands up.
    f.puff(.88, 1.02)
    f.spin('swirl', 4)
    f.set('swirl', 'scale', lambda t: (1.1 - .35 * late(t), 1 + 1.8 * late(t), 1.1 - .35 * late(t)))
    f.grow(('wave', 'crest'), (1.2, 1.7, 1.3), (0, 25.6, 2), power=2.4)
    f.grow(('fin',), 1.35)


@fuse('quicksand_creeper')
def _(f):
    # It sinks into its own pool while the pool spreads.
    f.move('body', lambda t: (0, -4.5 * late(t, 1.5), 0))
    for n, _ in LEGS:
        f.move('leg_' + n, lambda t: (0, -4.5 * late(t, 1.5), 0))
        f.set('leg_' + n, 'rotation', lambda t: (0, 0, 0))
    f.grow(('pool',), (1.6, 1.8, 1.6), (0, 0, 0), shake=.08)
    f.grow(('drip',), (1.18, 1, 1.3), 'core')


@fuse('sandveil_creeper')
def _(f):
    for b, side in (('veil520', (0, 0, 1)), ('veiln520', (0, 0, -1)), ('veil052', (-1, 0, 0))):
        f.turn(b, lambda t, side=side: tuple(78 * min(1, t * 1.6) * s + 6 * shiver(t, 50) for s in side))
    f.turn('body', lambda t: (0, 720 * t ** 2, 0))
    f.grow(('crown',), (1.15, 1.5, 1.15), (0, 25, 0))
    f.grow(('sand',), (1.25, 1.1, 1.4), (0, 6, 0))


@fuse('solar_wind_creeper')
def _(f):
    for s, k in (('wing_r', 1), ('wing_l', -1)):
        f.turn(s, lambda t, k=k: (0, 0, (34 * t + 9 * math.sin(t * 44)) * k))
        f.set(s, 'scale', lambda t: (1 + .35 * late(t), 1 + .35 * late(t), 1))
    for i in range(5):
        f.set(f'plasma{i}', 'scale', lambda t, i=i: (1 + .4 * t, 1 + 1.5 * late(t) + .2 * math.sin(t * 50 + i), 1))
    f.flash('#ffd98a', 13, strength=.55)


# ================================================================ leeches and blood
@fuse('leech_creeper')
def _(f):
    # The leeches fill up and the creeper runs dry.
    for i in range(6):
        f.set(f'leech{i}', 'scale', lambda t, i=i: (1 + 1.1 * late(t, 1.3) + .08 * math.sin(t * 40 + i), 1 + .35 * late(t), 1 + 1.1 * late(t, 1.3) + .08 * math.sin(t * 40 + i)))
    f.puff(.8, .95)


@fuse('leechheart_creeper')
def _(f):
    f.beat(('heart',), 2.2)
    for i in range(4):
        f.set(f'body_vine{i}', 'scale', lambda t, i=i: (1 + .7 * max(0, math.sin(math.tau * 4 * t ** 1.4 - .6 - i * .2)),) * 3)
    f.grow(('valve',), (1.5, 1.7, 1.5), (0, 25.6, 0))
    f.flash('#e0284a', 9, ('torso', 'head'), .5)


@fuse('red_moon_creeper')
def _(f):
    f.set('crescent', 'scale', lambda t: (1 + .5 * late(t),) * 3)
    f.turn('crescent', lambda t: (0, 0, 90 * t ** 2))
    orbit(f, 'rock', 3, 1.5)
    f.flash('#ff5a48', 13, strength=.55)


@fuse('nightfall_creeper')
def _(f):
    # It folds into its cloak until only the cloak is left.
    f.puff(.86, .82, .6)
    for b, side in (('cloak90True', (0, 0, 1)), ('cloak90False', (0, 0, -1)), ('cloak0False', (-1, 0, 0))):
        f.turn(b, lambda t, side=side: tuple((40 * math.sin(math.pi * min(1, t * 1.4)) - 10 * t) * s + 5 * shiver(t, 45) for s in side))
        f.set(b, 'scale', lambda t: (1.1 + .3 * t, 1 + .15 * t, 1))
    f.turn('hi_head', lambda t: (30 * late(t, 1.3), 0, 5 * shiver(t)))


# ================================================================ frost
@fuse('hoarfrost_creeper')
def _(f):
    f.grow(('fleece',), (1.3, 1.05, 1.42), shake=.06)
    f.grow(('ice',), (1.15, 1.9, 1.15), 'top')
    f.flash('#bfe6ff', 0, ('head',), .6)


@fuse('black_ice_creeper')
def _(f):
    f.puff(.92, .97, 1.6)
    f.grow(('crystal',), (1.5, 1.2, 1.5))
    f.grow(('ice',), (1.2, 1.8, 1.2), 'top')
    f.flash('#e6f8ff', 0, strength=.7)


@fuse('icefall_creeper')
def _(f):
    f.puff(.94, 1, 1.5)
    f.grow(('crystal',), (1.3, 1.8, 1.3), (0, 25.6, 0))
    f.grow(('ice',), (1.3, 1.3, 1.45))
    f.flash('#dff6ff', 6, strength=.65)


# ================================================================ fire
@fuse('cinder_creeper', 'magma_vent_creeper', 'coal_seam_creeper', 'flare_creeper', 'sun_kiln_creeper')
def _(f):
    slug = f.m.name.removeprefix('sea_')
    f.puff(1.08, 1.03)
    if slug == 'cinder_creeper':
        f.grow(('crystal',), (1.4, 1.8, 1.4), (0, 25.6, 1), bone='hi_head')
        f.grow(('crystal',), (1.5, 1.2, 1.6), bone='body')
        f.flash('#ff8a2a', 14, strength=.7)
    elif slug == 'magma_vent_creeper':
        # The cone chokes, swells and starts to spit.
        f.grow(('cone', 'vent'), (1.35, 1.7, 1.35), (0, 25.8, 0))
        for i in range(3):
            f.set(f'smoke{i}', 'scale', lambda t, i=i: (1 + 1.1 * t + .2 * math.sin(t * 40 + i),) * 3)
            f.move(f'smoke{i}', lambda t, i=i: (math.sin(t * 22 + i * 2), 6 * t + i * 2 * t, math.cos(t * 19 + i)))
        f.flash('#ff6a1e', 14, strength=.68)
    elif slug == 'coal_seam_creeper':
        f.grow(('coal',), (1.35, 1.5, 1.35), (0, 25.6, 0))
        f.set('smoke', 'scale', lambda t: (1 + .8 * t, 1 + 1.2 * t, 1 + .8 * t))
        f.flash('#ff7a2c', 13, strength=.6, steady=True)
    elif slug == 'flare_creeper':
        for h in (9, 11, 13):
            f.set(f'flare{h}', 'scale', lambda t, h=h: (1 + .6 * late(t), 1 + 1.2 * late(t) + .2 * t * math.sin(t * 52 + h), 1 + .6 * late(t)))
        f.flash('#ffd67a', 15, strength=.72)
    else:
        f.grow(('fire',), (1.3, 1.3, 1.6), 'mid')
        f.spin('halo', 3, 'z')
        f.set('halo', 'scale', lambda t: (1 + .3 * late(t),) * 3)
        f.grow(('flue',), (1.1, 1.5, 1.1), 'base')
        f.flash('#ff9a3a', 14, strength=.6)


@fuse('brimstone_creeper')
def _(f):
    f.grow(('crystal',), (1.4, 1.6, 1.4), (0, 25.6, 0), bone='hi_head')
    f.grow(('crystal', 'vent'), (1.45, 1.15, 1.55), bone='body')
    f.flash('#f4ff6a', 12, strength=.6)


# ================================================================ crystals and stone
@fuse('shard_creeper')
def _(f):
    f.grow(('crystal',), (1.35, 1.75, 1.35), (0, 25.5, 0), bone='hi_head')
    f.grow(('crystal',), (1.75, 1.2, 1.8), bone='body')
    f.grow(('lining',), (1.2, 1.4, 1), 'mid')
    f.flash('#d9a0ff', 12, strength=.55)


@fuse('shardspitter_creeper')
def _(f):
    f.grow(('crystal',), (1.4, 1.8, 1.4), (0, 26, 0), bone='hi_head')
    f.grow(('crystal',), (1.6, 1.3, 1.6), bone='body')
    f.flash('#fff2ca', 10, strength=.55)


@fuse('kiln_bombardier')
def _(f):
    # The lid rattles, the bands strain and the fuse burns down to the spark.
    f.puff(1.1, 1.04)
    f.move('hi_head', lambda t: (.6 * shiver(t, 70), 0, .6 * shiver(t, 64)))
    f.grow(('band',), (1.12, 1.4, 1.2), 'mid')
    f.grow(('spark',), 2.6, 'mid')
    f.flash('#ffb04a', 14, strength=.7)


@fuse('mycelium_creeper')
def _(f):
    f.grow(('toadstool', 'stem'), (1.5, 1.4, 1.5), (0, 26, 0))
    f.grow(('mycelium',), (1.15, 1.1, 1.4), 'mid')
    f.puff(1.08, .96)
    f.flash('#ffdf7c', 6, strength=.42)


@fuse('prism_creeper')
def _(f):
    f.grow(('crystal',), (1.6, 1.15, 1.6))
    f.grow(('beam', 'tine', 'burr'), (1.2, 1.4, 1.2), (0, 25, 0))
    f.flash('#8affd8', 12, ('torso',), .6)
    f.flash('#ff9af0', 12, ('head',), .6)


@fuse('gilded_creeper')
def _(f):
    f.grow(('crystal',), (1.4, 1.7, 1.4), (1, 25.6, 1), bone='hi_head')
    f.grow(('crystal',), (1.6, 1.15, 1.7), bone='body')
    f.flash('#ffd84a', 8, strength=.6)


@fuse('dripstone_creeper')
def _(f):
    f.grow(('dripstone',), (1.15, 1.6, 1.15), (0, 25.5, 0), bone='hi_head')
    f.grow(('dripstone',), (1.6, 1.1, 1.7), bone='body')
    f.puff(.97, 1, 1.5)


@fuse('gravel_creeper')
def _(f):
    # It shakes itself to pieces.
    f.puff(1.13, .95, 2)
    for b in f.split(('stone',)):
        f.move(b, lambda t: (.9 * shiver(t, 47), 2.2 * abs(shiver(t, 31)), .9 * shiver(t, 53)))
    f.grow(('flint',), 1.6, 'mid')


@fuse('aftershock_creeper')
def _(f):
    layers = [c for c in f.m.cubes if c.name == 'stratum']
    for i, c in enumerate(layers):
        c.name = f'stratum{i}'
    for i in range(len(layers)):
        f.move(f.split((f'stratum{i}',)), lambda t, i=i: ((1, -1, 1)[i] * (3 * late(t) + 1.2 * shiver(t, 48 + i)), (i - 1) * 1.6 * late(t), 0))
    f.grow(('fault',), (1.25, 1.15, 1.9), (0, 12, 0))
    f.move('hi_head', lambda t: (shiver(t, 52), 1.6 * late(t), 0))
    orbit(f, 'rock', 3, .5)
    f.flash('#ffb941', 10, ('head',), .5)


@fuse('crater_creeper')
def _(f):
    f.grow(('core', 'crater'), (1.2, 1.6, 1.2), (0, 25.6, 0))
    orbit(f, 'rock', 3, 1.6, (0, 33, 0))
    f.flash('#ffbd4c', 14, strength=.55)


# ================================================================ sky
@fuse('totality_creeper')
def _(f):
    # The corona closes to a point and then opens wide.
    f.set('halo', 'scale', lambda t: (ramp(((0, 1), (.55, .42), (.7, .42), (1, 1.75)))(t),) * 3)
    f.spin('halo', 2, 'z')
    f.grow(('disc',), 1.35, 'mid', start=.6)
    f.flash('#fff2c0', 15, strength=.7)


@fuse('diamond_ring_creeper')
def _(f):
    # One point of light takes all the strain.
    f.grow(('diamond', 'glint'), 2.5, 'mid', power=1.5)
    f.puff(.96, 1)
    f.flash('#ffffff', 15, strength=.65)


@fuse('hourglass_creeper')
def _(f):
    # The glass turns over, and the last sand runs out.
    glass = f.split(('plate', 'sand', 'post'), (0, 12, 0))
    f.turn(glass, lambda t: (180 * min(1, t / .3) ** 2 * (3 - 2 * min(1, t / .3)), 0, 2 * shiver(t, 60)))
    f.set(glass, 'scale', lambda t: (1 + .3 * late(t, 3), 1, 1 + .4 * late(t, 3)))
    f.move('hi_head', lambda t: (0, 4 * math.sin(math.pi * min(1, t / .32)), 0))
    f.grow(('crown',), (1.1, 1.5, 1.1), (0, 25, 0))
    f.flash('#ffd35c', 10, ('head',), .55)


# ================================================================ the deep
@fuse('shrieker_creeper')
def _(f):
    # The throat opens as a shrieker does.
    f.grow(('tooth',), (1.45, 1.8, 1.45), (0, 25, 0))
    f.grow(('throat', 'soul'), (1.35, 1.5, 1.35), 'core')
    f.beat(('sculk',), 1.16, 5, 'core')
    f.flash('#39e6dc', 13, strength=.5)


# ================================================================ everyday clothes
@fuse('flower_creeper')
def _(f):
    f.puff(1.12, 1.05)
    f.grow(('flower',), 1.5, (0, 25.6, 0))
    f.flash('#ffffff', 0, (*SOLID, 'foot'), .6)


def orbit(f, name, count, turns, home=None):
    """Loose rocks circle faster and close in."""
    for i in range(count):
        x, y, z = f.m.bones[f'{name}{i}']['pivot']
        r, a = math.hypot(x, z), math.atan2(z, x)
        def move(t, x=x, y=y, z=z, r=r, a=a):
            near = 1 - .35 * late(t)
            b = a + math.tau * turns * t ** 2
            up = (home[1] - y) * late(t, 1.4) if home else 1.4 * math.sin(t * 20 + a)
            return r * near * math.cos(b) - x, up, r * near * math.sin(b) - z
        f.move(f'{name}{i}', move)
