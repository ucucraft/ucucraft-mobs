"""Rigs for the threats of the open sea: worms, eels, squid, long necks, wrecks and living mines."""
from creatures import *

ZERO = (0, 0, 0)
TOOTH = M('#f0ead6', 'bone')


def eye_pair(m, bone, x, y, z, art, colors, glow=0):
    """The same eye on both sides of a head. The picture is drawn for the right side."""
    img = sprite(art, colors)
    for k in (1, -1):
        m.plane(bone, (x * k, y, z), (img.shape[1], img.shape[0]), img if k > 0 else img[:, ::-1], axis='x', glow=glow, name='eye')


def countershade(m, back, belly, w, h, d, share=.4):
    b = box(m.rng, back, w, h, d); cover(m.rng, b, belly, max(1, round(h * share)), .7, .1, up=True, shadow=False)
    b.bottom[:] = belly.paint(m.rng, b.bottom.shape[0], b.bottom.shape[1], True)
    return b


def fangs(m, bone, places, h=2, up=False, mat=TOOTH):
    """Teeth at (x, y, z). They hang from y, or stand on it."""
    for i, (x, y, z) in enumerate(places):
        t = h + i % 2; block(m, bone, (x, y if up else y - t, z), (1, t, 1), mat, name='tooth', edge=0)


def forked(m, bone, at, mat, w=7, h=11, ray=None, crescent=.5):
    """Upright tail fin. Its root is at the front edge."""
    art = mat.paint(m.rng, h, w); mid = (h - 1) / 2
    for j in range(h):
        for i in range(w):
            far, off = i / (w - 1), abs(j - mid) / mid
            if off > .22 + far * .85 or far > crescent + off * (1.05 - crescent): art[j, i] = 0
            elif ray is not None and (j % 3 == 0): art[j, i, :3] = mix(ray, mat.ramp[2], .5)
    m.plane(bone, (at[0], at[1] - h / 2, at[2]), (w, h), art[:, ::-1], axis='x', name='fluke')


# ---------------------------------------------------------------- chains: worm, snake, eel
def chain(m, sizes, step, mats, y=5, z=0, parent='body', overlap=1):
    """Segments nested head to tail, so one small bend at every joint makes a whole wave."""
    m.links = []
    for i, (w, h) in enumerate(sizes):
        n = m.bone(f'seg{i}', (0, y, z), parent); mat = mats(i)
        art = mat if isinstance(mat, Box) else box(m.rng, mat, w, h, step + overlap)
        m.cube(n, (-w / 2, y - h / 2, z), (w, h, step + overlap), art, name='segment', inflate=.02 * (i % 2))
        m.links.append(n); parent = n; z += step
    return parent, z


def _chain(m, opt):
    side, lift = opt.get('side', 13), opt.get('lift', 2)
    def wave(gain, beats):
        out = {(b, 'rotation'): (lambda t, i=i: (lift * gain * sin(beats * t - i * .16 + .25), side * gain * sin(beats * t - i * .16), 0)) for i, b in enumerate(m.links)}
        if 'head' in m.bones: out['head', 'rotation'] = lambda t: (0, -side * .8 * gain * sin(beats * t + .12), 0)
        if 'jaw' in m.bones: out['jaw', 'rotation'] = lambda t: (-3 - 3 * sin(t), 0, 0)
        return out
    for n, l, g, q in (('idle', 4, .7, 2), ('walk', 1.6, 1, 1)):
        m.anim(n, l, m.add_sways(wave(g, q), l, n == 'walk')); m.anims[n]['step'] = .1
    lunge = {('body', 'position'): ease([(0, ZERO), (.35, (0, 1, 4)), (.55, (0, 0, -9)), (1, ZERO)])}
    if 'head' in m.bones: lunge['head', 'rotation'] = ease([(0, ZERO), (.35, (22, 0, 0)), (.55, (-6, 0, 0)), (1, ZERO)])
    if 'jaw' in m.bones: lunge['jaw', 'rotation'] = ease([(0, ZERO), (.35, (-46, 0, 0)), (.55, (4, 0, 0)), (1, ZERO)])
    m.anim('attack', .5, lunge, False)
    # Curls up tight before a discharge.
    coil = ease([(0, (0, 0, 0)), (.55, (0, 1, 0)), (.75, (0, 1.05, 0)), (.84, (0, -.2, 0)), (1, ZERO)])
    m.anim('rear', 1.6, {**{(b, 'rotation'): (lambda t: (0, 38 * coil(t)[1], 0)) for b in m.links[1:]}, ('body', 'scale'): ease([(0, (1, 1, 1)), (.7, (1.06, 1.06, 1.06)), (.8, (1.22, 1.22, 1.22)), (1, (1, 1, 1))])}, False)
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.35, (0, 14, 12)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (.7, (0, 0, 170)), (1, (0, 0, 180))])}, False)


# ---------------------------------------------------------------- eight arms: octopus and kraken
def octo(m, skin, under, eye, mantle=(12, 11, 13), reach=(9, 9), thick=4, tip=None, point=False, claws=None, y=7):
    """The mantle trails behind, the eyes sit where the arms meet, and the arms point ahead."""
    m.kind = 'octo'; w, h, d = mantle
    m.bone('root', (0, y, 0)); m.bone('body', (0, y, 0), 'root'); m.bone('mantle', (0, y + 1, 3), 'body'); m.arms = []
    m.cube('body', (-w / 2 + 1, y - 4, -5), (w - 2, 8, 9), countershade(m, skin, under, w - 2, 8, 9, .3), name='head')
    m.cube('mantle', (-w / 2, y - h / 2 + 1, 3), mantle, countershade(m, skin, under, w, h, d, .3), name='body')
    z = 3 + d
    for i in range(3 if point else 1):
        s = (w - 3 - i * 3, h - 3 - i * 3, 5 if point else 2); m.cube('mantle', (-s[0] / 2, y + 1 - s[1] / 2, z), s, box(m.rng, skin, *s), name='body'); z += s[2]
    pupil = "eeee\nekke\neeee" if w < 16 else ".eeee.\neekkee\neekkee\n.eeee."
    for k in (1, -1):
        block(m, 'body', ((w / 2 - .6) * k, y + .6, -1.5), (2, 4, 5), skin, name='brow')
    eye_pair(m, 'body', w / 2 + .46, y + (1.2 if w < 16 else .4), -3.4 - (w >= 16), pupil, dict(e=eye, k='#120e18'), 13)
    block(m, 'body', (0, y - 2, -6.4), (3, 3, 3), M('#2a2026', 'bone'), name='beak')
    for i in range(8):
        a = TAU_ * (i + .5) / 8; ax, ay = math.cos(a), math.sin(a)
        x0, y0 = ax * (w / 2 - 2.4), y - 1 + ay * 2.6
        spread = (ay * 16, -ax * 24, 0); parent, z0 = 'body', -4.5
        for j, l in enumerate(reach):
            t = max(1, thick - j - (i % 2)); n = m.bone(f'arm{i}_{j}', (x0, y0, z0), parent, spread if j == 0 else (-ay * 9, ax * 12, 0)); parent = n
            c = box(m.rng, tip if tip is not None and j == len(reach) - 1 else skin, t, t, l); c.bottom[:] = under.paint(m.rng, l, t, True); c.bottom[::2, t // 2] = [*rgb('#f3e6d6').astype(int), 255]
            m.cube(n, (x0 - t / 2, y0 - t / 2, z0 - l), (t, t, l), c, name='tentacle'); z0 -= l
        if claws is not None: block(m, parent, (x0, y0 - .5, z0 - 1), (1, 3, 1), claws, rot=(-45, 0, 0), name='hook', edge=0)
        m.arms.append((i, ax, ay, len(reach)))


def _octo(m, opt):
    def pose(f):
        return {(f'arm{i}_{j}', 'rotation'): (lambda t, i=i, j=j, ax=ax, ay=ay: f(t, i, j, ax, ay)) for i, ax, ay, n in m.arms for j in range(n)}
    drift = lambda g, q: lambda t, i, j, ax, ay: (g * sin(q * t + i * .13 - j * .18) + ay * g * .6 * sin(q * t), g * cos(q * t + i * .17 - j * .18) - ax * g * .6 * sin(q * t), 0)
    for n, l, g in (('idle', 4, 7), ('walk', 1.6, 11)):
        m.anim(n, l, m.add_sways({**pose(drift(g, 1)), ('mantle', 'scale'): lambda t: (1 + .05 * sin(t), 1 + .05 * sin(t), 1 - .07 * sin(t)), ('body', 'position'): lambda t: (0, .8 * sin(t), 1.4 * sin(t))}, l, n == 'walk')); m.anims[n]['step'] = .2
    # Arms open like a hand, then close on whatever is in front.
    grab = ease([(0, (0, 0, 0)), (.38, (1, 0, 0)), (.58, (-.7, 0, 0)), (1, ZERO)])
    m.anim('attack', .7, {**pose(lambda t, i, j, ax, ay: (ay * 34 * grab(t)[0], -ax * 34 * grab(t)[0], 0)), ('body', 'position'): ease([(0, ZERO), (.38, (0, 0, 4)), (.58, (0, 0, -7)), (1, ZERO)])}, False)
    # The upper arms go up and come down on a deck.
    slam = ease([(0, (0, 0, 0)), (.45, (1, 0, 0)), (.62, (1.05, 0, 0)), (.76, (-.25, 0, 0)), (1, ZERO)])
    m.anim('rear', 1.6, {**pose(lambda t, i, j, ax, ay: ((58 if j == 0 else 14) * slam(t)[0] * (ay > 0) + 6 * sin(t + i * .2) * slam(t)[0], 0, 0)), ('body', 'rotation'): lambda t: (24 * slam(t)[0], 0, 0), ('body', 'position'): lambda t: (0, 5 * slam(t)[0], 0)}, False)
    m.anims['rear']['step'] = .1
    m.anim('hurt', .3, {('mantle', 'scale'): ease([(0, (1, 1, 1)), (.4, (.85, 1.12, .9)), (1, (1, 1, 1))])}, False)
    m.anim('death', 1.0, {**pose(lambda t, i, j, ax, ay: (-ay * 30 * t, ax * 30 * t, 0)), ('root', 'rotation'): ease([(0, ZERO), (1, (0, 0, 160))]), ('mantle', 'scale'): ease([(0, (1, 1, 1)), (1, (1.1, .5, 1))])}, False)


# ---------------------------------------------------------------- the kraken
KRAKEN_ARMS = (  # yaw from the front, base pitch, curl at every joint, how much it joins a strike
    (16, 12, 16, 1), (76, 4, 14, .8), (114, -4, 10, .45), (150, -12, 4, .15))
KRAKEN_SEGMENTS = ((9, 6), (8, 6), (8, 5), (7, 4), (6, 3), (5, 2))


def kraken(m, skin, under, eye, sucker='#f6e4dc', waterline=11):
    """Most of it stays under. A domed mantle and two lamp eyes break the surface, and the arms rise
    out of the water around it, curled back, with their suckers showing."""
    m.kind = 'kraken'; y = waterline
    m.bone('root', (0, y, 0)); m.bone('body', (0, y, 0), 'root'); m.tentacles = []
    m.cube('body', (-11, y - 7, -9), (22, 14, 18), countershade(m, skin, under, 22, 14, 18, .35), name='head')
    # Heavy brows over the eyes, and the beak low at the front where the arms meet.
    for k in (1, -1):
        block(m, 'body', (9.5 * k, y + 5, -4), (4, 3, 11), skin, name='brow')
        block(m, 'body', (10.6 * k, y + 2.4, 3), (2, 2, 6), skin, name='brow')
    # Lamp eyes on bulges at the front corners, so they stare ahead as well as to the side.
    lamp = dict(o=mix(eye, '#1a0c10', .5), y=eye, w=mix(eye, '#fff6d0', .5), k='#0c0710')
    for k in (1, -1):
        block(m, 'body', (11 * k, y - 1, -6.5), (6, 9, 8), skin, name='head')
        block(m, 'body', (11 * k, y + 7.6, -6.5), (6, 2, 7), skin, name='brow')
    eye_pair(m, 'body', 14.06, y + .5, -10.5, "..ooooo..\n.oywyyyo.\noyyyyyyyo\nykkkkkkky\noyyyyyyyo\n.oyyyyyo.\n..ooooo..", lamp, 14)
    for k in (1, -1):
        art = sprite("oooo.\nwyyyo\nyyyyy\nkkkky\nyyyyy\nyyyyo\noooo.", lamp)
        m.plane('body', (9 if k > 0 else -14, y + .5, -10.56), (5, 7), art if k > 0 else art[:, ::-1], axis='z', glow=14, name='eye')
    block(m, 'body', (0, y - 6, -10.4), (6, 4, 3), M(gradient('#120c10', '#2a2026', '#4a3a3c'), 'bone'), name='beak')
    # The mantle leans back and up out of the water like a hill.
    m.bone('mantle', (0, y + 4, 4), 'body', (38, 0, 0))
    z = y + 2
    for w, h, d in ((22, 11, 21), (20, 8, 19), (16, 7, 16), (11, 5, 12), (6, 3, 7)):
        m.cube('mantle', (-w / 2, z, 5 - d / 2), (w, h, d), countershade(m, skin, under, w, h, d, .18), name='body'); z += h - 1
    m.mantle_top = z
    for i in range(8):
        a, pitch, curl, strike = KRAKEN_ARMS[i // 2]; k = 1 if i % 2 else -1
        a, curl = a * k + m.rng.uniform(-5, 5), curl * m.rng.uniform(.85, 1.15)
        r = math.radians(a); x0, y0, z0 = math.sin(r) * 8, y - 4 + (i // 2 == 0), -math.cos(r) * 8
        parent, rest = 'body', []
        for j, (l, t) in enumerate(KRAKEN_SEGMENTS):
            t = max(1, t - (i // 2 == 3) - (i // 2 == 2 and j > 2))
            turn = (pitch, -a, 0) if j == 0 else (curl, 3 * k * m.rng.uniform(-1, 1), 0)
            n = m.bone(f'tent{i}_{j}', (x0, y0, z0), parent, turn); parent = n; rest.append(turn[0])
            c = box(m.rng, skin, t, t, l + 1)
            c.bottom[:] = under.paint(m.rng, l + 1, t, True)
            if t >= 2:
                c.bottom[1::2, (t - 1) // 2] = [*rgb(sucker).astype(int), 255]
                if t >= 4: c.bottom[2::3, (t - 1) // 2 + 1] = [*rgb(sucker).astype(int), 255]
            m.cube(n, (x0 - t / 2, y0 - t / 2, z0 - l), (t, t, l + 1), c, name='tentacle'); z0 -= l
        m.tentacles.append((i, a, rest, strike))


def _kraken(m, opt):
    def arms(f):
        return {(f'tent{i}_{j}', 'rotation'): (lambda t, i=i, j=j, a=a, r=r, w=w: f(t, i, j, a, r[j], w))
                for i, a, r, w in m.tentacles for j in range(len(r))}
    def wave(gain, lift):
        return lambda t, i, j, a, r, w: (gain * (.6 + .4 * w) * sin(t + i * .19 - j * .13) - (lift if j == 0 else 0),
                                         gain * .5 * cos(t + i * .23 - j * .11), 0)
    for n, l, g, lift in (('idle', 4, 7, 0), ('walk', 1.6, 10, 8)):
        m.anim(n, l, m.add_sways({**arms(wave(g, lift)),
                                  ('mantle', 'rotation'): lambda t: (3 * sin(t + .3), 0, 0),
                                  ('mantle', 'scale'): lambda t: (1 + .04 * sin(t), 1 + .06 * sin(t), 1 + .04 * sin(t)),
                                  ('body', 'position'): lambda t: (0, .8 * sin(t), (1.2 if n == 'walk' else 0) * sin(t))}, l, n == 'walk'))
        m.anims[n]['step'] = .2 if n == 'idle' else .1
    # A lash: the near arms rear back, come down on what is in front, and wrap it.
    lash = ease([(0, (0, 0, 0)), (.32, (1, 0, 0)), (.48, (-1, 0, 0)), (.72, (-1, 1, 0)), (1, ZERO)])
    m.anim('attack', .8, {**arms(lambda t, i, j, a, r, w: (w * (28 * lash(t)[0] if j == 0 else -r * .35 * max(0, lash(t)[0]) + 9 * lash(t)[1] * (lash(t)[0] < 0)), 0, 0)),
                          ('body', 'position'): ease([(0, ZERO), (.32, (0, 1, 2)), (.5, (0, -1, -3)), (1, ZERO)])}, False)
    m.anims['attack']['step'] = .05
    # The slam: everything that can reach towers out of the water, trembles, and comes down flat at .75.
    rise = ease([(0, (0, 0, 0)), (.55, (1, 0, 0)), (.68, (1.04, 0, 0)), (.78, (-.9, 0, 0)), (.86, (-.95, 0, 0)), (1, ZERO)])
    def slam(t, i, j, a, r, w):
        f = rise(t)[0]
        shake = 3 * sin(9 * t + i * .3) * (.55 < t < .7)
        if j == 0: return ((44 * f if f > 0 else 38 * f) * w + shake, 0, 0)
        return ((-r * .7 * abs(f)) * w + (6 * -f * w if f < 0 else 0), 0, 0)
    m.anim('rear', 1.6, {**arms(slam), ('body', 'position'): lambda t: (0, 5 * max(0, rise(t)[0]), -4 * max(0, -rise(t)[0])),
                         ('mantle', 'scale'): lambda t: (1 + .08 * max(0, rise(t)[0]),) * 3}, False)
    m.anims['rear']['step'] = .05
    # Holding a hull: the near arms are hooked over the rail and squeeze twice.
    hold = ease([(0, (0, 0, 0)), (.2, (1, 0, 0)), (.35, (1, 1, 0)), (.5, (1, 0, 0)), (.65, (1, 1, 0)), (.8, (1, 0, 0)), (1, ZERO)])
    m.anim('grip', 1.6, {**arms(lambda t, i, j, a, r, w: (w * ((18 if j == 0 else 6 + 6 * hold(t)[1]) * hold(t)[0]), 0, 0)),
                         ('mantle', 'scale'): lambda t: (1 - .05 * hold(t)[1], 1 + .07 * hold(t)[1], 1 - .05 * hold(t)[1])}, False)
    m.anim('hurt', .4, {**arms(lambda t, i, j, a, r, w: (-10 * sin(t / 2) if j == 0 else 4 * sin(t / 2), 0, 0)),
                        ('mantle', 'scale'): ease([(0, (1, 1, 1)), (.4, (.86, 1.1, .9)), (1, (1, 1, 1))])}, False)
    # It lets go of everything and sinks. A dead mob is gone after a second.
    m.anim('death', 1.0, {**arms(lambda t, i, j, a, r, w: ((-24 if j == 0 else -r * .8) * t, 0, 0)),
                          ('root', 'position'): ease([(0, ZERO), (.3, (0, 2, 0)), (1, (0, -20, 0))]),
                          ('root', 'rotation'): ease([(0, ZERO), (1, (0, 0, 24))])}, False)


# ---------------------------------------------------------------- orca and narwhal
def cetacean(m, back, belly, w=14, h=12, d=20, dorsal=0, snout=(9, 6, 5), eye='#101018', glow=0, finm=None):
    m.kind = 'orca'; y = h / 2 + 1
    m.bone('root', (0, y, 0)); m.bone('body', (0, y, 0), 'root'); m.bone('head', (0, y, -d / 2 + 2), 'body'); m.bone('jaw', (0, y - 2, -d / 2), 'head')
    m.bone('tail', (0, y, d / 2 - 1), 'body'); m.bone('fluke', (0, y, d / 2 + 11), 'tail')
    m.cube('body', (-w / 2, 1, -d / 2), (w, h, d), countershade(m, back, belly, w, h, d, .34), name='body')
    hw, hh = w - 3, h - 2; z = -d / 2 - 8
    m.cube('head', (-hw / 2, 3, z), (hw, hh - 1, 9), countershade(m, back, belly, hw, hh - 1, 9, .25), name='head')
    m.cube('head', (-snout[0] / 2, 4.4, z - snout[2]), snout, countershade(m, back, belly, *snout, .25), name='snout')
    m.cube('jaw', (-snout[0] / 2 + .5, 2, z - snout[2] + .6), (snout[0] - 1, 3, snout[2] + 7), box(m.rng, belly, snout[0] - 1, 3, snout[2] + 7), name='jaw')
    m.nose = z - snout[2]
    m.cube('tail', (-w * .32, y - h * .3, d / 2 - 1), (round(w * .64), round(h * .6), 12), countershade(m, back, belly, round(w * .64), round(h * .6), 12, .3), name='tail')
    m.cube('fluke', (-2, y - 1.5, d / 2 + 11), (4, 3, 5), box(m.rng, back, 4, 3, 5), name='tail')
    eye_pair(m, 'head', hw / 2 + .06, 6.4, z + 1.4, "ew\nee", dict(e=eye, w='#ffffff' if not glow else shift(eye, .1)), glow)
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'; f = finm or back
        m.bone('fin_' + s, (w / 2 * k, 3, -d / 4), 'body', (0, -12 * k, -26 * k)); winged_fin(m, 'fin_' + s, k, w / 2 * k, 3, -d / 4 - 4, 11, 9, f, lambda u, v: (v < 1 - .35 * u * u) & (v > .5 * u * u))
        winged_fin(m, 'fluke', k, 1 * k, y, d / 2 + 11, 11, 9, f, lambda u, v: (v < .95 - .5 * u) & (v > .5 - .5 * u))
    if dorsal:
        art = back.paint(m.rng, dorsal, 7)
        for i in range(7): art[:max(0, round(dorsal * (1 - (i + 1) / 5))) if i < 5 else (i - 4) * 2, i] = 0
        m.plane('body', (0, h + .8, -3), (7, dorsal), art[:, ::-1], axis='x', name='dorsal')


def _cetacean(m, opt):
    for n, l, g in (('idle', 4, .6), ('walk', 1.6, 1.1)):
        q = 1
        m.anim(n, l, m.add_sways({('tail', 'rotation'): lambda t, g=g: (13 * g * sin(q * t), 0, 0), ('fluke', 'rotation'): lambda t, g=g: (24 * g * sin(q * t - .16), 0, 0), ('body', 'rotation'): lambda t, g=g: (4 * g * sin(q * t + .2), 0, 1.5 * cos(t)), ('head', 'rotation'): lambda t, g=g: (-3 * g * sin(q * t + .2), 0, 0), ('root', 'position'): lambda t, g=g: (0, 1.2 * g * sin(q * t), 0),
                                  ('fin_r', 'rotation'): lambda t: (0, 6 * cos(t), -8 * sin(t)), ('fin_l', 'rotation'): lambda t: (0, -6 * cos(t), 8 * sin(t)), ('jaw', 'rotation'): lambda t: (-2 - 2 * sin(t), 0, 0)}, l, n == 'walk')); m.anims[n]['step'] = .1
    base = m.anims['walk']['tracks']
    m.anim('chase', 1.1, {**base, ('jaw', 'rotation'): lambda t: (-15 - 5 * sin(t), 0, 0)}); m.anims['chase']['step'] = .1
    m.anim('attack', .6, {('jaw', 'rotation'): ease([(0, ZERO), (.35, (-38, 0, 0)), (.55, (4, 0, 0)), (1, ZERO)]), ('head', 'rotation'): ease([(0, ZERO), (.35, (16, 0, 0)), (.55, (-9, 0, 0)), (1, ZERO)]), ('root', 'position'): ease([(0, ZERO), (.35, (0, 1, 4)), (.55, (0, 0, -8)), (1, ZERO)])}, False)
    # Takes aim: sinks back, nose level, then drives forward.
    m.anim('rear', 1.4, {('root', 'position'): ease([(0, ZERO), (.6, (0, 0, 9)), (.78, (0, 0, -12)), (1, ZERO)]), ('tail', 'rotation'): ease([(0, ZERO), (.55, (-26, 0, 0)), (.75, (22, 0, 0)), (1, ZERO)]), ('body', 'rotation'): ease([(0, ZERO), (.5, (6, 0, 0)), (.78, (-3, 0, 0)), (1, ZERO)])}, False)
    m.anim('hurt', .3, {('root', 'rotation'): ease([(0, ZERO), (.35, (0, 7, 10)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (0, 0, 175))])}, False)


# ---------------------------------------------------------------- short, deep fish
def reef_fish(m, back, belly, w=5, h=9, d=12, eye='#f4d24a', tailm=None, glow=0, mouth=None, snout=3, crest=5):
    m.kind = 'reef_fish'; y = h / 2 + 1
    m.bone('root', (0, y, 0)); m.bone('body', (0, y, 0), 'root'); m.bone('jaw', (0, y - 1.4, -d / 2 + 1), 'body'); m.bone('tail', (0, y, d / 2 - 1), 'body')
    m.cube('body', (-w / 2, 1, -d / 2), (w, h, d), countershade(m, back, belly, w, h, d, .3), name='body')
    m.cube('body', (-w / 2 + .5, 2, -d / 2 - snout), (w - 1, h - 3, snout), countershade(m, back, belly, w - 1, h - 3, snout, .3), name='head')
    m.cube('body', (-w / 2 + 1, y - h * .28, d / 2), (w - 2, round(h * .56), 3), box(m.rng, back, w - 2, round(h * .56), 3), name='tail')
    eye_pair(m, 'body', w / 2 + .05, y + .4, -d / 2 + .4, "eee\nekk\nekk" if w > 5 else "ee\nek", dict(e=eye, k='#100e16'), glow)
    f = tailm or back
    forked(m, 'tail', (0, y, d / 2 + 2), f, 6, h + 2)
    if crest: fin(m, 'body', (0, h + .8, -d / 2 + 2), f, d - 3, crest, sweep=.9, axis='x', ray=f.ramp[-1])
    fin(m, 'body', (0, -2.6, 0), f, 6, 4, sweep=.5, axis='x', ray=f.ramp[-1])
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'; m.bone('fin_' + s, (w / 2 * k, y - 1, -1), 'body', (0, -24 * k, -14 * k)); winged_fin(m, 'fin_' + s, k, w / 2 * k, y - 1, -2, 6, 5, f, lambda u, v: (v < 1) & (v > .4 * u))


def _reef_fish(m, opt):
    for n, l, q, g in (('idle', 2, 2, .8), ('walk', 1, 2, 1.2)):
        m.anim(n, l, m.add_sways({('tail', 'rotation'): lambda t, q=q, g=g: (0, 26 * g * sin(q * t), 0), ('body', 'rotation'): lambda t, q=q, g=g: (0, -7 * g * sin(q * t + .1), 0), ('fin_r', 'rotation'): lambda t, q=q: (0, 14 * sin(q * t), 12 * cos(q * t)), ('fin_l', 'rotation'): lambda t, q=q: (0, -14 * sin(q * t), -12 * cos(q * t)), ('jaw', 'rotation'): lambda t: (-5 - 5 * sin(t), 0, 0)}, l, n == 'walk')); m.anims[n]['step'] = .1
    m.anim('attack', .5, {('jaw', 'rotation'): ease([(0, ZERO), (.35, (-44, 0, 0)), (.55, (6, 0, 0)), (1, ZERO)]), ('body', 'rotation'): ease([(0, ZERO), (.35, (18, 0, 0)), (.55, (-8, 0, 0)), (1, ZERO)]), ('body', 'position'): ease([(0, ZERO), (.35, (0, 0, 3)), (.55, (0, 0, -6)), (1, ZERO)])}, False)
    m.anim('rear', 1.2, {('body', 'scale'): ease([(0, (1, 1, 1)), (.6, (1.25, 1.12, .94)), (.75, (.9, .96, 1.14)), (1, (1, 1, 1))]), ('body', 'rotation'): ease([(0, ZERO), (.6, (24, 0, 0)), (.75, (8, 0, 0)), (1, ZERO)])}, False)
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.35, (0, 16, 16)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (.6, (0, 0, 84)), (1, (0, 0, 96))])}, False)


# ---------------------------------------------------------------- one-offs: float, turn, open
def still(m, kind, pivot=8):
    m.kind = kind; m.bone('root', (0, pivot, 0)); m.bone('body', (0, pivot, 0), 'root'); return m


def _float(m, opt):
    """Bodies that ride the swell. Loose parts bring the life; `swell`, `attack` and `rear` are the tells."""
    roll = opt.get('roll', 4)
    for n, l in (('idle', 4), ('walk', 2)):
        tracks = {('body', 'rotation'): lambda t: (roll * sin(t), roll * .8 * cos(t) if n == 'idle' else 0, roll * cos(t)), ('body', 'position'): lambda t: (0, 1.2 * sin(t + .2), 0)}
        if 'jaw' in m.bones: tracks['jaw', 'rotation'] = lambda t: (-6 - 5 * sin(t), 0, 0)
        for s, k in (('r', 1), ('l', -1)):
            if 'fin_' + s in m.bones: tracks['fin_' + s, 'rotation'] = lambda t, k=k: (18 * sin(t), 0, k * 12 * cos(t))
        m.anim(n, l, m.add_sways(tracks, l, n == 'walk')); m.anims[n]['step'] = .2
    m.anim('attack', .6, {('body', 'position'): ease([(0, ZERO), (.3, (0, 1, 2)), (.45, (0, 0, 7)), (1, ZERO)]), ('body', 'rotation'): ease([(0, ZERO), (.3, (-6, 0, 0)), (.45, (20, 0, 0)), (1, ZERO)]),
                          **({('jaw', 'rotation'): ease([(0, ZERO), (.35, (-40, 0, 0)), (.55, (2, 0, 0)), (1, ZERO)])} if 'jaw' in m.bones else {})}, False)
    m.anim('rear', 1.4, {('body', 'rotation'): ease([(0, ZERO), (.5, (26, 0, 0)), (.7, (30, 0, 0)), (.82, (-8, 0, 0)), (1, ZERO)]), ('body', 'position'): ease([(0, ZERO), (.5, (0, 4, 3)), (.7, (0, 4, 3)), (.82, (0, 0, -4)), (1, ZERO)]),
                         **({('jaw', 'rotation'): ease([(0, ZERO), (.5, (-48, 0, 0)), (.75, (-48, 0, 0)), (1, ZERO)])} if 'jaw' in m.bones else {})}, False)
    one = (1, 1, 1)
    m.anim('swell', 1.5, {('body', 'scale'): lambda t: tuple([1 + .34 * t * t + .05 * t * abs(sin((2 + 6 * t) * t))] * 3), ('body', 'position'): lambda t: (.7 * t * sin(13 * t), 0, .7 * t * cos(11 * t))}, False); m.anims['swell']['step'] = .05
    m.anim('hurt', .3, {('body', 'scale'): ease([(0, one), (.4, (1.1, .86, 1.1)), (1, one)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (70, 0, 120))]), ('root', 'position'): ease([(0, ZERO), (1, (0, -9, 0))])}, False)


def _shellspin(m, opt):
    _float(m, opt)
    # The whole shell turns while it stirs the water.
    m.anim('rear', 1.6, {('body', 'rotation'): [(i * .1, (0, 67.5 * i, 0)) for i in range(17)]}, False)


def _sky(m, opt):
    """A ray that beats slowly on the wind, then hangs still over its mark."""
    for n, l, amp in (('idle', 4, 13), ('walk', 2, 20)):
        m.anim(n, l, m.add_sways({**{('wing_' + s, 'rotation'): (lambda t, k=k, a=amp: (0, 0, k * (6 + a * sin(t)))) for s, k in (('r', 1), ('l', -1))}, **{('tip_' + s, 'rotation'): (lambda t, k=k, a=amp: (0, 0, k * (8 + a * 1.2 * sin(t - .16)))) for s, k in (('r', 1), ('l', -1))},
                                  ('body', 'position'): lambda t: (0, -1.5 * sin(t), 0), ('tail', 'rotation'): lambda t: (7 * sin(t - .25), 8 * sin(t), 0)}, l, n == 'walk')); m.anims[n]['step'] = .1
    up = lambda k: ease([(0, (0, 0, 6 * k)), (.6, (0, 0, 44 * k)), (.74, (0, 0, -30 * k)), (1, (0, 0, 6 * k))])
    m.anim('attack', 1.2, {('wing_r', 'rotation'): up(1), ('wing_l', 'rotation'): up(-1), ('body', 'rotation'): ease([(0, ZERO), (.6, (24, 0, 0)), (.74, (-16, 0, 0)), (1, ZERO)])}, False)
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.4, (10, 0, 24)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (-60, 0, 170))])}, False)


# ---------------------------------------------------------------- long neck
def longneck(m, back, belly, eye, finm, joints=5):
    m.kind = 'longneck'
    m.bone('root', (0, 6, 0)); m.bone('body', (0, 6, 0), 'root'); m.bone('tail', (0, 6, 12), 'body')
    m.cube('body', (-8, 1, -11), (16, 10, 22), countershade(m, back, belly, 16, 10, 22, .3), name='body'); block(m, 'body', (0, 11, 0), (10, 2, 16), back, name='ridge')
    m.cube('tail', (-3, 3, 10), (6, 5, 14), countershade(m, back, belly, 6, 5, 14, .3), name='tail'); fin(m, 'tail', (0, 7.6, 14), finm, 9, 5, sweep=.8, ray=finm.ramp[-1])
    for n, x, z, w in (('rf', 7, -7, 15), ('lf', -7, -7, 15), ('rb', 7, 8, 11), ('lb', -7, 8, 11)):
        k = 1 if x > 0 else -1; b = m.bone('paddle_' + n, (x, 3, z), 'body', (0, -16 * k, -18 * k)); c = box(m.rng, back, w, 2, 7); m.cube(b, (x if k > 0 else x - w, 2, z - 3.5), (w, 2, 7), c, name='flipper')
    parent, y, z = 'body', 8, -9; m.neck_ = []
    for i in range(joints):
        s = 7 - (i + 1) // 2; n = m.bone(f'neck{i}', (0, y, z), parent, (24 if i < 3 else -20, 0, 0)); m.neck_.append(n)
        m.cube(n, (-s / 2, y - s / 2, z - 8), (s, s, 9), countershade(m, back, belly, s, s, 9, .3), name='neck', inflate=.02 * (i % 2)); fin(m, n, (0, y + s / 2 - .2, z - 7), finm, 6, 4, sweep=.7, ray=finm.ramp[-1])
        parent = n; z -= 7.6
    m.bone('head', (0, y, z), parent, (-26, 0, 0)); m.bone('jaw', (0, y - 1, z - 1), 'head')
    m.cube('head', (-4, y - 2, z - 7), (8, 6, 8), countershade(m, back, belly, 8, 6, 8, .2), name='head'); m.cube('head', (-3, y - 1.4, z - 14), (6, 4, 7), countershade(m, back, belly, 6, 4, 7, .2), name='snout'); m.cube('jaw', (-3, y - 3.6, z - 13.4), (6, 2, 13), box(m.rng, belly, 6, 2, 13), name='jaw')
    eye_pair(m, 'head', 4.06, y + .8, z - 5.6, "eee\n.ek", dict(e=eye, k='#120e18'), 14)
    fangs(m, 'head', [(x, y - 1.2, z - q) for x in (-2.5, 2.5) for q in (13.4, 10.6, 8)], 2); fangs(m, 'jaw', [(x, y - 1.8, z - q) for x in (-2.3, 2.3) for q in (12, 9.4)], 1, up=True)
    for k in (1, -1): fin(m, 'head', (4 * k, y - 1, z - 2), finm, 6, 7, sweep=.9, rot=(0, 34 * k, 0), ray=finm.ramp[-1])


def _longneck(m, opt):
    for n, l, g in (('idle', 4, .6), ('walk', 2, 1)):
        m.anim(n, l, m.add_sways({**{(b, 'rotation'): (lambda t, i=i, g=g: (3 * g * sin(t - i * .12), 6 * g * sin(t - i * .14), 0)) for i, b in enumerate(m.neck_)}, ('head', 'rotation'): lambda t: (3 * sin(t - .5), -8 * sin(t - .5), 0), ('jaw', 'rotation'): lambda t: (-4 - 4 * sin(t), 0, 0), ('tail', 'rotation'): lambda t: (0, 12 * sin(t), 0),
                                  **{('paddle_' + q, 'rotation'): (lambda t, k=k, p=p, g=g: (0, 14 * g * k * cos(t + p), 22 * g * k * sin(t + p))) for q, k, p in (('rf', 1, 0), ('lf', -1, 0), ('rb', 1, .5), ('lb', -1, .5))}, ('body', 'position'): lambda t: (0, .9 * sin(t), 0)}, l, n == 'walk')); m.anims[n]['step'] = .2
    # The neck draws back into an S, then reaches over the rail.
    strike = ease([(0, (0, 0, 0)), (.5, (1, 0, 0)), (.6, (1, 0, 0)), (.72, (-1.25, 0, 0)), (.84, (-1.1, 0, 0)), (1, ZERO)])
    for name, l, a in (('attack', .7, .6), ('rear', 1.5, 1)):
        m.anim(name, l, {**{(b, 'rotation'): (lambda t, i=i, a=a: ((14 if i < 2 else -9) * a * max(0, strike(t)[0]) + (9 if i < 3 else -8) * a * min(0, strike(t)[0]), 0, 0)) for i, b in enumerate(m.neck_)}, ('head', 'rotation'): lambda t: (18 * max(0, strike(t)[0]) - 6 * min(0, strike(t)[0]), 0, 0), ('body', 'position'): lambda t: (0, 0, 5 * strike(t)[0]), ('jaw', 'rotation'): ease([(0, ZERO), (.5, (-46, 0, 0)), (.7, (-46, 0, 0)), (.78, (0, 0, 0)), (1, ZERO)])}, False); m.anims[name]['step'] = .05
    m.anim('hurt', .3, {('neck1', 'rotation'): ease([(0, ZERO), (.35, (12, 14, 0)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (0, 0, 165))]), **{(b, 'rotation'): ease([(0, ZERO), (1, (-12, 10, 0))]) for b in m.neck_}}, False)


# ---------------------------------------------------------------- siren
def siren(m, skin, scale, finm, hair, eye):
    """Half reef fish, half drowned singer. She stands upright in the water on a curled tail."""
    m.kind = 'siren'
    m.bone('root', (0, 14, 0)); m.bone('body', (0, 14, 0), 'root'); m.bone('head', (0, 25, 0), 'body'); m.bone('jaw', (0, 27, -2), 'head')
    m.cube('body', (-4, 14, -2), (8, 11, 4), box(m.rng, scale, 8, 11, 4), name='shell'); block(m, 'body', (0, 21, 0), (10, 4, 6), scale, name='shell')
    h = box(m.rng, skin, 8, 8, 8); m.cube('head', (-4, 25, -4), (8, 8, 8), h, name='head'); m.cube('jaw', (-3, 24.6, -4.6), (6, 2, 5), box(m.rng, skin, 6, 2, 5), name='jaw')
    m.plane('head', (-3, 29, -4.06), (6, 2), sprite("ee..ee\n.e..e.", dict(e=eye)), glow=14, name='eye'); fangs(m, 'head', [(x, 27.6, -4.4) for x in (-2.4, -.8, .8, 2.4)], 1)
    for k in (1, -1):
        s = 'r' if k > 0 else 'l'; fin(m, 'head', (4 * k, 26, 0), finm, 8, 9, sweep=1, rot=(0, 40 * k, 0), ray=finm.ramp[-1])
        a = m.bone('arm_' + s, (5.6 * k, 23.6, 0), 'body', (0, 0, 14 * k)); block(m, a, (6 * k, 13.4, 0), (3, 11, 3), skin, name='arm'); fin(m, a, (7.4 * k, 14, 0), finm, 5, 7, sweep=.7, rot=(0, 20 * k, 0), ray=finm.ramp[-1])
        for x in (5, 6, 7): block(m, a, (x * k, 11.8, -1), (.8, 2, .8), TOOTH, name='nail', edge=0)
    shell(m, 'head', (-4, 25, -4), (8, 8, 8), hair, 3, 1.6, .5, .4, name='weed')
    vines(m, 'head', hair, [(3.6, 32, 3, 20), (-3.6, 32, 3, 160), (0, 33, 4.4, 0), (4.4, 31, -1, 90), (-4.4, 31, -1, 90)], 15, 5, amp=(7, 0, 5))
    parent, y = 'body', 14; m.links = []
    for i, (w, l) in enumerate(((7, 6), (6, 6), (5, 6), (4, 5))):
        n = m.bone(f'seg{i}', (0, y, 0), parent, (-10 if i else 0, 0, 0)); m.links.append(n); m.cube(n, (-w / 2, y - l, -w / 2), (w, l + 1, w - 1), box(m.rng, scale, w, l + 1, w - 1), name='segment', inflate=.02 * (i % 2)); parent = n; y -= l
    art = finm.paint(m.rng, 8, 16); jj, ii = np.mgrid[0:8, 0:16]; off = abs(ii - 7.5) / 7.5; art[(jj > 7.5 * off ** .5 + 2.6) | (jj < 5 * off - 1.4)] = 0
    m.plane(parent, (-8, y - 7, 0), (16, 8), art, name='fin')


def _siren(m, opt):
    for n, l, g in (('idle', 4, .7), ('walk', 2, 1.2)):
        m.anim(n, l, m.add_sways({**{(b, 'rotation'): (lambda t, i=i, g=g: (9 * g * sin(t - i * .14), 0, 5 * g * sin(t - i * .1))) for i, b in enumerate(m.links)}, ('body', 'rotation'): lambda t, n=n: (-14 * (n == 'walk') + 2 * sin(t), 0, 3 * cos(t)), ('body', 'position'): lambda t: (0, 1.4 * sin(t), 0), ('head', 'rotation'): lambda t: (4 * sin(t), 6 * cos(t), 5 * sin(t)),
                                  ('arm_r', 'rotation'): lambda t: (14 + 8 * sin(t), 0, 6 + 5 * cos(t)), ('arm_l', 'rotation'): lambda t: (14 - 8 * sin(t), 0, -6 - 5 * cos(t))}, l, n == 'walk')); m.anims[n]['step'] = .2
    up = ease([(0, (0, 0, 0)), (.2, (1, 0, 0)), (.85, (1, 0, 0)), (1, ZERO)])
    m.anim('rear', 3, {('arm_r', 'rotation'): lambda t: (14 + 62 * up(t)[0], 0, 6 + (30 + 8 * sin(3 * t)) * up(t)[0]), ('arm_l', 'rotation'): lambda t: (14 + 62 * up(t)[0], 0, -6 - (30 + 8 * sin(3 * t)) * up(t)[0]), ('head', 'rotation'): lambda t: (20 * up(t)[0], 12 * sin(2 * t) * up(t)[0], 5 * up(t)[0]), ('jaw', 'rotation'): lambda t: ((-26 - 10 * sin(6 * t)) * up(t)[0], 0, 0), ('body', 'position'): lambda t: (0, 4 * up(t)[0], 0)}, False); m.anims['rear']['step'] = .1
    m.anim('attack', .6, {('arm_r', 'rotation'): ease([(0, (14, 0, 6)), (.35, (150, 0, 20)), (.55, (40, 0, -14)), (1, (14, 0, 6))]), ('arm_l', 'rotation'): ease([(0, (14, 0, -6)), (.35, (150, 0, -20)), (.55, (40, 0, 14)), (1, (14, 0, -6))]), ('jaw', 'rotation'): ease([(0, ZERO), (.35, (-34, 0, 0)), (.6, ZERO), (1, ZERO)]), ('body', 'rotation'): ease([(0, ZERO), (.35, (12, 0, 0)), (.55, (-18, 0, 0)), (1, ZERO)])}, False)
    m.anim('hurt', .3, {('body', 'rotation'): ease([(0, ZERO), (.35, (14, 0, 8)), (1, ZERO)])}, False)
    m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (88, 0, 20))])}, False)


def _castle(m, opt):
    for n, l, a in (('idle', 4, 6), ('walk', 2, 18)):
        m.anim(n, l, m.add_sways({('leg_rf', 'rotation'): lambda t, a=a: (0, a * cos(t), a * sin(t)), ('leg_lf', 'rotation'): lambda t, a=a: (0, -a * cos(t), -a * sin(t)), ('leg_rb', 'rotation'): lambda t, a=a: (0, -a * .6 * sin(t), 0), ('leg_lb', 'rotation'): lambda t, a=a: (0, a * .6 * sin(t), 0), ('body', 'rotation'): lambda t: (1.6 * sin(t), 0, 1.2 * cos(t)), ('body', 'position'): lambda t: (0, .8 * sin(t), 0), ('jaw', 'rotation'): lambda t: (-3 - 3 * sin(t), 0, 0)}, l, n == 'walk')); m.anims[n]['step'] = .2
    for name, l, back, out in (('attack', .7, 5, -10), ('rear', 1.3, 8, -12)):
        m.anim(name, l, {('hi_head', 'position'): ease([(0, ZERO), (.45, (0, 1, back)), (.6, (0, 0, out)), (1, ZERO)]), ('jaw', 'rotation'): ease([(0, ZERO), (.45, (-44, 0, 0)), (.62, (4, 0, 0)), (1, ZERO)])}, False)
    m.anim('hurt', .3, {('hi_head', 'position'): ease([(0, ZERO), (.4, (0, 0, 7)), (1, ZERO)])}, False); m.anim('death', 1.0, {('root', 'rotation'): ease([(0, ZERO), (1, (0, 0, 160))])}, False)


EXTRA.update(chain=_chain, octo=_octo, kraken=_kraken, orca=_cetacean, reef_fish=_reef_fish, float=_float, shellspin=_shellspin, sky=_sky, longneck=_longneck, siren=_siren, castle=_castle)
