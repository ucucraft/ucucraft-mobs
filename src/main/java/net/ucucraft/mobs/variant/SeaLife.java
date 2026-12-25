package net.ucucraft.mobs.variant;

import java.util.Locale;

/** How each creature moves, how large it is drawn and what it leaves behind. Distances are in blocks. */
enum SeaLife {
    MOON_JELLY(Mood.DRIFT, .9f, 3, .05, 2.5, 8, 5, 3, 6, "entity.squid.ambient", "SLIME_BALL", .5),
    STORMCAP_JELLY(Mood.DRIFT, 1.2f, 4, .06, 2, 9, 6, 2, 3, "entity.squid.ambient", "SLIME_BALL", .8),
    SAILWING_MANTA(Mood.CRUISE, 2f, 3, .24, 3, 13, 5, 1, 2, "entity.dolphin.swim", "PRISMARINE_SHARD", .5),
    SUNSCALE_FLYINGFISH(Mood.CRUISE, .5f, 1.2, .38, .8, 9, 3, 4, 7, "entity.fish.swim", "COD", 1),
    LANTERN_WHALE(Mood.CRUISE, 2.3f, 4.2, .2, 4.5, 24, 14, 1, 1, "entity.dolphin.ambient_water", "KELP", .5, Siege.NUDGE, Trick.NONE),
    FLOEBACK_WHALE(Mood.CRUISE, 2.3f, 4.2, .18, 4.5, 24, 14, 1, 1, "entity.dolphin.ambient_water", "KELP", .5, Siege.NUDGE, Trick.NONE),
    ISLEBACK_TURTLE(Mood.CRUISE, 2f, 2.6, .12, .9, 16, 5, 1, 1, "entity.turtle.swim", "SEAGRASS", 1),
    WRECKMAW_SHARK(Mood.HUNT, 1.15f, 1.8, .34, .9, 11, 5, 1, 2, "entity.dolphin.swim", "PRISMARINE_SHARD", .9, Siege.BITE, Trick.NONE),
    FROSTFIN_SHARK(Mood.HUNT, 1.15f, 1.8, .34, .9, 11, 5, 1, 2, "entity.dolphin.swim", "PRISMARINE_SHARD", .9, Siege.BITE, Trick.NONE),
    GULPER_ANGLER(Mood.HUNT, 1.3f, 2, .24, 7, 12, 12, 1, 1, "entity.guardian.ambient", "GLOW_INK_SAC", 1, Siege.LATCH, Trick.NONE),
    TIDECOIL_SERPENT(Mood.STALK, 1.35f, 2.6, .34, .8, 10, 8, 1, 1, "entity.elder_guardian.ambient", "PRISMARINE_CRYSTALS", 1, Siege.COIL, Trick.NONE),
    HARBOR_GULL(Mood.SOAR, .55f, .9, .34, -9, 12, 1, 3, 5, "entity.parrot.ambient", "FEATHER", .6),
    SQUALL_PETREL(Mood.SWOOP, .7f, 1.2, .46, -8, 12, 1, 2, 3, "entity.parrot.imitate.phantom", "FEATHER", 1),
    /** Comes with a pirate ship, never alone. */
    PLUNDER_MACAW(Mood.SWOOP, .8f, 1, .42, -7, 10, 1, 1, 1, "entity.parrot.ambient", "GOLD_NUGGET", 1),

    // Against ships. Swimmers and sailors are safe from these.
    AUGER_SHIPWORM(Mood.SIEGE, 1, 1.5, .34, 5, 12, 10, 1, 2, "entity.silverfish.ambient", "STICK", 1, Siege.BORE, Trick.NONE),
    ANVILHEAD_SHARK(Mood.SIEGE, 1.3f, 2, .34, 1.2, 16, 8, 1, 1, "entity.dolphin.swim", "IRON_NUGGET", 1, Siege.RAM, Trick.NONE),
    KEELCLAW_CRAB(Mood.SIEGE, 1.1f, 2, .32, 5, 12, 10, 1, 1, "entity.turtle.shamble", "IRON_NUGGET", 1, Siege.CLAMP, Trick.NONE),
    POWDER_URCHIN(Mood.SIEGE, .9f, 2.2, .09, .7, 3, 5, 3, 5, "entity.puffer_fish.flop", "GUNPOWDER", .7, Siege.MINE, Trick.NONE),
    SARGASSO_TANGLER(Mood.SIEGE, 1.4f, 2.2, .3, .7, 12, 6, 1, 2, "block.wet_grass.step", "KELP", 1, Siege.SNARE, Trick.NONE),
    MORTAR_WHELK(Mood.SIEGE, 1.2f, 2.2, .16, .7, 16, 6, 1, 1, "entity.turtle.ambient_land", "PRISMARINE_SHARD", 1, Siege.LOB, Trick.NONE),
    RAKESAW_SAWFISH(Mood.SIEGE, 1.2f, 1.7, .36, 1, 12, 6, 1, 2, "entity.dolphin.swim", "IRON_NUGGET", 1, Siege.RAKE, Trick.NONE),
    MAELSTROM_NAUTILUS(Mood.SIEGE, 1.3f, 2.2, .24, 6, 12, 12, 1, 1, "entity.squid.ambient", "PRISMARINE_CRYSTALS", .9, Siege.WHIRL, Trick.NONE),

    // Against sailors and swimmers. A hull means nothing to these.
    NEEDLE_BARRACUDA(Mood.HUNT, .9f, 1.2, .46, 1, 12, 4, 3, 5, "entity.fish.swim", "COD", .6, Siege.NONE, Trick.NONE),
    BANDED_SEA_SNAKE(Mood.HUNT, .9f, 2.2, .3, 1.2, 8, 3, 1, 3, "entity.silverfish.step", "STRING", .8, Siege.NONE, Trick.NONE),
    DROWNER_OCTOPUS(Mood.PROWL, 1.1f, 1.8, .28, 4, 9, 6, 1, 1, "entity.squid.ambient", "INK_SAC", 1, Siege.NONE, Trick.GRAB),
    VOLT_EEL(Mood.PROWL, 1.1f, 1.7, .3, 1.6, 9, 5, 1, 1, "entity.guardian.ambient", "GLOWSTONE_DUST", .9, Siege.NONE, Trick.SHOCK),
    SPITTING_ARCHERFISH(Mood.PROWL, .8f, 1.2, .3, .6, 10, 3, 2, 3, "entity.fish.swim", "TROPICAL_FISH", .7, Siege.NONE, Trick.JET),
    REEF_SIREN(Mood.PROWL, 1, 1.8, .24, 1, 11, 4, 1, 2, "entity.dolphin.ambient", "PRISMARINE_CRYSTALS", .8, Siege.NONE, Trick.SONG),
    THORNMANE_LIONFISH(Mood.PROWL, .9f, 2.2, .14, 1.2, 6, 3, 1, 2, "entity.puffer_fish.flop", "TROPICAL_FISH", .7, Siege.NONE, Trick.QUILLS),
    SKIPJACK_PIRANHA(Mood.PROWL, .8f, 1.8, .42, .8, 9, 4, 3, 5, "entity.fish.swim", "COD", .4, Siege.NONE, Trick.LEAP),

    // Against both.
    ABYSSAL_KRAKEN(Mood.PROWL, 2.1f, 4, .34, 1.3, 13, 14, 1, 1, "entity.elder_guardian.ambient", "INK_SAC", 1, Siege.GRIP, Trick.SLAM),
    REAVER_ORCA(Mood.HUNT, 1.4f, 2.4, .4, 1, 14, 9, 2, 3, "entity.dolphin.ambient_water", "PRISMARINE_SHARD", .8, Siege.BITE, Trick.NONE),
    LANCEHORN_NARWHAL(Mood.PROWL, 1.2f, 2, .36, 1, 15, 8, 1, 2, "entity.dolphin.ambient_water", "BONE", 1, Siege.RAM, Trick.LANCE),
    RIDGENECK_PLESIOSAUR(Mood.PROWL, 1.6f, 3, .28, 1, 10, 8, 1, 1, "entity.ravager.ambient", "PRISMARINE_SHARD", 1, Siege.BITE, Trick.REACH),
    BASTION_SNAPPER(Mood.HUNT, 1.7f, 2.8, .24, 1, 11, 7, 1, 1, "entity.turtle.swim", "STONE_BRICKS", 1, Siege.GRIP, Trick.NONE),
    HOLLOW_FIGUREHEAD(Mood.PROWL, 1.5f, 3, .34, .6, 13, 8, 1, 1, "entity.phantom.ambient", "OAK_PLANKS", 1, Siege.RAM, Trick.SCREAM),
    STORMSAIL_RAY(Mood.HOVER, 1.3f, 2.2, .3, -8, 7, 1, 1, 2, "entity.phantom.flap", "GLOWSTONE_DUST", 1, Siege.NONE, Trick.BOLT),
    CINDERBACK_COELACANTH(Mood.PROWL, 1.5f, 2.4, .32, 1.2, 13, 10, 1, 1, "block.lava.ambient", "MAGMA_CREAM", .9, Siege.LOB, Trick.CINDER);

    enum Mood {
        /** Barely moves and stings on touch. */ DRIFT,
        /** Keeps company at a distance and sometimes leaps. */ CRUISE,
        /** Circles ships, attacks swimmers. */ HUNT,
        /** Surfaces beside ships and strikes the deck. */ STALK,
        /** Harmless bird. */ SOAR,
        /** Bird that dives at people on deck. */ SWOOP,
        /** Follows ships and leaves people alone. */ SIEGE,
        /** Circles like a cruiser until its trick is ready. SeaTricks runs the attack. */ PROWL,
        /** The same, overhead. */ HOVER;
        boolean hostile() { return this == HUNT || this == STALK || this == SWOOP || this == SIEGE || this == PROWL || this == HOVER; }
        boolean flies() { return this == SOAR || this == SWOOP || this == HOVER; }
    }

    /** What a creature does to a hull. Times are in ticks. ShipAttacks runs these. */
    enum Siege {
        NONE(0, 0, 1, 0),
        /** Turns in from the lane and bites. */ BITE(26, 1, .88, 0),
        /** Only when hurt. Slows, never damages. */ NUDGE(26, 1, .65, 0),
        /** Rises from below and hangs on. */ LATCH(26, 1, .80, 36),
        /** Curls along the rail. */ COIL(26, 1, 1, 0),
        /** Backs off first, then comes in hard. */ RAM(46, 1.7, .6, 0),
        /** Takes hold of the side. */ GRIP(34, 1.3, .82, 60),
        /** Takes hold of the keel. Little damage, no way on. */ CLAMP(30, .6, .74, 120),
        /** Drills into the bottom until it is hurt or full. */ BORE(30, .6, .94, 200),
        /** Fouls the rudder. No damage at all. */ SNARE(26, 0, .78, 140),
        /** Runs its saw from stern to bow. */ RAKE(26, .9, .97, 40),
        /** Drops a shot on marked water. A ship that turns is missed. */ LOB(26, 1, 1, 0),
        /** Waits in the way and bursts beside a hull. */ MINE(24, 1.6, .7, 0),
        /** Turns a patch of sea. Damage only for a ship that stays in it. */ WHIRL(26, .8, .74, 70);

        final int warning, hold;
        /** Share of an ordinary hit, and the way a ship keeps every second tick while it is held. */
        final double power, drag;
        Siege(int warning, double power, double drag, int hold) {
            this.warning = warning;
            this.power = power;
            this.drag = drag;
            this.hold = hold;
        }
        boolean below() { return this == LATCH || this == CLAMP || this == BORE; }
    }

    /** What a creature does to a person. SeaTricks runs these. */
    enum Trick {
        NONE(0, 0, 0, 0, 1, false),
        /** Seizes a swimmer and dives. One good hit frees them. */ GRAB(18, 9, 14, 160, .5, true),
        /** Charges up and discharges into the water. */ SHOCK(16, 4.5, 26, 130, 1, true),
        /** A burst of water that shoves people off the rail. */ JET(18, 14, 12, 90, 1, false),
        /** Draws listeners to the edge. Sneaking holds them fast. */ SONG(20, 13, 16, 260, 1, false),
        /** A fan of poisoned quills. */ QUILLS(12, 6, 18, 110, .6, true),
        /** Jumps the rail and falls back. */ LEAP(15, 10, 12, 90, 1, false),
        /** Brings its arms down on a marked spot and drags whoever it catches under. */ SLAM(18, 7, 24, 140, .7, false),
        /** Runs a swimmer through along a marked line. */ LANCE(18, 13, 20, 150, 1, true),
        /** A long neck over the rail. */ REACH(17, 8, 22, 120, 1, false),
        /** A cry that darkens and shoves. */ SCREAM(16, 9, 23, 200, .5, false),
        /** Lightning on a marked spot. */ BOLT(26, 14, 28, 150, 1, false),
        /** Three gobs of fire. */ CINDER(22, 18, 14, 130, .7, false);

        /** Where it takes notice, and how close it must be to begin. */
        final double range, close;
        /** Ticks from the first sign to the blow, and the pause afterwards. */
        final int lands, rest;
        final double power;
        /** Only for people in the water. */
        final boolean wet;
        Trick(double range, double close, int lands, int rest, double power, boolean wet) {
            this.range = range;
            this.close = close;
            this.lands = lands;
            this.rest = rest;
            this.power = power;
            this.wet = wet;
        }
    }

    final Mood mood;
    final float size;
    final double hitbox, speed, depth, orbit, water, lootChance;
    final int least, most;
    /** A vanilla sound key and a Bukkit material name, kept as text so the table loads without a server. */
    final String sound, loot;
    final Siege siege;
    final Trick trick;

    /** A negative depth is a height above the surface. Water is the minimum depth needed to spawn. */
    SeaLife(Mood mood, float size, double hitbox, double speed, double depth, double orbit, double water,
            int least, int most, String sound, String loot, double lootChance) {
        this(mood, size, hitbox, speed, depth, orbit, water, least, most, sound, loot, lootChance, Siege.NONE, Trick.NONE);
    }

    SeaLife(Mood mood, float size, double hitbox, double speed, double depth, double orbit, double water,
            int least, int most, String sound, String loot, double lootChance, Siege siege, Trick trick) {
        this.siege = siege;
        this.trick = trick;
        this.mood = mood;
        this.size = size;
        this.hitbox = hitbox;
        this.speed = speed;
        this.depth = depth;
        this.orbit = orbit;
        this.water = water;
        this.least = least;
        this.most = most;
        this.sound = sound;
        this.loot = loot;
        this.lootChance = lootChance;
    }

    boolean whale() { return this == LANTERN_WHALE || this == FLOEBACK_WHALE; }

    /** A ray overhead shoots at decks, and its bolt splits the planks too. */
    boolean ships() { return siege != Siege.NONE && siege != Siege.NUDGE || trick == Trick.BOLT; }

    boolean people() { return mood.hostile() && mood != Mood.SIEGE; }

    /** Whether it has any business with somebody who sails or swims here. Peaceful life comes to everyone. */
    boolean suits(boolean sailing, boolean swimming) {
        if (!mood.hostile() || ships() && sailing) return true;
        return people() && (swimming || trick != Trick.NONE && !trick.wet || mood == Mood.STALK || mood == Mood.SWOOP);
    }

    /** Aims ahead of a moving hull. The first sharks do not. */
    boolean leads() { return siege == Siege.RAM || siege == Siege.RAKE || siege == Siege.GRIP || this == REAVER_ORCA || this == RIDGENECK_PLESIOSAUR; }

    /** Ticks between two bites. A school shares the meal, so each of its fish waits longer. */
    int pause() { return switch (this) { case NEEDLE_BARRACUDA -> 130; case REAVER_ORCA -> 100; case BANDED_SEA_SNAKE, BASTION_SNAPPER -> 60; default -> 34; }; }

    boolean clings() { return siege == Siege.CLAMP || siege == Siege.BORE || siege == Siege.SNARE; }

    /** Bodies that ride level instead of pointing where they swim. */
    boolean upright() {
        return switch (this) {
            case TIDECOIL_SERPENT, KEELCLAW_CRAB, POWDER_URCHIN, SARGASSO_TANGLER, MORTAR_WHELK, MAELSTROM_NAUTILUS, REEF_SIREN,
                 ABYSSAL_KRAKEN, RIDGENECK_PLESIOSAUR, BASTION_SNAPPER, HOLLOW_FIGUREHEAD -> true;
            default -> false;
        };
    }

    /** Damage within four seconds that makes it let go and back off. Giants shrug off the first arrows. */
    double nerve(double scale, double health) {
        return mood == Mood.SIEGE || mood == Mood.PROWL || mood == Mood.HOVER || this == BASTION_SNAPPER ? Math.max(8 * scale, health * .12) : 8 * scale;
    }

    boolean boss() { return this == TIDECOIL_SERPENT || this == ABYSSAL_KRAKEN; }

    double speed(double scale) { return speed * Math.sqrt(scale); }

    /** Keep the spine submerged. The serpent's centre is five model units above its feet. */
    double draft(double scale) {
        return this == TIDECOIL_SERPENT ? size * scale * 9.5 / 16 : Math.max(.32, hitbox * scale * .32);
    }

    /** A breach is the only exception, and only over a clear landing in loaded water. */
    boolean safe(double belowSurface, int depth, double scale, boolean breach, boolean blocked) {
        if (mood.flies()) return true;
        if (blocked || depth < 2 || belowSurface > depth - .35) return false;
        return breach && leaps() ? belowSurface >= -7 : belowSurface >= draft(scale) - .01;
    }

    int drops(double scale, boolean rare, double roll, int base) {
        double expected = scale * lootChance;
        return (roll < expected ? base : 0) + (roll < expected - 1 ? 1 : 0) + (rare ? 1 : 0);
    }

    boolean leaps() { return this == SAILWING_MANTA || this == SUNSCALE_FLYINGFISH || whale(); }

    static SeaLife of(String slug) { return valueOf(slug.toUpperCase(Locale.ROOT)); }
}
