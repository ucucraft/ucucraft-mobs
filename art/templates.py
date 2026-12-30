"""Paper trim templates for ucucraft-skills, drawn like vanilla's armor trim smithing templates: a leaning
stone slab in the template's own colour with a glowing cyan mark for its enchantment.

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

# Face c (lit), a, b (shaded); side e, d; outline f.
SLAB = '''
    ......aab.......
    .....aacaab.....
    .....acaccabd...
    ....bccaaaaabdd.
    ....baaaaaabbeef
    ...eabaaaaaaaeef
    ...ebbabaaaeedf.
    ..ebaaabaaaaddf.
    ..eaabbbbaaeddf.
    .ebeaabbababddf.
    .eebbbbbbbeddf..
    .ebbbbbbbbddf...
    .febbbbebeddf...
    ..ffebbeeddf....
    ....ffebeddf....
    ......fffff.....
'''
MARK = {'+': '9ffcfc', '#': '55dcdc', 'o': '209ab8'}
# Left edge of the 6x7 mark on rows 4 to 10: it leans with the slab.
LEAN = (5, 5, 4, 4, 4, 3, 3)
# Face colour, side colour, mark.
TEMPLATES = {
    'anchor': ('5c6c80', '343c50', '..++.. ..##.. .####. ..##.. #.##.# #o##o# .o##o.'),
    'bramble': ('4f7a3a', '2c4a26', '#...#. .#.#.o ..#+.. o##... ..+#.. .#..#o #....#'),
    'gill': ('8a6f9c', '54406a', '...... .++..# ####o# #o#### ####o# .oo..o ......'),
    'diver': ('b08a48', '6e5228', '.####. #o..o# #.++.# #.++.# #o..o# .####. .o..o.'),
    'current': ('46549a', '2a3060', '.##..# #..##. ...... .++..+ +..++. ...... .oo..o'),
    'rime': ('9ab4c8', '5e7690', '..#... #.+.#. .#+#.. ++++++ .#+#.. #.+.#. ..#...'),
    'wisp': ('4c4038', '2c2420', '..+... ..#..o .##... .#+#.. ##++#. #o+o#. .o##..'),
    'shade': ('3c364e', '221e30', '.####. ##oo## #o..o# #....# #o..o# ##..## #....#'),
    'ram': ('8a6a4a', '50392a', '##..## #.##.# o.++.o ..++.. ..##.. ..##.. ...o..'),
    'scythe': ('7c8088', '484a54', '.+###. +o..## ....#. ...#.. ..#... .#.... o.....'),
    'salvager': ('a8783a', '644420', '...... .####. #o..o# ###+## #.o+.# #....# o####o'),
    'lancer': ('9c4a42', '5a2826', '....++ ...+## ...##. ..o... .o.... o..... ......'),
    'gust': ('a4b0b4', '66747c', '.##... o..#.. ++++.. ...... #####. .....# ...oo.'),
    'prospector': ('6e665c', '3e3836', '..##.. .#++#. #++++# o#++#o .o##o. ..oo.. ......'),
    'recoil': ('9a5a8c', '5e3458', '...... ..#... .#.... ++++++ .#.... ..#... ....oo'),
    'ember': ('7c3a26', '461e18', '...#.. ..##.. .#+#.. .#++#. #+++#. #o++o. .o##..'),
    'volley': ('78884a', '465228', '+.+.+. #.#.#. #.#.#. #.#.#. #.#.#. o.o.o. o.o.o.'),
    'latch': ('5a5a62', '34343c', '..##.. .#..#. .#..#. ++++++ ##oo## ##oo## ######'),
    'undertow': ('3c4a78', '222a4a', '.####. #....# #.++.# #.#..# #.o### #..... .ooo..'),
    'tether': ('a48456', '64492e', '.##... #..#.. #.+#.. .#+.#. ..#..# ..o..# ...oo.'),
    'tempest': ('54506c', '302c42', '...++. ..+#.. .+#... ####+. ..##.. .##... o.....'),
    'angler': ('b07484', '6c4254', '...##. ...##. ...#.. ...#.. #..#.. #o.#.. .o#...'),
    'mariner': ('4a7a64', '28483c', '..+... ..#... ..#... ++#++. ..#... ..#... ..o...'),
}
NS = 'ucucraft'


def rgb(colour, light=1.0):
    return tuple(min(255, round(int(colour[i:i + 2], 16) * light)) for i in (0, 2, 4))


def draw(id):
    face, side, mark = TEMPLATES[id]
    tones = {'c': rgb(face, 1.24), 'a': rgb(face, 1.06), 'b': rgb(face, .84),
             'e': rgb(side, 1.25), 'd': rgb(side), 'f': rgb(side, .62)}
    img = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(SLAB.split()):
        assert len(row) == 16, (id, y)
        for x, c in enumerate(row):
            if c != '.':
                img[y, x] = (*tones[c], 255)
    rows = mark.split()
    assert len(rows) == 7 and all(len(r) == 6 for r in rows), id
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != '.':
                img[4 + y, LEAN[y] + x] = (*rgb(MARK[c]), 255)
    return img


def export(pack):
    pack = Path(pack)
    files = []
    for name in TEMPLATES:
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
    print(f'{len(TEMPLATES)} templates written to {pack}')


def sheet(path, scale=8):
    step = 16 * scale + 12
    out = Image.new('RGB', (8 * step + 12, 3 * step + 12), '#8b8b8b')
    for i, name in enumerate(TEMPLATES):
        img = Image.fromarray(draw(name)).resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
        out.paste(img, (12 + i % 8 * step, 12 + i // 8 * step), img)
    out.save(path)


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--sheet' in args:
        k = args.index('--sheet'); sheet(args[k + 1]); del args[k:k + 2]
    if args:
        export(args[0])
