"""Build the runtime index, BetterMob definitions and the bestiary. Standard library only.

Models are drawn separately by art/build.py, which needs numpy and Pillow.
"""
import argparse
import re
from pathlib import Path
from typing import NamedTuple

ROOT = Path(__file__).resolve().parents[1]
TRAITS = {
    'scout': 'Tracks from 36 blocks',
    'swift': '15% faster, lighter build',
    'sturdy': 'Resists knockback',
    'bulky': '35% more health, 12% slower',
    'gentle': 'Grazes peacefully',
    'slow': 'Slowness for 3s',
    'root': 'Slowness III for 1s',
    'mark': 'Glowing for 6s',
    'hush': 'Darkness for 3s',
    'frost': 'Freezing and a 2s chill',
    'drain': 'Weakness for 4s',
    'spore': 'Poison for 3s',
    'gust': 'Pushes away',
    'dust': 'Blindness for 2s',
    'ember': 'Burns for 2s',
    'calm': 'Harmless',
    'bristle': 'Paws and charges if crowded or if you hit it or a piglet',
    'butt': 'Butts once if you hit it',
    'dash': 'Sprints away from approaching players',
    'plain': 'Same as the ordinary mob',
    'steed': 'Can be tamed, saddled and ridden',
    'fortune': 'Harmless. Luck for sailors within 24 blocks',
}
# Health, movement and melee damage before country and equipment scaling.
STATS = dict(zombie=(20, .23, 3), husk=(20, .23, 3), drowned=(20, .23, 3),
             skeleton=(20, .25, 2), bogged=(16, .25, 2), stray=(20, .25, 2),
             enderman=(40, .30, 7), spider=(16, .30, 2), silverfish=(16, .30, 2), creeper=(20, .25, 2), mooshroom=(10, .20, 0))
STATS.update(pig=(10, .25, 0), cow=(10, .2, 0), sheep=(8, .23, 0), goat=(10, .2, 2),
             chicken=(4, .25, 0), rabbit=(3, .3, 0), wolf=(8, .3, 4))
SEA = dict(harbor_gull=(6, 0), squall_petrel=(14, 3), moon_jelly=(8, 2), stormcap_jelly=(14, 3),
           sunscale_flyingfish=(4, 0), sailwing_manta=(30, 0), isleback_turtle=(80, 0),
           wreckmaw_shark=(34, 6), frostfin_shark=(38, 6), gulper_angler=(44, 8),
           plunder_macaw=(10, 3), lantern_whale=(160, 0), floeback_whale=(160, 0), tidecoil_serpent=(120, 8),
           auger_shipworm=(40, 5), anvilhead_shark=(48, 6), keelclaw_crab=(56, 6), powder_urchin=(12, 4),
           sargasso_tangler=(46, 4), mortar_whelk=(44, 5), rakesaw_sawfish=(38, 6), maelstrom_nautilus=(50, 5),
           needle_barracuda=(12, 3), banded_sea_snake=(12, 3), drowner_octopus=(36, 4), volt_eel=(28, 7),
           spitting_archerfish=(10, 3), reef_siren=(32, 5), thornmane_lionfish=(16, 4), skipjack_piranha=(8, 2),
           abyssal_kraken=(140, 8), reaver_orca=(50, 7), lancehorn_narwhal=(44, 7), ridgeneck_plesiosaur=(64, 7),
           bastion_snapper=(90, 7), hollow_figurehead=(70, 7), stormsail_ray=(32, 6), cinderback_coelacanth=(56, 6))
# Whom a hostile sea creature goes for and how, for the bestiary. SeaLife.java decides, and SeaLifeTest compares the two.
HUNTS = dict(
    auger_shipworm=('Ships', 'Drills into the bottom until it is hurt'),
    anvilhead_shark=('Ships', 'Backs off, then rams with its anvil'),
    keelclaw_crab=('Ships', 'Holds the keel, so the ship barely moves'),
    powder_urchin=('Ships', 'A drifting mine that bursts beside a hull. Shoot it first'),
    sargasso_tangler=('Ships', 'Fouls the rudder without damage'),
    mortar_whelk=('Ships', 'Lobs a pearl at marked water. Turn away'),
    rakesaw_sawfish=('Ships', 'Saws along the rail from stern to bow'),
    maelstrom_nautilus=('Ships', 'Turns a whirlpool. Sail out of it to avoid the blow'),
    needle_barracuda=('People', 'Hunts swimmers in fast schools'),
    banded_sea_snake=('People', 'Chases swimmers with a poisoned bite'),
    drowner_octopus=('People', 'Drags swimmers down. A good hit frees them'),
    volt_eel=('People', 'Charges up and shocks the water around it'),
    spitting_archerfish=('People', 'Shoves people off the rail with jets of water'),
    reef_siren=('People', 'Sings people to the edge. Sneak to resist'),
    thornmane_lionfish=('People', 'Fans out poisoned quills'),
    skipjack_piranha=('People', 'Leaps over the rail to bite'),
    abyssal_kraken=('Ships and people', 'Grips the hull, slams its arms down on a marked spot and drags whoever it catches under'),
    reaver_orca=('Ships and people', 'Hunts swimmers and strikes hulls in a pod'),
    lancehorn_narwhal=('Ships and people', 'Charges hulls and swimmers along a marked line'),
    ridgeneck_plesiosaur=('Ships and people', 'Bites the hull and reaches over the rail'),
    bastion_snapper=('Ships and people', 'Slow and tough. Its bite holds a ship'),
    hollow_figurehead=('Ships and people', 'Rams, and screams the light away'),
    stormsail_ray=('Ships and people', 'Calls lightning on a marked spot'),
    cinderback_coelacanth=('Ships and people', 'Lobs embers at hulls and at people on deck'),
    wreckmaw_shark=('Ships and people', 'Hunts swimmers and bites hulls'),
    frostfin_shark=('Ships and people', 'Hunts swimmers and bites hulls'),
    gulper_angler=('Ships and people', 'Hunts swimmers and hangs on to a keel'),
    tidecoil_serpent=('Ships and people', 'Coils along the rail, spits and strikes'),
    squall_petrel=('People', 'Dives at people on deck'),
    plunder_macaw=('People', 'Dives at people on deck'),
)
# Health, speed and damage of the mounts. companion/Steed.java holds how they handle under a rider.
STEEDS = dict(verdant_elephant=(60, .15, 8), woolly_mammoth=(70, .145, 9), bristleback_warboar=(36, .22, 6),
              sandrunner=(22, .31, 4), cragleap_ram=(28, .22, 5), great_salamander=(30, .2, 5))


class Move(NamedTuple):
    """A special move: what players read about it, its short label, and the second at which it lands."""
    text: str
    label: str
    lands: float


# Moves.java plays these on the same ticks and tools/test_content.py compares the two.
MOVES = dict(
    slam=Move('Brings its tool down on everyone in front of it', 'Slam', .7),
    lunge=Move('Thrusts forward and reaches four blocks', 'Thrust', .6),
    charge=Move('Charges in a straight line. A wall stuns it', 'Charge', .9),
    roll=Move('Rolls and bounces off walls, hard to hurt until it stops', 'Roll', .7),
    pounce=Move('Crouches and leaps', 'Pounce', .6),
    dive=Move('Climbs, then dives', 'Dive', .6),
    spin=Move('Spins with its arms out', 'Spin', .6),
    spikes=Move('Raises a line of spikes from the ground', 'Spikes', .8),
    quake=Move('Shakes the ground around it. Jump to avoid the wave', 'Quake', .9),
    hurl=Move('Throws a heavy block', 'Throw', .9),
    bomb=Move('Throws a bomb with a short fuse', 'Bomb', .7),
    spit=Move('Spits or throws from a distance', 'Spit', .5),
    web=Move('Shoots a web that holds its target in place', 'Web', .5),
    volley=Move('Looses a fan of shots', 'Volley', .9),
    breath=Move('Breathes out a cloud in front of it', 'Breath', .6),
    hook=Move('Pulls its target closer', 'Pull', .7),
    roar=Move('Roars, which pushes and darkens', 'Roar', .8),
    guard=Move('Blocks every hit from the front for a while', 'Guard', .4),
    burrow=Move('Digs in and comes up under its target', 'Burrow', .6),
    blink=Move('Appears behind its target', 'Blink', .5),
    hide=Move('Waits without moving until someone comes close', 'Hide', .4),
    rally=Move('Makes nearby monsters faster and stronger', 'Rally', 1.),
    mend=Move('Heals nearby monsters', 'Mend', 1.),
)


class Kin(NamedTuple):
    """A body of its own. Health, speed and damage belong to the body, not to the hidden mob."""
    body: str
    stats: tuple
    spawn: str


KIN = dict(
    elemental=Kin('Elemental', (24, .27, 4), 'swirl'),
    salamander=Kin('Salamander', (16, .30, 2), 'slither'),
    newt=Kin('Newtfolk', (20, .25, 3), 'sprout'),
    tortoise=Kin('Tortoise', (34, .19, 4), 'burst'),
    golem=Kin('Golem', (50, .20, 6), 'gather'),
    sporeling=Kin('Sporeling', (12, .27, 2), 'sprout'),
    mimic=Kin('Mimic', (30, .27, 5), 'sprout'),
    snapper=Kin('Snapping plant', (26, 0, 5), 'sprout'),
    antlion=Kin('Antlion', (22, .27, 4), 'burst'),
    borer=Kin('Borer', (34, .25, 5), 'burst'),
    wasp=Kin('Wasp', (12, .30, 3), 'swoop'),
    imp=Kin('Imp', (16, .28, 3), 'shade'),
    harpy=Kin('Harpy', (20, .30, 3), 'swoop'),
)
# What each body wears under its decorations, for the bestiary.
BODY = dict(sea='Sea creature', mount='Mount', **{role: kin.body for role, kin in KIN.items()})


def body(mob):
    return BODY.get(mob.role) or {'bilge_rat': 'Rat', 'stone_pillbug': 'Pillbug'}.get(mob.slug, 'Crab' if mob.species == 'silverfish' else mob.species.title())


# How tall people grow in each land, as a share of the drawn height. The pool order follows the reasons.
PEOPLE = dict(
    # Cold: a large body keeps its heat.
    glacier=(1.01, 1.1), snowpine=(1.01, 1.1), cold_snap=(1.01, 1.09), aurora=(1., 1.09),
    # Open hot country: tall and lean sheds heat and sees far.
    dunesea=(1.02, 1.1), sandstorm=(1., 1.1), heat_wave=(1.01, 1.1), aurum=(.99, 1.07),
    # Under giant trees, and where food is plenty.
    westwood=(.99, 1.07), silverbirch=(.98, 1.05), heartland=(.96, 1.05), mooshroom=(.95, 1.08), palehollow=(1., 1.08),
    # Thin air, steep ground and wind: short and deep-chested.
    stormcrown=(.92, 1.),
    # Wet heat, thick growth and poor soil.
    verdhollow=(.86, .95), blackmere=(.9, .99),
    # Islanders, divers and sailors. The cold fjord feeds larger ones.
    wreckers=(.87, .96), shiverfjord=(.93, 1.02), tsunami=(.88, .97), black_sails=(.93, 1.04),
    # Low tunnels.
    caves=(.87, .97), dripstone_caves=(.87, .96), lush_caves=(.86, .95), ice_caves=(.92, 1.), sulfur_caves=(.86, .95), the_deep=(.9, .99), geodehaven=(.89, .98),
    # Events call up all sorts.
    solar_eclipse=(.98, 1.08), blood_moon=(.94, 1.09), volcanic_eruption=(.95, 1.04), meteor_shower=(.94, 1.04), earthquake=(.95, 1.06),
    everyday=(.94, 1.06), encounters=(1., 1.),
    spring=(.95, 1.05), summer=(.96, 1.06), autumn=(.95, 1.06), winter=(1., 1.09),
)
# Cold-blooded crawlers go the other way: warm damp air grows giants, and frost keeps them small.
CRAWLERS = dict(
    verdhollow=(1.02, 1.18), blackmere=(.98, 1.12), lush_caves=(.98, 1.1), westwood=(.98, 1.1), wreckers=(.94, 1.1), dunesea=(.94, 1.06), sandstorm=(.94, 1.08), aurum=(.96, 1.1),
    glacier=(.82, .92), snowpine=(.82, .93), stormcrown=(.84, .95), ice_caves=(.84, .94), caves=(.86, 1.02), the_deep=(.96, 1.12), dripstone_caves=(.88, 1.), sulfur_caves=(.86, .98),
    earthquake=(.98, 1.12), everyday=(.82, 1.06), black_sails=(.92, 1.06),
    spring=(.9, 1.04), summer=(.94, 1.08), autumn=(.92, 1.06), winter=(.84, .96),
)
ONES = dict(captain_blacktide=(1.16, 1.16), broadside_hermit=(1., 1.), boulder_golem=(1., 1.1), crystal_golem=(.97, 1.06), magma_golem=(1., 1.1), cave_golem=(.94, 1.04))


def stature(pool, species, role, slug):
    if role in ('fauna', 'mount'):
        return 1., 1.
    if slug in ONES:
        return ONES[slug]
    if role == 'sea':
        return (.52, 1.48) if 'whale' in slug else (.62, 1.38) if species == 'parrot' else (.56, 1.44)
    if role == 'elemental':
        return .9, 1.1
    if species in ('spider', 'silverfish'):
        return CRAWLERS.get(pool, (.9, 1.06))
    low, high = PEOPLE[pool]
    # The hidden enderman has to grow with its model, and it must still fit under three blocks.
    return (min(low, .98), min(high, 1.06)) if species == 'enderman' else (low, high)


COLD = {'glacier', 'snowpine', 'shiverfjord', 'cold_snap', 'aurora', 'ice_caves', 'winter'}
LEAN = {'dunesea', 'sandstorm', 'heat_wave', 'solar_eclipse'}
BUILDS = dict(zombie=('stout', 'broad', 'gaunt'), skeleton=('heavy', 'thin'))


def physique(pool, species, role, trait):
    """Stout, broad and gaunt zombies, heavy and thin skeletons. The rest keep the ordinary body."""
    if role != '-' or pool == 'encounters':
        return ''
    if species in ('zombie', 'husk', 'drowned'):
        return dict(bulky='stout', sturdy='broad', swift='gaunt', drain='gaunt').get(trait) or ('broad' if pool in ('stormcrown', 'snowpine') else 'stout' if pool in COLD else 'gaunt' if pool in LEAN else '')
    if species in ('skeleton', 'stray', 'bogged'):
        return dict(bulky='heavy', sturdy='heavy', swift='thin', gust='thin', drain='thin').get(trait) or ('heavy' if pool in COLD | {'stormcrown', 'caves'} else 'thin' if pool in LEAN | {'verdhollow'} else '')
    return ''


class Mob(NamedTuple):
    pool: str
    regions: list
    palette: tuple
    species: str
    style: str
    trait: str
    name: str
    slug: str
    role: str
    replaces: list
    weight: int
    light: int
    spawn: str
    moves: list
    # Smallest and largest share of the drawn size, one number per mob that spawns. See `stature`.
    size: tuple
    build: str
    # Light of a burning fuse, or 0 when the fuse changes nothing.
    flare: int
    morphs: tuple

    @property
    def key(self):
        return self.name if self.pool == 'encounters' else 'sea_' + self.slug


def arrival(pool, species, role, slug):
    """How a mob appears unless its line says otherwise. art/arrivals.py draws it and Arrivals.java adds dust and sound."""
    if role in ('fauna', 'mount'):
        return 'notice'
    if role == 'sea':
        return 'swoop' if species == 'parrot' else 'bloom' if slug.endswith('jelly') else 'surface'
    if role in KIN:
        return KIN[role].spawn
    if pool == 'black_sails':
        return 'burst' if slug == 'broadside_hermit' else 'vault'
    if species == 'enderman':
        return 'warp'
    themed = dict(solar_eclipse='shade', encounters='shade', aurora='drift', meteor_shower='crash').get(pool)
    if themed:
        return themed
    if species == 'spider' and pool in ('dunesea', 'aurum', 'sandstorm', 'earthquake') or species == 'silverfish':
        return 'burst'
    if pool == 'sandstorm' and species != 'creeper':
        return 'whirl'
    return dict(zombie='dig', husk='dig', drowned='tide', spider='thread', creeper='sprout', mooshroom='sprout').get(species, 'gather')


def roster():
    palettes = {}
    for line in (ROOT / 'roster.txt').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        if line.startswith('['):
            fauna = line.startswith('[fauna ')
            if fauna:
                land = line[7:-1]
                pool, regions = land + '_fauna', ['@' + land]
                main, trim, light = palettes[land]
            else:
                pool, main, trim, light, *regions = line[1:-1].split()
                palettes[pool] = main, trim, light
            continue
        line, _, extra = line.partition(' | ')
        species, style, trait, name = line.split(' ', 3)
        extra = dict(pair.split('=') for pair in extra.split())
        slug = name.lower().replace(' ', '_')
        assert re.fullmatch('[a-z_]+', slug) and trait in TRAITS, line
        role = 'fauna' if fauna else extra.get('role', '-')
        low, high = map(float, extra['size'].split('-')) if 'size' in extra else stature(pool, species, role, slug)
        build = extra.get('build') or physique(pool, species, role, trait)
        morphs = tuple(filter(None, extra.get('morphs', '').split(',')))
        assert len(set(morphs)) == len(morphs) and all(re.fullmatch('[a-z_]+', x) for x in morphs)
        yield Mob(pool, regions, (main, trim, light), species, style, trait, name, slug, role,
                  extra.get('from', species).split(','), int(extra.get('weight', 4)), int(extra.get('light', 0)),
                  extra.get('spawn') or arrival(pool, species, role, slug), [x for x in extra.get('move', '').split(',') if x],
                  (low, high), '' if build == 'plain' else build, int(extra.get('flare', 0)), morphs)


def definition(mob):
    if mob.role == 'sea':
        (hp, damage), speed = SEA[mob.slug], None
    elif mob.role == 'mount':
        hp, speed, damage = STEEDS[mob.slug]
    else:
        hp, speed, damage = KIN[mob.role].stats if mob.role in KIN else STATS[mob.species]
    if mob.trait == 'swift':
        hp, speed = hp - 2, speed * 1.15
    elif mob.trait == 'bulky':
        hp, speed = round(hp * 1.35), speed * .88
    if mob.slug == 'captain_blacktide':
        hp, speed, damage = 90, .23, 6
    fields = [f'{mob.key}:', f'  Type: {mob.species.upper()}', f"  Display: '&f{mob.name}'",
              # Empty on purpose. A missing field makes BetterMob attach its own model.
              "  Model: ''", f'  Health: {hp}', f'  Damage: {damage}', '  Options:']
    if speed:
        fields.append(f'    MovementSpeed: {speed:.4f}')
    # Undead burn as in vanilla, strays and bogged too. Roster.Variant.burns() follows the same rule.
    immune = mob.species == 'husk' or mob.pool in ('sandstorm', 'black_sails') or mob.role != '-'
    fields.append(f'    PreventSunburn: {str(immune).lower()}')
    if mob.trait == 'scout':
        fields.append('    FollowRange: 36')
    if mob.trait == 'sturdy' or mob.slug in ('captain_blacktide', 'tidecoil_serpent', 'lantern_whale', 'floeback_whale', 'isleback_turtle', 'abyssal_kraken', 'hollow_figurehead', 'maelstrom_nautilus', 'sargasso_tangler', 'ridgeneck_plesiosaur', 'keelclaw_crab'):
        fields.append('    KnockbackResistance: 0.6')
    if mob.species in ('stray', 'skeleton', 'bogged'):
        fields.extend(['  Equipment:', '    - BOW:HAND'])
    return '\n'.join(fields) + '\n'


def build(out):
    out.mkdir(parents=True, exist_ok=True)
    mobs = list(roster())
    assert len({m.key for m in mobs}) == len(mobs)
    guide = ['# Sundered Sea bestiary', '',
             f'{len(mobs)} mobs and {sum(1 + len(m.morphs) for m in mobs)} models. Colour morphs share the same mob ID. The last colour listed is rare. '
             'Use `/mobs test <ID>` to inspect one in game and `/mobs test act` to play its clips.', '',
             'Land pools use map regions and fall back to local biomes. Event pools take priority. '
             'Effects trigger on a successful hit against a player, including arrows. Creepers affect players '
             'within four blocks when they burst. Their bursts break terrain like any creeper, except on claimed land.', '',
             'Elementals replace some of the listed native spawns. Sea creatures approach players on ocean water.', '']
    last = None
    for m in mobs:
        if m.pool != last:
            last = m.pool
            first = m.regions[0]
            place = {'*': 'Event', '-': dict(black_sails='Pirate ships', companions='Wild families, each in its own land').get(m.pool, 'Swarm and difficulty extras'), '+any': 'In place of ordinary mobs anywhere',
                     '^any': 'Any cave', '^deep': 'Below Y 0'}.get(first)
            if m.role == 'fauna':
                place = 'Natural animals and their young in ' + first[1:].title()
            if first[0] == '^' and not place:
                place = first[1:].replace('_', ' ').capitalize()
            if first.startswith('~'):
                place = {'open': 'Any ocean', 'warm': 'Temperate and warm oceans', 'cold': 'Cold and frozen oceans',
                         'deep': 'Deep oceans', 'storm': 'Any ocean in rain or thunder'}[first[1:]]
            guide.extend(['', '## ' + m.pool.replace('_', ' ').title(), '', place or ', '.join(m.regions), '',
                          '| Mob | Body | Trait | Special moves | Light | BetterMob ID |', '|---|---|---|---|---|---|'])
        kind = body(m)
        if m.role in KIN:
            kind += ' (' + ', '.join(m.replaces) + ' spawns)'
        colours = " (normal, " + ", ".join(m.morphs) + ")" if m.morphs else ""
        whom, how = HUNTS.get(m.slug, ('', ''))
        trait = 'Leaves people alone' if whom == 'Ships' else TRAITS[m.trait]
        moves = f'Attacks {whom.lower()}. {how}' if whom else '. '.join(MOVES[x].text for x in m.moves)
        guide.append(f'| {m.name}{colours} | {kind} | {trait} | {moves} | {m.light or ""} | `{m.key}` |')
    rows = ['\t'.join([m.key, m.pool, ','.join(m.regions), m.species.upper(), m.trait, m.slug, m.role,
                       ','.join(m.replaces).upper(), str(m.weight), str(m.light), m.spawn, ','.join(m.moves) or '-', f'{m.size[0]:g},{m.size[1]:g}', str(m.flare), ','.join(m.morphs) or '-']) for m in mobs]
    (out / 'roster.tsv').write_text('\n'.join(rows) + '\n')
    (out / 'sea.yml').write_text(''.join(map(definition, mobs)))
    (out / 'BESTIARY.md').write_text('\n'.join(guide) + '\n')
    print(f'{len(mobs)} mobs indexed')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, default=ROOT / 'build' / 'sea')
    build(parser.parse_args().output)
