# Sundered Sea spawn guide

[Full roster and model IDs](BESTIARY.md) · [Build and setup](README.md)

## Ordinary spawns

The 113 regional variants share 15 habitats across 32 map regions. The default chance is 18% per eligible natural Overworld spawn, and 50% for endermen because few of them spawn. Natural Resources selects the habitat from the authored region. If the species has no match, the actual biome selects a fallback. Mushroom fields use the two peaceful grazers. Hostile variants use normal distance despawning.

A replacement runs one tick later and needs a matching BetterMob definition and loaded BetterModel asset. A failed lookup leaves the original alone. Replacements receive a new entity ID, carry over active effects and use the new definition's equipment. Named, hurt, mounted, leashed and baby mobs are skipped. Managed encounters, spawners and unrelated custom spawns never enter the natural roll.

## Caves

Underground means a cave biome, or a dark spot more than eight blocks below the surface. There, 30% of natural spawns become one of the 59 cave mobs. Surface regions and storms have no effect. Earthquakes and eruptions do.

| Where | Kinds |
|---|---|
| Every cave | 29, such as the Lost Miner, the Blasting Creeper, three salamanders, the newt clan, the Cave Golem and the Hungry Chest |
| Dripstone, lush, ice and sulfur caves | Four to six more in each |
| Below Y 0 and in the deep dark | Nine more, among them the Sculk Strider and the Deep Borer |
| Under the Geodehaven regions | The geode mobs of the surface as well |

## Everyday mobs

A natural mob that stays ordinary has a 35% chance to wear something else. There are 32 outfits for zombies, skeletons, creepers, spiders, endermen, drowned, husks, strays and bogged. Only the look changes. Health, damage, drops and the place in the mob cap stay vanilla. Mobs with armor, an unusual weapon or an offhand item are left alone, so that players can see the gear. Clothes survive chunk unloads and restarts.

## Event spawns

Weather's location API gates the 90 event variants. The first active event with a matching species in roster order wins. Each eligible spawn rolls once at 65%. A failed event roll stays ordinary. Eclipse reinforcements tagged by Weather always use the eclipse pool for that roll, with Weather's buffs preserved. Both local and global eruptions use the volcanic set.

Daylight sandstorms also roll once every 30 seconds per exposed survival or adventure player. A patrol is one husk or skeleton about 26 blocks away in the same storm. The destination must already be loaded, inside the world border and at least 16 blocks from players. Country land and places lit by blocks get no patrols. Eight nearby monsters within 48 blocks suppress the attempt. Set `sandstorm-patrols` to false to remove these additional attempts.

The blood moon is a spawn schedule. It leaves the sky unchanged. By default it runs from tick 13000 through 22999 on Overworld days 0, 24, 48 and so on. `blood-moon-every` counts eight-day lunar cycles. Zero turns off this fallback. An explicit `blood_moon` from Weather also activates the pool. Existing mobs keep their identity after an event ends.

The 43 themed creepers keep their normal blast damage. Their burst breaks blocks like any creeper's, except on claimed land, where Countries protects them, and adds a short effect only to visible players within four blocks. Set `creeper-block-damage` to false to leave all terrain intact. Other attack traits trigger on damaging hits, including projectiles. The four remaining models serve difficulty extras and swarms. Swarm drops use their own reward table.

## Seasons

UCUCraft Weather's calendar adds a fifth source. Each season has five kinds of its own, drawn like the regional variants. A natural spawn that no event takes rolls `seasons.variant-chance` (12%) for its season's kinds before it rolls for its land. Summer kinds stay where it is at least 10 °C and winter kinds where it is at most 8 °C, so a tropical winter has no snowmen. Change the bands under `seasons.pools`. Caves are never seasonal.

| Season | Kinds |
|---|---|
| Spring | Blossom Gardener, Petal Archer, Bloom Creeper, Dew Weaver, Rainpool Wader |
| Summer | Sunburnt Beachcomber, Sunbleached Archer, Melon Creeper, Firefly Weaver, Heatstroke Wanderer |
| Autumn | Leafpile Shambler, Jack Lantern Archer, Gourd Creeper, Leaf Litter Spider, Chanterelle Picker |
| Winter | Snowman Shambler, Frostbitten Caroler, Tinsel Creeper, Frost Lace Spider, Yule Sentinel |

**Headwear.** An ordinary zombie, skeleton, husk, stray, drowned, bogged or zombie villager that keeps its vanilla look may wear something for the season. In autumn 20% wear a carved pumpkin, which never drops. In winter 10% wear a Christmas hat from UCUCraft Items, which drops a quarter of the time. Like any helmet, both keep the undead from burning in daylight. Mobs that already wear a helmet keep it. Without Items there are no hats. Set the item, chance, drop chance and kinds under `seasons.headwear`.

**Animals.** Every 30 seconds each player outdoors by day has a 20% chance that a small group of the season's animals arrives 24 to 48 blocks away, where the biome and ground suit them. Spring brings sheep, cows, pigs, chickens and rabbits, many of them young. Summer brings turtles to beaches, parrots, ocelots and pandas to jungles, bees to flowers and horses to plains. Autumn brings foxes, frogs, mooshrooms and forest pigs. Winter brings wolf packs, foxes, goats, snow rabbits and, below −2 °C, polar bears. Arrivals stop at six of a kind or 30 animals within 48 blocks. They are natural spawns, so they get their land's coat as usual. Out of season some natural spawns do not happen, for example 80% fewer bees and 70% fewer turtles in winter. Everything is under `seasons.animals`.

## Item drops

A player who kills a mob may also get a season or weather item from UCUCraft Items. `item-drops.drops` lists the chances per mob slug (`snowshoe_hunter`) and per pool (`pool:winter`); a mob rolls both. Higher difficulty raises every chance, up to double. Without Items nothing drops.

| Item | Mainly from |
|---|---|
| Christmas Hat | Frostbitten Caroler, Yule Sentinel, Snowman Shambler, winter kinds |
| Straw Hat | Straw Hat Skeleton, Sunburnt Beachcomber, Harvest Warden, summer kinds, heat waves |
| Fur Hood, Fur Coat, Snowshoes | Snowshoe Hunter, Whiteout Watcher, Elkhide Walker, Pitchwood Trapper, Glacier and Snowpine |
| Linen Shirt, Waterskin | Lost Caravaner, Sirocco Pilgrim, Thirstbound, Heatstroke Wanderer, Dunesea, sandstorms |
| Hobnail Boots | Lost Miner, Frozen Miner, Calcite Delver, Cairn Keeper |
| Ice Skates | Frostbitten Caroler, Ice Keel Diver, Frostglass Archer |
| Hand Warmer | Charcoal Burner, Kiln Keeper, Rime Lantern, winter kinds, cold snaps |
| Thermometer | Copper Assayer, Lichen Surveyor, Scholar Zombie |
| Storm Glass, Weather Vane | Gale Herald, Floe Admiral, Barnacled Pilot, Sailor Zombie, Stormcrown |
| Umbrella, Frost Cloth | Rainpool Wader, Blossom Gardener, Harvest Warden, spring kinds |
| Farmer's Almanac | Scholar Zombie, Dune Scribe, Mesa Cartographer, autumn kinds |
| Eclipse, Aurora Shard, Meteoric Iron, Pumice, Obsidian Glass | the eclipse, aurora, meteor shower and eruption pools |

The items are drawn in `art/items.py` with the same parts as the mobs that drop them, and exported as vanilla item models for Items' pack: `python art/items.py ../ucucraft-items/src/main/resources/pack --sheet items.png`.

## Creatures with a body of their own

35 creatures are not a vanilla mob in other clothes. They replace a share of the natural spawns in their pool and have their own drops and sounds.

| Creature | Where | How it fights |
|---|---|---|
| Newts (8) | Caves, Blackmere | Stalk unseen in the colour of the ground, throw spears, spit, pull with the tongue. The Mystic heals the others. |
| Tortoises (4) | Glacier, Verdhollow, Geodehaven, caves | Pull into the shell, then roll and bounce |
| Golems (4) | Stormcrown, Geodehaven, eruptions, caves | Throw blocks and shake the ground. Jump over the wave. |
| Sporelings (3) | Westwood, caves | Breathe spores |
| Mimics (4) | Caves, snow, coast, Palehollow | Look like a chest until you come close |
| Snappers (3) | Verdhollow, lush caves, blood moon | Rooted. Snap at four blocks. |
| Antlions (3), the Dune Borer | Dunesea, sandstorms, earthquakes | Dig in and come up under you |
| Wasps (2), imps (2), the Cliff Harpy | Heartland and Verdhollow, events, Stormcrown | Fly. Wasps dive, imps throw fire, the harpy throws feathers. |

## Size and build

No two mobs of a kind are quite the same height. Each one gets a size from a range when it spawns and keeps it. Most are near the middle. The range comes from the land.

| Land | Share of the drawn size | Why |
|---|---|---|
| Glacier, Snowpine, cold snaps, aurora | 100 to 110% | A large body keeps its heat |
| Dunesea, sandstorms, heat waves | 100 to 110% | Tall and lean bodies shed heat |
| Westwood, Silverbirch, Heartland, Aurum, Palehollow | 96 to 108% | Open ground and enough food |
| Stormcrown | 92 to 100% | Thin air and steep ground favour a short, deep-chested body |
| Shiverfjord | 93 to 102% | Cold water feeds larger divers than the warm coast |
| Wreckers, Verdhollow, Blackmere | 86 to 99% | Islands, thick growth and poor soil keep people small |
| Caves | 86 to 100% | Low tunnels |

Spiders and crabs go the other way. Warm damp places grow them up to 118% and frost keeps them down to 82%. The numbers are in `PEOPLE`, `CRAWLERS` and `ONES` in `tools/build_pack.py`.

Hitboxes follow the size. Zombies and skeletons stop at two blocks, so even tall ones fit through a door.

Zombies also come stout, broad or gaunt, and skeletons with heavy or thin bones.

The Boulder Golem leans on one great fist and lifts it high before a quake. The Crystal Golem glides on pointed feet and drives both blades into the ground. The Magma Golem belches sparks and lands on its furnace belly. The Cave Golem folds its long claws over its face at rest. Watch for it to lift both hands before a slam.

## Fuses

Every regional creeper blows up in its own way. The keg of a Powder Monkey swells while the creeper inside does not, the cap of a Puffball balloons, a Leech Creeper runs dry while its leeches fill up, and an Hourglass Creeper turns its glass over. Many change colour in quickening flashes, and 24 of them throw more and more light on their surroundings. The fuse time and the blast are the same as vanilla.

## Special moves

157 mobs have one or two moves beyond the bite or the bow: miners swing the pick down, horned mobs charge, dripstone mobs raise a line of spikes, spiders leap or shoot webs, endermen appear behind you. Each has a sound and a wind-up of at least 0.4 seconds and then rests for several seconds. Two mobs do not start a move on the same player at the same moment. Damage follows the mob's attack strength, so country scaling applies. No move breaks blocks.

Nine heralds carry a banner or a horn. Their call makes monsters within 12 blocks faster and 30% stronger for eight seconds. Affected mobs carry a spark in the herald's colour. Kill the herald first.

Set `special-moves` to false in `config.yml` to turn all moves off.

## Elementals

Nine wind, ice, fire and water spirits float, keep their distance and throw their element. They replace some of the zombies and skeletons in their pool at a low weight. The Simoom belongs to sandstorms and the Dune Zephyr to the Dunesea region.

## Open water

Every 20 seconds each survival or adventure player on an ocean has a 35% chance of an encounter. Creatures arrive 26 to 38 blocks away, usually ahead of the ship, in loaded water that is deep enough. Warm, cold, deep and stormy water each add their own kinds. They circle the ship, leave when no player is near and are not saved with the world. Peaceful difficulty removes those that hunt. The gamerule for natural mob spawning also applies.

| Creature | Behavior |
|---|---|
| Harbor Gull, Squall Petrel | Circle overhead. Petrels dive at sailors in storms. |
| Lantern Whale, Floeback Whale, Isleback Turtle | Harmless. Sailors within 24 blocks get Luck. Whales sometimes breach. |
| Sailwing Manta, Sunscale Flyingfish | Leap beside the ship. |
| Moon Jelly, Stormcap Jelly | Drift and sting swimmers who touch them. |
| Wreckmaw Shark, Frostfin Shark, Gulper Angler | Hunt swimmers. Sharks bite hulls and the angler hangs on to a keel. |
| Tidecoil Serpent | Stalks ships in storms, spits and strikes the rail. |

Another 24 creatures are threats with one trick each. [The bestiary](BESTIARY.md) describes every trick.

| Attacks | Creatures |
|---|---|
| Ships only | Auger Shipworm, Anvilhead Shark, Keelclaw Crab, Powder Urchin, Sargasso Tangler, Mortar Whelk, Rakesaw Sawfish, Maelstrom Nautilus |
| People only | Needle Barracuda, Banded Sea Snake, Drowner Octopus, Volt Eel, Spitting Archerfish, Reef Siren, Thornmane Lionfish, Skipjack Piranha |
| Ships and people | Abyssal Kraken, Reaver Orca, Lancehorn Narwhal, Ridgeneck Plesiosaur, Bastion Snapper, Hollow Figurehead, Stormsail Ray, Cinderback Coelacanth |

About 45% of encounters are threats (`threat-chance`). After one, that player has 60 quiet seconds, and no new threat arrives while five hostile creatures are within 80 blocks. Those that attack both take turns between the hull and the people aboard.

Creatures never damage blocks. They attack a BlockShips vessel only while it is crewed, under way and in deep water. Every blow has a sound and a wind-up first. One hull takes at most one hit in four seconds, and no hit takes it below 35% of its health. Otherwise creatures follow a lane outside the hull and turn away from it. Set `ship-attacks` to `false` to spare ships. Change `sea-encounters` in `config.yml` to adjust or disable them.

## Pirate ships

With BlockShips and DefCoreLib installed, the Black Sails hunt crewed ships in ocean biomes. Each ship with a survival or adventure player aboard has a 4% chance every 20 seconds. Everyone aboard then has 30 quiet minutes. At most two pirate ships are out at once. They need open water between both ships, and never come on peaceful difficulty or with natural mob spawning off.

| Ship | Hull | What she does |
|---|---|---|
| Cutter | 55 | Fast and eager to board. Often hunts in threes |
| Sloop | 90 | Broadsides first, then over the rail |
| Smuggler's lugger | 80 | Stays out of reach and drops fire. The first to leave when hurt |
| Bomb ketch | 110 | Mortar fire from far away |
| Drowned ship | 125 | Rises at night or in fog, boards early and never leaves |
| Hunter xebec | 140 | Rams after a horn call |
| Brig of Captain Blacktide | 170 | Broadsides, then eight boarders |
| Blacktide's galleon | 260 | Two decks of guns and the largest crew |

A fleet has one to three ships. Its strength follows the number of people aboard, the size and health of your ship and the local difficulty. Only one ship boards at a time.

### What a captain decides

Once a second every captain compares both hulls, both crews and the speed of both ships (`Tactics.java`).

- **Board** when your ship is damaged, you stand still, the boarders outnumber you or the duel drags on. Crews with few hands left stay at the guns.
- **Fall back** once, at about half a hull, to patch up to 15% of it for 15 seconds out of range. Stay close and they cannot.
- **Leave** only with a low hull: from about 45% for a lugger to 14% for a galleon. A badly damaged target keeps them in the fight longer, and a lost flagship or many dead make them go sooner. About one crew in five never leaves.
- **Make a last stand** when you are faster than they are. They board, because running leads nowhere. A ship that flees and cannot shake you off turns around too.

An escort that is still sound fights on after its flagship falls.

### The fight

1. **Chase.** Ships appear 56 to 74 blocks away. Outrun them by 130 blocks and they give up.
2. **Guns.** A gunner holds a match to the gun for a second, then fires. A hit takes 8% of your ship's health, and a whole fleet can take at most a quarter of it in ten seconds. Below 35% they aim wide, because they want the cargo.
3. **Boarding.** Grapples slow your ship. They snap if you still get 10 blocks clear.
4. **The leader** stays on the quarterdeck. Cross over and fight, or hold your deck for about half a minute and the leader comes to you.
5. **The prize.** When the leader falls the crew goes overboard and the coffer unlocks. Take the loot, or sneak and click the wheel twice to claim the ship with what is left in it. A claimed ship is an ordinary BlockShips vessel: dock it to rebuild it. With Countries installed your country must have unlocked ship wheels. An unclaimed ship sinks after two minutes.

You can also sink them. A dispensed arrow takes 6 from the hull, a fire charge 10, a trident 8, an arrow from a hand bow 2.5 and a melee hit up to 3. Half of the hoard floats free and the rest is lost.

Pirates never damage blocks and are not saved with the world. Change `pirates` in `config.yml` for the odds, damage and how long they shoot before boarding.

## Animals to ride

They are ordinary Minecraft animals in another body, so everything works as you know it.

| Animal | Works like | Home | Hearts | Good at |
|---|---|---|---|---|
| Verdant Elephant | Donkey | Verdhollow | 30 | Carries a chest, steps over 1.5 blocks |
| Woolly Mammoth | Donkey | Glacier | 35 | Carries a chest, steps over 1.5 blocks |
| Bristleback Warboar | Horse | Westwood | 18 | Tough |
| Sandrunner | Horse | Dunesea | 11 | The fastest |
| Cragleap Ram | Horse | Stormcrown | 14 | Jumps 3.5 blocks, no harm from falls up to 24 |
| Great Salamander | Horse | Caves | 15 | Wide, low and calm underground |
| Isleback Turtle | Nautilus | Sea | 25 | Rides at the surface |
| Sailwing Manta | Nautilus | Sea | 15 | Fast, with a long dash |

- **Tame** a land animal by climbing on until it stops throwing you off. Horse food helps. Feed pufferfish to a turtle or manta.
- **Saddle, chest, armour, lead, name tag, healing and breeding** are the same as for a horse, donkey or nautilus. Two different kinds do not breed.
- Families appear by day in their home land. Salamanders live in caves. An untamed animal leaves when nobody is near.

Change `mounts` in `config.yml` for the odds.

## Regional finds

| Habitat | Supply | Trim (2.5%) | Enchanted book (1%, Mending 0.4%) | Profession scroll |
|---|---|---|---|---|
| Heartland | Lapis lazuli | Spire | Mending | Blacksmith |
| Westwood | Gold nugget | Wild | Swift Sneak | Hunter |
| Silverbirch | Lapis lazuli | Sentry | Swift Sneak | Enchanter |
| Stormcrown | Amethyst shard | Dune | Wind Burst | Warrior, Harpooner |
| Blackmere | Lapis lazuli | Vex | Soul Speed | Thief |
| Glacier | Raw copper | Shaper | Frost Walker | Blacksmith |
| Snowpine | Lapis lazuli | Bolt | Frost Walker | Hunter |
| Shiverfjord | Lapis lazuli | Coast | Frost Walker | Hunter |
| Dunesea | Raw iron | Snout | Soul Speed | Blacksmith |
| Aurum | Raw iron | Rib | Soul Speed | Warrior |
| Verdhollow | Amethyst shard | Wild | Swift Sneak | Hunter |
| Wreckers | Lapis lazuli | Tide | Mending | Thief, Harpooner |
| Palehollow | Gold nugget | Ward | Swift Sneak | Enchanter |
| Geodehaven | Raw iron | Raiser | Wind Burst | Enchanter |

Trims are only for looks. Cave, event, season and sea pools drop trims and books through `item-drops` entries named `"template:<pattern>"` and `"book:<enchantment>"`, and swarms, invasions and pirate coffers carry them in `rewards`. [Every enchantment's sources](../ucucraft-skills/docs/enchantment-sources.md)
