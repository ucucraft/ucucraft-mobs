"""Items drawn with the mob kit, exported as vanilla item models for UcucraftItems.

    python art/items.py <items repo>/src/main/resources/pack [--sheet preview.png]

Inventory sprites are drawn in inventory.py. The 3D rigs also serve the wiki.
  head   worn on the head and drawn with the same parts the mobs wear (the Christmas hat, straw hat, fur hood).
         Rendered through the item model, like a carved pumpkin.
  held   small props in the hand: thermometer, storm glass, weather vane and the rest.
  worn   clothes: a flat icon and a humanoid equipment layer cut from the painted nets.
Everything lands under assets/ucucraft/ with a files.txt listing, which the plugin copies into its pack.
"""
import io
import json
import math
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from mobs_l import *  # noqa: F401,F403  (the season materials and christmas_hat)
from mobs_l import christmas_hat, YULE, AUTUMN
from render import Scene, euler
import inventory

NS = 'ucucraft'
ITEMS = {}


def item(id, kind, **opts):
    def register(fn):
        ITEMS[id] = (fn, kind, opts)
        return fn
    return register


def rig(id):
    m = Rig('item_' + id, np.random.default_rng(zlib.crc32(id.encode())))
    skeleton_bones(m)
    m.kind = 'zombie'
    return m


# ------------------------------------------------------------------ head
FUR = M(gradient('#4a3322', '#634630', '#7d5b3e', '#97744f', '#b39066'), 'fur')
FLEECE = M(gradient('#bfb5a3', '#d3cbb9', '#e3ddd0', '#efebe2', '#faf8f3'), 'fur')
HATBAND = M('#c45a22', 'cloth')
ROYAL = M(gradient('#8a5a12', '#bd8420', '#e3b032', '#f7d357', '#fff0a0'), 'metal')
RUBY = M(['#b3122c', '#e8344e'], 'smooth')


@item('christmas_hat', 'head', sink=7)
def _(m):
    christmas_hat(m, -14)


@item('straw_hat', 'head', sink=6)
def _(m):
    brim(m, STRAW, HATBAND, 14, (8, 3, 8), 7.4, frayed=False)


@item('crown', 'head')
def _(m):
    x, y, z = head_at(m)
    crown(m, ROYAL, points=8, y=6, height=3, inflate=.7, size=8)
    block(m, m.head, (x, y + 6.1, z), (9.9, 1.2, 9.9), ROYAL, name='crown_rim')
    for dx, dz, w, d in ((0, -4.8, 1.8, .8), (0, 4.8, 1.8, .8), (-4.8, 0, .8, 1.8), (4.8, 0, .8, 1.8)):
        block(m, m.head, (x + dx, y + 7.7, z + dz), (w, 1.8, d), RUBY, name='crown_gem', edge=0)


@item('fur_hood', 'head')
def _(m):
    hood(m, FUR, length=8, jag=1.1, inflate=.6, opening=(1, 7, 2))
    x, y, z = head_at(m)
    for dx in (-3.6, 3.6):
        block(m, m.head, (x + dx, y + 1, z - 4.4), (1.4, 6, 1.2), FLEECE, name='ruff')
    block(m, m.head, (x, y + 7, z - 4.4), (8.6, 1.4, 1.2), FLEECE, name='ruff')


# ------------------------------------------------------------------ worn
FURCOAT = M(gradient('#3e2a1b', '#563b26', '#6f4e33', '#8a6644', '#a88259'), 'fur', .9)
LINENWHITE = M(gradient('#b9ad92', '#cdc3aa', '#ddd5c0', '#ebe5d6', '#f6f2e8'), 'cloth')
BOOTLEATHER = M(gradient('#2e2018', '#3e2b1f', '#523a29', '#684b35', '#7f5d42'), 'cloth', .8)
SKATEWHITE = M(gradient('#a7a39a', '#c3bfb5', '#dad7cf', '#ebe9e3', '#f7f6f2'), 'cloth')


def arms(m, mat, length, jag, inflate, name):
    for side, x in (('r', 4), ('l', -8)):
        shell(m, 'arm_' + side, (x, 12, -2), (4, 12, 4), mat, length, jag, inflate, name=name + '_' + side)


@item('fur_coat', 'worn', slot='chest')
def _(m):
    coat(m, FURCOAT, length=12, jag=1.2, inflate=.5, trim='#efe7d8')
    arms(m, FURCOAT, 11, 1.1, .5, 'sleeve')


@item('linen_shirt', 'worn', slot='chest')
def _(m):
    coat(m, LINENWHITE, length=10, jag=1.4, inflate=.3, opening=False)
    arms(m, LINENWHITE, 5, 1.3, .3, 'sleeve')


@item('snowshoes', 'worn', slot='feet')
def _(m):
    boots(m, BOOTLEATHER, 4, .35)
    for x in (2, -2):
        frame = box(m.rng, WICKER, 6, 1, 11)
        frame.top[2:-2, 1:-1] = ROPE.paint(m.rng, 7, 4)
        m.cube('leg_r' if x > 0 else 'leg_l', (x - 3, -.6, -6.5), (6, 1, 11), frame, name='snowshoe')


@item('hobnail_boots', 'worn', slot='feet')
def _(m):
    boots(m, BOOTLEATHER, 6, .35)
    for x in (2, -2):
        b = box(m.rng, DARKIRON, 4, 1, 5)
        b.bottom[::2, ::2] = (200, 204, 210, 255)
        m.cube('leg_r' if x > 0 else 'leg_l', (x - 2, -.8, -2.5), (4, 1, 5), b, name='sole')


@item('ice_skates', 'worn', slot='feet')
def _(m):
    boots(m, SKATEWHITE, 6, .35)
    for x in (2, -2):
        block(m, 'leg_r' if x > 0 else 'leg_l', (x, -2.2, 0), (.6, 1.6, 7), IRON, name='blade', edge=0)
        block(m, 'leg_r' if x > 0 else 'leg_l', (x, -1, 0), (2, 1, 5), DARKIRON, name='blade_mount', edge=0)


# ------------------------------------------------------------------ held
GLASS = M(gradient('#8fb6c4', '#a9cdd8', '#c4e1e8', '#dcf0f3', '#f2fbfc'), 'ice')
MERCURY = M(['#c4241c', '#e8453a'], 'smooth')
PAGE = M(gradient('#b7a77f', '#cdbf98', '#ded3b3', '#ece4cb', '#f7f2e2'), 'plank')
COVER = M(gradient('#203c33', '#2a4c40', '#355c4e', '#426e5d', '#527f6c'), 'cloth', .8)
CANOPY = M(gradient('#16304e', '#1f4066', '#2a527e', '#386697', '#4a7cb0'), 'cloth')
EMBER = M(gradient('#a3300f', '#d0501a', '#f07a26', '#ffa640', '#ffd27a'), 'smooth', 1.3)
AURORA = M(gradient('#1c6b5a', '#26a382', '#4fd9a4', '#9af0c8', '#e0fff1'), 'ice')
UMBRA = M(gradient('#120f1c', '#1e1a2e', '#2b2540', '#3a3256', '#4a416c'), 'ice')
FULGURITE = M(gradient('#6b5a3f', '#8a7552', '#a69170', '#c4b18e', '#e2d6b8'), 'stone')
METEOR = M(gradient('#2a2622', '#3b3530', '#4f4741', '#675d55', '#857a6f'), 'metal')
PUMICE = M(gradient('#8f8a80', '#a6a197', '#bcb8ae', '#d0cdc4', '#e4e2db'), 'stone')
OBSIDIAN = M(gradient('#120a1c', '#1e1030', '#2e1a48', '#432a66', '#5c3d8a'), 'ice')


def root(m):
    m.bone('item', (0, 0, 0))
    return 'item'


@item('thermometer', 'held')
def _(m):
    b = root(m)
    block(m, b, (0, 0, .6), (3, 15, 1), OAK, name='board')
    block(m, b, (0, 1.4, -.2), (1, 12, .8), GLASS, name='tube', edge=0)
    block(m, b, (0, 1.8, -.4), (.5, 7, .4), MERCURY, name='mercury', edge=0, glow=4)
    block(m, b, (0, .6, -.3), (1.8, 1.8, 1.2), MERCURY, name='bulb', edge=0, glow=4)
    for i in range(5):
        block(m, b, (1, 3 + i * 2, -.1), (.8, .3, .2), BRASS, name='tick', edge=0)


@item('storm_glass', 'held')
def _(m):
    b = root(m)
    block(m, b, (0, 0, 0), (6, 1.5, 6), DARKOAK, name='base')
    glass = box(m.rng, GLASS, 4, 9, 4, edge=0)
    for v in (glass.front, glass.back, glass.left, glass.right):
        v[1:-1, 1:-1, 3] = 110
    m.cube(b, (-2, 1.5, -2), (4, 9, 4), glass, name='glass')
    crystals(m, b, (0, 1.6, 0), M(['#e8f4f8', '#ffffff'], 'ice'), count=4, size=5, spread=.9, thick=1)
    block(m, b, (0, 10.5, 0), (3, 1.5, 3), DARKOAK, name='cap')
    block(m, b, (0, 12, 0), (1, 1, 1), BRASS, name='knob', edge=0)


@item('weather_vane', 'held')
def _(m):
    b = root(m)
    block(m, b, (0, 0, 0), (1, 15, 1), DARKIRON, name='rod', edge=0)
    block(m, b, (0, 8, 0), (7, .6, .6), DARKIRON, name='arms', edge=0)
    block(m, b, (0, 8, 0), (.6, .6, 7), DARKIRON, name='arms', edge=0)
    block(m, b, (0, 12.6, -1), (.6, .6, 10), COPPER, name='arrow', edge=0)
    block(m, b, (0, 12.1, -6.6), (.6, 1.6, 1.6), COPPER, name='head', rot=(45, 0, 0), origin=(0, 12.9, -6.6), edge=0)
    block(m, b, (0, 11.4, 3.6), (.4, 3, 3), COPPER, name='tail')
    block(m, b, (0, 15, 0), (1.6, 1.6, 1.6), BRASS, name='ball', edge=0)


@item('waterskin', 'held')
def _(m):
    b = root(m)
    block(m, b, (0, 0, 0), (6, 7, 3.4), LEATHER, name='skin')
    block(m, b, (0, 7, 0), (4.4, 1.6, 2.8), LEATHER, name='shoulder')
    block(m, b, (0, 8.6, 0), (1.6, 2, 1.6), DARKLEATHER, name='neck')
    block(m, b, (0, 10.6, 0), (1.2, 1, 1.2), OAK, name='cork', edge=0)
    block(m, b, (0, 4, 0), (6.4, .8, 3.8), ROPE, name='cord', edge=0)


@item('hand_warmer', 'held')
def _(m):
    b = root(m)
    case = box(m.rng, BRASS, 5, 6, 3)
    for v in (case.front, case.back):
        v[2:5:2, 1:4] = (40, 26, 16, 255)
    m.cube(b, (-2.5, 0, -1.5), (5, 6, 3), case, name='case')
    block(m, b, (0, 1, 0), (4, 4, 2.4), EMBER, name='ember', glow=9, edge=0)
    block(m, b, (0, 6, 0), (3, .8, 2), BRASS, name='lid')
    block(m, b, (0, 6.8, 0), (1, 1, .6), BRASS, name='loop', edge=0)


def umbrella_shaft(m):
    b = root(m)
    block(m, b, (0, 0, 0), (1, 15, 1), DARKOAK, name='shaft', edge=0)
    block(m, b, (1, -.4, 0), (2.6, 1, 1), DARKOAK, name='hook', edge=0)
    return b


def umbrella_closed(m):
    """Furled: the canopy wrapped round the shaft in narrowing rings, carried like a cane while not in use."""
    b = umbrella_shaft(m)
    for i, (y, w) in enumerate(((5, 2.6), (7.5, 2.4), (10, 2), (12.5, 1.5))):
        block(m, b, (0, y, 0), (w, 2.6, w), CANOPY, name=f'furl{i}', edge=0)
    block(m, b, (0, 6.6, 0), (2.8, .5, 2.8), M('#2b3443', 'cloth'), name='strap', edge=0)
    block(m, b, (0, 15, 0), (.6, 1.4, .6), BRASS, name='tip', edge=0)


# Open (right-click held, trident arm pose): the fist grips the shaft beside the head, the canopy leans in over it.
# Never use the spyglass pose here: the client draws its item on the head at half size, away from the hand.
UMBRELLA_OPEN = {
    'thirdperson_righthand': dict(rotation=[-90.0, 0, 15.0], translation=[-1.57, -2.0, -5.37], scale=[1.35] * 3),
    'thirdperson_lefthand': dict(rotation=[-90.0, 0, 15.0], translation=[-1.57, -2.0, -5.37], scale=[1.35] * 3),
    'firstperson_righthand': dict(rotation=[61.8, 11.4, 3.7], translation=[9.88, 12.58, -12.67], scale=[.9] * 3),
    'firstperson_lefthand': dict(rotation=[61.8, 11.4, 3.7], translation=[9.88, 12.58, -12.67], scale=[.9] * 3),
}


# Closed: carried like a cane, hook in the hand and the tip down.
UMBRELLA_CLOSED = {
    'thirdperson_righthand': dict(rotation=[-90, 180, 0], translation=[0, 1, 1], scale=[.85] * 3),
    'thirdperson_lefthand': dict(rotation=[-90, 180, 0], translation=[0, 1, 1], scale=[.85] * 3),
}


@item('umbrella', 'held', closed=umbrella_closed, display=UMBRELLA_OPEN, closed_display=UMBRELLA_CLOSED)
def _(m):
    b = umbrella_shaft(m)
    # Three octagonal steps, each made of two crossed slabs; the hem hangs lower than the ribs.
    for i, (y, w, cut, h) in enumerate(((11, 20, 12, 1.6), (12.6, 15, 9, 1.4), (14, 9, 5, 1))):
        for k, (dx, dz) in enumerate(((w, cut), (cut, w))):
            block(m, b, (0, y - .04 * k, 0), (dx, h, dz), CANOPY, name=f'canopy{i}{k}', edge=0)
    block(m, b, (0, 15, 0), (.6, 1.4, .6), BRASS, name='tip', edge=0)


@item('almanac', 'held')
def _(m):
    b = root(m)
    book = box(m.rng, COVER, 7, 2.4, 9)
    book.right[:, 1:-1] = PAGE.paint(m.rng, book.right.shape[0], book.right.shape[1] - 2)
    book.front[:, 1:-1] = PAGE.paint(m.rng, book.front.shape[0], book.front.shape[1] - 2)
    book.back[:, 1:-1] = PAGE.paint(m.rng, book.back.shape[0], book.back.shape[1] - 2)
    stamp(book.top, """
.......
...s...
..sss..
.sssss.
..sss..
...s...
.......
..m.m..
...m...""", dict(s='#e6b53c', m='#cfd8e6'))
    m.cube(b, (-3.5, 0, -4.5), (7, 2.4, 9), book, name='book')
    block(m, b, (-3.5, .2, 0), (.6, 2, 9.4), DARKLEATHER, name='spine', edge=0)


@item('frost_cloth', 'held')
def _(m):
    b = root(m)
    for i, (w, d) in enumerate(((10, 7), (9.4, 6.6), (8.8, 6.2))):
        cloth = box(m.rng, WOOL, w, 1.2, d)
        cloth.side[:, ::5, :3] = (122, 165, 205)
        block(m, b, (i * .3, i * 1.2, -i * .2), (w, 1.2, d), WOOL, art=cloth, name='fold')


@item('aurora_shard', 'gem')
def _(m):
    crystals(m, root(m), (0, 0, 0), AURORA, count=4, size=8, spread=2, glow=11, thick=2)


@item('eclipse_shard', 'gem')
def _(m):
    b = root(m)
    crystals(m, b, (0, 0, 0), UMBRA, count=3, size=8, spread=2, glow=0, thick=2)
    block(m, b, (0, 8, 0), (1, 1, 1), M(['#ffd76a', '#fff3c4'], 'smooth'), name='corona', glow=13, edge=0)


@item('fulgurite', 'gem')
def _(m):
    b = root(m)
    block(m, b, (0, 0, 0), (2, 10, 2), FULGURITE, name='tube')
    block(m, b, (1.4, 4, 0), (1.2, 5, 1.2), FULGURITE, rot=(0, 0, -30), origin=(1, 4, 0), name='branch')
    block(m, b, (-1.4, 6.4, .4), (1, 4, 1), FULGURITE, rot=(20, 0, 30), origin=(-1, 6.4, .4), name='branch')
    block(m, b, (0, 10, 0), (1.2, 2, 1.2), FULGURITE, rot=(0, 0, 15), origin=(0, 10, 0), name='branch')


@item('meteoric_iron', 'gem')
def _(m):
    b = root(m)
    block(m, b, (0, 0, 0), (6, 5, 5), METEOR, name='lump')
    block(m, b, (1, 4, .4), (4, 2.4, 3.6), METEOR, name='lump', rot=(0, 20, 10), origin=(1, 4, .4))
    block(m, b, (-2.4, 1, -1), (2.6, 3, 3), METEOR, name='lump', rot=(15, 0, 0), origin=(-2.4, 1, -1))
    block(m, b, (.6, 5.6, -.4), (1, .6, 1), M(['#ff8a3a', '#ffcf6a'], 'smooth'), name='glint', glow=8, edge=0)


@item('pumice', 'gem')
def _(m):
    b = root(m)
    lump = box(m.rng, PUMICE, 7, 5, 6)
    for v in (lump.side, lump.top):
        h, w = v.shape[:2]
        for _ in range(h * w // 6):
            v[int(m.rng.integers(h)), int(m.rng.integers(w)), :3] = (110, 104, 96)
    m.cube(b, (-3.5, 0, -3), (7, 5, 6), lump, name='lump')
    block(m, b, (.6, 5, 0), (4, 1.6, 3.4), PUMICE, name='lump')


@item('obsidian_glass', 'gem')
def _(m):
    b = root(m)
    crystals(m, b, (0, 0, 0), OBSIDIAN, count=3, size=7, spread=1.6, thick=2, lean=(0, 0, 12))
    block(m, b, (2.2, 0, 1), (3, 1.2, 2), OBSIDIAN, rot=(0, 30, 0), origin=(2.2, 0, 1), name='flake')


# ------------------------------------------------------------------ export
def frames(m):
    """World matrix and translation of every bone (rest pose)."""
    out = {}

    def of(name):
        if name in out:
            return out[name]
        info = m.bones[name]
        M0, T0 = of(info['parent']) if info['parent'] else (np.eye(3), np.zeros(3))
        R = euler(info['rot'])
        p = np.array(info['pivot'], float)
        M1 = M0 @ R
        out[name] = (M1, T0 + M0 @ p - M1 @ p)
        return out[name]
    for name in m.bones:
        of(name)
    return out


def zyx(R):
    """Angles (x, y, z) in degrees with R = Rz @ Ry @ Rx, the order vanilla and Blockbench both use."""
    sy = -R[2, 0]
    y = math.asin(max(-1., min(1., sy)))
    if abs(sy) < .9999:
        x = math.atan2(R[2, 1], R[2, 2])
        z = math.atan2(R[1, 0], R[0, 0])
    else:
        x, z = math.atan2(-R[1, 2], R[1, 1]), 0.
    return [round(math.degrees(v), 3) for v in (x, y, z)]


def elements(m, place):
    """Cubes as vanilla elements. place(p) maps a mob-space point to model space (a scale and an offset)."""
    sheet, spots = m.atlas()
    size = len(sheet)
    f = frames(m)
    out, low, high = [], np.full(3, 1e9), np.full(3, -1e9)
    for i, cube in enumerate(m.cubes):
        faces = {}
        for face in ('north', 'east', 'south', 'west', 'up', 'down'):
            if (i, face) not in spots:
                continue
            x, y, w, h = spots[i, face]
            uv = {'up': [x + w, y + h, x, y], 'down': [x + w, y, x, y + h]}.get(face, [x, y, x + w, y + h])
            faces[face] = dict(uv=[round(v * 16 / size, 4) for v in uv], texture='#0')
        if not faces:
            continue
        Mb, Tb = f[cube.bone]
        Rc = euler(cube.rot)
        R = Mb @ Rc
        lo = np.array(cube.at, float) - cube.inflate
        hi = np.array(cube.at, float) + cube.size + cube.inflate
        c = (lo + hi) / 2
        oc = np.array(cube.origin, float)
        # The bone and cube rotations combine into one rotation about the cube's own centre after a shift.
        world_c = Mb @ (Rc @ (c - oc) + oc) + Tb
        shift = place(world_c) - place(c)
        lo2, hi2, origin = place(lo) + shift, place(hi) + shift, place(world_c)
        e = {'from': [round(v, 4) for v in lo2], 'to': [round(v, 4) for v in hi2], 'faces': faces}
        angles = zyx(R)
        if any(abs(a) > 1e-3 for a in angles):
            e['rotation'] = dict(origin=[round(v, 4) for v in origin], x=angles[0], y=angles[1], z=angles[2])
        if cube.glow:
            e['light_emission'] = int(min(15, cube.glow))
        out.append(e)
        for corner in np.array(np.meshgrid(*zip(lo2, hi2))).T.reshape(-1, 3):
            p = R @ (corner - origin) + origin
            low, high = np.minimum(low, p), np.maximum(high, p)
    return out, sheet, low, high


def rotation_xyz(r):
    """JOML rotationXYZ, used by item display transforms."""
    x, y, z = (math.radians(v) for v in r)
    rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return rx @ ry @ rz


def fit(low, high, rotation, room, limit=4.):
    """A display transform that centres the model and fits it into `room` pixels on screen."""
    R = rotation_xyz(rotation)
    corners = np.array(np.meshgrid(*zip(low - 8, high - 8))).T.reshape(-1, 3) @ R.T
    span = (corners.max(0) - corners.min(0))[:2].max()
    s = min(limit, room / max(span, 1e-3))
    middle = (corners.max(0) + corners.min(0)) / 2 * s
    return dict(rotation=list(rotation), translation=[round(-middle[0], 3), round(-middle[1], 3), 0], scale=[round(s, 4)] * 3)


def head_place(p):
    """1 px of a mob head is 1.6 units of an item worn on the head; the head's centre is the model's centre."""
    return 8 + 1.6 * (np.asarray(p, float) - (0, 28, 0))


def prop_place(p):
    return np.asarray(p, float) + (8, 0, 8)


TP_HELD = [90, 180, 0]    # upright in the hand, front towards the holder
FP_YAW = 160


def held_display(low, high):
    s = .85
    return {
        'gui': fit(low, high, (25, -35, 0), 14),
        'ground': dict(translation=[0, 2, 0], scale=[.5] * 3),
        'fixed': fit(low, high, (0, 180, 0), 14),
        # Turned to face the one holding them: the front of a drawn item is its -z side.
        'thirdperson_righthand': dict(rotation=TP_HELD, translation=[0, 1, 1], scale=[s] * 3),
        'thirdperson_lefthand': dict(rotation=TP_HELD, translation=[0, 1, 1], scale=[s] * 3),
        'firstperson_righthand': dict(rotation=[0, FP_YAW, -8], translation=[1, 3, 0], scale=[s * .8] * 3),
        'firstperson_lefthand': dict(rotation=[0, -FP_YAW, 8], translation=[1, 3, 0], scale=[s * .8] * 3),
        'head': dict(translation=[0, 14, 0], scale=[.8] * 3),
    }


HAT_SCALE = 1.15


def head_display(low, high, sink=0.):
    """sink: how far the hat is pulled down over a player's head, in model units (1.6 per head pixel)."""
    return {
        'gui': fit(low, high, (25, 150, 0), 15),
        'ground': dict(translation=[0, 0, 0], scale=[.35] * 3),
        'fixed': fit(low, high, (0, 180, 0), 15),
        'thirdperson_righthand': dict(rotation=[0, 0, 0], translation=[0, 0, 0], scale=[.4] * 3),
        'thirdperson_lefthand': dict(rotation=[0, 0, 0], translation=[0, 0, 0], scale=[.4] * 3),
        'firstperson_righthand': dict(rotation=[0, -30, 0], translation=[0, 0, 0], scale=[.35] * 3),
        'firstperson_lefthand': dict(rotation=[0, 30, 0], translation=[0, 0, 0], scale=[.35] * 3),
        # Scaled about the head's centre to clear the skin's outer layer, which is the head grown
        # half a pixel on every side (9/8), with a little to spare so the hair never shows through.
        'head': dict(translation=[0, -sink, 0], scale=[HAT_SCALE] * 3),
    }


def png(array):
    buf = io.BytesIO()
    Image.fromarray(np.asarray(array, np.uint8), 'RGBA').save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def icon(m, size=32, yaw=35, pitch=18):
    """Render the piece itself as a small inventory picture on a transparent ground."""
    scene = Scene(m.bbmodel())
    low, high = scene.bounds()
    mid = (low + high) / 2
    big = 160
    span = max(high - low)
    image = scene.draw((big, big), yaw, pitch, big * .8 / span, mid, back=(255, 0, 255))
    a = np.array(image.convert('RGBA'))
    key = (a[..., 0] == 255) & (a[..., 1] == 0) & (a[..., 2] == 255)
    a[key, 3] = 0
    out = Image.fromarray(a).resize((size, size), Image.Resampling.BOX)
    o = np.array(out)
    o[..., 3] = np.where(o[..., 3] > 90, 255, 0)
    return o


LAYOUT = {  # humanoid equipment layer: cube origin in the 64x32 texture for each bone, and the box size
    'hi_head': ((0, 0), (8, 8, 8)), 'body': ((16, 16), (8, 12, 4)), 'arm_r': ((40, 16), (4, 12, 4)), 'leg_r': ((0, 16), (4, 12, 4)),
}


def layer(m):
    """Cut the painted nets of a worn piece into the 64x32 humanoid equipment texture."""
    out = np.zeros((32, 64, 4), np.uint8)
    for cube in m.cubes:
        spot = LAYOUT.get(cube.bone)
        if spot is None or cube.name in ('snowshoe', 'sole', 'blade', 'blade_mount'):
            continue
        (ox, oy), (w, h, d) = spot
        b = cube.box
        if (b.w, b.d) != (w, d):
            continue
        top = h - b.h if cube.bone.startswith('leg') else 0   # boots sit at the bottom of the leg
        side = b.side
        region = out[oy + d + top:oy + d + top + b.h, ox:ox + 2 * (w + d)]
        region[side[..., 3] > 0] = side[side[..., 3] > 0]
        if top == 0:
            for view, x0 in ((b.top[::-1, ::-1], ox + d), (b.bottom[::-1, ::-1], ox + d + w)):
                region = out[oy:oy + d, x0:x0 + w]
                region[view[..., 3] > 0] = view[view[..., 3] > 0]
    return out


def export(root):
    base = Path(root) / 'assets' / NS
    files, previews = [], []

    def write(rel, data):
        path = base / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data if isinstance(data, bytes) else json.dumps(data, indent=1).encode())
        files.append(f'assets/{NS}/{rel}')

    def sprite(path, pixels):
        write(f'textures/item/{path}.png', png(pixels))
        write(f'models/item/{path}.json', {'parent': 'minecraft:item/generated',
                                          'textures': {'layer0': f'{NS}:item/{path}'}})
        return {'type': 'minecraft:model', 'model': f'{NS}:item/{path}'}

    for id, (fn, kind, opts) in ITEMS.items():
        model = {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}
        if kind == 'gem':
            write(f'items/{id}.json', {'model': sprite(id, inventory.ICONS[id])})
            continue
        m = rig(id)
        fn(m)
        if kind == 'worn':
            sprite(id, inventory.ICONS[id])
            write(f'textures/entity/equipment/humanoid/{id}.png', png(layer(m)))
            write(f'equipment/{id}.json', {'layers': {'humanoid': [{'texture': f'{NS}:{id}'}]}})
        else:
            place = head_place if kind == 'head' else prop_place
            els, sheet, low, high = elements(m, place)
            if (low < -16).any() or (high > 32).any():
                raise ValueError(f'{id}: outside the -16..32 model box: {low} {high}')
            display = head_display(low, high, opts.get('sink', 0.)) if kind == 'head' else {} if kind == 'crop' \
                else held_display(low, high)
            display.update(opts.get('display', {}))
            write(f'textures/item/{id}.png', png(sheet))
            write(f'models/item/{id}.json', {'textures': {'0': f'{NS}:item/{id}', 'particle': f'{NS}:item/{id}'},
                                             'elements': els, 'gui_light': 'side' if kind == 'head' else 'front', 'display': display})
        if 'closed' in opts:
            # Closed while carried, open while in use and in menus, on the ground and in frames.
            closed = rig(id + '_closed')
            opts['closed'](closed)
            els, sheet, low, high = elements(closed, prop_place)
            display = held_display(low, high)
            display.update(opts.get('closed_display', {}))
            write(f'textures/item/{id}_closed.png', png(sheet))
            write(f'models/item/{id}_closed.json', {'textures': {'0': f'{NS}:item/{id}_closed', 'particle': f'{NS}:item/{id}_closed'},
                                                    'elements': els, 'gui_light': 'front', 'display': display})
            # An open umbrella while in use, on the ground or in a frame.
            model = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_true': model,
                     'on_false': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                                  'cases': [{'when': ['ground', 'fixed'], 'model': model}],
                                  'fallback': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}_closed'}}}
        if kind in ('head', 'held'):
            gui = sprite(f'gui/{id}', inventory.ICONS[id])
            model = {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                     'cases': [{'when': 'gui', 'model': gui}], 'fallback': model}
        write(f'items/{id}.json', {'model': model})
        previews.append((id, m))
    import sprites
    sprites.export(write)   # the original items as flat pixel sprites: rose gold, hammer, lockpick, shimmer, ores
    import fish
    for path, pixels in inventory.FISHING.items():
        write(f'textures/item/{path}.png', png(pixels))
    fish.export(write)      # the fishing plugin's fish, one 16x16 sprite per species
    import wings
    wings.export(write)     # glider wings worn like an elytra, one pair per mob family
    import artifacts
    artifacts.export(write)  # mob weapon artifacts as tool sprites, docs/RELICS.md
    # The animated Shimmer surface is maintained directly in the pack.
    for path in ('textures/block/shimmer_surface.png', 'textures/block/shimmer_surface.png.mcmeta',
                 'models/block/shimmer_surface.json', 'items/shimmer_surface.json'):
        if (base / path).is_file():
            files.append(f'assets/{NS}/{path}')
    (Path(root) / 'files.txt').write_text('\n'.join(files) + '\n')
    return previews


def sheet(previews, path):
    from render import contact
    path = Path(path)
    inventory.preview(path)
    contact([(id, m.bbmodel()) for id, m in previews], path.with_name(path.stem + '-3d.png'),
            columns=6, cell=(180, 200), views=((30, 15),))


def main():
    import farm  # noqa: F401  (registers the crops, seeds, produce and dishes)
    import materials  # noqa: F401  (registers the mob drop materials, docs/DROPS.md)
    import relics  # noqa: F401  (registers the country relics, docs/RELICS.md)
    out = sys.argv[1]
    previews = export(out)
    if '--sheet' in sys.argv:
        sheet(previews, sys.argv[sys.argv.index('--sheet') + 1])
    print(len(ITEMS), 'registered items plus fishing and original sprites written to', out)


if __name__ == '__main__':
    import items
    items.main()
