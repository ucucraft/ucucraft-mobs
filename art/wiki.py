"""Build the UCUCraft wiki's model pages, served by GitHub Pages from ucucraft/ucucraft.github.io.

    python art/wiki.py --site <ucucraft.github.io checkout> --out <build folder> [--repos <folder with the sibling repos>]
    cd <build folder> && zensical build

The site repo owns the design and the hand-written pages (zensical.toml, docs/). This script copies them into
the build folder and adds a page for every model drawn in this art kit, each with a turnable 3D view:
  creatures/  every mob, animal and mount, by where it lives
  ships/      the pirate fleet, with crews on deck and the captured block builds
  items/      season and weather items, crops at each stage, seeds, harvests and dishes, and the wardrobe's hats
              and coats worn by a mannequin (art/worn.py, from the models in ucucraft-items' pack)
plus thumbnails, one JSON file per model (assets/models) and the viewer (javascripts/models.js). The generated
menu fills the "@creatures", "@ships" and "@items" marks in zensical.toml (or replaces its `# models` line), and {{creatures}}, {{ships}}, {{items}} and {{cosmetics}} in the site's
pages become the counts.

Item facts come from the sibling repos' configs and language files: ucucraft-items (names, lore, food, recipes),
ucucraft-weather (warmth, finds), ucucraft-farming (where crops grow) and this repo (which mobs drop what).
{{path-trees}} in a page becomes every country path's era perks and tree, from ucucraft-countries' paths.yml.
A missing repo only leaves its facts out.
"""
import argparse
import base64
import io
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
import yaml
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent / 'tools')]

import build  # noqa: E402  (draws every mob and ship)
import build_pack  # noqa: E402
import items  # noqa: E402

SEASON_ITEMS = list(items.ITEMS)
import farm  # noqa: E402,F401  (registers the crops, seeds, produce and dishes)
import relics  # noqa: E402,F401  (registers the country relics)
import worn  # noqa: E402  (the wardrobe cosmetics on a mannequin)
from render import Scene  # noqa: E402

DISHES = ['rice_bowl', 'chili_stew', 'garden_salad', 'roasted_corn', 'hot_tea', 'iced_tea', 'coffee']
STAGES = ['sprout', 'young', 'growing']
# Item categories: folder, title, sky top, sky low, ground under the item, intro.
CATEGORIES = dict(
    head=('hats', 'Hats', '9fc6e4 f2e9d6 8a6a4a', 'Hats worn on the head. They change how warm you feel.'),
    worn=('clothing', 'Clothing', 'a8c4dc efe7dc 7a6450', 'Coats, shirts and footwear. They change how warm you feel or how you move over snow and ice.'),
    held=('tools', 'Tools and instruments', '86b3d6 e6eef0 7b8a94', 'Held in either hand: instruments that read the weather, and tools for the cold, the rain and the fields.'),
    gem=('finds', 'Weather finds', '3b4270 a994c4 4e4b5c', 'Rare things left behind by meteors, eruptions, lightning, eclipses and auroras.'),
    crop=('crops', 'Crops', '7db9e8 dcefe0 6b4a2e', 'Plants grown on farmland, at every growth stage. Each grows best in its home lands.'),
    seeds=('seeds', 'Seeds', '8fc3e4 e8f0dc 6b4a2e', 'Seeds, cuttings and runners. Break grass or ferns in a crop\'s home lands to find them.'),
    produce=('harvest', 'Harvest', '8cc7e6 f7e6b8 a0784a', 'What the crops give. Some are eaten raw, the rest go into the kitchen.'),
    dish=('kitchen', 'Kitchen', 'd9b28a f8e8cc 8a5a3a', 'Dishes cooked from the harvest. Hot ones warm you and cold ones cool you.'),
    relic=('relics', 'Country relics', 'b8a888 efe6d2 6a5a44', 'Trophies of the poor lands. Tough monsters drop them there, and a country sets them in its shrine for an effect it shares.'),
    mob_hat=('mob-hats', 'Mob hats', 'b9b3d6 f1e7ea 5f5668', 'Hats, hoods, crowns and masks cut from the mobs that wear them. Right-click one to wear it over your helmet: it only changes how you look.'),
    mob_coat=('mob-coats', 'Mob coats', 'b9b3d6 f1e7ea 5f5668', 'Coats, capes, robes and scarves cut from the mobs that wear them. Right-click one to wear it over your chestplate: it only changes how you look.'))
COSMETIC = ('mob_hat', 'mob_coat')
KIND = dict(head='Hat', worn='Clothing', held='Held in either hand', gem='Find', crop='Crop', seeds='Seed', produce='Harvest', dish='Dish',
            relic='Country relic, set in a country shrine', mob_hat='Cosmetic, worn on the head', mob_coat='Cosmetic, worn on the body')
SLOT = dict(chest='on the body', feet='on the feet', head='on the head', legs='on the legs')
# Where each creature section's mobs live: place in the guide entry, folder, title, one page per pool, intro.
SECTIONS = [
    ('Mounts', 'mounts', 'Mounts', False, 'Animals you can tame and ride. Each lives in one land and carries riders and gear.'),
    ('Region', 'regions', 'Regions', True, 'Monsters that spawn in one region of the Sundered Sea, dressed for its land.'),
    ('Animals', 'animals', 'Animals', False, 'The wildlife of each region.'),
    ('Everyday', 'everywhere', 'Everywhere', False, 'Mobs in everyday clothes that turn up in any region.'),
    ('Underground', 'caves', 'Caves', True, 'Monsters of the caves and the deep underground.'),
    ('Open water', 'seas', 'Seas', False, 'Creatures of the open water.'),
    ('Event', 'events', 'Events', True, 'Mobs that come with weather events and with the seasons.'),
    ('Pirate ship', 'pirates', 'Pirates', False, 'The crews of the Black Sails. They sail on the pirate ships and board yours.'),
    ('Encounter', 'encounters', 'War bands', False, 'Bands of the land\'s own monsters that come for players, and the rave crab.'),
]
# Which regions drop which country relic, from Mobs' drops.yml.
DROPS = yaml.safe_load((HERE.parent / 'src/main/resources/drops.yml').read_text())
# A monster drops.yml does not list gets its tier from its moves and its common drop from its trait, as in RegionalVariants.tier.
for m in build_pack.roster():
    if m.trait != 'plain' and m.role not in ('fauna', 'mount') and m.pool not in ('companions', 'rave', 'encounters') and m.slug not in DROPS['species']:
        DROPS['species'][m.slug] = dict(tier='champion' if 'rally' in m.moves else 'skilled' if m.moves else 'common', common=DROPS['traits'].get(m.trait))
# The common drop of each sea creature, which SeaLife.java keeps for itself: material, chance.
SEA_LOOT = {name.lower(): (loot, float(chance)) for name, loot, chance in re.findall(
    r'^    ([A-Z_]+)\(Mood\..*?"[a-z_.]+", "([A-Z_]+)", ([\d.]+)', (HERE.parent / 'src/main/java/net/ucucraft/mobs/variant/SeaLife.java').read_text(), re.M)}
RELIC_REGIONS = (DROPS.get('relics') or {}).get('regions') or {}
FINDS = {'meteoric-iron': ('meteoric_iron', 'meteors that land in a meteor shower'),
         'pumice': ('pumice', 'lava bombs from a volcanic eruption'),
         'obsidian-glass': ('obsidian_glass', 'lava bombs from a volcanic eruption'),
         'fulgurite': ('fulgurite', 'lightning striking sand, red sand or gravel'),
         'aurora-shard': ('aurora_shard', 'drifting down to players outdoors under an aurora at night, once a minute')}
MATERIALS = dict(POTION='Water Bottle', BOWL='Bowl', GLASS_BOTTLE='Glass Bottle', ICE='Ice', BREAD='Bread')
NEW = '!!! note "Not on the server yet"\n    {} is drawn but not on the server yet.\n'
# Fields the viewer does not need.
TEXT_ONLY = {'facts', 'words', 'cmd', 'trait', 'name', 'pool', 'place', 'build', 'span', 'new', 'light', 'home', 'ride',
             'fleet', 'guns', 'hull', 'speed', 'kind', 'noun', 'thumb', 'id', 'cat', 'crop', 'slot', 'mob'}


def yml(path):
    try:
        return yaml.safe_load(Path(path).read_text()) or {}
    except (OSError, yaml.YAMLError):
        return {}


def plain(text):
    return re.sub(r'<[^>]+>', '', text or '').strip()


def pct(chance):
    return f'{chance * 100:g}%'


def slug(text):
    return re.sub(r'[^a-z0-9]+', '-', text.lower()).strip('-')


def commit(repo):
    try:
        return subprocess.run(['git', '-C', str(repo), 'rev-parse', 'HEAD'], capture_output=True, text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return None


def spaced(name):
    return re.sub(r'(?<=[a-z])(?=[A-Z])', ' ', name)


def cell(text):
    return str(text).replace('|', '\\|').replace('\n', ' ')


# ------------------------------------------------------------------ what the other repos say

class Facts:
    def __init__(self, repos):
        res = repos / 'ucucraft-items/src/main/resources'
        lang = yml(res / 'lang/en.yml')
        config = yml(res / 'config.yml')
        self.names = {k: plain(v) for k, v in (lang.get('item-names') or {}).items()}
        self.lore = {k: ' '.join(plain(x) for x in v) for k, v in (lang.get('item-lore') or {}).items()}
        self.defs = config.get('items') or {}
        self.recipes = [r for r in (config.get('recipes') or {}).values() if isinstance(r, dict) and r.get('enabled', True)]
        self.gear = yml(repos / 'ucucraft-weather/src/main/resources/config.yml').get('gear') or {}
        self.crops = yml(repos / 'ucucraft-farming/src/main/resources/config.yml').get('crops') or {}
        flang = yml(repos / 'ucucraft-farming/src/main/resources/lang/en.yml')
        self.crop_names = flang.get('crops') or {}
        self.regions = flang.get('regions') or {}
        self.belts = flang.get('belts') or {}
        drops = yml(HERE.parent / 'src/main/resources/config.yml').get('item-drops') or {}
        self.drops = (drops.get('drops') or {}) if drops.get('enabled', True) else {}
        # The wardrobe: names and lore the way Items' Wardrobe builds them.
        self.pack = res / 'pack'
        self.cosmetics = yml(res / 'cosmetics.yml').get('cosmetics') or {}
        pieces, lore = lang.get('cosmetic-pieces') or {}, lang.get('cosmetic-lore') or {}
        for id, c in self.cosmetics.items():
            template = lang.get('cosmetic-name') or '<mob> <piece>'
            self.names[id] = plain(template.replace('<piece>', pieces.get(c['piece'], c['piece'])).replace('<mob>', c['mob']))
            self.lore[id] = ' '.join(plain(x) for x in lore.get(c['slot']) or [])

    def name(self, id):
        if id.startswith('template:'):
            return id[9:].replace('_', ' ').capitalize() + ' Template'
        return self.names.get(id) or id.replace('_', ' ').title().replace(' Of ', ' of ').replace(' The ', ' the ').replace(' On ', ' on ').replace(' A ', ' a ')

    @staticmethod
    def ingredients(recipe):
        if recipe.get('type') == 'shaped':
            keys, counts = recipe.get('ingredients') or {}, {}
            for row in recipe.get('shape') or []:
                for ch in row:
                    if ch in keys:
                        counts[ch] = counts.get(ch, 0) + 1
            return [(keys[k], n) for k, n in counts.items()]
        if recipe.get('type') in ('furnace', 'smoker', 'blasting', 'campfire'):
            return [(recipe.get('input'), 1)]
        out = []
        for spec in recipe.get('ingredients') or []:
            for i, (s, n) in enumerate(out):
                if s == spec:
                    out[i] = (s, n + 1)
                    break
            else:
                out.append((spec, 1))
        return out

    def made_by(self, id):
        return [r for r in self.recipes if (r.get('result') or {}).get('item') == id]

    def used_in(self, id):
        return [r for r in self.recipes if any(isinstance(s, dict) and s.get('item') == id for s, _ in self.ingredients(r))]

    def drop_sources(self, id, creatures):
        """(drop table key, chance) for every mob or pool that drops it."""
        out = [(key, table[id]) for key, table in self.drops.items() if (table or {}).get(id)]
        for mob in creatures:
            slug_ = mob['id'].removeprefix('sea_')
            out += [(slug_, chance) for i, _, chance in self.own_drops(slug_) if i == id]
        return out

    @staticmethod
    def own_drops(slug_):
        """(item, amount, chance) of a mob's own drops: the species layer of DropTables.java."""
        own = (DROPS.get('species') or {}).get(slug_)
        if not own or not DROPS.get('enabled', True):
            return []
        tier, out = DROPS['tiers'][own['tier']], []
        if slug_ in SEA_LOOT:
            loot, chance = SEA_LOOT[slug_]
            out.append((loot, '', chance))
        elif own.get('common'):
            out.append((*(own['common'].split(' ') + [str(tier['count'])])[:2], tier['common']))
        if own.get('trophy'):
            out.append((*(own['trophy'].split(' ') + ['1'])[:2], tier['trophy'] * (DROPS.get('rare-trophy', .25) if own.get('rare') else 1)))
        return [(i, '' if n in ('1', '1-1') else n.replace('-', ' to '), c) for i, n, c in out]

    def mob_drops(self, slug_, pool):
        out = []
        for key in (slug_, 'pool:' + pool):
            for item_id, chance in (self.drops.get(key) or {}).items():
                out.append((item_id, chance, key.startswith('pool:')))
        return out

    def cosmetic_drops(self, slug_):
        """(item, chance) for the hat and coat a mob drops: DropTables.cosmetics in Java."""
        tier = ((DROPS.get('species') or {}).get(slug_) or {}).get('tier')
        chance = DROPS['tiers'][tier].get('cosmetic', 0) if tier else DROPS.get('everyday-cosmetic', .01)
        own = (DROPS.get('cosmetic-pieces') or {}).get(slug_) or [f'hat_{slug_}', f'coat_{slug_}']
        return [(id, chance) for id in own if id in self.cosmetics or id in self.defs]

    def finds(self, id):
        return [(self.gear['drops'][k], where) for k, (item_id, where) in FINDS.items()
                if item_id == id and (self.gear.get('drops') or {}).get(k)]

    def warmth(self, id):
        comfort = self.gear.get('comfort') or [12, 24]
        bits = []
        for spec in ((self.gear.get('worn') or {}).get(id), (self.gear.get('held') or {}).get(id)):
            if spec and spec.get('cold'):
                bits.append(f"{spec['cold']:+g} °C felt when colder than {comfort[0]} °C")
            if spec and spec.get('heat'):
                bits.append(f"{spec['heat']:+g} °C felt when hotter than {comfort[1]} °C" + (' outdoors by day' if spec.get('sun') else ''))
        food = (self.gear.get('food') or {}).get(id) or {}
        for k, when in (('cold', 'cold'), ('heat', 'hot')):
            if food.get(k):
                bits.append(f"{food[k]:+g} °C felt for {food.get('minutes', 4):g} minutes while {when}")
        if id == 'waterskin' and self.gear.get('waterskin'):
            w = self.gear['waterskin']
            bits.append(f"{w.get('cooling', -6):+g} °C felt for {w.get('minutes', 4):g} minutes per sip, {w.get('sips', 4)} sips")
        return '; '.join(bits)

    def food(self, id):
        f = (self.defs.get(id) or {}).get('food')
        if not isinstance(f, dict):
            return ''
        n = f.get('nutrition', 2)
        text = f"{n} hunger ({n / 2:g} drumstick{'s' if n != 2 else ''}), saturation {f.get('saturation', 1.2):g}"
        if f.get('always'):
            text += ', even when full'
        if f.get('remainder'):
            text += f", gives back a {MATERIALS.get(f['remainder'], f['remainder'].title()).lower()}"
        for e in f.get('effects') or []:
            text += f", {e['type'].replace('_', ' ').title()} {'I' * int(e.get('level', 1))} for {e.get('seconds', 30)} s"
        return ('Drink: ' if f.get('drink') else 'Eat: ') + text

    def growing(self, crop):
        c = self.crops.get(crop)
        if not c:
            return []
        t = c.get('temperature') or [0, 0, 0, 0]
        days = c.get('days', 5)
        notes = []
        if c.get('wet'):
            notes.append('Needs water beside its farmland.')
        if c.get('tall'):
            notes.append('Storms can flatten it.')
        if c.get('fog', 1) > 1:
            notes.append('Grows faster in fog.')
        return [('Home lands', ', '.join(sorted(self.regions.get(r, r.title()) for r in c.get('regions') or [])) or 'anywhere in its belts'),
                ('Grows slowly in', 'the rest of the ' + ', '.join(self.belts.get(b, b) for b in c.get('belts') or []) + ' lands'),
                ('Best temperature', f'{t[1]:g} to {t[2]:g} °C (stops below {t[0]:g} °C and above {t[3]:g} °C)'),
                ('Frost', f"Hurts young plants at {c.get('frost', -1):g} °C and below"),
                ('Kind', 'Perennial: stays after harvest and bears again' if c.get('perennial') else 'Annual: gone after harvest, gives seeds back'),
                ('Time to ripen', f'{days:g} in-game days at best' + (f', then {days / 3:.3g} to bear again' if c.get('perennial') else '')),
                *([('Notes', ' '.join(notes))] if notes else [])]


# ------------------------------------------------------------------ models

def lands():
    """The field guide's backdrop colours (sky top, sky low, ground) by mob name or pool."""
    text = (HERE / 'guide.html').read_text()
    body = re.search(r'const LAND=\{(.*?)\};', text).group(1)
    return {a or b: c for a, b, c in re.findall(r"(?:'([^']+)'|([A-Za-z]+)):'([0-9a-f ]+)'", body)}


def item_models(facts):
    built = {}
    for id, (fn, kind, opts) in items.ITEMS.items():
        m = items.rig(id)
        fn(m)
        built[id] = (kind, opts, build.shape(m.bbmodel()))

    def entry(id, cat, model, **extra):
        return dict(id=id, name=extra.pop('title', facts.name(id)), cat=cat, base='item', land=CATEGORIES[cat][2], zoom=1.05, **model, **extra)

    out = []
    for id in SEASON_ITEMS:
        kind, opts, model = built[id]
        out.append(entry(id, kind if kind in ('head', 'worn', 'held') else 'gem', model, slot=opts.get('slot')))
    for id in items.ITEMS:
        if id.startswith('crop_') and id.endswith('_3'):
            crop = id[5:-2]
            ripe = built[id][2]
            coats = {}
            for stage, label in enumerate(STAGES):
                other = built[f'crop_{crop}_{stage}'][2]
                coats[label] = {k: other[k] for k in ('png', 'size', 'bones', 'cubes', 'clips') if other[k] != ripe[k]}
            out.append(entry(f'crop_{crop}', 'crop', ripe, title=f"{facts.crop_names.get(crop, crop.title())} plant",
                             coats=coats, first='ripe', formsLabel='Stage', crop=crop))
    for id in items.ITEMS:
        if id in SEASON_ITEMS or id.startswith('crop_'):
            continue
        model = built[id][2]
        if id.startswith('relic_'):
            out.append(entry(id, 'relic', model))
        elif id.endswith('_seeds'):
            out.append(entry(id, 'seeds', model, crop=id[:-6]))
        elif id in DISHES:
            out.append(entry(id, 'dish', model))
        else:
            crop = next((c for c, spec in facts.crops.items() if spec.get('produce', c) == id), None)
            out.append(entry(id, 'produce', model, crop=crop))
    for id, c in facts.cosmetics.items():
        cat = 'mob_hat' if c['slot'] == 'head' else 'mob_coat'
        out.append(entry(id, cat, worn.model(facts.pack, id, c['slot'], c.get('legs')), mob='sea_' + id.split('_', 1)[1]))
    order = list(CATEGORIES)
    out.sort(key=lambda e: order.index(e['cat']))
    return out


def as_bbmodel(entry):
    """A guide entry back as a bbmodel with its clips, for the Python renderer."""
    sides = ('north', 'south', 'east', 'west', 'up', 'down')
    elements, members = [], {}
    for i, (bone, low, high, inflate, origin, rotation, glow, uvs) in enumerate(entry['cubes']):
        faces = {s: (dict(uv=uv, texture=0) if uv else dict(uv=[0, 0, 0, 0])) for s, uv in zip(sides, uvs)}
        elements.append({'uuid': f'c{i}', 'from': low, 'to': high, 'inflate': inflate, 'origin': origin, 'rotation': rotation,
                         'light_emission': glow, 'faces': faces})
        members.setdefault(bone, []).append(f'c{i}')
    groups = [dict(uuid=f'g{i}', name=f'b{i}', origin=o, rotation=r) for i, (o, r, _) in enumerate(entry['bones'])]
    nodes = {i: dict(uuid=f'g{i}', children=list(members.get(i, []))) for i in range(len(groups))}
    roots = list(members.get(-1, []))
    for i, (_, _, parent) in enumerate(entry['bones']):
        (nodes[parent]['children'] if parent >= 0 else roots).append(nodes[i])
    channel = dict(r='rotation', p='position', s='scale')
    animations = []
    for name, (length, loop, tracks) in (entry.get('clips') or {}).items():
        animators = {}
        for bone, chans in tracks:
            keys = animators.setdefault(f'g{bone}', {'keyframes': []})['keyframes']
            for ch, frames in chans.items():
                keys += [dict(channel=channel[ch], time=t, data_points=[dict(x=x, y=y, z=z)]) for t, x, y, z in frames]
        animations.append(dict(name=name, length=length, loop='loop' if loop else 'once', animators=animators))
    return dict(elements=elements, groups=groups, outliner=roots, animations=animations,
                textures=[dict(source='data:image/png;base64,' + entry['png'])])


def render(entry, size=(220, 220), yaw=32, pitch=14):
    """One model in its resting pose (mounts with their gear) on a transparent background."""
    scene = Scene(as_bbmodel(entry))
    pose = [('idle', 0)] + [(k, 0) for k in entry.get('tack') or []]
    pts = np.array([p for quad in scene.quads(pose) for p in quad[0]])
    low, high = pts.min(0), pts.max(0)
    mid = (low + high) / 2
    wide = max(high[0] - low[0], high[2] - low[2], 1)
    tall = max(high[1] - low[1], 1)
    scale = min(size[0] * .8 / (wide * 1.1), size[1] * .8 / (tall + wide * .3))
    key = np.array([255, 0, 255])
    img = np.array(scene.draw(size, yaw, pitch, scale, tuple(mid), pose=pose, back=tuple(key)).convert('RGB'))
    alpha = np.where((img == key).all(-1), 0, 255).astype(np.uint8)
    return Image.fromarray(np.dstack([img, alpha]), 'RGBA')


def thumbnail(job):
    entry, path, view = job
    img = render(entry, **view)
    buf = io.BytesIO()
    img.save(buf, 'PNG', optimize=True)
    Path(path).write_bytes(buf.getvalue())


def row(entries, path, size=(420, 300), yaw=32, pitch=14):
    """A row of models for a card on the home page."""
    sheet = Image.new('RGBA', size, (0, 0, 0, 0))
    w = size[0] // len(entries)
    for i, entry in enumerate(entries):
        wide = len(entries) > 1
        sheet.alpha_composite(render(entry, (w + 40, size[1]) if wide else size, yaw, pitch), (i * w - (20 if wide else 0), 0))
    sheet.save(path, optimize=True)


def above_water(entry, water=0):
    """A ship cut off at the waterline, so it can sit in painted water."""
    cubes = []
    for bone, low, high, *rest in entry['cubes']:
        if high[1] > water:
            cubes.append([bone, [low[0], max(low[1], water), low[2]], high, *rest])
    return dict(entry, cubes=cubes)


def hero(galleon, brig, path, size=(1760, 640)):
    """The home page picture: the galleon on a dawn sea, a brig and islands on the horizon, calm sky on the left for the title."""
    w, h = size
    horizon = int(h * .74)
    rng = np.random.default_rng(7)
    mix = lambda a, b, t: (np.array(a) * (1 - t) + np.array(b) * t)
    rgb = lambda x: [int(x[i:i + 2], 16) for i in (0, 2, 4)]
    img = np.zeros((h, w, 3))
    for y in range(horizon):
        img[y] = mix(rgb('c3dce4'), rgb('f3e4c8'), (y / horizon) ** 1.6)
    for y in range(horizon, h):
        img[y] = mix(rgb('5f9a9c'), rgb('24575d'), ((y - horizon) / (h - horizon)) ** .8)
    haze = rgb('a9c3bf')
    for x0, x1, tops in ((-40, 520, (14, 26, 38, 30, 22, 12)), (1380, 1800, (10, 20, 28, 18, 8))):
        step = (x1 - x0) // len(tops)
        for i, top in enumerate(tops):
            img[horizon - top:horizon, max(0, x0 + i * step):max(0, x0 + (i + 1) * step)] = mix(haze, rgb('8fb0ab'), i % 2 * .35)
    for _ in range(900):
        y = int(horizon + (h - horizon) * rng.random() ** 1.4) + 2
        near = (y - horizon) / (h - horizon)
        length, thick = int(6 + 46 * near * rng.random()), 1 + int(3 * near)
        x = int(rng.integers(0, w))
        img[y:y + thick, x:x + length] = mix(img[y:y + thick, x:x + length], rgb('d9ecea'), .22 + .2 * near)
    pic = Image.fromarray(img.clip(0, 255).astype(np.uint8)).convert('RGBA')

    def place(entry, box, cx, bottom, fade=0.0):
        ship = render(above_water(entry), box, yaw=58, pitch=8)
        left, top, right, low = ship.getbbox()
        ship = ship.crop((left, top, right, low))
        if fade:
            arr = np.array(ship).astype(float)
            arr[..., :3] = arr[..., :3] * (1 - fade) + np.array(haze) * fade
            ship = Image.fromarray(arr.astype(np.uint8), 'RGBA')
        x, y = int(cx - ship.width / 2), int(bottom - ship.height)
        shade = Image.new('RGBA', pic.size, (0, 0, 0, 0))
        from PIL import ImageDraw
        ImageDraw.Draw(shade).ellipse((x + ship.width * .08, bottom - 8, x + ship.width * .92, bottom + 10 + ship.height * .04), fill=(10, 40, 44, 70))
        pic.alpha_composite(shade)
        pic.alpha_composite(ship, (x, y))

    place(brig, (300, 250), w * .56, horizon + 6, fade=.5)
    place(galleon, (1100, 820), w * .76, h - 30)
    pic.convert('RGB').save(path, optimize=True)


# ------------------------------------------------------------------ pages

class Site:
    def __init__(self, docs):
        self.docs = docs
        self.paths = {}   # (kind, id) -> page path under docs, e.g. creatures/regions/heartland/harvest-warden.md
        self.titles = {}
        self.pages = {}   # page path -> markdown

    def add(self, key, path, title):
        self.paths[key] = path
        self.titles[key] = title

    def link(self, here, key, text=None):
        path = self.paths.get(key)
        text = text or self.titles.get(key, key[1])
        if not path:
            return text
        return f'[{text}]({os.path.relpath(path, os.path.dirname(here))})'

    def asset(self, here, path):
        """A raw HTML path from the page's final URL (directory URLs) to a file under docs."""
        stem = here[:-3]
        depth = stem.count('/') + (0 if stem.endswith('index') else 1)
        return '../' * depth + path

    def rel(self, here, path):
        return os.path.relpath(path, os.path.dirname(here))

    def grid(self, here, keys, things):
        lines = ['<div class="model-grid" markdown>', '']
        for key in keys:
            e = things[key]
            badge = ' <span class="new">New</span>' if e.get('new') else ''
            lines.append(f"- [![]({self.rel(here, 'assets/thumbs/' + thumb_name(key))}){{ loading=lazy }}<span>{e['name']}</span>{badge}]"
                         f"({self.rel(here, self.paths[key])})")
        return '\n'.join(lines + ['', '</div>', ''])

    def viewer(self, here, key):
        return f'<div class="model-viewer" data-model="{self.asset(here, "assets/models/" + model_name(key))}"></div>\n'

    def write(self):
        for path, text in self.pages.items():
            out = self.docs / path
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_text(text)


def file_name(key):
    return f"{key[0]}-{slug(spaced(key[1].removeprefix('sea_')))}"


def thumb_name(key):
    return file_name(key) + '.png'


def model_name(key):
    return file_name(key) + '.json'


def table(rows, head=('Property', 'Value')):
    rows = [(k, v) for k, v in rows if v]
    if not rows:
        return ''
    return '\n'.join([f'| {head[0]} | {head[1]} |', '|---|---|', *[f'| {cell(k)} | {cell(v)} |' for k, v in rows]]) + '\n'


PLANS = [('War band', 'fighters in front, archers behind, creepers last'),
         ('Ambush', 'two flanks from the sides, archers behind the players'),
         ('Pack', 'fast hunters with a brute behind them'),
         ('Siege', 'creepers under escort'),
         ('Skirmish', 'a line of archers behind a screen'),
         ('Raid', 'three squads at once from three sides'),
         ('Waves', 'three waves from one side, 12 seconds apart'),
         ('Pincer', 'fighters in front, hunters from behind'),
         ('Stalkers', 'hunters one at a time from all around'),
         ('Snipers', 'archers far out on two sides, creepers walking in'),
         ('Horde', 'a crowd of fighters with hunters on its edges'),
         ('Juggernaut', 'the big ones in front'),
         ('Blitz', 'creepers from three sides')]
ROLES = [('Fighters', 'zombies and the like', 'hold the front'),
         ('Archers', 'skeletons, strays, elementals, harpies and imps', 'stay back and shoot'),
         ('Hunters', 'spiders, endermen and anything that pounces, dives, blinks or burrows', 'come from the sides and from behind'),
         ('Brutes', 'golems, bulky monsters and those that charge or shake the ground', 'slow and tough'),
         ('Creepers', 'every creeper', 'walk in under escort'),
         ('Leaders', 'monsters with the Rally move', 'blow a war horn and drive the others on, from local difficulty 30; tougher captains from 70'),
         ('Menders', 'monsters with the Mend move', 'heal the others, from local difficulty 50')]


def band_regulars():
    """The two band mobs drawn for each land in art/mobs_n.py."""
    names = re.findall(r"^@mob\('([^']+)'", (Path(__file__).parent / 'mobs_n.py').read_text(), re.M)
    return {'sea_' + n.lower().replace(' ', '_').replace('-', '_') for n in names if n != 'Rave Crab'}


def war_bands_page(site, creatures, by_key):
    here = site.paths[('section', 'Encounter')]
    regulars = band_regulars()
    own = [e for e in creatures if e['place'] == 'Encounter']
    md = ['# War bands\n',
          'Now and then, at most every 10 minutes, a group of players meets a war band: the monsters of the land they stand in, in squads '
          'from more than one side, with no warning. Any monster of a region can join its band, apart from animals, sea creatures and the '
          'ambushers that hide (mimics, snappers and borers). Its body and moves decide what it does there.\n',
          '| Role | Who | In the band |', '|---|---|---|', *[f'| {a} | {b} | {c} |' for a, b, c in ROLES], '',
          '## Plans\n', 'Every band follows one of thirteen plans. The next band leaves out the kinds of monster you met last and the plan '
          'of the last one when it can. A squad may also come from a running weather event, the season or a neighbouring land.\n',
          *[f'- **{a}**: {b}.' for a, b in PLANS], '', '## Bands of each land\n',
          'The leaders, menders and band regulars of each land. Every other monster of the region can join too.\n']
    for pool in dict.fromkeys(e['pool'] for e in creatures if e['place'] == 'Region'):
        land = [e for e in creatures if e['place'] == 'Region' and e['pool'] == pool]
        moves = lambda e: {m[0] for m in e.get('moves') or []}
        chosen = [e for e in land if moves(e) & {'rally', 'mend'}] + [e for e in land if e['id'] in regulars]
        if not chosen:
            continue
        md += [f'### {pool}\n', site.grid(here, [('creature', e['id']) for e in chosen], by_key),
               f"All {len(land)} monsters of the land: {site.link(here, ('pool', pool))}.\n"]
    rave = [e for e in own if e['id'] == 'sea_rave_crab']
    if rave:
        md += ['## The rave crab\n', 'Now and then a rave crab turns up beside a crab with a few guests. Every crab near it stops fighting, '
               'stands still and dances, and the players around hear its tune. When the rave crab dies the crabs fight again.\n',
               site.grid(here, [('creature', e['id']) for e in rave], by_key)]
    other = [e for e in own if e['id'] != 'sea_rave_crab']
    if other:
        md += ['## Other dimensions\n', 'In the Nether and the End there is no land to draw a band from, so these come instead.\n',
               site.grid(here, [('creature', e['id']) for e in other], by_key)]
    site.pages[here] = '\n'.join(md)


def path_trees(repos):
    """Markdown for every country path in ucucraft-countries' paths.yml: its era perks, the root of its tree and the branches.

    Each branch is a row; each era column lists the branch's nodes at that era, each with the node it grows from."""
    res = repos / 'ucucraft-countries/src/main/resources'
    data, eras = yml(res / 'paths.yml'), yml(res / 'eras.yml')
    if not data.get('paths'):
        return '*The path list is missing from this build of the wiki.*'
    order = [e['id'] for e in eras.get('eras', [])]
    names = {e['id']: plain(e.get('display', e['id'])) for e in eras.get('eras', [])}
    words = lambda lines: ' '.join(plain(l) for l in lines or [])
    rows = sorted({n.get('era') for p in data['paths'].values() for b in (p.get('branches') or {}).values()
                   for n in (b.get('nodes') or {}).values() if n.get('era') in order}, key=order.index)
    out = []
    for p in data['paths'].values():
        out.append(f"## {plain(p['display'])}\n\n{words(p.get('description'))}\n")
        trunk = [f"- **{names.get(era, era)}:** {words(t.get('description'))}" for era, t in (p.get('tiers') or {}).items()]
        if trunk:
            out.append('Every country on this path gets:\n\n' + '\n'.join(trunk) + '\n')
        for n in (p.get('root') or {}).values():
            out.append(f"The tree starts at **{plain(n['display'])}** ({names.get(n.get('era'), n.get('era'))}): {words(n.get('description'))}\n")
        branches = p.get('branches') or {}
        if branches:
            out.append('| Branch | ' + ' | '.join(names.get(m, m) for m in rows) + ' |')
            out.append('|---' * (len(rows) + 1) + '|')
            for b in branches.values():
                nodes = b.get('nodes') or {}
                row = [f"**{cell(plain(b['display']))}**<br>{cell(words(b.get('description')))}"]
                for m in rows:
                    parts = []
                    for n in nodes.values():
                        if n.get('era') != m:
                            continue
                        name = plain(n['display'])
                        text = words(n.get('description'))
                        if text.startswith(name + ': '):
                            text = text[len(name) + 2:]
                            text = text[:1].upper() + text[1:]
                        after = [plain(nodes[r]['display']) for r in n.get('requires') or [] if r in nodes and r != next(iter(nodes))]
                        parts.append(f"**{cell(name)}**<br>{cell(text)}" + (f"<br>*after {cell(' or '.join(after))}*" if after else ''))
                    row.append('<hr>'.join(parts))
                out.append('| ' + ' | '.join(row) + ' |')
            out.append('')
    return '\n'.join(out)


def section_of(place):
    return next(s for s in SECTIONS if s[0] == place)


def layout(site, creatures, ships, things):
    for e in creatures:
        _, folder, title, nested, _ = section_of(e['place'])
        name = slug(spaced(e['id'].removeprefix('sea_')))
        path = f'creatures/{folder}/{slug(e["pool"])}/{name}.md' if nested else f'creatures/{folder}/{name}.md'
        site.add(('creature', e['id']), path, e['name'])
    for e in ships:
        site.add(('ship', e['id']), f'ships/{e["kind"]}.md', e['name'])
    for e in things:
        site.add(('item', e['id']), f'items/{CATEGORIES[e["cat"]][0]}/{slug(e["id"])}.md', e['name'])
    for place, folder, title, nested, _ in SECTIONS:
        site.add(('section', place), f'creatures/{folder}/index.md', title)
        if nested:
            for pool in dict.fromkeys(e['pool'] for e in creatures if e['place'] == place):
                site.add(('pool', pool), f'creatures/{folder}/{slug(pool)}/index.md', pool)
    for cat, (folder, title, *_ ) in CATEGORIES.items():
        site.add(('category', cat), f'items/{folder}/index.md', title)


def pool_key(site, creatures, key):
    """A drop table key (mob slug or pool:<pool>) as a link target and a label."""
    if key.startswith('pool:'):
        name = key[5:].replace('_', ' ').title()
        if ('pool', name) in site.paths:
            return ('pool', name), f'{name} mobs'
        mob = next((e for e in creatures if e['pool'] == name), None)
        return (('section', mob['place']) if mob else None), f'{name} mobs'
    return ('creature', 'sea_' + key), None


def creature_page(site, facts, creatures, e):
    key = ('creature', e['id'])
    here = site.paths[key]
    nested = section_of(e['place'])[3]
    where = site.link(here, ('pool', e['pool'])) if nested else site.link(here, ('section', e['place']))
    found = {'Mounts': f"{e.get('home', '')} ({where})", 'Region': f'{where} region', 'Underground': where, 'Event': f'{where} event',
             'Animals': f"{e['pool'].replace(' Fauna', '')} ({where})"}.get(e['place'], f"{e['pool']} ({where})")
    body = e['base'][0].upper() + e['base'][1:] + (f", {e['build']}" if e.get('build') else '')
    size = f"{round(e['span'][0] * 100)} to {round(e['span'][1] * 100)}%, different for each one" if e['span'][0] < e['span'][1] else ''
    colours = ''
    if e.get('morphs'):
        names = ['normal', *e['morphs']]
        colours = ', '.join(names[:-1]) + f' and {names[-1]} (rare)'
    rows = [('Found in', found), ('Body', body), ('Size', size), ('Trait', e.get('trait')), ('Colours', colours),
            ('Light', f"Level {e['light']} around it" if e.get('light') else '')]
    md = [f"# {e['name']}\n"]
    if e.get('new'):
        md.append(NEW.format('This creature'))
    md += [site.viewer(here, key), table(rows)]
    if e.get('ride'):
        md += ['## Riding\n', e['ride'] + '.\n']
    if e.get('moves'):
        md += ['## Special moves\n', *[f'- **{label}**: {text}.' for _, label, text in e['moves']], '']
    drops = facts.mob_drops(e['id'].removeprefix('sea_'), slug(e['pool']).replace('-', '_'))
    wears = facts.cosmetic_drops(e['id'].removeprefix('sea_')) if e['place'] not in ('Mounts', 'Animals') else []
    own = facts.own_drops(e['id'].removeprefix('sea_'))
    if own or drops or wears:
        md += ['## Drops\n', '| Item | Chance | |', '|---|---|---|']
        md += [f"| {site.link(here, ('item', i), facts.name(i))} | {pct(c)} | {n} |" for i, n, c in own]
        md += [f"| {site.link(here, ('item', i), facts.name(i))} | {pct(c)} | {'every ' + e['pool'] + ' mob' if via else ''} |" for i, c, via in drops]
        wardrobe = os.path.relpath('mechanics/wardrobe.md', os.path.dirname(here))
        md += [f"| {site.link(here, ('item', i))} | {pct(c)} | for your [wardrobe]({wardrobe}) |" for i, c in wears]
        md.append('')
    crews = [s for s in site.ships if any(c[0] == e['id'] for c in s['crew'])]
    if crews:
        md += ['## Ships\n', 'Sails as crew on ' + ', '.join(site.link(here, ('ship', s['id'])) for s in crews) + '.\n']
    md += ['## Commands\n', '```text', f"/bmob spawn {e['id']} 1", '```', '']
    site.pages[here] = '\n'.join(md)


def ship_page(site, e, creatures):
    key = ('ship', e['id'])
    here = site.paths[key]
    by_id = {c['id']: c for c in creatures}
    crew = {}
    for id, *_ in e['crew']:
        crew[id] = crew.get(id, 0) + 1
    p = e['prize']
    rows = [('Class', e['kind'].title()), ('Size', f"{e['size'][0]} blocks long, {e['size'][1]} wide"),
            ('Guns', '1 mortar' if e['kind'] == 'ketch' else f"{e['guns']} on each side"), ('Hull', f"{e['hull']} health"),
            ('Speed', f"{e['speed'] * 20:.1f} blocks a second"), ('Crew', str(len(e['crew']))),
            ('Sails', (', or '.join(e['fleet'])).capitalize()), ('Captured', f"{p['count']} blocks, {p['size'][2]} long, {p['size'][0]} wide")]
    md = [f"# {e['name']}\n"]
    if e.get('new'):
        md.append(NEW.format('This ship'))
    md += [site.viewer(here, key), table(rows), '## How it fights\n', e['trait'] + '.\n', '## Crew\n', '| Creature | Aboard |', '|---|---|']
    md += [f"| {site.link(here, ('creature', id), by_id[id]['name'] if id in by_id else id)} | {n} |" for id, n in crew.items()]
    md += ['', '## Captured\n', 'Capturing ships is not on the server yet. Once it is, a beaten ship is rebuilt from blocks '
           f"({p['count']} of them). Pick **Captured** above the model to see it.\n",
           '## Commands\n', '```text', f"/mobs pirates {e['kind']}", '```', '']
    site.pages[here] = '\n'.join(md)


def recipe_text(site, facts, here, r):
    parts = []
    for spec, n in facts.ingredients(r):
        if isinstance(spec, dict) and 'item' in spec:
            name = site.link(here, ('item', spec['item']), facts.name(spec['item']))
        else:
            m = spec if isinstance(spec, str) else spec.get('material', '?')
            name = MATERIALS.get(m, m.replace('_', ' ').title())
        parts.append(f'{n} × {name}' if n > 1 else name)
    kind = {'furnace': 'Smelt', 'smoker': 'Smoke', 'campfire': 'Cook on a campfire'}.get(r.get('type'), 'Craft')
    shape = ' (shaped)' if r.get('type') == 'shaped' else ''
    return f"{kind}{shape}: " + ' + '.join(parts)


def item_page(site, facts, creatures, e):
    key = ('item', e['id'])
    here = site.paths[key]
    id, cat = e['id'], e['cat']
    crop = e.get('crop')
    spec = facts.crops.get(crop) or {}
    kind = KIND[cat] + (f", worn {SLOT[e['slot']]}" if e.get('slot') else ', worn on the head' if cat == 'head' else '')
    rows = [('Category', site.link(here, ('category', cat))), ('Kind', kind), ('What it does', facts.lore.get(id, '')),
            ('Warmth', facts.warmth(id)), ('Food', facts.food(id))]
    md = [f"# {e['name']}\n", site.viewer(here, key)]
    if cat == 'crop':
        seed, produce = spec.get('seed', f'{crop}_seeds'), spec.get('produce', crop)
        rows = [('Category', site.link(here, ('category', cat))), ('Planted from', site.link(here, ('item', seed), facts.name(seed))),
                ('Harvest', site.link(here, ('item', produce), facts.name(produce)))]
        md += [table(rows), '## Growing\n', table(facts.growing(crop), ('Condition', 'Value')),
               'Pick a stage above the model to see the plant grow.\n']
    else:
        md.append(table(rows))
    get, uses = [], []
    for k, chance in facts.drop_sources(id, creatures):
        target, label = pool_key(site, creatures, k)
        get.append(f"Dropped by {site.link(here, target, label) if target else label} ({pct(chance)})")
    for mob in creatures:
        if mob['place'] not in ('Mounts', 'Animals'):
            get += [f"Dropped by {site.link(here, ('creature', mob['id']))}, which wears it ({pct(c)}, more at high difficulty)"
                    for i, c in facts.cosmetic_drops(mob['id'].removeprefix('sea_')) if i == id]
    get += [f'Found {pct(c)} of the time from {where}' for c, where in facts.finds(id)]
    get += [recipe_text(site, facts, here, r) for r in facts.made_by(id)]
    if cat == 'seeds':
        home = (facts.growing(crop) or [('', '')])[0][1]
        get.append(f'Breaking grass or ferns in its home lands ({home}) now and then')
        get.append(f"Harvesting the {site.link(here, ('item', 'crop_' + crop), facts.crop_names.get(crop, crop) + ' plant')}")
    if cat == 'relic':
        regions = [r.title() for r, ids in RELIC_REGIONS.items() if id in ids]
        shrine = os.path.relpath('mechanics/shrine.md', os.path.dirname(here))
        drops = os.path.relpath('mechanics/drops.md', os.path.dirname(here))
        get.append(f"Dropped by Champions (1%) and Elites (10%) in {', '.join(regions)} ([drops]({drops}#relics))")
        uses.append(f"Set it in your country's [shrine]({shrine}) for an effect the whole country shares")
    if cat in COSMETIC:
        uses.append(f"Wear it in your [wardrobe]({os.path.relpath('mechanics/wardrobe.md', os.path.dirname(here))}): others see it over your armour")
    if cat == 'produce' and crop:
        get.append(f"Harvesting the {site.link(here, ('item', 'crop_' + crop), facts.crop_names.get(crop, crop) + ' plant')}")
    if get and cat != 'crop':
        md += ['## How to get it\n', *[f'- {g}' for g in get], '']
    for r in facts.used_in(id):
        result = r.get('result') or {}
        target = site.link(here, ('item', result['item']), facts.name(result['item'])) if 'item' in result else MATERIALS.get(result.get('material'), str(result.get('material', '')).title())
        uses.append(f'{target}: {recipe_text(site, facts, here, r)}')
    if cat == 'seeds':
        uses.append(f"Plant it on farmland to grow a {site.link(here, ('item', 'crop_' + crop), facts.crop_names.get(crop, crop) + ' plant')}")
    if uses:
        md += ['## Used for\n', *[f'- {u}' for u in uses], '']
    give = spec.get('seed', f'{crop}_seeds') if cat == 'crop' else id
    md += ['## Commands\n', '```text', f'/items give {give}', '```', '']
    site.pages[here] = '\n'.join(md)


def index_pages(site, creatures, ships, things, by_key):
    # Creatures
    md = ['# Creatures\n', f'Every custom creature on the Sundered Sea, {len(creatures)} in all. Each page has the model to turn and '
          'animate, where the creature lives, what it does and what it drops. Anything tagged **New** is drawn but not on the server yet, '
          'and so are the sea creatures\' new colours and sizes.\n', '| Section | Creatures | Who lives there |', '|---|---|---|']
    for place, folder, title, nested, intro in SECTIONS:
        n = sum(e['place'] == place for e in creatures)
        if n:
            md.append(f"| {site.link('creatures/index.md', ('section', place))} | {n} | {intro} |")
    md.append('')
    for place, folder, title, nested, intro in SECTIONS:
        group = [e for e in creatures if e['place'] == place]
        if not group:
            continue
        md += [f"## {site.link('creatures/index.md', ('section', place))}\n", site.grid('creatures/index.md', [('creature', e['id']) for e in group[:8]], by_key)]
        if len(group) > 8:
            md.append(f"And {len(group) - 8} more in {site.link('creatures/index.md', ('section', place))}.\n")
    site.pages['creatures/index.md'] = '\n'.join(md)
    for place, folder, title, nested, intro in SECTIONS:
        group = [e for e in creatures if e['place'] == place]
        if not group:
            continue
        here = site.paths[('section', place)]
        pools = list(dict.fromkeys(e['pool'] for e in group))
        md = [f'# {title}\n', intro + '\n']
        for pool in pools:
            members = [('creature', e['id']) for e in group if e['pool'] == pool]
            if len(pools) > 1:
                md.append(f"## {site.link(here, ('pool', pool)) if nested else pool.replace(' Fauna', '')}\n")
            md.append(site.grid(here, members, by_key))
        site.pages[here] = '\n'.join(md)
        if place == 'Encounter':
            war_bands_page(site, creatures, by_key)
        if nested:
            for pool in pools:
                pool_here = site.paths[('pool', pool)]
                members = [e for e in group if e['pool'] == pool]
                kind = {'Region': 'region', 'Underground': 'part of the underground', 'Event': 'event'}[place]
                text = f'The {len(members)} creatures of the {pool} {kind}.' if place != 'Event' or pool not in ('Spring', 'Summer', 'Autumn', 'Winter') \
                    else f'The {len(members)} creatures that come out in {pool.lower()}, in seasonal dress.'
                site.pages[pool_here] = '\n'.join([f'# {pool}\n', text + '\n', site.grid(pool_here, [('creature', e['id']) for e in members], by_key),
                                                   '| Creature | Body | Trait |', '|---|---|---|',
                                                   *[f"| {site.link(pool_here, ('creature', e['id']))} | {e['base']} | {cell(e.get('trait', ''))} |" for e in members], ''])
    # Ships
    here = 'ships/index.md'
    md = ['# Ships\n', 'The Black Sails pirate fleet. Each page shows the ship under sail with its crew on deck, and the block build it becomes '
          'once captured. Ships tagged **New** are drawn but not on the server yet, and capturing ships is not on the server yet either.\n',
          site.grid(here, [('ship', e['id']) for e in ships], by_key), '| Ship | Guns | Hull | Speed | Crew |', '|---|---|---|---|---|']
    md += [f"| {site.link(here, ('ship', e['id']))} | {'1 mortar' if e['kind'] == 'ketch' else e['guns'] * 2} | {e['hull']} | {e['speed'] * 20:.1f} | {len(e['crew'])} |" for e in ships]
    site.pages[here] = '\n'.join(md + [''])
    # Items
    here = 'items/index.md'
    md = ['# Items\n', f'{len(things)} custom items: clothing, instruments and finds from the seasons and the weather, and the crops, seeds, '
          'harvests and dishes of the farms, and the hats and coats mobs drop for your wardrobe. Each page says what the item does, where it comes from and what it makes.\n']
    for cat, (folder, title, _, intro) in CATEGORIES.items():
        group = [('item', e['id']) for e in things if e['cat'] == cat]
        if group:
            md += [f"## {site.link(here, ('category', cat))}\n", intro + '\n', site.grid(here, group[:8] if cat in COSMETIC else group, by_key)]
            if cat in COSMETIC and len(group) > 8:
                md.append(f"And {len(group) - 8} more in {site.link(here, ('category', cat))}.\n")
    site.pages[here] = '\n'.join(md)
    for cat, (folder, title, _, intro) in CATEGORIES.items():
        group = [e for e in things if e['cat'] == cat]
        cat_here = site.paths[('category', cat)]
        md = [f'# {title}\n', intro + '\n']
        if cat in COSMETIC:
            # By where the mobs live, in the order of the Creatures tab.
            md.append(f"How wearing them works: [the wardrobe]({os.path.relpath('mechanics/wardrobe.md', os.path.dirname(cat_here))}).\n")
            place_of = {e['id']: e['place'] for e in creatures}
            for place, _, name, _, _ in SECTIONS:
                here_from = [('item', e['id']) for e in group if place_of[e['mob']] == place]
                if here_from:
                    md += [f"## {site.link(cat_here, ('section', place), name)}\n", site.grid(cat_here, here_from, by_key)]
        else:
            md.append(site.grid(cat_here, [('item', e['id']) for e in group], by_key))
        site.pages[cat_here] = '\n'.join(md)


def nav(site, creatures, ships, things):
    def entry(key):
        return {site.titles[key]: site.paths[key]}
    out = []
    sections = ['creatures/index.md']
    for place, folder, title, nested, _ in SECTIONS:
        group = [e for e in creatures if e['place'] == place]
        if not group:
            continue
        children = [site.paths[('section', place)]]
        if nested:
            for pool in dict.fromkeys(e['pool'] for e in group):
                children.append({pool: [site.paths[('pool', pool)], *[entry(('creature', e['id'])) for e in group if e['pool'] == pool]]})
        else:
            children += [entry(('creature', e['id'])) for e in group]
        sections.append({title: children})
    out.append({'Creatures': sections})
    out.append({'Ships': ['ships/index.md', *[entry(('ship', e['id'])) for e in ships]]})
    out.append({'Items': ['items/index.md', *[{title: [site.paths[('category', cat)], *[entry(('item', e['id'])) for e in things if e['cat'] == cat]]}
                                             for cat, (folder, title, *_) in CATEGORIES.items()]]})
    return out


def menu_into(config, sections):
    """Put the generated menu into zensical.toml's nav. The site either keeps its own Creatures, Ships and
    Items sections and marks where the generated pages go with the strings "@creatures", "@ships" and
    "@items" (the site lists each section's index page itself), or has a "  # models" line that becomes all
    three sections."""
    marks = {'Creatures': '"@creatures"', 'Ships': '"@ships"', 'Items': '"@items"'}
    if any(mark in config for mark in marks.values()):
        for section in sections:
            (title, children), = section.items()
            mark = marks[title]
            if mark not in config:
                raise SystemExit(f'zensical.toml marks some generated sections but not {mark}')
            config = config.replace(mark, ', '.join(toml(child) for child in children[1:]))
        return config
    if '  # models\n' not in config:
        raise SystemExit('zensical.toml needs "@creatures", "@ships" and "@items" in nav, or a "  # models" line')
    return config.replace('  # models\n', ''.join(f'  {toml(item)},\n' for item in sections))


def toml(value):
    if isinstance(value, str):
        return json.dumps(value, ensure_ascii=False)
    if isinstance(value, list):
        return '[' + ', '.join(toml(v) for v in value) + ']'
    return '{ ' + ', '.join(f'{toml(k)} = {toml(v)}' for k, v in value.items()) + ' }'


# ------------------------------------------------------------------ main

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--site', type=Path, required=True, help='checkout of ucucraft.github.io (zensical.toml and docs/)')
    parser.add_argument('--out', type=Path, required=True, help='build folder: gets zensical.toml and docs/')
    parser.add_argument('--repos', type=Path, default=HERE.parents[1])
    args = parser.parse_args()
    out, repos = args.out, args.repos
    if out.exists():
        shutil.rmtree(out)
    docs = out / 'docs'
    shutil.copytree(args.site / 'docs', docs)
    (docs / 'javascripts').mkdir(exist_ok=True)
    (docs / 'stylesheets').mkdir(exist_ok=True)
    shutil.copy(HERE / 'wiki/models.js', docs / 'javascripts/models.js')
    shutil.copy(HERE / 'wiki/models.css', docs / 'stylesheets/models.css')

    with tempfile.TemporaryDirectory() as tmp:
        _, entries = build.build(Path(tmp))
    facts = Facts(repos)
    land = lands()
    ships = [e for e in entries if e['base'] == 'ship']
    creatures = [e for e in entries if e['base'] != 'ship']
    for e in entries:
        e.setdefault('land', land.get(e['name']) or land.get(e['pool']) or land['Heartland'])
    things = item_models(facts)

    site = Site(docs)
    site.ships = ships
    layout(site, creatures, ships, things)
    by_key = {('creature', e['id']): e for e in creatures} | {('ship', e['id']): e for e in ships} | {('item', e['id']): e for e in things}
    for e in creatures:
        creature_page(site, facts, creatures, e)
    for e in ships:
        ship_page(site, e, creatures)
    for e in things:
        item_page(site, facts, creatures, e)
    index_pages(site, creatures, ships, things, by_key)
    site.write()

    # Models for the viewer, and thumbnails.
    models, thumbs = docs / 'assets/models', docs / 'assets/thumbs'
    models.mkdir(parents=True)
    thumbs.mkdir(parents=True)
    crew_models = {e['id']: {k: e[k] for k in ('png', 'size', 'bones', 'cubes', 'clips', 'base')} for e in creatures}
    jobs = []
    for key, e in by_key.items():
        data = {k: v for k, v in e.items() if k not in TEXT_ONLY}
        if key[0] == 'ship':
            data['crewModels'] = {id: crew_models[id] for id in dict.fromkeys(c[0] for c in e['crew']) if id in crew_models}
        (models / model_name(key)).write_text(json.dumps(data, separators=(',', ':')))
        jobs.append((e, str(thumbs / thumb_name(key)), dict(yaw=58, pitch=16) if key[0] == 'ship' else dict(yaw=e['yaw']) if 'yaw' in e else {}))
    with ProcessPoolExecutor() as pool:
        list(pool.map(thumbnail, jobs, chunksize=8))
    home = docs / 'assets/home'
    home.mkdir(parents=True, exist_ok=True)
    pick = lambda group, *names: [next(e for e in group if e['name'] == n or e['id'] == n) for n in names]
    row(pick(creatures, 'Hollow Oak', 'Moss Strider', 'Puffball Creeper'), home / 'creatures.png')
    row(pick(ships, 'ship_galleon'), home / 'ships.png', yaw=58, pitch=16)
    row(pick(things, 'christmas_hat', 'storm_glass', 'rice_bowl'), home / 'items.png')
    hero(*pick(ships, 'ship_galleon', 'ship_brig'), home / 'hero.png')

    # Counts in the hand-written pages, the menu and the build record.
    counts = dict(creatures=len(creatures), ships=len(ships), items=len(things), cosmetics=len(facts.cosmetics))
    trees = None
    for page in docs.rglob('*.md'):
        text = page.read_text()
        if '{{path-trees}}' in text:
            trees = trees or path_trees(repos)
            text = text.replace('{{path-trees}}', trees)
            page.write_text(text)
        if '{{' in text:
            for k, v in counts.items():
                text = text.replace('{{' + k + '}}', str(v))
            page.write_text(text)
    config = (args.site / 'zensical.toml').read_text()
    (out / 'zensical.toml').write_text(menu_into(config, nav(site, creatures, ships, things)))
    sources = {r: commit(repos / r) for r in ('ucucraft-mobs', 'ucucraft-items', 'ucucraft-weather', 'ucucraft-farming', 'ucucraft-countries')}
    sources['ucucraft.github.io'] = commit(args.site)
    (docs / 'build.json').write_text(json.dumps(dict(sources=sources, counts=counts), indent=1) + '\n')
    print(f"wiki: {counts['creatures']} creatures, {counts['ships']} ships, {counts['items']} items, {len(site.pages)} pages -> {out}")


if __name__ == '__main__':
    main()
