package net.ucucraft.mobs.variant;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RosterTest {
    private final Roster roster = new Roster(getClass().getResourceAsStream("/roster.tsv"));

    @Test void calendar() {
        long third = 24L * 24000;
        assertTrue(Roster.bloodMoon(third + 13000, 3));
        assertTrue(Roster.bloodMoon(third + 22999, 3));
        assertFalse(Roster.bloodMoon(third + 23000, 3));
        assertFalse(Roster.bloodMoon(third + 12999, 3));
        assertFalse(Roster.bloodMoon(8L * 24000 + 17000, 3));
        assertFalse(Roster.bloodMoon(third + 17000, 0));
    }

    @Test void locationAndFallback() {
        roster.biome("plains", "heartland");
        assertEquals("glacier", roster.regional("glacier", "minecraft:plains", "CREEPER").getFirst().pool());
        assertEquals("heartland", roster.regional(null, "minecraft:plains", "CREEPER").getFirst().pool());
        assertTrue(roster.regional(null, "minecraft:plains", "DROWNED").isEmpty());
        assertFalse(roster.eligible("VILLAGER"));
    }

    @Test void concurrentAndGlobalEvents() {
        assertEquals("sandstorm", roster.event(List.of("solar_eclipse","sandstorm"), true, "HUSK").getFirst().pool());
        assertEquals("blood_moon", roster.event(List.of(), true, "DROWNED").getFirst().pool());
        assertEquals("volcanic_eruption", roster.event(List.of("global_volcanic_eruption"), false, "ZOMBIE").getFirst().pool());
        assertTrue(roster.event(List.of(), false, "ZOMBIE").isEmpty());
        for (String type : List.of("ZOMBIE","SKELETON","SPIDER","HUSK","STRAY"))
            assertFalse(roster.options("solar_eclipse",type).isEmpty());
    }

    @Test void seasons() {
        for (String season : Roster.SEASONS) {
            for (String type : List.of("ZOMBIE", "SKELETON", "CREEPER", "SPIDER"))
                assertFalse(roster.season(season, type).isEmpty(), season + " " + type);
            // A season is chosen by the calendar, never by a running event of the same name.
            assertTrue(roster.event(List.of(season), false, "ZOMBIE").isEmpty(), season);
        }
        assertTrue(roster.season(null, "ZOMBIE").isEmpty());
        assertTrue(roster.season("winter", "STRAY").stream().anyMatch(v -> v.slug().equals("yule_sentinel")));
    }

    @Test void completeness() {
        assertEquals(444, roster.byId.size());
        assertEquals(9, roster.byId.values().stream().filter(Roster.Variant::elemental).count());
        assertEquals(38, roster.byId.values().stream().filter(Roster.Variant::sea).count());
        assertEquals(55, roster.byId.values().stream().filter(v -> v.species().equals("CREEPER")).count());
        for (String pool : List.of("blood_moon","sandstorm","solar_eclipse"))
            assertEquals(pool.equals("blood_moon") ? 17 : 16, roster.byId.values().stream().filter(v -> v.pool().equals(pool) && v.kin() == null).count());
        for (String key : List.of("SkeletalMinion", "SwarmWraith", "InfernalArcher", "VoidStalker"))
            assertTrue(roster.byId.containsKey(key));
        assertEquals(444, roster.byId.values().stream().map(Roster.Variant::slug).distinct().count());
    }

    @Test void caves() {
        var hall = roster.underground(null, "minecraft:plains", 30, "ZOMBIE");
        assertTrue(hall.stream().allMatch(v -> v.pool().equals("caves")));
        assertTrue(roster.underground(null, "minecraft:plains", -20, "ZOMBIE").stream().anyMatch(v -> v.slug().equals("sculk_host")));
        assertTrue(roster.underground(null, "minecraft:lush_caves", 30, "CREEPER").stream().anyMatch(v -> v.slug().equals("sporebloom_creeper")));
        assertTrue(roster.underground(null, "minecraft:ice_caves", 30, "FROSTBITE").stream().allMatch(v -> v.slug().equals("frozen_miner") || v.kin() == Kin.NEWT));
        assertTrue(roster.underground("geodehaven", "minecraft:plains", 30, "ENDERMAN").stream().anyMatch(v -> v.slug().equals("geode_strider")));
        assertTrue(hall.stream().noneMatch(Roster.Variant::salamander));
        assertTrue(roster.underground(null, "minecraft:plains", 30, "SPIDER").stream().anyMatch(Roster.Variant::salamander));
        for (String biome : List.of("dripstone_caves", "lush_caves", "ice_caves", "sulfur_caves", "deep_dark")) assertTrue(roster.cave("minecraft:" + biome));
        assertFalse(roster.cave("minecraft:plains"));
        // The surface never borrows cave mobs.
        assertTrue(roster.byId.values().stream().filter(v -> v.pool().equals("caves")).noneMatch(v -> roster.regional("heartland", "minecraft:plains", v.species()).contains(v)));
    }

    @Test void bodiesOfTheirOwn() {
        for (var v : roster.byId.values()) {
            if (v.role().equals("-") || v.plain() || v.fauna() || v.sea() || v.mount()) assertNull(v.kin(), v.slug());
            else assertNotNull(v.kin(), v.slug());
            // Ordinary mobs in other clothes must stay ordinary, and the pirate raid steers its own crew.
            if (v.plain() || v.fauna() || v.pool().equals("black_sails")) assertTrue(v.moves().isEmpty(), v.slug());
        }
        for (Kin kin : Kin.values()) assertTrue(roster.byId.values().stream().anyMatch(v -> v.kin() == kin), kin.name());
        for (Move move : Move.values()) {
            // Time to see it coming, and longer between two than one lasts.
            assertTrue(move.lands >= 8, move.name());
            if (move != Move.HIDE) assertTrue(move.rest > move.lands + move.lasts, move.name());
            assertTrue(roster.byId.values().stream().anyMatch(v -> v.moves().contains(move)), move.name());
        }
        // Something other than a disguised vanilla mob can turn up in every cave and in most regions.
        assertTrue(roster.underground(null, "minecraft:plains", 30, "ZOMBIE").stream().anyMatch(v -> v.kin() == Kin.NEWT));
        for (String region : List.of("heartland", "westwood", "stormcrown", "blackmere", "glacier", "dunesea", "verdhollow", "wreckers", "geodehaven"))
            assertTrue(roster.byId.values().stream().anyMatch(v -> v.pool().equals(region) && v.kin() != null && v.kin() != Kin.ELEMENTAL), region);
    }

    @Test void everydayClothes() {
        for (String type : List.of("ZOMBIE", "SKELETON", "CREEPER", "SPIDER", "DROWNED", "HUSK", "STRAY", "BOGGED", "ENDERMAN")) {
            assertFalse(roster.everyday(type).isEmpty(), type);
            for (var v : roster.everyday(type)) assertTrue(v.plain() && v.trait().equals("plain") && v.species().equals(type), v.slug());
        }
        assertTrue(roster.everyday("WITCH").isEmpty());
    }

    @Test void endermenAcrossTheMap() {
        roster.biome("desert", "dunesea");
        assertEquals("dune_strider", roster.regional(null, "minecraft:desert", "ENDERMAN").getFirst().slug());
        assertEquals("crimson_strider", roster.event(List.of(), true, "ENDERMAN").getFirst().slug());
    }

    @Test void lightAndArrival() {
        for (var v : roster.byId.values()) {
            assertTrue(v.light() == 0 || v.light() >= 5 && v.light() <= 15, v.slug());
            assertFalse(v.spawn().isBlank(), v.slug());
        }
        assertTrue(roster.byId.get("sea_lamplight_strider").light() > 12);
    }

    @Test void sizesDifferButStay() {
        var random = new Random(3);
        for (var v : roster.byId.values()) {
            if (v.sea()) assertTrue(v.small() >= .5 && v.small() < .7 && v.large() > 1.3 && v.large() <= 1.5);
            else assertTrue(v.small() > .8 && v.small() <= v.large() && v.large() <= 1.2, v.slug());
            double least = 9, most = 0;
            for (int i = 0; i < 200; i++) {
                var id = new UUID(random.nextLong(), random.nextLong());
                assertEquals(v.size(id), v.size(id));
                least = Math.min(least, v.size(id));
                most = Math.max(most, v.size(id));
            }
            assertTrue(least >= v.small() && most <= v.large() && most - least >= (v.large() - v.small()) * .6, v.slug());
            // The enderman that hides inside must stay under three blocks.
            if (v.species().equals("ENDERMAN")) assertTrue(2.9 * .96 * v.large() < 3, v.slug());
            if (v.flare() > 0) assertTrue(v.species().equals("CREEPER") && v.flare() >= v.light() && v.flare() <= 15, v.slug());
        }
        // Mountain people are stocky, desert people tall, and divers smaller than both.
        assertTrue(roster.byId.get("sea_lichen_surveyor").large() <= roster.byId.get("sea_dune_scribe").small());
        assertTrue(roster.byId.get("sea_bilge_keeper").large() < roster.byId.get("sea_snowbound_porter").small());
    }

    @Test void elementalsReplaceLocalSpawns() {
        roster.biome("desert", "dunesea");
        assertTrue(roster.regional(null, "minecraft:desert", "HUSK").stream().anyMatch(v -> v.slug().equals("dune_zephyr")));
        assertTrue(roster.options("sandstorm", "SKELETON").stream().anyMatch(v -> v.slug().equals("simoom")));
        assertFalse(roster.options("dunesea", "CREEPER").stream().anyMatch(Roster.Variant::elemental));
    }

    @Test void weightsDecideRarity() {
        var storm = roster.waters(List.of("storm"));
        var random = new Random(7);
        int serpents = 0;
        for (int i = 0; i < 6000; i++) if (Roster.pick(storm, random).slug().equals("tidecoil_serpent")) serpents++;
        assertEquals(6000 / 13, serpents, 80);
    }

    @Test void everySeaCreatureKnowsHowToMove() {
        for (var v : roster.byId.values()) if (v.sea()) assertTrue(SeaLife.of(v.slug()).speed > 0);
        // The macaw only comes with a pirate ship.
        assertEquals(SeaLife.values().length - 1, roster.waters(List.of("open", "warm", "cold", "deep", "storm")).size());
        assertTrue(roster.waters(List.of("open", "cold")).stream().noneMatch(v -> v.slug().equals("isleback_turtle")));
        // Vanilla spawns never turn into sea life.
        assertFalse(roster.eligible("DOLPHIN"));
    }

    /** Bands skip mobs that burn by day, so the plugin and the engine have to agree on which do. */
    @Test void theSunBurnsTheUndeadTheEngineLetsBurn() throws java.io.IOException {
        var roster = new Roster(getClass().getResourceAsStream("/roster.tsv"));
        String key = null;
        int burning = 0, checked = 0;
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("build/sea/sea.yml"))) {
            if (line.matches("\\w+:")) key = line.substring(0, line.length() - 1);
            if (!line.startsWith("    PreventSunburn: ")) continue;
            var v = roster.byId.get(key);
            boolean undead = java.util.Set.of("ZOMBIE", "ZOMBIE_VILLAGER", "DROWNED", "SKELETON", "STRAY", "BOGGED").contains(v.species());
            boolean immune = Boolean.parseBoolean(line.substring(line.indexOf(':') + 2));
            assertEquals(undead && !immune, v.burns(), key);
            if (v.burns()) burning++;
            checked++;
        }
        assertEquals(roster.byId.size(), checked);
        assertTrue(burning > 80, "most undead burn: " + burning);
    }
}
