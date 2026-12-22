# Mob drops design

[Spawn guide](../REGIONAL_VARIANTS.md) · [Roster](../roster.txt) · [Mob settings](../src/main/resources/config.yml) · [Item definitions](../../ucucraft-items/src/main/resources/config.yml)

Status: decisions dated 2026-12-18. The Items materials, the Mobs drop tables and the cosmetics with the wardrobe are built (cosmetics 2026-12-22); the Countries and Skills hooks are not.

Today the drops say little about where a mob lived or what it was. A regional variant keeps its vanilla drops and rolls one habitat find: a supply 12% of the time, a trim template 3.5% and a profession scroll 0.8%. There are 14 rows for 113 surface variants. Cave and event mobs have no loot of their own. A creature with its own body drops one item for its whole kind, so all eight newts drop slime balls and all four golems drop raw iron. The season and weather `item-drops` table added upstream is the only part that depends on the species.

This design gives every kill three layers: what the mob is, how tough it is, and where it lived. It also adds the hats and coats the mobs wear as cosmetics.

Artifacts, salvaged gear, country relics and the extra rewards for resource-poor regions are designed separately in [RELICS.md](RELICS.md). They use this design's role tiers.

## Decisions

| Topic | Decision |
|---|---|
| Scope | Every category is reconsidered. Change only what needs it. |
| Structure | A species layer (1–2 drops per mob) plus a place layer (a shared table for each habitat). |
| Vanilla drops | Vanilla bodies keep their vanilla drops. Themed drops come on top. |
| Item source | Vanilla items for common drops. New Items IDs for themed and rare drops. |
| Uses of new items | Crafting, skill inputs and era payments. Not market trade. |
| Caves | The cave biome is the place. Deeper ground pays more. Geodehaven caves also roll the surface Geodehaven table. |
| Events | The event table replaces the habitat table. |
| Toughness | Four role tiers: Common, Skilled, Champion, Elite. The country difficulty multiplier stays. |
| Creatures with their own bodies | A base item for the kind plus a trophy for each species. |
| Sea creatures | Species drops only, with no table for the kind of water. |
| Swarms and pirates | Crews fit into the tiers. Hoards keep their ship tables and can hold new items. |
| Cosmetics | One hat and/or coat item per mob, from everyday outfits, regional headwear and the season pools. Growths such as horns, wings and crystals are excluded. They are pure cosmetics, worn in a new cosmetic slot drawn over armor. |
| Enchanting | No vanilla enchanted loot anywhere. Rune templates are the only path into enchanting, because enchanting is being reworked separately. |

## What a kill pays

The full payout needs a player kill of a natural or variant mob. Test mobs drop nothing. Spawner kills and mobs from managed encounters keep their vanilla drops only, as today.

1. **Vanilla body drops.** Unchanged for mobs on vanilla bodies. For creatures with their own body and for sea life, the hidden body's drops are still cleared.
2. **Species layer.** A *common* drop and an optional *trophy*, at the odds of the mob's tier. For a creature with its own body, the common drop is its kind base.
3. **Place layer.** One or more rolls on the table for where the mob lived: a habitat, a cave biome or an event. Sea life, pirates, swarm mobs and difficulty extras skip this layer.
4. **Cosmetics.** Each hat or coat the mob wears rolls on its own.
5. **Season and weather items.** The existing upstream `item-drops` rows move into the species and place tables. The chances stay the same.

Every chance is multiplied by the existing difficulty factor, 1 + score/100, which reaches ×2 at score 100. No chance goes above 100%.

## Role tiers

Each mob's tier comes from its roster line, so a new mob gets a tier without extra work.

| Tier | Rule | Mobs | Common drop | Trophy | Place rolls | Each cosmetic |
|---|---|---:|---|---|---:|---|
| Common | No special move and no role | 114 | 30%, 1 | 3% | 1 | 1.5% |
| Skilled | Has a `move=`, is a smaller creature with its own body (newt, salamander, tortoise, sporeling, snapper, antlion, wasp), a hunting sea creature, or a pirate gunner or marksman | 167 | 40%, 1–2 | 5% | 1 | 2% |
| Champion | A herald (`rally`), an elemental, a harpy, an imp, the Dune Borer, the Chainhook Boatswain, an encounter elite (InfernalArcher, VoidStalker), or a large sea creature that attacks both ships and people | 31 | 60%, 1–2 | 15% | 2 | 4% |
| Elite | Golems, mimics, the Tidecoil Serpent, the Abyssal Kraken, Captain Blacktide | 11 | 100%, 1–3 | 100% | 3 | 10% |

Everyday outfits have no tier. They drop only their cosmetics, at 1% per piece, because one natural mob in three wears one. Fauna and mounts are untiered and keep vanilla drops.

Hunter level 4 already rewards killing marked prey. That kill could add one trophy roll. See [Skill inputs](#skill-inputs).

## Place tables

### Surface habitats

A place roll walks a single ladder and stops at the first hit, as the current finds do. A Champion makes two separate rolls and an Elite three. The habitat is the one the variant was given at spawn, which is stored on the entity today. Where it later walks does not matter.

| Ladder step | Chance per roll |
|---|---|
| Profession scroll | 0.8% |
| Trim template | 3.5% |
| Regional material (new) | 8% |
| Supply, 1–3 | 12% |

The supply, trim and scroll columns are today's `variants.yml` values. The regional material is the new column.

| Habitat | Supply | Trim | Scroll | Regional material |
|---|---|---|---|---|
| Heartland | Lapis lazuli | Spire | Blacksmith | `beeswax` |
| Westwood | Gold nugget | Wild | Hunter | `oak_gall` |
| Silverbirch | Lapis lazuli | Sentry | Runesmith | `birch_tar` |
| Stormcrown | Amethyst shard | Eye | Warrior | `gale_feather` |
| Blackmere | Lapis lazuli | Wild | Thief | `peat_brick` |
| Glacier | Raw copper | Spire | Blacksmith | `rime_crystal` |
| Snowpine | Lapis lazuli | Bolt | Hunter | `pine_pitch` |
| Shiverfjord | Lapis lazuli | Coast | Hunter | `tusk_ivory` |
| Dunesea | Raw iron | Snout | Blacksmith | `fulgurite` |
| Aurum | Raw iron | Sentry | Warrior | `ochre` |
| Verdhollow | Amethyst shard | Wild | Hunter | `silk_cocoon` |
| Wreckers | Lapis lazuli | Salvager (Looting) | Thief | `brass_fitting` |
| Palehollow | Gold nugget | Ward | Runesmith | Resin clump (vanilla) |
| Geodehaven | Raw iron | Shaper | Runesmith | `geode_core` |
| Mooshroom | — | — | — | Mycelium (vanilla), 8% |

### Caves

The place is the cave biome where the mob dies. A mob that dies outside any named cave biome uses the generic cave table, or the deep table below Y −32 and in the deep dark. Depth multiplies every chance in the cave table.

| Depth | Multiplier |
|---|---|
| Y 0 and above | ×1.0 |
| Y −1 to −32 | ×1.25 |
| Below Y −32, or the deep dark | ×1.5, and the deep table replaces the generic one |

| Cave | Material (8%) | Supply (12%) | Template | Scroll (0.6%) |
|---|---|---|---|---|
| Any cave | `saltpeter` | Coal 1–3 | Rib, 2.5% | Blacksmith |
| Dripstone | `cave_pearl` | Raw copper 1–3 | — | — |
| Lush | `lumen_spores` | Glow berries 2–4 | — | — |
| Ice | `rime_crystal` | Raw iron 1–2 | — | — |
| Sulfur | `sulfur` | Redstone dust 2–4 | — | — |
| The deep | `sculk_ichor` | Raw gold 1–2 | Silence, 1.5% | Runesmith |

Under the Geodehaven regions, cave mobs make one extra roll on the surface Geodehaven table. This matches their spawn pool, which already includes the surface geode mobs.

### Events

During an event, the event table replaces the habitat table. Events are short, so the material odds are higher. The season pools are events too, and their rows are today's `item-drops` `pool:` entries.

| Event | Material (12%) | Supply (15%) | Template (3%) | Scroll (1%) |
|---|---|---|---|---|
| Sandstorm | `fulgurite`; waterskin, linen shirt | Gold nugget 1–3 | Dune | Hunter |
| Solar eclipse | `eclipse_shard` | Glowstone dust 2–4 | Host | Runesmith |
| Blood moon | `blood_garnet` | Redstone dust 2–4 | Vex | Warrior |
| Volcanic eruption | `pumice`, `obsidian_glass` | Raw gold 1–2 | — | Blacksmith |
| Tsunami | `sea_glass` | Prismarine shard 1–3 | — | — |
| Heat wave | `sun_salt`; straw hat, waterskin | — | — | — |
| Cold snap | `rime_crystal`; fur hood, hand warmer | Packed ice 1–2 | — | — |
| Aurora | `aurora_shard` | Lapis lazuli 1–3 | Raiser | Runesmith |
| Meteor shower | `meteoric_iron` | Raw iron 1–2 | — | — |
| Earthquake | `fault_crystal` | Raw copper 1–3 | — | — |
| Spring, summer, autumn, winter | The upstream season items | — | — | — |

When several items share the material cell, one of them is chosen at random. The rune patterns Rib, Silence, Dune, Host, Vex and Raiser are not yet used by any drop. Skills maps each pattern to an enchantment, so check that mapping against the enchanting rework before shipping these rows.

## Species layer

Every mob has a *common* drop. The default comes from its trait, and a theme that is obvious overrides it. Peat cutters drop peat and the Ochre Prospector drops ochre. Trophies are rarer and mostly new items. Heralds share `herald_sigil`, elementals drop the essence of their element, and creatures with their own bodies drop a trophy for their species.

Trait defaults, used where the table has no override:

| Trait | Common | Trait | Common |
|---|---|---|---|
| bulky | Leather | spore | Brown mushroom |
| swift | Feather | gust | Wind charge |
| scout | Arrow | frost | Snowball |
| drain | Slime ball | ember | Charcoal |
| root | Stick | dust | Sand |
| mark | Glowstone dust | hush | Sculk vein |
| slow | Cobweb | sturdy | Iron nugget |

The full table for every pool is in [Appendix A](#appendix-a-species-drops).

### Kind bases

| Kind | Base (common) | Species trophies |
|---|---|---|
| Salamander (7) | `salamander_skin` | The cave's material or an essence: Ember → `flame_essence`, Frost → `frost_essence`, Brine → `sulfur`, Moss → `lumen_spores`, Abyss → `sculk_ichor`, Blind Olm → `cave_pearl` |
| Newt (8) | `newt_hide` | Vanilla or cave items. The Newt Mystic gives `cave_pearl`, and the Gloomgill gives a rare echo shard |
| Tortoise (4) | Turtle scute | Habitat stone or crystal |
| Golem (4) | `golem_core` | Raw iron, amethyst, magma cream or raw gold, by species. The Crystal Golem gives `geode_core` |
| Sporeling (3) | `spore_sac` | Mushrooms or glow lichen |
| Mimic (4) | Gold ingot 1–4 | `brass_fitting`, `blood_garnet`, `rime_crystal` or more gold |
| Snapper (3) | `vine_fang` | Vine, `lumen_spores`, `blood_garnet` |
| Antlion (3) | `antlion_mandible` | Sandstone, `fulgurite`, `fault_crystal` |
| Borer (1) | `borer_plate` | Sandstone |
| Wasp (2) | `wasp_stinger` | Honey bottle, `silk_cocoon` |
| Imp (2) | Fire charge | `imp_horn`, `flame_essence` |
| Harpy (1) | `harpy_plume` | `gale_feather` |

Mimics could also roll a small table from Loot Chests, so the chest pays out like a chest. See the open questions.

### Sea life

Species only, kept in `SeaLife.java` as today. The changes are new trophies. Sharks give `shark_tooth`. Whales give `ambergris`. The Gulper Angler gives the Fishing `glow_lure`. The Tidecoil Serpent gives `serpent_scale` alongside its existing 20% heart of the sea. The Abyssal Kraken always gives a heart of the sea. The Powder Urchin gives nothing once it has burst. The Plunder Macaw gives the Fishing `message_bottle`, and the Squall Petrel gives `gale_feather`.

### Pirates, swarms and difficulty extras

- **Black Sails crews** use the tiers. Crew kills make no place roll. Captain Blacktide's guaranteed trophy is a Fishing `sea_chart`, which points to a sunken coffer.
- **Hoards** keep their tables. Add `brass_fitting` to the sloop, brig and galleon, `message_bottle` to the cutter, and `shark_tooth` to the drowned ship. Give the drowned ship a `serpent_scale` at 10%.
- **Swarm mobs** (SwarmWraith) are Skilled and keep the `swarm` reward table in place of a place roll.
- **Difficulty extras** (SkeletalMinion, InfernalArcher, VoidStalker) get their species drops and no place roll, because they arrive as companions of another mob.

## New items for Items

Items owns the IDs, names and models, and Mobs owns where each item drops. The list has 41 materials: `fulgurite` already existed and gained its glass recipe, and the other 40 are new. Existing IDs are reused where they fit: `eclipse_shard`, `aurora_shard`, `meteoric_iron`, `pumice` and `obsidian_glass` from the weather set, `glow_lure`, `message_bottle` and `sea_chart` from Fishing, and `straw_hat`.

| ID | Comes from | Crafting | Skill | Era |
|---|---|---|---|---|
| `beeswax` | Heartland, Apiary Lookout | 2 candles with string; waxes copper like honeycomb | | |
| `oak_gall` | Westwood, Hollow Oak | With a water bottle → 2 ink sacs, which make books cheaper | | Golden (books) |
| `birch_tar` | Silverbirch, Charcoal Burner | Fuel (6 items); 8 torches | | Fuel shipments |
| `gale_feather` | Stormcrown, harpy, petrel | 8 arrows | Counts as feather in the Hunter reroll | |
| `peat_brick` | Blackmere, Peat Cutter | Fuel (8 items, like coal) | | Fuel shipments |
| `rime_crystal` | Glacier, ice caves, cold snap | 4 packed ice; alternate recipe for `frost_cloth` | | |
| `pine_pitch` | Snowpine | Fuel (4 items); 6 torches | | Fuel shipments |
| `tusk_ivory` | Shiverfjord, Tuskfin | 1 bone block | | Diamond (bone blocks) |
| `fulgurite` | Dunesea, sandstorm, antlions | 4 glass | | Diamond (glass) |
| `ochre` | Aurum, Ochre Prospector | 2 orange, red or yellow dye; 8 terracotta → orange terracotta | | |
| `silk_cocoon` | Verdhollow, weavers, hornet | 4 string | Counts as 2 string in the Hunter reroll | |
| `brass_fitting` | Wreckers, divers, mimics, hoards | Compass, spyglass, lockpick (alternate recipes) | Thief: alternate lockpick recipe | |
| `geode_core` | Geodehaven, Crystal Golem | 6 amethyst shards | Runesmith catalyst | |
| `saltpeter` | Any cave | With `sulfur` and charcoal → 3 gunpowder | | |
| `cave_pearl` | Dripstone, olm, Newt Mystic | | Runesmith catalyst | |
| `lumen_spores` | Lush caves | Glow lichen; 4 bone meal | | |
| `sulfur` | Sulfur caves | Gunpowder (see `saltpeter`); 3 fire charges | | |
| `sculk_ichor` | The deep | | Runesmith catalyst | Netherite (optional) |
| `blood_garnet` | Blood moon | | | Golden (event tribute) |
| `sea_glass` | Tsunami | 4 glass panes in sea colours | | |
| `sun_salt` | Heat wave | Farming kitchen ingredient (preserved dishes) | | |
| `fault_crystal` | Earthquake | 4 quartz | | |
| `salamander_skin` | Salamanders | 1 leather (smoker) | | Iron (leather) |
| `newt_hide` | Newts | 1 leather (smoker) | | Iron (leather) |
| `golem_core` | Golems | | Blacksmith hammer catalyst | Diamond (elite trophies) |
| `spore_sac` | Sporelings | 4 bone meal; mycelium | | |
| `vine_fang` | Snappers | 4 arrows | | |
| `antlion_mandible` | Antlions | 2 iron nuggets; 4 bone meal | | |
| `borer_plate` | Dune Borer | Turtle-scute substitute for the turtle helmet | | Diamond (elite trophies) |
| `wasp_stinger` | Wasps | 4 arrows of poison (Hunter-only recipe) | Hunter | |
| `imp_horn` | Imps | 2 fire charges | | |
| `harpy_plume` | Cliff Harpy | | Counts as 2 feathers in the Hunter reroll | |
| `gale_essence` | Wind elementals | 4 wind charges | Runesmith catalyst | |
| `frost_essence` | Frost elementals, salamander | | Runesmith catalyst | |
| `flame_essence` | Flame elementals, imps, salamander | | Runesmith catalyst | Netherite (blaze rods) |
| `tide_essence` | Spindrift | | Runesmith catalyst | |
| `bloom_essence` | Petal Zephyr | Bone meal ×8 | Runesmith catalyst | |
| `herald_sigil` | All 9 heralds | Banner pattern for a herald banner | | Golden (event tribute) |
| `shark_tooth` | Sharks, drowned ship | 4 arrows | Hunter | |
| `ambergris` | Whales (rare) | | | Golden (luxury) |
| `serpent_scale` | Tidecoil Serpent | | Blacksmith hammer catalyst | Diamond (elite trophies) |

The cosmetics below are not in `items.yml`: Items reads them from `cosmetics.yml`, which `art/cosmetics.py` writes with the models.

## Uses

### Crafting

The crafting column above lists the recipes. They live in Items' `recipes`, next to the farm and kitchen recipes. Most turn a regional material into a vanilla good the eras already ask for: fuel, glass, leather, gunpowder, books and bone blocks. That way the materials feed progression through existing paths without new rules.

### Skill inputs

| Class | Hook | Needs in Skills |
|---|---|---|
| Hunter | The reroll cost accepts `gale_feather` and `harpy_plume` for feathers and `silk_cocoon` for string. Two Hunter-only arrow recipes: poison with `wasp_stinger`, barbed with `shark_tooth`. At level 4, a marked kill adds one trophy roll. | Cost entries that accept Items IDs; a hook for the marked kill, or Mobs reads Skills' prey tag |
| Blacksmith | `golem_core`, `serpent_scale` or `meteoric_iron` as a hammer catalyst. The next strike rolls one step higher on the tier weights. | A catalyst slot in smithing |
| Runesmith | Essences, `geode_core`, `cave_pearl` and `sculk_ichor` as carving catalysts that ease the minigame or raise success. This waits for the enchanting rework, and no catalyst grants an enchantment directly. | A decision in the enchanting rework |
| Thief | Alternate lockpick recipe with `brass_fitting`. | Items recipe only |

### Era payments

Countries era costs are vanilla materials today, so it needs a requirement type that names an Items ID and resolves it through the `ItemsApi` or `CustomItems` service. These options are added to the existing regional choices and replace none of them.

| Era unlock | Category | Added option |
|---|---|---|
| Copper, Foundry, Iron | Fuel shipment | `peat_brick`, `pine_pitch` and `birch_tar` count as fuel, 1 peat = 1 coal |
| Iron | Raw iron, leather or cooked cod | `newt_hide` and `salamander_skin` count as leather, 1:1 |
| Golden | Shipment | Event tribute: 8 `blood_garnet`, `eclipse_shard`, `aurora_shard` or `herald_sigil`, from at least two kinds; or 2 `ambergris` |
| Diamond | 96 glass | `fulgurite` counts as 4 glass |
| Diamond | Gold, lapis, amethyst or bone blocks | `tusk_ivory` counts as a bone block. New option: 6 elite trophies (`golem_core`, `borer_plate`, `serpent_scale`) |
| Netherite | 16 blaze rods | 16 `flame_essence`, from eruptions, heat waves and imps |

These amounts are a first pass for playtesting. The trade-era proposal in [TRADE_ERAS.md](../../ucucraft-map/TRADE_ERAS.md) can take the same requirement type later.

## Cosmetics

Mobs that wear clothes drop them. Each piece is one item per mob, as decided. Growths such as horns, antlers, wings, fins, sprouts, crystals, cairns and mushroom caps are left out, as are spiders, crabs, creatures with their own body, elementals, sea life and fauna. Creepers can drop only head pieces and the Jumper Creeper's jumper.

That gives **115 hats and 114 coats**, listed in [Appendix B](#appendix-b-cosmetics). The Straw Hat Skeleton drops the existing `straw_hat`, so it needs no duplicate. The Sanguine Piper's cap is switched off in its model, so it drops only its mantle. Upstream season items such as the Christmas hat and fur hood keep their Weather effects and stay separate from these cosmetics.

### Wardrobe (Items)

- **Slots.** Each player has two cosmetic slots, head and chest, kept in the player's persistent data. Right-click a cosmetic to wear it, and the piece it replaces goes back to the inventory. `/wardrobe` opens a menu that shows both slots, a show/hide toggle for each, and a preview. Clicking a cosmetic in your own inventory wears it, and clicking a worn one takes it off.
- **Drawing.** Other players see the cosmetic where the helmet or chestplate would be, sent with `Player#sendEquipmentChange`. The real armor still protects. The overlay is sent again when tracking starts (`PlayerTrackEntityEvent`), when armor changes, on join, respawn and world change, and every 5 seconds. It is hidden while the wearer is invisible. An elytra or glider always shows over a chest cosmetic. Long coats also draw their skirts in the legs slot.
- **Own view.** The client draws your own player from your real inventory, so you do not see your own cosmetics. `/wardrobe preview` (or the menu's mirror) puts a mannequin of you, wearing what others see, in front of you for 8 seconds. Only you can see it.
- **Keeping.** Worn cosmetics never drop on death. Take a piece out of the wardrobe to trade it.
- **Models.** Hats are item models worn on the head, like the straw hat with `slot: head`. Coats are equipment layers (`equipment/coat_<slug>.json` with a `humanoid` texture, and `humanoid_leggings` for long coats).
- **Names.** "<Mob> <Piece>" in English, "<piece> · <Mob>" in Ukrainian, because the mob names exist only in English. The piece words are the `cosmetic-pieces` keys in Items' lang files.
- **Drops.** Each piece the mob wears rolls on its own at the tier's `cosmetic` chance, times the difficulty factor, for kills players earned (the damage-share rule). Everyday outfits have no tier and roll at `everyday-cosmetic`. A piece Items does not know is skipped.

### Art

`art/cosmetics.py` reads Appendix B and each mob's model. A hat keeps the cubes on the head that are not face or growth parts, placed around the player's head and scaled down when they would not fit an item model. A coat keeps the clothing cubes (coat, robe, cape, apron, jumper, shirt, mantle, scarf, sash, pack and the like) and maps each onto the player's body, arm or leg box in proportion, so enderman and creeper pieces fit too. Capes and tails go on the back. It writes only `hat_*` and `coat_*` files into the Items pack, appends them to `files.txt` and writes `cosmetics.yml`, so it never touches the other item art:

```sh
$ART_PYTHON art/cosmetics.py ../ucucraft-items/src/main/resources [--sheet review.png] [--only hat_a,coat_b]
```

Review the pieces with `--sheet` before shipping.

## Configuration

The drop data lives in one new file, `drops.yml` in Mobs, which reloads with `/mobs reload`. Lowercase IDs are Items IDs and uppercase names are vanilla materials, as in `item-drops` today.

```yaml
tiers:
  common:   {common: 0.30, count: 1-1, trophy: 0.03, places: 1, cosmetic: 0.015}
  skilled:  {common: 0.40, count: 1-2, trophy: 0.05, places: 1, cosmetic: 0.02}
  champion: {common: 0.60, count: 1-2, trophy: 0.15, places: 2, cosmetic: 0.04}
  elite:    {common: 1.00, count: 1-3, trophy: 1.00, places: 3, cosmetic: 0.10}
everyday-cosmetic: 0.01
traits: {bulky: LEATHER, swift: FEATHER, scout: ARROW}       # and so on
kinds:  {newt: newt_hide, golem: golem_core}                 # and so on
species:
  apiary_lookout: {common: HONEYCOMB, trophy: beeswax}
  boulder_golem:  {trophy: RAW_IRON 2-4}
  harvest_warden: {common: WHEAT, items: {straw_hat: 0.06, almanac: 0.03, frost_cloth: 0.05}}   # moved from item-drops
places:
  heartland:
    - {chance: 0.008, scroll: blacksmith}
    - {chance: 0.035, template: SPIRE}
    - {chance: 0.08,  item: beeswax}
    - {chance: 0.12,  item: LAPIS_LAZULI, amount: 1-3}
  "cave:any":          [...]
  "cave:deep":         [...]
  "event:blood_moon":  [...]
  "event:winter":      [...]   # the old pool:winter row
depth: [{below: 0, scale: 1.25}, {below: -32, scale: 1.5, table: "cave:deep"}]
cosmetic-pieces:   # mobs whose pieces are not hat_<slug> and coat_<slug>
  straw_hat_skeleton: [straw_hat, coat_straw_hat_skeleton]
```

**Migration.** On first start, read the old `item-drops.drops` into `species.*.items` and `places."event:*"`. Read `variants.yml` supply, trim, custom pattern and profession into `places.<habitat>`. Keep `regional-finds.*` as the ladder defaults. Leave both old sections in place and ignore them afterwards. `variants.yml` keeps its biome fallbacks, which still decide the habitat.

## Work by plugin

1. **Items**: ~~the 41 materials and their recipes, the wardrobe, the overlay and the 229 cosmetic models~~ (done).
2. **Mobs**: `drops.yml` and its loader, the tier rule from roster fields, replacing `onDeath`'s regional finds and the single drop per kind, `SeaLife` trophies, hoard additions, `art/cosmetics.py`, and an update to the field guide's drop section.
3. **Countries**: a requirement type for Items IDs, and the era options above.
4. **Skills**: Hunter cost entries that accept Items IDs, a hook for marked kills, and a Blacksmith catalyst slot. Runesmith catalysts wait for the enchanting rework.

Suggested order: Items materials → Mobs tables (playable without cosmetics) → wardrobe and first cosmetics (pirates and everyday outfits) → the rest of the cosmetics → Countries and Skills hooks.

## Open questions

1. **Peaceful sea life.** Whales and the Isleback Turtle give sailors Luck. Does `ambergris` make killing them too attractive? It could instead wash up on beaches near whale routes.
2. ~~**Cosmetics in your own view.**~~ Settled: the `/wardrobe preview` mannequin, seen only by you.
3. ~~**230 cosmetics.**~~ Settled: all at once, after one review sheet.
4. **Fauna.** Regional animals keep vanilla food drops. Should they get small regional extras, such as Musk Ox wool or Highland Cow hide?
5. **Mimic loot.** Should mimics roll a Loot Chests table on top of their gold?
6. **Rune patterns.** Rib, Silence, Dune, Host, Vex and Raiser are newly used here. Which enchantments should they carve once enchanting is reworked?
7. **Herald sigil.** It is used for a banner pattern and the Golden tribute. Should it also do something in the country dialog, such as a war banner?
8. **Event farming.** Event materials at 12%, with the 65% event spawn roll, could make blood moon nights very rich. Check this in a playtest before raising any odds.

## Appendix A: species drops

Common and trophy odds come from the tier table. A count after a name overrides the tier's count. Creatures with their own bodies show the kind base as their common drop.

### Surface habitats

**Heartland**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Harvest Warden | Skilled | Wheat | — |
| Apiary Lookout | Common | Honeycomb | `beeswax` |
| Scarecrow Drifter | Skilled | Wheat | — |
| Orchard Skitter | Skilled | Apple | — |
| Thistle Creeper | Common | Allium | — |
| Firefly Creeper | Common | Glowstone Dust | — |
| Amber Wasp | Skilled | `wasp_stinger` | Honey Bottle |

**Westwood**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Hollow Oak | Skilled | Oak Sapling | `oak_gall` |
| Bracket Cap | Common | Brown Mushroom | — |
| Leafblind Scout | Common | Arrow | — |
| Mossback Weaver | Skilled | String | — |
| Puffball Creeper | Common | Brown Mushroom | — |
| Briar Regent | Champion | Sweet Berries | `herald_sigil` |
| Moss Strider | Skilled | Moss Block | — |
| Puffcap Sporeling | Skilled | `spore_sac` | Brown Mushroom |

**Silverbirch**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Paperbark Walker | Common | Paper | — |
| Catkin Watcher | Common | Birch Sapling | — |
| Whitehart Ranger | Skilled | Leather | — |
| Birch Moth | Common | String | — |
| Sapwell Creeper | Common | Sugar | `birch_tar` |
| Charcoal Burner | Skilled | Charcoal | `birch_tar` |

**Stormcrown**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Cairn Keeper | Common | Flint | — |
| Lichen Surveyor | Common | Glow Lichen | — |
| Crag Leaper | Skilled | String | — |
| Squall Creeper | Common | Wind Charge | — |
| Hailstone Creeper | Common | Ice | — |
| Gale Herald | Champion | Feather | `herald_sigil` |
| Gale Sprite | Champion | Wind Charge | `gale_essence` |
| Boulder Golem | Elite | `golem_core` | Raw Iron 2–4 |
| Cliff Harpy | Champion | `harpy_plume` | `gale_feather` |

**Blackmere**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Peat Cutter | Skilled | `peat_brick` | — |
| Rootblind Archer | Skilled | Hanging Roots | — |
| Siltmask Diver | Common | Clay Ball | — |
| Lily Pad Lurker | Skilled | Lily Pad | — |
| Leech Creeper | Common | Slime Ball | — |
| Fen Lamplighter | Common | Glowstone Dust | — |
| Marsh Newt | Skilled | `newt_hide` | Slime Ball |

**Glacier**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Rime Lantern | Common | Glowstone Dust | — |
| Snowbound Porter | Skilled | Leather | — |
| Frostglass Archer | Skilled | Arrow | `rime_crystal` |
| Blue Ice Scuttler | Skilled | Packed Ice | — |
| Hoarfrost Creeper | Common | Snowball | — |
| Whiteout Watcher | Common | Snowball | — |
| Rime Sprite | Champion | Snowball | `frost_essence` |
| Frost Strider | Skilled | Packed Ice | `rime_crystal` |
| Frostshell Tortoise | Skilled | Turtle Scute | `rime_crystal` |

**Snowpine**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Pinecone Sentry | Common | Spruce Sapling | — |
| Pitchwood Trapper | Skilled | `pine_pitch` | — |
| Needleglen Tick | Skilled | String | — |
| Pitch Creeper | Common | `pine_pitch` | — |
| Elkhide Walker | Skilled | Leather | — |
| Snowshoe Hunter | Common | Rabbit Hide | — |

**Shiverfjord**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Ice Keel Diver | Skilled | Packed Ice | — |
| Barnacled Pilot | Common | Nautilus Shell | — |
| Tuskfin | Skilled | Bone | `tusk_ivory` |
| Floe Admiral | Champion | Prismarine Shard | `herald_sigil` |
| Anchor Bearer | Skilled | Iron Chain | — |
| Deepwater Flare | Common | Glow Ink Sac | — |

**Dunesea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Dune Scribe | Common | Paper | — |
| Kiln Keeper | Skilled | Brick | — |
| Cactus Sentinel | Skilled | Cactus | — |
| Sandglass Scarab | Skilled | Sand | `fulgurite` |
| Sandveil Creeper | Common | Sand | — |
| Salt Mummy | Skilled | Paper | — |
| Dune Zephyr | Champion | Sand | `gale_essence` |
| Dune Strider | Skilled | Sand | — |
| Pitjaw Antlion | Skilled | `antlion_mandible` | Sandstone |

**Aurum**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Ochre Prospector | Skilled | `ochre` | — |
| Mesa Cartographer | Common | Paper | Map |
| Cinder Creeper | Common | Charcoal | — |
| Terracotta Crab | Skilled | Terracotta | — |
| Copper Assayer | Common | Raw Copper | — |
| Bullhide Drifter | Skilled | Leather | — |

**Verdhollow**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Canopy Runner | Skilled | Feather | — |
| Bamboo Surveyor | Common | Bamboo | — |
| Melon Thief | Skilled | Melon Slice | — |
| Orchid Creeper | Common | Blue Orchid | — |
| Silkfruit Weaver | Skilled | String | `silk_cocoon` |
| Parrot Mask | Common | Feather | — |
| Petal Zephyr | Champion | Pink Petals | `bloom_essence` |
| Orchid Strider | Skilled | Blue Orchid | — |
| Mossback Tortoise | Skilled | Turtle Scute | Moss Block |
| Snapjaw Vine | Skilled | `vine_fang` | Vine |
| Orchid Hornet | Skilled | `wasp_stinger` | `silk_cocoon` |

**Wreckers**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Bilge Keeper | Common | Gold Nugget | — |
| Ballast Diver | Skilled | Iron Nugget | — |
| Reef Breaker | Skilled | Prismarine Shard | — |
| Bell Diver | Skilled | Copper Ingot | `brass_fitting` |
| Kelp Entangler | Skilled | Kelp | — |
| Moray Corsair | Skilled | Gold Nugget | `brass_fitting` |
| Cask Hermit | Skilled | Glass Bottle | — |
| Salt Strider | Skilled | Prismarine Crystals | — |
| Sunken Coffer | Elite | Gold Ingot | `brass_fitting` |

**Palehollow**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Ashen Ranger | Common | Arrow | — |
| Resin Gatherer | Skilled | Resin Clump | — |
| Ghost Moth | Common | String | — |
| Hushwood Creeper | Common | Pale Oak Sapling | — |
| Wax Mourner | Skilled | Candle | — |
| Knotted Archer | Common | Stick | — |
| Pale Strider | Skilled | Resin Clump | — |

**Geodehaven**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Geode Listener | Common | Amethyst Shard | — |
| Calcite Delver | Skilled | Calcite | — |
| Glowmite | Skilled | Glowstone Dust | — |
| Shard Creeper | Common | Amethyst Shard | — |
| Basalt Mason | Skilled | Basalt | — |
| Echo Singer | Skilled | Amethyst Shard | — |
| Geode Strider | Skilled | Amethyst Shard | `geode_core` |
| Geode Tortoise | Skilled | Turtle Scute | Amethyst Shard 2–4 |
| Crystal Golem | Elite | `golem_core` | `geode_core` |

**Mooshroom**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Spotted Puffcap | Common | Red Mushroom | — |
| Mycelium Grazer | Common | Brown Mushroom | — |

### Caves

**Caves**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Lost Miner | Skilled | Coal | — |
| Rubble Sleeper | Skilled | Gravel | — |
| Coal Hauler | Common | Coal | — |
| Mushroom Forager | Skilled | Brown Mushroom | — |
| Rail Layer | Skilled | Rail | — |
| Fossil Archer | Skilled | Bone | — |
| Tunnel Torchbearer | Common | Torch | — |
| Buried Sentinel | Skilled | Iron Nugget | — |
| Ore Picker | Common | Raw Iron | — |
| Blind Weaver | Skilled | String | — |
| Oreback Spider | Common | Raw Copper | — |
| Tunnel Huntsman | Skilled | String | — |
| Coal Seam Creeper | Common | Coal | — |
| Gravel Creeper | Common | Flint | — |
| Blasting Creeper | Skilled | Gunpowder | `saltpeter` |
| Gilded Creeper | Common | Gold Nugget | — |
| Cave Salamander | Skilled | `salamander_skin` | Glow Ink Sac |
| Ember Salamander | Skilled | `salamander_skin` | `flame_essence` |
| Blind Olm | Skilled | `salamander_skin` | `cave_pearl` |
| Stone Pillbug | Skilled | Flint | — |
| Lamplight Strider | Skilled | Glowstone Dust | — |
| Newt Stalker | Skilled | `newt_hide` | Ink Sac |
| Newt Spearfisher | Skilled | `newt_hide` | Cod |
| Newt Mystic | Skilled | `newt_hide` | `cave_pearl` |
| Boulderback Tortoise | Skilled | Turtle Scute | Cobblestone |
| Cave Golem | Elite | `golem_core` | Raw Gold 1–3 |
| Redcap Sporeling | Skilled | `spore_sac` | Red Mushroom |
| Hungry Chest | Elite | Gold Ingot | Gold Ingot 2–4 |

**Dripstone Caves**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Stalagmite Walker | Skilled | Pointed Dripstone | — |
| Dripstone Archer | Skilled | Pointed Dripstone | — |
| Stalactite Spider | Skilled | Pointed Dripstone | — |
| Dripstone Creeper | Common | Pointed Dripstone | `cave_pearl` |

**Lush Caves**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Glowberry Gatherer | Skilled | Glow Berries | — |
| Azalea Archer | Common | Azalea | — |
| Sporebloom Creeper | Common | Spore Blossom | — |
| Moss Salamander | Skilled | `salamander_skin` | `lumen_spores` |
| Mossgill Newt | Skilled | `newt_hide` | Moss Block |
| Glowmaw Lily | Skilled | `vine_fang` | `lumen_spores` |

**Ice Caves**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Frozen Miner | Skilled | Coal | — |
| Icicle Archer | Skilled | Arrow | — |
| Icefall Creeper | Common | Packed Ice | — |
| Frost Salamander | Skilled | `salamander_skin` | `frost_essence` |
| Rimegill Newt | Skilled | `newt_hide` | `rime_crystal` |
| Frozen Strongbox | Elite | Gold Ingot | `rime_crystal` |

**Sulfur Caves**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Sulfur Digger | Skilled | `sulfur` | — |
| Brimstone Creeper | Common | `sulfur` | — |
| Vent Spider | Skilled | String | — |
| Brine Salamander | Skilled | `salamander_skin` | `sulfur` |
| Brinegill Newt | Skilled | `newt_hide` | `sulfur` |

**The Deep**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Sculk Host | Skilled | Sculk Vein | `sculk_ichor` |
| Warden Cultist | Skilled | Sculk Vein | `sculk_ichor` |
| Shrieker Creeper | Common | Sculk Vein | — |
| Deepslate Crawler | Common | Cobbled Deepslate | — |
| Abyss Salamander | Skilled | `salamander_skin` | `sculk_ichor` |
| Sculk Strider | Skilled | Sculk Vein | `sculk_ichor` |
| Gloomgill Newt | Skilled | `newt_hide` | Echo Shard (rare) |
| Glowcap Sporeling | Skilled | `spore_sac` | Glow Lichen |

### Events and seasons

**Sandstorm**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Glasswind Courier | Skilled | Glass Pane | `fulgurite` |
| Buried Vizier | Champion | Gold Nugget | `herald_sigil` |
| Thirstbound | Skilled | Paper | — |
| Mirage Walker | Common | Sand | — |
| Dune Horncaller | Champion | Bone | `herald_sigil` |
| Amber Signal | Champion | Glowstone Dust | `herald_sigil` |
| Saltpan Tracker | Common | Arrow | — |
| Sailback Scarab | Skilled | Sand | — |
| Shale Crawler | Skilled | Flint | — |
| Sand Skimmer | Skilled | Sand | — |
| Lost Caravaner | Skilled | Gold Nugget | — |
| Sirocco Pilgrim | Common | Sand | — |
| Bellows Creeper | Common | Wind Charge | — |
| Hourglass Creeper | Common | Sand | `fulgurite` |
| Quicksand Creeper | Common | Sand | — |
| Sun Kiln Creeper | Common | Brick | — |
| Simoom | Champion | Sand | `gale_essence` |
| Glass Antlion | Skilled | `antlion_mandible` | `fulgurite` |
| Dune Borer | Champion | `borer_plate` | Sandstone |

**Solar Eclipse**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Corona Witness | Skilled | Glowstone Dust | — |
| Umbra Pilgrim | Skilled | Ink Sac | — |
| Black Sun Regent | Champion | Gold Nugget | `herald_sigil` |
| Zenith Archer | Skilled | Arrow | — |
| Sunspot Observer | Common | Spyglass | — |
| Dusk Harrier | Common | Phantom Membrane | — |
| Cold Ray | Common | Packed Ice | — |
| Last Light | Common | Glowstone Dust | — |
| Shadow Sundial | Skilled | Clock | — |
| Orbit Weaver | Skilled | String | — |
| Velvet Occultor | Common | String | — |
| Totality Creeper | Common | Ink Sac | — |
| Solar Wind Creeper | Common | Wind Charge | — |
| Diamond Ring Creeper | Common | Glowstone Dust | — |
| Flare Creeper | Common | Glowstone Dust | — |
| Eclipse Strider | Skilled | Ink Sac | — |
| Umbral Imp | Champion | Fire Charge | `imp_horn` |

**Blood Moon**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Red Hart | Skilled | Leather | — |
| Crimson Courier | Skilled | Redstone Dust | — |
| Marrow Stitcher | Skilled | Bone | — |
| Scarlet Herald | Champion | Redstone Dust | `herald_sigil` |
| Sanguine Piper | Common | Bone | — |
| Rust Moon Ranger | Skilled | Arrow | — |
| Garnet Widow | Common | String | — |
| Red Rot | Skilled | Red Mushroom | — |
| Crimson Angler | Skilled | Glow Ink Sac | — |
| Moonblind Nomad | Skilled | Redstone Dust | — |
| Vein Runner | Skilled | Spider Eye | — |
| Shroud Weaver | Skilled | String | — |
| Leechheart Creeper | Common | Slime Ball | — |
| Red Moon Creeper | Common | Redstone Dust | — |
| Nightfall Creeper | Common | Ink Sac | — |
| Thornheart Creeper | Common | Sweet Berries | — |
| Crimson Strider | Skilled | Redstone Dust | — |
| Grave Coffer | Elite | Gold Ingot | `blood_garnet` |
| Bloodthorn | Skilled | `vine_fang` | `blood_garnet` |

**Volcanic Eruption**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Lava Crust | Skilled | Magma Block | — |
| Obsidian Caller | Skilled | Obsidian | — |
| Magma Vent Creeper | Common | Magma Block | — |
| Cinder Wraith | Champion | Charcoal | `flame_essence` |
| Ember Strider | Skilled | Charcoal | — |
| Magma Golem | Elite | `golem_core` | Magma Cream 2–3 |
| Cinder Imp | Champion | Fire Charge | `flame_essence` |

**Tsunami**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Riptide Herald | Champion | Prismarine Shard | `herald_sigil` |
| Foam Crab | Skilled | Prismarine Shard | — |
| Undertow Creeper | Common | Kelp | — |
| Spindrift | Champion | Prismarine Shard | `tide_essence` |

**Heat Wave**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Salt Harvester | Skilled | `sun_salt` | — |
| Fever Bearer | Skilled | Charcoal | — |
| Drought Creeper | Common | Dead Bush | — |
| Mirage Flame | Champion | Charcoal | `flame_essence` |

**Cold Snap**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Ice Needle | Skilled | Arrow | `rime_crystal` |
| Drifting Snow | Skilled | Snow Block | — |
| Black Ice Creeper | Common | Blue Ice | — |

**Aurora**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Ribbon Dancer | Skilled | Glowstone Dust | — |
| Polar Surveyor | Common | Compass | — |
| Prism Creeper | Common | Prismarine Crystals | — |
| Aurora Veil | Champion | Glowstone Dust | `aurora_shard` |

**Meteor Shower**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Comet Tail | Skilled | String | — |
| Falling Star | Skilled | Glowstone Dust | — |
| Crater Creeper | Common | Flint | — |

**Earthquake**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Fault Walker | Skilled | Cobbled Deepslate | — |
| Rubble Hauler | Common | Gravel | — |
| Aftershock Creeper | Common | Tuff | — |
| Faultline Antlion | Skilled | `antlion_mandible` | `fault_crystal` |

**Spring**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Blossom Gardener | Skilled | Pink Petals | — |
| Petal Archer | Skilled | Arrow | — |
| Bloom Creeper | Common | Poppy | — |
| Dew Weaver | Skilled | String | — |
| Rainpool Wader | Common | Clay Ball | — |

**Summer**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Sunburnt Beachcomber | Skilled | Sand | — |
| Sunbleached Archer | Skilled | Arrow | — |
| Melon Creeper | Common | Melon Slice | — |
| Firefly Weaver | Skilled | Glowstone Dust | — |
| Heatstroke Wanderer | Common | Sand | — |

**Autumn**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Leafpile Shambler | Skilled | Oak Leaves | — |
| Jack Lantern Archer | Skilled | Pumpkin Seeds | — |
| Gourd Creeper | Common | Pumpkin | — |
| Leaf Litter Spider | Skilled | String | — |
| Chanterelle Picker | Common | Brown Mushroom | — |

**Winter**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Snowman Shambler | Skilled | Snowball | — |
| Frostbitten Caroler | Common | Snowball | — |
| Tinsel Creeper | Common | Glowstone Dust | — |
| Frost Lace Spider | Skilled | String | — |
| Yule Sentinel | Skilled | Arrow | — |

### Open water (species only)

**Open Sea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Harbor Gull | Common | Feather | — |
| Moon Jelly | Common | Slime Ball | — |
| Wreckmaw Shark | Skilled | Prismarine Shard | `shark_tooth` |
| Anvilhead Shark | Skilled | Iron Nugget | `shark_tooth` |
| Powder Urchin | Common | Gunpowder | — |
| Needle Barracuda | Common | Cod | — |
| Spitting Archerfish | Common | Tropical Fish | — |
| Hollow Figurehead | Champion | Oak Planks | `brass_fitting` |

**Warm Sea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Sunscale Flyingfish | Common | Cod | — |
| Sailwing Manta | Common | Prismarine Shard | — |
| Stormcap Jelly | Common | Slime Ball | Glow Ink Sac |
| Isleback Turtle | Common | Seagrass | Turtle Scute |
| Sargasso Tangler | Skilled | Kelp | `message_bottle` |
| Rakesaw Sawfish | Skilled | Iron Nugget | `shark_tooth` |
| Banded Sea Snake | Skilled | String | Spider Eye |
| Reef Siren | Skilled | Prismarine Crystals | `sea_glass` |
| Thornmane Lionfish | Skilled | Tropical Fish | Pufferfish |
| Skipjack Piranha | Common | Cod | — |
| Ridgeneck Plesiosaur | Champion | Prismarine Shard | `serpent_scale` |

**Cold Sea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Frostfin Shark | Skilled | Prismarine Shard | `shark_tooth` |
| Floeback Whale | Common | Kelp | `ambergris` |
| Mortar Whelk | Skilled | Prismarine Shard | Nautilus Shell |
| Reaver Orca | Skilled | Prismarine Shard | `shark_tooth` |
| Lancehorn Narwhal | Skilled | Bone | Nautilus Shell |

**Deep Sea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Lantern Whale | Common | Kelp | `ambergris` |
| Gulper Angler | Skilled | Glow Ink Sac | `glow_lure` |
| Auger Shipworm | Skilled | Stick | `brass_fitting` |
| Keelclaw Crab | Skilled | Iron Nugget | `brass_fitting` |
| Drowner Octopus | Skilled | Ink Sac | `brass_fitting` |
| Abyssal Kraken | Elite | Ink Sac | Heart of the Sea |
| Bastion Snapper | Champion | Stone Bricks | Turtle Scute |
| Cinderback Coelacanth | Champion | Magma Cream | Nautilus Shell |

**Storm Sea**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Squall Petrel | Skilled | Feather | `gale_feather` |
| Tidecoil Serpent | Elite | Prismarine Crystals | `serpent_scale` |
| Maelstrom Nautilus | Champion | Prismarine Crystals | Nautilus Shell |
| Volt Eel | Skilled | Glowstone Dust | Glow Ink Sac |
| Stormsail Ray | Champion | Glowstone Dust | `gale_feather` |

### Black Sails crews

**Black Sails**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| Deckhand | Common | Gold Nugget | — |
| Powder Monkey | Skilled | Gunpowder | — |
| Crowsnest Marksman | Skilled | Arrow | Spyglass |
| Sooty Gunner | Skilled | Gunpowder | — |
| Chainhook Boatswain | Champion | Iron Chain | `brass_fitting` |
| Captain Blacktide | Elite | Gold Ingot 2–4 | `sea_chart` |
| Keelhauled | Common | Iron Chain | — |
| Bilge Rat | Common | Gold Nugget | — |
| Broadside Hermit | Common | Gunpowder | — |
| Plunder Macaw | Common | Gold Nugget | `message_bottle` |

### Difficulty extras and swarms

**Encounters**

| Mob | Tier | Common | Trophy |
|---|---|---|---|
| SkeletalMinion | Common | Bone | — |
| InfernalArcher | Champion | Arrow | `flame_essence` |
| VoidStalker | Champion | Ender Pearl | — |
| SwarmWraith | Common | Phantom Membrane | — |

## Appendix B: cosmetics

IDs are `hat_<slug>` and `coat_<slug>`. The second word is the piece as drawn. Names in game read "<Mob> <Piece>", for example Harvest Warden Hat, and "<piece> · <Mob>" in Ukrainian.

| Pool | Mob | Head | Chest |
|---|---|---|---|
| heartland | Harvest Warden | `hat_harvest_warden` Hat | `coat_harvest_warden` Coat |
| heartland | Apiary Lookout | — | `coat_apiary_lookout` Mantle |
| heartland | Scarecrow Drifter | `hat_scarecrow_drifter` Hat | — |
| heartland | Firefly Creeper | `hat_firefly_creeper` Hat | — |
| westwood | Leafblind Scout | `hat_leafblind_scout` Hood | `coat_leafblind_scout` Cape |
| westwood | Briar Regent | `hat_briar_regent` Crown | `coat_briar_regent` Cape |
| westwood | Moss Strider | — | `coat_moss_strider` Robe |
| silverbirch | Catkin Watcher | — | `coat_catkin_watcher` Mantle |
| silverbirch | Whitehart Ranger | — | `coat_whitehart_ranger` Cape |
| silverbirch | Sapwell Creeper | `hat_sapwell_creeper` Crown | — |
| silverbirch | Charcoal Burner | `hat_charcoal_burner` Hood | `coat_charcoal_burner` Coat |
| stormcrown | Cairn Keeper | — | `coat_cairn_keeper` Mantle |
| stormcrown | Lichen Surveyor | `hat_lichen_surveyor` Visor | `coat_lichen_surveyor` Coat |
| blackmere | Peat Cutter | `hat_peat_cutter` Hood | `coat_peat_cutter` Mantle |
| blackmere | Siltmask Diver | `hat_siltmask_diver` Mask | — |
| blackmere | Fen Lamplighter | `hat_fen_lamplighter` Hood | `coat_fen_lamplighter` Cape |
| glacier | Rime Lantern | `hat_rime_lantern` Hood | `coat_rime_lantern` Mantle |
| glacier | Snowbound Porter | `hat_snowbound_porter` Hood | `coat_snowbound_porter` Coat |
| glacier | Whiteout Watcher | `hat_whiteout_watcher` Hood | `coat_whiteout_watcher` Cape |
| glacier | Frost Strider | — | `coat_frost_strider` Robe |
| snowpine | Pinecone Sentry | `hat_pinecone_sentry` Crown | — |
| snowpine | Pitchwood Trapper | `hat_pitchwood_trapper` Hat | `coat_pitchwood_trapper` Coat |
| snowpine | Elkhide Walker | — | `coat_elkhide_walker` Cape |
| snowpine | Snowshoe Hunter | `hat_snowshoe_hunter` Visor | `coat_snowshoe_hunter` Coat |
| shiverfjord | Barnacled Pilot | `hat_barnacled_pilot` Cap | `coat_barnacled_pilot` Coat |
| shiverfjord | Floe Admiral | `hat_floe_admiral` Crown | `coat_floe_admiral` Coat |
| shiverfjord | Anchor Bearer | `hat_anchor_bearer` Bandana | — |
| shiverfjord | Deepwater Flare | `hat_deepwater_flare` Hat | `coat_deepwater_flare` Coat |
| dunesea | Dune Scribe | `hat_dune_scribe` Hood | `coat_dune_scribe` Coat |
| dunesea | Kiln Keeper | `hat_kiln_keeper` Turban | — |
| dunesea | Sandveil Creeper | `hat_sandveil_creeper` Crown | — |
| dunesea | Salt Mummy | `hat_salt_mummy` Mask | — |
| dunesea | Dune Strider | `hat_dune_strider` Hood | `coat_dune_strider` Robe |
| aurum | Ochre Prospector | `hat_ochre_prospector` Hat | `coat_ochre_prospector` Pack |
| aurum | Mesa Cartographer | `hat_mesa_cartographer` Hat | `coat_mesa_cartographer` Mantle |
| aurum | Copper Assayer | `hat_copper_assayer` Visor | — |
| aurum | Bullhide Drifter | — | `coat_bullhide_drifter` Cape |
| verdhollow | Canopy Runner | — | `coat_canopy_runner` Mantle |
| verdhollow | Bamboo Surveyor | `hat_bamboo_surveyor` Hat | — |
| verdhollow | Melon Thief | — | `coat_melon_thief` Scarf |
| verdhollow | Parrot Mask | `hat_parrot_mask` Mask | — |
| verdhollow | Orchid Strider | — | `coat_orchid_strider` Robe |
| wreckers | Bilge Keeper | `hat_bilge_keeper` Hat | `coat_bilge_keeper` Coat |
| wreckers | Bell Diver | `hat_bell_diver` Visor | — |
| wreckers | Moray Corsair | `hat_moray_corsair` Tricorn | `coat_moray_corsair` Coat |
| wreckers | Salt Strider | — | `coat_salt_strider` Robe |
| palehollow | Ashen Ranger | `hat_ashen_ranger` Hood | `coat_ashen_ranger` Cape |
| palehollow | Resin Gatherer | `hat_resin_gatherer` Hat | — |
| palehollow | Wax Mourner | `hat_wax_mourner` Hood | `coat_wax_mourner` Coat |
| palehollow | Pale Strider | — | `coat_pale_strider` Robe |
| geodehaven | Geode Listener | — | `coat_geode_listener` Mantle |
| geodehaven | Calcite Delver | `hat_calcite_delver` Helmet | `coat_calcite_delver` Pack |
| geodehaven | Basalt Mason | — | `coat_basalt_mason` Apron |
| geodehaven | Echo Singer | — | `coat_echo_singer` Cape |
| geodehaven | Geode Strider | — | `coat_geode_strider` Robe |
| sandstorm | Glasswind Courier | `hat_glasswind_courier` Visor | `coat_glasswind_courier` Mantle |
| sandstorm | Buried Vizier | `hat_buried_vizier` Crown | `coat_buried_vizier` Coat |
| sandstorm | Mirage Walker | `hat_mirage_walker` Hood | `coat_mirage_walker` Cape |
| sandstorm | Dune Horncaller | — | `coat_dune_horncaller` Mantle |
| sandstorm | Amber Signal | `hat_amber_signal` Hood | `coat_amber_signal` Cape |
| sandstorm | Saltpan Tracker | `hat_saltpan_tracker` Hat | `coat_saltpan_tracker` Mantle |
| sandstorm | Lost Caravaner | — | `coat_lost_caravaner` Coat |
| sandstorm | Sirocco Pilgrim | `hat_sirocco_pilgrim` Halo | `coat_sirocco_pilgrim` Coat |
| sandstorm | Bellows Creeper | `hat_bellows_creeper` Visor | — |
| sandstorm | Hourglass Creeper | `hat_hourglass_creeper` Crown | — |
| sandstorm | Sun Kiln Creeper | `hat_sun_kiln_creeper` Halo | — |
| solar eclipse | Corona Witness | `hat_corona_witness` Halo | `coat_corona_witness` Coat |
| solar eclipse | Umbra Pilgrim | `hat_umbra_pilgrim` Hood | `coat_umbra_pilgrim` Cape |
| solar eclipse | Black Sun Regent | `hat_black_sun_regent` Crown | `coat_black_sun_regent` Cape |
| solar eclipse | Zenith Archer | `hat_zenith_archer` Halo | `coat_zenith_archer` Mantle |
| solar eclipse | Sunspot Observer | `hat_sunspot_observer` Hood | `coat_sunspot_observer` Coat |
| solar eclipse | Dusk Harrier | `hat_dusk_harrier` Mask | `coat_dusk_harrier` Mantle |
| solar eclipse | Cold Ray | `hat_cold_ray` Halo | `coat_cold_ray` Mantle |
| solar eclipse | Last Light | `hat_last_light` Hood | `coat_last_light` Cape |
| solar eclipse | Shadow Sundial | `hat_shadow_sundial` Hat | `coat_shadow_sundial` Coat |
| solar eclipse | Totality Creeper | `hat_totality_creeper` Halo | — |
| solar eclipse | Diamond Ring Creeper | `hat_diamond_ring_creeper` Halo | — |
| solar eclipse | Eclipse Strider | `hat_eclipse_strider` Halo | `coat_eclipse_strider` Robe |
| blood moon | Red Hart | — | `coat_red_hart` Mantle |
| blood moon | Crimson Courier | `hat_crimson_courier` Hood | `coat_crimson_courier` Cape |
| blood moon | Scarlet Herald | `hat_scarlet_herald` Crown | `coat_scarlet_herald` Coat |
| blood moon | Sanguine Piper | — (cap switched off in the model) | `coat_sanguine_piper` Mantle |
| blood moon | Rust Moon Ranger | `hat_rust_moon_ranger` Hood | `coat_rust_moon_ranger` Cape |
| blood moon | Garnet Widow | `hat_garnet_widow` Veil | — |
| blood moon | Moonblind Nomad | `hat_moonblind_nomad` Turban | `coat_moonblind_nomad` Coat |
| blood moon | Red Moon Creeper | `hat_red_moon_creeper` Halo | — |
| blood moon | Nightfall Creeper | `hat_nightfall_creeper` Hood | — |
| blood moon | Crimson Strider | — | `coat_crimson_strider` Robe |
| volcanic eruption | Obsidian Caller | `hat_obsidian_caller` Halo | — |
| volcanic eruption | Ember Strider | `hat_ember_strider` Crown | `coat_ember_strider` Robe |
| tsunami | Riptide Herald | — | `coat_riptide_herald` Cape |
| heat wave | Salt Harvester | `hat_salt_harvester` Hat | — |
| heat wave | Fever Bearer | — | `coat_fever_bearer` Mantle |
| cold snap | Ice Needle | `hat_ice_needle` Visor | `coat_ice_needle` Mantle |
| cold snap | Drifting Snow | — | `coat_drifting_snow` Scarf |
| aurora | Ribbon Dancer | `hat_ribbon_dancer` Halo | `coat_ribbon_dancer` Mantle |
| aurora | Polar Surveyor | `hat_polar_surveyor` Halo | `coat_polar_surveyor` Coat |
| meteor shower | Falling Star | `hat_falling_star` Visor | `coat_falling_star` Cape |
| black sails | Deckhand | `hat_deckhand` Bandana | `coat_deckhand` Sash |
| black sails | Powder Monkey | `hat_powder_monkey` Bandana | — |
| black sails | Crowsnest Marksman | `hat_crowsnest_marksman` Tricorn | `coat_crowsnest_marksman` Coat |
| black sails | Sooty Gunner | `hat_sooty_gunner` Visor | `coat_sooty_gunner` Apron |
| black sails | Chainhook Boatswain | `hat_chainhook_boatswain` Bandana | `coat_chainhook_boatswain` Coat |
| black sails | Captain Blacktide | `hat_captain_blacktide` Tricorn | `coat_captain_blacktide` Coat |
| caves | Lost Miner | `hat_lost_miner` Helmet | — |
| caves | Coal Hauler | `hat_coal_hauler` Cap | — |
| caves | Mushroom Forager | — | `coat_mushroom_forager` Mantle |
| caves | Rail Layer | `hat_rail_layer` Helmet | — |
| caves | Tunnel Torchbearer | `hat_tunnel_torchbearer` Hood | `coat_tunnel_torchbearer` Mantle |
| caves | Buried Sentinel | `hat_buried_sentinel` Helmet | — |
| caves | Ore Picker | `hat_ore_picker` Helmet | — |
| caves | Blasting Creeper | `hat_blasting_creeper` Helmet | — |
| caves | Lamplight Strider | — | `coat_lamplight_strider` Robe |
| lush caves | Glowberry Gatherer | — | `coat_glowberry_gatherer` Mantle |
| lush caves | Azalea Archer | — | `coat_azalea_archer` Mantle |
| ice caves | Frozen Miner | `hat_frozen_miner` Helmet | — |
| ice caves | Icicle Archer | — | `coat_icicle_archer` Mantle |
| sulfur caves | Sulfur Digger | `hat_sulfur_digger` Visor | — |
| the deep | Warden Cultist | `hat_warden_cultist` Hood | `coat_warden_cultist` Robe |
| the deep | Sculk Strider | — | `coat_sculk_strider` Robe |
| spring | Blossom Gardener | `hat_blossom_gardener` Hat | `coat_blossom_gardener` Apron |
| spring | Petal Archer | — | `coat_petal_archer` Mantle |
| spring | Rainpool Wader | `hat_rainpool_wader` Hat | `coat_rainpool_wader` Shirt |
| summer | Sunburnt Beachcomber | `hat_sunburnt_beachcomber` Hat | `coat_sunburnt_beachcomber` Shirt |
| summer | Sunbleached Archer | `hat_sunbleached_archer` Hood | — |
| summer | Heatstroke Wanderer | `hat_heatstroke_wanderer` Hood | `coat_heatstroke_wanderer` Sash |
| autumn | Jack Lantern Archer | — | `coat_jack_lantern_archer` Cape |
| autumn | Chanterelle Picker | `hat_chanterelle_picker` Hood | — |
| winter | Snowman Shambler | `hat_snowman_shambler` Beanie | `coat_snowman_shambler` Scarf |
| winter | Frostbitten Caroler | — | `coat_frostbitten_caroler` Coat |
| winter | Tinsel Creeper | `hat_tinsel_creeper` Crown | — |
| winter | Yule Sentinel | `hat_yule_sentinel` Hood | `coat_yule_sentinel` Coat |
| everyday | Plaid Zombie | `hat_plaid_zombie` Beanie | `coat_plaid_zombie` Shirt |
| everyday | Farmhand Zombie | `hat_farmhand_zombie` Hat | — |
| everyday | Baker Zombie | — | `coat_baker_zombie` Apron |
| everyday | Sailor Zombie | `hat_sailor_zombie` Cap | `coat_sailor_zombie` Shirt |
| everyday | Smith Zombie | `hat_smith_zombie` Headband | `coat_smith_zombie` Apron |
| everyday | Hooded Zombie | `hat_hooded_zombie` Hood | `coat_hooded_zombie` Shirt |
| everyday | Raincoat Zombie | `hat_raincoat_zombie` Hat | `coat_raincoat_zombie` Raincoat |
| everyday | Scholar Zombie | — | `coat_scholar_zombie` Coat |
| everyday | Feather Cap Skeleton | `hat_feather_cap_skeleton` Feather Cap | `coat_feather_cap_skeleton` Shirt |
| everyday | Scarf Skeleton | — | `coat_scarf_skeleton` Scarf |
| everyday | Vest Skeleton | `hat_vest_skeleton` Bandana | `coat_vest_skeleton` Vest |
| everyday | Straw Hat Skeleton | `straw_hat` (exists) | `coat_straw_hat_skeleton` Shirt |
| everyday | Nightcap Skeleton | `hat_nightcap_skeleton` Nightcap | `coat_nightcap_skeleton` Shirt |
| everyday | Jumper Creeper | — | `coat_jumper_creeper` Jumper |
| everyday | Fisher Drowned | `hat_fisher_drowned` Hat | — |
| everyday | Swimmer Drowned | `hat_swimmer_drowned` Goggles | `coat_swimmer_drowned` Shirt |
| everyday | Turbaned Husk | `hat_turbaned_husk` Turban | `coat_turbaned_husk` Sash |
| everyday | Digger Husk | `hat_digger_husk` Hat | — |
| everyday | Muffled Stray | `hat_muffled_stray` Beanie | `coat_muffled_stray` Shirt |
| everyday | Courier Enderman | `hat_courier_enderman` Cap | — |
| everyday | Gardener Enderman | `hat_gardener_enderman` Hat | `coat_gardener_enderman` Apron |
| everyday | Dapper Enderman | `hat_dapper_enderman` Hat | `coat_dapper_enderman` Robe |
