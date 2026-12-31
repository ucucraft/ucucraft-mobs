"""Tools crafted from mob drops, as 16px sprites for UcucraftItems.

    python art/gadgets.py <items repo>/src/main/resources/pack [--sheet sheet.png]

Writes only its own ids under pack/assets/ucucraft/ and adds them to pack/files.txt, like templates.py.
items.py rewrites files.txt, so run this again after it.
"""
import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

import inventory
from inventory import BONE, GOLD, IRON, WOOD, icon

SPRITES = {}
HANDHELD = {'venom_dagger', 'golem_gauntlet', 'bloom_staff', 'war_banner'}


def draw(name, grid, *ramps):
    icon(name, grid, *ramps, dest=SPRITES)


draw('venom_dagger', '''
    ............11. ...........1341 ..........134c1 .........134cd1
    ........134cb1. .......134cb1.. ......134cb1... .....134cb1.... .B..134bb1.....
    .BC134b11...... ..BCD11........ ..ABCB......... .ABCAAB........ ABCA..A........ BCA............ AB.............
     ''', IRON, '1f4a12 3a7d1c 66b42a a2e04a e2ff9a', WOOD)
draw('golem_gauntlet', '''
    ....00000000.... ...0233323320... ..023443234420.. ..023443234420.. ..012332123320..
    .0122222222210.. 0123333333332100 0123bdddb3333210 0123dcecd3332210 0123bdddb3322100
    .012333333221... ..0122222221.... ...0AABBAA0..... ...0BCDDCB0..... ...0ABCCBA0..... ....000000......
     ''', '2a2c30 4a4e55 6d737b 979da3 c4c9cc', '7a2410 b8441a f07a2a ffb45a fff0b0', GOLD)
draw('gale_horn', '''
    ...........000.. ..........02340. .........0234410 .........0b34c10 .........0b3cc10
    ........0bb33210 .00....00bbc310. 0dd0..022bc3210. 0cdd0023333210.. .0cbb23332210... ..0ab3322100....
    ...0a221100..... ....0000........ ..a.....b...... ...bbb..aab.... ......bb...b...
     ''', BONE, '2f6f86 5aa7bd 93d6e2 c9f2f5 ffffff')
draw('frost_lantern', '''
    ......0000...... .....03..30..... .....0....0..... ....00000000.... ...0233333320...
    ...0111111110... ...0bcccccb0.... ...0bcdedcb0.... ...0bdeeedb0.... ...0bdeeedb0....
    ...0bcdedcb0.... ...0bcccccb0.... ...0111111110... ...0233333320... ....00000000.... ................
     ''', IRON, '2c5f95 4a90c8 86c8ee bfeaff ffffff')
draw('ember_charm', '''
    .....00..00..... ....0.0000.0.... ...0........0... ...0........0... ....0......0.... .....0.00.0.....
    ......0340...... .....0aabb0..... ....0abccba0.... ....0bcddcb0.... ....0bdeedb0.... ....0bdeedb0....
    ....0bcddcb0.... .....0bccb0..... ......0bb0...... .......00.......
     ''', GOLD, '641408 a82a0c e0561a ff9a34 fff0a0')
draw('tide_pearl', '''
    ................ .....aaaaaa..... ...aabbbbbbaa... ..aabccccbbbaa.. ..abcdddcccbba..
    .abcdeedcccbbaa. .abcdeedccccbba. .abcddddccccbba. .abccddccccbbaa. .aabcccccccbba.. ..aabbccccbbaa..
    .0.aabbbbbbaa.0. 0230aaaaaaaa0320 .02300....00320. ..023333333320.. ...0000000000...
     ''', '7a5a3c a5835a c9ab7c e6cfa4 fff4d6', '0c3a5c 15688a 23a0b0 66dccd e6fff6')
draw('miners_lamp', '''
    .......00....... ......0330...... .....00..00..... ....0233332..... ....02222220.... ...0011111100...
    ...0abccccba0... ...0bcdeedcb0... ...0cdeeeedc0... ...0cdeeeedc0... ...0bcdeedcb0... ...0abccccba0...
    ...0011111100... ..023333333320.. ..012222222210.. ...0000000000...
     ''', '4a2c10 7a4a1a b0742a dba24a ffd98a', '6a5a10 b89a1a e8cf3a fff07a ffffe0')
draw('bloom_staff', '''
    ..........bb..bb .........bcdbbcd .........bdceecb ..........bceeb. .........bcdeecb
    .........bdcbbdb ........1.bb.bb. .......121...... ......121.CB.... .....121BCDC....
    ....121..CB..... .BC121.......... BCD21........... .B121........... .121............ .11.............
     ''', WOOD, '7a1f4a b8407a f08ab8 ffd0e4 ffe27a', '25441b 416420 639132 8cb642 bbd965')
draw('war_banner', '''
    ..1............. .131bbbbbbbbbb.. .121bcccccccccb. .121bccBBBBcccb. .121bcBCDDCBccb. .121bcBDEEDBccb.
    .121bcBDEEDBccb. .121bcBCDDCBccb. .121bccBBBBcccb. .121bcccccccccb. .121bcbccbccbcb. .121.b.bb.bb.b..
    .121............ .121............ .121............ .11.............
     ''', WOOD, '3c0a10 6a1018 a81c24 d23a34 f07a5a', GOLD)
draw('border_stone', '''
    .....000000..... ....02344320.... ...0234444320... ...0233bb3320... ...023bddb320... ...023dccd320...
    ...023bddb320... ...0233bb3320... ...0223333210... ...0223332210... ...0122322210... ...0122222110...
    ..001222221100.. .0A0111111110A0. .ABAA000000AABA. ..AAABBBBBBAAA..
     ''', '26282c 4c5058 747a82 9ea4a8 c6cbcc', '8a5a12 d79a22 ffd65a fff6b8 ffffff', '25441b 416420 639132 8cb642 bbd965')
draw('path_charter', '''
    ................ ..0000000000.... .02344444443200. .03443333444430.. .04311144111430.
    .0444444444440.. .04311111114430. .0444444444440.. .04311411114430. .04444444444430.
    .0344444bb4430.. .02344bbccbb320. ..0000bcddcb00.. .......bccb..... ......bb..bb.... ......b....b....
     ''',
     BONE, '4a1a6a 7a2fa8 b85ae0 e6b0ff ffffff')


def main():
    root = Path(sys.argv[1])
    base = root / 'assets/ucucraft'
    listing = root / 'files.txt'
    names = listing.read_text().splitlines()
    for id, pixels in SPRITES.items():
        out = io.BytesIO()
        Image.fromarray(pixels).save(out, 'PNG')
        parent = 'handheld' if id in HANDHELD else 'generated'
        for rel, data in {
            f'textures/item/{id}.png': out.getvalue(),
            f'models/item/{id}.json': {'parent': f'minecraft:item/{parent}', 'textures': {'layer0': f'ucucraft:item/{id}'}},
            f'items/{id}.json': {'model': {'type': 'minecraft:model', 'model': f'ucucraft:item/{id}'}},
        }.items():
            path = base / rel
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data if isinstance(data, bytes) else json.dumps(data, indent=1).encode())
            if f'assets/ucucraft/{rel}' not in names:
                names.append(f'assets/ucucraft/{rel}')
    listing.write_text('\n'.join(names) + '\n')
    if '--sheet' in sys.argv:
        inventory.ICONS, inventory.FISHING = SPRITES, {}
        inventory.preview(sys.argv[sys.argv.index('--sheet') + 1], columns=6)
    print(len(SPRITES), 'gadgets written')


if __name__ == '__main__':
    main()
