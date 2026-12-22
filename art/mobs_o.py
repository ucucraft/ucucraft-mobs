"""Threats of the open sea: what goes for the hull, what goes for the sailor, and what takes both."""
from bodies import crab
from leviathans import *
from mobs_a import STORM
from mobs_b import DEEPICE, KELP, lava_cracks
from mobs_c import DRIFT, HULL, TAR, net
from mobs_d import CRUST, LAVA

RUSTED = M('#6b5a55', 'metal', accent=M('#b06a3c', 'metal'), density=.22)
WRECKWOOD = M(gradient('#231a1a', '#3b2b27', '#574035', '#785a45', '#9a7a5c'), 'plank', 1.1)


# ================================================================ Against ships
@mob('Auger Shipworm', side=9)
def _(m):
    m.kind = 'chain'; m.bone('root', (0, 5, 0)); m.bone('body', (0, 5, -10), 'root')
    pale = M(gradient('#a8766a', '#cf9c88', '#e8c3aa', '#f6e0ca', '#fff4e4'), 'strata', 1.3)
    chain(m, [(9, 9), (10, 10), (9, 9), (8, 8), (7, 7), (5, 5)], 8, lambda i: pale, z=-10)
    block(m, 'body', (0, .2, -12), (11, 10, 5), M('#7a3f3a', 'shell', 1.2), name='brow')
    # The shell of a shipworm is its drill.
    m.bone('drill', (0, 5, -14), 'body'); m.spin('drill', 'z', turns=2)
    for i, (s, z) in enumerate(((10, -17), (8, -20), (6, -23), (4, -26), (2, -29))):
        block(m, 'drill', (0, 5 - s / 2, z), (s, s, 3), RUSTED if i % 2 else IRON, rot=(0, 0, (0, 22.5, 45, -22.5, 0)[i]), origin=(0, 5, z), name='drill')
        block(m, 'drill', (s / 2 - .2, 4, z), (2, 2, 2), BONE, rot=(0, 0, (0, 22.5, 45, -22.5, 0)[i]), origin=(0, 5, z), name='tooth', edge=0)
    for a, b, z in ((3.6, 7.6, -9), (-4, 6, -4), (2, 9.4, 3), (-3, 8.6, 12)): block(m, 'body' if z < -5 else 'seg0' if z < 0 else 'seg1' if z < 8 else 'seg2', (a, b, z), (1, 5, 2), HULL, rot=(-22.5, 0, -22.5 if a > 0 else 22.5), name='splinter', edge=0)
    for k in (1, -1): winged_fin(m, 'seg5', k, 1.4 * k, 5, 37, 6, 9, M('#7a3f3a', 'shell'), lambda u, v: (v < 1 - .4 * u) & (v > .3 * u))


@mob('Anvilhead Shark')
def _(m):
    shark(m, M(gradient('#2c2f38', '#40454f', '#59606b', '#79818b', '#9fa6ac'), 'smooth', 1.1), M(gradient('#8f8f8c', '#b3b2aa', '#d5d2c6'), 'smooth'), bulk=3, glow='#ff9a3d')
    m.cubes = [c for c in m.cubes if not (c.bone == 'head' and c.name in ('snout', 'eye'))]
    block(m, 'head', (0, 3.2, -18.6), (26, 6, 7), DARKIRON, name='anvil'); block(m, 'head', (0, 9.2, -18.6), (18, 2, 6), IRON, name='anvil'); block(m, 'head', (0, 2.4, -22.6), (14, 4, 2), RUSTED, name='anvil')
    for k in (1, -1):
        block(m, 'head', (14.4 * k, 4.2, -18.6), (4, 4, 5), DARKIRON, name='anvil'); block(m, 'head', (16.7 * k, 5, -18.6), (1, 2, 2), M(['#ff7a1f', '#ffd98a'], 'smooth'), glow=13, name='eye', edge=0)
        for x in (4, 10): block(m, 'head', (x * k, 11, -18.6), (1, 1, 1), BRASS, name='rivet', edge=0)
    for z in (-2, 3): block(m, 'body', (0, 0, z), (13, 10, 1), RUSTED, name='band')


@mob('Keelclaw Crab')
def _(m):
    shellm = M(gradient('#3a1f2a', '#5c2c34', '#86413c', '#b0604a', '#d99a72'), 'shell', 1.2)
    crab(m, shellm, M(gradient('#4a2a30', '#74403c', '#a05e4c', '#c98a68'), 'shell'), '#7dfbe0', claws=M(gradient('#5c2c34', '#93453c', '#c96a48', '#efa670'), 'shell', 1.2), size=(20, 8, 15))
    for c in m.cubes: c.name = {'carapace': 'shell', 'leg': 'segment', 'arm': 'segment', 'palm': 'segment', 'finger': 'segment', 'thumb': 'segment'}.get(c.name, c.name)
    # An anchor grown into the shell, with its chain still on it.
    a = lambda c, s, **k: block(m, 'rear', c, s, RUSTED, name='anchor', edge=0, **k)
    a((0, 14, 3), (2, 16, 2)); a((0, 26, 3), (10, 2, 2)); a((0, 30, 3), (4, 1, 2)); a((0, 33, 3), (4, 1, 2)); a((1.6, 31, 3), (1, 2, 2)); a((-1.6, 31, 3), (1, 2, 2)); a((0, 14, 3), (14, 3, 3))
    for k in (1, -1): a((7.6 * k, 15.4, 3), (3, 6, 3), rot=(0, 0, -22.5 * k)); a((9.4 * k, 20, 3), (4, 3, 1), rot=(0, 0, 22.5 * k))
    n = m.loose('chain', (3, 27, 4), 'rear', (10, 0, 6))
    for i in range(6): block(m, n, (5, 25 - 2.4 * i, 4), (2, 2, 1) if i % 2 else (1, 2, 2), DARKIRON, name='chain', edge=0)
    barnacles(m, 'rear', [(7, 14.4, -1), (-7, 14.4, 6), (-5, 14.4, -2), (6, 14.4, 8)]); vines(m, 'rear', KELP, [(10, 13, 2, 90), (-10, 13, 6, 90), (4, 12, 11, 0)], 8, 5)


@mob('Powder Urchin', roll=9)
def _(m):
    still(m, 'float', 8); shellm = M(gradient('#17151f', '#262332', '#3a3649', '#565069', '#7d7694'), 'shell', 1.2)
    block(m, 'body', (0, 2, 0), (12, 12, 12), shellm, name='body'); block(m, 'body', (0, 3.4, 0), (14, 9, 9), shellm, name='body'); block(m, 'body', (0, 3.4, 0), (9, 9, 14), shellm, name='body'); block(m, 'body', (0, 1, 0), (9, 14, 9), shellm, name='body')
    lava_cracks(m, ['body'], ('#ffd35c', '#ff6a1f'), 3, 8, 13)
    block(m, 'body', (0, 7, 0), (15, 2, 15), RUSTED, name='band')
    tip = M(['#c9402c', '#ff8a4c'], 'smooth')
    for x, y, z in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0)):
        horiz = (7, 2, 2) if x else (2, 2, 7) if z else (2, 6, 2); block(m, 'body', (x * 10, 7 if not y else -5, z * 10), horiz, DARKIRON, name='horn'); block(m, 'body', (x * 13.6, 6.5 if not y else -6.6, z * 13.6), (3, 3, 3), tip, name='cap', glow=9, edge=0)
    for i, (rx, rz) in enumerate(((45, 0), (-45, 0), (0, 45), (0, -45), (135, 0), (-135, 0), (0, 135), (0, -135))): block(m, 'body', (0, 15, 0), (1, 7, 1), shellm, rot=(rx, 0, rz), origin=(0, 8, 0), name='spike', edge=0)
    n = m.loose('fuse', (0, 15, 0), 'body', (12, 0, 9), beats=2); block(m, n, (0, 15, 0), (2, 6, 2), ROPE, name='fuse', edge=0); block(m, n, (0, 21, 0), (3, 3, 3), M(['#ff8a2c', '#ffe9a0'], 'smooth'), glow=15, name='spark', edge=0)


@mob('Sargasso Tangler', roll=3)
def _(m):
    still(m, 'float', 8); weed = M(gradient('#4a3d14', '#6f5f1f', '#96862d', '#bdb04a', '#dcd57c'), 'leaf', 1.1); dark = M(gradient('#33300f', '#55501c', '#7a7430'), 'moss')
    block(m, 'body', (0, 7, 0), (26, 5, 24), weed, name='body'); block(m, 'body', (0, 11, 1), (18, 3, 16), dark, name='body'); shell(m, 'body', (-13, 2, -12), (26, 10, 24), weed, 6, 3, .5, .5, top=False, name='weed')
    for x, y, z, s in ((-9, 12, -7, 4), (8, 12, -5, 3), (10, 12, 6, 4), (-7, 13, 7, 3), (2, 14, 6, 4), (-11, 12, 1, 3)): block(m, 'body', (x, y, z), (s, s, s), M(gradient('#a8762a', '#d9a83e', '#f6d878'), 'smooth'), name='float')
    # The face is a wrecked hatch that looks out of the weed.
    block(m, 'body', (0, 5, -13), (14, 9, 3), WRECKWOOD, name='hatch'); m.bone('jaw', (0, 6, -12), 'body'); block(m, 'jaw', (0, 1.6, -13), (12, 4, 4), WRECKWOOD, name='jaw'); fangs(m, 'body', [(x, 5.4, -14.4) for x in (-5, -2.5, 0, 2.5, 5)], 2, mat=HORN)
    for k in (1, -1): block(m, 'body', (3.6 * k, 9, -14.2), (3, 3, 2), M(['#ff9d2e', '#ffeaa0'], 'smooth'), glow=13, name='eye', edge=0)
    for i, (x, z) in enumerate(((-11, -9), (11, -9), (-12, 0), (12, 0), (-10, 10), (10, 10), (0, 11), (5, -5), (-5, 4))):
        n = m.loose(f'rope{i}', (x, 6, z), 'body', (12, 0, 10), phase=i * .13, walk=1.4); card(m, n, (x, 6.4, z), hanging(m.rng, weed if i % 3 else M('#a88c5a', 'wrap'), 5 if i % 3 else 2, 20 - i % 3 * 3, 2, .5), 40 * i, hang=True, cross=i % 2 == 0, name='tentacle')
    block(m, 'body', (-6, 14, 1), (2, 12, 2), DRIFT, rot=(0, 0, 22.5), origin=(-6, 14, 1), name='mast', edge=0); net(m, 'body', (-9.6, 23, 1), 9, 9, 10)


@mob('Mortar Whelk', roll=3)
def _(m):
    still(m, 'float', 7); shellm = M(gradient('#5c3a4a', '#8a5560', '#bd7f78', '#e0b094', '#f7dfbf'), 'strata', 1.4); foot = M(gradient('#4a5a6b', '#6c7f8c', '#97a9ad', '#c6d1c9'), 'skin')
    block(m, 'body', (0, 0, 0), (12, 4, 24), foot, name='body'); block(m, 'body', (0, 3, -9), (10, 6, 8), foot, name='head')
    m.bone('jaw', (0, 11, 0), 'body')
    # Whorls narrow toward the back. The mouth of the shell is the muzzle.
    for i, (s, y, z) in enumerate(((16, 4, 1), (13, 7, 9), (10, 10, 15), (7, 13, 20), (4, 16, 24))): block(m, 'body', (0, y, z), (s, s - 1, 8 - i), shellm, name='shell')
    for z, s in ((-2, 18), (5.4, 15), (12, 12)): block(m, 'body', (0, 3.4 + (z + 2) * .42, z), (s, s - 1, 1), shellm.but(colors=[shift(c, -.09) for c in shellm.ramp]), name='rib')
    at = (0, 14, -4)
    for c, s, mat in (((0, 9, -9), (9, 9, 9), BRASS), ((0, 8, -13), (11, 11, 3), RUSTED), ((0, 10, -14.8), (7, 7, 1), M(['#120a12', '#2a1420'], 'smooth'))): block(m, 'body', c, s, mat, rot=(22.5, 0, 0), origin=at, name='muzzle')
    block(m, 'body', (0, 11.5, -15.2), (4, 4, 1), M(['#7ff5ff', '#ffffff'], 'smooth'), rot=(22.5, 0, 0), origin=at, glow=14, name='pearl', edge=0)
    for k in (1, -1):
        n = m.loose('stalk' + 'lr'[k > 0], (4 * k, 8, -12), 'body', (8, 0, 8), phase=.2 * k); block(m, n, (4.4 * k, 7, -13), (1, 5, 1), foot, name='stalk', edge=0); block(m, n, (4.4 * k, 12, -13), (3, 3, 3), M(['#ffcf5c', '#fff2b8'], 'smooth'), glow=12, name='eye', edge=0); block(m, n, (4.4 * k, 12.7, -14.4), (1, 2, .5), M(['#14121a'] * 2, 'smooth'), name='pupil', edge=0)
        winged_fin(m, 'body', k, 6 * k, 1.5, -10, 6, 20, foot, lambda u, v: abs(v - .5) < .5 - .3 * u + .06 * ((v * 8) % 2 < 1))
    barnacles(m, 'body', [(5, 18.6, 1), (-4, 18.6, 3), (3, 19, 9)]); coral(m, 'body', (-3, 19, -1), 'fan', '#7a5fd0', 20)


@mob('Rakesaw Sawfish')
def _(m):
    back, belly = M(gradient('#4a4a2c', '#6b6a3a', '#8f8c4e', '#b5b06a', '#d9d296'), 'smooth', 1.1), M(gradient('#c9c4a8', '#e2dfc8', '#f6f4e4'), 'smooth')
    m.kind = 'shark'; m.bone('root', (0, 4, 0)); m.bone('body', (0, 4, 4), 'root'); m.bone('head', (0, 4, -7), 'body'); m.bone('tail', (0, 4, 10), 'body'); m.bone('fluke', (0, 4, 20), 'tail')
    m.cube('body', (-7, 1, -8), (14, 6, 18), countershade(m, back, belly, 14, 6, 18), name='body'); block(m, 'body', (0, 7, 0), (8, 2, 14), back, name='ridge'); m.cube('head', (-6, 1.6, -15), (12, 5, 8), countershade(m, back, belly, 12, 5, 8), name='head')
    block(m, 'head', (0, 2.8, -27), (5, 2, 25), M(gradient('#7a7460', '#a39c80', '#cdc6a6', '#efe9cf'), 'bone'), name='saw')
    for i, z in enumerate(range(-38, -16, 3)):
        for k in (1, -1): block(m, 'head', (3.6 * k, 3.2, z + (k > 0)), (3, 1, 1), IRON, rot=(0, 22.5 * k, 0), name='tooth', edge=0)
    eye_pair(m, 'head', 6.06, 4, -12.4, "ee\nek", dict(e='#ffd34a', k='#16130f'), 12)
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'; m.bone('fin_' + s, (7 * k, 3, -3), 'body', (0, 0, -8 * k)); winged_fin(m, 'fin_' + s, k, 7 * k, 3, -9, 11, 13, back, lambda u, v: (v < 1 - .8 * u) & (v > .1 + .1 * u)); winged_fin(m, 'body', k, 6 * k, 2.4, 6, 6, 7, back, lambda u, v: (v < 1 - .7 * u) & (v > .1))
    m.cube('tail', (-3, 1.6, 10), (6, 5, 10), countershade(m, back, belly, 6, 5, 10), name='tail'); forked(m, 'fluke', (0, 4.6, 19), back, 9, 14)
    for z in (0, 7): fin(m, 'body', (0, 7.4, z), back, 6, 6, sweep=1.4)
    for x, z in ((2, -11), (-3, -9)): block(m, 'head', (x, 6.2, z), (1, 1, 4), belly, rot=(0, 22.5, 0), name='scar', edge=0)


@mob('Maelstrom Nautilus')
def _(m):
    still(m, 'shellspin', 11); shellm = M(gradient('#b5a894', '#d6cab2', '#efe6d0', '#fdf8ea'), 'smooth', 1, accent=M(gradient('#5c1f2c', '#8f2f34', '#c4553e'), 'strata'), density=.3, size=4.5); foot = M(gradient('#6b2f3a', '#a04a46', '#d98060', '#f7c49a'), 'skin')
    for s in ((10, 22, 14), (10, 14, 22), (10, 18, 19), (12, 16, 12)): block(m, 'body', (0, 12 - s[1] / 2, 3), s, shellm, name='body')
    for k in (1, -1): block(m, 'body', (6 * k, 9, 3), (1, 6, 6), M(gradient('#3fd0c9', '#a8fff0'), 'smooth'), glow=11, name='spiral'); block(m, 'body', (6.4 * k, 10.6, 3), (1, 3, 3), M('#8f2f34', 'smooth'), name='whorl')
    block(m, 'body', (0, 9, -9), (11, 9, 5), foot, name='head'); block(m, 'body', (0, 3, -9), (9, 7, 6), foot.but(colors=[shift(c, -.08) for c in foot.ramp]), name='head')
    for k in (1, -1): block(m, 'body', (5 * k, 5, -8.6), (2, 4, 4), M(['#f4e2a8', '#fff8dc'], 'smooth'), glow=12, name='eye', edge=0); block(m, 'body', (6.2 * k, 6.4, -8.6), (.5, 1, 3), M(['#120e18'] * 2, 'smooth'), name='pupil', edge=0)
    for i in range(11):
        x, y = ((i % 4) - 1.5) * 2.4, 3.6 + (i // 4) * 2; n = m.loose(f'arm{i}', (x, y, -12), 'body', (10, 12, 0), phase=i * .09, walk=1.3); l = 10 + (i * 3) % 5; block(m, n, (x, y - .5, -12 - l / 2), (1, 1, l), foot, name='tentacle', edge=0)
    n = 'body'; block(m, n, (0, 1.6, -8), (4, 3, 6), M('#6b2f3a', 'skin'), name='funnel'); barnacles(m, 'body', [(2, 23, 3), (-3, 23, 6)])


# ================================================================ Against sailors
@mob('Needle Barracuda')
def _(m):
    back, belly = M(gradient('#3f5f78', '#5f88a0', '#8fb5c4', '#c5dfe2', '#eefafa'), 'smooth', 1.2), M(gradient('#c4d4d6', '#e6f0ee', '#ffffff'), 'smooth')
    m.kind = 'shark'; m.bone('root', (0, 3, 0)); m.bone('body', (0, 3, 2), 'root'); m.bone('head', (0, 3, -7), 'body'); m.bone('jaw', (0, 2, -8), 'head'); m.bone('tail', (0, 3, 8), 'body'); m.bone('fluke', (0, 3, 14), 'tail')
    m.cube('body', (-2, .5, -7), (4, 6, 15), countershade(m, back, belly, 4, 6, 15), name='body'); m.cube('head', (-2, 2, -13), (4, 4, 6), countershade(m, back, belly, 4, 4, 6, .2), name='head'); m.cube('head', (-1, 2.8, -20), (2, 2, 7), box(m.rng, back, 2, 2, 7), name='snout'); m.cube('jaw', (-1.5, .8, -21.4), (3, 1, 14), box(m.rng, belly, 3, 1, 14), name='jaw')
    fangs(m, 'head', [(x, 3, z) for x in (-1, 1) for z in (-19, -16, -13.6)], 1); fangs(m, 'jaw', [(x, 1.6, z) for x in (-1.2, 1.2) for z in (-20.6, -17.4, -14.6)], 1, up=True)
    eye_pair(m, 'head', 2.05, 3.8, -12, "ee\nek", dict(e='#ff5a3c', k='#160a0c'), 12)
    for k in (1, -1):
        for z in range(-5, 7, 3): m.plane('body', (2.06 * k, 3.4, z), (1, 3), sprite("d\nd\nd", dict(d='#2a3f52')), axis='x', name='bar')
        s = 'r' if k > 0 else 'l'; m.bone('fin_' + s, (2 * k, 2, -4), 'body', (0, -20 * k, -20 * k)); winged_fin(m, 'fin_' + s, k, 2 * k, 2, -5, 4, 4, back, lambda u, v: v > .4 * u)
    m.cube('tail', (-1.5, 1.4, 8), (3, 4, 6), box(m.rng, back, 3, 4, 6), name='tail'); forked(m, 'fluke', (0, 3.4, 13), back, 7, 11, crescent=.25)
    fin(m, 'body', (0, 6.4, -2), back, 4, 4, sweep=1.4); fin(m, 'body', (0, 6.4, 5), back, 3, 3, sweep=1.4)


@mob('Banded Sea Snake', side=20, lift=4)
def _(m):
    m.kind = 'chain'; m.bone('root', (0, 3, 0)); m.bone('body', (0, 3, -14), 'root'); cream, ink = M(gradient('#c9a53a', '#eccb58', '#fbe89a', '#fff8d0'), 'scale'), M(gradient('#14121c', '#25222f', '#3f3a4c'), 'scale')
    m.bone('head', (0, 3, -14), 'body'); m.cube('head', (-3, 1, -21), (6, 4, 7), box(m.rng, ink, 6, 4, 7), name='head'); block(m, 'head', (0, 1.4, -22.4), (4, 3, 3), cream, name='snout'); m.bone('jaw', (0, 1.4, -16), 'head'); block(m, 'jaw', (0, .2, -19), (5, 1, 8), cream, name='jaw')
    fangs(m, 'head', [(-1.4, 1.6, -22.6), (1.4, 1.6, -22.6)], 2); eye_pair(m, 'head', 3.05, 3, -20, "er", dict(e='#ff4a4a', r='#ffc0a0'), 14); block(m, 'jaw', (0, .9, -25), (1, .5, 4), M(['#e0485c'] * 2, 'smooth'), name='tongue', edge=0)
    last, z = chain(m, [(4, 4)] * 3 + [(5, 5)] * 4 + [(4, 4)] * 3 + [(3, 3)] * 2, 5, lambda i: cream if i % 2 == 0 else ink, y=3, z=-14)
    t = ink.paint(m.rng, 8, 9); t[0, 5:] = t[7, 5:] = t[1, 7:] = t[6, 7:] = 0; m.plane(last, (0, -1, z - 1), (9, 8), t[:, ::-1], axis='x', name='fin')


@mob('Drowner Octopus')
def _(m):
    octo(m, M(gradient('#6b2a1f', '#9c4028', '#cc6236', '#ee9355', '#ffcb90'), 'skin', 1.3, accent=M(gradient('#8a2f3a', '#b8455a'), 'skin'), density=.16), M(gradient('#e0a88a', '#f7d3b8', '#fff0de'), 'smooth'), '#ffd84a', reach=(9, 8, 7))
    # It wears the helmet of a diver it kept.
    at = (0, 17, 6)
    for c, s, mat in (((0, 13, 7), (12, 3, 12), BRASS), ((0, 16, 7), (10, 8, 10), M('#c98f45', 'metal')), ((0, 24, 7), (6, 2, 6), BRASS)): block(m, 'mantle', c, s, mat, rot=(22.5, 0, 0), origin=at, name='helmet')
    block(m, 'mantle', (0, 17.4, 1.6), (6, 5, 1), M(['#1d3f45', '#4f9aa0', '#a8eee6'], 'smooth'), rot=(22.5, 0, 0), origin=at, name='glass'); block(m, 'mantle', (5.4, 18, 7), (1, 4, 4), PATINA, rot=(22.5, 0, 0), origin=at, name='port'); block(m, 'mantle', (-5.4, 18, 7), (1, 4, 4), PATINA, rot=(22.5, 0, 0), origin=at, name='port')


@mob('Volt Eel', side=11)
def _(m):
    m.kind = 'chain'; m.bone('root', (0, 5, 0)); m.bone('body', (0, 5, -12), 'root'); hide, belly = M(gradient('#14202f', '#1f3345', '#30505f', '#4d7a80', '#7db0a4'), 'smooth', 1.2), M(gradient('#a86a2a', '#d99a3a', '#f7cd6a'), 'smooth'); volt = M(['#c8ff3a', '#f8ffc0'], 'smooth')
    m.bone('head', (0, 5, -12), 'body'); m.cube('head', (-5, 2, -22), (10, 7, 10), countershade(m, hide, belly, 10, 7, 10, .3), name='head'); m.bone('jaw', (0, 2.6, -14), 'head'); block(m, 'jaw', (0, .2, -18), (11, 3, 11), belly, name='jaw'); fangs(m, 'jaw', [(x, 3, -23) for x in (-4, -1.4, 1.4, 4)], 1, up=True)
    for k in (1, -1): block(m, 'head', (4.4 * k, 7, -20), (2, 3, 3), volt, glow=15, name='eye', edge=0); n = m.loose('whisker' + 'lr'[k > 0], (4 * k, 3, -21), 'head', (6, 14, 8)); block(m, n, (6.6 * k, 2.6, -23), (6, 1, 1), hide, rot=(0, -22.5 * k, 0), name='whisker', edge=0); block(m, n, (9.8 * k, 2.4, -24.4), (1.5, 1.5, 1.5), volt, glow=15, name='node', edge=0)
    last, z = chain(m, [(8, 8), (9, 9), (9, 9), (8, 8), (7, 7), (5, 6), (4, 5)], 8, lambda i: countershade(m, hide, belly, *[(8, 8), (9, 9), (9, 9), (8, 8), (7, 7), (5, 6), (4, 5)][i], 9, .3), z=-12)
    for i, seg in enumerate(m.links):
        h = (8, 9, 9, 8, 7, 6, 5)[i]; w = (8, 9, 9, 8, 7, 5, 4)[i]; z0 = -12 + 8 * i; fin(m, seg, (0, 5 + h / 2 - .2, z0), M(gradient('#2c6b62', '#5fc08a', '#c8ff7a'), 'smooth'), 8, 5 - i // 3, sweep=.5, ray='#d8ff6a')
        for k in (1, -1): m.plane(seg, ((w / 2 + .07) * k, 4, z0 + 1), (6, 3), sprite("..vv..\nvv..vv\n......", dict(v='#e4ff5c')), axis='x', glow=14, name='bolt')
    fin(m, last, (0, 1, z), M(gradient('#2c6b62', '#5fc08a', '#c8ff7a'), 'smooth'), 8, 9, sweep=.6, ray='#d8ff6a')


@mob('Spitting Archerfish')
def _(m):
    back = M(gradient('#8a9a4a', '#b5c26a', '#dbe39a', '#f7fad2'), 'scale', .8); belly = M(gradient('#c9d4cf', '#e9f1ec', '#ffffff'), 'smooth')
    reef_fish(m, back, belly, 6, 11, 14, eye='#ffb52e', tailm=M(gradient('#c98a1f', '#f2bc3a', '#ffe58a'), 'smooth'), glow=11, snout=4)
    for k in (1, -1):
        for z, h in ((-5, 8), (-1, 7), (3, 6)): m.plane('body', (3.07 * k, 11.6 - h, z), (2, h), M(gradient('#14121a', '#2c2833'), 'smooth').paint(m.rng, h, 2), axis='x', name='bar')
    # Its mouth is a barrel.
    at = (0, 6, -11); block(m, 'body', (0, 5, -14), (4, 4, 7), belly, rot=(22.5, 0, 0), origin=at, name='tube'); block(m, 'body', (0, 4.4, -18), (5, 5, 2), M(gradient('#c98a1f', '#f2bc3a', '#ffe58a'), 'smooth'), rot=(22.5, 0, 0), origin=at, name='lip'); block(m, 'body', (0, 5.4, -18.8), (3, 3, 1), M(['#3fb5e8', '#d8f8ff'], 'smooth'), rot=(22.5, 0, 0), origin=at, glow=10, name='water', edge=0)


@mob('Reef Siren')
def _(m):
    siren(m, M(gradient('#3f6f78', '#5c98a0', '#88c4bf', '#c0ead8'), 'skin'), M(gradient('#3a2a6b', '#5a3f9c', '#8560c9', '#b894ea', '#e4d0ff'), 'scale', 1.1), M(gradient('#c93f7a', '#f0709a', '#ffb0b8', '#ffe4d0'), 'smooth'), KELP, '#fff27a')
    for c in m.cubes: c.name = 'segment' if c.name in ('arm', 'hand') else c.name
    for k in (1, -1): block(m, 'body', (5.4 * k, 22, 0), (5, 4, 7), M(gradient('#c9a890', '#ecd3b8', '#fff2de'), 'shell'), rot=(0, 0, -22.5 * k), name='pauldron')
    block(m, 'body', (0, 13.4, 0), (10, 3, 6), M(gradient('#c9a890', '#ecd3b8', '#fff2de'), 'shell'), name='belt'); block(m, 'body', (0, 19, -2.6), (3, 3, 1), M(['#7ff5ff', '#ffffff'], 'smooth'), glow=13, name='pearl', edge=0)
    coral(m, 'head', (2.6, 32.6, 0), 'branch', '#ff6a6a', 30); coral(m, 'head', (-2.6, 32.6, 0), 'branch', '#ff6a6a', 60); coral(m, 'head', (0, 32.6, -2), 'fan', '#ffb04a', 0)


@mob('Thornmane Lionfish')
def _(m):
    stripes = M(gradient('#6b1a1c', '#a12c24', '#d14f30', '#f08a52'), 'smooth', 1.1, accent=M(gradient('#f3dcc0', '#fff6e6'), 'smooth'), density=.3, size=1.5); web_ = M(gradient('#8f2a24', '#d1563a', '#f7a878', '#ffe6cc'), 'smooth')
    reef_fish(m, stripes, M(gradient('#e8b89a', '#fbe0c9'), 'smooth'), 7, 9, 13, eye='#fff2a0', tailm=web_, glow=12, crest=0)
    for i, z in enumerate(range(-6, 7, 2)):  # The crest: long poisonous quills with rags of skin.
        h = 9 + (i * 5) % 5; at = (0, 9.6, z); block(m, 'body', at, (1, h, 1), web_, rot=(-22.5, 0, (0, 22.5, -22.5)[i % 3]), origin=at, name='quill', edge=0)
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'; n = m.loose('fan_' + s, (3.4 * k, 5, -3), 'body', (7, 10, 6), phase=.2 * k)
        for i, a in enumerate((-45, -22.5, 0, 22.5, 45)):
            at = (3.4 * k, 5, -3 + i); block(m, n, (3.4 * k + 7 * k, 4.6, -3 + i), (14 - abs(i - 2) * 2, 1, 1), stripes, rot=(0, 0, a * k), origin=at, name='quill', edge=0)
            m.plane(n, (3.4 if k > 0 else -14.4, 5, -2 + i), (11, 5), membrane(m, web_, 11, 5, lambda u, v: v > .25 + .5 * ((u * 10) % 3 < 1))[:, ::k], axis='y', rot=(0, 0, a * k), origin=at, name='fin')
        block(m, 'body', (2 * k, 10, -8), (1, 4, 1), web_, rot=(22.5, 0, 0), name='brow', edge=0)


@mob('Skipjack Piranha')
def _(m):
    back = M(gradient('#24303f', '#3a4c5c', '#5f7884', '#9ab4b4', '#dcebe2'), 'scale', 1.1); belly = M(gradient('#a8242a', '#dc4434', '#ff7f4c'), 'smooth')
    reef_fish(m, back, belly, 7, 10, 11, eye='#ffe04a', tailm=M(gradient('#8a1f2a', '#c93a34', '#ff7a50'), 'smooth'), glow=13, snout=2, crest=4)
    m.cubes = [c for c in m.cubes if c.name != 'jaw']; block(m, 'jaw', (0, .4, -8), (8, 4, 8), belly, name='jaw'); block(m, 'jaw', (0, 1, -12.4), (6, 3, 2), belly, name='jaw'); fangs(m, 'jaw', [(x, 4, -12.6) for x in (-2.4, 0, 2.4)] + [(x, 4, -10) for x in (-3.4, 3.4)], 2, up=True); fangs(m, 'body', [(x, 5, -7.9) for x in (-2.4, -.8, .8, 2.4)], 2)
    for k in (1, -1):  # Wings for the leap over a rail.
        winged_fin(m, 'fin_' + 'lr'[k > 0], k, 3.5 * k, 5, -3, 10, 7, M(gradient('#8a1f2a', '#c93a34', '#ff7a50', '#ffc08a'), 'smooth'), lambda u, v: (v < 1 - .2 * u) & (v > .6 * u - .1 + .1 * ((u * 9) % 2 < 1)))


# ================================================================ Against both
@mob('Abyssal Kraken')
def _(m):
    octo(m, M(gradient('#1f1230', '#38204a', '#5c3468', '#8a5086', '#c07fa6'), 'skin', 1.3, accent=M(gradient('#2a3f6b', '#4a6fa0'), 'skin'), density=.14), M(gradient('#a8607a', '#e09aa0', '#ffd0c0'), 'smooth'), '#ff5a3a', mantle=(18, 15, 20), reach=(13, 12, 11), thick=6, tip=M(gradient('#5c1f3a', '#9c3450', '#e0606a'), 'skin'), point=True, claws=M('#efe2c0', 'bone'), y=10)
    for k in (1, -1): winged_fin(m, 'mantle', k, 5 * k, 11, 16, 12, 16, M(gradient('#38204a', '#5c3468', '#8a5086', '#c07fa6'), 'smooth'), lambda u, v: (v < .95 - .55 * u) & (v > .6 * u))
    for x, z in ((-5, 6), (5, 9), (-3, 14), (4, 17)): block(m, 'mantle', (x, 18, z), (3, 1, 3), M(['#ff7a4a', '#ffd08a'], 'smooth'), glow=13, name='spot', edge=0)
    # The top of somebody's mast is still stuck in it.
    at = (4, 17, 12); block(m, 'mantle', at, (2, 14, 2), WRECKWOOD, rot=(0, 0, -22.5), origin=at, name='mast', edge=0); block(m, 'mantle', (4, 26, 12), (12, 1, 1), WRECKWOOD, rot=(0, 0, -22.5), origin=at, name='yard', edge=0); card(m, 'mantle', (8, 27, 12), hanging(m.rng, M('#c9bfa6', 'cloth'), 9, 8, 2.4, .5), 0, hang=True, name='sail'); barnacles(m, 'mantle', [(-7, 18, 5), (7, 18, 14)])


@mob('Reaver Orca')
def _(m):
    ink, white = M(gradient('#0d0f18', '#191d2a', '#2a3040', '#454e60'), 'smooth', 1.1), M(gradient('#c4ccd0', '#e4eaea', '#ffffff'), 'smooth')
    cetacean(m, ink, white, 14, 13, 22, dorsal=15, snout=(9, 7, 4), eye='#9fe8ff', glow=11)
    fangs(m, 'head', [(x, 4.8, m.nose + z) for x in (-3.8, 3.8) for z in (.6, 3, 5.4)] + [(-1.4, 4.8, m.nose + .5), (1.4, 4.8, m.nose + .5)], 1); fangs(m, 'jaw', [(x, 5, m.nose + z) for x in (-3.2, 3.2) for z in (1.8, 4.2)], 1, up=True)
    for k in (1, -1): m.plane('head', (5.57 * k, 8.4, -17), (6, 3), white.paint(m.rng, 3, 6), axis='x', name='patch'); m.plane('body', (7.07 * k, 6, 4), (7, 3), sprite("..wwwww\n.wwwww.\nwww....", dict(w='#dfe6e6'))[:, ::k], axis='x', name='patch')
    m.plane('body', (-5, 14.07, 2), (10, 6), sprite("...gggg...\n..gggggg..\n.gggggggg.\ngggg..gggg\nggg....ggg\ngg......gg", dict(g='#8f9dab')), axis='y', name='saddlemark')
    block(m, 'head', (2.4, 10.2, -14), (1, 1, 7), M('#b8505a', 'smooth'), rot=(0, 22.5, 0), name='scar', edge=0); net(m, 'body', (7.4, 12, 7), 9, 9, 90)


@mob('Lancehorn Narwhal')
def _(m):
    mottled = M(gradient('#4a6076', '#6f8aa0', '#9db5c4', '#c9dae0', '#eef5f6'), 'smooth', 1, accent=M(gradient('#2f4156', '#4a6076'), 'smooth'), density=.22, size=1.4)
    cetacean(m, mottled, SNOW, 12, 10, 19, snout=(7, 5, 3), eye='#1a2433'); crystals(m, 'body', (0, 10.6, 3), DEEPICE, 6, 6, 3, glow=5); horn = M(gradient('#9c8f6b', '#cfc39a', '#f3ebcc', '#fffbe8'), 'bone')
    z = m.nose
    for i, (s, l) in enumerate(((4, 7), (3, 8), (2, 8), (1, 7))): z -= l; m.cube('head', (-s / 2, 7.4 - s / 2, z), (s, s, l + 1), box(m.rng, horn, s, s, l + 1, edge=0), name='lance', rot=(0, 0, 45 if i % 2 else 0)); block(m, 'head', (0, 7.4 - s / 2 - .4, z + l - 1), (s + .8, s + .8, 1), M('#b5a57a', 'bone'), rot=(0, 0, 0 if i % 2 else 45), name='groove', edge=0)
    icicles(m, 'jaw', ICE, [(-2, 2, z0, 3) for z0 in (m.nose + 3,)] + [(2, 2, m.nose + 5, 4), (0, 2, m.nose + 2, 2)])


@mob('Ridgeneck Plesiosaur')
def _(m):
    longneck(m, M(gradient('#1f4a3a', '#2f6b4a', '#4c935c', '#7fbd74', '#c0e09a'), 'scale', 1.1), M(gradient('#c9a860', '#ecd48c', '#fff2c0'), 'strata'), '#ffb52e', M(gradient('#8a3a1f', '#cc6a2c', '#f7a848', '#ffe08a'), 'smooth'))
    barnacles(m, 'body', [(-6, 11, -6), (6, 11, 4), (-5, 11, 7)]); vines(m, 'body', KELP, [(8.2, 9, -2, 90), (-8.2, 9, 5, 90)], 8, 5)


@mob('Bastion Snapper')
def _(m):
    stone = M(gradient('#4a4c50', '#686b6c', '#8a8d8a', '#b0b2a8'), 'brick', 1.1); skin = M(gradient('#33402c', '#4a5c38', '#6b7f4a', '#98a868'), 'scale', 1.1)
    def fort(m):
        for x in (-9, 9):
            for z in (-9, 9): block(m, 'body', (x, 10, z), (7, 10, 7), stone, name='tower'); [block(m, 'body', (x + dx, 20, z + dz), (2, 2, 2), stone, name='merlon', edge=0) for dx in (-2.5, 2.5) for dz in (-2.5, 2.5)]
        for x in (-10, 10): block(m, 'body', (x, 10, 0), (3, 7, 12), stone, name='wall')
        block(m, 'body', (0, 10, 10), (12, 7, 3), stone, name='wall'); block(m, 'body', (0, 10, -10), (12, 6, 3), stone, name='wall'); m.plane('body', (-2, 10, -11.6), (4, 5), sprite(".gg.\ngbgb\nbgbg\ngbgb\nbgbg", dict(g='#1c1a20', b='#6b5a4a')), name='gate')
        block(m, 'body', (0, 14, 1), (9, 10, 9), stone, name='keep'); block(m, 'body', (0, 24, 1), (11, 2, 11), stone, name='keep')
        for k in (1, -1): m.plane('body', (1.5 * k - .5, 19, -3.6), (1, 3), sprite("y\ny\ny", dict(y='#ffc04a')), glow=13, name='window'); m.plane('body', (9 * k - .5, 14, -12.6), (1, 3), sprite("y\ny\ny", dict(y='#ffc04a')), glow=13, name='window')
        block(m, 'body', (0, 26, 1), (1, 9, 1), WRECKWOOD, name='pole', edge=0); n = m.loose('flag', (0, 34, 1), 'body', (0, 14, 5), beats=2); m.plane(n, (0, 30, 1.5), (8, 5), hanging(m.rng, M('#a23b35', 'cloth'), 8, 5, 1.6), axis='x', name='flag'); vines(m, 'body', KELP, [(12.6, 14, 5, 90), (-12.6, 14, -4, 90)], 9, 5)
    isle_turtle(m, skin, M(gradient('#2c2a24', '#464236', '#6b6450', '#948b6c'), 'scale', 1.2), M('#5a5c50', 'moss'), fort); m.kind = 'castle'
    m.cubes = [c for c in m.cubes if not (c.bone == 'hi_head' and c.name in ('beak', 'head'))]
    h = box(m.rng, skin, 12, 9, 11); m.cube('hi_head', (-6, 4, -26), (12, 9, 11), h, name='head'); beak = M(gradient('#6b5a3a', '#a08a58', '#d6c488'), 'bone')
    block(m, 'hi_head', (0, 5, -27.6), (8, 6, 4), beak, name='beak'); block(m, 'hi_head', (0, 2.6, -29), (3, 4, 2), beak, name='beak'); m.bone('jaw', (0, 4, -18), 'hi_head'); block(m, 'jaw', (0, 1.6, -23), (10, 3, 11), beak, name='jaw'); eye_pair(m, 'hi_head', 6.06, 9, -24.6, "eee\n.ek", dict(e='#ff7a2c', k='#160e0c'), 13)
    for k in (1, -1): spikes(m, 'hi_head', beak, [(5 * k, 12.6, -20, 0, -22.5 * k), (3 * k, 12.6, -17, -22.5, 0)], (2, 4, 2))


@mob('Hollow Figurehead', roll=5)
def _(m):
    still(m, 'float', 9); ghost = '#6bffc0'; gilt = M(gradient('#5c4020', '#94702e', '#cda344', '#f2d880'), 'metal', 1.1)
    # The bow of a lost ship, planks open at the back like ribs.
    for i, (w, z) in enumerate(((8, -10), (13, -4), (17, 3), (18, 10))): block(m, 'body', (0, 2 + i * .4, z), (w, 10, 7), WRECKWOOD, name='body'); block(m, 'body', (0, 12 + i * .4, z), (w + 2, 2, 7), TAR, name='rail')
    block(m, 'body', (0, -2, 0), (3, 5, 26), TAR, name='keel'); block(m, 'body', (0, 3, 14), (14, 8, 1), M(['#2a8f74', ghost, '#e4fff4'], 'flame'), glow=13, name='hollow')
    for k in (1, -1):
        for i, y in enumerate((3, 7, 11)): block(m, 'body', (8.4 * k, y, 17 + i), (1, 2, 8 - i * 2), WRECKWOOD, rot=(0, -22.5 * k, 0), name='plank', edge=0)
        m.plane('body', (8.6 * k, 6, 1), (3, 3), sprite("ggg\ngyg\nggg", dict(g='#1a1514', y=ghost)), axis='x', glow=12, name='port')
    at = (0, 13, -8); block(m, 'body', (0, 13, -20), (2, 2, 26), DARKOAK, rot=(22.5, 0, 0), origin=at, name='bowsprit', edge=0); n = m.loose('sail', (0, 22, -20), 'body', (9, 0, 8)); card(m, n, (0, 21, -19), hanging(m.rng, M(gradient('#5c6b68', '#8a9c94', '#c4d1c4'), 'cloth'), 14, 12, 3, .6), 90, hang=True, name='sail')
    # A gilded dragon that still believes it leads a ship.
    m.bone('hi_neck', (0, 8, -13), 'body'); block(m, 'hi_neck', (0, 5, -15), (6, 9, 6), gilt, rot=(-22.5, 0, 0), name='neck'); block(m, 'hi_neck', (0, 11, -20), (8, 6, 9), gilt, name='dragon'); block(m, 'hi_neck', (0, 11.4, -27), (6, 4, 6), gilt, name='dragon'); m.bone('jaw', (0, 11, -18), 'hi_neck'); block(m, 'jaw', (0, 8.6, -24), (6, 2, 11), gilt, name='maw')
    fangs(m, 'hi_neck', [(x, 11.4, z) for x in (-2.4, 2.4) for z in (-29.4, -26.6, -24)], 2); block(m, 'hi_neck', (0, 10.4, -23), (4, 1, 8), M([ghost, '#e4fff4'], 'smooth'), glow=13, name='breath', edge=0); eye_pair(m, 'hi_neck', 4.06, 13.6, -22.4, "ee\ne.", dict(e=ghost), 15)
    for k in (1, -1): block(m, 'hi_neck', (3 * k, 16, -14), (2, 2, 8), gilt, rot=(22.5, 0, 0), origin=(3 * k, 16, -17), name='horn', edge=0); fin(m, 'hi_neck', (4 * k, 11, -16), M(gradient('#8a2f2a', '#c4503a', '#e88a5a'), 'plank'), 7, 7, sweep=1, rot=(0, 34 * k, 0))
    for x, z in ((-6, 9), (6, 4)): n = m.loose(f'rope{x}', (x, 12, z), 'body', (10, 0, 8)); card(m, n, (x * 1.5, 12, z), hanging(m.rng, ROPE, 2, 14), 90, hang=True, name='rope')
    barnacles(m, 'body', [(-7, 2, 14), (7, 14.6, 10), (-5, 14.4, 3)])


@mob('Stormsail Ray')
def _(m):
    manta(m, M(gradient('#1c2238', '#2c3654', '#465680', '#6d82ac', '#a4b8d4'), 'smooth', 1.2), M(gradient('#8fa0c0', '#c4d0e4', '#f0f6ff'), 'smooth'), '#fff27a', eye='#fff27a', span=24); m.kind = 'sky'
    bolt = sprite("..yy....\n.yy..yy.\nyyyyyy..\n...yy...\n..yy....", dict(y='#fff27a'))
    for k in (1, -1): m.plane('wing_' + 'lr'[k > 0], (7 if k > 0 else -15, 6.27, -3), (8, 5), bolt[:, ::k], axis='y', glow=14, name='bolt'); m.plane('wing_' + 'lr'[k > 0], (7 if k > 0 else -15, 4.13, -3), (8, 5), bolt[:, ::k], axis='y', glow=14, name='bolt')
    block(m, 'body', (0, 1.6, 0), (6, 2, 10), M(['#7ad8ff', '#fff9b8', '#ffffff'], 'smooth'), glow=14, name='charge'); block(m, 'tail', (0, 4, 26), (3, 2, 3), M(['#7ad8ff', '#fff9b8'], 'smooth'), glow=14, name='charge', edge=0)
    cloud = M(gradient('#4a5470', '#6f7c98', '#a0aec4', '#d6dfea'), 'snow', 1.2)
    for c, s in (((0, 7.4, 2), (9, 3, 9)), ((3, 9.6, 4), (5, 3, 5)), ((-3, 9, -1), (5, 2, 6))): block(m, 'body', c, s, cloud, name='cloud')


@mob('Cinderback Coelacanth')
def _(m):
    back, belly = CRUST, M(gradient('#5c2a1c', '#8f3f22', '#c9622c'), 'stone'); lobe = M(gradient('#2c2022', '#5c2c24', '#a8482a', '#f08a3a'), 'smooth')
    m.kind = 'shark'; m.bone('root', (0, 6, 0)); m.bone('body', (0, 6, 4), 'root'); m.bone('head', (0, 6, -7), 'body'); m.bone('jaw', (0, 4, -8), 'head'); m.bone('tail', (0, 6, 9), 'body'); m.bone('fluke', (0, 6, 18), 'tail')
    m.cube('body', (-6, 0, -8), (12, 13, 18), countershade(m, back, belly, 12, 13, 18, .25), name='body'); m.cube('head', (-5, 3, -17), (10, 9, 10), box(m.rng, back, 10, 9, 10), name='head'); m.cube('jaw', (-5, 0, -18), (10, 3, 12), box(m.rng, back, 10, 3, 12), name='jaw'); m.cube('tail', (-4, 2, 9), (8, 9, 10), box(m.rng, back, 8, 9, 10), name='tail')
    lava_cracks(m, ['body', 'head', 'tail'], count=4, length=9); block(m, 'jaw', (0, 2.8, -12), (8, 1, 9), LAVA, glow=15, name='lava', edge=0); fangs(m, 'jaw', [(x, 3, -17.4) for x in (-4, -1.4, 1.4, 4)], 2, up=True, mat=M('#3a3036', 'bone')); eye_pair(m, 'head', 5.07, 8, -15, "ee\nek", dict(e='#ffe25c', k='#2a0f0a'), 14)
    for i, (x, z, h) in enumerate(((0, -4, 6), (2.6, 2, 5), (-2.6, 4, 7))): block(m, 'body', (x, 13, z), (5, h, 5), back, name='vent'); block(m, 'body', (x, 13 + h, z), (3, 1, 3), LAVA, glow=15, name='lava', edge=0)
    for k in (1, -1):  # Fins on stalks, the mark of an old fish.
        s = 'r' if k > 0 else 'l'; m.bone('fin_' + s, (6 * k, 3, -4), 'body', (0, -14 * k, -20 * k)); block(m, 'fin_' + s, (8.5 * k, 2, -4), (6, 3, 4), back, name='lobe'); winged_fin(m, 'fin_' + s, k, 11 * k, 3.6, -8, 8, 9, lobe, lambda u, v: (v < 1 - .2 * u * u) & (v > .2 * u + .1 * ((u * 7) % 2 < 1)), '#ffb04a')
        block(m, 'body', (5 * k, -2, 6), (3, 3, 4), back, name='lobe'); winged_fin(m, 'body', k, 6 * k, -1, 4, 6, 7, lobe, lambda u, v: v > .3 * u, '#ffb04a')
    fin(m, 'fluke', (0, -1, 17), lobe, 10, 14, sweep=.6, ray='#ffb04a'); fin(m, 'body', (0, -4, 4), lobe, 6, 5, sweep=.6, ray='#ffb04a')
