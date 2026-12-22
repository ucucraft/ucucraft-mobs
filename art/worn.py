"""Models of the wardrobe cosmetics for the wiki: each hat and coat from the Items pack, worn by a wooden mannequin.

It reads what players get, not the mobs: ucucraft-items' cosmetics.yml and the models and textures in its pack
(written there by art/cosmetics.py), and puts them on the player's boxes the way the game does. A hat is an item
model in the head slot; a coat is a 64x32 equipment texture drawn a pixel outside the body and arms, and half a
pixel outside the body and legs when it has a leggings layer.
"""
import base64
import io
import json

import numpy as np
from PIL import Image

NONE = [0, 0, 0]
# Player boxes: low corner, size, texture origin in the skin and equipment layouts, mirrored (the left limbs).
HEAD = ((-4, 24, -4), (8, 8, 8), (0, 0), False)
BODY = ((-4, 12, -2), (8, 12, 4), (16, 16), False)
ARMS = [((4, 12, -2), (4, 12, 4), (40, 16), False), ((-8, 12, -2), (4, 12, 4), (40, 16), True)]
LEGS = [((0, 0, -2), (4, 12, 4), (0, 16), False), ((-4, 0, -2), (4, 12, 4), (0, 16), True)]


def mannequin():
    """A plain wooden figure in the skin layout: grain, darker joints and a hint of eyes."""
    rng = np.random.default_rng(5)
    skin = np.zeros((32, 64, 4), np.uint8)
    for (_, (w, h, d), (u, v), _), joints in ((HEAD, ()), (BODY, (11,)), (ARMS[0], (5, 11)), (LEGS[0], (5, 11))):
        tone = np.array([190, 160, 122]) + rng.integers(-5, 6, (d + h, 2 * (w + d), 1))
        tone[:, ::3] -= 5
        for y in joints:
            tone[d + y] -= 26
        skin[v:v + d + h, u:u + 2 * (w + d), :3] = tone
        skin[v:v + d + h, u:u + 2 * (w + d), 3] = 255
    skin[12, [10, 13], :3] = (92, 70, 50)
    return skin


def box(part, at, inflate=0., cut=0):
    """One player box as a viewer cube. at: where its texture sits in the atlas. cut: rows left off the bottom."""
    (x, y, z), (w, h, d), (u, v), mirror = part
    u, v = u + at[0], v + at[1]
    tall = h - cut
    side = lambda left, wide: [left, v + d, left + wide, v + d + tall]
    right, front, left, back = side(u, d), side(u + d, w), side(u + d + w, d), side(u + 2 * d + w, w)
    top, under = [u + d + w, v + d, u + d, v], [u + d + 2 * w, v, u + d + w, v + d]
    uvs = [front, back, right, left, top, under]          # north, south, east, west, up, down
    if mirror:
        uvs = [[b, t, a, low] for a, t, b, low in (front, back, left, right, top, under)]
    return [-1, [x, y + cut, z], [x + w, y + h, z + d], inflate, NONE, NONE, 0, uvs]


def hat_cubes(model, at, size):
    """The hat's elements around the head, through the head slot's transform: item models are drawn there at
    0.625 of their size about the middle of the head, after the model's own head display."""
    display = (model.get('display') or {}).get('head') or {}
    if any(display.get('rotation') or NONE):
        raise ValueError('a rotated head display is not supported')
    scale = display.get('scale') or [1, 1, 1]
    k = .625 * scale[0]
    move = np.array([0, 28, 0]) + .625 * np.array(display.get('translation') or NONE, float)
    place = lambda p: [round(float(c), 4) for c in k * (np.array(p, float) - 8) + move]
    out = []
    for e in model['elements']:
        turn = e.get('rotation') or {}
        uvs = [[f['uv'][i] * size / 16 + at[i % 2] for i in range(4)] if (f := e['faces'].get(s)) else 0
               for s in ('north', 'south', 'east', 'west', 'up', 'down')]
        out.append([-1, place(e['from']), place(e['to']), 0, place(turn.get('origin') or [8, 8, 8]),
                    [turn.get(a, 0) for a in 'xyz'], e.get('light_emission', 0), uvs])
    return out


def model(pack, id, slot, legs):
    """A cosmetic on the mannequin, in the shape build.shape gives: a bust for hats, the whole figure for coats."""
    assets = pack / 'assets/ucucraft'
    sheet = lambda path: np.array(Image.open(assets / 'textures' / path).convert('RGBA'))
    atlas = np.zeros((128, 128, 4), np.uint8)
    atlas[:32, :64] = mannequin()
    if slot == 'head':
        tex = sheet(f'item/{id}.png')
        atlas[64:64 + len(tex), :len(tex)] = tex
        cubes = [box(HEAD, (0, 0)), *[box(p, (0, 0), cut=6) for p in (BODY, *ARMS)],
                 *hat_cubes(json.loads((assets / f'models/item/{id}.json').read_text()), (0, 64), len(tex))]
    else:
        atlas[:32, 64:] = sheet(f'entity/equipment/humanoid/{id}.png')
        cubes = [box(p, (0, 0)) for p in (HEAD, BODY, *ARMS, *LEGS)]
        cubes += [box(p, (64, 0), 1.) for p in (BODY, *ARMS)]
        if legs:
            atlas[32:64, 64:] = sheet(f'entity/equipment/humanoid_leggings/{id}.png')
            cubes += [box(p, (64, 32), .5) for p in (BODY, *LEGS)]
    view = {}
    if slot != 'head':
        drawn = lambda x, y, w, h: (atlas[y:y + h, 64 + x:64 + x + w, 3] > 25).sum()
        front = drawn(20, 20, 8, 12) + drawn(44, 20, 4, 12) + (drawn(4, 52, 4, 12) if legs else 0)
        back = drawn(32, 20, 8, 12) + drawn(52, 20, 4, 12) + (drawn(12, 52, 4, 12) if legs else 0)
        if front < 12 and back > front:
            view = dict(yaw=212)          # a cape or a pack: show the back first
    buf = io.BytesIO()
    Image.fromarray(atlas, 'RGBA').save(buf, 'PNG', optimize=True)
    return dict(size=128, png=base64.b64encode(buf.getvalue()).decode(), bones=[], cubes=cubes, clips={}, **view)
