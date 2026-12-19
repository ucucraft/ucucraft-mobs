"""Mob weapons as UcucraftItems item models (docs/RELICS.md, artifacts).

The weapon each listed mob carries in its model, and one bow per pool with archers, cut from the drawn mob,
turned to the diagonal a vanilla tool sprite has and rendered as a 32 x 32 pixel sprite. The sprite sits on
the vanilla handheld, bow or shield model, so it is held and drawn back exactly like the vanilla item that
Mobs puts underneath. Called from items.export, which writes files.txt.

    python art/artifacts.py <out.png>     contact sheet of every sprite, for review
"""
import importlib
import re
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.append(str(HERE.parent / 'tools'))

NS = 'ucucraft'
DROPS = HERE.parent / 'src' / 'main' / 'resources' / 'drops.yml'
# Cube names that belong to a weapon in a mob's hand. Anything else on the arm (sleeves, gloves) stays behind.
WEAPON = re.compile(r'^(blade|hilt|guard|axe|head|haft|maul|hammer|flail|club|chain|pickaxe|pick|shaft|rake|staff|crook|cane|'
                    r'linstock|match|fork|harpoon|barb|hook|shield|boss|rim|orb|charm|spike|bow|grip|string)')


def drops():
    """artifacts.mobs (slug -> base) and artifacts.bows (pool -> archers) from drops.yml, without a yaml library."""
    mobs, bows, section = {}, {}, None
    for line in DROPS.read_text().splitlines():
        if re.match(r'^  mobs:', line): section = 'mobs'; continue
        if re.match(r'^  bows:', line): section = 'bows'; continue
        if re.match(r'^\S', line) or re.match(r'^  \S', line): section = None; continue
        m = re.match(r'^    ([a-z_]+):\s*(.*)$', line)
        if not m or not section: continue
        if section == 'mobs':
            mobs[m.group(1)] = re.search(r'base:\s*(\w+)', m.group(2)).group(1)
        else:
            bows[m.group(1)] = [s.strip() for s in m.group(2).strip('[]').split(',') if s.strip()]
    return mobs, bows


def load():
    for module in sorted(HERE.glob('mobs_*.py')):
        importlib.import_module(module.stem)
    from sheet import build
    return build


# Weapons that are not in the right hand: the bone they hang from, and the cube names that make them.
ELSEWHERE = {'moonblind_nomad': ('arm_l', None), 'rime_lantern': ('body', {'crook'}), 'wreckmaw_shark': ('body', {'harpoon'})}
HAND = np.array([6., 11., 0.])   # where a right hand closes, in arm space


def under(m, bone, root):
    while bone is not None:
        if bone == root:
            return True
        bone = m.bones[bone]['parent']
    return False


def weapon_rig(build, slug, bow_only=False):
    """The mob's weapon cubes alone, the arm turned so the weapon runs from lower left to upper right."""
    m = build(slug)
    hand, names = ELSEWHERE.get(slug, ('arm_r', None))
    keep = []
    archer = any(c.name == 'bow' and under(m, c.bone, hand) for c in m.cubes)
    for c in m.cubes:
        if not under(m, c.bone, hand):
            continue
        if names is not None:
            if c.name in names:
                keep.append(c)
            continue
        bowpart = c.name in ('bow', 'string') or (archer and c.name == 'grip')
        if not WEAPON.match(c.name) or bow_only != bowpart:
            continue
        keep.append(c)
    if not keep:
        raise ValueError(f'{slug}: no weapon cubes on {hand}')
    m.cubes = keep
    m.anims = {}   # the rest pose only: an idle swing would move the weapon out of frame
    # Straighten the arm and everything above it. Bones below the hand (a hanging chain) keep their bend.
    up = hand
    while up is not None:
        m.bones[up]['rot'] = (0, 0, 0)
        up = m.bones[up]['parent']
    m.bones[hand]['rot'] = (45 if bow_only else tip(keep, hand), 0, 0)
    return m


def tip(cubes, hand):
    """Degrees about x that turn the weapon so its far end points up and right when seen from the side,
    as a vanilla tool sprite does. The weapon's long axis is the main direction of its corners (in y and z),
    and its far end is the one away from the hand."""
    grip_at = HAND * (-1, 1, 1) if hand == 'arm_l' else HAND
    pts = []
    for c in cubes:
        lo, hi = np.array(c.at, float), np.array(c.at, float) + c.size
        pts += [np.array([x, y, z]) for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])]
    pts = np.array(pts)[:, 1:]                    # (y, z)
    mid = pts.mean(0)
    axis = np.linalg.svd(pts - mid)[2][0]
    if np.dot(mid - grip_at[1:], axis) < 0:       # point the axis away from the hand
        axis = -axis
    dy, dz = axis
    best, score = 0, -9
    for phi in range(360):
        r = np.radians(phi)
        y, z = dy * np.cos(r) - dz * np.sin(r), dy * np.sin(r) + dz * np.cos(r)
        dot = (y - z) / (np.hypot(y, z) or 1)   # towards (y, z) = (1, -1): up, and right in a view from +x
        if dot > score:
            best, score = phi, dot
    return best


def sprite(m, size=32):
    from render import Scene
    scene = Scene(m.bbmodel())
    low, high = scene.bounds()
    mid = (low + high) / 2
    big = 256
    span = max(high - low)
    image = scene.draw((big, big), -90, 0, big * .92 / span, mid, back=(255, 0, 255))
    a = np.array(image.convert('RGBA'))
    a[(a[..., 0] == 255) & (a[..., 1] == 0) & (a[..., 2] == 255), 3] = 0
    out = np.array(Image.fromarray(a).resize((size, size), Image.Resampling.BOX))
    out[..., 3] = np.where(out[..., 3] > 100, 255, 0)
    return out


PARENT = {'bow': 'minecraft:item/bow', 'shield': 'minecraft:item/generated'}


def rigs():
    build = load()
    mobs, bows = drops()
    for slug, base in mobs.items():
        yield f'artifact_{slug}', base, weapon_rig(build, slug, bow_only=(base == 'bow'))
    for pool, archers in bows.items():
        yield f'artifact_bow_{pool}', 'bow', weapon_rig(build, archers[0], bow_only=True)


def export(write):
    from items import png
    for id, base, m in rigs():
        write(f'textures/item/{id}.png', png(sprite(m)))
        write(f'models/item/{id}.json', {'parent': PARENT.get(base, 'minecraft:item/handheld'),
                                         'textures': {'layer0': f'{NS}:item/{id}'}})
        write(f'items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}})


if __name__ == '__main__':
    cells = [(id, sprite(m)) for id, _, m in rigs()]
    cols = 8
    sheet = Image.new('RGBA', (cols * 136, ((len(cells) + cols - 1) // cols) * 150), (40, 44, 52, 255))
    from PIL import ImageDraw
    d = ImageDraw.Draw(sheet)
    for i, (id, a) in enumerate(cells):
        x, y = (i % cols) * 136, (i // cols) * 150
        sheet.alpha_composite(Image.fromarray(a).resize((128, 128), Image.Resampling.NEAREST), (x + 4, y + 2))
        d.text((x + 4, y + 134), id.replace('artifact_', ''), fill=(220, 220, 220, 255))
    sheet.save(sys.argv[1])
    print(len(cells), 'artifacts')
