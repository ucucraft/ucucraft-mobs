"""Glider wings for UcucraftItems: worn like an elytra, one pair for each mob family that pays for it.

    python art/items.py <ucucraft-items>/src/main/resources/pack     (writes these along with the other items)
    python art/wings.py <ucucraft-items>/src/main/resources/pack     (writes only the wings, and lists them in files.txt)
    python art/wings.py --preview <out.png>                          (icons and wing cards, enlarged)

Each pair is one painted wing card, 10x20 like the vanilla elytra's wing. The card is cut into the
64x32 wings equipment texture, front and back, and the same card builds the 3D piece that renders the
32x32 inventory icon, the way the worn clothes are drawn. The palettes come from the mobs that drop the
materials (docs/DROPS.md): Cliff Harpy plumage on the hang glider, the hornet's glassy wings and amber
veins, the eclipse's dusk membrane, the imp's ember skin, the frost elemental's rime.

  hang_glider  canvas sail in bands on a wooden frame, harpy plumes along the trailing edge
  wasp_wings   veined gossamer, amber at the root
  dusk_wings   bat membrane over pale finger bones, torn at the edge
  ember_wings  imp skin with glowing seams, singed tips
  rime_wings   faceted ice that hangs in icicles
  tempest_wings  storm plumes fading into aurora at the tips, a lightning streak down the wing (the rarest; they flap)
"""
import json
import math
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from paint import Mat, gradient, rgb, shift, step  # noqa: E402

NS = 'ucucraft'
W, H = 10, 20        # one wing card, as the elytra model maps it

WOOD = Mat(gradient('#2a1a0e', '#4d3217', '#6c4a24', '#8a6533', '#a8823f'), 'plank')
CANVAS = Mat(gradient('#a8987a', '#c4b594', '#d9cdae', '#e9e0c6', '#f5efdd'), 'cloth')
RUST = Mat(gradient('#5e2614', '#7e341c', '#a04525', '#bd5a31', '#d27443'), 'cloth')
PLUME = Mat(gradient('#3f4a5c', '#566377', '#728095', '#94a1b3', '#bac4d1'), 'fur')      # Cliff Harpy
PLUME_TIP = Mat(gradient('#1f2632', '#2d3645', '#3f4a5c'), 'cloth')
GOSSAMER = Mat(gradient('#a9c4cc', '#c8dde2', '#e0eff2', '#f5fcfd'), 'smooth')          # the hornets' GLASSY
AMBER = Mat(gradient('#7a4a18', '#a56a24', '#cf9036', '#ecb654', '#fbd98a'), 'smooth')
VEIN = rgb('#3e2f2a')
DUSK = Mat(gradient('#1b1626', '#2a2238', '#3b304d', '#4f4264', '#66587d'), 'skin')     # eclipse membrane
DUSK_BONE = Mat(gradient('#8f8697', '#aaa2b1', '#c5bfca', '#dedae2'), 'bone')
EMBER = Mat(gradient('#3a1210', '#55181a', '#6a1a14', '#8f2a1c', '#b84028'), 'skin')    # the ember imp
EMBER_GLOW = Mat(gradient('#d0501a', '#f07a26', '#ffa640', '#ffd27a'), 'smooth')
CHAR = rgb('#33161a')
RIME = Mat(gradient('#3b6890', '#5a8db6', '#82b4d8', '#aed6ee', '#d8f0fb'), 'crystal')
RIME_EDGE = rgb('#2d5576')
STORM = Mat(gradient('#232a3a', '#323c52', '#46526b', '#5e6b86', '#7b88a3'), 'fur')
AURORA = Mat(gradient('#1c6b5a', '#26a382', '#4fd9a4', '#9af0c8', '#e0fff1'), 'smooth')   # the aurora shard
BOLT = rgb('#fff2a0')


def rng(id):
    return np.random.default_rng(zlib.crc32(id.encode()))


def grid():
    jj, ii = np.mgrid[0:H, 0:W]
    return ii / (W - 1), jj / (H - 1), ii, jj   # u across the wing, v from the shoulder down to the tip


def rim(art, keep, color):
    """Darken the pixels at the cut-out edge, so the outline reads like the other items'."""
    inner = np.roll(keep, 1, 0) & np.roll(keep, -1, 0) & np.roll(keep, 1, 1) & np.roll(keep, -1, 1)
    inner[0, :] = inner[-1, :] = False
    inner[:, 0] = inner[:, -1] = False
    edge = keep & ~inner
    art[edge, :3] = (art[edge, :3] * .5 + np.asarray(color) * .5).astype(np.uint8)


def line(ii, jj, a, b, width=.55):
    """Pixels within `width` of the segment a-b, (x, y) in pixels."""
    (x0, y0), (x1, y1) = a, b
    dx, dy = x1 - x0, y1 - y0
    t = np.clip(((ii - x0) * dx + (jj - y0) * dy) / (dx * dx + dy * dy), 0, 1)
    return np.hypot(ii - x0 - t * dx, jj - y0 - t * dy) <= width


def glider(r):
    u, v, ii, jj = grid()
    art = CANVAS.paint(r, H, W)
    bands = RUST.paint(r, H, W)
    stripe = (ii // 2) % 2 == 1
    art[stripe] = bands[stripe]
    # The sail narrows toward the tip; harpy plumes hang from it, each a little longer than the last.
    half = 5.2 - 1.6 * v ** 1.4
    sail = (np.abs(ii - 4.5) <= half) & (jj <= 13)
    plume, tip = PLUME.paint(r, H, W), PLUME_TIP.paint(r, H, W)
    length = 15 + np.array([0, 2, 1, 3, 2, 2, 3, 1, 2, 0])[ii]
    feather = (jj > 13) & (jj <= length) & (np.abs(ii - 4.5) <= 4.2)
    art[feather] = plume[feather]
    shaft = feather & (ii % 2 == 0)
    art[shaft] = step(art[shaft], PLUME.ramp, -1)
    ends = feather & (jj >= length - 1)
    art[ends] = tip[ends]
    keep = sail | feather
    # The frame: a spar across the shoulder, a batten across the middle, the leading edges.
    wood = WOOD.paint(r, H, W)
    spar = sail & ((jj <= 1) | (jj == 7) | (np.abs(ii - 4.5) > half - 1))
    art[spar] = wood[spar]
    under = sail & ~spar & ((jj == 2) | (jj == 8))
    art[under] = step(step(art[under], CANVAS.ramp, -1), RUST.ramp, -1)
    art[~keep] = 0
    rim(art, keep, rgb('#2a1a0e'))
    return art


def wasp(r):
    u, v, ii, jj = grid()
    art = GOSSAMER.paint(r, H, W)
    # A long forewing over a shorter hindwing, amber at the root.
    fore = ((ii - 4.8) / 4.9) ** 2 + ((jj - 6.5) / 7.2) ** 2 <= 1
    hind = ((ii - 4.2) / 3.9) ** 2 + ((jj - 14) / 5.6) ** 2 <= 1
    keep = fore | hind
    seam = hind & ~fore & np.roll(fore, 1, 0)
    art[hind & ~fore] = step(art[hind & ~fore], GOSSAMER.ramp, -1)
    root = AMBER.paint(r, H, W)
    art[(jj <= 1) & keep] = root[(jj <= 1) & keep]
    vein = line(ii, jj, (4.5, 0), (5, 12)) | line(ii, jj, (5, 3), (8.5, 9)) | line(ii, jj, (4.6, 5), (1.2, 10)) \
        | line(ii, jj, (4.4, 12), (3.4, 19)) | line(ii, jj, (5, 8), (7.4, 12.5))
    vein &= keep
    art[vein | seam, :3] = rgb('#8a5a2a')
    cells = keep & ~vein & ((ii * 3 + jj * 2) % 7 == 0)
    art[cells, :3] = rgb('#ffffff')
    art[~keep] = 0
    rim(art, keep, rgb('#6b4a2a'))
    return art


FINGERS = [(.2, 18.6), (3.3, 19.4), (6.3, 18.8), (9.2, 17.2)]   # tip of each finger bone, from the shoulder


def fan(ii, jj, sag):
    """A bat wing: membrane between finger bones fanned from the shoulder, scalloped between the tips."""
    keep = np.zeros(ii.shape, bool)
    xs = [f[0] for f in FINGERS]
    for (x0, y0), (x1, y1) in zip(FINGERS, FINGERS[1:]):
        t = np.clip((ii - x0) / (x1 - x0), 0, 1)
        edge = y0 + (y1 - y0) * t - sag * np.sin(t * math.pi)
        keep |= (ii >= math.floor(x0)) & (ii <= math.ceil(x1)) & (jj <= edge)
    bones = np.zeros(ii.shape, bool)
    for start, tip in zip((2.4, 4.0, 5.4, 6.9), FINGERS):
        bones |= line(ii, jj, (start, 0), tip, .36)
    bones |= jj == 0
    return keep | bones, bones


def dusk(r):
    u, v, ii, jj = grid()
    art = DUSK.paint(r, H, W)
    keep, bones = fan(ii, jj, 4.5)
    art[bones] = DUSK_BONE.paint(r, H, W)[bones]
    art[(jj <= 1) & (ii == 0) | (jj <= 1) & (ii == W - 1)] = (*rgb('#f0ecf2'), 255)    # claws
    keep[[13, 14, 10], [2, 2, 7]] = False                                               # tears
    art[~keep] = 0
    rim(art, keep, rgb('#120f1c'))
    return art


def ember(r):
    u, v, ii, jj = grid()
    art = EMBER.paint(r, H, W)
    keep, bones = fan(ii, jj, 3.2)
    glow = EMBER_GLOW.paint(r, H, W)
    art[bones] = glow[bones]
    char = keep & ~bones & ~np.roll(keep, -1, 0)
    char |= keep & ~bones & ~np.roll(keep, -2, 0) & (ii % 2 == 0)
    art[char, :3] = CHAR
    sparks = keep & ~bones & ~char & ((ii * 5 + jj * 3) % 11 == 0)
    art[sparks] = glow[sparks]
    art[~keep] = 0
    rim(art, keep, CHAR)
    return art


def rime(r):
    u, v, ii, jj = grid()
    art = RIME.paint(r, H, W)
    # Shards: the outline steps in facets, and icicles of uneven length hang along the bottom.
    half = 5.2 - np.where(jj < 3, 0, np.floor((jj - 3) / 4))
    length = 12 + np.array([3, 6, 2, 7, 4, 2, 6, 3, 5, 1])[ii]
    keep = (np.abs(ii - 4.5) <= half) & (jj <= 11) | (jj > 11) & (jj <= length)
    facets = keep & (((ii + jj) % 6 == 0) | ((ii - jj) % 6 == 3))
    art[facets] = step(art[facets], RIME.ramp, -2)
    shine = keep & ((ii + jj) % 6 == 1) & (jj < 11)
    art[shine, :3] = rgb('#f4fbff')
    tips = keep & (jj > 11) & ~np.roll(keep, -1, 0)
    art[tips, :3] = rgb('#e8f7ff')
    art[~keep] = 0
    rim(art, keep, RIME_EDGE)
    return art


def tempest(r):
    u, v, ii, jj = grid()
    art = STORM.paint(r, H, W)
    # Five long flight feathers, two columns each, staggered so their tips make a ragged fringe.
    feather = ii // 2
    length = np.array([13, 17, 19, 16, 18])[feather]
    keep = (jj <= length) & ~((jj == length) & (ii % 2 == 1))
    seam = keep & (ii % 2 == 1) & (jj > 3)
    art[seam] = step(art[seam], STORM.ramp, -2)
    sky = AURORA.paint(r, H, W)
    glow = keep & (jj >= length - 5)
    art[glow] = sky[glow]
    art[glow & seam] = step(art[glow & seam], AURORA.ramp, -2)
    art[keep & (jj >= length - 1)] = step(art[keep & (jj >= length - 1)], AURORA.ramp, 2)
    bolt = line(ii, jj, (6.5, 1), (3.5, 6), .5) | line(ii, jj, (3.5, 6), (6, 7), .5) | line(ii, jj, (6, 7), (3, 12), .5)
    art[bolt & keep, :3] = BOLT
    art[(jj == 0) & keep] = step(art[(jj == 0) & keep], STORM.ramp, -1)
    art[~keep] = 0
    rim(art, keep, rgb('#151a26'))
    return art


WINGS = {   # id -> painter, frame colour for the edges of the 3D wing
    'hang_glider': (glider, '#4d3217'),
    'wasp_wings': (wasp, '#7a4a18'),
    'dusk_wings': (dusk, '#2a2238'),
    'ember_wings': (ember, '#6a1a14'),
    'rime_wings': (rime, '#4f7fa6'),
    'tempest_wings': (tempest, '#323c52'),
}


def card(id):
    painter, _ = WINGS[id]
    return painter(rng(id))


def equipment(id):
    """The 64x32 wings texture: the elytra model's wing box (10x20x2 at 22,0), front, back and edges."""
    art = card(id)
    edge = np.zeros((4,), np.uint8)
    edge[:3], edge[3] = rgb(WINGS[id][1]), 255
    out = np.zeros((32, 64, 4), np.uint8)
    out[2:22, 24:34] = art                    # north
    out[2:22, 36:46] = art[:, ::-1]           # south
    for x0 in (22, 34):                       # the two long edges, 2 wide
        side = art[:, 0 if x0 == 34 else -1]
        out[2:22, x0:x0 + 2] = np.where(side[:, None, 3:] > 0, edge, 0)
    out[0:2, 24:34] = edge                    # shoulder
    out[0:2, 34:44] = np.where(art[-1, None, :, 3:] > 0, edge, 0)
    return out


def piece(id):
    """The pair spread like a glider in flight, for the inventory icon."""
    import items
    m = items.rig(id)
    art = card(id)
    for k, side in ((1, 'r'), (-1, 'l')):
        name = 'wing_' + side
        m.bone(name, (k * 1.5, 20, 4), 'body', (-15, k * 10, k * 24))
        flat = art if k > 0 else art[:, ::-1]
        m.plane(name, (k * 1.5 - W / 2, 20 - H, 4), (W, H), flat, name='wing')
    if id == 'hang_glider':
        from parts import block
        block(m, 'body', (0, 8, 3), (1, 13, 1), WOOD, name='keel', edge=0)
        block(m, 'body', (0, 8, 3), (7, 1, 1), WOOD, name='bar', edge=0)
    return m


def png(array):
    import io
    buf = io.BytesIO()
    Image.fromarray(np.asarray(array, np.uint8), 'RGBA').save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def export(write):
    """Writes every pair through items.export's write(rel, data)."""
    import items
    for id in WINGS:
        write(f'textures/item/{id}.png', png(items.icon(piece(id))))
        write(f'models/item/{id}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}})
        write(f'textures/entity/equipment/wings/{id}.png', png(equipment(id)))
        write(f'equipment/{id}.json', {'layers': {'wings': [{'texture': f'{NS}:{id}'}]}})
        write(f'items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}})


def main():
    if sys.argv[1] == '--preview':
        import items
        tiles = []
        for id in WINGS:
            icon = Image.fromarray(items.icon(piece(id))).resize((256, 256), Image.Resampling.NEAREST)
            eq = Image.fromarray(card(id)).resize((W * 12, H * 12), Image.Resampling.NEAREST)
            tile = Image.new('RGBA', (256 + W * 12 + 16, 256), (58, 60, 70, 255))
            tile.alpha_composite(icon, (0, 0))
            tile.alpha_composite(eq, (256 + 8, 8))
            tiles.append(tile)
        sheet = Image.new('RGBA', (tiles[0].width, 256 * len(tiles)), (58, 60, 70, 255))
        for i, t in enumerate(tiles):
            sheet.alpha_composite(t, (0, 256 * i))
        sheet.save(sys.argv[2])
        return
    root = Path(sys.argv[1])
    base = root / 'assets' / NS
    listed = (root / 'files.txt').read_text().split('\n') if (root / 'files.txt').exists() else []
    listed = [l for l in listed if l.strip()]

    def write(rel, data):
        path = base / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data if isinstance(data, bytes) else json.dumps(data, indent=1).encode())
        if f'assets/{NS}/{rel}' not in listed:
            listed.append(f'assets/{NS}/{rel}')

    export(write)
    (root / 'files.txt').write_text('\n'.join(listed) + '\n')
    print(len(WINGS), 'wings written to', root)


if __name__ == '__main__':
    main()
