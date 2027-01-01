package net.ucucraft.mobs.variant;

import java.util.List;
import java.util.SplittableRandom;

import net.ucucraft.mobs.variant.Warbands.Role;
import org.bukkit.Difficulty;
import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WarbandsTest {
    private final Roster roster = new Roster(getClass().getResourceAsStream("/roster.tsv"));
    private static final List<String> LANDS = List.of("heartland", "westwood", "silverbirch", "stormcrown", "blackmere",
            "glacier", "snowpine", "shiverfjord", "dunesea", "aurum", "verdhollow", "wreckers", "palehollow", "geodehaven");

    private Role role(String slug) {
        return Warbands.role(roster.byId.get("sea_" + slug));
    }

    @Test void rolesFollowWhatAMobDoes() {
        assertEquals(Role.LEADER, role("harvest_reeve"));
        assertEquals(Role.MENDER, role("hedge_witch"));
        assertEquals(Role.BRUTE, role("harvest_warden"));
        assertEquals(Role.BRUTE, role("boulder_golem"));
        assertEquals(Role.SAPPER, role("thistle_creeper"));
        assertEquals(Role.ARCHER, role("apiary_lookout"));
        assertEquals(Role.ARCHER, role("gale_sprite"));
        assertEquals(Role.FLANKER, role("orchard_skitter"));
        assertEquals(Role.FLANKER, role("amber_wasp"));
        assertEquals(Role.VANGUARD, role("peat_cutter"));
        assertNull(role("hungry_chest"), "mimics wait for players, they do not march");
        assertNull(role("snapjaw_vine"), "snappers are rooted");
    }

    @Test void everyLandHasALeader() {
        for (String land : LANDS) {
            assertTrue(roster.members(land).stream().anyMatch(v -> Warbands.role(v) == Role.LEADER), land);
            assertTrue(roster.members(land).stream().filter(v -> Warbands.role(v) != null).count() >= 6, land);
        }
        for (String land : List.of("westwood", "blackmere", "snowpine", "dunesea", "verdhollow", "palehollow"))
            assertTrue(roster.members(land).stream().anyMatch(v -> Warbands.role(v) == Role.MENDER), land);
    }

    @Test void sizeGrowsWithPlayersDifficultyAndTheWorld() {
        var c = new MemoryConfiguration();
        double solo = Warbands.size(c, 1, 0, Difficulty.NORMAL);
        assertEquals(3 * .7, solo, 1e-9);
        assertTrue(Warbands.size(c, 4, 0, Difficulty.NORMAL) > solo);
        assertTrue(Warbands.size(c, 1, 80, Difficulty.NORMAL) > solo);
        assertTrue(Warbands.size(c, 1, 0, Difficulty.HARD) > solo);
        assertTrue(Warbands.size(c, 1, 0, Difficulty.EASY) < solo);
        assertEquals(0, Warbands.size(c, 4, 80, Difficulty.PEACEFUL));
        assertEquals(30, Warbands.size(c, 20, 130, Difficulty.HARD));
    }

    @Test void bandsMixKindsAndGainRanksWithDifficulty() {
        var bands = new Warbands(null, null, null, new SplittableRandom(7));
        var land = roster.members("heartland").stream().filter(v -> Warbands.role(v) != null).toList();
        var sources = new Warbands.Sources(land, List.of(), List.of(), false);
        var c = new MemoryConfiguration();
        for (int i = 0; i < 40; i++) {
            var calm = bands.muster(sources, 3, 0, c);
            assertFalse(calm.isEmpty());
            assertTrue(calm.stream().flatMap(m -> m.members().stream()).noneMatch(m -> m.role() == Role.LEADER));

            var hard = bands.muster(sources, 16, 90, c);
            var members = hard.stream().flatMap(m -> m.members().stream()).toList();
            assertTrue(members.size() <= 30);
            assertTrue(members.stream().anyMatch(m -> m.role() == Role.LEADER && m.captain()));
            assertTrue(members.stream().map(Warbands.Member::variant).distinct().count() >= 4, "a band mixes kinds");
            assertTrue(hard.size() >= 2, "a band comes in squads");
            assertTrue(hard.stream().anyMatch(m -> m.delay() >= 25), "reinforcements at the highest difficulty");
        }
    }

    @Test void theNextBandBringsOtherKinds() {
        var land = roster.members("heartland").stream().filter(v -> Warbands.role(v) != null).toList();
        var sources = new Warbands.Sources(land, List.of(), List.of(), false);
        var c = new MemoryConfiguration();
        int remembered = 0, forgotten = 0;
        for (boolean memory : new boolean[]{true, false}) {
            var bands = new Warbands(null, null, null, new SplittableRandom(11));
            for (int i = 0; i < 60; i++) {
                var first = slugs(bands.muster(sources, 6, 20, c));
                var second = slugs(bands.muster(sources, 6, 20, c, memory ? first : java.util.Set.of(), java.util.Set.of()));
                second.retainAll(first);
                if (memory) remembered += second.size(); else forgotten += second.size();
            }
        }
        assertTrue(remembered < forgotten, "kinds met last time come back less often: " + remembered + " vs " + forgotten);
    }

    @Test void bandsAreOfTheirLandAndSometimesTheNextOne() {
        var c = new MemoryConfiguration();
        for (String home : LANDS) {
            var land = roster.members(home).stream().filter(v -> Warbands.role(v) != null).toList();
            String border = home.equals("westwood") ? "heartland" : "westwood";
            var near = roster.members(border).stream().filter(v -> Warbands.role(v) != null).toList();
            var season = roster.members("winter").stream().filter(v -> Warbands.role(v) != null).toList();
            var bands = new Warbands(null, null, null, new SplittableRandom(5));
            int own = 0, next = 0;
            for (int i = 0; i < 100; i++) {
                // Everything met before: a land that runs out of new kinds still does not borrow far ones.
                var stale = land.stream().map(Roster.Variant::slug).collect(java.util.stream.Collectors.toSet());
                for (var member : bands.muster(new Warbands.Sources(land, List.of(), season, near, false), 14, 90, c,
                        i % 2 == 0 ? stale : java.util.Set.of(), java.util.Set.of()).stream().flatMap(m -> m.members().stream()).toList()) {
                    if (land.contains(member.variant())) own++;
                    else if (near.contains(member.variant())) next++;
                    else fail(home + " met " + member.variant().slug());
                    if (member.role() == Role.LEADER || member.role() == Role.MENDER)
                        assertTrue(land.contains(member.variant()) || member.role() == Role.MENDER && near.contains(member.variant()),
                                home + " is led by its own: " + member.variant().slug());
                }
            }
            assertTrue(next > 0, home + " never meets its neighbour's mobs");
            assertTrue(own > next * 3, home + ": " + own + " of its own, " + next + " from next door");
        }
    }

    @Test void dayBandsStandTheSun() {
        for (String land : LANDS) {
            var all = roster.members(land).stream().filter(v -> Warbands.role(v) != null).toList();
            var day = Warbands.sunproof(new Warbands.Sources(all, all, all, all, false));
            for (var v : day.all()) assertFalse(v.burns() || v.species().equals("ENDERMAN"), v.slug());
            // Shiverfjord has only undead and endermen on land, so its bands wait for dusk.
            assertEquals(land.equals("shiverfjord"), day.land().isEmpty(), land);
        }
    }

    private static java.util.Set<String> slugs(List<Warbands.Muster> band) {
        return band.stream().flatMap(m -> m.members().stream()).map(m -> m.variant().slug()).collect(java.util.stream.Collectors.toSet());
    }

    @Test void everyPlanCanBeDrawnSomewhere() {
        var bands = new Warbands(null, null, null, new SplittableRandom(3));
        var all = new java.util.ArrayList<Roster.Variant>();
        for (String land : LANDS) all.addAll(roster.members(land).stream().filter(v -> Warbands.role(v) != null).toList());
        var sources = new Warbands.Sources(all, List.of(), List.of(), false);
        var seen = java.util.EnumSet.noneOf(Warbands.Plan.class);
        var c = new MemoryConfiguration();
        for (int i = 0; i < 400 && seen.size() < Warbands.Plan.values().length; i++) {
            bands.muster(sources, 10, 40, c, java.util.Set.of(), seen);
            seen.add(bands.lastPlan());
        }
        assertEquals(java.util.EnumSet.allOf(Warbands.Plan.class), seen);
        for (var plan : Warbands.Plan.values())
            assertEquals(1, plan.squads.stream().mapToDouble(Warbands.Squad::share).sum(), .02, plan + " shares add up");
    }

    @Test void theRaveCrabStaysOutOfBands() {
        var rave = roster.byId.get("sea_rave_crab");
        assertNotNull(rave);
        for (String land : LANDS) assertFalse(roster.members(land).contains(rave));
        assertTrue(Rave.crab(rave) && Rave.crab(roster.byId.get("sea_terracotta_crab")) && !Rave.crab(roster.byId.get("sea_harvest_reeve")));
    }

    @Test void theRavePlaysTheSentSequence() {
        Tune tune = Tune.of(2, Rave.CRAB_SEQUENCE);
        assertEquals(20, tune.notes().size());
        assertEquals(32 * 2, tune.ticks(), "the delays add up to 32 redstone ticks");
        int step = 0;
        for (int i = 0; i < Rave.SEQUENCE.length; i++) {
            var note = tune.notes().get(i);
            assertEquals(step, note.step());
            assertEquals(Math.pow(2, (Rave.SEQUENCE[i][0] - 12) / 12.0), note.pitch(), 1e-4, "block " + (i + 1));
            assertEquals("minecraft:block.note_block.harp", note.sound());
            step += Rave.SEQUENCE[i][1];
        }
    }

    private org.bukkit.configuration.file.YamlConfiguration shipped() {
        return org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                getClass().getResourceAsStream("/config.yml"), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void everyInvasionHasAnArmyThatGrowsHarder() {
        var c = shipped().getConfigurationSection("events.invasion");
        var bands = new Warbands(null, null, null, new SplittableRandom(11));
        for (String theme : c.getConfigurationSection("themes").getKeys(false)) {
            var army = Warbands.army(c.getConfigurationSection("themes." + theme), List.copyOf(roster.byId.values()));
            assertNotNull(army, theme);
            assertTrue(army.kinds() >= 5, theme + " has " + army.kinds());
            assertEquals(2, Warbands.rank(army.chief()), theme + " is led by " + army.chief().slug());
            assertFalse(army.mobs().contains(army.chief()), theme);
            assertTrue(army.mobs().stream().noneMatch(v -> v.species().equals("ENDERMAN")), theme);
            double first = bands.draft(army.mobs(), 3000, 0, c).stream().mapToInt(Warbands::rank).average().orElseThrow();
            double last = bands.draft(army.mobs(), 3000, 1, c).stream().mapToInt(Warbands::rank).average().orElseThrow();
            assertTrue(last > first + .25, theme + ": " + first + " to " + last);
        }
        assertEquals("captain_blacktide", Warbands.army(c.getConfigurationSection("themes.black_sails"), List.copyOf(roster.byId.values())).chief().slug());
    }

    @Test void aVictoryPaysAboutOneCustomItem() {
        var c = shipped();
        for (String theme : c.getConfigurationSection("events.invasion.themes").getKeys(false)) {
            double items = 0;
            for (String table : List.of("invasion", "invasion-" + theme)) {
                var entries = c.getConfigurationSection("rewards." + table);
                assertNotNull(entries, table);
                for (String id : entries.getKeys(false))
                    for (var item : entries.getMapList(id + ".items"))
                        if (item.containsKey("item")) items += entries.getDouble(id + ".chance", 1) * (item.get("amount") instanceof Number n ? n.intValue() : 1);
            }
            // The strongest players get twice as much.
            assertTrue(items > .4 && items < 1, theme + " pays " + items);
        }
    }

    @Test void roofsAreNotMadeOfEarth() {
        for (String m : List.of("GRASS_BLOCK", "STONE", "SAND", "RED_TERRACOTTA", "COAL_ORE", "SNOW_BLOCK")) assertTrue(Terrain.earth(m), m);
        for (String m : List.of("OAK_PLANKS", "STONE_BRICKS", "OAK_LOG", "DEEPSLATE_TILES", "GLASS", "RED_GLAZED_TERRACOTTA", "WHITE_WOOL")) assertFalse(Terrain.earth(m), m);
    }
}
