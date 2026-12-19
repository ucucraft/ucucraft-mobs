"""The rave crab, and two more war band mobs for every land: fighters, archers, hunters, brutes and
creepers in the land's own colours, so bands differ from one attack to the next."""
from kit import *
from bodies import crab
from mobs_a import PEAT, REED, drowned, quiver
from mobs_b import DEEPICE, FROSTBONE, JUNGLE, KELP, PARKA, SEASKIN, TERRA, snowcap, stray_rags
from mobs_c import AMETHYST, CALCITE, DRIFT, NET, PALEMOSS, PALEWOOD, REDCAP, STORMSAND, SUNCLOTH, TAR
from mobs_g import helmet


def blade(m, arm, mat, x, length=9, grip=DARKLEATHER):
    """A sword or cleaver held point down, so a swing brings it over."""
    block(m, arm, (x, 4.4, 0), (1, 2, 1), grip, name='grip', edge=0)
    block(m, arm, (x, 4.4 - length, 0), (1.2, length, 2.4), mat, name='blade', edge=0)


def polearm(m, arm, shaft, head, x, prongs=1, wide=False):
    """A pitchfork, spear or halberd carried forward along the arm."""
    block(m, arm, (x, 11.6, -3), (1, 1, 16), shaft, name='shaft', edge=0)
    for i in range(prongs):
        dx = (i - (prongs - 1) / 2) * 1.6
        block(m, arm, (x + dx, 11.6, -12.6), (.8, .8, 4), head, name='prong', edge=0)
    if wide:
        block(m, arm, (x, 10, -11.6), (1, 4, 3), head, name='axe')


def shield(m, mat, rim, emblem=None, colors=None, size=(1, 8, 7)):
    """A round-ish shield on the left forearm."""
    n = m.loose('shield', (-6, 10, 0), 'arm_l', (0, 0, 0))
    block(m, n, (-8, 3, 0), size, mat, name='shield')
    block(m, n, (-8.2, 2.6, 0), (size[0] + .2, size[1] + .8, size[2] + .8), rim, inflate=-.3, name='rim', edge=0)
    if emblem:
        img = sprite(emblem, colors)
        h, w = img.shape[:2]
        m.plane(n, (-8.8, 3 + (size[1] - h) / 2, -w / 2), (w, h), img, axis='x', name='emblem')


# ------------------------------------------------------------ the rave
@mob('Rave Crab')
def _(m):
    crab(m, M(gradient('#2b1d4f', '#5a2a8f', '#9b34c4', '#ff4fd8'), 'shell', 1.3), M('#3a2a5c', 'shell'), '#5ffbf1',
         claws=M(gradient('#0f8fa8', '#13c8d8', '#5ffbf1'), 'shell', 1.2))
    # Shades over both eye stalks.
    block(m, 'hi_head', (0, 15.4, -5.5), (8, 1.4, .6), M(['#14121a', '#2a2633'], 'smooth'), name='shades', edge=0)
    # A glow stick in each claw, and a mirror ball on the back.
    for k, s, c, x, top in ((1, 'r', '#7dff5a', 8, 12.4), (-1, 'l', '#ff4fd8', -7.6, 11.4)):
        block(m, 'claw_' + s, (x, top, -8.6), (1, 6, 1), M([c, shift(c, .2)], 'smooth'), glow=15, name='glowstick', edge=0)
    block(m, 'rear', (0, 12.5, 2), (4, 4, 4), M(gradient('#8a93a8', '#c9d2e2', '#ffffff'), 'crystal'), glow=11, name='mirrorball')
    block(m, 'rear', (0, 16.5, 2), (.6, 2, .6), IRON, name='hook', edge=0)
    for x, z, c in ((-5, -1, '#5ffbf1'), (5, 0, '#ff4fd8'), (-3, 5, '#ffe24a'), (4, 6, '#7dff5a')):
        block(m, 'rear', (x, 12.5, z), (1.4, .6, 1.4), M([c, c], 'smooth'), glow=12, name='light', edge=0)


# ------------------------------------------------------------ Heartland
@mob('Threshing Brute', arm_r=40)
def _(m):
    zombie(m, M('#8a9a55'), M('#9e663d', 'cloth'), M('#5a4630', 'cloth'), shoe=LEATHER, sleeve=4, glow='#fff5aa')
    brim(m, STRAW, M('#ebbe59', 'cloth'), 12, (8, 3, 8), 6.4)
    straps(m, ROPE, cross=True)
    # A threshing flail: a pole with a swinging club.
    block(m, 'arm_r', (6, 4, 0), (1, 8, 1), OAK, name='flail', edge=0)
    n = m.loose('swingle', (6, 4, 0), 'arm_r', (24, 0, 0), beats=2)
    block(m, n, (6, -1, 0), (2, 5, 2), DARKOAK, name='club')


@mob('Hedgerow Archer')
def _(m):
    skeleton(m, M('#d8cfb0', 'bone'), wear=M('#9e663d', 'cloth'), glow='#fff5aa', bowmat=OAK, grip=LEATHER)
    hood(m, M('#5a7a34', 'leaf'), 7)
    mantle(m, LEAF, 4, 2)
    for x, y, z in ((-4, 22, -2), (4, 21, 1), (0, 33, 2)):
        tuft(m, 'body' if y < 24 else 'hi_head', (x, y, z), LEAF, 5, 4, 30)
    flower(m, 'hi_head', (2, 32, -2), 'poppy', '#d23c2c', yaw=20)
    quiver(m)


# ------------------------------------------------------------ Westwood
@mob('Thornback Prowler')
def _(m):
    spider(m, M('#4a3a26', 'bark'), back=M('#53402d', 'bark'), leg=M('#3e3020', 'bark'), eye='#dcf071', eye2='#f4ffb8', knee=MOSS)
    shell(m, 'rear', (-5, 5, 3), (10, 8, 12), MOSS, 3, 1.6, .5, .4, name='moss')
    spikes(m, 'rear', M('#6b5a3a', 'bark'), [(-3, 13, 5, -20, 15), (2, 13, 7, -10, -15), (-1, 13, 10, 10, 10), (3, 13, 12, 20, -10), (0, 13, 4, -25, 0)], (1, 4, 1))
    toadstool(m, 'rear', (-2.6, 13.2, 12), M('#b3382e'), MUSHSTEM, 3, 1)


@mob('Bark Brawler', arm_r=20, arm_l=20)
def _(m):
    zombie(m, M('#6a7a4a'), M('#53402d', 'cloth'), M('#3a2c1e', 'cloth'), shoe=M('#4a3a26', 'bark'), sleeve=3, glow='#dcf071')
    shell(m, 'body', (-4, 12, -2), (8, 12, 4), M('#5d4a32', 'bark'), 4, 2, .6, .4, up=True, name='bark')
    gloves(m, M('#5d4a32', 'bark'), 4, .5)
    antlers(m, M('#5d4a32', 'bark'), None, 2, 4, 1, moss=MOSS)
    vines(m, 'body', LEAF, [(3, 15, -2.6, 0), (-3, 13, 2.6, 0)], 5, 3)


# ------------------------------------------------------------ Silverbirch
@mob('Birchbone Archer')
def _(m):
    skeleton(m, M('#e2dbc4', 'bone'), wear=M('#53554b', 'cloth'), glow='#ffb940', bowmat=BIRCH, grip=DARKLEATHER)
    mask(m, BIRCH, "........\n.kk..kk.\n........\n...kk...", dict(k='#2f2c2a'), (8, 4), 2)
    mantle(m, M('#53554b', 'cloth'), 4, 1.4)
    quiver(m, BIRCH, '#ffb940')


@mob('Whitebark Lancer', arm_r=70)
def _(m):
    zombie(m, BIRCH, M('#e2dbc4', 'cloth'), M('#53554b', 'cloth'), shoe=DARKLEATHER, sleeve=7, glow='#ffb940', face=WOOD_FACE, eye='#3b2c20', pale=False)
    helmet(m, M('#d8d0bc', 'metal'), lamp=False)
    polearm(m, 'arm_r', BIRCH, IRON, 6)
    cape(m, M('#53554b', 'cloth'), 12, trim='#ffb940')


# ------------------------------------------------------------ Stormcrown
@mob('Thunderhead Brute', arm_r=30, arm_l=30)
def _(m):
    zombie(m, M('#7a8494'), M('#596478', 'cloth'), M('#3c4452', 'cloth'), shoe=SLATE, sleeve=6, glow='#b4faff')
    pauldrons(m, SLATE, (6, 3, 6), spike=M('#b4faff', 'smooth'))
    block(m, 'hi_head', (0, 32, 0), (6, 2, 6), STONE, name='crag')
    for x in (-2, 2):
        block(m, 'hi_head', (x, 34, 0), (1, 4, 1), M(['#b4faff', '#ffffff'], 'smooth'), glow=12, name='spark', edge=0)
    gloves(m, SLATE, 4, .6)


@mob('Gale Skirmisher')
def _(m):
    skeleton(m, M('#c9ced6', 'bone'), wear=M('#a6b2bb', 'cloth'), glow='#b4faff', bowmat=SPRUCE)
    hood(m, M('#596478', 'cloth'), 7, peak=True)
    cape(m, M('#a6b2bb', 'cloth'), 15, jag=2.6)
    feathers(m, 'hi_head', (0, 32, 2), '#e8f0f6', 3, 7, tip='#596478')
    quiver(m, M('#596478', 'cloth'))


# ------------------------------------------------------------ Blackmere
@mob('Bog Lurker', reach=60)
def _(m):
    zombie(m, M('#5e6a3c', accent=PEAT, density=.2), M('#504c32', 'cloth'), M('#3e3a26', 'cloth'), shoe=PEAT, sleeve=8, glow='#c4f397')
    shell(m, 'hi_head', (-4, 24, -4), (8, 8, 8), PEAT, 3, 1.6, .5, .5, name='mud')
    for x in (-2, 2):
        tuft(m, 'hi_head', (x, 32, 0), REED, 4, 6, 0)
    cape(m, M('#41592c', 'moss'), 14, jag=2.6)


@mob('Reedbow Poacher')
def _(m):
    skeleton(m, M('#b5b08a', 'bone'), wear=M('#504c32', 'cloth'), glow='#c4f397', bowmat=REED)
    brim(m, M('#3e3a26', 'cloth'), M('#819345', 'cloth'), 13, (8, 3, 8), 6.4)
    mantle(m, REED, 4, 2)
    quiver(m, M('#504c32', 'cloth'), '#c4f397')


# ------------------------------------------------------------ Glacier
@mob('Icecleaver', arm_r=50)
def _(m):
    zombie(m, M('#8aa8c0'), M('#5584af', 'cloth'), M('#3a5a7a', 'cloth'), shoe=ICE, sleeve=6, glow='#e7ffff')
    pauldrons(m, ICE, (6, 3, 6))
    crystals(m, 'body', (0, 24.4, 3), DEEPICE, 3, 4, 2)
    blade(m, 'arm_r', DEEPICE, 6, 10)
    snowcap(m, 1.4, .6)


@mob('Frostfang Stalker')
def _(m):
    spider(m, M('#c1edfc', 'fur'), back=M('#e7ffff', 'fur'), leg=M('#8ab8d8', 'fur'), eye='#5584af', eye2='#e7ffff', knee=ICE)
    icicles(m, 'rear', ICE, [(-3, 5, 6, 3), (3, 5, 8, 4), (0, 5, 11, 3), (-2, 5, 13, 2)])
    shell(m, 'rear', (-5, 5, 3), (10, 8, 12), SNOW, 2, 1.4, .4, .4, name='snow')


# ------------------------------------------------------------ Snowpine
@mob('Pine Marauder', arm_r=40)
def _(m):
    zombie(m, M('#7a9a8a'), PARKA, M('#253f40', 'cloth'), shoe=DARKLEATHER, sleeve=9, glow='#ffac53')
    hood(m, M('#5a4a3a', 'fur'), 6)
    blade(m, 'arm_r', IRON, 6, 6)
    block(m, 'arm_r', (6, -2.6, -1.6), (1, 3, 3), IRON, name='axe')
    shield(m, SPRUCE, DARKIRON, "o.o\n.o.\no.o", dict(o='#ffac53'))


@mob('Snowblind Hunter')
def _(m):
    skeleton(m, FROSTBONE, glow='#ffac53', bowmat=SPRUCE)
    stray_rags(m, M('#86a895', 'cloth'))
    visor(m, M('#4a3a2c', 'plank'), '#ffac53', 3, 4, DARKLEATHER, 2)
    mantle(m, M('#b8a080', 'fur'), 5, 2)
    quiver(m, M('#4b3a2c', 'fur'))


# ------------------------------------------------------------ Shiverfjord
@mob('Fjord Reaver', arm_r=40)
def _(m):
    drowned(m, SEASKIN, M('#244565', 'cloth'), KELP, eye='#d9fbff', sleeve=6, hem=8)
    helmet(m, IRON, lamp=False)
    horns(m, HORN, BONE, 'ox', y=5, spread=4)
    blade(m, 'arm_r', IRON, 6, 6)
    block(m, 'arm_r', (6, -2.6, -1.6), (1, 4, 3), IRON, name='axe')
    shield(m, DRIFT, IRON, "b.b\nbbb\nb.b", dict(b='#61baba'))


@mob('Skerry Bowman')
def _(m):
    skeleton(m, FROSTBONE, glow='#d9fbff', bowmat=DRIFT)
    stray_rags(m, M('#61baba', 'cloth'))
    hood(m, M('#244565', 'cloth'), 7)
    barnacles(m, 'body', [(2, 20, -2.4), (-3, 16, 2.4)])
    quiver(m, M('#244565', 'cloth'), '#d9fbff')


# ------------------------------------------------------------ Dunesea
@mob('Dune Raider', arm_r=60)
def _(m):
    zombie(m, M('#b89a66'), SUNCLOTH, M('#7a5a3c', 'cloth'), shoe=LEATHER, sleeve=10, glow='#76ffe7')
    hood(m, M('#c38340', 'cloth'), 6)
    mask(m, M('#f3cf83', 'cloth'), "........\n........\nkkkkkkkk", dict(k='#c38340'), (8, 3), 0)
    blade(m, 'arm_r', IRON, 6, 8)
    belt(m, M('#76ffe7', 'cloth'))


@mob('Sunbleached Bowman')
def _(m):
    skeleton(m, M('#efe2c2', 'bone'), wear=M('#f3cf83', 'cloth'), glow='#76ffe7', bowmat=M('#a06a2c', 'plank'))
    shell(m, 'hi_head', (-4, 29.4, -4), (8, 3.6, 8), M('#e8d6a8', 'cloth'), 3.6, 0, .9, .3, name='turban')
    mantle(m, STORMSAND, 4, 1.6)
    quiver(m, M('#c38340', 'cloth'), '#76ffe7')


# ------------------------------------------------------------ Aurum
@mob('Rustblade Bandit', arm_r=60)
def _(m):
    zombie(m, RUST, M('#8d3528', 'cloth'), M('#5a2a20', 'cloth'), shoe=LEATHER, sleeve=8, glow='#fff47a')
    brim(m, M('#5a3a26', 'cloth'), M('#e59947', 'cloth'), 13, (8, 3, 8), 6.4, droop=False)
    mask(m, M('#e59947', 'cloth'), "........\n........\nkkkkkkkk\n.kkkkkk.", dict(k='#8d3528'), (8, 4), 0)
    blade(m, 'arm_r', COPPER, 6, 8)
    straps(m, LEATHER, '#e59947')


@mob('Kiln Bombardier')
def _(m):
    creeper(m, M(gradient('#6a2a1c', '#8d3528', '#b4502c', '#e59947'), 'fur', 1.1), feet=TERRA, glow='#fff47a', pupil='#ffb04a')
    block(m, 'hi_head', (0, 26, 0), (6, 2, 6), TERRA, name='lid')
    block(m, 'hi_head', (0, 28, 0), (2, 3, 2), M('#3a2a22', 'plank'), name='fuse', edge=0)
    block(m, 'hi_head', (0, 31, 0), (1, 1, 1), M(['#fff47a', '#ffffff'], 'smooth'), glow=15, name='spark', edge=0)
    for y in (8, 14):
        block(m, 'body', (0, y, 0), (8.6, 1, 4.6), M('#3a2a22', 'metal'), name='band', edge=0)


# ------------------------------------------------------------ Verdhollow
@mob('Vine Strangler', reach=70)
def _(m):
    zombie(m, M('#5a8a4a'), M('#22604c', 'cloth'), M('#1a4a3a', 'cloth'), shoe=LEAF, sleeve=4, glow='#ffea6f')
    vines(m, 'body', JUNGLE, [(4, 15, -2.6, 0), (-4, 14, -2.6, 0), (0, 12, 2.6, 0), (3, 10, 2.6, 0)], 8, 3)
    for k, c in ((-1, '#e2402c'), (1, '#f2c32c')):
        flower(m, 'hi_head', (k * 2.6, 32, 0), 'orchid', c, yaw=30 * k)
    mantle(m, LEAF, 5, 2.4)


@mob('Dartfrog Skulker')
def _(m):
    spider(m, M(gradient('#0f3a6a', '#1e5aa8', '#3a8fd8'), 'smooth', 1.2), back=M(gradient('#e2402c', '#f2c32c'), 'smooth', 1.3),
           leg=M('#14121a', 'smooth'), eye='#ffea6f', eye2='#ffffff', knee=M('#f2c32c', 'smooth'))
    scatter_cubes(m, 'rear', M(['#14121a', '#14121a'], 'smooth'), [(-3, 13, 5), (2, 13, 8), (-1, 13, 11), (3, 13, 13)], (2, 1, 2))


# ------------------------------------------------------------ Wreckers
@mob('Wreck Picker', arm_r=50)
def _(m):
    drowned(m, SEASKIN, M('#22586a', 'cloth'), KELP, eye='#87ffe5', sleeve=5)
    block(m, 'hi_head', (0, 31, 0), (9, 2, 9), TAR, name='hat')
    block(m, 'hi_head', (0, 33, 0), (6, 2, 6), TAR, name='hat')
    shell(m, 'body', (-4, 12, -2), (8, 12, 4), NET, 4, 2, .5, .4, holes=.3, name='net')
    block(m, 'arm_r', (6, 6, -1), (1, 8, 1), DRIFT, name='gaff', edge=0)
    block(m, 'arm_r', (6, -2, -2), (1, 1, 3), IRON, name='hook', edge=0)


@mob('Saltbow Scavenger')
def _(m):
    skeleton(m, M('#a8b8a0', 'bone', accent='#4a6a4a', density=.2), wear=M('#b08549', 'cloth'), glow='#87ffe5', bowmat=DRIFT)
    brim(m, M('#b08549', 'cloth'), M('#22586a', 'cloth'), 12, (8, 3, 8), 6.4)
    barnacles(m, 'body', [(3, 21, -2.4), (-2, 15, 2.4), (1, 18, -2.4)])
    quiver(m, TAR, '#87ffe5')


# ------------------------------------------------------------ Palehollow
@mob('Ashen Penitent', arm_r=30, arm_l=30)
def _(m):
    zombie(m, M('#a8a4a0'), M('#858187', 'cloth'), M('#5a575c', 'cloth'), shoe=DARKLEATHER, sleeve=12, hem=12, glow='#ff9e3d')
    hood(m, M('#d5d2cd', 'cloth'), 10, peak=True)
    lantern(m, 'arm_r', (6, 12, 0), DARKIRON, '#ff9e3d', 1, (3, 4, 3), 12)
    mantle(m, PALEMOSS, 3, 1.4)


@mob('Hollow Sniper')
def _(m):
    skeleton(m, M('#c8c4bc', 'bone'), wear=M('#5a575c', 'cloth'), glow='#ff9e3d', bowmat=PALEWOOD)
    mask(m, M('#d5d2cd', 'smooth'), "........\n.kk..kk.\n.kk..kk.\n........\n..kkkk..", dict(k='#14121a'), (8, 5), 1)
    cape(m, M('#5a575c', 'cloth'), 16, jag=2.8)
    quiver(m, PALEWOOD, '#ff9e3d')


# ------------------------------------------------------------ Geodehaven
@mob('Geode Smasher', arm_r=30, arm_l=30)
def _(m):
    zombie(m, M('#8c8496'), M('#524571', 'cloth'), M('#3c3448', 'cloth'), shoe=DARKSTONE, sleeve=5, glow='#fff2ca')
    helmet(m, DARKIRON, lamp=True)
    gloves(m, CALCITE, 5, .8)
    for x in (6.4, -6.4):
        crystals(m, 'body', (x, 24.4, 0), AMETHYST, 2, 4, 1.4, glow=6)
    block(m, 'arm_r', (6, 4, 0), (1, 8, 1), OAK, name='haft', edge=0)
    block(m, 'arm_r', (6, -1, 0), (4, 3, 3), DARKSTONE, name='maul')


@mob('Shardspitter Creeper')
def _(m):
    creeper(m, M(gradient('#3c3448', '#524571', '#7a62a8', '#b792e1'), 'stone', 1.1), feet=DARKSTONE, glow='#fff2ca', pupil='#d7a8ff')
    crystals(m, 'hi_head', (0, 26, 0), AMETHYST, 4, 5, 2.2, glow=8)
    crystals(m, 'body', (0, 14, 2.4), AMETHYST, 2, 3, 1.4, glow=5, lean=(30, 0, 0))


# ------------------------------------------------------------ Mooshroom
@mob('Sporecap Thug', arm_r=40)
def _(m):
    zombie(m, M('#9a6a6a'), M('#952f45', 'cloth'), M('#5a1e2c', 'cloth'), shoe=MUSHSTEM, sleeve=6, glow='#ffdf7c')
    cap(m, REDCAP, MUSHSTEM, size=12, h=3)
    block(m, 'arm_r', (6, 4, 0), (2, 9, 2), MUSHSTEM, name='club')
    toadstool(m, 'body', (3, 23.6, 2), REDCAP, MUSHSTEM, 3)


@mob('Mycelium Creeper')
def _(m):
    creeper(m, M(gradient('#5a4a5a', '#7a6a72', '#9a8a8a', '#c4b4a8'), 'fur', 1.1), feet=MUSHSTEM, glow='#ffdf7c', pupil='#f1d4ac')
    for at, s in (((-2, 26, -1), 4), ((2, 26, 1), 3), ((0, 26, 3), 3)):
        toadstool(m, 'hi_head', at, REDCAP, MUSHSTEM, s, 2)
    shell(m, 'body', (-4, 6, -2), (8, 12, 4), M('#b4a4a8', 'fur'), 3, 2, .4, .4, up=True, top=False, name='mycelium')
