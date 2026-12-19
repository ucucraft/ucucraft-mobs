"""Crabs, endermen and salamanders."""
from kit import *
from rigs import _loop

ZERO, HOLD = (0, 0, 0), [(0, (0, 0, 0)), (4, (0, 0, 0))]


# ---------------------------------------------------------------- crabs
def crab(m, shellm, legm, eye, claws=None, size=(16, 6, 12)):
    """Wide carapace, stalked eyes and two hinged pincers on a spider's eight legs."""
    rng = m.rng
    spider(m, legm, back=legm, leg=legm, eye=eye, rear=False, knee=shellm)
    m.cubes = [c for c in m.cubes if c.bone not in ('hi_head', 'body')]
    m.kind, m.face = 'crab', None
    w, h, d = size
    m.cube('rear', (-w / 2, 6.5, -4), size, box(rng, shellm, *size), name='carapace'); block(m, 'rear', (0, 5, 2), (w - 4, 2, d - 3), legm, name='belly')
    m.bones['rear']['pivot'] = (0, 8, 0)
    tip = (claws or shellm).but(colors=[shift(c, -.07) for c in (claws or shellm).ramp])
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'
        block(m, 'hi_head', (2.6 * k, 12, -4.2), (1, 3, 1), legm, name='stalk', edge=0); block(m, 'hi_head', (2.6 * k, 15, -4.2), (2, 2, 2), M([shift(eye, -.15), eye], 'smooth'), glow=12, name='eye', edge=0)
        block(m, 'hi_head', (2.6 * k, 15.4, -5.1), (.8, 1, .4), M(['#14121a', '#14121a'], 'smooth'), name='pupil', edge=0)
        n = m.bone('claw_' + s, (6 * k, 8, -3), 'body', (0, -14 * k, 0))
        big = k > 0  # The right claw is the crusher, the left one the cutter.
        pw, ph, x = (7, 6, 8 * k) if big else (5, 5, 7.6 * k)
        block(m, n, (7 * k, 7, -5), (3, 3, 5), legm, name='arm'); block(m, n, (x, 6.4, -8.6), (pw, ph, 5), claws or shellm, name='palm')
        # Fixed finger on the inside, hinged thumb on the outside.
        inner, outer = x - k * (pw / 2 - 1), x + k * (pw / 2 - 1.4)
        block(m, n, (inner, 6.8, -13.6), (2, ph - 1.4, 6), claws or shellm, name='finger'); block(m, n, (inner + .7 * k, 7.2, -16.6), (1, ph - 2.4, 2), tip, name='point', edge=0)
        p = m.bone('pinch_' + s, (outer, 8, -10.8), n)
        tw = 2.6 if big else 2
        block(m, p, (outer, 6.8, -13.8), (tw, ph - 1.4, 5.4), claws or shellm, name='thumb'); block(m, p, (outer - .7 * k, 7.2, -16.8), (1.4, ph - 2.4, 2), tip, name='point', edge=0)
        for z in (-12.4, -14.4): block(m, p, (outer - k * tw / 2, 8, z), (1, 1, 1), BONE, name='tooth', edge=0)
    block(m, 'hi_head', (0, 7, -4.8), (5, 2, 1), legm.but(colors=[shift(c, -.08) for c in legm.ramp]), name='mouth', edge=0)
    return m


def _crab(m, opt):
    rest = {('leg_' + s + n, 'rotation'): (lambda t, k=i: (0, 1.5 * sin(t + k * .25), 1.2 * sin(t + k * .25 + .2))) for s in 'rl' for i, n in enumerate('1234')}
    # Idle claws test the air and click twice.
    click = lambda t: 22 * max(0, sin(4 * t)) if t < .5 else 0
    hands = lambda a: {**{('claw_' + s, 'rotation'): (lambda t, k=k: (a + 4 * sin(t + .25 * k), 3 * k * cos(t), 0)) for s, k in (('r', 1), ('l', -1))}}
    _loop(m, 'idle', 4, {**rest, **hands(2), ('pinch_r', 'rotation'): lambda t: (0, click(t), 0), ('pinch_l', 'rotation'): lambda t: (0, -click((t + .5) % 1), 0),
                         ('rear', 'rotation'): lambda t: (1.2 * sin(t), 0, 0), ('body', 'position'): lambda t: (0, .25 * sin(t), 0)})
    m.anims['idle']['step'] = .125
    phase, walk = {'1': .75, '2': .25, '3': .5, '4': 0.}, {}
    for s, k in (('r', 1), ('l', -1)):
        for n, p in phase.items():
            walk['leg_' + s + n, 'rotation'] = (lambda t, k=k, p=p + (0 if k > 0 else .5): (0, k * 21 * cos(t + p), k * 20 * max(0, sin(t + p))))
    _loop(m, 'walk', .8, {**walk, **hands(6), ('pinch_r', 'rotation'): lambda t: (0, 6 + 6 * sin(t), 0), ('pinch_l', 'rotation'): lambda t: (0, -6 - 6 * sin(t), 0),
                          ('rear', 'rotation'): lambda t: (1.5 * cos(2 * t), 0, 3 * sin(t)), ('body', 'position'): lambda t: (0, .5 * abs(sin(2 * t)), 0)}, True)
    tracks = {('body', 'rotation'): ease([(0, ZERO), (.2, (15, -8, 0)), (.36, (-8, 10, 0)), (.5, (-5, -8, 0)), (.66, (-3, -6, 0)), (1, ZERO)]),
              ('body', 'position'): ease([(0, ZERO), (.2, (0, 2, 3)), (.36, (0, .4, -6)), (.5, (0, .4, -6)), (.66, (0, 0, -4)), (1, ZERO)])}
    for s, k, late in (('r', 1, 0), ('l', -1, .14)):  # Crusher first, then the cutter.
        tracks['claw_' + s, 'rotation'] = ease([(0, ZERO), (.2, (52, -26 * k, 0)), (.24 + late, (48, -24 * k, 0)), (.36 + late, (-10, 20 * k, 0)), (.5 + late, (-6, 18 * k, 0)), (1, ZERO)])
        tracks['claw_' + s, 'position'] = ease([(0, ZERO), (.2, (0, 2, 3)), (.24 + late, (0, 2, 3)), (.36 + late, (0, 0, -6)), (.5 + late, (0, 0, -5)), (1, ZERO)])
        tracks['pinch_' + s, 'rotation'] = ease([(0, ZERO), (.16, (0, 46 * k, 0)), (.34 + late, (0, 46 * k, 0)), (.4 + late, (0, -7 * k, 0)), (.62 + late, (0, -7 * k, 0)), (1, ZERO)])
    for s, k in (('r', 1), ('l', -1)):
        tracks['leg_' + s + '1', 'rotation'] = ease([(0, ZERO), (.2, (0, 0, 14 * k)), (.36, (0, 10 * k, -4 * k)), (1, ZERO)])
        tracks['leg_' + s + '4', 'rotation'] = ease([(0, ZERO), (.2, (0, 0, -10 * k)), (.36, (0, 12 * k, 4 * k)), (1, ZERO)])
    m.anim('attack', .6, tracks, False); m.anims['attack']['step'] = .05
    # A party: claws pumped overhead in turn, a bounce on every beat, the shell wiggling, legs shuffling.
    shuffle = {('leg_' + s + n, 'rotation'): (lambda t, k=k, p=p: (0, k * 12 * cos(2 * t + p), k * 14 * max(0, sin(2 * t + p))))
               for s, k in (('r', 1), ('l', -1)) for n, p in (('1', 0), ('2', 1.6), ('3', 3.1), ('4', 4.7))}
    _loop(m, 'dance', .8, {**shuffle,
                           ('claw_r', 'rotation'): lambda t: (40 + 32 * sin(t), -12 + 8 * cos(t), 0),
                           ('claw_l', 'rotation'): lambda t: (40 - 32 * sin(t), 12 + 8 * cos(t), 0),
                           ('pinch_r', 'rotation'): lambda t: (0, 24 * max(0, sin(2 * t)), 0),
                           ('pinch_l', 'rotation'): lambda t: (0, -24 * max(0, -sin(2 * t)), 0),
                           ('body', 'position'): lambda t: (1.4 * sin(t), 1.8 * abs(sin(t)), 0),
                           ('body', 'rotation'): lambda t: (0, 12 * sin(t), 0),
                           ('rear', 'rotation'): lambda t: (0, 0, 8 * sin(2 * t))})
    # Claws held wide in a threat while it stands its ground.
    m.anim('aggro', 1.2, {**{('claw_' + s, 'rotation'): (lambda t, k=k: (44 + 5 * sin(t), -16 * k, 0)) for s, k in (('r', 1), ('l', -1))}, **{('pinch_' + s, 'rotation'): (lambda t, k=k: (0, k * (16 + 16 * sin(2 * t)), 0)) for s, k in (('r', 1), ('l', -1))}})
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.35, (8, 0, 6)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (.45, (0, 0, 180)), (1, (0, 0, 180))]), ('root', 'position'): ease([(0, ZERO), (.22, (0, 16, 0)), (.45, (0, 13, 0)), (1, (0, 13, 0))]),
                          **{('claw_' + s, 'rotation'): ease([(0, ZERO), (.5, (30, 0, 0)), (.8, (-30, 24 * k, 0)), (1, (-34, 26 * k, 0))]) for s, k in (('r', 1), ('l', -1))},
                          **{('leg_' + s + n, 'rotation'): ease([(0, ZERO), (.45, ZERO), (.7, (0, 0, -30 * k)), (1, (0, 0, -34 * k))]) for s, k in (('r', 1), ('l', -1)) for n in '1234'}}, False)


# ---------------------------------------------------------------- endermen
ENDER_FACE = """
........
........
........
........
ewe..ewe
........
........
........"""


def enderman(m, skin, eye='#e45cf0', core='#ffd5ff', face=ENDER_FACE, limbs=None, hands=None, level=14):
    """Three blocks tall and mostly limbs. The skull lifts off a fixed maw when it screams."""
    rng = m.rng
    m.kind, m.face, m.head = 'enderman', None, 'skull'
    m.bone('root', (0, 0, 0)); m.bone('body', (0, 26, 0), 'root'); m.bone('hi_head', (0, 38, 0), 'body'); m.bone('skull', (0, 38, 0), 'hi_head')
    for s, k in (('r', 1), ('l', -1)):
        m.bone('arm_' + s, (5 * k, 36, 0), 'body'); m.bone('leg_' + s, (2 * k, 27, 0), 'root')
    m.shadow = (10, 46)
    # The maw also hides the eyes that the client draws on the hidden enderman, so it must stay solid and still.
    maw = M(['#08060c', '#120c18', '#1c1226'], 'smooth')
    m.cube('hi_head', (-4, 38, -4), (8, 8, 8), box(rng, maw, 8, 8, 8, edge=0), inflate=.2, name='maw')
    head = box(rng, skin, 8, 8, 8)
    colors = dict(e=eye, w=core, k=skin.ramp[0], l=skin.ramp[-1], d=skin.ramp[1])
    stamp(head.front, face, colors)
    m.cube('skull', (-4, 38, -4), (8, 8, 8), head, inflate=.3, name='head')
    m.plane('skull', (-4, 38, -4.38), (8, 8), sprite(''.join(c if c in 'ew\n' else '.' for c in face), colors), name='eyes', glow=level); m.cubes[-1].faces = ('north',)
    m.cube('body', (-4, 26, -2), (8, 12, 4), box(rng, skin, 8, 12, 4), name='torso')
    for s, k in (('r', 1), ('l', -1)):
        arm = box(rng, limbs or skin, 2, 30, 2, edge=0)
        if hands is not None: cover(rng, arm, hands, 7, 2, .2, up=True)
        m.cube('arm_' + s, (5 * k - 1, 8, -1), (2, 30, 2), arm, name='arm')
        leg = box(rng, limbs or skin, 2, 27, 2, edge=0)
        if hands is not None: cover(rng, leg, hands, 6, 2, .2, up=True)
        m.cube('leg_' + s, (2 * k - 1, 0, -1), (2, 27, 2), leg, name='leg')
    return m


def robe(m, mat, length=9, jag=2, sleeve=0, holes=0., inflate=.4, trim=None):
    """Cloth for the long torso, with optional sleeves."""
    shell(m, 'body', (-4, 26, -2), (8, 12, 4), mat, length, jag, inflate, .25, holes=holes, name='robe')
    if trim is not None: m.cubes[-1].box.front[:, 3:5] = [*rgb(trim).astype(int), 255]
    if sleeve:
        for s, k in (('r', 1), ('l', -1)): shell(m, 'arm_' + s, (5 * k - 1, 26, -1), (2, 12, 2), mat, sleeve, jag, inflate + .1, .3, name='sleeve')


def _enderman(m, opt):
    a = opt.get('arms', 4)
    legs = {('leg_r', 'rotation'): HOLD, ('leg_l', 'rotation'): HOLD, ('root', 'position'): HOLD}
    _loop(m, 'idle', 4, {**legs, ('arm_r', 'rotation'): lambda t: (a + 2.5 * sin(t), 0, 3 + 1.4 * cos(t)), ('arm_l', 'rotation'): lambda t: (a - 2.5 * sin(t), 0, -3 - 1.4 * cos(t)),
                         ('body', 'rotation'): lambda t: (.8 * sin(t), 1.2 * cos(t), 0), ('skull', 'rotation'): lambda t: (0, 0, 2.4 * sin(t + .3)), ('skull', 'position'): HOLD})
    _loop(m, 'walk', 1.2, {('leg_r', 'rotation'): lambda t: (21 * sin(t), 0, 0), ('leg_l', 'rotation'): lambda t: (-21 * sin(t), 0, 0),
                           ('arm_r', 'rotation'): lambda t: (a - 15 * sin(t), 0, 3), ('arm_l', 'rotation'): lambda t: (a + 15 * sin(t), 0, -3),
                           ('body', 'rotation'): lambda t: (-3, 2.5 * sin(t), 0), ('root', 'position'): lambda t: (0, -.8 + .9 * abs(cos(t)), 0), ('skull', 'position'): [(0, ZERO), (1.2, ZERO)]}, True)
    shiver = lambda t: (.35 * sin(5 * t), 5 + .5 * sin(7 * t), 0)
    _loop(m, 'chase', 1.0, {('leg_r', 'rotation'): lambda t: (27 * sin(t) + 4, 0, 0), ('leg_l', 'rotation'): lambda t: (-27 * sin(t) + 4, 0, 0),
                            ('arm_r', 'rotation'): lambda t: (64 + 20 * sin(2 * t), 0, 10 + 6 * cos(t)), ('arm_l', 'rotation'): lambda t: (64 - 20 * sin(2 * t), 0, -10 - 6 * cos(t)),
                            ('body', 'rotation'): lambda t: (-13, 4 * sin(t), 0), ('root', 'position'): lambda t: (0, -1.2 + 1.8 * abs(cos(t)), 0),
                            ('hi_head', 'rotation'): lambda t: (9, 0, 0), ('skull', 'position'): shiver, ('skull', 'rotation'): lambda t: (3 * sin(6 * t), 0, 3 * sin(4 * t))}, True)
    m.anims['chase']['step'] = .05
    m.anim('aggro', 1, {('skull', 'position'): shiver, ('skull', 'rotation'): lambda t: (3 * sin(6 * t), 0, 3 * sin(4 * t)), ('arm_r', 'rotation'): lambda t: (22 + 4 * sin(5 * t), 0, 16), ('arm_l', 'rotation'): lambda t: (22 - 4 * sin(5 * t), 0, -16)})
    m.anims['aggro']['step'] = .05
    m.anim('carry', 4, {('arm_r', 'rotation'): lambda t: (28 + 1.5 * sin(t), 0, 2.5), ('arm_l', 'rotation'): lambda t: (28 + 1.5 * sin(t), 0, -2.5)})
    m.anim('attack', .5, {('arm_r', 'rotation'): ease([(0, (a, 0, 3)), (.26, (148, 0, 26)), (.5, (36, 0, -24)), (.66, (30, 0, -22)), (1, (a, 0, 3))]), ('arm_l', 'rotation'): ease([(0, (a, 0, -3)), (.32, (138, 0, -24)), (.58, (34, 0, 22)), (.7, (28, 0, 20)), (1, (a, 0, -3))]),
                          ('hi_head', 'rotation'): ease([(0, ZERO), (1, ZERO)]), ('body', 'rotation'): ease([(0, (-4, 0, 0)), (.26, (-3, -5, 0)), (.52, (-19, 5, 0)), (1, (-4, 0, 0))]), ('skull', 'position'): ease([(0, (0, 4, 0)), (.3, (0, 6, 0)), (.6, (0, 5, 0)), (1, (0, 4, 0))])}, False)
    m.anims['attack']['step'] = .05
    m.anim('hurt', .3, {('hi_head', 'rotation'): ease([(0, ZERO), (1, ZERO)]), ('body', 'rotation'): ease([(0, ZERO), (.35, (-10, 5, 0)), (1, ZERO)]), ('skull', 'position'): ease([(0, ZERO), (.35, (0, 5, 0)), (1, ZERO)])}, False)
    # The hidden body falls on the same side by this curve. Falling with it keeps its eyes inside the head.
    fall = [(0, ZERO)] + [(t / 20, (0, 0, 90 * min(1, ((t + 1.5) / 12.5) ** .5))) for t in (1, 2, 3, 5, 7, 9, 11)] + [(1, (0, 0, 90))]
    m.anim('death', 1.0, {('root', 'rotation'): fall, ('root', 'position'): ease([(0, ZERO), (.6, (0, 2, 0)), (1, (0, 2, 0))]),
                          ('skull', 'position'): ease([(0, (0, 6, 0)), (.6, (0, 5, 0)), (1, (0, 1, 0))]), ('arm_r', 'rotation'): ease([(0, (a, 0, 3)), (.4, (70, 0, 30)), (1, (20, 0, 14))]), ('arm_l', 'rotation'): ease([(0, (a, 0, -3)), (.4, (50, 0, -50)), (1, (10, 0, -20))]),
                          ('root', 'scale'): ease([(0, (1, 1, 1)), (.7, (1, 1, 1)), (1, (1.1, .9, .04))])}, False)


# ---------------------------------------------------------------- salamanders
def salamander(m, back, belly, eye='#15131a', glow=None, spots=None, gills=None, tailfin=None, crest=None, warts=None, toes=None, blind=False, smile=True):
    """Broad flat head, splayed feet and a spine that bends in four places."""
    rng = m.rng
    m.kind, m.face = 'salamander', None
    m.bone('root', (0, 0, 0)); m.bone('body', (0, 4, 0), 'root'); m.bone('hi_head', (0, 4.6, -6), 'body'); m.bone('jaw', (0, 3.4, -6.4), 'hi_head')
    m.bone('waist', (0, 4, 2), 'body'); m.bone('tail0', (0, 4, 8.6), 'waist'); m.bone('tail1', (0, 4, 15), 'tail0'); m.bone('tail2', (0, 4, 21), 'tail1')
    m.shadow = (14, 9)

    def hull(w, h, d, low=None):
        b = box(rng, back, w, h, d)
        cover(rng, b, belly, low if low is not None else max(1, h * .34), .6, .1, up=True, shadow=False); b.bottom[:] = belly.paint(rng, b.d, b.w, True, -.1)
        if spots is not None:  # Bold blotches, denser along the back.
            for view, share in ((b.top, .34), (b.side[:max(1, h - 2)], .2)):
                if view.size:
                    field = noise(rng, view.shape[0], view.shape[1], 2.1, 2.1)
                    mask = field > np.quantile(field, 1 - share)
                    view[mask] = spots.paint(rng, view.shape[0], view.shape[1], True)[mask]
        return b
    m.cube('hi_head', (-4, 3.6, -13), (8, 4, 8), hull(8, 4, 8, 0), name='head'); m.cube('hi_head', (-3, 3.8, -15), (6, 3, 2), hull(6, 3, 2, 0), name='snout')
    j = box(rng, belly, 8, 2, 8); m.cube('jaw', (-3.5, 2, -13), (7, 2, 8), box(rng, belly, 7, 2, 8), name='jaw'); block(m, 'jaw', (0, 2.2, -14), (5, 1.6, 2), belly, name='jaw', edge=0)
    m.plane('jaw', (-3, 4.02, -12.6), (6, 7), M(['#7a2c3a', '#a8485a', '#cf7480'], 'smooth').paint(rng, 7, 6, True), axis='y', name='tongue')
    if not blind:
        for k in (1, -1):
            block(m, 'hi_head', (3 * k, 7, -10.6), (2.4, 1.8, 2.6), back, name='brow', edge=0)
            m.plane('hi_head', ((4.28 if k > 0 else -4.28), 6.8, -11.6), (2, 2), sprite("ew\nee" if k > 0 else "we\nee", dict(e=glow or eye, w='#fffbe8')), axis='x', glow=14 if glow else 0, name='eye')
            m.plane('hi_head', (3 * k - 1, 6.8, -11.96), (2, 2), sprite("we\nee" if k < 0 else "ew\nee", dict(e=glow or eye, w='#fffbe8')), glow=14 if glow else 0, name='eye'); m.cubes[-1].faces = ('north',)
    for k in (1, -1): block(m, 'hi_head', (1.2 * k, 6.2, -15.1), (.8, .6, .4), M([back.ramp[0]] * 2, 'smooth'), name='nostril', edge=0)
    m.cube('body', (-3.5, 2, -6), (7, 5, 8), hull(7, 5, 8), name='chest'); m.cube('waist', (-3.5, 2, 1.6), (7, 5, 7), hull(7, 5, 7), inflate=-.12, name='waist')
    m.cube('tail0', (-2.5, 2, 8), (5, 4, 7), hull(5, 4, 7), name='tail'); m.cube('tail1', (-2, 2.2, 14.6), (4, 3, 6), hull(4, 3, 6, 1), inflate=-.1, name='tail'); m.cube('tail2', (-1, 2.5, 20.4), (2, 2, 6), hull(2, 2, 6, 0), name='tail')
    for s, k, bone, z, turn in (('rf', 1, 'body', -4, -20), ('lf', -1, 'body', -4, -20), ('rb', 1, 'waist', 6, 22), ('lb', -1, 'waist', 6, 22)):
        n = m.bone('leg_' + s, (3 * k, 4, z), bone, (0, turn * k * -1, 0))
        block(m, n, (5 * k, 2.6, z), (5, 2, 3), back, name='thigh', edge=0); block(m, n, (7 * k, .4, z), (2.4, 3, 2.6), back, name='shin', edge=0)
        block(m, n, (7.6 * k, 0, z - .8), (4, .8, 4), toes or belly, name='foot', edge=0)
        for dz in (-3, -1.2, .6): block(m, n, (8.4 * k + (.8 * k if dz == -1.2 else 0), 0, z + dz), (1.6, .7, .9), toes or belly, name='toe', edge=0)
    if gills is not None:
        for k in (1, -1):
            for i, (y, tilt) in enumerate(((7, 38), (5.6, 8), (4.2, -20))):
                g = m.loose(f"gill_{'r' if k > 0 else 'l'}{i}", (4 * k, y, -6.4), 'hi_head', (0, 7 * k, 6 * k), beats=1, phase=i * .12, rot=(0, -34 * k, tilt * k)); art = sprite("f.f.f..\nsssssss\n.f.f.f.", dict(s=gills.ramp[1], f=gills.ramp[-1]))
                m.plane(g, (4 * k if k > 0 else -11, y - 1.5, -6.4), (7, 3), art if k < 0 else art[:, ::-1], name='gill')
    if tailfin is not None:
        for b, y, z, w, h in (('tail0', 5.6, 9, 6, 3), ('tail1', 4.8, 14.6, 6, 4), ('tail2', 4, 20.4, 7, 4)): fin(m, b, (0, y, z), tailfin, w, h, sweep=.35, axis='x', ray=tailfin.ramp[1])
    if crest is not None: crest(m)
    if warts is not None:
        for b, x, y, z in (('body', 2, 6.8, -4), ('body', -2.2, 6.8, -1), ('waist', 1.6, 6.8, 3.4), ('waist', -1.4, 6.8, 6.4), ('tail0', 1, 5.8, 10.6)): block(m, b, (x, y, z), (2, 1, 2), warts, name='wart', edge=0)
    return m


def _salamander(m, opt):
    wave = [b for b in ('waist', 'tail0', 'tail1', 'tail2') if b in m.bones]
    legs = {('leg_' + n, 'rotation'): HOLD for n in ('rf', 'lf', 'rb', 'lb')}
    _loop(m, 'idle', 4, {**legs, ('body', 'scale'): lambda t: (1 + .016 * sin(2 * t), 1 + .022 * sin(2 * t), 1), ('hi_head', 'rotation'): lambda t: (2 * sin(2 * t), 7 * sin(t), 0), ('jaw', 'rotation'): lambda t: (-2 - 2 * sin(2 * t), 0, 0),
                         ('root', 'position'): HOLD, **{(b, 'rotation'): (lambda t, i=i: (0, (3 + 4 * i) * sin(t - .12 * i), 0)) for i, b in enumerate(wave)}})

    def gait(yaw, lift, bend, head):
        out = {('body', 'rotation'): lambda t: (0, bend * sin(t), 0), ('hi_head', 'rotation'): lambda t: (head, -bend * 1.5 * sin(t), 0), **{(b, 'rotation'): (lambda t, i=i: (0, -bend * (1.7 + .25 * i) * sin(t - .13 * i), 0)) for i, b in enumerate(wave)}}
        for s, k, p in (('rf', 1, 0), ('lf', -1, .5), ('rb', 1, .5), ('lb', -1, 0)):  # Opposite corners step together.
            out['leg_' + s, 'rotation'] = lambda t, k=k, p=p: (0, -k * yaw * cos(t + p), k * lift * max(0, sin(t + p)))
        return out
    _loop(m, 'walk', .8, {**gait(30, 20, 9, 0), ('jaw', 'rotation'): lambda t: (0, 0, 0)}, True)
    _loop(m, 'chase', .5, {**gait(40, 26, 14, 6), ('jaw', 'rotation'): lambda t: (-20 - 6 * sin(2 * t), 0, 0), ('root', 'position'): lambda t: (0, .9 * abs(sin(t)), 0)}, True)
    m.anims['chase']['step'] = .05
    m.anim('attack', .5, {('jaw', 'rotation'): ease([(0, ZERO), (.28, (-46, 0, 0)), (.44, (-40, 0, 0)), (.54, (2, 0, 0)), (1, ZERO)]), ('hi_head', 'rotation'): ease([(0, ZERO), (.28, (24, 0, 0)), (.46, (-6, 0, 0)), (.6, (-4, 16, 0)), (.74, (-2, -12, 0)), (1, ZERO)]),
                          ('body', 'rotation'): ease([(0, ZERO), (.28, (12, 0, 0)), (.46, (-4, 0, 0)), (1, ZERO)]), ('body', 'position'): ease([(0, ZERO), (.28, (0, 1, 4)), (.46, (0, 1.6, -7)), (.6, (0, 0, -5)), (1, ZERO)]),
                          ('tail0', 'rotation'): ease([(0, ZERO), (.28, (14, 20, 0)), (.5, (-4, -20, 0)), (1, ZERO)])}, False); m.anims['attack']['step'] = .05
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.35, (6, 14, 10)), (1, ZERO)]), ('waist', 'rotation'): ease([(0, ZERO), (.35, (0, -26, 0)), (1, ZERO)]), ('jaw', 'rotation'): ease([(0, ZERO), (.35, (-30, 0, 0)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (.16, (0, 0, -12)), (.48, (0, 0, 180)), (1, (0, 0, 180))]), ('root', 'position'): ease([(0, ZERO), (.26, (0, 13, 0)), (.48, (0, 8, 0)), (1, (0, 8, 0))]), ('jaw', 'rotation'): ease([(0, (-30, 0, 0)), (1, (-18, 0, 0))]),
                          **{(b, 'rotation'): ease([(0, ZERO), (.3, (0, 24, 0)), (.6, (0, -22, 0)), (1, (0, -12 - 6 * i, 0))]) for i, b in enumerate(wave)}, **{('leg_' + s, 'rotation'): ease([(0, ZERO), (.5, ZERO), (.8, (0, 0, 34 * k)), (1, (0, 0, 30 * k))]) for s, k in (('rf', 1), ('lf', -1), ('rb', 1), ('lb', -1))}}, False)


EXTRA.update(crab=_crab, enderman=_enderman, salamander=_salamander)
