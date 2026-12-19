"""Country relics for UcucraftItems (docs/RELICS.md): eight trophies a country sets in its shrine.

Registered into items.ITEMS like materials.py, so `python art/items.py <pack>` exports them with the rest.
Each is a small held prop a little grander than a material: an old object of the land it comes from.
"""
from items import item, root, GLASS, EMBER  # noqa: F401
from kit import *  # noqa: F401,F403

g = gradient
SOOTIRON = M(g('#1c1b1f', '#2c2a30', '#3e3b42', '#55515a', '#6e6a74'), 'metal')
CLAY = M(g('#7a3f22', '#9c5530', '#b96d40', '#d08a58', '#e6aa78'), 'stone')
SUN = M(['#f2a81c', '#ffd24a', '#fff0a8'], 'smooth')
CHESTWOOD = M(g('#3e2a18', '#563b22', '#6f4e2e', '#8a643c', '#a67e4f'), 'plank')
SPROUT = M(g('#3f7a2a', '#58a03a', '#7cc44f', '#a8e070'), 'leaf')
IDOLSTONE = M(g('#4a4842', '#5f5c55', '#77736a', '#908b80', '#aaa598'), 'stone')
GOLDEYE = M(['#e6b53c', '#ffe27a'], 'metal')
VERDIGRIS = M(g('#2f5e52', '#3f7d6c', '#56a08a', '#78c0a8', '#a8dcc8'), 'metal', accent=M('#c98a5a', 'metal'), density=.12)
BARNACLE = M(g('#b8b0a0', '#d0c8b8', '#e6e0d2'), 'bone')
BOGGLOW = M(['#7dff9a', '#d4ffd8'], 'smooth')
PALEMETAL = M(g('#8e8b86', '#a8a5a0', '#c2c0bb', '#dbd9d5', '#f0efec'), 'metal')
SMOKE = M(['#d8d6e0', '#f2f0f8'], 'smooth')
ANTLER = M(g('#8a7656', '#a89070', '#c4ad8c', '#dccaaa', '#efe2c8'), 'bone')
LEAVES = M(g('#3d6a2a', '#4f8a36', '#66a848', '#84c45e'), 'leaf')


@item('relic_hearth_ember', 'held')
def _(m):
    """A small iron brazier with a coal that never goes out."""
    b = root(m)
    block(m, b, (0, 0, 0), (6, 1, 6), SOOTIRON, name='foot')
    for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        block(m, b, (x, 1, z), (1, 3, 1), SOOTIRON, name='leg', edge=0)
    block(m, b, (0, 4, 0), (7, 2, 7), SOOTIRON, name='bowl')
    block(m, b, (0, 6, 0), (5, 2, 5), EMBER, name='coal', glow=13)
    block(m, b, (0, 8, 0), (2, 2, 2), M(['#ffd27a', '#fff6d8'], 'smooth'), name='flame', glow=15, edge=0)


@item('relic_sun_urn', 'held')
def _(m):
    """A clay water urn with a sun disc pressed into its belly."""
    b = root(m)
    block(m, b, (0, 0, 0), (4, 1, 4), CLAY, name='foot')
    block(m, b, (0, 1, 0), (7, 6, 7), CLAY, name='belly')
    block(m, b, (0, 7, 0), (5, 1, 5), CLAY, name='shoulder')
    block(m, b, (0, 8, 0), (3, 2, 3), CLAY, name='neck')
    block(m, b, (0, 10, 0), (4, 1, 4), CLAY, name='lip')
    block(m, b, (0, 2.5, -3.6), (3, 3, .4), SUN, name='sun', glow=6, edge=0)
    for x in (-4, 4):
        block(m, b, (x, 4.5, 0), (1, 3, 1.4), CLAY, name='handle', edge=0)


@item('relic_seed_reliquary', 'held')
def _(m):
    """A banded seed box with a green shoot growing through the lid."""
    b = root(m)
    block(m, b, (0, 0, 0), (8, 5, 6), CHESTWOOD, name='box')
    block(m, b, (0, 5, 0), (8.4, 1.4, 6.4), CHESTWOOD, name='lid')
    for x in (-2.6, 2.6):
        block(m, b, (x, 0, 0), (1, 6.6, 6.6), BRASS, name='band', edge=0)
    block(m, b, (0, 6.4, 0), (.8, 4, .8), SPROUT, name='stem', edge=0)
    block(m, b, (1.4, 9.4, 0), (2.4, 1.4, .6), SPROUT, name='leaf', rot=(0, 0, -25), origin=(0, 9.4, 0), edge=0)
    block(m, b, (-1.4, 8.4, 0), (2.4, 1.4, .6), SPROUT, name='leaf', rot=(0, 0, 25), origin=(0, 8.4, 0), edge=0)


@item('relic_prospectors_idol', 'held')
def _(m):
    """A squat stone figure with gold eyes, left by miners who found the veins first."""
    b = root(m)
    block(m, b, (0, 0, 0), (6, 2, 5), IDOLSTONE, name='base')
    block(m, b, (0, 2, 0), (5, 5, 4), IDOLSTONE, name='body')
    block(m, b, (0, 7, 0), (4, 4, 4), IDOLSTONE, name='head')
    for x in (-1, 1):
        block(m, b, (x, 8.6, -2.1), (1, 1, .4), GOLDEYE, name='eye', glow=8, edge=0)
    block(m, b, (0, 3.5, -2.2), (3, 1, .6), GOLDEYE, name='belt', edge=0)
    block(m, b, (0, 11, 0), (3, 1, 3), IDOLSTONE, name='crown')


@item('relic_drowned_bell', 'held')
def _(m):
    """A ship's bell green with age, barnacles on its lip."""
    b = root(m)
    block(m, b, (0, 9, 0), (2, 2, 2), VERDIGRIS, name='crown', edge=0)
    block(m, b, (0, 7, 0), (4, 2, 4), VERDIGRIS, name='shoulder')
    block(m, b, (0, 3, 0), (6, 4, 6), VERDIGRIS, name='waist')
    block(m, b, (0, 1, 0), (8, 2, 8), VERDIGRIS, name='lip')
    block(m, b, (0, 0, 0), (1.4, 1.4, 1.4), SOOTIRON, name='clapper', edge=0)
    for x, z in ((3, -3.4), (-2, -3.6), (3.6, 1), (-3.6, 2)):
        block(m, b, (x, 1.6, z), (1, 1, 1), BARNACLE, name='barnacle', edge=0)


@item('relic_bog_lantern', 'held')
def _(m):
    """A peat-blackened lantern with a marsh light inside."""
    b = root(m)
    block(m, b, (0, 0, 0), (6, 1, 6), SOOTIRON, name='base')
    block(m, b, (0, 1, 0), (4, 6, 4), BOGGLOW, name='light', glow=14, edge=0)
    for x, z in ((-2.5, -2.5), (2.5, -2.5), (-2.5, 2.5), (2.5, 2.5)):
        block(m, b, (x, 1, z), (1, 6, 1), SOOTIRON, name='post', edge=0)
    block(m, b, (0, 7, 0), (6, 1, 6), SOOTIRON, name='roof')
    block(m, b, (0, 8, 0), (3, 1, 3), SOOTIRON, name='cap')
    block(m, b, (0, 9, 0), (1, 3, 1), SOOTIRON, name='ring', edge=0)


@item('relic_pale_censer', 'held')
def _(m):
    """A pale silver censer on a short chain, a thread of smoke rising from it."""
    b = root(m)
    block(m, b, (0, 0, 0), (3, 1, 3), PALEMETAL, name='foot')
    block(m, b, (0, 1, 0), (6, 3, 6), PALEMETAL, name='bowl')
    block(m, b, (0, 4, 0), (5, 2, 5), PALEMETAL, name='dome')
    block(m, b, (0, 6, 0), (2, 1, 2), PALEMETAL, name='knob', edge=0)
    for x in (-2.6, 2.6):
        block(m, b, (x, 6, 0), (.4, 5, .4), PALEMETAL, name='chain', edge=0)
    block(m, b, (0, 11, 0), (5.6, .5, .5), PALEMETAL, name='bar', edge=0)
    block(m, b, (.8, 7, -.6), (1, 3, 1), SMOKE, name='smoke', glow=4, edge=0)


@item('relic_grove_antler', 'held')
def _(m):
    """A shed antler that leafs out every spring."""
    b = root(m)
    block(m, b, (0, 0, 0), (1.6, 8, 1.6), ANTLER, name='beam', rot=(0, 0, -10), origin=(0, 0, 0))
    block(m, b, (1.4, 4, 0), (1.2, 4, 1.2), ANTLER, name='tine', rot=(0, 0, -45), origin=(.8, 4, 0))
    block(m, b, (-.6, 6, 0), (1.2, 4, 1.2), ANTLER, name='tine', rot=(0, 0, 35), origin=(0, 6, 0))
    block(m, b, (2.2, 8, 0), (1, 3, 1), ANTLER, name='tine', rot=(0, 0, -30), origin=(1.4, 8, 0))
    for x, y in ((3.6, 7.4), (-2.4, 9.2), (3.4, 10.6), (.6, 9)):
        block(m, b, (x, y, 0), (2, 1.4, 1.4), LEAVES, name='leaf', edge=0)


# Inventory sprites, hand-drawn at 16 px like inventory.py's: items.py shows them in the inventory while the
# 3D props above serve the hand, the ground and frames.
SOOT = '17161a 2c2a30 45424a 6a6670 9a96a0'
FIRE = '8a2a0c d0501a f07a26 ffa640 ffe08a'
CLAYR = '5e2f18 8a4a28 b0683c d08a58 eab088'
SUNR = 'a8700c e09a1a f6c43e ffe27a fff6d0'
WOODR = '38200e 634021 956332 be8c50 e5bf7a'
GOLDR = '693c12 a16614 d79a22 f6c43e fff199'
LEAFR = '25441b 416420 639132 8cb642 bbd965'
STONER = '3e3c37 5f5c55 77736a 908b80 b0ab9e'
VERDR = '1f4a40 2f6e5e 46917c 6fb89e a8dcc8'
BONER = '736251 a5947e ccbfa0 e7dfc2 fffbec'
BOGR = '2e8a4a 4fc46a 7dff9a b8ffc4 eaffee'
PALER = '6e6b66 9a9792 c2c0bb dbd9d5 f6f5f2'
SMOKER = 'a8a6b0 c6c4d0 dcdae6 eeecf6 ffffff'

SPRITES = {
    'relic_hearth_ember': ('''
        ......e...... .....ede..... .....dcd..... ...bcdedcb... ..abccdccba..
        .23333333332. .12222222221. ..111111111.. ...0.....0... ...1.....1...
        ..11.....11.. .22222222222. .00000000000.
    ''', SOOT, FIRE),
    'relic_sun_urn': ('''
        ..2333332.. ...12321... ...12221... ..1233321.. .123333321. 2123cdc3212
        212cdedc212 2123cdc3212 .122333221. ..1222221.. ...11111... ..1233321.. ..0000000..
    ''', CLAYR, SUNR),
    'relic_seed_reliquary': ('''
        .......D..... ......DEC.... ....DC.B..... .....CBB..... .......B.....
        1333d33333d33 1222c22222c22 0111b11111b11 1232c32323c32 1323c23232c23
        1232c32323c32 1222c22222c22 0000b00000b00
    ''', WOODR, GOLDR, LEAFR),
    'relic_prospectors_idol': ('''
        ...2332... ..233332.. ..3e33e3.. ..233332.. ..122221.. ...1111... .12333321.
        1233333321 12cdddddc1 1223333221 1222222221 .11222211. 2333333332 1111111111 0000000000
    ''', STONER, GOLDR),
    'relic_drowned_bell': ('''
        .....11..... ....1..1.... ....2332.... ...234432... ...234432... ..12344321..
        ..12343321.. .1234433d21. .1233343321. 1d22333322c1 122222222221 ....0110.... .....00.....
    ''', VERDR, BONER),
    'relic_bog_lantern': ('''
        ....11.... ...1..1... ....22.... ..233332.. .12222221. .1bcddcb1. .1cdeedc1.
        .1cdeedc1. .1cdeedc1. .1bcddcb1. .12222221. 1233333321 0111111110
    ''', SOOT, BOGR),
    'relic_pale_censer': ('''
        .2333333332. .2........2. .1...c....1. .2..cd....2. .1...dc...1. .2...c....2.
        .1..2332..1. ...234432... ..12344321.. .1233333321. .1222222221. ..11222211..
        ....1221.... ...122221... ...000000...
    ''', PALER, SMOKER),
    'relic_grove_antler': ('''
        bc.......cb.. dcb.....bcd.. .b3.....3b... ..3.....3.... ..33...33..cb .3.3..3.3.bdc
        .2..3.3...3b. ....333...3.. .....32..32.. .....3233.... ......32..... ......32.....
        .....321..... ....2210..... ....1100.....
    ''', BONER, LEAFR),
}

try:
    import inventory
    for _id, (_grid, *_ramps) in SPRITES.items():
        if _id not in inventory.ICONS:
            inventory.icon(_id, _grid, *_ramps)
except ImportError:  # an items.py from before the hand-drawn sprites renders its own icons
    pass
