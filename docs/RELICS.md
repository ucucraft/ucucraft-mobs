# Relics, salvaged gear and hardship

[Drops design](DROPS.md) · [Roster](../roster.txt) · [Country paths](../../ucucraft-countries/docs/PATHS.md) · [Ore provinces](../../ucucraft-map/mod/src/main/java/sea/OreProvinces.java) · [Living resources](../../ucucraft-map/LIVING_RESOURCES_HANDOFF.md)

Status: design. Decisions dated 2026-12-20. Nothing here is built yet.

[DROPS.md](DROPS.md) gives every kill a species drop, a place drop and cosmetics, all of them materials or looks. This design adds the rewards that make a fight worth seeking out. It also makes up for regions that the map left short of ore, crops and trees.

- **Artifacts.** Mobs that carry a weapon or tool in their model can drop it as a real item. It has the mob's model and a name, and it is made of the material the killer's country can craft.
- **Salvaged gear.** Damaged, unenchanted armour.
- **Country relics.** Rare trophies that a country sets in its shrine for a perk shared by the whole country.
- **Old relics.** Rare vanilla relic items that the Relics era asks for.
- **Hardship.** Poor and barren regions get all of the above more often, and only there do relics drop at all.

## Decisions

| Topic | Decision |
|---|---|
| Who is compensated | Every poor region, by a resource score, not only the north. The north lands mostly in the two lowest bands. |
| Reward kinds | A mix: personal artifacts, country relics and old vanilla relics. Plain gear drops stay as the common small reward. |
| Artifact stats | Exactly a vanilla item of the killer's craftable tier, never better than diamond. The model is the mob's own weapon. Artifacts drop everywhere. |
| Gear ceiling | The killer's craftable tier. Champions and Elites in poor and barren regions can drop one tier higher. Only Elites drop diamond. Always unenchanted and damaged. |
| Anti-farming | Area fatigue plus a daily cap per player. The base layers of DROPS.md are not affected. |
| Enchantments | None on anything here, as in DROPS.md. Rune templates stay the only way to enchant. |

## Hardship bands

The band comes from the region where the mob dies, read from Natural Resources' `ClimateMap`. It is not the habitat stored at spawn, because one habitat can cover very different regions. The Geodehaven habitat, for example, spans both Starfall and Deepeye. A cave mob uses the region above it. Open sea has no region and counts as normal.

The score combines three things:

- **Ore wealth:** each ore's richness from `OreProvinces.TABLE`, weighted by value. Diamond counts 6, iron and gold 3, emerald 2, copper, redstone and lapis 1.5, coal 1 and amethyst 0.5.
- **Living wealth:** the number of native crops and trees from the living resources handoff.
- **Cold:** +0.25 for polar and +0.15 for subarctic, where farming and weather are hardest.

The score is `0.65 × (12 − ore wealth) / 10 + 0.35 × (1 − plants / 3) + cold`, clamped to 0–1. The bands are written out in `drops.yml` as plain lists, so they can be retuned by hand without the formula.

| Band | Score | Regions |
|---|---|---|
| Barren | 0.75 and above | Floes, Glacier, Mooshroom, Coralmere, Wreckers |
| Poor | 0.50–0.75 | Deepeye (set by hand, see below), Skerry, Breezespire, Dunesea, Marblehold, Blackmere, Shiverfjord, Mirewood, Palehollow, Pyre, Snowpine, Westwood |
| Normal | below 0.50 | Lanternport, Emberleaf, Sunscar, Silverbirch, Rustreach, Heartland, Verdigris, Verdhollow, Stormcrown, Starfall, Beryl, Aurum, Geodehaven, Whisperdeep, Kharadun |

Deepeye scores 0.88 but holds the kimberlite diamond pipes, so it is moved down to Poor. Rich regions lose nothing, and the normal band keeps exactly the rates below.

| Effect | Normal | Poor | Barren |
|---|---:|---:|---:|
| Place-layer chances in DROPS.md | ×1 | ×1.25 | ×1.5 |
| Artifact and gear chances | ×1 | ×1.5 | ×2 |
| Gear and artifacts can step one tier up | No | Champion and Elite | Champion and Elite |
| Country relics and old relics | Never | ×1 | ×1.5 |

The place layer gets the smallest boost on purpose, because the answer to poverty here is relics rather than piles of raw materials. The hardship factor multiplies with the existing difficulty factor (1 + score/100). No chance goes above 100%.

## Craftable tier

Artifacts and gear follow the era of the killer's country. A player without a country counts as Stone.

| Country era | Weapon and tool material | Armour |
|---|---|---|
| Stone, Settlement | Stone | Leather |
| Copper, Foundry | Copper | Copper |
| Iron, Mechanisms, Golden, Letters, Gunpowder | Iron | Iron (chainmail one time in three) |
| Diamond, Relics, Netherite | Diamond | Diamond |

Netherite never drops. Gold is skipped because it is weaker than iron. Rose gold stays a crafted Golden-era reward.

A **step up** moves one row down this table: stone to copper, copper to iron, and iron to diamond, but iron to diamond only from an Elite. Looted gear works for anyone (see [PROGRESSION.md](../../ucucraft-map/PROGRESSION.md)), so a step up gives a poor country a short head start. A stepped-up piece is always damaged, so it is a taste of the next era, not a replacement for reaching it. Wearing it also raises the gear score that makes mobs stronger, so the world pushes back.

## Artifacts

### What one is

An artifact is a plain vanilla item of the craftable tier: a stone, copper, iron or diamond sword, axe, pickaxe, shovel, hoe or spear. It looks like the weapon the mob carried, through the `item_model` component, and it carries:

- a name, such as *Floe Admiral's Cutlass*;
- one lore line saying where it came from, such as *Taken from a Floe Admiral in Glacier*.

It has the same damage, speed and durability as the vanilla item underneath, and no perk. Its worth is the look, the story and a free weapon of your era. It drops at 60–100% durability.

The game's difficulty metric already ranks weapons by material, so a diamond artifact counts as a diamond sword. Bows, crossbows and shields have no material, so Items stores the tier on the item instead:

| Tier | Bow arrow damage | Bow durability | Shield durability |
|---|---:|---:|---:|
| Stone | ×1.0 | 384 (vanilla) | 336 (vanilla) |
| Copper | ×1.0 | 450 | 400 |
| Iron | ×1.05 | 550 | 480 |
| Diamond | ×1.1 | 700 | 600 |

Items applies the damage factor in `EntityShootBowEvent` and sets durability with the `max_damage` component.

### Which mobs drop one

94 of the 394 models carry a weapon or tool. Lamps, torches, nets and tiny hook hands are left out because they are not weapons. That leaves 25 mobs with a distinctive weapon and about 58 archers.

| Base | Mobs (piece in the model) |
|---|---|
| Sword | Floe Admiral (ice cutlass), Moray Corsair (gilt cutlass), Chainhook Boatswain (chain hook) |
| Axe | Pine Marauder, Fjord Reaver (axes); Basalt Mason, Rail Layer, Geode Smasher (mauls); Smith Zombie (hammer); Threshing Brute (flail); Sporecap Thug (club) |
| Pickaxe | Ochre Prospector, Calcite Delver, Lost Miner, Frozen Miner, Sulfur Digger |
| Shovel | Peat Cutter (slane) |
| Hoe | Salt Harvester (rake) |
| Spear | Rime Lantern (crook), Lost Caravaner (staff), Moonblind Nomad (cane), Newt Mystic (root staff), Sooty Gunner (linstock), Wreckmaw Shark (harpoon) |
| Shield | Sunspot Observer |
| Bow | Every archer whose skeleton body has its own `bowmat`, about 58, such as the Whitehart Ranger, Frostglass Archer, Rime Jarl and Mesa Standardbearer |

The archers' bows share one shape in different materials. Export one per archer, review them on a contact sheet, and merge look-alikes so each habitat has two or three distinct bows.

### Odds

These apply only to the mobs in the table above, by their DROPS.md tier, before the difficulty and hardship factors.

| Tier | Artifact |
|---|---:|
| Common | 1.5% |
| Skilled | 2.5% |
| Champion | 8% |
| Elite | 25% |

### Art

A new `art/artifacts.py` sits next to the cosmetics export described in DROPS.md. It reads each listed mob's model and keeps the cubes under `arm_r` (or `arm_l` for the Moonblind Nomad's cane) whose names match the table: blade, hilt, guard, axe, maul, hammer, flail, club, pickaxe, shaft, rake, staff, crook, cane, linstock, fork, harpoon, hook, shield and the skeleton bow. It moves them into an item model with the handle at the hand point and writes them into the Items pack. Items gets one definition per artifact (`artifact_<slug>`) with a `base` of `sword`, `axe`, `bow` and so on. Items builds the actual stack for a given tier when Mobs asks for `artifact_<slug>` at `tier=iron`.

## Salvaged gear

One armour piece (helmet, chestplate, leggings or boots, chosen evenly) of the craftable tier, or a step up where allowed. It is unenchanted and has 15–45% durability left. The lore says *Salvaged*. Any tiered mob can drop gear, armed or not, so armour comes from gear and weapons come from artifacts.

| Tier | Gear |
|---|---:|
| Common | 0.5% |
| Skilled | 1% |
| Champion | 4% |
| Elite | 15% |

## Country relics

### How they work

A relic is an item with its own model. It does nothing in an inventory. The leader or an officer places it in the country's shrine from `/country` → Relics, and the whole country gets its perk. Taking it out returns the item. A shrine slot that was just emptied can't take a new relic for 24 hours, so relics can't be swapped back and forth for every situation.

| Country era | Shrine slots |
|---|---:|
| Stone to Foundry | 1 |
| Iron to Letters | 2 |
| Gunpowder and later | 3 |

A shrine holds one relic of each kind at most. A relic works at full strength when the country's capital chunk lies in a poor or barren region, and at half strength anywhere else. Relics are tradeable, so a poor country can sell what it finds. The half strength keeps rich countries from buying up all the help that was meant for poor ones.

The perks reuse Countries' path effect types and scopes, so most of them need no new code. Two need a small hook in another plugin.

| Relic | Drops in | Full perk | Effect |
|---|---|---|---|
| Hearth Ember | Floes, Glacier, Mooshroom | In own claims, members feel the weather 6 °C closer to mild | New `temper` hook in Weather |
| Sun Urn | Dunesea, Pyre | Same as the Hearth Ember (it covers heat as well as cold) | New `temper` hook in Weather |
| Seed Reliquary | Snowpine, Shiverfjord, Breezespire | In own claims, kindred plants grow at 50% instead of 25% | New `growth` hook in Natural Resources |
| Prospector's Idol | Deepeye, Marblehold, Skerry | ×1.25 drops from coal, iron, copper and gold ore broken in own claims | `drops`, scope `own-claims` |
| Drowned Bell | Coralmere, Wreckers | Luck and water breathing in own claims, which helps fishing | `potion`, scope `own-claims` (and `in-water`) |
| Bog Lantern | Blackmere, Mirewood | +6 claim chunks, +1 per member | `claim-limit` |
| Pale Censer | Palehollow | +6 hours of war notice before a raid | `raid-terms` |
| Grove Antler | Westwood | Era costs ×0.92 | `era-cost` |

At half strength each number moves halfway toward no effect: 3 °C, 37.5%, ×1.12, +3 chunks, +3 hours, ×0.96. Luck and water breathing stay on, but only inside claims. Relics and path effects of the same kind add up as path effects already do.

### Odds

| Tier | Country relic |
|---|---:|
| Champion | 1% |
| Elite | 10% |

These rates apply only in poor regions, ×1.5 in barren ones. The relic dropped is a random kind from those listed for that region. Common and Skilled mobs never drop relics. Event Champions and Elites count, so a blood moon over Glacier can drop a Hearth Ember.

## Old relics

The Relics era asks for *a sea or trial relic*. These rolls help poor regions find one without an ocean monument or a trial chamber.

| Regions | Drop (share of hits) |
|---|---|
| Coralmere, Wreckers, Skerry, Shiverfjord, Floes | Nautilus shell 60%, prismarine shards 4–8 30%, heart of the sea 10% (Elites only) |
| Glacier, Mooshroom, Deepeye, Marblehold | Echo shard 1–2 70%, trial key 30% |
| Snowpine, Breezespire | Breeze rod 60%, wind charges 2–4 40% |
| Dunesea, Pyre, Blackmere, Mirewood, Palehollow, Westwood | Trial key 50%, echo shard 40%, ominous trial key 10% (Elites only) |

| Tier | Old relic |
|---|---:|
| Champion | 0.5% |
| Elite | 5% |

These rates apply only in poor and barren regions. Totems of undying, enchanted golden apples, heavy cores and tridents are left out on purpose, because they are personal combat power.

## Keeping it from getting out of hand

**What counts.** The rules of DROPS.md still hold: a player kill of a natural or variant mob, with no spawners and no managed encounters. This design adds one more condition: players must have dealt at least half of the mob's damage. A fall-damage grinder that lets a player finish the mobs off therefore pays only the base layers. Mobs already sees every hit, so it adds up the player share per entity.

**Area fatigue.** Mobs counts each player's kills in 32 × 32 block columns over the last hour. The first 40 kills in a column pay in full. From 40 to 80, the hardship factor and every chance in this design shrink in a straight line to zero. A kill drops out of the count an hour after it happened. The base layers of DROPS.md are not affected.

**Daily caps.** Per player, per real day (UTC):

| Reward | Cap |
|---|---:|
| Salvaged gear | 3 |
| Artifacts | 2 |
| Old relics | 1 |

Country relics have no personal cap. They are limited by their rates and by shrine slots. A capped roll is skipped silently, with no message, so the cap does not tell players when to stop.

### Expected rates

The numbers below estimate one player fighting for an hour, with the area fatigue and caps not yet reached. They assume:

- 60 hostile kills an hour, 11 of them variants;
- the variants are 40% Common, 50% Skilled, 8% Champion and 2% Elite;
- a quarter of them are armed;
- a difficulty factor of ×1.5.

| Reward | Normal | Poor | Barren |
|---|---|---|---|
| Artifact | 1 every ~8 h | 1 every ~5.5 h | 1 every ~4 h |
| Salvaged gear | 1 every ~4.5 h | 1 every ~3 h | 1 every ~2.3 h |
| Country relic | Never | 1 every ~22 h | 1 every ~14 h |
| Old relic | Never | 1 every ~43 h | 1 every ~29 h |

Nothing here hands out personal power above what the country can craft, apart from one damaged step-up piece now and then from tough mobs in poor land. Country relics are slow and capped by slots, and their perks are the size of a single path node.

## Configuration

These settings go into the same `drops.yml` as DROPS.md.

```yaml
hardship:
  bands:
    barren: [floes, glacier, mooshroom, coralmere, wreckers]
    poor:   [deepeye, skerry, breezespire, dunesea, marblehold, blackmere, shiverfjord,
             mirewood, palehollow, pyre, snowpine, westwood]
  factors:
    normal: {place: 1.0,  loot: 1.0, step-up: false, relics: 0.0}
    poor:   {place: 1.25, loot: 1.5, step-up: true,  relics: 1.0}
    barren: {place: 1.5,  loot: 2.0, step-up: true,  relics: 1.5}
artifacts:
  odds: {common: 0.015, skilled: 0.025, champion: 0.08, elite: 0.25}
  durability: 0.6-1.0
  mobs: {floe_admiral: artifact_floe_admiral, pine_marauder: artifact_pine_marauder}   # and so on
gear:
  odds: {common: 0.005, skilled: 0.01, champion: 0.04, elite: 0.15}
  durability: 0.15-0.45
relics:
  odds: {champion: 0.01, elite: 0.10}
  regions: {floes: [hearth_ember], glacier: [hearth_ember], deepeye: [prospectors_idol]}  # and so on
old-relics:
  odds: {champion: 0.005, elite: 0.05}
  tables:
    coast: {regions: [coralmere, wreckers, skerry, shiverfjord, floes],
            drops: [{item: NAUTILUS_SHELL, weight: 60}, {item: PRISMARINE_SHARD, amount: 4-8, weight: 30},
                    {item: HEART_OF_THE_SEA, weight: 10, elite-only: true}]}
limits:
  player-damage-share: 0.5
  fatigue: {column: 32, window-minutes: 60, full: 40, zero: 80}
  daily: {gear: 3, artifacts: 2, old-relics: 1}
```

Countries keeps the relic perks in a new `relics.yml` in the same shape as a path node, with `effects:` lists and the same types and scopes. `/country admin reload` applies it live.

## Work by plugin

1. **Mobs**
   - the hardship lookup;
   - artifact, gear, relic and old-relic rolls;
   - the damage share check;
   - area fatigue and daily caps, kept in the player's persistent data;
   - reading the killer's country era, which the difficulty metric already does;
   - `art/artifacts.py`;
   - the field guide's drop section.
2. **Items**
   - `artifact_<slug>` definitions with a `base`, and a `create(id, tier)` call in `ItemsApi`;
   - bow damage and bow and shield durability by tier;
   - eight relic items and their models;
   - the *Salvaged* lore line.
3. **Countries**
   - `relics.yml`;
   - the Relics screen in the country menu, with shrine slots by era, a 24-hour refill wait and the capital-region check (a soft dependency on Natural Resources);
   - relic effects that go through the same buff code as paths;
   - a `temper` and `growth` query in the Countries API for the two hooks below.
4. **Weather**: shift the felt temperature toward mild by the country's `temper` inside its claims.
5. **Natural Resources**: use the country's `growth` kindred speed inside its claims.

Suggested order:

1. Mobs hardship and salvaged gear, with fatigue and caps. This needs no art.
2. Old relics, which are vanilla items.
3. Artifacts, which need the art export and Items.
4. Country relics, which need Countries and then the two hooks.

## Open questions

1. **Raids.** Should a successful raid carry off one relic from the defender's shrine? This would make relics worth defending, but it would hit poor countries hardest.
2. **Artifact perks.** Artifacts are pure looks for now. Should Elite artifacts later get one small perk, such as a pickaxe that reveals the ore province, or does that slide toward power creep?
3. **Bows.** Should there be one bow per archer (about 58 models, auto-exported) or two or three per habitat after merging look-alikes?
4. **Trade eras.** When the trade-era proposal adds consignments, poor regions may become rich in trade. Should the bands be scored again then?
5. **Hardship on the base layers.** The place layer gets ×1.25 and ×1.5. Is that enough for the north on top of the relics, or should Glacier and Floes also get a winter supply row (charcoal, dried kelp, cloudberries)?
