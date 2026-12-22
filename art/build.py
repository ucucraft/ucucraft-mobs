"""Draw every rostered mob and package it. Needs numpy and Pillow (see art/requirements.txt)."""
import argparse
import base64
import importlib
import json
import math
import re
import sys
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent / 'tools')]

import build_pack
from core import dump
from morphs import recolour
from kit import DESIGNS
from sheet import build as draw
import icons
import ships

for module in sorted(HERE.glob('mobs_*.py')):
    importlib.import_module(module.stem)


# What the field guide marks as new: drawn, but not on the server yet. Clear it after a deployment.
# Where each mount lives and what it does under a rider, for the field guide.
RIDES = dict(
    verdant_elephant=('Verdhollow', 'Carries three riders and two chests. Swings its trunk and tramples small monsters'),
    woolly_mammoth=('Glacier', 'Carries three riders and two chests. Walks over snow, keeps its riders from freezing and sweeps its tusks'),
    bristleback_warboar=('Westwood', 'Carries one rider. Charges and knocks mobs aside'),
    sandrunner=('Dunesea', 'Carries one rider. Fastest on sand, frail, kicks'),
    cragleap_ram=('Stormcrown', 'Carries one rider. Jumps very high, climbs cliffs and takes no fall damage'),
    great_salamander=('Caves', 'Carries one rider. Walks up walls and glows. The ember kind is safe in lava, the moss and frost kinds in water'),
    sailwing_manta=('Warm sea', 'Carries one rider. The fastest swimmer: dives, leaps out of the water and lets its rider breathe below'),
    isleback_turtle=('Warm sea', 'Carries three riders and a chest on a raft. Sharks leave it alone'))
NEW_ROLES = {'fauna', 'golem', 'mount'}
# Glow that is meant to be seen, not to see by.
DIM = {'eyes', 'eye', 'lens', 'slit', 'tendril', 'spot', 'rim'}


def light(model):
    """Block light a mob gives off, from the size and strength of its flames, lamps and crystals."""
    parts = {}
    def packed(bone):
        # A lantern on a saddle is dark until somebody owns the saddle.
        return bone is not None and (bone.startswith('tack_') or packed(model.bones[bone]['parent']))
    for c in model.cubes:
        if c.glow and c.name not in DIM and c.name != 'flash' and not packed(c.bone):
            w = sorted(c.size)
            level, area = parts.get(c.name, (0, 0))
            parts[c.name] = max(level, c.glow), area + w[2] * max(w[1], .1)
    best = max((min(level, 6 + 2.2 * math.log2(max(1, area))) for level, area in parts.values()), default=0)
    return int(best) if best >= 5 else 0


def shape(data):
    """Keep only what the browser needs to draw and animate a bbmodel: texture, bones, cubes and clips."""
    index = {b['uuid']: i for i, b in enumerate(data['groups'])}
    parents, owner = {}, {}

    def walk(nodes, parent):
        for node in nodes:
            if isinstance(node, str):
                owner[node] = parent
            else:
                parents[index[node['uuid']]] = parent
                walk(node['children'], index[node['uuid']])
    walk(data['outliner'], -1)
    sides = ('north', 'south', 'east', 'west', 'up', 'down')
    cubes = [[owner[e['uuid']], e['from'], e['to'], e.get('inflate', 0), e['origin'], e['rotation'], e.get('light_emission', 0),
              [e['faces'][s]['uv'] if 'texture' in e['faces'][s] else 0 for s in sides]]
             for e in data['elements'] if any('texture' in f for f in e['faces'].values())]
    clips = {}
    for a in data['animations']:
        tracks = []
        for uid, animator in a['animators'].items():
            channels = {}
            for k in animator['keyframes']:
                p = k['data_points'][0]
                channels.setdefault(k['channel'][0], []).append([k['time'], float(p['x']), float(p['y']), float(p['z'])])
            tracks.append([index[uid], channels])
        clips[a['name']] = [a['length'], a['loop'] == 'loop', tracks]
    return dict(size=data['resolution']['width'], png=data['textures'][0]['source'].split(',')[1],
                bones=[[g['origin'], g['rotation'], parents[i]] for i, g in enumerate(data['groups'])], cubes=cubes, clips=clips)


def guide_entry(mob, data):
    """A mob's card in the field guide: its model and what it does."""
    model = shape(data)
    clips = model['clips']
    place = {'*': 'Event', '-': 'Pirate ship' if mob.pool == 'black_sails' else 'Encounter'}.get(mob.regions[0], {'~': 'Open water', '^': 'Underground', '+': 'Everyday'}.get(mob.regions[0][0], 'Region'))
    if mob.role in ('fauna', 'mount'):
        place = 'Animals'
    extra, pool = {}, mob.pool.replace('_', ' ').title()
    if mob.slug in RIDES:
        place, pool = 'Mounts', 'Mounts'
        home, ride = RIDES[mob.slug]
        extra = dict(home=home, ride=ride, tack=[c for c in ('saddle', 'chest') if c in clips])
    return dict(extra, id=mob.key, name=re.sub(r'(?<=[a-z])(?=[A-Z])', ' ', mob.name), pool=pool, place=place,
                base=build_pack.body(mob).lower(), trait=build_pack.TRAITS[mob.trait], light=mob.light, build=mob.build, span=mob.size, new=int(mob.role in NEW_ROLES or mob.slug in RIDES),
                moves=[[x, build_pack.MOVES[x].label, build_pack.MOVES[x].text] for x in mob.moves], **model)


def build(out):
    build_pack.build(out)
    entries, wrong, count, portraits = [], {}, 0, []
    with ZipFile(out / 'sea-content.zip', 'w', ZIP_DEFLATED) as pack:
        def write(name, text):  # Fixed timestamps keep rebuilds byte-identical.
            info = ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            info.compress_type = ZIP_DEFLATED
            pack.writestr(info, text)
        for mob in build_pack.roster():
            model = draw(mob.slug)
            text = dump(model)
            if light(model) != mob.light:
                wrong[mob.name] = light(model)
            write(f'BetterModel/models/sea_{mob.slug}.bbmodel', text)
            data = json.loads(text)
            portraits.append((mob.slug, data))
            entry = guide_entry(mob, data)
            entries.append(entry)
            count += 1
            for colour in mob.morphs:
                # A coat with a drawing of its own may differ in more than paint.
                drawn = f'{mob.slug}__{colour}'
                skin = json.loads(dump(draw(drawn))) if drawn in DESIGNS else recolour(model, data, colour)
                write(f"BetterModel/models/{skin['name']}.bbmodel", json.dumps(skin, separators=(',', ':')))
                if drawn in DESIGNS:
                    coat = guide_entry(mob, skin)
                    entry.setdefault('coats', {})[colour] = {k: coat[k] for k in ('png', 'size', 'bones', 'cubes', 'clips') if coat[k] != entry[k]}
                else:
                    entry.setdefault('morphs', {})[colour] = skin['textures'][0]['source'].split(',')[1]
                count += 1
        with ProcessPoolExecutor(4) as pool:
            for slug, sizes in pool.map(icons.pictures, portraits, chunksize=8):
                for size, png in sizes.items():
                    write(f'UcucraftMobs/bestiary/{size}/{slug}.png', png)
        write('BetterMob/mobs/sea.yml', (out / 'sea.yml').read_text())
    entries[:0] = ships.entries()
    entries.sort(key=lambda e: e['place'] != 'Mounts')
    (out / 'field-guide.html').write_text(page(entries))
    print(f'{count} models drawn')
    return wrong, entries


GUIDE = dict(title='Sundered Sea field guide', nav='',
             intro='Every custom mob, mount and pirate ship. Pick a move under a mob to watch it, dress a mount in its saddle and chests, or see a ship under sail, with its crew, and rebuilt from blocks once you capture it. Not on the server yet: anything tagged New, the sea creatures\' new colours and sizes, and capturing ships.',
             about='An interactive bestiary of every custom Minecraft mob and pirate ship on the Sundered Sea server. Pick a creature or ship, turn its 3D model, play spawn, chase, attack and death animations, put the crew on deck, and filter by region, cave, event, ocean or new arrivals. Pixel lettering over colored block dioramas. Also: mob viewer, ship viewer, model gallery, monster catalog.',
             config=dict(search='mammoth, whale, galleon', place='Found in', body='Body', first='Moss Strider', copy='Copy spawn command'))


def page(entries, **text):
    """The viewer page around a list of entries. text overrides GUIDE: title, intro, about, nav and config."""
    import html
    text = {**GUIDE, **text}
    payload = base64.b64encode(zlib.compress(json.dumps(entries, separators=(',', ':')).encode(), 9)).decode()
    out = (HERE / 'guide.html').read_text()
    text.setdefault('heading', text['title'])
    for key in ('heading', 'title', 'intro', 'about'):
        out = out.replace(f'__{key.upper()}__', html.escape(text[key]))
    out = out.replace('__NAV__', text['nav']).replace('__CONFIG__', json.dumps(text['config']).replace('<', '\\u003c'))
    return out.replace('__MODELS__', payload)


def declare_light(wrong):
    """The index is built without numpy, so the roster carries the number."""
    path = build_pack.ROOT / 'roster.txt'
    out = []
    for line in path.read_text().splitlines():
        head, bar, extra = line.partition(' | ')
        name = head.split(' ', 3)[-1]
        if not line.startswith(('#', '[')) and name in wrong:
            options = [o for o in extra.split() if not o.startswith('light=')] + ([f'light={wrong[name]}'] if wrong[name] else [])
            line = head + (' | ' + ' '.join(options) if options else '')
        out.append(line)
    path.write_text('\n'.join(out) + '\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, default=build_pack.ROOT / 'build' / 'sea')
    folder = parser.parse_args().output
    changed, _ = build(folder)
    if changed:
        declare_light(changed)
        build_pack.build(folder)
        build(folder)
        print(f'light= updated in roster.txt for {len(changed)} mobs')
