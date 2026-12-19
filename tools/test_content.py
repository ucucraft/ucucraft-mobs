"""Cross-check the generated pack without a server. Model checks need numpy and Pillow."""
import base64
import io
import json
import re
import sys
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_pack
from build_pack import ROOT, SEA, roster
from profile_models import atlas
from skins import convert, profiles

try:
    import numpy  # noqa: F401
    from PIL import Image
except ImportError:
    Image = None


class IndexTest(unittest.TestCase):
    def test_bestiary_and_index_are_current(self):
        with tempfile.TemporaryDirectory() as tmp:
            build_pack.build(Path(tmp))
            self.assertEqual((Path(tmp) / 'BESTIARY.md').read_text(), (ROOT / 'BESTIARY.md').read_text())
            rows = [r.split('\t') for r in (Path(tmp) / 'roster.tsv').read_text().splitlines()]
            self.assertEqual({15}, {len(r) for r in rows})
            yml = (Path(tmp) / 'sea.yml').read_text()
            for key, _, _, species, *_ in rows:
                self.assertIn(f'{key}:\n  Type: {species}\n', yml)
                self.assertIn("  Model: ''\n", yml.split(key + ':\n', 1)[1].split('  Health:', 1)[0])

    def test_coverage(self):
        mobs = list(roster())
        self.assertEqual(420, len(mobs))
        self.assertEqual({'fauna': 36, 'mount': 6, 'elemental': 9, 'sea': 14, 'salamander': 7, 'plain': 32, 'newt': 8, 'tortoise': 4, 'golem': 4, 'sporeling': 3, 'mimic': 4, 'snapper': 3, 'antlion': 3, 'borer': 1, 'wasp': 2, 'imp': 2, 'harpy': 1}, {r: sum(m.role == r for m in mobs) for r in {m.role for m in mobs} - {'-'}})
        self.assertEqual(set(SEA), {m.slug for m in mobs if m.role == 'sea'})
        self.assertEqual({'spring': 5, 'summer': 5, 'autumn': 5, 'winter': 5}, {s: sum(m.pool == s for m in mobs) for s in ('spring', 'summer', 'autumn', 'winter')})
        self.assertEqual(32, len({r for m in mobs for r in m.regions if r[0] not in '-*~^+@'}))


class ImporterTest(unittest.TestCase):
    def test_local_profile_and_legacy_duplicate(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            key = 'e' * 64
            payload = {'textures': {'SKIN': {'url': 'https://textures.minecraft.net/texture/' + key}}}
            for folder in ['function', 'functions']:
                file = root / f'data/demo/{folder}/husk/desert.mcfunction'
                file.parent.mkdir(parents=True)
                file.write_bytes(base64.b64encode(json.dumps(payload).encode()))
            self.assertEqual(1, len(profiles(root)))
            png = atlas(5, ['22586a', 'b08549', '87ffe5'])
            (root / (key + '.png')).write_bytes(png)
            convert(root, root, root / 'test.zip')
            with ZipFile(root / 'test.zip') as pack:
                item, = pack.namelist()
                data = json.loads(pack.read(item))
                self.assertEqual(png, base64.b64decode(data['textures'][1]['source'].split(',')[1]))


@unittest.skipUnless(Image, 'numpy and Pillow are not installed')
class ModelTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        sys.path.insert(0, str(ROOT / 'art'))
        import build
        cls.tmp = tempfile.TemporaryDirectory()
        build.build(Path(cls.tmp.name))
        with ZipFile(Path(cls.tmp.name) / 'sea-content.zip') as pack:
            cls.models = {n.split('/')[-1][4:-8]: json.loads(pack.read(n)) for n in pack.namelist() if n.endswith('.bbmodel')}
            cls.yml = pack.read('BetterMob/mobs/sea.yml').decode()

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def test_every_mob_has_a_distinct_model(self):
        expected = {m.slug for m in roster()}
        for m in roster():
            if m.role == 'sea':
                self.assertTrue(2 <= len(m.morphs) <= 4)
            for colour in m.morphs:
                name = m.slug + '__' + colour
                expected.add(name)
                if m.role == 'mount':  # Their coats are drawings of their own.
                    self.assertEqual({b['name'] for b in self.models[m.slug]['groups'] if b['name'][:5] in ('seat_', 'tack_')},
                                     {b['name'] for b in self.models[name]['groups'] if b['name'][:5] in ('seat_', 'tack_')}, name)
                    continue
                for key in ('resolution', 'elements', 'groups', 'outliner', 'animations'):
                    self.assertEqual(self.models[m.slug][key], self.models[name][key], name)
        self.assertEqual(expected, set(self.models))
        self.assertEqual(len(expected), len({d['textures'][0]['source'] for d in self.models.values()}))

    def test_animals(self):
        habitats = {m.pool: m.palette for m in roster() if m.regions[0][0] not in '-*~^+@'}
        self.assertEqual(15, len(habitats))
        for land, palette in habitats.items():
            local = [m for m in roster() if m.role == 'fauna' and m.regions == ['@' + land]]
            self.assertGreaterEqual(len({m.species for m in local}), 2, land)
            for m in local:
                self.assertEqual(palette, m.palette)
                data = self.models[m.slug]
                self.assertLess(len(data['elements']), 60)
                bones = {b['name'] for b in data['groups']}
                clips = {a['name']: a for a in data['animations']}
                feed = {'pig': 'root', 'chicken': 'peck'}.get(m.species, 'graze')
                self.assertLessEqual({feed, 'look', 'run', 'baby'}, set(clips), m.slug)
                self.assertLessEqual({'skull', 'hi_head'}, bones)
                if m.species == 'sheep':
                    self.assertLessEqual({'wool', 'wool_cap', 'wool_rf', 'wool_lf', 'wool_rb', 'wool_lb'}, bones)
                if m.species == 'goat':
                    self.assertLessEqual({'horn_left', 'horn_right'}, bones)
                if m.species in ('pig', 'wolf'):
                    for layer in ['saddle'] if m.species == 'pig' else ['collar', 'armour']:
                        self.assertIn(layer, bones)
                        self.assertIn(layer, clips)
                if m.trait in ('bristle', 'butt'):
                    self.assertEqual(.8, clips['paw']['length'])
                    self.assertIn('attack', clips)

    def test_mounts(self):
        swimmers = ('isleback_turtle', 'sailwing_manta')
        java = (ROOT / 'src/main/java/net/ucucraft/mobs/companion/Steed.java').read_text()
        for slug in [m.slug for m in roster() if m.role == 'mount'] + list(swimmers):
            for name in [n for n in self.models if n == slug or slug not in swimmers and n.startswith(slug + '__')]:
                data = self.models[name]
                clips = {a['name']: a for a in data['animations']}
                bones = {b['name']: b for b in data['groups']}
                self.assertLess(len(data['elements']), 190, name)
                self.assertLessEqual({'saddle'} if slug in swimmers else {'saddle', 'eat', 'sit', 'jump', 'special', 'attack', 'chase'}, set(clips), name)
                self.assertEqual('climb' in clips and 'swim' in clips, slug == 'great_salamander', name)
                # The hidden animal holds its rider at this height, in the middle of its back.
                height = float(re.search(slug.upper() + r'\(\w+\.class, (?:[\d.]+, ){8}([\d.]+)', java).group(1))
                seat = bones['seat_0']['origin']
                self.assertEqual((0, height), tuple(seat[:2]), name)
                if slug not in swimmers:
                    self.assertEqual(0, seat[2], name)
                # Tack is hidden in every clip but its own.
                tack = {b['uuid'] for b in data['groups'] if b['name'].startswith(('tack_saddle', 'tack_chest'))}
                for clip, a in clips.items():
                    for uid in tack:
                        scale = [k['data_points'][0]['x'] for k in a['animators'].get(uid, {}).get('keyframes', []) if k['channel'] == 'scale']
                        if clip not in ('saddle', 'chest'):
                            self.assertEqual({'0.01'}, set(scale), f'{name} {clip}')

    def test_clips(self):
        need = {'zombie': {'aggro', 'attack', 'swim'}, 'husk': {'aggro', 'attack'}, 'drowned': {'aggro', 'attack', 'swim'},
                'skeleton': {'aggro', 'shoot', 'attack'}, 'stray': {'shoot', 'attack'}, 'bogged': {'aggro', 'shoot'},
                'creeper': {'swell'}, 'spider': {'attack'}, 'silverfish': {'attack'}, 'mooshroom': {'graze'},
                'enderman': {'aggro', 'attack', 'carry'}}
        for m in roster():
            clips = {a['name']: a for a in self.models[m.slug]['animations']}
            self.assertLessEqual({'idle', 'walk', 'hurt', 'death', 'spawn'} | (set() if m.trait in ('gentle', 'calm', 'fortune') or m.role in ('sea', 'fauna') else {'chase'}) | ({'attack'} if m.role in build_pack.KIN else need.get(m.species, set())), set(clips), m.slug)
            # A dead mob disappears after 20 ticks.
            self.assertLessEqual(clips['death']['length'], 1, m.slug)
            self.assertLessEqual(clips['spawn']['length'], 1.7, m.slug)
            for name in {'idle', 'walk', 'chase', 'run', 'sleep', 'sit'} & set(clips):
                self.assertEqual('loop', clips[name]['loop'])
                for part in clips[name]['animators'].values():
                    for channel in ('rotation', 'position', 'scale'):
                        keys = [k for k in part['keyframes'] if k['channel'] == channel]
                        if not keys:
                            continue
                        first, last = ([float(k['data_points'][0][a]) for a in 'xyz'] for k in (keys[0], keys[-1]))
                        for a, b in zip(first, last):
                            off = abs(a - b) % 360 if channel == 'rotation' else abs(a - b)
                            self.assertLess(min(off, 360 - off), .2, f'{m.slug} {name} {part["name"]} jumps when it loops')

    def test_legs_move_when_a_mob_moves(self):
        for m in roster():
            for clip in ('walk', 'chase', 'run'):
                data = self.models[m.slug]
                found = [a for a in data['animations'] if a['name'] == clip]
                legs = {b['name'] for b in data['groups'] if b['name'].startswith('leg_')}
                if not found or not legs or m.role == 'sea':
                    continue
                swing = {}
                for part in found[0]['animators'].values():
                    keys = [[float(k['data_points'][0][a]) for a in 'xyz'] for k in part['keyframes'] if k['channel'] == 'rotation']
                    if part['name'] in legs and keys:
                        swing[part['name']] = max(max(c) - min(c) for c in zip(*keys))
                self.assertEqual(legs, {n for n, v in swing.items() if v > 15}, f'{m.slug} {clip}')

    def test_spawn_ends_where_idle_starts(self):
        for slug, data in self.models.items():
            clips = {a['name']: a for a in data['animations']}
            names = {u: p['name'] for u, p in clips['spawn']['animators'].items()}
            for uid, name in names.items():
                for channel in ('rotation', 'position'):
                    end = [k for k in clips['spawn']['animators'][uid]['keyframes'] if k['channel'] == channel]
                    if not end:
                        continue
                    start = [k for k in clips['idle']['animators'].get(uid, {}).get('keyframes', []) if k['channel'] == channel]
                    a = [float(end[-1]['data_points'][0][x]) for x in 'xyz']
                    b = [float(start[0]['data_points'][0][x]) for x in 'xyz'] if start else [0, 0, 0]
                    for u, v in zip(a, b):
                        off = abs(u - v) % 360
                        self.assertLess(min(off, 360 - off) if channel == 'rotation' else abs(u - v), 3, f'{slug} {name} {channel} snaps after it arrives')

    def test_moves_land_when_the_server_says_so(self):
        java = (ROOT / 'src/main/java/net/ucucraft/mobs/variant/Move.java').read_text()
        table = {n.lower(): (int(lands), int(lasts)) for n, lands, lasts in re.findall(r'^    ([A-Z]+)\([\d.]+, [\d.]+, (\d+), (\d+),', java, re.M)}
        self.assertEqual({k: round(v.lands * 20) for k, v in build_pack.MOVES.items()}, {k: v[0] for k, v in table.items()})
        held = {'charge', 'roll', 'dive', 'spin', 'guard', 'breath', 'burrow', 'hide'}
        for m in roster():
            clips = {a['name']: a for a in self.models[m.slug]['animations']}
            for move in m.moves:
                self.assertIn(move, clips, m.slug)
                self.assertGreaterEqual(clips[move]['length'], build_pack.MOVES[move].lands, f'{m.slug} {move}')
                if move in held:
                    self.assertEqual('loop', clips[move + '_on']['loop'], f'{m.slug} {move}')
            self.assertFalse(m.moves and (m.role in ('plain', 'sea') or m.pool == 'black_sails'), m.slug)

    def test_every_body_of_its_own_fights_its_own_way(self):
        own = [m for m in roster() if m.role in build_pack.KIN and m.role != 'elemental']
        self.assertTrue(all(m.moves for m in own), [m.slug for m in own if not m.moves])
        # Colour alone is not a variant. Two of a kind in one place must not fight alike.
        self.assertLessEqual(set(build_pack.MOVES), {x for m in roster() for x in m.moves})

    def test_declared_light_matches_the_art(self):
        import build
        for m in roster():
            self.assertEqual(build.light(build.draw(m.slug)), m.light, m.slug)

    def test_builds_and_fuses_show(self):
        import build, fuses
        for m in roster():
            names = {c.name for c in build.draw(m.slug).cubes}
            if m.build in ('stout', 'broad', 'heavy'):
                self.assertTrue(names & {'belly', 'chest', 'knob'}, m.slug)
            if m.species == 'creeper':
                # Each one bursts in its own way, and only everyday creepers swell like the vanilla one.
                self.assertTrue(m.role == 'plain' or m.slug in fuses.FUSES, m.slug)
                clip, = [a for a in self.models[m.slug]['animations'] if a['name'] == 'swell']
                self.assertEqual(1.5, clip['length'], m.slug)
        keg = next(a for a in self.models['powder_monkey']['animations'] if a['name'] == 'swell')
        body = [k for a in keg['animators'].values() if a['name'] == 'body' for k in a['keyframes'] if k['channel'] == 'scale']
        self.assertTrue(all(abs(float(k['data_points'][0]['x']) - 1) < .02 for k in body), 'only the keg swells')

    def test_golem_swings_leave_the_legs_running(self):
        for m in roster():
            if m.role != 'golem':
                continue
            for clip in self.models[m.slug]['animations']:
                if clip['name'] in ('attack', 'hurt'):
                    self.assertFalse({'root', 'leg_r', 'leg_l'} & {a['name'] for a in clip['animators'].values()}, m.slug)

    def test_golem_ground_strikes(self):
        # A generic two-arm swing can bury a long hand or leave a blade above the wave.
        from render import Scene
        for kind, move, part in (('boulder', 'quake', 'knuckle'), ('crystal', 'quake', 'blade'),
                                 ('magma', 'quake', 'hearth'), ('cave', 'slam', 'claw')):
            data = self.models[kind + '_golem']
            scene = Scene(data)
            # Measure the striking surface alone, without the feet.
            scene.elements = {u: e if e['name'].removesuffix('_glow') == part else {**e, 'faces': {}} for u, e in scene.elements.items()}
            lands = build_pack.MOVES[move].lands
            high, low = [min(p[1] for quad in scene.quads([(move, t)]) for p in quad[0]) for t in (lands - .25, lands)]
            self.assertGreater(high, 8, kind)
            self.assertLess(abs(low), 1, kind)

    def test_enderman_heads_hide_the_vanilla_eyes(self):
        # The same for endermen, drawn at 0.96. The vanilla head spans 37 to 45 and rises five units in a scream,
        # which can start at any point of a chase.
        import numpy as np
        from render import Scene
        size, calm, scream = .96, (40, 41), (45, 46)
        for m in roster():
            if m.species != 'enderman':
                continue
            data = self.models[m.slug]
            maw, = [e for e in data['elements'] if e['name'] == 'maw']
            low, high = np.array(maw['from']) - maw['inflate'], np.array(maw['to']) + maw['inflate']
            scene = Scene(data)
            for clip in ('idle', 'walk', 'aggro', 'chase', 'carry', 'attack', 'hurt'):
                for under in ('idle', 'chase') if clip in ('attack', 'hurt', 'aggro') else ('idle',):
                    for i in range(21):
                        at = scene.anims[clip][0] * i / 20
                        scene.quads([('idle', 0), (under, at), (clip, at)])
                        M, T = scene.frames['hi_head']
                        for y in calm if clip in ('idle', 'walk', 'carry') else calm + scream:
                            for x in (-4, 4):
                                eye = np.linalg.inv(M) @ (np.array([x, y, -4]) * size - T)
                                self.assertTrue((eye >= low).all() and (eye <= high).all(), f'{m.slug} {under}+{clip} {at:.2f} {eye.round(2)}')

    def test_children_keep_time_with_a_moving_bone(self):
        # Without a key of its own a child can miss the start of a clip, and a head hangs in the air as the body falls.
        for slug, data in self.models.items():
            for clip in data['animations']:
                stack = [(node, False) for node in data['outliner'] if not isinstance(node, str)]
                while stack:
                    node, moving = stack.pop()
                    has = node['uuid'] in clip['animators']
                    self.assertTrue(has or not moving, f"{slug} {clip['name']} {node['uuid']}")
                    stack += [(n, moving or has) for n in node['children'] if not isinstance(n, str)]

    def test_geometry(self):
        for slug, data in self.models.items():
            size = data['resolution']['width']
            sheet = Image.open(io.BytesIO(base64.b64decode(data['textures'][0]['source'].split(',')[1]))).convert('RGBA')
            self.assertEqual((size, size), sheet.size, slug)
            # Opaque bodies. Nothing may depend on the hidden mob showing through.
            self.assertLessEqual({a for _, a in sheet.getchannel('A').getcolors()}, {0, 255}, slug)
            for e in data['elements']:
                self.assertTrue(all(a <= b for a, b in zip(e['from'], e['to'])), slug)
                self.assertEqual(6, len(e['faces']), slug)
                for f in e['faces'].values():
                    self.assertTrue(all(0 <= v <= size for v in f['uv']), slug)

    def test_spider_heads_hide_the_vanilla_eyes(self):
        # Clients draw spider eyes on hidden spiders. Bodies.java shrinks the spider to 0.86 so they fall inside this head.
        for m in roster():
            if m.species != 'spider':
                continue
            data = self.models[m.slug]
            head, = [g for g in walk(data['outliner']) if g['uuid'] == next(b['uuid'] for b in data['groups'] if b['name'] == 'hi_head')]
            solid = [e for e in data['elements'] if e['uuid'] in head['children'] and not any(e['rotation'])
                     and min(b - a for a, b in zip(e['from'], e['to'])) > 2]
            for x in (-4, 4):
                for y in (8, 13):  # The eyes fill the upper five rows of the 8 by 8 face.
                    eye = (x * .86, y * .86, -11 * .86)
                    self.assertTrue(any(all(a < v < b for a, v, b in zip(e['from'], eye, e['to'])) for e in solid), m.slug)


def walk(nodes):
    for node in nodes:
        if isinstance(node, dict):
            yield node
            yield from walk(node['children'])


if __name__ == '__main__':
    unittest.main()
