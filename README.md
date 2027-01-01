# UCUCraft Mobs

[Browse the 444 mobs](BESTIARY.md) · [Spawn rules and drops](REGIONAL_VARIANTS.md) · [Design a mob](MOB_DESIGN.md)

Targets Paper 26.4 build 61 and Java 25. BetterMob manages the native Minecraft mobs. UCUCraft puts a full animated BetterModel body over each one, hides the vanilla body, selects pools, applies combat traits, steers sea creatures, sends pirate ships, scales difficulty and sends war bands.

**War bands.** Players out in the wild may meet a band of the land's own mobs, by day or night, with no message. It is likely for players on new ground (about one band in 7 minutes) and rare for those who stay where they were (about one in 50). `events.swarm.chance` sets both. A band never comes to country land or the chunk around it, nor to a place lit by torches, lamps or lava. A band follows one of thirteen plans (war band, ambush, pack, siege, skirmish, raid, waves, pincer, stalkers, snipers, horde, juggernaut, blitz) and comes in squads from different sides. A squad may come from a running event or from a land within 320 blocks (`neighbour-share`). Leaders and menders are always the land's own. By day only mobs that stand the sun come. Endermen come along but attack only those who look at them or hit them. The last kinds each player met (`memory`) and their last plan are left out when there is a choice, so the next band looks different. Every land has two band mobs of its own besides its leader and mender.

**Invasions.** Very rarely (`events.invasion`: 0.8% every 10 minutes for a country with two citizens at home, and at most once in 72 hours) an army marches on a country's own land. There are seven: frost, black sails, insects, ember, stone, tide and blood, each made of that theme's mobs. The country is warned for a minute, then the army comes squad after squad from every side until enough of it is dead: 80 mobs plus 40 for each defender (`army`), with a few dozen alive at once (`alive`). The bar shows how much of it is beaten. The more are dead the harder the next ones are, both in kind (`ranks`) and in health and damage (`growth`). Then the warlord comes, and killing it wins. After half an hour, or two minutes with nobody home, the army leaves undefeated. Nobody's blocks are broken, and invaders don't burn by day. Like war bands they appear on the ground only, never on roofs, walls or bridges, and in the dark where there is any. Everyone who defended is paid the `invasion` rewards and those of the theme, about one custom item in all. Each kill rolls the small `invasion-mob` table. A country has to be in the Foundry Age or later (`min-era`). The War Banner, a craft from UCUCraft Items, rallies countrymates with a right-click, and sneaking at home it calls an invasion and is used up.

**The rave crab.** Now and then (`rave.chance`) a Rave Crab turns up beside a crab that has just spawned, with a few guest crabs. Crabs within 16 blocks stop fighting, stand still and dance, and players nearby hear a note block song on the music slider (a 20-block note block sequence, looping). When the rave crab dies the crabs go back to normal. To play a song of your own, put a Note Block Studio file (`.nbs`) in `plugins/UcucraftMobs/`, set `rave.song` to its name (for example `music/rave.nbs`) and run `/mobs reload`. Only the 16 vanilla instruments are heard.

## Visual design

Every mob starts from the proportions of its vanilla counterpart and gets its own opaque, hand-shaded texture, in the way a husk differs from a zombie. Regional materials, headwear, tools and growths then change the outline. The [Creeper Overhaul gallery](https://modrinth.com/mod/creeper-overhaul/gallery) was the quality reference. All geometry and pixels here are original and drawn by the code in [art](art). No mod or Minecraft assets are included.

| File | Contents |
|---|---|
| `art/paint.py`, `art/kit.py`, `art/parts.py` | Palettes, materials, shading and reusable props |
| `art/rigs.py`, `art/creatures.py` | Skeletons and animations for land mobs, elementals and sea life |
| `art/bodies.py` | Crab, enderman and salamander |
| `art/beasts.py`, `art/beasts2.py` | 12 bodies that follow no vanilla mob |
| `art/moves.py`, `art/poses.py` | Special moves for every body |
| `art/arrivals.py` | Spawn and chase clips |
| `art/mobs_a.py` to `art/mobs_j.py` | One function per mob |
| `art/sheet.py` | Contact sheets for checking models without the game |
| `art/inventory.py` | 16×16 sprites for drops, farming, weather, equipment and fishing gear. Run `python art/inventory.py inventory.png` to review the sheet. |
| `art/materials.py` | Mob drop registrations and 3D reference models |
| `art/guide.html` | Template for the interactive field guide |
| `art/items.py`, `art/farm.py` | Season and weather items, crops at four stages, seeds, harvests and dishes (exported into the UcucraftItems pack) |
| `art/wiki.py`, `art/wiki/` | The model pages of the UCUCraft wiki at https://ucucraft.github.io: a Markdown page per creature, ship and item, thumbnails, model files and the 3D viewer (`art/wiki/models.js`, `models.css`) |
| `art/gadgets.py` | The tools, Border Stone and Path Charter of UCUCraft Items. Run it after `items.py`, which rewrites `files.txt` |
| `art/icons.py` | The pictures of `/bestiary`, two sizes for each mob |
| `art/worn.py` | The wardrobe hats and coats for the wiki, read from the Items pack and worn by a mannequin |

Clips are spawn, idle, walk, chase, aggro, carry, swim, attack, shoot, swell, leap, graze, hurt and death, where they apply, and one or two for each special move. Walk speed follows real ground speed. BetterModel plays the death clip and then removes the model. `Bodies.death` must clear every other clip first, because a clip with higher priority would hide it and leave the model standing.

Mobs with lanterns, flames or crystals light up their surroundings. Each player with the pack is sent invisible light blocks that follow the mob. The world itself does not change, so light levels for spawning stay the same. Set `mob-light` to false to turn this off.

A player who has not loaded the client pack sees the vanilla mob. This needs `model-pack.url` to be set, because it is how the plugin knows that a pack exists.

### Hidden mobs

The client still draws some parts of an invisible mob, so a few species stand in for others.

- Spiders are scaled to 0.86 of their model so their glowing eyes sit inside the new head.
- Endermen are scaled to 0.96 of it for the same reason.
- Crabs replace spiders but run on a silverfish, which has no glowing eyes.
- Elementals run on a stray. Its arrows become thrown sand, ice, embers and so on.
- Salamanders, the Bilge Rat and the hermit crabs also run on a silverfish.
- Newts and golems run on a zombie, borers, harpies, imps and snappers on a husk, and the other creatures with a body of their own on a silverfish. `Kin.java` has the list.
- Sea creatures run on a dolphin, cod, turtle or parrot with its AI off. `Voyages.java` steers them.

## Build

Use Python 3.10+ and JDK 25. Drawing the models also needs numpy and Pillow. From this checkout run the following commands.

```sh
python3 -m venv build/art-python && build/art-python/bin/pip install -r art/requirements.txt
export ART_PYTHON="$PWD/build/art-python/bin/python"
sh tools/build_engines.sh
sh gradlew build
python3 tools/test_content.py
```

The engine script checks out [BetterMob d92cdd6](https://github.com/HyperGaming99/bettermob/tree/d92cdd670c5302db770e5b4f011e904461d143a9) and [BetterModel ca61b8c](https://github.com/toxicity188/BetterModel/tree/ca61b8c3110fac7d2ac5526072e5c02e1dc8b978) under `build/upstream`. The included patch is what makes mounts rideable: a client steers an animal only when it sees the saddle and its rider is the first passenger, and stock BetterModel lists its own displays first. Never install a stock BetterModel jar. Port the patch to the new version first. It also drops the cached camera of a player who rejoins. Gradle resolves JDK 21 for older Paper remappers. The BetterMob compiler targets Java 21 using JDK 25. Keep the resulting two jars in `libs/`. The project uses sibling Countries, Weather and Natural Resources builds or the matching compile-only jars named in [build.gradle.kts](build.gradle.kts). Pirate ships also need `BlockShips-0.0.19-ucucraft.1.jar` and `defCoreLib-0.5.0.jar` in `libs/` to compile. On the server both are optional. Without them no pirate ships sail and everything else works.

To verify geometry, head rotation tags and required clips in BetterModel's strict parser with a stub platform, run this after building both repositories.

```sh
root=$PWD
(cd build/upstream/BetterModel && sh gradlew --no-configuration-cache -I "$root/tools/check.gradle" -PseaRoot="$root" :bettermodel-api:verifySea)
```

## Install on a staging server

1. With Paper stopped, back up existing plugin data. Install `libs/bettermob-1.3.0.jar`, `libs/bettermodel-3.10.0-paper.jar` and `build/libs/ucucraft-mobs-0.9.0.jar` in `plugins/`. Replace any older UCUCraft Mobs jar. MythicMobs is no longer required. Other plugins may still depend on it.
2. Extract `build/sea/sea-content.zip` **inside** `plugins/`. This provides `BetterMob/mobs/sea.yml`, `BetterModel/models/sea_*.bbmodel` and the `/bestiary` pictures in `UcucraftMobs/bestiary`. BetterModel puts the pictures in its client pack when it builds it. Install Weather for local events and seasons, Natural Resources for the authored map, Countries for the era metric and Items for the Christmas hat.
3. Start Paper. Check model loading and run `/bmob validate`. Distribute BetterModel's generated client pack (default `plugins/BetterModel/build.zip`) alongside the existing Items and Weather packs. The server content archive contains editable model sources and YAML. Clients need the generated resource pack.
4. Check `/bmob spawn sea_thistle_creeper`, `/bmob spawn sea_corona_witness` and `/bmob spawn sea_orbit_weaver` on a test world. Verify movement, despawning, normal loot, and model restoration after unloading a chunk. Run `/climate event start sandstorm` and compare players inside and outside its radius. Test eclipse mobs at totality. The blood moon fallback is active at full time 589000 with the defaults.
5. Existing `config.yml` and `variants.yml` files are preserved. Set new chances and the calendar interval as needed. The old mask rows and swarm level are unused. The four stock encounter IDs still work. Port any additional custom encounter IDs to BetterMob before switching. Previously saved mask mobs retain their loot tags and lose their cosmetic helmets.

## Authoring

Edit [roster.txt](roster.txt) for traits, weights and spawn pools. An asterisk marks an event pool (the pools named `spring`, `summer`, `autumn` and `winter` follow Weather's calendar instead), a tilde marks open water, a caret marks caves, `+any` marks everyday clothes, and a dash marks encounter-only definitions. Add a drawing function with the same slug in `art/`. [MOB_DESIGN.md](MOB_DESIGN.md) has the requirements and the steps. [variants.yml](src/main/resources/variants.yml) controls biome fallbacks and regional finds.

Pirate ships are drawn in [ships/sloop.txt](src/main/resources/ships/sloop.txt) and `ships/brig.txt` as stretched blocks, invisible colliders, guns and crew stations. The header of the sloop explains the format. A copy in `plugins/UcucraftMobs/ships/` overrides the bundled drawing and is read again for every raid, so a ship can be changed without a restart.

`$ART_PYTHON art/build.py` redraws everything into `build/sea`, including `field-guide.html`. Copy `build/sea/BESTIARY.md` here and rebuild the plugin. The guide shows the real models, textures and clips and works offline.

The [UCUCraft wiki](https://ucucraft.github.io) shows the same models online, with the items as well. The [ucucraft.github.io](https://github.com/ucucraft/ucucraft.github.io) workflow runs `art/wiki.py` against this repo, ucucraft-items, ucucraft-weather and ucucraft-farming. It checks hourly and rebuilds when one of them has moved. To publish at once after pushing a model change, run `gh workflow run wiki.yml -R ucucraft/ucucraft.github.io`. The site is built with [Zensical](https://zensical.org): its design, menu and hand-written pages live in the ucucraft.github.io repo, and `art/wiki.py` adds the generated pages to them. To preview locally, with that repo checked out next to this one:

```sh
$ART_PYTHON art/wiki.py --site ../ucucraft.github.io --out /tmp/wiki
cd /tmp/wiki && $ART_PYTHON -m zensical serve   # or zensical build, then open site/index.html
```

`$ART_PYTHON art/cosmetics.py ../ucucraft-items/src/main/resources` cuts the hats and coats the mobs wear (docs/DROPS.md, Appendix B) out of their models and writes them, with `cosmetics.yml`, into the Items pack. Add `--sheet review.png` for a contact sheet. Rerun it after changing a clothed mob's model, then rebuild Items.

The generated YAML leaves `Model` explicitly empty. Omitting it defaults to the mob ID and BetterMob then attaches a second body. Deploy the plugin, YAML, models and new client pack together.

### Skin research and import

[Tschipcraft's More Mobs](https://github.com/Tschipcraft/more_mobs/tree/99d37989006c9cfed3f3bf0efb113e3ca6d6b540) uses texture properties on player heads. Scanning all function trees and deduplicating by texture hash found 89 skins. They comprise 27 skeletons, 16 zombies, 14 drowned, 13 wither skeletons, seven husks, three strays, three evokers, two piglins, two pillagers and two vindicators. The source comments link to Minecraft Heads where available. The [pack license](https://github.com/Tschipcraft/more_mobs/blob/99d37989006c9cfed3f3bf0efb113e3ca6d6b540/LICENSE) calls for permission for reuse in another project. No third-party skin pixels are bundled.

```sh
python3 tools/skins.py /path/to/more_mobs build/skin-index.csv
python3 tools/skins.py /path/to/more_mobs /path/to/authorized-pngs build/profile-models.zip
```

The first command indexes the function path, source credit and texture URL, without downloading any skins. The second takes supplied 64×64 PNGs named by texture hash and makes separate models with inner and outer head layers. It requires the full set and leaves live pools untouched.

## Testing in game

Operators, or players with `ucucraft.mobs.admin.test`, can stand on flat ground and use `/mobs test`. Each tester gets one temporary mob at a time.

| Command | Action |
|---|---|
| `/mobs test auto` | Show all 347 in order for six seconds each. Stay facing an open spot. |
| `/mobs test 87` | Jump to a number from 1 to 347. |
| `/mobs test sea_totality_creeper` | View an ID directly. Use Tab for suggestions. |
| `/mobs test next` or `/mobs test prev` | Step through the current models or heads. |
| `/mobs test live` | Replace the current model with an active version seven blocks ahead. Use an isolated test area. |
| `/mobs test skin 1` | Browse 89 head references using vanilla player profiles on invisible stands. Clients fetch the textures from Mojang. |
| `/mobs test act attack` | Play one clip on your exhibit. Use Tab for the clips. |
| `/mobs test clear` | Stop the cycle and remove your exhibit. |
| `/mobs test check` | Count loaded definitions with available models. Works from console. |
| `mobs test verify` | Empty server console only. Briefly spawn and remove one test mob per tick above world spawn. Check the server log for the visibility result. |
| `/mobs test pack` | Request the configured client pack again. |
| `/mobs pirates <ship or fleet>` | Call pirates while you stand on or sit in a BlockShips vessel at sea. Tab lists the names. |
| `/mobs mounts <animal>` | Spawn a wild animal to ride. `tame`, `saddle` and `chest` act on the nearest one, `clear` removes wild ones. |
| `/mobs pirates info` or `/mobs pirates clear` | List or remove pirate ships. Both work from console. |

Single previews expire after two minutes. Leaving or changing worlds clears your test. Test mobs cannot drop loot or roll difficulty companions. Live mobs can damage players. The 89 player heads are preview-only, separate from the 347 models.

To send the BetterModel pack on join, publish the generated client ZIP and set `model-pack.url` and `model-pack.sha1` in UcucraftMobs/config.yml. Run `/mobs reload` after updating them. Use a new URL and SHA-1 whenever the generated pack changes.

## Commands

`/bestiary` (or `/бестіарій`) is for everyone. It lists every mob in nine tabs. A mob the player has met shows its picture, name, drops with their base chance and home, and a click opens its page. The rest are black shapes. Seeing a mob within 28 blocks or trading blows with it counts as meeting it, and the first look also counts kills BetterMob has on record. Mimics and antlions only count once they fight. Progress is kept on the player. `/bestiary all` shows everything to players with `ucucraft.mobs.admin.test`. Salvaged armour and relics, which any fighter can drop, are not listed.

`/mobs` is admin only. With no arguments it shows the help.

| Command | Effect |
|---|---|
| `/mobs help` | List the commands |
| `/mobs info` | Local difficulty, tier and your score where you stand |
| `/mobs swarm` | Send a war band to your group of players |
| `/mobs invasion [theme]` | Send an invasion to the country whose land you stand on |
| `/mobs test …`, `/mobs pirates …`, `/mobs mounts …` | Test tools, see [Testing in game](#testing-in-game) |
| `/mobs reload` | Reload the configuration and language |

## Permissions

| Permission | Default | Grants |
|---|---|---|
| `ucucraft.mobs.admin` | op | Every `/mobs` command (parent of the nodes below) |
| `ucucraft.mobs.admin.info` | op | `/mobs info` |
| `ucucraft.mobs.admin.swarm` | op | `/mobs swarm`, `/mobs invasion` |
| `ucucraft.mobs.admin.test` | op | `/mobs test`, `/mobs pirates`, `/mobs mounts` |
| `ucucraft.mobs.admin.reload` | op | `/mobs reload` |

## Messages

Chat messages use the `[Mobs]` prefix in red (`[Моби]` in Ukrainian); pirate news is broadcast in chat. War bands arrive without a message. A pirate raid shows a boss bar to players near it, which the [plugin conventions](https://github.com/ucucraft/ucucraft-map/blob/main/CONVENTIONS.md) reserve for raids. The model showcase under `/mobs test` prints English-only diagnostics, the conventions' exception for admin tools. `lang/en.yml` and `lang/uk.yml` hold the rest; pick one with `language` in `config.yml`. New keys are added to an existing file on startup and edited values are kept.
