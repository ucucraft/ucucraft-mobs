"""The Items plugin's original items as flat pixel items, built on vanilla Minecraft's own textures.

Nothing of Mojang's is copied here: models point at the textures in the player's own game and tint or
crop them there, the way vanilla tints leather armour.

- Rose gold: the iron ingot, iron armour icons and the iron armour worn on the body, tinted rose
  (TINT); the raw alloy is raw iron with a pinker tint. The worn tint is set in UcucraftItems'
  equipment definition (PackGenerator), from the same colour.
- Blacksmith hammer: the iron pickaxe's own handle pixels under an iron head drawn in the pickaxe's
  palette, built pixel by pixel as a vanilla item is.
- Enderstone ores: vanilla end stone with each vanilla ore's vein pixels laid over its faces.
- Shimmer bucket: the vanilla empty bucket with shimmer where its water would be.
- Lockpick and shimmer: drawn here, in the same 16x16 manner.

    python art/items.py <ucucraft-items>/src/main/resources/pack     (writes these along with the 3D items)
    python art/sprites.py <out-dir>                                   (previews of the drawn parts, at 8x)
"""
import io
import sys
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

NS = 'ucucraft'


def hexes(*cs):
    return [tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) for c in cs]


# Ramps: outline, dark, mid, light, highlight.
RAMPS = {
    'rose': hexes('#4e2326', '#9b5450', '#c97c72', '#e9a998', '#fcd9c8'),
    'rose_top': hexes('#4e2326', '#c97c72', '#e9a998', '#f6c3b2', '#fde6da'),
    'rose_end': hexes('#4e2326', '#7e3f3c', '#9b5450', '#b8665f', '#cf857a'),
    'iron': hexes('#25262b', '#575b64', '#8a8f99', '#bcc1c9', '#eceff3'),
    'steel': hexes('#1f2530', '#4b5566', '#7b8799', '#aeb9c8', '#e3e9f1'),
    'wood': hexes('#2a1a0e', '#4d3217', '#6c4a24', '#8a6533', '#a8823f'),
    'leather': hexes('#24130c', '#4a2617', '#6b3a22', '#8a5131', '#a86c44'),
    'brass': hexes('#3d2a0c', '#8a6420', '#b98a2c', '#dcb24a', '#f6dc86'),
    'gold': hexes('#4a3208', '#b07a12', '#e4ab22', '#f8d24a', '#fff2a0'),
    'copper': hexes('#3e1a0c', '#9a4a26', '#c46a3a', '#e08f5a', '#f6bb8a'),
    'raw_iron': hexes('#3a2a22', '#8a6a58', '#b8957e', '#d6b9a2', '#efdcc8'),
    'diamond': hexes('#0c3a3a', '#1f8a86', '#3fc9c0', '#8df0e6', '#e6fffb'),
    'redstone': hexes('#3a0608', '#8e1418', '#c8252a', '#ee4a40', '#ff9a86'),
    'coal': hexes('#0b0b0e', '#1d1d22', '#2e2e35', '#44444d', '#5f5f6a'),
    'iron_ore': hexes('#3b2518', '#8f6448', '#c09474', '#e0bc9c', '#f7e2cc'),
    'gold_ore': hexes('#4a3208', '#b07a12', '#e4ab22', '#f8d24a', '#fff2a0'),
    'end': hexes('#8c8b58', '#b9b97c', '#d4d596', '#e3e5aa', '#eff1c4'),
}


class Sprite:
    def __init__(self, w=16, h=16):
        self.w, self.h = w, h
        self.mat = np.full((h, w), '', dtype=object)     # material per pixel
        self.fixed = {}                                   # (x, y) -> rgb drawn over the shading

    def put(self, x, y, mat):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.mat[y, x] = mat

    def rect(self, x, y, w, h, mat):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.put(xx, yy, mat)

    def grid(self, rows, legend, at=(0, 0)):
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in legend:
                    self.put(at[0] + x, at[1] + y, legend[ch])

    def line(self, x0, y0, x1, y1, mat):
        n = max(abs(x1 - x0), abs(y1 - y0))
        for i in range(n + 1):
            self.put(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), mat)

    def dot(self, x, y, rgb):
        self.fixed[(x, y)] = rgb

    def render(self, outline=True, noise=None, seed=0):
        rng = np.random.default_rng(seed)
        img = np.zeros((self.h, self.w, 4), np.uint8)
        inside = lambda x, y, m: 0 <= x < self.w and 0 <= y < self.h and self.mat[y, x] == m
        for y in range(self.h):
            for x in range(self.w):
                m = self.mat[y, x]
                if not m:
                    continue
                ramp = RAMPS[m]
                up, left = inside(x, y - 1, m), inside(x - 1, y, m)
                down, right = inside(x, y + 1, m), inside(x + 1, y, m)
                if not up and not left:
                    shade = 4
                elif not up or not left:
                    shade = 3
                elif not down and not right:
                    shade = 1
                elif not down or not right:
                    shade = 1 if not down else 2
                else:
                    shade = 2
                if noise and m in noise and shade == 2 and rng.random() < noise[m]:
                    shade = 3 if rng.random() < .5 else 1
                img[y, x] = (*ramp[shade], 255)
        if outline:
            out = img.copy()
            for y in range(self.h):
                for x in range(self.w):
                    if self.mat[y, x]:
                        continue
                    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < self.w and 0 <= yy < self.h and self.mat[yy, xx]:
                            out[y, x] = (*RAMPS[self.mat[yy, xx]][0], 255)
                            break
            img = out
        for (x, y), rgb in self.fixed.items():
            img[y, x] = (*rgb[:3], rgb[3] if len(rgb) > 3 else 255)
        return img


# ------------------------------------------------------------------ vanilla-based items

TINT = 0xEDA39A          # rose gold, multiplied over vanilla iron
ALLOY_TINT = 0xF0A8B4    # raw iron goes orange under TINT; a pinker tint keeps the alloy rose

TINTED = {   # id -> (vanilla texture, tint)
    'rose_gold_ingot': ('minecraft:item/iron_ingot', TINT),
    'rose_gold_alloy': ('minecraft:item/raw_iron', ALLOY_TINT),
    'rose_gold_helmet': ('minecraft:item/iron_helmet', TINT),
    'rose_gold_chestplate': ('minecraft:item/iron_chestplate', TINT),
    'rose_gold_leggings': ('minecraft:item/iron_leggings', TINT),
    'rose_gold_boots': ('minecraft:item/iron_boots', TINT),
}

# Rose gold tools are the vanilla iron ones under a tint, held as vanilla holds them.
TOOLS = {f'rose_gold_{t}': f'minecraft:item/iron_{t}' for t in ('sword', 'axe', 'pickaxe', 'shovel', 'hoe', 'spear')}

# Vanilla's display settings for flat items (item/generated) and tools (item/handheld), written out
# because a model with its own elements cannot inherit from item/generated.
GENERATED = {
    'ground': dict(rotation=[0, 0, 0], translation=[0, 2, 0], scale=[.5] * 3),
    'head': dict(rotation=[0, 180, 0], translation=[0, 13, 7], scale=[1] * 3),
    'fixed': dict(rotation=[0, 180, 0], translation=[0, 0, 0], scale=[1] * 3),
}
HANDHELD = dict(GENERATED, **{
    'thirdperson_righthand': dict(rotation=[0, -90, 55], translation=[0, 4, .5], scale=[.85] * 3),
    'thirdperson_lefthand': dict(rotation=[0, 90, -55], translation=[0, 4, .5], scale=[.85] * 3),
    'firstperson_righthand': dict(rotation=[0, -90, 25], translation=[1.13, 3.2, 1.13], scale=[.68] * 3),
    'firstperson_lefthand': dict(rotation=[0, 90, -25], translation=[1.13, 3.2, 1.13], scale=[.68] * 3),
})

# The iron pickaxe's handle: its pixels below the head (vanilla 26.4 item/iron_pickaxe).
PICKAXE_HANDLE = [(10, 5)] + [(x, y) for y in range(6, 15) for x in range(15 - y, 18 - y) if x >= 2 and not (y == 14 and x > 3)]

IRON = hexes('#181818', '#444444', '#c1c1c1', '#d8d8d8', '#ffffff')   # the pickaxe head's colours


def pixel_cubes(pixels, texture):
    """A sprite as vanilla builds one in hand: a 1x1x1 cube per pixel, each face showing that pixel."""
    out = []
    for x, y in pixels:
        uv = [x, y, x + 1, y + 1]
        flip = [x + 1, y, x, y + 1]
        out.append({'from': [x, 15 - y, 7.5], 'to': [x + 1, 16 - y, 8.5], 'faces': {
            'south': {'uv': uv, 'texture': texture}, 'north': {'uv': flip, 'texture': texture},
            'east': {'uv': uv, 'texture': texture}, 'west': {'uv': uv, 'texture': texture},
            'up': {'uv': uv, 'texture': texture}, 'down': {'uv': uv, 'texture': texture}}})
    return out


def hammer_head():
    """The head, across the handle's end, shaded as vanilla shades its iron tools."""
    cx, cy = 11, 4                                    # on the handle's line, past its end
    mask = np.zeros((16, 16), bool)
    for y in range(16):
        for x in range(16):
            u, v = (x - cx) + (y - cy), (x - cx) - (y - cy)   # u across the handle, v along it
            if -6 <= u <= 6 and -3 <= v <= 3:
                mask[y, x] = True
    img = np.zeros((16, 16, 4), np.uint8)
    inside = lambda x, y: 0 <= x < 16 and 0 <= y < 16 and mask[y, x]
    for y in range(16):
        for x in range(16):
            if not mask[y, x]:
                continue
            up, left, down, right = inside(x, y - 1), inside(x - 1, y), inside(x, y + 1), inside(x + 1, y)
            if not (up and left and down and right):
                img[y, x] = (*IRON[1 if not (up and left) else 0], 255)       # rim: lit side grey, shadow side black
            elif not inside(x - 1, y - 1) or not inside(x, y - 2) or not inside(x - 2, y):
                img[y, x] = (*IRON[3], 255)
            else:
                img[y, x] = (*IRON[2], 255)
    for x, y in ((8, 1), (9, 1), (7, 2)):             # the lit corner, as on vanilla iron tools
        if mask[y, x] and img[y, x, 0] > 100:
            img[y, x] = (*IRON[4], 255)
    return img


VEINS = {   # each vanilla ore's vein pixels (its saturated or dark ones), laid on end stone
    'diamond': ['................', '................', '....#.......##..', '....#..###..#...', '........#.......',
                '.....##...##....', '...######.##....', '....#.##...#....', '.###....##......', '.##....#####....',
                '....#...##......', '...........##...', '........######..', '..###....####...', '...#......#.....',
                '................'],
    'gold': ['................', '....#...........', '.......#.....##.', '......###...###.', '.....####...##..',
             '....#####.......', '.....####.......', '......#......##.', '..##..#.........', '..##............',
             '..........###...', '.........######.', '..###..#..###...', '.#####....##....', '...##.........#.',
             '................'],
    'iron': ['................', '..........####..', '..###......##...', '.###............', '.......#####....',
             '....#######..##.', '......###.......', '................', '...##....####...', '..#####...##....',
             '....##..........', '...........##...', '....##..#######.', '.##......####...', '..##............',
             '................'],
    'redstone': ['................', '................', '................', '.....###........', '...#######......',
                 '....#####...##..', '.....###........', '................', '.###.....######.', '.##.......#####.',
                 '...........###..', '................', '...#####...##...', '....###.........', '.....#..........',
                 '................'],
    'coal': ['................', '................', '......###...##..', '.....######.....', '.##....###......',
             '................', '..........###...', '....###....##...', '...#####........', '....##..........',
             '.............##.', '................', '..#####...###...', '...##.....##....', '......##........',
             '................'],
}
MINERALS = tuple(VEINS)


def ore_model(mineral):
    """End stone with the vanilla ore's veins on every face, each vein pixel a decal just above the face."""
    e = .01
    elements = [{'from': [0, 0, 0], 'to': [16, 16, 16],
                 'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#end'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}]
    for py, row in enumerate(VEINS[mineral]):
        for px, ch in enumerate(row):
            if ch != '#':
                continue
            uv = [px, py, px + 1, py + 1]
            face = lambda name: {name: {'uv': uv, 'texture': '#ore'}}
            elements += [
                {'from': [px, 15 - py, 16], 'to': [px + 1, 16 - py, 16 + e], 'faces': face('south')},
                {'from': [15 - px, 15 - py, -e], 'to': [16 - px, 16 - py, 0], 'faces': face('north')},
                {'from': [16, 15 - py, 15 - px], 'to': [16 + e, 16 - py, 16 - px], 'faces': face('east')},
                {'from': [-e, 15 - py, px], 'to': [0, 16 - py, px + 1], 'faces': face('west')},
                {'from': [px, 16, py], 'to': [px + 1, 16 + e, py + 1], 'faces': face('up')},
                {'from': [px, -e, 15 - py], 'to': [px + 1, 0, 16 - py], 'faces': face('down')},
            ]
    return {'parent': 'minecraft:block/block',
            'textures': {'end': 'minecraft:block/end_stone', 'ore': f'minecraft:block/{mineral}_ore', 'particle': 'minecraft:block/end_stone'},
            'elements': elements}


# Where vanilla's water bucket draws its water, over the empty bucket.
BUCKET_WATER = ['................', '................', '.....######.....', '...##########...', '...##########...',
                '.....######.....']


def shimmer_fill():
    img = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(BUCKET_WATER):
        for x, ch in enumerate(row):
            if ch == '#':
                img[y, x] = (*shimmer_colour(x, y), 255)
    img[3, 5] = img[2, 6] = (255, 255, 255, 255)      # glint
    return img


def lockpick():
    s = Sprite()
    s.line(3, 12, 11, 4, 'steel')                     # the pick
    s.put(12, 4, 'steel'); s.put(12, 3, 'steel')      # its hooked tip
    s.put(13, 3, 'steel')
    s.rect(1, 12, 3, 3, 'brass'); s.put(2, 11, 'brass'); s.put(4, 13, 'brass')   # grip
    s.line(6, 13, 12, 13, 'steel')                    # tension wrench lying under it
    s.put(12, 12, 'steel')
    img = s.render(seed=2)
    img[13, 2] = (*RAMPS['brass'][0], 255)            # the grip's eye
    return img


def shimmer_colour(x, y, t=0.):
    """Pink, lilac and pale blue, banded on a diagonal, like oil on water."""
    stops = hexes('#f6b6e6', '#c9a4f6', '#9ec2fb', '#b4f0f2', '#f6b6e6')
    v = ((x * .9 + y * .55) / 7 + t) % 1 * 4
    i = int(v); f = v - i
    a, b = np.array(stops[i]), np.array(stops[i + 1])
    return tuple(int(c) for c in a + (b - a) * f)


def shimmer():
    s = Sprite()
    s.grid(['.....#.....',
            '....###....',
            '...#####...',
            '..#######..',
            '.#########.',
            '.#########.',
            '.#########.',
            '..#######..',
            '...#####...'], {'#': 'rose'}, at=(2, 4))
    img = np.zeros((16, 16, 4), np.uint8)
    mask = s.mat == 'rose'
    outline = hexes('#5b3a8a')[0]
    for y in range(16):
        for x in range(16):
            if mask[y, x]:
                c = np.array(shimmer_colour(x, y), float)
                if not (y > 0 and mask[y - 1, x]) or not (x > 0 and mask[y, x - 1]):
                    c = c + (255 - c) * .35
                elif not (y < 15 and mask[y + 1, x]) or not (x < 15 and mask[y, x + 1]):
                    c = c * .78
                img[y, x] = (*c.astype(int), 255)
            elif any(0 <= x + dx < 16 and 0 <= y + dy < 16 and mask[y + dy, x + dx]
                     for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1))):
                img[y, x] = (*outline, 255)
    for x, y in ((5, 8), (6, 9), (5, 9)):             # glint
        img[y, x] = (255, 255, 255, 255)
    for x, y in ((12, 3), (13, 6), (3, 5)):           # loose sparkles
        img[y, x] = (255, 244, 252, 255)
    return img


# ------------------------------------------------------------------ export

DRAWN = {   # id -> (drawing, vanilla parent)
    'lockpick': (lockpick, 'handheld'),
    'shimmer': (shimmer, 'generated'),
}


def png(array):
    buf = io.BytesIO()
    Image.fromarray(np.asarray(array, np.uint8), 'RGBA').save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def images():
    """Pack path (under assets/ucucraft/textures/) -> RGBA array, for the parts drawn here."""
    out = {f'item/{id}.png': fn() for id, (fn, _) in DRAWN.items()}
    out['item/blacksmith_hammer_head.png'] = hammer_head()
    out['item/shimmer_bucket_fill.png'] = shimmer_fill()
    return out


def export(write):
    """Writes the textures, models and item definitions through items.export's write(rel, data)."""
    for rel, img in images().items():
        write('textures/' + rel, png(img))
    model = lambda id, data: write(f'models/item/{id}.json', data)
    item = lambda id, extra=None: write(f'items/{id}.json', {'model': dict({'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}, **(extra or {}))})
    for id, (_, parent) in DRAWN.items():
        model(id, {'parent': f'minecraft:item/{parent}', 'textures': {'layer0': f'{NS}:item/{id}'}})
        item(id)
    for id, (texture, tint) in TINTED.items():
        model(id, {'parent': 'minecraft:item/generated', 'textures': {'layer0': texture}})
        item(id, {'tints': [{'type': 'minecraft:constant', 'value': tint}]})
    tint = {'tints': [{'type': 'minecraft:constant', 'value': TINT}]}
    for id, texture in TOOLS.items():
        if id.endswith('spear'):    # flat in menus, the long model in hand, as vanilla switches it
            model(id, {'parent': 'minecraft:item/generated', 'textures': {'layer0': texture}})
            model(id + '_in_hand', {'parent': 'minecraft:item/spear_in_hand', 'textures': {'layer0': texture + '_in_hand'}})
            part = lambda name: dict({'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}, **tint)
            write(f'items/{id}.json', {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                                                 'cases': [{'when': ['gui', 'ground', 'fixed', 'on_shelf'], 'model': part(id)}],
                                                 'fallback': part(id + '_in_hand')}, 'swap_animation_scale': 1.95})
        else:
            model(id, {'parent': 'minecraft:item/handheld', 'textures': {'layer0': texture}})
            item(id, tint)
    head = hammer_head()
    pixels = [(x, y) for y in range(16) for x in range(16) if head[y, x, 3]]
    handle = [p for p in PICKAXE_HANDLE if p not in set(pixels)]
    model('blacksmith_hammer', {'textures': {'handle': 'minecraft:item/iron_pickaxe', 'head': f'{NS}:item/blacksmith_hammer_head',
                                             'particle': 'minecraft:item/iron_pickaxe'},
                                'gui_light': 'front', 'display': HANDHELD,
                                'elements': pixel_cubes(handle, '#handle') + pixel_cubes(pixels, '#head')})
    item('blacksmith_hammer')
    model('shimmer_bucket', {'parent': 'minecraft:item/generated',
                             'textures': {'layer0': 'minecraft:item/bucket', 'layer1': f'{NS}:item/shimmer_bucket_fill'}})
    item('shimmer_bucket')
    for m in MINERALS:
        write(f'models/block/enderstone_{m}_ore.json', ore_model(m))


def preview(out, vanilla=None):
    """The drawn parts at 8x; with vanilla (a folder of the game's PNGs) also the tinted and layered results."""
    out = Path(out); out.mkdir(parents=True, exist_ok=True)
    imgs = list(images().values())
    if vanilla:
        v = Path(vanilla)
        load = lambda n: np.array(Image.open(v / f'{n}.png').convert('RGBA')).astype(float)
        for id, (texture, tint) in {**TINTED, **{k: (v, TINT) for k, v in TOOLS.items()}}.items():
            t = load(texture.split('/')[-1]); t[..., :3] *= np.array([(tint >> 16) & 255, (tint >> 8) & 255, tint & 255]) / 255
            imgs.append(t.astype(np.uint8))
        hammer = np.zeros((16, 16, 4), np.uint8); pick = load('iron_pickaxe').astype(np.uint8)
        for x, y in PICKAXE_HANDLE:
            hammer[y, x] = pick[y, x]
        head = hammer_head(); hammer[head[..., 3] > 0] = head[head[..., 3] > 0]
        bucket = load('bucket').astype(np.uint8); fill = shimmer_fill(); bucket[fill[..., 3] > 0] = fill[fill[..., 3] > 0]
        imgs += [hammer, bucket]
        for m in MINERALS:
            es, ore = load('end_stone').astype(np.uint8), load(f'{m}_ore').astype(np.uint8)
            mask = np.array([[c == '#' for c in row] for row in VEINS[m]])
            es[mask] = ore[mask]; imgs.append(es)
    sheet = Image.new('RGBA', (len(imgs) * 136, 136), (58, 58, 68, 255))
    for i, img in enumerate(imgs):
        sheet.alpha_composite(Image.fromarray(np.asarray(img, np.uint8), 'RGBA').resize((128, 128), Image.NEAREST), (136 * i + 4, 4))
    sheet.save(out / 'sprites.png')


if __name__ == '__main__':
    preview(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
