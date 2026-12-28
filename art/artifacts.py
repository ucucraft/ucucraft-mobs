"""Mob weapons as UcucraftItems item models (docs/RELICS.md, artifacts).

The weapon each listed mob carries in its model, and one bow per pool with archers, cut from the drawn mob,
turned to the diagonal a vanilla tool sprite has and rendered as a 32 x 32 pixel sprite. The sprite sits on
the vanilla handheld, spear or bow model, so it is held exactly like the vanilla item that Mobs puts
underneath. Which way it points matters, because those models are built around vanilla's own sprites:

    tools   lower left to upper right, the edge of an axe on the upper left
    spears  the same in the inventory, but tip to the upper left in the hand (vanilla's *_spear_in_hand)
    bows    back to the upper left, string on the lower right, plus three frames of the draw

Called from items.export, which writes files.txt.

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
WEAPON = re.compile(r'^(blade|hilt|guard|axe|head|haft|maul|hammer|flail|club|chain|band$|collar|ember|pickaxe|pick|shaft|rake|staff|crook|cane|'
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
# Weapons that are wide across the hand and thin from the side: drawn from above, or they look like a bare stick.
FROM_ABOVE = {'peat_cutter', 'salt_harvester', 'sooty_gunner'}
# A head that hangs clear of its haft in the model, moved this far up to meet it.
RAISE = {'geode_smasher': ('maul', 2)}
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
    if slug in RAISE:
        name, by = RAISE[slug]
        for c in keep:
            if c.name == name:
                c.at = (c.at[0], c.at[1] + by, c.at[2])
    m.cubes = keep
    m.anims = {}   # the rest pose only: an idle swing would move the weapon out of frame
    # Straighten the arm and everything above it. Bones below the hand (a hanging chain) keep their bend.
    up = hand
    while up is not None:
        m.bones[up]['rot'] = (0, 0, 0)
        up = m.bones[up]['parent']
    m.from_above = slug in FROM_ABOVE
    m.bones[hand]['rot'] = (45 if bow_only else 0 if m.from_above else tip(keep, hand), 0, 0)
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
    """The weapon with its far end at the upper left; a bow with its back at the lower left."""
    from render import Scene
    scene = Scene(m.bbmodel())
    low, high = scene.bounds()
    mid = (low + high) / 2
    big = 256
    span = max(high - low)
    pink = (255, 0, 255)
    if m.from_above:
        # Straight up the picture, then turned to the diagonal, where it reaches (length + width) / sqrt 2.
        image = turned(scene, big, big * .92 * 2 ** .5 / (high - low)[[0, 2]].sum(), mid, pink)
    else:
        image = scene.draw((big, big), -90, 0, big * .92 / span, mid, back=pink)
    a = np.array(image.convert('RGBA'))
    a[(a[..., 0] == 255) & (a[..., 1] == 0) & (a[..., 2] == 255), 3] = 0
    out = np.array(Image.fromarray(a).resize((size, size), Image.Resampling.BOX))
    out[..., 3] = np.where(out[..., 3] > 100, 255, 0)
    return out


def turned(scene, big, scale, mid, back):
    """The view from above on a canvas large enough to turn, cropped back to `big` after the turn."""
    wide = big * 2
    image = scene.draw((wide, wide), 0, 90, scale, mid, back=back)
    image = image.rotate(225, Image.Resampling.NEAREST, fillcolor=back)
    return image.crop((big // 2, big // 2, big // 2 + big, big // 2 + big))


STRING = (74, 74, 74, 255)
ARROW = dict(shaft=(137, 103, 39, 255), dark=(73, 54, 21, 255), head=(255, 255, 255, 255), edge=(150, 150, 150, 255))
# The draw in three frames, as vanilla has it: how far the nock comes back and how far the limb tips follow.
DRAW = ((4, 1), (7, 2), (9, 3))


def bow_frames(m):
    """The bow at rest and its three drawing frames, back to the upper left as vanilla draws it."""
    m.cubes = [c for c in m.cubes if c.name != 'string']
    limbs = np.flipud(sprite(m))
    return [bow_frame(limbs, 0, 0, False)] + [bow_frame(limbs, pull, bend, True) for pull, bend in DRAW]


def bow_frame(limbs, pull, bend, arrow):
    from PIL import ImageDraw
    n = len(limbs)
    ys, xs = np.mgrid[0:n, 0:n]
    along = (xs - ys) / (n - 1)                         # -1 at the lower tip, 1 at the upper one
    shift = np.rint(bend * along ** 2).astype(int)      # the tips come back, the grip stays
    sy, sx = ys - shift, xs - shift
    inside = (sy >= 0) & (sx >= 0)
    bent = np.where(inside[..., None], limbs[sy.clip(0), sx.clip(0)], 0).astype(np.uint8)
    solid = np.argwhere(bent[..., 3] > 0)
    # Each tip is the solid pixel farthest along its end, on the string's side.
    upper = max(solid, key=lambda p: (p[1] - p[0], p[0] + p[1]))
    lower = max(solid, key=lambda p: (p[0] - p[1], p[0] + p[1]))
    nock = (upper + lower) // 2 + pull
    out = Image.new('RGBA', (n, n))
    d = ImageDraw.Draw(out)
    for end in (upper, lower):
        d.line([(int(end[1]), int(end[0])), (int(nock[1]), int(nock[0]))], fill=STRING)
    out.alpha_composite(Image.fromarray(bent))
    if arrow:
        x, y = int(nock[1]), int(nock[0])
        length = 20
        for i in range(length):                         # nock to tip, over the grip like vanilla's
            d.point((x - i, y - i), fill=ARROW['shaft'])
            d.point((x - i, y - i - 1), fill=ARROW['shaft'])
            d.point((x - i - 1, y - i), fill=ARROW['dark'])
        x, y = x - length, y - length
        d.rectangle((x - 1, y - 1, x + 2, y + 2), fill=ARROW['edge'])
        d.rectangle((x - 1, y - 1, x + 1, y + 1), fill=ARROW['head'])
    return np.array(out)


def rigs():
    build = load()
    mobs, bows = drops()
    for slug, base in mobs.items():
        yield f'artifact_{slug}', base, weapon_rig(build, slug, bow_only=(base == 'bow'))
    for pool, archers in bows.items():
        yield f'artifact_bow_{pool}', 'bow', weapon_rig(build, archers[0], bow_only=True)


def flat(name):
    return {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}


def pictures():
    """(id, base, {file suffix: pixels}) for every artifact."""
    for id, base, m in rigs():
        if base == 'bow':
            rest, *drawn = bow_frames(m)
            yield id, base, {'': rest, **{f'_pulling_{i}': a for i, a in enumerate(drawn)}}
        else:
            a = sprite(m)
            yield id, base, {'': np.fliplr(a), **({'_in_hand': a} if base == 'spear' else {})}


def export(write):
    from items import png
    for id, base, images in pictures():
        for suffix, pixels in images.items():
            parent = ('bow' if base == 'bow' else 'spear_in_hand' if suffix else
                      'generated' if base == 'spear' else 'handheld')
            write(f'textures/item/{id}{suffix}.png', png(pixels))
            write(f'models/item/{id}{suffix}.json', {'parent': f'minecraft:item/{parent}',
                                                     'textures': {'layer0': f'{NS}:item/{id}{suffix}'}})
        definition = {'model': flat(id)}
        if base == 'bow':       # minecraft:items/bow.json with our frames
            definition = {'model': {
                'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_false': flat(id),
                'on_true': {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'scale': .05,
                            'entries': [{'threshold': .65, 'model': flat(id + '_pulling_1')},
                                        {'threshold': .9, 'model': flat(id + '_pulling_2')}],
                            'fallback': flat(id + '_pulling_0')}}}
        elif base == 'spear':   # minecraft:items/iron_spear.json with our sprites
            definition = {'model': {
                'type': 'minecraft:select', 'property': 'minecraft:display_context',
                'cases': [{'when': ['gui', 'ground', 'fixed', 'on_shelf'], 'model': flat(id)}],
                'fallback': flat(id + '_in_hand')}, 'swap_animation_scale': 1.95}
        write(f'items/{id}.json', definition)


if __name__ == '__main__':
    cells = [(id + suffix, a) for id, _, images in pictures() for suffix, a in images.items()]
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
