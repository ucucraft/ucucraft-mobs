"""Cosmetic hats and coats cut from the mobs that wear them (docs/DROPS.md, Appendix B), for the Items wardrobe.

    $ART_PYTHON art/cosmetics.py <items repo>/src/main/resources [--sheet sheet.png] [--only slug,slug]

For every mob in Appendix B this builds the mob's own model and keeps two sets of cubes:
  hat   everything under the head bone except the head itself and growths (horns, beards, crystals, moss ...),
        exported as an item model worn on the head, like the straw hat;
  coat  the cloth on the body and limbs (coat, mantle, cape, robe ...), cut into the 64x32 humanoid equipment
        texture and, when it hangs below the waist, the humanoid_leggings texture too.
It writes only its own files (hat_*, coat_*) under pack/assets/ucucraft/, adds them to pack/files.txt and writes
cosmetics.yml beside config.yml, which Items reads. Names come from Items' lang files (cosmetic-pieces).
"""
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent / 'tools')]

import importlib
for module in sorted(HERE.glob('mobs_*.py')):
    importlib.import_module(module.stem)
import sheet as mobsheet
import items as I
from render import Scene

NS = 'ucucraft'
DROPS = HERE.parent / 'docs' / 'DROPS.md'

# Parts of a head that belong to the wearer, not the hat.
FACE = {'head', 'skull', 'eyes', 'eye', 'flash', 'muzzle', 'nose', 'nose_ring', 'jaw', 'teeth', 'tooth', 'mouth'}
# Growths and dirt: left on the mob (DROPS.md: horns, antlers, wings, fins, sprouts, crystals ... are excluded).
GROWTH = {'grass', 'lichen', 'moss', 'snow', 'algae', 'bloom', 'lily', 'reed', 'barnacle', 'beard', 'crystal', 'ice',
          'horn', 'ear', 'beam', 'burr', 'tine', 'pelt', 'sap', 'coral', 'crust', 'drift', 'berry', 'carrot', 'steam',
          'fin', 'vine', 'compress', 'crest', 'growth'}
# Cloth on the body and limbs.
CLOTH = {'coat', 'mantle', 'cape', 'robe', 'cloth', 'sleeve', 'shirt', 'apron', 'scarf', 'sash', 'vest', 'jumper',
         'neckerchief', 'collar', 'button', 'tunic', 'rags', 'cuff', 'epaulette', 'fringe', 'lace', 'skirt', 'bow_tie',
         'pocket', 'cord', 'toggle', 'knot', 'belt', 'band', 'strap', 'pack', 'bedroll', 'satchel', 'ribbon', 'tail'}
# Per-mob corrections after looking at the contact sheet: extra names to drop (-) or keep (+) for a piece.
FIX = {
    'warden_cultist': {'hat': {'-horn'}},
    'sanguine_piper': {'hat': {'-chanter'}},      # its cap is switched off in mobs_d.py: no hat
    'snowman_shambler': {'hat': {'-scarf'}},
    'whiteout_watcher': {'hat': {'-scarf'}},
    'muffled_stray': {'hat': {'-scarf'}},
    'ochre_prospector': {'coat': {'-belt'}},
}
# Chest pieces that are often the mob's painted torso rather than a cube of their own.
PAINTED = {'Shirt', 'Jumper', 'Vest', 'Raincoat'}
# Piece names Appendix B uses, mapped to the lang key Items names them by.
PIECES = {'Hat': 'hat', 'Hood': 'hood', 'Crown': 'crown', 'Visor': 'visor', 'Helmet': 'helmet', 'Halo': 'halo',
          'Cap': 'cap', 'Bandana': 'bandana', 'Mask': 'mask', 'Turban': 'turban', 'Tricorn': 'tricorn',
          'Beanie': 'beanie', 'Veil': 'veil', 'Nightcap': 'nightcap', 'Headband': 'headband', 'Goggles': 'goggles',
          'Feather Cap': 'feather_cap', 'Coat': 'coat', 'Mantle': 'mantle', 'Cape': 'cape', 'Robe': 'robe',
          'Shirt': 'shirt', 'Apron': 'apron', 'Scarf': 'scarf', 'Sash': 'sash', 'Pack': 'pack', 'Vest': 'vest',
          'Raincoat': 'raincoat', 'Jumper': 'jumper'}


def table():
    """Appendix B rows: (pool, mob name, slug, head piece or None, chest piece or None)."""
    rows = []
    for line in DROPS.read_text().split('## Appendix B')[1].splitlines():
        cells = [c.strip() for c in line.split('|')]
        if len(cells) < 6 or not cells[1] or cells[1] in ('Pool', '---'):
            continue
        pool, mob, head, chest = cells[1:5]
        piece = lambda cell: cell.split('`')[-1].strip() if cell.count('`') == 2 else None
        rows.append((pool, mob, mob.lower().replace(' ', '_').replace("'", ''), piece(head), piece(chest)))
    return rows


def under(m, bone, root):
    while bone is not None:
        if bone == root:
            return True
        bone = m.bones[bone]['parent']
    return False


def keep(names, fix):
    out = set(names)
    for f in fix:
        (out.add if f[0] == '+' else out.discard)(f[1:])
    return out


def hat_cubes(m, fix=()):
    names = keep({c.name for c in m.cubes if under(m, c.bone, m.head)} - FACE - GROWTH, fix)
    return [c for c in m.cubes if under(m, c.bone, m.head) and c.name in names]


def coat_cubes(m, fix=()):
    names = keep(CLOTH, fix)
    return [c for c in m.cubes if not under(m, c.bone, m.head) and c.name in names]


def subset(m, cubes):
    m.cubes = list(cubes)
    return m


def world_centre(m, cube):
    Mb, Tb = I.frames(m)[cube.bone]
    c = np.array(cube.at, float) + np.array(cube.size, float) / 2
    return Mb @ c + Tb


# ------------------------------------------------------------------ hats
def head_centre(m):
    base = [c for c in m.cubes if c.bone == m.head and c.name in ('head', 'skull')] or \
           [c for c in m.cubes if under(m, c.bone, m.head) and c.size[0] >= 6]
    big = max(base, key=lambda c: c.size[0] * c.size[1] * c.size[2])
    return world_centre(m, big)


def hat_model(m, cubes):
    centre = head_centre(m)
    k = 1.6
    for _ in range(24):
        place = lambda p, k=k: 8 + k * (np.asarray(p, float) - centre)
        els, sheet, low, high = I.elements(subset(m, cubes), place)
        if (low >= -16).all() and (high <= 32).all():
            break
        k *= .85   # too big for the model box: draw it smaller and scale it back up when worn
    display = I.head_display(low, high)
    grow = 1.6 / k
    display['head']['scale'] = [round(I.HAT_SCALE * grow, 4)] * 3
    return els, sheet, display, grow


# ------------------------------------------------------------------ coats
# Player boxes in the 64x32 equipment textures: texture origin and (w, h, d).
BOX = {'head': ((0, 0), (8, 8, 8)), 'body': ((16, 16), (8, 12, 4)), 'arm': ((40, 16), (4, 12, 4)), 'leg': ((0, 16), (4, 12, 4))}
TORSO = {'torso', 'ribs', 'spine', 'pelvis', 'shoulders', 'belly', 'chest'}


def bounds(m, cubes):
    lo, hi = np.full(3, 1e9), np.full(3, -1e9)
    for c in cubes:
        lo = np.minimum(lo, np.array(c.at, float))
        hi = np.maximum(hi, np.array(c.at, float) + c.size)
    return lo, hi


def limb_of(m, bone):
    """Which player box a bone's cloth lands on, and the bone whose base cube sets the scale."""
    b = bone
    while b is not None:
        if b == 'body':
            return 'body', 'body'
        if b in ('arm_r', 'arm_l'):
            return 'arm', b
        if b in ('leg_r', 'leg_l'):
            return 'leg', b
        b = m.bones[b]['parent']
    return None, None


def faces(box):
    """The four side faces of a kit Box, in Minecraft's unwrap order: right, front, left, back."""
    s = box.side
    w, d = box.w, box.d
    return [s[:, 0:d], s[:, d:d + w], s[:, d + w:2 * d + w], s[:, 2 * d + w:2 * (d + w)]]


def paste(out, image, x, y, w, h):
    if w <= 0 or h <= 0 or not image.size or not image[..., 3].any():
        return
    pic = Image.fromarray(np.asarray(image, np.uint8), 'RGBA').resize((w, h), Image.Resampling.NEAREST)
    a = np.array(pic)
    y0, y1 = max(0, y), min(out.shape[0], y + h)
    x0, x1 = max(0, x), min(out.shape[1], x + w)
    if y1 <= y0 or x1 <= x0:
        return
    a = a[y0 - y:y1 - y, x0 - x:x1 - x]
    region = out[y0:y1, x0:x1]
    region[a[..., 3] > 0] = a[a[..., 3] > 0]


def coat_layers(m, cubes):
    """(humanoid 64x32, humanoid_leggings 64x32 or None). Cloth is mapped onto the player boxes in proportion to
    where it sits on the mob's own torso and limbs, so skeleton sleeves and enderman robes fit a player."""
    upper = np.zeros((32, 64, 4), np.uint8)
    lower = np.zeros((32, 64, 4), np.uint8)
    base = {}
    for bone in ('body', 'arm_r', 'arm_l', 'leg_r', 'leg_l'):
        if bone in m.bones:
            own = [c for c in m.cubes if c.bone == bone and (c.name in TORSO if bone == 'body' else c.name in ('arm', 'leg'))]
            if own:
                base[bone] = bounds(m, own)
    if 'body' not in base:
        return None, None
    body_lo, body_hi = base['body']
    used_lower = False
    for c in cubes:
        limb, bone = limb_of(m, c.bone)
        if limb is None:
            continue
        loose = c.bone not in ('body', 'arm_r', 'arm_l', 'leg_r', 'leg_l')
        if limb in ('arm', 'leg') and bone.endswith('_l') and any(limb_of(m, x.bone)[1] == bone.replace('_l', '_r') for x in cubes):
            continue                       # left limbs reuse the right one's texture, mirrored: the right one wins
        lo, hi = bounds(m, [c])
        if loose:
            # A panel hanging from the body (cape, coat tails): world position decides what it covers.
            centre = world_centre(m, c)
            lo = lo + (centre - (lo + hi) / 2)
            hi = lo + np.array(c.size, float)
        blo, bhi = base.get(bone, base['body'])
        (ox, oy), (W, H, D) = BOX[limb]
        span_y = max(bhi[1] - blo[1], 1e-3)
        top = bhi[1]
        sides = faces(c.box) if c.box.side.size else None
        if sides is None:
            continue
        back_only = loose and c.size[2] <= 1.01   # a cape or a tail is a card behind the body
        # Vertical: pixel rows from the top of the player box.
        y_top = (top - hi[1]) / span_y * H
        y_bot = (top - lo[1]) / span_y * H
        widths = [D, W, D, W]
        for k, img in enumerate(sides):
            if back_only and k != 3:
                continue
            x = ox + [0, D, D + W, 2 * D + W][k]
            # Above the hip on the torso texture, below it on the legs of the leggings texture.
            if limb == 'body':
                upto = min(y_bot, H)
                if upto > y_top:
                    cut = int(round((upto - y_top) / max(y_bot - y_top, 1e-3) * img.shape[0]))
                    paste(upper, img[:max(cut, 1)], x, oy + D + int(round(max(y_top, 0))), widths[k], int(round(upto - max(y_top, 0))))
                if y_bot > H + .5:
                    used_lower = True
                    leg_h = y_bot - max(y_top, H)          # the leg box is as tall as the torso, 12 px
                    start = int(round((max(y_top, H) - y_top) / max(y_bot - y_top, 1e-3) * img.shape[0]))
                    (lx, ly), (lw, lh, ld) = BOX['leg']
                    lxk = lx + [0, ld, ld + lw, 2 * ld + lw][k]
                    part = img[start:]
                    if part.size and k in (1, 3):
                        part = part[:, part.shape[1] // 2:] if k == 1 else part[:, :part.shape[1] // 2]
                    paste(lower, part, lxk, ly + ld + int(round(max(y_top, H) - H)), [ld, lw, ld, lw][k], int(round(min(leg_h, 12))))
            else:
                tex = upper if limb == 'arm' else lower
                used_lower |= limb == 'leg'
                paste(tex, img, x, oy + D + int(round(max(y_top, 0))), widths[k], max(1, int(round(min(y_bot, H) - max(y_top, 0)))))
        if not back_only and limb != 'leg' and y_top <= .5 and c.box.top.size:
            paste(upper if limb != 'leg' else lower, c.box.top[::-1, ::-1], ox + D, oy, W, D)
    return upper, (lower if used_lower and lower[..., 3].any() else None)


def coat_icon(m, cubes):
    return I.icon(subset(m, cubes), size=16, yaw=200, pitch=12)


# ------------------------------------------------------------------ export
def export(resources, only=None, sheet_path=None):
    resources = Path(resources)
    pack = resources / 'pack'
    base = pack / 'assets' / NS
    files, defs, previews = [], {}, []

    def write(rel, data):
        path = base / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data if isinstance(data, bytes) else json.dumps(data, indent=1).encode())
        files.append(f'assets/{NS}/{rel}')

    for pool, mob, slug, head, chest in table():
        if only and slug not in only:
            continue
        fix = FIX.get(slug, {})
        if head and head != '(exists)' and 'straw_hat' not in slug:
            m = mobsheet.build(slug)
            cubes = hat_cubes(m, fix.get('hat', ()))
            if not cubes:
                print('no hat cubes, skipped:', slug)
            else:
                id = 'hat_' + slug
                els, tex, display, grow = hat_model(m, cubes)
                write(f'textures/item/{id}.png', I.png(tex))
                write(f'models/item/{id}.json', {'textures': {'0': f'{NS}:item/{id}', 'particle': f'{NS}:item/{id}'},
                                                 'elements': els, 'gui_light': 'side', 'display': display})
                write(f'items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}})
                defs[id] = dict(slot='head', piece=PIECES[head], mob=mob)
                previews.append((id, m))
        if chest:
            m = mobsheet.build(slug)
            cfix = set(fix.get('coat', ()))
            if chest in PAINTED and m.kind in ('zombie', 'creeper'):
                cfix.add('+torso')          # an everyday shirt is painted on the torso itself, not worn over it
            cubes = coat_cubes(m, cfix)
            upper, lower = coat_layers(m, cubes) if cubes else (None, None)
            if upper is None or not upper[..., 3].any():
                print('no coat cloth:', slug)
            else:
                id = 'coat_' + slug
                write(f'textures/item/{id}.png', I.png(coat_icon(mobsheet.build(slug), coat_cubes(mobsheet.build(slug), cfix))))
                write(f'models/item/{id}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}})
                write(f'items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}})
                write(f'textures/entity/equipment/humanoid/{id}.png', I.png(upper))
                layers = {'humanoid': [{'texture': f'{NS}:{id}'}]}
                if lower is not None:
                    write(f'textures/entity/equipment/humanoid_leggings/{id}.png', I.png(lower))
                    layers['humanoid_leggings'] = [{'texture': f'{NS}:{id}'}]
                write(f'equipment/{id}.json', {'layers': layers})
                defs[id] = dict(slot='chest', piece=PIECES[chest], mob=mob, legs=lower is not None)
                previews.append((id, subset(m, cubes)))

    if not only:
        listing = pack / 'files.txt'
        old = [l for l in listing.read_text().splitlines() if l and not re.search(r'/(hat|coat)_[a-z_]+\.(png|json)$', l)]
        listing.write_text('\n'.join(old + files) + '\n')
        lines = ['# Cosmetics cut from the mobs that wear them: written by ucucraft-mobs art/cosmetics.py, do not edit.',
                 '# slot: head or chest. piece: the lang key in cosmetic-pieces. legs: the coat also covers the legs.',
                 'cosmetics:']
        for id, d in defs.items():
            extra = ', legs: true' if d.get('legs') else ''
            lines.append(f'  {id}: {{slot: {d["slot"]}, piece: {d["piece"]}, mob: "{d["mob"]}"{extra}}}')
        (resources / 'cosmetics.yml').write_text('\n'.join(lines) + '\n')
    if sheet_path:
        contact(previews, sheet_path)
    heads = sum(d['slot'] == 'head' for d in defs.values())
    print(f'{heads} hats and {len(defs) - heads} coats written to {pack}')
    return defs


def contact(previews, path):
    from render import contact as draw
    draw([(id, m.bbmodel()) for id, m in previews], path, columns=10, cell=(150, 170), views=((30, 15),))


if __name__ == '__main__':
    args = sys.argv[1:]
    only = set(args[args.index('--only') + 1].split(',')) if '--only' in args else None
    sheet_path = args[args.index('--sheet') + 1] if '--sheet' in args else None
    export(args[0], only, sheet_path)
