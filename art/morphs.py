"""Paint the packed UVs so every coat can use the very same rig and guide entry."""
import base64
import io

import numpy as np
from PIL import Image

# Shadow, two midtones, sunlit edge, marking and belly.
COATS = {
    'mantled': ('mantle', '202231 323949 535e68 76848a e8ded2 fff5de'),
    'sable': ('bars', '3e2830 674439 966a51 c69873 38242b e6c299'),
    'lagoon': ('rings', '12385a 146884 2bafb3 73e0cb fdf2ae b5fae3'),
    'orchid': ('bands', '653769 994588 c369aa ef9abe ffd4bc ffeada'),
    'tiger': ('bars', '493843 866044 be8e59 e6ba78 392e37 f5dab0'),
    'rime': ('bars', '1c2f4d 3d5f86 7fa9c4 c3e2ec 27405f f2fbff'),
    'slate': ('scars', '131c32 293856 40536a 6b8797 d5b6a6 a5c3cc'),
    'coral': ('bands', '692331 a83735 d86443 f49c5e fff2c4 ffd9a1'),
    'azure': ('bars', '10274d 154f91 288bb5 71cce0 93f8fc d4f7ea'),
    'midnight': ('spots', '111427 212344 383662 665696 b1ddf0 9489c1'),
    'ember': ('rings', '442133 7c2635 b84331 e37739 ffb83e ffce8c'),
    'reef': ('spots', '15373c 23604e 439464 8dba60 f6d783 b4d78f'),
    'hawksbill': ('rings', '301c28 643334 a35536 e49748 ffce6e eeb97c'),
    'glacier': ('mantle', '1f344a 306385 5696bb 90d5e0 effcfa e5fafa'),
    'abyss': ('bars', '22182e 3b2049 5f3574 96558f c07cb4 ebaccf'),
    'melanistic': ('mantle', '0c0c16 161524 262836 414758 65658a 373748'),
    'albino': ('spots', 'a26b79 d69e9c efc8c0 fff2db fffcf0 fff7e9'),
    'gilded': ('bands', '5d342a a75324 d9912e ffc949 fff4ae ffeaa1'),
}
HIDE = set('body head snout nose brow jaw tail fluke dorsal fin ridge wing segment paddle shell neck flipper bell frill tentacle wart rod quill crest'.split())


def blotches(u, v, salt, hollow):
    """Uneven patches: one jittered, stretched blob in each cell of a loose grid."""
    cell, best = 7, np.full(u.shape, 9.)
    for du in (-1, 0, 1):
        for dv in (-1, 0, 1):
            gu, gv = u // cell + du, v // cell + dv
            def noise(n):
                return np.modf(np.abs(np.sin(gu * 127.1 + gv * 311.7 + salt * 7.3 + n * 74.7)) * 4375.85)[0]
            cu, cv = (gu + .15 + .7 * noise(1)) * cell, (gv + .15 + .7 * noise(2)) * cell
            size = .55 + 1.9 * noise(3) ** 1.5 + hollow * .9
            best = np.minimum(best, np.hypot((u + .5 - cu) / (1 + .6 * noise(4)), v + .5 - cv) / size)
    return (best < 1.05) & (best > .55) if hollow else best < 1


def paint(tile, kind, face, part, bone, pattern, ramp):
    h, w = tile.shape[:2]
    y, x = np.mgrid[:h, :w]
    cap = face in ('up', 'down')
    u, v = (y, abs(2 * x - w + 1) // 2) if cap else (x, y)
    rgb = tile[..., :3]
    light = rgb.mean(axis=2)
    # Keep the artist's modelling of light, even on nearly white animals.
    tone = np.clip(np.rint((light - light.mean()) / 37 + (2.45 if face == 'up' else 1.55)), 0, 3).astype(int)
    if pattern == 'bars':
        mark = ((u - v // 2) % 6 < 2) & (v <= 1 + h * .56)
    elif pattern == 'bands':
        mark = (u + (v // 3)) % 8 < 2
    elif pattern == 'mantle':
        mark = (v >= h * .48) if not cap else (x < 1) | (x >= w - 1)
        if kind == 'bird':
            mark = (u > h - 3) | (('tip' in bone) & (v <= 1)) if cap else y > h // 2
    elif pattern == 'scars':
        mark = ((u - v) % 17 < 1) & (v < 6) | ((u - v - 3) % 17 < 1) & (v < 4)
    else:
        mark = blotches(u, v, h * 31 + w, pattern == 'rings')
    if kind == 'jelly' and part != 'bell':
        mark = (y % 9 < 2) if part == 'tentacle' else y == 0
    if kind == 'manta' and part in ('wing', 'fin'):
        mark &= (y >= 3) & (y <= h - 4)
        mark |= y == h - 3
    if kind == 'serpent' and part == 'fin':
        mark = light > 154
    if kind == 'bird' and bone.startswith('tip'):
        tone = np.maximum(0, tone - 1)
        mark |= (x % 3 == 1) & (y < 3)
    if part in ('head', 'snout', 'brow', 'nose'):
        mark = y == 0 if not cap else False
    if kind == 'kraken':
        # Bands round the arms and plain spots on the mantle. Rings there read as a giraffe.
        if part == 'tentacle':
            mark = u % 6 == 0
            if face == 'down':  # The sucker side: pale cups on the belly colour.
                mark, tone = light > light.mean() + 24, np.full_like(tone, 5)
        elif part == 'body':
            mark = blotches(u, v, h * 31 + w, False)
            tone = np.where(face == 'down', 5, tone)
    if part in ('body', 'head', 'snout', 'segment', 'tail', 'jaw', 'wing', 'flipper') and kind not in ('angler', 'kraken') or kind == 'kraken' and part == 'head':
        belly = (face == 'down') if cap else (y >= h * .7 + (x // 4 % 2) * .5)
        tone = np.where(belly, 5, tone)
    if kind == 'kraken' and part == 'tentacle' and face == 'down':
        coloured = ramp[np.where(mark, 4, 5)]
        keep = tile[..., 3] > 0
        rgb[keep] = coloured[keep]
        return
    coloured = ramp[np.where(mark & (tone != 5), 4, tone)]
    keep = tile[..., 3] > 0
    if kind == 'turtle' and part == 'head':  # Eyes stamped directly into the skin.
        keep &= (light > 30) & (light < 231)
    rgb[keep] = coloured[keep]


def recolour(model, data, colour):
    pattern, palette = COATS[colour]
    ramp = np.array([list(bytes.fromhex(hexcode)) for hexcode in palette.split()], np.uint8)
    sheet, spots = model.atlas()
    done = set()
    for (i, face), box in spots.items():
        c = model.cubes[i]
        if c.name not in HIDE or box in done:
            continue
        done.add(box)
        x, y, w, h = box
        paint(sheet[y:y+h, x:x+w], model.kind, face, c.name, c.bone, pattern, ramp)
    png = io.BytesIO()
    Image.fromarray(sheet).save(png, 'PNG', optimize=True)
    name = model.name + '__' + colour
    texture = dict(data['textures'][0], name=name + '.png', uuid=model.uid('texture', colour),
                   source='data:image/png;base64,' + base64.b64encode(png.getvalue()).decode())
    return dict(data, name=name, textures=[texture])
