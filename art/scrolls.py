"""Class scrolls for ucucraft-skills: a parchment scroll on two wooden rods, sealed in the class's colour.

    python art/scrolls.py <items repo>/src/main/resources/pack [--sheet sheet.png]

Writes only class_scroll_* under pack/assets/ucucraft/ and adds them to pack/files.txt, like cosmetics.py.
items.py rewrites files.txt, so run this again after it. Skills points each scroll at
ucucraft:class_scroll_<class id> (scroll.item-model in its config.yml).
"""
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from inventory import paint, BONE, WOOD, RED, GOLD

# Paper 01234 (BONE), rods and ink abcde (WOOD), seal and ribbon ABCDE (the class).
SCROLL = '''
    .b111111111111b.
    bd333444444333db
    bc222333333222cb
    .b111111111111b.
    ..133333333321..
    ..13bbbbbb3321..
    ..133333333321..
    ..13bbbbbbb321..
    ..133333333321..
    ..13bbbb333321..
    ..133333333321..
    .b11111111CC11b.
    bd3334444CEDB3db
    bc2223333CDCB2cb
    .b11111111BB11b.
    .........B..B...
'''
SEALS = {
    'warrior': RED,
    'hunter': '1f4a1c 2f6b2b 3f8a3a 67b85a a6e08a',
    'thief': '24183a 3f2a63 5b3f8a 8a6abf c3a8ea',
    'blacksmith': '5a2a0c 8a4614 c8691f ef9a3a ffd08a',
    'runesmith': '102f4a 1a4f78 2f8fc8 6cc6ef c8f2ff',
    'fisher': '0c3a3a 14605c 1f8f86 4cc4b4 a8ecdc',
    'traveller': '3a3212 6a5a1e 9c8a2e cdbb52 f2e8a0',
    'cook': '5a1a30 8f2f4c c9506e ee8aa0 ffd0d8',
    'harpooner': '14204e 23398a 3a5cc8 6f94f0 bcd0ff',
    'example': GOLD,
}
NS = 'ucucraft'


def draw(seal):
    img = np.zeros((16, 16, 4), np.uint8)
    paint(img, SCROLL.split(), (BONE, WOOD, seal), 0, 0)
    return img


def export(pack):
    pack = Path(pack)
    files = []
    for cls, seal in SEALS.items():
        id = f'class_scroll_{cls}'
        out = {f'textures/item/{id}.png': None,
               f'models/item/{id}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}},
               f'items/{id}.json': {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}}}
        for rel, data in out.items():
            path = pack / 'assets' / NS / rel
            path.parent.mkdir(parents=True, exist_ok=True)
            if data is None:
                Image.fromarray(draw(seal)).save(path)
            else:
                path.write_text(json.dumps(data, indent=1))
            files.append(f'assets/{NS}/{rel}')
    listing = pack / 'files.txt'
    old = [l for l in listing.read_text().splitlines() if l and not re.search(r'/class_scroll_[a-z_]+\.(png|json)$', l)]
    listing.write_text('\n'.join(old + files) + '\n')
    print(f'{len(SEALS)} class scrolls written to {pack}')


def sheet(path, scale=10):
    imgs = [Image.fromarray(draw(s)).resize((16 * scale, 16 * scale), Image.Resampling.NEAREST) for s in SEALS.values()]
    out = Image.new('RGB', (len(imgs) * (16 * scale + 20) + 20, 16 * scale + 40), '#8b8b8b')
    for i, img in enumerate(imgs):
        out.paste(img, (20 + i * (16 * scale + 20), 20), img)
    out.save(path)


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--sheet' in args:
        k = args.index('--sheet'); sheet(args[k + 1]); del args[k:k + 2]
    if args:
        export(args[0])
