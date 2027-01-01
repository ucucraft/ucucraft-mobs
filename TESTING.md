# Testing and known bugs

This file feeds the repo's GitHub issues. Each `###` entry under **Known bugs** becomes a Bug issue, and each one under **To test** a Testing issue. After adding entries, run `python3 scripts/sync_issues.py <path to this checkout>` from [ucucraft/.github](https://github.com/ucucraft/.github). It opens the missing issues and writes their numbers after the headings. When an issue is closed, remove its entry.

## Known bugs

None known.

## To test

### Encounters in the wild, burning undead and creeper craters

**Kind:** Needs testing · **Environment:** staging server with Countries, Weather and the authored map, real client

Checked on a local flat Paper 26.4 server with a simulated player, without the authored map: 50 forced bands were all of the local or blood moon pool, by day none held a mob that burns, and the endermen among them had no target. With a certain chance per roll no band came in lamp light, with lamps all around, on a claim or one chunk outside it. Strays, bogged and themed zombies and skeletons burned at noon. A themed creeper broke 46 blocks in the wild and none on a claim.

- [ ] Walk across new ground for 20 minutes: a band comes about every 7 minutes, by day too, made of the land's own mobs. In Kharadun no dune or winter mobs come.
- [ ] Stay around one spot off your claims for 20 minutes: bands hardly ever come.
- [ ] On your country's land, one chunk outside it, and beside torches in the wild no band comes.
- [ ] Endermen in a band leave you alone until you look at one or hit it.
- [ ] Strays and bogged burn at noon like zombies and skeletons. Husks, golems, newts and sprites do not.
- [ ] A themed creeper leaves a crater in the wild and none on claimed land.

### Rave crab, new band mobs and band variety in game · #12

**Kind:** Needs testing · **Environment:** staging server with a real client and the new model pack

Checked on a local server without a client: the rave crab and three guests stop and dance, turn on the beat, and wake up when the host dies.

- `/mobs test rave_crab` near crabs: the crabs dance (the `dance` clip), nobody attacks you, and you hear the tune within 32 blocks, on the music slider.
- Kill the rave crab: the music stops and the crabs fight again.
- The 30 new band mobs and the rave crab show with the right models.
- `/mobs swarm` a few times in a row: the server log names a different plan each time, and the mobs differ from the last band.

### Tinsel Creeper fairy lights blinking on fuse · #14

**Kind:** Needs testing · **Environment:** staging server with a real client and the new model pack

The `swell` clip now gives each garland bulb its own bone and a bright twin (glow 15) tucked inside it. The lights chase on and off, quicker and quicker, twinkle in size, and all stay lit for the last tenth. Checked only in the offline renderer.

- `/mobs test tinsel_creeper` in a dark cave, let it fuse: the bulbs blink in turn, glow brighter than the calm bulbs, and no lit twin shows while it is idle or walking.
- The 0.05 s keyframe step does not blur the late, fast chase into a steady glow.

### Several players at once · #4

**Kind:** Needs testing · **Environment:** staging server with three or more real clients

Each model is made of display entities, and light blocks from glowing mobs are sent to each player separately.

- [ ] Clothed mobs look the same to every player, including after one of them relogs
- [ ] Glowing mobs light the area for every viewer, and the light goes away when the mob dies or leaves
- [ ] Tick time with three or more players among 100+ mobs

### Many special moves at once · #5

**Kind:** Needs testing · **Environment:** staging server

157 mobs have special moves, and banner carriers strengthen others nearby.

- [ ] Spawn 30 or more mobs with moves around one player and measure tick time
- [ ] No models stay behind after a large fight (two runs of 60 fights already passed for ordinary deaths)

### Corrected client pack on live · #6

**Kind:** Needs testing · **Environment:** live server, with approval, or a copy

- [ ] A fresh client accepts the pack from `model-pack.url` and sees no pink and black models
- [ ] A player who declines the pack sees vanilla mobs
- [ ] `ucm test check` reports all models after the pack change

### Skipjack piranhas jumping at people

**Kind:** Needs testing · **Environment:** a real client, and a sailing BlockShips hull

Checked on a scratch server against a player on a beach and on a platform over water: no jumps at the beach, and no teleports.

- [ ] A piranha that lands on a moving ship's deck flaps, then jumps over the rail back into the water
- [ ] The jump back looks smooth in the client

### Pirate raids with real players aboard · #7

**Kind:** Needs testing · **Environment:** staging server with BlockShips and two or more real clients

Raids were tested with a scripted player only.

- [ ] `/mobs pirates <ship>` while at sea: the ships chase, fire and board
- [ ] Defending and capturing a ship, and the galleon prize
- [ ] Pirates cleaned up after the raid, after a restart and with `/mobs pirates clear`

### New mobs in real caves and storms over a long session · #8

**Kind:** Needs testing · **Environment:** staging server on the Sundered Sea world, several hours

- [ ] Cave mobs, salamanders and endermen appear in the map's caves at sensible rates
- [ ] Petrel dives and serpent rams happen in a real Weather storm
- [ ] Sandstorm species appear during a sandstorm and fade after it
- [ ] `variant-cap` keeps themed mobs from piling up
- [ ] Seasonal mobs and their drops change with the Weather season

### Mounts · #9

**Kind:** Needs testing · **Environment:** real client

- [ ] `/mobs mounts <animal>` spawns a wild one; taming, saddling and chests use the vanilla behaviour
- [ ] Riding over rough ground and into water, and dismounting, keep the model attached
- [ ] A quick rejoin doesn't leave a mount's model invisible

### War bands in game · #11

**Kind:** Needs testing · **Environment:** real client on the Sundered Sea world, ideally two players

War bands replaced swarms. They ran on a local server with a simulated player, not yet with a real client.

- [ ] `/mobs swarm` sends a band of local mobs, in squads from more than one side, with no chat message
- [ ] Squads arrive out of sight, at least 12 blocks away, and later squads come a few seconds after the first
- [ ] A captain has more health and gives the reward from `captain-reward-table`
- [ ] Leaders make nearby monsters faster and stronger, and menders heal them
- [ ] The 16 new leader and mender mobs show their models
- [ ] Bands in caves come from cave pools, and bands during events use those mobs


### Drops, artifacts and relics in game · #13

**Kind:** Needs testing · **Environment:** real client on the Sundered Sea world with Natural Resources, Countries and Items

The drop tables (`drops.yml`, docs/RELICS.md) ran on the local test server without Natural Resources: species drops, trophies, salvaged gear and stone-tier artifacts dropped, and the daily cap of two artifacts held. The rest needs the real world and a real client.

- [ ] A mob killed in a poor region (Shiverfjord, Marblehold) drops gear and artifacts more often than in Heartland, and Champions there sometimes drop a country relic
- [ ] Floes, Glacier and Mooshroom mobs sometimes drop charcoal, dried kelp or spruce saplings (winter supply)
- [ ] Killing more than 32 mobs in one area within the hour slows the bonus drops, and a mob mostly damaged by others gives no bonus
- [ ] Artifacts show their weapon sprite in hand and in the inventory, with the killer's era tier underneath (iron era: iron sword), and bows show their pool's bow
- [ ] Storied artifacts: the sword's extra experience, the pickaxe's right-click ore hint on stone, the spear's glow, the bow keeping arrows
- [ ] The eight relics show their 3D props in hand, on the ground and in frames, and their 16 px sprites in the inventory

### Cosmetic drops in game · #15

**Kind:** Needs testing · **Environment:** real client on the Sundered Sea world with Items

Each hat and coat rolls on its own (`cosmetic` per tier in `drops.yml`, `everyday-cosmetic` for everyday outfits). Only the unit tests have run the rolls.

- [ ] Killing clothed mobs over a long session drops their own `hat_` and `coat_` pieces, at roughly the tier odds, and never a piece the mob does not wear
- [ ] Everyday outfits (Plaid Zombie and the like) drop their clothes about 1 in 100, and the Straw Hat Skeleton drops the existing straw hat
- [ ] A mob mostly killed by other mobs or the environment drops no cosmetic

### Sea threats with a real crew

**Kind:** Needs testing · **Environment:** staging server with BlockShips and two or more real clients

All 24 ran on a scratch server against a BlockShips vessel and a scripted player. How they look and feel needs people.

- [ ] Each wind-up is easy to see and hear from the helm, and a turn avoids rams, shots and the whirlpool
- [ ] Hitting a Drowner Octopus frees the swimmer, and sneaking holds against a Reef Siren
- [ ] Skipjack Piranhas land on deck and fall back into the sea on ships of different sizes
- [ ] Ships-only creatures leave the crew alone, and people-only creatures leave the hull alone
- [ ] An hour at sea has a fair number of threats for a new crew

### Reworked Abyssal Kraken

**Kind:** Needs testing · **Environment:** staging server with BlockShips, the new model pack and two or more real clients

The kraken has a new model: a mantle and lamp eyes above the water, and eight arms that rise and curl. It also has new clips (`rear` for the slam, `grip` for holding a hull). Its slam now catches the first person it hurts and hauls them over the rail and under for up to four and a half seconds. Wounding it makes it let go in a cloud of ink that blinds swimmers nearby. Checked on a scratch server with a scripted player that cannot move: the slam lands, the haul pulls toward the kraken and down, a wound frees the player with blindness, and nothing errors. Not checked: a real player actually going over the rail, and the hull grip, since the scratch server has no ships.

- [ ] From a deck the kraken reads as a kraken: mantle and eyes above the water, arms rising, the slam towering and crashing at the marked ring
- [ ] Someone caught by a slam goes over the rail into the sea, not into the hull or stuck on the rail, and someone at the wheel is only knocked down
- [ ] A crewmate's hits free a hauled player before they drown, and the ink cloud shows
- [ ] While it holds a hull it faces the ship with its arms over the rail and squeezes every second or so
- [ ] Damage feels fair: unarmoured, one slam took about a quarter of a player's health and each squeeze about a tenth

### Invasions, the War Banner and enchanted books

**Kind:** Needs testing · **Environment:** staging server with Countries, Items and the model pack, two or more real players

Checked on a scratch server on 2027-01-01 with two simulated defenders in a lit town, by day: black sails, insects, stone and tide invasions ran from the warning to the dead warlord (160 mobs, up to 36 alive), nothing appeared on a roof or wall, no block broke and both defenders were paid. No real player has fought one yet.

- [ ] The bar fills, harder mobs come as it does, the warlord comes at the end, and leaving or losing ends it with the right message
- [ ] In a real town mobs come from the streets and fields, not from roofs, and reach the defenders
- [ ] The server keeps 20 TPS with five defenders (60 mobs alive)
- [ ] An invasion of each theme suits the land and is hard but fair for two to five players
- [ ] Defenders get the rewards, and no block of the country is broken
- [ ] A War Banner rallies countrymates, and calling an invasion uses it up
- [ ] Every sunk pirate ship leaves its Mending books, also when the hoard sinks
- [ ] Wasps are easier to hit, and don't get stuck in one-block gaps too often
