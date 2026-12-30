"""Paper trim templates for ucucraft-skills: a parchment pattern with a coloured emblem for each enchantment.

    python art/templates.py <items repo>/src/main/resources/pack [--sheet sheet.png]

Writes only template_* under pack/assets/ucucraft/ and adds them to pack/files.txt, like scrolls.py.
items.py rewrites files.txt, so run this again after it. Skills points each paper template at
ucucraft:template_<pattern> (runes/ItemLooks), for the patterns in enchanting.table-patterns of its config.yml.
"""
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from inventory import paint, BONE, WOOD

# Paper 01234 (BONE), pins abcde (WOOD), frame ABCDE (the emblem's colour). The emblem goes in the 8x8 middle.
SHEET = '''
    ................
    .1111111111111..
    .1BCCCCCCCCCB10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1C333333333C10.
    .1BCCCCCCCCCB10.
    .11111111111110.
    ..0000000000000.
    ................
'''
# 9x9 emblems; # is the dark line, + the bright fill.
EMBLEMS = {
    'anchor': ('1c2430 34465a 4f6a86 7f9cb8 b8cee0', '...###... ...#.#... ...###... .#######. ....#.... #...#...# ##..#..## .##.#.##. ..#####..'),
    'bramble': ('16320f 2a5a1c 3f8a2a 6cb84a a8e080', '#......#. .#.++.#.. ..#..#..+ .+.##..#. ...##.#.. +.#..#... .#..+.#.. #......#. .+.....+#'),
    'gill': ('0c3a4a 145c74 1f8aa8 4cbcd6 a8ecf6', '......... ..####..# .#++++#.# #+#+++### #+++#+++# #+++#+### .#++++#.# ..####..# .........'),
    'diver': ('3a2a0c 6a4c14 a87a1f dcae4a f6e0a0', '..#####.. .#+++++#. #+#####+# #+#+++#+# #+#+++#+# #+#####+# .#+++++#. ..#####.. .##...##.'),
    'current': ('0f2a5a 1a4690 2f6ed0 6ca4f0 c0dcff', '......... .##...##. #..#.#..# ....#.... .##...##. #..#.#..# ....#.... .##...##. #..#.#..#'),
    'rime': ('1f5a78 3488ac 58b4d8 98dcf4 e0f8ff', '....#.... .#.###.#. ..#.#.#.. .#.###.#. ######### .#.###.#. ..#.#.#.. .#.###.#. ....#....'),
    'wisp': ('0a3c40 10666a 1fa0a0 58d8d0 c0fff4', '....#.... ...##.... ..#+#..#. ..#++#.#. .#+++##.. .#+++++#. .#+#+#+#. ..#+++#.. ...###...'),
    'shade': ('18142a 2c2448 463a70 6c5ea0 a89cd8', '...###... ..#####.. .###+###. .##+++##. .##+++##. .###+###. .#######. #########. ##.###.##'),
    'ram': ('3c2a1a 64482c 946c42 c49a66 ecd0a0', '.##...##. #..#.#..# #.#####.# #.##+##.# .##+++##. ...+++... ...#+#... ...###... ....#....'),
    'scythe': ('2a2e34 464e58 6c7884 a0aeba dce6ec', '.######.. #++++++#. .####++#. ....##+#. ...##.##. ..##...#. .##...... ##....... #........'),
    'salvager': ('3c2408 6c4210 a86a1c dca03c ffdc88', '.#######. #+++++++# #+++++++# ######### #+++#+++# #++###++# #+++#+++# #+++++++# #########'),
    'lancer': ('5a1414 8c2020 c43434 ec6c5c ffb8a4', '......### .....#++# ....#+++# ....#++#. ...###... ..##..... .##...... ##....... #........'),
    'gust': ('2c4a58 4a7486 74a4b6 a8d0dc e4f6fa', '...###... ..#...#.. ......#.. #######.. ......... ########. ........# ..####..# ......##.'),
    'prospector': ('0c3c3c 146464 1fa09c 50d8cc b8fff4', '......... ..#####.. .#+#+#+#. #++#+#++# ######### .#+#+#+#. ..#+#+#.. ...#+#... ....#....'),
    'recoil': ('4a1a40 762c66 a84694 d87cc4 f8c0ec', '....#.... ...##.... ..#+##### .#+++++++ #++++++++ .#+++++++ ..#+##### ...##.... ....#....'),
    'ember': ('5a1a04 98340a dc6414 f8a038 ffe08c', '....#.... ....##... ...#+#... ..#++##.. .#+++++#. #++#+++#. #+#+#++#. .#+++++#. ..#####..'),
    'volley': ('2c3c10 4a641c 749a2e a8cc58 e0f4a4', '#...#...# ##.###.## #...#...# #...#...# #...#...# #...#...# #...#...# +...+...+ +...+...+'),
    'latch': ('2e2e30 4e4e52 7a7a80 acacb4 e4e4ea', '..#####.. .#.....#. .#.....#. ######### #+++++++# #+++#+++# #+++#+++# #+++++++# #########'),
    'undertow': ('0c2450 143c84 2060c0 5894ec b0d4ff', '..#####.. .#.....#. #..###..# #.#...#.# #.#.#.#.# #.#..##.# #..#...#. .#..###.. ..##.....'),
    'tether': ('4a3014 785024 a87a3c d4aa68 f4dca8', '.###..... #+++#.... #+#+#.... #++####.. .###+++#. ..#+#.#+# ..#++++#. ...####.. .........'),
    'tempest': ('50400a 8c7010 d0a818 f4d848 fff8b0', '....####. ...#++#.. ..#++#... .#++####. .#####+#. ...#++#.. ..#+#.... ..##..... ..#......'),
    'angler': ('40242c 703c4c a85c74 dc90a4 ffd0dc', '...###... ...#.#... ...###... ....#.... ....#...# ....#..## ....#...# .#..#..#. ..####...'),
    'mariner': ('0c3a2c 14604a 209470 54c8a0 b8f4dc', '....#.... ...#+#... ...#+#... .###+###. #+++#+++# .###+###. ...#+#... ...#+#... ....#....'),
}
NS = 'ucucraft'


def draw(id):
    colours, emblem = EMBLEMS[id]
    rows = [(r + '.' * 9)[:9] for r in emblem.split()]
    assert len(rows) == 9, id
    img = np.zeros((16, 16, 4), np.uint8)
    paint(img, SHEET.split(), (BONE, WOOD, colours), 0, 0)
    shades = [[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in colours.split()]
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c in '#+':
                img[3 + y, 3 + x] = (*shades[1 if c == '#' else 3], 255)
    return img


def export(pack):
    pack = Path(pack)
    files = []
    for name in EMBLEMS:
        id = f'template_{name}'
        out = {f'textures/item/{id}.png': None,
               f'models/item/{id}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}},
               f'items/{id}.json': {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}}}
        for rel, data in out.items():
            path = pack / 'assets' / NS / rel
            path.parent.mkdir(parents=True, exist_ok=True)
            if data is None:
                Image.fromarray(draw(name)).save(path)
            else:
                path.write_text(json.dumps(data, indent=1))
            files.append(f'assets/{NS}/{rel}')
    listing = pack / 'files.txt'
    old = [l for l in listing.read_text().splitlines() if l and not re.search(r'/template_[a-z_]+\.(png|json)$', l)]
    listing.write_text('\n'.join(old + files) + '\n')
    print(f'{len(EMBLEMS)} templates written to {pack}')


def sheet(path, scale=8):
    step = 16 * scale + 12
    out = Image.new('RGB', (8 * step + 12, 3 * step + 12), '#8b8b8b')
    for i, name in enumerate(EMBLEMS):
        img = Image.fromarray(draw(name)).resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
        out.paste(img, (12 + i % 8 * step, 12 + i // 8 * step), img)
    out.save(path)


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--sheet' in args:
        k = args.index('--sheet'); sheet(args[k + 1]); del args[k:k + 2]
    if args:
        export(args[0])
