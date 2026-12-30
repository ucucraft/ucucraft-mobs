# How to design a mob

A new mob should look like something Mojang forgot to ship. The test is the husk: put it next to a zombie and you know at once that it is related, where it lives and that it is a different animal. This page lists what every mob must have and the steps to add one.

[All current mobs](BESTIARY.md) · [Where they spawn](REGIONAL_VARIANTS.md) · [Build and test commands](README.md)

## Requirements

A mob is finished when every line here is true.

### Idea

- One sentence says what it is, where it lives and what it does to a player. "A powder monkey: a creeper in a gunpowder keg that runs across your deck."
- It belongs to a place or an event. Its materials come from there: peat and lily pads in Blackmere, tarred wood and tarnished gold on a pirate ship.
- The look announces the danger. Something that burns you glows orange. Something that poisons you carries spores.
- No other mob already does this. Check the bestiary first.

### Silhouette

- You can name it from its black outline at 20 blocks. Run the sheet tool small and squint.
- It keeps the proportions of its vanilla body, because the hitbox and the movement stay vanilla. A creature with a body of its own (see below) sets both itself.
- One large shape does the work: a hat, a barrel, antlers, a shell. Add two or three small details and stop.
- It reads from the back and the side too. Players see more backs than fronts.

### Colour and texture

- One texture pixel is one model unit, the same as vanilla. No finer detail, no smooth gradients, no noise.
- Every material is a ramp of four to six colours. Shadows shift towards blue or purple and lights towards yellow.
- Three materials at most cover most of the body. One small accent colour sits near the face or the weapon.
- The light comes from above. Undersides and the lower edge of cloth are darker.
- The face is readable: eyes have the strongest contrast on the body.
- Glow is for eyes, flames, lanterns and magic only. In the dark a glowing part also lights the blocks around the mob. `build.py` works out the level from the size and brightness of the glow and writes it to `roster.txt` as `light=`.
- The body is fully opaque. Alpha is 0 or 255, never between. The vanilla mob underneath is hidden and nothing may rely on it.

### Originality

- All shapes and pixels are drawn by the code in `art/`. Do not copy or trace textures or models from Minecraft, mods or resource packs. Creeper Overhaul is a reference for quality, not a source.

### Model

- The front faces north (-Z), Y is up, 16 units are one block and the feet rest on Y 0. The mob's right hand is +X.
- The head bone is called `hi_head`. The `hi_` prefix makes it follow where the mob looks. Hats and beards hang from that bone.
- Anything that should swing has its own bone with the pivot where it is attached.
- Thin parts do not share a plane with another surface, or they flicker. Leave at least 0.05 units between them.
- Aim for under 60 cubes. A crowd of 35 variants can stand near one player.

### Animation

Every mob needs `idle`, `walk`, `spawn`, `hurt` and `death`. Hunters also need `chase`. `finish()` creates good defaults for the standard bodies.

| Clip | Rule |
|---|---|
| `idle` | Loops. About 4 seconds of breathing, never a frozen pose. |
| `walk` | Loops. Drawn for 0.1 blocks per tick. The plugin speeds it up or slows it down to match the ground. |
| `chase` | Loops. The whole body, legs included, while it runs at a target. Peaceful and sea mobs do not need it. |
| `spawn` | At most 1.7 seconds. How it enters the world. It ends in the pose that `idle` starts with. |
| `hurt` | About 0.3 seconds. |
| `death` | At most 1 second. The server removes a dead mob after 20 ticks. |

These depend on the body.

| Body | Also needs |
|---|---|
| Zombie, drowned | `aggro`, `attack`, `swim` |
| Husk | `aggro`, `attack` |
| Skeleton | `aggro`, `shoot`, `attack` |
| Bogged | `aggro`, `shoot` |
| Stray and elementals | `shoot`, `attack` |
| Creeper | `swell` |
| Spider, silverfish | `attack`. Crabs strike with their claws, not with a body lunge. |
| Enderman | `aggro`, `attack`, `carry` |
| Mooshroom | `graze` |
| Pirate that boards | `leap`, looping. Gunners, boatswains and captains also use `shoot`. |

- A looping clip ends in the pose it starts in. The tests fail on a jump of more than 0.2.
- An attack has a wind-up the player can see, a fast hit and a slower return. The hit lands before the middle of the clip.
- Weight moves first. Hips and body turn before the arm.
- Loose parts such as cloth, chains and tails lag behind the body. Give their bone a `sway` and the idle and walk clips move it for you.
- Arms and legs layer. `aggro`, `carry`, `attack`, `shoot` and `hurt` should move only the parts they need, so the legs keep running under them. All other clips move the whole body.
- Every child of a moving bone needs a key in that clip, or it starts late and a head hangs in the air while the body falls. The exporter adds the missing keys. A test checks it.
- Clips layer by priority: aim 10, chase 12, carry 13, swim 15, hurt 20, strike 30, special move 35, swell and leap 40, spawn 60. **BetterModel plays `death` itself at the lowest priority.** If you add a new clip that can still be running when the mob dies, add its name to the list in `Bodies.death`. Moves are cleared there by themselves. Otherwise it hides the death and leaves a statue.

### Arrival

The spawn style comes from the body and the pool. Choose another with `spawn=` in `roster.txt`. The clips are in `art/arrivals.py`, the dust and sounds in `Arrivals.java`. A mob cannot move, attack or be hurt until it has arrived.

| Style | Used by |
|---|---|
| `dig`, `sprout`, `slither` | Zombies and husks, creepers, and salamanders, out of the ground |
| `gather` | Skeletons, bone by bone with the skull last |
| `thread`, `burst` | Spiders on a thread, crabs and trapdoor hunters from below |
| `warp` | Endermen, also after each teleport |
| `whirl`, `tide`, `swirl` | Desert mobs, drowned and elementals |
| `shade`, `drift`, `crash` | Eclipse, aurora and meteor mobs |
| `vault`, `surface`, `bloom`, `swoop` | Pirates and sea life |

### Build and size

`build=` in `roster.txt` picks `stout`, `broad` or `gaunt` for a zombie body and `heavy` or `thin` for a skeleton, and `plain` keeps the ordinary one. Without it `physique` in `tools/build_pack.py` chooses by trait and land. Draw the mob in ordinary proportions. `art/builds.py` reshapes torso and limbs afterwards and moves clothes and tools along.

Size comes from the land as well. Use `size=0.9-1.05` to set a range yourself. Endermen must stay under 1.07, because the hidden body has to fit under three blocks.

### Fuses

A new creeper needs an entry in `art/fuses.py`, or it swells like the vanilla one, which only everyday creepers may do. Ask which part of it would burst and let only that part grow.

- `grow` swells named cubes, `beat` pumps them, `split` gives them a bone of their own to turn or move.
- `flash` blinks in another colour. It is a second skin hidden just inside the first, so use it on solid unrotated cubes.
- `flare=15` in the roster is the light level at the end of the fuse.
- The clip is 1.5 seconds, the same as the vanilla fuse.

### Behaviour

- One trait, from the table below. One readable effect is better than three.
- Stats stay near the vanilla body. Country and gear scaling come on top.
- No block damage, except from creeper bursts. Those break blocks as in vanilla unless `creeper-block-damage` is false.
- A special move is announced by a sound and a pose at least 8 ticks before it lands. A player who watches can step aside, jump or raise a shield.
- Mobs with the same body should not all fight alike. The move follows from what the mob carries or is made of.

### Special moves

Add them with `move=slam,guard` in `roster.txt`. `Moves.java` runs them, `Move.java` holds range and timing, and `art/moves.py` draws a wind-up for every body. The moment of impact is `lands` in `MOVES` in `tools/build_pack.py`, and a test compares it with the Java table. Pirates, sea life and everyday mobs have none.

| Move | For | What the player can do |
|---|---|---|
| `slam` | Picks, hammers and heavy tools | Step back or to the side |
| `lunge`, `spikes` | Spears and fangs, dripstone, ice and cactus | Step to the side. The line is marked before it hits |
| `charge`, `roll` | Horned mobs, shells | Step aside. A mob that charges into a wall is stunned |
| `pounce`, `dive` | Spiders and chests, fliers | Keep moving |
| `spin`, `breath` | Loose arms, kilns and spores | Back off |
| `quake` | Golems | Jump over the wave |
| `hurl`, `bomb` | Strong arms, blasting gear | Leave the red circle |
| `spit`, `volley`, `web`, `hook` | Ranged mobs | Cover or a shield |
| `guard` | Shells and claws | Hit from behind |
| `burrow`, `blink` | Diggers, endermen | Leave the boiling ground, turn around |
| `roar` | Beasts of the dark | Stay out of 7 blocks |
| `rally`, `mend` | Banners, horns and mystics | Kill the herald first |
| `hide` | Newts and mimics | Look twice at a lone chest |

A new move needs an entry in `MOVES`, one in `Move`, a drawing in `art/moves.py` for each body that uses it and its effect in `Moves.java`. A move that lasts also has a looping clip with `_on` after its name.

### Bodies of their own

Newts, tortoises, golems, sporelings, mimics, snappers, antlions, borers, wasps, imps and harpies do not follow a vanilla mob. They are drawn in `art/beasts.py`, `art/beasts2.py` and `art/golems.py`. A hidden zombie, husk or silverfish only lends targeting and a hitbox. `Kin.java` sets size, movement, sounds and drops, and `KIN` in `tools/build_pack.py` sets health, speed and damage.

Each golem has its own rig and clips. Keep `body`, `hi_head`, `arm_r`, `arm_l`, `leg_r` and `leg_l` for the gather arrival. Draw its special moves under its own kind in `art/moves.py`. Check the frame when the wave starts. A knuckle, a blade tip and a furnace belly all have to reach the ground.

- Give it `role=newt from=zombie,drowned` in the roster. `from` lists the natural spawns it can replace.
- A flier has gravity off and `Moves.fly` steers it. A snapper is rooted.
- Take the idea of a creature from elsewhere if you like, never its drawing.

### Hidden vanilla bodies

The client still draws some parts of an invisible mob, so the choice of body matters.

| Body | Catch |
|---|---|
| Spider | Its eyes glow through. The head must be a solid box around them. A test checks this. While it arrives the hidden body is tiny. Never resize a hidden body at once, because the model rides on it and would sink for a moment. |
| Enderman | Its eyes glow through too. The solid `maw` inside the head hides them, so the head bone stays still and only `skull` lifts in a scream. A test checks every clip. |
| Silverfish | Has no glowing eyes. Use it for crabs, rats and other low creatures. Scaled to 2.4. |
| Stray | Used for elementals. Its arrows become a thrown item, set in `Throws.java`. |
| Dolphin, cod, turtle, parrot | For sea life. Their AI is off and `Voyages.java` steers them. |
| Any undead | Burns in daylight unless `PreventSunburn` is true in the generated YAML. Only husks, sandstorm mobs, the Black Sails and creatures of their own kind (golems, newts, sprites) have it. |

## Steps

### 1. Add it to the roster

Add a line to [roster.txt](roster.txt) under the right pool.

```
[blackmere 504c32 819345 c4f397 blackmere]
zombie hood sturdy Peat Cutter
```

The line is body, headdress, trait, name. Names use letters and spaces only. The slug is the name in lower case with underscores, and the in-game ID is `sea_` plus the slug. The headdress word is a note for the artist.

The pool header holds three colours and the regions. `*` marks an event, `~` open water, `^` a cave biome and `-` mobs that only an encounter spawns. `^any` is every cave, `^deep` is below Y 0 and `+any` holds ordinary mobs in other clothes. Options go after a bar: `| role=elemental from=zombie,skeleton weight=1`. The default weight is 4. An everyday mob uses the trait `plain` and keeps its vanilla strength and drops.

| Trait | Effect |
|---|---|
| `scout` | Sees players from 36 blocks |
| `swift`, `bulky`, `sturdy` | Faster and lighter, slower and tougher, resists knockback |
| `slow`, `root` | Slowness, or a one-second stop |
| `mark`, `hush`, `dust` | Glowing, darkness, blindness |
| `frost`, `ember`, `spore`, `drain` | Chill, fire, poison, weakness |
| `gust` | Pushes away |
| `gentle`, `calm`, `fortune` | Harmless. Fortune also gives Luck to sailors |
| `plain` | None. For everyday mobs |

A sea creature also needs a health and damage pair in `SEA` in `tools/build_pack.py`, and a row in `SeaLife.java` for its mood, size, speed, depth and loot. If it attacks, the row also names a `Siege` (what it does to a hull, run by `ShipAttacks.java`), a `Trick` (what it does to a person, run by `SeaTricks.java`) or both. Add a line to `HUNTS` in `tools/build_pack.py` too, which tells players whom it attacks and how to answer it.

### 2. Draw it

Add a function to one of the `art/mobs_*.py` files. The name must match the roster. This is the whole Peat Cutter.

```python
@mob('Peat Cutter', arm_r=28)
def _(m):
    zombie(m, M('#7c8a52', accent=PEAT, density=.16), M('#6a5a3a', 'cloth'), M('#453a28', 'cloth'), shoe=PEAT, sleeve=7, glow='#d8f08a', pupil='#f4ffc8')
    hood(m, M('#5a6138', 'cloth'), 8, peak=True); mantle(m, M('#5a6138', 'cloth'), 5)
    boots(m, PEAT, 5)
    for i, (x, y, z) in enumerate(((0, 13, 4.2), (.6, 16, 4.5), (-.4, 19, 4.1))):
        block(m, 'body', (x, y, z), (8, 3, 4), PEAT, name='turf')
        if i == 2:
            tuft(m, 'body', (x, 22, z), REED, 8, 5, 10)
    straps(m, ROPE, cross=True)
    # Slane: the long cutting spade.
    block(m, 'arm_r', (6, 12, -3), (1, 1, 14), OAK, name='shaft', edge=0); block(m, 'arm_r', (6, 11.5, -11.5), (3, 1, 5), DARKIRON, name='blade', edge=0)
```

`kit.py` has the shared materials and `paint.py` the textures they use, such as `cloth`, `bark` or `metal`. `rigs.py`, `creatures.py` and `bodies.py` have the bodies. `parts.py` has hats, hoods, tools, plants and growths. `block` adds a single cube to a bone. Keywords in `@mob(...)` change the animation. Here `arm_r=28` lowers the arm that carries the spade. Others are `lean`, `cycle`, `blade` and `leap`. They are read in `finish()`.

### 3. Look at it

```sh
cd art
$ART_PYTHON sheet.py out.png peat_cutter --turn
$ART_PYTHON sheet.py out.png peat_cutter --pose idle:0,walk:.25,attack:.2,attack:.35,death:.9
$ART_PYTHON sheet.py out.png mobs_a
```

Check the turnaround, then every clip, then the whole file side by side. A mob that looks fine alone can be a twin of its neighbour. Expect three or four rounds.

### 4. Check it

Update the mob counts in `tools/test_content.py`, `RosterTest.java` and `ShowcaseTest.java`, then run the following commands from the repository root.

```sh
$ART_PYTHON art/build.py
cp build/sea/BESTIARY.md .
sh gradlew build
```

The tests check the required clips, loop ends, clip lengths, opaque textures, texture bounds, distinct textures, legs that move in `walk` and `chase`, spawn clips that end at rest, and spider and enderman eyes. Run the strict parser from the README too. BetterModel accepts less than Blockbench does.

### 5. Play with it

Install it on a test server and use the real client. A render does not show timing, size or sound.

- `/mobs test sea_peat_cutter` to walk around it. Then `/mobs test act attack` and each other clip.
- `/mobs test live` to fight it. Watch the feet while it walks, the wind-up before it hits and the fall when it dies.
- Look for parts of the vanilla mob, flickering surfaces and a head that turns the wrong way.
- Watch it arrive and then chase something.
- See it at dawn, at night and in rain, among the mobs it will spawn with.

### 6. Ship it

The plugin, `sea.yml`, the models and the client pack go out together. A model change always means a new pack file name and a new SHA-1, or players keep the old pack and see broken mobs.

## Common mistakes

| Symptom | Cause |
|---|---|
| Two bodies on one mob | `Model` is missing from the YAML. It must be present and empty: `Model: ''`. The generator does this. |
| Statue left after a kill | A clip is missing from the list in `Bodies.death`. |
| Legs freeze while it aims or attacks | The clip moves the legs, or a new partial clip is missing from `PARTIAL` in `Bodies.java`. |
| Feet slide | The walk was drawn for another speed, or a mob on a ship is not reported through `carried`. |
| Face is one flat colour | The eye and face letters in the face drawing use the same colour. |
| Hook or chain sinks into the ground | The part is longer than the arm's height in the `attack` or `shoot` pose. Check poses, not only idle. |
| Mob looks fine, players see a zombie | The client pack is old or `model-pack.url` is not set. |
